package com.example.domain.progress

import com.example.data.workspace.LessonSourcePageRangeResolver
import com.example.domain.quiz.LessonQuizSourcePolicy
import com.example.model.BookContentProgressSummary
import com.example.model.BookContentReadinessStatus
import com.example.model.DraftRecord
import com.example.model.DraftStatus
import com.example.model.ImportedWorkspace
import com.example.model.InteractivePackageRecord
import com.example.model.LessonContentReadiness
import com.example.model.LessonRef
import com.example.model.LessonTextRecord
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.TaskType

/**
 * Computes Admin-focused content authoring and AI generation progress per lesson and per book.
 * Deliberately separated from student learning completion metrics.
 */
object BookContentProgressCalculator {

    private val explanationTasks = setOf(
        TaskType.EXPLANATION,
        TaskType.SUMMARY,
        TaskType.OBJECTIVES,
        TaskType.VOCABULARY,
        TaskType.WORKED_EXAMPLES,
        TaskType.LESSON_REVIEW
    )

    fun computeLessonReadinessMap(
        workspace: ImportedWorkspace,
        drafts: List<DraftRecord>,
        questions: List<QuestionItem>,
        packages: List<InteractivePackageRecord>,
        lessonTexts: List<LessonTextRecord>
    ): Map<Triple<String, String, String>, LessonContentReadiness> {
        val draftsByLesson = drafts.groupBy { Triple(it.bookKey, it.unitKey, it.lessonKey) }
        val questionsByLesson = questions.groupBy { Triple(it.bookKey, it.unitKey, it.lessonKey) }
        val packagesByLesson = packages.groupBy { Triple(it.bookKey, it.unitKey, it.lessonKey) }
        val bookSchemaByKey = workspace.books.associate { it.bookKey to it.schemaVersion }
        val textKeys = lessonTexts
            .filter { it.content.isNotBlank() }
            .map { Triple(it.bookKey, it.unitKey, it.lessonKey) }
            .toSet()

        return workspace.lessons.associate { lesson ->
            val key = Triple(lesson.bookKey, lesson.unitKey, lesson.lessonKey)
            val lDrafts = draftsByLesson[key].orEmpty()
            val lQuestions = questionsByLesson[key].orEmpty()
            val lPackages = packagesByLesson[key].orEmpty()

            val hasText = key in textKeys
            val hasPageRange = LessonSourcePageRangeResolver.resolve(bookSchemaByKey[lesson.bookKey], lesson) != null
            val publishedDrafts = lDrafts.filter { it.status == DraftStatus.PUBLISHED.id }
            val approvedDrafts = lDrafts.filter {
                it.status == DraftStatus.APPROVED.id || it.status == DraftStatus.PUBLISHED.id
            }
            val hasApprovedExplanation = approvedDrafts.any { it.task in explanationTasks }
            val hasPublishedExplanation = publishedDrafts.any { it.task in explanationTasks }
            val hasInteractiveLesson = approvedDrafts.any { it.task == TaskType.INTERACTIVE_LESSON } ||
                lPackages.any { it.publishedForStudents }
            val hasPublishedInteractiveLesson = publishedDrafts.any { it.task == TaskType.INTERACTIVE_LESSON } ||
                lPackages.any { it.publishedForStudents }

            val bookQs = lQuestions.filter { it.sourceType == QuestionSourceType.BOOK_EXTRACTED }
            val reviewedBookQs = bookQs.count { it.reviewed }
            val aiQs = lQuestions.filter { it.sourceType == QuestionSourceType.AI_GENERATED }
            val reviewedAiQs = aiQs.count { it.reviewed }
            val passQuizCount = lQuestions.count {
                it.includedInLessonPassQuiz && LessonQuizSourcePolicy.isEligibleForLessonPassQuiz(it, lesson)
            }
            // Only explicitly published packages or PUBLISHED drafts count as student-published activities.
            val publishedActivities = lPackages.count { it.publishedForStudents } +
                publishedDrafts.count { it.task == TaskType.EDUCATIONAL_ACTIVITIES }

            // 5 core authoring milestones per lesson:
            // 1) Room lesson text or page-image range available
            // 2) Approved/published explanation/summary
            // 3) Approved/published interactive lesson or published package
            // 4) Selected pass-quiz questions (or reviewed book questions for legacy workspaces)
            // 5) Reviewed AI questions for formal exams
            var achievedMilestones = 0
            if (hasText || hasPageRange) achievedMilestones++
            if (hasApprovedExplanation) achievedMilestones++
            if (hasInteractiveLesson) achievedMilestones++
            if (passQuizCount > 0 || reviewedBookQs > 0) achievedMilestones++
            if (reviewedAiQs > 0) achievedMilestones++
            val readinessPercent = ((achievedMilestones * 100f) / 5f).toInt().coerceIn(0, 100)

            key to LessonContentReadiness(
                lesson = lesson,
                hasLessonText = hasText,
                hasApprovedExplanation = hasApprovedExplanation,
                hasInteractiveLesson = hasInteractiveLesson,
                bookQuestionsCount = bookQs.size,
                reviewedBookQuestionsCount = reviewedBookQs,
                aiQuestionsCount = aiQs.size,
                reviewedAiQuestionsCount = reviewedAiQs,
                publishedActivitiesCount = publishedActivities,
                draftsCount = lDrafts.size,
                approvedDraftsCount = approvedDrafts.size,
                readinessPercent = readinessPercent,
                publishedDraftsCount = publishedDrafts.size,
                hasPublishedExplanation = hasPublishedExplanation,
                hasPublishedInteractiveLesson = hasPublishedInteractiveLesson,
                lessonPassQuizQuestionsCount = passQuizCount
            )
        }
    }

