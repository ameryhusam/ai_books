package com.example.domain.content

import com.example.model.LessonTextChunkRecord
import com.example.model.LessonTextExtractionStatus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.security.MessageDigest
import java.time.Instant

data class ParsedLessonTextSection(
    val heading: String,
    val body: String
)

data class ParsedLessonTextResult(
    val isValidJson: Boolean,
    val title: String,
    val sourcePages: String,
    val sections: List<ParsedLessonTextSection>,
    val combinedText: String,
    val extractionStatus: LessonTextExtractionStatus,
    val missingPages: List<String>,
    val warnings: List<String>,
    val validationErrors: List<String> = emptyList()
) {
    val isApprovedReady: Boolean
        get() = isValidJson && combinedText.isNotBlank() && validationErrors.isEmpty()
}

enum class GenerationSourceKind(val labelAr: String) {
    SAVED_LESSON_TEXT("نص الدرس المحفوظ في قاعدة البيانات"),
    USER_SUPPLIED_TEXT("نص المصدر المُدخل يدوياً"),
    WORKSPACE_IMAGES("صور صفحات الدرس في مساحة العمل"),
    WORKSPACE_PDF("ملف PDF مُجمّع من صور مساحة العمل"),
    MISSING("لا يوجد مصدر متاح")
}

data class GenerationSourceDecision(
    val kind: GenerationSourceKind,
    val effectiveSourceText: String,
    val shouldAttachWorkspaceMedia: Boolean,
    val usedSavedText: Boolean,
    val extractionStatus: LessonTextExtractionStatus? = null,
    val warnings: List<String> = emptyList()
)

object LessonTextExtractionParser {
    const val DEFAULT_CHUNK_MAX_CHARS = 36_000
    const val MAX_FIRESTORE_SAFE_UTF8_BYTES = 850_000

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun resolveGenerationSource(
        isLessonTextExtractionTask: Boolean,
        forceReextractFromImages: Boolean,
        storedLessonText: String,
        storedExtractionStatus: LessonTextExtractionStatus?,
        storedMissingPages: List<String>,
        userSuppliedSourceText: String,
        userWantsMediaAttachment: Boolean,
        hasWorkspacePageRange: Boolean,
        mediaModeIsPdf: Boolean = false
    ): GenerationSourceDecision {
        val cleanStored = storedLessonText.trim()
        val cleanUser = userSuppliedSourceText.trim()

        // Explicit extraction/re-extraction of LESSON_TEXT always prefers workspace images when available.
        if (isLessonTextExtractionTask && (cleanStored.isBlank() || forceReextractFromImages)) {
            return if (hasWorkspacePageRange) {
                GenerationSourceDecision(
                    kind = if (mediaModeIsPdf) GenerationSourceKind.WORKSPACE_PDF else GenerationSourceKind.WORKSPACE_IMAGES,
                    effectiveSourceText = if (forceReextractFromImages) "" else cleanUser,
                    shouldAttachWorkspaceMedia = true,
                    usedSavedText = false
                )
            } else if (cleanUser.isNotBlank()) {
                GenerationSourceDecision(
                    kind = GenerationSourceKind.USER_SUPPLIED_TEXT,
                    effectiveSourceText = cleanUser,
                    shouldAttachWorkspaceMedia = false,
                    usedSavedText = false
                )
            } else {
                GenerationSourceDecision(
                    kind = GenerationSourceKind.MISSING,
                    effectiveSourceText = "",
                    shouldAttachWorkspaceMedia = false,
                    usedSavedText = false,
                    warnings = listOf("لا تتوفر صور صفحات الدرس ولا نص مصدر لاستخراج النص.")
                )
            }
        }

        // Saved DB lesson text is ALWAYS the primary source for downstream AI generation.
        if (cleanStored.isNotBlank() && !isLessonTextExtractionTask) {
            val warnings = buildList {
                if (storedExtractionStatus == LessonTextExtractionStatus.PARTIAL) {
                    add("نص الدرس المحفوظ غير مكتمل (استخراج جزئي)؛ تحقق من الصفحات المفقودة قبل الاعتماد.")
                }
                if (storedMissingPages.isNotEmpty()) {
                    add("صفحات غير مقروءة أو مفقودة مسجّلة: ${storedMissingPages.joinToString("، ")}.")
                }
            }
            return GenerationSourceDecision(
                kind = GenerationSourceKind.SAVED_LESSON_TEXT,
                effectiveSourceText = cleanStored,
                shouldAttachWorkspaceMedia = false,
                usedSavedText = true,
                extractionStatus = storedExtractionStatus ?: LessonTextExtractionStatus.COMPLETE,
                warnings = warnings
            )
        }

        // If user explicitly provided manual source text (without stored DB text), prefer it unless they explicitly requested images.
        if (cleanUser.isNotBlank() && !userWantsMediaAttachment) {
            return GenerationSourceDecision(
                kind = GenerationSourceKind.USER_SUPPLIED_TEXT,
                effectiveSourceText = cleanUser,
                shouldAttachWorkspaceMedia = false,
                usedSavedText = false
            )
        }

        if (cleanUser.isNotBlank() && !hasWorkspacePageRange) {
            return GenerationSourceDecision(
                kind = GenerationSourceKind.USER_SUPPLIED_TEXT,
                effectiveSourceText = cleanUser,
                shouldAttachWorkspaceMedia = false,
                usedSavedText = false
            )
        }

        if (hasWorkspacePageRange && (userWantsMediaAttachment || cleanUser.isBlank())) {
            return GenerationSourceDecision(
                kind = if (mediaModeIsPdf) GenerationSourceKind.WORKSPACE_PDF else GenerationSourceKind.WORKSPACE_IMAGES,
                effectiveSourceText = cleanUser,
                shouldAttachWorkspaceMedia = true,
                usedSavedText = false
            )
        }

        return if (cleanUser.isNotBlank()) {
            GenerationSourceDecision(
                kind = GenerationSourceKind.USER_SUPPLIED_TEXT,
                effectiveSourceText = cleanUser,
                shouldAttachWorkspaceMedia = false,
                usedSavedText = false
            )
        } else {
            GenerationSourceDecision(
                kind = GenerationSourceKind.MISSING,
                effectiveSourceText = "",
                shouldAttachWorkspaceMedia = false,
                usedSavedText = false,
                warnings = listOf("لا يوجد نص محفوظ في قاعدة البيانات ولا صور متاحة في مساحة العمل.")
            )
        }
    }

