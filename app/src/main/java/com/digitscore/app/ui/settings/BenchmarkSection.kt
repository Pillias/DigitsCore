package com.digitscore.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.digitscore.app.data.benchmark.AgeBand
import com.digitscore.app.data.benchmark.BenchmarkProfile
import com.digitscore.app.data.benchmark.BenchmarkStore
import com.digitscore.app.data.benchmark.BenchmarkSync
import com.digitscore.app.data.benchmark.Gender
import com.digitscore.app.data.benchmark.Lifestyle
import com.digitscore.app.i18n.AppLocale
import com.digitscore.app.service.BenchmarkJobService
import com.digitscore.app.ui.theme.DigitsShape
import com.digitscore.app.ui.theme.DigitsTextSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * 설정 > 데이터의 '다른 사용자 평균' 참여 토글(기본 꺼짐).
 * 빌드에 서버 주소가 없으면 그리지 않습니다.
 */
@Composable
fun BenchmarkParticipationCard() {
    if (!BenchmarkSync.isAvailable) return
    val context = LocalContext.current
    val isEn = AppLocale.currentLanguage(context) == AppLocale.ENGLISH
    var enabled by remember { mutableStateOf(BenchmarkStore.isEnabled(context)) }
    var showJoin by remember { mutableStateOf(false) }
    var showLeave by remember { mutableStateOf(false) }
    var showPreview by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = DigitsShape.lg,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (isEn) "Compare with other users" else "다른 사용자 평균과 비교",
                        fontWeight = FontWeight.Bold,
                        fontSize = DigitsTextSize.bodyLarge
                    )
                    Text(
                        if (isEn) "Off by default. When on, the last few days are sent first, then each finished day. No app names."
                        else "기본 꺼짐. 켜면 최근 며칠 요약을 먼저 보내고, 이후 하루가 끝날 때마다 보냅니다. 앱 이름은 보내지 않습니다.",
                        fontSize = DigitsTextSize.label,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = { on -> if (on) showJoin = true else showLeave = true }
                )
            }
            Text(
                if (isEn) "See what is sent" else "보내는 내용 보기",
                fontSize = DigitsTextSize.label,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable { showPreview = true }.padding(vertical = 4.dp)
            )
            if (enabled) {
                val table = com.digitscore.app.ui.components.rememberBenchmarkTable()
                val real = table != null && !table.isEstimate
                Text(
                    when {
                        real && isEn -> "Comparing with other users' average on the home and statistics screens."
                        real -> "홈과 통계 화면에서 다른 사용자 평균과 비교합니다."
                        isEn -> "Until 5 or more people join, you are compared with an estimated average calculated from typical usage. It switches to the real average automatically (checked twice a day)."
                        else -> "참여자가 5명 이상 모이기 전까지는 일반적인 사용량으로 계산한 추정 평균과 비교합니다. 모이면 실제 평균으로 저절로 바뀝니다(하루 두 번 확인)."
                    },
                    fontSize = DigitsTextSize.label,
                    lineHeight = 17.sp,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }

    if (showJoin) {
        BenchmarkJoinDialog(
            isEn = isEn,
            onDismiss = { showJoin = false },
            onJoin = { profile ->
                BenchmarkStore.join(context, profile, LocalDate.now(), System.currentTimeMillis())
                BenchmarkJobService.runSoon(context)
                enabled = true
                showJoin = false
            }
        )
    }
    if (showLeave) {
        AlertDialog(
            onDismissRequest = { showLeave = false },
            title = { Text(if (isEn) "Stop comparing?" else "비교를 끌까요?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (isEn) "Sending stops and the summaries already sent are deleted from the server. Your records on this phone stay."
                    else "보내기를 멈추고, 이미 보낸 요약도 서버에서 지웁니다. 이 기기의 기록은 그대로 둡니다.",
                    fontSize = DigitsTextSize.body
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    BenchmarkStore.leave(context)
                    BenchmarkJobService.runSoon(context)
                    enabled = false
                    showLeave = false
                }) { Text(if (isEn) "Turn off" else "끄기") }
            },
            dismissButton = { TextButton(onClick = { showLeave = false }) { Text(if (isEn) "Cancel" else "취소") } }
        )
    }
    if (showPreview) {
        BenchmarkPreviewDialog(isEn = isEn, profile = BenchmarkStore.profile(context), onDismiss = { showPreview = false })
    }
}

