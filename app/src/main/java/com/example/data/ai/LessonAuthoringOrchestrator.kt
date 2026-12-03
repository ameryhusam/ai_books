package com.example.data.ai

import com.example.model.TaskType

/**
 * Canonical task ordering for lesson authoring. Execution and persistence remain owned by
 * Generation Studio; this class defines stage order and prerequisite planning only.
 */
object LessonAuthoringOrchestrator {
    fun fullLessonPlan(): List<TaskType> = listOf(
        TaskType.LESSON_TEXT,
        TaskType.OBJECTIVES,
        TaskType.CONCEPTS,
        TaskType.SOURCE_QUESTIONS,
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
        TaskType.REMEDIATION
    )

    fun questionBankPlan(
        hasStoredLessonText: Boolean,
        hasObjectiveDraft: Boolean,
        hasConceptDraft: Boolean
    ): List<TaskType> = buildList {
        if (!hasStoredLessonText) add(TaskType.LESSON_TEXT)
        if (!hasObjectiveDraft) add(TaskType.OBJECTIVES)
        if (!hasConceptDraft) add(TaskType.CONCEPTS)
        add(TaskType.QUESTIONS)
    }

    fun dependencies(task: TaskType): Set<TaskType> = when (task) {
        TaskType.CONCEPTS -> setOf(TaskType.OBJECTIVES)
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
        TaskType.REMEDIATION -> setOf(TaskType.OBJECTIVES, TaskType.CONCEPTS)
        else -> emptySet()
    }
}
