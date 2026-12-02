package com.example.data.workspace

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.example.model.PdfBookInfo
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.rendering.PDFRenderer
import kotlinx.coroutines.CancellationException
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * One PDF engine owns both page counting and rasterization.
 *
 * This avoids mixing Android PdfRenderer's page count with PDFBox rendering,
 * which can disagree in Robolectric and across different PDF implementations.
 * Pages are rendered sequentially in memory-bounded batches so PDFBox caches
 * are periodically released. PDF page 1 is required as cover.png; PDF page 2
 * onward is numbered contiguously as 1.png, 2.png, ... in the target directory.
 */
enum class PdfImageRenderProfile(
    val labelAr: String,
    val maxDpi: Float,
    val maxDimensionPx: Int,
    val claritySummaryAr: String,
    val resourceImpactAr: String,
    val estimatedKbPerPage: Int,
    val defaultBatchSize: Int
) {
    ECONOMY(
        labelAr = "اقتصادي",
        maxDpi = 120f,
        maxDimensionPx = 1800,
        claritySummaryAr = "وضوح مناسب للقراءة السريعة مع أصغر حجم ملفات.",
        resourceImpactAr = "ذاكرة منخفضة • أسرع تحويل",
        estimatedKbPerPage = 180,
        defaultBatchSize = 20
    ),
    STANDARD(
        labelAr = "قياسي",
        maxDpi = 180f,
        maxDimensionPx = 2400,
        claritySummaryAr = "توازن ممتاز لوضوح النصوص العربية والجداول.",
        resourceImpactAr = "ذاكرة متوازنة • سرعة متوسطة",
        estimatedKbPerPage = 320,
        defaultBatchSize = 16
    ),
    HIGH(
        labelAr = "عالٍ",
        maxDpi = 240f,
        maxDimensionPx = 3200,
        claritySummaryAr = "وضوح عالٍ للرسوم التوضيحية والتفاصيل الدقيقة.",
        resourceImpactAr = "ذاكرة مرتفعة • وقت أطول",
        estimatedKbPerPage = 540,
        defaultBatchSize = 10
    ),
    MAXIMUM(
        labelAr = "أقصى",
        maxDpi = 300f,
        maxDimensionPx = 4000,
        claritySummaryAr = "أقصى وضوح ممكن، مقيّد تلقائياً بحد 12 مليون بكسل.",
        resourceImpactAr = "أعلى استهلاك للذاكرة والتخزين والوقت",
        estimatedKbPerPage = 820,
        defaultBatchSize = 8
    )
}

enum class PdfConversionFailureKind {
    NONE_CONVERTED,
    PARTIAL_CONVERSION,
    VERIFICATION_FAILED,
    ROOM_SAVE_FAILED
}

data class PdfConversionProgress(
    val phaseLabel: String,
    val completedPages: Int,
    val totalPages: Int,
    val currentPdfPage: Int,
    val percent: Int,
    val verificationSummary: String
) {
    val remainingPages: Int get() = (totalPages - completedPages).coerceAtLeast(0)
}

class PdfPageConversionException(
    val failureKind: PdfConversionFailureKind,
    val failedPdfPage: Int?,
    val completedPages: Int,
    val totalPages: Int,
    val userMessage: String,
    val technicalDetails: String,
    cause: Throwable? = null
) : RuntimeException(userMessage, cause)

data class PdfSourceInspection(
    val totalPages: Int,
    val firstPageWidthPoints: Float,
    val firstPageHeightPoints: Float,
    val maxPageWidthPoints: Float,
    val maxPageHeightPoints: Float,
    val hasMixedPageSizes: Boolean
)

data class PdfProfileAssessment(
    val profile: PdfImageRenderProfile,
    val effectiveDpi: Float,
    val cappedByPixelOrDimensionLimit: Boolean,
    val samplePixelWidth: Int,
    val samplePixelHeight: Int,
    val estimatedMinMb: Int,
    val estimatedMaxMb: Int
)

