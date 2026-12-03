package com.example.data.repository

import com.example.model.TaskType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ContentReviewReportLinkerTest {
    @Test
    fun attachesAppOwnedDraftIdentityVersionAndExactContentHash() {
        val reviewedContent = """{"title":"lesson draft","sections":[{"id":"s1"}]}"""
        val report = """{"artifactType":"EDUMIN_CONTENT_REVIEW","schemaVersion":"1","reviewedTask":"explanation"}"""

        val linked = Json.parseToJsonElement(
            ContentReviewReportLinker.attachTarget(
                reportJson = report,
                reviewedTask = TaskType.EXPLANATION,
                reviewedDraftId = "draft-123",
                reviewedDraftVersion = 4,
                reviewedContent = reviewedContent
            )
        ).jsonObject

        val target = linked.getValue("reviewedArtifact").jsonObject
        assertEquals("explanation", target.getValue("taskId").jsonPrimitive.content)
        assertEquals("draft-123", target.getValue("draftId").jsonPrimitive.content)
        assertEquals("4", target.getValue("draftVersion").jsonPrimitive.content)
        assertEquals(ContentReviewReportLinker.contentSha256(reviewedContent), target.getValue("contentSha256").jsonPrimitive.content)
    }

    @Test
    fun unsavedReviewedContentHasExplicitEmptyDraftReference() {
        val linked = Json.parseToJsonElement(
            ContentReviewReportLinker.attachTarget(
                reportJson = """{"artifactType":"EDUMIN_CONTENT_REVIEW","schemaVersion":"1","reviewedTask":"questions"}""",
                reviewedTask = TaskType.QUESTIONS,
                reviewedDraftId = null,
                reviewedDraftVersion = null,
                reviewedContent = "edited unsaved text"
            )
        ).jsonObject
        val target = linked.getValue("reviewedArtifact").jsonObject

        assertEquals("", target.getValue("draftId").jsonPrimitive.content)
        assertEquals("0", target.getValue("draftVersion").jsonPrimitive.content)
        assertEquals(ContentReviewReportLinker.contentSha256("edited unsaved text"), target.getValue("contentSha256").jsonPrimitive.content)
    }

    @Test
    fun rejectsNonReviewJson() {
        assertThrows(IllegalArgumentException::class.java) {
            ContentReviewReportLinker.attachTarget(
                reportJson = """{"artifactType":"OTHER","schemaVersion":"1","reviewedTask":"explanation"}""",
                reviewedTask = TaskType.EXPLANATION,
                reviewedDraftId = null,
                reviewedDraftVersion = null,
                reviewedContent = "content"
            )
        }
    }
}
