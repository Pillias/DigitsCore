package com.digitscore.app.data.benchmark

import com.digitscore.app.engine.ScoreModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BenchmarkEstimateTest {
    /** 앱에 든 추정값이 지금 점수 계산기로 다시 돌린 값과 같은지. 다르면 BenchmarkEstimatePrint로 다시 만듭니다. */
    @Test fun builtInValuesMatchSimulation() {
        assertEquals(ScoreModel.CURRENT_STORED, BenchmarkEstimate.MODEL_VERSION)
        for (type in DayType.entries) {
            val sim = BenchmarkEstimateSimulation.estimate(type)
            val cell = BenchmarkEstimate.cells.getValue(type)
            fun same(name: String, a: BenchmarkTable.Stat?, b: BenchmarkTable.Stat, tolerance: Double) {
                assertNotNull(name, a)
                assertEquals("$type $name mean", b.mean, a!!.mean, tolerance)
                assertEquals("$type $name sd", b.sd, a.sd, 0.06)
            }
            same("final", cell.final, sim.final, 0.06)
            same("avg", cell.avg, sim.avg, 0.06)
            same("managed", cell.managedMinutes, sim.managed, 0.51)
            same("screen", cell.screenMinutes, sim.screen, 0.51)
            same("unlocks", cell.unlocks, sim.unlocks, 0.51)
            same("rest", cell.longestRestMinutes, sim.longestRest, 0.51)
            assertEquals(24, cell.hourly.size)
            cell.hourly.forEachIndexed { h, stat -> same("hourly[$h]", stat, sim.hourly[h], 0.06) }
        }
    }

    @Test fun typicalDayIsNearTheDesignedMiddle() {
        // 보통 사용(1.0배) 평일 하루: 화면 약 4시간, 관리 앱 약 2시간, 잠금 해제 약 60회
        val day = BenchmarkEstimateSimulation.simulate(weekend = false, scale = 1.0)
        assertEquals(240.0, day.screenMinutes, 15.0)
        assertEquals(120.0, day.managedMinutes, 10.0)
        assertEquals(60, day.unlocks)
        // 많이 쓸수록 지수가 낮습니다.
        val light = BenchmarkEstimateSimulation.simulate(false, 0.6)
        val heavy = BenchmarkEstimateSimulation.simulate(false, 1.5)
        assertTrue(light.final > day.final && day.final > heavy.final)
    }

    @Test fun estimateTableIsMarkedAndOnlyForCurrentModel() {
        val table = BenchmarkEstimate.table(BenchmarkEstimate.MODEL_VERSION)!!
        assertTrue(table.isEstimate)
        assertNotNull(table.cellFor(DayType.WEEKDAY))
        assertNotNull(table.cellFor(DayType.WEEKEND))
        assertNull(BenchmarkEstimate.table(BenchmarkEstimate.MODEL_VERSION + 1))
    }

    @Test fun realTableWinsWhenItHasACellOtherwiseEstimate() {
        val estimate = BenchmarkEstimate.table(BenchmarkEstimate.MODEL_VERSION)
        val empty = BenchmarkTable("2026-12-01", BenchmarkEstimate.MODEL_VERSION, emptyList())
        assertTrue(BenchmarkTables.choose(empty, estimate, DayType.WEEKDAY)!!.isEstimate)
        assertTrue(BenchmarkTables.choose(null, estimate, DayType.WEEKDAY)!!.isEstimate)
        val real = BenchmarkTable("2026-12-01", BenchmarkEstimate.MODEL_VERSION, listOf(BenchmarkEstimate.cells.getValue(DayType.ALL).copy(participants = 5)))
        assertEquals(real, BenchmarkTables.choose(real, estimate, DayType.WEEKEND))
    }
}
