package com.digitscore.app.ui.dashboard

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.digitscore.app.BuildConfig
import com.digitscore.app.data.UsageHistoryImporter
import com.digitscore.app.data.benchmark.BenchmarkStore
import com.digitscore.app.data.benchmark.BenchmarkSync
import com.digitscore.app.i18n.AppLocale
import com.digitscore.app.model.ScoreFeedback
import com.digitscore.app.service.BenchmarkJobService
import com.digitscore.app.ui.components.openMailDraft
import com.digitscore.app.ui.settings.BenchmarkJoinDialog
import com.digitscore.app.ui.theme.DigitsShape
import com.digitscore.app.ui.theme.DigitsTextSize
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** '점수가 도움이 되나요?' 카드를 보여 줄 때: 처음 측정한 지 2~3일째, 12시간 넘게 지났고, 아직 닫거나 답하지 않았을 때. */
object ScoreFeedbackPlan {
    private const val MIN_ELAPSED_MILLIS = 12 * 60 * 60 * 1_000L

    /** 시작한 날이 0입니다. 1 = 2일째, 2 = 3일째 */
    private val SHOW_DAYS = 1L..2L

    fun shouldShow(startedAtMillis: Long, nowMillis: Long, zone: ZoneId, handled: Boolean): Boolean {
        // 시작 시각이 없으면(0) 이 값이 생기기 전부터 쓰던 사용자입니다.
        if (handled || startedAtMillis <= 0L || nowMillis - startedAtMillis < MIN_ELAPSED_MILLIS) return false
        fun date(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        return ChronoUnit.DAYS.between(date(startedAtMillis), date(nowMillis)) in SHOW_DAYS
    }
}

private object ScoreFeedbackStore {
    private const val PREFS = "dashboard_notices"
    private const val KEY_HANDLED = "score_feedback_handled"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isHandled(context: Context): Boolean = prefs(context).getBoolean(KEY_HANDLED, false)

