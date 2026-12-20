package com.example.data.workspace

import kotlin.math.max
import kotlin.math.min

/**
 * Computed live diagnostics for the Review and Edit screen so reviewers can verify
 * PDF page coverage, P01/P02 distribution, and overlapping ranges before final splitting.
 */
data class BookIndexCoverageSummary(
    val totalUnits: Int,
    val totalLessons: Int,
    val assignedUnits: Int,
    val assignedLessons: Int,
    val p01Units: Int,
    val p02Units: Int,
    val unassignedUnits: Int,
    val coveredPagesCount: Int,
    val totalPdfPages: Int,
    val coverageFraction: Float,
    val overlappingRanges: List<String>,
    val invalidPageLessonsCount: Int
)

/**
 * Pure, immutable state transformations and diagnostics for [BookIndexIntakeDraft]
 * used by the Review and Edit UI components and unit tests.
 */
object BookIndexDraftEditor {

    fun summarize(draft: BookIndexIntakeDraft): BookIndexCoverageSummary {
        val totalPages = (if (draft.directImageNumbering) draft.totalPdfPages - 1 else draft.totalPdfPages).coerceAtLeast(1)
        val coveredPages = BooleanArray(totalPages + 1)
        val occupiedRanges = mutableListOf<Triple<Int, Int, String>>()
        val overlaps = mutableListOf<String>()
        var invalidPages = 0
        var assignedLessons = 0

        draft.units.forEach { unit ->
            unit.lessons.forEach { lesson ->
                if (lesson.assignmentStatus == IndexAssignmentStatus.ASSIGNED) {
                    assignedLessons++
                }
                val start = draft.physicalStartPage(lesson)
                val end = draft.physicalEndPage(lesson)
                val maxPage = if (draft.directImageNumbering) draft.totalPdfPages - 1 else draft.totalPdfPages
                if (start == null || end == null || start < 1 || end < start || end > maxPage) {
                    invalidPages++
                } else {
                    for (page in start..end) {
                        coveredPages[page] = true
                    }
                    val label = "${unit.title.ifBlank { unit.unitKey }} › ${lesson.title.ifBlank { lesson.lessonKey }} ($start–$end)"
                    occupiedRanges.forEach { (prevStart, prevEnd, prevLabel) ->
                        if (max(start, prevStart) <= min(end, prevEnd)) {
                            overlaps += "تداخل صفحات بين $prevLabel و $label"
                        }
                    }
                    occupiedRanges += Triple(start, end, label)
                }
            }
        }

        val coveredCount = (1..totalPages).count { coveredPages[it] }
        val p01Units = draft.units.count { it.partKey.equals("P01", ignoreCase = true) }
        val p02Units = draft.units.count { it.partKey.equals("P02", ignoreCase = true) }
        val unassignedUnits = draft.units.count { it.partKey !in setOf("P01", "P02") }
        val assignedUnits = draft.units.count {
            it.assignmentStatus == IndexAssignmentStatus.ASSIGNED &&
                it.partKey in setOf("P01", "P02") &&
                it.assignmentEvidence.isNotBlank() &&
                it.assignmentSource in setOf(IndexAssignmentSource.INDEX_EVIDENCE, IndexAssignmentSource.REVIEWER)
        }

        return BookIndexCoverageSummary(
            totalUnits = draft.units.size,
            totalLessons = draft.units.sumOf { it.lessons.size },
            assignedUnits = assignedUnits,
            assignedLessons = assignedLessons,
            p01Units = p01Units,
            p02Units = p02Units,
            unassignedUnits = unassignedUnits,
            coveredPagesCount = coveredCount,
            totalPdfPages = draft.totalPdfPages,
            coverageFraction = (coveredCount.toFloat() / totalPages.toFloat()).coerceIn(0f, 1f),
            overlappingRanges = overlaps.distinct().take(4),
            invalidPageLessonsCount = invalidPages
        )
    }

    fun updateBookMetadata(
        draft: BookIndexIntakeDraft,
        bookTitle: String = draft.bookTitle,
        gradeKey: String = draft.gradeKey,
        gradeName: String = draft.gradeName,
        subjectKey: String = draft.subjectKey,
        subjectName: String = draft.subjectName,
        componentKey: String? = draft.componentKey
    ): BookIndexIntakeDraft = draft.copy(
        bookTitle = bookTitle,
        gradeKey = gradeKey,
        gradeName = gradeName,
        subjectKey = subjectKey,
        subjectName = subjectName,
        componentKey = componentKey?.trim()?.takeIf { it.isNotEmpty() },
        reviewerConfirmed = false
    )

