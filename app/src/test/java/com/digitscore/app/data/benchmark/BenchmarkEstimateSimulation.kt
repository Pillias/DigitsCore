package com.digitscore.app.data.benchmark

import com.digitscore.app.engine.CumulativeCheckpoint
import com.digitscore.app.engine.CumulativeScoreConfig
import com.digitscore.app.engine.CumulativeScoreState
import com.digitscore.app.engine.CumulativeTimeline
import com.digitscore.app.engine.CumulativeUse
import com.digitscore.app.engine.RestPhasePolicy
import com.digitscore.app.engine.RestWindow
import com.digitscore.app.engine.UnlockPacingLedger
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * [BenchmarkEstimate]의 값을 만드는 모의 실험. 앱의 실제 코어 지수 계산기(CumulativeTimeline)에
 * '전형적인 하루' 사용 패턴을 넣어 돌립니다.
 *
 * 기준(보통) 사용량: 평일 화면 약 4시간, 관리 앱 약 2시간, 잠금 해제 약 60회. 주말은 관리 앱이 더 많고 늦게 일어납니다.
 * 사용량 수준 0.6·0.8·1.0·1.25·1.5배(가벼움~많음)를 같은 비중으로 두고 평균과 표본 표준편차를 냅니다.
 * 근거는 docs/BENCHMARK.md '참여자가 적을 때: 추정 평균'.
 */
object BenchmarkEstimateSimulation {
    val SCALES = listOf(0.6, 0.8, 1.0, 1.25, 1.5)
    private const val MINUTE = 60_000L
    private val zone: ZoneId = ZoneId.of("Asia/Seoul")

    data class Session(val startMinute: Int, val minutes: Double, val managed: Boolean)

    data class DayResult(
        val hourly: List<Double>,
        val managedMinutes: Double,
        val screenMinutes: Double,
        val unlocks: Int,
        val longestRestMinutes: Int
    ) {
        val final: Double get() = hourly.last()
        val avg: Double get() = hourly.average()
    }

    /** 하루 사용 패턴. 긴 사용은 시간을 [scale]배, 짧은 확인(1.5분)은 횟수를 [scale]배로 늘립니다. */
    fun sessions(weekend: Boolean, scale: Double): List<Session> {
        fun at(h: Int, m: Int) = h * 60 + m
        val long = if (!weekend) listOf(
            Session(at(7, 10), 5.0, false), Session(at(7, 30), 8.0, true), Session(at(8, 5), 20.0, true),
            Session(at(12, 15), 25.0, true), Session(at(13, 0), 10.0, false), Session(at(18, 35), 20.0, true),
            Session(at(19, 30), 10.0, false), Session(at(20, 10), 30.0, true), Session(at(21, 30), 15.0, false),
            Session(at(22, 45), 20.0, true)
        ) else listOf(
            Session(at(8, 40), 10.0, false), Session(at(9, 0), 15.0, true), Session(at(11, 0), 25.0, true),
            Session(at(13, 0), 10.0, false), Session(at(14, 0), 35.0, true), Session(at(17, 0), 15.0, true),
            Session(at(19, 0), 10.0, false), Session(at(20, 0), 40.0, true), Session(at(21, 30), 10.0, false),
            Session(at(23, 0), 20.0, true)
        )
        val scaledLong = long.map { it.copy(minutes = it.minutes * scale) }
        val checks = ((if (weekend) 40 else 50) * scale).roundToInt()
        val dayStart = if (weekend) at(8, 40) else at(7, 0)
        val dayEnd = at(23, 30)
        val placed = scaledLong.toMutableList()
        val step = (dayEnd - dayStart).toDouble() / checks
        repeat(checks) { i ->
            var start = (dayStart + i * step).roundToInt()
            // 긴 사용과 겹치면 그 뒤 3분으로 옮깁니다.
            while (true) {
                val clash = placed.firstOrNull { start < it.startMinute + it.minutes + 3 && start + 1.5 + 3 > it.startMinute }
                    ?: break
                start = kotlin.math.ceil(clash.startMinute + clash.minutes + 3).toInt()
            }
            if (start < at(23, 55)) placed.add(Session(start, 1.5, false))
        }
        return placed.sortedBy { it.startMinute }
    }

