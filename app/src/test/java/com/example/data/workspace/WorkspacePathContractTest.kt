package com.example.data.workspace

import org.junit.Assert.*
import org.junit.Test

class WorkspacePathContractTest {
    @Test fun parsesSubjectWithoutComponent() {
        val result = WorkspacePathContract.parse("G07/ED2026/SCI/P01") as WorkspacePathContract.ParseResult.Resolved
        assertEquals("G07", result.value.gradeKey)
        assertEquals("ED2026", result.value.editionKey)
        assertEquals("SCI", result.value.subjectKey)
        assertNull(result.value.componentKey)
        assertEquals("P01", result.value.partKey)
    }

    @Test fun parsesOptionalComponent() {
        val result = WorkspacePathContract.parse("G07/ED2026/SOC/HIST/BOTH") as WorkspacePathContract.ParseResult.Resolved
        assertEquals("HIST", result.value.componentKey)
        assertEquals("BOTH", result.value.partKey)
    }

    @Test fun englishWorkbookIsAnOptionalKnownComponent() {
        val result = WorkspacePathContract.parse("G07/ED2026/ENG/WORKBOOK/P01") as WorkspacePathContract.ParseResult.Resolved
        assertEquals("WORKBOOK", result.value.componentKey)
    }

    @Test fun arabicBookDoesNotRequireSyntheticComponent() {
        val result = WorkspacePathContract.parse("G07/ED2026/ARAB/P01") as WorkspacePathContract.ParseResult.Resolved
        assertNull(result.value.componentKey)
    }

    @Test fun explicitAliasesResolveOnlyToEnabledCanonicalKeys() {
        val snapshot = WorkspacePathContract.CatalogSnapshot(
            aliasesByKind = mapOf("SUBJECT" to mapOf("SCIENCE" to "SCI")),
            enabledKeysByKind = mapOf(
                "GRADE" to setOf("G07"),
                "SUBJECT" to setOf("SCI"),
                "COMPONENT" to emptySet()
            )
        )
        val result = WorkspacePathContract.parse("G07/ED2026/SCIENCE/P01", snapshot)
        assertTrue(result is WorkspacePathContract.ParseResult.Resolved)
        assertEquals("SCI", (result as WorkspacePathContract.ParseResult.Resolved).value.subjectKey)
    }

    @Test fun aliasPathIsReturnedInCanonicalForm() {
        val snapshot = WorkspacePathContract.CatalogSnapshot(
            aliasesByKind = mapOf("SUBJECT" to mapOf("SCIENCE" to "SCI")),
            enabledKeysByKind = mapOf(
                "GRADE" to setOf("G07"),
                "SUBJECT" to setOf("SCI"),
                "COMPONENT" to emptySet()
            )
        )
        val resolved = WorkspacePathContract.parse("G07/ED2026/SCIENCE/P01", snapshot)
            as WorkspacePathContract.ParseResult.Resolved
        assertEquals("G07/ED2026/SCIENCE/P01", resolved.value.normalizedRelativePath)
        assertEquals("G07/ED2026/SCI/P01", resolved.value.canonicalRelativePath)
    }

    @Test fun rejectsUnsafeEditionAndNonPortablePathCharacters() {
        assertTrue(WorkspacePathContract.parse("G07/../SCI/P01") is WorkspacePathContract.ParseResult.Invalid)
        assertTrue(WorkspacePathContract.parse("G07/ED:2026/SCI/P01") is WorkspacePathContract.ParseResult.Invalid)
        assertTrue(WorkspacePathContract.parse("G07/ED2026/SCI?/P01") is WorkspacePathContract.ParseResult.Invalid)
    }

    @Test fun editionKeyIsCanonicalizedToUppercase() {
        val resolved = WorkspacePathContract.parse("G07/ed2026/ARAB/P01")
            as WorkspacePathContract.ParseResult.Resolved
        assertEquals("ED2026", resolved.value.editionKey)
        assertEquals("G07/ed2026/ARAB/P01", resolved.value.normalizedRelativePath)
        assertEquals("G07/ED2026/ARAB/P01", resolved.value.canonicalRelativePath)
    }

