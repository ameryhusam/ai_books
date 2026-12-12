package com.example.domain.curriculum

import com.example.data.workspace.BookMetadataMapper
import com.example.model.BookRef
import java.util.Locale

data class DeduplicatedSubject(
    val canonicalKey: String,
    val filterKey: String,
    val displayName: String,
    val books: List<BookRef>
) {
    val bookCount: Int get() = books.size
}

/**
 * Canonical normalization & deduplication for subjects across Library, Dashboard, Question Bank,
 * and Studio so case/whitespace differences, multi-part editions (P01/P02), or blank keys with
 * identical display names never produce duplicate subject pills/entries.
 */
object SubjectCatalogNormalizer {

    fun normalizeKey(raw: String?): String =
        raw?.trim()?.uppercase(Locale.ROOT).orEmpty()

    fun resolveDisplayName(
        subjectKey: String?,
        declaredName: String?,
        subjectNamesByKey: Map<String, String> = emptyMap()
    ): String {
        val norm = normalizeKey(subjectKey)
        val mapped = subjectNamesByKey[norm]?.trim()?.takeIf { it.isNotEmpty() }
            ?: subjectNamesByKey.entries
                .firstOrNull { it.key.trim().equals(norm, ignoreCase = true) }
                ?.value?.trim()?.takeIf { it.isNotEmpty() }
        val builtIn = BookMetadataMapper.subjectDisplayName(norm, declaredName)
        val cleanDeclared = declaredName?.trim()?.replace(Regex("\\s+"), " ")?.takeIf { it.isNotEmpty() }
        return mapped
            ?: builtIn
            ?: cleanDeclared
            ?: norm.takeIf { it.isNotEmpty() }
            ?: "مادة غير مسماة"
    }

    fun canonicalSubjectId(
        book: BookRef,
        subjectNamesByKey: Map<String, String> = emptyMap()
    ): String {
        val keyNorm = normalizeKey(book.subjectKey)
        if (keyNorm.isNotEmpty()) return keyNorm
        return "NAME::" + resolveDisplayName(book.subjectKey, book.subjectName, subjectNamesByKey)
            .lowercase(Locale.ROOT)
    }

    fun deduplicateSubjects(
        books: List<BookRef>,
        subjectNamesByKey: Map<String, String> = emptyMap()
    ): List<DeduplicatedSubject> {
        if (books.isEmpty()) return emptyList()
        return books
            .groupBy { canonicalSubjectId(it, subjectNamesByKey) }
            .map { (canonicalKey, groupedBooks) ->
                val rawFilterKey = groupedBooks
                    .firstOrNull { it.subjectKey.isNotBlank() }
                    ?.subjectKey
                    ?.trim()
                    ?: canonicalKey
                val label = resolveDisplayName(
                    subjectKey = rawFilterKey,
                    declaredName = groupedBooks.firstNotNullOfOrNull {
                        it.subjectName?.trim()?.takeIf { name -> name.isNotEmpty() }
                    },
                    subjectNamesByKey = subjectNamesByKey
                )
                DeduplicatedSubject(
                    canonicalKey = canonicalKey,
                    filterKey = normalizeKey(rawFilterKey).ifBlank { canonicalKey },
                    displayName = label,
                    books = groupedBooks
                )
            }
            .sortedWith(compareBy<DeduplicatedSubject> { it.displayName }.thenBy { it.canonicalKey })
    }

    fun matchesSubject(
        book: BookRef,
        selectedSubjectFilterKey: String,
        subjectNamesByKey: Map<String, String> = emptyMap()
    ): Boolean {
        val selectedClean = selectedSubjectFilterKey.trim()
        if (selectedClean.isEmpty()) return true
        val selectedNorm = normalizeKey(selectedClean)
        val bookCanonical = canonicalSubjectId(book, subjectNamesByKey)
        return bookCanonical == selectedClean ||
            bookCanonical.equals(selectedNorm, ignoreCase = true) ||
            normalizeKey(book.subjectKey) == selectedNorm
    }
}
