package com.digitscore.app.ui.components

import com.digitscore.app.ui.theme.scoreTextColor
import com.digitscore.app.ui.theme.DigitsTextSize
import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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

/**
 * 앱 아이콘과 같은 모양: 도룡뇽 몸이 점수 비율만큼 빨간 링을 덮고, 머리가 그 끝에서 빨간 링을 먹습니다.
 * 중앙 막대와 도룡뇽 몸 색·표정은 점수 단계를 따릅니다.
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
    val tierColor = coreIndexTierColor(normalizedScore)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // 앱 아이콘과 같은 도룡뇽 게이지: 몸이 지수만큼 링을 덮고, 아이콘의 머리 그림이 남은 빨간 링을 먹습니다.
        val heads = rememberGaugeHeads()
        Canvas(modifier = Modifier.size(iconSize)) {
            drawSalamanderGauge(animatedScore, com.digitscore.app.model.ScoreTier.fromScore(normalizedScore.coerceAtLeast(1)), heads)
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
 * 홈 첫 화면의 큰 도룡뇽 게이지. 링 안쪽(가운데 막대 아래)에 지수와 단계를 크게 넣습니다.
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
    contentDescription: String? = null
) {
    val normalizedScore = score.coerceIn(0, 100)
    val anim = remember { Animatable(if (celebrate) 0f else normalizedScore.toFloat()) }
    LaunchedEffect(normalizedScore, celebrate) {
        if (celebrate) anim.snapTo(0f)
        anim.animateTo(normalizedScore.toFloat(), tween(durationMillis = if (celebrate) 1400 else 700))
    }
    val heads = rememberGaugeHeads()
    val density = androidx.compose.ui.platform.LocalDensity.current
    // 아이콘 좌표 단위(링 지름 171 = 236 중) → dp
    val unit = size.value / 236f
    fun fixedSp(dpValue: Float) = (dpValue / density.fontScale).sp
    Box(
        modifier = modifier
            .size(size)
            .then(
                if (contentDescription != null) Modifier.clearAndSetSemantics { this.contentDescription = contentDescription } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            drawSalamanderGauge(anim.value, com.digitscore.app.model.ScoreTier.fromScore(normalizedScore.coerceAtLeast(1)), heads)
        }
        // 링 중심은 캔버스 가운데보다 8단위 아래, 가운데 막대 끝은 중심 위 40단위. 숫자는 그 아래 칸 가운데.
        Column(
            modifier = Modifier.offset(y = (unit * 24f).dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = normalizedScore.toString(),
                fontSize = fixedSp(unit * 64f),
                lineHeight = fixedSp(unit * 66f),
                fontWeight = FontWeight.Bold,
                color = scoreTextColor(normalizedScore)
            )
            Text(
                text = grade,
                fontSize = fixedSp((unit * 13f).coerceAtLeast(12f)),
                lineHeight = fixedSp((unit * 15f).coerceAtLeast(14f)),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
