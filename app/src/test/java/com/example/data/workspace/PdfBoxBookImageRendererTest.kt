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
