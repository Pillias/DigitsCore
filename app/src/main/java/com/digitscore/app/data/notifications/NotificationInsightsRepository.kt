package com.digitscore.app.data.notifications

import android.content.Context
import android.provider.Telephony
import android.telecom.TelecomManager
import com.digitscore.app.data.DigitsDatabase
import com.digitscore.app.data.UsageStatsHelper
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
        // DB에는 직접 바꾼 등급과 몇몇 앱만 있어, 나머지 앱은 점수 계산과 같은 기본 등급을 씁니다.
        val savedGrades = AppCategoryPolicy.effectiveSavedWeights(db.appDao().getAllAppWeights().firstOrNull().orEmpty()) { it.isUserModified }
            .filter { it.isUserModified }
            .associate { it.packageName to it.categoryType }
        val packages = (events.map { it.packageName } + interactions.map { it.packageName }).toSet()
        val grades = packages.associateWith { pkg ->
            AppGrade.from(
                savedGrades[pkg] ?: UsageStatsHelper.defaultCategoryFor(appContext, pkg),
                AppCategoryPolicy.isStudyOrReadingPackage(pkg, appContext)
            )
        }
        val phoneAndSms = defaultPhoneAndSmsPackages(appContext)
        return NotificationInsights.build(
            events = events,
            sessionStarts = sessionStarts,
            interactions = interactions,
            start = start,
            now = now,
            zone = zone,
            excluded = grades.filter { (pkg, grade) -> pkg in phoneAndSms || NotificationInsights.isEssential(pkg, grade) }.keys,
            preferred = grades.filterValues { it == AppGrade.LIMIT }.keys,
            listenerConnected = NotificationAccess.isConnected(appContext)
        )
    }

    /** 이 휴대폰의 기본 전화·문자 앱. 목록에 없는 제조사 앱도 제안에서 빼기 위해 씁니다. */
    private fun defaultPhoneAndSmsPackages(context: Context): Set<String> = setOfNotNull(
        runCatching { Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull(),
        runCatching { context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage }.getOrNull()
    )

    fun appLabel(context: Context, packageName: String): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    }.getOrDefault(packageName)
}
