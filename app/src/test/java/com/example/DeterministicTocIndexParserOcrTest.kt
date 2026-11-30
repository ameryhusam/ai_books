package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import com.example.data.workspace.DeterministicTocIndexParser
import com.example.data.workspace.IndexDiscoveryMethod
import com.example.data.workspace.IndexSourceLayout
import com.example.data.workspace.PdfTextExtractor
import com.example.model.PdfBookInfo
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DeterministicTocIndexParserOcrTest {

    private fun createImageOnlyPdf(file: File, pageCount: Int) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        PDFBoxResourceLoader.init(context)
        file.parentFile?.mkdirs()
        PDDocument().use { doc ->
            repeat(pageCount) {
                val page = PDPage()
                doc.addPage(page)
                val bmp = Bitmap.createBitmap(240, 320, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(Color.WHITE)
                    val canvas = Canvas(this)
                    val paint = Paint().apply { color = Color.BLACK; strokeWidth = 3f }
                    canvas.drawRect(20f, 20f, 220f, 300f, paint)
                }
                try {
                    val xImage = JPEGFactory.createFromImage(doc, bmp)
                    PDPageContentStream(doc, page).use { stream ->
                        stream.drawImage(xImage, 40f, 400f, 240f, 320f)
                    }
                } finally {
                    bmp.recycle()
                }
            }
            doc.save(file)
        }
    }

    private fun sha256(file: File): String =
        MessageDigest.getInstance("SHA-256")
            .digest(file.readBytes())
            .joinToString("") { "%02x".format(it) }

    @Test
    fun extractFromPdf_runsOfflineOcrAutomaticallyOnImageOnlyArabicAndEnglishPdfs() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scannedPdf = File(context.cacheDir, "scanned_book_${System.currentTimeMillis()}.pdf")
        try {
            createImageOnlyPdf(scannedPdf, pageCount = 12)
            val pdfInfo = PdfBookInfo(
                fileName = "scanned_upload.pdf",
                storedPdfPath = scannedPdf.absolutePath,
                totalPages = 12,
                sha256 = sha256(scannedPdf)
            )

            // Arabic scanned book (page 1 = cover, page 3 = TOC)
            val arabicOcrExtractor = PdfTextExtractor(context) { bitmap, pageNum ->
                assertTrue(bitmap.width > 0 && bitmap.height > 0)
                when (pageNum) {
                    1 -> "الجمهورية اليمنية\nالكيمياء\nالصف الثاني الثانوي\nالجزء الثاني"
                    3 -> """
                        فهرس المحتويات
                        الوحدة الأولى: المحاليل والأحماض
                        الدرس الأول: أنواع المحاليل ........ ١–٤
                        الدرس الثاني: الرقم الهيدروجيني ..... ٥–٩
                    """.trimIndent()
                    else -> ""
                }
            }
            val arabicResult = DeterministicTocIndexParser.extractFromPdf(
                context = context,
                pdfInfo = pdfInfo,
                templateId = "table_of_contents",
                tocPageRange = null,
                reviewerId = "ocr_reviewer",
                textExtractor = arabicOcrExtractor
            )
            assertEquals("TESSERACT_ARA_ENG", arabicResult.extractionMethod)
            assertEquals("G11", arabicResult.draft.gradeKey)
            assertEquals("CHEM", arabicResult.draft.subjectKey)
            assertEquals("الكيمياء", arabicResult.draft.subjectName)
            assertEquals("P02", arabicResult.draft.partKey)
            assertEquals(IndexSourceLayout.SINGLE_PART_FILE, arabicResult.draft.sourceLayout)
            assertEquals(IndexDiscoveryMethod.BUILT_IN_TEMPLATE, arabicResult.draft.discoveryMethod)
            assertEquals(1, arabicResult.extractedUnitsCount)
            assertEquals(2, arabicResult.extractedLessonsCount)
            assertEquals("أنواع المحاليل", arabicResult.draft.units[0].lessons[0].title)
            assertFalse(arabicResult.draft.reviewerConfirmed)

            // English scanned book (page 1 = cover, page 2 = TOC)
            val englishOcrExtractor = PdfTextExtractor(context) { _, pageNum ->
                when (pageNum) {
                    1 -> "Biology\nGrade 12\nPart 1"
                    2 -> """
                        Table of Contents
                        Unit 1: Genetics and DNA
                        Lesson 1: Cell Division ..... 2-6
                        Lesson 2: Heredity ........... 7-10
                    """.trimIndent()
                    else -> ""
                }
            }
            val englishResult = DeterministicTocIndexParser.extractFromPdf(
                context = context,
                pdfInfo = pdfInfo,
                templateId = "standard_units_lessons",
                tocPageRange = null,
                reviewerId = "ocr_reviewer",
                textExtractor = englishOcrExtractor
            )
            assertEquals("G12", englishResult.draft.gradeKey)
            assertEquals("BIO", englishResult.draft.subjectKey)
            assertEquals("P01", englishResult.draft.partKey)
            assertEquals(IndexSourceLayout.SINGLE_PART_FILE, englishResult.draft.sourceLayout)
            assertEquals(1, englishResult.extractedUnitsCount)
            assertEquals(2, englishResult.extractedLessonsCount)
            assertNotNull(englishResult.draft.units[0].proposedPartKey)
            assertEquals("P01", englishResult.draft.units[0].proposedPartKey)
        } finally {
            scannedPdf.delete()
        }
    }
}
