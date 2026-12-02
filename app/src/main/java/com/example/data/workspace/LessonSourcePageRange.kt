package com.example.data.workspace

import com.example.model.LessonRef

data class LessonSourcePageRange(
    val start: Int,
    val end: Int,
    val directImageNumbering: Boolean
) {
    val pageCount: Int
        get() = end - start + 1
}

/**
 * Resolves the coordinate system used by the approved book index.
 * v3 ranges are image-sequence numbers stored in printedPageStart/End;
 * legacy indexes use physical PDF page numbers and may not include the cover.
 */
object LessonSourcePageRangeResolver {
    fun resolve(bookSchemaVersion: String?, lesson: LessonRef): LessonSourcePageRange? {
        val directImageNumbering = bookSchemaVersion == "edu.book_index.v3"
        val start = if (directImageNumbering) lesson.printedPageStart else lesson.pdfPageStart
        val end = if (directImageNumbering) lesson.printedPageEnd else lesson.pdfPageEnd
        if (start == null || end == null || end < start) return null
        if (!directImageNumbering && start < 2) return null
        return LessonSourcePageRange(start, end, directImageNumbering)
    }
}
