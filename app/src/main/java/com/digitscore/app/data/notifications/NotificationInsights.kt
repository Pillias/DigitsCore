package com.digitscore.app.data.notifications

import com.digitscore.app.data.entity.AppDailyInteractionEntity
import com.digitscore.app.data.entity.NotificationEventEntity
import com.digitscore.app.model.AppCategoryPolicy
import com.digitscore.app.model.AppGrade
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/** 쓸데없는 알림 후보. 기준은 docs/NOTIFICATION_INSIGHTS.md 2절 */
enum class NotificationCandidate {
    /** 하루 평균이 많거나 내 알림의 큰 몫을 차지 */
    MANY,
    /** 알림이 와도 거의 열지 않음 */
    IGNORED,
    /** 알림은 계속 오는데 며칠째 열지 않음(알림 접근을 켜면 알림창에 실제로 남은 알림) */
    PILED,
    /** 알림 때문에 잠금을 풀었다가 7초 안에 닫음 */
    PULLED;

    fun label(english: Boolean): String = when (this) {
        MANY -> if (english) "Too many" else "많이 옴"
        IGNORED -> if (english) "Ignored" else "무시함"
        PILED -> if (english) "Piling up" else "쌓아 둠"
        PULLED -> if (english) "Pulls you in" else "끌려감"
    }
}

data class AppNotificationStat(
    val packageName: String,
    val count: Int,
    /** 알림 뒤 30분 안에 그 앱을 연 알림 수 */
    val opened: Int,
    val notificationUnlocks: Int,
    /** 알림이 부른 잠금 해제 중 7초 안에 닫은 수 */
    val quickNotificationUnlocks: Int,
    /** 알림창에 지금 남은 수(알림 접근을 켠 경우만, 아니면 null) */
    val activeNow: Int?,
    val oldestActiveAt: Long?,
    val lastOpenedAt: Long?,
    /** 같은 방식으로 센 이번 기간과 이전 기간 알림 수(비교할 수 없으면 null) */
    val comparableCount: Int?,
    val previousCount: Int?,
    /** 알림 종류(채널 ID)별 수, 많은 순. 알림 접근을 켠 경우만 */
    val channels: List<Pair<String, Int>>,
    val candidates: Set<NotificationCandidate>
) {
    val openedRatio: Float get() = if (count == 0) 0f else opened.toFloat() / count
}

data class NotificationDay(val date: LocalDate, val count: Int, val allNotifications: Boolean)

/** 알림 설정을 연 앱의 알림이 얼마나 줄었는지. 같은 길이([days]일)끼리 비교합니다. */
data class NotificationEffect(val packageName: String, val days: Int, val before: Int, val after: Int, val soundOnly: Boolean)

/** 주간 리포트의 알림 한 줄. [diffPerDay]는 그 전 주와 비교할 기록이 모자라면 null */
data class NotificationWeek(val perDay: Int, val diffPerDay: Int?, val soundOnly: Boolean)

data class NotificationReport(
    val start: Long,
    val end: Long,
    val total: Int,
    /**
     * 이전 같은 길이 기간과 같은 방식으로 센 합계. 기록이 모자라면 null.
     * 4주처럼 이전 기간이 보관 기간(30일)을 넘으면 최근 절반(2주)과 그 전 절반을 비교합니다([comparesHalves]).
     */
    val comparableTotal: Int?,
    val previousTotal: Int?,
    val apps: List<AppNotificationStat>,
    /** 제안할 앱(후보가 있고 '필수' 등급이 아닌 앱). 관리 등급 먼저, 그다음 알림 많은 순 */
    val suggestions: List<AppNotificationStat>,
    val days: List<NotificationDay>,
    /** 알림 접근으로 처음 기록한 시각. 이날부터 조용한 알림까지 셉니다 */
    val listenerSince: Long?,
    /** 기록이 시작된 시각(가장 이른 알림) */
    val dataSince: Long?,
    /** 이 기간 중 기록이 있던 날 수(하루 평균의 분모) */
    val recordedDays: Int = 0,
    /** 기간 전체가 아니라 최근 절반과 그 전 절반을 비교했는지 */
    val comparesHalves: Boolean = false,
    /** 조용한 알림을 빼고 소리·진동 알림끼리 비교했는지 */
    val comparesSoundOnly: Boolean = false,
    /** 설정을 연 뒤 알림이 줄어든 앱, 많이 줄어든 순 */
    val effects: List<NotificationEffect> = emptyList(),
    /** 알림 설정을 연 지 얼마 안 돼 제안을 쉬는 앱 수 */
    val pausedCount: Int = 0
)

