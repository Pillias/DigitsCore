package com.digitscore.app.data.benchmark

import org.junit.Test

/** `BenchmarkEstimate`의 값을 다시 만들 때 출력을 붙여 넣습니다(-i로 실행). */
class BenchmarkEstimatePrint {
    @Test fun print() {
        fun r1(v: Double) = "%.1f".format(java.util.Locale.ROOT, v)
        fun st(s: BenchmarkTable.Stat, whole: Boolean = false) =
            if (whole) "s(${r1(Math.round(s.mean).toDouble())}, ${r1(s.sd)})" else "s(${r1(s.mean)}, ${r1(s.sd)})"
        for (type in DayType.entries) {
            val e = BenchmarkEstimateSimulation.estimate(type)
            println("GEN DayType.${type.name} to cell(DayType.${type.name}, final = ${st(e.final)}, avg = ${st(e.avg)}, " +
                "managed = ${st(e.managed, true)}, screen = ${st(e.screen, true)}, unlocks = ${st(e.unlocks, true)}, " +
                "rest = ${st(e.longestRest, true)}, hourly = listOf(${e.hourly.joinToString(", ") { st(it) }})),")
        }
    }
}
