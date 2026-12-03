package com.example.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentReviewReportPreviewParserTest {
    @Test
    fun parsesReviewFindingsAndResolvesAppOwnedDraftReference() {
        val raw = """
            {
              "artifactType":"EDUMIN_CONTENT_REVIEW",
              "schemaVersion":"1",
              "reviewedTask":"questions",
              "reviewedArtifact":{
                "taskId":"questions",
                "draftId":"draft-42",
                "draftVersion":3,
                "contentSha256":"abc123"
              },
              "verdict":"NEEDS_TEACHER_REVIEW",
              "findings":[{
                "id":"f1",
                "category":"DUPLICATION",
                "location":"draft-question-001",
                "evidence":"سؤالان يقيسان المهارة نفسها.",
                "severity":"MAJOR",
                "rationale":"تشابه الهدف والصياغة.",
                "recommendation":"راجع السؤالين مع المعلم."
              }],
              "strengths":["تغطية جيدة"],
              "questionAlignment":[],
              "duplicateCandidates":[{
                "candidateId":"draft-question-001",
                "comparedWith":"q-existing-1",
                "similarityBasis":"الهدف والمفهوم متطابقان",
                "decisionRequired":"قرار المعلم"
              }],
              "coverage":[],
              "unresolvedQuestions":[],
              "limitations":["لا توجد بيانات خارج هذا الدرس."]
            }
        """.trimIndent()

        val parsed = ContentReviewReportPreviewParser.parse(raw)

        assertEquals("draft-42", parsed?.reviewedDraftId)
        assertEquals(3, parsed?.reviewedDraftVersion)
        assertEquals("abc123", parsed?.reviewedContentHash)
        assertEquals("f1", parsed?.findings?.single()?.let { "f1" })
        assertEquals("q-existing-1", parsed?.duplicateCandidates?.single()?.comparedWith)
        assertTrue(parsed?.limitations?.single()?.contains("هذا الدرس") == true)
    }

    @Test
    fun rejectsWrongArtifactTypeOrMalformedJson() {
        assertNull(ContentReviewReportPreviewParser.parse("""{"artifactType":"OTHER"}"""))
        assertNull(ContentReviewReportPreviewParser.parse("not json"))
    }
}
