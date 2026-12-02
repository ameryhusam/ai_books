package com.example.data.ai

/**
 * Explicit lesson-source attachment policy. The legacy pdf_native value is retained as
 * an alias for workspace_images because the previous implementation already attached
 * canonical Workspace images; it never read a persisted lesson PDF.
 */
enum class LessonSourceAttachmentMode {
    NONE,
    WORKSPACE_IMAGES,
    WORKSPACE_PDF;

    companion object {
        fun parse(raw: String?): LessonSourceAttachmentMode = when (raw?.trim()?.lowercase()) {
            null, "", "pdf_native", "workspace_images" -> WORKSPACE_IMAGES
            "none" -> NONE
            "workspace_pdf" -> WORKSPACE_PDF
            else -> throw IllegalArgumentException(
                "وضع إرفاق مصدر الدرس غير معروف: $raw. اختر none أو workspace_images أو workspace_pdf."
            )
        }
    }
}
