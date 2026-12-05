package com.digitscore.app.ui.dashboard

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.digitscore.app.data.benchmark.BenchmarkStore
import com.digitscore.app.data.benchmark.BenchmarkSync
import com.digitscore.app.data.inbox.InboxStore
import com.digitscore.app.data.inbox.InboxSuggestion
import com.digitscore.app.i18n.AppLocale
import com.digitscore.app.notification.EdgeLightingOverlayManager
import com.digitscore.app.service.BenchmarkJobService
import com.digitscore.app.ui.settings.BenchmarkJoinDialog
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 설정 안쪽에 있어 찾기 어려운 기능을 첫 화면에서 한 번 권합니다.
 *
 * - 화면 신호등: 기능은 기본 켜짐이지만 '다른 앱 위에 표시' 권한은 사용자가 시스템 설정에서 직접 허용해야 합니다.
 *   설치 다음 날부터, 권한이 없을 때 권합니다.
 * - 다른 사용자 평균: 첫날부터 알림함 '써 볼 만한 기능'에 조용히 두고, 팝업은 알림함에서 그 안내를 보지 못한 사람에게만
 *   설치 7일째에 한 번 띄웁니다(서버 주소가 있는 빌드, 참여하지 않았을 때).
 *
 * 하루에 하나만. 화면 신호등은 최대 [MAX_SHOWS]번(나중에를 누르면 며칠 뒤 한 번 더), 다른 사용자 평균은
 * [BENCHMARK_MAX_SHOWS]번. 켜거나 참여하면 다시 묻지 않습니다.
 */
object FeatureInvitePlan {
    enum class Invite { SIGNAL_LIGHT, BENCHMARK }

    const val MAX_SHOWS = 2
    const val SIGNAL_AFTER_DAYS = 1L
    const val BENCHMARK_MAX_SHOWS = 1
    const val BENCHMARK_AFTER_DAYS = 7L
    const val SIGNAL_SNOOZE_DAYS = 3L
    const val BENCHMARK_SNOOZE_DAYS = 7L

    data class Slot(val shows: Int = 0, val snoozeUntil: LocalDate? = null, val done: Boolean = false) {
        fun ready(today: LocalDate, maxShows: Int = MAX_SHOWS): Boolean =
            !done && shows < maxShows && (snoozeUntil == null || !today.isBefore(snoozeUntil))
    }

    data class State(
        val lastShownDate: LocalDate? = null,
        val signal: Slot = Slot(),
        val benchmark: Slot = Slot()
    )

    fun next(
        today: LocalDate,
        installDate: LocalDate,
        state: State,
        signalNeeded: Boolean,
        benchmarkNeeded: Boolean
    ): Invite? {
        if (state.lastShownDate == today) return null
        val days = java.time.temporal.ChronoUnit.DAYS.between(installDate, today)
        return when {
            signalNeeded && days >= SIGNAL_AFTER_DAYS && state.signal.ready(today) -> Invite.SIGNAL_LIGHT
            benchmarkNeeded && days >= BENCHMARK_AFTER_DAYS && state.benchmark.ready(today, BENCHMARK_MAX_SHOWS) -> Invite.BENCHMARK
            else -> null
        }
    }

    /** 안내를 띄운 직후의 상태. 수락하면 끝, 아니면 며칠 미룹니다. */
    fun afterShown(state: State, invite: Invite, today: LocalDate, accepted: Boolean): State {
        fun Slot.bump(snoozeDays: Long) =
            copy(shows = shows + 1, snoozeUntil = today.plusDays(snoozeDays), done = done || accepted)
        return when (invite) {
            Invite.SIGNAL_LIGHT -> state.copy(lastShownDate = today, signal = state.signal.bump(SIGNAL_SNOOZE_DAYS))
            Invite.BENCHMARK -> state.copy(lastShownDate = today, benchmark = state.benchmark.bump(BENCHMARK_SNOOZE_DAYS))
        }
    }
}

private object FeatureInviteStore {
    private const val PREFS = "dashboard_notices"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun date(value: String?): LocalDate? = value?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    fun load(context: Context): FeatureInvitePlan.State {
        val p = prefs(context)
        fun slot(prefix: String) = FeatureInvitePlan.Slot(
            shows = p.getInt("${prefix}_shows", 0),
            snoozeUntil = date(p.getString("${prefix}_snooze_until", null)),
            done = p.getBoolean("${prefix}_done", false)
        )
        return FeatureInvitePlan.State(
            lastShownDate = date(p.getString("invite_last_shown", null)),
            signal = slot("invite_signal"),
            benchmark = slot("invite_benchmark")
        )
    }

    fun save(context: Context, state: FeatureInvitePlan.State) {
        val e = prefs(context).edit()
        e.putString("invite_last_shown", state.lastShownDate?.toString())
        for ((prefix, slot) in listOf("invite_signal" to state.signal, "invite_benchmark" to state.benchmark)) {
            e.putInt("${prefix}_shows", slot.shows)
            e.putString("${prefix}_snooze_until", slot.snoozeUntil?.toString())
            e.putBoolean("${prefix}_done", slot.done)
        }
        e.apply()
    }

