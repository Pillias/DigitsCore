package com.digitscore.app.data.inbox

import android.content.Context
import com.digitscore.app.data.DigitsDatabase
import com.digitscore.app.data.entity.InboxItemEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 알림함에 남기는 종류. 이름은 DB에 그대로 저장되니 바꾸지 않습니다. */
enum class InboxKind { UPDATE, GUIDANCE, SIGNAL, GOAL, WEEKLY }

/**
 * 앱 알림함 기록. 시스템 알림을 놓쳐도 앱 안에서 다시 볼 수 있게 남깁니다.
 * - 기기 안(암호화 DB)에만 두고 30일 지나면 지웁니다.
 * - 자주 생기는 종류(지수 안내·화면 신호등)는 하루 한 줄로 묶어 횟수만 늘립니다.
 * - 알림함을 열면 '새 소식' 점이 꺼집니다. 숫자로 재촉하지 않습니다.
 */
object InboxStore {
    const val RETENTION_DAYS = 30L
    private const val PREFS = "inbox"
    private const val KEY_OPENED_AT = "last_opened_at"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val openedAt = MutableStateFlow<Long?>(null)

    /** 하루 한 줄로 묶는 종류 */
    fun groupsDaily(kind: InboxKind): Boolean = kind == InboxKind.GUIDANCE || kind == InboxKind.SIGNAL

    /**
     * 묶음 열쇠. 하루 묶음 종류는 날짜, 그 밖에는 호출한 쪽이 준 [key](같은 일을 두 번 남기지 않게)를 씁니다.
     */
    fun groupKey(kind: InboxKind, day: LocalDate, key: String?): String = when {
        groupsDaily(kind) -> "${kind.name}:$day"
        key != null -> "${kind.name}:$key"
        else -> "${kind.name}:$day:${System.nanoTime()}"
    }

    /** 알림을 띄우는 곳에서 부릅니다. 실패해도 알림 자체에는 영향을 주지 않습니다. */
    fun record(
        context: Context,
        kind: InboxKind,
        title: String,
        body: String,
        key: String? = null,
        now: Long = System.currentTimeMillis()
    ) {
        val appContext = context.applicationContext
        scope.launch {
            runCatching {
                val day = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
                val dao = DigitsDatabase.getInstance(appContext).inboxDao()
                dao.record(
                    InboxItemEntity(
                        kind = kind.name,
                        groupKey = groupKey(kind, day, key),
                        title = title,
                        body = body,
                        firstAt = now,
                        createdAt = now
                    ),
                    merge = groupsDaily(kind)
                )
                dao.pruneBefore(now - RETENTION_DAYS * 24 * 3600_000L)
            }
        }
    }

    fun lastOpenedAt(context: Context): StateFlow<Long?> {
        if (openedAt.value == null) {
            openedAt.value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_OPENED_AT, 0L)
        }
        return openedAt.asStateFlow()
    }

    fun markOpened(context: Context, now: Long = System.currentTimeMillis()) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(KEY_OPENED_AT, now).apply()
        openedAt.value = now
    }

    /** 새 소식 점: 마지막으로 알림함을 연 뒤에 생긴 기록, 지금 고칠 일, 아직 본 적 없는 기능 안내가 있을 때 */
    fun hasNews(latestAt: Long?, openedAt: Long?, hasIssues: Boolean, hasUnseenSuggestion: Boolean = false): Boolean =
        hasIssues || hasUnseenSuggestion || (latestAt != null && latestAt > (openedAt ?: 0L))

    private fun seenKey(s: InboxSuggestion) = "suggestion_seen_${s.name}"

    /** 알림함에서 이 기능 안내를 본 적이 있는지. 첫 화면 팝업도 이 값을 보고 건너뜁니다. */
    fun suggestionSeen(context: Context, s: InboxSuggestion): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(seenKey(s), false)

    fun markSuggestionsSeen(context: Context, shown: Collection<InboxSuggestion>) {
        if (shown.isEmpty()) return
        val e = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        shown.forEach { e.putBoolean(seenKey(it), true) }
        e.apply()
    }

    private const val KEY_TIP_SEEN_WEEK = "notification_tip_seen_week"
    private const val KEY_TIP_DISMISSED_WEEK = "notification_tip_dismissed_week"

    /** '줄여 볼 알림' 제안은 주마다 한 번. 예: 2026-W51 */
    fun weekKey(date: LocalDate): String {
        val week = date.get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        val year = date.get(java.time.temporal.IsoFields.WEEK_BASED_YEAR)
        return "%d-W%02d".format(year, week)
    }

    fun notificationTipSeen(context: Context, week: String): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TIP_SEEN_WEEK, null) == week

    fun markNotificationTipSeen(context: Context, week: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_TIP_SEEN_WEEK, week).apply()
    }

    /** '관심 없음'은 그 주만 숨깁니다. 다음 주에 새 후보가 있으면 다시 보입니다. */
    fun notificationTipDismissed(context: Context, week: String): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TIP_DISMISSED_WEEK, null) == week

    fun dismissNotificationTip(context: Context, week: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_TIP_DISMISSED_WEEK, week).apply()
    }

    /** 알림함에서 밀어서 지운 한 줄. 되돌리기는 [restore]로 같은 줄을 다시 넣습니다. */
    suspend fun delete(context: Context, item: InboxItemEntity) {
        DigitsDatabase.getInstance(context.applicationContext).inboxDao().delete(item.id)
    }

    suspend fun restore(context: Context, item: InboxItemEntity) {
        DigitsDatabase.getInstance(context.applicationContext).inboxDao().upsert(item)
    }

    suspend fun clearAll(context: Context) {
        DigitsDatabase.getInstance(context.applicationContext).inboxDao().deleteAll()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        openedAt.value = 0L
    }
}
