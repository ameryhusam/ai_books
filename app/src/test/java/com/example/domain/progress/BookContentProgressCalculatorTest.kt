package com.example.domain.progress

import com.example.model.BookContentReadinessStatus
import com.example.model.BookRef
import com.example.model.DraftRecord
import com.example.model.DraftStatus
import com.example.model.ImportedWorkspace
import com.example.model.LessonRef
import com.example.model.LessonTextRecord
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import com.example.model.TaskType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookContentProgressCalculatorTest {

    @Test
    fun computesAdminAuthoringReadinessDistinctFromStudentProgress() {
        val book = BookRef(
            bookKey = "MATH",
            title = "الرياضيات",
            subjectKey = "MATH",
            relativePath = "books/MATH",
            lessonsCount = 2
        )
        val lesson1 = LessonRef(
            grade = "G06",
            rootPath = "/ws",
            bookKey = "MATH",
            bookTitle = "الرياضيات",
            subjectKey = "MATH",
            unitKey = "unit_01",
            unitTitle = "الأعداد",
            lessonKey = "lesson_01",
            title = "الكسور",
            pdfPath = "/ws/l1.pdf",
            workspaceId = "ws-1"
        )
        val lesson2 = lesson1.copy(
            lessonKey = "lesson_02",
            title = "النسب",
            pdfPath = null
        )
        val workspace = ImportedWorkspace(
            workspaceId = "ws-1",
            gradeKey = "G06",
            rootPath = "/ws",
            title = "الصف السادس",
            books = listOf(book),
            lessons = listOf(lesson1, lesson2),
            filesCount = 2,
            warnings = emptyList()
        )
        val drafts = listOf(
            DraftRecord(
                id = "d1",
                workspaceId = "ws-1",
                grade = "G06",
                bookKey = "MATH",
                unitKey = "unit_01",
                lessonKey = "lesson_01",
                task = TaskType.EXPLANATION,
                title = "شرح",
                provider = "gemini",
                model = "gemini-3.5-flash",
                createdAt = "2026-01-01T00:00:00Z",
                content = "محتوى الشرح",
                status = DraftStatus.APPROVED.id
            ),
            DraftRecord(
                id = "d2",
                workspaceId = "ws-1",
                grade = "G06",
                bookKey = "MATH",
                unitKey = "unit_01",
                lessonKey = "lesson_01",
                task = TaskType.INTERACTIVE_LESSON,
                title = "تفاعلي",
                provider = "gemini",
                model = "gemini-3.5-flash",
                createdAt = "2026-01-01T00:00:00Z",
                content = "{}",
                status = DraftStatus.APPROVED.id
            )
        )
        val questions = listOf(
            QuestionItem(
                id = "qb-1",
                workspaceId = "ws-1",
                gradeKey = "G06",
                bookKey = "MATH",
                unitKey = "unit_01",
                lessonKey = "lesson_01",
                lessonTitle = "الكسور",
                type = QuestionType.MCQ,
                prompt = "سؤال كتاب",
                options = listOf("أ", "ب"),
                correctAnswer = "أ",
                rationale = "",
                difficulty = QuestionDifficulty.MEDIUM,
                reviewed = true,
                sourceType = QuestionSourceType.BOOK_EXTRACTED
            ),
            QuestionItem(
                id = "qai-1",
                workspaceId = "ws-1",
                gradeKey = "G06",
                bookKey = "MATH",
                unitKey = "unit_01",
                lessonKey = "lesson_01",
                lessonTitle = "الكسور",
                type = QuestionType.MCQ,
                prompt = "سؤال ذكاء صناعي",
                options = listOf("أ", "ب"),
                correctAnswer = "أ",
                rationale = "",
                difficulty = QuestionDifficulty.MEDIUM,
                reviewed = true,
                sourceType = QuestionSourceType.AI_GENERATED
            )
        )
        val lessonTexts = listOf(
            LessonTextRecord(
                workspaceId = "ws-1",
                gradeKey = "G06",
                bookKey = "MATH",
                unitKey = "unit_01",
                lessonKey = "lesson_01",
                lessonTitle = "الكسور",
                content = "نص الدرس"
            )
        )

        val readinessMap = BookContentProgressCalculator.computeLessonReadinessMap(
            workspace = workspace,
            drafts = drafts,
            questions = questions,
            packages = emptyList(),
            lessonTexts = lessonTexts
        )
        val l1Readiness = readinessMap[Triple("MATH", "unit_01", "lesson_01")]!!
        val l2Readiness = readinessMap[Triple("MATH", "unit_01", "lesson_02")]!!
        assertEquals(100, l1Readiness.readinessPercent)
        assertEquals(0, l2Readiness.readinessPercent)

        val summary = BookContentProgressCalculator.computeBookSummaries(
            workspace = workspace,
            drafts = drafts,
            questions = questions,
            packages = emptyList(),
            lessonTexts = lessonTexts
        ).single()
        assertEquals(2, summary.totalLessons)
        assertEquals(1, summary.lessonsWithTextCount)
        assertEquals(1, summary.lessonsWithApprovedExplanationCount)
        assertEquals(1, summary.lessonsWithInteractiveLessonCount)
        assertEquals(1, summary.lessonsWithBookQuestionsCount)
        assertEquals(1, summary.lessonsWithAiQuestionsCount)
        assertEquals(50, summary.readinessPercent)
        assertEquals(BookContentReadinessStatus.IN_PROGRESS, summary.status)
        assertTrue(summary.reviewedBookQuestionsCount == 1 && summary.reviewedAiQuestionsCount == 1)
    }
}
