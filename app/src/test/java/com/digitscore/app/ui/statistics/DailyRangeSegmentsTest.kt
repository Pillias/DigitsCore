package com.digitscore.app.ui.statistics

import org.junit.Assert.assertEquals
import org.junit.Test

class DailyRangeSegmentsTest {
    @Test
    fun missingDaysBreakTheLine() {
        assertEquals(listOf(0..1, 3..3, 5..6), dailySegments(listOf(4, 4, null, 4, null, 4, 4)))
    }

    @Test
    fun differentScoreModelsAreNotJoined() {
        assertEquals(listOf(0..1, 2..3), dailySegments(listOf(3, 3, 4, 4)))
    }

    @Test
    fun noRecordsDrawNothing() {
        assertEquals(emptyList<IntRange>(), dailySegments(listOf(null, null)))
        assertEquals(emptyList<IntRange>(), dailySegments(emptyList()))
    }
}
