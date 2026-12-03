package com.example.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LearningMapParserTest {

    @Test
    fun parsesMeasurableObjectivesWithEvidence() {
        val objectives = LearningMapParser.parseObjectives(
            """{"objectives":[{"key":"identify_main_idea","title":"يحدد الفكرة الرئيسة","description":"تمييز الفكرة الرئيسة","performanceIndicator":"يحدد الفكرة ويبررها","cognitiveLevel":"فهم","sourceEvidence":"نص الفقرة","priority":"CORE"}]}"""
        )
        assertEquals("identify_main_idea", objectives.single().key)
        assertEquals("CORE", objectives.single().priority)
    }

    @Test
    fun rejectsObjectivesWithoutSourceEvidence() {
        assertThrows(IllegalArgumentException::class.java) {
            LearningMapParser.parseObjectives(
                """{"objectives":[{"key":"goal","title":"هدف","performanceIndicator":"أداء","cognitiveLevel":"فهم","sourceEvidence":"","priority":"CORE"}]}"""
            )
        }
    }

    @Test
    fun rejectsDuplicateObjectiveKeys() {
        assertThrows(IllegalArgumentException::class.java) {
            LearningMapParser.parseObjectives(
                """{"objectives":[{"key":"goal","title":"هدف 1","performanceIndicator":"أداء","cognitiveLevel":"فهم","sourceEvidence":"دليل"},{"key":"goal","title":"هدف 2","performanceIndicator":"أداء","cognitiveLevel":"فهم","sourceEvidence":"دليل"}]}"""
            )
        }
    }

    @Test
    fun parsesConceptsWithManyToManyObjectiveKeys() {
        val concepts = LearningMapParser.parseConcepts(
            """{"concepts":[{"key":"multiplication","title":"الضرب","description":"جمع متكرر","sourceEvidence":"7 × 8","objectiveKeys":["identify","apply"]}]}"""
        )
        assertEquals(listOf("identify", "apply"), concepts.single().objectiveKeys)
    }

    @Test
    fun rejectsConceptsWithoutObjectiveLinks() {
        assertThrows(IllegalArgumentException::class.java) {
            LearningMapParser.parseConcepts(
                """{"concepts":[{"key":"multiplication","title":"الضرب","description":"جمع متكرر","sourceEvidence":"7 × 8","objectiveKeys":[]}]}"""
            )
        }
    }
}
