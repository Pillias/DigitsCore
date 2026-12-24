package com.digitscore.app.data.benchmark

import com.digitscore.app.data.StatisticsStore
import com.digitscore.app.data.entity.ScoreHourEntity
import com.digitscore.app.data.entity.ScoreImpactHourEntity
import com.digitscore.app.data.entity.UsageHourEntity
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ParticipantIdsTest {
    private val day = 24L * 3_600_000L
    private var counter = 0
    private fun ids() = { "id-${++counter}" }

    @Test
    fun createsIdWhenMissing() {
        val state = ParticipantIds.ensureCurrent(ParticipantIds.State(null, emptyList()), 1_000L, ids())
        assertEquals("id-1", state.current?.id)
        assertTrue(state.previous.isEmpty())
    }

    @Test
    fun keepsIdWithin30DaysAndRotatesAfter() {
        val start = ParticipantIds.ensureCurrent(ParticipantIds.State(null, emptyList()), 0L, ids())
        val day29 = ParticipantIds.ensureCurrent(start, 29 * day, ids())
        assertEquals("id-1", day29.current?.id)
        val day30 = ParticipantIds.ensureCurrent(day29, 30 * day, ids())
        assertEquals("id-2", day30.current?.id)
        // 지난 ID는 서버 삭제 요청을 위해 남깁니다.
        assertEquals(listOf("id-2", "id-1"), day30.allIds)
    }

    @Test
    fun rotatesWhenClockWentBackwards() {
        val start = ParticipantIds.State(ParticipantIds.Entry("future", 100 * day), emptyList())
        val next = ParticipantIds.ensureCurrent(start, 10 * day, ids())
        assertNotEquals("future", next.current?.id)
        assertTrue("future" in next.allIds)
    }

    @Test
    fun dropsIdsTheServerNoLongerHolds() {
        val old = ParticipantIds.Entry("old", 0L)
        val recent = ParticipantIds.Entry("recent", 300 * day)
        val state = ParticipantIds.prune(ParticipantIds.State(ParticipantIds.Entry("now", 400 * day), listOf(recent, old)), 400 * day)
        assertEquals(listOf("now", "recent"), state.allIds)
    }
}

class DailySummaryTest {
    private val zone = ZoneId.of("Asia/Seoul")
    private val date = LocalDate.of(2026, 11, 27) // 금요일
    private val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
    private val hour = 3_600_000L
    private val device = DailySummary.DeviceInfo("samsung", 15, 6, "1.1.0")

    private fun score(h: Int, last: Double, low: Double = last, high: Double = last) =
        ScoreHourEntity(dayStart + h * hour, 6, dayStart + h * hour, dayStart + h * hour + 1, last, last, low, high)

    private fun build(
        scores: List<ScoreHourEntity> = listOf(score(9, 74.0, 70.0, 76.0), score(10, 71.6, 68.2, 74.0), score(22, 80.4, 79.0, 81.0)),
        usage: List<UsageHourEntity> = listOf(
            UsageHourEntity(dayStart + 9 * hour, "", "", usageMillis = 44 * 60_000L, managedMillis = 24 * 60_000L, unlocks = 5),
            UsageHourEntity(dayStart + 10 * hour, "", "", usageMillis = 30 * 60_000L, managedMillis = 0, unlocks = 3),
            // 앱별 행은 요약에 들어가지 않습니다.
            UsageHourEntity(dayStart + 9 * hour, "com.netflix.mediaclient", "Netflix", usageMillis = 999 * 60_000L, managedMillis = 999 * 60_000L),
            // 이 앱 자체 사용은 열기 횟수와 분으로만 들어갑니다.
            UsageHourEntity(dayStart + 9 * hour, "com.digitscore.app", "DigitsCore", usageMillis = 150_000L, opens = 2),
            UsageHourEntity(dayStart + 22 * hour, "com.digitscore.app", "DigitsCore", usageMillis = 60_000L, opens = 1)
        ),
        impacts: List<ScoreImpactHourEntity> = listOf(
            ScoreImpactHourEntity(dayStart + 9 * hour, "", observedMillis = 12 * hour, firstAt = 0, lastAt = 0),
            ScoreImpactHourEntity(dayStart + 9 * hour, StatisticsStore.UNLOCK_IMPACT_KEY, loss = 1.26, recovery = 0.1, firstAt = 0, lastAt = 0)
        ),
        includeAppUse: Boolean = true
    ) = DailySummary.build(
        pid = "pid", date = date, zone = zone, profile = BenchmarkProfile(lifestyle = Lifestyle.WORKER),
        scoreHours = scores, usageHours = usage, impacts = impacts, longestRestMinutes = 124,
        goalSet = true, goalsMet = 2, streak = 9, daysSinceFirstRecord = 40, imported = false, device = device,
        ownPackage = "com.digitscore.app", widgetPlaced = true, widgetTaps = 4, includeAppUse = includeAppUse
    )