    fun setSourceLayout(
        draft: BookIndexIntakeDraft,
        layout: IndexSourceLayout
    ): BookIndexIntakeDraft = when (layout) {
        IndexSourceLayout.SINGLE_PART_FILE -> {
            val part = draft.partKey?.takeIf { it in setOf("P01", "P02") } ?: "P01"
            draft.copy(
                sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
                partKey = part,
                units = draft.units.map { unit -> unit.copy(partKey = part) },
                reviewerConfirmed = false
            )
        }
        IndexSourceLayout.MERGED_PARTS_FILE -> draft.copy(
            sourceLayout = IndexSourceLayout.MERGED_PARTS_FILE,
            partKey = "BOTH",
            reviewerConfirmed = false
        )
        IndexSourceLayout.UNKNOWN -> draft.copy(
            sourceLayout = IndexSourceLayout.UNKNOWN,
            partKey = null,
            reviewerConfirmed = false
        )
    }

    fun setSinglePartKey(
        draft: BookIndexIntakeDraft,
        partKey: String
    ): BookIndexIntakeDraft {
        val cleanPart = partKey.trim().uppercase().takeIf { it in setOf("P01", "P02") } ?: return draft
        return draft.copy(
            sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
            partKey = cleanPart,
            units = draft.units.map { it.copy(partKey = cleanPart) },
            reviewerConfirmed = false
        )
    }

    fun setOffset(draft: BookIndexIntakeDraft, newOffset: Int): BookIndexIntakeDraft =
        draft.copy(offset = newOffset, reviewerConfirmed = false)

    fun adjustOffset(draft: BookIndexIntakeDraft, delta: Int): BookIndexIntakeDraft =
        setOffset(draft, draft.offset + delta)

    fun addUnit(draft: BookIndexIntakeDraft): Pair<BookIndexIntakeDraft, BookIndexUnitDraft> {
        val nextNumber = draft.units.size + 1
        var candidateKey = "unit_${nextNumber.toString().padStart(2, '0')}"
        val existingKeys = draft.units.map { it.unitKey }.toSet()
        var suffix = nextNumber
        while (candidateKey in existingKeys) {
            suffix++
            candidateKey = "unit_${suffix.toString().padStart(2, '0')}"
        }
        val defaultPart = when (draft.sourceLayout) {
            IndexSourceLayout.SINGLE_PART_FILE -> draft.partKey?.takeIf { it in setOf("P01", "P02") } ?: "P01"
            else -> "P01"
        }
        val lastCoveredPage = draft.units
            .flatMap { it.lessons }
            .mapNotNull { draft.physicalEndPage(it) }
            .maxOrNull() ?: 0
        val maxPage = (if (draft.directImageNumbering) draft.totalPdfPages - 1 else draft.totalPdfPages).coerceAtLeast(1)
        val nextStart = (lastCoveredPage + 1).coerceIn(1, maxPage)
        val newUnit = BookIndexUnitDraft(
            unitKey = candidateKey,
            title = "الوحدة $nextNumber",
            partKey = defaultPart,
            proposedPartKey = defaultPart,
            assignmentStatus = IndexAssignmentStatus.ASSIGNED,
            assignmentSource = IndexAssignmentSource.REVIEWER,
            assignmentEvidence = "أضيفت يدوياً بواسطة المراجع",
            lessons = listOf(
                BookIndexLessonDraft(
                    lessonKey = "lesson_01",
                    title = "الدرس الأول",
                    printedPageStart = nextStart.takeIf { draft.directImageNumbering },
                    printedPageEnd = nextStart.takeIf { draft.directImageNumbering },
                    pdfPageStart = nextStart.takeUnless { draft.directImageNumbering },
                    pdfPageEnd = nextStart.takeUnless { draft.directImageNumbering },
                    assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                    assignmentSource = IndexAssignmentSource.REVIEWER,
                    assignmentEvidence = "إضافة يدوية"
                )
            )
        )
        return draft.copy(units = draft.units + newUnit, reviewerConfirmed = false) to newUnit
    }

    fun removeUnit(draft: BookIndexIntakeDraft, unitIndex: Int): BookIndexIntakeDraft {
        if (unitIndex !in draft.units.indices) return draft
        val mutable = draft.units.toMutableList()
        mutable.removeAt(unitIndex)
        return draft.copy(units = mutable, reviewerConfirmed = false)
    }