    fun computeBookSummaries(
        workspace: ImportedWorkspace,
        drafts: List<DraftRecord>,
        questions: List<QuestionItem>,
        packages: List<InteractivePackageRecord>,
        lessonTexts: List<LessonTextRecord>
    ): List<BookContentProgressSummary> {
        val readinessMap = computeLessonReadinessMap(
            workspace = workspace,
            drafts = drafts,
            questions = questions,
            packages = packages,
            lessonTexts = lessonTexts
        )
        val lessonsByBook = workspace.lessons.groupBy { it.bookKey }
        val draftsByBook = drafts.groupBy { it.bookKey }
        val questionsByBook = questions.groupBy { it.bookKey }
        val packagesByBook = packages.groupBy { it.bookKey }

        return workspace.books.map { book ->
            val bookLessons = lessonsByBook[book.bookKey].orEmpty()
            val lessonReadinessList = bookLessons.mapNotNull { lesson ->
                readinessMap[Triple(lesson.bookKey, lesson.unitKey, lesson.lessonKey)]
            }
            val totalLessons = bookLessons.size.coerceAtLeast(book.lessonsCount)
            val bookDrafts = draftsByBook[book.bookKey].orEmpty()
            val bookQuestions = questionsByBook[book.bookKey].orEmpty()
            val bookPackages = packagesByBook[book.bookKey].orEmpty()

            val bookQs = bookQuestions.filter { it.sourceType == QuestionSourceType.BOOK_EXTRACTED }
            val aiQs = bookQuestions.filter { it.sourceType == QuestionSourceType.AI_GENERATED }

            val readinessPercent = if (lessonReadinessList.isEmpty()) {
                0
            } else {
                val sumPercent = lessonReadinessList.sumOf { it.readinessPercent }
                val denom = totalLessons.coerceAtLeast(lessonReadinessList.size)
                (sumPercent / denom).coerceIn(0, 100)
            }

            val hasAnyArtifact = bookDrafts.isNotEmpty() ||
                bookQuestions.isNotEmpty() ||
                bookPackages.isNotEmpty() ||
                lessonReadinessList.any { it.hasLessonText }

            val status = when {
                readinessPercent >= 80 && totalLessons > 0 -> BookContentReadinessStatus.READY
                hasAnyArtifact || readinessPercent > 0 -> BookContentReadinessStatus.IN_PROGRESS
                else -> BookContentReadinessStatus.NOT_STARTED
            }

            BookContentProgressSummary(
                book = book,
                totalLessons = totalLessons,
                lessonsWithTextCount = lessonReadinessList.count { it.hasLessonText },
                lessonsWithApprovedExplanationCount = lessonReadinessList.count { it.hasApprovedExplanation },
                lessonsWithInteractiveLessonCount = lessonReadinessList.count { it.hasInteractiveLesson },
                lessonsWithBookQuestionsCount = lessonReadinessList.count { it.bookQuestionsCount > 0 },
                lessonsWithAiQuestionsCount = lessonReadinessList.count { it.aiQuestionsCount > 0 },
                lessonsWithPublishedActivitiesCount = lessonReadinessList.count { it.publishedActivitiesCount > 0 },
                totalDraftsCount = bookDrafts.size,
                approvedDraftsCount = bookDrafts.count {
                    it.status == DraftStatus.APPROVED.id || it.status == DraftStatus.PUBLISHED.id
                },
                bookQuestionsCount = bookQs.size,
                reviewedBookQuestionsCount = bookQs.count { it.reviewed },
                aiQuestionsCount = aiQs.size,
                reviewedAiQuestionsCount = aiQs.count { it.reviewed },
                publishedPackagesCount = bookPackages.count { it.publishedForStudents },
                readinessPercent = readinessPercent,
                status = status,
                publishedDraftsCount = bookDrafts.count { it.status == DraftStatus.PUBLISHED.id },
                lessonsReadyForStudentsCount = lessonReadinessList.count { it.isReadyForStudents }
            )
        }
    }
}