    @Test
    fun noScoreRecordMeansNothingToSend() {
        assertNull(build(scores = emptyList()))
    }

    @Test
    fun summarizesDayFromHourlyRows() {
        val s = requireNotNull(build())
        assertEquals(80, s.finalScore)
        assertEquals(75, s.avgScore) // (74 + 71.6 + 80.4) / 3 = 75.3
        assertEquals(68, s.minScore)
        assertEquals(81, s.maxScore)
        assertEquals(74, s.hourly[9])
        assertEquals(72, s.hourly[10])
        assertNull(s.hourly[0])
        assertEquals(24, s.hourly.size)
        // 10분 단위 반올림, 앱별 행(Netflix 999min)은 무시
        assertEquals(20, s.managedMinutes) // 24 → 20
        assertEquals(70, s.screenMinutes) // 74 → 70
        assertEquals(8, s.unlocks)
        // 이 앱: 2+1회, 2.5+1min → 4min(반올림), 위젯은 받은 값 그대로
        assertEquals(DailySummary.AppUse(opens = 3, minutes = 4, widgetPlaced = true, widgetTaps = 4), s.appUse)
        assertEquals(-1.2, s.unlockEffect, 1e-9)
        assertEquals(120, s.longestRestMinutes)
        assertEquals(50, s.coveragePct)
        assertEquals("7-13", s.streakBucket)
        assertEquals("30+", s.usagePeriod)
        assertEquals(DayType.WEEKDAY, s.dayType)
        assertEquals(540, s.tzOffsetMinutes)
    }

    @Test
    fun leavesOutAppUseForThoseWhoJoinedBeforeItWasExplained() {
        val s = requireNotNull(build(includeAppUse = false))
        assertNull(s.appUse)
        assertFalse(s.toJson().has("appUse"))
        assertEquals(80, s.finalScore)
    }

    @Test
    fun ignoresRowsOutsideTheDay() {
        val s = requireNotNull(build(scores = listOf(score(-1, 40.0), score(8, 77.0), score(24, 10.0))))
        assertEquals(77, s.finalScore)
        assertEquals(77, s.minScore)
    }

    @Test
    fun jsonCarriesOnlyDocumentedFields() {
        val json = requireNotNull(build()).toJson()
        assertEquals(
            setOf(
                "schema", "pid", "date", "tzOffsetMin", "dayType", "profile", "score", "managedMin", "screenMin",
                "unlocks", "unlockEffect", "longestRestMin", "goals", "streakBucket", "usagePeriod", "quality", "device",
                "appUse"
            ),
            json.keys().asSequence().toSet()
        )
        assertEquals(setOf("maker", "android", "model", "app"), json.getJSONObject("device").keys().asSequence().toSet())
        assertEquals(setOf("ageBand", "gender", "lifestyle"), json.getJSONObject("profile").keys().asSequence().toSet())
        assertEquals(setOf("opens", "min", "widget", "widgetTaps"), json.getJSONObject("appUse").keys().asSequence().toSet())
        assertEquals("worker", json.getJSONObject("profile").getString("lifestyle"))
        assertEquals("none", json.getJSONObject("profile").getString("ageBand"))
        val hourly = json.getJSONObject("score").getJSONArray("hourly")
        assertEquals(24, hourly.length())
        assertTrue(hourly.isNull(0))
        // 앱 이름·패키지는 어디에도 없습니다.
        assertFalse(json.toString().contains("netflix", ignoreCase = true))
    }