    fun moveUnit(draft: BookIndexIntakeDraft, fromIndex: Int, toIndex: Int): BookIndexIntakeDraft {
        if (fromIndex !in draft.units.indices || toIndex !in draft.units.indices || fromIndex == toIndex) {
            return draft
        }
        val mutable = draft.units.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return draft.copy(units = mutable, reviewerConfirmed = false)
    }

    fun updateUnit(
        draft: BookIndexIntakeDraft,
        unitIndex: Int,
        transform: (BookIndexUnitDraft) -> BookIndexUnitDraft
    ): BookIndexIntakeDraft {
        if (unitIndex !in draft.units.indices) return draft
        val mutable = draft.units.toMutableList()
        mutable[unitIndex] = transform(mutable[unitIndex])
        return draft.copy(units = mutable, reviewerConfirmed = false)
    }

    fun assignUnitPart(
        draft: BookIndexIntakeDraft,
        unitIndex: Int,
        partKey: String
    ): BookIndexIntakeDraft {
        val cleanPart = partKey.trim().uppercase().takeIf { it in setOf("P01", "P02") } ?: return draft
        return updateUnit(draft, unitIndex) { unit ->
            unit.copy(
                partKey = cleanPart,
                assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                assignmentSource = IndexAssignmentSource.REVIEWER,
                assignmentEvidence = unit.assignmentEvidence.ifBlank {
                    "تأكيد المراجع لإسناد الوحدة إلى $cleanPart"
                }
            )
        }
    }

    fun confirmUnitAndLessons(draft: BookIndexIntakeDraft, unitIndex: Int): BookIndexIntakeDraft =
        updateUnit(draft, unitIndex) { unit ->
            val chosenPart = unit.partKey?.takeIf { it in setOf("P01", "P02") }
                ?: unit.proposedPartKey?.takeIf { it in setOf("P01", "P02") }
                ?: draft.partKey?.takeIf { it in setOf("P01", "P02") }
                ?: "P01"
            unit.copy(
                partKey = chosenPart,
                assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                assignmentSource = IndexAssignmentSource.REVIEWER,
                assignmentEvidence = unit.assignmentEvidence.ifBlank {
                    "تأكيد المراجع لإسناد الوحدة إلى $chosenPart"
                },
                lessons = unit.lessons.map { lesson ->
                    lesson.copy(
                        assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                        assignmentSource = IndexAssignmentSource.REVIEWER,
                        assignmentEvidence = lesson.assignmentEvidence.ifBlank { "اعتماد المراجع" }
                    )
                }
            )
        }

    fun confirmAllUnitsAndLessons(draft: BookIndexIntakeDraft): BookIndexIntakeDraft {
        var updated = draft
        for (idx in updated.units.indices) {
            updated = confirmUnitAndLessons(updated, idx)
        }
        val resolvedEvidence = updated.sourceLayoutEvidence.ifBlank {
            when (updated.sourceLayout) {
                IndexSourceLayout.SINGLE_PART_FILE -> "تحقق المراجع من أن الملف يمثل الجزء المستقل ${updated.partKey ?: "P01"}"
                IndexSourceLayout.MERGED_PARTS_FILE -> "تحقق المراجع من أن الملف مدمج ويحتوي الجزأين P01 و P02"
                IndexSourceLayout.UNKNOWN -> ""
            }
        }
        return updated.copy(
            sourceLayoutEvidence = resolvedEvidence,
            reviewerConfirmed = false
        )
    }

    fun addLesson(draft: BookIndexIntakeDraft, unitIndex: Int): BookIndexIntakeDraft {
        val unit = draft.units.getOrNull(unitIndex) ?: return draft
        val nextNum = unit.lessons.size + 1
        var candidateKey = "lesson_${nextNum.toString().padStart(2, '0')}"
        val existing = unit.lessons.map { it.lessonKey }.toSet()
        var suffix = nextNum
        while (candidateKey in existing) {
            suffix++
            candidateKey = "lesson_${suffix.toString().padStart(2, '0')}"
        }
        val lastEnd = unit.lessons.lastOrNull()?.let { draft.physicalEndPage(it) } ?: 0
        val maxPage = (if (draft.directImageNumbering) draft.totalPdfPages - 1 else draft.totalPdfPages).coerceAtLeast(1)
        val nextPage = (lastEnd + 1).coerceIn(1, maxPage)
        val added = BookIndexLessonDraft(
            lessonKey = candidateKey,
            title = "الدرس $nextNum",
            printedPageStart = nextPage.takeIf { draft.directImageNumbering },
            printedPageEnd = nextPage.takeIf { draft.directImageNumbering },
            pdfPageStart = nextPage.takeUnless { draft.directImageNumbering },
            pdfPageEnd = nextPage.takeUnless { draft.directImageNumbering },
            assignmentStatus = IndexAssignmentStatus.ASSIGNED,
            assignmentSource = IndexAssignmentSource.REVIEWER,
            assignmentEvidence = "إضافة يدوية"
        )
        return updateUnit(draft, unitIndex) { current ->
            current.copy(lessons = current.lessons + added)
        }
    }

