package com.digitscore.app.ui.inbox

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.digitscore.app.data.DigitsDatabase
import com.digitscore.app.data.entity.InboxItemEntity
import com.digitscore.app.data.inbox.InboxIssue
import com.digitscore.app.data.inbox.InboxKind
import com.digitscore.app.data.inbox.InboxStore
import com.digitscore.app.data.inbox.InboxSuggestion
import com.digitscore.app.i18n.AppLocale
import com.digitscore.app.ui.components.MoreLink
import com.digitscore.app.ui.theme.DigitsShape
import com.digitscore.app.ui.theme.DigitsTextSize
import com.digitscore.app.ui.theme.tile
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * 앱 알림함. 위에는 지금 고칠 일(권한 등), 아래에는 지난 30일 동안 받은 알림을 날짜별로 보여 줍니다.
 * 열면 '새 소식' 점이 꺼집니다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxDialog(
    issues: List<InboxIssue>,
    suggestions: List<InboxSuggestion>,
    onDismiss: () -> Unit,
    onOpenWeeklyReport: () -> Unit,
    notificationTip: NotificationTip? = null,
    onOpenNotificationStats: () -> Unit = {}
) {
    val context = LocalContext.current
    val english = AppLocale.isEnglish(context)
    val items by remember { DigitsDatabase.getInstance(context).inboxDao().observeAll() }
        .collectAsState(initial = null)
    var showHistory by remember { mutableStateOf(false) }
    var joinSuggestion by remember { mutableStateOf<InboxSuggestion?>(null) }
    var tipHidden by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    // 되돌린 줄은 새 열쇠로 다시 그려야 밀어 둔 상태가 남지 않습니다.
    val restoredTimes = remember { mutableStateMapOf<Long, Int>() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        // 본 적 있음을 먼저 저장해야, 열린 시각이 바뀔 때 새 소식 점이 함께 꺼집니다.
        InboxStore.markSuggestionsSeen(context, suggestions)
        notificationTip?.let { InboxStore.markNotificationTipSeen(context, it.week) }
        InboxStore.markOpened(context)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            if (english) "Inbox" else "알림함",
                            fontWeight = FontWeight.Bold,
                            fontSize = DigitsTextSize.headline
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, if (english) "Back" else "뒤로")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
            },
            // 이 창에서는 시스템 바 여백 값이 0으로 와서, 아래 탐색 막대에 가리지 않게 고정 여백을 둡니다.
            snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = 56.dp)) },
            containerColor = MaterialTheme.colorScheme.background
        ) { padding ->
            val list = items
            val grouped = remember(list) { list.orEmpty().groupBy { dayOf(it.createdAt) } }
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (issues.isNotEmpty()) {
                    item(key = "issues-title") { SectionTitle(if (english) "Needs a look" else "확인할 것") }
                    items(issues, key = { "issue-${it.name}" }) { issue -> IssueRow(issue, english) }
                }
                if (suggestions.isNotEmpty()) {
                    item(key = "suggestions-title") { SectionTitle(if (english) "Worth a try" else "써 볼 만한 기능") }
                    items(suggestions, key = { "suggestion-${it.name}" }) { s ->
                        SuggestionRow(s, english) { joinSuggestion = s }
                    }
                }
                val tip = notificationTip?.takeIf { !tipHidden }
                if (tip != null) {
                    item(key = "notification-tip-title") { SectionTitle(if (english) "Notifications to cut down" else "줄여 볼 알림") }
                    item(key = "notification-tip") {
                        NotificationTipRow(
                            tip, english,
                            onOpen = onOpenNotificationStats,
                            onNotInterested = {
                                InboxStore.dismissNotificationTip(context, tip.week)
                                tipHidden = true
                            }
                        )
                    }
                }
                if (list != null && list.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            if (english) "Nothing yet. Index notices, screen traffic lights, goals and weekly reports stay here for 30 days."
                            else "아직 소식이 없습니다. 지수 안내, 화면 신호등, 목표, 주간 리포트가 여기에 30일 동안 남습니다.",
                            fontSize = DigitsTextSize.body,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    }
                }
                grouped.forEach { (day, dayItems) ->
                    item(key = "day-$day") { SectionTitle(dayLabel(day, english)) }
                    items(dayItems, key = { "${it.id}-${restoredTimes[it.id] ?: 0}" }) { item ->
                        // 옆으로 밀면 지웁니다. 아래 '되돌리기'로 같은 줄을 다시 넣습니다.
                        val swipe = rememberSwipeToDismissBoxState(confirmValueChange = { value ->
                            if (value != SwipeToDismissBoxValue.Settled) {
                                scope.launch {
                                    InboxStore.delete(context, item)
                                    snackbar.currentSnackbarData?.dismiss()
                                    val result = snackbar.showSnackbar(
                                        message = if (english) "Deleted" else "지웠어요",
                                        actionLabel = if (english) "Undo" else "되돌리기",
                                        duration = SnackbarDuration.Long
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        restoredTimes[item.id] = (restoredTimes[item.id] ?: 0) + 1
                                        InboxStore.restore(context, item)
                                    }
                                }
                                true
                            } else false
                        })
                        SwipeToDismissBox(
                            state = swipe,
                            backgroundContent = {
                                Box(
                                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant, DigitsShape.md)
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = if (swipe.dismissDirection == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd
                                ) {
                                    Text(
                                        if (english) "Delete" else "지우기",
                                        fontSize = DigitsTextSize.label,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        ) {
                            ItemRow(
                                item = item,
                                english = english,
                                onClick = when (runCatching { InboxKind.valueOf(item.kind) }.getOrNull()) {
                                    InboxKind.UPDATE -> ({ showHistory = true })
                                    InboxKind.WEEKLY -> onOpenWeeklyReport
                                    else -> null
                                }
                            )
                        }
                    }
                }
                item(key = "footer") {
                    Column(modifier = Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MoreLink(if (english) "Update history" else "업데이트 기록") { showHistory = true }
                        Text(
                            if (english) "Kept on this phone only and deleted after 30 days. Swipe a line to delete it."
                            else "이 휴대폰에만 남고 30일이 지나면 지워집니다. 한 줄을 옆으로 밀면 지울 수 있습니다.",
                            fontSize = DigitsTextSize.caption,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
    when (joinSuggestion) {
        InboxSuggestion.BENCHMARK -> com.digitscore.app.ui.settings.BenchmarkJoinDialog(
            isEn = english,
            onDismiss = { joinSuggestion = null },
            onJoin = { profile ->
                com.digitscore.app.data.benchmark.BenchmarkStore.join(context, profile, LocalDate.now(), System.currentTimeMillis())
                com.digitscore.app.service.BenchmarkJobService.runSoon(context)
                joinSuggestion = null
            }
        )
        null -> Unit
    }
    if (showHistory) {
        com.digitscore.app.ui.settings.UpdateHistoryDialog(onDismiss = { showHistory = false })
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        fontSize = DigitsTextSize.emphasis,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
    )
}

@Composable
private fun IssueRow(issue: InboxIssue, english: Boolean) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer, DigitsShape.md)
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.ErrorOutline, contentDescription = null,
            tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                issue.title(english), fontSize = DigitsTextSize.bodyLarge, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                issue.body(english), fontSize = DigitsTextSize.label,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
        TextButton(onClick = { openIssueSettings(context, issue) }) {
            Text(if (english) "Fix" else "켜기", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
        }
    }
}

@Composable
private fun SuggestionRow(suggestion: InboxSuggestion, english: Boolean, onAction: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.tile, DigitsShape.md)
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.Groups, contentDescription = null,
            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(suggestion.title(english), fontSize = DigitsTextSize.bodyLarge, fontWeight = FontWeight.Bold)
            Text(
                suggestion.body(english), fontSize = DigitsTextSize.label,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = onAction) {
            Text(suggestion.action(english), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun NotificationTipRow(tip: NotificationTip, english: Boolean, onOpen: () -> Unit, onNotInterested: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.tile, DigitsShape.md)
            .clickable(onClick = onOpen)
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.NotificationsActive, contentDescription = null,
            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                if (english) "${tip.count} apps worth cutting down" else "줄여 볼 알림 ${tip.count}개",
                fontSize = DigitsTextSize.bodyLarge, fontWeight = FontWeight.Bold
            )
            Text(
                tip.appNames.joinToString(", ") + if (english) " · last 7 days" else " · 최근 7일 기준",
                fontSize = DigitsTextSize.label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            TextButton(onClick = onOpen) { Text(if (english) "Take a look" else "살펴보기", fontWeight = FontWeight.Bold) }
            TextButton(onClick = onNotInterested) {
                Text(if (english) "Not interested" else "관심 없음", fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ItemRow(item: InboxItemEntity, english: Boolean, onClick: (() -> Unit)?) {
    val kind = runCatching { InboxKind.valueOf(item.kind) }.getOrNull()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.tile, DigitsShape.md)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(Modifier.padding(top = 2.dp)) {
            Icon(
                kindIcon(kind), contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.title, fontSize = DigitsTextSize.bodyLarge, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    timeLabel(item, english), fontSize = DigitsTextSize.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (item.body.isNotBlank()) {
                Text(
                    item.body, fontSize = DigitsTextSize.label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun kindIcon(kind: InboxKind?): ImageVector = when (kind) {
    InboxKind.UPDATE -> Icons.Rounded.NewReleases
    InboxKind.GUIDANCE -> Icons.Rounded.Lightbulb
    InboxKind.SIGNAL -> Icons.Rounded.Traffic
    InboxKind.GOAL -> Icons.Rounded.Flag
    InboxKind.WEEKLY -> Icons.Rounded.CalendarMonth
    null -> Icons.Rounded.Lightbulb
}

private fun dayOf(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

private fun dayLabel(day: LocalDate, english: Boolean): String {
    val today = LocalDate.now()
    return when (day) {
        today -> if (english) "Today" else "오늘"
        today.minusDays(1) -> if (english) "Yesterday" else "어제"
        else -> if (english) day.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH))
        else day.format(DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREAN))
    }
}

/** 하루 묶음은 '처음–마지막 시각 · n회', 그 밖에는 시각만 */
private fun timeLabel(item: InboxItemEntity, english: Boolean): String {
    val fmt = DateTimeFormatter.ofPattern("HH:mm")
    val zone = ZoneId.systemDefault()
    val last = Instant.ofEpochMilli(item.createdAt).atZone(zone).format(fmt)
    if (item.count <= 1) return last
    val first = Instant.ofEpochMilli(item.firstAt).atZone(zone).format(fmt)
    return if (english) "$first–$last · ${item.count}" else "$first–$last · ${item.count}회"
}

private fun openIssueSettings(context: Context, issue: InboxIssue) {
    val pkg = context.packageName
    val intent = when (issue) {
        InboxIssue.USAGE_ACCESS -> { com.digitscore.app.ui.onboarding.launchUsageAccessSettings(context); return }
        InboxIssue.NOTIFICATIONS -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
        InboxIssue.OVERLAY -> Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$pkg"))
    }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }.onFailure {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
