package com.digitscore.app.data

import com.digitscore.app.data.entity.CoreIndexSampleEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId

class UsualScoreComparisonTest {
    private val zone = ZoneId.of("Asia/Seoul")
    private val day = 24 * 3_600_000L
    private val now = java.time.ZonedDateTime.of(2026, 10, 26, 15, 0, 0, 0, zone).toInstant().toEpochMilli()

    private fun sample(ts: Long, score: Double) = CoreIndexSampleEntity(ts, ts, "d", score.toInt(), score, 0.0, 0.0, "balanced")

    @Test
    fun comparesWithMedianOfSameTimeOverRecentDays() {
        val samples = (1..10).map { d -> sample(now - d * day + 10 * 60_000L, 70.0 + d % 3) } // 70~72
        assertEquals(71.0, UsualScoreComparison.usualScore(samples, now, zone)!!, 1e-9)
        assertEquals(5, UsualScoreComparison.difference(samples, 76.0, now, zone))
    }

    @Test
    fun hidesWhenFewerThanSevenDays() {
        val samples = (1..6).map { d -> sample(now - d * day, 70.0) }
        assertNull(UsualScoreComparison.usualScore(samples, now, zone))
    }

    @Test
    fun ignoresOtherTimesOfDayAndToday() {
        val samples = (1..8).map { d -> sample(now - d * day, 60.0) } +
            (1..8).map { d -> sample(now - d * day + 5 * 3_600_000L, 90.0) } + // 5시간 다른 시각
            listOf(sample(now - 3_600_000L, 99.0)) // 오늘
        assertEquals(60.0, UsualScoreComparison.usualScore(samples, now, zone)!!, 1e-9)
    }

    @Test
    fun comparesWithYesterdaySameTime() {
        val samples = listOf(sample(now - day - 10 * 60_000L, 70.0), sample(now - day + 3 * 3_600_000L, 40.0), sample(now, 90.0))
        assertEquals(5, UsualScoreComparison.yesterdayDifference(samples, 75.0, now))
        assertNull(UsualScoreComparison.yesterdayDifference(samples.drop(1), 75.0, now))
    }

    @Test
    fun usualRangeIsMyOwnMiddleHalfPerHour() {
        val samples = (1..9).map { d -> sample(now - (d + 1) * day, 60.0 + d) } // 61~69, 15시만
        val range = UsualScoreComparison.usualRange(samples, now, zone)
        assertEquals(setOf(15), range.map { java.time.Instant.ofEpochMilli(it.timestampMillis).atZone(zone).hour }.toSet())
        assertEquals(63.0, range.first().low, 1e-9)
        assertEquals(67.0, range.first().high, 1e-9)
    }

    @Test
    fun usualRangeNeedsSevenDaysAndSkipsTheLastDay() {
        val samples = (0..6).map { d -> sample(now - d * day, 60.0) } // 최근 24시간 1일 + 그 전 6일
        assertEquals(emptyList<UsualScoreComparison.RangePoint>(), UsualScoreComparison.usualRange(samples, now, zone))
    }
}
