package com.example.data.workspace

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import android.graphics.Bitmap
import com.example.model.ImportedWorkspace
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlinx.coroutines.runBlocking

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WorkspaceImageArchiveTest {

    @Test
    fun imageArchiveRestoresOnlyRoomKnownBookImagesAndChecksRequiredPages() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = kotlin.io.path.createTempDirectory("workspace-image-restore-").toFile()
        val archive = File(root.parentFile, "workspace-images-${System.nanoTime()}.zip")
        val workspaceRoot = File(root, "workspace").apply { mkdirs() }
        val bookPath = "G07/2026/SCI/P01"
        try {
            val png = ByteArrayOutputStream().use { output ->
                Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply {
                    compress(Bitmap.CompressFormat.PNG, 100, output)
                    recycle()
                }
                output.toByteArray()
            }
            java.util.zip.ZipOutputStream(archive.outputStream()).use { zip ->
                listOf("cover.png", "1.png").forEachIndexed { index, relative ->
                    zip.putNextEntry(java.util.zip.ZipEntry("$bookPath/$relative"))
                    zip.write(png)
                    zip.closeEntry()
                }
            }

            val imported = WorkspaceImporter(context).importPageImagesZip(
                uri = android.net.Uri.fromFile(archive),
                workspaceRootPath = workspaceRoot.absolutePath,
                knownBookRelativePaths = setOf(bookPath),
                requiredImageRelativePaths = setOf("$bookPath/1.png")
            )

            assertEquals(2, imported)
            assertTrue(File(workspaceRoot, "$bookPath/cover.png").isFile)
            assertTrue(File(workspaceRoot, "$bookPath/1.png").isFile)
            assertFalse(File(workspaceRoot, "$bookPath/index.json").exists())
        } finally {
            archive.delete()
            root.deleteRecursively()
        }
    }

    @Test
    fun signatureOnlyPngIsRejectedBecauseItCannotBeDecoded() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = kotlin.io.path.createTempDirectory("workspace-image-invalid-").toFile()
        val archive = File(root.parentFile, "workspace-images-invalid-${System.nanoTime()}.zip")
        val workspaceRoot = File(root, "workspace").apply { mkdirs() }
        val bookPath = "G07/2026/SCI/P01"
        try {
            val invalidPng = byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10, 0, 0, 0, 0)
            java.util.zip.ZipOutputStream(archive.outputStream()).use { zip ->
                zip.putNextEntry(java.util.zip.ZipEntry("$bookPath/1.png"))
                zip.write(invalidPng)
                zip.closeEntry()
            }

            val failure = runCatching {
                WorkspaceImporter(context).importPageImagesZip(
                    uri = android.net.Uri.fromFile(archive),
                    workspaceRootPath = workspaceRoot.absolutePath,
                    knownBookRelativePaths = setOf(bookPath),
                    requiredImageRelativePaths = setOf("$bookPath/1.png")
                )
            }

            assertTrue("A PNG signature without decodable image data must be rejected", failure.isFailure)
            assertFalse(File(workspaceRoot, "$bookPath/1.png").exists())
        } finally {
            archive.delete()
            root.deleteRecursively()
        }
    }

    @Test
    fun workspaceArchiveContainsOnlyCanonicalPageImages() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = kotlin.io.path.createTempDirectory("workspace-image-archive-").toFile()
        try {
            val book = File(root, "G07/2026/SCI/P01")
            book.mkdirs()
            File(book, "cover.png").writeBytes(byteArrayOf(1, 2, 3))
            File(book, "1.png").writeBytes(byteArrayOf(4, 5, 6))
            File(book, "2.png").writeBytes(byteArrayOf(7, 8, 9))
            File(book, "index.json").writeText("{}")
            File(book, "book_manifest.json").writeText("{}")
            File(book, "lesson.pdf").writeBytes("%PDF-1.4".toByteArray())
            File(book, "lesson.txt").writeText("legacy")

            val workspace = ImportedWorkspace(
                workspaceId = "ws-image-export-test",
                gradeKey = "G07",
                rootPath = root.absolutePath,
                title = "اختبار الصور",
                books = emptyList(),
                lessons = emptyList(),
                filesCount = 7,
                warnings = emptyList()
            )
            val output = ByteArrayOutputStream()
            WorkspaceExporter.exportWorkspaceImagesZip(output, workspace, context)

            val entries = mutableListOf<String>()
            ZipInputStream(output.toByteArray().inputStream()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entries += entry.name
                    zip.closeEntry()
                }
            }

            assertEquals(
                setOf(
                    "G07/2026/SCI/P01/cover.png",
                    "G07/2026/SCI/P01/1.png",
                    "G07/2026/SCI/P01/2.png"
                ),
                entries.toSet()
            )
            assertEquals(3, entries.size)
            assertTrue(entries.none { it.endsWith(".json") || it.endsWith(".pdf") || it.endsWith(".txt") })
        } finally {
            root.deleteRecursively()
        }
    }
}
