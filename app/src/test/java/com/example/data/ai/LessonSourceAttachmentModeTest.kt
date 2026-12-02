package com.example.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LessonSourceAttachmentModeTest {
    @Test
    fun legacyPdfNativeModePreservesExistingImageAttachmentBehavior() {
        assertEquals(LessonSourceAttachmentMode.WORKSPACE_IMAGES, LessonSourceAttachmentMode.parse("pdf_native"))
    }

    @Test
    fun explicitModesAreResolvedWithoutFallback() {
        assertEquals(LessonSourceAttachmentMode.NONE, LessonSourceAttachmentMode.parse("none"))
        assertEquals(LessonSourceAttachmentMode.WORKSPACE_IMAGES, LessonSourceAttachmentMode.parse("workspace_images"))
        assertEquals(LessonSourceAttachmentMode.WORKSPACE_PDF, LessonSourceAttachmentMode.parse("workspace_pdf"))
    }

    @Test
    fun unknownModeIsRejectedInsteadOfSilentlyAttachingAnotherSource() {
        assertThrows(IllegalArgumentException::class.java) {
            LessonSourceAttachmentMode.parse("guess_or_fallback")
        }
    }
}
