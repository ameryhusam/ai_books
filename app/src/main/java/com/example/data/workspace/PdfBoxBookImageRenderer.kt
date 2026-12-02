package com.example.data.workspace

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.rendering.PDFRenderer
import java.io.File
import java.io.FileOutputStream
import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * One PDF engine owns both page counting and rasterization.
 *
 * This avoids mixing Android PdfRenderer's page count with PDFBox rendering,
 * which can disagree in Robolectric and across different PDF implementations.
 * Pages are rendered sequentially so only one full-resolution bitmap is held
 * at a time. PDF page 1 is required as cover.png; PDF page 2 onward is numbered
 * contiguously as 1.png, 2.png, ... directly in the canonical part directory.
 */
enum class PdfImageRenderProfile(
    val labelAr: String,
    val maxDpi: Float,
    val maxDimensionPx: Int
) {
    ECONOMY("اقتصادي", 120f, 1800),
    STANDARD("قياسي", 180f, 2400),
    HIGH("عالٍ", 240f, 3200),
    MAXIMUM("أقصى", 300f, 4000)
}

object PdfBoxBookImageRenderer {
    private const val MAX_RENDER_PIXELS = 12_000_000L

    fun effectiveDpiForPage(
        widthPoints: Float,
        heightPoints: Float,
        profile: PdfImageRenderProfile
    ): Float = calculateEffectiveDpi(
        widthPoints, heightPoints, profile.maxDpi, profile.maxDimensionPx, MAX_RENDER_PIXELS
    )

    private fun calculateEffectiveDpi(
        widthPoints: Float,
        heightPoints: Float,
        maxDpi: Float,
        maxDimensionPx: Int,
        maxPixels: Long
    ): Float {
        require(widthPoints.isFinite() && heightPoints.isFinite() &&
            widthPoints > 0f && heightPoints > 0f) {
            "أبعاد صفحة PDF الفيزيائية غير صالحة."
        }
        require(maxDpi.isFinite() && maxDpi > 0f && maxDimensionPx > 0 && maxPixels > 0L) {
            "حدود تحويل PDF غير صالحة."
        }
        val candidateDpi = minOf(
            maxDpi,
            maxDimensionPx * 72f / maxOf(widthPoints, heightPoints),
            (72.0 * sqrt(maxPixels.toDouble() /
                (widthPoints.toDouble() * heightPoints.toDouble()))).toFloat()
        )
        fun fits(dpi: Float): Boolean {
            if (!dpi.isFinite() || dpi <= 0f) return false
            val widthPx = ceil(widthPoints.toDouble() * dpi / 72.0).toLong()
            val heightPx = ceil(heightPoints.toDouble() * dpi / 72.0).toLong()
            return widthPx in 1..maxDimensionPx.toLong() &&
                heightPx in 1..maxDimensionPx.toLong() &&
                widthPx * heightPx <= maxPixels
        }
        if (fits(candidateDpi)) return candidateDpi
        var lower = 0f
        var upper = candidateDpi
        var attempts = 0
        while (attempts++ < 48) {
            val middle = ((lower.toDouble() + upper.toDouble()) / 2.0).toFloat()
            if (middle <= lower || middle >= upper) break
            if (fits(middle)) lower = middle else upper = middle
        }
        require(fits(lower)) {
            "تعذر تحديد دقة آمنة ضمن حدود أبعاد وذاكرة التحويل."
        }
        return lower
    }

    data class Result(
        val totalPdfPages: Int,
        val coverFile: File?,
        val pageImageCount: Int
    )

    fun renderCoverPreview(context: Context, pdfFile: File, outputFile: File): File {
        require(pdfFile.isFile && pdfFile.length() > 0L) { "ملف PDF غير موجود أو فارغ." }
        PDFBoxResourceLoader.init(context.applicationContext)
        PDDocument.load(pdfFile, MemoryUsageSetting.setupTempFileOnly()).use { document ->
            require(document.numberOfPages > 0) { "ملف PDF لا يحتوي صفحات صالحة." }
            outputFile.parentFile?.mkdirs()
            renderPageAtomically(
                renderer = PDFRenderer(document),
                document = document,
                pageIndex = 0,
                outputFile = outputFile,
                maxDimensionPx = 1000,
                maxDpi = 96f
            )
        }
        check(outputFile.isFile && outputFile.length() > 0L) { "تعذر إنشاء معاينة غلاف الكتاب." }
        validatePngFile(outputFile, maxDimension = 1000, maxPixels = MAX_RENDER_PIXELS)
        return outputFile
    }

