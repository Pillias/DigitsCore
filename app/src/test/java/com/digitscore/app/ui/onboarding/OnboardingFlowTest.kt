package com.digitscore.app.ui.onboarding

import com.digitscore.app.ui.onboarding.OnboardingFlow.Step
import org.junit.Assert.assertEquals
import org.junit.Test

class OnboardingFlowTest {
    private fun next(usage: Boolean, needsNotification: Boolean, asked: Boolean = false) =
        OnboardingFlow.next(hasUsageAccess = usage, needsNotification = needsNotification, notificationAsked = asked)

    @Test
    fun usageAccessComesFirst() {
        assertEquals(Step.USAGE_ACCESS, next(usage = false, needsNotification = true))
        assertEquals(Step.USAGE_ACCESS, next(usage = false, needsNotification = false))
    }

    @Test
    fun notificationIsAskedOnlyOnceAndNeverBlocks() {
        assertEquals(Step.NOTIFICATION, next(usage = true, needsNotification = true))
        assertEquals(Step.DONE, next(usage = true, needsNotification = true, asked = true))
    }

    @Test
    fun nothingLeftToAskGoesStraightHome() {
        assertEquals(Step.DONE, next(usage = true, needsNotification = false))
    }
}
