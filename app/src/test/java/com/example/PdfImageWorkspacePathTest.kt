package com.example

import com.example.data.workspace.PdfImageNumbering
import com.example.data.workspace.RoomBookIndexProjection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfImageWorkspacePathTest {

    @Test
    fun pdfPagesMapToStableImageNumbersWithoutCoverOffsetDrift() {
        val numbering = PdfImageNumbering()

        assertNull(numbering.imageSequenceForPdfPage(1))
        assertEquals(1, numbering.imageSequenceForPdfPage(2))
        assertEquals(2, numbering.imageSequenceForPdfPage(3))
        assertEquals(5, numbering.imageSequenceForPdfPage(6))
    }

    @Test
    fun missingCoverDoesNotChangeNumberedPageSequence() {
        val numbering = PdfImageNumbering(coverPdfPage = 1)

        assertEquals(listOf(2, 3, 4), numbering.numberedPdfPages(4))
        assertEquals(1, numbering.imageSequenceForPdfPage(2))
        assertEquals(3, numbering.imageSequenceForPdfPage(4))
    }

    @Test
    fun singlePagePdfCanContainOnlyTheOptionalCover() {
        val numbering = PdfImageNumbering()

        assertTrue(numbering.isValidForPdf(1))
        assertTrue(numbering.numberedPdfPages(1).isEmpty())
        assertNull(numbering.imageSequenceForPdfPage(1))
    }

    @Test
    fun pageImagePathIsDerivedFromRoomBookRelativePath() {
        val bookPath = "G07/2026/SCI/BOTH"

        assertEquals(
            "$bookPath/1.png",
            RoomBookIndexProjection.pageImageRelativePath(bookPath, 2)
        )
        assertEquals(
            "$bookPath/2.png",
            RoomBookIndexProjection.pageImageRelativePath(bookPath, 3)
        )
        assertEquals(
            "$bookPath/cover.png",
            RoomBookIndexProjection.coverImageRelativePath(bookPath)
        )
        assertNull(RoomBookIndexProjection.pageImageRelativePath(bookPath, 1))
    }

    @Test
    fun lessonPageRangeMapsToPartDirectoryAndRejectsCoverOverlap() {
        val bookPath = "G07/2026/SCI/BOTH"

        assertEquals(
            listOf(
                "$bookPath/1.png",
                "$bookPath/2.png",
                "$bookPath/3.png"
            ),
            RoomBookIndexProjection.lessonPageImageRelativePaths(bookPath, 2, 4)
        )
        val coverOverlap = runCatching {
            RoomBookIndexProjection.lessonPageImageRelativePaths(bookPath, 1, 3)
        }
        assertTrue("Lesson ranges must not silently skip the cover", coverOverlap.isFailure)
    }

    @Test
    fun missingLessonPageBoundsProduceNoImageReferences() {
        assertTrue(
            RoomBookIndexProjection.lessonPageImageRelativePaths(
                "G07/2026/SCI/BOTH",
                pdfPageStart = null,
                pdfPageEnd = 3
            ).isEmpty()
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun imagePathRejectsUnsafeRoomBookRelativePath() {
        RoomBookIndexProjection.pageImageRelativePath("../G07/2026/SCI/BOTH", 2)
    }
}
