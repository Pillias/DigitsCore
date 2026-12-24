package com.digitscore.app.ui.dashboard

import com.digitscore.app.data.InitialScoreSeeder.Notice
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeHeadlineTest {
    private val notice = Notice(days = 1, hours = 5, predicted = true)

    @Test
    fun firstDayExplainsTheScore() {
        assertEquals(HomeHeadline.FirstScore(notice), HomeHeadline.choose(null, notice, null, 3))
    }

    @Test
    fun yesterdayUntilThereIsAUsual() {
        assertEquals(HomeHeadline.VersusYesterday(3), HomeHeadline.choose(null, null, null, 3))
        assertEquals(HomeHeadline.VersusUsual(5), HomeHeadline.choose(null, null, 5, 3))
    }

    @Test
    fun restGainComesFirstAndFlowLast() {
        assertEquals(HomeHeadline.RestGain(2), HomeHeadline.choose(2, notice, 5, 3))
        assertEquals(HomeHeadline.Flow, HomeHeadline.choose(null, null, null, null))
    }
}
