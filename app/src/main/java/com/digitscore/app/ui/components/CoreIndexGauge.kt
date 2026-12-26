package com.digitscore.app.ui.components

import com.digitscore.app.ui.theme.scoreTextColor
import com.digitscore.app.ui.theme.isDark
import com.digitscore.app.ui.theme.DigitsTextSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.digitscore.app.i18n.Text
import com.digitscore.app.ui.theme.ScoreGreen
import com.digitscore.app.ui.theme.ScoreOrange
import com.digitscore.app.ui.theme.ScoreRed
import com.digitscore.app.ui.theme.ScoreYellow
import kotlin.math.roundToInt

/**
 * 앱 아이콘과 같은 전원 버튼 모양: 고리가 점수 비율만큼 단계 색으로 찹니다. 가운데 막대도 단계 색입니다.
 * 점수와 등급 텍스트는 아이콘 아래에 깔끔하게 분리 배치합니다.
 */
@Composable
fun CoreIndexGauge(
    score: Int,
    grade: String,
    modifier: Modifier = Modifier,
    iconSize: Dp = 52.dp,
    /** 달성 순간(단계 상승 등)에 링을 0부터 한 번 부드럽게 채웁니다 (평가 R-3). */
    celebrate: Boolean = false
) {
    val normalizedScore = score.coerceIn(0, 100)
    val anim = remember { Animatable(if (celebrate) 0f else normalizedScore.toFloat()) }
    LaunchedEffect(normalizedScore, celebrate) {
        if (celebrate) anim.snapTo(0f)
        anim.animateTo(normalizedScore.toFloat(), tween(durationMillis = if (celebrate) 1400 else 700))
    }
    val animatedScore = anim.value
    val track = if (MaterialTheme.colorScheme.isDark) PowerGaugeTrack.dark else PowerGaugeTrack.light

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // 앱 아이콘과 같은 전원 버튼 게이지
        Canvas(modifier = Modifier.size(iconSize)) {
            drawPowerGauge(animatedScore, track, tint = coreIndexTierColor(normalizedScore)) // 채우는 동안에도 최종 단계 색 하나로
        }

        Spacer(modifier = Modifier.height(4.dp))

        // 아래로 내린 점수 글씨
        Text(
            text = normalizedScore.toString(),
            fontSize = if (iconSize > 60.dp) DigitsTextSize.hero else if (iconSize <= 42.dp) DigitsTextSize.headlineLarge else DigitsTextSize.display,
            fontWeight = FontWeight.Bold,
            color = scoreTextColor(normalizedScore),
            lineHeight = if (iconSize > 60.dp) 34.sp else if (iconSize <= 42.dp) 24.sp else 28.sp
        )

        // 아래로 내린 등급 글씨
        Text(
            text = grade,
            fontSize = if (iconSize > 60.dp) DigitsTextSize.label else if (iconSize <= 42.dp) DigitsTextSize.tiny else DigitsTextSize.caption,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            lineHeight = if (iconSize <= 42.dp) 12.sp else 14.sp,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center
        )
    }
}

/** 링·그래프 채우기용 점수 색. 글자에는 [scoreTextColor]를 씁니다. */
fun coreIndexTierColor(score: Int): Color = Color(com.digitscore.app.ui.theme.ScorePalette.fillArgb(score))

/**
 * 홈 첫 화면의 큰 전원 버튼 게이지. 링 안쪽(가운데 막대 아래)에 지수와 단계를 크게 넣습니다.
 * 링 크기에 맞춰 글자 크기를 정하므로 글자 크기 설정과 상관없이 링 밖으로 넘치지 않습니다
 * (화면 읽기는 [contentDescription] 한 문장으로 읽힘).
 */
@Composable
fun CoreIndexGaugeLarge(
    score: Int,
    grade: String,
    size: Dp,
    modifier: Modifier = Modifier,
    celebrate: Boolean = false,
    /** 처음 그릴 때 이 점수에서 출발해 지금 점수로 움직입니다(첫 점수를 처음 보여 줄 때). */
    startFrom: Int? = null,
    contentDescription: String? = null
) {
    val normalizedScore = score.coerceIn(0, 100)
    // 출발 점수를 눈으로 볼 틈을 잠깐 둡니다.
    val startDelay = if (startFrom != null) 600 else 0
    val anim = remember { Animatable(startFrom?.toFloat() ?: if (celebrate) 0f else normalizedScore.toFloat()) }
    LaunchedEffect(normalizedScore, celebrate) {
        anim.animateTo(normalizedScore.toFloat(), tween(durationMillis = if (celebrate) 1400 else 1000, delayMillis = startDelay))
    }
    // 점수가 바뀌면 숫자가 세어 오르내린 뒤 고리에 빛이 한 번 지나갑니다. 처음 그릴 때와 같은 점수일 때는 움직이지 않습니다.
    val shine = remember { Animatable(0f) }
    var shownScore by remember { mutableIntStateOf(startFrom ?: normalizedScore) }
    LaunchedEffect(normalizedScore) {
        if (shownScore == normalizedScore) return@LaunchedEffect
        shownScore = normalizedScore
        shine.snapTo(0f)
        shine.animateTo(1f, tween(durationMillis = 900, delayMillis = startDelay + 600, easing = LinearEasing))
        shine.snapTo(0f)
    }
    val track = if (MaterialTheme.colorScheme.isDark) PowerGaugeTrack.dark else PowerGaugeTrack.light
    val density = androidx.compose.ui.platform.LocalDensity.current
    // 아이콘 좌표 단위(링 지름 171 = 236 중) → dp
    val unit = size.value / 236f
    fun fixedSp(dpValue: Float) = (dpValue / density.fontScale).sp
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                val pop = 1f + 0.04f * GaugeShine.strength(shine.value)
                scaleX = pop
                scaleY = pop
            }
            .then(
                if (contentDescription != null) Modifier.clearAndSetSemantics { this.contentDescription = contentDescription } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            drawPowerGauge(anim.value, track, tint = coreIndexTierColor(normalizedScore))
            drawPowerGaugeShine(anim.value, shine.value)
        }
        // 링 중심은 캔버스 가운데보다 8단위 아래, 가운데 막대 끝은 중심 위 40단위. 숫자는 그 아래 칸 가운데.
        Column(
            modifier = Modifier.offset(y = (unit * 24f).dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = anim.value.roundToInt().toString(),
                fontSize = fixedSp(unit * 64f),
                lineHeight = fixedSp(unit * 66f),
                fontWeight = FontWeight.Bold,
                color = scoreTextColor(normalizedScore)
            )
            Text(
                text = grade,
                fontSize = fixedSp((unit * 15f).coerceAtLeast(12f)),
                lineHeight = fixedSp((unit * 18f).coerceAtLeast(14f)),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
