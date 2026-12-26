package com.digitscore.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GaugeShineTest {
    @Test
    fun lightStartsAndEndsInvisible() {
        assertEquals(0f, GaugeShine.strength(0f), 0.001f)
        assertEquals(1f, GaugeShine.strength(0.5f), 0.001f)
        assertEquals(0f, GaugeShine.strength(1f), 0.001f)
        assertEquals(0f, GaugeShine.segment(200f, 0f).second, 0.001f)
        assertEquals(0f, GaugeShine.segment(200f, 1f).second, 0.001f)
    }

    @Test
    fun lightNeverLeavesTheFilledPart() {
        for (fill in listOf(0f, 20f, 237f, 300f)) for (i in 0..20) {
            val (from, length) = GaugeShine.segment(fill, i / 20f)
            assertTrue("fill=$fill i=$i", from >= 0f && length >= 0f && from + length <= fill + 0.001f)
        }
    }
}