    fun markHandled(context: Context) = prefs(context).edit().putBoolean(KEY_HANDLED, true).apply()
}

/** 카드와 창의 상태. 답은 기기에 '답했음'으로만 남기고 무엇을 골랐는지는 저장하지 않습니다. */
class ScoreFeedbackState internal constructor(
    private val context: Context,
    card: MutableState<Boolean>,
    lowRating: MutableState<Int?>,
    join: MutableState<Boolean>
) {
    var cardVisible by card
        private set
    /** 이유를 물을 때 고른 점수. null이면 이유 창이 없습니다 */
    internal var lowRating by lowRating
    internal var showJoin by join

    /** 카드나 이어진 창이 떠 있는지 */
    val isAsking: Boolean get() = cardVisible || lowRating != null || showJoin

    internal fun close() {
        ScoreFeedbackStore.markHandled(context)
        cardVisible = false
    }

    /** 1~5점으로 답함. 이유를 물을 점수면 true */
    internal fun answer(rating: Int): Boolean {
        close()
        return ScoreFeedback.asksReason(rating).also { if (it) lowRating = rating }
    }
}

@Composable
fun rememberScoreFeedbackState(): ScoreFeedbackState {
    val context = LocalContext.current
    // 목록 맨 위에 들어가므로 첫 그리기 전에 정합니다. 나중에 끼우면 화면 위쪽에 가려집니다.
    fun due() = ScoreFeedbackPlan.shouldShow(
        startedAtMillis = UsageHistoryImporter.getFirstTrackingStartedAt(context),
        nowMillis = System.currentTimeMillis(),
        zone = ZoneId.systemDefault(),
        handled = ScoreFeedbackStore.isHandled(context)
    )
    val card = remember { mutableStateOf(due()) }
    // 화면을 닫지 않고 며칠 이어 쓰는 사람에게도 나오도록 앱으로 돌아올 때마다 다시 봅니다.
    androidx.lifecycle.compose.LifecycleStartEffect(Unit) {
        card.value = due()
        onStopOrDispose { }
    }
    val lowRating = rememberSaveable { mutableStateOf<Int?>(null) }
    val join = rememberSaveable { mutableStateOf(false) }
    return remember { ScoreFeedbackState(context, card, lowRating, join) }
}

@Composable
fun ScoreFeedbackCard(state: ScoreFeedbackState) {
    val context = LocalContext.current
    val isEn = AppLocale.isEnglish(context)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = DigitsShape.lg,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (isEn) "Is the score useful?" else "점수가 도움이 되나요?",
                    fontSize = DigitsTextSize.emphasis,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = state::close) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = if (isEn) "Close" else "닫기",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.outline
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(end = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ScoreFeedback.RATINGS.forEach { rating ->
                    OutlinedButton(
                        onClick = {
                            // 의견을 물은 뒤에는 Play 리뷰 창을 띄우지 않습니다(Google 인앱 리뷰 지침).
                            if (!state.answer(rating)) {
                                Toast.makeText(context, if (isEn) "Thanks for letting us know." else "알려 주셔서 고마워요.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = DigitsShape.md,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics {
                            contentDescription = if (isEn) "$rating out of 5" else "5점 중 ${rating}점"
                        }
                    ) { Text("$rating", fontSize = DigitsTextSize.title, fontWeight = FontWeight.Bold) }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(end = 12.dp, top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(if (isEn) "Not useful" else "도움 안 됨", fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (isEn) "Very useful" else "큰 도움", fontSize = DigitsTextSize.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (BenchmarkSync.isAvailable && !BenchmarkStore.isEnabled(context)) {
                TextButton(
                    onClick = { state.showJoin = true },
                    shape = DigitsShape.bar, // 두 줄이 될 때 둥근 모서리에 글자가 잘리지 않게
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(
                        if (isEn) "Join the anonymous comparison (settings)" else "다른 사용자와 점수 비교해 보기",
                        fontSize = DigitsTextSize.label
                    )
                }
            } else {
                Spacer(Modifier.size(8.dp))
            }
        }
    }
}

/** 카드에서 이어지는 창: 이유 고르기, 익명 평균 비교 참여. 카드가 사라진 뒤에도 남아야 해서 목록 밖에 둡니다. */
@Composable
fun ScoreFeedbackDialogs(state: ScoreFeedbackState) {
    val context = LocalContext.current
    val isEn = AppLocale.isEnglish(context)
    state.lowRating?.let { rating ->
        ReasonDialog(
            isEn = isEn,
            onDismiss = { state.lowRating = null },
            onWrite = { reason ->
                state.lowRating = null
                val message = ScoreFeedback.build(rating, reason, BuildConfig.VERSION_NAME, isEn)
                openMailDraft(context, message.subject, message.body, isEn)
            }
        )
    }
    if (state.showJoin) {
        BenchmarkJoinDialog(
            isEn = isEn,
            onDismiss = { state.showJoin = false },
            onJoin = { profile ->
                BenchmarkStore.join(context, profile, LocalDate.now(), System.currentTimeMillis())
                BenchmarkJobService.runSoon(context)
                state.showJoin = false
            }
        )
    }
}

@Composable
private fun ReasonDialog(isEn: Boolean, onDismiss: () -> Unit, onWrite: (ScoreFeedback.Reason) -> Unit) {
    var selected by rememberSaveable { mutableStateOf<ScoreFeedback.Reason?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEn) "What was missing?" else "어떤 점이 아쉬웠나요?", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ScoreFeedback.Reason.entries.forEach { reason ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = selected == reason, role = Role.RadioButton) { selected = reason },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected == reason, onClick = null, modifier = Modifier.padding(end = 12.dp))
                        Text(reason.label(isEn), fontSize = DigitsTextSize.bodyLarge)
                    }
                }
                Text(
                    if (isEn) "Your mail app opens with your rating, reason and app version filled in. Nothing is sent until you send it."
                    else "고른 점수와 이유, 앱 버전을 채운 메일이 열려요. 직접 보내기 전에는 아무것도 보내지 않아요.",
                    fontSize = DigitsTextSize.label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        },
        confirmButton = {
            TextButton(enabled = selected != null, onClick = { selected?.let(onWrite) }) {
                Text(if (isEn) "Write email" else "메일 쓰기", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (isEn) "Cancel" else "취소") } }
    )
}
