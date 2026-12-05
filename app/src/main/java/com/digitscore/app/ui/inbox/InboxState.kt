package com.digitscore.app.ui.inbox

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
    val hasNews: Boolean
)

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
    val benchmarkJoined by remember { BenchmarkStore.enabledState(context) }.collectAsState()
    val suggestions = InboxSuggestion.resolve(BenchmarkSync.isAvailable, benchmarkJoined)
    // openedAt이 바뀌면(알림함을 열면) 본 적 있음이 저장된 뒤라 다시 읽어 점을 끕니다.
    val unseen = remember(suggestions, openedAt) { suggestions.any { !InboxStore.suggestionSeen(context, it) } }
    return InboxState(issues, suggestions, InboxStore.hasNews(latestAt, openedAt, issues.isNotEmpty(), unseen))
}
