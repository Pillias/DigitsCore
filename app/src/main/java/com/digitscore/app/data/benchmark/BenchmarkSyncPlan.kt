package com.digitscore.app.data.benchmark

import java.time.LocalDate

/**
 * 주기 작업이 이번에 할 일을 정합니다(네트워크·DB 없이 시험할 수 있게 분리).
 *
 * - 보낼 날짜: 참여한 날 이후, 마지막으로 보낸 날 다음부터 어제까지. [MAX_BACKFILL_DAYS]일 지난 요약은 버립니다.
 * - 평균표: 받은 지 [TABLE_REFRESH_DAYS]일이 지났거나 없으면 받습니다.
 */
object BenchmarkSyncPlan {
    const val MAX_BACKFILL_DAYS = 3L
    const val TABLE_REFRESH_DAYS = 7L
    private const val DAY_MILLIS = 24L * 3_600_000L

    data class Plan(val uploadDates: List<LocalDate>, val fetchTable: Boolean, val deleteIds: List<String>)

    fun plan(
        enabled: Boolean,
        today: LocalDate,
        joinedDate: LocalDate?,
        lastUploadedDate: LocalDate?,
        tableFetchedAtMillis: Long,
        nowMillis: Long,
        pendingDeleteIds: List<String>
    ): Plan {
        // 삭제 요청은 참여 여부와 상관없이 먼저 보냅니다.
        if (!enabled || joinedDate == null) return Plan(emptyList(), false, pendingDeleteIds)
        val yesterday = today.minusDays(1)
        val earliest = listOfNotNull(
            joinedDate,
            today.minusDays(MAX_BACKFILL_DAYS),
            lastUploadedDate?.plusDays(1)
        ).max()
        val dates = generateSequence(earliest) { it.plusDays(1) }.takeWhile { !it.isAfter(yesterday) }.toList()
        val stale = tableFetchedAtMillis <= 0L ||
            nowMillis < tableFetchedAtMillis ||
            nowMillis - tableFetchedAtMillis >= TABLE_REFRESH_DAYS * DAY_MILLIS
        return Plan(dates, stale, pendingDeleteIds)
    }
}