object NotificationInsights {
    const val OPEN_WINDOW_MILLIS = 30 * 60_000L
    const val CANDIDATE_WINDOW_DAYS = 7
    const val MANY_PER_DAY = 20
    const val MANY_SHARE = 0.25f
    const val MANY_SHARE_MIN_COUNT = 14
    const val IGNORED_MIN_COUNT = 10
    const val IGNORED_MAX_OPEN_RATIO = 0.2f
    const val PILED_DAYS = 5
    const val PILED_MIN_DAYS_WITH_NOTIFICATIONS = 3
    const val PILED_ACTIVE_MIN = 3
    const val PILED_ACTIVE_AGE_MILLIS = 24 * 3_600_000L
    const val PULLED_MIN = 3
    /** 후보를 정하려면 이만큼 기록이 쌓여 있어야 합니다 */
    const val MIN_DATA_DAYS = 3
    const val DUPLICATE_WINDOW_MILLIS = 3_000L
    const val UPDATE_DEBOUNCE_MILLIS = 10_000L
    const val RETENTION_DAYS = 30
    /** 알림 설정을 연 앱은 이만큼 제안을 쉽니다. 7일 기준 후보가 모두 설정을 연 뒤 기록으로 바뀌는 때와 같습니다. */
    const val SUGGESTION_REST_DAYS = 7
    const val EFFECT_MIN_DAYS = 3
    const val EFFECT_MAX_DAYS = 7
    /** 설정을 연 뒤 이만큼 지나면 효과를 더 보여 주지 않습니다. */
    const val EFFECT_SHOWN_DAYS = 21
    /** 이만큼 넘게 남아 있으면 줄었다고 하지 않습니다. */
    const val EFFECT_MAX_REMAINING = 0.7f
    const val WEEK_MIN_DAYS = 3
    private const val DAY = 24 * 3_600_000L
    const val LOGICAL_DAY_START_HOUR = 5

    /** 줄이라고 권하지 않을 앱: '필수' 등급과 문자·메신저 */
    fun isEssential(packageName: String, grade: AppGrade): Boolean =
        grade == AppGrade.TOOL || AppCategoryPolicy.isMessengerPackage(packageName)

    /**
     * 알림 접근으로 받은 알림을 새로 셀지 정합니다. [lastPostedAt]·[lastStillShown]은 같은 알림 키의 마지막 기록입니다.
     * 잇따른 갱신(진행률 등)과, 아직 떠 있는 알림의 소리 없는 갱신은 세지 않습니다.
     * 지워진 뒤 같은 키로 다시 온 알림은 '한 번만 알림'이어도 새 알림입니다.
     */
    fun countsAsNew(lastPostedAt: Long?, lastStillShown: Boolean, onlyAlertOnce: Boolean, postedAt: Long): Boolean = when {
        lastPostedAt == null -> true
        postedAt - lastPostedAt < UPDATE_DEBOUNCE_MILLIS -> false
        else -> !(onlyAlertOnce && lastStillShown)
    }

