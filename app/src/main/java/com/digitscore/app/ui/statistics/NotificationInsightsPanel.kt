package com.digitscore.app.ui.statistics

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.digitscore.app.data.notifications.AppNotificationStat
import com.digitscore.app.data.notifications.NotificationAccess
import com.digitscore.app.data.notifications.NotificationCandidate
import com.digitscore.app.data.notifications.NotificationInsights
import com.digitscore.app.data.notifications.NotificationInsightsRepository
import com.digitscore.app.data.notifications.NotificationEffect
import com.digitscore.app.data.notifications.NotificationReport
import com.digitscore.app.i18n.AppLocale
import com.digitscore.app.ui.theme.DigitsShape
import com.digitscore.app.ui.theme.DigitsTextSize
import com.digitscore.app.ui.theme.tile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/** 알림 화면 기간 */
enum class NotificationPeriod(val days: Int) { TODAY(1), WEEK(7), FOUR_WEEKS(28) }

private const val PREFS = "notification_insights"
private const val KEY_ACCESS_TIP_CLOSED = "access_tip_closed"

private data class Loaded(val report: NotificationReport, val labels: Map<String, String>, val accessOn: Boolean, val connected: Boolean)

/**
 * 통계 > 알림. 앱별로 알림이 몇 번 오는지, 쓸데없는 알림 후보, 필요 없는 종류를 골라 끄는 창.
 * 알림 접근을 켜면 조용한 알림까지 세고 알림 종류별로 끄거나 쌓인 알림을 치울 수 있습니다.
 */
