package com.digitscore.app.data.notifications

import com.digitscore.app.data.entity.AppDailyInteractionEntity
import com.digitscore.app.data.entity.NotificationEventEntity
import com.digitscore.app.data.entity.NotificationEventEntity.Companion.SOURCE_LISTENER
import com.digitscore.app.data.entity.NotificationEventEntity.Companion.SOURCE_USAGE_EVENTS
import com.digitscore.app.model.AppGrade
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class NotificationInsightsTest {
    private val zone = ZoneId.of("Asia/Seoul")
    private val hour = 3_600_000L
    private val day = 24 * hour
    private val now = ZonedDateTime.of(2026, 12, 18, 21, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val weekStart = now - 7 * day

    private fun usage(pkg: String, at: Long) = NotificationEventEntity(packageName = pkg, postedAt = at, source = SOURCE_USAGE_EVENTS)
    private fun listener(pkg: String, at: Long, removedAt: Long? = null, channel: String? = null, key: String = "$pkg$at") =
        NotificationEventEntity(packageName = pkg, postedAt = at, source = SOURCE_LISTENER, keyHash = key, channelId = channel, removedAt = removedAt)

    /** 기록이 10일 전부터 있도록 다른 앱 알림 하나를 깔아 둡니다 */
    private val seed = usage("seed.app", now - 10 * day)

    private fun build(
        events: List<NotificationEventEntity>,
        starts: Map<String, List<Long>> = emptyMap(),
        interactions: List<AppDailyInteractionEntity> = emptyList(),
        start: Long = weekStart,
        excluded: Set<String> = emptySet(),
        preferred: Set<String> = emptySet(),
        listenerConnected: Boolean = false,
        settingsOpenedAt: Map<String, Long> = emptyMap()
    ) = NotificationInsights.build(events + seed, starts, interactions, start, now, zone, excluded, preferred, listenerConnected, settingsOpenedAt)

    @Test
    fun mergeDropsUsageEventsThatListenerAlsoSaw() {
        val merged = NotificationInsights.merge(
            listOf(
                usage("a", 1_000_000L),
                listener("a", 1_001_500L),
                usage("a", 2_000_000L),
                usage("b", 1_001_000L)
            )
        )
        assertEquals(3, merged.size)
        assertEquals(1, merged.count { it.source == SOURCE_LISTENER })
    }

    @Test
    fun openedCountsOnlyWithinThirtyMinutes() {
        val starts = listOf(1_000L + 10 * 60_000L, 5_000_000L)
        assertTrue(NotificationInsights.openedAfter(starts, 1_000L))
        assertFalse(NotificationInsights.openedAfter(starts, 1_000L + 40 * 60_000L))
        assertFalse(NotificationInsights.openedAfter(listOf(500L), 1_000L))
    }

    @Test
    fun manyWhenTwentyPerDay() {
        val events = (0 until 7 * 21).map { usage("shop", weekStart + it * (7 * day / (7 * 21))) }
        val report = build(events, starts = mapOf("shop" to events.map { it.postedAt + 60_000L }))
        val shop = report.apps.first { it.packageName == "shop" }
        assertTrue(NotificationCandidate.MANY in shop.candidates)
        assertFalse(NotificationCandidate.IGNORED in shop.candidates)
    }

    @Test
    fun ignoredWhenRarelyOpened() {
        val events = (0 until 12).map { usage("news", weekStart + it * 12 * hour) }
        val starts = mapOf("news" to listOf(events[0].postedAt + 60_000L))
        val report = build(events, starts)
        val news = report.apps.first { it.packageName == "news" }
        assertEquals(1, news.opened)
        assertTrue(NotificationCandidate.IGNORED in news.candidates)
    }

    @Test
    fun piledWhenNotificationsKeepComingButAppNotOpened() {
        val events = (1..4).map { usage("mail", now - it * day + hour) }
        val report = build(events, starts = mapOf("mail" to listOf(now - 8 * day)))
        assertTrue(NotificationCandidate.PILED in report.apps.first { it.packageName == "mail" }.candidates)

        val opened = build(events, starts = mapOf("mail" to listOf(now - 2 * day)))
        assertFalse(NotificationCandidate.PILED in opened.apps.first { it.packageName == "mail" }.candidates)
    }

    @Test
    fun piledWithAccessUsesNotificationsStillInShade() {
        val events = listOf(
            listener("chat", now - 30 * hour),
            listener("chat", now - 20 * hour),
            listener("chat", now - 2 * hour)
        )
        val report = build(events, starts = mapOf("chat" to listOf(now - hour)), listenerConnected = true)
        val chat = report.apps.first { it.packageName == "chat" }
        assertEquals(3, chat.activeNow)
        assertTrue(NotificationCandidate.PILED in chat.candidates)
    }

    @Test
    fun pulledWhenQuickNotificationUnlocksRepeat() {
        val today = NotificationInsights.logicalDate(now, zone).toString()
        val rows = listOf(
            AppDailyInteractionEntity(today, "sns", notificationUnlockCount = 4, notificationUnlockQuickCount = 3)
        )
        val report = build(listOf(usage("sns", now - hour)), starts = mapOf("sns" to listOf(now - hour + 1_000L)), interactions = rows)
        val sns = report.apps.first { it.packageName == "sns" }
        assertTrue(NotificationCandidate.PULLED in sns.candidates)
        assertEquals(4, sns.notificationUnlocks)
    }

    @Test
    fun essentialAppsAreNotSuggestedAndManagedComeFirst() {
        val many = (0 until 7 * 25).map { usage("phone.msg", weekStart + it * hour) }
        val fewer = (0 until 7 * 21).map { usage("game", weekStart + it * hour) }
        val report = build(many + fewer, excluded = setOf("phone.msg"), preferred = setOf("game"))
        assertEquals(listOf("game"), report.suggestions.map { it.packageName })
        assertTrue(report.apps.any { it.packageName == "phone.msg" })
    }

    @Test
    fun noCandidatesInFirstDays() {
        val events = (0 until 50).map { usage("shop", now - day + it * 60_000L) }
        val report = NotificationInsights.build(events, emptyMap(), emptyList(), weekStart, now, zone)
        assertTrue(report.suggestions.isEmpty())
        assertNull(report.previousTotal)
    }

    @Test
    fun comparisonUsesSoundNotificationsUntilAccessCoversBothWeeks() {
        val prevWeek = (0 until 10).map { usage("shop", weekStart - 3 * day + it * hour) }
        val thisWeek = (0 until 4).map { usage("shop", now - 2 * day + it * hour) } +
            (0 until 6).map { listener("shop", now - day + it * hour) }
        // 이전 주 전체가 기록돼 있어야 비교합니다
        val report = build(prevWeek + thisWeek + usage("old", now - 15 * day))
        assertEquals(11, report.previousTotal) // 이전 주 10개 + 깔아 둔 알림 1개
        assertEquals(4, report.comparableTotal)
        assertEquals(10, report.total)
        assertTrue(report.days.any { it.allNotifications })
        assertFalse(report.days.first().allNotifications)
    }

    @Test
    fun channelsAreCountedWhenAccessIsOn() {
        val events = listOf(
            listener("shop", now - hour, channel = "promo"),
            listener("shop", now - 2 * hour, channel = "promo"),
            listener("shop", now - 3 * hour, channel = "delivery")
        )
        val shop = build(events, listenerConnected = true).apps.first { it.packageName == "shop" }
        assertEquals(listOf("promo" to 2, "delivery" to 1), shop.channels)
    }

    @Test
    fun appsWithoutNotificationRecordsAreNotListed() {
        val today = NotificationInsights.logicalDate(now, zone).toString()
        val rows = listOf(AppDailyInteractionEntity(today, "old.app", notificationUnlockCount = 5))
        val report = build(listOf(usage("shop", now - hour)), interactions = rows)
        assertFalse(report.apps.any { it.packageName == "old.app" })
        assertEquals(report.days.size, report.recordedDays)
    }

    @Test
    fun essentialCoversToolGradeAndMessengers() {
        assertTrue(NotificationInsights.isEssential("com.kakaobank.channel", AppGrade.TOOL))
        assertTrue(NotificationInsights.isEssential("com.kakao.talk", AppGrade.DAILY))
        assertTrue(NotificationInsights.isEssential("com.samsung.android.messaging", AppGrade.DAILY))
        assertFalse(NotificationInsights.isEssential("com.coupang.mobile", AppGrade.LIMIT))
        assertFalse(NotificationInsights.isEssential("some.news", AppGrade.DAILY))
    }

    @Test
    fun repostAfterRemovalCountsEvenWhenAlertingOnlyOnce() {
        val t = 1_000_000L
        assertTrue(NotificationInsights.countsAsNew(null, true, true, t))
        assertTrue(NotificationInsights.countsAsNew(t, false, true, t + hour))
        assertFalse(NotificationInsights.countsAsNew(t, true, true, t + hour))
        assertTrue(NotificationInsights.countsAsNew(t, true, false, t + hour))
        assertFalse(NotificationInsights.countsAsNew(t, false, false, t + 5_000L))
    }

    @Test
    fun fourWeeksCompareLastTwoWeeksWithTheTwoBefore() {
        val today = NotificationInsights.logicalDate(now, zone)
        val start = NotificationInsights.logicalDayStart(today.minusDays(27), zone)
        val before = (0 until 9).map { usage("shop", now - 20 * day + it * hour) }
        val recent = (0 until 3).map { usage("shop", now - 5 * day + it * hour) }
        val report = build(before + recent + usage("old", now - 29 * day), start = start)
        assertTrue(report.comparesHalves)
        assertEquals(9, report.previousTotal)
        assertEquals(4, report.comparableTotal) // 최근 3개 + 깔아 둔 알림 1개
        assertFalse(report.comparesSoundOnly)
        assertFalse(build(before + recent + usage("old", now - 29 * day)).comparesHalves)
        assertNull(build(recent, start = start).previousTotal)
    }

    private fun ignoredShop() = (0 until 12).map { usage("shop", weekStart + it * 12 * hour) }

    @Test
    fun suggestionRestsForSevenDaysAfterOpeningSettings() {
        val report = build(ignoredShop(), settingsOpenedAt = mapOf("shop" to now - 6 * day))
        assertTrue(report.suggestions.none { it.packageName == "shop" })
        assertTrue(report.apps.any { it.packageName == "shop" })
        assertEquals(1, report.pausedCount)
    }

    @Test
    fun suggestionReturnsAfterTheRest() {
        val report = build(ignoredShop(), settingsOpenedAt = mapOf("shop" to now - 7 * day))
        assertTrue(report.suggestions.any { it.packageName == "shop" })
        assertEquals(0, report.pausedCount)
    }

    private fun every(pkg: String, from: Long, count: Int, step: Long) = (0 until count).map { usage(pkg, from + it * step) }

    @Test
    fun effectComparesTheSameNumberOfDays() {
        val opened = now - 4 * day
        val events = listOf(usage("seed", now - 20 * day)) +
            every("shop", opened - 4 * day, 40, 2 * hour) + usage("shop", opened - 6 * day) + usage("shop", now - hour)
        assertEquals(
            listOf(NotificationEffect("shop", 4, 40, 1, false)),
            NotificationInsights.effects(events, mapOf("shop" to opened), now)
        )
    }

    @Test
    fun effectUsesTheLatestWeekOnceSevenDaysPassed() {
        val opened = now - 10 * day
        val events = listOf(usage("seed", now - 20 * day)) +
            every("shop", opened - 7 * day, 84, 2 * hour) + usage("shop", opened + hour) + every("shop", now - 3 * day, 3, hour)
        assertEquals(
            listOf(NotificationEffect("shop", 7, 84, 3, false)),
            NotificationInsights.effects(events, mapOf("shop" to opened), now)
        )
    }

    @Test
    fun effectWaitsThreeDaysAndNeedsRecordsBefore() {
        val before = listOf(usage("seed", now - 20 * day)) + every("shop", now - 8 * day, 40, 2 * hour)
        assertTrue(NotificationInsights.effects(before, mapOf("shop" to now - 2 * day), now).isEmpty())
        // 설정을 열기 이틀 전부터만 기록이 있음
        val short = every("shop", now - 6 * day, 20, 2 * hour)
        assertTrue(NotificationInsights.effects(short, mapOf("shop" to now - 4 * day), now).isEmpty())
    }

    @Test
    fun effectIsHiddenWhenBarelyReducedOrTooOld() {
        val opened = now - 7 * day
        val same = listOf(usage("seed", now - 20 * day)) + every("shop", opened - 5 * day, 10, hour) + every("shop", opened + day, 9, hour)
        assertTrue(NotificationInsights.effects(same, mapOf("shop" to opened), now).isEmpty())
        val old = now - 22 * day
        val gone = listOf(usage("seed", now - 29 * day - 12 * hour)) + every("shop", old - 5 * day, 40, hour)
        assertTrue(NotificationInsights.effects(gone, mapOf("shop" to old), now).isEmpty())
    }

    @Test
    fun effectComparesSoundNotificationsWhenAccessWasTurnedOnLater() {
        val opened = now - 7 * day
        val events = listOf(usage("seed", now - 20 * day)) + every("shop", opened - 5 * day, 20, hour) +
            usage("shop", now - 2 * day) + (0 until 15).map { listener("shop", now - day + it * hour) }
        assertEquals(
            listOf(NotificationEffect("shop", 7, 20, 1, true)),
            NotificationInsights.effects(events, mapOf("shop" to opened), now)
        )
    }

    private val monday = java.time.LocalDate.of(2026, 12, 7)
    private val mondayStart get() = NotificationInsights.logicalDayStart(monday, zone)

    @Test
    fun weekAveragesPerDayAndComparesWithTheWeekBefore() {
        val events = every("a", mondayStart - 7 * day, 140, hour) + every("a", mondayStart, 70, 2 * hour)
        assertEquals(NotificationWeek(10, -10, false), NotificationInsights.week(events, monday, zone))
    }

    @Test
    fun weekHasNoComparisonWithoutEnoughRecords() {
        // 화요일 낮부터 기록: 수~일 5일만 온전한 날
        val events = every("a", mondayStart + day + 6 * hour, 6, hour) + every("a", mondayStart + 2 * day, 50, 2 * hour)
        assertEquals(NotificationWeek(10, null, false), NotificationInsights.week(events, monday, zone))
        assertNull(NotificationInsights.week(listOf(usage("a", mondayStart + 5 * day)), monday, zone))
        assertNull(NotificationInsights.week(emptyList(), monday, zone))
    }

    @Test
    fun weekComparesSoundNotificationsWhenAccessWasTurnedOnDuringIt() {
        val events = every("a", mondayStart - 7 * day, 70, 2 * hour) + every("a", mondayStart, 35, 4 * hour) +
            (0 until 100).map { listener("b", mondayStart + 3 * day + it * 60_000L) }
        assertEquals(NotificationWeek(5, -5, true), NotificationInsights.week(events, monday, zone))
    }
}
