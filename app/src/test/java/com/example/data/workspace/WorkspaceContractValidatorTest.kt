package com.example.data.workspace

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class WorkspaceContractValidatorTest {

    @Test
    fun v3DirectImageNumberingValidatesImageOneWithoutPdfCoverConversion() {
        val bookPath = "G07/2026/SCI/P01"
        val indexRaw = """
            {
              "schemaVersion": "edu.book_index.v3",
              "gradeKey": "G07",
              "editionKey": "2026",
              "subjectKey": "SCI",
              "sourceLayout": "SINGLE_PART_FILE",
              "sourceLayoutEvidence": "غلاف الجزء الأول",
              "partKey": "P01",
              "approvalStatus": "APPROVED",
              "requiresReview": false,
              "sourceMetadata": {
                "sourceRequiresReview": false,
                "partEvidence": "تم التحقق من الغلاف"
              },
              "units": [{
                "unitKey": "unit_01",
                "title": "الوحدة الأولى",
                "partKey": "P01",
                "assignmentStatus": "assigned",
                "assignmentSource": "REVIEWER",
                "assignmentEvidence": "اعتماد المراجع",
                "lessons": [{
                  "lessonKey": "lesson_01",
                  "title": "الدرس الأول",
                  "printedPageStart": 1,
                  "printedPageEnd": 1
                }]
              }]
            }
        """.trimIndent()
        val indexSha = MessageDigest.getInstance("SHA-256")
            .digest(indexRaw.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val manifestRaw = """
            {
              "manifestVersion": "edu.book_manifest.v2",
              "gradeKey": "G07",
              "editionKey": "2026",
              "subjectKey": "SCI",
              "partKey": "P01",
              "sourceLayout": "SINGLE_PART_FILE",
              "sourceReviewStatus": "VERIFIED",
              "sourceSha256": "${"a".repeat(64)}",
              "indexSha256": "$indexSha",
              "canonicalIndexPath": "index.json",
              "canonicalIndexSha256": "$indexSha"
            }
        """.trimIndent()
        val available = setOf("$bookPath/index.json", "$bookPath/1.png")
        val hashes = mapOf("$bookPath/index.json" to indexSha)

        val valid = WorkspaceContractValidator.validate(
            indexRaw = indexRaw,
            manifestRaw = manifestRaw,
            expectedGrade = "G07",
            expectedSubject = "SCI",
            bookRelativePath = bookPath,
            availableRelativePaths = available,
            availableIndexSha256 = hashes,
            expectedEdition = "2026"
        )
        assertTrue(valid.errors.toString(), valid.isValid)

        val missingImage = WorkspaceContractValidator.validate(
            indexRaw = indexRaw,
            manifestRaw = manifestRaw,
            expectedGrade = "G07",
            expectedSubject = "SCI",
            bookRelativePath = bookPath,
            availableRelativePaths = setOf("$bookPath/index.json", "$bookPath/cover.png"),
            availableIndexSha256 = hashes,
            expectedEdition = "2026"
        )
        assertFalse(missingImage.isValid)
        assertTrue(missingImage.errors.any { it.contains("$bookPath/1.png") })
    }

    @Test
    fun unresolvedProposalIsNotPromotedFromLessonPath() {
        val unit = Json.parseToJsonElement(
            """{"partKey":"unknown","proposedPartKey":"P01","assignmentStatus":"need_review","lessons":[{"sliceFile":{"workspaceUri":"workspace/G04/SCI/P01/units/unit_01/lesson_01.pdf"}}]}"""
        ).jsonObject

        assertEquals("", WorkspaceContractValidator.resolveUnitPartKey(unit))
    }

    @Test
    fun explicitPartAssignmentIsPreservedEvenWhenReviewIsRequired() {
        val unit = Json.parseToJsonElement(
            """{"partKey":"P02","proposedPartKey":"P01","assignmentStatus":"need_review"}"""
        ).jsonObject

        assertEquals("P02", WorkspaceContractValidator.resolveUnitPartKey(unit))
    }

    @Test
    fun lessonPathCanProvideFallbackOnlyWhenAssignmentIsNotProvisional() {
        val unit = Json.parseToJsonElement(
            """{"partKey":"unknown","assignmentStatus":"assigned","lessons":[{"sliceFile":{"workspaceUri":"workspace/G04/SCI/P01/units/unit_01/lesson_01.pdf"}}]}"""
        ).jsonObject

        assertEquals("P01", WorkspaceContractValidator.resolveUnitPartKey(unit))
    }
}
