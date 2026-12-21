package com.example.data.ai

import com.example.data.repository.QuestionBankEngine
import com.example.model.LessonRef
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonPassQuizCurationContextBuilderTest {
    private val lesson = LessonRef(
        grade = "G07",
        rootPath = "/tmp/ws",
        bookKey = "SCI",
        bookTitle = "العلوم",
        subjectKey = "SCI",
        unitKey = "unit_1",
        unitTitle = "الوحدة الأولى",
        lessonKey = "lesson_1",
        title = "الحركة",
        workspaceId = "ws-1"
    )

    @Test
    fun scopesCandidatesAndSeparatesReadyFromPendingReview() {
        val bookReady = sampleQuestion(
            id = "q-book-ready",
            sourceType = QuestionSourceType.BOOK_EXTRACTED
        )
        val manualReady = sampleQuestion(
            id = "q-manual-ready",
            sourceType = QuestionSourceType.MANUAL
        )
        val unreviewed = sampleQuestion(
            id = "q-unreviewed",
            reviewed = false
        )
        val missingAnswer = sampleQuestion(
            id = "q-missing-answer",
            sourceType = QuestionSourceType.MANUAL,
            correctAnswer = ""
        )
        val otherLesson = sampleQuestion(id = "q-other-lesson").copy(lessonKey = "lesson_2")
        val checkpoint = sampleQuestion(
            id = "q-checkpoint",
            sourceType = QuestionSourceType.INTERACTIVE_CHECKPOINT
        )
        val shortAnswer = sampleQuestion(
            id = "q-short-answer",
            type = QuestionType.SHORT_ANSWER,
            options = emptyList()
        )

        val result = LessonPassQuizCurationContextBuilder.build(
            lesson = lesson,
            lessonQuestions = listOf(
                bookReady, manualReady, unreviewed, missingAnswer,
                otherLesson, checkpoint, shortAnswer
            )
        )

        assertEquals(
            setOf("question:q-book-ready", "question:q-manual-ready"),
            result.eligibleQuestionRefs
        )
        assertEquals(
            setOf("question:q-unreviewed", "question:q-missing-answer"),
            result.pendingReviewRefs
        )
        assertEquals(setOf("q-book-ready"), result.approvedBookQuestionIds)
        assertFalse(bookReady.includedInLessonPassQuiz)
        assertTrue(result.promptContext.contains("READY"))
        assertTrue(result.promptContext.contains("PENDING_REVIEW"))
        assertFalse(result.promptContext.contains("q-other-lesson"))
        assertFalse(result.promptContext.contains("q-checkpoint"))
        assertFalse(result.promptContext.contains("q-short-answer"))
    }

    @Test
    fun prefersApprovedBankRecordWhenDuplicateFingerprintExists() {
        val prompt = "ما ناتج ٢ × ٣؟"
        val fingerprint = QuestionBankEngine.computeFingerprint(prompt)
        val pendingDuplicate = sampleQuestion(
            id = "q-duplicate-pending",
            prompt = prompt,
            fingerprint = fingerprint,
            reviewed = false
        )
        val approvedDuplicate = sampleQuestion(
            id = "q-duplicate-approved",
            prompt = prompt,
            fingerprint = fingerprint,
            reviewed = true
        )

        val result = LessonPassQuizCurationContextBuilder.build(
            lesson = lesson,
            lessonQuestions = listOf(pendingDuplicate, approvedDuplicate)
        )

        assertEquals(setOf("question:q-duplicate-approved"), result.eligibleQuestionRefs)
        assertTrue(result.pendingReviewRefs.isEmpty())
    }

    @Test
    fun includesSourceAndGeneratedDraftCandidatesOnlyAsPending() {
        val sourcePrompt = "ما اسم الوحدة الأساسية لقياس الطول؟"
        val sourceDraft = """
            {
              "questions": [
                {
                  "type": "mcq",
                  "prompt": "$sourcePrompt",
                  "options": ["المتر", "الثانية"],
                  "correctAnswer": "",
                  "sourcePages": "12",
                  "classification": "القياس",
                  "sourceCategory": "self_test"
                }
              ]
            }
        """.trimIndent()
        val generatedPrompt = "أي مما يأتي يصف السرعة؟"
        val generatedDraft = """
            {
              "questions": [
                {
                  "type": "mcq",
                  "prompt": "$generatedPrompt",
                  "options": ["المسافة لكل وحدة زمن", "الكتلة لكل وحدة حجم"],
                  "correctAnswer": "المسافة لكل وحدة زمن",
                  "difficulty": "easy",
                  "sourcePages": "14"
                }
              ]
            }
        """.trimIndent()

        val sourceRef = "source:${QuestionBankEngine.computeFingerprint(sourcePrompt)}:${QuestionBankEngine.computeFingerprint("12")}"
        val generatedRef = "generated:${QuestionBankEngine.computeFingerprint(generatedPrompt)}:${QuestionBankEngine.computeFingerprint("14")}"

        val result = LessonPassQuizCurationContextBuilder.build(
            lesson = lesson,
            lessonQuestions = emptyList(),
            sourceQuestionsDraftContent = sourceDraft,
            generatedQuestionsDraftContent = generatedDraft
        )

        assertTrue(result.eligibleQuestionRefs.isEmpty())
        assertEquals(setOf(sourceRef, generatedRef), result.pendingReviewRefs)
        assertTrue(result.promptContext.contains("اختبر نفسك"))
        assertTrue(result.promptContext.contains("AI_GENERATED"))
    }

    @Test
    fun exposesGeneratedDraftRefsOnlyInPendingReviewGroup() {
        val generatedPrompt = "ما ناتج ضرب ٣ في ٤؟"
        val generatedDraft = """
            {
              "questions": [
                {
                  "type": "mcq",
                  "prompt": "$generatedPrompt",
                  "options": ["١٢", "٧"],
                  "correctAnswer": "١٢",
                  "difficulty": "easy"
                }
              ]
            }
        """.trimIndent()
        val generatedRef = "generated:${QuestionBankEngine.computeFingerprint(generatedPrompt)}:no-page"

        val result = LessonPassQuizCurationContextBuilder.build(
            lesson = lesson,
            lessonQuestions = emptyList(),
            generatedQuestionsDraftContent = generatedDraft
        )

        assertTrue(result.eligibleQuestionRefs.isEmpty())
        assertEquals(setOf(generatedRef), result.pendingReviewRefs)
    }

    @Test
    fun deduplicatesRepeatedSourcePromptsWithoutDroppingOtherCandidates() {
        val repeatedPrompt = "ما وحدة قياس الزمن؟"
        val uniquePrompt = "ما وحدة قياس الكتلة؟"
        val raw = """
            {
              "questions": [
                {
                  "type": "mcq",
                  "prompt": "$repeatedPrompt",
                  "options": ["الثانية", "المتر"],
                  "correctAnswer": "",
                  "sourcePages": "10",
                  "sourceCategory": "self_test"
                },
                {
                  "type": "mcq",
                  "prompt": "$repeatedPrompt",
                  "options": ["الثانية", "اليوم"],
                  "correctAnswer": "",
                  "sourcePages": "11",
                  "sourceCategory": "exercise"
                },
                {
                  "type": "mcq",
                  "prompt": "$uniquePrompt",
                  "options": ["الكيلوغرام", "المتر"],
                  "correctAnswer": "",
                  "sourcePages": "12",
                  "sourceCategory": "exercise"
                }
              ]
            }
        """.trimIndent()

        val repeatedRef = "source:${QuestionBankEngine.computeFingerprint(repeatedPrompt)}:${QuestionBankEngine.computeFingerprint("10")}"
        val uniqueRef = "source:${QuestionBankEngine.computeFingerprint(uniquePrompt)}:${QuestionBankEngine.computeFingerprint("12")}"

        val result = LessonPassQuizCurationContextBuilder.build(
            lesson = lesson,
            lessonQuestions = emptyList(),
            sourceQuestionsDraftContent = raw
        )

        assertEquals(setOf(repeatedRef, uniqueRef), result.pendingReviewRefs)
    }

    @Test
    fun prefersTextbookSourceCandidateWhenSameQuestionExistsInGeneratedDraft() {
        val prompt = "ما وحدة قياس القوة؟"
        val sourceDraft = """
            {
              "questions": [
                {
                  "type": "mcq",
                  "prompt": "$prompt",
                  "options": ["النيوتن", "المتر"],
                  "correctAnswer": "",
                  "sourcePages": "18",
                  "sourceCategory": "exercise"
                }
              ]
            }
        """.trimIndent()
        val generatedDraft = """
            {
              "questions": [
                {
                  "type": "mcq",
                  "prompt": "$prompt",
                  "options": ["النيوتن", "المتر"],
                  "correctAnswer": "النيوتن",
                  "difficulty": "medium",
                  "sourcePages": "18"
                }
              ]
            }
        """.trimIndent()
        val sourceRef = "source:${QuestionBankEngine.computeFingerprint(prompt)}:${QuestionBankEngine.computeFingerprint("18")}"

        val result = LessonPassQuizCurationContextBuilder.build(
            lesson = lesson,
            lessonQuestions = emptyList(),
            sourceQuestionsDraftContent = sourceDraft,
            generatedQuestionsDraftContent = generatedDraft
        )

        assertEquals(setOf(sourceRef), result.pendingReviewRefs)
        assertTrue(result.promptContext.contains("تمرين"))
    }

    @Test
    fun doesNotDuplicateExtractedQuestionAlreadyPresentInQuestionBank() {
        val prompt = "ما وحدة قياس الطول؟"
        val existing = sampleQuestion(
            id = "q-existing",
            sourceType = QuestionSourceType.BOOK_EXTRACTED,
            prompt = prompt,
            fingerprint = QuestionBankEngine.computeFingerprint(prompt),
            sourcePages = "12"
        )
        val sourceDraft = """
            {
              "questions": [
                {
                  "type": "mcq",
                  "prompt": "$prompt",
                  "options": ["المتر", "الثانية"],
                  "correctAnswer": "المتر",
                  "sourcePages": "12",
                  "sourceCategory": "self_test"
                }
              ]
            }
        """.trimIndent()

        val result = LessonPassQuizCurationContextBuilder.build(
            lesson = lesson,
            lessonQuestions = listOf(existing),
            sourceQuestionsDraftContent = sourceDraft
        )

        assertEquals(setOf("question:q-existing"), result.eligibleQuestionRefs)
        assertTrue(result.pendingReviewRefs.isEmpty())
        assertTrue(result.promptContext.contains("اختبر نفسك"))
    }

    private fun sampleQuestion(
        id: String,
        type: QuestionType = QuestionType.MCQ,
        sourceType: QuestionSourceType = QuestionSourceType.BOOK_EXTRACTED,
        prompt: String = "سؤال $id",
        options: List<String> = listOf("أ", "ب"),
        correctAnswer: String = "أ",
        reviewed: Boolean = true,
        fingerprint: String = "fp-$id",
        sourcePages: String = "12"
    ) = QuestionItem(
        id = id,
        workspaceId = "ws-1",
        gradeKey = "G07",
        bookKey = lesson.bookKey,
        unitKey = lesson.unitKey,
        lessonKey = lesson.lessonKey,
        lessonTitle = lesson.title,
        type = type,
        prompt = prompt,
        options = options,
        correctAnswer = correctAnswer,
        rationale = "تفسير",
        difficulty = QuestionDifficulty.MEDIUM,
        sourcePages = sourcePages,
        fingerprint = fingerprint,
        reviewed = reviewed,
        createdAt = "2026-12-21T00:00:00Z",
        sourceType = sourceType
    )
}
