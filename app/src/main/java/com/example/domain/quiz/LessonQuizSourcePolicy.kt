package com.example.domain.quiz

import com.example.data.repository.QuestionGradingEngine
import com.example.model.AssessmentRecord
import com.example.model.LessonRef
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
 * 1) Lesson pass quizzes: explicitly selected (`includedInLessonPassQuiz == true`) reviewed
 *    MCQ / TRUE_FALSE non-checkpoint questions with a non-blank correctAnswer (via
 *    [filterSelectedLessonPassQuizQuestions]).
 * 2) Formal timed exams: AI_GENERATED reviewed questions (by default), validated at both
 *    creation AND launch time.
 */
object LessonQuizSourcePolicy {

    val LESSON_PASS_QUIZ_ELIGIBLE_TYPES: Set<QuestionType> = setOf(
        QuestionType.MCQ,
        QuestionType.TRUE_FALSE
    )

    fun lessonPassQuizIneligibilityReasonAr(
        question: QuestionItem,
        targetLesson: LessonRef? = null
    ): String? {
        if (question.sourceType == QuestionSourceType.INTERACTIVE_CHECKPOINT ||
            question.id.startsWith("q-int-")
        ) {
            return "نقاط التحقق التفاعلية لا تُضاف لاختبار اجتياز الدرس."
        }
        if (targetLesson != null &&
            (question.bookKey != targetLesson.bookKey ||
                question.unitKey != targetLesson.unitKey ||
                question.lessonKey != targetLesson.lessonKey)
        ) {
            return "السؤال لا ينتمي إلى الدرس المحدد."
        }
        if (!question.reviewed) {
            return "يجب اعتماد مراجعة السؤال أولاً."
        }
        if (QuestionGradingEngine.requiresTeacherReview(question.type) ||
            question.type !in LESSON_PASS_QUIZ_ELIGIBLE_TYPES
        ) {
            return "يدعم اختبار اجتياز الدرس أسئلة الاختيار من متعدد والصح والخطأ فقط."
        }
        if (question.correctAnswer.isBlank()) {
            return "يجب تحديد الإجابة النموذجية أولاً."
        }
        return null
    }

    fun isEligibleForLessonPassQuiz(
        question: QuestionItem,
        targetLesson: LessonRef? = null
    ): Boolean = lessonPassQuizIneligibilityReasonAr(question, targetLesson) == null

    fun filterSelectedLessonPassQuizQuestions(
        lessonQuestions: List<QuestionItem>,
        targetLesson: LessonRef? = null
    ): List<QuestionItem> = lessonQuestions.filter { question ->
        question.includedInLessonPassQuiz && isEligibleForLessonPassQuiz(question, targetLesson)
    }

    @Deprecated(
        message = "Replaced by filterSelectedLessonPassQuizQuestions which enforces explicit teacher selection with no fallback.",
        replaceWith = ReplaceWith("filterSelectedLessonPassQuizQuestions(lessonQuestions)")
    )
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
                it.type in LESSON_PASS_QUIZ_ELIGIBLE_TYPES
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
