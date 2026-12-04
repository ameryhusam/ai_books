package com.example.data.workspace

import android.content.Context
import com.example.model.PdfBookInfo
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.util.Locale

data class DeterministicTocParseResult(
    val draft: BookIndexIntakeDraft,
    val scannedPageRange: IntRange?,
    val extractedUnitsCount: Int,
    val extractedLessonsCount: Int,
    val extractionMethod: String,
    val warning: String? = null
)

/**
 * Offline PDF/OCR extraction & index parser (`table_of_contents` / `standard_units_lessons`).
 * Supports Arabic and English textbooks using embedded PDF text first with automatic local OCR
 * fallback for image-only pages, detecting grade, subject, component, partKey, and units/lessons
 * into the shared [BookIndexIntakeDraft] contract. Never fabricates values or auto-approves.
 */
object DeterministicTocIndexParser {

    private val TOC_MARKERS = listOf(
        "فهرس المحتويات",
        "قائمة المحتويات",
        "المحتويات",
        "الفهرس",
        "table of contents",
        "contents"
    )

    private val UNIT_ORDINAL_WORDS = mapOf(
        "الأولى" to 1, "الاولى" to 1, "الأول" to 1, "الاول" to 1,
        "الثانية" to 2, "الثاني" to 2,
        "الثالثة" to 3, "الثالث" to 3,
        "الرابعة" to 4, "الرابع" to 4,
        "الخامسة" to 5, "الخامس" to 5,
        "السادسة" to 6, "السادس" to 6,
        "السابعة" to 7, "السابع" to 7,
        "الثامنة" to 8, "الثامن" to 8,
        "التاسعة" to 9, "التاسع" to 9,
        "العاشرة" to 10, "العاشر" to 10,
        "الحادية عشرة" to 11, "الحادي عشر" to 11,
        "الثانية عشرة" to 12, "الثاني عشر" to 12
    )

    private val UNIT_HEADING_REGEX = Regex(
        pattern = """^(?:(?:الوحدة|الباب|المحور)\s+(?:الدراسية\s+)?(الأولى|الاولى|الأول|الاول|الثانية|الثاني|الثالثة|الثالث|الرابعة|الرابع|الخامسة|الخامس|السادسة|السادس|السابعة|السابع|الثامنة|الثامن|التاسعة|التاسع|العاشرة|العاشر|الحادية\s+عشرة|الثانية\s+عشرة|\d+)|(?:Unit|Chapter|Module|Section)\s+(\d+))\s*[:\-–—]?\s*(.*)$""",
        option = RegexOption.IGNORE_CASE
    )

    private val LESSON_EXPLICIT_REGEX = Regex(
        pattern = """^(?:(?:الدرس|الموضوع)\s+(?:[^\d:\-–—]+?\s*[:\-–—]|(?:الأولى|الاولى|الأول|الاول|الثانية|الثاني|الثالثة|الثالث|الرابعة|الرابع|الخامسة|الخامس|السادسة|السادس|السابعة|السابع|الثامنة|الثامن|التاسعة|التاسع|العاشرة|العاشر|الحادي\s+عشر|الحادية\s+عشرة|الثاني\s+عشر|الثانية\s+عشرة|\d+)(?:\s*[:\-–—]|\s+))|(?:Lesson|Topic)\s+\d+\s*[:\-–—]?)\s*(.*)$""",
        option = RegexOption.IGNORE_CASE
    )

    private val TRAILING_LEADER_OR_RANGE_REGEX = Regex(
        pattern = """^(.+?)\s*(?:[\.\·…_\-–—]{1,}\s*(\d{1,4})(?:\s*[-–—]\s*(\d{1,4}))?|\s+(\d{1,4})\s*[-–—]\s*(\d{1,4}))\s*$"""
    )

    private val TRAILING_STANDALONE_PAGE_REGEX = Regex(
        pattern = """^(.+?)\s+(\d{1,4})(?:\s*[-–—]\s*(\d{1,4}))?\s*$"""
    )

    private val GENERIC_NUMBERED_PREFIX_REGEX = Regex(
        pattern = """^\d{1,2}\s*[\.\-\)]\s+\S.*$"""
    )

    private val PAGE_FOOTER_NOISE_REGEX = Regex(
        pattern = """.*(?:\bpage\b|\bbody\s+page\b|(?:^|[^\p{L}\p{N}_])صفحة(?=$|[^\p{L}\p{N}_])|طبعة).*""",
        option = RegexOption.IGNORE_CASE
    )

    private val PART1_TEXT_PATTERNS = listOf(
        Regex("""(?:^|[^\p{L}\p{N}_])الجزء\s+(?:الاول|1)(?=$|[^\p{L}\p{N}_])"""),
        Regex("""(?:^|[^\p{L}\p{N}_])الكتاب\s+(?:الاول|1)(?=$|[^\p{L}\p{N}_])"""),
        Regex("""(?:^|[^\p{L}\p{N}_])الفصل\s+الدراسي\s+(?:الاول|1)(?=$|[^\p{L}\p{N}_])"""),
        Regex("""\bpart\s*(?:1|one|i)\b""", RegexOption.IGNORE_CASE),
        Regex("""\bbook\s*(?:1|one)\b""", RegexOption.IGNORE_CASE),
        Regex("""\bterm\s*(?:1|one)\b""", RegexOption.IGNORE_CASE),
        Regex("""\bsemester\s*(?:1|one)\b""", RegexOption.IGNORE_CASE),
        Regex("""\bp0?1\b""", RegexOption.IGNORE_CASE)
    )

