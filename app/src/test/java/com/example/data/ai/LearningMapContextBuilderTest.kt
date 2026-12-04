package com.example.data.ai

import com.example.model.TaskType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LearningMapContextBuilderTest {
    @Test
    fun conceptsReceiveObjectiveContextButNotConceptContext() {
        val result = LearningMapContextBuilder.build(
            task = TaskType.CONCEPTS,
            objectiveContext = """{"objectiveKey":"OBJ-01"}""",
            conceptContext = """{"conceptKey":"CON-01"}"""
        )

        assertTrue(result.contains("OBJ-01"))
        assertFalse(result.contains("CON-01"))
    }

    @Test
    fun downstreamLessonContentReceivesBothAvailableMaps() {
        val result = LearningMapContextBuilder.build(
            task = TaskType.EXPLANATION,
            objectiveContext = """{"objectiveKey":"OBJ-01"}""",
            conceptContext = """{"conceptKey":"CON-01"}"""
        )

        assertTrue(result.contains("OBJ-01"))
        assertTrue(result.contains("CON-01"))
    }

    @Test
    fun contentReviewReceivesBothMapsForIndependentCrossChecking() {
        val result = LearningMapContextBuilder.build(
            task = TaskType.CONTENT_REVIEW,
            objectiveContext = """{"objectiveKey":"OBJ-01"}""",
            conceptContext = """{"conceptKey":"CON-01"}"""
        )

        assertTrue(result.contains("OBJ-01"))
        assertTrue(result.contains("CON-01"))
    }

    @Test
    fun questionGenerationReceivesApprovedConceptKeysAndExplicitMappingRules() {
        val result = LearningMapContextBuilder.build(
            task = TaskType.QUESTIONS,
            objectiveContext = """{"objectiveKey":"OBJ-01"}""",
            conceptContext = """- conceptKey: fractions
  title: الكسور
  stableId (application-owned): concept-ws-fractions"""
        )

        assertTrue(result.contains("OBJ-01"))
        assertTrue(result.contains("conceptKey: fractions"))
        assertTrue(result.contains("conceptKeys"))
        assertTrue(result.contains("لا تُخرج conceptId"))
        assertTrue(
            QuestionResponseContract.schemaFor(
                listOf(com.example.model.QuestionType.MCQ.id),
                com.example.model.QuestionDifficulty.MEDIUM.id
            ).contains("conceptKeys")
        )
    }

    @Test
    fun unrelatedTasksDoNotReceiveLearningMapContext() {
        val result = LearningMapContextBuilder.build(
            task = TaskType.LESSON_TEXT,
            objectiveContext = """{"objectiveKey":"OBJ-01"}""",
            conceptContext = """{"conceptKey":"CON-01"}"""
        )

        assertTrue(result.isEmpty())
    }
}