    @Test
    fun bucketsAreCoarse() {
        assertEquals(0, DailySummary.roundTo10(4))
        assertEquals(10, DailySummary.roundTo10(5))
        assertEquals(0, DailySummary.roundTo10(-3))
        assertEquals("0", DailySummary.streakBucket(0))
        assertEquals("1-6", DailySummary.streakBucket(6))
        assertEquals("30+", DailySummary.streakBucket(45))
        assertEquals("<7", DailySummary.usagePeriod(6))
        assertEquals("7-30", DailySummary.usagePeriod(30))
        assertEquals("samsung", DailySummary.makerBucket("SAMSUNG"))
        assertEquals("xiaomi", DailySummary.makerBucket("Redmi"))
        assertEquals("other", DailySummary.makerBucket("OnePlus"))
        assertEquals("other", DailySummary.makerBucket(null))
    }
}

class BenchmarkTableTest {
    private fun stat(mean: Double, sd: Double) = JSONObject().put("mean", mean).put("sd", sd)

    private fun cell(dayType: String, participants: Int, avg: Double, extra: (JSONObject) -> Unit = {}) = JSONObject()
        .put("dayType", dayType)
        .put("participants", participants)
        .put("avg", stat(avg, 8.0))
        .put("final", stat(avg + 1, 9.0))
        .put("managedMin", stat(96.0, 70.0))
        .put("unlocks", stat(71.0, 30.0))
        .put("hourly", JSONArray().apply { repeat(24) { h -> put(if (h == 9) stat(72.0, 6.0) else JSONObject.NULL) } })
        .also(extra)

    private fun table(vararg cells: JSONObject, model: Int = 6) = JSONObject()
        .put("schema", 1).put("generatedAt", "2026-12-07").put("modelVersion", model).put("minParticipants", 5)
        .put("cells", JSONArray(cells.toList())).toString()

    @Test
    fun dropsSmallCellsAndPrefersSameDayType() {
        val t = requireNotNull(BenchmarkTable.parse(table(cell("all", 42, 70.0), cell("weekday", 4, 60.0), cell("weekend", 9, 75.0)), 6))
        assertEquals(2, t.cells.size)
        // 평일 칸은 4명이라 빠졌으므로 전체 칸으로
        assertEquals(70.0, t.cellFor(DayType.WEEKDAY)?.avg?.mean ?: 0.0, 1e-9)
        assertEquals(75.0, t.cellFor(DayType.WEEKEND)?.avg?.mean ?: 0.0, 1e-9)
    }

    @Test
    fun segmentCellsAreNotUsedForTheFreeView() {
        val t = requireNotNull(
            BenchmarkTable.parse(table(cell("all", 42, 70.0), cell("weekday", 12, 50.0) { it.put("lifestyle", "student") }), 6)
        )
        assertEquals(Lifestyle.STUDENT, t.cells[1].lifestyle)
        assertEquals(70.0, t.cellFor(DayType.WEEKDAY)?.avg?.mean ?: 0.0, 1e-9)
    }

    @Test
    fun rejectsOtherModelOrSchemaOrGarbage() {
        assertNull(BenchmarkTable.parse(table(cell("all", 42, 70.0), model = 5), 6))
        assertNull(BenchmarkTable.parse(JSONObject().put("schema", 2).toString(), 6))
        assertNull(BenchmarkTable.parse("not json", 6))
    }

