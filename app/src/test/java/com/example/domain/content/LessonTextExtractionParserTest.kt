package com.example.domain.content

import com.example.model.LessonTextExtractionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonTextExtractionParserTest {

    @Test
    fun parseStructuredAcceptsValidJsonAndCombinesTitleAndSections() {
        val raw = """
            {
              "title": "دورة الماء في الطبيعة",
              "sourcePages": "12-14",
              "extractionStatus": "COMPLETE",
              "sections": [
                {"heading": "التبخر", "body": "يتحول الماء السائل إلى بخار ماء بفعل الحرارة."},
                {"heading": "التكاثف", "body": "يبرد البخار في طبقات الجو العليا فيكوّن السحب."}
              ],
              "missingPages": [],
              "warnings": []
            }
        """.trimIndent()

        val parsed = LessonTextExtractionParser.parseStructured(raw)
        assertTrue(parsed.isValidJson)
        assertTrue(parsed.isApprovedReady)
        assertEquals(LessonTextExtractionStatus.COMPLETE, parsed.extractionStatus)
        assertEquals("دورة الماء في الطبيعة", parsed.title)
        assertEquals("12-14", parsed.sourcePages)
        assertEquals(2, parsed.sections.size)
        assertTrue(parsed.combinedText.contains("## التبخر"))
        assertTrue(parsed.combinedText.contains("## التكاثف"))
    }

    @Test
    fun parseStructuredStripsMarkdownCodeFenceAndTracksPartialMissingPages() {
        val raw = """
            ```json
            {
              "title": "الكسور العشرية",
              "sourcePages": "20-23",
              "extractionStatus": "COMPLETE",
              "sections": [
                {"heading": "مفهوم الكسر العشري", "body": "الكسر العشري يمثل جزءاً من عشرة أو مئة."}
              ],
              "missingPages": ["22"],
              "warnings": ["الصفحة 22 غير واضحة"]
            }
            ```
        """.trimIndent()

        val parsed = LessonTextExtractionParser.parseStructured(raw)
        assertTrue(parsed.isValidJson)
        assertTrue(parsed.isApprovedReady)
        assertEquals(LessonTextExtractionStatus.PARTIAL, parsed.extractionStatus)
        assertEquals(listOf("22"), parsed.missingPages)
        assertTrue(parsed.warnings.any { it.contains("22") })
    }

    @Test
    fun parseStructuredRejectsMalformedAndEmptyResponses() {
        val malformed = LessonTextExtractionParser.parseStructured("هذا نص حر غير مطابق لـ JSON")
        assertFalse(malformed.isValidJson)
        assertFalse(malformed.isApprovedReady)
        assertEquals(LessonTextExtractionStatus.FAILED, malformed.extractionStatus)
        assertTrue(malformed.validationErrors.isNotEmpty())

        val emptyJson = LessonTextExtractionParser.parseStructured("""{"title":"عنوان فقط","sections":[]}""")
        assertTrue(emptyJson.isValidJson)
        assertFalse(emptyJson.isApprovedReady)
        assertEquals(LessonTextExtractionStatus.FAILED, emptyJson.extractionStatus)
        assertTrue(emptyJson.validationErrors.isNotEmpty())

        val blank = LessonTextExtractionParser.parseStructured("   ")
        assertFalse(blank.isValidJson)
        assertFalse(blank.isApprovedReady)
        assertTrue(blank.validationErrors.isNotEmpty())
    }

    @Test
    fun splitAndReassembleChunksPreservesFullLongLessonWithoutTruncation() {
        val sectionBody = "هذه فقرة تعليمية مفصلة تشرح مفهوم الكسور المتكافئة مع أمثلة عملية للطالب. ".repeat(18)
        val longText = (1..40).joinToString("\n\n") { idx ->
            "## القسم رقم $idx\n$sectionBody"
        }
        val chunks = LessonTextExtractionParser.splitIntoChunks(
            workspaceId = "ws-1",
            bookKey = "MATH",
            unitKey = "u1",
            lessonKey = "l1",
            content = longText,
            maxCharsPerChunk = 1_500
        )
        assertTrue("Expected multiple chunks for long text", chunks.size > 5)
        chunks.forEachIndexed { idx, chunk ->
            assertEquals(idx, chunk.chunkIndex)
            assertTrue(chunk.content.length <= 1_500)
            assertEquals(64, chunk.contentHash.length)
        }
        val reassembled = LessonTextExtractionParser.reassembleChunks(chunks.reversed())
        assertEquals(longText.trim(), reassembled)
    }

    @Test
    fun resolveGenerationSourcePrefersSavedDbTextAndRespectsForceReextract() {
        val downstreamFromSaved = LessonTextExtractionParser.resolveGenerationSource(
            isLessonTextExtractionTask = false,
            forceReextractFromImages = false,
            storedLessonText = "نص الدرس المحفوظ بالكامل في قاعدة البيانات",
            storedExtractionStatus = LessonTextExtractionStatus.PARTIAL,
            storedMissingPages = listOf("15"),
            userSuppliedSourceText = "",
            userWantsMediaAttachment = true,
            hasWorkspacePageRange = true
        )
        assertEquals(GenerationSourceKind.SAVED_LESSON_TEXT, downstreamFromSaved.kind)
        assertTrue(downstreamFromSaved.usedSavedText)
        assertFalse(downstreamFromSaved.shouldAttachWorkspaceMedia)
        assertTrue(downstreamFromSaved.warnings.any { it.contains("15") })

        val reextractFromImages = LessonTextExtractionParser.resolveGenerationSource(
            isLessonTextExtractionTask = true,
            forceReextractFromImages = true,
            storedLessonText = "نص قديم",
            storedExtractionStatus = LessonTextExtractionStatus.COMPLETE,
            storedMissingPages = emptyList(),
            userSuppliedSourceText = "نص قديم يدوي",
            userWantsMediaAttachment = false,
            hasWorkspacePageRange = true
        )
        assertEquals(GenerationSourceKind.WORKSPACE_IMAGES, reextractFromImages.kind)
        assertFalse(reextractFromImages.usedSavedText)
        assertTrue(reextractFromImages.shouldAttachWorkspaceMedia)
        assertEquals("", reextractFromImages.effectiveSourceText)

        val missing = LessonTextExtractionParser.resolveGenerationSource(
            isLessonTextExtractionTask = false,
            forceReextractFromImages = false,
            storedLessonText = "",
            storedExtractionStatus = null,
            storedMissingPages = emptyList(),
            userSuppliedSourceText = "",
            userWantsMediaAttachment = true,
            hasWorkspacePageRange = false
        )
        assertEquals(GenerationSourceKind.MISSING, missing.kind)
        assertFalse(missing.shouldAttachWorkspaceMedia)
    }
}
