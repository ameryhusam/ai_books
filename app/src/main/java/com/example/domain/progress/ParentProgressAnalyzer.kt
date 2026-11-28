package com.example.domain.progress

import com.example.model.AssessmentAttemptRecord
import com.example.model.ConceptMasterySummary
import com.example.model.DashboardSummary
import com.example.model.LearnerProfile
import com.example.model.LearningProgressReport
import com.example.model.MasteryStatus
import com.example.model.ParentProctoringSummary
import com.example.model.ParentProgressSummary
import com.example.model.ParentSubjectSummary
import com.example.model.QuestionAttemptRecord
import com.example.model.QuestionItem

/**
 * Produces a privacy-preserving guardian/parent progress overview:
 * summarizes per-subject completion, quiz accuracy, proctored exam outcomes,
 * strengths, weak areas, and recommendations without exposing full lesson contents.
 */
object ParentProgressAnalyzer {

    fun analyze(
        learner: LearnerProfile,
        dashboardSummary: DashboardSummary,
        learningReport: LearningProgressReport,
        conceptSummaries: List<ConceptMasterySummary>,
        questions: List<QuestionItem>,
        questionAttempts: List<QuestionAttemptRecord>,
        assessmentAttempts: List<AssessmentAttemptRecord>
    ): ParentProgressSummary {
        val questionById = questions.associateBy { it.id }
        val attemptsByBook = questionAttempts.groupBy { attempt ->
            questionById[attempt.questionId]?.bookKey.orEmpty()
        }
        val conceptsByBookTitle = conceptSummaries.groupBy { it.bookTitle.orEmpty().trim() }

        val subjectSummaries = dashboardSummary.bookProgress.map { bp ->
            val bookAttempts = attemptsByBook[bp.book.bookKey].orEmpty()
            val accuracy = if (bookAttempts.isEmpty()) {
                null
            } else {
                val correct = bookAttempts.count { it.isCorrect }
                ((correct * 100f) / bookAttempts.size).toInt().coerceIn(0, 100)
            }
            val scopedConcepts = conceptsByBookTitle[bp.book.title.trim()].orEmpty()
            val masteredCount = scopedConcepts.count { it.status == MasteryStatus.MASTERED }
            val weakCount = scopedConcepts.count { it.status == MasteryStatus.NEEDS_REINFORCEMENT }
            val statusLabel = when {
                bp.totalLessons == 0 -> "بانتظار الدروس"
                bp.completionPercent >= 80 && (accuracy == null || accuracy >= 75) -> "متفوق"
                weakCount > 0 || (accuracy != null && accuracy < 60) -> "يحتاج متابعة"
                bp.completedLessons > 0 || bookAttempts.isNotEmpty() -> "تقدم منتظم"
                else -> "لم يبدأ بعد"
            }
            ParentSubjectSummary(
                book = bp.book,
                completedLessons = bp.completedLessons,
                totalLessons = bp.totalLessons,
                completionPercent = bp.completionPercent,
                quizAttemptsCount = bookAttempts.size,
                quizAccuracyPercent = accuracy,
                masteredConceptsCount = masteredCount,
                weakConceptsCount = weakCount,
                statusLabel = statusLabel
            )
        }

        val proctoredAttempts = assessmentAttempts.filter { it.proctored }
        val proctoringSummary = ParentProctoringSummary(
            totalExamsCount = assessmentAttempts.size,
            passedExamsCount = assessmentAttempts.count { it.passed },
            proctoredExamsCount = proctoredAttempts.size,
            flaggedExamsCount = proctoredAttempts.count {
                it.proctoringStatus.equals("FLAGGED", ignoreCase = true) || it.focusLossCount >= 3
            },
            totalFocusLossCount = proctoredAttempts.sumOf { it.focusLossCount },
            averageExamScorePercent = if (assessmentAttempts.isEmpty()) {
                null
            } else {
                assessmentAttempts.map { it.scorePercent }.average().toInt().coerceIn(0, 100)
            }
        )

        val strengths = buildList {
            conceptSummaries
                .filter { it.status == MasteryStatus.MASTERED }
                .sortedByDescending { it.accuracyPercent }
                .take(4)
                .forEach { c ->
                    val bookPrefix = c.bookTitle?.takeIf { it.isNotBlank() }?.let { "$it: " }.orEmpty()
                    add("${bookPrefix}إتقان مفهوم «${c.conceptTag}» بدقة ${c.accuracyPercent}%")
                }
            subjectSummaries
                .filter { it.completionPercent >= 70 }
                .sortedByDescending { it.completionPercent }
                .take(2)
                .forEach { subj ->
                    add("إنجاز ${subj.completionPercent}% من مادة ${subj.book.title} (${subj.completedLessons}/${subj.totalLessons} درس)")
                }
            if (dashboardSummary.currentStreakDays >= 3) {
                add("الالتزام بسلسلة مذاكرة منتظمة لمدة ${dashboardSummary.currentStreakDays} أيام متتالية")
            }
        }.distinct()

        val supportAreas = buildList {
            conceptSummaries
                .filter { it.status == MasteryStatus.NEEDS_REINFORCEMENT }
                .sortedBy { it.accuracyPercent }
                .take(4)
                .forEach { c ->
                    val bookPrefix = c.bookTitle?.takeIf { it.isNotBlank() }?.let { "$it: " }.orEmpty()
                    add("${bookPrefix}مفهوم «${c.conceptTag}» يحتاج مراجعة (${c.accuracyPercent}%)")
                }
            subjectSummaries
                .filter { it.quizAccuracyPercent != null && it.quizAccuracyPercent < 65 }
                .forEach { subj ->
                    add("مادة ${subj.book.title}: معدل دقة الاختبارات ${subj.quizAccuracyPercent}% أقل من الحد المستهدف")
                }
            if (proctoringSummary.flaggedExamsCount > 0) {
                add("رصد خروج متكرر من نافذة الامتحان المراقب في ${proctoringSummary.flaggedExamsCount} امتحان")
            }
        }.distinct()

        val recommendations = buildList {
            val weakTop = conceptSummaries.firstOrNull { it.status == MasteryStatus.NEEDS_REINFORCEMENT }
            if (weakTop != null) {
                add("تشجيع الطالب على جلسة تقوية قصيرة لمفهوم «${weakTop.conceptTag}» ثم إعادة اختبار الدرس.")
            }
            val laggingSubject = subjectSummaries
                .filter { it.totalLessons > 0 && it.completionPercent < 50 }
                .minByOrNull { it.completionPercent }
            if (laggingSubject != null) {
                add("تخصيص 15 دقيقة يومياً لاستكمال الدروس المتبقية في مادة ${laggingSubject.book.title}.")
            }
            if (proctoringSummary.flaggedExamsCount > 0 || proctoringSummary.totalFocusLossCount > 0) {
                add("توفير بيئة هادئة خالية من المشتتات أثناء الامتحانات المؤقتة المراقبة لضمان عدم الخروج من الشاشة.")
            }
            if (dashboardSummary.currentStreakDays == 0 && dashboardSummary.totalLessons > 0) {
                add("تشجيع الطالب على إكمال درس واحد أو اختبار كتاب اليوم لبناء سلسلة مذاكرة يومية.")
            }
            if (isEmpty() && dashboardSummary.hasWorkspace) {
                add("الأداء العام متوازن؛ استمر في متابعة الاختبارات الأسبوعية للحفاظ على مستوى الإتقان.")
            }
        }.distinct()

        val learnerPoints = dashboardSummary.learnerPoints
        val perLevel = dashboardSummary.pointsPerLevel.coerceAtLeast(1)
        val level = learnerPoints / perLevel + 1
        val levelTitle = when (level) {
            1 -> "مستكشف المعرفة"
            2 -> "باني المسار"
            3 -> "مُصمّم الدروس"
            4 -> "خبير التعلّم الذكي"
            else -> "رائد الإبداع التعليمي"
        }

        return ParentProgressSummary(
            learner = learner,
            workspaceTitle = dashboardSummary.workspaceTitle,
            gradeKey = dashboardSummary.gradeKey,
            hasWorkspace = dashboardSummary.hasWorkspace,
            overallCompletionPercent = dashboardSummary.overallCompletionPercent,
            completedLessons = dashboardSummary.completedLessons,
            totalLessons = dashboardSummary.totalLessons,
            learnerPoints = learnerPoints,
            level = level,
            levelTitle = levelTitle,
            currentStreakDays = dashboardSummary.currentStreakDays,
            longestStreakDays = dashboardSummary.longestStreakDays,
            unlockedBadgesCount = dashboardSummary.badges.count { it.unlocked && it.category.name != "CREATION" },
            quizAccuracyPercent = learningReport.latestAccuracyPercent,
            subjectSummaries = subjectSummaries,
            proctoringSummary = proctoringSummary,
            strengths = strengths,
            supportAreas = supportAreas,
            recommendations = recommendations
        )
    }
}