    fun removeLesson(draft: BookIndexIntakeDraft, unitIndex: Int, lessonIndex: Int): BookIndexIntakeDraft {
        val unit = draft.units.getOrNull(unitIndex) ?: return draft
        if (lessonIndex !in unit.lessons.indices) return draft
        val mutable = unit.lessons.toMutableList()
        mutable.removeAt(lessonIndex)
        return updateUnit(draft, unitIndex) { current -> current.copy(lessons = mutable) }
    }

    fun moveLesson(
        draft: BookIndexIntakeDraft,
        unitIndex: Int,
        fromIndex: Int,
        toIndex: Int
    ): BookIndexIntakeDraft {
        val unit = draft.units.getOrNull(unitIndex) ?: return draft
        if (fromIndex !in unit.lessons.indices || toIndex !in unit.lessons.indices || fromIndex == toIndex) {
            return draft
        }
        val mutable = unit.lessons.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return updateUnit(draft, unitIndex) { current -> current.copy(lessons = mutable) }
    }

    fun updateLesson(
        draft: BookIndexIntakeDraft,
        unitIndex: Int,
        lessonIndex: Int,
        transform: (BookIndexLessonDraft) -> BookIndexLessonDraft
    ): BookIndexIntakeDraft {
        val unit = draft.units.getOrNull(unitIndex) ?: return draft
        if (lessonIndex !in unit.lessons.indices) return draft
        val mutable = unit.lessons.toMutableList()
        mutable[lessonIndex] = transform(mutable[lessonIndex])
        return updateUnit(draft, unitIndex) { current -> current.copy(lessons = mutable) }
    }

