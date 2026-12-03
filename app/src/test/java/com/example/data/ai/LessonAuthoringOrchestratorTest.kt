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
        assertTrue(plan.indexOf(TaskType.CONCEPTS) < plan.indexOf(TaskType.SOURCE_QUESTIONS))
        assertTrue(plan.indexOf(TaskType.SOURCE_QUESTIONS) < plan.indexOf(TaskType.EXPLANATION))
        assertTrue(plan.indexOf(TaskType.EXPLANATION) < plan.indexOf(TaskType.QUESTIONS))
        assertTrue(plan.indexOf(TaskType.QUESTIONS) < plan.indexOf(TaskType.INTERACTIVE_LESSON))
    }

    @Test
    fun questionBankPlanAddsOnlyMissingPrerequisites() {
        assertEquals(
            listOf(TaskType.LESSON_TEXT, TaskType.OBJECTIVES, TaskType.CONCEPTS, TaskType.QUESTIONS),
            LessonAuthoringOrchestrator.questionBankPlan(
                hasStoredLessonText = false,
                hasObjectiveDraft = false,
                hasConceptDraft = false
            )
        )
        assertEquals(
            listOf(TaskType.QUESTIONS),
            LessonAuthoringOrchestrator.questionBankPlan(
                hasStoredLessonText = true,
                hasObjectiveDraft = true,
                hasConceptDraft = true
            )
        )
    }

    @Test
    fun dependencyContractKeepsConceptsAndDownstreamTasksLinkedToMap() {
        assertEquals(setOf(TaskType.OBJECTIVES), LessonAuthoringOrchestrator.dependencies(TaskType.CONCEPTS))
        assertEquals(
            setOf(TaskType.OBJECTIVES, TaskType.CONCEPTS),
            LessonAuthoringOrchestrator.dependencies(TaskType.QUESTIONS)
        )
    }
}
