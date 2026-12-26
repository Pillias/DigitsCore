package com.digitscore.app.ui.dashboard

import com.digitscore.app.model.AppUsage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentTopAppsTest {
    private val hour = 3_600_000L
    private val day = 24 * hour
    private fun app(pkg: String, min: Long, name: String = pkg) =
        AppUsage(packageName = pkg, appName = name, usageTimeMillis = min * 60_000L)

    @Test
    fun showsOnlyDuringFirst24HoursAfterStart() {
        val start = 100 * day
        assertFalse(RecentTopApps.isInShowWindow(0L, start))
        assertTrue(RecentTopApps.isInShowWindow(start, start))
        assertTrue(RecentTopApps.isInShowWindow(start, start + day - 1))
        assertFalse(RecentTopApps.isInShowWindow(start, start + day))
        assertFalse(RecentTopApps.isInShowWindow(start, start - 1))
    }

    @Test
    fun picksTopThreeAsDailyAverage() {
        val summary = RecentTopApps.summarize(
            listOf(app("video", 700), app("chat", 350), app("maps", 70), app("game", 14), app("me", 9_999)),
            coveredMillis = 7 * day, excludePackages = setOf("me")
        )
        assertEquals(7, summary.days)
        assertEquals(listOf("video", "chat", "maps"), summary.rows.map { it.packageName })
        assertEquals(listOf(100L, 50L, 10L), summary.rows.map { it.minutes })
    }

    @Test
    fun lessThanADayIsATotalNotAnInflatedAverage() {
        val summary = RecentTopApps.summarize(listOf(app("video", 30)), coveredMillis = 3 * hour)
        assertEquals(1, summary.days)
        assertEquals(30L, summary.rows.single().minutes)
    }

    @Test
    fun partialDaysDivideByRealLength() {
        val summary = RecentTopApps.summarize(listOf(app("video", 90)), coveredMillis = day + 12 * hour)
        assertEquals(2, summary.days)
        assertEquals(60L, summary.rows.single().minutes)
    }

    @Test
    fun skipsAppsUnderOneMinuteADayAndFallsBackToPackageName() {
        val summary = RecentTopApps.summarize(
            listOf(app("a", 6), app("b", 70, name = "")), coveredMillis = 7 * day
        )
        assertEquals("b", summary.rows.single().appName)
    }
}