    private val PART2_TEXT_PATTERNS = listOf(
        Regex("""(?:^|[^\p{L}\p{N}_])الجزء\s+(?:الثاني|2)(?=$|[^\p{L}\p{N}_])"""),
        Regex("""(?:^|[^\p{L}\p{N}_])الكتاب\s+(?:الثاني|2)(?=$|[^\p{L}\p{N}_])"""),
        Regex("""(?:^|[^\p{L}\p{N}_])الفصل\s+الدراسي\s+(?:الثاني|2)(?=$|[^\p{L}\p{N}_])"""),
        Regex("""\bpart\s*(?:2|two|ii)\b""", RegexOption.IGNORE_CASE),
        Regex("""\bbook\s*(?:2|two)\b""", RegexOption.IGNORE_CASE),
        Regex("""\bterm\s*(?:2|two)\b""", RegexOption.IGNORE_CASE),
        Regex("""\bsemester\s*(?:2|two)\b""", RegexOption.IGNORE_CASE),
        Regex("""\bp0?2\b""", RegexOption.IGNORE_CASE)
    )

    fun extractFromPdf(
        context: Context,
        pdfInfo: PdfBookInfo,
        templateId: String = "table_of_contents",
        tocPageRange: IntRange? = null,
        reviewerId: String? = null,
        textExtractor: PdfTextExtractor = PdfTextExtractor(context)
    ): DeterministicTocParseResult {
        val sourceFile = File(pdfInfo.storedPdfPath)
        require(sourceFile.isFile) { "ملف PDF المرحلي غير موجود: ${pdfInfo.storedPdfPath}" }

        val targetRange = resolveTargetRange(tocPageRange, pdfInfo.totalPages)
        if (targetRange != null) {
            val coverPages = if (targetRange.first > 3) (1..minOf(3, pdfInfo.totalPages)).toList() else emptyList()
            val tocResult = textExtractor.extract(sourceFile, targetRange.first, targetRange.last)
            val coverText = if (coverPages.isNotEmpty()) {
                readNativePagesText(context, sourceFile, coverPages).values.joinToString("\n")
            } else ""
            return parseFromText(
                rawText = tocResult.text,
                metadataHintText = coverText,
                pdfInfo = pdfInfo,
                templateId = templateId,
                scannedPageRange = targetRange,
                extractionMethod = tocResult.method,
                upstreamWarning = tocResult.warning,
                reviewerId = reviewerId
            )
        }

        // Auto-scan native embedded text across front/back candidate pages, and automatically run offline OCR
        // when candidate pages or cover pages are image-only.
        val candidatePages = candidateScanPages(pdfInfo.totalPages)
        val nativePageTexts = readNativePagesText(context, sourceFile, candidatePages)
        val totalNativeChars = nativePageTexts.values.sumOf { text -> text.count { !it.isWhitespace() } }
        val coverChars = (1..minOf(3, pdfInfo.totalPages)).sumOf { page ->
            nativePageTexts[page].orEmpty().count { !it.isWhitespace() }
        }

        var mergedPageTexts = nativePageTexts.toMutableMap()
        var extractionMethod = "NATIVE_PDF_TEXT"
        var upstreamWarning: String? = null

        if (totalNativeChars < 40) {
            val ocrPages = defaultOfflineOcrPages(pdfInfo.totalPages)
            val ocrResult = textExtractor.extractPages(
                pdfPathOrUri = sourceFile.absolutePath,
                pages = ocrPages,
                allowNetworkModelDownload = false
            )
            ocrResult.textByPage.forEach { (page, text) ->
                if (text.isNotBlank()) mergedPageTexts[page] = text
            }
            extractionMethod = ocrResult.method
            upstreamWarning = ocrResult.warning
        } else if (coverChars < 15) {
            // Hybrid PDF: TOC has text, cover pages might be scanned images carrying subject/grade/partKey.
            val coverPages = (1..minOf(3, pdfInfo.totalPages)).toList()
            val coverOcr = textExtractor.extractPages(
                pdfPathOrUri = sourceFile.absolutePath,
                pages = coverPages,
                allowNetworkModelDownload = false
            )
            coverOcr.textByPage.forEach { (page, text) ->
                if (text.count { !it.isWhitespace() } > mergedPageTexts[page].orEmpty().count { !it.isWhitespace() }) {
                    mergedPageTexts[page] = text
                }
            }
            if (coverOcr.ocrPages > 0 && coverOcr.textByPage.values.any { it.isNotBlank() }) {
                extractionMethod = "NATIVE_PLUS_OCR_ARA_ENG"
            }
        }

        val detectedTocPages = detectTocPages(mergedPageTexts)
        val tocSelectedPages = detectedTocPages.ifEmpty {
            mergedPageTexts.keys.filter { mergedPageTexts[it].orEmpty().isNotBlank() }.sorted()
        }
        val coverMetadataText = (1..minOf(4, pdfInfo.totalPages))
            .mapNotNull { page -> mergedPageTexts[page]?.takeIf { it.isNotBlank() } }
            .joinToString("\n\n")
        val tocCombinedText = tocSelectedPages.mapNotNull { page ->
            mergedPageTexts[page]?.takeIf { it.isNotBlank() }?.let { "[PDF page $page]\n$it" }
        }.joinToString("\n\n")

        val scannedRange = when {
            tocSelectedPages.isNotEmpty() -> tocSelectedPages.min()..tocSelectedPages.max()
            candidatePages.isNotEmpty() -> candidatePages.min()..candidatePages.max()
            else -> null
        }

        if (tocCombinedText.isBlank() && coverMetadataText.isBlank()) {
            return parseFromText(
                rawText = "",
                metadataHintText = "",
                pdfInfo = pdfInfo,
                templateId = templateId,
                scannedPageRange = scannedRange,
                extractionMethod = if (extractionMethod.startsWith("OCR_")) extractionMethod else "NATIVE_PDF_EMPTY",
                upstreamWarning = upstreamWarning
                    ?: "لم يُعثر على نص مضمن أو مخرجات OCR كافية في الصفحات التمهيدية/الختامية؛ حدد نطاق صفحات الفهرس أو استخدم الذكاء الاصطناعي.",
                reviewerId = reviewerId
            )
        }

        return parseFromText(
            rawText = tocCombinedText,
            metadataHintText = coverMetadataText,
            pdfInfo = pdfInfo,
            templateId = templateId,
            scannedPageRange = scannedRange,
            extractionMethod = extractionMethod,
            upstreamWarning = upstreamWarning,
            reviewerId = reviewerId
        )
    }