data class StagedArchiveReport(
    val validPdfPages: Set<Int>,
    val missingPdfPages: List<Int>,
    val corruptPdfPages: List<Int>,
    val isComplete: Boolean
)

object PdfBoxBookImageRenderer {
    const val MAX_RENDER_PIXELS = 12_000_000L
    private const val COVER_MAX_DIMENSION_PX = 1000
    private const val COVER_MAX_DPI = 96f

    fun effectiveDpiForPage(
        widthPoints: Float,
        heightPoints: Float,
        profile: PdfImageRenderProfile
    ): Float = calculateEffectiveDpi(
        widthPoints, heightPoints, profile.maxDpi, profile.maxDimensionPx, MAX_RENDER_PIXELS
    )

    fun assessProfileForPdf(
        pdfInfo: PdfBookInfo,
        profile: PdfImageRenderProfile
    ): PdfProfileAssessment {
        val sampleW = pdfInfo.pageWidthPoints.takeIf { it > 0f } ?: 595f
        val sampleH = pdfInfo.pageHeightPoints.takeIf { it > 0f } ?: 842f
        val worstW = maxOf(sampleW, pdfInfo.maxPageWidthPoints)
        val worstH = maxOf(sampleH, pdfInfo.maxPageHeightPoints)

        val sampleDpi = effectiveDpiForPage(sampleW, sampleH, profile)
        val worstDpi = effectiveDpiForPage(worstW, worstH, profile)
        val capped = worstDpi < profile.maxDpi - 1f
        val pixelW = ceil(sampleW.toDouble() * sampleDpi / 72.0).toInt().coerceAtLeast(1)
        val pixelH = ceil(sampleH.toDouble() * sampleDpi / 72.0).toInt().coerceAtLeast(1)

        val contentPages = (pdfInfo.totalPages - 1).coerceAtLeast(1)
        val dpiScale = (sampleDpi / profile.maxDpi).coerceIn(0.35f, 1f)
        val estimatedTotalKb = contentPages * profile.estimatedKbPerPage * dpiScale
        val minMb = ((estimatedTotalKb * 0.70) / 1024.0).roundToInt().coerceAtLeast(1)
        val maxMb = ((estimatedTotalKb * 1.35) / 1024.0).roundToInt().coerceAtLeast(minMb + 1)

        return PdfProfileAssessment(
            profile = profile,
            effectiveDpi = worstDpi,
            cappedByPixelOrDimensionLimit = capped,
            samplePixelWidth = pixelW,
            samplePixelHeight = pixelH,
            estimatedMinMb = minMb,
            estimatedMaxMb = maxMb
        )
    }

