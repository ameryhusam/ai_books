package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Base64
import com.example.data.workspace.UriIO
import com.example.data.workspace.DirectWorkspaceBinder
import com.example.data.workspace.RoomBookIndexProjection
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.rendering.PDFRenderer
import com.example.model.GeneratedResult
import com.example.model.LessonRef
import com.example.model.ProviderConfig
import com.example.model.ProviderType
import com.example.model.TaskType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URLEncoder
import java.security.MessageDigest
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private val PNG_SIGNATURE = byteArrayOf(
    0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
)

private fun hasPngSignature(bytes: ByteArray): Boolean =
    bytes.size >= PNG_SIGNATURE.size && PNG_SIGNATURE.indices.all { bytes[it] == PNG_SIGNATURE[it] }

enum class AiExecutionFailureKind {
    QUOTA_EXHAUSTED,
    RATE_LIMITED,
    INVALID_CREDENTIALS,
    INVALID_REQUEST,
    EMPTY_RESPONSE,
    NETWORK_ERROR,
    MODEL_UNAVAILABLE,
    PROVIDER_UNAVAILABLE
}

class AiExecutionException(
    val kind: AiExecutionFailureKind,
    message: String,
    cause: Throwable? = null
) : IllegalStateException(message, cause)

data class AiExecutionRequest(
    val prompt: String,
    val providers: List<ProviderConfig>,
    val selectedProvider: ProviderType,
    val requestedModelId: String,
    val requestedProfileId: String,
    val modelFallbackIds: List<String> = emptyList(),
    val pdfPageImagesBase64: List<String> = emptyList(),
    val pdfDocumentBase64: String? = null,
    val responseSchemaJson: String = "",
    val responseFormat: String = "text",
    val templateId: String = "",
    val templateVersion: Int = 1,
    val responseSchemaHash: String = "",
    val requestFingerprint: String = "",
    val sourcePdfHash: String = "",
    val knownPersonNames: Collection<String> = emptyList(),
    val onReserveProvider: (suspend (ProviderConfig) -> Boolean)? = null,
    val onProviderStateChanged: (suspend (providerId: String, status: String, retryAfterEpochMs: Long) -> Unit)? = null,
    val onAttemptFinished: (suspend (providerLabel: String, model: String, success: Boolean, error: String?) -> Unit)? = null
)

data class PdfDocumentPayload(val base64: String, val sha256: String, val byteCount: Int)

data class WorkspacePageImageAttachment(
    val pdfPageNumber: Int,
    val relativePath: String,
    val sha256: String,
    val base64: String
)

