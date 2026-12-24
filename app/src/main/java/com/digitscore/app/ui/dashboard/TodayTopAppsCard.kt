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
import androidx.compose.runtime.mutableLongStateOf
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
import com.digitscore.app.model.AppUsage
import com.digitscore.app.ui.theme.DigitsShape
import com.digitscore.app.ui.theme.DigitsTextSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** 첫날 그래프 자리에 보여 줄 내용. [close]하면 다시 나오지 않고 그래프로 바뀝니다. */
class TodayTopApps(val rows: List<TopAppComparison>, val yesterdayHasEvidence: Boolean, val close: () -> Unit)

/**
 * 처음 측정을 시작하고 24시간 동안: 오늘 가장 많이 쓴 앱 3개와 어제 같은 시각까지의 사용 시간.
 * 그래프에 그릴 기록이 아직 없는 첫날에도 첫 화면이 나와 어제의 나를 비교하게 합니다. 보여 줄 것이 없으면 null.
 */
@Composable
fun rememberTodayTopApps(todayApps: List<AppUsage>): TodayTopApps? {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("dashboard_notices", android.content.Context.MODE_PRIVATE) }
    var dismissed by remember { mutableStateOf(prefs.getBoolean(KEY, false)) }
    val startedAt = remember { UsageHistoryImporter.getFirstTrackingStartedAt(context) }

    var yesterday by remember { mutableStateOf<List<AppUsage>?>(null) }
    var yesterdayHasEvidence by remember { mutableStateOf(true) }
    var lastYesterdayQuery by remember { mutableLongStateOf(0L) }
    val visible = !dismissed && TodayVsYesterdayTopApps.isInShowWindow(startedAt, System.currentTimeMillis())

    // 오늘 목록이 새로 올 때마다 어제 같은 시각까지도 다시 셉니다(10분에 한 번까지만).
    LaunchedEffect(visible, todayApps) {
        if (!visible) return@LaunchedEffect
        val now = System.currentTimeMillis()
        if (yesterday != null && now - lastYesterdayQuery < REQUERY_MILLIS) return@LaunchedEffect
        val snapshot = withContext(Dispatchers.IO) {
            val weights = AppCategoryPolicy.effectiveSavedWeights(
                DigitsDatabase.getInstance(context).appDao().getAllAppWeights().first()
            ) { it.isUserModified }.associateBy { it.packageName }
            val range = TodayVsYesterdayTopApps.yesterdaySameTimeRange(now)
            UsageStatsHelper.getUsageSnapshotForRange(context, weights, range.first, range.last)
        }
        yesterday = snapshot.appsUsage
        yesterdayHasEvidence = snapshot.hasForegroundEvidence || snapshot.appsUsage.isNotEmpty()
        lastYesterdayQuery = now
    }

    val rows = remember(todayApps, yesterday) {
        TodayVsYesterdayTopApps.compare(
            today = todayApps,
            yesterday = yesterday.orEmpty(),
            excludePackages = setOf(context.packageName)
        )
    }
    if (!visible || yesterday == null || rows.isEmpty()) return null
    return TodayTopApps(rows, yesterdayHasEvidence) {
        prefs.edit().putBoolean(KEY, true).apply()
        dismissed = true
    }
}

/** 첫 화면 그래프 자리에 들어가는 카드. 자리가 좁거나 글씨가 크면 앱 수를 줄입니다. */
@Composable
fun TodayTopAppsCard(content: TodayTopApps, onOpenApps: () -> Unit, modifier: Modifier = Modifier) {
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
                    text = if (english) "Today's top apps" else "오늘 많이 쓴 앱",
                    fontWeight = FontWeight.Bold, fontSize = DigitsTextSize.emphasis, maxLines = 1
                )
                Text(
                    text = if (english) "vs yesterday by now" else "어제 이 시각까지와 비교",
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
                val rowHeight = 22.dp * fontScale + 13.dp
                val shown = content.rows.take((maxHeight / rowHeight).toInt().coerceIn(1, 3))
                val longest = shown.maxOf { maxOf(it.todayMillis, it.yesterdayMillis) }.coerceAtLeast(1L)
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
                    shown.forEach { row ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(row.appName, Modifier.weight(1f), fontSize = DigitsTextSize.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${row.todayMillis / 60_000L}min", fontSize = DigitsTextSize.body, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(
                                    yesterdayLabel(row, content.yesterdayHasEvidence, english), Modifier.padding(start = 6.dp),
                                    fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                                )
                            }
                            Bar(row.todayMillis.toFloat() / longest, MaterialTheme.colorScheme.primary)
                            Bar(row.yesterdayMillis.toFloat() / longest, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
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
private const val REQUERY_MILLIS = 10 * 60 * 1_000L

private fun yesterdayLabel(row: TopAppComparison, hasEvidence: Boolean, english: Boolean): String {
    if (!hasEvidence) return if (english) "No record yesterday" else "어제 기록 없음"
    return if (english) "Yesterday ${row.yesterdayMillis / 60_000L}min" else "어제 ${row.yesterdayMillis / 60_000L}min"
}
