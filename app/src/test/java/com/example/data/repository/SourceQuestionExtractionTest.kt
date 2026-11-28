package com.example.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.EduMiniDatabase
import com.example.model.LessonRef
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SourceQuestionExtractionTest {
    private val lesson = LessonRef(
        grade = "G06", rootPath = "/workspace", bookKey = "MATH",
        bookTitle = "الرياضيات", subjectKey = "MATH", unitKey = "unit_01",
        unitTitle = "الجبر", lessonKey = "lesson_01", title = "المعادلات", workspaceId = "ws-1"
    )

    @Test
    fun preservesVerbatimQuestionAndOptionsAndDoesNotInventAnswerOrPage() {
        val raw = """
            {
              "questions": [
                {
                  "type": "mcq",
                  "prompt": "  ما ناتج ٢ + ٣ ؟  ",
                  "options": [" ٤ ", "٥", "٦"]
                }
              ]
            }
        """.trimIndent()
        val question = QuestionBankEngine.parseSourceQuestions(raw, "ws-1", lesson).single()
        assertEquals("  ما ناتج ٢ + ٣ ؟  ", question.prompt)
        assertEquals(listOf(" ٤ ", "٥", "٦"), question.options)
        assertEquals("", question.correctAnswer)
        assertNull(question.sourcePages)
        assertEquals(QuestionType.MCQ, question.type)
        assertEquals(QuestionSourceType.BOOK_EXTRACTED, question.sourceType)
        assertFalse(question.reviewed)
        val preview = QuestionBankEngine.formatSourceQuestionsForPreview(raw, "ws-1", lesson)
        assertTrue(preview.contains(question.prompt))
        assertTrue(preview.contains("أسئلة الكتاب الأصلية المستخرجة"))
    }

    @Test
    fun keepsExplicitSourcePageAndAnswerExactlyAsProvided() {
        val raw = """
            {
              "questions": [
                {
                  "type": "short_answer",
                  "prompt": "عرّف المتغير.",
                  "correctAnswer": "رمز يمثل قيمة مجهولة.",
                  "sourcePages": "17"
                }
              ]
            }
        """.trimIndent()
        val question = QuestionBankEngine.parseSourceQuestions(raw, "ws-1", lesson).single()
        assertEquals("عرّف المتغير.", question.prompt)
        assertEquals("رمز يمثل قيمة مجهولة.", question.correctAnswer)
        assertEquals("17", question.sourcePages)
        assertEquals(QuestionSourceType.BOOK_EXTRACTED, question.sourceType)
    }

    @Test
    fun parsesAiClassificationWithoutAlteringVerbatimPromptAndPersistsThroughService() = runBlocking {
        val raw = """
            {
              "questions": [
                {
                  "type": "short_answer",
                  "prompt": "حل المعادلة س + ٤ = ٩ كما ورد في الكتاب.",
                  "classification": "حل المعادلات الخطية",
                  "sourcePages": "18"
                }
              ]
            }
        """.trimIndent()
        val parsed = QuestionBankEngine.parseSourceQuestions(raw, "ws-1", lesson)
        val question = parsed.single()
        assertEquals("حل المعادلة س + ٤ = ٩ كما ورد في الكتاب.", question.prompt)
        assertEquals("", question.correctAnswer)
        assertEquals("حل المعادلات الخطية", question.conceptTag)
        assertEquals("18", question.sourcePages)
        assertEquals(QuestionSourceType.BOOK_EXTRACTED, question.sourceType)

        val preview = QuestionBankEngine.formatSourceQuestionsForPreview(raw, "ws-1", lesson)
        assertTrue(preview.contains("**التصنيف وفق الكتاب:** حل المعادلات الخطية"))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val service = QuestionBankService(db.eduMiniDao())
            val saved = service.saveQuestionsWithConceptTags(
                workspaceId = "ws-1",
                lesson = lesson,
                parsedQuestions = parsed
            ).single()
            assertEquals("حل المعادلات الخطية", saved.conceptTag)
            assertEquals("حل المعادلة س + ٤ = ٩ كما ورد في الكتاب.", saved.prompt)
            assertEquals(QuestionSourceType.BOOK_EXTRACTED, saved.sourceType)
        } finally {
            db.close()
        }
    }

    @Test
    fun rejectsUnknownFieldsAndDuplicateSourcePrompts() {
        val unknown = """{"questions":[{"prompt":"سؤال؟","invented":"value"}]}"""
        assertThrows(IllegalArgumentException::class.java) { QuestionBankEngine.parseSourceQuestions(unknown, "ws-1", lesson) }
        val duplicate = """{"questions":[{"prompt":"سؤال؟"},{"prompt":"سؤال؟"}]}"""
        assertThrows(IllegalArgumentException::class.java) { QuestionBankEngine.parseSourceQuestions(duplicate, "ws-1", lesson) }
    }
}