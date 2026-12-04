package com.example.data.ai

import com.example.model.TaskType

/**
 * Builds the lesson-map context shared by single and bulk authoring.
 *
 * These are available draft artifacts, not an assertion that the objectives or concepts
 * have teacher approval. Stable keys are to be reused verbatim by downstream generation.
 */
object LearningMapContextBuilder {
    private val downstreamTasks = setOf(
        TaskType.EXPLANATION,
        TaskType.SUMMARY,
        TaskType.VOCABULARY,
        TaskType.WORKED_EXAMPLES,
        TaskType.LESSON_REVIEW,
        TaskType.DIFFICULTY_ADAPTER,
        TaskType.QUESTIONS,
        TaskType.INTERACTIVE_LESSON,
        TaskType.EDUCATIONAL_ACTIVITIES,
        TaskType.ASSESSMENT,
        TaskType.REMEDIATION,
        TaskType.CONTENT_REVIEW
    )

    fun build(
        task: TaskType,
        objectiveContext: String,
        conceptContext: String
    ): String = buildString {
        if (task == TaskType.CONCEPTS && objectiveContext.isNotBlank()) {
            append("الأهداف التعليمية المتاحة للدرس. استخدم مفاتيحها كما هي عند ربط المفاهيم بها:\n")
            append(objectiveContext.trim())
            append("\n\n")
        }
        if (task in downstreamTasks) {
            if (objectiveContext.isNotBlank()) {
                append("خريطة الأهداف التعليمية المتاحة للدرس. حافظ على مفاتيح الأهداف كما هي، واجعل المحتوى قابلاً للربط بها:\n")
                append(objectiveContext.trim())
                append("\n\n")
            }
            if (conceptContext.isNotBlank()) {
                if (task == TaskType.QUESTIONS) {
                    append("المفاهيم المعتمدة لهذا الدرس من قاعدة البيانات (المصدر المرجعي الوحيد للربط):\n")
                    append(conceptContext.trim())
                    append("\n")
                    append("قواعد إلزامية لتوليد الأسئلة وربطها:\n")
                    append("- أخرج conceptKeys في كل سؤال كمصفوفة من conceptKey واحد أو أكثر من القائمة أعلاه فقط.\n")
                    append("- استخدم المفاتيح حرفياً دون تعديل أو ترجمة أو إنشاء مفاتيح جديدة.\n")
                    append("- اجعل conceptTag اسماً مقروءاً للمفهوم، ولا تستخدمه بديلاً عن conceptKeys.\n")
                    append("- إذا لم يوجد مفهوم مناسب فلا تخترع رابطاً؛ اترك conceptKeys فارغة.\n")
                    append("- لا تُخرج conceptId؛ التطبيق وحده يحل المفاتيح إلى المعرفات الثابتة بعد اعتماد المعلم.\n\n")
                } else {
                    append("خريطة المفاهيم المتاحة للدرس. استخدم المفاتيح والعلاقات الواردة كما هي، ولا تنشئ مفاهيم مرجعية مكررة:\n")
                    append(conceptContext.trim())
                    append("\n\n")
                }
            }
        }
    }.trim()
}
