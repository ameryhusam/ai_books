package com.example.data.repository

import com.example.model.TaskType

/**
 * Guards task families that are artifacts for review/diagnostics rather than
 * learner-facing instructional content.
 */
object DraftLifecyclePolicy {
    fun requireApprovable(task: TaskType) {
        require(task != TaskType.CONTENT_REVIEW) {
            "تقارير مراجعة الذكاء الاصطناعي للقراءة والتدقيق فقط؛ لا يمكن اعتمادها كمحتوى تعليمي."
        }
    }

    fun requirePublishable(task: TaskType) {
        require(task != TaskType.CONTENT_REVIEW) {
            "تقرير مراجعة الذكاء الاصطناعي ليس محتوى قابلاً للنشر؛ اعتمد المحتوى الأصلي بعد مراجعته يدوياً."
        }
    }
}