    @Test
    fun noCellMeansNoComparison() {
        val t = requireNotNull(BenchmarkTable.parse(table(cell("weekend", 3, 70.0)), 6))
        assertNull(t.cellFor(DayType.WEEKDAY))
        assertNull(BenchmarkComparison.scoreDifference(t, DayType.WEEKDAY, 9, 80.0))
        assertNull(BenchmarkComparison.scoreDifference(null, DayType.WEEKDAY, 9, 80.0))
    }

    @Test
    fun scoreDifferenceUsesSameHourThenDailyAverage() {
        val t = requireNotNull(BenchmarkTable.parse(table(cell("all", 42, 70.0)), 6))
        assertEquals(5, BenchmarkComparison.scoreDifference(t, DayType.WEEKDAY, 9, 77.4)) // 77.4 − 72
        assertEquals(-3, BenchmarkComparison.scoreDifference(t, DayType.WEEKDAY, 15, 67.0)) // 시간 칸 없음 → 하루 평균 70
    }

    @Test
    fun versusUsesHalfStandardDeviation() {
        val s = BenchmarkTable.Stat(100.0, 40.0)
        assertEquals(Versus.MORE, BenchmarkComparison.versus(121.0, s))
        assertEquals(Versus.SIMILAR, BenchmarkComparison.versus(119.0, s))
        assertEquals(Versus.LESS, BenchmarkComparison.versus(79.0, s))
        assertEquals(Versus.SIMILAR, BenchmarkComparison.versus(100.5, BenchmarkTable.Stat(100.0, 0.0)))
    }
}

class BenchmarkSyncPlanTest {
    private val today = LocalDate.of(2026, 12, 10)
    private val day = 24L * 3_600_000L

    @Test
    fun notParticipatingOnlySendsPendingDeletes() {
        val plan = BenchmarkSyncPlan.plan(false, today, null, null, 0L, 0L, listOf("a", "b"))
        assertTrue(plan.uploadDates.isEmpty())
        assertFalse(plan.fetchTable)
        assertEquals(listOf("a", "b"), plan.deleteIds)
    }

    @Test
    fun sendsYesterdayOnlyOnce() {
        val first = BenchmarkSyncPlan.plan(true, today, today.minusDays(20), today.minusDays(2), 10 * day, 11 * day, emptyList())
        assertEquals(listOf(today.minusDays(1)), first.uploadDates)
        val again = BenchmarkSyncPlan.plan(true, today, today.minusDays(20), today.minusDays(1), 10 * day, 11 * day, emptyList())
        assertTrue(again.uploadDates.isEmpty())
    }

    @Test
    fun sendsRecentDaysRightAfterJoiningAndDropsOldDays() {
        // 오늘 참여: 최근 5일(어제까지)을 바로 보냅니다. 오늘은 보내지 않습니다.
        val joinedToday = BenchmarkSyncPlan.plan(true, today, today, null, 0L, 0L, emptyList())
        assertEquals((5L downTo 1L).map { today.minusDays(it) }, joinedToday.uploadDates)
        // 오래 오프라인이었으면 최근 5일만
        val offline = BenchmarkSyncPlan.plan(true, today, today.minusDays(30), today.minusDays(10), 0L, 0L, emptyList())
        assertEquals((5L downTo 1L).map { today.minusDays(it) }, offline.uploadDates)
    }

    @Test
    fun refreshesTableTwiceADay() {
        val hour = 3_600_000L
        fun fetch(fetchedAt: Long, now: Long) =
            BenchmarkSyncPlan.plan(true, today, today.minusDays(9), today.minusDays(1), fetchedAt, now, emptyList()).fetchTable
        assertTrue(fetch(0L, 5 * day))
        assertFalse(fetch(day, day + 11 * hour))
        assertTrue(fetch(day, day + 12 * hour))
        assertTrue(fetch(9 * day, 8 * day)) // 시계 역행
    }
}

class BenchmarkTransportTest {
    @Test
    fun requiresHttps() {
        val error = runCatching { HttpBenchmarkTransport("http://example.invalid") }.exceptionOrNull()
        assertNotNull(error)
        assertTrue(error is IllegalArgumentException)
    }
}