    fun logicalDate(time: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(time).atZone(zone).minusHours(LOGICAL_DAY_START_HOUR.toLong()).toLocalDate()

    fun logicalDayStart(date: LocalDate, zone: ZoneId): Long =
        date.atTime(LOGICAL_DAY_START_HOUR, 0).atZone(zone).toInstant().toEpochMilli()

    /**
     * 사용 기록 알림(소리·진동·팝업)과 알림 접근 알림을 합칩니다.
     * 같은 앱에서 3초 안에 둘 다 있으면 같은 알림으로 보고 알림 접근 쪽만 남깁니다.
     */
    fun merge(events: List<NotificationEventEntity>): List<NotificationEventEntity> {
        val listener = events.filter { it.source == NotificationEventEntity.SOURCE_LISTENER }
        if (listener.isEmpty()) return events.sortedBy { it.postedAt }
        val byPkg = listener.groupBy { it.packageName }.mapValues { (_, v) -> v.map { it.postedAt }.sorted() }
        val usage = events.filter { it.source != NotificationEventEntity.SOURCE_LISTENER }.filter { u ->
            val times = byPkg[u.packageName] ?: return@filter true
            !hasNear(times, u.postedAt, DUPLICATE_WINDOW_MILLIS)
        }
        return (listener + usage).sortedBy { it.postedAt }
    }

    private fun hasNear(sorted: List<Long>, t: Long, window: Long): Boolean {
        var lo = 0
        var hi = sorted.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (sorted[mid] < t - window) lo = mid + 1 else hi = mid
        }
        return lo < sorted.size && sorted[lo] <= t + window
    }

