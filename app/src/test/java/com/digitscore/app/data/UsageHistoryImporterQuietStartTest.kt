package com.digitscore.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageHistoryImporterQuietStartTest {
    private val start = 1_000_000_000L

    @Test
    fun quietOnlyRightAfterFirstStart() {
        assertTrue(UsageHistoryImporter.isWithinQuietStart(start, start))
        assertTrue(UsageHistoryImporter.isWithinQuietStart(start, start + 9 * 60_000L))
        assertFalse(UsageHistoryImporter.isWithinQuietStart(start, start + 10 * 60_000L))
    }

    @Test
    fun existingUsersWithoutStartTimeAreNeverQuiet() {
        assertFalse(UsageHistoryImporter.isWithinQuietStart(0L, start))
    }

    @Test
    fun clockGoingBackIsNotQuiet() {
        assertFalse(UsageHistoryImporter.isWithinQuietStart(start, start - 1))
    }
}
