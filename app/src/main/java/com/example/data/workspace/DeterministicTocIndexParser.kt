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
 * Deterministic built-in template adapter (`table_of_contents` / `standard_units_lessons`).
 * Reads embedded PDF text (or OCR via [PdfTextExtractor] when a specific TOC page range is given),
 * extracts explicit unit/lesson headings and printed page numbers, and populates the shared
 * [BookIndexIntakeDraft] contract. Never fabricates missing values or auto-approves results.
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
        pattern = """^(?:الوحدة\s+(?:الدراسية\s+)?(الأولى|الاولى|الأول|الاول|الثانية|الثاني|الثالثة|الثالث|الرابعة|الرابع|الخامسة|الخامس|السادسة|السادس|السابعة|السابع|الثامنة|الثامن|التاسعة|التاسع|العاشرة|العاشر|الحادية\s+عشرة|الثانية\s+عشرة|\d+)|Unit\s+(\d+)|Chapter\s+(\d+))\s*[:\-–—]?\s*(.*)$""",
        option = RegexOption.IGNORE_CASE
    )

    private val LESSON_EXPLICIT_REGEX = Regex(
        pattern = """^(?:الدرس\s+(?:[^\d:\-–—]+?\s*[:\-–—]|(?:الأولى|الاولى|الأول|الاول|الثانية|الثاني|الثالثة|الثالث|الرابعة|الرابع|الخامسة|الخامس|السادسة|السادس|السابعة|السابع|الثامنة|الثامن|التاسعة|التاسع|العاشرة|العاشر|الحادي\s+عشر|الحادية\s+عشرة|الثاني\s+عشر|الثانية\s+عشرة|\d+)(?:\s*[:\-–—]|\s+))|Lesson\s+\d+\s*[:\-–—]?)\s*(.*)$""",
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
        pattern = """.*(?:\bpage\b|\bbody\s+page\b|\bصفحة\b|طبعة).*""",
        option = RegexOption.IGNORE_CASE
    )

    fun extractFromPdf(
        context: Context,
        pdfInfo: PdfBookInfo,
        templateId: String = "table_of_contents",
        tocPageRange: IntRange? = null,
        reviewerId: String? = null
    ): DeterministicTocParseResult {
        val sourceFile = File(pdfInfo.storedPdfPath)
        require(sourceFile.isFile) { "ملف PDF المرحلي غير موجود: ${pdfInfo.storedPdfPath}" }

        val targetRange = resolveTargetRange(tocPageRange, pdfInfo.totalPages)
        val extractor = PdfTextExtractor(context)

        if (targetRange != null) {
            val result = extractor.extract(sourceFile, targetRange.first, targetRange.last)
            return parseFromText(
                rawText = result.text,
                pdfInfo = pdfInfo,
                templateId = templateId,
                scannedPageRange = targetRange,
                extractionMethod = result.method,
                upstreamWarning = result.warning,
                reviewerId = reviewerId
            )
        }

        // Auto-scan native embedded text across candidate front/back pages to locate the TOC
        val candidatePages = candidateScanPages(pdfInfo.totalPages)
        val pageTexts = readNativePagesText(context, sourceFile, candidatePages)
        val detectedTocPages = detectTocPages(pageTexts)
        val selectedPages = detectedTocPages.ifEmpty { candidatePages }
        val combinedText = selectedPages.mapNotNull { page ->
            pageTexts[page]?.takeIf { it.isNotBlank() }?.let { "[PDF page $page]\n$it" }
        }.joinToString("\n\n")

        val scannedRange = if (selectedPages.isNotEmpty()) {
            selectedPages.min()..selectedPages.max()
        } else null

        if (combinedText.isBlank()) {
            // Do not blindly run heavy network/OCR across the whole book; ask reviewer to specify TOC page range or use AI.
            return parseFromText(
                rawText = "",
                pdfInfo = pdfInfo,
                templateId = templateId,
                scannedPageRange = scannedRange,
                extractionMethod = "NATIVE_PDF_EMPTY",
                upstreamWarning = "لا يحتوي الملف نصاً مضمناً في الصفحات التمهيدية/الختامية؛ حدد نطاق صفحات الفهرس لتشغيل OCR أو استخدم الذكاء الاصطناعي.",
                reviewerId = reviewerId
            )
        }

        return parseFromText(
            rawText = combinedText,
            pdfInfo = pdfInfo,
            templateId = templateId,
            scannedPageRange = scannedRange,
            extractionMethod = "NATIVE_PDF_TEXT",
            upstreamWarning = null,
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
        reviewerId: String? = null
    ): DeterministicTocParseResult {
        val normalized = normalizeDigits(rawText)
        val lines = normalized.lines()
            .map { it.trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotBlank() }

        val detectedGrade = detectGrade(normalized)
        val detectedSubject = detectSubject(normalized)
        val detectedComponent = detectComponent(normalized, detectedSubject?.first)
        val layoutCandidate = detectSourceLayout(normalized, pdfInfo.fileName)

        val parsedUnits = parseUnitsAndLessons(lines, pdfInfo.totalPages, templateId)
        val totalLessons = parsedUnits.sumOf { it.lessons.size }

        val notes = buildList {
            scannedPageRange?.let { add("تم فحص الصفحات ${it.first}–${it.last} عبر القالب $templateId ($extractionMethod).") }
            if (!upstreamWarning.isNullOrBlank()) add(upstreamWarning)
            if (parsedUnits.isEmpty()) {
                add("لم تُستخرج وحدات أو دروس مؤكدة من النص؛ أضف الفهرس يدوياً أو حدد صفحات الفهرس أو استخدم AI.")
            } else {
                add("استُخرجت ${parsedUnits.size} وحدة و$totalLessons درساً عبر التحليل الحتمي؛ راجع الأجزاء ونطاقات الصفحات قبل الاعتماد.")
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
            subjectKey = detectedSubject?.first.orEmpty(),
            subjectName = detectedSubject?.second.orEmpty(),
            componentKey = detectedComponent,
            sourceLayout = layoutCandidate.layout,
            sourceLayoutEvidence = layoutCandidate.evidence,
            partKey = layoutCandidate.partKey,
            offset = 1,
            selectedTemplateId = templateId,
            discoveryMethod = IndexDiscoveryMethod.BUILT_IN_TEMPLATE,
            discoveryConfidence = if (totalLessons > 0) 0.65 else null,
            units = parsedUnits,
            reviewerConfirmed = false,
            reviewerId = reviewerId,
            reviewNotes = notes.joinToString("\n")
        )

        val finalWarning = when {
            !upstreamWarning.isNullOrBlank() -> upstreamWarning
            parsedUnits.isEmpty() -> "لم يتم العثور على بنية فهرس قابلة للاستخراج في الصفحات المفحوصة؛ يمكنك تحديد نطاق صفحات الفهرس أو التعديل يدوياً."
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
        // Include immediate continuation page only if it also contains TOC structure lines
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
        templateId: String
    ): List<BookIndexUnitDraft> {
        val buckets = mutableListOf<RawUnitBucket>()
        var currentUnit: RawUnitBucket? = null
        var activePartProposal: String? = null
        var unitCounter = 0

        for (rawLine in lines) {
            if (rawLine.startsWith("[PDF page ") || rawLine.length < 3) continue
            val lower = rawLine.lowercase(Locale.ROOT)
            if (TOC_MARKERS.any { lower == it || lower == "$it:" }) continue

            when {
                lower.contains("الجزء الأول") || lower.contains("part 1") -> activePartProposal = "P01"
                lower.contains("الجزء الثاني") || lower.contains("part 2") -> activePartProposal = "P02"
            }

            val unitMatch = UNIT_HEADING_REGEX.matchEntire(rawLine)
            if (unitMatch != null) {
                val ordinalToken = unitMatch.groupValues[1].trim()
                val unitNumStr = unitMatch.groupValues[2].ifBlank { unitMatch.groupValues[3] }.trim()
                val resolvedNumber = UNIT_ORDINAL_WORDS[ordinalToken]
                    ?: ordinalToken.toIntOrNull()
                    ?: unitNumStr.toIntOrNull()
                    ?: (++unitCounter)
                unitCounter = maxOf(unitCounter, resolvedNumber)
                val trailing = unitMatch.groupValues[4].trim()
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

        // Infer missing printedEnd sequentially using the next lesson's printedStart - 1 only when monotonic.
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
                partKey = null, // Never silently assign confirmed partKey without human review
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

    private fun detectGrade(text: String): Pair<String, String>? {
        val allGrades = BookMetadataMapper.allGrades()
        allGrades.entries.firstOrNull { (_, display) -> text.contains(display) }?.let {
            return it.key to it.value
        }
        val keyMatch = Regex("""\b(G0[1-9]|G1[0-2])\b""", RegexOption.IGNORE_CASE).find(text)
        if (keyMatch != null) {
            val key = BookMetadataMapper.normalizeGradeKey(keyMatch.groupValues[1])
            if (key != null) return key to allGrades[key].orEmpty()
        }
        return null
    }

    private fun detectSubject(text: String): Pair<String, String>? {
        val allSubjects = BookMetadataMapper.allSubjects()
        // Check longer display names first (e.g., "القرآن الكريم وعلومه" before shorter substrings)
        allSubjects.entries
            .sortedByDescending { it.value.length }
            .firstOrNull { (_, display) -> text.contains(display) }
            ?.let { return it.key to it.value }
        return null
    }

    private fun detectComponent(text: String, subjectKey: String?): String? {
        val allComponents = BookMetadataMapper.allComponents()
        val matched = allComponents.entries.firstOrNull { (_, display) -> text.contains(display) }?.key
            ?: return null
        if (subjectKey != null && !BookMetadataMapper.isValidBookIdentity("G04", subjectKey, matched) &&
            !BookMetadataMapper.isValidBookIdentity("G10", subjectKey, matched)
        ) {
            return null
        }
        return matched
    }

    private data class LayoutDetection(
        val layout: IndexSourceLayout,
        val partKey: String?,
        val evidence: String
    )

    private fun detectSourceLayout(text: String, fileName: String): LayoutDetection {
        val hasPart1 = text.contains("الجزء الأول") || Regex("""\bP01\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)
        val hasPart2 = text.contains("الجزء الثاني") || Regex("""\bP02\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)
        return when {
            hasPart1 && hasPart2 -> LayoutDetection(
                layout = IndexSourceLayout.MERGED_PARTS_FILE,
                partKey = "BOTH",
                evidence = "ورد ذكر الجزأين (الجزء الأول والجزء الثاني) داخل النص المفحوص"
            )
            hasPart1 -> LayoutDetection(
                layout = IndexSourceLayout.UNKNOWN,
                partKey = "P01",
                evidence = "رُصد مؤشر الجزء الأول في النص ($fileName) — يُرجى تأكيد ما إذا كان الملف مستقلاً (SINGLE_PART_FILE) أم مدمجاً"
            )
            hasPart2 -> LayoutDetection(
                layout = IndexSourceLayout.UNKNOWN,
                partKey = "P02",
                evidence = "رُصد مؤشر الجزء الثاني في النص ($fileName) — يُرجى تأكيد ما إذا كان الملف مستقلاً (SINGLE_PART_FILE) أم مدمجاً"
            )
            else -> LayoutDetection(
                layout = IndexSourceLayout.UNKNOWN,
                partKey = null,
                evidence = ""
            )
        }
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
