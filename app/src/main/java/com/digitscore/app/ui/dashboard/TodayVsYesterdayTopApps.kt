package com.digitscore.app.ui.dashboard

import com.digitscore.app.data.UsageStatsHelper
import com.digitscore.app.model.AppUsage

/** 첫날 홈 카드 한 줄: 오늘 지금까지와 어제 같은 시각까지의 사용 시간. */
data class TopAppComparison(
    val packageName: String,
    val appName: String,
    val todayMillis: Long,
    val yesterdayMillis: Long,
    val categoryLevel: Int
)

/**
 * 처음 측정을 시작한 날, 점수가 아직 내 이야기를 하기 전에도 첫 화면이 개인적으로 보이도록
 * 오늘 가장 많이 쓴 앱 3개를 어제 같은 시각까지와 나란히 보여 줍니다.
 */
object TodayVsYesterdayTopApps {
    const val SHOW_WINDOW_MILLIS = 24 * 60 * 60 * 1_000L
    private const val MIN_TODAY_MILLIS = 60_000L
    private const val DAY_MILLIS = 24 * 60 * 60 * 1_000L

    /** 처음 측정을 시작하고 24시간 동안만 보여 줍니다. 시작 시각을 모르면(이미 쓰던 사용자) 보여 주지 않습니다. */
    fun isInShowWindow(firstTrackingStartedAtMillis: Long, nowMillis: Long): Boolean =
        firstTrackingStartedAtMillis > 0L &&
            nowMillis >= firstTrackingStartedAtMillis &&
            nowMillis - firstTrackingStartedAtMillis < SHOW_WINDOW_MILLIS

    /** 어제 활동일(05:00 시작)의 시작부터 정확히 24시간 전까지. */
    fun yesterdaySameTimeRange(nowMillis: Long): LongRange {
        val end = nowMillis - DAY_MILLIS
        return UsageStatsHelper.getStartOfLogicalDayMillis(end)..end
    }

    fun compare(
        today: List<AppUsage>,
        yesterday: List<AppUsage>,
        excludePackages: Set<String> = emptySet(),
        limit: Int = 3
    ): List<TopAppComparison> {
        val yesterdayByPackage = yesterday.groupBy { it.packageName }
            .mapValues { (_, rows) -> rows.sumOf { it.usageTimeMillis } }
        return today
            .filter { it.packageName !in excludePackages }
            .groupBy { it.packageName }
            .map { (pkg, rows) ->
                val first = rows.first()
                TopAppComparison(
                    packageName = pkg,
                    appName = rows.firstOrNull { it.appName.isNotBlank() }?.appName ?: pkg,
                    todayMillis = rows.sumOf { it.usageTimeMillis },
                    yesterdayMillis = yesterdayByPackage[pkg] ?: 0L,
                    categoryLevel = first.categoryType.level
                )
            }
            .filter { it.todayMillis >= MIN_TODAY_MILLIS } // 1분 미만은 '0min'으로 보여 빼 둡니다
            .sortedWith(compareByDescending<TopAppComparison> { it.todayMillis }.thenBy { it.packageName })
            .take(limit)
    }
}
