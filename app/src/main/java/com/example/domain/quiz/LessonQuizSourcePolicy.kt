package com.example.domain.quiz

import com.example.model.AssessmentRecord
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionType

data class ExamLaunchValidationResult(
    val eligibleQuestions: List<QuestionItem>,
    val missingQuestionIds: List<String> = emptyList(),
    val unreviewedQuestionIds: List<String> = emptyList(),
    val disallowedCheckpointIds: List<String> = emptyList(),
    val nonAiQuestionIds: List<String> = emptyList(),
    val hasEmptyQuestionSet: Boolean = false
) {
    val isValid: Boolean
        get() = !hasEmptyQuestionSet &&
            eligibleQuestions.isNotEmpty() &&
            missingQuestionIds.isEmpty() &&
            unreviewedQuestionIds.isEmpty() &&
            disallowedCheckpointIds.isEmpty() &&
            nonAiQuestionIds.isEmpty()

    val failureReasonAr: String
        get() = when {
            hasEmptyQuestionSet -> "لا يحتوي هذا التقييم على أي أسئلة مسجّلة."
            missingQuestionIds.isNotEmpty() ->
                "تعذر بدء التقييم لأن ${missingQuestionIds.size} سؤال لم يعد موجوداً في بنك الأسئلة."
            unreviewedQuestionIds.isNotEmpty() ->
                "تعذر بدء التقييم لأن ${unreviewedQuestionIds.size} سؤال غير معتمد للمراجعة بعد."
            disallowedCheckpointIds.isNotEmpty() ->
                "يحتوي التقييم على أسئلة تحقق تفاعلية غير مسموح بها في الامتحانات الرسمية."
            nonAiQuestionIds.isNotEmpty() ->
                "يفرض هذا الامتحان أسئلة مولّدة بالذكاء الاصطناعي فقط (AI_GENERATED)، ويوجد ${nonAiQuestionIds.size} سؤال من مصدر غير مطابق."
            eligibleQuestions.isEmpty() -> "لا توجد أسئلة مؤهلة لتشغيل هذا التقييم."
            else -> ""
        }
}

/**
 * Enforces strict separation between:
 * 1) Lesson pass quizzes: reviewed BOOK_EXTRACTED textbook questions ONLY.
 * 2) Formal timed exams: AI_GENERATED reviewed questions (by default), validated at both creation AND launch time.
 */
object LessonQuizSourcePolicy {

    fun resolveLessonPassQuizQuestions(
        lessonQuestions: List<QuestionItem>,
        linkedBookQuestionIds: List<String> = emptyList()
    ): List<QuestionItem> {
        // Lesson completion is a self-study gate: only objectively gradable book
        // questions belong here. Manual-review question types stay in exams and
        // interactive activities, never in the lesson-pass quiz.
        val reviewedBookQuestions = lessonQuestions.filter {
            it.sourceType == QuestionSourceType.BOOK_EXTRACTED &&
                it.reviewed &&
                !it.id.startsWith("q-int-") &&
                it.type in setOf(QuestionType.MCQ, QuestionType.TRUE_FALSE)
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

    fun validateAssessmentForLaunch(
        assessment: AssessmentRecord,
        questionsById: Map<String, QuestionItem>
    ): ExamLaunchValidationResult {
        if (assessment.questionIds.isEmpty()) {
            return ExamLaunchValidationResult(
                eligibleQuestions = emptyList(),
                hasEmptyQuestionSet = true
            )
        }
        val missing = mutableListOf<String>()
        val unreviewed = mutableListOf<String>()
        val checkpoints = mutableListOf<String>()
        val nonAi = mutableListOf<String>()
        val eligible = mutableListOf<QuestionItem>()

        for (qid in assessment.questionIds) {
            val item = questionsById[qid]
            if (item == null) {
                missing += qid
                continue
            }
            if (item.sourceType == QuestionSourceType.INTERACTIVE_CHECKPOINT || item.id.startsWith("q-int-")) {
                checkpoints += qid
                continue
            }
            if (!item.reviewed) {
                unreviewed += qid
                continue
            }
            if (assessment.aiQuestionsOnly && item.sourceType != QuestionSourceType.AI_GENERATED) {
                nonAi += qid
                continue
            }
            eligible += item
        }

        return ExamLaunchValidationResult(
            eligibleQuestions = eligible,
            missingQuestionIds = missing,
            unreviewedQuestionIds = unreviewed,
            disallowedCheckpointIds = checkpoints,
            nonAiQuestionIds = nonAi
        )
    }
}
