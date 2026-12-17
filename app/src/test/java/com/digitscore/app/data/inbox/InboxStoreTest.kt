package com.digitscore.app.data.inbox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class InboxStoreTest {
    private val day = LocalDate.of(2026, 12, 3)

    @Test
    fun frequentKindsGroupByDay() {
        assertEquals("SIGNAL:2026-12-03", InboxStore.groupKey(InboxKind.SIGNAL, day, "ignored"))
        assertEquals("GUIDANCE:2026-12-03", InboxStore.groupKey(InboxKind.GUIDANCE, day, null))
        assertNotEquals(
            InboxStore.groupKey(InboxKind.SIGNAL, day, null),
            InboxStore.groupKey(InboxKind.SIGNAL, day.plusDays(1), null)
        )
    }

    @Test
    fun otherKindsUseCallerKey() {
        assertEquals("UPDATE:1.2.0", InboxStore.groupKey(InboxKind.UPDATE, day, "1.2.0"))
        assertEquals("GOAL:limit:2026-12-03:pkg", InboxStore.groupKey(InboxKind.GOAL, day, "limit:2026-12-03:pkg"))
        assertTrue(InboxStore.groupKey(InboxKind.WEEKLY, day, null).startsWith("WEEKLY:2026-12-03:"))
    }

    @Test
    fun newsDotOnlyForItemsAfterLastOpenOrOpenIssues() {
        assertFalse(InboxStore.hasNews(latestAt = null, openedAt = 0L, hasIssues = false))
        assertTrue(InboxStore.hasNews(latestAt = 200L, openedAt = 100L, hasIssues = false))
        assertFalse(InboxStore.hasNews(latestAt = 100L, openedAt = 200L, hasIssues = false))
        assertTrue(InboxStore.hasNews(latestAt = 100L, openedAt = 200L, hasIssues = true))
        assertTrue(InboxStore.hasNews(latestAt = 100L, openedAt = 200L, hasIssues = false, hasUnseenSuggestion = true))
    }

    @Test
    fun issuesIgnoreFeaturesTheUserTurnedOff() {
        assertEquals(
            emptyList<InboxIssue>(),
            InboxIssue.resolve(trackingEnabled = false, hasUsageAccess = false, notificationsEnabled = true, signalEnabled = false, canDrawOverlays = false)
        )
        assertEquals(
            listOf(InboxIssue.USAGE_ACCESS, InboxIssue.NOTIFICATIONS, InboxIssue.OVERLAY),
            InboxIssue.resolve(trackingEnabled = true, hasUsageAccess = false, notificationsEnabled = false, signalEnabled = true, canDrawOverlays = false)
        )
    }

    @Test
    fun notificationTipWeekKeyFollowsIsoWeeks() {
        assertEquals("2026-W51", InboxStore.weekKey(LocalDate.of(2026, 12, 17)))
        assertEquals(InboxStore.weekKey(LocalDate.of(2026, 12, 14)), InboxStore.weekKey(LocalDate.of(2026, 12, 20)))
        assertNotEquals(InboxStore.weekKey(LocalDate.of(2026, 12, 20)), InboxStore.weekKey(LocalDate.of(2026, 12, 21)))
        assertEquals("2026-W53", InboxStore.weekKey(LocalDate.of(2027, 1, 1)))
    }
}
