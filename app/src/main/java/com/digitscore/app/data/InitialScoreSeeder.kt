package com.digitscore.app.data

import android.content.Context
import androidx.room.withTransaction
import com.digitscore.app.data.entity.CumulativeScoreStateEntity
import com.digitscore.app.engine.CumulativeCheckpoint
import com.digitscore.app.engine.CumulativeScoreConfig
import com.digitscore.app.engine.CumulativeScoreState
import com.digitscore.app.engine.CumulativeTimeline
import com.digitscore.app.engine.CumulativeUse
import com.digitscore.app.engine.RestPhasePolicy
import com.digitscore.app.engine.ScoreMovement
import com.digitscore.app.engine.UnlockPacingLedger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * 설치 후 첫 정산 때 한 번만: 기기에 남은 지난 기록(최대 7일)을 실제 정산과 같은 계산으로 다시 돌려
 * 첫 코어 지수를 만듭니다. 75점에서 하루를 기다리지 않고, 첫 화면부터 내 최근 사용이 반영된 점수를 보여 줍니다.
 *
 * - 가장 이른 사용 기록 시각부터 계산합니다. 기록이 없는 구간을 휴식으로 지어내지 않습니다.
 * - 이미 점수 상태나 점수 기록이 있으면(업데이트·백업 복원) 아무것도 하지 않습니다.
 * - 기록이 12시간보다 짧으면 예측 점수에서 시작합니다: '보통 하루'(BenchmarkEstimate)를 내 사용량만큼 올리거나
 *   내린 값에 실제 기록을 얹습니다. 가짜 사용 기록은 만들지 않습니다.
 * - 기록이 아예 없으면 지금처럼 75점에서 시작합니다.
 * - 점수 변화 원인(통계)은 만들지 않고, 시작 상태만 저장합니다. 기기 밖으로 보내는 것은 없습니다.
 */
object InitialScoreSeeder {
    private const val PREFS = "com.digitscore.app.INITIAL_SCORE"
    private const val KEY_DONE = "done"
    private const val KEY_SEEDED_AT = "seeded_at"
    private const val KEY_SEEDED_DAYS = "seeded_days"
    private const val KEY_HISTORY_START = "history_start"
    private const val KEY_PREDICTED = "predicted"
    private const val KEY_DAILY_MINUTES = "daily_minutes"
    private const val KEY_DAILY_UNLOCKS = "daily_unlocks"
    private const val KEY_TOP_LOSS = "top_loss_package"
    const val SEED_DAYS = 7
    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE
    private const val DAY = 24 * HOUR

    /** 이보다 짧은 기록이면 예측 점수로 보여 줍니다. */
    internal const val MIN_HISTORY_MILLIS = 12 * HOUR

    /** 첫 점수 안내를 보여 줄 기간 */
    private const val NOTICE_MILLIS = DAY

    /** 첫 점수의 근거. [predicted]면 기록이 짧아 예측한 점수이고 [hours]는 지금까지 쌓인 기록 시간입니다. */
    data class Notice(val days: Int, val hours: Int, val predicted: Boolean, val insight: Insight? = null)

    /**
     * 첫 점수에 담긴 지난 사용. 기록이 하루보다 짧으면 평균이 아니라 지금까지의 합계입니다.
     * [topLossPackage]는 오래 쓴 앱이 아니라, 첫 점수를 계산할 때 실제로 점수를 가장 많이 낮춘 앱입니다.
     */
    data class Insight(val dailyMinutes: Int, val dailyUnlocks: Int, val topLossPackage: String?)

    /** 일반 앱 1분을 관리 앱 몇 분으로 볼지(엔진의 분당 감점 비율과 같게). */
    private val NORMAL_WEIGHT = CumulativeScoreConfig.CURRENT.run { normalLossPerMinute / managedLossPerMinute }

    /** 기록이 아주 짧을 때 몇 분 사용으로 점수가 끝까지 튀지 않게 섞는 보통 사용량(분) */
    private const val PRIOR_MINUTES = 60.0
    private const val WAKING_START_HOUR = 7
    private const val WAKING_HOURS = 24 - WAKING_START_HOUR

