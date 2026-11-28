package com.digitscore.app.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.digitscore.app.data.benchmark.BenchmarkComparison
import com.digitscore.app.data.benchmark.BenchmarkStore
import com.digitscore.app.data.benchmark.BenchmarkSync
import com.digitscore.app.data.benchmark.BenchmarkTable
import com.digitscore.app.data.benchmark.DayType
import com.digitscore.app.data.benchmark.Versus
import com.digitscore.app.engine.ScoreModel
import com.digitscore.app.ui.theme.DigitsTextSize
import java.time.LocalDate

/** 참여 중이고 평균표를 받아 두었을 때만 표를 돌려줍니다. 아니면 null(화면에 아무것도 더하지 않음). */
@Composable
fun rememberBenchmarkTable(): BenchmarkTable? {
    if (!BenchmarkSync.isAvailable) return null
    val context = LocalContext.current
    val json by remember { BenchmarkStore.tableJson(context) }.collectAsState()
    return remember(json) { json?.let { BenchmarkTable.parse(it, ScoreModel.CURRENT_STORED) } }
}

/** 오늘과 같은 요일 유형(평일·주말) 칸. 없으면 전체 칸. */
fun benchmarkTodayCell(table: BenchmarkTable, today: LocalDate = LocalDate.now()): BenchmarkTable.Cell? =
    table.cellFor(DayType.of(today))

/**
 * 상세 창의 한 줄: "다른 사용자 평균 1h 50min · 평균보다 적음".
 * [format]은 평균값(분 또는 회)을 화면 단위로 바꿉니다.
 */
@Composable
fun BenchmarkAverageLine(
    mine: Double,
    stat: BenchmarkTable.Stat?,
    format: (Double) -> String,
    modifier: Modifier = Modifier
) {
    stat ?: return
    val context = LocalContext.current
    val isEn = com.digitscore.app.i18n.AppLocale.currentLanguage(context) == com.digitscore.app.i18n.AppLocale.ENGLISH
    val verdict = when (BenchmarkComparison.versus(mine, stat)) {
        Versus.MORE -> if (isEn) "more than average" else "평균보다 많음"
        Versus.SIMILAR -> if (isEn) "about average" else "평균과 비슷"
        Versus.LESS -> if (isEn) "less than average" else "평균보다 적음"
    }
    Text(
        text = (if (isEn) "Other users avg " else "다른 사용자 평균 ") + format(stat.mean) + " · " + verdict,
        fontSize = DigitsTextSize.caption,
        color = MaterialTheme.colorScheme.outline,
        modifier = modifier
    )
}
