package com.example.data.workspace

import java.util.Locale

/**
 * Canonical relative Workspace path contract:
 * gradeKey/editionKey/subjectKey/[componentKey/]partKey
 *
 * The parser never invents curriculum keys. Unknown optional component segments
 * are returned for explicit administrator mapping.
 */
object WorkspacePathContract {
    data class ResolvedPath(
        val gradeKey: String,
        val editionKey: String,
        val subjectKey: String,
        val componentKey: String?,
        val partKey: String,
        /** Normalized spelling that still points to the actual source folder on disk. */
        val normalizedRelativePath: String,
        /** Canonical catalog path used for logical identity and comparisons. */
        val canonicalRelativePath: String
    )

    sealed interface ParseResult {
        data class Resolved(val value: ResolvedPath) : ParseResult
        data class NeedsMapping(val segment: String, val segmentIndex: Int) : ParseResult
        data class Invalid(val reason: String) : ParseResult
    }

    data class CatalogSnapshot(
        val aliasesByKind: Map<String, Map<String, String>> = emptyMap(),
        val enabledKeysByKind: Map<String, Set<String>> = emptyMap(),
        /** All known keys, including disabled entries retained for existing Workspace references. */
        val knownKeysByKind: Map<String, Set<String>> = emptyMap(),
        val componentKeysBySubject: Map<String, Set<String>> = emptyMap(),
        val subjectsByGrade: Map<String, Set<String>> = emptyMap(),
        val knownTermKeys: Set<String> = emptySet()
    )

    fun normalizeEditionDigits(raw: String): String = buildString(raw.length) {
        raw.trim().forEach { digit ->
            val code = digit.code
            append(
                when (code) {
                    in 0x0660..0x0669 -> ('0'.code + code - 0x0660).toChar()
                    in 0x06F0..0x06F9 -> ('0'.code + code - 0x06F0).toChar()
                    else -> digit
                }
            )
        }
    }

    fun normalizeEditionYear(raw: String?): String? =
        raw?.let(::normalizeEditionDigits)?.takeIf { value ->
            value.length == 4 && value.all { it in '0'..'9' }
        }

    fun parse(relativePath: String, catalog: CatalogSnapshot? = null): ParseResult {
        val normalized = normalizeRelativePath(relativePath)
            ?: return ParseResult.Invalid("Workspace path must be a safe relative path")
        val segments = normalized.split('/')
        if (segments.size !in 4..5) {
            return ParseResult.Invalid("Expected grade/edition/subject/[component/]part")
        }

        fun normalizeCatalogKey(raw: String?): String? {
            val clean = raw?.trim()?.uppercase(Locale.ROOT).orEmpty()
            return clean.takeIf { Regex("^[A-Z][A-Z0-9_]{1,31}$").matches(it) }
        }

        fun resolve(kind: String, raw: String, normalize: (String?) -> String?): String? {
            val rawUpper = raw.trim().uppercase(Locale.ROOT)
            val aliasTarget = catalog?.aliasesByKind?.get(kind)?.get(rawUpper)
            val knownKeys = catalog?.knownKeysByKind?.get(kind)
                ?: catalog?.enabledKeysByKind?.get(kind).orEmpty()
            val candidate = if (catalog != null) {
                val builtIn = normalize(raw) ?: aliasTarget?.let(normalize)
                val custom = normalizeCatalogKey(aliasTarget ?: rawUpper)
                when {
                    builtIn != null && builtIn in knownKeys -> builtIn
                    custom != null && custom in knownKeys -> custom
                    else -> null
                }
            } else {
                normalize(raw)
            } ?: return null
            if (kind == "COMPONENT" && catalog == null) return null
            return candidate
        }

        val grade = resolve("GRADE", segments[0], BookMetadataMapper::normalizeGradeKey)
            ?: return ParseResult.NeedsMapping(segments[0], 0)
        val edition = normalizeEditionYear(segments[1])
            ?: return ParseResult.Invalid("Edition must be a four-digit publication year, for example 2026")
        val subject = resolve("SUBJECT", segments[2], BookMetadataMapper::normalizeSubjectKey)
            ?: return ParseResult.NeedsMapping(segments[2], 2)
        val part = segments.last().uppercase(Locale.ROOT)
        val validParts = if (catalog != null && catalog.knownTermKeys.isNotEmpty()) {
            SUPPORTED_PART_KEYS + catalog.knownTermKeys
        } else SUPPORTED_PART_KEYS
        if (part !in validParts) {
            return ParseResult.NeedsMapping(segments.last(), segments.lastIndex)
        }

        val component = if (segments.size == 5) {
            resolve("COMPONENT", segments[3], BookMetadataMapper::normalizeComponentKey)
                ?: return ParseResult.NeedsMapping(segments[3], 3)
        } else null

        if (component != null) {
            val belongsToSubject = component in catalog?.componentKeysBySubject?.get(subject).orEmpty()
            if (!belongsToSubject) {
                return ParseResult.Invalid("Component $component is not associated with subject $subject")
            }
        }

        if (catalog != null && catalog.subjectsByGrade.isNotEmpty()) {
            val allowedForGrade = catalog.subjectsByGrade[grade].orEmpty()
            if (subject !in allowedForGrade) {
                return ParseResult.Invalid("Subject $subject is not linked to grade $grade in the Room catalog")
            }
        } else if (!BookMetadataMapper.isValidBookIdentity(grade, subject, component)) {
            return ParseResult.Invalid("The grade, subject and optional component combination is not supported")
        }

        // Store a canonical path, not the alias spelling used by the source folder.
        val canonicalSegments = buildList {
            add(grade)
            add(edition)
            add(subject)
            component?.let(::add)
            add(part)
        }
        return ParseResult.Resolved(
            ResolvedPath(
                gradeKey = grade,
                editionKey = edition,
                subjectKey = subject,
                componentKey = component,
                partKey = part,
                normalizedRelativePath = normalized,
                canonicalRelativePath = canonicalSegments.joinToString("/")
            )
        )
    }

