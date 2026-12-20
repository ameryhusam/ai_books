package com.example.ui.components

import com.example.domain.quiz.LessonQuizSourcePolicy
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import com.example.data.repository.QuestionGradingEngine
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
    fun lessonPassQuizUsesOnlyExplicitlySelectedReviewedEligibleQuestions() {
        val bookSelected = sampleQuestion("q-book-1", QuestionSourceType.BOOK_EXTRACTED, reviewed = true, includedInLessonPassQuiz = true)
        val aiSelected = sampleQuestion("q-ai-1", QuestionSourceType.AI_GENERATED, reviewed = true, includedInLessonPassQuiz = true)
        val manualSelected = sampleQuestion("q-man-1", QuestionSourceType.MANUAL, reviewed = true, includedInLessonPassQuiz = true)
        val bookUnselected = sampleQuestion("q-book-2", QuestionSourceType.BOOK_EXTRACTED, reviewed = true, includedInLessonPassQuiz = false)
        val bookUnreviewed = sampleQuestion("q-book-unrev", QuestionSourceType.BOOK_EXTRACTED, reviewed = false, includedInLessonPassQuiz = true)
        val checkpoint = sampleQuestion("q-int-1", QuestionSourceType.BOOK_EXTRACTED, reviewed = true, includedInLessonPassQuiz = true)

        val resolved = LessonQuizSourcePolicy.filterSelectedLessonPassQuizQuestions(
            lessonQuestions = listOf(bookSelected, bookUnselected, bookUnreviewed, aiSelected, manualSelected, checkpoint)
        )
        assertEquals(listOf("q-book-1", "q-ai-1", "q-man-1"), resolved.map { it.id })

        // No fallback when nothing is explicitly selected
        val emptySelection = LessonQuizSourcePolicy.filterSelectedLessonPassQuizQuestions(
            lessonQuestions = listOf(bookUnselected)
        )
        assertEquals(emptyList<String>(), emptySelection.map { it.id })
    }

    @Test
    fun lessonPassQuizContainsOnlyMultipleChoiceAndTrueFalseQuestions() {
        val mcq = sampleQuestion("q-book-mcq", QuestionSourceType.BOOK_EXTRACTED, reviewed = true, includedInLessonPassQuiz = true)
        val trueFalse = sampleQuestion(
            "q-book-tf", QuestionSourceType.BOOK_EXTRACTED, reviewed = true,
            type = QuestionType.TRUE_FALSE, includedInLessonPassQuiz = true
        )
        val shortAnswer = sampleQuestion(
            "q-book-short", QuestionSourceType.BOOK_EXTRACTED, reviewed = true,
            type = QuestionType.SHORT_ANSWER, includedInLessonPassQuiz = true
        )
        val fillBlank = sampleQuestion(
            "q-book-fill", QuestionSourceType.BOOK_EXTRACTED, reviewed = true,
            type = QuestionType.FILL_BLANK, includedInLessonPassQuiz = true
        )
        val findError = sampleQuestion(
            "q-book-find-error", QuestionSourceType.BOOK_EXTRACTED, reviewed = true,
            type = QuestionType.FIND_ERROR, includedInLessonPassQuiz = true
        )
        val correctError = sampleQuestion(
            "q-book-correct-error", QuestionSourceType.BOOK_EXTRACTED, reviewed = true,
            type = QuestionType.CORRECT_ERROR, includedInLessonPassQuiz = true
        )
        val interactiveCheckpoint = sampleQuestion(
            "checkpoint-without-special-id", QuestionSourceType.INTERACTIVE_CHECKPOINT,
            reviewed = true, includedInLessonPassQuiz = true
        )

        val resolved = LessonQuizSourcePolicy.filterSelectedLessonPassQuizQuestions(
            lessonQuestions = listOf(
                mcq, trueFalse, shortAnswer, fillBlank, findError, correctError, interactiveCheckpoint
            )
        )

        assertEquals(listOf("q-book-mcq", "q-book-tf"), resolved.map { it.id })
        // Keep manual review enabled for the separate exam/interactive grading flow.
        assertEquals(
            listOf(QuestionType.SHORT_ANSWER, QuestionType.FILL_BLANK, QuestionType.FIND_ERROR, QuestionType.CORRECT_ERROR),
            listOf(QuestionType.SHORT_ANSWER, QuestionType.FILL_BLANK, QuestionType.FIND_ERROR, QuestionType.CORRECT_ERROR)
                .filter(QuestionGradingEngine::requiresTeacherReview)
        )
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
        reviewed: Boolean,
        type: QuestionType = QuestionType.MCQ,
        includedInLessonPassQuiz: Boolean = false
    ) = QuestionItem(
        id = id,
        workspaceId = "ws-1",
        gradeKey = "G06",
        bookKey = "MATH",
        unitKey = "unit_01",
        lessonKey = "lesson_01",
        lessonTitle = "المعادلات",
        type = type,
        prompt = "سؤال $id",
        options = listOf("أ", "ب"),
        correctAnswer = "أ",
        rationale = "",
        difficulty = QuestionDifficulty.MEDIUM,
        reviewed = reviewed,
        sourceType = sourceType,
        includedInLessonPassQuiz = includedInLessonPassQuiz
    )
}
