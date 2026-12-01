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
    fun componentMembershipIsNotInferredFromBuiltInKeys() {
        assertTrue(BookMetadataMapper.defaultComponentsForSubject("SOC").isEmpty())
        assertTrue(BookMetadataMapper.defaultComponentsForSubject("ENG").isEmpty())
        assertTrue(BookMetadataMapper.defaultComponentsForSubject("SCI").isEmpty())
        assertTrue(BookMetadataMapper.defaultComponentsForSubject("ARAB").isEmpty())
        assertFalse(BookMetadataMapper.isDefaultComponentForSubject("SCI", "COURSE"))
        assertFalse(BookMetadataMapper.isDefaultComponentForSubject("ENG", "HIST"))
        assertTrue(
            WorkspacePathContract.parse("G07/2026/ENG/COURSE/P01")
                is WorkspacePathContract.ParseResult.NeedsMapping
        )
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
