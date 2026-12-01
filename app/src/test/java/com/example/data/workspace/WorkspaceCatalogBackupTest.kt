package com.example.data.workspace

import com.example.data.local.BookEntity
import com.example.data.local.LessonEntity
import com.example.data.local.WorkspaceEntity
import com.example.data.local.WorkspaceUnitEntity
import com.example.model.LearnerProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkspaceCatalogBackupTest {

    @Test
    fun fullBackupRoundTripsRoomBooksUnitsAndLessonPageRangesWithoutDevicePaths() {
        val workspace = WorkspaceEntity(
            workspaceId = "ws-1",
            gradeKey = "G07",
            rootPath = "/device/private/workspace",
            title = "الصف السابع",
            filesCount = 3,
            warningsJson = "[]",
            importedAt = 1234L
        )
        val book = BookEntity(
            workspaceId = "ws-1",
            bookKey = "G07|2026|SCI|BASE|BOTH",
            editionKey = "2026",
            title = "العلوم",
            subjectKey = "SCI",
            componentKey = null,
            relativePath = "G07/2026/SCI/BOTH",
            lessonsCount = 1,
            coverPath = "/old/device/cover.png",
            sourcePdfPath = "/old/device/book.pdf",
            partKey = "BOTH",
            offset = 1,
            approvalStatus = "APPROVED",
            requiresReview = false,
            totalPdfPages = 12,
            sourceFileName = "science.pdf",
            sourceSha256 = "a".repeat(64),
            sourceReviewStatus = "VERIFIED"
        )
        val unit = WorkspaceUnitEntity(
            workspaceId = "ws-1",
            bookKey = book.bookKey,
            unitKey = "unit_01",
            title = "الوحدة الأولى",
            partKey = "P01",
            sortOrder = 0,
            sourceIndexPath = "/old/device/index.json",
            proposedPartKey = null,
            assignmentStatus = "assigned",
            assignmentSource = "REVIEWER",
            assignmentEvidence = "تمت المراجعة"
        )
        val lesson = LessonEntity(
            workspaceId = "ws-1",
            grade = "G07",
            rootPath = "/old/device/workspace",
            bookKey = book.bookKey,
            bookTitle = book.title,
            subjectKey = "SCI",
            componentKey = null,
            unitKey = unit.unitKey,
            unitTitle = unit.title,
            lessonKey = "lesson_01",
            title = "الدرس الأول",
            partKey = "P01",
            pageRange = "2–4",
            pdfPath = "/old/device/lesson.pdf",
            sourceTextPath = "/old/device/lesson.txt",
            printedPageRange = "10–12",
            printedPageStart = 10,
            printedPageEnd = 12,
            pdfPageStart = 2,
            pdfPageEnd = 4,
            sortOrder = 0
        )

        val raw = WorkspaceExporter.serializeFullBackup(
            workspaceId = workspace.workspaceId,
            drafts = emptyList(),
            questions = emptyList(),
            assessments = emptyList(),
            attempts = emptyList(),
            progress = emptyList(),
            notes = emptyList(),
            studyDays = emptyList(),
            templates = emptyList(),
            learnerProfiles = listOf(LearnerProfile.DEFAULT),
            workspace = workspace,
            books = listOf(book),
            units = listOf(unit),
            lessons = listOf(lesson)
        )
        val restored = WorkspaceExporter.parseFullBackup(raw)

        assertEquals("G07", restored.workspaceCatalog?.gradeKey)
        assertEquals(book.bookKey, restored.books.single().bookKey)
        assertEquals("G07/2026/SCI/BOTH", restored.books.single().relativePath)
        assertEquals("P01", restored.units.single().partKey)
        assertEquals(2, restored.lessons.single().pdfPageStart)
        assertEquals(4, restored.lessons.single().pdfPageEnd)
        assertNull(restored.lessons.singleOrNull()?.let { null })
        assertFalse(raw.contains("/old/device"))
        assertFalse(raw.contains("lesson.pdf"))
        assertFalse(raw.contains("lesson.txt"))
        assertFalse(raw.contains("index.json"))
    }

    private fun assertFalse(value: Boolean) = org.junit.Assert.assertFalse(value)
}