    fun normalizeRelativePath(raw: String): String? {
        val value = raw.trim().replace('\\', '/')
        if (value.isEmpty() || value.startsWith('/') || value.endsWith('/') ||
            Regex("^[A-Za-z]:/").containsMatchIn(value) ||
            value.contains("://")
        ) return null
        val parts = value.split('/')
        if (parts.any { segment ->
                segment.isBlank() ||
                    segment != segment.trim() ||
                    segment == "." ||
                    segment == ".." ||
                    segment.endsWith(".") ||
                    segment.endsWith(" ") ||
                    segment.substringBefore('.').uppercase(Locale.ROOT) in WINDOWS_RESERVED_NAMES ||
                    segment.any { ch ->
                        ch.code < 32 || ch in "<>:\"|?*"
                    }
            }) return null
        return parts.joinToString("/")
    }

    private val WINDOWS_RESERVED_NAMES = setOf(
        "CON", "PRN", "AUX", "NUL",
        *(1..9).map { "COM$it" }.toTypedArray(),
        *(1..9).map { "LPT$it" }.toTypedArray()
    )
    val SUPPORTED_PART_KEYS = setOf("P01", "P02", "BOTH")
}

/**
 * Maps source-PDF page positions to contiguous image names (1.png, 2.png...).
 *
 * The cover is a separate preview asset and is never emitted as a numbered page.
 * Defaults reflect the common source layout: PDF page 1 is cover, PDF page 2 is 1.png.
 */
data class PdfImageNumbering(
    val firstNumberedPdfPage: Int = 2,
    val coverPdfPage: Int? = 1
) {
    init {
        require(firstNumberedPdfPage >= 1) { "First numbered PDF page must be >= 1" }
        require(coverPdfPage == null || coverPdfPage >= 1) { "Cover PDF page must be >= 1" }
    }

    fun imageSequenceForPdfPage(pdfPage: Int): Int? {
        require(pdfPage >= 1) { "PDF page must be >= 1" }
        if (pdfPage < firstNumberedPdfPage || pdfPage == coverPdfPage) return null
        val excludedCoverBeforePage =
            if (coverPdfPage != null && coverPdfPage >= firstNumberedPdfPage && coverPdfPage < pdfPage) 1 else 0
        return pdfPage - firstNumberedPdfPage + 1 - excludedCoverBeforePage
    }

    fun isValidForPdf(totalPdfPages: Int): Boolean =
        totalPdfPages >= 1 &&
            (firstNumberedPdfPage <= totalPdfPages ||
                (totalPdfPages == 1 && coverPdfPage == 1)) &&
            (coverPdfPage == null || coverPdfPage <= totalPdfPages)

    fun numberedPdfPages(totalPdfPages: Int): List<Int> {
        require(isValidForPdf(totalPdfPages)) { "Numbering settings are outside the source PDF page range" }
        if (firstNumberedPdfPage > totalPdfPages) return emptyList()
        return (firstNumberedPdfPage..totalPdfPages).filter { it != coverPdfPage }
    }
}
