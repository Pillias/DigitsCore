package com.digitscore.app.data.benchmark

import android.content.Context
import android.os.Build
import android.util.Log
import com.digitscore.app.BuildConfig
import com.digitscore.app.data.DailyGoalStore
import com.digitscore.app.data.DigitsDatabase
import com.digitscore.app.data.LongestRest
import com.digitscore.app.data.StatisticsStore
import com.digitscore.app.data.UsageHistoryImporter
import com.digitscore.app.engine.ScoreModel
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * 하루 요약 보내기, 평균표 받기, 삭제 요청을 한 번에 처리합니다. [BenchmarkJobService]가 부릅니다.
 * 빌드에 서버 주소가 없으면([isAvailable] = false) 아무것도 하지 않습니다.
 */
object BenchmarkSync {
    private const val TAG = "BenchmarkSync"

    val baseUrl: String get() = BuildConfig.BENCHMARK_BASE_URL
    val isAvailable: Boolean get() = baseUrl.startsWith("https://")

    suspend fun run(
        context: Context,
        transport: BenchmarkTransport? = if (isAvailable) HttpBenchmarkTransport(baseUrl) else null,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ) {
        transport ?: return
        val app = context.applicationContext
        val today = java.time.Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val plan = BenchmarkSyncPlan.plan(
            enabled = BenchmarkStore.isEnabled(app),
            today = today,
            joinedDate = BenchmarkStore.joinedDate(app),
            lastUploadedDate = BenchmarkStore.lastUploadedDate(app),
            tableFetchedAtMillis = BenchmarkStore.tableFetchedAt(app),
            nowMillis = nowMillis,
            pendingDeleteIds = BenchmarkStore.pendingDeleteIds(app)
        )
        if (plan.deleteIds.isNotEmpty() && transport.delete(plan.deleteIds)) {
            BenchmarkStore.clearPendingDelete(app, plan.deleteIds)
        }
        for (date in plan.uploadDates) {
            // 보내는 사이에 참여를 끄면 멈춥니다.
            if (!BenchmarkStore.isEnabled(app)) return
            val pid = BenchmarkStore.currentIdRotating(app, nowMillis)
            val summary = buildSummary(app, date, pid, zone)
            if (summary == null) {
                // 그날 기록이 없으면 보낼 것이 없습니다. 다시 시도하지 않습니다.
                BenchmarkStore.markUploaded(app, date)
                continue
            }
            when (transport.postDaily(summary.toJson())) {
                BenchmarkTransport.UploadResult.FAILED -> {
                    Log.i(TAG, "Daily summary upload failed; retrying next period")
                    break
                }
                BenchmarkTransport.UploadResult.REJECTED -> Log.i(TAG, "Daily summary rejected; skipping that day")
                BenchmarkTransport.UploadResult.SENT -> Unit
            }
            BenchmarkStore.markUploaded(app, date)
        }
        if (plan.fetchTable && BenchmarkStore.isEnabled(app)) {
            val response = transport.fetchTable(BenchmarkStore.tableEtag(app)) ?: return
            when {
                response.notModified -> BenchmarkStore.saveTable(app, null, response.etag, nowMillis)
                response.body != null && BenchmarkTable.parse(response.body, ScoreModel.CURRENT_STORED) != null ->
                    BenchmarkStore.saveTable(app, response.body, response.etag, nowMillis)
                else -> Log.i(TAG, "Benchmark table rejected (schema or model mismatch)")
            }
        }
    }

    /** '보내는 내용 보기': 어제 요약을 지금 ID로 만들어 보여 줍니다(ID를 바꾸지 않음). */
    suspend fun previewYesterday(context: Context, profile: BenchmarkProfile, zone: ZoneId = ZoneId.systemDefault()): DailySummary? {
        val app = context.applicationContext
        val pid = BenchmarkStore.idState(app).current?.id ?: "00000000-0000-4000-8000-000000000000"
        // 아직 참여 전이면 지금 참여할 때 보낼 내용 그대로 보여 줍니다.
        val includeAppUse = !BenchmarkStore.isEnabled(app) || BenchmarkStore.includesAppUse(app)
        return buildSummary(app, LocalDate.now(zone).minusDays(1), pid, zone, profile, includeAppUse)
    }

    suspend fun buildSummary(
        context: Context,
        date: LocalDate,
        pid: String,
        zone: ZoneId = ZoneId.systemDefault(),
        profile: BenchmarkProfile = BenchmarkStore.profile(context),
        includeAppUse: Boolean = BenchmarkStore.includesAppUse(context)
    ): DailySummary? {
        val db = DigitsDatabase.getInstance(context)
        val dao = db.statisticsDao()
        val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val scores = dao.observeScores(dayStart, dayEnd).first().filter { it.model == ScoreModel.CURRENT_STORED }
        val usage = dao.deviceUsageSince(dayStart).filter { it.hour < dayEnd } +
            dao.packageUsageBetween(dayStart, dayEnd, context.packageName)
        val impacts = dao.impactsBetween(dayStart, dayEnd)
            .filter { it.packageName.isEmpty() || it.packageName == StatisticsStore.UNLOCK_IMPACT_KEY }
        // 가장 긴 쉼은 홈 화면과 같이 05:00 이후만 봅니다(밤잠 제외).
        val restStart = date.atTime(5, 0).atZone(zone).toInstant().toEpochMilli()
        val samples = db.coreIndexSampleDao().getSince(restStart).filter { it.timestampMillis < dayEnd }
        val dateString = date.toString()
        val goalRecord = DailyGoalStore.getDailyGoalDayRecords(context).firstOrNull { it.date == dateString }
        val firstRecord = db.scoreDao().getRecentCoreIndexHistories(400).minOfOrNull { it.dateString }
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        return DailySummary.build(
            pid = pid,
            date = date,
            zone = zone,
            profile = profile,
            scoreHours = scores,
            usageHours = usage,
            impacts = impacts,
            longestRestMinutes = LongestRest.minutes(samples, restStart, dayEnd),
            goalSet = goalRecord != null,
            goalsMet = goalRecord?.let { listOf(it.scoreMet, it.appMet, it.unlockMet).count { met -> met } } ?: 0,
            streak = DailyGoalStore.getRewardState(context).currentStreak,
            daysSinceFirstRecord = firstRecord?.let { ChronoUnit.DAYS.between(it, date) } ?: 0L,
            imported = dateString in UsageHistoryImporter.getImportedDates(context),
            device = DailySummary.DeviceInfo(
                maker = DailySummary.makerBucket(Build.MANUFACTURER),
                androidMajor = Build.VERSION.RELEASE?.substringBefore('.')?.toIntOrNull() ?: Build.VERSION.SDK_INT,
                modelVersion = ScoreModel.CURRENT_STORED,
                appVersion = BuildConfig.VERSION_NAME
            ),
            ownPackage = context.packageName,
            // 위젯은 보내는 시점에 놓여 있는지만 봅니다(그날 기준이 아님).
            widgetPlaced = com.digitscore.app.widget.WidgetUseStore.isPlaced(context),
            widgetTaps = com.digitscore.app.widget.WidgetUseStore.taps(context, date),
            includeAppUse = includeAppUse
        )
    }
}
