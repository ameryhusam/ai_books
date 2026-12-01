package com.example.data.workspace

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
    fun knownComponentsAreNotHardBoundToOneSubject() {
        assertTrue(BookMetadataMapper.isValidBookIdentity("G07", "ARAB", "COURSE"))
        assertTrue(BookMetadataMapper.isValidBookIdentity("G07", "ARAB", "WORKBOOK"))
        assertTrue(BookMetadataMapper.isValidBookIdentity("G07", "MATH", "GEO"))
        assertTrue(BookMetadataMapper.isValidBookIdentity("G07", "SCI", "HIST"))
    }

    @Test
    fun syntacticallyValidComponentsCanBeRegisteredForAnySubject() {
        assertTrue(BookMetadataMapper.isValidBookIdentity("G07", "ARAB", "GRAMMAR"))
        assertTrue(BookMetadataMapper.isValidBookIdentity("G07", "ARAB", "READING"))
        assertFalse(BookMetadataMapper.isValidBookIdentity("G07", "ARAB", "BAD-KEY"))
    }
}