    /**
     * Merges a newly discovered [incoming] proposal with the reviewer's [existing] draft without
     * silently overwriting confirmed metadata, custom offset, or reviewer-assigned units/lessons.
     */
    fun mergeDiscoveredProposal(
        existing: BookIndexIntakeDraft,
        incoming: BookIndexIntakeDraft,
        preserveConfirmedEdits: Boolean = true
    ): BookIndexIntakeDraft {
        val resolvedReviewerId = existing.reviewerId?.takeIf { it.isNotBlank() } ?: incoming.reviewerId
        if (!preserveConfirmedEdits) {
            return incoming.copy(
                editionKey = existing.editionKey.ifBlank { incoming.editionKey },
                reviewerConfirmed = false,
                reviewerId = resolvedReviewerId
            )
        }

        val defaultStem = existing.sourceFileName
            .removeSuffix(".pdf")
            .removeSuffix(".PDF")
            .trim()
        val hasCustomBookTitle = existing.bookTitle.isNotBlank() &&
            existing.bookTitle.trim() != defaultStem
        val hasConfirmedStructure = existing.reviewerConfirmed ||
            existing.units.any { it.assignmentSource == IndexAssignmentSource.REVIEWER }

        val mergedTitle = if (hasCustomBookTitle || incoming.bookTitle.isBlank()) {
            existing.bookTitle.ifBlank { incoming.bookTitle }
        } else {
            incoming.bookTitle
        }

        val keepExistingIdentity = hasConfirmedStructure ||
            (existing.gradeKey.isNotBlank() && existing.subjectKey.isNotBlank() &&
                BookMetadataMapper.isValidBookIdentity(existing.gradeKey, existing.subjectKey, existing.componentKey) &&
                incoming.subjectKey.isBlank())

        val mergedGradeKey = when {
            keepExistingIdentity && existing.gradeKey.isNotBlank() -> existing.gradeKey
            incoming.gradeKey.isNotBlank() -> incoming.gradeKey
            else -> existing.gradeKey
        }
        val mergedGradeName = when {
            keepExistingIdentity && existing.gradeName.isNotBlank() -> existing.gradeName
            incoming.gradeName.isNotBlank() -> incoming.gradeName
            else -> existing.gradeName
        }
        val mergedSubjectKey = when {
            keepExistingIdentity && existing.subjectKey.isNotBlank() -> existing.subjectKey
            incoming.subjectKey.isNotBlank() -> incoming.subjectKey
            else -> existing.subjectKey
        }
        val mergedSubjectName = when {
            keepExistingIdentity && existing.subjectName.isNotBlank() -> existing.subjectName
            incoming.subjectName.isNotBlank() -> incoming.subjectName
            else -> existing.subjectName
        }
        val mergedComponentKey = when {
            keepExistingIdentity && !existing.componentKey.isNullOrBlank() -> existing.componentKey
            !incoming.componentKey.isNullOrBlank() -> incoming.componentKey
            else -> existing.componentKey
        }

        val keepExistingLayout = existing.sourceLayout != IndexSourceLayout.UNKNOWN &&
            existing.sourceLayoutEvidence.isNotBlank()
        val mergedLayout = if (keepExistingLayout) existing.sourceLayout else incoming.sourceLayout
        val mergedPartKey = if (keepExistingLayout) existing.partKey else (incoming.partKey ?: existing.partKey)
        val mergedLayoutEvidence = if (keepExistingLayout) existing.sourceLayoutEvidence else incoming.sourceLayoutEvidence

        val mergedOffset = if (existing.offset != 1) existing.offset else incoming.offset

        val confirmedUnits = existing.units.filter { unit ->
            (unit.assignmentStatus == IndexAssignmentStatus.ASSIGNED &&
                (unit.assignmentSource == IndexAssignmentSource.REVIEWER || existing.reviewerConfirmed)) ||
                unit.lessons.any {
                    it.assignmentStatus == IndexAssignmentStatus.ASSIGNED &&
                        it.assignmentSource == IndexAssignmentSource.REVIEWER
                }
        }
        val mergedUnits = if (confirmedUnits.isEmpty()) {
            incoming.units.ifEmpty { existing.units }
        } else if (incoming.units.isEmpty()) {
            existing.units
        } else {
            val result = confirmedUnits.toMutableList()
            val takenKeys = confirmedUnits.map { it.unitKey }.toMutableSet()
            incoming.units.forEach { candidate ->
                val sameTitleAlreadyConfirmed = confirmedUnits.any {
                    it.title.trim().equals(candidate.title.trim(), ignoreCase = true)
                }
                if (!sameTitleAlreadyConfirmed) {
                    var uniqueKey = candidate.unitKey
                    var suffix = 2
                    while (uniqueKey in takenKeys) {
                        uniqueKey = "${candidate.unitKey}_$suffix"
                        suffix++
                    }
                    takenKeys += uniqueKey
                    result += candidate.copy(unitKey = uniqueKey)
                }
            }
            result
        }

        val mergedNotes = listOf(incoming.reviewNotes, existing.reviewNotes)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("\n")

        return incoming.copy(
            bookTitle = mergedTitle,
            gradeKey = mergedGradeKey,
            gradeName = mergedGradeName,
            subjectKey = mergedSubjectKey,
            subjectName = mergedSubjectName,
            componentKey = mergedComponentKey,
            sourceLayout = mergedLayout,
            sourceLayoutEvidence = mergedLayoutEvidence,
            partKey = mergedPartKey,
            offset = mergedOffset,
            units = mergedUnits,
            editionKey = existing.editionKey.ifBlank { incoming.editionKey },
            reviewerConfirmed = false,
            reviewerId = resolvedReviewerId,
            reviewNotes = mergedNotes
        )
    }