    /**
     * 짧은 기록으로 예측한, 기록이 시작된 시각의 점수. 같은 시간 동안의 보통 사용량과 견줘 많이 썼으면 낮게,
     * 적게 썼으면 높게 잡습니다.
     */
    internal fun predictedStart(uses: List<CumulativeUse>, start: Long, end: Long, zone: ZoneId): Double {
        val at = java.time.Instant.ofEpochMilli(start).atZone(zone)
        val typical = com.digitscore.app.data.benchmark.BenchmarkEstimate.cells
            .getValue(com.digitscore.app.data.benchmark.DayType.of(at.toLocalDate()))
        val managed = typical.managedMinutes ?: return 75.0
        val screen = typical.screenMinutes ?: return 75.0
        val mine = uses.filterNot { it.exempt }
            .sumOf { (it.end - maxOf(it.start, start)).coerceAtLeast(0L) / MINUTE.toDouble() * if (it.managed) 1.0 else NORMAL_WEIGHT }
        val dailyLoad = managed.mean + (screen.mean - managed.mean) * NORMAL_WEIGHT
        val wakingMinutes = (start until end step MINUTE)
            .count { java.time.Instant.ofEpochMilli(it).atZone(zone).hour >= WAKING_START_HOUR }
        val expected = dailyLoad * wakingMinutes / (WAKING_HOURS * 60.0)
        val ratio = (mine + PRIOR_MINUTES) / (expected + PRIOR_MINUTES)
        // 추정 평균은 사용량이 많고 적은 다섯 단계로 만든 값이라, 사용량이 벗어난 만큼 점수도 벗어난다고 봅니다.
        val spread = ((ratio - 1.0) * screen.mean / screen.sd).coerceIn(-2.0, 2.0)
        val score = typical.hourly.getOrNull(at.hour) ?: typical.avg ?: return 75.0
        return score.mean - spread * score.sd
    }

    /**
     * 지난 사용 구간과 잠금 해제 시각으로 첫 점수 상태를 계산합니다. 기록이 없으면 null.
     */
    internal fun compute(
        uses: List<CumulativeUse>,
        unlocks: List<Long>,
        historyStartMillis: Long,
        settledEndMillis: Long,
        zone: ZoneId,
        onMovement: (ScoreMovement) -> Unit = {}
    ): CumulativeRecord? {
        val valid = uses.filter { it.end > it.start && it.end <= settledEndMillis }
        if (valid.isEmpty()) return null
        val first = maxOf(historyStartMillis, valid.minOf { it.start })
        // 분 단위로 올려 첫 사용 이전 구간을 휴식으로 셈하지 않습니다.
        val start = first + Math.floorMod(MINUTE - Math.floorMod(first, MINUTE), MINUTE)
        if (settledEndMillis - start < MINUTE) return null
        val config = CumulativeScoreConfig.CURRENT
        val startScore = if (settledEndMillis - start < MIN_HISTORY_MILLIS) predictedStart(valid, start, settledEndMillis, zone) else 75.0
        val window = RestPhasePolicy.learn(valid, zone)
        val lateAnchor = RestPhasePolicy.lateSleepAnchor(valid, zone) ?: 0L
        var ledger = UnlockPacingLedger()
        val next = CumulativeTimeline.advance(
            CumulativeCheckpoint(start, CumulativeScoreState(signal = config.signalForScore(startScore))),
            settledEndMillis,
            valid,
            { ts -> RestPhasePolicy.activityAt(timestamp = ts, window = window, zone = zone, lateSleepAnchorAt = lateAnchor) },
            config = config,
            onMovement = onMovement,
            unlocks = unlocks.filter { it in start..settledEndMillis },
            unlockLedger = ledger,
            onUnlockLedger = { ledger = it },
            dayKeyOf = { ts -> CumulativeScoreStore.logicalDateKey(ts, zone) }
        )
        if (next.timestamp <= start) return null
        return CumulativeRecord(next, startedAt = start, lateSleepAnchorAt = lateAnchor, unlockLedger = ledger)
    }

    /** 기록한 구간이 며칠인지(올림) */
    internal fun coveredDays(record: CumulativeRecord): Int =
        ((record.checkpoint.timestamp - record.startedAt + DAY - 1) / DAY).toInt().coerceIn(1, SEED_DAYS)

    internal fun insight(
        record: CumulativeRecord,
        uses: List<CumulativeUse>,
        unlocks: List<Long>,
        movements: List<ScoreMovement>
    ): Insight {
        val start = record.startedAt
        val end = record.checkpoint.timestamp
        val days = ((end - start) / DAY.toDouble()).coerceAtLeast(1.0)
        // 분할 화면처럼 겹친 시간은 한 번만 셉니다.
        var usedMillis = 0L
        var lastEnd = start
        uses.sortedBy { it.start }.forEach {
            usedMillis += (minOf(it.end, end) - maxOf(it.start, lastEnd)).coerceAtLeast(0L)
            lastEnd = maxOf(lastEnd, it.end)
        }
        val topLoss = movements.filter { it.packageName.isNotEmpty() && it.after < it.before }
            .groupBy { it.packageName }
            .maxByOrNull { (_, moves) -> moves.sumOf { it.before - it.after } }
        return Insight(
            dailyMinutes = (usedMillis / MINUTE / days).roundToInt(),
            dailyUnlocks = (unlocks.count { it in start..end } / days).roundToInt(),
            topLossPackage = topLoss?.key
        )
    }

    /** 기록이 짧아 예측으로 시작했는지 */
    internal fun isPredicted(record: CumulativeRecord): Boolean =
        record.checkpoint.timestamp - record.startedAt < MIN_HISTORY_MILLIS

