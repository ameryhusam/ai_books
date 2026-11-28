package com.example.ui.components

import com.example.domain.quiz.LessonQuizSourcePolicy
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Test

class StudentStudyPresentationPolicyTest {

    @Test
    fun availablePdfOpensPdfTab() {
        assertEquals(0, initialStudentStudyTab(hasPdf = true))
    }

    @Test
    fun missingPdfOpensInteractiveTab() {
        assertEquals(1, initialStudentStudyTab(hasPdf = false))
    }

    @Test
    fun lessonPassQuizUsesOnlyReviewedBookExtractedQuestions() {
        val bookReviewed = sampleQuestion("q-book-1", QuestionSourceType.BOOK_EXTRACTED, reviewed = true)
        val bookReviewed2 = sampleQuestion("q-book-2", QuestionSourceType.BOOK_EXTRACTED, reviewed = true)
        val bookUnreviewed = sampleQuestion("q-book-unrev", QuestionSourceType.BOOK_EXTRACTED, reviewed = false)
        val aiGenerated = sampleQuestion("q-ai-1", QuestionSourceType.AI_GENERATED, reviewed = true)
        val manual = sampleQuestion("q-man-1", QuestionSourceType.MANUAL, reviewed = true)
        val checkpoint = sampleQuestion("q-int-1", QuestionSourceType.BOOK_EXTRACTED, reviewed = true)

        val resolved = LessonQuizSourcePolicy.resolveLessonPassQuizQuestions(
            lessonQuestions = listOf(bookReviewed, bookReviewed2, bookUnreviewed, aiGenerated, manual, checkpoint)
        )
        assertEquals(listOf("q-book-1", "q-book-2"), resolved.map { it.id })

        val linkedOnly = LessonQuizSourcePolicy.resolveLessonPassQuizQuestions(
            lessonQuestions = listOf(bookReviewed, bookReviewed2, aiGenerated),
            linkedBookQuestionIds = listOf("q-book-2", "q-ai-1")
        )
        assertEquals(listOf("q-book-2"), linkedOnly.map { it.id })
    }

    @Test
    fun formalExamPolicyDefaultsToReviewedAiQuestionsOnly() {
        val bookReviewed = sampleQuestion("q-book-1", QuestionSourceType.BOOK_EXTRACTED, reviewed = true)
        val aiReviewed = sampleQuestion("q-ai-1", QuestionSourceType.AI_GENERATED, reviewed = true)
        val aiUnreviewed = sampleQuestion("q-ai-2", QuestionSourceType.AI_GENERATED, reviewed = false)
        val checkpoint = sampleQuestion("q-int-1", QuestionSourceType.AI_GENERATED, reviewed = true)

        val aiOnly = LessonQuizSourcePolicy.filterQuestionsForFormalExam(
            questions = listOf(bookReviewed, aiReviewed, aiUnreviewed, checkpoint),
            aiQuestionsOnly = true
        )
        assertEquals(listOf("q-ai-1"), aiOnly.map { it.id })

        val mixed = LessonQuizSourcePolicy.filterQuestionsForFormalExam(
            questions = listOf(bookReviewed, aiReviewed, aiUnreviewed, checkpoint),
            aiQuestionsOnly = false
        )
        assertEquals(listOf("q-book-1", "q-ai-1"), mixed.map { it.id })
    }

    private fun sampleQuestion(
        id: String,
        sourceType: QuestionSourceType,
        reviewed: Boolean
    ) = QuestionItem(
        id = id,
        workspaceId = "ws-1",
        gradeKey = "G06",
        bookKey = "MATH",
        unitKey = "unit_01",
        lessonKey = "lesson_01",
        lessonTitle = "المعادلات",
        type = QuestionType.MCQ,
        prompt = "سؤال $id",
        options = listOf("أ", "ب"),
        correctAnswer = "أ",
        rationale = "",
        difficulty = QuestionDifficulty.MEDIUM,
        reviewed = reviewed,
        sourceType = sourceType
    )
}
