package com.example.data.ai

import com.example.model.TaskType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonAuthoringOrchestratorTest {
    @Test
    fun fullLessonPlanBuildsLearningMapBeforeContentAndQuestions() {
        val plan = LessonAuthoringOrchestrator.fullLessonPlan()

        assertTrue(plan.indexOf(TaskType.OBJECTIVES) < plan.indexOf(TaskType.CONCEPTS))
        assertTrue(plan.indexOf(TaskType.CONCEPTS) < plan.indexOf(TaskType.EXPLANATION))
        assertTrue(plan.indexOf(TaskType.EXPLANATION) < plan.indexOf(TaskType.VOCABULARY))
        assertTrue(plan.indexOf(TaskType.VOCABULARY) < plan.indexOf(TaskType.WORKED_EXAMPLES))
        assertTrue(plan.indexOf(TaskType.WORKED_EXAMPLES) < plan.indexOf(TaskType.SUMMARY))
        assertTrue(plan.indexOf(TaskType.SUMMARY) < plan.indexOf(TaskType.SOURCE_QUESTIONS))
        assertTrue(plan.indexOf(TaskType.SOURCE_QUESTIONS) < plan.indexOf(TaskType.LESSON_REVIEW))
        assertTrue(plan.indexOf(TaskType.LESSON_REVIEW) < plan.indexOf(TaskType.QUESTIONS))
        assertTrue(plan.indexOf(TaskType.QUESTIONS) < plan.indexOf(TaskType.INTERACTIVE_LESSON))
    }

    @Test
    fun questionBankPlanAddsOnlyMissingPrerequisites() {
        assertEquals(
            listOf(TaskType.LESSON_TEXT, TaskType.OBJECTIVES, TaskType.QUESTIONS),
            LessonAuthoringOrchestrator.questionBankPlan(
                hasStoredLessonText = false,
                hasObjectiveDraft = false
            )
        )
        assertEquals(
            listOf(TaskType.QUESTIONS),
            LessonAuthoringOrchestrator.questionBankPlan(
                hasStoredLessonText = true,
                hasObjectiveDraft = true
            )
        )
    }


    @Test
    fun resumePlanKeepsOrderAndRunsOnlyStagesWithoutPersistedDrafts() {
        val plan = LessonAuthoringOrchestrator.fullLessonPlan()
        val persisted = setOf(
            TaskType.LESSON_TEXT,
            TaskType.OBJECTIVES,
            TaskType.CONCEPTS,
            TaskType.EXPLANATION,
            TaskType.VOCABULARY
        )

        val remaining = LessonAuthoringOrchestrator.remainingTasks(plan, persisted)

        assertEquals(plan.drop(5), remaining)
        assertEquals(
            remaining,
            LessonAuthoringOrchestrator.remainingTasks(plan, persisted)
        )
        assertEquals(emptyList<TaskType>(), LessonAuthoringOrchestrator.remainingTasks(plan, plan.toSet()))
    }

    @Test
    fun masterContractKeepsApprovalAndReviewAuthorityOutsideTheModel() {
        val context = LessonAuthoringOrchestrator.masterContext(TaskType.CONTENT_REVIEW)

        assertTrue(context.contains("EDUMIN_LESSON_AUTHORING_MASTER_V1"))
        assertTrue(context.contains("لا تخلط مخرجات المهام"))
        assertTrue(context.contains("المعلم المخوّل"))
        assertTrue(context.contains("لا تعدّل الأصل"))
    }

    @Test
    fun dependencyContractKeepsConceptsAndDownstreamTasksLinkedToMap() {
        assertEquals(setOf(TaskType.OBJECTIVES), LessonAuthoringOrchestrator.dependencies(TaskType.CONCEPTS))
        assertEquals(
            setOf(TaskType.OBJECTIVES),
            LessonAuthoringOrchestrator.dependencies(TaskType.QUESTIONS)
        )
    }
}