    fun countPages(context: Context, pdfFile: File): Int {
        require(pdfFile.isFile && pdfFile.length() > 0L) { "ملف PDF غير موجود أو فارغ." }
        PDFBoxResourceLoader.init(context.applicationContext)
        return PDDocument.load(pdfFile, MemoryUsageSetting.setupTempFileOnly()).use { document ->
            document.numberOfPages.also {
                require(it > 0) { "ملف PDF لا يحتوي صفحات صالحة." }
            }
        }
    }

    fun renderAllPages(
        context: Context,
        pdfFile: File,
        outputDir: File,
        expectedPdfPages: Int,
        profile: PdfImageRenderProfile = PdfImageRenderProfile.STANDARD
    ): Result {
        require(pdfFile.isFile && pdfFile.length() > 0L) { "ملف PDF الأصلي غير موجود أو فارغ." }
        require(expectedPdfPages > 0) { "عدد صفحات PDF المتوقع غير صالح." }
        PDFBoxResourceLoader.init(context.applicationContext)

        return PDDocument.load(pdfFile, MemoryUsageSetting.setupTempFileOnly()).use { document ->
            val pageCount = document.numberOfPages
            require(pageCount > 0) { "ملف PDF لا يحتوي صفحات صالحة." }
            require(pageCount == expectedPdfPages) {
                "عدد صفحات PDF تغير بين الفحص والتحويل: المتوقع $expectedPdfPages، الفعلي $pageCount"
            }

            outputDir.mkdirs()
            outputDir.listFiles()
                ?.filter { it.isFile && (it.name == "cover.png" || it.name.matches(Regex("\\d+\\.png"))) }
                ?.forEach { old ->
                    check(old.delete()) { "تعذر استبدال صورة Workspace القديمة: ${old.name}" }
                }

            val renderer = PDFRenderer(document)
            val numbering = PdfImageNumbering()
            var cover: File? = null
            val coverPage = requireNotNull(numbering.coverPdfPage) {
                "يجب أن تكون صفحة الغلاف الأولى محددة في ترقيم صور PDF."
            }
            require(coverPage == 1 && coverPage <= pageCount) {
                "صفحة PDF الأولى مطلوبة كغلاف مستقل."
            }
            val coverTarget = File(outputDir, "cover.png")
            renderPageAtomically(
                renderer = renderer,
                document = document,
                pageIndex = coverPage - 1,
                outputFile = coverTarget,
                maxDimensionPx = 1000,
                maxDpi = 96f
            )
            cover = coverTarget

            var generated = 0
            numbering.numberedPdfPages(pageCount).forEach { pdfPage ->
                val imageNumber = requireNotNull(numbering.imageSequenceForPdfPage(pdfPage))
                val output = File(outputDir, "$imageNumber.png")
                renderPageAtomically(
                    renderer = renderer,
                    document = document,
                    pageIndex = pdfPage - 1,
                    outputFile = output,
                    maxDimensionPx = profile.maxDimensionPx,
                    maxDpi = profile.maxDpi,
                    maxPixels = MAX_RENDER_PIXELS
                )
                validatePngFile(output, maxDimension = profile.maxDimensionPx, maxPixels = MAX_RENDER_PIXELS)
                generated++
            }

            Result(
                totalPdfPages = pageCount,
                coverFile = cover,
                pageImageCount = generated
            )
        }
    }


