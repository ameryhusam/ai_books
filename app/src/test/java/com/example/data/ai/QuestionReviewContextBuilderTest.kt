package com.example.data.ai

import com.example.model.LessonRef
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionReviewContextBuilderTest {
    private val lesson = LessonRef(
        grade = "G04",
        bookKey = "book-1",
        bookTitle = "كتاب الرياضيات",
        subjectKey = "MATH",
        unitKey = "unit-1",
        unitTitle = "الوحدة الأولى",
        lessonKey = "lesson-1",
        title = "الكسور",
        rootPath = "/workspace"
    )

    @Test
    fun includesOnlySameLessonQuestionsWithStableIdsAndDecisionContext() {
        val matching = question("q-2", "ما قيمة نصف الواحد؟")
        val otherLesson = question("q-other", "سؤال من درس آخر").copy(lessonKey = "lesson-2")

        val context = QuestionReviewContextBuilder.build(listOf(otherLesson, matching), lesson)

        assertTrue(context.contains("id=q-2"))
        assertTrue(context.contains("draft-question-NNN"))
        assertTrue(context.contains("قرار الدمج أو الإبقاء للمعلم"))
        assertFalse(context.contains("q-other"))
    }

    @Test
    fun returnsEmptyContextWhenLessonHasNoExistingQuestions() {
        assertTrue(QuestionReviewContextBuilder.build(emptyList(), lesson).isEmpty())
    }

    private fun question(id: String, prompt: String) = QuestionItem(
        id = id,
        workspaceId = "ws-1",
        gradeKey = "G04",
        bookKey = "book-1",
        unitKey = "unit-1",
        lessonKey = "lesson-1",
        lessonTitle = "الكسور",
        type = QuestionType.MCQ,
        prompt = prompt,
        options = listOf("نصف", "ربع"),
        correctAnswer = "نصف",
        rationale = "تفسير",
        difficulty = QuestionDifficulty.EASY,
        sourcePages = "2",
        fingerprint = "",
        reviewed = true,
        createdAt = "2026-12-03T00:00:00Z",
        conceptTag = "الكسر",
        sourceType = QuestionSourceType.AI_GENERATED
    )
}
