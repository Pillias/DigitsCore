package com.digitscore.app.ui.dashboard

import com.digitscore.app.model.AppCategoryType
import com.digitscore.app.model.AppUsage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone

class TodayVsYesterdayTopAppsTest {
    private val zone = ZoneId.of("Asia/Seoul")
    private lateinit var savedZone: TimeZone

    @Before
    fun setUp() {
        savedZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone(zone))
    }

    @After
    fun tearDown() = TimeZone.setDefault(savedZone)

    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()
    private fun app(pkg: String, min: Long, type: AppCategoryType = AppCategoryType.NEUTRAL, name: String = pkg) =
        AppUsage(packageName = pkg, appName = name, usageTimeMillis = min * 60_000L, categoryType = type)

    @Test
    fun showsOnlyDuringFirst24HoursAfterStart() {
        val start = at("2026-12-24T10:00:00")
        assertFalse(TodayVsYesterdayTopApps.isInShowWindow(0L, start))
        assertTrue(TodayVsYesterdayTopApps.isInShowWindow(start, start))
        assertTrue(TodayVsYesterdayTopApps.isInShowWindow(start, at("2026-12-25T09:59:00")))
        assertFalse(TodayVsYesterdayTopApps.isInShowWindow(start, at("2026-12-25T10:00:00")))
        assertFalse(TodayVsYesterdayTopApps.isInShowWindow(start, at("2026-12-24T09:00:00")))
    }

    @Test
    fun yesterdayRangeStartsAtYesterdaysFiveAmAndEnds24HoursAgo() {
        val range = TodayVsYesterdayTopApps.yesterdaySameTimeRange(at("2026-12-24T14:30:00"))
        assertEquals(at("2026-12-23T05:00:00"), range.first)
        assertEquals(at("2026-12-23T14:30:00"), range.last)
    }

    @Test
    fun afterMidnightBeforeFiveStillComparesWithYesterdaysActivityDay() {
        // 12/25 02:00은 12/24 활동일. 어제 같은 시각은 12/24 02:00, 그 활동일(12/23 05:00 시작)에 속합니다.
        val range = TodayVsYesterdayTopApps.yesterdaySameTimeRange(at("2026-12-25T02:00:00"))
        assertEquals(at("2026-12-23T05:00:00"), range.first)
        assertEquals(at("2026-12-24T02:00:00"), range.last)
    }

    @Test
    fun picksTopThreeTodayAndPairsYesterdayMinutes() {
        val today = listOf(
            app("video", 50, AppCategoryType.entries.last()),
            app("chat", 30),
            app("maps", 40, AppCategoryType.EXEMPT),
            app("game", 10),
            app("com.digitscore.app", 99)
        )
        val yesterday = listOf(app("video", 20), app("chat", 45), app("other", 70))
        val rows = TodayVsYesterdayTopApps.compare(today, yesterday, excludePackages = setOf("com.digitscore.app"))

        assertEquals(listOf("video", "maps", "chat"), rows.map { it.packageName })
        assertEquals(listOf(50L, 40L, 30L), rows.map { it.todayMillis / 60_000L })
        assertEquals(listOf(20L, 0L, 45L), rows.map { it.yesterdayMillis / 60_000L })
        assertEquals(AppCategoryType.EXEMPT.level, rows[1].categoryLevel)
    }

    @Test
    fun skipsAppsUnderOneMinuteAndFallsBackToPackageName() {
        val rows = TodayVsYesterdayTopApps.compare(
            today = listOf(app("a", 0), app("b", 5, name = ""), AppUsage("c", "c", 59_000L)),
            yesterday = emptyList()
        )
        assertEquals(1, rows.size)
        assertEquals("b", rows[0].appName)
        assertEquals(0L, rows[0].yesterdayMillis)
    }
}
