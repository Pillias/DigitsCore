package com.digitscore.app.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.Process
import androidx.core.content.ContextCompat
import com.digitscore.app.R
import com.digitscore.app.data.DigitsDatabase
import com.digitscore.app.data.DailyGoalStore
import com.digitscore.app.data.ScoreRepository
import com.digitscore.app.data.UsageStatsHelper
import com.digitscore.app.data.TodayUsageSnapshot
import com.digitscore.app.data.ForegroundUsageSegment
import com.digitscore.app.data.MeasurementDiagnostics
import com.digitscore.app.data.summarizeRollingUsage
import com.digitscore.app.data.entity.DailyScoreHistoryEntity
import com.digitscore.app.data.entity.DailyAppUsageEntity
import com.digitscore.app.data.entity.DailyUsageCoverageEntity
import com.digitscore.app.data.entity.ForegroundUsageSessionEntity
import com.digitscore.app.data.entity.CoreIndexSampleEntity
import com.digitscore.app.data.entity.DeviceInteractionEventEntity
import com.digitscore.app.data.entity.effectiveRapidUsageAlertConfig
import com.digitscore.app.data.entity.effectiveScoringConfig
import com.digitscore.app.model.defaultScoringConfig
import com.digitscore.app.engine.RapidUsageAlertDetector
import com.digitscore.app.engine.RapidUsageObservation
import com.digitscore.app.engine.ScoreDetail
import com.digitscore.app.engine.CumulativeScoreConfig
import com.digitscore.app.engine.RollingScoreCalculator
import com.digitscore.app.engine.RollingUsageSession
import com.digitscore.app.engine.CoreIndexCoach
import com.digitscore.app.model.AppUsage
import com.digitscore.app.model.CoreIndexPreset
import com.digitscore.app.model.RapidUsageAlertConfig
import com.digitscore.app.model.defaultRapidUsageAlertConfig
import com.digitscore.app.notification.ScoreNotificationManager
import com.digitscore.app.notification.StatusIconStyle
import com.digitscore.app.receiver.ScreenEventReceiver
import com.digitscore.app.widget.ScoreWidget
import com.digitscore.app.widget.WidgetSnapshot
import com.digitscore.app.widget.WidgetSnapshotStore
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class TrackerForegroundService : Service() {

    // DB 열기 실패(Keystore·SQLCipher 복구 불가) 같은 예외가 서비스 코루틴 밖으로 나가면 프로세스가 죽고
    // START_STICKY로 다시 살아나 같은 크래시를 반복합니다. 기록만 남기고 서비스를 멈춰 반복을 끊습니다.
    // 앱을 열면 MainActivity가 같은 오류를 화면에 보여 주고 재시도를 안내합니다.
    private val serviceExceptionHandler = CoroutineExceptionHandler { _, error ->
        android.util.Log.e("DigitsCoreTracker", "Tracker coroutine failed", error)
        val databaseUnavailable =
            com.digitscore.app.data.security.DatabaseEncryptionManager.currentStatus().mode ==
                com.digitscore.app.data.security.DatabaseSecurityMode.UNAVAILABLE
        // 한 번의 계산 실패는 다음 주기에 다시 시도합니다. 저장소를 열 수 없을 때만 멈춥니다.
        if (databaseUnavailable) {
            android.os.Handler(android.os.Looper.getMainLooper()).post { stopSelf() }
        }
    }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + serviceExceptionHandler)
    private val recalcMutex = Mutex()
    private var trackingJob: Job? = null
    private var screenEventReceiver: ScreenEventReceiver? = null

    private var lastScreenOffTimestamp: Long = 0L
    private var accumulatedIdleMinutes: Long = 0L
    private var todayUnlockCount: Int = 0
    private var currentDateString: String = getTodayDateString()
    private var lastRenderedWidgetSnapshot: WidgetSnapshot? = null
    private var lastWidgetUpdatedAt: Long = 0L
    private var lastSamplePrunedAt: Long = 0L
    private var cachedTodaySnapshot: TodayUsageSnapshot? = null
    private var lastUsageQueryEndMillis: Long = 0L
    private var interactionBootstrapDone = false
    private var sessionBootstrapDone = false
    private var lastProcessedUnlockTimestamp: Long = 0L
    private var lastProcessedNotificationTimestamp: Long = 0L

    private var cumulativeCoverageStart = UsageStatsHelper.getStartOfTodayMillis()
    private var lastAppWeightSignature: Int? = null
    private var lastEdgeWarningAtMillis: Long = 0L
    private var lastEdgeWarningPackage: String = ""
    private var lastEdgeWarningLevel: Int = 0
    private var lastEdgeWarningIsStudy: Boolean? = null

    private val trackingPreferences by lazy {
        getSharedPreferences("tracking_state", Context.MODE_PRIVATE)
    }

    companion object {
        const val ACTION_STOP_TRACKING = "com.digitscore.app.action.STOP_TRACKING"
        const val ACTION_REFRESH_NOTIFICATION = "com.digitscore.app.action.REFRESH_NOTIFICATION"
        /** 아침 기상으로 확정하는 데 필요한 연속 사용 시간(잠깐 시간 확인은 제외). */
        private const val MORNING_WAKE_MIN_ACTIVE_MILLIS = 3 * 60_000L
        private const val ROLLING_WINDOW_MILLIS = 24 * 60 * 60 * 1_000L
        private const val DETAIL_RETENTION_MILLIS = 30L * 24 * 60 * 60 * 1_000L
        private const val CORE_INDEX_SAMPLE_BUCKET_MILLIS = 5 * 60_000L
        private const val SAMPLE_PRUNE_INTERVAL_MILLIS = 6 * 60 * 60_000L
        private const val INTERACTION_RETENTION_MILLIS = 48 * 60 * 60_000L
        private const val USAGE_EVENT_SETTLE_DELAY_MILLIS = 2_000L

        fun start(context: Context) {
            val intent = Intent(context, TrackerForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.getSharedPreferences("tracking_state", Context.MODE_PRIVATE).edit()
                .putBoolean("cumulative_tracking_paused", true).apply()
            val intent = Intent(context, TrackerForegroundService::class.java)
            context.stopService(intent)
        }

        /** 추적 서비스가 실행 중일 때만 즉시 재계산을 요청합니다. 꺼져 있으면 새로 시작하지 않습니다. */
        fun refreshNotification(context: Context) {
            if (!ScoreRepository.isServiceRunning.value) return
            ContextCompat.startForegroundService(
                context,
                Intent(context, TrackerForegroundService::class.java).apply {
                    action = ACTION_REFRESH_NOTIFICATION
                }
            )
        }

        private fun getTodayDateString(): String {
            return DailyGoalStore.getLogicalDateString()
        }

        private fun getYesterdayDateString(): String {
            return DailyGoalStore.getYesterdayLogicalDateString()
        }
    }


    override fun onCreate() {
        super.onCreate()
        ScoreRepository.setServiceRunning(true)
        ScoreNotificationManager.createNotificationChannel(this)
        TrackerWatchdogJobService.schedule(applicationContext)

        // 기기 재부팅 시 커스텀 집중/제외 앱 캐시 초기화
        com.digitscore.app.model.AppCategoryPolicy.getCustomStudyPackages(applicationContext)
        com.digitscore.app.model.AppCategoryPolicy.getExcludedStudyPackages(applicationContext)

        // 기본 홈 앱(런처)은 하드코딩 목록 대신 기기에서 확인해 사용 시간에서 제외합니다.
        UsageStatsHelper.refreshHomePackages(applicationContext)

        // 초기 알림: 첫 계산 전까지 기본 75점 대신 마지막으로 저장된 점수를 보여줍니다.
        val lastSnapshot = WidgetSnapshotStore.read(applicationContext)
        val initialScore = lastSnapshot?.score ?: CumulativeScoreConfig.CURRENT.initialScore.toInt()
        val initialDetail = ScoreDetail.usageSummary(emptyList(), initialScore).copy(
            totalScreenTimeMinutes = lastSnapshot?.screenMinutes ?: 0L,
            distractingTimeMinutes = lastSnapshot?.managedMinutes ?: 0L
        )
        val initialRollingDetail = com.digitscore.app.data.CumulativeScoreStore.detail(
            com.digitscore.app.data.CumulativeRecord(com.digitscore.app.engine.CumulativeCheckpoint(
                System.currentTimeMillis(), com.digitscore.app.engine.CumulativeScoreState(
                    signal = CumulativeScoreConfig.CURRENT.signalForScore(initialScore.toDouble())))))
        val notification = ScoreNotificationManager.buildScoreNotification(
            this,
            initialDetail,
            lastSnapshot?.unlockCount ?: 0,
            rollingScoreDetail = initialRollingDetail
        )
        startForeground(ScoreNotificationManager.NOTIFICATION_ID, notification)

        registerScreenReceiver()
        restoreScreenState()
        if (lastScreenOffTimestamp > 0L) cumulativeCoverageStart = minOf(cumulativeCoverageStart, lastScreenOffTimestamp)
        if (trackingPreferences.getBoolean("cumulative_tracking_paused", false)) {
            cumulativeCoverageStart = System.currentTimeMillis()
            trackingPreferences.edit().putBoolean("cumulative_tracking_paused", false).apply()
        }
        restoreTodayHistory()
        serviceScope.launch(Dispatchers.IO) {
            try {
                val db = DigitsDatabase.getInstance(applicationContext)
                com.digitscore.app.data.UsageHistoryImporter.maybeImportOnFirstRun(applicationContext, db)
            } catch (e: Exception) {
                android.util.Log.w("DigitsCoreTracker", "First-run usage history import skipped", e)
            }
        }
        startPeriodicTracking()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // 밝은/어두운 시스템 모드가 바뀌면 코어 숫자형의 대비색을 즉시 다시 만듭니다.
        recalculateAndNotify()
    }

    private fun registerScreenReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
        }

        screenEventReceiver = ScreenEventReceiver(
            onScreenOn = {
                onScreenTurnedOn()
            },
            onScreenOff = {
                onScreenTurnedOff()
            },
            onUserPresent = {
                onUserUnlocked()
            },
            onTimeOrTimezoneChanged = {
                handleTimeOrTimezoneChanged()
            }
        )

        ContextCompat.registerReceiver(
            this,
            screenEventReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    private fun handleTimeOrTimezoneChanged() {
        checkDateRollover()
        cachedTodaySnapshot = null
        lastUsageQueryEndMillis = 0L
        com.digitscore.app.data.CumulativeScoreStore.clearWindowCache()
        recalculateAndNotify(immediate = true)
    }

    private fun onScreenTurnedOn() {
        checkDateRollover()
        if (lastScreenOffTimestamp > 0L) {
            val offStart = maxOf(lastScreenOffTimestamp, UsageStatsHelper.getStartOfTodayMillis())
            val offDurationMillis = (System.currentTimeMillis() - offStart).coerceAtLeast(0L)
            val offMinutes = offDurationMillis / 1000 / 60
            accumulatedIdleMinutes += offMinutes
            lastScreenOffTimestamp = 0L
            persistScreenState()
        }
        startPeriodicTracking()
        recalculateAndNotify(immediate = true)
    }

    private fun onScreenTurnedOff() {
        lastScreenOffTimestamp = System.currentTimeMillis()
        persistScreenState()
        com.digitscore.app.notification.EdgeLightingOverlayManager.dismiss(applicationContext, "screen off")
        // 화면이 꺼지면 배터리 절약을 위해 주기적 폴링 루프 중지
        trackingJob?.cancel()
        trackingJob = null
        // 화면 OFF 직전까지의 앱 사용 구간을 일일 기록에 확정합니다.
        recalculateAndNotify(immediate = true)
    }

    private fun onUserUnlocked() {
        checkDateRollover()
        // 실제 ACTION_USER_PRESENT 수신 시각을 암호화 DB에 먼저 남깁니다.
        // UsageEvents.KEYGUARD_HIDDEN과 겹쳐도 조회 단계에서 한 번의 해제로 합칩니다.
        serviceScope.launch(Dispatchers.IO) {
            val db = DigitsDatabase.getInstance(applicationContext)
            db.deviceInteractionEventDao().insertAll(
                listOf(
                    DeviceInteractionEventEntity(
                        timestampMillis = System.currentTimeMillis(),
                        eventType = DeviceInteractionEventEntity.USER_PRESENT
                    )
                )
            )

            // 아침 기상 확정·브리핑 알림은 실제 사용이 3분 이상 이어졌는지 재계산 단계에서 판단합니다.
            // 잠금 해제 후 이벤트 정착을 기다려 1회만 재계산합니다 (불필요한 4중 중복 호출 방지)
            recalculateAndNotify(delayMillis = USAGE_EVENT_SETTLE_DELAY_MILLIS)
        }
    }

    /**
     * 아침(05:00~11:59) 기상 확정과 브리핑 알림.
     * 새벽에 잠깐 시간만 확인한 경우는 제외하고, 간격 3분 이내로 이어진 실제 앱 사용이
     * 3분 이상일 때 그 사용 흐름의 시작 시각을 기상으로 확정합니다.
     */
    private suspend fun checkMorningWake(
        db: DigitsDatabase,
        segments: List<ForegroundUsageSegment>,
        logicalDayStart: Long,
        notificationsEnabled: Boolean
    ) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (hour !in 5..11) return
        val prefs = applicationContext.getSharedPreferences("morning_prompt_state", Context.MODE_PRIVATE)
        val todayDate = DailyGoalStore.getLogicalDateString()
        // 시계 역행으로 미래 날짜가 남아 있으면 지워서 그 날짜의 기상 판별이 건너뛰어지지 않게 합니다.
        if ((prefs.getString("last_unlock_prompt_date", "") ?: "") > todayDate) {
            prefs.edit().remove("last_unlock_prompt_date").apply()
        }
        if (prefs.getString("last_unlock_prompt_date", "") == todayDate) return
        val wakeStart = com.digitscore.app.engine.RestPhasePolicy.morningWakeStart(
            segments = segments.map { it.startTimeMillis to it.endTimeMillis },
            windowStartMillis = logicalDayStart,
            minActiveMillis = MORNING_WAKE_MIN_ACTIVE_MILLIS
        ) ?: return
        // 오늘 요약(어제 기록)이 아직 만들어지지 않았다면 이번 주기에는 판단하지 않고 다음 주기에 다시 봅니다.
        // (새 날의 첫 계산에서는 요약 생성보다 이 검사가 먼저 올 수 있습니다)
        val summary = DailyGoalStore.getYesterdaySummary(applicationContext, todayDate) ?: return
        prefs.edit().putString("last_unlock_prompt_date", todayDate).apply()
        com.digitscore.app.data.CumulativeScoreStore.confirmWake(db, wakeStart, acknowledge = true)

        // 설치 첫날처럼 어제 기록이 없으면 빈 브리핑 대신 목표만 자동 지정합니다.
        // 목표를 직접 고르지 않는 동안에는 브리핑 없이 자동 목표만 씁니다.
        if (!com.digitscore.app.model.ProFeatures.GOAL_EDITING || !DailyGoalStore.hasYesterdayBaseline(summary)) {
            DailyGoalStore.markBriefingCompleted(applicationContext, todayDate)
            return
        }
        if (!DailyGoalStore.isBriefingCompleted(applicationContext) && notificationsEnabled) {
            // 백그라운드 startActivity 대신 헤드업 알림을 띄우고, 탭하거나 앱을 열면 브리핑이 열립니다.
            ScoreNotificationManager.showMorningBriefingHeadsUpNotification(applicationContext)
        }
    }

    private fun startPeriodicTracking() {
        trackingJob?.cancel()
        trackingJob = serviceScope.launch {
            while (isActive) {
                checkDateRollover()
                recalculateAndNotify(immediate = true)
                delay(60_000L) // 1분 주기
            }
        }
    }


    private fun checkDateRollover() {
        val today = getTodayDateString()
        if (today != currentDateString) rolloverTo(today)
    }

    private fun rolloverTo(today: String) {
        currentDateString = today
        todayUnlockCount = 0
        accumulatedIdleMinutes = 0L
        cachedTodaySnapshot = null
        lastUsageQueryEndMillis = 0L
        lastScreenOffTimestamp = if (isScreenInteractive()) 0L else System.currentTimeMillis()
        persistScreenState()
    }

    private fun restoreScreenState() {
        val storedDate = trackingPreferences.getString("date", currentDateString)
        if (storedDate == currentDateString) {
            accumulatedIdleMinutes = trackingPreferences.getLong("idle_minutes", 0L).coerceAtLeast(0L)
            lastScreenOffTimestamp = trackingPreferences.getLong("screen_off_timestamp", 0L)
        }
        if (!isScreenInteractive() && lastScreenOffTimestamp == 0L) {
            lastScreenOffTimestamp = System.currentTimeMillis()
        }
        persistScreenState()
    }

    private fun persistScreenState() {
        trackingPreferences.edit()
            .putString("date", currentDateString)
            .putLong("idle_minutes", accumulatedIdleMinutes)
            .putLong("screen_off_timestamp", lastScreenOffTimestamp)
            .apply()
    }

    private fun isScreenInteractive(): Boolean {
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        return powerManager.isInteractive
    }

    private fun restoreTodayHistory() {
        serviceScope.launch {
            val db = DigitsDatabase.getInstance(applicationContext)
            val history = db.scoreDao().getScoreHistoryForDate(currentDateString)
            if (history != null) {
                accumulatedIdleMinutes = history.idleMinutes
                persistScreenState()
            }

            recalculateAndNotify()
        }
    }

    private var recalcJob: Job? = null

    private fun recalculateAndNotify(immediate: Boolean = false, delayMillis: Long = 0L) {
        if (!immediate) {
            recalcJob?.cancel()
        }
        recalcJob = serviceScope.launch {
            if (delayMillis > 0L) {
                delay(delayMillis)
            }
            recalcMutex.withLock {
                val cycleCpuStartedAt = Process.getElapsedCpuTime()
                if (!UsageStatsHelper.hasUsageStatsPermission(applicationContext)) {
                    cumulativeCoverageStart = System.currentTimeMillis()
                    // 권한이 꺼지면 측정이 멈춘다는 것을 사용자에게 알립니다(6시간에 한 번).
                    TrackerWatchdogJobService.notifyThrottled(
                        applicationContext,
                        com.digitscore.app.notification.ScoreNotificationManager.TrackingStopReason.PERMISSION
                    )
                    return@launch
                }


                val db = DigitsDatabase.getInstance(applicationContext)

                // 커스텀 집중/제외 앱 캐시 로드
                com.digitscore.app.model.AppCategoryPolicy.getCustomStudyPackages(applicationContext)
                com.digitscore.app.model.AppCategoryPolicy.getExcludedStudyPackages(applicationContext)

                val settings = db.settingsDao().getSettings()
                if (settings?.isTrackingEnabled == false) {
                    stopSelf()
                    return@withLock
                }

                // DB에 저장된 앱 가중치 맵 조회
                // 등급 고정 중에는 사용자가 바꾼 행을 빼서 모두 기본 등급으로 계산합니다.
                val appWeights = com.digitscore.app.model.AppCategoryPolicy.effectiveSavedWeights(
                    db.appDao().getAllAppWeights().firstOrNull() ?: emptyList()
                ) { it.isUserModified }
                val weightMap = appWeights.associateBy { it.packageName }
                val weightSignature = appWeights.hashCode()
                if (lastAppWeightSignature != null && lastAppWeightSignature != weightSignature) {
                    // 등급 변경은 오늘 이미 저장된 모든 세션에도 즉시 반영해야 하므로 한 번만 재구성합니다.
                    cachedTodaySnapshot = null
                    lastUsageQueryEndMillis = 0L
                }
                lastAppWeightSignature = weightSignature

                // 프로세스 시작/날짜 변경 때 오늘 상태를 한 번 복원하고 이후에는 마지막 커서 이후의
                // UsageEvents만 읽습니다. 2초 정착 지연으로 늦게 게시되는 동일 시점 이벤트 누락을 줄입니다.
                val now = System.currentTimeMillis()
                val todayStart = UsageStatsHelper.getStartOfTodayMillis(now)
                // 날짜와 하루 시작 시각을 같은 now에서 한 번에 정합니다. 05:00 직후 화면 끄기·회전처럼
                // 날짜 확인 없이 들어온 재계산이 오늘 기록을 어제 날짜에 덮어쓰지 않게 합니다.
                val cycleDate = UsageStatsHelper.logicalDateString(now)
                if (cycleDate != currentDateString) rolloverTo(cycleDate)
                // 오늘 덮어쓰기 복원을 했다면 복원 시점 이전 오늘 기록은 백업 값을 쓰고, 이후만 기기에서 셉니다.
                val restoreBaseline = com.digitscore.app.data.backup.RestoreBaseline
                    .forDate(applicationContext, cycleDate)
                    ?.takeIf { it.boundaryMillis in todayStart..now }
                val usageStart = restoreBaseline?.boundaryMillis ?: todayStart
                val collectionEnd = (now - USAGE_EVENT_SETTLE_DELAY_MILLIS).coerceAtLeast(todayStart)
                val previousSnapshot = cachedTodaySnapshot
                val usageSnapshot = if (
                    previousSnapshot == null ||
                    lastUsageQueryEndMillis < usageStart ||
                    lastUsageQueryEndMillis > collectionEnd
                ) {
                    UsageStatsHelper.getUsageSnapshotForRange(
                        context = applicationContext,
                        appWeightMap = weightMap,
                        startTime = usageStart,
                        endTime = collectionEnd.coerceAtLeast(usageStart)
                    )
                } else {
                    val delta = UsageStatsHelper.getIncrementalUsageSnapshot(
                        context = applicationContext,
                        startTime = lastUsageQueryEndMillis,
                        endTime = collectionEnd,
                        initialState = previousSnapshot.endingState,
                        appWeightMap = weightMap
                    )
                    UsageStatsHelper.mergeSnapshots(previousSnapshot, delta)
                }
                cachedTodaySnapshot = usageSnapshot
                lastUsageQueryEndMillis = collectionEnd
                val todayAppsUsage = usageSnapshot.appsUsage

                // Android의 원본 UsageEvents 보존 기간과 무관하게 날짜별 앱 집계를 365일 보관합니다.
                // 전면 앱 증거가 전혀 없는 조회는 권한/제조사 이벤트 누락일 수 있으므로 0분으로 덮지 않습니다.
                if (usageSnapshot.hasForegroundEvidence || todayAppsUsage.isNotEmpty()) {
                    val appsByPackage = todayAppsUsage.associateBy { it.packageName }
                    val dailyRecords = todayAppsUsage.map { app ->
                        val sessions = usageSnapshot.sessionSummariesByPackage[app.packageName]
                        DailyAppUsageEntity(
                            dateString = cycleDate,
                            packageName = app.packageName,
                            appName = app.appName,
                            usageMillis = app.usageTimeMillis,
                            sessionCount = sessions?.sessionCount ?: 0,
                            shortSessionCount = app.shortSessionCount,
                            longestSessionMillis = sessions?.longestSessionMillis ?: 0L,
                            lateNightUsageMillis = app.lateNightUsageMillis,
                            categoryLevel = app.categoryType.level,
                            lastUpdatedTimestamp = now
                        )
                    }
                    db.dailyAppUsageDao().replaceDay(
                        dateString = cycleDate,
                        records = restoreBaseline?.let {
                            com.digitscore.app.data.backup.RestoreBaseline.merge(it.rows, dailyRecords, now)
                        } ?: dailyRecords,
                        coverage = DailyUsageCoverageEntity(
                            dateString = cycleDate,
                            isComplete = false,
                            lastUpdatedTimestamp = now
                        )
                    )
                    db.dailyAppUsageDao().markPastDaysComplete(cycleDate)
                    db.dailyAppUsageDao().pruneBefore(
                        getAppHistoryCutoffDateString(365)
                    )

                    val sessionRecords = usageSnapshot.foregroundSegments.mapNotNull { segment ->
                        val app = appsByPackage[segment.packageName] ?: return@mapNotNull null
                        val segHour = Calendar.getInstance().apply { timeInMillis = segment.startTimeMillis }.get(Calendar.HOUR_OF_DAY)
                        ForegroundUsageSessionEntity(
                            packageName = segment.packageName,
                            startTimeMillis = segment.startTimeMillis,
                            endTimeMillis = segment.endTimeMillis,
                            dateString = cycleDate,
                            appName = app.appName,
                            categoryLevel = app.categoryType.level,
                            effectivePackageName = segment.effectivePackageName,
                            effectiveCategoryLevel = segment.effectiveCategoryLevel,
                            concurrentAppCount = segment.concurrentAppCount,
                            sessionStartTimeMillis = segment.sessionStartTimeMillis,
                            isLateNight = segHour >= 23 || segHour < 5,
                            lastUpdatedTimestamp = now
                        )
                    }
                    if (restoreBaseline != null) {
                        db.foregroundUsageSessionDao().replaceDayFrom(cycleDate, restoreBaseline.boundaryMillis, sessionRecords)
                    } else {
                        db.foregroundUsageSessionDao().replaceDay(cycleDate, sessionRecords)
                    }
                }

                // 앱 기동 또는 업데이트 시 어제 구간(24시간 전 ~ 오늘 자정)의 세션이 DB에 없으면
                // UsageStatsManager에서 복원하여 어제 저녁 화면 시간 및 오픈 횟수가 0으로 표시되는 현상을 방지합니다.
                if (!sessionBootstrapDone) {
                    val rollingWindowStart = now - ROLLING_WINDOW_MILLIS
                    if (rollingWindowStart < todayStart) {
                        val existingYesterdaySessions = db.foregroundUsageSessionDao().getBetween(rollingWindowStart, todayStart)
                        if (existingYesterdaySessions.isEmpty()) {
                            val yesterdaySnapshot = UsageStatsHelper.getUsageSnapshotForRange(
                                applicationContext,
                                weightMap,
                                rollingWindowStart,
                                todayStart
                            )
                            val yesterdayDateString = getYesterdayDateString()
                            val pm = applicationContext.packageManager
                            val yesterdaySessions = yesterdaySnapshot.foregroundSegments.map { segment ->
                                val segHour = Calendar.getInstance().apply { timeInMillis = segment.startTimeMillis }.get(Calendar.HOUR_OF_DAY)
                                val appName = runCatching {
                                    pm.getApplicationLabel(pm.getApplicationInfo(segment.packageName, 0)).toString()
                                }.getOrDefault(segment.packageName)
                                ForegroundUsageSessionEntity(
                                    packageName = segment.packageName,
                                    startTimeMillis = segment.startTimeMillis,
                                    endTimeMillis = segment.endTimeMillis,
                                    dateString = yesterdayDateString,
                                    appName = appName,
                                    categoryLevel = segment.effectiveCategoryLevel,
                                    effectivePackageName = segment.effectivePackageName,
                                    effectiveCategoryLevel = segment.effectiveCategoryLevel,
                                    concurrentAppCount = segment.concurrentAppCount,
                                    sessionStartTimeMillis = segment.sessionStartTimeMillis,
                                    isLateNight = segHour >= 23 || segHour < 5,
                                    lastUpdatedTimestamp = now
                                )
                            }
                            if (yesterdaySessions.isNotEmpty()) {
                                db.foregroundUsageSessionDao().insertAll(yesterdaySessions)
                            }
                        }
                    }
                    sessionBootstrapDone = true
                }

                // 최근 24시간 최초 복원은 프로세스당 한 번만 하고, 이후에는 위의 증분 조회에서 나온
                // 화면 활성화/키가드 해제 이벤트만 추가합니다. 두 이벤트가 연달아 오는 경우 한 건으로 합칩니다.
                val interactionDao = db.deviceInteractionEventDao()
                if (!interactionBootstrapDone) {
                    interactionDao.insertAll(
                        UsageStatsHelper.getInteractionEvents(
                            applicationContext,
                            now - ROLLING_WINDOW_MILLIS,
                            collectionEnd
                        )
                    )
                    interactionBootstrapDone = true
                }
                interactionDao.insertAll(usageSnapshot.interactionEvents)
                val rollingInteractionEvents = interactionDao.getBetween(
                    now - ROLLING_WINDOW_MILLIS,
                    now
                )
                val rollingUnlockTimestamps = UsageStatsHelper.resolvedUnlockTimestamps(
                    rollingInteractionEvents
                )
                val rollingUnlockCount = rollingUnlockTimestamps.size
                val todayInteractionEvents = interactionDao.getBetween(todayStart, now)
                val todayUnlocks = UsageStatsHelper.resolvedUnlockTimestamps(
                    todayInteractionEvents
                )
                val finalUnlockCount = todayUnlocks.size
                todayUnlockCount = finalUnlockCount
                ScoreRepository.updateUnlockCount(finalUnlockCount)

                // 잠금 해제 직후 60초 안에 처음 연 앱 및 알림이 부른 잠금 해제 집계
                if (lastProcessedUnlockTimestamp == 0L) {
                    lastProcessedUnlockTimestamp = trackingPreferences.getLong("last_processed_unlock_time", 0L)
                }
                if (lastProcessedNotificationTimestamp == 0L) {
                    lastProcessedNotificationTimestamp = trackingPreferences.getLong("last_processed_notification_time", 0L)
                }
                val ignoredUnlockPkgs = UsageStatsHelper.SELF_PACKAGES.toMutableSet().apply {
                    addAll(UsageStatsHelper.HOME_LAUNCHER_PACKAGES)
                }
                val newUnlockInteractions = com.digitscore.app.data.UnlockInteractionResolver.resolveFirstAppsAfterUnlock(
                    unlockTimestamps = todayUnlocks,
                    segments = usageSnapshot.foregroundSegments,
                    ignoredPackages = ignoredUnlockPkgs,
                    lastProcessedUnlockTimestamp = lastProcessedUnlockTimestamp,
                    notifications = usageSnapshot.notificationEvents,
                    now = collectionEnd
                )
                val appDailyDao = db.appDailyInteractionDao()
                val todayDateStr = cycleDate
                val existingList = appDailyDao.getByDate(todayDateStr).associateBy { it.packageName }.toMutableMap()

                if (newUnlockInteractions.isNotEmpty()) {
                    for (item in newUnlockInteractions) {
                        val existing = existingList[item.packageName]
                        val updated = if (existing != null) {
                            existing.copy(
                                firstAfterUnlockCount = existing.firstAfterUnlockCount + 1,
                                firstAfterUnlockQuickCount = if (item.isQuick) existing.firstAfterUnlockQuickCount + 1 else existing.firstAfterUnlockQuickCount,
                                notificationUnlockCount = if (item.isNotificationTriggered) existing.notificationUnlockCount + 1 else existing.notificationUnlockCount,
                                notificationUnlockQuickCount = if (item.isNotificationTriggered && item.isQuick) existing.notificationUnlockQuickCount + 1 else existing.notificationUnlockQuickCount,
                                lastUpdatedTimestamp = now
                            )
                        } else {
                            com.digitscore.app.data.entity.AppDailyInteractionEntity(
                                dateString = todayDateStr,
                                packageName = item.packageName,
                                firstAfterUnlockCount = 1,
                                firstAfterUnlockQuickCount = if (item.isQuick) 1 else 0,
                                notificationUnlockCount = if (item.isNotificationTriggered) 1 else 0,
                                notificationUnlockQuickCount = if (item.isNotificationTriggered && item.isQuick) 1 else 0,
                                lastUpdatedTimestamp = now
                            )
                        }
                        existingList[item.packageName] = updated
                        appDailyDao.insert(updated)
                    }
                    val maxProcessed = newUnlockInteractions.maxOf { it.unlockTimestamp }
                    lastProcessedUnlockTimestamp = maxOf(lastProcessedUnlockTimestamp, maxProcessed)
                    trackingPreferences.edit().putLong("last_processed_unlock_time", lastProcessedUnlockTimestamp).apply()
                }

                // 앱별 받은 알림 수 집계
                val newNotifications = usageSnapshot.notificationEvents.filter { it.timestampMillis > lastProcessedNotificationTimestamp }
                if (newNotifications.isNotEmpty()) {
                    val notifCountsByPkg = newNotifications.groupingBy { it.packageName }.eachCount()
                    for ((pkg, count) in notifCountsByPkg) {
                        val existing = existingList[pkg]
                        val updated = if (existing != null) {
                            existing.copy(
                                notificationCount = existing.notificationCount + count,
                                lastUpdatedTimestamp = now
                            )
                        } else {
                            com.digitscore.app.data.entity.AppDailyInteractionEntity(
                                dateString = todayDateStr,
                                packageName = pkg,
                                notificationCount = count,
                                lastUpdatedTimestamp = now
                            )
                        }
                        existingList[pkg] = updated
                        appDailyDao.insert(updated)
                    }
                    // 알림 정리 화면용 30일 기록(앱과 시각만)
                    db.notificationEventDao().insertAll(newNotifications.map {
                        com.digitscore.app.data.entity.NotificationEventEntity(
                            packageName = it.packageName,
                            postedAt = it.timestampMillis,
                            source = com.digitscore.app.data.entity.NotificationEventEntity.SOURCE_USAGE_EVENTS
                        )
                    })
                    val maxNotifTime = newNotifications.maxOf { it.timestampMillis }
                    lastProcessedNotificationTimestamp = maxOf(lastProcessedNotificationTimestamp, maxNotifTime)
                    trackingPreferences.edit().putLong("last_processed_notification_time", lastProcessedNotificationTimestamp).apply()
                }

                // 알림 접근을 켰는데 연결이 끊겨 있으면(삼성 등) 다시 연결을 요청합니다. 15분에 한 번까지만.
                com.digitscore.app.data.notifications.NotificationAccess.rebindIfNeeded(applicationContext, now)

                // 화면 OFF 이벤트로 실제 휴식 시간을 누적한다. 수면/권한 누락 시간을
                // 단순히 "자정 이후 경과 시간 - 앱 사용 시간"으로 간주하지 않는다.
                val activeOffMinutes = if (lastScreenOffTimestamp > 0L) {
                    val offStart = maxOf(lastScreenOffTimestamp, UsageStatsHelper.getStartOfTodayMillis())
                    ((System.currentTimeMillis() - offStart).coerceAtLeast(0L) / 60_000L)
                } else {
                    0L
                }
                val realIdleMinutes = (accumulatedIdleMinutes + activeOffMinutes).coerceAtLeast(0L)

                // 사용 시간 합계만 담은 상세 정보 (이전 일일 점수 공식은 더 이상 계산하지 않습니다.
                // 점수는 아래 누적 코어 지수로 채웁니다.)
                val usageScoreDetail = ScoreDetail.usageSummary(todayAppsUsage, finalScore = 0)
                // 날짜별 장기 통계의 등급별 시간도 주 앱 이름이 아니라 PiP·분할 화면에
                // 실제 적용된 등급을 따릅니다. 실시간 표시는 아래 최근 24시간 집계를 사용합니다.
                val dailyScoreDetail = usageScoreDetail.copy(
                    distractingTimeMinutes = usageSnapshot.foregroundSegments
                        .filter { it.effectiveCategoryLevel >= 3 }
                        .sumOf { it.durationMillis } / 60_000L,
                    productiveTimeMinutes = usageSnapshot.foregroundSegments
                        .filter { it.effectiveCategoryLevel <= 1 }
                        .sumOf { it.durationMillis } / 60_000L
                )

                // 새 방식은 자정 경계 대신 최근 24시간의 저장된 상세 세션과
                // 실제 KEYGUARD_HIDDEN/USER_PRESENT 이벤트를 사용합니다.
                val rollingWindowStart = now - ROLLING_WINDOW_MILLIS
                val queryStart = minOf(rollingWindowStart, todayStart)
                val recentSessionEntities = db.foregroundUsageSessionDao()
                    .getSince(queryStart)
                val todaySessionEntities = recentSessionEntities.filter { it.endTimeMillis > todayStart }
                val todayUsageSummary = summarizeRollingUsage(
                    records = todaySessionEntities,
                    startMillis = todayStart,
                    endMillis = now,
                    appWeightMap = weightMap
                )
                val rollingUsageSummary = summarizeRollingUsage(
                    records = recentSessionEntities.filter { it.endTimeMillis > rollingWindowStart },
                    startMillis = rollingWindowStart,
                    endMillis = now,
                    appWeightMap = weightMap
                )
                val rollingAppsUsage = rollingUsageSummary.appsUsage
                ScoreRepository.updateRollingUsageSummary(todayUsageSummary)
                val displayScoreDetail = usageScoreDetail.copy(
                    totalScreenTimeMinutes = todayUsageSummary.totalScreenTimeMillis / 60_000L,
                    distractingTimeMinutes = todayUsageSummary.managedTimeMillis / 60_000L,
                    productiveTimeMinutes = todayUsageSummary.growthTimeMillis / 60_000L
                )
                ScoreRepository.updateScoreDetail(displayScoreDetail)
                val recentSessions = recentSessionEntities
                    .filter { it.endTimeMillis > rollingWindowStart }
                    .map { session ->
                        RollingUsageSession(
                            packageName = session.packageName,
                            startTimeMillis = session.startTimeMillis,
                            endTimeMillis = session.endTimeMillis,
                            categoryLevel = session.effectiveCategoryLevel,
                            effectivePackageName = session.effectivePackageName,
                            sessionStartTimeMillis = session.sessionStartTimeMillis,
                            isLateNight = session.isLateNight
                        )
                    }
                val wasCalibrated = trackingPreferences.getBoolean("rolling_score_calibrated", false)
                val engineStartedAt = trackingPreferences.getLong("rolling_engine_started_at", 0L).let { stored ->
                    if (stored > 0L) stored else now.also {
                        trackingPreferences.edit().putLong("rolling_engine_started_at", it).apply()
                    }
                }
                val recordedUsageMillis = if (wasCalibrated) {
                    60 * 60 * 1_000L
                } else {
                    minOf(
                        db.foregroundUsageSessionDao().getTotalRecordedUsageMillis(),
                        (now - engineStartedAt).coerceAtLeast(0L)
                    )
                }
                if (!wasCalibrated && recordedUsageMillis >= 60 * 60 * 1_000L) {
                    trackingPreferences.edit().putBoolean("rolling_score_calibrated", true).apply()
                }
                val coreIndexPreset = CoreIndexPreset.fromId(settings?.selectedCoreIndexPresetId ?: "balanced")
                val rapidUsageAlertConfig = settings?.effectiveRapidUsageAlertConfig(coreIndexPreset)
                    ?: coreIndexPreset.defaultRapidUsageAlertConfig
                val scoringConfig = settings?.effectiveScoringConfig(coreIndexPreset)
                    ?: coreIndexPreset.defaultScoringConfig

                // 3분 이내 간격으로 이어진 현재 연속 사용 사슬(chain) 계산
                val sortedSegments = usageSnapshot.foregroundSegments.sortedBy { it.startTimeMillis }
                val lastSeg = sortedSegments.lastOrNull()
                val isCurrentlyInForeground = isScreenInteractive() &&
                        !usageSnapshot.endingState.activePackage.isNullOrBlank() &&
                        lastSeg != null &&
                        lastSeg.endTimeMillis >= (collectionEnd - 20_000L)

                var realTimeContinuousMinutes = 0L
                var chainedManagedMinutes = 0.0
                var chainedStudyMinutes = 0.0
                var currentAppChainMinutes = 0.0
                var chainStartedAt = now

                if (isCurrentlyInForeground && lastSeg != null) {
                    val chain = mutableListOf<ForegroundUsageSegment>()
                    chain.add(lastSeg)
                    var current: ForegroundUsageSegment = lastSeg
                    for (i in (sortedSegments.size - 2) downTo 0) {
                        val prev = sortedSegments[i]
                        val gap = current.startTimeMillis - prev.endTimeMillis
                        if (gap <= 3 * 60_000L) {
                            chain.add(prev)
                            current = prev
                        } else {
                            break
                        }
                    }
                    chainStartedAt = chain.last().startTimeMillis
                    val totalActiveMillis = chain.sumOf { it.durationMillis }
                    realTimeContinuousMinutes = (totalActiveMillis / 60_000L).coerceAtLeast(1L)

                    // 점수 계산과 같은 기준(사용자 지정 등급 반영)으로 신호등 대상 시간을 셉니다.
                    fun edgeKindOf(segment: ForegroundUsageSegment) =
                        com.digitscore.app.model.AppCategoryPolicy.edgeKindFor(
                            segment.effectivePackageName.ifBlank { segment.packageName },
                            segment.effectiveCategoryLevel,
                            applicationContext
                        )
                    val managedMillis = chain.filter {
                        edgeKindOf(it) == com.digitscore.app.model.AppCategoryPolicy.EdgeKind.MANAGED
                    }.sumOf { it.durationMillis }
                    chainedManagedMinutes = managedMillis / 60_000.0

                    val studyMillis = chain.filter {
                        edgeKindOf(it) == com.digitscore.app.model.AppCategoryPolicy.EdgeKind.STUDY
                    }.sumOf { it.durationMillis }
                    chainedStudyMinutes = studyMillis / 60_000.0

                    val activePkg = usageSnapshot.endingState.activePackage ?: lastSeg.effectivePackageName.ifBlank { lastSeg.packageName }
                    val currentAppMillis = chain.filter {
                        val pkg = it.effectivePackageName.ifBlank { it.packageName }
                        pkg == activePkg
                    }.sumOf { it.durationMillis }
                    currentAppChainMinutes = currentAppMillis / 60_000.0
                }

                // 시계 역행으로 남은 미래 날짜 목표·보상·자유권 기록을 정리합니다.
                DailyGoalStore.discardFutureState(applicationContext, now)

                // 기상 확정을 점수 정산보다 먼저 기록하여 첫 정산 주기에 즉시 반영되게 합니다.
                checkMorningWake(
                    db = db,
                    segments = usageSnapshot.foregroundSegments,
                    logicalDayStart = todayStart,
                    notificationsEnabled = settings?.isNotificationEnabled != false
                )

                // 15분 자유권 구간은 감점·가속 없이 처리합니다 (만료 후에도 정산이 끝날 때까지 전달).
                val freePassWindows = DailyGoalStore.freePassWindows(applicationContext, now)
                // 설치 후 첫 정산 전에 한 번만: 기기에 남은 지난 기록으로 첫 점수를 만듭니다.
                com.digitscore.app.data.InitialScoreSeeder.maybeSeed(applicationContext, db, now)
                val (cumulativeRecord, cumulativeDetail) = com.digitscore.app.data.CumulativeScoreStore.update(
                    db, now, cumulativeCoverageStart,
                    penaltyFreeWindows = freePassWindows)

                val displayContinuousMinutes = if (isCurrentlyInForeground) {
                    maxOf(cumulativeDetail.continuousUsageMinutes, realTimeContinuousMinutes)
                } else {
                    com.digitscore.app.notification.EdgeLightingOverlayManager.dismiss(applicationContext, "not in foreground")
                    0L
                }

                val rollingScoreDetail = cumulativeDetail.copy(
                    recentUsageMinutes = todayUsageSummary.totalScreenTimeMillis / 60_000L,
                    continuousUsageMinutes = displayContinuousMinutes,
                    flow = if (displayContinuousMinutes > 0L) com.digitscore.app.engine.ScoreFlow.USING else cumulativeDetail.flow
                )
                ScoreRepository.updateRollingScoreDetail(rollingScoreDetail)

                val previousSample = db.coreIndexSampleDao().getLatestBefore(now)
                val guidance = CoreIndexCoach.create(
                    detail = rollingScoreDetail,
                    previousScore = previousSample?.score,
                    sessions = recentSessions,
                    apps = todayUsageSummary.appsUsage,
                    rollingUnlockTimestamps = rollingUnlockTimestamps,
                    histories = db.scoreDao().getRecentCoreIndexHistories(14),
                    nowMillis = now,
                    preset = coreIndexPreset,
                    scoringConfig = scoringConfig,
                    cumulativeState = cumulativeRecord.checkpoint.state,
                    defenseLine = DailyGoalStore.getGoal(applicationContext)?.scoreTarget
                )
                ScoreRepository.updateCoreIndexGuidance(guidance)

                // 화면이 켜진 동안 1분마다 계산하되 DB에는 같은 5분 버킷을 갱신해
                // 하루 변화 그래프의 정밀도와 저장·배터리 비용을 함께 제한합니다.
                val sampleBucket = now - (now % CORE_INDEX_SAMPLE_BUCKET_MILLIS)
                db.coreIndexSampleDao().insertOrUpdate(
                    CoreIndexSampleEntity(
                        bucketStartTimestamp = sampleBucket,
                        timestampMillis = now,
                        dateString = cycleDate,
                        score = rollingScoreDetail.finalScore,
                        exactScore = rollingScoreDetail.exactScore,
                        rollingLoad = rollingScoreDetail.rollingLoad,
                        acuteLoad = rollingScoreDetail.acuteLoad,
                        presetId = coreIndexPreset.id,
                        scoreModelVersion = com.digitscore.app.engine.ScoreModel.CURRENT_STORED
                    )
                )
                com.digitscore.app.data.StatisticsStore.refresh(db, now)
                if (now - lastSamplePrunedAt >= SAMPLE_PRUNE_INTERVAL_MILLIS) {
                    db.foregroundUsageSessionDao().pruneBefore(now - DETAIL_RETENTION_MILLIS)
                    interactionDao.pruneBefore(now - INTERACTION_RETENTION_MILLIS)
                    db.notificationEventDao().pruneBefore(now - DETAIL_RETENTION_MILLIS)
                    db.coreIndexSampleDao().pruneBefore(now - DETAIL_RETENTION_MILLIS)
                    db.scoreDao().pruneBefore(java.time.Instant.ofEpochMilli(now)
                        .atZone(java.time.ZoneId.systemDefault()).toLocalDate().minusDays(364).toString())
                    lastSamplePrunedAt = now
                }

                // 데일리 맞춤 목표 (Daily Goal) 진행도 계산 및 80% 마일스톤 코칭
                var activeGoal: com.digitscore.app.model.DailyGoal? = null
                try {
                    val (ySummary, currentGoal) = com.digitscore.app.data.DailyGoalStore.generateOrGetGoal(
                        applicationContext, db, cycleDate
                    )
                    ScoreRepository.updateYesterdaySummary(ySummary)
                    ScoreRepository.updateYesterdayGoalResult(com.digitscore.app.data.DailyGoalStore.getYesterdayGoalResult(applicationContext))
                    ScoreRepository.updateRewardState(com.digitscore.app.data.DailyGoalStore.getRewardState(applicationContext))

                    // 덮어쓰기 복원 당일에는 복원 전 오늘 사용(백업 값)도 목표 진행에 더합니다.
                    val baselineRows = restoreBaseline?.rows.orEmpty()
                    val appMins = if (currentGoal.isAllManagedApps) {
                        val managedLevel = com.digitscore.app.model.AppCategoryType.DISTRACTING
                        // 저장된 등급 3이 관리(DISTRACTING) 등급입니다.
                        val baseMillis = baselineRows.filter {
                            com.digitscore.app.model.AppCategoryType.normalizeLevel(it.categoryLevel) >= managedLevel.level
                        }.sumOf { it.usageMillis }
                        ((todayAppsUsage.filter { it.categoryType.canonical == managedLevel }
                            .sumOf { it.usageTimeMillis } + baseMillis) / 60_000L).toInt()
                    } else {
                        val todayApp = currentGoal.targetPackageName?.let { pkg ->
                            todayAppsUsage.firstOrNull { it.packageName == pkg }
                        }
                        val baseMillis = currentGoal.targetPackageName?.let { pkg ->
                            baselineRows.filter { it.packageName == pkg }.sumOf { it.usageMillis }
                        } ?: 0L
                        (((todayApp?.usageTimeMillis ?: 0L) + baseMillis) / 60_000L).toInt()
                    }

                    val updatedGoal = currentGoal.copy(
                        currentScore = rollingScoreDetail.finalScore,
                        currentAppUsageMinutes = appMins,
                        currentUnlockCount = todayUnlockCount,
                        currentValue = when (currentGoal.type) {
                            com.digitscore.app.model.DailyGoalType.APP_USAGE_LIMIT -> appMins
                            com.digitscore.app.model.DailyGoalType.UNLOCK_LIMIT -> todayUnlockCount
                            com.digitscore.app.model.DailyGoalType.SCORE_DEFENSE -> rollingScoreDetail.finalScore
                        }
                    )


                    // 80% 마일스톤 도달 시 목표별 1회성 알림 코칭 (앱 사용량 / 잠금 해제 각각)
                    // 처음 시작한 직후에는 설치 전 오늘 사용이 한꺼번에 들어와 이미 넘은 것처럼 보이므로 알리지 않고
                    // 보낸 것으로만 표시합니다(첫 화면에서 상시 알림 옆에 목표 알림이 하나 더 뜨던 문제).
                    val quietStart = com.digitscore.app.data.UsageHistoryImporter.isJustStarted(applicationContext)
                    val notificationsOn = settings?.isNotificationEnabled != false && !quietStart
                    val isAppAt80 = currentGoal.targetPackageName != null && updatedGoal.appProgressRatio >= 0.8f
                    val isUnlockAt80 = updatedGoal.unlockProgressRatio >= 0.8f
                    val notifyApp80 = notificationsOn && isAppAt80 && !updatedGoal.notifiedMilestone80
                    val notifyUnlock80 = notificationsOn && isUnlockAt80 && !updatedGoal.notifiedUnlockMilestone80
                    if (notifyApp80 || notifyUnlock80) {
                        val iconStyle = StatusIconStyle.fromId(settings?.statusIconStyleId)
                        if (notifyApp80) {
                            ScoreNotificationManager.showGoalMilestoneNotification(
                                applicationContext, updatedGoal, iconStyle, forUnlock = false)
                        }
                        if (notifyUnlock80) {
                            ScoreNotificationManager.showGoalMilestoneNotification(
                                applicationContext, updatedGoal, iconStyle, forUnlock = true)
                        }
                    }

                    // 100% 한도 도달 시 선택 카드 알림 발송 (앱 사용량 목표, 하루 1회)
                    val isAppAt100 = currentGoal.targetPackageName != null && updatedGoal.appProgressRatio >= 1.0f
                    val notifyAppLimit100 = notificationsOn && isAppAt100 && !updatedGoal.notifiedLimitReached
                    if (notifyAppLimit100) {
                        ScoreNotificationManager.showGoalLimitReachedNotification(applicationContext, updatedGoal)
                    }

                    val finalGoal = updatedGoal.copy(
                        notifiedMilestone80 = updatedGoal.notifiedMilestone80 || notifyApp80 || (quietStart && isAppAt80),
                        notifiedUnlockMilestone80 = updatedGoal.notifiedUnlockMilestone80 || notifyUnlock80 || (quietStart && isUnlockAt80),
                        notifiedLimitReached = updatedGoal.notifiedLimitReached || notifyAppLimit100 || (quietStart && isAppAt100)
                    )
                    com.digitscore.app.data.DailyGoalStore.updateProgress(
                        applicationContext,
                        currentScore = finalGoal.currentScore,
                        currentAppMins = finalGoal.currentAppUsageMinutes,
                        currentUnlock = finalGoal.currentUnlockCount,
                        notifiedMilestone80 = if (finalGoal.notifiedMilestone80 && !updatedGoal.notifiedMilestone80) true else null,
                        notifiedUnlockMilestone80 = if (finalGoal.notifiedUnlockMilestone80 && !updatedGoal.notifiedUnlockMilestone80) true else null,
                        notifiedLimitReached = if (finalGoal.notifiedLimitReached && !updatedGoal.notifiedLimitReached) true else null
                    )
                    ScoreRepository.updateDailyGoal(finalGoal)
                    activeGoal = finalGoal
                } catch (e: Exception) {
                    android.util.Log.w("DigitsCoreGoal", "Failed to update daily goal progress", e)
                }

                // 주간 리포트 발송 검사 (매주 월요일 05:00 이후 첫 활성화 시점)
                checkAndSendWeeklyReport(db, now)

                // Glance는 이 프로세스의 Repository가 초기화된 뒤 실행될 수 있으므로 계산 결과를
                // 먼저 영구 snapshot으로 확정합니다. 표시값이 바뀌면 즉시, 그대로여도 5분마다
                // launcher에 재전송하여 OEM이 놓친 갱신을 복구합니다.
                val recentScoresCsv = try {
                    val pastSamples = db.coreIndexSampleDao().getSince(now - 24 * 3600_000L)
                    val pastScores = pastSamples.map { it.exactScore.toFloat() }
                    val sampled = if (pastScores.size <= 47) {
                        pastScores
                    } else {
                        val step = (pastScores.size - 1).toDouble() / 46.0
                        (0..46).map { i ->
                            val idx = kotlin.math.round(i * step).toInt().coerceIn(0, pastScores.size - 1)
                            pastScores[idx]
                        }
                    }
                    (sampled + rollingScoreDetail.exactScore.toFloat()).joinToString(",") {
                        String.format(java.util.Locale.US, "%.1f", it)
                    }
                } catch (e: Exception) {
                    String.format(java.util.Locale.US, "%.1f", rollingScoreDetail.exactScore.toFloat())
                }

                val widgetSnapshot = WidgetSnapshot(
                    score = rollingScoreDetail.finalScore,
                    screenMinutes = displayScoreDetail.totalScreenTimeMinutes,
                    managedMinutes = displayScoreDetail.distractingTimeMinutes,
                    unlockCount = finalUnlockCount,
                    flow = rollingScoreDetail.flow,
                    continuousUsageMinutes = rollingScoreDetail.continuousUsageMinutes,
                    recommendation = guidance.recommendation,
                    recoveryMinutes = guidance.recoveryMinutes,
                    recoveryTargetScore = guidance.recoveryTargetScore,
                    scoreTarget = activeGoal?.scoreTarget ?: 75,
                    targetAppName = activeGoal?.targetAppName ?: "",
                    targetAppUsageMinutes = activeGoal?.currentAppUsageMinutes ?: 0,
                    targetAppLimitMinutes = activeGoal?.appLimitMinutes ?: 30,
                    unlockLimitTarget = activeGoal?.unlockLimitTarget ?: 60,
                    recentScoresCsv = recentScoresCsv,
                    updatedAtMillis = now
                ).sanitized()
                val snapshotPersisted = WidgetSnapshotStore.write(
                    applicationContext,
                    widgetSnapshot
                )
                val displayedValuesChanged = !widgetSnapshot.hasSameDisplayedValues(
                    lastRenderedWidgetSnapshot
                )
                if (
                    snapshotPersisted &&
                    (displayedValuesChanged || now - lastWidgetUpdatedAt >= 5 * 60_000L)
                ) {
                    try {
                        com.digitscore.app.widget.DigitsWidgets.updateAll(applicationContext)
                        lastRenderedWidgetSnapshot = widgetSnapshot
                        lastWidgetUpdatedAt = now
                    } catch (error: Exception) {
                        // 런처 위젯 오류가 핵심 측정 및 알림 갱신을 중단하지 않게 합니다.
                        android.util.Log.w("DigitsCoreWidget", "Widget update request failed", error)
                    }
                }


                // 알림 갱신
                if (settings?.isNotificationEnabled != false) {
                    val notification = ScoreNotificationManager.buildScoreNotification(
                        applicationContext,
                        displayScoreDetail,
                        finalUnlockCount,
                        settings?.hideSensitiveNotificationOnLockScreen ?: true,
                        rollingScoreDetail,
                        StatusIconStyle.fromId(settings?.statusIconStyleId),
                        guidance,
                        activeGoal
                    )
                    // 단순 notify 갱신 대신 foreground 연결을 다시 확인해 OEM 재시작이나
                    // 일시적인 알림 제거 뒤에도 상태 아이콘이 복원되도록 합니다.
                    startForeground(ScoreNotificationManager.NOTIFICATION_ID, notification)
                    val isFreePass = com.digitscore.app.data.DailyGoalStore.isFreePassActive(applicationContext)
                    maybeShowRapidUsageNotification(
                        enabled = settings?.isRapidUsageAlertEnabled != false && !isFreePass,
                        config = rapidUsageAlertConfig,
                        currentScore = rollingScoreDetail.finalScore,
                        continuousUsageMinutes = rollingScoreDetail.continuousUsageMinutes,
                        sessions = recentSessions,
                        guidance = guidance,
                        now = now
                    )
                }

                // 화면 신호등 알림 (공부 초록불 / 관리앱 빨간불). 15분 자유권 사용 중에는 띄우지 않습니다.
                val freePassActive = DailyGoalStore.isFreePassActive(applicationContext)
                if (com.digitscore.app.BuildConfig.DEBUG) {
                    android.util.Log.d(
                        "DigitsCoreEdge",
                        "fg=$isCurrentlyInForeground active=${usageSnapshot.endingState.activePackage} " +
                            "lastSeg=${lastSeg?.effectivePackageName}/${lastSeg?.effectiveCategoryLevel} " +
                            "lastEndLag=${lastSeg?.let { collectionEnd - it.endTimeMillis }} " +
                            "managed=${"%.1f".format(chainedManagedMinutes)} study=${"%.1f".format(chainedStudyMinutes)} " +
                            "freePass=$freePassActive enabled=${com.digitscore.app.notification.EdgeLightingOverlayManager.isEnabled(applicationContext)} " +
                            "overlay=${android.provider.Settings.canDrawOverlays(applicationContext)}"
                    )
                }
                if (freePassActive) {
                    com.digitscore.app.notification.EdgeLightingOverlayManager.dismiss(applicationContext, "free pass")
                }
                if (isCurrentlyInForeground && !freePassActive &&
                    com.digitscore.app.notification.EdgeLightingOverlayManager.isEnabled(applicationContext) &&
                    android.provider.Settings.canDrawOverlays(applicationContext)
                ) {
                    val activePkg = usageSnapshot.endingState.activePackage?.ifBlank { null }
                        ?: lastSeg?.effectivePackageName?.ifBlank { lastSeg.packageName }
                        ?: ""
                    if (activePkg.isNotBlank()) {
                        // 점수 계산과 같은 기준: 사용자 지정 등급이 반영된 현재 구간의 실제 등급을 씁니다.
                        val edgeKind = lastSeg?.let {
                            com.digitscore.app.model.AppCategoryPolicy.edgeKindFor(
                                it.effectivePackageName.ifBlank { it.packageName },
                                it.effectiveCategoryLevel,
                                applicationContext
                            )
                        } ?: com.digitscore.app.model.AppCategoryPolicy.EdgeKind.NONE
                        val isStudy = edgeKind == com.digitscore.app.model.AppCategoryPolicy.EdgeKind.STUDY
                        val isManaged = edgeKind == com.digitscore.app.model.AppCategoryPolicy.EdgeKind.MANAGED

                        val rawAppName = todayAppsUsage.firstOrNull { it.packageName == activePkg }?.appName
                            ?: try {
                                val pm = packageManager
                                val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    pm.getApplicationInfo(activePkg, android.content.pm.PackageManager.ApplicationInfoFlags.of(0))
                                } else {
                                    @Suppress("DEPRECATION")
                                    pm.getApplicationInfo(activePkg, 0)
                                }
                                pm.getApplicationLabel(appInfo).toString()
                            } catch (_: Exception) {
                                activePkg.substringAfterLast('.')
                            }
                        val activeAppName = if (rawAppName.length > 10) rawAppName.take(9) + "…" else rawAppName

                        val timeRules = com.digitscore.app.data.TimeRuleStore.getRules(applicationContext)
                        val activeTimeRule = com.digitscore.app.engine.TimeRuleEngine.getActiveRule(timeRules, java.time.LocalDateTime.now())
                        val baseManagedTargetMins = com.digitscore.app.notification.EdgeLightingOverlayManager.getManagedTriggerMinutes(applicationContext)
                        val managedTargetMins = if (activeTimeRule != null) minOf(activeTimeRule.lightingMinutes, baseManagedTargetMins) else baseManagedTargetMins
                        val studyTargetMins = com.digitscore.app.notification.EdgeLightingOverlayManager.getStudyTriggerMinutes(applicationContext)

                        val effectiveManagedMinutes = if (isManaged) chainedManagedMinutes else 0.0
                        val effectiveStudyMinutes = if (isStudy) chainedStudyMinutes else 0.0

                        val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(applicationContext) == com.digitscore.app.i18n.AppLocale.ENGLISH

                        val isGoalAllManaged = activeGoal?.isAllManagedApps == true
                        val limitLookupPkg = if (isGoalAllManaged && isManaged) {
                            com.digitscore.app.model.DailyGoal.PACKAGE_ALL_MANAGED
                        } else {
                            activePkg
                        }

                        // 만료 후 해당 앱이 전면이 아니거나 날짜가 지난 스누즈 정리
                        com.digitscore.app.data.GoalLimitChoiceStore.pruneExpiredSnoozes(
                            context = applicationContext,
                            currentDateString = cycleDate,
                            activePackage = limitLookupPkg,
                            now = now
                        )

                        // 15min 더 연장 만료 후 계속 사용 시 화면 신호등 및 재발송 (하루 최대 3회)
                        val snoozeUntil = com.digitscore.app.data.GoalLimitChoiceStore.getMore15Snooze(
                            context = applicationContext,
                            dateString = cycleDate,
                            packageName = limitLookupPkg
                        )
                        if (snoozeUntil in 1..now) {
                            val resendCount = com.digitscore.app.data.GoalLimitChoiceStore.getMore15ResendCount(
                                applicationContext,
                                cycleDate,
                                limitLookupPkg
                            )
                            if (resendCount < 3) {
                                val displayAppName = if (limitLookupPkg == com.digitscore.app.model.DailyGoal.PACKAGE_ALL_MANAGED) {
                                    applicationContext.getString(R.string.goal_all_managed_apps)
                                } else {
                                    activeAppName
                                }
                                val label = if (isEn) "● $displayAppName · 15min extended limit reached" else "● $displayAppName · 15min 연장 한도 도달"
                                val level = com.digitscore.app.notification.EdgeLightLevel.next(
                                    previousLevel = if (lastEdgeWarningIsStudy == false) lastEdgeWarningLevel else 0,
                                    previousAt = lastEdgeWarningAtMillis,
                                    stretchStartedAt = chainStartedAt
                                )
                                com.digitscore.app.notification.EdgeLightingOverlayManager.showEdgeWarning(
                                    applicationContext,
                                    isStudyGreen = false,
                                    labelText = label,
                                    level = level
                                )
                                lastEdgeWarningLevel = level
                                lastEdgeWarningAtMillis = now
                                lastEdgeWarningPackage = activePkg
                                lastEdgeWarningIsStudy = false
                                activeGoal?.let { g ->
                                    ScoreNotificationManager.showGoalLimitReachedNotification(applicationContext, g, resendCount + 1)
                                }
                                com.digitscore.app.data.GoalLimitChoiceStore.incrementMore15ResendCount(
                                    applicationContext,
                                    cycleDate,
                                    limitLookupPkg
                                )
                            }
                            com.digitscore.app.data.GoalLimitChoiceStore.clearMore15Snooze(
                                applicationContext,
                                cycleDate,
                                limitLookupPkg
                            )
                        }

                        if (isStudy && effectiveStudyMinutes >= studyTargetMins) {
                            val repeatIntervalMins = (studyTargetMins / 2).coerceAtLeast(1)
                            val cooldownMillis = repeatIntervalMins * 60_000L
                            // 재경고 간격은 앱이 아니라 경고 종류(공부/관리) 단위로 적용합니다.
                            val isSameWarningTarget = lastEdgeWarningIsStudy == true
                            val canTrigger = !isSameWarningTarget || (now - lastEdgeWarningAtMillis) >= cooldownMillis
                            if (canTrigger) {
                                val level = com.digitscore.app.notification.EdgeLightLevel.next(
                                    previousLevel = if (isSameWarningTarget) lastEdgeWarningLevel else 0,
                                    previousAt = lastEdgeWarningAtMillis,
                                    stretchStartedAt = chainStartedAt
                                )
                                val displayMins = maxOf(studyTargetMins, effectiveStudyMinutes.toInt())
                                val label = if (isEn) "● $activeAppName · ${displayMins}min focus · Rest eyes" else "● $activeAppName · ${displayMins}min 집중 · 휴식 권장"
                                com.digitscore.app.notification.EdgeLightingOverlayManager.showEdgeWarning(
                                    applicationContext,
                                    isStudyGreen = true,
                                    labelText = label,
                                    level = level
                                )
                                lastEdgeWarningLevel = level
                                lastEdgeWarningAtMillis = now
                                lastEdgeWarningPackage = activePkg
                                lastEdgeWarningIsStudy = true
                            }
                        } else if (isManaged && effectiveManagedMinutes >= managedTargetMins) {
                            val isStopToday = com.digitscore.app.data.GoalLimitChoiceStore.isStopTodayActive(applicationContext, cycleDate, limitLookupPkg)
                            val repeatIntervalMins = if (isStopToday) 5 else (managedTargetMins / 2).coerceAtLeast(1)
                            val cooldownMillis = repeatIntervalMins * 60_000L
                            val isSameWarningTarget = lastEdgeWarningIsStudy == false
                            val canTrigger = !isSameWarningTarget || (now - lastEdgeWarningAtMillis) >= cooldownMillis
                            if (canTrigger) {
                                val level = com.digitscore.app.notification.EdgeLightLevel.next(
                                    previousLevel = if (isSameWarningTarget) lastEdgeWarningLevel else 0,
                                    previousAt = lastEdgeWarningAtMillis,
                                    stretchStartedAt = chainStartedAt
                                )
                                val displayMins = maxOf(managedTargetMins, effectiveManagedMinutes.toInt())
                                val isDominantApp = currentAppChainMinutes >= managedTargetMins * 0.5
                                val appTitle = if (isDominantApp) activeAppName else if (isEn) "Managed apps" else "관리앱 합산"
                                val rulePrefix = if (activeTimeRule != null) "[${activeTimeRule.displayName(isEn)}] " else ""
                                val label = if (isEn) "● $rulePrefix$appTitle · ${displayMins}min in a row" else "● $rulePrefix$appTitle · ${displayMins}min 연속"
                                com.digitscore.app.notification.EdgeLightingOverlayManager.showEdgeWarning(
                                    applicationContext,
                                    isStudyGreen = false,
                                    labelText = label,
                                    level = level
                                )
                                lastEdgeWarningLevel = level
                                lastEdgeWarningAtMillis = now
                                lastEdgeWarningPackage = activePkg
                                lastEdgeWarningIsStudy = false
                            }
                        }
                    }
                }

                // DB 일일 히스토리 업데이트
                db.scoreDao().insertOrUpdateScoreHistory(
                    DailyScoreHistoryEntity(
                        dateString = cycleDate,
                        finalScore = rollingScoreDetail.finalScore,
                        totalScreenTimeMinutes = dailyScoreDetail.totalScreenTimeMinutes,
                        distractingTimeMinutes = dailyScoreDetail.distractingTimeMinutes,
                        productiveTimeMinutes = dailyScoreDetail.productiveTimeMinutes,
                        idleMinutes = realIdleMinutes,
                        unlockCount = finalUnlockCount,
                        scoreModelVersion = com.digitscore.app.engine.ScoreModel.CURRENT_STORED,
                        coreIndexPresetId = coreIndexPreset.id
                    )
                )

                // 화면이 꺼진 상태에서만 하루 최대 1회 점수 구간(녹/황/주/적)에 맞춰 런처 아이콘을 전환합니다.
                if (!isScreenInteractive()) {
                    com.digitscore.app.notification.LauncherIconManager.maybeUpdateOnScreenOff(
                        context = applicationContext,
                        score = rollingScoreDetail.finalScore,
                        logicalDateString = cycleDate
                    )
                }

                // 조회뿐 아니라 DB·점수·알림·위젯까지 이번 측정 주기의 CPU 비용을 포함합니다.
                updateMeasurementDiagnostics(
                    snapshot = usageSnapshot,
                    todayUnlocks = finalUnlockCount,
                    rollingUnlocks = rollingUnlockCount,
                    cycleCpuMillis = (Process.getElapsedCpuTime() - cycleCpuStartedAt).coerceAtLeast(0L),
                    now = now
                )
            }
        }
    }

    private suspend fun maybeShowRapidUsageNotification(
        enabled: Boolean,
        config: RapidUsageAlertConfig,
        currentScore: Int,
        continuousUsageMinutes: Long,
        sessions: List<RollingUsageSession>,
        guidance: com.digitscore.app.engine.CoreIndexGuidance,
        now: Long
    ) {
        if (!enabled) return
        val sanitizedConfig = config.sanitized()
        val windowStart = now - sanitizedConfig.windowMinutes * 60_000L
        val sampleToleranceMillis = CORE_INDEX_SAMPLE_BUCKET_MILLIS + 2 * 60_000L
        val baseline = DigitsDatabase.getInstance(applicationContext)
            .coreIndexSampleDao()
            .getClosestTo(
                targetMillis = windowStart,
                rangeStartMillis = windowStart - sampleToleranceMillis,
                // 관찰 시간보다 짧은 구간을 점수 하락으로 오인하지 않도록
                // 목표 시각 이후의 표본은 기준점으로 사용하지 않습니다.
                rangeEndMillis = windowStart
            )
        val windowUsageMillis = sessions.sumOf { session ->
            (minOf(session.endTimeMillis, now) - maxOf(session.startTimeMillis, windowStart))
                .coerceAtLeast(0L)
        }
        val alert = RapidUsageAlertDetector.evaluate(
            config = sanitizedConfig,
            observation = RapidUsageObservation(
                currentScore = currentScore,
                baselineScore = baseline?.score,
                windowUsageMinutes = (windowUsageMillis / 60_000L).toInt(),
                continuousUsageMinutes = continuousUsageMinutes.toInt()
            )
        ) ?: return
        val lastAlertAt = trackingPreferences.getLong("last_rapid_usage_alert_at", 0L)
        if (now - lastAlertAt < sanitizedConfig.cooldownMinutes * 60_000L) return
        val iconStyle = StatusIconStyle.fromId(
            DigitsDatabase.getInstance(applicationContext).settingsDao().getSettings()?.statusIconStyleId
        )
        ScoreNotificationManager.showRapidUsageNotification(
            context = applicationContext,
            score = currentScore,
            config = sanitizedConfig,
            alert = alert,
            recoveryMinutes = guidance.recoveryMinutes,
            statusIconStyle = iconStyle
        )
        trackingPreferences.edit().putLong("last_rapid_usage_alert_at", now).apply()

    }

    private fun updateMeasurementDiagnostics(
        snapshot: TodayUsageSnapshot,
        todayUnlocks: Int,
        rollingUnlocks: Int,
        cycleCpuMillis: Long,
        now: Long
    ) {
        val metricsDate = trackingPreferences.getString("metrics_date", null)
        if (metricsDate != currentDateString) {
            trackingPreferences.edit()
                .putString("metrics_date", currentDateString)
                .putInt("metrics_cycles", 0)
                .putLong("metrics_query_ms", 0L)
                .putLong("metrics_cpu_ms", 0L)
                .apply()
        }
        val cycles = trackingPreferences.getInt("metrics_cycles", 0) + 1
        val queryTotal = trackingPreferences.getLong("metrics_query_ms", 0L) + snapshot.queryDurationMillis
        val cpuTotal = trackingPreferences.getLong("metrics_cpu_ms", 0L) + cycleCpuMillis
        trackingPreferences.edit()
            .putInt("metrics_cycles", cycles)
            .putLong("metrics_query_ms", queryTotal)
            .putLong("metrics_cpu_ms", cpuTotal)
            .apply()

        val coverage = snapshot.observableUnlockedMillis.takeIf { it > 0L }?.let {
            ((snapshot.assignedUsageMillis * 100.0) / it).toInt().coerceIn(0, 100)
        }
        ScoreRepository.updateMeasurementDiagnostics(
            MeasurementDiagnostics(
                isIncremental = snapshot.incremental,
                lastQueryWindowMillis = snapshot.queryWindowMillis,
                lastQueryDurationMillis = snapshot.queryDurationMillis,
                lastCycleCpuMillis = cycleCpuMillis,
                queriedEventCount = snapshot.queriedEventCount,
                foregroundCoveragePercent = coverage,
                todayUnlockCount = todayUnlocks,
                rolling24HourUnlockCount = rollingUnlocks,
                cyclesToday = cycles,
                totalQueryDurationTodayMillis = queryTotal,
                totalCpuTodayMillis = cpuTotal,
                updatedAtMillis = now
            )
        )
    }

    private fun getAppHistoryCutoffDateString(retentionDays: Int): String {
        val safeDays = retentionDays.coerceIn(30, 365)
        val calendar = Calendar.getInstance().apply {
            if (get(Calendar.HOUR_OF_DAY) < 5) {
                add(Calendar.DAY_OF_YEAR, -1)
            }
            add(Calendar.DAY_OF_YEAR, -(safeDays - 1))
        }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(calendar.time)
    }

    private fun checkAndSendWeeklyReport(db: DigitsDatabase, now: Long) {
        val todayDate = DailyGoalStore.getLogicalDateString()
        val localDate = runCatching { java.time.LocalDate.parse(todayDate) }.getOrNull() ?: return
        if (localDate.dayOfWeek != java.time.DayOfWeek.MONDAY) return
        if (!ScoreNotificationManager.isWeeklyReportNotificationEnabled(applicationContext)) return

        val yearWeek = "${localDate.year}-W${java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR.getFrom(localDate)}"
        val lastSentWeek = trackingPreferences.getString("last_sent_weekly_report_week", null)
        if (lastSentWeek == yearWeek) return

        serviceScope.launch(Dispatchers.IO) {
            val range = com.digitscore.app.data.WeeklyReportCalculator.getLastWeekRange(localDate)
            val histories = db.scoreDao().getRecentCoreIndexHistories(21).associateBy { it.dateString }
            val (priorMon, _) = com.digitscore.app.data.WeeklyReportCalculator.getPriorWeekRange(range.first)
            val dailyApps = db.dailyAppUsageDao().getRange(priorMon.toString(), range.second.toString())
            val rewardState = DailyGoalStore.getRewardState(applicationContext)
            val dailyGoalRecords = DailyGoalStore.getDailyGoalDayRecords(applicationContext)
            val (more15, stopToday) = com.digitscore.app.data.GoalLimitChoiceStore.getCountsForRange(
                applicationContext,
                range.first,
                range.second
            )

            val report = com.digitscore.app.data.WeeklyReportCalculator.calculate(
                lastWeekRange = range,
                histories = histories,
                dailyAppUsage = dailyApps,
                dailyGoalRecords = dailyGoalRecords,
                rewardState = rewardState,
                more15MinCount = more15,
                stopForTodayCount = stopToday
            )

            if (report.hasData) {
                ScoreNotificationManager.showWeeklyReportNotification(applicationContext, report)
            }
            // 데이터가 없는 주도 처리 완료로 남겨 월요일 내내 매 주기 다시 조회하지 않게 합니다.
            trackingPreferences.edit().putString("last_sent_weekly_report_week", yearWeek).apply()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_REFRESH_NOTIFICATION) {
            recalculateAndNotify()
            return START_STICKY
        }
        if (intent?.action == ACTION_STOP_TRACKING) {
            trackingPreferences.edit().putBoolean("cumulative_tracking_paused", true).apply()
            serviceScope.launch(Dispatchers.IO) {
                val dao = DigitsDatabase.getInstance(applicationContext).settingsDao()
                val settings = dao.getSettings()
                if (settings != null) {
                    dao.insertOrUpdateSettings(settings.copy(isTrackingEnabled = false))
                }
                withContext(Dispatchers.Main) {
                    stopSelf()
                }
            }
            return START_NOT_STICKY
        }
        recalculateAndNotify()
        return START_STICKY
    }

    override fun onDestroy() {
        com.digitscore.app.notification.EdgeLightingOverlayManager.dismiss(applicationContext, "service destroyed")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        super.onDestroy()
        ScoreRepository.setServiceRunning(false)
        serviceScope.cancel()
        trackingJob?.cancel()
        screenEventReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (e: Exception) {
                // ignore
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