    private fun calculateEffectiveDpi(
        widthPoints: Float,
        heightPoints: Float,
        maxDpi: Float,
        maxDimensionPx: Int,
        maxPixels: Long
    ): Float {
        require(
            widthPoints.isFinite() && heightPoints.isFinite() &&
                widthPoints > 0f && heightPoints > 0f
        ) {
            "أبعاد صفحة PDF الفيزيائية غير صالحة."
        }
        require(maxDpi.isFinite() && maxDpi > 0f && maxDimensionPx > 0 && maxPixels > 0L) {
            "حدود تحويل PDF غير صالحة."
        }
        val candidateDpi = minOf(
            maxDpi,
            maxDimensionPx * 72f / maxOf(widthPoints, heightPoints),
            (72.0 * sqrt(maxPixels.toDouble() / (widthPoints.toDouble() * heightPoints.toDouble()))).toFloat()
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
        val pageImageCount: Int,
        val resumedPagesCount: Int = 0
    )

    fun inspectPdf(context: Context, pdfFile: File): PdfSourceInspection {
        require(pdfFile.isFile && pdfFile.length() > 0L) { "ملف PDF غير موجود أو فارغ." }
        PDFBoxResourceLoader.init(context.applicationContext)
        return PDDocument.load(pdfFile, MemoryUsageSetting.setupTempFileOnly()).use { document ->
            val count = document.numberOfPages
            require(count > 0) { "ملف PDF لا يحتوي صفحات صالحة." }
            var firstW = 0f
            var firstH = 0f
            var maxW = 0f
            var maxH = 0f
            var mixed = false
            for (index in 0 until count) {
                val page = document.getPage(index)
                val box = page.cropBox ?: page.mediaBox
                val w = box?.width?.takeIf { it.isFinite() && it > 0f } ?: 595f
                val h = box?.height?.takeIf { it.isFinite() && it > 0f } ?: 842f
                if (index == 0) {
                    firstW = w
                    firstH = h
                } else if (abs(w - firstW) > 4f || abs(h - firstH) > 4f) {
                    mixed = true
                }
                if (w > maxW) maxW = w
                if (h > maxH) maxH = h
            }
            PdfSourceInspection(
                totalPages = count,
                firstPageWidthPoints = firstW,
                firstPageHeightPoints = firstH,
                maxPageWidthPoints = maxW,
                maxPageHeightPoints = maxH,
                hasMixedPageSizes = mixed
            )
        }
    }

    fun renderCoverPreview(context: Context, pdfFile: File, outputFile: File): File {
        require(pdfFile.isFile && pdfFile.length() > 0L) { "ملف PDF غير موجود أو فارغ." }
        PDFBoxResourceLoader.init(context.applicationContext)
        PDDocument.load(pdfFile, MemoryUsageSetting.setupTempFileOnly()).use { document ->
            require(document.numberOfPages > 0) { "ملف PDF لا يحتوي صفحات صالحة." }
            outputFile.parentFile?.mkdirs()
            renderPageAtomically(
                context = context,
                pdfFile = pdfFile,
                renderer = PDFRenderer(document),
                document = document,
                pageIndex = 0,
                outputFile = outputFile,
                maxDimensionPx = COVER_MAX_DIMENSION_PX,
                maxDpi = COVER_MAX_DPI,
                pageBitmapRendererOverride = null
            )
        }
        check(outputFile.isFile && outputFile.length() > 0L) { "تعذر إنشاء معاينة غلاف الكتاب." }
        validatePngFile(outputFile, maxDimension = COVER_MAX_DIMENSION_PX, maxPixels = MAX_RENDER_PIXELS)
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

    fun inspectStagedArchive(
        bookDir: File,
        totalPdfPages: Int,
        contentMaxDimension: Int = 10_000
    ): StagedArchiveReport {
        if (totalPdfPages <= 0 || !bookDir.isDirectory) {
            return StagedArchiveReport(
                validPdfPages = emptySet(),
                missingPdfPages = if (totalPdfPages > 0) (1..totalPdfPages).toList() else emptyList(),
                corruptPdfPages = emptyList(),
                isComplete = false
            )
        }
        val numbering = PdfImageNumbering()
        val valid = linkedSetOf<Int>()
        val missing = mutableListOf<Int>()
        val corrupt = mutableListOf<Int>()
        for (pdfPage in 1..totalPdfPages) {
            val targetName = if (pdfPage == 1) "cover.png"
            else "${requireNotNull(numbering.imageSequenceForPdfPage(pdfPage))}.png"
            val targetFile = File(bookDir, targetName)
            if (!targetFile.isFile) {
                missing += pdfPage
            } else {
                val maxDim = if (pdfPage == 1) COVER_MAX_DIMENSION_PX else contentMaxDimension
                val ok = runCatching {
                    validatePngFile(targetFile, maxDimension = maxDim, maxPixels = MAX_RENDER_PIXELS)
                }.isSuccess
                if (ok) valid += pdfPage else corrupt += pdfPage
            }
        }
        return StagedArchiveReport(
            validPdfPages = valid,
            missingPdfPages = missing,
            corruptPdfPages = corrupt,
            isComplete = valid.size == totalPdfPages && missing.isEmpty() && corrupt.isEmpty()
        )
    }

    fun renderAllPages(
        context: Context,
        pdfFile: File,
        outputDir: File,
        expectedPdfPages: Int,
        profile: PdfImageRenderProfile = PdfImageRenderProfile.STANDARD,
        batchSize: Int = profile.defaultBatchSize,
        resumeExisting: Boolean = false,
        isCancelled: () -> Boolean = { false },
        pageBitmapRendererOverride: ((document: PDDocument, pageIndex: Int, dpi: Float) -> Bitmap)? = null,
        onProgress: (PdfConversionProgress) -> Unit = {}
    ): Result {
        require(pdfFile.isFile && pdfFile.length() > 0L) { "ملف PDF الأصلي غير موجود أو فارغ." }
        require(expectedPdfPages > 0) { "عدد صفحات PDF المتوقع غير صالح." }
        PDFBoxResourceLoader.init(context.applicationContext)

        // Verify page count before touching any existing files in outputDir.
        val pageCount = countPages(context, pdfFile)
        require(pageCount > 0) { "ملف PDF لا يحتوي صفحات صالحة." }
        require(pageCount == expectedPdfPages) {
            "عدد صفحات PDF تغير بين الفحص والتحويل: المتوقع $expectedPdfPages، الفعلي $pageCount"
        }

        outputDir.mkdirs()
        outputDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith(".") && it.name.endsWith(".tmp") }
            ?.forEach { it.delete() }

        if (!resumeExisting) {
            outputDir.listFiles()
                ?.filter { it.isFile && (it.name == "cover.png" || it.name.matches(Regex("\\d+\\.png"))) }
                ?.forEach { old ->
                    check(old.delete()) { "تعذر استبدال صورة Workspace القديمة: ${old.name}" }
                }
        }

        val numbering = PdfImageNumbering()
        val coverPage = requireNotNull(numbering.coverPdfPage) {
            "يجب أن تكون صفحة الغلاف الأولى محددة في ترقيم صور PDF."
        }
        require(coverPage == 1 && coverPage <= pageCount) {
            "صفحة PDF الأولى مطلوبة كغلاف مستقل."
        }

        val pendingPdfPages = mutableListOf<Int>()
        var alreadyValidCount = 0
        for (pdfPage in 1..pageCount) {
            val fileName = if (pdfPage == coverPage) "cover.png"
            else "${requireNotNull(numbering.imageSequenceForPdfPage(pdfPage))}.png"
            val target = File(outputDir, fileName)
            val maxDim = if (pdfPage == coverPage) COVER_MAX_DIMENSION_PX else profile.maxDimensionPx
            val isAlreadyValid = resumeExisting && target.isFile && runCatching {
                validatePngFile(target, maxDimension = maxDim, maxPixels = MAX_RENDER_PIXELS)
            }.isSuccess
            if (isAlreadyValid) {
                alreadyValidCount++
            } else {
                if (target.exists()) target.delete()
                pendingPdfPages += pdfPage
            }
        }

        var completedPages = alreadyValidCount
        if (alreadyValidCount > 0) {
            onProgress(
                PdfConversionProgress(
                    phaseLabel = "استئناف التحويل من الصور الصالحة المحفوظة",
                    completedPages = completedPages,
                    totalPages = pageCount,
                    currentPdfPage = pendingPdfPages.firstOrNull() ?: pageCount,
                    percent = computeConversionPercent(completedPages, pageCount),
                    verificationSummary = "تم التحقق من $alreadyValidCount صورة صالحة مسبقاً"
                )
            )
        }

        val effectiveBatchSize = batchSize.coerceIn(1, 32)
        pendingPdfPages.chunked(effectiveBatchSize).forEach { batch ->
            if (isCancelled()) {
                throw CancellationException("تم إيقاف التحويل بناءً على طلب المستخدم.")
            }
            PDDocument.load(pdfFile, MemoryUsageSetting.setupTempFileOnly()).use { document ->
                val renderer = PDFRenderer(document)
                for (pdfPage in batch) {
                    if (isCancelled()) {
                        throw CancellationException("تم إيقاف التحويل بناءً على طلب المستخدم.")
                    }
                    val isCover = pdfPage == coverPage
                    val targetName = if (isCover) "cover.png"
                    else "${requireNotNull(numbering.imageSequenceForPdfPage(pdfPage))}.png"
                    val outputFile = File(outputDir, targetName)
                    val maxDim = if (isCover) COVER_MAX_DIMENSION_PX else profile.maxDimensionPx
                    val maxDpi = if (isCover) COVER_MAX_DPI else profile.maxDpi
                    val phaseLabel = if (isCover) "تحويل صفحة الغلاف" else "تحويل صفحات المحتوى"

                    onProgress(
                        PdfConversionProgress(
                            phaseLabel = phaseLabel,
                            completedPages = completedPages,
                            totalPages = pageCount,
                            currentPdfPage = pdfPage,
                            percent = computeConversionPercent(completedPages, pageCount),
                            verificationSummary = "جارٍ معالجة صفحة PDF رقم $pdfPage من $pageCount"
                        )
                    )

                    try {
                        renderPageAtomically(
                            context = context,
                            pdfFile = pdfFile,
                            renderer = renderer,
                            document = document,
                            pageIndex = pdfPage - 1,
                            outputFile = outputFile,
                            maxDimensionPx = maxDim,
                            maxDpi = maxDpi,
                            maxPixels = MAX_RENDER_PIXELS,
                            pageBitmapRendererOverride = pageBitmapRendererOverride
                        )
                        validatePngFile(
                            outputFile,
                            maxDimension = maxDim,
                            maxPixels = MAX_RENDER_PIXELS,
                            fullDecode = false
                        )
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (error: Throwable) {
                        val kind = if (completedPages == 0) {
                            PdfConversionFailureKind.NONE_CONVERTED
                        } else {
                            PdfConversionFailureKind.PARTIAL_CONVERSION
                        }
                        val remaining = (pageCount - completedPages).coerceAtLeast(1)
                        val message = if (completedPages == 0) {
                            "تعذر بدء التحويل عند صفحة PDF رقم $pdfPage من أصل $pageCount. لم تُعتمد أي صورة."
                        } else {
                            "توقف التحويل عند صفحة PDF رقم $pdfPage. تم حفظ والتحقق من $completedPages صورة وبقيت $remaining صفحة."
                        }
                        val techDetails = buildString {
                            append("page=").append(pdfPage).append('/').append(pageCount)
                            append(", completed=").append(completedPages)
                            append(", profile=").append(profile.name)
                            append(", cause=").append(error::class.java.simpleName)
                            append(": ").append(error.message ?: "unknown")
                        }
                        throw PdfPageConversionException(
                            failureKind = kind,
                            failedPdfPage = pdfPage,
                            completedPages = completedPages,
                            totalPages = pageCount,
                            userMessage = message,
                            technicalDetails = techDetails,
                            cause = error
                        )
                    }

                    completedPages++
                    onProgress(
                        PdfConversionProgress(
                            phaseLabel = phaseLabel,
                            completedPages = completedPages,
                            totalPages = pageCount,
                            currentPdfPage = pdfPage,
                            percent = computeConversionPercent(completedPages, pageCount),
                            verificationSummary = "تم التحقق من سلامة $completedPages من $pageCount صورة"
                        )
                    )
                }
            }
        }

        val coverFile = File(outputDir, "cover.png").takeIf { it.isFile }
        val numberedCount = (pageCount - 1).coerceAtLeast(0)
        return Result(
            totalPdfPages = pageCount,
            coverFile = coverFile,
            pageImageCount = numberedCount,
            resumedPagesCount = alreadyValidCount
        )
    }

    private fun computeConversionPercent(completedPages: Int, totalPages: Int): Int {
        if (totalPages <= 0) return 10
        // Maps page rasterization cleanly across 10%..80% leaving 80%..100% for archive promotion & Room commit.
        return 10 + ((completedPages.toFloat() / totalPages.toFloat()) * 70f).roundToInt().coerceIn(0, 70)
    }

    /**
     * Performs a real decode, not merely a PNG signature check. Bounds are checked
     * before allocating the bitmap so malformed or oversized archives fail safely.
     */
    fun validatePngFile(
        file: File,
        maxDimension: Int = 10_000,
        maxPixels: Long = MAX_RENDER_PIXELS,
        fullDecode: Boolean = true
    ) {
        require(file.isFile && file.length() >= 8L) { "ملف الصورة غير موجود أو فارغ: ${file.name}" }
        val signature = ByteArray(8)
        file.inputStream().use { input ->
            require(
                input.read(signature) == 8 &&
                    signature.contentEquals(byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10))
            ) {
                "محتوى الملف ليس PNG صالحاً: ${file.name}"
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) {
            "تعذر قراءة أبعاد صورة PNG أو أن الملف تالف: ${file.name}"
        }
        require(
            bounds.outWidth <= maxDimension && bounds.outHeight <= maxDimension &&
                bounds.outWidth.toLong() * bounds.outHeight.toLong() <= maxPixels
        ) {
            "أبعاد صورة PNG تتجاوز الحدود الآمنة: ${file.name} (${bounds.outWidth}×${bounds.outHeight})"
        }
        if (fullDecode) {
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
    }

    fun validateRenderedArchive(
        bookDir: File,
        totalPdfPages: Int,
        fullDecode: Boolean = true
    ) {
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
        expected.forEach { name -> validatePngFile(File(bookDir, name), fullDecode = fullDecode) }
    }

    private fun renderPageAtomically(
        context: Context,
        pdfFile: File,
        renderer: PDFRenderer,
        document: PDDocument,
        pageIndex: Int,
        outputFile: File,
        maxDimensionPx: Int,
        maxDpi: Float,
        maxPixels: Long = MAX_RENDER_PIXELS,
        pageBitmapRendererOverride: ((document: PDDocument, pageIndex: Int, dpi: Float) -> Bitmap)? = null
    ) {
        require(pageIndex in 0 until document.numberOfPages)
        val page = document.getPage(pageIndex)
        val box = page.cropBox ?: page.mediaBox
        val dpi = calculateEffectiveDpi(box.width, box.height, maxDpi, maxDimensionPx, maxPixels)
        val predictedWidth = ceil(box.width.toDouble() * dpi / 72.0).toLong()
        val predictedHeight = ceil(box.height.toDouble() * dpi / 72.0).toLong()
        require(
            predictedWidth <= maxDimensionPx && predictedHeight <= maxDimensionPx &&
                predictedWidth * predictedHeight <= maxPixels
        ) {
            "أبعاد صفحة PDF المتوقعة تتجاوز حدود التحويل الآمنة."
        }

        val bitmap = renderBitmapWithPerPageRecovery(
            context = context,
            pdfFile = pdfFile,
            renderer = renderer,
            document = document,
            pageIndex = pageIndex,
            expectedTotalPages = document.numberOfPages,
            dpi = dpi,
            maxDimensionPx = maxDimensionPx,
            maxPixels = maxPixels,
            pageBitmapRendererOverride = pageBitmapRendererOverride
        )
        val temporary = File(outputFile.parentFile, ".${outputFile.name}.tmp")
        try {
            require(
                bitmap.width <= maxDimensionPx && bitmap.height <= maxDimensionPx &&
                    bitmap.width.toLong() * bitmap.height.toLong() <= maxPixels
            ) {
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

    private fun renderBitmapWithPerPageRecovery(
        context: Context,
        pdfFile: File,
        renderer: PDFRenderer,
        document: PDDocument,
        pageIndex: Int,
        expectedTotalPages: Int,
        dpi: Float,
        maxDimensionPx: Int,
        maxPixels: Long,
        pageBitmapRendererOverride: ((document: PDDocument, pageIndex: Int, dpi: Float) -> Bitmap)?
    ): Bitmap {
        var primaryError: Throwable? = null
        try {
            return pageBitmapRendererOverride?.invoke(document, pageIndex, dpi)
                ?: renderer.renderImageWithDPI(pageIndex, dpi)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Throwable) {
            primaryError = error
        }

        if (pageBitmapRendererOverride != null) {
            throw primaryError
        }

        // Recovery 1: retry in an isolated PDDocument instance (clears accumulated font/stream caches).
        if (primaryError is OutOfMemoryError) {
            System.gc()
        }
        val isolatedAttempt = runCatching {
            PDDocument.load(pdfFile, MemoryUsageSetting.setupTempFileOnly()).use { freshDoc ->
                PDFRenderer(freshDoc).renderImageWithDPI(pageIndex, dpi)
            }
        }
        if (isolatedAttempt.isSuccess) return isolatedAttempt.getOrThrow()

        // Recovery 2: if high DPI or OOM triggered failure, retry at a conservative safe DPI.
        if (dpi > 120f) {
            val reducedAttempt = runCatching {
                PDDocument.load(pdfFile, MemoryUsageSetting.setupTempFileOnly()).use { freshDoc ->
                    PDFRenderer(freshDoc).renderImageWithDPI(pageIndex, 120f)
                }
            }
            if (reducedAttempt.isSuccess) return reducedAttempt.getOrThrow()
        }

        // Recovery 3: on Android devices where PDFBox 2.0.27 throws internal CMap/glyph/shading
        // IndexOutOfBoundsException on specific Arabic/complex pages, render ONLY that page via
        // Android's native PdfRenderer (PDFium) after verifying identical page count.
        val nativeFallback = renderSinglePageViaAndroidPdfRenderer(
            pdfFile = pdfFile,
            pageIndex = pageIndex,
            expectedTotalPages = expectedTotalPages,
            dpi = dpi,
            maxDimensionPx = maxDimensionPx,
            maxPixels = maxPixels
        )
        if (nativeFallback != null) {
            return nativeFallback
        }

        throw primaryError
    }

    private fun renderSinglePageViaAndroidPdfRenderer(
        pdfFile: File,
        pageIndex: Int,
        expectedTotalPages: Int,
        dpi: Float,
        maxDimensionPx: Int,
        maxPixels: Long
    ): Bitmap? {
        return runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { nativeRenderer ->
                    if (nativeRenderer.pageCount != expectedTotalPages) {
                        return@runCatching null
                    }
                    nativeRenderer.openPage(pageIndex).use { page ->
                        val safeDpi = calculateEffectiveDpi(
                            widthPoints = page.width.toFloat().coerceAtLeast(1f),
                            heightPoints = page.height.toFloat().coerceAtLeast(1f),
                            maxDpi = dpi,
                            maxDimensionPx = maxDimensionPx,
                            maxPixels = maxPixels
                        )
                        val targetW = ceil(page.width.toDouble() * safeDpi / 72.0).toInt().coerceIn(1, maxDimensionPx)
                        val targetH = ceil(page.height.toDouble() * safeDpi / 72.0).toInt().coerceIn(1, maxDimensionPx)
                        if (targetW.toLong() * targetH.toLong() > maxPixels) {
                            return@runCatching null
                        }
                        val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        try {
                            Canvas(bitmap).drawColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmap
                        } catch (error: Throwable) {
                            bitmap.recycle()
                            throw error
                        }
                    }
                }
            }
        }.getOrNull()
    }
}