    fun suggestFromFileName(
        fileName: String,
        availableGrades: Map<String, String> = BookMetadataMapper.allGrades(),
        availableSubjects: Map<String, String> = BookMetadataMapper.allSubjects()
    ): BookFileNameSuggestion? {
        val base = fileName.substringBeforeLast('.', fileName).trim()
        if (base.isBlank()) return null
        val lower = base.lowercase()
        val tokens = lower.split(Regex("[\\s_\\-.()\\[\\]]+")).filter { it.isNotBlank() }

        val detectedPart = when {
            tokens.any { it in setOf("both", "merged", "complete", "full") } ||
                lower.contains("الجزأين") || lower.contains("كامل") ->
                IndexSourceLayout.MERGED_PARTS_FILE to "BOTH"
            tokens.any { it in setOf("part2", "p2", "p02", "term2", "book2", "sem2") } ||
                Regex("(?:^|[^a-z0-9])(part|book|term|semester)[\\s_-]*(2|two|ii)(?=$|[^a-z0-9])").containsMatchIn(lower) ||
                lower.contains("الجزء الثاني") || lower.contains("جزء2") || lower.contains("الجزء_الثاني") ->
                IndexSourceLayout.SINGLE_PART_FILE to "P02"
            tokens.any { it in setOf("part1", "p1", "p01", "term1", "book1", "sem1") } ||
                Regex("(?:^|[^a-z0-9])(part|book|term|semester)[\\s_-]*(1|one|i)(?=$|[^a-z0-9])").containsMatchIn(lower) ||
                lower.contains("الجزء الأول") || lower.contains("الجزء الاول") || lower.contains("جزء1") || lower.contains("الجزء_الأول") ->
                IndexSourceLayout.SINGLE_PART_FILE to "P01"
            else -> null
        }

        val detectedGrade = detectGradeKeyFromTokens(lower, tokens)
            ?.takeIf { it in availableGrades }
        val detectedSubject = detectSubjectKeyFromTokens(lower, tokens)
            ?.takeIf { it in availableSubjects }
        val detectedEdition = Regex("(?:^|[^0-9])(20\\d{2})(?=$|[^0-9])")
            .find(base)?.groupValues?.getOrNull(1)

        if (detectedPart == null && detectedGrade == null && detectedSubject == null && detectedEdition == null) {
            return null
        }

        val evidence = when (detectedPart?.second) {
            "P01" -> "مستنتج من اسم الملف ($fileName) باعتباره الجزء الأول"
            "P02" -> "مستنتج من اسم الملف ($fileName) باعتباره الجزء الثاني"
            "BOTH" -> "مستنتج من اسم الملف ($fileName) باعتباره كتاباً مدمجاً"
            else -> null
        }
        return BookFileNameSuggestion(
            gradeKey = detectedGrade,
            gradeName = detectedGrade?.let { availableGrades[it] },
            subjectKey = detectedSubject,
            subjectName = detectedSubject?.let { availableSubjects[it] },
            editionKey = detectedEdition,
            sourceLayout = detectedPart?.first,
            partKey = detectedPart?.second,
            sourceLayoutEvidence = evidence
        )
    }

    fun applyFileNameSuggestion(
        draft: BookIndexIntakeDraft,
        suggestion: BookFileNameSuggestion
    ): BookIndexIntakeDraft {
        var updated = draft
        if (suggestion.gradeKey != null && suggestion.gradeName != null) {
            updated = updateBookMetadata(
                updated,
                gradeKey = suggestion.gradeKey,
                gradeName = suggestion.gradeName
            )
        }
        if (suggestion.subjectKey != null && suggestion.subjectName != null) {
            updated = updateBookMetadata(
                updated,
                bookTitle = suggestion.subjectName,
                subjectKey = suggestion.subjectKey,
                subjectName = suggestion.subjectName
            )
        }
        if (!suggestion.editionKey.isNullOrBlank()) {
            updated = updated.copy(editionKey = suggestion.editionKey, reviewerConfirmed = false)
        }
        if (suggestion.sourceLayout != null) {
            updated = setSourceLayout(updated, suggestion.sourceLayout)
            if (suggestion.sourceLayout == IndexSourceLayout.SINGLE_PART_FILE && suggestion.partKey != null) {
                updated = setSinglePartKey(updated, suggestion.partKey)
            }
        }
        if (!suggestion.sourceLayoutEvidence.isNullOrBlank()) {
            updated = updated.copy(sourceLayoutEvidence = suggestion.sourceLayoutEvidence, reviewerConfirmed = false)
        }
        return updated
    }