    fun parseFromText(
        rawText: String,
        pdfInfo: PdfBookInfo,
        templateId: String = "table_of_contents",
        scannedPageRange: IntRange? = null,
        extractionMethod: String = "TEXT",
        upstreamWarning: String? = null,
        reviewerId: String? = null,
        metadataHintText: String = ""
    ): DeterministicTocParseResult {
        val normalizedToc = normalizeDigits(rawText)
        val normalizedMetadataSource = normalizeDigits(
            listOf(metadataHintText, rawText).filter { it.isNotBlank() }.joinToString("\n\n")
        )
        val lines = normalizedToc.lines()
            .map { it.trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotBlank() }

        val detectedGrade = detectGrade(normalizedMetadataSource, pdfInfo.fileName)
        val detectedSubjectPair = detectSubjectAndComponent(
            text = normalizedMetadataSource,
            fileName = pdfInfo.fileName,
            detectedGradeKey = detectedGrade?.first
        )
        val layoutCandidate = detectSourceLayout(normalizedMetadataSource, pdfInfo.fileName)

        val parsedUnits = parseUnitsAndLessons(
            lines = lines,
            totalPdfPages = pdfInfo.totalPages,
            templateId = templateId,
            defaultPartProposal = layoutCandidate.partKey?.takeIf { it == "P01" || it == "P02" }
        )
        val totalLessons = parsedUnits.sumOf { it.lessons.size }

        val notes = buildList {
            scannedPageRange?.let { add("تم فحص الصفحات ${it.first}–${it.last} عبر $templateId ($extractionMethod).") }
            if (!upstreamWarning.isNullOrBlank()) add(upstreamWarning)
            if (parsedUnits.isEmpty()) {
                add("لم تُستخرج وحدات أو دروس مؤكدة من النص؛ حدد صفحات الفهرس أو استخدم الذكاء الاصطناعي/OCR.")
            } else {
                add("استُخرجت ${parsedUnits.size} وحدة و$totalLessons درساً عبر التحليل المحلي/OCR؛ راجع الأجزاء ونطاقات الصفحات قبل الاعتماد.")
            }
        }

        val cleanStemTitle = pdfInfo.fileName
            .removeSuffix(".pdf")
            .removeSuffix(".PDF")
            .trim()

        val draft = BookIndexIntakeDraft(
            sourceFileName = pdfInfo.fileName,
            sourceSha256 = pdfInfo.sha256,
            totalPdfPages = pdfInfo.totalPages,
            bookTitle = cleanStemTitle,
            gradeKey = detectedGrade?.first.orEmpty(),
            gradeName = detectedGrade?.second.orEmpty(),
            subjectKey = detectedSubjectPair.subjectKey.orEmpty(),
            subjectName = detectedSubjectPair.subjectName.orEmpty(),
            componentKey = detectedSubjectPair.componentKey,
            sourceLayout = layoutCandidate.layout,
            sourceLayoutEvidence = layoutCandidate.evidence,
            partKey = layoutCandidate.partKey,
            offset = 1,
            selectedTemplateId = templateId,
            discoveryMethod = IndexDiscoveryMethod.BUILT_IN_TEMPLATE,
            discoveryConfidence = when {
                totalLessons > 0 && detectedSubjectPair.subjectKey != null && detectedGrade != null -> 0.78
                totalLessons > 0 -> 0.65
                else -> null
            },
            units = parsedUnits,
            reviewerConfirmed = false,
            reviewerId = reviewerId,
            reviewNotes = notes.joinToString("\n")
        )

        val finalWarning = when {
            !upstreamWarning.isNullOrBlank() -> upstreamWarning
            parsedUnits.isEmpty() -> "لم يتم العثور على بنية فهرس قابلة للاستخراج في الصفحات المفحوصة؛ يمكنك تحديد نطاق صفحات الفهرس أو تشغيل اكتشاف الذكاء الاصطناعي."
            else -> null
        }

        return DeterministicTocParseResult(
            draft = draft,
            scannedPageRange = scannedPageRange,
            extractedUnitsCount = parsedUnits.size,
            extractedLessonsCount = totalLessons,
            extractionMethod = extractionMethod,
            warning = finalWarning
        )
    }

    private fun resolveTargetRange(requested: IntRange?, totalPages: Int): IntRange? {
        if (requested == null || totalPages <= 0) return null
        val start = requested.first.coerceIn(1, totalPages)
        val end = requested.last.coerceIn(start, totalPages)
        return start..end
    }

    private fun candidateScanPages(totalPages: Int): List<Int> {
        if (totalPages <= 0) return emptyList()
        val front = (1..minOf(12, totalPages)).toList()
        val backStart = (totalPages - 9).coerceAtLeast(1)
        val back = (backStart..totalPages).toList()
        return (front + back).distinct().sorted()
    }

