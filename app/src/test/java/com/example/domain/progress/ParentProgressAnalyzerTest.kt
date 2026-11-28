package com.example.domain.progress

import com.example.model.AssessmentAttemptRecord
import com.example.model.BookProgressSummary
import com.example.model.BookRef
import com.example.model.ConceptMasterySummary
import com.example.model.DashboardSummary
import com.example.model.LearnerProfile
import com.example.model.LearningProgressReport
import com.example.model.MasteryStatus
import com.example.model.QuestionAttemptRecord
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParentProgressAnalyzerTest {

    @Test
    fun analyzesSubjectsStrengthsSupportAreasRecommendationsAndProctoringSummary() {
        val mathBook = BookRef(bookKey = "MATH", title = "الرياضيات", subjectKey = "MATH", relativePath = "books/MATH", lessonsCount = 4)
        val sciBook = BookRef(bookKey = "SCI", title = "العلوم", subjectKey = "SCI", relativePath = "books/SCI", lessonsCount = 4)
        val learner = LearnerProfile(userId = "stu-1", displayName = "عمر", enrolledGradeKey = "G06")

        val dashboardSummary = DashboardSummary(
            hasWorkspace = true,
            workspaceTitle = "الصف السادس",
            gradeKey = "G06",
            totalLessons = 8,
            completedLessons = 4,
            overallCompletionPercent = 50,
            totalPoints = 220,
            pointsPerLevel = 100,
            currentStreakDays = 4,
            longestStreakDays = 6,
            bookProgress = listOf(
                BookProgressSummary(
                    book = mathBook,
                    completedLessons = 4,
                    preparedLessons = 4,
                    totalLessons = 4,
                    completionPercent = 100,
                    preparationPercent = 100,
                    earnedPoints = 120
                ),
                BookProgressSummary(
                    book = sciBook,
                    completedLessons = 0,
                    preparedLessons = 2,
                    totalLessons = 4,
                    completionPercent = 0,
                    preparationPercent = 50,
                    earnedPoints = 0
                )
            )
        )

        val concepts = listOf(
            ConceptMasterySummary(
                conceptTag = "الكسور العشرية",
                bookTitle = "الرياضيات",
                questionsCount = 3,
                attemptsCount = 4,
                correctCount = 4,
                wrongCount = 0,
                accuracyPercent = 100,
                status = MasteryStatus.MASTERED
            ),
            ConceptMasterySummary(
                conceptTag = "الجهاز التنفسي",
                bookTitle = "العلوم",
                questionsCount = 3,
                attemptsCount = 4,
                correctCount = 1,
                wrongCount = 3,
                accuracyPercent = 25,
                status = MasteryStatus.NEEDS_REINFORCEMENT
            )
        )

        val questions = listOf(
            QuestionItem(
                id = "q-math-1", workspaceId = "ws-1", gradeKey = "G06", bookKey = "MATH",
                unitKey = "u1", lessonKey = "l1", lessonTitle = "الكسور",
                type = QuestionType.MCQ, prompt = "س1", options = listOf("أ", "ب"),
                correctAnswer = "أ", rationale = "", difficulty = QuestionDifficulty.EASY,
                reviewed = true, sourceType = QuestionSourceType.BOOK_EXTRACTED
            ),
            QuestionItem(
                id = "q-sci-1", workspaceId = "ws-1", gradeKey = "G06", bookKey = "SCI",
                unitKey = "u1", lessonKey = "l1", lessonTitle = "التنفس",
                type = QuestionType.MCQ, prompt = "س2", options = listOf("أ", "ب"),
                correctAnswer = "أ", rationale = "", difficulty = QuestionDifficulty.MEDIUM,
                reviewed = true, sourceType = QuestionSourceType.BOOK_EXTRACTED
            )
        )

        val questionAttempts = listOf(
            QuestionAttemptRecord("qa-1", "ws-1", "stu-1", "q-math-1", "الكسور العشرية", "أ", true, "lesson_quiz", "2026-01-01T10:00:00Z"),
            QuestionAttemptRecord("qa-2", "ws-1", "stu-1", "q-sci-1", "الجهاز التنفسي", "ب", false, "lesson_quiz", "2026-01-01T10:05:00Z")
        )

        val examAttempts = listOf(
            AssessmentAttemptRecord(
                id = "aa-1",
                assessmentId = "a-1",
                assessmentTitle = "امتحان العلوم الشامل",
                workspaceId = "ws-1",
                correctCount = 7,
                totalQuestions = 10,
                scorePercent = 70,
                passed = true,
                durationSeconds = 300,
                earnedXp = 70,
                completedAt = "2026-01-01T11:00:00Z",
                proctored = true,
                focusLossCount = 3,
                proctoringStatus = "FLAGGED",
                proctoringNotes = "تم رصد الخروج 3 مرات"
            )
        )

        val summary = ParentProgressAnalyzer.analyze(
            learner = learner,
            dashboardSummary = dashboardSummary,
            learningReport = LearningProgressReport(latestAccuracyPercent = 50),
            conceptSummaries = concepts,
            questions = questions,
            questionAttempts = questionAttempts,
            assessmentAttempts = examAttempts
        )

        assertEquals(2, summary.subjectSummaries.size)
        val mathSummary = summary.subjectSummaries.first { it.book.bookKey == "MATH" }
        val sciSummary = summary.subjectSummaries.first { it.book.bookKey == "SCI" }
        assertEquals(100, mathSummary.quizAccuracyPercent)
        assertEquals("متفوق", mathSummary.statusLabel)
        assertEquals(0, sciSummary.quizAccuracyPercent)
        assertEquals("يحتاج متابعة", sciSummary.statusLabel)

        assertEquals(1, summary.proctoringSummary.proctoredExamsCount)
        assertEquals(1, summary.proctoringSummary.flaggedExamsCount)
        assertEquals(3, summary.proctoringSummary.totalFocusLossCount)
        assertEquals(70, summary.proctoringSummary.averageExamScorePercent)

        assertTrue(summary.strengths.any { it.contains("الكسور العشرية") })
        assertTrue(summary.supportAreas.any { it.contains("الجهاز التنفسي") })
        assertTrue(summary.supportAreas.any { it.contains("امتحان") })
        assertTrue(summary.recommendations.any { it.contains("الجهاز التنفسي") })
        assertTrue(summary.recommendations.any { it.contains("العلوم") })
    }
}