    /**
     * @param events 최근 30일 알림 기록
     * @param sessionStarts 앱별 사용 시작 시각(최근 30일 상세 기록)
     * @param interactions 앱별 하루 집계(알림이 부른 잠금 해제)
     * @param excluded 제안에서 뺄 앱('필수' 등급)
     * @param preferred 먼저 제안할 앱('관리' 등급)
     * @param listenerConnected 알림 접근이 지금 연결돼 있는지
     * @param settingsOpenedAt 알림 설정을 연 앱과 시각([NotificationCutStore])
     */
    fun build(
        events: List<NotificationEventEntity>,
        sessionStarts: Map<String, List<Long>>,
        interactions: List<AppDailyInteractionEntity>,
        start: Long,
        now: Long,
        zone: ZoneId,
        excluded: Set<String> = emptySet(),
        preferred: Set<String> = emptySet(),
        listenerConnected: Boolean = false,
        settingsOpenedAt: Map<String, Long> = emptyMap()
    ): NotificationReport {
        val merged = merge(events)
        val listenerSince = events.filter { it.source == NotificationEventEntity.SOURCE_LISTENER }.minOfOrNull { it.postedAt }
        val dataSince = events.minOfOrNull { it.postedAt }
        val starts = sessionStarts.mapValues { (_, v) -> v.sorted() }

        // 이번 기간
        val inPeriod = merged.filter { it.postedAt in start until now }
        val span = (now - start).coerceAtLeast(1L)
        // 기록은 30일만 보관하므로, 이전 기간이 그보다 앞서면 이 기간을 반으로 나눠 비교합니다(4주 → 최근 2주와 그 전 2주).
        val halves = start - span < now - RETENTION_DAYS * DAY
        val halfDays = (span + 2 * DAY - 1) / (2 * DAY)
        val curStart = if (halves) now - halfDays * DAY else start
        val prevStart = if (halves) now - 2 * halfDays * DAY else start - span
        val canCompare = dataSince != null && dataSince <= prevStart
        // 이전 기간 전체를 알림 접근으로 셌을 때만 모든 알림으로 비교하고, 아니면 소리·진동 알림끼리 비교합니다.
        val compareAll = listenerSince != null && listenerSince <= prevStart
        val comparableEvents = if (compareAll) merged else events.filter { it.source == NotificationEventEntity.SOURCE_USAGE_EVENTS }
        val curComparable = comparableEvents.filter { it.postedAt in curStart until now }.groupingBy { it.packageName }.eachCount()
        val prevComparable = comparableEvents.filter { it.postedAt in prevStart until curStart }.groupingBy { it.packageName }.eachCount()

        val periodDates = run {
            val first = logicalDate(start, zone)
            val last = logicalDate(now - 1, zone)
            generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.map { it.toString() }.toSet()
        }
        val periodInteractions = interactions.filter { it.dateString in periodDates }.groupBy { it.packageName }

        val openListener = events.filter { it.source == NotificationEventEntity.SOURCE_LISTENER && it.removedAt == null }
            .groupBy { it.packageName }

        val candidateFlags = candidates(merged, starts, interactions, now, zone, listenerConnected, openListener)

        // 알림 기록이 있는 앱만 보여 줍니다(업데이트 전 잠금 해제 집계만 남은 앱은 0회로 보이지 않게).
        val pkgs = inPeriod.map { it.packageName }.toSet()
        val apps = pkgs.map { pkg ->
            val mine = inPeriod.filter { it.packageName == pkg }
            val pkgStarts = starts[pkg].orEmpty()
            val opened = mine.count { e -> openedAfter(pkgStarts, e.postedAt) }
            val rows = periodInteractions[pkg].orEmpty()
            val open = openListener[pkg].orEmpty()
            AppNotificationStat(
                packageName = pkg,
                count = mine.size,
                opened = opened,
                notificationUnlocks = rows.sumOf { it.notificationUnlockCount },
                quickNotificationUnlocks = rows.sumOf { it.notificationUnlockQuickCount },
                activeNow = if (listenerConnected) open.size else null,
                oldestActiveAt = if (listenerConnected) open.minOfOrNull { it.postedAt } else null,
                lastOpenedAt = pkgStarts.lastOrNull { it <= now },
                comparableCount = if (canCompare) curComparable[pkg] ?: 0 else null,
                previousCount = if (canCompare) prevComparable[pkg] ?: 0 else null,
                channels = mine.mapNotNull { it.channelId }.groupingBy { it }.eachCount()
                    .entries.sortedByDescending { it.value }.map { it.key to it.value },
                candidates = candidateFlags[pkg].orEmpty()
            )
        }.sortedWith(compareByDescending<AppNotificationStat> { it.count }.thenByDescending { it.notificationUnlocks })

        val resting = settingsOpenedAt.filterValues { now - it < SUGGESTION_REST_DAYS * DAY }.keys
        val wanted = candidateFlags.filter { (pkg, flags) -> flags.isNotEmpty() && pkg !in excluded }.keys
        val suggestions = (wanted - resting)
            .map { pkg -> apps.firstOrNull { it.packageName == pkg } ?: statFor(pkg, merged, starts, now, candidateFlags[pkg].orEmpty()) }
            .sortedWith(compareByDescending<AppNotificationStat> { it.packageName in preferred }.thenByDescending { it.count })

        val days = run {
            val first = logicalDate(start, zone)
            val last = logicalDate(now - 1, zone)
            val counts = inPeriod.groupingBy { logicalDate(it.postedAt, zone) }.eachCount()
            val listenerDays = events.filter { it.source == NotificationEventEntity.SOURCE_LISTENER }
                .map { logicalDate(it.postedAt, zone) }.toSet()
            generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }
                .map { NotificationDay(it, counts[it] ?: 0, it in listenerDays) }.toList()
        }