    fun simulate(weekend: Boolean, scale: Double, warmupDays: Int = 3): DayResult {
        val config = CumulativeScoreConfig.CURRENT
        val firstDay = LocalDate.of(2026, 11, 2)
        val window = RestWindow()
        var checkpoint = CumulativeCheckpoint(firstDay.atStartOfDay(zone).toInstant().toEpochMilli(), CumulativeScoreState())
        var ledger: UnlockPacingLedger? = UnlockPacingLedger()
        val daySessions = sessions(weekend, scale)
        var result: DayResult? = null
        for (d in 0..warmupDays) {
            val date = firstDay.plusDays(d.toLong())
            val dayStartMs = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val uses = daySessions.mapIndexed { i, s ->
                val start = dayStartMs + s.startMinute * MINUTE
                CumulativeUse(start, start + (s.minutes * MINUTE).toLong(), s.managed, "d$d-$i")
            }
            val unlocks = uses.map { it.start }
            val hourly = mutableListOf<Double>()
            for (h in 1..24) {
                val until = dayStartMs + h * 60 * MINUTE
                checkpoint = CumulativeTimeline.advance(
                    checkpoint, until, uses + listOf(),
                    { ts -> RestPhasePolicy.activityAt(ts, window, zone) },
                    config,
                    unlocks = unlocks,
                    unlockLedger = ledger,
                    onUnlockLedger = { ledger = it },
                    dayKeyOf = { ts -> java.time.Instant.ofEpochMilli(ts).atZone(zone).minusHours(5).toLocalDate().toString() }
                )
                hourly.add(config.displayed(checkpoint.state.signal))
            }
            if (d == warmupDays) {
                val gaps = daySessions.zipWithNext { a, b -> b.startMinute - (a.startMinute + a.minutes) }
                result = DayResult(
                    hourly = hourly,
                    managedMinutes = daySessions.filter { it.managed }.sumOf { it.minutes },
                    screenMinutes = daySessions.sumOf { it.minutes },
                    unlocks = daySessions.size,
                    longestRestMinutes = gaps.maxOrNull()?.toInt() ?: 0
                )
            }
        }
        return result!!
    }

    data class Estimate(
        val final: BenchmarkTable.Stat,
        val avg: BenchmarkTable.Stat,
        val managed: BenchmarkTable.Stat,
        val screen: BenchmarkTable.Stat,
        val unlocks: BenchmarkTable.Stat,
        val longestRest: BenchmarkTable.Stat,
        val hourly: List<BenchmarkTable.Stat>
    )

    fun stat(values: List<Double>): BenchmarkTable.Stat {
        val mean = values.average()
        val sd = sqrt(values.sumOf { (it - mean) * (it - mean) } / (values.size - 1))
        return BenchmarkTable.Stat(mean, sd)
    }

    /** 요일 유형별 추정. ALL은 평일 5일·주말 2일 비중으로 합칩니다. */
    fun estimate(dayType: DayType): Estimate {
        val days = SCALES.flatMap { scale ->
            when (dayType) {
                DayType.WEEKDAY -> listOf(simulate(false, scale))
                DayType.WEEKEND -> listOf(simulate(true, scale))
                DayType.ALL -> List(5) { simulate(false, scale) } + List(2) { simulate(true, scale) }
            }
        }
        return Estimate(
            final = stat(days.map { it.final }),
            avg = stat(days.map { it.avg }),
            managed = stat(days.map { it.managedMinutes }),
            screen = stat(days.map { it.screenMinutes }),
            unlocks = stat(days.map { it.unlocks.toDouble() }),
            longestRest = stat(days.map { it.longestRestMinutes.toDouble() }),
            hourly = (0 until 24).map { h -> stat(days.map { it.hourly[h] }) }
        )
    }
}
