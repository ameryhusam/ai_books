package com.example.data.workspace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookMetadataMapperComponentTest {
    @Test
    fun componentIsOptionalForEverySubject() {
        assertTrue(BookMetadataMapper.isValidBookIdentity("G07", "ARAB", null))
        assertTrue(BookMetadataMapper.isValidBookIdentity("G07", "SCI", null))
        assertTrue(BookMetadataMapper.isValidBookIdentity("G07", "SOC", null))
    }

    @Test
    fun builtInComponentsAreAssociatedOnlyWithTheirDeclaredSubjects() {
        assertEquals(setOf("GEO", "HIST", "TARBIA"), BookMetadataMapper.defaultComponentsForSubject("SOC").keys)
        assertEquals(setOf("COURSE", "WORKBOOK"), BookMetadataMapper.defaultComponentsForSubject("ENG").keys)
        assertEquals(setOf("COURSE"), BookMetadataMapper.defaultComponentsForSubject("SCI").keys)
        assertTrue(BookMetadataMapper.defaultComponentsForSubject("ARAB").isEmpty())

        assertTrue(BookMetadataMapper.isDefaultComponentForSubject("SCI", "COURSE"))
        assertFalse(BookMetadataMapper.isDefaultComponentForSubject("ARAB", "COURSE"))
        assertFalse(BookMetadataMapper.isDefaultComponentForSubject("ENG", "HIST"))
    }

    @Test
    fun componentIdentityValidationChecksSyntaxWhileRoomCatalogOwnsSubjectBinding() {
        assertTrue(BookMetadataMapper.isValidBookIdentity("G07", "ARAB", "GRAMMAR"))
        assertTrue(BookMetadataMapper.isValidBookIdentity("G07", "ARAB", "READING"))
        assertFalse(BookMetadataMapper.isValidBookIdentity("G07", "ARAB", "BAD-KEY"))
        assertTrue(
            WorkspacePathContract.parse("G07/2026/ARAB/GRAMMAR/P01")
                is WorkspacePathContract.ParseResult.NeedsMapping
        )
    }
}
