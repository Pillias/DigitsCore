package com.digitscore.app.data.backup

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.digitscore.app.data.DigitsDatabase
import com.digitscore.app.data.entity.AppWeightEntity
import com.digitscore.app.data.entity.DailyAppUsageEntity
import com.digitscore.app.data.entity.DailyScoreHistoryEntity
import com.digitscore.app.data.entity.DailyUsageCoverageEntity
import com.digitscore.app.data.entity.UserSettingsEntity
import com.digitscore.app.data.entity.ForegroundUsageSessionEntity
import com.digitscore.app.data.entity.CoreIndexSampleEntity
import com.digitscore.app.model.AppCategoryType
import com.digitscore.app.model.CoreIndexPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DataBackupManager {

    private const val BACKUP_SCHEMA_VERSION = 11
    private const val MAX_BACKUP_BYTES = 64 * 1024 * 1024
    private val DATE_PATTERN = Regex("\\d{4}-\\d{2}-\\d{2}")
    private const val BACKUP_CACHE_MAX_AGE_MILLIS = 24 * 60 * 60 * 1_000L

    private fun categoryLevelFromBackup(level: Int, backupVersion: Int): Int =
        if (backupVersion <= 6) AppCategoryType.fromLegacyLevel(level)
        else AppCategoryType.normalizeLevel(level)

    private fun coreIndexPresetIdFromBackup(settings: JSONObject): String {
        val migratedLegacyId = when (settings.optString("selectedPresetModeId", "balanced")) {
            "study", "worker" -> CoreIndexPreset.FOCUS.id
            "eye_health" -> CoreIndexPreset.SCREEN_REST.id
            "kids" -> CoreIndexPreset.FAMILY.id
            else -> CoreIndexPreset.BALANCED.id
        }
        return CoreIndexPreset.fromId(
            settings.optString("selectedCoreIndexPresetId", migratedLegacyId)
        ).id
    }

    /**
     * DB의 모든 데이터(점수 히스토리, 설정, 앱 분류 가중치)를 JSON 문자열로 직렬화합니다.
     */
    suspend fun exportToJson(context: Context): String = withContext(Dispatchers.IO) {
        val db = DigitsDatabase.getInstance(context)
        // The checkpoint and attribution archive must describe the same scoring cursor.
        val dbJsonString = db.withTransaction { exportDatabase(db) }
        val rootJson = JSONObject(dbJsonString)

        // 1. edgeLightingPrefs
        val edgeObj = JSONObject().apply {
            put("enabled", com.digitscore.app.notification.EdgeLightingOverlayManager.isEnabled(context))
            put("managedTriggerMinutes", com.digitscore.app.notification.EdgeLightingOverlayManager.getManagedTriggerMinutes(context))
            put("studyTriggerMinutes", com.digitscore.app.notification.EdgeLightingOverlayManager.getStudyTriggerMinutes(context))
        }
        rootJson.put("edgeLightingPrefs", edgeObj)

        // 2. customStudyPrefs
        val customObj = JSONObject().apply {
            val customStudyArray = JSONArray()
            com.digitscore.app.model.AppCategoryPolicy.getCustomStudyPackages(context).forEach { customStudyArray.put(it) }
            put("customStudyPackages", customStudyArray)

            val excludedStudyArray = JSONArray()
            com.digitscore.app.model.AppCategoryPolicy.getExcludedStudyPackages(context).forEach { excludedStudyArray.put(it) }
            put("excludedStudyPackages", excludedStudyArray)
        }
        rootJson.put("customStudyPrefs", customObj)

        // 3. goalRewardState
        val rewardState = com.digitscore.app.data.DailyGoalStore.getRewardState(context)
        val rewardObj = JSONObject().apply {
            put("currentStreak", rewardState.currentStreak)
            put("perfectStamps", rewardState.perfectStamps)
            put("availableFreePasses", rewardState.streakShields)
            put("salamanderStage", rewardState.salamanderStage)
            put("bestStreak", rewardState.bestStreak)
        }
        rootJson.put("goalRewardState", rewardObj)

        // 4. DB 밖 사용자 기록: 시간 규칙, 평일/주말 목표, 목표 결과, 내 기록, 목표 초과 선택
        rootJson.put("userPrefs", PrefsBackup.export(context))

        rootJson.toString()
    }

    internal suspend fun exportDatabase(db: DigitsDatabase): String {
        val histories = db.scoreDao().getAllScoreHistories().firstOrNull() ?: emptyList()
        val settings = db.settingsDao().getSettings()
        val appWeights = db.appDao().getAllAppWeights().firstOrNull() ?: emptyList()
        val dailyAppUsage = db.dailyAppUsageDao().getAll()
        val dailyCoverage = db.dailyAppUsageDao().getAllCoverage()
        val detailedSessions = db.foregroundUsageSessionDao().getAll()
        val coreIndexSamples = db.coreIndexSampleDao().getAll()

        val rootJson = JSONObject()
        rootJson.put("version", BACKUP_SCHEMA_VERSION)
        db.cumulativeScoreStateDao().get()?.let {
            rootJson.put("cumulativeScoreState", JSONObject(it.payload))
        }
        rootJson.put("exportDate", SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date()))

        // 1. 점수 히스토리
        val historiesArray = JSONArray()
        for (h in histories) {
            val hObj = JSONObject().apply {
                put("dateString", h.dateString)
                put("finalScore", h.finalScore)
                put("totalScreenTimeMinutes", h.totalScreenTimeMinutes)
                put("distractingTimeMinutes", h.distractingTimeMinutes)
                put("productiveTimeMinutes", h.productiveTimeMinutes)
                put("idleMinutes", h.idleMinutes)
                put("unlockCount", h.unlockCount)
                put("scoreModelVersion", h.scoreModelVersion)
                put("coreIndexPresetId", h.coreIndexPresetId)
                put("lastUpdatedTimestamp", h.lastUpdatedTimestamp)
            }
            historiesArray.put(hObj)
        }
        rootJson.put("scoreHistories", historiesArray)

        // 2. 사용자 설정
        if (settings != null) {
            val sObj = JSONObject().apply {
                put("selectedPresetModeId", settings.selectedPresetModeId)
                put("selectedCoreIndexPresetId", settings.selectedCoreIndexPresetId)
                put("minimumScoreDefenseLine", settings.minimumScoreDefenseLine)
                put("targetUnlockCount", settings.targetUnlockCount)
                put("distractingWeightPerMinute", settings.distractingWeightPerMinute.toDouble())
                put("productiveBonusPerMinute", settings.productiveBonusPerMinute.toDouble())
                put("idleBonusPer10Minutes", settings.idleBonusPer10Minutes.toDouble())
                put("maxIdleBonus", settings.maxIdleBonus.toDouble())
                put("maxProductiveBonus", settings.maxProductiveBonus.toDouble())
                put("unlockPenaltyPerCount", settings.unlockPenaltyPerCount.toDouble())
                put("lateNightMultiplier", settings.lateNightMultiplier.toDouble())
                put("isLogAccelerationEnabled", settings.isLogAccelerationEnabled)
                put("logAccelerationThresholdMinutes", settings.logAccelerationThresholdMinutes.toDouble())
                put("logAccelerationScaleMinutes", settings.logAccelerationScaleMinutes.toDouble())
                put("isYesterdayPenaltyEnabled", settings.isYesterdayPenaltyEnabled)
                put("yesterdayPenaltyTriggerScore", settings.yesterdayPenaltyTriggerScore)
                put("yesterdayPenaltyRate", settings.yesterdayPenaltyRate.toDouble())
                put("maxYesterdayPenalty", settings.maxYesterdayPenalty.toDouble())
                put("isTrackingEnabled", settings.isTrackingEnabled)
                put("isNotificationEnabled", settings.isNotificationEnabled)
                put("appHistoryRetentionDays", settings.appHistoryRetentionDays)
                put("hideSensitiveNotificationOnLockScreen", settings.hideSensitiveNotificationOnLockScreen)
                put("statusIconStyleId", settings.statusIconStyleId)
                put("widgetBackgroundStyleId", settings.widgetBackgroundStyleId)
                put("isRapidUsageAlertEnabled", settings.isRapidUsageAlertEnabled)
                put("usePresetRapidAlertDefaults", settings.usePresetRapidAlertDefaults)
                put("rapidAlertWindowMinutes", settings.rapidAlertWindowMinutes)
                put("rapidAlertScoreDrop", settings.rapidAlertScoreDrop)
                put("rapidAlertUsageMinutes", settings.rapidAlertUsageMinutes)
                put("rapidAlertContinuousMinutes", settings.rapidAlertContinuousMinutes)
                put("rapidAlertCooldownMinutes", settings.rapidAlertCooldownMinutes)
                put("usePresetScoringDefaults", settings.usePresetScoringDefaults)
                put("customContinuousStartMinutes", settings.customContinuousStartMinutes)
                put("customLateNightTier1StartHour", settings.customLateNightTier1StartHour)
                put("customLateNightTier1EndHour", settings.customLateNightTier1EndHour)
                put("customLateNightTier1Multiplier", settings.customLateNightTier1Multiplier.toDouble())
                put("customLateNightTier2StartHour", settings.customLateNightTier2StartHour)
                put("customLateNightTier2EndHour", settings.customLateNightTier2EndHour)
                put("customLateNightTier2Multiplier", settings.customLateNightTier2Multiplier.toDouble())
                put("customIsSleepFreezeEnabled", settings.customIsSleepFreezeEnabled)
                put("customSleepThresholdMinutes", settings.customSleepThresholdMinutes)
                put("customTargetUnlockCount", settings.customTargetUnlockCount)
            }
            rootJson.put("settings", sObj)
        }

        // 3. 앱 가중치 분류
        val appsArray = JSONArray()
        for (app in appWeights) {
            val aObj = JSONObject().apply {
                put("packageName", app.packageName)
                put("appName", app.appName)
                put("categoryType", app.categoryType.canonical.name)
                put("isUserModified", app.isUserModified)
            }
            appsArray.put(aObj)
        }
        rootJson.put("appWeights", appsArray)

        // 4. 최대 365일 앱별 자체 집계와 측정일 표식
        val dailyAppsArray = JSONArray()
        for (record in dailyAppUsage) {
            dailyAppsArray.put(JSONObject().apply {
                put("dateString", record.dateString)
                put("packageName", record.packageName)
                put("appName", record.appName)
                put("usageMillis", record.usageMillis)
                put("sessionCount", record.sessionCount)
                put("shortSessionCount", record.shortSessionCount)
                put("longestSessionMillis", record.longestSessionMillis)
                put("lateNightUsageMillis", record.lateNightUsageMillis)
                put("categoryLevel", record.categoryLevel)
                put("lastUpdatedTimestamp", record.lastUpdatedTimestamp)
            })
        }
        rootJson.put("dailyAppUsage", dailyAppsArray)

        val appInteractions = db.appDailyInteractionDao().getAll()
        val interactionsArray = JSONArray()
        for (item in appInteractions) {
            interactionsArray.put(JSONObject().apply {
                put("dateString", item.dateString)
                put("packageName", item.packageName)
                put("firstAfterUnlockCount", item.firstAfterUnlockCount)
                put("firstAfterUnlockQuickCount", item.firstAfterUnlockQuickCount)
                put("notificationCount", item.notificationCount)
                put("notificationUnlockCount", item.notificationUnlockCount)
                put("notificationUnlockQuickCount", item.notificationUnlockQuickCount)
                put("lastUpdatedTimestamp", item.lastUpdatedTimestamp)
            })
        }
        rootJson.put("appDailyInteractions", interactionsArray)

        val coverageArray = JSONArray()
        for (coverage in dailyCoverage) {
            coverageArray.put(JSONObject().apply {
                put("dateString", coverage.dateString)
                put("isComplete", coverage.isComplete)
                put("lastUpdatedTimestamp", coverage.lastUpdatedTimestamp)
            })
        }
        rootJson.put("dailyUsageCoverage", coverageArray)

        // 5. 최근 30일 상세 세션. 암호화 백업을 만들면 내보낸 시점의 상세 기록도 보존됩니다.
        val sessionsArray = JSONArray()
        for (session in detailedSessions) {
            sessionsArray.put(JSONObject().apply {
                put("packageName", session.packageName)
                put("startTimeMillis", session.startTimeMillis)
                put("endTimeMillis", session.endTimeMillis)
                put("dateString", session.dateString)
                put("appName", session.appName)
                put("categoryLevel", session.categoryLevel)
                put("effectivePackageName", session.effectivePackageName)
                put("effectiveCategoryLevel", session.effectiveCategoryLevel)
                put("concurrentAppCount", session.concurrentAppCount)
                put("sessionStartTimeMillis", session.sessionStartTimeMillis)
                put("isLateNight", session.isLateNight)
                put("lastUpdatedTimestamp", session.lastUpdatedTimestamp)
            })
        }
        rootJson.put("foregroundUsageSessions", sessionsArray)

        // 6. 최근 30일 5분 단위 코어 지수 변화 표본
        val samplesArray = JSONArray()
        for (sample in coreIndexSamples) {
            samplesArray.put(JSONObject().apply {
                put("bucketStartTimestamp", sample.bucketStartTimestamp)
                put("timestampMillis", sample.timestampMillis)
                put("dateString", sample.dateString)
                put("score", sample.score)
                put("exactScore", sample.exactScore)
                put("rollingLoad", sample.rollingLoad)
                put("acuteLoad", sample.acuteLoad)
                put("presetId", sample.presetId)
                put("scoreModelVersion", sample.scoreModelVersion)
            })
        }
        rootJson.put("coreIndexSamples", samplesArray)
        rootJson.put("hourlyStatistics", StatisticsBackup.export(db))

        // 7. 최근 48시간 잠금 해제 및 상호작용 이벤트
        val now = System.currentTimeMillis()
        val interactionEvents = db.deviceInteractionEventDao().getBetween(now - 48 * 3_600_000L, now)
        val interactionArray = JSONArray()
        for (event in interactionEvents) {
            interactionArray.put(JSONObject().apply {
                put("timestampMillis", event.timestampMillis)
                put("eventType", event.eventType)
            })
        }
        rootJson.put("deviceInteractionEvents", interactionArray)

        // 8. 최근 30일 알림 기록(앱·시각·알림 종류만, 내용 없음)
        val notificationArray = JSONArray()
        for (event in db.notificationEventDao().getAll()) {
            notificationArray.put(JSONObject().apply {
                put("packageName", event.packageName)
                put("postedAt", event.postedAt)
                put("source", event.source)
                event.keyHash?.let { put("keyHash", it) }
                event.channelId?.let { put("channelId", it) }
                event.removedAt?.let { put("removedAt", it) }
                event.removalReason?.let { put("removalReason", it) }
            })
        }
        rootJson.put("notificationEvents", notificationArray)

        return rootJson.toString().also {
            require(it.toByteArray(Charsets.UTF_8).size <= MAX_BACKUP_BYTES - 1024) { "Backup file is too large" }
        }
    }

    suspend fun exportEncrypted(context: Context, password: CharArray): ByteArray = withContext(Dispatchers.IO) {
        val json = exportToJson(context)
        BackupCrypto.encrypt(json.toByteArray(Charsets.UTF_8), password)
    }

    suspend fun importBackup(
        context: Context,
        bytes: ByteArray,
        password: CharArray?,
        mode: RestoreMode = RestoreMode.OVERWRITE
    ): Boolean = withContext(Dispatchers.IO) {
        val jsonBytes = if (BackupCrypto.isEncryptedBackup(bytes)) {
            BackupCrypto.decrypt(bytes, password ?: charArrayOf())
        } else {
            bytes
        }
        require(jsonBytes.size <= MAX_BACKUP_BYTES) { "Backup file is too large" }
        importFromJson(context, jsonBytes.toString(Charsets.UTF_8), mode)
    }

    /**
     * JSON 문자열을 파싱하여 DB에 복원합니다.
     */
    suspend fun importFromJson(
        context: Context,
        jsonString: String,
        mode: RestoreMode = RestoreMode.MERGE,
        // 시험에서 기기 DB 대신 메모리 DB를 넘길 수 있게 합니다.
        database: DigitsDatabase? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val overwrite = mode == RestoreMode.OVERWRITE
        // 덮어쓰기는 추적 서비스를 잠시 멈춰, 복원 중에 이 기기 기록이 다시 쓰이지 않게 합니다.
        val wasTracking = overwrite && com.digitscore.app.data.ScoreRepository.isServiceRunning.value
        if (overwrite) com.digitscore.app.service.TrackerForegroundService.stop(context)
        val restoredAt = System.currentTimeMillis()
        val result = try {
            require(jsonString.toByteArray(Charsets.UTF_8).size <= MAX_BACKUP_BYTES) {
                "Backup file is too large"
            }
            val db = database ?: DigitsDatabase.getInstance(context)
            val rootJson = JSONObject(jsonString)
            val backupVersion = rootJson.optInt("version", -1)
            require(backupVersion in 1..BACKUP_SCHEMA_VERSION) {
                "Unsupported backup schema version"
            }

            db.withTransaction {
            if (overwrite) {
                // 백업 우선: 이 기기의 사용 기록을 비우고 백업 기록으로 바꿉니다(같은 트랜잭션이라 실패하면 원래대로 남음).
                db.dailyAppUsageDao().deleteAllHistory()
                db.appDailyInteractionDao().deleteAll()
                db.foregroundUsageSessionDao().deleteAll()
                db.coreIndexSampleDao().deleteAll()
                db.cumulativeScoreStateDao().deleteAll()
                db.statisticsDao().deleteUsage()
                db.statisticsDao().deleteScores()
                db.statisticsDao().deleteImpacts()
                db.statisticsDao().deleteState()
                db.deviceInteractionEventDao().deleteAll()
                db.notificationEventDao().deleteAll()
                db.scoreDao().deleteAllScoreHistories()
            }
            rootJson.optJSONObject("hourlyStatistics")?.let {
                StatisticsBackup.restore(db, it, System.currentTimeMillis())
            }
            // An older backup cannot reconstruct momentum/burden from a displayed score.
            // Leave an existing checkpoint intact; on a new install the engine migrates once.
            rootJson.optJSONObject("cumulativeScoreState")?.let { json ->
                val restored = com.digitscore.app.data.CumulativeRecord.decode(json.toString())
                val now = System.currentTimeMillis()
                require(restored.checkpoint.timestamp <= now + 60_000L) { "Future score checkpoint" }
                val current = db.cumulativeScoreStateDao().get()?.let {
                    com.digitscore.app.data.CumulativeRecord.decode(it.payload)
                }
                if (overwrite || current == null || restored.checkpoint.timestamp > current.checkpoint.timestamp) {
                    // Offline time between export and import is unknown, not a recovery interval.
                    db.cumulativeScoreStateDao().put(com.digitscore.app.data.entity.CumulativeScoreStateEntity(
                        payload = restored.copy(checkpoint = restored.checkpoint.copy(
                            timestamp = now - now % 60_000L)).encode()))
                }
            }

            // 1. 점수 히스토리 복원
            if (rootJson.has("scoreHistories")) {
                val historiesArray = rootJson.getJSONArray("scoreHistories")
                require(historiesArray.length() <= 3660) { "Too many history records" }
                for (i in 0 until historiesArray.length()) {
                    val hObj = historiesArray.getJSONObject(i)
                    val dateString = hObj.getString("dateString")
                    require(DATE_PATTERN.matches(dateString)) { "Invalid history date" }
                    val history = DailyScoreHistoryEntity(
                        dateString = dateString,
                        finalScore = hObj.getInt("finalScore").coerceIn(0, 100),
                        totalScreenTimeMinutes = hObj.getLong("totalScreenTimeMinutes").coerceIn(0L, 1_440L),
                        distractingTimeMinutes = hObj.getLong("distractingTimeMinutes").coerceIn(0L, 1_440L),
                        productiveTimeMinutes = hObj.getLong("productiveTimeMinutes").coerceIn(0L, 1_440L),
                        idleMinutes = hObj.getLong("idleMinutes").coerceIn(0L, 1_440L),
                        unlockCount = hObj.getInt("unlockCount").coerceIn(0, 10_000),
                        // 이후 모델 번호가 올라가도 복원 시 잘리지 않게 현재 번호를 상한으로 씁니다.
                        scoreModelVersion = hObj.optInt("scoreModelVersion", 1)
                            .coerceIn(1, com.digitscore.app.engine.ScoreModel.CURRENT_STORED),
                        coreIndexPresetId = CoreIndexPreset.fromId(
                            hObj.optString("coreIndexPresetId", CoreIndexPreset.BALANCED.id)
                        ).id,
                        lastUpdatedTimestamp = hObj.optLong("lastUpdatedTimestamp", System.currentTimeMillis())
                    )
                    db.scoreDao().insertOrUpdateScoreHistory(history)
                }
            }

            // 2. 사용자 설정 복원
            if (rootJson.has("settings")) {
                val sObj = rootJson.getJSONObject("settings")
                // 추적 켜짐/꺼짐은 기기마다 다릅니다. 이 기기 값이 있으면 백업 값으로 덮지 않습니다.
                // (추적을 꺼 둔 기기의 백업을 새 기기에 복원하면 새 기기 추적이 조용히 꺼지던 문제)
                val deviceTrackingEnabled = db.settingsDao().getSettings()?.isTrackingEnabled
                val rapidAlertWindowMinutes = sObj.optInt("rapidAlertWindowMinutes", 30)
                    .coerceIn(15, 60)
                val settings = UserSettingsEntity(
                    id = 1,
                    selectedPresetModeId = sObj.optString("selectedPresetModeId", "balanced"),
                    selectedCoreIndexPresetId = coreIndexPresetIdFromBackup(sObj),
                    minimumScoreDefenseLine = sObj.optInt("minimumScoreDefenseLine", 60).coerceIn(0, 100),
                    targetUnlockCount = sObj.optInt("targetUnlockCount", 30).coerceIn(0, 1_000),
                    distractingWeightPerMinute = sObj.optDouble("distractingWeightPerMinute", 0.6).toFloat().coerceIn(0f, 10f),
                    productiveBonusPerMinute = sObj.optDouble("productiveBonusPerMinute", 0.2).toFloat().coerceIn(0f, 10f),
                    idleBonusPer10Minutes = sObj.optDouble("idleBonusPer10Minutes", 0.25).toFloat().coerceIn(0f, 10f),
                    maxIdleBonus = sObj.optDouble("maxIdleBonus", 15.0).toFloat().coerceIn(0f, 100f),
                    maxProductiveBonus = sObj.optDouble("maxProductiveBonus", 15.0).toFloat().coerceIn(0f, 100f),
                    unlockPenaltyPerCount = sObj.optDouble("unlockPenaltyPerCount", 0.3).toFloat().coerceIn(0f, 10f),
                    lateNightMultiplier = sObj.optDouble("lateNightMultiplier", 1.5).toFloat().coerceIn(1f, 10f),
                    isLogAccelerationEnabled = sObj.optBoolean("isLogAccelerationEnabled", true),
                    logAccelerationThresholdMinutes = sObj.optDouble("logAccelerationThresholdMinutes", 60.0).toFloat().coerceIn(30f, 180f),
                    logAccelerationScaleMinutes = sObj.optDouble("logAccelerationScaleMinutes", 120.0).toFloat().coerceIn(60f, 300f),
                    isYesterdayPenaltyEnabled = sObj.optBoolean("isYesterdayPenaltyEnabled", true),
                    yesterdayPenaltyTriggerScore = sObj.optInt("yesterdayPenaltyTriggerScore", 60).coerceIn(40, 90),
                    yesterdayPenaltyRate = sObj.optDouble("yesterdayPenaltyRate", 0.2).toFloat().coerceIn(0.05f, 1f),
                    maxYesterdayPenalty = sObj.optDouble("maxYesterdayPenalty", 10.0).toFloat().coerceIn(0f, 30f),
                    isTrackingEnabled = deviceTrackingEnabled ?: sObj.optBoolean("isTrackingEnabled", false),
                    isNotificationEnabled = sObj.optBoolean("isNotificationEnabled", true),
                    appHistoryRetentionDays = 365,
                    hideSensitiveNotificationOnLockScreen = sObj.optBoolean(
                        "hideSensitiveNotificationOnLockScreen",
                        true
                    ),
                    statusIconStyleId = sObj.optString("statusIconStyleId", "big_number")
                        .takeIf {
                            it == "big_number" || it == "score_proportion" ||
                                it == "score_tier" || it == "number_focus"
                        }
                        ?: "big_number",
                    widgetBackgroundStyleId = sObj.optString("widgetBackgroundStyleId", "dark")
                        .takeIf { it == "dark" || it == "white" || it == "transparent" }
                        ?: "dark",
                    isRapidUsageAlertEnabled = sObj.optBoolean("isRapidUsageAlertEnabled", true),
                    usePresetRapidAlertDefaults = sObj.optBoolean("usePresetRapidAlertDefaults", true),
                    rapidAlertWindowMinutes = rapidAlertWindowMinutes,
                    rapidAlertScoreDrop = sObj.optInt("rapidAlertScoreDrop", 5).coerceIn(2, 12),
                    rapidAlertUsageMinutes = sObj.optInt("rapidAlertUsageMinutes", 24)
                        .coerceIn(10, rapidAlertWindowMinutes),
                    rapidAlertContinuousMinutes = sObj.optInt("rapidAlertContinuousMinutes", 35)
                        .coerceIn(15, 90),
                    rapidAlertCooldownMinutes = sObj.optInt("rapidAlertCooldownMinutes", 90)
                        .coerceIn(30, 360),
                    usePresetScoringDefaults = sObj.optBoolean("usePresetScoringDefaults", true),
                    customContinuousStartMinutes = sObj.optInt("customContinuousStartMinutes", 30)
                        .coerceIn(15, 90),
                    customLateNightTier1StartHour = sObj.optInt("customLateNightTier1StartHour", 23)
                        .coerceIn(20, 23),
                    customLateNightTier1EndHour = sObj.optInt("customLateNightTier1EndHour", 1)
                        .coerceIn(0, 2),
                    customLateNightTier1Multiplier = sObj.optDouble("customLateNightTier1Multiplier", 1.4)
                        .toFloat().coerceIn(1.0f, 3.0f),
                    customLateNightTier2StartHour = sObj.optInt("customLateNightTier2StartHour", 1)
                        .coerceIn(0, 2),
                    customLateNightTier2EndHour = sObj.optInt("customLateNightTier2EndHour", 5)
                        .coerceIn(4, 7),
                    customLateNightTier2Multiplier = sObj.optDouble("customLateNightTier2Multiplier", 2.0)
                        .toFloat().coerceIn(1.2f, 4.0f),
                    customIsSleepFreezeEnabled = sObj.optBoolean("customIsSleepFreezeEnabled", true),
                    customSleepThresholdMinutes = sObj.optInt("customSleepThresholdMinutes", 150)
                        .coerceIn(90, 300),
                    customTargetUnlockCount = sObj.optInt("customTargetUnlockCount", 20)
                        .coerceIn(5, 100)
                )
                db.settingsDao().insertOrUpdateSettings(settings)
            }

            // 3. 앱 가중치 복원
            if (rootJson.has("appWeights")) {
                val appsArray = rootJson.getJSONArray("appWeights")
                require(appsArray.length() <= 10_000) { "Too many app records" }
                for (i in 0 until appsArray.length()) {
                    val aObj = appsArray.getJSONObject(i)
                    val catName = aObj.optString("categoryType", "NEUTRAL")
                    val cat = try {
                        AppCategoryType.valueOf(catName).canonical
                    } catch (e: Exception) {
                        AppCategoryType.NEUTRAL
                    }
                    val packageName = aObj.getString("packageName").trim()
                    val appName = aObj.getString("appName").trim()
                    require(packageName.length in 1..255 && appName.length in 1..255) { "Invalid app record" }
                    val isUserModified = aObj.optBoolean("isUserModified", true)
                    val entity = AppWeightEntity(
                        packageName = packageName,
                        appName = appName,
                        categoryType = cat,
                        isUserModified = isUserModified
                    )
                    db.appDao().insertOrUpdateAppWeight(entity)
                }
            }

            // 4. v2부터 포함되는 앱별 장기 집계 복원
            if (rootJson.has("dailyAppUsage")) {
                val recordsArray = rootJson.getJSONArray("dailyAppUsage")
                require(recordsArray.length() <= 100_000) { "Too many daily app usage records" }
                val records = buildList {
                    for (i in 0 until recordsArray.length()) {
                        val obj = recordsArray.getJSONObject(i)
                        val dateString = obj.getString("dateString")
                        val packageName = obj.getString("packageName").trim()
                        val appName = obj.getString("appName").trim()
                        require(DATE_PATTERN.matches(dateString)) { "Invalid daily app usage date" }
                        require(packageName.length in 1..255 && appName.length in 1..255) { "Invalid daily app record" }
                        add(
                            DailyAppUsageEntity(
                                dateString = dateString,
                                packageName = packageName,
                                appName = appName,
                                usageMillis = obj.getLong("usageMillis").coerceIn(0L, 86_400_000L),
                                sessionCount = obj.optInt("sessionCount", 0).coerceIn(0, 10_000),
                                shortSessionCount = obj.optInt("shortSessionCount", 0).coerceIn(0, 10_000),
                                longestSessionMillis = obj.optLong("longestSessionMillis", 0L).coerceIn(0L, 86_400_000L),
                                lateNightUsageMillis = obj.optLong("lateNightUsageMillis", 0L).coerceIn(0L, 18_000_000L),
                                categoryLevel = categoryLevelFromBackup(
                                    obj.optInt("categoryLevel", if (backupVersion <= 6) 3 else 2),
                                    backupVersion
                                ),
                                lastUpdatedTimestamp = obj.optLong("lastUpdatedTimestamp", System.currentTimeMillis())
                            )
                        )
                    }
                }
                db.dailyAppUsageDao().insertAll(records)
            }

            if (rootJson.has("dailyUsageCoverage")) {
                val coverageArray = rootJson.getJSONArray("dailyUsageCoverage")
                require(coverageArray.length() <= 365) { "Too many daily coverage records" }
                for (i in 0 until coverageArray.length()) {
                    val obj = coverageArray.getJSONObject(i)
                    val dateString = obj.getString("dateString")
                    require(DATE_PATTERN.matches(dateString)) { "Invalid coverage date" }
                    db.dailyAppUsageDao().insertCoverage(
                        DailyUsageCoverageEntity(
                            dateString = dateString,
                            isComplete = obj.optBoolean("isComplete", true),
                            lastUpdatedTimestamp = obj.optLong("lastUpdatedTimestamp", System.currentTimeMillis())
                        )
                    )
                }
            }

            if (rootJson.has("appDailyInteractions")) {
                db.appDailyInteractionDao().deleteAll()
                val interactionsArray = rootJson.getJSONArray("appDailyInteractions")
                require(interactionsArray.length() <= 50_000) { "Too many app daily interactions" }
                val interactions = buildList {
                    for (i in 0 until interactionsArray.length()) {
                        val obj = interactionsArray.getJSONObject(i)
                        val dateString = obj.getString("dateString")
                        val packageName = obj.getString("packageName").trim()
                        require(DATE_PATTERN.matches(dateString)) { "Invalid interaction date" }
                        require(packageName.length in 1..255) { "Invalid interaction package" }
                        add(
                            com.digitscore.app.data.entity.AppDailyInteractionEntity(
                                dateString = dateString,
                                packageName = packageName,
                                firstAfterUnlockCount = obj.optInt("firstAfterUnlockCount", 0),
                                firstAfterUnlockQuickCount = obj.optInt("firstAfterUnlockQuickCount", 0),
                                notificationCount = obj.optInt("notificationCount", 0),
                                notificationUnlockCount = obj.optInt("notificationUnlockCount", 0),
                                notificationUnlockQuickCount = obj.optInt("notificationUnlockQuickCount", 0),
                                lastUpdatedTimestamp = obj.optLong("lastUpdatedTimestamp", System.currentTimeMillis())
                            )
                        )
                    }
                }
                db.appDailyInteractionDao().insertAll(interactions)
            }

            if (rootJson.has("foregroundUsageSessions")) {
                val sessionsArray = rootJson.getJSONArray("foregroundUsageSessions")
                require(sessionsArray.length() <= 200_000) { "Too many detailed usage sessions" }
                val sessions = buildList {
                    for (i in 0 until sessionsArray.length()) {
                        val obj = sessionsArray.getJSONObject(i)
                        val dateString = obj.getString("dateString")
                        val packageName = obj.getString("packageName").trim()
                        val appName = obj.getString("appName").trim()
                        val start = obj.getLong("startTimeMillis")
                        val end = obj.getLong("endTimeMillis")
                        require(DATE_PATTERN.matches(dateString)) { "Invalid detailed session date" }
                        require(packageName.length in 1..255 && appName.length in 1..255) { "Invalid detailed session" }
                        require(start >= 0L && end > start && end - start <= 86_400_000L) { "Invalid session duration" }
                        add(
                            ForegroundUsageSessionEntity(
                                packageName = packageName,
                                startTimeMillis = start,
                                endTimeMillis = end,
                                dateString = dateString,
                                appName = appName,
                                categoryLevel = categoryLevelFromBackup(
                                    obj.optInt("categoryLevel", if (backupVersion <= 6) 3 else 2),
                                    backupVersion
                                ),
                                effectivePackageName = obj.optString("effectivePackageName", packageName)
                                    .takeIf { it.length in 1..255 }
                                    ?: packageName,
                                effectiveCategoryLevel = categoryLevelFromBackup(
                                    obj.optInt(
                                        "effectiveCategoryLevel",
                                        obj.optInt("categoryLevel", if (backupVersion <= 6) 3 else 2)
                                    ),
                                    backupVersion
                                ),
                                concurrentAppCount = obj.optInt("concurrentAppCount", 1).coerceIn(1, 4),
                                sessionStartTimeMillis = obj.optLong("sessionStartTimeMillis", start)
                                    .coerceIn(0L, start),
                                isLateNight = obj.optBoolean("isLateNight", false),
                                lastUpdatedTimestamp = obj.optLong("lastUpdatedTimestamp", System.currentTimeMillis())
                            )
                        )
                    }
                }
                db.foregroundUsageSessionDao().insertAll(sessions)
            }

            if (rootJson.has("coreIndexSamples")) {
                val samplesArray = rootJson.getJSONArray("coreIndexSamples")
                require(samplesArray.length() <= 20_000) { "Too many Core Index samples" }
                val samples = buildList {
                    for (i in 0 until samplesArray.length()) {
                        val obj = samplesArray.getJSONObject(i)
                        val bucket = obj.getLong("bucketStartTimestamp")
                        val timestamp = obj.getLong("timestampMillis")
                        val dateString = obj.getString("dateString")
                        require(bucket >= 0L && timestamp >= bucket) { "Invalid Core Index sample time" }
                        require(DATE_PATTERN.matches(dateString)) { "Invalid Core Index sample date" }
                        add(
                            CoreIndexSampleEntity(
                                bucketStartTimestamp = bucket,
                                timestampMillis = timestamp,
                                dateString = dateString,
                                score = obj.getInt("score").coerceIn(1, 100),
                                exactScore = obj.optDouble("exactScore", obj.getInt("score").toDouble())
                                    .coerceIn(1.0, 100.0),
                                rollingLoad = obj.optDouble("rollingLoad", 0.0).coerceAtLeast(0.0),
                                acuteLoad = obj.optDouble("acuteLoad", 0.0).coerceAtLeast(0.0),
                                scoreModelVersion = obj.optInt("scoreModelVersion", 4)
                                    .coerceIn(1, com.digitscore.app.engine.ScoreModel.CURRENT_STORED),
                                presetId = CoreIndexPreset.fromId(
                                    obj.optString("presetId", CoreIndexPreset.BALANCED.id)
                                ).id
                            )
                        )
                    }
                }
                db.coreIndexSampleDao().insertAll(samples)
            }

            if (rootJson.has("notificationEvents")) {
                val array = rootJson.getJSONArray("notificationEvents")
                require(array.length() <= 200_000) { "Too many notification events" }
                val events = buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        val pkg = obj.getString("packageName").trim()
                        val postedAt = obj.getLong("postedAt")
                        require(pkg.length in 1..255) { "Invalid notification package" }
                        require(postedAt >= 0L) { "Invalid notification time" }
                        add(
                            com.digitscore.app.data.entity.NotificationEventEntity(
                                packageName = pkg,
                                postedAt = postedAt,
                                source = obj.optInt("source", 0).coerceIn(0, 1),
                                keyHash = obj.optString("keyHash").takeIf { it.isNotEmpty() }?.take(64),
                                channelId = obj.optString("channelId").takeIf { it.isNotEmpty() }?.take(120),
                                removedAt = if (obj.has("removedAt")) obj.getLong("removedAt") else null,
                                removalReason = if (obj.has("removalReason")) obj.getInt("removalReason") else null
                            )
                        )
                    }
                }
                // 덮어쓰기는 위에서 이미 비웠습니다. 합치기에서는 지금 기록에 없는 시각만 더합니다.
                val existing = if (overwrite) emptySet() else db.notificationEventDao().getAll().map { it.packageName to it.postedAt }.toSet()
                db.notificationEventDao().insertAll(events.filter { (it.packageName to it.postedAt) !in existing })
            }

            if (rootJson.has("deviceInteractionEvents")) {
                val interactionArray = rootJson.getJSONArray("deviceInteractionEvents")
                require(interactionArray.length() <= 50_000) { "Too many interaction events" }
                val interactionEvents = buildList {
                    for (i in 0 until interactionArray.length()) {
                        val obj = interactionArray.getJSONObject(i)
                        val timestamp = obj.getLong("timestampMillis")
                        val eventType = obj.getInt("eventType")
                        require(timestamp >= 0L) { "Invalid interaction timestamp" }
                        add(
                            com.digitscore.app.data.entity.DeviceInteractionEventEntity(
                                timestampMillis = timestamp,
                                eventType = eventType
                            )
                        )
                    }
                }
                db.deviceInteractionEventDao().insertAll(interactionEvents)
            }
            }

            // SharedPreferences 기반 설정 복원
            rootJson.optJSONObject("edgeLightingPrefs")?.let { edgeObj ->
                val enabled = edgeObj.optBoolean("enabled", false)
                com.digitscore.app.notification.EdgeLightingOverlayManager.setEnabled(context, enabled)
                val managedMins = edgeObj.optInt("managedTriggerMinutes", 30)
                com.digitscore.app.notification.EdgeLightingOverlayManager.setManagedTriggerMinutes(context, managedMins)
                val studyMins = edgeObj.optInt("studyTriggerMinutes", 50)
                com.digitscore.app.notification.EdgeLightingOverlayManager.setStudyTriggerMinutes(context, studyMins)
            }

            rootJson.optJSONObject("customStudyPrefs")?.let { customObj ->
                val studySet = mutableSetOf<String>()
                customObj.optJSONArray("customStudyPackages")?.let { array ->
                    for (i in 0 until array.length()) {
                        val pkg = array.optString(i)
                        if (pkg.isNotBlank()) studySet.add(pkg.lowercase())
                    }
                }
                val excludedSet = mutableSetOf<String>()
                customObj.optJSONArray("excludedStudyPackages")?.let { array ->
                    for (i in 0 until array.length()) {
                        val pkg = array.optString(i)
                        if (pkg.isNotBlank()) excludedSet.add(pkg.lowercase())
                    }
                }
                com.digitscore.app.model.AppCategoryPolicy.setStudyPackagesSets(context, studySet, excludedSet)
            }

            rootJson.optJSONObject("goalRewardState")?.let { rewardObj ->
                val streak = rewardObj.optInt("currentStreak", 0)
                val stamps = rewardObj.optInt("perfectStamps", 0)
                val freePasses = rewardObj.optInt("availableFreePasses", 0)
                val currentState = com.digitscore.app.data.DailyGoalStore.getRewardState(context)
                val restoredState = currentState.copy(
                    currentStreak = streak,
                    perfectStamps = stamps,
                    streakShields = freePasses,
                    salamanderStage = rewardObj.optInt("salamanderStage", currentState.salamanderStage).coerceIn(1, 4),
                    bestStreak = maxOf(rewardObj.optInt("bestStreak", 0), streak)
                )
                com.digitscore.app.data.DailyGoalStore.saveRewardState(context, restoredState)
            }

            rootJson.optJSONObject("userPrefs")?.let { PrefsBackup.restore(context, it) }

            if (overwrite) {
                // 오늘 복원 전까지의 앱 사용은 백업 값으로 고정하고, 이후 사용만 이 기기에서 더합니다.
                val today = com.digitscore.app.data.DailyGoalStore.getLogicalDateString()
                RestoreBaseline.save(context, today, restoredAt, db.dailyAppUsageDao().getRange(today, today))
                com.digitscore.app.data.CumulativeScoreStore.clearWindowCache()
            }
            // 화면에 떠 있는 점수는 복원 전 값이라, 복원한 체크포인트로 바로 바꿉니다.
            // 서비스가 다시 돌기 전(또는 추적이 꺼진 상태)에도 대시보드가 옛 점수에 머물지 않게 합니다.
            db.cumulativeScoreStateDao().get()?.let {
                com.digitscore.app.data.ScoreRepository.updateRollingScoreDetail(
                    com.digitscore.app.data.CumulativeScoreStore.detail(
                        com.digitscore.app.data.CumulativeRecord.decode(it.payload)))
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
        run {
            // 성공·실패와 관계없이, 멈췄던 추적은 다시 켭니다(서비스는 저장된 상태를 새로 읽음).
            val trackingEnabled = runCatching {
                (database ?: DigitsDatabase.getInstance(context)).settingsDao().getSettings()?.isTrackingEnabled == true
            }.getOrDefault(false)
            if (overwrite && (wasTracking || trackingEnabled)) {
                runCatching { com.digitscore.app.service.TrackerForegroundService.start(context) }
            }
        }
        result
    }

    /**
     * 백업 JSON을 임시 파일로 저장하고 공유 Intent를 실행합니다.
     */
    fun shareEncryptedBackup(context: Context, encryptedContent: ByteArray) {
        cleanupStaleBackups(context, maxAgeMillis = 0L)
        val backupDir = File(context.cacheDir, "backups").apply { mkdirs() }
        val dateStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val backupFile = File(backupDir, "DigitsCore_Backup_$dateStr.dcorebackup")
        backupFile.writeBytes(encryptedContent)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            backupFile
        )

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "DigitsCore Backup ($dateStr)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(sendIntent, "DigitsCore 데이터 백업 공유/저장").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun cleanupStaleBackups(
        context: Context,
        maxAgeMillis: Long = BACKUP_CACHE_MAX_AGE_MILLIS
    ) {
        val now = System.currentTimeMillis()
        File(context.cacheDir, "backups").listFiles()?.forEach { file ->
            if (maxAgeMillis == 0L || now - file.lastModified() >= maxAgeMillis) {
                file.delete()
            }
        }
    }
}
