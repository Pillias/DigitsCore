package com.digitscore.app.data.inbox

import org.junit.Assert.assertEquals
import org.junit.Test

class InboxSuggestionTest {
    @Test
    fun benchmarkOnlyWhenAvailableAndNotJoined() {
        assertEquals(listOf(InboxSuggestion.BENCHMARK), InboxSuggestion.resolve(benchmarkAvailable = true, benchmarkJoined = false))
        assertEquals(emptyList<InboxSuggestion>(), InboxSuggestion.resolve(benchmarkAvailable = true, benchmarkJoined = true))
        assertEquals(emptyList<InboxSuggestion>(), InboxSuggestion.resolve(benchmarkAvailable = false, benchmarkJoined = false))
    }
}
