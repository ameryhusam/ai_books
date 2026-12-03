package com.example.data.repository

import com.example.data.ai.QuestionResponseContract
import com.example.model.LessonRef
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorAnalysisQuestionTest {
    private val lesson = LessonRef(
        grade = "G04",
        rootPath = "/workspace",
        bookKey = "MATH",
        bookTitle = "الرياضيات",
        subjectKey = "MATH",
        unitKey = "unit_01",
        unitTitle = "الضرب",
        lessonKey = "lesson_01",
        title = "حقائق الضرب",
        workspaceId = "ws-1"
    )

    @Test
    fun errorQuestionTypesArePartOfTheExistingQuestionContract() {
        assertEquals(QuestionType.FIND_ERROR, QuestionType.fromId("find_error"))
        assertEquals(QuestionType.CORRECT_ERROR, QuestionType.fromId("correct_error"))
        val schema = QuestionResponseContract.schemaFor(
            listOf(QuestionType.FIND_ERROR.id, QuestionType.CORRECT_ERROR.id)
        )
        assertTrue(schema.contains("find_error"))
        assertTrue(schema.contains("correct_error"))
    }

    @Test
    fun generatedFindErrorAndCorrectErrorQuestionsAreParsedAsDrafts() {
        val raw = """
            {
              "questions": [
                {
                  "type": "find_error",
                  "prompt": "قال طالب إن 7 × 8 = 54. حدّد الخطأ واشرحه.",
                  "options": [],
                  "correctAnswer": "الخطأ في الناتج 54؛ الناتج الصحيح 56.",
                  "difficulty": "easy",
                  "conceptTag": "حقائق الضرب",
                  "rationale": "وفق جدول الضرب، 7 × 8 = 56.",
                  "sourcePages": "12"
                },
                {
                  "type": "correct_error",
                  "prompt": "صحّح العبارة: مجموع زوايا المثلث في الهندسة الإقليدية يساوي 200 درجة.",
                  "options": [],
                  "correctAnswer": "180 درجة",
                  "difficulty": "medium",
                  "conceptTag": "زوايا المثلث",
                  "rationale": "مجموع الزوايا الداخلية للمثلث في الهندسة الإقليدية يساوي 180 درجة.",
                  "sourcePages": "24"
                }
              ]
            }
        """.trimIndent()

        val questions = QuestionBankEngine.parseGeneratedQuestions(
            rawText = raw,
            workspaceId = "ws-1",
            lesson = lesson,
            expectedCount = 2,
            selectedTypeIds = listOf(QuestionType.FIND_ERROR.id, QuestionType.CORRECT_ERROR.id)
        )

        assertEquals(
            listOf(QuestionType.FIND_ERROR, QuestionType.CORRECT_ERROR),
            questions.map { it.type }
        )
        assertTrue(questions.all { !it.reviewed })
        assertEquals("حقائق الضرب", questions.first().conceptTag)
        assertEquals("180 درجة", questions.last().correctAnswer)
    }

    @Test
    fun errorQuestionsRequireNoOptionsAndAReasonedAnswerKey() {
        val withOptions = generatedJson(
            type = "find_error",
            options = """["أ", "ب"]""",
            rationale = """"لأن الناتج الصحيح مختلف""""
        )
        assertThrows(IllegalArgumentException::class.java) {
            QuestionBankEngine.parseGeneratedQuestions(
                withOptions, "ws-1", lesson, 1, listOf("find_error")
            )
        }

        val withoutRationale = generatedJson(
            type = "correct_error",
            options = "[]",
            rationale = "\"\""
        )
        assertThrows(IllegalArgumentException::class.java) {
            QuestionBankEngine.parseGeneratedQuestions(
                withoutRationale, "ws-1", lesson, 1, listOf("correct_error")
            )
        }
    }

    @Test
    fun analyticalErrorQuestionTypesAreAlwaysHeldForTeacherReview() {
        assertTrue(QuestionGradingEngine.requiresTeacherReview(QuestionType.FIND_ERROR))
        assertTrue(QuestionGradingEngine.requiresTeacherReview(QuestionType.CORRECT_ERROR))
        assertTrue(QuestionGradingEngine.requiresTeacherReview(QuestionType.SHORT_ANSWER))
        assertTrue(QuestionGradingEngine.requiresTeacherReview(QuestionType.FILL_BLANK))
        val findError = question(QuestionType.FIND_ERROR, "الخطأ في الناتج 54 والتصحيح 56")
        val correctError = question(QuestionType.CORRECT_ERROR, "180 درجة")
        val shortAnswer = question(QuestionType.SHORT_ANSWER, "الطاقة الحركية")
        val fillBlank = question(QuestionType.FILL_BLANK, "التبخر")
        assertFalse(QuestionBankEngine.isAnswerCorrect(findError, "الخطأ في الناتج 54 والتصحيح 56"))
        assertFalse(QuestionBankEngine.isAnswerCorrect(correctError, "180 درجة"))
        assertFalse(QuestionBankEngine.isAnswerCorrect(shortAnswer, "الطاقة الحركية"))
        assertFalse(QuestionBankEngine.isAnswerCorrect(fillBlank, "التبخر"))
        val provisional = QuestionBankEngine.gradeQuiz(
            listOf(findError, correctError, shortAnswer, fillBlank),
            mapOf(
                findError.id to "الخطأ في الناتج 54",
                correctError.id to "180 درجة",
                shortAnswer.id to "الطاقة الحركية",
                fillBlank.id to "التبخر"
            )
        )
        assertEquals(0, provisional.correctCount)
        assertEquals(4, provisional.totalQuestions)
        assertEquals(0, provisional.earnedXp)
    }

    private fun generatedJson(type: String, options: String, rationale: String): String =
        """{"questions":[{"type":"$type","prompt":"سؤال تجريبي يحتوي على خطأ واحد.","options":$options,"correctAnswer":"التصحيح المتوقع","difficulty":"easy","rationale":$rationale}]}"""

    private fun question(type: QuestionType, answer: String) = QuestionItem(
        id = type.id,
        workspaceId = "ws-1",
        gradeKey = "G04",
        bookKey = "MATH",
        unitKey = "unit_01",
        lessonKey = "lesson_01",
        lessonTitle = "حقائق الضرب",
        type = type,
        prompt = "سؤال تجريبي",
        options = emptyList(),
        correctAnswer = answer,
        rationale = "التفسير",
        difficulty = QuestionDifficulty.EASY
    )
}
