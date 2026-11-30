package com.example.data.ai

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.io.path.createTempDirectory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WorkspaceImageAiAttachmentTest {

    @Test
    fun lessonPageImagesAreReadFromCanonicalWorkspacePaths() = runBlocking {
        val root = createTempDirectory(prefix = "workspace-image-ai-").toFile()
        try {
            val images = File(root, "G07/2026/SCI/BOTH/images").apply { mkdirs() }
            (1..3).forEach { number ->
                val bitmap = Bitmap.createBitmap(80, 120, Bitmap.Config.ARGB_8888)
                try {
                    bitmap.eraseColor(if (number % 2 == 0) Color.WHITE else Color.LTGRAY)
                    File(images, "$number.png").outputStream().use {
                        assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                    }
                } finally {
                    bitmap.recycle()
                }
            }

            val pages = AiGenerationService().extractWorkspaceLessonPageImagesBase64(
                workspaceRoot = root.absolutePath,
                bookRelativePath = "G07/2026/SCI/BOTH",
                pdfPageStart = 2,
                pdfPageEnd = 4,
                maxPages = 4
            )

            assertEquals(3, pages.size)
            pages.forEach { encoded ->
                val bytes = Base64.decode(encoded, Base64.DEFAULT)
                assertTrue(bytes.isNotEmpty())
                assertEquals(0xFF.toByte(), bytes[0])
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun pageSamplingRespectsMaximumAttachmentCount() = runBlocking {
        val root = createTempDirectory(prefix = "workspace-image-sample-").toFile()
        try {
            val images = File(root, "G07/2026/SCI/P01/images").apply { mkdirs() }
            (1..8).forEach { number ->
                val bitmap = Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888)
                try {
                    bitmap.eraseColor(Color.WHITE)
                    File(images, "$number.png").outputStream().use {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                } finally {
                    bitmap.recycle()
                }
            }

            val pages = AiGenerationService().extractWorkspaceLessonPageImagesBase64(
                workspaceRoot = root.absolutePath,
                bookRelativePath = "G07/2026/SCI/P01",
                pdfPageStart = 2,
                pdfPageEnd = 9,
                maxPages = 4
            )

            assertEquals(4, pages.size)
        } finally {
            root.deleteRecursively()
        }
    }
}
