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
    fun shortHistoryStartsAtDefault() {
        val uses = listOf(use(now - 3 * hour, 20, managed = true))
        assertNull(InitialScoreSeeder.compute(uses, emptyList(), historyStart, now, zone))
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
}
