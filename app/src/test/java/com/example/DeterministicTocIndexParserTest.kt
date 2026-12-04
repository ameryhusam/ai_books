package com.example

import com.example.data.workspace.DeterministicTocIndexParser
import com.example.data.workspace.IndexAssignmentSource
import com.example.data.workspace.IndexAssignmentStatus
import com.example.data.workspace.IndexDiscoveryMethod
import com.example.data.workspace.IndexSourceLayout
import com.example.model.PdfBookInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeterministicTocIndexParserTest {

    private fun samplePdfInfo(
        fileName: String = "science_g07_book.pdf",
        totalPages: Int = 120
    ): PdfBookInfo = PdfBookInfo(
        fileName = fileName,
        storedPdfPath = "/tmp/$fileName",
        totalPages = totalPages,
        sha256 = "b".repeat(64)
    )

    @Test
    fun parseFromText_extractsArabicUnitsLessonsAndPrintedPagesWithoutAutoApproving() {
        val tocText = """
            فهرس المحتويات
            الصف السابع الأساسي - العلوم
            الجزء الأول
            الوحدة الأولى: الخلية والحياة
            الدرس الأول: تركيب الخلية ......... ١
            الدرس الثاني: انقسام الخلية ......... ٩
            الجزء الثاني
            الوحدة الثانية: المادة وتغيراتها
            الدرس الأول: العناصر والمركبات .... ٢٠–٢٨
        """.trimIndent()

        val result = DeterministicTocIndexParser.parseFromText(
            rawText = tocText,
            pdfInfo = samplePdfInfo(),
            templateId = "table_of_contents",
            scannedPageRange = 3..4,
            extractionMethod = "NATIVE_PDF_TEXT",
            reviewerId = "reviewer_01"
        )

        val draft = result.draft
        assertEquals("G07", draft.gradeKey)
        assertEquals("SCI", draft.subjectKey)
        assertEquals(IndexSourceLayout.MERGED_PARTS_FILE, draft.sourceLayout)
        assertEquals("BOTH", draft.partKey)
        assertEquals(1, draft.offset)
        assertFalse(draft.directImageNumbering)
        assertEquals("table_of_contents", draft.selectedTemplateId)
        assertEquals(IndexDiscoveryMethod.BUILT_IN_TEMPLATE, draft.discoveryMethod)
        assertFalse(draft.reviewerConfirmed)
        assertNull(result.warning)

        assertEquals(2, draft.units.size)
        assertEquals("P01", draft.units[0].proposedPartKey)
        assertNull(draft.units[0].partKey)
        assertEquals(IndexAssignmentStatus.NEEDS_REVIEW, draft.units[0].assignmentStatus)

        val lesson1 = draft.units[0].lessons[0]
        assertEquals("تركيب الخلية", lesson1.title)
        assertEquals(1, lesson1.printedPageStart)
        assertEquals(8, lesson1.printedPageEnd)
        assertNull(lesson1.pdfPageStart)
        assertEquals(2, draft.physicalStartPage(lesson1))
        assertEquals(9, draft.physicalEndPage(lesson1))
        assertEquals(IndexAssignmentStatus.NEEDS_REVIEW, lesson1.assignmentStatus)
        assertEquals(IndexAssignmentSource.INDEX_EVIDENCE, lesson1.assignmentSource)

        val unit2Lesson1 = draft.units[1].lessons[0]
        assertEquals("P02", draft.units[1].proposedPartKey)
        assertEquals(20, unit2Lesson1.printedPageStart)
        assertEquals(28, unit2Lesson1.printedPageEnd)
    }

    @Test
    fun parseFromText_assignsInterUnitPageGapToPreviousLessonWithoutCreatingSyntheticLesson() {
        val tocText = """
            فهرس المحتويات
            الصف السابع الأساسي - العلوم
            الوحدة الأولى: الخلية والحياة
            الدرس الأول: تركيب الخلية ......... ١–٨
            الوحدة الثانية: المادة وتغيراتها
            الدرس الأول: العناصر والمركبات .... ٢٠–٢٨
        """.trimIndent()

        val parsed = DeterministicTocIndexParser.parseFromText(
            rawText = tocText,
            pdfInfo = samplePdfInfo()
        )

        assertEquals(2, parsed.extractedUnitsCount)
        assertEquals(2, parsed.extractedLessonsCount)
        assertEquals(1, parsed.draft.units[0].lessons.size)
        assertEquals(1, parsed.draft.units[1].lessons.size)
        assertEquals("تركيب الخلية", parsed.draft.units[0].lessons.single().title)
        assertEquals(1, parsed.draft.units[0].lessons.single().printedPageStart)
        assertEquals(19, parsed.draft.units[0].lessons.single().printedPageEnd)
        assertEquals("العناصر والمركبات", parsed.draft.units[1].lessons.single().title)
        assertEquals(20, parsed.draft.units[1].lessons.single().printedPageStart)
        assertEquals(28, parsed.draft.units[1].lessons.single().printedPageEnd)
    }

    @Test
    fun parseFromText_doesNotExpandExplicitLessonRangeForGapInsideSameUnit() {
        val tocText = """
            فهرس المحتويات
            الصف السابع الأساسي - العلوم
            الوحدة الأولى: الخلية والحياة
            الدرس الأول: تركيب الخلية ......... ١–٨
            الدرس الثاني: انقسام الخلية ....... ٢٠–٢٨
        """.trimIndent()

        val parsed = DeterministicTocIndexParser.parseFromText(
            rawText = tocText,
            pdfInfo = samplePdfInfo()
        )

        assertEquals(2, parsed.extractedLessonsCount)
        assertEquals(8, parsed.draft.units.single().lessons[0].printedPageEnd)
        assertEquals(20, parsed.draft.units.single().lessons[1].printedPageStart)
    }

    @Test
    fun parseFromText_extractsEnglishMetadataSubjectGradePartKeyAndNeverFabricatesOnPlainText() {
        val englishToc = """
            Physics - Grade 11 - Part 2
            Table of Contents
            Unit 1: Motion and Forces
            Lesson 1: Speed and Velocity ..... 4-10
            Lesson 2: Acceleration ........... 11-18
        """.trimIndent()

        val parsed = DeterministicTocIndexParser.parseFromText(
            rawText = englishToc,
            pdfInfo = samplePdfInfo(fileName = "textbook_upload.pdf", totalPages = 80),
            templateId = "standard_units_lessons"
        )
        assertEquals("G11", parsed.draft.gradeKey)
        assertEquals("PHYS", parsed.draft.subjectKey)
        assertEquals("الفيزياء", parsed.draft.subjectName)
        assertEquals("P02", parsed.draft.partKey)
        assertEquals(IndexSourceLayout.SINGLE_PART_FILE, parsed.draft.sourceLayout)
        assertEquals(1, parsed.extractedUnitsCount)
        assertEquals(2, parsed.extractedLessonsCount)
        assertEquals("P02", parsed.draft.units[0].proposedPartKey)
        assertEquals("Speed and Velocity", parsed.draft.units[0].lessons[0].title)
        assertEquals(4, parsed.draft.units[0].lessons[0].printedPageStart)
        assertEquals(10, parsed.draft.units[0].lessons[0].printedPageEnd)
        assertFalse(parsed.draft.reviewerConfirmed)

        val plainNoToc = DeterministicTocIndexParser.parseFromText(
            rawText = "هذا نص عادي من مقدمة الكتاب دون أي أرقام دروس أو فهرس.",
            pdfInfo = samplePdfInfo(fileName = "unknown_doc.pdf", totalPages = 80),
            templateId = "table_of_contents"
        )
        assertEquals(0, plainNoToc.extractedUnitsCount)
        assertEquals(0, plainNoToc.extractedLessonsCount)
        assertTrue(plainNoToc.draft.units.isEmpty())
        assertNotNull(plainNoToc.warning)
    }

    @Test
    fun parseFromText_detectsArabicAndEnglishSubjectsGradesComponentsAndPartKeys() {
        val arabicSinglePart = """
            الجمهورية اليمنية - وزارة التربية والتعليم
            الرياضيات
            الصف التاسع
            الفصل الدراسي الأول
            المحتويات
            الوحدة الأولى: المجموعات والعلاقات
            الدرس الأول: مفهوم المجموعة ......... ٢–٨
        """.trimIndent()

        val arabicParsed = DeterministicTocIndexParser.parseFromText(
            rawText = arabicSinglePart,
            pdfInfo = samplePdfInfo(fileName = "scan_001.pdf", totalPages = 90)
        )
        assertEquals("G09", arabicParsed.draft.gradeKey)
        assertEquals("MATH", arabicParsed.draft.subjectKey)
        assertEquals("الرياضيات", arabicParsed.draft.subjectName)
        assertEquals("P01", arabicParsed.draft.partKey)
        assertEquals(IndexSourceLayout.SINGLE_PART_FILE, arabicParsed.draft.sourceLayout)
        assertEquals("P01", arabicParsed.draft.units.single().proposedPartKey)

        val englishCourseBook = """
            English Course Book
            7th Grade - Term 1
            Contents
            Module 1: Daily Life
            1. Greetings and Introductions ..... 3-7
            2. Family and School ............. 8-12
        """.trimIndent()

        val englishParsed = DeterministicTocIndexParser.parseFromText(
            rawText = englishCourseBook,
            pdfInfo = samplePdfInfo(fileName = "eng_course_upload.pdf", totalPages = 64)
        )
        assertEquals("G07", englishParsed.draft.gradeKey)
        assertEquals("ENG", englishParsed.draft.subjectKey)
        assertEquals("COURSE", englishParsed.draft.componentKey)
        assertEquals("P01", englishParsed.draft.partKey)
        assertEquals(IndexSourceLayout.SINGLE_PART_FILE, englishParsed.draft.sourceLayout)
        assertEquals(1, englishParsed.extractedUnitsCount)
        assertEquals(2, englishParsed.extractedLessonsCount)
    }
}
