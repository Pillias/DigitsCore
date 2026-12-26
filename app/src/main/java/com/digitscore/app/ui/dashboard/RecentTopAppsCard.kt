package com.digitscore.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.digitscore.app.data.DigitsDatabase
import com.digitscore.app.data.UsageHistoryImporter
import com.digitscore.app.data.UsageStatsHelper
import com.digitscore.app.i18n.AppLocale
import com.digitscore.app.model.AppCategoryPolicy
import com.digitscore.app.ui.theme.DigitsShape
import com.digitscore.app.ui.theme.DigitsTextSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** 첫날 그래프 자리에 보여 줄 내용. [close]하면 다시 나오지 않고 그래프로 바뀝니다. */
class RecentTopAppsContent(val summary: RecentTopAppsSummary, val close: () -> Unit)

/**
 * 처음 측정을 시작하고 24시간 동안: 최근 7일 동안 가장 많이 쓴 앱 3개와 하루 평균.
 * 폰에 이미 남아 있던 기록이라 첫날 아침에도 내 이야기가 나옵니다. 보여 줄 것이 없으면 null.
 */
@Composable
fun rememberRecentTopApps(): RecentTopAppsContent? {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("dashboard_notices", android.content.Context.MODE_PRIVATE) }
    var dismissed by remember { mutableStateOf(prefs.getBoolean(KEY, false)) }
    val startedAt = remember { UsageHistoryImporter.getFirstTrackingStartedAt(context) }
    var summary by remember { mutableStateOf<RecentTopAppsSummary?>(null) }
    val visible = !dismissed && RecentTopApps.isInShowWindow(startedAt, System.currentTimeMillis())

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        summary = withContext(Dispatchers.IO) {
            runCatching {
                val now = System.currentTimeMillis()
                val weights = AppCategoryPolicy.effectiveSavedWeights(
                    DigitsDatabase.getInstance(context).appDao().getAllAppWeights().first()
                ) { it.isUserModified }.associateBy { it.packageName }
                val from = now - RecentTopApps.HISTORY_DAYS * RecentTopApps.DAY_MILLIS
                val snapshot = UsageStatsHelper.getUsageSnapshotForRange(context, weights, from, now)
                val firstUse = snapshot.foregroundSegments.minOfOrNull { it.startTimeMillis } ?: now
                RecentTopApps.summarize(snapshot.appsUsage, now - firstUse, setOf(context.packageName))
            }.getOrNull()
        }
    }

    val current = summary
    if (!visible || current == null || current.rows.isEmpty()) return null
    return RecentTopAppsContent(current) {
        prefs.edit().putBoolean(KEY, true).apply()
        dismissed = true
    }
}

/** 첫 화면 그래프 자리에 들어가는 카드. 자리가 좁거나 글씨가 크면 앱 수를 줄입니다. */
@Composable
fun RecentTopAppsCard(content: RecentTopAppsContent, onOpenApps: () -> Unit, modifier: Modifier = Modifier) {
    val english = AppLocale.currentLanguage(LocalContext.current) == AppLocale.ENGLISH
    val fontScale = LocalDensity.current.fontScale
    Card(
        modifier = modifier.fillMaxWidth().clickable(onClick = onOpenApps),
        shape = DigitsShape.lg,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = when {
                        content.summary.days <= 1 -> if (english) "Most used so far" else "지금까지 많이 쓴 앱"
                        english -> "Most used, last ${content.summary.days} days"
                        else -> "최근 ${content.summary.days}일 많이 쓴 앱"
                    },
                    fontWeight = FontWeight.Bold, fontSize = DigitsTextSize.emphasis, maxLines = 1
                )
                Text(
                    text = if (content.summary.days <= 1) "" else if (english) "Daily average" else "하루 평균",
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                    fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = content.close, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = if (english) "Close and show the graph" else "닫고 그래프 보기",
                        modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.outline)
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val rowHeight = 20.dp * fontScale + 10.dp
                val shown = content.summary.rows.take((maxHeight / rowHeight).toInt().coerceIn(1, 3))
                val longest = shown.maxOf { it.minutes }.coerceAtLeast(1L)
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
                    shown.forEach { row ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(row.appName, Modifier.weight(1f), fontSize = DigitsTextSize.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${row.minutes}min", fontSize = DigitsTextSize.body, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            Bar(row.minutes.toFloat() / longest, MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Bar(fraction: Float, color: Color) {
    Box(Modifier.fillMaxWidth().height(4.dp)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(color, CircleShape))
    }
}

private const val KEY = "top_apps_grade_check_done"