    internal fun segmentUse(segment: ForegroundUsageSegment): CumulativeUse {
        val pkg = segment.effectivePackageName.ifBlank { segment.packageName }
        return CumulativeUse(
            start = segment.startTimeMillis,
            end = segment.endTimeMillis,
            managed = segment.effectiveCategoryLevel >= 3,
            openingId = "${segment.packageName}:${segment.sessionStartTimeMillis}",
            openedAt = segment.sessionStartTimeMillis,
            packageName = segment.packageName,
            effectivePackageName = segment.effectivePackageName,
            exempt = segment.effectiveCategoryLevel <= 0,
            studyExempt = com.digitscore.app.model.AppCategoryPolicy.isStudyOrReadingPackage(pkg),
            unlimitedExempt = com.digitscore.app.model.AppCategoryPolicy.isNavigationOrCallPackage(pkg)
        )
    }

    /**
     * 정산 직전에 부릅니다. 한 번 판단하면(만들었든 건너뛰었든) 다시 하지 않습니다.
     * @return 첫 점수를 만들었으면 true
     */
    suspend fun maybeSeed(
        context: Context,
        db: DigitsDatabase,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): Boolean = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_DONE, false)) return@withContext false
        var insight: Insight? = null
        fun finish(seeded: CumulativeRecord?) {
            prefs.edit().apply {
                putBoolean(KEY_DONE, true)
                if (seeded != null) {
                    putLong(KEY_SEEDED_AT, nowMillis)
                    putInt(KEY_SEEDED_DAYS, coveredDays(seeded))
                    putLong(KEY_HISTORY_START, seeded.startedAt)
                    putBoolean(KEY_PREDICTED, isPredicted(seeded))
                    insight?.let {
                        putInt(KEY_DAILY_MINUTES, it.dailyMinutes)
                        putInt(KEY_DAILY_UNLOCKS, it.dailyUnlocks)
                        putString(KEY_TOP_LOSS, it.topLossPackage)
                    }
                }
            }.apply()
        }
        val dao = db.cumulativeScoreStateDao()
        if (dao.get() != null || db.coreIndexSampleDao().getLatestBefore(nowMillis) != null) {
            finish(null)
            return@withContext false
        }
        val record = runCatching {
            val safeEnd = nowMillis - 2 * MINUTE
            val settledEnd = safeEnd - Math.floorMod(safeEnd, MINUTE)
            val historyStart = settledEnd - SEED_DAYS * DAY
            val weights = com.digitscore.app.model.AppCategoryPolicy.effectiveSavedWeights(
                db.appDao().getAllAppWeights().firstOrNull() ?: emptyList()
            ) { it.isUserModified }.associateBy { it.packageName }
            val snapshot = UsageStatsHelper.getUsageSnapshotForRange(context, weights, historyStart, settledEnd)
            val unlocks = UsageStatsHelper.resolvedUnlockTimestamps(
                UsageStatsHelper.getInteractionEvents(context, historyStart, settledEnd)
            )
            val uses = snapshot.foregroundSegments.map(::segmentUse)
            val movements = mutableListOf<ScoreMovement>()
            compute(uses, unlocks, historyStart, settledEnd, zone, movements::add)
                ?.also { insight = insight(it, uses, unlocks, movements) }
        }.onFailure {
            android.util.Log.w("DigitsCoreTracker", "Initial score from past history skipped", it)
        }.getOrNull()
        val saved = record != null && db.withTransaction {
            // 계산하는 사이 다른 정산이 먼저 상태를 만들었으면 덮어쓰지 않습니다.
            if (dao.get() == null && db.coreIndexSampleDao().getLatestBefore(nowMillis) == null) {
                dao.put(CumulativeScoreStateEntity(payload = record.encode()))
                true
            } else false
        }
        finish(if (saved) record else null)
        saved
    }

    /** 첫 점수를 지난 기록으로 만든 뒤 하루 동안만 안내합니다. */
    fun notice(context: Context, nowMillis: Long = System.currentTimeMillis()): Notice? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val at = prefs.getLong(KEY_SEEDED_AT, 0L)
        if (at <= 0L || nowMillis - at !in 0 until NOTICE_MILLIS) return null
        val days = prefs.getInt(KEY_SEEDED_DAYS, 0).takeIf { it > 0 } ?: return null
        val hours = ((nowMillis - prefs.getLong(KEY_HISTORY_START, at)) / HOUR).toInt().coerceAtLeast(1)
        val insight = if (prefs.contains(KEY_DAILY_MINUTES)) {
            Insight(prefs.getInt(KEY_DAILY_MINUTES, 0), prefs.getInt(KEY_DAILY_UNLOCKS, 0), prefs.getString(KEY_TOP_LOSS, null))
        } else null
        return Notice(days, hours, prefs.getBoolean(KEY_PREDICTED, false), insight)
    }
}