    private fun defaultOfflineOcrPages(totalPages: Int): List<Int> {
        if (totalPages <= 0) return emptyList()
        val front = (1..minOf(6, totalPages)).toList()
        val backStart = (totalPages - 3).coerceAtLeast(1)
        val back = if (totalPages > 6) (backStart..totalPages).toList() else emptyList()
        return (front + back).distinct().sorted()
    }

    private fun readNativePagesText(
        context: Context,
        sourceFile: File,
        pages: List<Int>
    ): Map<Int, String> = runCatching {
        PDFBoxResourceLoader.init(context.applicationContext)
        PDDocument.load(sourceFile, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
            val map = linkedMapOf<Int, String>()
            val stripper = PDFTextStripper().apply { sortByPosition = true }
            for (pageNum in pages) {
                if (pageNum in 1..doc.numberOfPages) {
                    stripper.startPage = pageNum
                    stripper.endPage = pageNum
                    map[pageNum] = stripper.getText(doc).trim()
                }
            }
            map
        }
    }.getOrDefault(emptyMap())

    private fun detectTocPages(pageTexts: Map<Int, String>): List<Int> {
        fun looksLikeTocLine(trimmed: String): Boolean {
            if (trimmed.isBlank()) return false
            return UNIT_HEADING_REGEX.matches(trimmed) ||
                LESSON_EXPLICIT_REGEX.matches(trimmed) ||
                TRAILING_LEADER_OR_RANGE_REGEX.matches(trimmed)
        }

        val scored = pageTexts.entries.filter { (_, text) ->
            val lower = text.lowercase(Locale.ROOT)
            val hasMarker = TOC_MARKERS.any { lower.contains(it) }
            val tocLikeLines = normalizeDigits(text).lines().count { line ->
                looksLikeTocLine(line.trim())
            }
            hasMarker || tocLikeLines >= 3
        }.map { it.key }
        if (scored.isEmpty()) return emptyList()
        val expanded = linkedSetOf<Int>()
        scored.forEach { p ->
            expanded += p
            val nextText = pageTexts[p + 1]
            if (!nextText.isNullOrBlank()) {
                val nextLower = nextText.lowercase(Locale.ROOT)
                val nextTocLines = normalizeDigits(nextText).lines().count { line ->
                    looksLikeTocLine(line.trim())
                }
                if (nextTocLines >= 2 || TOC_MARKERS.any { nextLower.contains(it) }) {
                    expanded += (p + 1)
                }
            }
        }
        return expanded.sorted()
    }

    private data class RawUnitBucket(
        val unitKey: String,
        val title: String,
        val proposedPartKey: String?,
        val evidence: String,
        val lessons: MutableList<RawLessonEntry> = mutableListOf()
    )

    private data class RawLessonEntry(
        val lessonKey: String,
        val title: String,
        val printedStart: Int,
        val printedEnd: Int?,
        val evidence: String
    )

