package com.digitscore.app.data.notifications

import android.content.Context
import com.digitscore.app.data.DigitsDatabase
import com.digitscore.app.model.AppCategoryPolicy
import com.digitscore.app.model.AppGrade
import kotlinx.coroutines.flow.firstOrNull
import java.time.ZoneId

/** 기기 안 기록으로 알림 정리 보고서를 만듭니다. */
object NotificationInsightsRepository {
    private const val DAY = 24 * 3_600_000L

    suspend fun load(context: Context, start: Long, now: Long = System.currentTimeMillis()): NotificationReport {
        val appContext = context.applicationContext
        val db = DigitsDatabase.getInstance(appContext)
        val zone = ZoneId.systemDefault()
        val from = now - 30 * DAY
        val events = db.notificationEventDao().getBetween(from, now + 1)
        val sessionStarts = db.foregroundUsageSessionDao().getBetween(from, now)
            .groupBy { it.packageName }
            .mapValues { (_, list) -> list.map { it.sessionStartTimeMillis }.distinct() }
        val firstDate = NotificationInsights.logicalDate(from, zone).toString()
        val lastDate = NotificationInsights.logicalDate(now, zone).toString()
        val interactions = db.appDailyInteractionDao().getByDateRange(firstDate, lastDate)
        val weights = db.appDao().getAllAppWeights().firstOrNull().orEmpty()
        val grades = weights.associate { w ->
            w.packageName to AppGrade.from(w.categoryType, AppCategoryPolicy.isStudyOrReadingPackage(w.packageName, appContext))
        }
        return NotificationInsights.build(
            events = events,
            sessionStarts = sessionStarts,
            interactions = interactions,
            start = start,
            now = now,
            zone = zone,
            excluded = grades.filterValues { it == AppGrade.TOOL }.keys,
            preferred = grades.filterValues { it == AppGrade.LIMIT }.keys,
            listenerConnected = NotificationAccess.isConnected(appContext)
        )
    }

    fun appLabel(context: Context, packageName: String): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    }.getOrDefault(packageName)
}