    @Test fun rejectsReservedCrossPlatformPathNames() {
        assertTrue(WorkspacePathContract.parse("G07/CON/ARAB/P01") is WorkspacePathContract.ParseResult.Invalid)
        assertTrue(WorkspacePathContract.parse("G07/ED2026/NUL/P01") is WorkspacePathContract.ParseResult.Invalid)
        assertTrue(WorkspacePathContract.parse("G07/ED2026/ARAB/LPT1") is WorkspacePathContract.ParseResult.Invalid)
    }

    @Test fun rejectsComponentThatDoesNotBelongToSubject() {
        assertTrue(
            WorkspacePathContract.parse("G07/ED2026/ARAB/COURSE/P01")
                is WorkspacePathContract.ParseResult.Invalid
        )
    }

    @Test fun disabledCatalogEntryCannotResolve() {
        val snapshot = WorkspacePathContract.CatalogSnapshot(
            enabledKeysByKind = mapOf("GRADE" to emptySet(), "SUBJECT" to setOf("SCI"), "COMPONENT" to emptySet())
        )
        assertTrue(WorkspacePathContract.parse("G07/ED2026/SCI/P01", snapshot) is WorkspacePathContract.ParseResult.NeedsMapping)
    }
    @Test fun unknownComponentRequiresMappingRatherThanGuessing() {
        val result = WorkspacePathContract.parse("G07/ED2026/ENG/UNKNOWN/P01")
        assertTrue(result is WorkspacePathContract.ParseResult.NeedsMapping)
        assertEquals("UNKNOWN", (result as WorkspacePathContract.ParseResult.NeedsMapping).segment)
    }

    @Test fun rejectsTraversalAndAbsolutePaths() {
        assertTrue(WorkspacePathContract.parse("../G07/ED2026/SCI/P01") is WorkspacePathContract.ParseResult.Invalid)
        assertTrue(WorkspacePathContract.parse("/G07/ED2026/SCI/P01") is WorkspacePathContract.ParseResult.Invalid)
        assertTrue(WorkspacePathContract.parse("C:/G07/ED2026/SCI/P01") is WorkspacePathContract.ParseResult.Invalid)
    }

    @Test fun doesNotInventPartKeys() {
        assertTrue(WorkspacePathContract.parse("G07/ED2026/SCI/TERM_1") is WorkspacePathContract.ParseResult.NeedsMapping)
    }
}

class PdfImageNumberingTest {
    @Test fun defaultsPdfPageTwoToImageOneAndCoverIsExcluded() {
        val numbering = PdfImageNumbering()
        assertNull(numbering.imageSequenceForPdfPage(1))
        assertEquals(1, numbering.imageSequenceForPdfPage(2))
        assertEquals(2, numbering.imageSequenceForPdfPage(3))
    }

    @Test fun userCanChangeFirstNumberedPdfPage() {
        val numbering = PdfImageNumbering(firstNumberedPdfPage = 4, coverPdfPage = 1)
        assertNull(numbering.imageSequenceForPdfPage(3))
        assertEquals(1, numbering.imageSequenceForPdfPage(4))
        assertEquals(2, numbering.imageSequenceForPdfPage(5))
    }

    @Test fun coverIsExcludedEvenWhenInsideNumberedRangeAndFollowingImagesStayContiguous() {
        val numbering = PdfImageNumbering(firstNumberedPdfPage = 2, coverPdfPage = 3)
        assertEquals(1, numbering.imageSequenceForPdfPage(2))
        assertNull(numbering.imageSequenceForPdfPage(3))
        assertEquals(2, numbering.imageSequenceForPdfPage(4))
    }

    @Test fun coverCanBeDisabled() {
        val numbering = PdfImageNumbering(firstNumberedPdfPage = 1, coverPdfPage = null)
        assertEquals(1, numbering.imageSequenceForPdfPage(1))
        assertEquals(2, numbering.imageSequenceForPdfPage(2))
    }

    @Test fun validatesSelectionsAgainstPdfPageCount() {
        assertTrue(PdfImageNumbering().isValidForPdf(100))
        assertFalse(PdfImageNumbering(firstNumberedPdfPage = 101, coverPdfPage = 1).isValidForPdf(100))
        assertFalse(PdfImageNumbering(firstNumberedPdfPage = 2, coverPdfPage = 101).isValidForPdf(100))
    }
}