    private fun parseUnitsAndLessons(
        lines: List<String>,
        totalPdfPages: Int,
        templateId: String,
        defaultPartProposal: String? = null
    ): List<BookIndexUnitDraft> {
        val buckets = mutableListOf<RawUnitBucket>()
        var currentUnit: RawUnitBucket? = null
        var activePartProposal: String? = defaultPartProposal
        var unitCounter = 0

        for (rawLine in lines) {
            if (rawLine.startsWith("[PDF page ") || rawLine.length < 3) continue
            val lower = rawLine.lowercase(Locale.ROOT)
            val normalizedLine = normalizeArabicForMatch(rawLine)
            if (TOC_MARKERS.any { lower == it || lower == "$it:" }) continue

            when {
                PART1_TEXT_PATTERNS.any { it.containsMatchIn(normalizedLine) } -> activePartProposal = "P01"
                PART2_TEXT_PATTERNS.any { it.containsMatchIn(normalizedLine) } -> activePartProposal = "P02"
            }

            val unitMatch = UNIT_HEADING_REGEX.matchEntire(rawLine)
            if (unitMatch != null) {
                val ordinalToken = unitMatch.groupValues[1].trim()
                val unitNumStr = unitMatch.groupValues[2].trim()
                val resolvedNumber = UNIT_ORDINAL_WORDS[ordinalToken]
                    ?: ordinalToken.toIntOrNull()
                    ?: unitNumStr.toIntOrNull()
                    ?: (++unitCounter)
                unitCounter = maxOf(unitCounter, resolvedNumber)
                val trailing = unitMatch.groupValues[3].trim()
                val cleanUnitTitle = stripTrailingPageFromTitle(trailing).ifBlank {
                    rawLine.substringBefore("...").trim()
                }
                val unitKey = "unit_${resolvedNumber.toString().padStart(2, '0')}"
                val bucket = RawUnitBucket(
                    unitKey = unitKey,
                    title = cleanUnitTitle,
                    proposedPartKey = activePartProposal,
                    evidence = if (activePartProposal != null) {
                        "وردت تحت قسم $activePartProposal في النص المفحوص (بانتظار تأكيد المراجع)"
                    } else {
                        "مستخرجة من نص الفهرس عبر القالب $templateId (بانتظار تحديد وتأكيد الجزء)"
                    }
                )
                buckets += bucket
                currentUnit = bucket
                continue
            }

            val lessonCandidate = extractLessonLine(rawLine, totalPdfPages, allowGenericNumberedLine = currentUnit != null)
            if (lessonCandidate != null) {
                val targetUnit = currentUnit ?: run {
                    unitCounter++
                    val fallbackUnit = RawUnitBucket(
                        unitKey = "unit_${unitCounter.toString().padStart(2, '0')}",
                        title = "الوحدة $unitCounter",
                        proposedPartKey = activePartProposal,
                        evidence = "وحدة تجميعية مقترحة لعدم وجود عنوان وحدة صريح قبل الدرس الأول (تحتاج مراجعة)"
                    )
                    buckets += fallbackUnit
                    currentUnit = fallbackUnit
                    fallbackUnit
                }
                val lessonNum = targetUnit.lessons.size + 1
                targetUnit.lessons += RawLessonEntry(
                    lessonKey = "lesson_${lessonNum.toString().padStart(2, '0')}",
                    title = lessonCandidate.first,
                    printedStart = lessonCandidate.second,
                    printedEnd = lessonCandidate.third,
                    evidence = "صفحة مطبوعة مستخرجة من الفهرس (${lessonCandidate.second}" +
                        (lessonCandidate.third?.let { "–$it" } ?: "") + ")"
                )
            }
        }

        val nonEmptyBuckets = buckets.filter { it.lessons.isNotEmpty() }
        if (nonEmptyBuckets.isEmpty()) return emptyList()

        for (i in 0 until nonEmptyBuckets.size - 1) {
            val currentBucket = nonEmptyBuckets[i]
            val nextBucket = nonEmptyBuckets[i + 1]
            val lastLesson = currentBucket.lessons.lastOrNull()
            val firstNextLesson = nextBucket.lessons.firstOrNull()
            if (lastLesson != null && firstNextLesson != null) {
                val lastEnd = lastLesson.printedEnd ?: lastLesson.printedStart
                val nextStart = firstNextLesson.printedStart
                if (nextStart > lastEnd + 1) {
                    val hasReview = currentBucket.lessons.any { l ->
                        val t = l.title.lowercase(Locale.ROOT)
                        t.contains("تقويم") || t.contains("مراجعة") || t.contains("اختبار") || t.contains("أسئلة") || t.contains("تمارين")
                    }
                    if (!hasReview) {
                        val reviewNum = currentBucket.lessons.size + 1
                        currentBucket.lessons.add(
                            RawLessonEntry(
                                lessonKey = "lesson_${reviewNum.toString().padStart(2, '0')}",
                                title = "تقويم ومراجعة الوحدة",
                                printedStart = lastEnd + 1,
                                printedEnd = nextStart - 1,
                                evidence = "مستخرجة آلياً من فارق الصفحات بين الوحدات (ص ${lastEnd + 1}–${nextStart - 1})"
                            )
                        )
                    }
                }
            }
        }

        val flatLessons = nonEmptyBuckets.flatMap { it.lessons }
        val inferredEndByEntry = IdentityHashMapCompat<RawLessonEntry, Int?>()
        for (i in flatLessons.indices) {
            val current = flatLessons[i]
            val explicitEnd = current.printedEnd?.takeIf { it >= current.printedStart && it <= totalPdfPages }
            val nextStart = flatLessons.getOrNull(i + 1)?.printedStart
            val computedEnd = explicitEnd ?: if (nextStart != null && nextStart > current.printedStart) {
                (nextStart - 1).coerceAtMost(totalPdfPages)
            } else if (nextStart != null && nextStart == current.printedStart) {
                current.printedStart
            } else {
                null
            }
            inferredEndByEntry[current] = computedEnd
        }

        return nonEmptyBuckets.map { bucket ->
            BookIndexUnitDraft(
                unitKey = bucket.unitKey,
                title = bucket.title,
                partKey = null,
                proposedPartKey = bucket.proposedPartKey,
                assignmentStatus = IndexAssignmentStatus.NEEDS_REVIEW,
                assignmentSource = if (bucket.proposedPartKey != null) {
                    IndexAssignmentSource.INDEX_EVIDENCE
                } else {
                    IndexAssignmentSource.DEFAULT_PROPOSAL
                },
                assignmentEvidence = bucket.evidence,
                lessons = bucket.lessons.map { entry ->
                    BookIndexLessonDraft(
                        lessonKey = entry.lessonKey,
                        title = entry.title,
                        printedPageStart = entry.printedStart,
                        printedPageEnd = inferredEndByEntry[entry],
                        pdfPageStart = null,
                        pdfPageEnd = null,
                        assignmentStatus = IndexAssignmentStatus.NEEDS_REVIEW,
                        assignmentSource = IndexAssignmentSource.INDEX_EVIDENCE,
                        assignmentEvidence = entry.evidence
                    )
                }
            )
        }
    }

    private fun parseTrailingPageInfo(line: String): Triple<String, Int, Int?>? {
        val leaderMatch = TRAILING_LEADER_OR_RANGE_REGEX.matchEntire(line)
        if (leaderMatch != null) {
            val title = leaderMatch.groupValues[1].trim().trimEnd('.', '·', '…', '-', '–', '—', ':')
            val start = leaderMatch.groupValues[2].ifBlank { leaderMatch.groupValues[4] }.toIntOrNull() ?: return null
            val end = leaderMatch.groupValues[3].ifBlank { leaderMatch.groupValues[5] }.takeIf { it.isNotBlank() }?.toIntOrNull()
            return Triple(title, start, end)
        }
        val standaloneMatch = TRAILING_STANDALONE_PAGE_REGEX.matchEntire(line) ?: return null
        val title = standaloneMatch.groupValues[1].trim().trimEnd('.', '·', '…', '-', '–', '—', ':')
        val start = standaloneMatch.groupValues[2].toIntOrNull() ?: return null
        val end = standaloneMatch.groupValues[3].takeIf { it.isNotBlank() }?.toIntOrNull()
        return Triple(title, start, end)
    }