    fun detectRegistrationConflicts(draft: BookIndexIntakeDraft): List<BookRegistrationConflict> {
        val conflicts = mutableListOf<BookRegistrationConflict>()
        val evidence = draft.sourceLayoutEvidence.trim()
        val evidenceLower = evidence.lowercase()
        val part1Regex = Regex("(?:^|[^a-z0-9])(p0?1|term[\\s_-]*1|sem(?:ester)?[\\s_-]*1|book[\\s_-]*1|part[\\s_-]*(?:1|one|i))(?=$|[^a-z0-9])", RegexOption.IGNORE_CASE)
        val part2Regex = Regex("(?:^|[^a-z0-9])(p0?2|term[\\s_-]*2|sem(?:ester)?[\\s_-]*2|book[\\s_-]*2|part[\\s_-]*(?:2|two|ii))(?=$|[^a-z0-9])", RegexOption.IGNORE_CASE)
        val mergedRegex = Regex("(?:^|[^a-z0-9])(both|merged|complete|full)(?=$|[^a-z0-9])", RegexOption.IGNORE_CASE)

        val mentionsPart1 = evidence.contains("الجزء الأول") || evidence.contains("الجزء الاول") ||
            evidence.contains("الجزء_الأول") || evidence.contains("الجزء_الاول") ||
            evidence.contains("جزء1") || evidence.contains("جزء 1") ||
            part1Regex.containsMatchIn(evidenceLower)
        val mentionsPart2 = evidence.contains("الجزء الثاني") || evidence.contains("الجزء_الثاني") ||
            evidence.contains("جزء2") || evidence.contains("جزء 2") ||
            part2Regex.containsMatchIn(evidenceLower)
        val mentionsMerged = evidence.contains("الجزأين") || evidence.contains("مدمج") ||
            evidence.contains("كامل") || mergedRegex.containsMatchIn(evidenceLower)

        if (draft.sourceLayout == IndexSourceLayout.SINGLE_PART_FILE && evidence.isNotBlank()) {
            when (draft.partKey) {
                "P02" -> if (mentionsPart1 && !mentionsPart2) {
                    conflicts += BookRegistrationConflict(
                        message = "تعارض منطقي: الجزء المختار هو الجزء الثاني، بينما سبب التصنيف المكتوب يذكر الجزء الأول.",
                        suggestedEvidenceFix = "مذكور في صفحة الغلاف واسم الملف أن هذا الكتاب هو الجزء الثاني"
                    )
                }
                "P01" -> if (mentionsPart2 && !mentionsPart1) {
                    conflicts += BookRegistrationConflict(
                        message = "تعارض منطقي: الجزء المختار هو الجزء الأول، بينما سبب التصنيف المكتوب يذكر الجزء الثاني.",
                        suggestedEvidenceFix = "مذكور في صفحة الغلاف واسم الملف أن هذا الكتاب هو الجزء الأول"
                    )
                }
            }
        } else if (draft.sourceLayout == IndexSourceLayout.MERGED_PARTS_FILE && evidence.isNotBlank()) {
            if ((mentionsPart1 || mentionsPart2) && !(mentionsPart1 && mentionsPart2) && !mentionsMerged) {
                conflicts += BookRegistrationConflict(
                    message = "تعارض منطقي: البنية المختارة كتاب كامل (الجزآن معاً)، بينما سبب التصنيف يشير إلى جزء واحد فقط.",
                    suggestedEvidenceFix = "الملف يضم الجزأين الأول والثاني معاً في كتاب واحد"
                )
            }
        }

        if (draft.sourceLayout == IndexSourceLayout.SINGLE_PART_FILE && draft.partKey in setOf("P01", "P02")) {
            val mismatchedUnits = draft.units.filter { unit ->
                val normalizedUnitPart = unit.partKey?.trim()?.uppercase().orEmpty()
                normalizedUnitPart.isNotEmpty() && normalizedUnitPart != draft.partKey
            }
            if (mismatchedUnits.isNotEmpty()) {
                val selectedLabel = if (draft.partKey == "P01") "الجزء الأول" else "الجزء الثاني"
                conflicts += BookRegistrationConflict(
                    message = "تعارض في الوحدات: الملف مصنّف كجزء مستقل ($selectedLabel)، لكن هناك ${mismatchedUnits.size} وحدة مسندة إلى جزء مختلف.",
                    suggestedEvidenceFix = null
                )
            }
        }

        val fileSuggestion = suggestFromFileName(draft.sourceFileName)
        if (fileSuggestion?.partKey != null) {
            val fileLabel = when (fileSuggestion.partKey) {
                "P01" -> "الجزء الأول"
                "P02" -> "الجزء الثاني"
                "BOTH" -> "الكتاب الكامل (الجزأين)"
                else -> fileSuggestion.partKey
            }
            if (draft.sourceLayout == IndexSourceLayout.UNKNOWN || draft.partKey.isNullOrBlank()) {
                conflicts += BookRegistrationConflict(
                    message = "تنبيه: اسم الملف (${draft.sourceFileName}) يشير إلى «$fileLabel»، بينما بنية الملف لم تُحدد بعد.",
                    suggestedEvidenceFix = null
                )
            } else if (fileSuggestion.partKey != draft.partKey) {
                val selectedLabel = when (draft.partKey) {
                    "P01" -> "الجزء الأول"
                    "P02" -> "الجزء الثاني"
                    "BOTH" -> "الكتاب الكامل (الجزأين)"
                    else -> draft.partKey
                }
                conflicts += BookRegistrationConflict(
                    message = "تنبيه: اسم الملف (${draft.sourceFileName}) يشير إلى «$fileLabel»، بينما الاختيار الحالي هو «$selectedLabel». تأكد من صفحة الغلاف قبل الحفظ.",
                    suggestedEvidenceFix = null
                )
            }
        }
        return conflicts
    }

