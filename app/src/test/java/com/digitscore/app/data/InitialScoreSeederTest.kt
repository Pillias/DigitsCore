package com.digitscore.app.data

import com.digitscore.app.engine.CumulativeUse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class InitialScoreSeederTest {
    private val zone = ZoneId.of("Asia/Seoul")
    private val minute = 60_000L
    private val hour = 60 * minute
    private val day = 24 * hour
    private val now = LocalDate.of(2026, 12, 20).atTime(22, 0).atZone(zone).toInstant().toEpochMilli()
    private val historyStart = now - 7 * day

    private fun at(daysAgo: Int, hourOfDay: Int, minuteOfHour: Int = 0): Long =
        LocalDate.of(2026, 12, 20).minusDays(daysAgo.toLong()).atTime(hourOfDay, minuteOfHour)
            .atZone(zone).toInstant().toEpochMilli()

    private fun use(start: Long, minutes: Int, managed: Boolean, pkg: String = if (managed) "video" else "chat") =
        CumulativeUse(start, start + minutes * minute, managed, "$pkg:$start", start, pkg, pkg)

    private fun week(perDay: (Int) -> List<CumulativeUse>): List<CumulativeUse> = (6 downTo 0).flatMap(perDay)

    private fun score(uses: List<CumulativeUse>): Int {
        val record = InitialScoreSeeder.compute(uses, emptyList(), historyStart, now, zone)
        assertNotNull(record)
        return CumulativeScoreStore.detail(record!!).finalScore
    }

    @Test
    fun noHistoryStartsAtDefault() {
        assertNull(InitialScoreSeeder.compute(emptyList(), emptyList(), historyStart, now, zone))
    }

    @Test
    fun shortHistoryShowsAPredictedScore() {
        val start = now - 5 * hour
        fun short(vararg uses: CumulativeUse) = InitialScoreSeeder.compute(uses.toList(), emptyList(), historyStart, now, zone)!!
        val heavy = short(use(start, 200, managed = true))
        val light = short(use(start, 5, managed = false))
        assertTrue(InitialScoreSeeder.isPredicted(heavy))
        val heavyScore = CumulativeScoreStore.detail(heavy).finalScore
        val lightScore = CumulativeScoreStore.detail(light).finalScore
        assertTrue("heavy=$heavyScore light=$lightScore", heavyScore < lightScore - 5)
        assertTrue("heavy=$heavyScore light=$lightScore", heavyScore in 40..74 && lightScore in 75..95)
    }

    @Test
    fun aFewMinutesOfUseStayNearATypicalDay() {
        val start = now - 10 * minute
        val predicted = InitialScoreSeeder.predictedStart(listOf(use(start, 8, managed = true)), start, now, zone)
        assertTrue("predicted=$predicted", predicted in 65.0..80.0)
    }

    @Test
    fun longHistoryIsNotAPrediction() {
        val record = InitialScoreSeeder.compute(listOf(use(at(1, 9), 15, managed = false)), emptyList(), historyStart, now, zone)!!
        assertEquals(false, InitialScoreSeeder.isPredicted(record))
    }

    @Test
    fun heavyContinuousUseScoresLowerThanLightUse() {
        // 매일 밤 3시간 쉬지 않고 관리 앱을 본 한 주
        val heavy = score(week { d -> listOf(use(at(d, 20), 180, managed = true), use(at(d, 8), 30, managed = true)) })
        // 매일 10분씩 세 번, 쉬어 가며 쓴 한 주
        val light = score(week { d -> listOf(9, 13, 19).map { h -> use(at(d, h), 10, managed = false) } })
        assertTrue("heavy=$heavy light=$light", heavy < 75)
        assertTrue("heavy=$heavy light=$light", light > heavy)
        assertTrue("light=$light", light >= 75)
    }

    @Test
    fun startsAtFirstRecordedUseWithoutInventingRest() {
        val first = at(2, 9, 30) + 20_000L
        val uses = listOf(use(first, 15, managed = false), use(at(1, 12), 15, managed = false), use(at(0, 9), 15, managed = false))
        val record = InitialScoreSeeder.compute(uses, emptyList(), historyStart, now, zone)!!
        assertEquals(at(2, 9, 31), record.startedAt)
        assertEquals(now, record.checkpoint.timestamp)
        assertEquals(3, InitialScoreSeeder.coveredDays(record))
    }

    @Test
    fun ignoresUsesAfterSettledEnd() {
        val uses = listOf(use(at(1, 9), 15, managed = false), use(now - minute, 30, managed = true))
        val record = InitialScoreSeeder.compute(uses, emptyList(), historyStart, now, zone)!!
        assertEquals(now, record.checkpoint.timestamp)
    }

    @Test
    fun insightNamesTheAppThatLoweredTheScoreMostNotTheLongestOne() {
        val uses = week { d ->
            listOf(use(at(d, 9), 100, managed = false, pkg = "book"), use(at(d, 20), 90, managed = true, pkg = "video"))
        }
        val movements = mutableListOf<com.digitscore.app.engine.ScoreMovement>()
        val unlocks = (0..6).flatMap { d -> listOf(at(d, 9), at(d, 20)) }
        val record = InitialScoreSeeder.compute(uses, unlocks, historyStart, now, zone, movements::add)!!
        val insight = InitialScoreSeeder.insight(record, uses, unlocks, movements)
        assertEquals("video", insight.topLossPackage)
        // 첫 사용(6일 전 09:00)부터 오늘 22:00까지 약 6.5일: 7일치를 실제 길이로 나눕니다.
        assertTrue("minutes=${insight.dailyMinutes}", insight.dailyMinutes in 200..206)
        assertEquals(2, insight.dailyUnlocks)
    }

    @Test
    fun insightOfLessThanADayIsATotal() {
        val start = now - 3 * hour
        val uses = listOf(use(start, 30, managed = true, pkg = "video"))
        val record = InitialScoreSeeder.compute(uses, listOf(start), historyStart, now, zone)!!
        val insight = InitialScoreSeeder.insight(record, uses, listOf(start), emptyList())
        assertEquals(30, insight.dailyMinutes)
        assertEquals(1, insight.dailyUnlocks)
        assertNull(insight.topLossPackage)
    }
}