    private fun extractLessonLine(
        line: String,
        totalPdfPages: Int,
        allowGenericNumberedLine: Boolean
    ): Triple<String, Int, Int?>? {
        val hasLeaderOrRange = TRAILING_LEADER_OR_RANGE_REGEX.matches(line)
        val parsed = parseTrailingPageInfo(line) ?: return null

        val rawTitle = parsed.first
        val startPage = parsed.second
        val endPage = parsed.third

        if (startPage !in 1..totalPdfPages) return null
        if (endPage != null && (endPage < startPage || endPage > totalPdfPages)) return null
        if (rawTitle.length < 2 || rawTitle.all { it.isDigit() }) return null

        val explicitLessonMatch = LESSON_EXPLICIT_REGEX.matchEntire(rawTitle)
        if (explicitLessonMatch != null) {
            val restTitle = explicitLessonMatch.groupValues[1].trim()
            val finalTitle = restTitle.ifBlank { rawTitle }
            return Triple(finalTitle, startPage, endPage)
        }

        if (!allowGenericNumberedLine) return null
        if (!hasLeaderOrRange && !GENERIC_NUMBERED_PREFIX_REGEX.matches(rawTitle)) return null
        if (PAGE_FOOTER_NOISE_REGEX.matches(rawTitle) || startPage > 1900) {
            return null
        }
        return Triple(rawTitle, startPage, endPage)
    }

    private fun stripTrailingPageFromTitle(raw: String): String {
        return parseTrailingPageInfo(raw)?.first ?: raw
    }

    private fun detectGrade(text: String, fileName: String = ""): Pair<String, String>? {
        val allGrades = BookMetadataMapper.allGrades()

        fun matchGradeInSource(source: String): String? {
            if (source.isBlank()) return null
            val norm = normalizeArabicForMatch(source)

            // 1. Canonical Arabic names (longest / most specific first)
            allGrades.entries.sortedByDescending { it.value.length }.firstOrNull { (_, display) ->
                norm.contains(normalizeArabicForMatch(display))
            }?.let { return it.key }

            // 2. Canonical codes G01..G12 / G1..G9 (checked 12..10 before 9..1)
            Regex("""(?:^|[^a-z0-9])(g(?:1[0-2]|0?[1-9]))(?:[^a-z0-9]|$)""", RegexOption.IGNORE_CASE)
                .find(source)
                ?.let { match ->
                    BookMetadataMapper.normalizeGradeKey(match.groupValues[1])?.let { return it }
                }

            // 3. Arabic grade phrases (with/without "الأساسي")
            val arabicGradeRules = listOf(
                "G12" to listOf("الصف الثالث الثانوي", "الثالث الثانوي", "الثاني عشر", "التوجيهي", "الصف 12"),
                "G11" to listOf("الصف الثاني الثانوي", "الثاني الثانوي", "الحادي عشر", "الصف 11"),
                "G10" to listOf("الصف الاول الثانوي", "الاول الثانوي", "الصف العاشر", "الصف 10"),
                "G09" to listOf("الصف التاسع", "التاسع الاساسي", "الصف 9"),
                "G08" to listOf("الصف الثامن", "الثامن الاساسي", "الصف 8"),
                "G07" to listOf("الصف السابع", "السابع الاساسي", "الصف 7"),
                "G06" to listOf("الصف السادس", "السادس الاساسي", "الصف 6"),
                "G05" to listOf("الصف الخامس", "الخامس الاساسي", "الصف 5"),
                "G04" to listOf("الصف الرابع", "الرابع الاساسي", "الصف 4"),
                "G03" to listOf("الصف الثالث", "الثالث الاساسي", "الصف 3"),
                "G02" to listOf("الصف الثاني", "الثاني الاساسي", "الصف 2"),
                "G01" to listOf("الصف الاول", "الاول الاساسي", "الصف 1")
            )
            for ((key, patterns) in arabicGradeRules) {
                if (patterns.any { pattern -> norm.contains(pattern) }) {
                    return key
                }
            }

            // 4. English grade phrases ("Grade 7", "10th Grade", "Year 11", "Grade Seven")
            val englishNumeric = Regex(
                """\b(?:grade|class|year)\s*[:\-]?\s*(1[0-2]|[1-9])\b|\b(1[0-2]|[1-9])(?:st|nd|rd|th)\s+grade\b""",
                RegexOption.IGNORE_CASE
            ).find(norm)
            if (englishNumeric != null) {
                val num = englishNumeric.groupValues[1].ifBlank { englishNumeric.groupValues[2] }.toIntOrNull()
                if (num != null && num in 1..12) {
                    return "G%02d".format(Locale.ROOT, num)
                }
            }

            val englishWords = listOf(
                "G12" to "twelve",
                "G11" to "eleven",
                "G10" to "ten",
                "G09" to "nine",
                "G08" to "eight",
                "G07" to "seven",
                "G06" to "six",
                "G05" to "five",
                "G04" to "four",
                "G03" to "three",
                "G02" to "two",
                "G01" to "one"
            )
            for ((key, word) in englishWords) {
                if (Regex("""\bgrade\s+$word\b""", RegexOption.IGNORE_CASE).containsMatchIn(norm)) {
                    return key
                }
            }
            return null
        }

        val key = matchGradeInSource(text) ?: matchGradeInSource(fileName) ?: return null
        return key to allGrades[key].orEmpty()
    }

    private data class SubjectComponentDetection(
        val subjectKey: String?,
        val subjectName: String?,
        val componentKey: String?
    )

    private data class SubjectCandidateRule(
        val subjectKey: String,
        val componentKey: String? = null,
        val patterns: List<Regex>
    )

