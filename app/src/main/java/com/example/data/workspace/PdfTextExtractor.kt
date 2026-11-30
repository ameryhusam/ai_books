package com.example.data.workspace

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import com.googlecode.tesseract.android.TessBaseAPI
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.rendering.PDFRenderer
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class PdfTextExtractionResult(
    val text: String,
    val method: String,
    val ocrPages: Int,
    val warning: String? = null
)

data class PdfPagesExtractionResult(
    val textByPage: Map<Int, String>,
    val method: String,
    val ocrPages: Int,
    val warning: String? = null
)

/**
 * Text-first offline-capable extraction compatible with the indexer2 intake philosophy:
 * preserve the original PDF, prefer embedded Arabic/English text per page, and run local
 * OCR (`ara+eng`) for image-only pages with PDFBox rendering fallback when native PdfRenderer
 * yields 0 pages. No extracted text is ever treated as reviewer-approved content.
 */
class PdfTextExtractor(
    private val context: Context,
    private val ocrBitmapRecognizer: ((Bitmap, Int) -> String)? = null
) {

    fun extract(pdfFile: File, startPage: Int, endPage: Int): PdfTextExtractionResult =
        extract(pdfFile.absolutePath, startPage, endPage)

    fun extract(pdfPathOrUri: String, startPage: Int, endPage: Int): PdfTextExtractionResult {
        require(UriIO.exists(context, pdfPathOrUri)) { "ملف PDF غير موجود لاستخراج النص" }
        require(startPage >= 1 && endPage >= startPage) { "نطاق صفحات PDF غير صالح" }
        val pages = (startPage..endPage).toList()
        val result = extractPages(pdfPathOrUri, pages, allowNetworkModelDownload = ocrBitmapRecognizer == null)
        val combined = pages.mapNotNull { page ->
            result.textByPage[page]?.takeIf { it.isNotBlank() }?.let { "[PDF page $page]\n$it" }
        }.joinToString("\n\n").ifBlank {
            result.textByPage.values.joinToString("\n\n").trim()
        }
        return PdfTextExtractionResult(
            text = combined,
            method = result.method,
            ocrPages = result.ocrPages,
            warning = result.warning
        )
    }

    /**
     * Extracts text per target PDF page: uses embedded PDF text when sufficient on that page,
     * and runs OCR only on pages that lack searchable text (e.g., scanned covers/TOCs).
     */
    fun extractPages(
        pdfPathOrUri: String,
        pages: List<Int>,
        allowNetworkModelDownload: Boolean = false
    ): PdfPagesExtractionResult {
        require(UriIO.exists(context, pdfPathOrUri)) { "ملف PDF غير موجود لاستخراج النص" }
        val targetPages = pages.filter { it >= 1 }.distinct().sorted()
        if (targetPages.isEmpty()) {
            return PdfPagesExtractionResult(emptyMap(), "NO_PAGES_SELECTED", 0)
        }

        val nativeByPage = linkedMapOf<Int, String>()
        var totalPdfPages = 0
        runCatching {
            PDFBoxResourceLoader.init(context.applicationContext)
            UriIO.openInputStream(context, pdfPathOrUri)?.use { stream ->
                PDDocument.load(stream, MemoryUsageSetting.setupTempFileOnly()).use { document ->
                    totalPdfPages = document.numberOfPages
                    val stripper = PDFTextStripper().apply { sortByPosition = true }
                    for (pageNum in targetPages) {
                        if (pageNum in 1..totalPdfPages) {
                            stripper.startPage = pageNum
                            stripper.endPage = pageNum
                            nativeByPage[pageNum] = stripper.getText(document).trim()
                        }
                    }
                }
            }
        }

        if (totalPdfPages > 0) {
            require(targetPages.all { it <= totalPdfPages }) { "نطاق الصفحات يتجاوز عدد صفحات PDF" }
        }

        val pagesNeedingOcr = targetPages.filter { pageNum ->
            nativeByPage[pageNum].orEmpty().count { !it.isWhitespace() } < MIN_NATIVE_TEXT_PER_PAGE
        }
        val totalNativeChars = nativeByPage.values.sumOf { text -> text.count { !it.isWhitespace() } }

        // If the requested pages already carry healthy embedded text and every page has text, skip OCR.
        if (pagesNeedingOcr.isEmpty() && totalNativeChars >= MIN_NATIVE_TEXT_CHARS) {
            return PdfPagesExtractionResult(
                textByPage = nativeByPage,
                method = "NATIVE_PDF_TEXT",
                ocrPages = 0
            )
        }

        val ocrOutcome = runCatching {
            recognizeSelectedPages(
                pdfPathOrUri = pdfPathOrUri,
                pages = pagesNeedingOcr.ifEmpty { targetPages },
                allowNetworkModelDownload = allowNetworkModelDownload
            )
        }

        return ocrOutcome.fold(
            onSuccess = { ocrByPage ->
                val merged = linkedMapOf<Int, String>()
                targetPages.forEach { page ->
                    val nativeText = nativeByPage[page].orEmpty()
                    val ocrText = ocrByPage[page].orEmpty()
                    merged[page] = if (ocrText.count { !it.isWhitespace() } > nativeText.count { !it.isWhitespace() }) {
                        ocrText
                    } else {
                        nativeText
                    }
                }
                val totalChars = merged.values.sumOf { text -> text.count { !it.isWhitespace() } }
                val usedNative = nativeByPage.values.any { it.count { c -> !c.isWhitespace() } >= MIN_NATIVE_TEXT_PER_PAGE }
                val usedOcr = ocrByPage.values.any { it.isNotBlank() }
                val method = when {
                    totalChars < MIN_OCR_TEXT_CHARS -> "OCR_LOW_CONFIDENCE"
                    usedNative && usedOcr -> "NATIVE_PLUS_OCR_ARA_ENG"
                    usedOcr -> "TESSERACT_ARA_ENG"
                    else -> "NATIVE_PDF_TEXT"
                }
                val warning = if (totalChars < MIN_OCR_TEXT_CHARS) {
                    "لم يستخرج OCR نصاً كافياً؛ حدد نطاق صفحات الفهرس بدقة أو استخدم الذكاء الاصطناعي."
                } else null
                PdfPagesExtractionResult(
                    textByPage = merged,
                    method = method,
                    ocrPages = pagesNeedingOcr.size,
                    warning = warning
                )
            },
            onFailure = { error ->
                if (totalNativeChars >= MIN_NATIVE_TEXT_CHARS) {
                    PdfPagesExtractionResult(
                        textByPage = nativeByPage,
                        method = "NATIVE_PDF_TEXT",
                        ocrPages = 0,
                        warning = null
                    )
                } else {
                    PdfPagesExtractionResult(
                        textByPage = nativeByPage,
                        method = if (error is OfflineOcrModelMissingException) "OCR_OFFLINE_MODEL_MISSING" else "OCR_REQUIRED",
                        ocrPages = 0,
                        warning = error.message ?: "تعذر استخراج النص المضمن وتشغيل OCR دون اتصال"
                    )
                }
            }
        )
    }

    private fun recognizeSelectedPages(
        pdfPathOrUri: String,
        pages: List<Int>,
        allowNetworkModelDownload: Boolean
    ): Map<Int, String> {
        val customRecognizer = ocrBitmapRecognizer
        if (customRecognizer != null) {
            return renderPagesAndRecognize(pdfPathOrUri, pages) { bitmap, pageNumber ->
                customRecognizer(bitmap, pageNumber)
            }
        }

        val tessRoot = File(context.filesDir, "tesseract").apply { mkdirs() }
        val tessData = File(tessRoot, "tessdata").apply { mkdirs() }
        val availableLanguages = resolveAvailableLanguages(tessData, allowNetworkModelDownload)
        if (availableLanguages.isEmpty()) {
            throw OfflineOcrModelMissingException(
                "ملف PDF ممسوح ضوئياً (صور دون نص مضمن)، وبيانات OCR للغتين العربية والإنجليزية (ara/eng) غير مخزنة محلياً للعمل دون اتصال."
            )
        }

        val api = TessBaseAPI()
        val langSpec = availableLanguages.joinToString("+")
        val initialized = api.init(tessRoot.absolutePath, langSpec, TessBaseAPI.OEM_LSTM_ONLY)
        if (!initialized) {
            api.recycle()
            throw IllegalStateException("تعذر تهيئة محرك Tesseract للغات ($langSpec)")
        }
        api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO)
        return try {
            renderPagesAndRecognize(pdfPathOrUri, pages) { bitmap, _ ->
                api.setImage(bitmap)
                api.getUTF8Text().orEmpty().trim()
            }
        } finally {
            api.recycle()
        }
    }

    private fun renderPagesAndRecognize(
        pdfPathOrUri: String,
        pages: List<Int>,
        recognizer: (Bitmap, Int) -> String
    ): Map<Int, String> {
        val result = linkedMapOf<Int, String>()
        var nativePageCount = 0

        val descriptor = UriIO.openReadPfd(context, pdfPathOrUri)
        if (descriptor != null) {
            descriptor.use { pfd ->
                runCatching {
                    PdfRenderer(pfd).use { renderer ->
                        nativePageCount = renderer.pageCount
                        if (nativePageCount > 0) {
                            pages.filter { it in 1..nativePageCount }.forEach { pageNumber ->
                                renderer.openPage(pageNumber - 1).use { page ->
                                    val scale = 3.0f
                                    val width = (page.width * scale).toInt().coerceIn(1200, 2600)
                                    val height = (page.height * scale).toInt().coerceIn(1500, 3400)
                                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                                    try {
                                        bitmap.eraseColor(Color.WHITE)
                                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                        val recognized = recognizer(bitmap, pageNumber).trim()
                                        if (recognized.isNotBlank()) {
                                            result[pageNumber] = recognized
                                        }
                                    } finally {
                                        bitmap.recycle()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (nativePageCount <= 0) {
            PDFBoxResourceLoader.init(context.applicationContext)
            val stream = UriIO.openInputStream(context, pdfPathOrUri)
                ?: throw IllegalStateException("تعذر فتح ملف PDF للقراءة")
            stream.use { input ->
                PDDocument.load(input, MemoryUsageSetting.setupTempFileOnly()).use { document ->
                    require(pages.all { it <= document.numberOfPages }) { "نطاق الصفحات يتجاوز عدد صفحات PDF" }
                    val pdfBoxRenderer = PDFRenderer(document)
                    pages.filter { it in 1..document.numberOfPages }.forEach { pageNumber ->
                        val bitmap = pdfBoxRenderer.renderImageWithDPI(pageNumber - 1, 180f)
                        try {
                            val recognized = recognizer(bitmap, pageNumber).trim()
                            if (recognized.isNotBlank()) {
                                result[pageNumber] = recognized
                            }
                        } finally {
                            bitmap.recycle()
                        }
                    }
                }
            }
        }

        return result
    }

    private fun resolveAvailableLanguages(tessData: File, allowNetworkDownload: Boolean): List<String> {
        val ready = mutableListOf<String>()
        for (language in listOf("ara", "eng")) {
            val target = File(tessData, "$language.traineddata")
            if (target.isFile && target.length() > MIN_MODEL_BYTES) {
                ready += language
                continue
            }
            if (copyAssetModelIfPresent(target, language)) {
                ready += language
                continue
            }
            if (allowNetworkDownload && runCatching { downloadModel(target, language) }.isSuccess) {
                ready += language
            }
        }
        return ready
    }

    private fun copyAssetModelIfPresent(target: File, language: String): Boolean {
        return runCatching {
            val assetPath = "tessdata/$language.traineddata"
            context.assets.open(assetPath).use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output)
                }
            }
            target.isFile && target.length() > MIN_MODEL_BYTES
        }.getOrElse {
            target.delete()
            false
        }
    }

    private fun downloadModel(target: File, language: String) {
        val temporary = File(target.parentFile, "$language.traineddata.download")
        val url = URL("https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/main/$language.traineddata")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            requestMethod = "GET"
        }
        try {
            check(connection.responseCode == HttpURLConnection.HTTP_OK) {
                "تعذر تنزيل بيانات OCR للغة $language (HTTP ${connection.responseCode})"
            }
            connection.inputStream.use { input ->
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        check(total <= MAX_MODEL_BYTES) { "حجم بيانات OCR غير متوقع للغة $language" }
                        output.write(buffer, 0, count)
                    }
                }
            }
            check(temporary.length() > MIN_MODEL_BYTES) { "ملف بيانات OCR للغة $language غير مكتمل" }
            if (target.exists()) target.delete()
            check(temporary.renameTo(target)) { "تعذر تثبيت بيانات OCR للغة $language" }
        } finally {
            connection.disconnect()
            temporary.delete()
        }
    }

    private class OfflineOcrModelMissingException(message: String) : IllegalStateException(message)

    companion object {
        private const val MIN_NATIVE_TEXT_PER_PAGE = 20
        private const val MIN_NATIVE_TEXT_CHARS = 40
        private const val MIN_OCR_TEXT_CHARS = 20
        private const val MIN_MODEL_BYTES = 100_000L
        private const val MAX_MODEL_BYTES = 50L * 1024L * 1024L
    }
}
