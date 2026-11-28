package com.example.domain.exam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamProctoringTrackerTest {

    @Test
    fun classifiesUnproctoredCleanWarningAndFlaggedCorrectly() {
        val unproctored = ExamProctoringTracker.evaluate(proctored = false, focusLossCount = 5, timedOut = false)
        assertFalse(unproctored.proctored)
        assertEquals(0, unproctored.focusLossCount)
        assertEquals(ExamProctoringStatus.UNPROCTORED, unproctored.status)

        val clean = ExamProctoringTracker.evaluate(proctored = true, focusLossCount = 0, timedOut = false)
        assertTrue(clean.proctored)
        assertEquals(ExamProctoringStatus.CLEAN, clean.status)

        val warning = ExamProctoringTracker.evaluate(proctored = true, focusLossCount = 2, timedOut = false)
        assertEquals(ExamProctoringStatus.WARNING, warning.status)
        assertEquals(2, warning.focusLossCount)

        val flagged = ExamProctoringTracker.evaluate(proctored = true, focusLossCount = 3, timedOut = true)
        assertEquals(ExamProctoringStatus.FLAGGED, flagged.status)
        assertTrue(flagged.notes.contains("3"))
        assertTrue(flagged.notes.contains("انتهاء الوقت"))
    }
}
