package com.example.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InteractiveLessonParserTest {
    private val valid = """
        {
          "schemaVersion": 1,
          "title": "الكسور",
          "objective": "فهم الكسر",
          "introduction": "نبدأ بتقسيم الكل إلى أجزاء متساوية.",
          "sections": [
            {
              "title": "مفهوم الكسر",
              "conceptTag": "الكسر",
              "explanation": "الكسر يمثل جزءاً من كل.",
              "visualType": "diagram",
              "visualDescription": "دائرة مقسمة إلى أربعة أجزاء متساوية.",
              "workedExample": "إذا أخذنا جزءاً واحداً من أربعة فالكسر هو ١/٤.",
              "checkpoint": {
                "question": "كم جزءاً يمثل ١/٤؟",
                "options": ["جزء واحد", "جزآن"],
                "answer": "جزء واحد"
              }
            }
          ],
          "keyPoints": ["المقام يحدد عدد الأجزاء المتساوية."],
          "summary": "الكسر يصف جزءاً من كل.",
          "bookQuestionIds": ["book-q-1"]
        }
    """.trimIndent()

    @Test
    fun parsesCompleteLessonAndFormatsStudyPreview() {
        val lesson = InteractiveLessonParser.parseStrictJson(valid, setOf("book-q-1"))
        assertNotNull(lesson)
        assertEquals("الكسور", lesson?.title)
        assertEquals(1, lesson?.sections?.size)
        assertEquals(listOf("book-q-1"), lesson?.bookQuestionIds)
        assertEquals("جزء واحد", lesson?.sections?.single()?.checkpointAnswer)
        val preview = InteractiveLessonParser.formatForPreview(valid)
        assertTrue(preview.contains("أهم نقاط المذاكرة"))
        assertTrue(preview.contains("ملخص الدرس"))
    }


    @Test
    fun parsesPassQuizProposalOnlyWhenReferencesBelongToTheirCandidateGroups() {
        val withProposal = valid.replace(
            "\"bookQuestionIds\": [\"book-q-1\"]",
            """
            "bookQuestionIds": ["book-q-1"],
            "lessonPassQuizProposal": {
              "recommendedQuestionRefs": ["question:q-ready"],
              "pendingReviewRefs": ["source:fp-source:page-hash", "generated:fp-generated:no-page"],
              "selectionRationale": "تغطي الأسئلة المفهوم الأساسي والتطبيق.",
              "coverageNotes": ["تغطية مفهوم الكسر"]
            }
            """.trimIndent()
        )

        val parsed = InteractiveLessonParser.parseStrictJson(
            rawText = withProposal,
            allowedBookQuestionIds = setOf("book-q-1"),
            allowedPassQuizQuestionRefs = setOf("question:q-ready"),
            allowedPendingPassQuizRefs = setOf("source:fp-source:page-hash", "generated:fp-generated:no-page"),
            requirePassQuizProposal = true
        )

        assertNotNull(parsed)
        assertEquals(
            listOf("question:q-ready"),
            parsed?.lessonPassQuizProposal?.recommendedQuestionRefs
        )
        assertEquals(
            listOf("source:fp-source:page-hash", "generated:fp-generated:no-page"),
            parsed?.lessonPassQuizProposal?.pendingReviewRefs
        )
        assertTrue(InteractiveLessonParser.formatForPreview(withProposal).contains("اقتراح أسئلة اختبار اجتياز الدرس"))
    }

    @Test
    fun rejectsHallucinatedPassQuizReferencesAndMissingRequiredProposal() {
        val withUnknownRef = valid.replace(
            "\"bookQuestionIds\": [\"book-q-1\"]",
            """
            "bookQuestionIds": ["book-q-1"],
            "lessonPassQuizProposal": {
              "recommendedQuestionRefs": ["question:not-in-pool"],
              "pendingReviewRefs": [],
              "selectionRationale": "ترشيح",
              "coverageNotes": []
            }
            """.trimIndent()
        )

        assertNull(
            InteractiveLessonParser.parseStrictJson(
                rawText = withUnknownRef,
                allowedBookQuestionIds = setOf("book-q-1"),
                allowedPassQuizQuestionRefs = setOf("question:q-ready"),
                allowedPendingPassQuizRefs = emptySet(),
                requirePassQuizProposal = true
            )
        )
        assertNull(
            InteractiveLessonParser.parseStrictJson(
                rawText = valid,
                allowedBookQuestionIds = setOf("book-q-1"),
                allowedPassQuizQuestionRefs = emptySet(),
                allowedPendingPassQuizRefs = emptySet(),
                requirePassQuizProposal = true
            )
        )
    }

    @Test
    fun rejectsVisualTypesThatHaveNoStudentRenderer() {
        val unsupportedVisual = valid.replace(
            "\"visualType\": \"diagram\"",
            "\"visualType\": \"three_d_model\""
        )
        assertNull(InteractiveLessonParser.parseStrictJson(unsupportedVisual, setOf("book-q-1")))
    }

    @Test
    fun rejectsUnknownNestedFieldsAndUnsupportedSchemaVersions() {
        val unknownSectionField = valid.replace(
            "\"explanation\": \"الكسر يمثل جزءاً من كل.\",",
            "\"explanation\": \"الكسر يمثل جزءاً من كل.\",\"untrustedScript\":\"alert(1)\","
        )
        assertNull(InteractiveLessonParser.parseStrictJson(unknownSectionField, setOf("book-q-1")))

        val unknownCheckpointField = valid.replace(
            "\"answer\": \"جزء واحد\"",
            "\"answer\": \"جزء واحد\",\"unexpected\":true"
        )
        assertNull(InteractiveLessonParser.parseStrictJson(unknownCheckpointField, setOf("book-q-1")))

        val unsupportedVersion = valid.replace("\"schemaVersion\": 1", "\"schemaVersion\": 2")
        assertNull(InteractiveLessonParser.parseStrictJson(unsupportedVersion, setOf("book-q-1")))
    }

    @Test
    fun rejectsDuplicateQuestionReferencesAndNonStringListValues() {
        val duplicateIds = valid.replace(
            "\"bookQuestionIds\": [\"book-q-1\"]",
            "\"bookQuestionIds\": [\"book-q-1\", \"book-q-1\"]"
        )
        assertNull(InteractiveLessonParser.parseStrictJson(duplicateIds, setOf("book-q-1")))

        val invalidKeyPoint = valid.replace(
            "\"keyPoints\": [\"المقام يحدد عدد الأجزاء المتساوية.\"]",
            "\"keyPoints\": [42]"
        )
        assertNull(InteractiveLessonParser.parseStrictJson(invalidKeyPoint, setOf("book-q-1")))
    }

    @Test
    fun rejectsQuestionIdsOutsideApprovedBookQuestionSet() {
        assertNull(InteractiveLessonParser.parseStrictJson(valid, setOf("another-question")))
    }

    @Test
    fun rejectsIncompleteSectionsAndInvalidCheckpointAnswers() {
        val incomplete = valid.replace("\"explanation\": \"الكسر يمثل جزءاً من كل.\",", "\"explanation\": \"\",")
        assertNull(InteractiveLessonParser.parseStrictJson(incomplete, setOf("book-q-1")))
        val invalidCheckpoint = valid.replace("\"answer\": \"جزء واحد\"", "\"answer\": \"خيار غير موجود\"")
        assertNull(InteractiveLessonParser.parseStrictJson(invalidCheckpoint, setOf("book-q-1")))
    }
}