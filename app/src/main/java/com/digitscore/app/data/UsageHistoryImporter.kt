package com.digitscore.app.data

import android.content.Context
import com.digitscore.app.data.entity.DailyAppUsageEntity
import com.digitscore.app.data.entity.DailyUsageCoverageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * 설치 첫날 또는 사용자 요청 시 기기에 남은 과거 최대 7일간의 사용 기록을 가져오는 임포터입니다.
 *
 * 코어 지수 체크포인트와 점수 기록은 일절 생성하지 않으며(점수는 기존 규칙에 따라 75점에서 시작),
 * 오직 앱별 일일 사용 기록(daily_app_usage)과 측정 완료 표식(daily_usage_coverage)만 채웁니다.
 * 이미 기록이 존재하는 날짜는 덮어쓰지 않습니다.
 */
object UsageHistoryImporter {

    private const val PREFS_NAME = "com.digitscore.app.HISTORY_IMPORTER"
    private const val KEY_AUTO_IMPORTED = "auto_imported"
    const val KEY_FIRST_TRACKING_STARTED = "first_tracking_started"
    const val KEY_IMPORTED_DATES = "imported_dates"
    private const val KEY_FIRST_TRACKING_STARTED_AT = "first_tracking_started_at"
    /** 처음 시작 후 목표 알림을 쉬는 시간: 첫 계산과 기록 가져오기가 끝나기에 충분한 10분 */
    internal const val QUIET_START_MILLIS = 10 * 60 * 1_000L

    fun markFirstTrackingStarted(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_FIRST_TRACKING_STARTED, false)) return
        // 처음 시작한 시각은 처음 한 번만 남깁니다(이미 쓰던 사용자는 남기지 않음).
        prefs.edit()
            .putBoolean(KEY_FIRST_TRACKING_STARTED, true)
            .putLong(KEY_FIRST_TRACKING_STARTED_AT, nowMillis)
            .apply()
    }

    /**
     * 처음 측정을 시작한 직후인지. 이때는 설치 전 오늘 사용(가져온 기록)이 한꺼번에 들어와 목표가 이미 80%·한도를
     * 넘은 것처럼 보이므로, 목표 알림을 보내지 않고 보낸 것으로만 표시합니다.
     */
    fun isJustStarted(context: Context, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val startedAt = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_FIRST_TRACKING_STARTED_AT, 0L)
        return isWithinQuietStart(startedAt, nowMillis)
    }

    internal fun isWithinQuietStart(startedAtMillis: Long, nowMillis: Long): Boolean =
        startedAtMillis > 0L && nowMillis >= startedAtMillis && nowMillis - startedAtMillis < QUIET_START_MILLIS

    /** 처음 측정을 시작한 시각. 이 값이 생기기 전부터 쓰던 사용자는 0입니다. */
    fun getFirstTrackingStartedAt(context: Context): Long =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_FIRST_TRACKING_STARTED_AT, 0L)

    fun isFirstTrackingStarted(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_FIRST_TRACKING_STARTED, false)
    }

    fun getImportedDates(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_IMPORTED_DATES, emptySet()) ?: emptySet()
    }

    fun isImportedDate(context: Context, dateString: String): Boolean {
        return getImportedDates(context).contains(dateString)
    }

    fun clearImportedDates(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_IMPORTED_DATES).apply()
    }

    fun recordImportedDates(context: Context, dates: Collection<String>) {
        if (dates.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = getImportedDates(context).toMutableSet()
        existing.addAll(dates)
        prefs.edit().putStringSet(KEY_IMPORTED_DATES, existing).apply()
    }

    data class ImportResult(
        val importedDaysCount: Int,
        val startDateString: String?,
        val endDateString: String?,
        val totalDaysChecked: Int
    ) {
        fun message(isEn: Boolean): String {
            if (importedDaysCount == 0) {
                return if (isEn) "No past records found to import." else "불러올 수 있는 지난 기록이 없습니다."
            }
            return if (isEn) {
                "Imported $importedDaysCount days ($startDateString to $endDateString)."
            } else {
                "${startDateString}~${endDateString} 기록 ${importedDaysCount}일을 불러왔습니다."
            }
        }
    }

    suspend fun importPastHistory(
        context: Context,
        db: DigitsDatabase,
        zone: ZoneId = ZoneId.systemDefault(),
        maxDays: Int = 7
    ): ImportResult = withContext(Dispatchers.IO) {
        val today = LocalDate.now(zone).let {
            if (LocalTime.now(zone).hour < 5) it.minusDays(1) else it
        }

        val existingCoverages = db.dailyAppUsageDao().getAllCoverage().map { it.dateString }.toSet()
        val appWeights = com.digitscore.app.model.AppCategoryPolicy.effectiveSavedWeights(
            db.appDao().getAllAppWeights().firstOrNull() ?: emptyList()
        ) { it.isUserModified }.associateBy { it.packageName }

        val importedDates = mutableListOf<String>()

        for (dayOffset in 1..maxDays) {
            val date = today.minusDays(dayOffset.toLong())
            val dateString = date.toString()
            if (dateString in existingCoverages) {
                // 이미 기록이 있는 날은 덮어쓰지 않습니다.
                continue
            }

            val dayStart = date.atTime(5, 0).atZone(zone).toInstant().toEpochMilli()
            val dayEnd = date.plusDays(1).atTime(5, 0).atZone(zone).toInstant().toEpochMilli()

            val snapshot = UsageStatsHelper.getUsageSnapshotForRange(
                context = context,
                appWeightMap = appWeights,
                startTime = dayStart,
                endTime = dayEnd
            )

            if (snapshot.appsUsage.isNotEmpty()) {
                val dailyRecords = snapshot.appsUsage.map { app ->
                    val sessions = snapshot.sessionSummariesByPackage[app.packageName]
                    DailyAppUsageEntity(
                        dateString = dateString,
                        packageName = app.packageName,
                        appName = app.appName,
                        usageMillis = app.usageTimeMillis,
                        sessionCount = sessions?.sessionCount ?: 0,
                        shortSessionCount = app.shortSessionCount,
                        longestSessionMillis = sessions?.longestSessionMillis ?: 0L,
                        lateNightUsageMillis = app.lateNightUsageMillis,
                        categoryLevel = app.categoryType.level,
                        lastUpdatedTimestamp = System.currentTimeMillis()
                    )
                }

                db.dailyAppUsageDao().insertAll(dailyRecords)
                db.dailyAppUsageDao().insertCoverage(
                    DailyUsageCoverageEntity(
                        dateString = dateString,
                        isComplete = true,
                        lastUpdatedTimestamp = System.currentTimeMillis()
                    )
                )
                importedDates.add(dateString)
            }
        }

        importedDates.sort()
        if (importedDates.isNotEmpty()) {
            recordImportedDates(context, importedDates)
        }
        val result = ImportResult(
            importedDaysCount = importedDates.size,
            startDateString = importedDates.firstOrNull(),
            endDateString = importedDates.lastOrNull(),
            totalDaysChecked = maxDays
        )

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_AUTO_IMPORTED, true).apply()

        result
    }

    suspend fun maybeImportOnFirstRun(
        context: Context,
        db: DigitsDatabase,
        zone: ZoneId = ZoneId.systemDefault()
    ): ImportResult? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_FIRST_TRACKING_STARTED, false)) {
            // 설치 후 첫 추적 시작 플래그가 없으면(기존 업데이트 사용자) 자동 실행하지 않고 반환
            return null
        }
        if (prefs.getBoolean(KEY_AUTO_IMPORTED, false)) return null
        return importPastHistory(context, db, zone)
    }
}