@Composable
fun NotificationInsightsPanel(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val english = AppLocale.isEnglish(context)
    var period by rememberSaveable { mutableStateOf(NotificationPeriod.WEEK) }
    var tick by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<AppNotificationStat?>(null) }
    var showAccessInfo by remember { mutableStateOf(false) }
    var showAllApps by remember(period) { mutableStateOf(false) }
    var tipClosed by remember {
        mutableStateOf(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ACCESS_TIP_CLOSED, false))
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val loaded by produceState<Loaded?>(null, period, tick) {
        value = withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            val today = NotificationInsights.logicalDate(now, zone)
            val start = NotificationInsights.logicalDayStart(today.minusDays((period.days - 1).toLong()), zone)
            val report = NotificationInsightsRepository.load(context, start, now)
            val pkgs = ((report.apps + report.suggestions).map { it.packageName } + report.effects.map { it.packageName }).toSet()
            Loaded(
                report,
                pkgs.associateWith { NotificationInsightsRepository.appLabel(context, it) },
                NotificationAccess.isEnabled(context),
                NotificationAccess.isConnected(context)
            )
        }
    }

    Column(modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NotificationPeriod.entries.forEach { p ->
                FilterChip(
                    selected = period == p,
                    onClick = { period = p },
                    label = {
                        Text(
                            when (p) {
                                NotificationPeriod.TODAY -> if (english) "Today" else "오늘"
                                NotificationPeriod.WEEK -> if (english) "7 days" else "7일"
                                NotificationPeriod.FOUR_WEEKS -> if (english) "4 weeks" else "4주"
                            },
                            maxLines = 1, softWrap = false
                        )
                    }
                )
            }
        }
        val data = loaded
        if (data == null) {
            Text(if (english) "Loading" else "불러오는 중", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = DigitsTextSize.body)
            return@Column
        }
        val report = data.report
        Summary(report, period, data.connected, english)
        if (period != NotificationPeriod.TODAY && report.days.size > 1) DayBars(report, english)

        if (report.effects.isNotEmpty()) {
            Text(if (english) "Fewer notifications" else "줄어든 알림", fontWeight = FontWeight.Bold, fontSize = DigitsTextSize.titleLarge)
            Column(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.tile, DigitsShape.md).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                report.effects.take(5).forEach { EffectRow(it, data.labels[it.packageName] ?: it.packageName, english) }
                Text(
                    if (english) "Before you opened the app's notification settings, compared with the latest days."
                    else "알림 설정을 열기 전과 최근을 같은 날 수로 비교해요.",
                    fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (report.suggestions.isNotEmpty()) {
            Text(if (english) "Worth cutting down" else "줄여 볼 알림", fontWeight = FontWeight.Bold, fontSize = DigitsTextSize.titleLarge)
            Text(
                if (english) "Based on the last 7 days. Calls, messengers and essential apps such as banking are left out. You choose which kinds to turn off."
                else "최근 7일 기준이에요. 전화·메신저와 은행 같은 '필수' 앱은 빼고 보여 줘요. 어떤 종류를 끌지는 직접 골라요.",
                fontSize = DigitsTextSize.label, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            report.suggestions.take(5).forEach { stat ->
                SuggestionRow(stat, data.labels[stat.packageName] ?: stat.packageName, english, onOpen = { selected = stat })
            }
        } else if (report.dataSince == null || System.currentTimeMillis() - report.dataSince < NotificationInsights.MIN_DATA_DAYS * 24 * 3_600_000L) {
            Text(
                if (english) "Suggestions appear after about 3 days of records."
                else "알림 기록이 3일쯤 쌓이면 줄여 볼 알림을 골라 드려요.",
                fontSize = DigitsTextSize.label, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (report.pausedCount > 0) {
            Text(
                if (english) "Not suggesting ${report.pausedCount} ${if (report.pausedCount == 1) "app" else "apps"} for 7 days after you opened the settings."
                else "알림 설정을 연 앱 ${report.pausedCount}개는 7일 동안 제안하지 않아요.",
                fontSize = DigitsTextSize.label, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Text(if (english) "By app" else "앱별 알림", fontWeight = FontWeight.Bold, fontSize = DigitsTextSize.titleLarge)
        if (report.apps.isEmpty()) {
            Text(
                if (english) "No notifications recorded in this period." else "이 기간에 기록된 알림이 없어요.",
                fontSize = DigitsTextSize.body, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val maxCount = report.apps.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
        val shown = if (showAllApps) report.apps else report.apps.take(8)
        shown.forEach { stat ->
            AppRow(stat, data.labels[stat.packageName] ?: stat.packageName, maxCount, english) { selected = stat }
        }
        if (report.apps.size > 8) {
            TextButton(onClick = { showAllApps = !showAllApps }, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (!showAllApps) (if (english) "Show ${report.apps.size - 8} more apps" else "나머지 ${report.apps.size - 8}개 앱 더보기")
                    else (if (english) "Collapse apps" else "앱 목록 접기")
                )
            }
        }

        AccessCard(
            accessOn = data.accessOn,
            connected = data.connected,
            tipClosed = tipClosed,
            english = english,
            onTurnOn = { showAccessInfo = true },
            onManage = { NotificationAccess.openAccessSettings(context) },
            onCloseTip = {
                tipClosed = true
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ACCESS_TIP_CLOSED, true).apply()
            }
        )
        Spacer(Modifier.height(8.dp))
    }

    selected?.let { stat ->
        AppNotificationDialog(
            stat = stat,
            label = loaded?.labels?.get(stat.packageName) ?: stat.packageName,
            connected = loaded?.connected == true,
            period = period,
            english = english,
            onDismiss = { selected = null },
            onCleared = { tick++ }
        )
    }
    if (showAccessInfo) {
        AccessInfoDialog(english, onDismiss = { showAccessInfo = false }) {
            showAccessInfo = false
            NotificationAccess.openAccessSettings(context)
        }
    }
}

private fun periodWord(period: NotificationPeriod, english: Boolean): String = when (period) {
    NotificationPeriod.TODAY -> if (english) "yesterday at this time" else "어제 이 시각까지"
    NotificationPeriod.WEEK -> if (english) "the 7 days before" else "그 전 7일"
    NotificationPeriod.FOUR_WEEKS -> if (english) "the 2 weeks before" else "그 전 2주"
}

private fun count(n: Int, english: Boolean) = if (english) "$n" else "${n}회"

@Composable
private fun Summary(report: NotificationReport, period: NotificationPeriod, connected: Boolean, english: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val title = when (period) {
            NotificationPeriod.TODAY -> if (english) "Notifications today" else "오늘 알림"
            NotificationPeriod.WEEK -> if (english) "Notifications in 7 days" else "7일 알림"
            NotificationPeriod.FOUR_WEEKS -> if (english) "Notifications in 4 weeks" else "4주 알림"
        }
        Text(title, fontSize = DigitsTextSize.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(count(report.total, english), fontSize = DigitsTextSize.display, fontWeight = FontWeight.Bold)
            if (period != NotificationPeriod.TODAY && report.recordedDays > 0) {
                val perDay = report.total.toFloat() / report.recordedDays
                Text(
                    if (english) "${perDay.roundToInt()} a day" else "하루 평균 ${perDay.roundToInt()}회",
                    fontSize = DigitsTextSize.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
        }
        val cur = report.comparableTotal
        val prev = report.previousTotal
        if (cur != null && prev != null) {
            val diff = cur - prev
            val pct = if (prev > 0) (diff * 100f / prev).roundToInt() else null
            val sign = if (diff > 0) "+" else ""
            Text(
                buildString {
                    append(
                        if (report.comparesHalves) {
                            if (english) "Last 2 weeks compared with ${periodWord(period, english)}: $prev to $cur"
                            else "${periodWord(period, english)} ${prev}회 → 최근 2주 ${cur}회"
                        } else {
                            if (english) "Compared with ${periodWord(period, english)}: $prev to $cur"
                            else "${periodWord(period, english)} ${prev}회 → ${cur}회"
                        }
                    )
                    if (pct != null) append(" ($sign$pct%)")
                    if (report.comparesSoundOnly) append(if (english) ", sound and vibration only" else ", 소리·진동 알림끼리 비교")
                },
                fontSize = DigitsTextSize.label,
                color = if (diff <= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            if (connected) {
                if (english) "Counting every notification, including silent ones. Titles and messages are never read."
                else "조용한 알림까지 모든 알림을 세어요. 제목과 내용은 읽지 않아요."
            } else {
                if (english) "Counts notifications that made a sound, vibration or pop-up."
                else "소리·진동·팝업이 있었던 알림만 세어요."
            },
            fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DayBars(report: NotificationReport, english: Boolean) {
    val days = report.days
    val max = days.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
    val primary = MaterialTheme.colorScheme.primary
    val soft = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    val track = MaterialTheme.colorScheme.tile
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.fillMaxWidth().height(72.dp)) {
            val gap = 3.dp.toPx()
            val w = ((size.width - gap * (days.size - 1)) / days.size).coerceAtLeast(1f)
            days.forEachIndexed { i, d ->
                val x = i * (w + gap)
                drawRoundRect(track, Offset(x, 0f), Size(w, size.height), CornerRadius(2.dp.toPx()))
                val h = size.height * d.count / max
                if (h > 0f) {
                    drawRoundRect(if (d.allNotifications) primary else soft, Offset(x, size.height - h), Size(w, h), CornerRadius(2.dp.toPx()))
                }
            }
        }
        val fmt = DateTimeFormatter.ofPattern("M/d")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(days.first().date.format(fmt), fontSize = DigitsTextSize.chart, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(days.last().date.format(fmt), fontSize = DigitsTextSize.chart, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val firstAll = days.firstOrNull { it.allNotifications }
        if (firstAll != null && days.any { !it.allNotifications }) {
            Text(
                if (english) "Darker bars: every notification counted (from ${firstAll.date.format(fmt)})"
                else "진한 막대: 모든 알림을 센 날 (${firstAll.date.format(fmt)}부터)",
                fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CandidateTags(stat: AppNotificationStat, english: Boolean) {
    if (stat.candidates.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        NotificationCandidate.entries.filter { it in stat.candidates }.forEach { c ->
            Text(
                c.label(english),
                fontSize = DigitsTextSize.caption,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.tertiaryContainer, DigitsShape.xs)
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }
    }
}

private fun reasonLine(stat: AppNotificationStat, english: Boolean): String {
    val parts = mutableListOf<String>()
    val openPct = (stat.openedRatio * 100).roundToInt()
    parts += if (english) "${stat.count} notifications, opened $openPct%" else "알림 ${stat.count}회, 열어 본 비율 $openPct%"
    if (stat.quickNotificationUnlocks > 0) {
        parts += if (english) "closed within 7s after unlocking ${stat.quickNotificationUnlocks} times"
        else "잠금 해제 뒤 7초 안에 닫음 ${stat.quickNotificationUnlocks}회"
    }
    stat.activeNow?.takeIf { it > 0 }?.let { parts += if (english) "$it still in the shade" else "알림창에 ${it}개 남음" }
    return parts.joinToString(" · ")
}

@Composable
private fun SuggestionRow(stat: AppNotificationStat, label: String, english: Boolean, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.tile, DigitsShape.md)
            .clickable(onClick = onOpen)
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, fontSize = DigitsTextSize.bodyLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            CandidateTags(stat, english)
            Text(reasonLine(stat, english), fontSize = DigitsTextSize.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // 앱 전체를 끄게 하지 않고, 알림 종류와 안내가 있는 창을 먼저 엽니다.
        TextButton(onClick = onOpen) { Text(if (english) "Choose" else "알림 고르기", fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun EffectRow(effect: NotificationEffect, label: String, english: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = DigitsTextSize.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                (if (english) "Per ${effect.days} days" else "${effect.days}일 기준") +
                    if (effect.soundOnly) (if (english) ", sound and vibration only" else ", 소리·진동 알림") else "",
                fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            if (english) "${effect.before} to ${effect.after}" else "${effect.before}회 → ${effect.after}회",
            fontSize = DigitsTextSize.bodyLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun AppRow(stat: AppNotificationStat, label: String, maxCount: Int, english: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = DigitsTextSize.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(count(stat.count, english), fontSize = DigitsTextSize.bodyLarge, fontWeight = FontWeight.Bold)
        }
        val fill = stat.count.toFloat() / maxCount
        Box(Modifier.fillMaxWidth().height(6.dp).background(MaterialTheme.colorScheme.tile, DigitsShape.bar)) {
            if (fill > 0f) Box(Modifier.fillMaxWidth(fill).height(6.dp).background(MaterialTheme.colorScheme.primary, DigitsShape.bar))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (english) "Opened ${stat.opened}" else "연 것 ${stat.opened}회",
                fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (stat.notificationUnlocks > 0) {
                Text(
                    if (english) "Unlocked for it ${stat.notificationUnlocks}" else "이 알림에 잠금 해제 ${stat.notificationUnlocks}회",
                    fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            CandidateTags(stat, english)
        }
    }
}

@Composable
private fun AccessCard(
    accessOn: Boolean,
    connected: Boolean,
    tipClosed: Boolean,
    english: Boolean,
    onTurnOn: () -> Unit,
    onManage: () -> Unit,
    onCloseTip: () -> Unit
) {
    if (!accessOn && tipClosed) {
        TextButton(onClick = onTurnOn) {
            Text(if (english) "See every notification in detail" else "알림 자세히 보기 켜기", fontSize = DigitsTextSize.label)
        }
        return
    }
    Row(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.tile, DigitsShape.md)
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.NotificationsActive, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val (title, body) = when {
                !accessOn -> (if (english) "See every notification in detail" else "알림 자세히 보기") to
                    (if (english) "Turn on notification access to count silent ones too, turn off only the kinds you don't want, and clear piled-up notifications."
                    else "알림 접근을 켜면 조용한 알림까지 세고, 광고 같은 알림 종류만 골라 끄고, 쌓인 알림도 치울 수 있어요.")
                !connected -> (if (english) "Notification access is reconnecting" else "알림 접근을 다시 연결하는 중") to
                    (if (english) "Until it reconnects, only sound and vibration notifications are counted."
                    else "다시 연결될 때까지는 소리·진동 알림만 세어요.")
                else -> (if (english) "Notification access is on" else "알림 자세히 보기 켜짐") to
                    (if (english) "Only the app, time and notification kind are used. Titles and messages are never read, and nothing leaves this phone."
                    else "앱, 시각, 알림 종류만 써요. 제목과 내용은 읽지 않고 이 휴대폰 밖으로 보내지 않아요.")
            }
            Text(title, fontSize = DigitsTextSize.bodyLarge, fontWeight = FontWeight.Bold)
            Text(body, fontSize = DigitsTextSize.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!accessOn) {
            Column(horizontalAlignment = Alignment.End) {
                IconButton(onClick = onCloseTip, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, if (english) "Close" else "닫기", modifier = Modifier.size(18.dp))
                }
                TextButton(onClick = onTurnOn) { Text(if (english) "Turn on" else "켜기", fontWeight = FontWeight.Bold) }
            }
        } else {
            TextButton(onClick = onManage) { Text(if (english) "Settings" else "설정", fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun AccessInfoDialog(english: Boolean, onDismiss: () -> Unit, onContinue: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (english) "See every notification in detail" else "알림 자세히 보기", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (english) "With notification access, DigitsCore can count silent notifications too, open the settings for one kind of notification (for example only promotions), and clear notifications piled up in the shade."
                    else "알림 접근을 켜면 조용한 알림까지 세고, 광고처럼 한 종류의 알림 설정만 바로 열고, 알림창에 쌓인 알림을 치울 수 있어요.",
                    fontSize = DigitsTextSize.body
                )
                Text(
                    if (english) "What is used: the app, the time, the notification kind and whether you tapped or dismissed it. Titles and messages are never read or saved, and nothing is sent off this phone."
                    else "쓰는 정보: 앱, 시각, 알림 종류, 눌렀는지·지웠는지. 제목과 내용은 읽지도 저장하지도 않고, 이 휴대폰 밖으로 보내지 않아요.",
                    fontSize = DigitsTextSize.body
                )
                Text(
                    if (english) "Android will warn that the app could read all notifications. That is how the permission is worded for every app. You can turn it off anytime in the same screen."
                    else "Android는 '모든 알림을 읽을 수 있다'고 경고해요. 이 권한을 쓰는 모든 앱에 같은 문구가 나와요. 같은 화면에서 언제든 끌 수 있어요.",
                    fontSize = DigitsTextSize.label, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = { TextButton(onClick = onContinue) { Text(if (english) "Open settings" else "설정 열기", fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (english) "Not now" else "나중에") } }
    )
}

@Composable
private fun AppNotificationDialog(
    stat: AppNotificationStat,
    label: String,
    connected: Boolean,
    period: NotificationPeriod,
    english: Boolean,
    onDismiss: () -> Unit,
    onCleared: () -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(label, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CandidateTags(stat, english)
                KindChoice(stat, english)
                DetailLine(if (english) "Notifications" else "알림", count(stat.count, english))
                DetailLine(
                    if (english) "Opened within 30 min" else "30분 안에 열어 봄",
                    if (english) "${stat.opened} (${(stat.openedRatio * 100).roundToInt()}%)" else "${stat.opened}회 (${(stat.openedRatio * 100).roundToInt()}%)"
                )
                DetailLine(if (english) "Unlocked because of it" else "이 알림에 잠금 해제", count(stat.notificationUnlocks, english))
                DetailLine(if (english) "Closed within 7s" else "그중 7초 안에 닫음", count(stat.quickNotificationUnlocks, english))
                stat.activeNow?.let { DetailLine(if (english) "Still in the shade" else "알림창에 남은 알림", if (english) "$it" else "${it}개") }
                val prev = stat.previousCount
                val cur = stat.comparableCount
                if (prev != null && cur != null) {
                    val word = periodWord(period, english)
                    val compared = if (period != NotificationPeriod.FOUR_WEEKS) word
                        else if (english) "Last 2 weeks vs $word" else "$word → 최근 2주"
                    DetailLine(compared, if (english) "$prev to $cur" else "${prev}회 → ${cur}회")
                }
                if (connected && (stat.activeNow ?: 0) > 0) {
                    OutlinedButton(
                        onClick = {
                            val n = NotificationAccess.clearPackage(stat.packageName)
                            Toast.makeText(
                                context,
                                if (english) "Cleared $n notifications" else "알림 ${n}개를 치웠어요",
                                Toast.LENGTH_SHORT
                            ).show()
                            onCleared()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (english) "Clear piled-up notifications" else "쌓인 알림 치우기") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { NotificationAccess.openAppSettings(context, stat.packageName) }) {
                Text(if (english) "Notification settings" else "알림 설정 열기", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (english) "Close" else "닫기") } }
    )
}

/** 필요 없는 알림 종류만 고르게 합니다. 알림 접근을 켠 경우 많이 온 종류부터 바로 열 수 있습니다. */
@Composable
private fun KindChoice(stat: AppNotificationStat, english: Boolean) {
    val context = LocalContext.current
    Text(if (english) "Turn off only the kinds you don't need" else "필요 없는 종류만 끄기", fontWeight = FontWeight.Bold, fontSize = DigitsTextSize.bodyLarge)
    if (stat.channels.isNotEmpty()) {
        Text(
            if (english) "Most frequent first. Names come from the app."
            else "많이 온 순서예요. 이름은 앱이 정한 값이에요.",
            fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        stat.channels.take(4).forEach { (channel, n) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$channel · ${count(n, english)}", fontSize = DigitsTextSize.label, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                TextButton(onClick = { NotificationAccess.openChannelSettings(context, stat.packageName, channel) }) {
                    Text(if (english) "Open" else "열기")
                }
            }
        }
    } else {
        Text(
            if (english) "In the notification settings, turn off kinds such as promotions or offers. Some apps don't separate kinds."
            else "알림 설정에서 광고·혜택 같은 종류를 골라 끄세요. 종류를 나누지 않은 앱도 있어요.",
            fontSize = DigitsTextSize.label, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Text(
        if (english) "If you turn off the whole app, important ones such as delivery or payment alerts stop too."
        else "앱 전체를 끄면 배송·결제 같은 중요한 알림도 오지 않아요.",
        fontSize = DigitsTextSize.label,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.tile, DigitsShape.sm).padding(10.dp)
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, fontSize = DigitsTextSize.body, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, fontSize = DigitsTextSize.body, fontWeight = FontWeight.Bold)
    }
}
