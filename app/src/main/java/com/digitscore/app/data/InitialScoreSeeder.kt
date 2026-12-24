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
import com.digitscore.app.engine.UnlockPacingLedger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import java.time.ZoneId

/**
 * 설치 후 첫 정산 때 한 번만: 기기에 남은 지난 기록(최대 7일)을 실제 정산과 같은 계산으로 다시 돌려
 * 첫 코어 지수를 만듭니다. 75점에서 하루를 기다리지 않고, 첫 화면부터 내 최근 사용이 반영된 점수를 보여 줍니다.
 *
 * - 가장 이른 사용 기록 시각부터 계산합니다. 기록이 없는 구간을 휴식으로 지어내지 않습니다.
 * - 이미 점수 상태나 점수 기록이 있으면(업데이트·백업 복원) 아무것도 하지 않습니다.
 * - 기록이 짧거나 없으면 지금처럼 75점에서 시작합니다.
 * - 점수 변화 원인(통계)은 만들지 않고, 시작 상태만 저장합니다. 기기 밖으로 보내는 것은 없습니다.
 */
object InitialScoreSeeder {
    private const val PREFS = "com.digitscore.app.INITIAL_SCORE"
    private const val KEY_DONE = "done"
    private const val KEY_SEEDED_AT = "seeded_at"
    private const val KEY_SEEDED_DAYS = "seeded_days"
    const val SEED_DAYS = 7
    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE
    private const val DAY = 24 * HOUR

    /** 이보다 짧은 기록으로는 75점에서 시작하는 편이 정직합니다. */
    internal const val MIN_HISTORY_MILLIS = 12 * HOUR

    /** 첫 점수 안내를 보여 줄 기간 */
    private const val NOTICE_MILLIS = DAY

    data class Notice(val days: Int)

    /**
     * 지난 사용 구간과 잠금 해제 시각으로 첫 점수 상태를 계산합니다. 기록이 부족하면 null.
     */
    internal fun compute(
        uses: List<CumulativeUse>,
        unlocks: List<Long>,
        historyStartMillis: Long,
        settledEndMillis: Long,
        zone: ZoneId
    ): CumulativeRecord? {
        val valid = uses.filter { it.end > it.start && it.end <= settledEndMillis }
        if (valid.isEmpty()) return null
        val first = maxOf(historyStartMillis, valid.minOf { it.start })
        // 분 단위로 올려 첫 사용 이전 구간을 휴식으로 셈하지 않습니다.
        val start = first + Math.floorMod(MINUTE - Math.floorMod(first, MINUTE), MINUTE)
        if (settledEndMillis - start < MIN_HISTORY_MILLIS) return null
        val config = CumulativeScoreConfig.CURRENT
        val window = RestPhasePolicy.learn(valid, zone)
        val lateAnchor = RestPhasePolicy.lateSleepAnchor(valid, zone) ?: 0L
        var ledger = UnlockPacingLedger()
        val next = CumulativeTimeline.advance(
            CumulativeCheckpoint(start, CumulativeScoreState(signal = config.signalForScore(75.0))),
            settledEndMillis,
            valid,
            { ts -> RestPhasePolicy.activityAt(timestamp = ts, window = window, zone = zone, lateSleepAnchorAt = lateAnchor) },
            config = config,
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
        fun finish(seeded: CumulativeRecord?) {
            prefs.edit().apply {
                putBoolean(KEY_DONE, true)
                if (seeded != null) {
                    putLong(KEY_SEEDED_AT, nowMillis)
                    putInt(KEY_SEEDED_DAYS, coveredDays(seeded))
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
            compute(snapshot.foregroundSegments.map(::segmentUse), unlocks, historyStart, settledEnd, zone)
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
        return Notice(prefs.getInt(KEY_SEEDED_DAYS, 0).takeIf { it > 0 } ?: return null)
    }

    fun dismissNotice(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_SEEDED_AT).apply()
    }
}