    private val SUBJECT_RULES = listOf(
        SubjectCandidateRule(
            subjectKey = "QUR",
            patterns = listOf(
                Regex("القران الكريم وعلومه|القران الكريم|تلاوه القران"),
                Regex("""\b(?:holy\s+quran|quranic\s+studies|quran)\b""", RegexOption.IGNORE_CASE)
            )
        ),
        SubjectCandidateRule(
            subjectKey = "ISL",
            patterns = listOf(
                Regex("التربيه الاسلاميه|العلوم الاسلاميه"),
                Regex("""\b(?:islamic\s+education|islamic\s+studies)\b""", RegexOption.IGNORE_CASE)
            )
        ),
        SubjectCandidateRule(
            subjectKey = "ARAB",
            patterns = listOf(
                Regex("اللغه العربيه|القراءه العربيه|النحو والصرف"),
                Regex("""\b(?:arabic\s+language|arabic)\b""", RegexOption.IGNORE_CASE)
            )
        ),
        SubjectCandidateRule(
            subjectKey = "MATH",
            patterns = listOf(
                Regex("الرياضيات"),
                Regex("""\b(?:mathematics|maths|math)\b""", RegexOption.IGNORE_CASE)
            )
        ),
        SubjectCandidateRule(
            subjectKey = "SOC",
            componentKey = "GEO",
            patterns = listOf(
                Regex("الجغرافيا"),
                Regex("""\bgeography\b""", RegexOption.IGNORE_CASE)
            )
        ),
        SubjectCandidateRule(
            subjectKey = "SOC",
            componentKey = "HIST",
            patterns = listOf(
                Regex("التاريخ"),
                Regex("""\bhistory\b""", RegexOption.IGNORE_CASE)
            )
        ),
        SubjectCandidateRule(
            subjectKey = "SOC",
            componentKey = "TARBIA",
            patterns = listOf(
                Regex("التربيه الوطنيه"),
                Regex("""\b(?:national\s+education|civics)\b""", RegexOption.IGNORE_CASE)
            )
        ),
        SubjectCandidateRule(
            subjectKey = "SOC",
            patterns = listOf(
                Regex("الدراسات الاجتماعيه|الاجتماعيات"),
                Regex("""\bsocial\s+studies\b""", RegexOption.IGNORE_CASE)
            )
        ),
        SubjectCandidateRule(
            subjectKey = "ENG",
            componentKey = "COURSE",
            patterns = listOf(
                Regex("""اللغه الانجليزيه.*(?:كتاب الطالب|course)|(?:course\s*book|student'?s\s*book).*اللغه الانجليزيه""", RegexOption.IGNORE_CASE),
                Regex("""\benglish\b.*\b(?:course|student'?s\s*book)\b|\b(?:course\s*book|student'?s\s*book)\b.*\benglish\b""", RegexOption.IGNORE_CASE)
            )
        ),
        SubjectCandidateRule(
            subjectKey = "ENG",
            patterns = listOf(
                Regex("اللغه الانجليزيه"),
                Regex("""\b(?:english\s+language|english)\b""", RegexOption.IGNORE_CASE)
            )
        ),
        SubjectCandidateRule(
            subjectKey = "COMP",
            patterns = listOf(
                Regex("الحاسوب وتقنيه المعلومات|الحاسوب|تقنيه المعلومات"),
                Regex("""\b(?:computer\s+science|information\s+technology|computing|ict)\b""", RegexOption.IGNORE_CASE)
            )
        ),
        SubjectCandidateRule(
            subjectKey = "BIO",
            patterns = listOf(
                Regex("علم الاحياء|الاحياء"),
                Regex("""\bbiology\b""", RegexOption.IGNORE_CASE)
            )
        ),
        SubjectCandidateRule(
            subjectKey = "CHEM",
            patterns = listOf(
                Regex("الكيمياء"),
                Regex("""\bchemistry\b""", RegexOption.IGNORE_CASE)
            )
        ),
        SubjectCandidateRule(
            subjectKey = "PHYS",
            patterns = listOf(
                Regex("الفيزياء"),
                Regex("""\bphysics\b""", RegexOption.IGNORE_CASE)
            )
        ),
        SubjectCandidateRule(
            subjectKey = "SCI",
            patterns = listOf(
                Regex("العلوم والحياه|العلوم العامه|العلوم"),
                Regex("""\b(?:general\s+science|science)\b""", RegexOption.IGNORE_CASE)
            )
        )
    )

    private fun detectSubjectAndComponent(
        text: String,
        fileName: String,
        detectedGradeKey: String?
    ): SubjectComponentDetection {
        val allSubjects = BookMetadataMapper.allSubjects()

        fun scanSource(source: String): SubjectComponentDetection? {
            if (source.isBlank()) return null
            val norm = normalizeArabicForMatch(source)
            val matches = SUBJECT_RULES.filter { rule ->
                rule.patterns.any { pattern -> pattern.containsMatchIn(norm) }
            }
            if (matches.isEmpty()) {
                // Also support explicit canonical subject codes in filenames (e.g., MATH, SCI, PHYS)
                val codeMatch = Regex("""(?:^|[^a-z0-9])(ARAB|ISL|QUR|MATH|SOC|ENG|COMP|BIO|CHEM|PHYS|SCI)(?:[^a-z0-9]|$)""", RegexOption.IGNORE_CASE)
                    .find(source)
                    ?.groupValues?.getOrNull(1)
                    ?.uppercase(Locale.ROOT)
                if (codeMatch != null && allSubjects.containsKey(codeMatch)) {
                    val comp = detectComponentFromText(norm, codeMatch)
                    return SubjectComponentDetection(codeMatch, allSubjects[codeMatch], comp)
                }
                return null
            }

            val chosen = if (detectedGradeKey != null) {
                matches.firstOrNull { candidate ->
                    BookMetadataMapper.isValidBookIdentity(detectedGradeKey, candidate.subjectKey, candidate.componentKey)
                } ?: matches.first()
            } else {
                matches.first()
            }
            val resolvedComponent = chosen.componentKey ?: detectComponentFromText(norm, chosen.subjectKey)
            return SubjectComponentDetection(
                subjectKey = chosen.subjectKey,
                subjectName = allSubjects[chosen.subjectKey],
                componentKey = resolvedComponent
            )
        }

        return scanSource(text)
            ?: scanSource(fileName)
            ?: SubjectComponentDetection(null, null, null)
    }

