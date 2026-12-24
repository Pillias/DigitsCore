package com.digitscore.app.notification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeLightLevelTest {
    private val minute = 60_000L

    @Test
    fun growsWithinOneStretchAndStopsAtThree() {
        val start = 0L
        assertEquals(1, EdgeLightLevel.next(previousLevel = 0, previousAt = 0L, stretchStartedAt = start + 1))
        assertEquals(2, EdgeLightLevel.next(previousLevel = 1, previousAt = 30 * minute, stretchStartedAt = start))
        assertEquals(3, EdgeLightLevel.next(previousLevel = 2, previousAt = 45 * minute, stretchStartedAt = start))
        assertEquals(3, EdgeLightLevel.next(previousLevel = 3, previousAt = 60 * minute, stretchStartedAt = start))
    }

    @Test
    fun startsOverAfterARest() {
        assertEquals(1, EdgeLightLevel.next(previousLevel = 3, previousAt = 60 * minute, stretchStartedAt = 65 * minute))
    }

    @Test
    fun eachLevelIsWiderWithOneMoreBreath() {
        val specs = (1..3).map(EdgeLightLevel::spec)
        assertEquals(listOf(2, 3, 4), specs.map { it.breaths })
        assertTrue(specs.zipWithNext().all { (a, b) -> a.depthDp < b.depthDp && a.rimDp < b.rimDp })
        assertEquals(specs.last(), EdgeLightLevel.spec(9))
        assertEquals(specs.first(), EdgeLightLevel.spec(0))
    }

    /** 1초에 3번 넘게 번쩍이지 않습니다(WCAG 2.3.1). 여유를 크게 둬 한 번에 1초를 넘깁니다. */
    @Test
    fun breathesSlowly() {
        assertTrue((1..3).all { EdgeLightLevel.spec(it).breathMillis >= 1_500L })
    }

    @Test
    fun thinnerWhenLandscape() {
        val spec = EdgeLightLevel.spec(3)
        assertEquals(spec.depthDp * 0.6f, spec.depthFor(landscape = true), 0.001f)
        assertEquals(spec.depthDp, spec.depthFor(landscape = false), 0.001f)
    }
}
