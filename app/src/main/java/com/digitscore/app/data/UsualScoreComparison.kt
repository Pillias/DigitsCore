package com.digitscore.app.data

import com.digitscore.app.data.entity.CoreIndexSampleEntity
import java.time.Instant
import java.time.ZoneId

/**
 * "평소 이 시간보다 +5P": 최근 14일 같은 시각(±30분) 지수의 중간값과 지금 지수의 차이.
 * 오늘(최근 12시간)은 빼고, 표본이 있는 날이 7일 미만이면 비교하지 않습니다. 새 저장 없이 5분 표본을 씁니다.
 */
object UsualScoreComparison {
    const val LOOKBACK_DAYS = 14
    const val MIN_DAYS = 7
    private const val WINDOW_MINUTES = 30
    private const val DAY_MILLIS = 24 * 3_600_000L

    /** 평소 같은 시각의 지수(중간값). 표본 부족이면 null. */
    fun usualScore(samples: List<CoreIndexSampleEntity>, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Double? {
        val nowMinute = minuteOfDay(nowMillis, zone)
        val earliest = nowMillis - LOOKBACK_DAYS * DAY_MILLIS - DAY_MILLIS / 24
        val latest = nowMillis - DAY_MILLIS / 2
        val perDay = samples.asSequence()
            .filter { it.timestampMillis in earliest..latest }
            .filter { circularDistance(minuteOfDay(it.timestampMillis, zone), nowMinute) <= WINDOW_MINUTES }
            .groupBy { Instant.ofEpochMilli(it.timestampMillis).atZone(zone).toLocalDate() }
            .mapValues { (_, rows) -> median(rows.map { it.exactScore }) }
        if (perDay.size < MIN_DAYS) return null
        return median(perDay.values.toList())
    }

    /** 지금 − 평소 (정수 P). 표본 부족이면 null. */
    fun difference(samples: List<CoreIndexSampleEntity>, currentExactScore: Double, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Int? =
        usualScore(samples, nowMillis, zone)?.let { kotlin.math.round(currentExactScore - it).toInt() }

    /** 표본은 화면이 켜진 동안만 쌓이므로, 어제 그 시각에 화면이 꺼져 있었으면 이 시간 안의 가장 가까운 기록을 씁니다. */
    private const val YESTERDAY_REACH_MILLIS = 2 * 3_600_000L

    /** 지금 − 어제 같은 시각(±30분 중간값, 없으면 2시간 안의 가장 가까운 기록). 어제 기록이 없으면 null. */
    fun yesterdayDifference(samples: List<CoreIndexSampleEntity>, currentExactScore: Double, nowMillis: Long): Int? {
        val center = nowMillis - DAY_MILLIS
        val near = samples.filter { kotlin.math.abs(it.timestampMillis - center) <= WINDOW_MINUTES * 60_000L }
        val yesterday = if (near.isNotEmpty()) median(near.map { it.exactScore }) else samples
            .minByOrNull { kotlin.math.abs(it.timestampMillis - center) }
            ?.takeIf { kotlin.math.abs(it.timestampMillis - center) <= YESTERDAY_REACH_MILLIS }?.exactScore ?: return null
        return kotlin.math.round(currentExactScore - yesterday).toInt()
    }

    /** 그래프에 겹칠 내 평소 범위의 한 점 */
    data class RangePoint(val timestampMillis: Long, val low: Double, val high: Double)

    /**
     * 최근 24시간 매시 정각의 내 평소 범위: 지난 14일 같은 시각 지수의 아래쪽 1/4~위쪽 1/4.
     * 표본이 있는 날이 7일 미만인 시각은 뺍니다. 다른 사용자 값은 쓰지 않습니다.
     */
    fun usualRange(samples: List<CoreIndexSampleEntity>, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): List<RangePoint> {
        val windowStart = nowMillis - DAY_MILLIS
        val earliest = windowStart - LOOKBACK_DAYS * DAY_MILLIS
        val byDay = samples.asSequence()
            .filter { it.timestampMillis in earliest until windowStart }
            .groupBy { Instant.ofEpochMilli(it.timestampMillis).atZone(zone).toLocalDate() }
            .mapValues { (_, rows) -> rows.map { minuteOfDay(it.timestampMillis, zone) to it.exactScore } }
        val hour = DAY_MILLIS / 24
        return generateSequence(windowStart / hour * hour) { it + hour }.takeWhile { it <= nowMillis + hour }.mapNotNull { ts ->
            val minute = minuteOfDay(ts, zone)
            val days = byDay.values.mapNotNull { rows ->
                rows.filter { circularDistance(it.first, minute) <= WINDOW_MINUTES }.map { it.second }
                    .takeIf { it.isNotEmpty() }?.let(::median)
            }.sorted()
            if (days.size < MIN_DAYS) null else RangePoint(ts, quantile(days, 0.25), quantile(days, 0.75))
        }.toList()
    }

    private fun quantile(sorted: List<Double>, q: Double): Double {
        val position = (sorted.size - 1) * q
        val low = position.toInt()
        val high = minOf(low + 1, sorted.size - 1)
        return sorted[low] + (sorted[high] - sorted[low]) * (position - low)
    }

    private fun minuteOfDay(ts: Long, zone: ZoneId): Int =
        Instant.ofEpochMilli(ts).atZone(zone).let { it.hour * 60 + it.minute }

    private fun circularDistance(a: Int, b: Int): Int {
        val d = kotlin.math.abs(a - b)
        return minOf(d, 1440 - d)
    }

    private fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
    }
}
