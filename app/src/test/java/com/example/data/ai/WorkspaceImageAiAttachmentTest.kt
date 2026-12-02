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
            val images = File(root, "G07/2026/SCI/BOTH").apply { mkdirs() }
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
    fun lessonPageImagesRejectRangesAboveMaximumInsteadOfSampling() = runBlocking {
        val root = createTempDirectory(prefix = "workspace-image-sample-").toFile()
        try {
            val images = File(root, "G07/2026/SCI/P01").apply { mkdirs() }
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

            val error = runCatching {
                AiGenerationService().extractWorkspaceLessonPageImagesBase64(
                    workspaceRoot = root.absolutePath,
                    bookRelativePath = "G07/2026/SCI/P01",
                    pdfPageStart = 2,
                    pdfPageEnd = 9,
                    maxPages = 4
                )
            }.exceptionOrNull()

            assertTrue(error is IllegalArgumentException)
            assertTrue(error?.message.orEmpty().contains("لم يتم إسقاط أي صفحة"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun tocPageImagesPreserveTheExactSelectedPdfPageRange() = runBlocking {
        val root = createTempDirectory(prefix = "workspace-toc-ai-").toFile()
        try {
            val book = File(root, "G07/2026/SCI/BOTH").apply { mkdirs() }
            (1..4).forEach { number ->
                val bitmap = Bitmap.createBitmap(80, 120, Bitmap.Config.ARGB_8888)
                try {
                    bitmap.eraseColor(if (number % 2 == 0) Color.WHITE else Color.LTGRAY)
                    File(book, "$number.png").outputStream().use {
                        assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                    }
                } finally {
                    bitmap.recycle()
                }
            }

            val pages = AiGenerationService().extractWorkspaceTocPageImages(
                workspaceRoot = root.absolutePath,
                bookRelativePath = "G07/2026/SCI/BOTH",
                pdfPageStart = 2,
                pdfPageEnd = 4
            )

            assertEquals(listOf(2, 3, 4), pages.map { it.pdfPageNumber })
            assertEquals(listOf("G07/2026/SCI/BOTH/1.png", "G07/2026/SCI/BOTH/2.png", "G07/2026/SCI/BOTH/3.png"), pages.map { it.relativePath })
            pages.forEach { page ->
                assertTrue(page.sha256.matches(Regex("^[a-f0-9]{64}$")))
                assertTrue(Base64.decode(page.base64, Base64.DEFAULT).isNotEmpty())
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun tocPageImagesRejectRangesAboveLimitInsteadOfSampling() = runBlocking {
        val root = createTempDirectory(prefix = "workspace-toc-limit-").toFile()
        try {
            val error = runCatching {
                AiGenerationService().extractWorkspaceTocPageImages(
                    workspaceRoot = root.absolutePath,
                    bookRelativePath = "G07/2026/SCI/P01",
                    pdfPageStart = 2,
                    pdfPageEnd = 22
                )
            }.exceptionOrNull()
            assertTrue(error is IllegalArgumentException)
            assertTrue(error?.message.orEmpty().contains("لن يتم إسقاط صفحات"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun tocPageImagesRejectCoverAndMissingArchiveImages() = runBlocking {
        val root = createTempDirectory(prefix = "workspace-toc-invalid-").toFile()
        try {
            val service = AiGenerationService()
            val coverError = runCatching {
                service.extractWorkspaceTocPageImages(root.absolutePath, "G07/2026/SCI/P01", 1, 2)
            }.exceptionOrNull()
            assertTrue(coverError is IllegalArgumentException)

            val missingError = runCatching {
                service.extractWorkspaceTocPageImages(root.absolutePath, "G07/2026/SCI/P01", 2, 2)
            }.exceptionOrNull()
            assertTrue(missingError is IllegalStateException)
            assertTrue(missingError?.message.orEmpty().contains("غير موجودة"))
        } finally {
            root.deleteRecursively()
        }
    }
    @Test
    fun lessonImageAttachmentAcceptsExactEncodedPayloadLimitAndRejectsOneByteLess() = runBlocking {
        val root = createTempDirectory(prefix = "workspace-image-boundary-").toFile()
        try {
            val images = File(root, "G07/2026/SCI/P01").apply { mkdirs() }
            val bitmap = Bitmap.createBitmap(320, 480, Bitmap.Config.ARGB_8888)
            try {
                bitmap.eraseColor(Color.rgb(31, 97, 173))
                File(images, "1.png").outputStream().use {
                    assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally {
                bitmap.recycle()
            }

            val service = AiGenerationService()
            val baseline = service.extractWorkspaceLessonPageImagesBase64(
                workspaceRoot = root.absolutePath,
                bookRelativePath = "G07/2026/SCI/P01",
                pdfPageStart = 2,
                pdfPageEnd = 2,
                maxTotalAttachmentBytes = 1024 * 1024
            )
            val exactEncodedBytes = baseline.single().length
            val exactLimitResult = service.extractWorkspaceLessonPageImagesBase64(
                workspaceRoot = root.absolutePath,
                bookRelativePath = "G07/2026/SCI/P01",
                pdfPageStart = 2,
                pdfPageEnd = 2,
                maxTotalAttachmentBytes = exactEncodedBytes
            )
            assertEquals(exactEncodedBytes, exactLimitResult.single().length)

            val belowLimitError = runCatching {
                service.extractWorkspaceLessonPageImagesBase64(
                    workspaceRoot = root.absolutePath,
                    bookRelativePath = "G07/2026/SCI/P01",
                    pdfPageStart = 2,
                    pdfPageEnd = 2,
                    maxTotalAttachmentBytes = exactEncodedBytes - 1
                )
            }.exceptionOrNull()
            assertTrue(belowLimitError is IllegalArgumentException)
            assertTrue(belowLimitError?.message.orEmpty().contains("تجاوزت صور الدرس حد حجم حمولة المرفقات"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun lessonImageAttachmentRejectsCorruptImageInsteadOfSendingPartialPages() = runBlocking {
        val root = createTempDirectory(prefix = "workspace-image-corrupt-").toFile()
        try {
            val images = File(root, "G07/2026/SCI/P01").apply { mkdirs() }
            val validImage = Bitmap.createBitmap(32, 48, Bitmap.Config.ARGB_8888)
            try {
                validImage.eraseColor(Color.WHITE)
                File(images, "1.png").outputStream().use { output ->
                    assertTrue(validImage.compress(Bitmap.CompressFormat.PNG, 100, output))
                }
            } finally {
                validImage.recycle()
            }
            // The first page is valid; the second is corrupt. The method must reject the
            // complete range rather than return a partial attachment list.
            File(images, "2.png").writeText("not-an-image")
            val error = runCatching {
                AiGenerationService().extractWorkspaceLessonPageImagesBase64(
                    workspaceRoot = root.absolutePath,
                    bookRelativePath = "G07/2026/SCI/P01",
                    pdfPageStart = 2,
                    pdfPageEnd = 3
                )
            }.exceptionOrNull()
            assertTrue(
                "Expected IllegalArgumentException for corrupt image, actual=${error?.javaClass?.name}, message=${error?.message}",
                error is IllegalArgumentException
            )
            assertTrue(error?.message.orEmpty().contains("ملف صورة الصفحة تالف"))
        } finally {
            root.deleteRecursively()
        }
    }

}
