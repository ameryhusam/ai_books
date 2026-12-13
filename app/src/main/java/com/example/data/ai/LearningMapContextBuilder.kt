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
        conceptContext: String,
        approvedConceptsContext: String = ""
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
            if (approvedConceptsContext.isNotBlank()) {
                append(approvedConceptsContext.trim())
                append("\n\n")
            } else if (conceptContext.isNotBlank()) {
                if (task == TaskType.QUESTIONS) {
                    append("خريطة المفاهيم المتاحة للدرس. استخدم حقل `conceptKeys` (بمفاتيح `conceptKey` الواردة كما هي)، ولا تُخرج conceptId ولا تنشئ مفاهيم مرجعية مكررة:\n")
                } else {
                    append("خريطة المفاهيم المتاحة للدرس. استخدم المفاتيح والعلاقات الواردة كما هي، ولا تنشئ مفاهيم مرجعية مكررة:\n")
                }
                append(conceptContext.trim())
                append("\n\n")
            }
        }
    }.trim()
}