    fun installDate(context: Context, zone: ZoneId): LocalDate {
        val installed = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
        }.getOrDefault(System.currentTimeMillis())
        return Instant.ofEpochMilli(installed).atZone(zone).toLocalDate()
    }
}

/**
 * 첫 화면에서 하루 한 번까지 띄우는 기능 안내. [enabled]가 false(다른 안내가 떠 있음)면 이번에는 건너뜁니다.
 */
@Composable
fun FeatureInviteNotice(enabled: Boolean) {
    val context = LocalContext.current
    var invite by remember { mutableStateOf<FeatureInvitePlan.Invite?>(null) }
    var showJoin by remember { mutableStateOf(false) }
    val enabledNow by androidx.compose.runtime.rememberUpdatedState(enabled)

    LaunchedEffect(Unit) {
        // 업데이트 안내·아침 브리핑·등급 고정 안내가 먼저 정해지도록 기다립니다.
        kotlinx.coroutines.delay(4_000L)
        val gradeNoticePending = com.digitscore.app.model.AppCategoryPolicy.userGradesLocked &&
            !context.getSharedPreferences("dashboard_notices", Context.MODE_PRIVATE).getBoolean("grade_lock_notice_seen", false)
        // 다른 안내가 떠 있으면 이번에는 띄우지 않습니다(연달아 두 개를 보이지 않게).
        if (gradeNoticePending || !enabledNow) return@LaunchedEffect
        val zone = ZoneId.systemDefault()
        invite = FeatureInvitePlan.next(
            today = LocalDate.now(zone),
            installDate = FeatureInviteStore.installDate(context, zone),
            state = FeatureInviteStore.load(context),
            signalNeeded = EdgeLightingOverlayManager.isEnabled(context) && !Settings.canDrawOverlays(context),
            // 알림함에서 이미 봤다면 팝업으로 다시 묻지 않습니다.
            benchmarkNeeded = BenchmarkSync.isAvailable && !BenchmarkStore.isEnabled(context) &&
                !InboxStore.suggestionSeen(context, InboxSuggestion.BENCHMARK)
        )
    }

    val english = AppLocale.currentLanguage(context) == AppLocale.ENGLISH
    fun record(shown: FeatureInvitePlan.Invite, accepted: Boolean) {
        val today = LocalDate.now()
        FeatureInviteStore.save(context, FeatureInvitePlan.afterShown(FeatureInviteStore.load(context), shown, today, accepted))
        invite = null
    }

    val current = invite
    if (current != null && enabled) {
        when (current) {
            FeatureInvitePlan.Invite.SIGNAL_LIGHT -> AlertDialog(
                onDismissRequest = { record(current, accepted = false) },
                title = {
                    Text(
                        if (english) "Turn on the screen traffic light?" else "화면 신호등을 켤까요?",
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        if (english) "When you keep using a managed app, the edge of the screen lights up so you notice. " +
                            "On the next screen, allow 'Display over other apps' for DigitsCore."
                        else "관리 앱을 오래 이어 쓰면 화면 가장자리에 불이 들어와 알려 줍니다. " +
                            "다음 화면에서 DigitsCore의 '다른 앱 위에 표시'를 허용해 주세요."
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        record(current, accepted = true)
                        EdgeLightingOverlayManager.setEnabled(context, true)
                        openOverlaySettings(context)
                    }) { Text(if (english) "Turn on" else "켜기", fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { record(current, accepted = false) }) { Text(if (english) "Later" else "나중에") }
                }
            )
            FeatureInvitePlan.Invite.BENCHMARK -> AlertDialog(
                onDismissRequest = { record(current, accepted = false) },
                title = {
                    Text(
                        if (english) "Compare with other users?" else "다른 사용자 평균과 비교해 볼까요?",
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        if (english) "See how your index compares with the average of other users. " +
                            "Recent days are sent right away so you can compare soon, with no app names or account. " +
                            "You can turn it off anytime in Settings > Data."
                        else "내 지수가 다른 사용자 평균과 비교해 어디쯤인지 보여 줍니다. " +
                            "최근 며칠 요약을 바로 보내 곧 비교할 수 있고, 앱 이름이나 계정은 보내지 않습니다. " +
                            "설정 > 데이터에서 언제든 끌 수 있습니다."
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        // 참여 여부는 다음 화면(선택 입력·14세 확인)에서 정합니다. 여기서 수락으로 치면 다시 묻지 않습니다.
                        record(current, accepted = true)
                        showJoin = true
                    }) { Text(if (english) "Take a look" else "살펴보기", fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { record(current, accepted = false) }) { Text(if (english) "Later" else "나중에") }
                }
            )
        }
    }

    if (showJoin) {
        BenchmarkJoinDialog(
            isEn = english,
            onDismiss = { showJoin = false },
            onJoin = { profile ->
                BenchmarkStore.join(context, profile, LocalDate.now(), System.currentTimeMillis())
                BenchmarkJobService.runSoon(context)
                showJoin = false
            }
        )
    }
}

private fun openOverlaySettings(context: Context) {
    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
