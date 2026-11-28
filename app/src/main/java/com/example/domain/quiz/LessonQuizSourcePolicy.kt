package com.example.domain.quiz

import com.example.model.QuestionItem
import com.example.model.QuestionSourceType

/**
 * Enforces strict separation between:
 * 1) Lesson pass quizzes: reviewed BOOK_EXTRACTED textbook questions ONLY.
 * 2) Formal timed exams: AI_GENERATED reviewed questions (by default).
 */
object LessonQuizSourcePolicy {

    fun resolveLessonPassQuizQuestions(
        lessonQuestions: List<QuestionItem>,
        linkedBookQuestionIds: List<String> = emptyList()
    ): List<QuestionItem> {
        val reviewedBookQuestions = lessonQuestions.filter {
            it.sourceType == QuestionSourceType.BOOK_EXTRACTED &&
                it.reviewed &&
                !it.id.startsWith("q-int-")
        }
        if (reviewedBookQuestions.isEmpty()) return emptyList()
        val linkedIds = linkedBookQuestionIds.toSet()
        if (linkedIds.isEmpty()) return reviewedBookQuestions
        val linked = reviewedBookQuestions.filter { it.id in linkedIds }
        return linked.ifEmpty { reviewedBookQuestions }
    }

    fun filterQuestionsForFormalExam(
        questions: List<QuestionItem>,
        aiQuestionsOnly: Boolean = true
    ): List<QuestionItem> {
        return questions.filter { item ->
            item.reviewed &&
                item.sourceType != QuestionSourceType.INTERACTIVE_CHECKPOINT &&
                !item.id.startsWith("q-int-") &&
                (!aiQuestionsOnly || item.sourceType == QuestionSourceType.AI_GENERATED)
        }
    }
}