        return NotificationReport(
            start = start,
            end = now,
            total = inPeriod.size,
            comparableTotal = if (canCompare) curComparable.values.sum() else null,
            previousTotal = if (canCompare) prevComparable.values.sum() else null,
            apps = apps,
            suggestions = suggestions,
            days = days,
            listenerSince = listenerSince,
            dataSince = dataSince,
            recordedDays = dataSince?.let { since ->
                val sinceDate = logicalDate(since, zone)
                days.count { !it.date.isBefore(sinceDate) }
            } ?: 0,
            comparesHalves = halves,
            comparesSoundOnly = !compareAll && merged.any {
                it.source == NotificationEventEntity.SOURCE_LISTENER && it.postedAt in curStart until now
            },
            effects = effects(events, settingsOpenedAt, now),
            pausedCount = (wanted intersect resting).size
        )
    }

    private fun statFor(
        pkg: String,
        merged: List<NotificationEventEntity>,
        starts: Map<String, List<Long>>,
        now: Long,
        flags: Set<NotificationCandidate>
    ): AppNotificationStat {
        val week = merged.filter { it.packageName == pkg && it.postedAt >= now - CANDIDATE_WINDOW_DAYS * DAY }
        val pkgStarts = starts[pkg].orEmpty()
        return AppNotificationStat(
            pkg, week.size, week.count { openedAfter(pkgStarts, it.postedAt) }, 0, 0, null, null,
            pkgStarts.lastOrNull { it <= now }, null, null, emptyList(), flags
        )
    }

    internal fun openedAfter(sortedStarts: List<Long>, postedAt: Long): Boolean {
        var lo = 0
        var hi = sortedStarts.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (sortedStarts[mid] <= postedAt) lo = mid + 1 else hi = mid
        }
        return lo < sortedStarts.size && sortedStarts[lo] <= postedAt + OPEN_WINDOW_MILLIS
    }

    /** [from]부터 같은 방식으로 센 알림. 알림 접근이 그 뒤에 켜졌으면 소리·진동 알림끼리만 셉니다(두 번째 값 true). */
    private fun sameBasis(events: List<NotificationEventEntity>, from: Long): Pair<List<NotificationEventEntity>, Boolean> {
        val listenerSince = events.filter { it.source == NotificationEventEntity.SOURCE_LISTENER }.minOfOrNull { it.postedAt }
        if (listenerSince == null || listenerSince <= from) return merge(events) to false
        return events.filter { it.source == NotificationEventEntity.SOURCE_USAGE_EVENTS } to true
    }

    /** 알림 설정을 연 앱마다, 열기 전과 최근의 같은 날 수(3~7일)를 비교해 뚜렷이 줄어든 것만 돌려줍니다. */
    fun effects(events: List<NotificationEventEntity>, settingsOpenedAt: Map<String, Long>, now: Long): List<NotificationEffect> {
        val dataSince = events.minOfOrNull { it.postedAt } ?: return emptyList()
        return settingsOpenedAt.mapNotNull { (pkg, openedAt) ->
            val sinceOpened = (now - openedAt) / DAY
            if (sinceOpened > EFFECT_SHOWN_DAYS) return@mapNotNull null
            val days = minOf(sinceOpened, (openedAt - dataSince) / DAY, EFFECT_MAX_DAYS.toLong())
            if (days < EFFECT_MIN_DAYS) return@mapNotNull null
            val beforeStart = openedAt - days * DAY
            val (counted, soundOnly) = sameBasis(events, beforeStart)
            val mine = counted.filter { it.packageName == pkg }
            val before = mine.count { it.postedAt in beforeStart until openedAt }
            val after = mine.count { it.postedAt in now - days * DAY until now }
            if (before == 0 || after > before * EFFECT_MAX_REMAINING) null
            else NotificationEffect(pkg, days.toInt(), before, after, soundOnly)
        }.sortedByDescending { it.before - it.after }
    }

    /** [weekStart](월요일)부터 7일의 하루 평균 알림 수와 그 전 주 대비 차이. 온전히 기록한 날이 3일은 있어야 합니다. */
    fun week(events: List<NotificationEventEntity>, weekStart: LocalDate, zone: ZoneId): NotificationWeek? {
        val dataSince = events.minOfOrNull { it.postedAt } ?: return null
        fun recordedDays(first: LocalDate) = (0L until 7L).map { first.plusDays(it) }.filter { logicalDayStart(it, zone) >= dataSince }
        fun perDay(counted: List<NotificationEventEntity>, days: List<LocalDate>): Int {
            val dates = days.toSet()
            return (counted.count { logicalDate(it.postedAt, zone) in dates }.toFloat() / days.size).roundToInt()
        }
        val current = recordedDays(weekStart)
        if (current.size < WEEK_MIN_DAYS) return null
        val previous = recordedDays(weekStart.minusDays(7)).takeIf { it.size >= WEEK_MIN_DAYS }
        val (counted, soundOnly) = sameBasis(events, logicalDayStart((previous ?: current).first(), zone))
        val average = perDay(counted, current)
        return NotificationWeek(average, previous?.let { average - perDay(counted, it) }, soundOnly)
    }

    /** 최근 7일 기준 앱별 후보 */
    internal fun candidates(
        merged: List<NotificationEventEntity>,
        starts: Map<String, List<Long>>,
        interactions: List<AppDailyInteractionEntity>,
        now: Long,
        zone: ZoneId,
        listenerConnected: Boolean,
        openListener: Map<String, List<NotificationEventEntity>>
    ): Map<String, Set<NotificationCandidate>> {
        val dataSince = merged.minOfOrNull { it.postedAt } ?: return emptyMap()
        val dataDays = ((now - dataSince) / DAY).toInt()
        if (dataDays < MIN_DATA_DAYS) return emptyMap()
        val windowStart = now - CANDIDATE_WINDOW_DAYS * DAY
        val week = merged.filter { it.postedAt in windowStart until now }
        val total = week.size
        val divisorDays = dataDays.coerceAtMost(CANDIDATE_WINDOW_DAYS).coerceAtLeast(1)
        val weekDates = (0 until CANDIDATE_WINDOW_DAYS).map { logicalDate(now, zone).minusDays(it.toLong()).toString() }.toSet()
        val pulled = interactions.filter { it.dateString in weekDates }.groupBy { it.packageName }
            .mapValues { (_, rows) -> rows.sumOf { it.notificationUnlockQuickCount } }
        val piledStart = now - PILED_DAYS * DAY
        val result = mutableMapOf<String, MutableSet<NotificationCandidate>>()
        week.groupBy { it.packageName }.forEach { (pkg, list) ->
            val flags = mutableSetOf<NotificationCandidate>()
            val count = list.size
            val pkgStarts = starts[pkg].orEmpty()
            if (count.toFloat() / divisorDays >= MANY_PER_DAY ||
                (count >= MANY_SHARE_MIN_COUNT && total > 0 && count.toFloat() / total >= MANY_SHARE)
            ) flags += NotificationCandidate.MANY
            val opened = list.count { openedAfter(pkgStarts, it.postedAt) }
            if (count >= IGNORED_MIN_COUNT && opened.toFloat() / count < IGNORED_MAX_OPEN_RATIO) flags += NotificationCandidate.IGNORED
            val piled = if (listenerConnected) {
                val open = openListener[pkg].orEmpty()
                open.size >= PILED_ACTIVE_MIN && (open.minOfOrNull { it.postedAt } ?: now) <= now - PILED_ACTIVE_AGE_MILLIS
            } else {
                val daysWith = list.filter { it.postedAt >= piledStart }.map { logicalDate(it.postedAt, zone) }.toSet().size
                dataDays >= PILED_DAYS && daysWith >= PILED_MIN_DAYS_WITH_NOTIFICATIONS && pkgStarts.none { it in piledStart..now }
            }
            if (piled) flags += NotificationCandidate.PILED
            if (flags.isNotEmpty()) result[pkg] = flags
        }
        pulled.filter { it.value >= PULLED_MIN }.keys.forEach { pkg ->
            result.getOrPut(pkg) { mutableSetOf() } += NotificationCandidate.PULLED
        }
        return result
    }
}
