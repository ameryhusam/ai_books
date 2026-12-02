package com.example.data.workspace

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BookEntity
import com.example.data.local.LessonEntity
import com.example.data.local.StudyDayEntity
import com.example.data.local.WorkspaceEntity
import com.example.data.local.WorkspaceUnitEntity
import com.example.model.BookRef
import com.example.model.ImportedWorkspace
import com.example.model.LessonRef
import com.example.model.LearnerProfile
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WorkspaceRoomZipRoundTripTest {
    @Test
    fun exportedRoomImageWorkspaceCanBeStagedAndImportedWithItsCatalogAndImages() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = File(context.cacheDir, "room-zip-roundtrip-${System.nanoTime()}").apply { mkdirs() }
        var importedRoot: File? = null
        try {
            val workspaceId = "ws-roundtrip"
            val grade = "G07"
            val bookPath = "G07/2026/SCI/P01"
            val bookKey = "G07|2026|SCI|BASE|P01"
            val bookDir = File(root, bookPath).apply { mkdirs() }
            listOf("cover.png", "1.png", "2.png").forEachIndexed { index, name ->
                val bitmap = Bitmap.createBitmap(16 + index, 20 + index, Bitmap.Config.ARGB_8888)
                try {
                    FileOutputStream(File(bookDir, name)).use { output ->
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                    }
                } finally {
                    bitmap.recycle()
                }
            }

            val workspaceEntity = WorkspaceEntity(
                workspaceId = workspaceId,
                gradeKey = grade,
                rootPath = root.absolutePath,
                title = "الصف السابع",
                filesCount = 3,
                warningsJson = "[]",
                importedAt = 1234L
            )
            val bookEntity = BookEntity(
                workspaceId = workspaceId,
                bookKey = bookKey,
                editionKey = "2026",
                title = "العلوم",
                subjectKey = "SCI",
                componentKey = null,
                relativePath = bookPath,
                lessonsCount = 1,
                coverPath = File(bookDir, "cover.png").absolutePath,
                partKey = "P01",
                offset = 1,
                approvalStatus = "APPROVED",
                requiresReview = false,
                schemaVersion = "edu.book_index.v3",
                sourceLayout = "SINGLE_PART_FILE",
                totalPdfPages = 3,
                sourceFileName = "science-source.pdf",
                sourceSha256 = "a".repeat(64),
                sourceReviewStatus = "VERIFIED"
            )
            val unitEntity = WorkspaceUnitEntity(
                workspaceId = workspaceId,
                bookKey = bookKey,
                unitKey = "unit_01",
                title = "الوحدة الأولى",
                partKey = "P01",
                sortOrder = 0,
                sourceIndexPath = "",
                proposedPartKey = null,
                assignmentStatus = "assigned",
                assignmentSource = "REVIEWER",
                assignmentEvidence = "مراجعة المسؤول"
            )
            val lessonEntity = LessonEntity(
                workspaceId = workspaceId,
                grade = grade,
                rootPath = root.absolutePath,
                bookKey = bookKey,
                bookTitle = "العلوم",
                subjectKey = "SCI",
                componentKey = null,
                unitKey = "unit_01",
                unitTitle = "الوحدة الأولى",
                lessonKey = "lesson_01",
                title = "الدرس الأول",
                partKey = "P01",
                pageRange = "1–2",
                printedPageRange = "1–2",
                printedPageStart = 1,
                printedPageEnd = 2,
                pdfPageStart = null,
                pdfPageEnd = null,
                sortOrder = 0
            )
            val workspace = ImportedWorkspace(
                workspaceId = workspaceId,
                gradeKey = grade,
                rootPath = root.absolutePath,
                title = "الصف السابع",
                books = listOf(
                    BookRef(
                        bookKey = bookKey,
                        title = "العلوم",
                        subjectKey = "SCI",
                        relativePath = bookPath,
                        lessonsCount = 1,
                        coverPath = File(bookDir, "cover.png").absolutePath,
                        schemaVersion = "edu.book_index.v3",
                        sourceLayout = "SINGLE_PART_FILE",
                        partKey = "P01",
                        totalPdfPages = 3,
                        sourceFileName = "science-source.pdf",
                        sourceSha256 = "a".repeat(64),
                        approvalStatus = "APPROVED",
                        requiresReview = false,
                        sourceReviewStatus = "VERIFIED",
                        editionKey = "2026"
                    )
                ),
                lessons = listOf(
                    LessonRef(
                        grade = grade,
                        rootPath = root.absolutePath,
                        bookKey = bookKey,
                        bookTitle = "العلوم",
                        subjectKey = "SCI",
                        unitKey = "unit_01",
                        unitTitle = "الوحدة الأولى",
                        lessonKey = "lesson_01",
                        title = "الدرس الأول",
                        partKey = "P01",
                        printedPageStart = 1,
                        printedPageEnd = 2
                    )
                ),
                filesCount = 3,
                warnings = emptyList()
            )
            val backup = WorkspaceExporter.serializeFullBackup(
                workspaceId = workspaceId,
                drafts = emptyList(),
                questions = emptyList(),
                assessments = emptyList(),
                attempts = emptyList(),
                progress = emptyList(),
                notes = emptyList(),
                studyDays = emptyList<StudyDayEntity>(),
                templates = emptyList(),
                learnerProfiles = listOf(LearnerProfile.DEFAULT),
                workspace = workspaceEntity,
                books = listOf(bookEntity),
                units = listOf(unitEntity),
                lessons = listOf(lessonEntity),
                backupScope = "WORKSPACE"
            )
            val archiveBytes = ByteArrayOutputStream().use { output ->
                WorkspaceExporter.exportRoomWorkspaceZip(output, workspace, context, backup)
                output.toByteArray()
            }

            val importer = WorkspaceImporter(context)
            val preview = importer.inspectZipFromStream(archiveBytes.inputStream())
            assertEquals(listOf(grade), preview.grades.map { it.gradeKey })
            val imported = importer.commitStagedGrades(preview, listOf(grade)).single()
            importedRoot = File(imported.rootPath)
            assertEquals(bookKey, imported.books.single().bookKey)
            assertEquals("edu.book_index.v3", imported.books.single().schemaVersion)
            assertEquals(1, imported.lessons.size)
            assertEquals(1, imported.lessons.single().printedPageStart)
            assertEquals(2, imported.lessons.single().printedPageEnd)
            assertTrue(File(importedRoot, "$bookPath/cover.png").isFile)
            assertTrue(File(importedRoot, "$bookPath/1.png").isFile)
            assertTrue(File(importedRoot, "$bookPath/2.png").isFile)
        } finally {
            importedRoot?.deleteRecursively()
            root.deleteRecursively()
        }
    }
}
