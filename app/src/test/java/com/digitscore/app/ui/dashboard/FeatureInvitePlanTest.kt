package com.digitscore.app.ui.dashboard

import com.digitscore.app.ui.dashboard.FeatureInvitePlan.Invite
import com.digitscore.app.ui.dashboard.FeatureInvitePlan.State
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class FeatureInvitePlanTest {
    private val install = LocalDate.of(2026, 12, 1)

    private fun next(day: Long, state: State = State(), signal: Boolean = true, bench: Boolean = true) =
        FeatureInvitePlan.next(install.plusDays(day), install, state, signal, bench)

    @Test
    fun nothingOnInstallDay() {
        assertNull(next(0))
    }

    @Test
    fun signalFromNextDayBenchmarkFromDaySeven() {
        assertEquals(Invite.SIGNAL_LIGHT, next(1))
        assertNull(next(1, signal = false))
        assertNull(next(6, signal = false))
        assertEquals(Invite.BENCHMARK, next(7, signal = false))
    }

    @Test
    fun benchmarkPopupOnlyOnce() {
        val state = FeatureInvitePlan.afterShown(State(), Invite.BENCHMARK, install.plusDays(7), accepted = false)
        assertNull(next(30, state, signal = false))
    }

    @Test
    fun atMostOnePerDay() {
        val today = install.plusDays(3)
        val after = FeatureInvitePlan.afterShown(State(), Invite.SIGNAL_LIGHT, today, accepted = true)
        assertNull(FeatureInvitePlan.next(today, install, after, true, true))
        assertNull(FeatureInvitePlan.next(today.plusDays(1), install, after, true, true))
        assertEquals(Invite.BENCHMARK, FeatureInvitePlan.next(install.plusDays(7), install, after, true, true))
    }

    @Test
    fun laterSnoozesThenStopsAfterTwoShows() {
        var state = FeatureInvitePlan.afterShown(State(), Invite.SIGNAL_LIGHT, install.plusDays(1), accepted = false)
        assertNull(next(2, state, bench = false))
        assertNull(next(3, state, bench = false))
        assertEquals(Invite.SIGNAL_LIGHT, next(4, state, bench = false))
        state = FeatureInvitePlan.afterShown(state, Invite.SIGNAL_LIGHT, install.plusDays(4), accepted = false)
        assertNull(next(30, state, bench = false))
    }

    @Test
    fun acceptedIsNeverAskedAgain() {
        val state = FeatureInvitePlan.afterShown(State(), Invite.BENCHMARK, install.plusDays(7), accepted = true)
        assertNull(next(20, state, signal = false))
    }

    @Test
    fun notNeededMeansNoInvite() {
        assertNull(next(10, signal = false, bench = false))
    }
}
