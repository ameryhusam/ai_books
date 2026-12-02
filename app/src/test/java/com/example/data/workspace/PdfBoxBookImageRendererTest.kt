package com.example.data.workspace

import android.content.Context
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.ceil

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PdfBoxBookImageRendererTest {

    private fun createPdf(file: File, pageCount: Int) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        PDFBoxResourceLoader.init(context)
        file.parentFile?.mkdirs()
        PDDocument().use { document ->
            repeat(pageCount) { index ->
                val page = PDPage()
                document.addPage(page)
                PDPageContentStream(document, page).use { stream ->
                    stream.beginText()
                    stream.setFont(PDType1Font.HELVETICA, 12f)
                    stream.newLineAtOffset(48f, 740f)
                    stream.showText("PDF page ${index + 1}")
                    stream.endText()
                }
            }
            document.save(file)
        }
    }

    @Test
    fun countsAndRendersEveryPdfPageUsingTheSamePdfBoxDocumentEngine() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = File(context.cacheDir, "pdfbox_render_${System.nanoTime()}.pdf")
        val images = File(context.cacheDir, "pdfbox_images_${System.nanoTime()}")
        try {
            createPdf(source, pageCount = 7)

            assertEquals(7, PdfBoxBookImageRenderer.countPages(context, source))
            val result = PdfBoxBookImageRenderer.renderAllPages(
                context = context,
                pdfFile = source,
                outputDir = images,
                expectedPdfPages = 7
            )

            assertEquals(7, result.totalPdfPages)
            assertEquals(6, result.pageImageCount)
            val defaultPageBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(File(images, "1.png").absolutePath, defaultPageBounds)
            assertEquals(1530, defaultPageBounds.outWidth)
            assertEquals(1980, defaultPageBounds.outHeight)
            assertNotNull(result.coverFile)
            assertTrue(File(images, "cover.png").isFile)
            val coverBitmap = BitmapFactory.decodeFile(File(images, "cover.png").absolutePath)
            assertNotNull("PDF page 1 must render as a valid cover preview", coverBitmap)
            coverBitmap!!.recycle()

            // PDF page 1 is cover.png; PDF pages 2..7 become 1.png..6.png.
            for (imageNumber in 1..6) {
                val image = File(images, "$imageNumber.png")
                assertTrue("Missing image for PDF page ${imageNumber + 1}", image.isFile)
                assertTrue("Empty image for PDF page ${imageNumber + 1}", image.length() > 0L)
                val bitmap = BitmapFactory.decodeFile(image.absolutePath)
                assertNotNull("Invalid PNG for PDF page ${imageNumber + 1}", bitmap)
                assertTrue(bitmap!!.width > 0 && bitmap.height > 0)
                bitmap.recycle()
            }
            assertTrue("Unexpected image beyond PDF page count", !File(images, "7.png").exists())
        } finally {
            source.delete()
            images.deleteRecursively()
        }
    }

    @Test
    fun renderProfilesUseApprovedDpiAndDimensionCapsWithoutChangingStandardDefault() {
        val expectedLongEdges = mapOf(
            PdfImageRenderProfile.ECONOMY to 1800,
            PdfImageRenderProfile.STANDARD to 2400,
            PdfImageRenderProfile.HIGH to 3200,
            PdfImageRenderProfile.MAXIMUM to 4000
        )
        PdfImageRenderProfile.values().forEach { profile ->
            val dpi = PdfBoxBookImageRenderer.effectiveDpiForPage(2000f, 1000f, profile)
            val width = ceil(2000.0 * dpi / 72.0).toInt()
            val height = ceil(1000.0 * dpi / 72.0).toInt()
            assertEquals(expectedLongEdges.getValue(profile), maxOf(width, height))
            assertTrue(maxOf(width, height) <= profile.maxDimensionPx)
            assertTrue(width.toLong() * height.toLong() <= 12_000_000L)
        }
        assertEquals(180f, PdfBoxBookImageRenderer.effectiveDpiForPage(
            612f, 792f, PdfImageRenderProfile.STANDARD
        ), 0.01f)
        val pixelBoundedDpi = PdfBoxBookImageRenderer.effectiveDpiForPage(
            1000f, 1000f, PdfImageRenderProfile.MAXIMUM
        )
        assertTrue(pixelBoundedDpi < PdfImageRenderProfile.MAXIMUM.maxDpi)
        val pixelBoundedEdge = ceil(1000.0 * pixelBoundedDpi / 72.0).toLong()
        assertTrue(pixelBoundedEdge * pixelBoundedEdge <= 12_000_000L)
        val veryLargePageDpi = PdfBoxBookImageRenderer.effectiveDpiForPage(
            100_000f, 1000f, PdfImageRenderProfile.STANDARD
        )
        assertTrue("Resource limits may reduce DPI below 36; it must not be clamped upward", veryLargePageDpi < 36f)
        assertTrue(ceil(100_000.0 * veryLargePageDpi / 72.0) <= PdfImageRenderProfile.STANDARD.maxDimensionPx)
    }

    @Test
    fun pngValidationRejectsSignatureOnlyFiles() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val invalid = File(context.cacheDir, "invalid_png_${System.nanoTime()}.png")
        try {
            invalid.writeBytes(byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10, 0, 0, 0, 0))
            val failure = runCatching { PdfBoxBookImageRenderer.validatePngFile(invalid) }
            assertTrue("PNG signature alone must not pass image integrity validation", failure.isFailure)
        } finally {
            invalid.delete()
        }
    }

    @Test
    fun pageCountMismatchIsRejectedBeforeExistingWorkspaceImagesAreTouched() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = File(context.cacheDir, "pdfbox_mismatch_${System.nanoTime()}.pdf")
        val images = File(context.cacheDir, "pdfbox_preserve_${System.nanoTime()}")
        try {
            createPdf(source, pageCount = 3)
            images.mkdirs()
            val existing = File(images, "1.png").apply { writeText("preserve") }

            val failure = runCatching {
                PdfBoxBookImageRenderer.renderAllPages(
                    context = context,
                    pdfFile = source,
                    outputDir = images,
                    expectedPdfPages = 4
                )
            }

            assertTrue(failure.isFailure)
            assertEquals("preserve", existing.readText())
        } finally {
            source.delete()
            images.deleteRecursively()
        }
    }
}
