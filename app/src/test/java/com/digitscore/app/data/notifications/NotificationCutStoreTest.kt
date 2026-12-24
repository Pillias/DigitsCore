package com.digitscore.app.data.notifications

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationCutStoreTest {
    private val day = 24 * 3_600_000L
    private val now = 100 * day

    @Test
    fun reopeningDuringTheRestKeepsTheFirstTime() {
        assertEquals(now, NotificationCutStore.timeToKeep(null, now))
        assertEquals(now - 2 * day, NotificationCutStore.timeToKeep(now - 2 * day, now))
        assertEquals(now, NotificationCutStore.timeToKeep(now - 7 * day, now))
        assertEquals(now, NotificationCutStore.timeToKeep(now + day, now)) // 시계를 뒤로 돌린 경우
    }
}
