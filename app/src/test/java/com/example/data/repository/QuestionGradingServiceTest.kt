package com.example.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.example.data.local.AssessmentAttemptEntity
import com.example.data.local.EduMiniDatabase
import com.example.data.local.QuestionEntity
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class QuestionGradingServiceTest {

    @Test
    fun analyticalAnswerStaysPendingUntilTeacherGradeThenFinalizesAssessmentAndMasteryEvidence() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = database.eduMiniDao()
            val analytical = question("q-analytical", QuestionType.FIND_ERROR)
            val objective = question("q-objective", QuestionType.MCQ)
            dao.insertQuestions(listOf(analytical.toEntity(), objective.toEntity()))
            dao.insertAssessmentAttempt(
                AssessmentAttemptEntity(
                    id = "assessment-attempt-1",
                    assessmentId = "assessment-1",
                    assessmentTitle = "اختبار المفاهيم",
                    workspaceId = "ws-1",
                    correctCount = 0,
                    totalQuestions = 2,
                    scorePercent = 0,
                    passed = false,
                    durationSeconds = 90,
                    earnedXp = 0,
                    completedAt = "2026-12-02T10:00:00Z",
                    userId = "student-1",
                    gradingStatus = "PENDING_REVIEW",
                    pendingReviewCount = 1,
                    pendingEarnedXp = 30,
                    passScorePercent = 60
                )
            )
            val service = QuestionGradingService(dao) { _, _, _ ->
                error("AI must not be called in this offline manual-grading test")
            }

            val summary = service.recordResponses(
                workspaceId = "ws-1",
                userId = "student-1",
                questions = listOf(analytical, objective),
                answers = mapOf(
                    analytical.id to "الخطأ في الناتج 54 والصحيح 56",
                    objective.id to "5"
                ),
                sourceMode = "timed_assessment",
                attemptGroupId = "assessment-attempt-1",
                assessmentAttemptId = "assessment-attempt-1"
            )

            assertEquals(1, summary.pendingReviewCount)
            assertEquals(1.0, summary.awardedPoints, 0.001)
            assertEquals(2.0, summary.maxPoints, 0.001)
            val beforeGrade = dao.getQuestionResponse("qr-assessment-attempt-1-q-analytical")
            assertEquals("PENDING_REVIEW", beforeGrade?.gradingStatus)
            assertNull(beforeGrade?.awardedPoints)
            assertEquals(
                1,
                dao.observeQuestionAttemptsForWorkspaceAndUser("ws-1", "student-1").first().size
            )
            val pendingAttempt = dao.getAssessmentAttempt("assessment-attempt-1")
            assertEquals("PENDING_REVIEW", pendingAttempt?.gradingStatus)
            assertFalse(pendingAttempt?.passed ?: true)
            assertEquals(0, pendingAttempt?.earnedXp)

            service.finalizeGrade(
                responseId = "qr-assessment-attempt-1-q-analytical",
                awardedPoints = 1.0,
                feedback = "حددت الخطأ وقدمت التصحيح الصحيح.",
                teacherId = "teacher-1"
            )

            val finalResponse = dao.getQuestionResponse("qr-assessment-attempt-1-q-analytical")
            assertEquals("GRADED_MANUAL", finalResponse?.gradingStatus)
            assertEquals("MANUAL", finalResponse?.gradingMode)
            assertEquals("teacher-1", finalResponse?.gradedBy)
            assertEquals(1.0, finalResponse?.awardedPoints ?: 0.0, 0.001)
            assertEquals("حددت الخطأ وقدمت التصحيح الصحيح.", finalResponse?.feedback)

            val finalAttempt = dao.getAssessmentAttempt("assessment-attempt-1")
            assertEquals("FINALIZED", finalAttempt?.gradingStatus)
            assertEquals(0, finalAttempt?.pendingReviewCount)
            assertEquals(100, finalAttempt?.scorePercent)
            assertTrue(finalAttempt?.passed ?: false)
            assertEquals(35, finalAttempt?.earnedXp)

            val attempts = dao.observeQuestionAttemptsForWorkspaceAndUser("ws-1", "student-1").first()
            assertEquals(2, attempts.size)
            assertTrue(attempts.any { it.questionId == analytical.id && it.isCorrect })
        } finally {
            database.close()
        }
    }

    private fun question(id: String, type: QuestionType) = QuestionItem(
        id = id,
        workspaceId = "ws-1",
        gradeKey = "G04",
        bookKey = "MATH",
        unitKey = "unit-1",
        lessonKey = "lesson-1",
        lessonTitle = "الضرب",
        type = type,
        prompt = if (type == QuestionType.FIND_ERROR) "اكتشف الخطأ: 7 × 8 = 54" else "2 + 3 = ؟",
        options = if (type == QuestionType.MCQ) listOf("4", "5", "6") else emptyList(),
        correctAnswer = if (type == QuestionType.FIND_ERROR) "56" else "5",
        rationale = "الإجابة مبنية على قاعدة الدرس.",
        difficulty = QuestionDifficulty.MEDIUM,
        conceptTag = "الضرب",
        reviewed = true
    )

    private fun QuestionItem.toEntity() = QuestionEntity(
        id = id,
        workspaceId = workspaceId,
        gradeKey = gradeKey,
        bookKey = bookKey,
        unitKey = unitKey,
        lessonKey = lessonKey,
        lessonTitle = lessonTitle,
        type = type.id,
        prompt = prompt,
        optionsJson = if (options.isEmpty()) "[]" else """["4","5","6"]""",
        correctAnswer = correctAnswer,
        rationale = rationale,
        difficulty = difficulty.id,
        sourcePages = null,
        fingerprint = id,
        reviewed = reviewed,
        createdAt = "2026-12-02T10:00:00Z",
        conceptTag = conceptTag
    )
}
