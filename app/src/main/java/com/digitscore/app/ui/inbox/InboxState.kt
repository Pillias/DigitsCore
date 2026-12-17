package com.digitscore.app.ui.inbox

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.digitscore.app.data.DigitsDatabase
import com.digitscore.app.data.UsageStatsHelper
import com.digitscore.app.data.inbox.InboxIssue
import com.digitscore.app.data.inbox.InboxStore
import com.digitscore.app.data.inbox.InboxSuggestion
import com.digitscore.app.data.benchmark.BenchmarkStore
import com.digitscore.app.data.benchmark.BenchmarkSync
import com.digitscore.app.notification.EdgeLightingOverlayManager

data class InboxState(
    val issues: List<InboxIssue>,
    val suggestions: List<InboxSuggestion>,
    val hasNews: Boolean,
    val notificationTip: NotificationTip? = null
)

/** 알림함 '줄여 볼 알림' 한 줄(주 1회). [appNames]는 많이 보이는 순서 앞 두 개 */
data class NotificationTip(val week: String, val count: Int, val appNames: List<String>)

/**
 * 홈 '알림' 버튼의 점과 알림함 위쪽 '확인할 것'.
 * 앱으로 돌아올 때마다(설정에서 권한을 켜고 온 경우 포함) 다시 확인합니다.
 */
@Composable
fun rememberInboxState(): InboxState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val db = remember { DigitsDatabase.getInstance(context) }
    val settings by remember { db.settingsDao().getSettingsFlow() }.collectAsState(initial = null)
    val latestAt by remember { db.inboxDao().observeLatestAt() }.collectAsState(initial = null)
    val openedAt by remember { InboxStore.lastOpenedAt(context) }.collectAsState()
    val issues = remember(resumeTick, settings?.isTrackingEnabled) {
        InboxIssue.resolve(
            trackingEnabled = settings?.isTrackingEnabled == true,
            hasUsageAccess = UsageStatsHelper.hasUsageStatsPermission(context),
            notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled(),
            signalEnabled = EdgeLightingOverlayManager.isTurnedOnByUser(context),
            canDrawOverlays = Settings.canDrawOverlays(context)
        )
    }
    val notificationTip by produceState<NotificationTip?>(null, resumeTick, openedAt) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { loadNotificationTip(context) }.getOrNull()
        }
    }
    val benchmarkJoined by remember { BenchmarkStore.enabledState(context) }.collectAsState()
    val suggestions = InboxSuggestion.resolve(BenchmarkSync.isAvailable, benchmarkJoined)
    // openedAt이 바뀌면(알림함을 열면) 본 적 있음이 저장된 뒤라 다시 읽어 점을 끕니다.
    val unseen = remember(suggestions, openedAt) { suggestions.any { !InboxStore.suggestionSeen(context, it) } }
    val tip = notificationTip
    val tipUnseen = tip != null && !InboxStore.notificationTipSeen(context, tip.week)
    return InboxState(issues, suggestions, InboxStore.hasNews(latestAt, openedAt, issues.isNotEmpty(), unseen || tipUnseen), tip)
}

/** 최근 7일 기준 줄여 볼 알림. 그 주에 '관심 없음'을 눌렀거나 후보가 없으면 null */
private suspend fun loadNotificationTip(context: android.content.Context): NotificationTip? {
    val now = System.currentTimeMillis()
    val zone = java.time.ZoneId.systemDefault()
    val week = InboxStore.weekKey(com.digitscore.app.data.notifications.NotificationInsights.logicalDate(now, zone))
    if (InboxStore.notificationTipDismissed(context, week)) return null
    val report = com.digitscore.app.data.notifications.NotificationInsightsRepository.load(
        context, now - com.digitscore.app.data.notifications.NotificationInsights.CANDIDATE_WINDOW_DAYS * 24 * 3_600_000L, now
    )
    if (report.suggestions.isEmpty()) return null
    return NotificationTip(
        week,
        report.suggestions.size,
        report.suggestions.take(2).map { com.digitscore.app.data.notifications.NotificationInsightsRepository.appLabel(context, it.packageName) }
    )
}
