package com.digitscore.app.data.benchmark

import com.digitscore.app.data.StatisticsStore
import com.digitscore.app.data.entity.ScoreHourEntity
import com.digitscore.app.data.entity.ScoreImpactHourEntity
import com.digitscore.app.data.entity.UsageHourEntity
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * 끝난 하루의 요약(참여 직후 최근 며칠, 이후 하루 한 개). 형식은 docs/BENCHMARK.md와 같습니다.
 * 앱 이름·패키지·앱별 시간·시각 단위 기록은 이 객체에 들어올 자리가 없습니다.
 */
data class DailySummary(
    val pid: String,
    val date: LocalDate,
    val tzOffsetMinutes: Int,
    val profile: BenchmarkProfile,
    val finalScore: Int,
    val avgScore: Int,
    val minScore: Int,
    val maxScore: Int,
    val hourly: List<Int?>,
    val managedMinutes: Int,
    val screenMinutes: Int,
    val unlocks: Int,
    val unlockEffect: Double,
    val longestRestMinutes: Int,
    val goalSet: Boolean,
    val goalsMet: Int,
    val streakBucket: String,
    val usagePeriod: String,
    val coveragePct: Int,
    val imported: Boolean,
    val device: DeviceInfo,
    /** 앱·위젯 사용 안내를 보고 참여한 사람만. 그 전에 참여했으면 null(보내지 않음). */
    val appUse: AppUse?
) {
    data class DeviceInfo(val maker: String, val androidMajor: Int, val modelVersion: Int, val appVersion: String)

    /** 그날 이 앱 자체를 쓴 정도. 사람들이 다시 오는지, 위젯만 보는지 알기 위한 숫자만 보냅니다(시각 없음). */
    data class AppUse(val opens: Int, val minutes: Int, val widgetPlaced: Boolean, val widgetTaps: Int)

    val dayType: DayType get() = DayType.of(date)

    fun toJson(): JSONObject = JSONObject().apply {
        put("schema", SCHEMA)
        put("pid", pid)
        put("date", date.toString())
        put("tzOffsetMin", tzOffsetMinutes)
        put("dayType", dayType.wire)
        put("profile", JSONObject().apply {
            put("ageBand", profile.ageBand.wire)
            put("gender", profile.gender.wire)
            put("lifestyle", profile.lifestyle.wire)
        })
        put("score", JSONObject().apply {
            put("final", finalScore)
            put("avg", avgScore)
            put("min", minScore)
            put("max", maxScore)
            put("hourly", JSONArray().apply { hourly.forEach { put(it ?: JSONObject.NULL) } })
        })
        put("managedMin", managedMinutes)
        put("screenMin", screenMinutes)
        put("unlocks", unlocks)
        put("unlockEffect", unlockEffect)
        put("longestRestMin", longestRestMinutes)
        put("goals", JSONObject().apply {
            put("set", goalSet)
            put("met", goalsMet)
        })
        put("streakBucket", streakBucket)
        put("usagePeriod", usagePeriod)
        put("quality", JSONObject().apply {
            put("coveragePct", coveragePct)
            put("imported", imported)
        })
        put("device", JSONObject().apply {
            put("maker", device.maker)
            put("android", device.androidMajor)
            put("model", device.modelVersion)
            put("app", device.appVersion)
        })
        appUse?.let { use ->
            put("appUse", JSONObject().apply {
                put("opens", use.opens)
                put("min", use.minutes)
                put("widget", use.widgetPlaced)
                put("widgetTaps", use.widgetTaps)
            })
        }
    }

    companion object {
        const val SCHEMA = 1

        /** 분을 10분 단위로 반올림합니다. 정확한 사용 시간을 보내지 않기 위함입니다. */
        fun roundTo10(minutes: Long): Int = (((minutes.coerceAtLeast(0) + 5) / 10) * 10).toInt()

        fun streakBucket(streak: Int): String = when {
            streak <= 0 -> "0"
            streak < 7 -> "1-6"
            streak < 14 -> "7-13"
            streak < 30 -> "14-29"
            else -> "30+"
        }

        fun usagePeriod(daysSinceFirstRecord: Long): String = when {
            daysSinceFirstRecord < 7 -> "<7"
            daysSinceFirstRecord <= 30 -> "7-30"
            else -> "30+"
        }

        /** 제조사는 네 구간만. 기기 모델명은 보내지 않습니다. */
        fun makerBucket(manufacturer: String?): String = when (manufacturer?.trim()?.lowercase()) {
            "samsung" -> "samsung"
            "google" -> "google"
            "xiaomi", "redmi", "poco" -> "xiaomi"
            else -> "other"
        }

        /**
         * 저장된 시간별 집계에서 하루 요약을 만듭니다. 그날 지수 기록이 하나도 없으면 null(보내지 않음).
         *
         * @param scoreHours 그날의 현재 모델 `score_hourly` 행
         * @param usageHours 그날의 기기 전체(`packageName = ""`) `usage_hourly` 행. [ownPackage] 행이 있으면 이 앱 사용으로만 셉니다
         * @param ownPackage 이 앱의 패키지 이름. 다른 앱별 행은 무시합니다
         * @param impacts 그날의 `score_impact_hourly` 중 기기 전체("")와 잠금 해제([StatisticsStore.UNLOCK_IMPACT_KEY]) 행
         */
        fun build(
            pid: String,
            date: LocalDate,
            zone: ZoneId,
            profile: BenchmarkProfile,
            scoreHours: List<ScoreHourEntity>,
            usageHours: List<UsageHourEntity>,
            impacts: List<ScoreImpactHourEntity>,
            longestRestMinutes: Long,
            goalSet: Boolean,
            goalsMet: Int,
            streak: Int,
            daysSinceFirstRecord: Long,
            imported: Boolean,
            device: DeviceInfo,
            ownPackage: String,
            widgetPlaced: Boolean,
            widgetTaps: Int,
            includeAppUse: Boolean
        ): DailySummary? {
            val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            fun inDay(hour: Long) = hour in dayStart until dayEnd
            val scores = scoreHours.filter { inDay(it.hour) }.sortedBy { it.hour }
            if (scores.isEmpty()) return null
            val hourly = MutableList<Int?>(24) { null }
            for (row in scores) {
                val h = Instant.ofEpochMilli(row.hour).atZone(zone).hour
                hourly[h] = clampScore(row.last)
            }
            val usage = usageHours.filter { it.packageName.isEmpty() && inDay(it.hour) }
            val own = usageHours.filter { it.packageName == ownPackage && ownPackage.isNotEmpty() && inDay(it.hour) }
            val dayImpacts = impacts.filter { inDay(it.hour) }
            val unlockEffect = dayImpacts.filter { it.packageName == StatisticsStore.UNLOCK_IMPACT_KEY }
                .sumOf { it.recovery - it.loss }
            val observed = dayImpacts.filter { it.packageName.isEmpty() }.sumOf { it.observedMillis }
            val offsetMinutes = zone.rules.getOffset(Instant.ofEpochMilli(dayStart)).totalSeconds / 60
            return DailySummary(
                pid = pid,
                date = date,
                tzOffsetMinutes = offsetMinutes,
                profile = profile,
                finalScore = clampScore(scores.last().last),
                avgScore = clampScore(scores.map { it.last }.average()),
                minScore = clampScore(scores.minOf { it.low }),
                maxScore = clampScore(scores.maxOf { it.high }),
                hourly = hourly,
                managedMinutes = roundTo10(usage.sumOf { it.managedMillis } / 60_000L),
                screenMinutes = roundTo10(usage.sumOf { it.usageMillis } / 60_000L),
                unlocks = usage.sumOf { it.unlocks ?: 0 },
                unlockEffect = (unlockEffect * 10).roundToInt() / 10.0,
                longestRestMinutes = roundTo10(longestRestMinutes),
                goalSet = goalSet,
                goalsMet = goalsMet.coerceIn(0, 3),
                streakBucket = streakBucket(streak),
                usagePeriod = usagePeriod(daysSinceFirstRecord),
                coveragePct = ((observed * 100.0) / (dayEnd - dayStart)).roundToInt().coerceIn(0, 100),
                imported = imported,
                device = device,
                appUse = AppUse(
                    opens = own.sumOf { it.opens }.coerceIn(0, 1000),
                    minutes = ((own.sumOf { it.usageMillis } + 30_000L) / 60_000L).toInt().coerceIn(0, 1440),
                    widgetPlaced = widgetPlaced,
                    widgetTaps = widgetTaps.coerceIn(0, 1000)
                ).takeIf { includeAppUse }
            )
        }

        private fun clampScore(value: Double): Int = value.roundToInt().coerceIn(1, 99)
    }
}