@Composable
internal fun BenchmarkJoinDialog(isEn: Boolean, onDismiss: () -> Unit, onJoin: (BenchmarkProfile) -> Unit) {
    var age by remember { mutableStateOf(AgeBand.NONE) }
    var gender by remember { mutableStateOf(Gender.NONE) }
    var lifestyle by remember { mutableStateOf(Lifestyle.NONE) }
    var over14 by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEn) "Compare with other users" else "다른 사용자 평균과 비교", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    if (isEn) "Right after joining, the last 5 days are sent; after that, each finished day. Index, managed-app time, unlocks, longest rest and how often you open this app or its widget are sent without your name or account. " +
                        "Groups with fewer than 5 people are not shown, and there are no rankings."
                    else "참여하면 최근 5일 요약을 바로 보내고, 이후 하루가 끝날 때마다 그날 요약을 보냅니다. 지수·관리 앱 시간·잠금 해제·가장 긴 쉼·이 앱과 위젯을 연 횟수를 이름·계정 없이 보냅니다. " +
                        "5명 미만인 칸은 보이지 않고, 순위는 만들지 않습니다.",
                    fontSize = DigitsTextSize.body
                )
                Text(
                    if (isEn) "The three below are optional. They are used to make averages fair."
                    else "아래 세 가지는 고르지 않아도 됩니다. 평균을 공정하게 나누는 데만 씁니다.",
                    fontSize = DigitsTextSize.caption,
                    color = MaterialTheme.colorScheme.outline
                )
                ChoiceRow(if (isEn) "Age" else "연령대", AgeBand.entries, age, { if (isEn) it.en else it.ko }) { age = it }
                ChoiceRow(if (isEn) "Gender" else "성별", Gender.entries, gender, { if (isEn) it.en else it.ko }) { gender = it }
                ChoiceRow(if (isEn) "Daily life" else "생활 유형", Lifestyle.entries, lifestyle, { if (isEn) it.en else it.ko }) { lifestyle = it }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { over14 = !over14 }
                ) {
                    Checkbox(checked = over14, onCheckedChange = { over14 = it })
                    Text(if (isEn) "I am 14 or older" else "만 14세 이상입니다", fontSize = DigitsTextSize.body)
                }
                Text(
                    if (isEn) "You can turn it off anytime in Settings. Turning it off deletes what was sent."
                    else "설정에서 언제든 끌 수 있고, 끄면 보낸 요약도 지웁니다.",
                    fontSize = DigitsTextSize.caption,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        },
        confirmButton = {
            TextButton(enabled = over14, onClick = { onJoin(BenchmarkProfile(age, gender, lifestyle)) }) {
                Text(if (isEn) "Join" else "참여")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (isEn) "Cancel" else "취소") } }
    )
}

@Composable
private fun <T> ChoiceRow(title: String, options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, fontSize = DigitsTextSize.label, fontWeight = FontWeight.Bold)
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { option ->
                FilterChip(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    label = { Text(label(option), fontSize = DigitsTextSize.caption, maxLines = 1) }
                )
            }
        }
    }
}

/** 보낼 내용을 그대로 보여 줍니다. 아직 참여하지 않았으면 어제 기록으로 만든 예시입니다. */
@Composable
private fun BenchmarkPreviewDialog(isEn: Boolean, profile: BenchmarkProfile, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var text by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        scope.launch {
            text = withContext(Dispatchers.IO) {
                runCatching { BenchmarkSync.previewYesterday(context, profile)?.toJson()?.toString(2) }.getOrNull()
            } ?: if (isEn) "No record for yesterday, so nothing would be sent." else "어제 기록이 없어 보낼 내용이 없습니다."
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEn) "What is sent" else "보내는 내용", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                Text(
                    if (isEn) "Yesterday's summary, exactly as it would be sent. The ID is random and changes every 30 days."
                    else "어제 요약을 보낼 모양 그대로 보여 줍니다. ID는 무작위 값이고 30일마다 바뀝니다.",
                    fontSize = DigitsTextSize.caption,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                Text(text ?: "…", fontFamily = FontFamily.Monospace, fontSize = DigitsTextSize.caption, lineHeight = 14.sp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(if (isEn) "Close" else "닫기") } }
    )
}
