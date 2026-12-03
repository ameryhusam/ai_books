package com.example.data.ai

import com.example.model.LessonRef
import com.example.model.QuestionItem

/**
 * Supplies grounded existing-bank records to the independent AI review stage.
 * The review model can propose semantic near-duplicate pairs, but cannot mutate the bank.
 */
object QuestionReviewContextBuilder {
    fun build(existingQuestions: List<QuestionItem>, lesson: LessonRef): String {
        val scoped = existingQuestions.filter {
            it.bookKey == lesson.bookKey &&
                it.unitKey == lesson.unitKey &&
                it.lessonKey == lesson.lessonKey
        }.sortedBy { it.id }
        if (scoped.isEmpty()) return ""

        return buildString {
            append("أسئلة بنك الأسئلة الموجودة لهذا الدرس للمقارنة الدلالية فقط. لا تعدّلها ولا تحذفها. ")
            append("عند وجود مرشح تشابه مع سؤال في المسودة، استخدم candidateId بصيغة draft-question-NNN ")
            append("بحسب ترتيب السؤال في المسودة (يبدأ من 001)، وcomparedWith بمعرف السجل الموجود حرفياً.\n")
            scoped.forEach { question ->
                append("- id=").append(question.id)
                    .append(" | type=").append(question.type.id)
                    .append(" | difficulty=").append(question.difficulty.id)
                    .append(" | concept=").append(question.conceptTag)
                    .append(" | source=").append(question.sourceType.id)
                    .append(" | reviewed=").append(question.reviewed)
                    .append(" | prompt=").append(question.prompt)
                if (question.options.isNotEmpty()) {
                    append(" | options=").append(question.options.joinToString(" / "))
                }
                append(" | answer=").append(question.correctAnswer)
                if (question.rationale.isNotBlank()) append(" | rationale=").append(question.rationale)
                append("\n")
            }
            append("لا تعتبر اختلاف الصياغة وحده تكراراً. لا تضع مرشحاً إذا اختلف الهدف التعليمي أو مستوى التفكير بصورة جوهرية. ")
            append("اشرح أساس التشابه والفروق، واترك قرار الدمج أو الإبقاء للمعلم.")
        }
    }
}