    fun parseStructured(rawText: String): ParsedLessonTextResult {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return ParsedLessonTextResult(
                isValidJson = false,
                title = "",
                sourcePages = "",
                sections = emptyList(),
                combinedText = "",
                extractionStatus = LessonTextExtractionStatus.FAILED,
                missingPages = emptyList(),
                warnings = emptyList(),
                validationErrors = listOf("الاستجابة فارغة ولا تحتوي نص الدرس.")
            )
        }
        val unwrapped = stripMarkdownCodeFence(trimmed)
        val obj = runCatching { json.parseToJsonElement(unwrapped) as? JsonObject }.getOrNull()
        if (obj == null) {
            return ParsedLessonTextResult(
                isValidJson = false,
                title = "",
                sourcePages = "",
                sections = emptyList(),
                combinedText = trimmed,
                extractionStatus = LessonTextExtractionStatus.FAILED,
                missingPages = emptyList(),
                warnings = listOf("الاستجابة ليست بصيغة JSON مطابقة للمخطط القياسي لنص الدرس."),
                validationErrors = listOf("تعذر تحليل مخرج استخراج النص ككائن JSON صالح؛ راجع الصيغة أو أعد الاستخراج من صور الدرس.")
            )
        }

        val title = (obj["title"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        val sourcePages = (obj["sourcePages"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        val plainText = (obj["plainText"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        val sections = (obj["sections"] as? JsonArray)?.mapNotNull { el ->
            val sec = el as? JsonObject ?: return@mapNotNull null
            val heading = (sec["heading"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            val body = (sec["body"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (heading.isBlank() && body.isBlank()) null
            else ParsedLessonTextSection(heading = heading, body = body)
        }.orEmpty()

        val missingPages = extractStringList(obj, "missingPages", "unreadablePages")
        val warnings = extractStringList(obj, "warnings", "missingNotes").toMutableList()
        val rawStatus = (obj["extractionStatus"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        val parsedStatus = LessonTextExtractionStatus.fromId(rawStatus)

        val sectionsText = sections.joinToString("\n\n") { sec ->
            when {
                sec.heading.isNotBlank() && sec.body.isNotBlank() -> "## ${sec.heading}\n${sec.body}"
                sec.heading.isNotBlank() -> "## ${sec.heading}"
                else -> sec.body
            }
        }.trim()

        val combined = when {
            sectionsText.isNotBlank() && title.isNotBlank() && !sectionsText.startsWith("## $title") ->
                "$title\n\n$sectionsText"
            sectionsText.isNotBlank() -> sectionsText
            plainText.isNotBlank() -> plainText
            else -> ""
        }.trim()

        val errors = mutableListOf<String>()
        if (combined.isBlank()) {
            errors += "لا يحتوي مخرج JSON على نص مستخرج في sections أو plainText."
        }
        val effectiveStatus = when {
            combined.isBlank() -> LessonTextExtractionStatus.FAILED
            parsedStatus == LessonTextExtractionStatus.FAILED -> LessonTextExtractionStatus.FAILED
            missingPages.isNotEmpty() || parsedStatus == LessonTextExtractionStatus.PARTIAL -> {
                if (missingPages.isNotEmpty() && warnings.none { it.contains("مفقودة") || it.contains("غير مقروءة") }) {
                    warnings += "تم رصد صفحات غير مقروءة أو مفقودة: ${missingPages.joinToString("، ")}."
                }
                LessonTextExtractionStatus.PARTIAL
            }
            else -> LessonTextExtractionStatus.COMPLETE
        }

        return ParsedLessonTextResult(
            isValidJson = true,
            title = title,
            sourcePages = sourcePages,
            sections = sections,
            combinedText = combined,
            extractionStatus = effectiveStatus,
            missingPages = missingPages,
            warnings = warnings.distinct(),
            validationErrors = errors
        )
    }

    /**
     * Backward-compatible display/extraction helper: returns structured text when valid JSON,
     * otherwise returns the trimmed raw text so manual pastes/edits continue working seamlessly.
     */
    fun extractTextOrRaw(rawText: String): String {
        val parsed = parseStructured(rawText)
        return when {
            parsed.isValidJson && parsed.combinedText.isNotBlank() -> parsed.combinedText
            else -> rawText.trim()
        }
    }

    /**
     * Splits long lesson text along paragraph/section boundaries into deterministic ordered chunks
     * safe for Room storage and Firestore subcollection documents.
     */
    fun splitIntoChunks(
        workspaceId: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String,
        content: String,
        maxCharsPerChunk: Int = DEFAULT_CHUNK_MAX_CHARS,
        updatedAt: String = Instant.now().toString()
    ): List<LessonTextChunkRecord> {
        val clean = content.trim()
        if (clean.isEmpty()) return emptyList()
        val limit = maxCharsPerChunk.coerceAtLeast(200)

        val blocks = clean.split(Regex("\\n{2,}"))
        val rawChunks = mutableListOf<Pair<String, String>>()
        val buffer = StringBuilder()
        var currentHeading = ""

        fun flushBuffer() {
            val text = buffer.toString().trim('\n', '\r')
            if (text.isNotBlank()) {
                rawChunks += currentHeading to text
            }
            buffer.setLength(0)
        }

        for (rawBlock in blocks) {
            if (rawBlock.isBlank()) continue
            val block = rawBlock
            val blockHeading = block.lineSequence()
                .firstOrNull()
                ?.takeIf { it.startsWith("## ") }
                ?.removePrefix("## ")
                ?.trim()
                .orEmpty()

            if (block.length > limit) {
                flushBuffer()
                if (blockHeading.isNotBlank()) currentHeading = blockHeading
                var start = 0
                while (start < block.length) {
                    val tentativeEnd = (start + limit).coerceAtMost(block.length)
                    val end = if (tentativeEnd < block.length) {
                        val lastBreak = block.lastIndexOf('\n', tentativeEnd)
                            .takeIf { it > start + limit / 2 }
                            ?: block.lastIndexOf(' ', tentativeEnd)
                                .takeIf { it > start + limit / 2 }
                            ?: tentativeEnd
                        lastBreak
                    } else tentativeEnd
                    val slice = block.substring(start, end).trim()
                    if (slice.isNotEmpty()) {
                        rawChunks += currentHeading to slice
                    }
                    start = if (end <= start) tentativeEnd else end
                }
                continue
            }

            val separatorLen = if (buffer.isEmpty()) 0 else 2
            if (buffer.length + separatorLen + block.length > limit) {
                flushBuffer()
                if (blockHeading.isNotBlank()) currentHeading = blockHeading
            } else if (buffer.isEmpty() && blockHeading.isNotBlank()) {
                currentHeading = blockHeading
            }
            if (buffer.isNotEmpty()) buffer.append("\n\n")
            buffer.append(block)
        }
        flushBuffer()

        return rawChunks.mapIndexed { index, (heading, chunkText) ->
            LessonTextChunkRecord(
                workspaceId = workspaceId,
                bookKey = bookKey,
                unitKey = unitKey,
                lessonKey = lessonKey,
                chunkIndex = index,
                heading = heading,
                content = chunkText,
                contentHash = sha256Hex(chunkText),
                updatedAt = updatedAt
            )
        }
    }

    fun reassembleChunks(chunks: List<LessonTextChunkRecord>): String {
        if (chunks.isEmpty()) return ""
        return chunks
            .sortedBy { it.chunkIndex }
            .joinToString("\n\n") { it.content.trim('\n', '\r') }
            .trim()
    }

    fun utf8ByteSize(text: String): Int = text.toByteArray(Charsets.UTF_8).size

    fun stripMarkdownCodeFence(rawText: String): String {
        val trimmed = rawText.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewLine = trimmed.indexOf('\n')
        if (firstNewLine < 0) return trimmed.removePrefix("```").removeSuffix("```").trim()
        val afterOpen = trimmed.substring(firstNewLine + 1)
        val closingIdx = afterOpen.lastIndexOf("```")
        return if (closingIdx >= 0) afterOpen.substring(0, closingIdx).trim() else afterOpen.trim()
    }

    private fun extractStringList(obj: JsonObject, vararg keys: String): List<String> {
        val result = mutableListOf<String>()
        for (key in keys) {
            val arr = obj[key] as? JsonArray ?: continue
            arr.forEach { el ->
                val value = (el as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                if (value.isNotEmpty()) result += value
            }
        }
        return result.distinct()
    }

    private fun sha256Hex(raw: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