    private fun detectComponentFromText(normalizedText: String, subjectKey: String): String? {
        val candidate = when (subjectKey) {
            "SOC" -> when {
                normalizedText.contains("الجغرافيا") || Regex("""\bgeography\b""", RegexOption.IGNORE_CASE).containsMatchIn(normalizedText) -> "GEO"
                normalizedText.contains("التاريخ") || Regex("""\bhistory\b""", RegexOption.IGNORE_CASE).containsMatchIn(normalizedText) -> "HIST"
                normalizedText.contains("التربيه الوطنيه") || Regex("""\b(?:national\s+education|civics)\b""", RegexOption.IGNORE_CASE).containsMatchIn(normalizedText) -> "TARBIA"
                else -> null
            }
            "ENG" -> if (normalizedText.contains("كتاب الطالب") || Regex("""\b(?:course\s*book|student'?s\s*book|\bcourse\b)\b""", RegexOption.IGNORE_CASE).containsMatchIn(normalizedText)) "COURSE" else null
            else -> null
        } ?: return null

        val checkGrade = if (subjectKey in setOf("BIO", "CHEM", "PHYS")) "G10" else "G04"
        return candidate.takeIf { BookMetadataMapper.isValidBookIdentity(checkGrade, subjectKey, it) }
    }

    private data class LayoutDetection(
        val layout: IndexSourceLayout,
        val partKey: String?,
        val evidence: String
    )

    private fun detectSourceLayout(text: String, fileName: String): LayoutDetection {
        val normalizedText = normalizeArabicForMatch(text)
        val normalizedFile = normalizeArabicForMatch(fileName)

        val textHasPart1 = PART1_TEXT_PATTERNS.any { it.containsMatchIn(normalizedText) }
        val textHasPart2 = PART2_TEXT_PATTERNS.any { it.containsMatchIn(normalizedText) }

        if (textHasPart1 && textHasPart2) {
            return LayoutDetection(
                layout = IndexSourceLayout.MERGED_PARTS_FILE,
                partKey = "BOTH",
                evidence = "ورد ذكر الجزأين (الجزء الأول والجزء الثاني / Part 1 & Part 2) داخل النص المفحوص"
            )
        }
        if (textHasPart1) {
            return LayoutDetection(
                layout = IndexSourceLayout.SINGLE_PART_FILE,
                partKey = "P01",
                evidence = "رُصد مؤشر الجزء الأول (P01) صراحةً داخل النص المفحوص دون مؤشرات للجزء الثاني ($fileName)"
            )
        }
        if (textHasPart2) {
            return LayoutDetection(
                layout = IndexSourceLayout.SINGLE_PART_FILE,
                partKey = "P02",
                evidence = "رُصد مؤشر الجزء الثاني (P02) صراحةً داخل النص المفحوص دون مؤشرات للجزء الأول ($fileName)"
            )
        }

        val filePartMatch = Regex("""(?:^|[^a-z0-9])(?:part|p)[ _.-]*0?([12])(?:[^0-9]|$)""", RegexOption.IGNORE_CASE)
            .find(normalizedFile)
        val filePart = when (filePartMatch?.groupValues?.getOrNull(1)) {
            "1" -> "P01"
            "2" -> "P02"
            else -> null
        }
        return when (filePart) {
            "P01" -> LayoutDetection(
                layout = IndexSourceLayout.UNKNOWN,
                partKey = "P01",
                evidence = "اسم الملف يشير مبدئياً إلى P01 ($fileName) — يُرجى تأكيد بنية الملف"
            )
            "P02" -> LayoutDetection(
                layout = IndexSourceLayout.UNKNOWN,
                partKey = "P02",
                evidence = "اسم الملف يشير مبدئياً إلى P02 ($fileName) — يُرجى تأكيد بنية الملف"
            )
            else -> LayoutDetection(
                layout = IndexSourceLayout.UNKNOWN,
                partKey = null,
                evidence = ""
            )
        }
    }

    private fun normalizeArabicForMatch(input: String): String {
        val digits = normalizeDigits(input).lowercase(Locale.ROOT)
        val builder = StringBuilder(digits.length)
        for (ch in digits) {
            when (ch) {
                'أ', 'إ', 'آ' -> builder.append('ا')
                'ى' -> builder.append('ي')
                'ة' -> builder.append('ه')
                in '\u064B'..'\u065F', '\u0670' -> Unit // strip Arabic diacritics
                else -> builder.append(ch)
            }
        }
        return builder.toString()
    }

    fun normalizeDigits(input: String): String {
        val builder = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '٠'..'٩' -> builder.append(('0'.code + (ch.code - '٠'.code)).toChar())
                in '۰'..'۹' -> builder.append(('0'.code + (ch.code - '۰'.code)).toChar())
                else -> builder.append(ch)
            }
        }
        return builder.toString()
    }

    private class IdentityHashMapCompat<K : Any, V> : java.util.IdentityHashMap<K, V>()
}