    /**
     * Performs a real decode, not merely a PNG signature check. Bounds are checked
     * before allocating the bitmap so malformed or oversized archives fail safely.
     */
    fun validatePngFile(
        file: File,
        maxDimension: Int = 10_000,
        maxPixels: Long = 12_000_000L
    ) {
        require(file.isFile && file.length() >= 8L) { "ملف الصورة غير موجود أو فارغ: ${file.name}" }
        val signature = ByteArray(8)
        file.inputStream().use { input ->
            require(input.read(signature) == 8 &&
                signature.contentEquals(byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10))) {
                "محتوى الملف ليس PNG صالحاً: ${file.name}"
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) {
            "تعذر قراءة أبعاد صورة PNG أو أن الملف تالف: ${file.name}"
        }
        require(bounds.outWidth <= maxDimension && bounds.outHeight <= maxDimension &&
            bounds.outWidth.toLong() * bounds.outHeight.toLong() <= maxPixels) {
            "أبعاد صورة PNG تتجاوز الحدود الآمنة: ${file.name} (${bounds.outWidth}×${bounds.outHeight})"
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath)
            ?: throw IllegalArgumentException("تعذر فك ترميز صورة PNG: ${file.name}")
        try {
            require(decoded.width == bounds.outWidth && decoded.height == bounds.outHeight) {
                "أبعاد الصورة بعد فك الترميز لا تطابق بياناتها: ${file.name}"
            }
        } finally {
            decoded.recycle()
        }
    }

    fun validateRenderedArchive(bookDir: File, totalPdfPages: Int) {
        require(totalPdfPages > 0) { "عدد صفحات PDF غير صالح للتحقق من الأرشيف." }
        require(bookDir.isDirectory) { "مجلد أرشيف الكتاب غير موجود." }
        val expected = buildSet {
            add("cover.png")
            (1 until totalPdfPages).forEach { add("$it.png") }
        }
        val actual = bookDir.listFiles().orEmpty().filter { it.isFile }.map { it.name }.toSet()
        require(actual == expected) {
            val missing = (expected - actual).sorted()
            val unexpected = (actual - expected).sorted()
            "أرشيف صور الكتاب غير مكتمل. المفقود: ${missing.take(8)}؛ غير المتوقع: ${unexpected.take(8)}"
        }
        expected.forEach { name -> validatePngFile(File(bookDir, name)) }
    }

    private fun renderPageAtomically(
        renderer: PDFRenderer,
        document: PDDocument,
        pageIndex: Int,
        outputFile: File,
        maxDimensionPx: Int,
        maxDpi: Float,
        maxPixels: Long = MAX_RENDER_PIXELS
    ) {
        require(pageIndex in 0 until document.numberOfPages)
        val mediaBox = document.getPage(pageIndex).mediaBox
        val dpi = calculateEffectiveDpi(mediaBox.width, mediaBox.height, maxDpi, maxDimensionPx, maxPixels)
        val predictedWidth = ceil(mediaBox.width.toDouble() * dpi / 72.0).toLong()
        val predictedHeight = ceil(mediaBox.height.toDouble() * dpi / 72.0).toLong()
        require(predictedWidth <= maxDimensionPx && predictedHeight <= maxDimensionPx &&
            predictedWidth * predictedHeight <= maxPixels) {
            "أبعاد صفحة PDF المتوقعة تتجاوز حدود التحويل الآمنة."
        }
        val bitmap = renderer.renderImageWithDPI(pageIndex, dpi)
        val temporary = File(outputFile.parentFile, ".${outputFile.name}.tmp")
        try {
            require(bitmap.width <= maxDimensionPx && bitmap.height <= maxDimensionPx &&
                bitmap.width.toLong() * bitmap.height.toLong() <= maxPixels) {
                "أبعاد الصورة الناتجة تتجاوز حدود التحويل الآمنة."
            }
            FileOutputStream(temporary).use { stream ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                    "تعذر ضغط صفحة PDF رقم ${pageIndex + 1} إلى PNG."
                }
                stream.flush()
                stream.fd.sync()
            }
            check(temporary.isFile && temporary.length() > 0L) {
                "صورة صفحة PDF رقم ${pageIndex + 1} فارغة."
            }
            if (outputFile.exists()) {
                check(outputFile.delete()) { "تعذر استبدال صورة الصفحة: ${outputFile.name}" }
            }
            check(temporary.renameTo(outputFile)) {
                "تعذر تثبيت صورة صفحة PDF رقم ${pageIndex + 1}."
            }
        } finally {
            bitmap.recycle()
            temporary.delete()
        }
    }
}