    private fun detectGradeKeyFromTokens(lower: String, tokens: List<String>): String? {
        val ordinalMap = mapOf(
            "1st" to "G01", "first" to "G01", "1" to null,
            "2nd" to "G02", "second" to "G02",
            "3rd" to "G03", "third" to "G03",
            "4th" to "G04", "fourth" to "G04",
            "5th" to "G05", "fifth" to "G05",
            "6th" to "G06", "sixth" to "G06",
            "7th" to "G07", "seventh" to "G07",
            "8th" to "G08", "eighth" to "G08",
            "9th" to "G09", "ninth" to "G09",
            "10th" to "G10", "tenth" to "G10",
            "11th" to "G11", "eleventh" to "G11",
            "12th" to "G12", "twelfth" to "G12"
        )
        tokens.forEach { token ->
            Regex("^g0?([1-9]|1[0-2])$").matchEntire(token)?.let { m ->
                return "G%02d".format(m.groupValues[1].toInt())
            }
            ordinalMap[token]?.let { return it }
        }
        Regex("(?:grade|class|الصف)[\\s_-]*(\\d{1,2})").find(lower)?.let { m ->
            val num = m.groupValues[1].toIntOrNull()
            if (num != null && num in 1..12) return "G%02d".format(num)
        }
        val arabicGrades = listOf(
            "الأول_الثانوي" to "G10", "العاشر" to "G10",
            "الثاني_الثانوي" to "G11", "الحادي_عشر" to "G11",
            "الثالث_الثانوي" to "G12", "الثاني_عشر" to "G12",
            "الأول" to "G01", "الثاني" to "G02", "الثالث" to "G03",
            "الرابع" to "G04", "الخامس" to "G05", "السادس" to "G06",
            "السابع" to "G07", "الثامن" to "G08", "التاسع" to "G09"
        )
        if (lower.contains("الصف") || lower.contains("grade")) {
            arabicGrades.firstOrNull { (k, _) ->
                lower.contains(k.replace('_', ' ')) || lower.contains(k)
            }?.let { return it.second }
        }
        return null
    }

    private fun detectSubjectKeyFromTokens(lower: String, tokens: List<String>): String? {
        val tokenMap = mapOf(
            "arab" to "ARAB", "arabic" to "ARAB", "العربية" to "ARAB", "عربي" to "ARAB",
            "math" to "MATH", "maths" to "MATH", "mathematics" to "MATH", "الرياضيات" to "MATH", "رياضيات" to "MATH",
            "sci" to "SCI", "science" to "SCI", "العلوم" to "SCI", "علوم" to "SCI",
            "eng" to "ENG", "english" to "ENG", "الإنجليزية" to "ENG", "انجليزي" to "ENG",
            "isl" to "ISL", "islamic" to "ISL", "الإسلامية" to "ISL", "اسلامية" to "ISL",
            "qur" to "QUR", "quran" to "QUR", "القرآن" to "QUR", "قرآن" to "QUR",
            "soc" to "SOC", "social" to "SOC", "الاجتماعية" to "SOC", "اجتماعيات" to "SOC",
            "comp" to "COMP", "computer" to "COMP", "الحاسوب" to "COMP", "حاسوب" to "COMP",
            "bio" to "BIO", "biology" to "BIO", "الأحياء" to "BIO", "احياء" to "BIO",
            "chem" to "CHEM", "chemistry" to "CHEM", "الكيمياء" to "CHEM", "كيمياء" to "CHEM",
            "phys" to "PHYS", "physics" to "PHYS", "الفيزياء" to "PHYS", "فيزياء" to "PHYS"
        )
        tokens.forEach { token ->
            tokenMap[token]?.let { return it }
        }
        tokenMap.entries.firstOrNull { (k, _) -> k.length >= 4 && lower.contains(k) }?.let { return it.value }
        return null
    }
}

data class BookFileNameSuggestion(
    val gradeKey: String? = null,
    val gradeName: String? = null,
    val subjectKey: String? = null,
    val subjectName: String? = null,
    val editionKey: String? = null,
    val sourceLayout: IndexSourceLayout? = null,
    val partKey: String? = null,
    val sourceLayoutEvidence: String? = null
)

data class BookRegistrationConflict(
    val message: String,
    val suggestedEvidenceFix: String? = null
)
