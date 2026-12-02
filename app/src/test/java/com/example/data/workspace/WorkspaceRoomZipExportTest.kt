package com.example.data.workspace

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.example.model.BookRef
import com.example.model.ImportedWorkspace
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WorkspaceRoomZipExportTest {
    @Test
    fun roomWorkspaceZipIncludesCanonicalPageImagesAndBackupButExcludesSourcePdfAndDevicePaths() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = File(context.cacheDir, "room-workspace-export-${System.nanoTime()}").apply { mkdirs() }
        try {
            val bookPath = "G07/2026/SCI/P01"
            val bookDir = File(root, bookPath).apply { mkdirs() }
            listOf("cover.png", "1.png", "2.png").forEachIndexed { index, name ->
                val bitmap = Bitmap.createBitmap(12 + index, 18 + index, Bitmap.Config.ARGB_8888)
                try {
                    FileOutputStream(File(bookDir, name)).use { output ->
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                    }
                } finally {
                    bitmap.recycle()
                }
            }
            File(bookDir, "source.pdf").writeBytes("%PDF-source".toByteArray())
            val workspace = ImportedWorkspace(
                workspaceId = "ws-export",
                gradeKey = "G07",
                rootPath = root.absolutePath,
                title = "Grade 7",
                books = listOf(
                    BookRef(
                        bookKey = "G07|2026|SCI|BASE|P01",
                        title = "Science",
                        subjectKey = "SCI",
                        relativePath = bookPath,
                        lessonsCount = 1,
                        partKey = "P01",
                        totalPdfPages = 3,
                        editionKey = "2026"
                    )
                ),
                lessons = emptyList(),
                filesCount = 3,
                warnings = emptyList()
            )
            val backup = WorkspaceExporter.serializeFullBackup(
                workspaceId = workspace.workspaceId,
                drafts = emptyList(),
                questions = emptyList(),
                assessments = emptyList(),
                attempts = emptyList(),
                progress = emptyList(),
                notes = emptyList(),
                studyDays = emptyList(),
                templates = emptyList(),
                learnerProfiles = emptyList(),
                workspace = null,
                books = emptyList(),
                units = emptyList(),
                lessons = emptyList(),
                backupScope = "WORKSPACE"
            )
            val bytes = ByteArrayOutputStream().use { output ->
                WorkspaceExporter.exportRoomWorkspaceZip(output, workspace, context, backup)
                output.toByteArray()
            }
            val entries = ZipInputStream(bytes.inputStream()).use { zip ->
                buildSet {
                    while (true) add(zip.nextEntry?.name ?: break)
                }
            }
            assertTrue(entries.contains("$bookPath/cover.png"))
            assertTrue(entries.contains("$bookPath/1.png"))
            assertTrue(entries.contains("$bookPath/2.png"))
            assertTrue(entries.contains("full_backup.json"))
            assertFalse(entries.any { it.endsWith("source.pdf") })
            assertFalse(entries.any { it.startsWith("/") || it.contains("..") })
        } finally {
            root.deleteRecursively()
        }
    }
}