class AiGenerationService(
    private val context: Context? = null,
    private val client: OkHttpClient = defaultClient(),
    private val geminiEndpointBase: String = "https://generativelanguage.googleapis.com/v1beta/models"
) {

    private val json = Json { ignoreUnknownKeys = true }
    private val mediaTypeJson = "application/json; charset=utf-8".toMediaType()
    private val geminiModelRouter = GeminiModelRouter()

    open class ProviderCallException(
        message: String,
        val isTransient: Boolean,
        val httpCode: Int? = null,
        val retryAfterEpochMs: Long = 0L,
        val providerReason: String = ""
    ) : IllegalStateException(message)

    fun buildPrompt(
        lesson: LessonRef,
        task: TaskType,
        source: String,
        extra: String,
        questionCount: Int = 5,
        questionTypeIds: List<String> = emptyList(),
        questionLanguage: String = "ar",
        attachedPdfPagesCount: Int = 0,
        questionStyleHint: String = "",
        difficultyHint: String = "",
        responseSchemaJson: String = "",
        responseFormat: String = "text",
        knownPersonNames: Collection<String> = emptyList()
    ): String {
        val blueprint = BookIndexPromptRegistry.blueprintFor(task)
        val promptTemplate = context?.let { appContext ->
            appContext.assets.open(blueprint.sourcePath).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.orEmpty()
        require(context == null || promptTemplate.isNotBlank()) {
            "ملف قالب المهمة غير موجود أو فارغ: ${blueprint.sourcePath}"
        }
        val safeLesson = lesson.copy(
            bookTitle = PromptPrivacySanitizer.sanitize(lesson.bookTitle, knownPersonNames),
            unitTitle = PromptPrivacySanitizer.sanitize(lesson.unitTitle, knownPersonNames),
            title = PromptPrivacySanitizer.sanitize(lesson.title, knownPersonNames)
        )
        return BookIndexPromptRegistry.assemblePrompt(
        lesson = safeLesson,
        task = task,
        source = PromptPrivacySanitizer.sanitize(source, knownPersonNames),
        extra = PromptPrivacySanitizer.sanitize(extra, knownPersonNames),
        questionCount = questionCount,
        questionTypeIds = questionTypeIds,
        questionLanguage = questionLanguage,
        attachedPdfPagesCount = attachedPdfPagesCount,
        questionStyleHint = PromptPrivacySanitizer.sanitize(questionStyleHint, knownPersonNames),
        difficultyHint = PromptPrivacySanitizer.sanitize(difficultyHint, knownPersonNames),
        promptTemplate = promptTemplate,
        responseSchemaJson = responseSchemaJson,
        responseFormat = responseFormat
        )
    }

    suspend fun extractLessonPdfPageImagesBase64(
        pdfPath: String?,
        maxPages: Int = 4,
        sampleAcrossDocument: Boolean = true,
        pageRange: IntRange? = null
    ): List<String> = withContext(Dispatchers.IO) {
        require(!pdfPath.isNullOrBlank()) { "مسار PDF غير محدد" }
        require(maxPages > 0) { "عدد صفحات PDF المطلوب يجب أن يكون أكبر من صفر" }

        val descriptor = if (context != null) {
            require(UriIO.exists(context, pdfPath)) { "ملف PDF الخاص بالدرس غير موجود: $pdfPath" }
            UriIO.openReadPfd(context, pdfPath)
                ?: throw IllegalStateException("تعذر فتح ملف PDF للقراءة: $pdfPath")
        } else {
            val file = File(pdfPath)
            require(file.isFile) { "ملف PDF الخاص بالدرس غير موجود: $pdfPath" }
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        }

        val encodedPages = mutableListOf<String>()
        val nativePageCount = descriptor.use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val count = renderer.pageCount
                if (count > 0) {
                    val selectedIndexes = selectTargetPageIndices(
                        totalPages = count,
                        maxPages = maxPages,
                        sampleAcrossDocument = sampleAcrossDocument,
                        pageRange = pageRange
                    )
                    selectedIndexes.forEach { pageIndex ->
                        renderer.openPage(pageIndex).use { page ->
                            val scale = (1100f / page.width.coerceAtLeast(1)).coerceAtMost(1.6f)
                            val width = (page.width * scale).toInt().coerceIn(400, 1400)
                            val height = (page.height * scale).toInt().coerceIn(500, 1800)
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            try {
                                bitmap.eraseColor(Color.WHITE)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val bytes = ByteArrayOutputStream().use { output ->
                                    check(bitmap.compress(Bitmap.CompressFormat.JPEG, 82, output)) {
                                        "تعذر ضغط صفحة PDF رقم ${pageIndex + 1}"
                                    }
                                    output.toByteArray()
                                }
                                encodedPages.add(Base64.encodeToString(bytes, Base64.NO_WRAP))
                            } finally {
                                bitmap.recycle()
                            }
                        }
                    }
                }
                count
            }
        }

        if (nativePageCount <= 0) {
            // Fallback to PDFBox rendering (supports JVM/Robolectric and PDFs where native PdfRenderer yields 0 pages)
            context?.let { PDFBoxResourceLoader.init(it.applicationContext) }
            val inputStream = if (context != null) {
                UriIO.openInputStream(context, pdfPath)
            } else {
                File(pdfPath).takeIf { it.isFile }?.inputStream()
            } ?: throw IllegalStateException("تعذر فتح ملف PDF للقراءة: $pdfPath")

            inputStream.use { stream ->
                PDDocument.load(stream, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                    val totalPages = doc.numberOfPages
                    require(totalPages > 0) { "ملف PDF لا يحتوي صفحات" }
                    val selectedIndexes = selectTargetPageIndices(
                        totalPages = totalPages,
                        maxPages = maxPages,
                        sampleAcrossDocument = sampleAcrossDocument,
                        pageRange = pageRange
                    )
                    val pdfBoxRenderer = PDFRenderer(doc)
                    selectedIndexes.forEach { pageIndex ->
                        val bitmap = pdfBoxRenderer.renderImageWithDPI(pageIndex, 96f)
                        try {
                            val bytes = ByteArrayOutputStream().use { output ->
                                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 82, output)) {
                                    "تعذر ضغط صفحة PDF رقم ${pageIndex + 1}"
                                }
                                output.toByteArray()
                            }
                            encodedPages.add(Base64.encodeToString(bytes, Base64.NO_WRAP))
                        } finally {
                            bitmap.recycle()
                        }
                    }
                }
            }
        }
        check(encodedPages.isNotEmpty()) { "تعذر استخراج صور صفحات PDF" }
        encodedPages
    }

    internal fun selectTargetPageIndices(
        totalPages: Int,
        maxPages: Int,
        sampleAcrossDocument: Boolean,
        pageRange: IntRange?
    ): List<Int> {
        require(totalPages > 0) { "ملف PDF لا يحتوي صفحات" }
        require(maxPages > 0) { "عدد صفحات PDF المطلوب يجب أن يكون أكبر من صفر" }
        return if (pageRange != null) {
            require(pageRange.first >= 1 && pageRange.last >= pageRange.first) {
                "نطاق صفحات PDF غير صالح: ${pageRange.first}–${pageRange.last}"
            }
            require(pageRange.first <= totalPages) {
                "بداية نطاق الصفحات (${pageRange.first}) تتجاوز عدد صفحات PDF ($totalPages)"
            }
            val startIdx = pageRange.first - 1
            val endIdx = pageRange.last.coerceAtMost(totalPages) - 1
            val rangeList = (startIdx..endIdx).toList()
            if (rangeList.size <= maxPages || !sampleAcrossDocument) {
                rangeList.take(maxPages)
            } else {
                (0 until maxPages).map { step ->
                    val pos = (step.toLong() * (rangeList.size - 1) / (maxPages - 1)).toInt()
                    rangeList[pos]
                }.distinct()
            }
        } else {
            val selectedCount = totalPages.coerceAtMost(maxPages)
            if (!sampleAcrossDocument || selectedCount == 1) {
                (0 until selectedCount).toList()
            } else {
                (0 until selectedCount).map { index ->
                    (index.toLong() * (totalPages - 1) / (selectedCount - 1)).toInt()
                }.distinct()
            }
        }
    }

    /**
     * Prepares AI attachments directly from canonical Workspace page images.
     * The original intake PDF is not needed once its page images have been created.
     */
    suspend fun extractWorkspaceLessonPageImagesBase64(
        workspaceRoot: String,
        bookRelativePath: String,
        pdfPageStart: Int?,
        pdfPageEnd: Int?,
        maxPages: Int = 20,
        maxTotalAttachmentBytes: Int = 16 * 1024 * 1024,
        directImageNumbering: Boolean = false
    ): List<String> = withContext(Dispatchers.IO) {
        require(maxPages > 0) { "عدد صفحات الصور المطلوب يجب أن يكون أكبر من صفر" }
        require(maxTotalAttachmentBytes > 0) { "حد حجم مرفقات الصور غير صالح." }
        val paths = RoomBookIndexProjection.lessonPageImageRelativePaths(
            bookRelativePath = bookRelativePath,
            pdfPageStart = pdfPageStart,
            pdfPageEnd = pdfPageEnd,
            directImageNumbering = directImageNumbering
        )
        require(paths.isNotEmpty()) { "لا توجد صور صفحات صالحة مرتبطة بنطاق هذا الدرس." }
        require(paths.size <= maxPages) {
            "نطاق الدرس يحتوي ${paths.size} صفحة، بينما الحد المدعوم هو $maxPages صفحة. لم يتم إسقاط أي صفحة؛ قلّص نطاق الدرس أو اختر طريقة مرفقات أخرى."
        }
        var totalAttachmentBytes = 0L
        paths.map { relativePath ->
            val bytes = if (workspaceRoot.startsWith("safroot::") ||
                (context != null && UriIO.isTreeUri(workspaceRoot))
            ) {
                val appContext = context ?: error("سياق التطبيق مطلوب لقراءة مساحة عمل SAF.")
                val safRoot = if (workspaceRoot.startsWith("safroot::")) {
                    workspaceRoot
                } else {
                    "safroot::$workspaceRoot::"
                }
                val uri = DirectWorkspaceBinder.resolveSafPackageAssetUri(appContext, safRoot, relativePath)
                    ?: error("صورة الصفحة غير موجودة في مساحة العمل: $relativePath")
                appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            } else {
                File(workspaceRoot, relativePath).takeIf { it.isFile }?.readBytes()
            } ?: error("تعذر قراءة صورة الصفحة: $relativePath")
            require(hasPngSignature(bytes)) {
                "ملف صورة الصفحة تالف أو ليس ملف PNG صالحاً: $relativePath"
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            require(bounds.outWidth > 0 && bounds.outHeight > 0) {
                "ملف صورة الصفحة تالف أو ليس صورة مدعومة: $relativePath"
            }
            val sample = generateSequence(1) { it * 2 }
                .takeWhile { bounds.outWidth / it > 1400 || bounds.outHeight / it > 1800 }
                .lastOrNull() ?: 1
            val bitmap = BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
            ) ?: error("تعذر فك ترميز صورة الصفحة: $relativePath")
            try {
                val jpeg = ByteArrayOutputStream().use { output ->
                    check(bitmap.compress(Bitmap.CompressFormat.JPEG, 82, output)) {
                        "تعذر تجهيز صورة الصفحة للإرسال: $relativePath"
                    }
                    output.toByteArray()
                }
                val encoded = Base64.encodeToString(jpeg, Base64.NO_WRAP)
                // Count the actual ASCII Base64 payload sent in the JSON request, not only
                // the compressed JPEG bytes (Base64 adds roughly one third overhead).
                totalAttachmentBytes += encoded.length
                require(totalAttachmentBytes <= maxTotalAttachmentBytes) {
                    "تجاوزت صور الدرس حد حجم حمولة المرفقات المدعوم ($maxTotalAttachmentBytes بايت بعد الترميز). لم يتم إسقاط أي صفحة؛ قلّص نطاق الدرس أو استخدم مرفق PDF إذا كان متاحاً."
                }
                encoded
            } finally {
                bitmap.recycle()
            }
        }
    }

    /**
     * Prepares every explicitly selected TOC page from the registered book image archive.
     * Unlike lesson attachments, this path never samples or truncates the requested range and
     * never falls back to the original PDF or OCR. PDF page 1 (cover) is excluded.
     */
    suspend fun extractWorkspaceTocPageImages(
        workspaceRoot: String,
        bookRelativePath: String,
        pdfPageStart: Int,
        pdfPageEnd: Int,
        maxPages: Int = 20
    ): List<WorkspacePageImageAttachment> = withContext(Dispatchers.IO) {
        require(pdfPageStart >= 2 && pdfPageEnd >= pdfPageStart) {
            "نطاق صفحات الفهرس غير صالح؛ يجب أن يبدأ من صفحة PDF 2 أو بعدها."
        }
        require(maxPages in 1..20) { "الحد الأقصى المسموح لصفحات الفهرس في الطلب الواحد هو 20 صفحة." }
        val pageCount = pdfPageEnd - pdfPageStart + 1
        require(pageCount <= maxPages) {
            "النطاق المحدد يحتوي $pageCount صفحة، بينما الحد الأقصى لهذا الطلب هو $maxPages. قلّص النطاق؛ لن يتم إسقاط صفحات تلقائياً."
        }
        val paths = (pdfPageStart..pdfPageEnd).map { pageNumber ->
            pageNumber to (RoomBookIndexProjection.pageImageRelativePath(bookRelativePath, pageNumber)
                ?: error("تعذر تحديد مسار صورة صفحة PDF رقم $pageNumber."))
        }
        require(paths.map { it.second }.distinct().size == paths.size) {
            "توجد مسارات صور مكررة ضمن نطاق الفهرس المحدد."
        }
        paths.map { (pageNumber, relativePath) ->
            val bytes = if (workspaceRoot.startsWith("safroot::") ||
                (context != null && UriIO.isTreeUri(workspaceRoot))
            ) {
                val appContext = context ?: error("سياق التطبيق مطلوب لقراءة مساحة عمل SAF.")
                val safRoot = if (workspaceRoot.startsWith("safroot::")) workspaceRoot else "safroot::$workspaceRoot::"
                val uri = DirectWorkspaceBinder.resolveSafPackageAssetUri(appContext, safRoot, relativePath)
                    ?: error("صورة صفحة الفهرس غير موجودة في مساحة العمل: $relativePath")
                appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            } else {
                File(workspaceRoot, relativePath).takeIf { it.isFile }?.readBytes()
            } ?: error("صورة صفحة الفهرس غير موجودة أو تعذر قراءتها: $relativePath")
            require(bytes.isNotEmpty()) { "ملف صورة صفحة الفهرس فارغ: $relativePath" }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            require(bounds.outWidth > 0 && bounds.outHeight > 0) {
                "ملف صورة صفحة الفهرس تالف أو ليس صورة مدعومة: $relativePath"
            }
            val sample = generateSequence(1) { it * 2 }
                .takeWhile { bounds.outWidth / it > 1400 || bounds.outHeight / it > 1800 }
                .lastOrNull() ?: 1
            val bitmap = BitmapFactory.decodeByteArray(
                bytes, 0, bytes.size,
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
            ) ?: error("تعذر فك ترميز صورة صفحة الفهرس: $relativePath")
            val encoded = try {
                val jpeg = ByteArrayOutputStream().use { output ->
                    check(bitmap.compress(Bitmap.CompressFormat.JPEG, 84, output)) {
                        "تعذر تجهيز صورة صفحة الفهرس للإرسال: $relativePath"
                    }
                    output.toByteArray()
                }
                Base64.encodeToString(jpeg, Base64.NO_WRAP)
            } finally {
                bitmap.recycle()
            }
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
                .joinToString("") { "%02x".format(it) }
            WorkspacePageImageAttachment(pageNumber, relativePath, digest, encoded)
        }
    }

    suspend fun sha256LessonPdf(pdfPath: String?): String = withContext(Dispatchers.IO) {
        require(!pdfPath.isNullOrBlank()) { "مسار PDF غير محدد" }
        val input = if (context != null) {
            UriIO.openInputStream(context, pdfPath)
        } else {
            File(pdfPath).takeIf { it.isFile }?.inputStream()
        } ?: throw IllegalStateException("تعذر فتح ملف PDF لحساب البصمة")
        val digest = MessageDigest.getInstance("SHA-256")
        input.use { stream ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }

    suspend fun extractLessonPdfBase64(
        pdfPath: String?,
        maxBytes: Int = 18 * 1024 * 1024
    ): PdfDocumentPayload = withContext(Dispatchers.IO) {
        require(!pdfPath.isNullOrBlank()) { "مسار PDF غير محدد" }
        val knownLength = if (context != null) UriIO.fileLength(context, pdfPath) else File(pdfPath).length()
        require(knownLength <= maxBytes) {
            "حجم PDF (${knownLength / (1024 * 1024)} MB) يتجاوز الحد المحلي ${maxBytes / (1024 * 1024)} MB؛ اختر صفحات أقل أو ملفاً أصغر."
        }
        val bytes = if (context != null) {
            UriIO.openInputStream(context, pdfPath)?.use { readBounded(it, maxBytes) }
        } else {
            File(pdfPath).takeIf { it.isFile }?.inputStream()?.use { readBounded(it, maxBytes) }
        } ?: throw IllegalStateException("تعذر قراءة ملف PDF")
        require(bytes.isNotEmpty()) { "ملف PDF فارغ" }
        require(bytes.size <= maxBytes) {
            "حجم PDF (${bytes.size / (1024 * 1024)} MB) يتجاوز الحد المحلي ${maxBytes / (1024 * 1024)} MB؛ اختر صفحات أقل أو ملفاً أصغر."
        }
        require(bytes.size >= 5 && bytes.copyOfRange(0, 5).toString(Charsets.US_ASCII) == "%PDF-") {
            "الملف المحدد ليس PDF صالحاً"
        }
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
        PdfDocumentPayload(
            base64 = Base64.encodeToString(bytes, Base64.NO_WRAP),
            sha256 = hash,
            byteCount = bytes.size
        )
    }

    /**
     * Compatibility adapter for lesson/task callers. New feature adapters should prepare
     * their own prompt and call execute(AiExecutionRequest) directly.
     */
    suspend fun generate(
        lesson: LessonRef,
        task: TaskType,
        source: String,
        extra: String,
        providers: List<ProviderConfig>,
        selectedProvider: ProviderType,
        requestedModelId: String,
        requestedProfileId: String,
        questionCount: Int = 5,
        questionTypeIds: List<String> = emptyList(),
        questionLanguage: String = "ar",
        pdfPageImagesBase64: List<String> = emptyList(),
        questionStyleHint: String = "",
        difficultyHint: String = "",
        pdfDocumentBase64: String? = null,
        responseSchemaJson: String = "",
        responseFormat: String = "text",
        templateId: String = "",
        templateVersion: Int = 1,
        responseSchemaHash: String = "",
        requestFingerprint: String = "",
        sourcePdfHash: String = "",
        onReserveProvider: (suspend (ProviderConfig) -> Boolean)? = null,
        onProviderStateChanged: (suspend (providerId: String, status: String, retryAfterEpochMs: Long) -> Unit)? = null,
        onAttemptFinished: (suspend (providerLabel: String, model: String, success: Boolean, error: String?) -> Unit)? = null,
        modelFallbackIds: List<String> = emptyList()
    ): GeneratedResult {
        val prompt = withContext(Dispatchers.IO) {
            buildPrompt(
                lesson = lesson,
                task = task,
                source = source,
                extra = extra,
                questionCount = questionCount,
                questionTypeIds = questionTypeIds,
                questionLanguage = questionLanguage,
                attachedPdfPagesCount = if (!pdfDocumentBase64.isNullOrBlank()) 1 else pdfPageImagesBase64.size,
                questionStyleHint = questionStyleHint,
                difficultyHint = difficultyHint,
                responseSchemaJson = responseSchemaJson,
                responseFormat = responseFormat
            )
        }
        return execute(
            AiExecutionRequest(
                prompt = prompt,
                providers = providers,
                selectedProvider = selectedProvider,
                requestedModelId = requestedModelId,
                requestedProfileId = requestedProfileId,
                modelFallbackIds = modelFallbackIds,
                pdfPageImagesBase64 = pdfPageImagesBase64,
                pdfDocumentBase64 = pdfDocumentBase64,
                responseSchemaJson = responseSchemaJson,
                responseFormat = responseFormat,
                templateId = templateId,
                templateVersion = templateVersion,
                responseSchemaHash = responseSchemaHash,
                requestFingerprint = requestFingerprint,
                sourcePdfHash = sourcePdfHash,
                onReserveProvider = onReserveProvider,
                onProviderStateChanged = onProviderStateChanged,
                onAttemptFinished = onAttemptFinished
            )
        )
    }

    /**
     * Task-neutral provider execution. It does not know LessonRef, TaskType, Room entities,
     * question parsing, index parsing, assessment interpretation or UI destinations.
     */
    suspend fun execute(request: AiExecutionRequest): GeneratedResult = withContext(Dispatchers.IO) {
        val providers = request.providers
        val selectedProvider = request.selectedProvider
        val requestedModelId = request.requestedModelId
        val requestedProfileId = request.requestedProfileId
        val modelFallbackIds = request.modelFallbackIds
        val pdfPageImagesBase64 = request.pdfPageImagesBase64
        val pdfDocumentBase64 = request.pdfDocumentBase64
        val responseSchemaJson = request.responseSchemaJson
        val responseFormat = request.responseFormat
        val templateId = request.templateId
        val templateVersion = request.templateVersion
        val responseSchemaHash = request.responseSchemaHash
        val requestFingerprint = request.requestFingerprint
        val sourcePdfHash = request.sourcePdfHash
        val onReserveProvider = request.onReserveProvider
        val onProviderStateChanged = request.onProviderStateChanged
        val onAttemptFinished = request.onAttemptFinished
        val prompt = PromptPrivacySanitizer.sanitize(request.prompt, request.knownPersonNames)

        require(prompt.isNotBlank()) { "يجب تجهيز البرومبت قبل تنفيذ طلب AI." }
        require(requestedModelId.isNotBlank()) { "يجب اختيار نموذج من كتالوج مدير النظام." }
        require(requestedProfileId.isNotBlank()) { "يجب اختيار مفتاح API." }

        val active = ProviderRoutingPolicy.orderedProfiles(
            providers = providers,
            selectedProvider = selectedProvider,
            preferredProfileId = requestedProfileId
        )
        require(active.isNotEmpty()) {
            "لا توجد مفاتيح API مفعّلة للمزود ${selectedProvider.displayName}."
        }
        val errors = mutableListOf<String>()
        var lastFailureKind = AiExecutionFailureKind.PROVIDER_UNAVAILABLE
        val expectJson = responseFormat.equals("json", ignoreCase = true) || responseSchemaJson.isNotBlank()

        profileLoop@ for (profile in active) {
            val modelCandidates = when (profile.provider) {
                ProviderType.GEMINI -> ProviderRoutingPolicy.modelCandidates(profile, requestedModelId, modelFallbackIds)
                ProviderType.OPENAI_COMPATIBLE -> listOf(requestedModelId.trim())
            }.distinct()
            if (modelCandidates.isEmpty()) {
                errors.add("${profile.label}: لا توجد نماذج مرشحة صالحة لهذا المفتاح.")
                continue@profileLoop
            }

            var skipProfile = false
            var profileHadRetryableFailure = false

            modelLoop@ for (modelName in modelCandidates) {
                if (profile.provider == ProviderType.GEMINI &&
                    geminiModelRouter.isCoolingDown(profile.id, modelName)
                ) {
                    errors.add("${profile.label}/$modelName: النموذج في فترة تهدئة بعد ازدحام سابق.")
                    profileHadRetryableFailure = true
                    continue@modelLoop
                }

                val candidateProfile = profile.copy(
                    model = modelName,
                    fallbackModels = emptyList(),
                    strictModel = true
                )
                var attempt = 0
                var moveToNextModel = false
                var eRetryAfterEpochMs = 0L

                while (attempt < 3 && !moveToNextModel) {
                    eRetryAfterEpochMs = 0L
                    val callStart = System.currentTimeMillis()
                    try {
                        val reserved = onReserveProvider?.invoke(candidateProfile) ?: true
                        if (!reserved) {
                            val state = profile.runtimeStatus.uppercase()
                            lastFailureKind = when (state) {
                                "QUOTA_EXHAUSTED" -> AiExecutionFailureKind.QUOTA_EXHAUSTED
                                "INVALID_KEY" -> AiExecutionFailureKind.INVALID_CREDENTIALS
                                else -> AiExecutionFailureKind.PROVIDER_UNAVAILABLE
                            }
                            errors.add(
                                "${profile.label}: لم يُرسل الطلب لأن مفتاح API غير متاح حالياً (الحالة: $state)."
                            )
                            skipProfile = true
                            break@modelLoop
                        }

                        val (outputText, tokens) = callProvider(
                            profile = candidateProfile,
                            prompt = prompt,
                            pdfPageImagesBase64 = pdfPageImagesBase64,
                            pdfDocumentBase64 = if (profile.provider == ProviderType.GEMINI) pdfDocumentBase64 else null,
                            responseSchemaJson = responseSchemaJson,
                            expectJson = expectJson
                        )
                        val durationMs = (System.currentTimeMillis() - callStart).coerceAtLeast(1L)
                        notifyProviderState(onProviderStateChanged, profile.id, "ACTIVE", 0L)
                        notifyAttemptFinished(onAttemptFinished, profile.label, modelName, true, null)
                        return@withContext GeneratedResult(
                            text = outputText,
                            providerLabel = profile.label,
                            model = modelName,
                            createdAt = Instant.now().toString(),
                            durationMs = durationMs,
                            tokensUsed = tokens,
                            templateId = templateId,
                            templateVersion = templateVersion,
                            responseSchemaHash = responseSchemaHash,
                            requestFingerprint = sha256("$requestFingerprint|${profile.provider.id}|$modelName|$prompt"),
                            contentHash = sha256(outputText),
                            sourcePdfHash = sourcePdfHash,
                            promptUsed = prompt,
                            responseSchemaJson = responseSchemaJson
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: ProviderCallException) {
                        val reason = e.message?.takeIf { it.isNotBlank() } ?: "فشل"
                        errors.add("${profile.label}/$modelName (المحاولة ${attempt + 1}/3): $reason")
                        notifyAttemptFinished(onAttemptFinished, profile.label, modelName, false, reason)
                        val failureStatus = classifyProviderFailure(e, reason, profile.provider)
                        eRetryAfterEpochMs = e.retryAfterEpochMs

                        when (failureStatus) {
                            "QUOTA_EXHAUSTED" -> {
                                lastFailureKind = AiExecutionFailureKind.QUOTA_EXHAUSTED
                                notifyProviderState(onProviderStateChanged, profile.id, failureStatus, e.retryAfterEpochMs)
                                // Project ownership is not available in the key record. Keep same-provider
                                // failover for unknown projects; never infer shared quota from key identity.
                                errors.add("${profile.label}: تم تأكيد نفاد الحصة؛ ستتم تجربة مفتاح آخر للمزود نفسه لأن المشروع غير معروف.")
                                skipProfile = true
                                break@modelLoop
                            }
                            "INVALID_KEY" -> {
                                lastFailureKind = AiExecutionFailureKind.INVALID_CREDENTIALS
                                notifyProviderState(onProviderStateChanged, profile.id, failureStatus, 0L)
                                errors.add("${profile.label}: المفتاح غير صالح؛ سيتم تجربة مفتاح API آخر للمزود نفسه.")
                                skipProfile = true
                                break@modelLoop
                            }
                            "INVALID_REQUEST" -> {
                                notifyProviderState(onProviderStateChanged, profile.id, failureStatus, 0L)
                                lastFailureKind = AiExecutionFailureKind.INVALID_REQUEST
                                throw AiExecutionException(
                                    lastFailureKind,
                                    "${profile.label}/$modelName: رفض المزود الطلب بسبب إعداد أو مدخل غير صالح: $reason",
                                    e
                                )
                            }
                            "MODEL_UNAVAILABLE" -> {
                                lastFailureKind = AiExecutionFailureKind.MODEL_UNAVAILABLE
                                notifyProviderState(onProviderStateChanged, profile.id, failureStatus, 0L)
                                moveToNextModel = true
                            }
                            "RATE_LIMITED" -> {
                                lastFailureKind = AiExecutionFailureKind.RATE_LIMITED
                                if (profile.provider == ProviderType.GEMINI) {
                                    profileHadRetryableFailure = true
                                    if (attempt == 2) {
                                        // Cool down this model only; do not block sibling Gemini models on the same key.
                                        geminiModelRouter.markCoolingDown(profile.id, modelName, e.retryAfterEpochMs)
                                        notifyProviderState(onProviderStateChanged, profile.id, "MODEL_RATE_LIMITED", e.retryAfterEpochMs)
                                        moveToNextModel = true
                                    }
                                } else if (attempt == 2) {
                                    // OpenAI-compatible profiles may represent separate projects/keys.
                                    val keyCooldownUntil = e.retryAfterEpochMs.takeIf { it > 0L }
                                        ?: (System.currentTimeMillis() + 60_000L)
                                    notifyProviderState(onProviderStateChanged, profile.id, failureStatus, keyCooldownUntil)
                                    skipProfile = true
                                    break@modelLoop
                                }
                            }
                            else -> {
                                if (!e.isTransient) {
                                    notifyProviderState(onProviderStateChanged, profile.id, failureStatus, e.retryAfterEpochMs)
                                    lastFailureKind = if (failureStatus == "EMPTY_RESPONSE") {
                                        AiExecutionFailureKind.EMPTY_RESPONSE
                                    } else {
                                        AiExecutionFailureKind.PROVIDER_UNAVAILABLE
                                    }
                                    throw AiExecutionException(
                                        lastFailureKind,
                                        "${profile.label}/$modelName: فشل غير قابل لإعادة المحاولة: $reason",
                                        e
                                    )
                                }
                                profileHadRetryableFailure = true
                                if (attempt == 2) {
                                    if (profile.provider == ProviderType.GEMINI) {
                                        moveToNextModel = true
                                    } else {
                                        skipProfile = true
                                        break@modelLoop
                                    }
                                }
                            }
                        }
                    } catch (e: IOException) {
                        val reason = e.message?.takeIf { it.isNotBlank() } ?: "خطأ شبكة"
                        errors.add("${profile.label}/$modelName (المحاولة ${attempt + 1}/3): $reason")
                        notifyAttemptFinished(onAttemptFinished, profile.label, modelName, false, reason)
                        notifyProviderState(onProviderStateChanged, profile.id, "NETWORK_ERROR", 0L)
                        lastFailureKind = AiExecutionFailureKind.NETWORK_ERROR
                        profileHadRetryableFailure = true
                        if (attempt == 2) {
                            if (profile.provider == ProviderType.GEMINI) {
                                moveToNextModel = true
                            } else {
                                skipProfile = true
                                break@modelLoop
                            }
                        }
                    } catch (e: Exception) {
                        val reason = e.message?.takeIf { it.isNotBlank() } ?: "فشل"
                        errors.add("${profile.label}/$modelName: $reason")
                        notifyAttemptFinished(onAttemptFinished, profile.label, modelName, false, reason)
                        notifyProviderState(onProviderStateChanged, profile.id, "ERROR", 0L)
                        throw e
                    }

                    if (attempt < 2 && !moveToNextModel && !skipProfile) {
                        val exponentialDelay = (800L shl attempt).coerceAtMost(8_000L)
                        val retryAfterDelay = if (eRetryAfterEpochMs > 0L) {
                            (eRetryAfterEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
                        } else 0L
                        val retryDelay = maxOf(exponentialDelay, retryAfterDelay).coerceAtMost(30_000L)
                        delay(retryDelay + kotlin.random.Random.nextLong(0L, 251L))
                    }
                    attempt++
                }
            }

            if (skipProfile) continue@profileLoop

            if (profile.provider == ProviderType.GEMINI && profileHadRetryableFailure) {
                throw AiExecutionException(
                    AiExecutionFailureKind.RATE_LIMITED,
                    "تعذر استخدام نماذج Gemini المهيأة على الملف ${profile.label} بعد ثلاث محاولات لكل نموذج. لم يتم تدوير مفاتيح Google بسبب الازدحام؛ تدوير الملف الآخر مخصص لحالة نفاد الحصة أو عدم صلاحية المفتاح. التفاصيل: ${errors.joinToString(" | ")}"
                )
            }

            if (profile.provider == ProviderType.GEMINI && errors.isNotEmpty()) {
                throw AiExecutionException(
                    lastFailureKind,
                    "تعذر التوليد عبر Gemini بعد تجربة النماذج المهيأة: ${errors.joinToString(" | ")}"
                )
            }
        }

        throw AiExecutionException(
            lastFailureKind,
            "تعذر التوليد عبر ${selectedProvider.displayName}. جُرّبت ملفات API المفعّلة التابعة للمزود نفسه فقط. التفاصيل: ${errors.joinToString(" | ")}"
        )
    }

    /**
     * Sends a small, task-neutral request directly to the selected provider profile.
     * This path intentionally bypasses generation routing, templates, PDF handling,
     * usage tracking, draft persistence and cross-provider fallback.
     */
    suspend fun testProviderConnection(profile: ProviderConfig): String = withContext(Dispatchers.IO) {
        if (profile.apiKey.isBlank() || profile.model.isBlank()) {
            throw IllegalArgumentException("يلزم نموذج صالح للاختبار ومفتاح API للمزود")
        }
        val started = System.currentTimeMillis()
        val reply = try {
            callProvider(
                profile = profile,
                prompt = "أجب بكلمة واحدة فقط: جاهز",
                pdfPageImagesBase64 = emptyList(),
                pdfDocumentBase64 = null,
                responseSchemaJson = "",
                expectJson = false
            ).first
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: ProviderCallException) {
            val failureCode = classifyProviderFailure(error, error.message.orEmpty(), profile.provider)
            val kind = when (failureCode) {
                "INVALID_KEY" -> AiExecutionFailureKind.INVALID_CREDENTIALS
                "QUOTA_EXHAUSTED" -> AiExecutionFailureKind.QUOTA_EXHAUSTED
                "RATE_LIMITED" -> AiExecutionFailureKind.RATE_LIMITED
                "MODEL_UNAVAILABLE" -> AiExecutionFailureKind.MODEL_UNAVAILABLE
                "INVALID_REQUEST" -> AiExecutionFailureKind.INVALID_REQUEST
                "EMPTY_RESPONSE" -> AiExecutionFailureKind.EMPTY_RESPONSE
                else -> AiExecutionFailureKind.PROVIDER_UNAVAILABLE
            }
            val safeDetail = error.message.orEmpty().replace(profile.apiKey, "[مفتاح مخفي]")
            throw AiExecutionException(
                kind,
                "فشل اختبار ${profile.provider.displayName} / ${profile.model}: ${failureLabel(kind)}.\nالتفاصيل: ${safeDetail}",
                error
            )
        } catch (error: IOException) {
            throw AiExecutionException(
                AiExecutionFailureKind.NETWORK_ERROR,
                "فشل اختبار ${profile.provider.displayName} / ${profile.model}: تعذر الاتصال بالشبكة.\nالتفاصيل: ${error.message.orEmpty().replace(profile.apiKey, "[مفتاح مخفي]")}",
                error
            )
        }
        if (reply.isBlank()) {
            throw AiExecutionException(
                AiExecutionFailureKind.EMPTY_RESPONSE,
                "فشل اختبار ${profile.provider.displayName} / ${profile.model}: أعاد النموذج استجابة فارغة."
            )
        }
        val elapsed = (System.currentTimeMillis() - started).coerceAtLeast(1L)
        val safeReply = reply.replace(profile.apiKey, "[مفتاح مخفي]")
        "نجح اختبار API\nالمزود: ${profile.provider.displayName} (${profile.label})\nالنموذج: ${profile.model}\nزمن الاستجابة: ${elapsed} ms\n\nاستجابة النموذج:\n${safeReply}"
    }

    private fun failureLabel(kind: AiExecutionFailureKind): String = when (kind) {
        AiExecutionFailureKind.QUOTA_EXHAUSTED -> "حصة API مستنفدة"
        AiExecutionFailureKind.RATE_LIMITED -> "تجاوز حد الطلبات أو النموذج مزدحم"
        AiExecutionFailureKind.INVALID_CREDENTIALS -> "مفتاح API غير صالح أو غير مخول"
        AiExecutionFailureKind.INVALID_REQUEST -> "إعدادات الطلب غير صالحة"
        AiExecutionFailureKind.EMPTY_RESPONSE -> "لم يُرجع النموذج محتوى نصياً"
        AiExecutionFailureKind.NETWORK_ERROR -> "تعذر الاتصال بالشبكة"
        AiExecutionFailureKind.MODEL_UNAVAILABLE -> "النموذج غير متاح لهذا المزود أو المفتاح"
        AiExecutionFailureKind.PROVIDER_UNAVAILABLE -> "المزود غير متاح أو رفض الطلب"
    }

    /**
     * Telemetry/state callbacks must never discard a provider response or interrupt
     * same-provider failover. Cancellation is the only callback exception rethrown.
     */
    private suspend fun notifyProviderState(
        callback: (suspend (providerId: String, status: String, retryAfterEpochMs: Long) -> Unit)?,
        providerId: String,
        status: String,
        retryAfterEpochMs: Long
    ) {
        try {
            callback?.invoke(providerId, status, retryAfterEpochMs)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // Provider execution remains authoritative; diagnostic persistence is best-effort.
        }
    }

    private suspend fun notifyAttemptFinished(
        callback: (suspend (providerLabel: String, model: String, success: Boolean, error: String?) -> Unit)?,
        providerLabel: String,
        model: String,
        success: Boolean,
        error: String?
    ) {
        try {
            callback?.invoke(providerLabel, model, success, error)
        } catch (failure: CancellationException) {
            throw failure
        } catch (_: Exception) {
            // A telemetry write failure must not hide the response returned by the provider.
        }
    }

    private suspend fun callProvider(
        profile: ProviderConfig,
        prompt: String,
        pdfPageImagesBase64: List<String>,
        pdfDocumentBase64: String?,
        responseSchemaJson: String,
        expectJson: Boolean
    ): Pair<String, Int> {
        return when (profile.provider) {
            ProviderType.GEMINI -> callGemini(profile, prompt, pdfPageImagesBase64, pdfDocumentBase64, responseSchemaJson, expectJson)
            ProviderType.OPENAI_COMPATIBLE -> callOpenAiCompatible(profile, prompt, pdfPageImagesBase64, expectJson)
        }
    }

    private suspend fun callGemini(
        profile: ProviderConfig,
        prompt: String,
        pdfPageImagesBase64: List<String>,
        pdfDocumentBase64: String?,
        responseSchemaJson: String,
        expectJson: Boolean
    ): Pair<String, Int> {
        val encodedModel = URLEncoder.encode(profile.model.trim(), StandardCharsets.UTF_8.name())
            .replace("+", "%20")
        val url = "${geminiEndpointBase.trimEnd('/')}/$encodedModel:generateContent"

        val payload = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        add(buildJsonObject {
                            put("text", prompt)
                        })
                        if (!pdfDocumentBase64.isNullOrBlank()) {
                            add(buildJsonObject {
                                put("inlineData", buildJsonObject {
                                    put("mimeType", "application/pdf")
                                    put("data", pdfDocumentBase64)
                                })
                            })
                        } else pdfPageImagesBase64.forEach { base64Jpeg ->
                            add(buildJsonObject {
                                put("inlineData", buildJsonObject {
                                    put("mimeType", "image/jpeg")
                                    put("data", base64Jpeg)
                                })
                            })
                        }
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("temperature", 0.3)
                if (expectJson) {
                    put("responseMimeType", "application/json")
                    val providerSchema = runCatching {
                        json.parseToJsonElement(responseSchemaJson).jsonObject
                    }.getOrNull()?.takeIf { schema ->
                        schema["type"] != null && schema["properties"] != null
                    }?.let { normalizeGeminiSchema(it) as? JsonObject }
                    if (providerSchema != null) put("responseSchema", providerSchema)
                }
            })
        }.toString()

        val request = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .addHeader("x-goog-api-key", profile.apiKey.trim())
            .post(payload.toRequestBody(mediaTypeJson))
            .build()

        executeCancellable(request).use { response ->
            val rawBody = response.body?.string().orEmpty()
            val jsonObj = runCatching { json.parseToJsonElement(rawBody).jsonObject }.getOrNull()
            if (!response.isSuccessful) {
                val errorObject = jsonObj?.get("error") as? JsonObject
                val errMsg = (errorObject?.get("message") as? JsonPrimitive)?.contentOrNull
                    ?: "Gemini HTTP ${response.code}"
                val providerReason = extractGeminiErrorSignals(errorObject)
                throw ProviderCallException(
                    message = errMsg,
                    isTransient = isTransientHttp(response.code),
                    httpCode = response.code,
                    retryAfterEpochMs = retryAfterEpochMs(response),
                    providerReason = providerReason
                )
            }

            val candidates = jsonObj?.get("candidates") as? JsonArray
            val firstCandidate = candidates?.firstOrNull() as? JsonObject
            val contentObj = firstCandidate?.get("content") as? JsonObject
            val parts = contentObj?.get("parts") as? JsonArray
            val text = parts?.joinToString("") { part ->
                ((part as? JsonObject)?.get("text") as? JsonPrimitive)?.contentOrNull.orEmpty()
            }.orEmpty()
            val tokens = (jsonObj?.get("usageMetadata") as? JsonObject)
                ?.get("totalTokenCount")
                ?.let { it as? JsonPrimitive }
                ?.intOrNull
                ?: 0

            if (text.isBlank()) {
                val finishReason = (firstCandidate?.get("finishReason") as? JsonPrimitive)?.contentOrNull.orEmpty()
                val blockReason = ((jsonObj?.get("promptFeedback") as? JsonObject)
                    ?.get("blockReason") as? JsonPrimitive)?.contentOrNull.orEmpty()
                val diagnostic = listOf(
                    "لم يُرجع Gemini محتوى نصياً قابلاً للاستخراج",
                    finishReason.takeIf { it.isNotBlank() }?.let { "finishReason=$it" },
                    blockReason.takeIf { it.isNotBlank() }?.let { "blockReason=$it" }
                ).filterNotNull().joinToString("؛ ")
                throw ProviderCallException(
                    message = diagnostic,
                    isTransient = false,
                    providerReason = listOf(finishReason, blockReason).filter { it.isNotBlank() }.joinToString(" ")
                )
            }
            return text to tokens
        }
    }

    private suspend fun callOpenAiCompatible(
        profile: ProviderConfig,
        prompt: String,
        pdfPageImagesBase64: List<String>,
        expectJson: Boolean
    ): Pair<String, Int> {
        val cleanBase = profile.baseUrl.trim().trimEnd('/')
        if (cleanBase.isBlank()) {
            throw ProviderCallException("يرجى إدخال Base URL صالح", isTransient = false)
        }
        if (!OpenAiEndpointPolicy.isAllowed(cleanBase)) {
            throw ProviderCallException(OpenAiEndpointPolicy.VALIDATION_MESSAGE_AR, isTransient = false)
        }
        val url = "$cleanBase/chat/completions"

        val payload = buildJsonObject {
            put("model", profile.model.trim())
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", "Educational content author. Respond in Arabic.")
                })
                add(buildJsonObject {
                    put("role", "user")
                    if (pdfPageImagesBase64.isEmpty()) {
                        put("content", prompt)
                    } else {
                        put("content", buildJsonArray {
                            add(buildJsonObject {
                                put("type", "text")
                                put("text", prompt)
                            })
                            pdfPageImagesBase64.forEach { base64Jpeg ->
                                add(buildJsonObject {
                                    put("type", "image_url")
                                    put("image_url", buildJsonObject {
                                        put("url", "data:image/jpeg;base64,$base64Jpeg")
                                    })
                                })
                            }
                        })
                    }
                })
            })
            put("temperature", 0.3)
            if (expectJson) {
                put("response_format", buildJsonObject {
                    put("type", "json_object")
                })
            }
        }.toString()

        val request = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .addHeader("Authorization", "Bearer ${profile.apiKey.trim()}")
            .post(payload.toRequestBody(mediaTypeJson))
            .build()

        executeCancellable(request).use { response ->
            val rawBody = response.body?.string().orEmpty()
            val jsonObj = runCatching { json.parseToJsonElement(rawBody).jsonObject }.getOrNull()
            if (!response.isSuccessful) {
                val errorObject = jsonObj?.get("error") as? JsonObject
                val errMsg = (errorObject?.get("message") as? JsonPrimitive)?.contentOrNull
                    ?: "API HTTP ${response.code}"
                val providerReason = listOf("type", "code", "param")
                    .mapNotNull { key -> (errorObject?.get(key) as? JsonPrimitive)?.contentOrNull }
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                throw ProviderCallException(
                    message = errMsg,
                    isTransient = isTransientHttp(response.code),
                    httpCode = response.code,
                    retryAfterEpochMs = retryAfterEpochMs(response),
                    providerReason = providerReason
                )
            }

            val choices = jsonObj?.get("choices") as? JsonArray
            val firstChoice = choices?.firstOrNull() as? JsonObject
            val messageObj = firstChoice?.get("message") as? JsonObject
            val content = messageObj?.get("content")
            val text = when (content) {
                is JsonPrimitive -> content.contentOrNull.orEmpty()
                is JsonArray -> content.joinToString("") { segment ->
                    val item = segment as? JsonObject
                    ((item?.get("text") as? JsonPrimitive)?.contentOrNull).orEmpty()
                }
                else -> ""
            }
            val tokens = (jsonObj?.get("usage") as? JsonObject)
                ?.get("total_tokens")
                ?.let { it as? JsonPrimitive }
                ?.intOrNull
                ?: 0

            if (text.isBlank()) {
                val finishReason = (firstChoice?.get("finish_reason") as? JsonPrimitive)?.contentOrNull.orEmpty()
                val refusal = (messageObj?.get("refusal") as? JsonPrimitive)?.contentOrNull.orEmpty()
                throw ProviderCallException(
                    message = listOf(
                        "لم يُرجع OpenAI-compatible محتوى نصياً قابلاً للاستخراج",
                        finishReason.takeIf { it.isNotBlank() }?.let { "finish_reason=$it" },
                        refusal.takeIf { it.isNotBlank() }?.let { "refusal=$it" }
                    ).filterNotNull().joinToString("؛ "),
                    isTransient = false,
                    providerReason = listOf(finishReason, refusal).filter { it.isNotBlank() }.joinToString(" ")
                )
            }
            return text to tokens
        }
    }

    private suspend fun executeCancellable(request: Request): Response =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation {
                call.cancel()
            }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(e)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    if (continuation.isActive) {
                        continuation.resume(response)
                    } else {
                        response.close()
                    }
                }
            })
        }

    private fun readBounded(input: InputStream, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= maxBytes) {
                "حجم PDF يتجاوز الحد المحلي ${maxBytes / (1024 * 1024)} MB؛ اختر صفحات أقل أو ملفاً أصغر."
            }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    /**
     * Projects the canonical schema into Gemini's supported Schema dialect.
     * additionalProperties remains enforced by TemplateOutputValidator, but must
     * not be sent to Gemini, including at nested properties/items levels.
     */
    internal fun normalizeGeminiSchema(element: JsonElement): JsonElement = when (element) {
        is JsonObject -> JsonObject(element.entries.mapNotNull { (key, value) ->
            when {
                key == "additionalProperties" -> null
                key == "type" && value is JsonPrimitive -> key to JsonPrimitive(value.content.uppercase())
                else -> key to normalizeGeminiSchema(value)
            }
        }.toMap())
        is JsonArray -> JsonArray(element.map(::normalizeGeminiSchema))
        else -> element
    }

    private fun extractGeminiErrorSignals(error: JsonObject?): String {
        if (error == null) return ""
        val status = (error["status"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val details = (error["details"] as? JsonArray).orEmpty()
        val reasons = details.mapNotNull { detail ->
            val item = detail as? JsonObject ?: return@mapNotNull null
            listOf("reason", "domain", "metadata")
                .mapNotNull { key -> item[key]?.toString() }
                .takeIf { it.isNotEmpty() }
                ?.joinToString(" ")
        }
        return (listOf(status) + reasons).filter { it.isNotBlank() }.joinToString(" ")
    }

    private fun classifyProviderFailure(
        error: ProviderCallException,
        message: String,
        provider: ProviderType
    ): String {
        val signals = "${error.providerReason} $message".lowercase()
        val explicitQuotaSignal = Regex(
            "quota_exceeded|quota exceeded|quota exhausted|daily quota|insufficient quota|insufficient_quota|" +
                "billing limit|billing_hard_limit|exceeded your current quota|" +
                "per.?day.*per.?project.*per.?model|generate.?requests.*per.?day.*per.?project.*per.?model|" +
                "free.?tier.*requests.*per.?day"
        ).containsMatchIn(signals)
        // RESOURCE_EXHAUSTED alone is ambiguous. Treat it as quota exhaustion only
        // when Google's structured error details identify a quota metric/id/dimension.
        val resourceExhaustedWithQuotaDetails =
            Regex("\\bresource_exhausted\\b").containsMatchIn(signals) &&
                Regex("quota.?id|quota.?metric|quota.?dimension|quota.?limit|per.?project|per.?day")
                    .containsMatchIn(signals)
        return when {
            explicitQuotaSignal || resourceExhaustedWithQuotaDetails -> "QUOTA_EXHAUSTED"
            error.httpCode == 401 ||
                Regex("invalid api.?key|api key not valid|api.?key_invalid|unauthorized|authentication failed")
                    .containsMatchIn(signals) -> "INVALID_KEY"
            error.httpCode == 404 ||
                Regex("model.*(not found|does not exist)|model_not_found|unsupported model|unknown model")
                    .containsMatchIn(signals) -> "MODEL_UNAVAILABLE"
            Regex("لم يُرجع .* محتوى نصياً|استجابة فارغة|empty response")
                .containsMatchIn(signals) -> "EMPTY_RESPONSE"
            error.httpCode == 400 -> "INVALID_REQUEST"
            Regex("rate_limit_exceeded|rate.?limit|too many requests|requests per minute|tokens per minute|retry after")
                .containsMatchIn(signals) -> "RATE_LIMITED"
            error.httpCode == 429 -> "RATE_LIMITED"
            else -> "ERROR"
        }
    }

    private fun retryAfterEpochMs(response: Response): Long {
        val now = System.currentTimeMillis()
        val header = response.header("Retry-After")?.trim().orEmpty()
        val retryAt = header.toLongOrNull()?.let { seconds ->
            now + seconds.coerceAtLeast(1L) * 1000L
        } ?: runCatching {
            ZonedDateTime.parse(header, DateTimeFormatter.RFC_1123_DATE_TIME)
                .toInstant()
                .toEpochMilli()
        }.getOrNull()

        return retryAt?.coerceAtLeast(now + 1_000L) ?: 0L
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    private fun isTransientHttp(code: Int): Boolean {
        return code == 408 || code == 429 || code >= 500
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
