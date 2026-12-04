package com.example.data.workspace

import org.junit.Assert.*
import java.nio.file.Files
import org.junit.Test

class WorkspacePathContractTest {

    @Test
    fun relativeCoverPathResolvesAgainstWorkspaceRootWhileAbsoluteAndSafPathsRemainUnchanged() {
        val root = Files.createTempDirectory("workspace-cover-path").toFile()
        try {
            val cover = java.io.File(root, "G07/2026/SCI/BOTH/cover.png")
            cover.parentFile?.mkdirs()
            cover.writeBytes(byteArrayOf(1, 2, 3))

            assertEquals(cover.canonicalPath, UriIO.resolveWorkspacePath(root.absolutePath, "G07/2026/SCI/BOTH/cover.png"))
            assertEquals(cover.absolutePath, UriIO.resolveWorkspacePath(root.absolutePath, cover.absolutePath))
            assertEquals("content://provider/document/cover", UriIO.resolveWorkspacePath(root.absolutePath, "content://provider/document/cover"))
            assertNull(UriIO.resolveWorkspacePath(root.absolutePath, "../../outside/cover.png"))
            assertNull(UriIO.resolveWorkspacePath(null, "G07/2026/SCI/BOTH/cover.png"))
        } finally {
            root.deleteRecursively()
        }
    }
    @Test fun parsesSubjectWithoutComponent() {
        val result = WorkspacePathContract.parse("G07/2026/SCI/P01") as WorkspacePathContract.ParseResult.Resolved
        assertEquals("G07", result.value.gradeKey)
        assertEquals("2026", result.value.editionKey)
        assertEquals("SCI", result.value.subjectKey)
        assertNull(result.value.componentKey)
        assertEquals("P01", result.value.partKey)
    }

    @Test fun parsesOptionalComponent() {
        val catalog = WorkspacePathContract.CatalogSnapshot(
            enabledKeysByKind = mapOf("GRADE" to setOf("G07"), "SUBJECT" to setOf("SOC"), "COMPONENT" to setOf("HIST")),
            componentKeysBySubject = mapOf("SOC" to setOf("HIST"))
        )
        val result = WorkspacePathContract.parse("G07/2026/SOC/HIST/BOTH", catalog) as WorkspacePathContract.ParseResult.Resolved
        assertEquals("HIST", result.value.componentKey)
        assertEquals("BOTH", result.value.partKey)
    }

    @Test fun englishWorkbookIsAnOptionalKnownComponent() {
        val catalog = WorkspacePathContract.CatalogSnapshot(
            enabledKeysByKind = mapOf("GRADE" to setOf("G07"), "SUBJECT" to setOf("ENG"), "COMPONENT" to setOf("WORKBOOK")),
            componentKeysBySubject = mapOf("ENG" to setOf("WORKBOOK"))
        )
        val result = WorkspacePathContract.parse("G07/2026/ENG/WORKBOOK/P01", catalog) as WorkspacePathContract.ParseResult.Resolved
        assertEquals("WORKBOOK", result.value.componentKey)
    }

    @Test fun arabicBookDoesNotRequireSyntheticComponent() {
        val result = WorkspacePathContract.parse("G07/2026/ARAB/P01") as WorkspacePathContract.ParseResult.Resolved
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
        val result = WorkspacePathContract.parse("G07/2026/SCIENCE/P01", snapshot)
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
        val resolved = WorkspacePathContract.parse("G07/2026/SCIENCE/P01", snapshot)
            as WorkspacePathContract.ParseResult.Resolved
        assertEquals("G07/2026/SCIENCE/P01", resolved.value.normalizedRelativePath)
        assertEquals("G07/2026/SCI/P01", resolved.value.canonicalRelativePath)
    }

    @Test fun rejectsUnsafeEditionAndNonPortablePathCharacters() {
        assertTrue(WorkspacePathContract.parse("G07/../SCI/P01") is WorkspacePathContract.ParseResult.Invalid)
        assertTrue(WorkspacePathContract.parse("G07/ED:2026/SCI/P01") is WorkspacePathContract.ParseResult.Invalid)
        assertTrue(WorkspacePathContract.parse("G07/2026/SCI?/P01") is WorkspacePathContract.ParseResult.Invalid)
    }

    @Test fun arabicAndPersianYearDigitsNormalizeToAsciiWithoutChangingSourcePath() {
        val arabic = WorkspacePathContract.parse("G07/٢٠٢٦/ARAB/P01")
            as WorkspacePathContract.ParseResult.Resolved
        assertEquals("2026", arabic.value.editionKey)
        assertEquals("G07/٢٠٢٦/ARAB/P01", arabic.value.normalizedRelativePath)
        assertEquals("G07/2026/ARAB/P01", arabic.value.canonicalRelativePath)

        val persian = WorkspacePathContract.parse("G07/۲۰۲۶/SCI/P01")
            as WorkspacePathContract.ParseResult.Resolved
        assertEquals("2026", persian.value.editionKey)
        assertEquals("G07/2026/SCI/P01", persian.value.canonicalRelativePath)
    }

