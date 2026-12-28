package com.digitscore.app.ui.dashboard

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoreFeedbackPlanTest {
    private val zone = ZoneId.of("Asia/Seoul")
    private fun at(day: Int, hour: Int, minute: Int = 0) =
        LocalDateTime.of(2026, 12, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private val started = at(day = 1, hour = 9)
    private fun show(now: Long, startedAt: Long = started, handled: Boolean = false) =
        ScoreFeedbackPlan.shouldShow(startedAt, now, zone, handled)

    @Test fun `첫날에는 묻지 않는다`() {
        assertFalse(show(at(1, 10)))
        assertFalse(show(at(1, 23, 59)))
    }

    @Test fun `2일째와 3일째에 묻는다`() {
        assertTrue(show(at(2, 0)))
        assertTrue(show(at(2, 9)))
        assertTrue(show(at(3, 23, 59)))
    }

    @Test fun `4일째부터는 묻지 않는다`() {
        assertFalse(show(at(4, 0)))
        assertFalse(show(at(20, 9)))
    }

    @Test fun `늦은 밤에 시작했으면 날짜가 바뀌어도 12시간 기록이 쌓인 뒤에 묻는다`() {
        val lateNight = at(1, 23, 30)
        assertFalse(show(at(2, 0, 10), startedAt = lateNight))
        assertFalse(show(at(2, 11, 29), startedAt = lateNight))
        assertTrue(show(at(2, 11, 30), startedAt = lateNight))
    }

    @Test fun `닫거나 답했으면 다시 묻지 않는다`() {
        assertFalse(show(at(2, 9), handled = true))
        assertFalse(show(at(3, 9), handled = true))
    }

    @Test fun `시작 시각을 모르는 기존 사용자와 시계가 뒤로 간 경우에는 묻지 않는다`() {
        assertFalse(show(at(2, 9), startedAt = 0L))
        assertFalse(show(at(1, 8)))
    }
}
