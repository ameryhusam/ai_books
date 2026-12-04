package com.example.data.repository

import com.example.data.local.LearningObjectiveEntity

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


    @Test
    fun matchingDraftObjectiveIsPromotedToApprovedWithoutChangingItsIdentityOrCreationTime() {
        val existing = objective(reviewStatus = "DRAFT", approvedAt = null, approvedBy = null)
        val resolved = LearningObjectiveApprovalPolicy.resolve(
            existing = existing,
            candidate = objective(reviewStatus = "APPROVED", approvedAt = "new-approved-at", approvedBy = "teacher-2"),
            approvedAt = "new-approved-at",
            approvedBy = "teacher-2"
        )

        assertEquals(existing.id, resolved.id)
        assertEquals(existing.createdAt, resolved.createdAt)
        assertEquals("APPROVED", resolved.reviewStatus)
        assertEquals("new-approved-at", resolved.approvedAt)
        assertEquals("teacher-2", resolved.approvedBy)
    }

    @Test
    fun alreadyApprovedObjectiveIsPreservedOnRepeatedApproval() {
        val existing = objective(reviewStatus = "APPROVED", approvedAt = "original-approved-at", approvedBy = "teacher-1")
        val resolved = LearningObjectiveApprovalPolicy.resolve(
            existing = existing,
            candidate = objective(reviewStatus = "APPROVED", approvedAt = "later", approvedBy = "teacher-2"),
            approvedAt = "later",
            approvedBy = "teacher-2"
        )

        assertEquals(existing, resolved)
    }

    @Test
    fun objectiveWithConflictingContentCannotBeReplacedDuringApproval() {
        val existing = objective(reviewStatus = "APPROVED", approvedAt = "original", approvedBy = "teacher-1")
        val changed = objective(reviewStatus = "APPROVED", approvedAt = "later", approvedBy = "teacher-2")
            .copy(title = "عنوان مختلف")

        assertThrows(IllegalArgumentException::class.java) {
            LearningObjectiveApprovalPolicy.resolve(existing, changed, "later", "teacher-2")
        }
    }

    @Test
    fun rejectedObjectiveCannotBeSilentlyReapproved() {
        val existing = objective(reviewStatus = "REJECTED", approvedAt = null, approvedBy = null)
        assertThrows(IllegalArgumentException::class.java) {
            LearningObjectiveApprovalPolicy.resolve(
                existing,
                objective(reviewStatus = "APPROVED", approvedAt = "later", approvedBy = "teacher-2"),
                "later",
                "teacher-2"
            )
        }
    }

    private fun objective(
        reviewStatus: String,
        approvedAt: String?,
        approvedBy: String?
    ) = LearningObjectiveEntity(
        id = "objective-existing",
        workspaceId = "ws-1",
        bookKey = "book-1",
        unitKey = "unit-1",
        lessonKey = "lesson-1",
        objectiveKey = "objective-key",
        title = "يحدد الفكرة الرئيسة",
        description = "تمييز الفكرة الرئيسة",
        performanceIndicator = "يحدد الفكرة ويبررها",
        cognitiveLevel = "فهم",
        sourceEvidence = "نص الفقرة",
        priority = "CORE",
        reviewStatus = reviewStatus,
        createdAt = "original-created-at",
        approvedAt = approvedAt,
        approvedBy = approvedBy
    )

}