    @Test fun rejectsOldEditionPrefixAndNonYearKeys() {
        assertTrue(WorkspacePathContract.parse("G07/ED2026/SCI/P01") is WorkspacePathContract.ParseResult.Invalid)
        assertTrue(WorkspacePathContract.parse("G07/26/SCI/P01") is WorkspacePathContract.ParseResult.Invalid)
        assertTrue(WorkspacePathContract.parse("G07/202A/SCI/P01") is WorkspacePathContract.ParseResult.Invalid)
    }

    @Test fun canonicalBookKeyIsIsolatedByEditionYear() {
        fun identity(year: String, subject: String = "SCI", component: String? = null) =
            RoomBookIndexProjection.canonicalBookIdentity(
                gradeKey = "G07",
                editionKey = year,
                subjectKey = subject,
                componentKey = component,
                sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
                partKey = "P01"
            )

        val oldEdition = identity("2025")
        val newEdition = identity("2026")
        assertEquals("G07|2025|SCI|BASE|P01", oldEdition.bookKey)
        assertEquals("G07|2026|SCI|BASE|P01", newEdition.bookKey)
        assertNotEquals(oldEdition.bookKey, newEdition.bookKey)
        assertEquals("G07/2026/SCI/P01", newEdition.canonicalBookRel)

        val arabic = identity("2026", "ARAB")
        assertNull(arabic.componentKey)
        assertEquals("G07/2026/ARAB/P01", arabic.canonicalBookRel)

        val english = identity("2026", "ENG", "COURSE")
        assertEquals("G07/2026/ENG/COURSE/P01", english.canonicalBookRel)
    }

    @Test fun canonicalIdentityRejectsMissingOrPrefixedEdition() {
        val missing = runCatching {
            RoomBookIndexProjection.canonicalBookIdentity(
                gradeKey = "G07", editionKey = "", subjectKey = "SCI",
                componentKey = null, sourceLayout = IndexSourceLayout.SINGLE_PART_FILE, partKey = "P01"
            )
        }
        val prefixed = runCatching {
            RoomBookIndexProjection.canonicalBookIdentity(
                gradeKey = "G07", editionKey = "ED2026", subjectKey = "SCI",
                componentKey = null, sourceLayout = IndexSourceLayout.SINGLE_PART_FILE, partKey = "P01"
            )
        }
        assertTrue(missing.isFailure)
        assertTrue(prefixed.isFailure)
    }

    @Test fun rejectsReservedCrossPlatformPathNames() {
        assertTrue(WorkspacePathContract.parse("G07/CON/ARAB/P01") is WorkspacePathContract.ParseResult.Invalid)
        assertTrue(WorkspacePathContract.parse("G07/2026/NUL/P01") is WorkspacePathContract.ParseResult.Invalid)
        assertTrue(WorkspacePathContract.parse("G07/2026/ARAB/LPT1") is WorkspacePathContract.ParseResult.Invalid)
    }

    @Test fun rejectsComponentThatDoesNotBelongToSubject() {
        assertTrue(
            WorkspacePathContract.parse(
                "G07/2026/ARAB/COURSE/P01",
                WorkspacePathContract.CatalogSnapshot(
                    enabledKeysByKind = mapOf("GRADE" to setOf("G07"), "SUBJECT" to setOf("ARAB"), "COMPONENT" to setOf("COURSE")),
                    componentKeysBySubject = mapOf("ARAB" to emptySet())
                )
            ) is WorkspacePathContract.ParseResult.Invalid
        )
    }

    @Test fun disabledCatalogEntriesRemainResolvableForExistingWorkspaceReferences() {
        val snapshot = WorkspacePathContract.CatalogSnapshot(
            enabledKeysByKind = mapOf("GRADE" to emptySet(), "SUBJECT" to setOf("SCI"), "COMPONENT" to emptySet()),
            knownKeysByKind = mapOf("GRADE" to setOf("G07"), "SUBJECT" to setOf("SCI"), "COMPONENT" to emptySet())
        )
        assertTrue(WorkspacePathContract.parse("G07/2026/SCI/P01", snapshot) is WorkspacePathContract.ParseResult.Resolved)
        assertTrue(WorkspacePathContract.parse("G08/2026/SCI/P01", snapshot) is WorkspacePathContract.ParseResult.NeedsMapping)
    }
    @Test fun unknownComponentRequiresMappingRatherThanGuessing() {
        val result = WorkspacePathContract.parse("G07/2026/ENG/UNKNOWN/P01")
        assertTrue(result is WorkspacePathContract.ParseResult.NeedsMapping)
        assertEquals("UNKNOWN", (result as WorkspacePathContract.ParseResult.NeedsMapping).segment)
    }

    @Test fun rejectsTraversalAndAbsolutePaths() {
        assertTrue(WorkspacePathContract.parse("../G07/2026/SCI/P01") is WorkspacePathContract.ParseResult.Invalid)
        assertTrue(WorkspacePathContract.parse("/G07/2026/SCI/P01") is WorkspacePathContract.ParseResult.Invalid)
        assertTrue(WorkspacePathContract.parse("C:/G07/2026/SCI/P01") is WorkspacePathContract.ParseResult.Invalid)
    }

    @Test fun doesNotInventPartKeys() {
        assertTrue(WorkspacePathContract.parse("G07/2026/SCI/TERM_1") is WorkspacePathContract.ParseResult.NeedsMapping)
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
