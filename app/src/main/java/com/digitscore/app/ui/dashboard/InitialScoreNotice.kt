package com.digitscore.app.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.digitscore.app.data.InitialScoreSeeder
import com.digitscore.app.i18n.AppLocale
import com.digitscore.app.ui.theme.DigitsShape
import com.digitscore.app.ui.theme.DigitsTextSize

/**
 * 첫 점수를 기기에 남은 지난 기록으로 만들었을 때, 설치 후 하루 동안 한 줄로 알려 줍니다.
 * [refreshKey]가 바뀔 때(점수 갱신) 다시 확인해, 첫 정산 직후에도 나타납니다.
 */
@Composable
fun InitialScoreNotice(refreshKey: Any?) {
    val context = LocalContext.current
    var dismissed by remember { mutableStateOf(false) }
    val notice = remember(refreshKey, dismissed) { if (dismissed) null else InitialScoreSeeder.notice(context) }
    if (notice == null) return
    val english = AppLocale.currentLanguage(context) == AppLocale.ENGLISH
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = DigitsShape.lg,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (english) "Your first score comes from the last ${notice.days} ${if (notice.days == 1) "day" else "days"} of use on this phone."
                else "첫 점수는 이 폰에 남은 지난 ${notice.days}일 기록으로 계산했어요.",
                modifier = Modifier.weight(1f),
                fontSize = DigitsTextSize.label,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = { InitialScoreSeeder.dismissNotice(context); dismissed = true }) {
                Text(if (english) "OK" else "확인", fontSize = DigitsTextSize.label)
            }
        }
    }
}
