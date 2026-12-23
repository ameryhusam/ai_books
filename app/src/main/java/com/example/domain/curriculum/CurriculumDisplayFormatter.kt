package com.example.domain.curriculum

import com.example.data.workspace.BookMetadataMapper
import com.example.model.BookRef

/**
 * Pure domain formatter for presenting the curriculum hierarchy consistently
 * across student, parent, and teacher UIs:
 * Grade -> Subject -> Component/Book -> Part -> Unit -> Lesson.
 */
object CurriculumDisplayFormatter {

    fun gradeDisplayName(
        gradeKey: String?,
        gradeNamesByKey: Map<String, String> = emptyMap(),
        fallbackTitle: String? = null
    ): String {
        val norm = gradeKey?.trim()?.uppercase().orEmpty()
        val fromCatalog = gradeNamesByKey[norm]?.trim()?.takeIf { it.isNotEmpty() }
            ?: gradeNamesByKey.entries
                .firstOrNull { it.key.trim().equals(norm, ignoreCase = true) }
                ?.value?.trim()?.takeIf { it.isNotEmpty() }
        val builtIn = BookMetadataMapper.gradeDisplayName(norm)
        return fromCatalog
            ?: builtIn
            ?: fallbackTitle?.trim()?.takeIf { it.isNotEmpty() }
            ?: norm.ifBlank { "—" }
    }

    fun subjectDisplayName(
        subjectKey: String?,
        declaredName: String? = null,
        subjectNamesByKey: Map<String, String> = emptyMap()
    ): String = SubjectCatalogNormalizer.resolveDisplayName(
        subjectKey = subjectKey,
        declaredName = declaredName,
        subjectNamesByKey = subjectNamesByKey
    )

    fun componentDisplayName(
        subjectKey: String?,
        componentKey: String?,
        componentsBySubject: Map<String, Map<String, String>> = emptyMap()
    ): String? {
        val normComponent = BookMetadataMapper.normalizeComponentKey(componentKey) ?: return null
        val normSubject = SubjectCatalogNormalizer.normalizeKey(subjectKey)
        val fromSubjectCatalog = componentsBySubject[normSubject]?.get(normComponent)?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: componentsBySubject.entries
                .firstOrNull { it.key.trim().equals(normSubject, ignoreCase = true) }
                ?.value?.entries
                ?.firstOrNull { it.key.trim().equals(normComponent, ignoreCase = true) }
                ?.value?.trim()?.takeIf { it.isNotEmpty() }
        return fromSubjectCatalog
            ?: BookMetadataMapper.componentDisplayName(normComponent)
            ?: normComponent
    }

    fun partDisplayName(
        partKey: String?,
        sourceLayout: String? = null
    ): String? {
        val clean = partKey?.trim()?.uppercase().orEmpty()
        return when {
            sourceLayout.equals("MERGED_PARTS_FILE", ignoreCase = true) || clean == "BOTH" ->
                "الجزآن (الأول والثاني)"
            clean == "P01" -> "الجزء الأول"
            clean == "P02" -> "الجزء الثاني"
            clean.isNotBlank() -> clean
            else -> null
        }
    }

    fun shortPartLabel(
        partKey: String?,
        sourceLayout: String? = null
    ): String? {
        val clean = partKey?.trim()?.uppercase().orEmpty()
        return when {
            sourceLayout.equals("MERGED_PARTS_FILE", ignoreCase = true) || clean == "BOTH" -> "الجزآن"
            clean == "P01" -> "الجزء الأول"
            clean == "P02" -> "الجزء الثاني"
            clean.isNotBlank() -> clean
            else -> null
        }
    }

    fun termDisplayName(
        termKey: String?,
        termNamesByKey: Map<String, String> = emptyMap(),
        partKey: String? = null,
        sourceLayout: String? = null
    ): String? {
        val normalized = BookMetadataMapper.normalizeTermKey(termKey)
        if (normalized != null) {
            val fromCatalog = termNamesByKey[normalized]?.trim()?.takeIf { it.isNotEmpty() }
                ?: termNamesByKey.entries
                    .firstOrNull { it.key.trim().equals(normalized, ignoreCase = true) }
                    ?.value?.trim()?.takeIf { it.isNotEmpty() }
            if (fromCatalog != null) return fromCatalog
            BookMetadataMapper.termDisplayName(normalized)?.let { return it }
            return normalized
        }
        return partDisplayName(partKey, sourceLayout)
    }

    fun bookHierarchySubtitle(
        book: BookRef,
        subjectNamesByKey: Map<String, String> = emptyMap(),
        componentsBySubject: Map<String, Map<String, String>> = emptyMap()
    ): String {
        val subject = subjectDisplayName(book.subjectKey, book.subjectName, subjectNamesByKey)
        val component = componentDisplayName(book.subjectKey, book.componentKey, componentsBySubject)
        val part = shortPartLabel(book.partKey, book.sourceLayout)
        return listOfNotNull(
            subject.takeIf { it.isNotBlank() },
            component?.takeIf { it.isNotBlank() },
            part?.takeIf { it.isNotBlank() }
        ).distinct().joinToString(" • ")
    }

    fun cognitiveLevelLabel(rawLevel: String?): String {
        val clean = rawLevel?.trim().orEmpty()
        if (clean.isBlank()) return "غير محدد"
        com.example.model.BloomLevel.fromIdOrNull(clean)?.let { return it.labelAr }
        val compact = clean.replace(" ", "")
        return when {
            compact.contains("فهموتطبيق") -> "فهم وتطبيق"
            else -> clean
        }
    }

    fun objectivePriorityLabel(rawPriority: String?): String {
        val normalized = com.example.model.ObjectivePriority.normalize(rawPriority)
        return com.example.model.ObjectivePriority.fromIdOrNull(normalized)?.labelAr ?: "أساسي"
    }
}
