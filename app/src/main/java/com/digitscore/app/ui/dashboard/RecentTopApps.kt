package com.digitscore.app.ui.dashboard

import com.digitscore.app.model.AppUsage
import kotlin.math.ceil

/** 첫날 홈 카드 한 줄. [minutes]는 하루 평균(기록이 하루보다 짧으면 합계)입니다. */
data class RecentTopApp(val packageName: String, val appName: String, val minutes: Long)

/** [days]는 기록이 걸친 날 수(올림). 1이면 [rows]는 평균이 아니라 지금까지의 합계입니다. */
data class RecentTopAppsSummary(val days: Int, val rows: List<RecentTopApp>)

/**
 * 처음 측정을 시작한 날, 그래프에 그릴 기록이 아직 없는 자리에 최근 7일 동안 많이 쓴 앱을 보여 줍니다.
 * '오늘'로 하면 아침에는 모두 1min이라 볼 것이 없어서 최근 기록의 하루 평균을 씁니다.
 */
object RecentTopApps {
    const val SHOW_WINDOW_MILLIS = 24 * 60 * 60 * 1_000L
    const val DAY_MILLIS = 24 * 60 * 60 * 1_000L
    const val HISTORY_DAYS = 7
    private const val MINUTE_MILLIS = 60_000L

    /** 처음 측정을 시작하고 24시간 동안만 보여 줍니다. 시작 시각을 모르면(이미 쓰던 사용자) 보여 주지 않습니다. */
    fun isInShowWindow(firstTrackingStartedAtMillis: Long, nowMillis: Long): Boolean =
        firstTrackingStartedAtMillis > 0L &&
            nowMillis >= firstTrackingStartedAtMillis &&
            nowMillis - firstTrackingStartedAtMillis < SHOW_WINDOW_MILLIS

    fun summarize(
        apps: List<AppUsage>,
        coveredMillis: Long,
        excludePackages: Set<String> = emptySet(),
        limit: Int = 3
    ): RecentTopAppsSummary {
        val days = (coveredMillis / DAY_MILLIS.toDouble()).coerceAtLeast(1.0)
        val rows = apps
            .filter { it.packageName !in excludePackages }
            .groupBy { it.packageName }
            .map { (pkg, usages) ->
                RecentTopApp(
                    packageName = pkg,
                    appName = usages.firstOrNull { it.appName.isNotBlank() }?.appName ?: pkg,
                    minutes = (usages.sumOf { it.usageTimeMillis } / days / MINUTE_MILLIS).toLong()
                )
            }
            .filter { it.minutes >= 1 } // '0min'은 보여 줄 것이 없습니다
            .sortedWith(compareByDescending<RecentTopApp> { it.minutes }.thenBy { it.packageName })
            .take(limit)
        return RecentTopAppsSummary(ceil(days).toInt(), rows)
    }
}
