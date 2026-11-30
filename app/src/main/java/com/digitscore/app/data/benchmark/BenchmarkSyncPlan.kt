package com.digitscore.app.data.benchmark

import java.time.LocalDate

/**
 * 주기 작업이 이번에 할 일을 정합니다(네트워크·DB 없이 시험할 수 있게 분리).
 *
 * - 보낼 날짜: 마지막으로 보낸 날 다음부터 어제까지, 최근 [MAX_BACKFILL_DAYS]일 안. 참여하면 보낸 날 기록이
 *   비워지므로 참여 직후 최근 며칠 요약을 먼저 보냅니다. 오늘은 하루가 끝나지 않아 보내지 않습니다.
 * - 평균표: 받은 지 [TABLE_REFRESH_HOURS]시간이 지났거나 없으면 받습니다(서버는 하루 두 번 새로 만듭니다).
 */
object BenchmarkSyncPlan {
    /** 서버는 UTC 날짜 기준 6일 전까지 받습니다. 시간대 차이 하루를 남겨 5일. */
    const val MAX_BACKFILL_DAYS = 5L
    const val TABLE_REFRESH_HOURS = 12L
    private const val HOUR_MILLIS = 3_600_000L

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
            today.minusDays(MAX_BACKFILL_DAYS),
            lastUploadedDate?.plusDays(1)
        ).max()
        val dates = generateSequence(earliest) { it.plusDays(1) }.takeWhile { !it.isAfter(yesterday) }.toList()
        val stale = tableFetchedAtMillis <= 0L ||
            nowMillis < tableFetchedAtMillis ||
            nowMillis - tableFetchedAtMillis >= TABLE_REFRESH_HOURS * HOUR_MILLIS
        return Plan(dates, stale, pendingDeleteIds)
    }
}
