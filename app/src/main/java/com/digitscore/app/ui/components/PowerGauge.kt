package com.digitscore.app.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.digitscore.app.ui.theme.ScorePalette
import kotlin.math.min

/**
 * 앱 아이콘과 같은 전원 버튼 모양 지수 게이지.
 * 고리는 지수만큼 단계 색으로 차고 나머지는 [track] 색으로 남습니다. 가운데 막대도 단계 색입니다.
 * 좌표 단위는 예전 도룡뇽 게이지와 같은 432 기준이라 게이지를 쓰는 화면 배치(숫자 위치 등)는 그대로입니다.
 * 앱 아이콘: scripts/art/power_icon.py
 */
private val C = Offset(216f, 218f)   // 고리 중심
private const val RING_R = 85.5f     // 고리 반지름
private const val W = 29f            // 고리 두께
private const val START = -60f       // 위쪽 틈 오른쪽 끝(시계 방향으로 참)
private const val SWEEP = 300f

/** 어두운 배경 위 빈 고리 색. 밝은 배경에서는 [PowerGaugeTrack.light]를 넘깁니다. */
object PowerGaugeTrack {
    val dark = Color(0xFF2A3546)
    val light = Color(0xFFDCE2EA)
}

private fun DrawScope.ringArc(from: Float, sweep: Float, color: Color, width: Float) {
    if (sweep <= 0.5f) return
    drawArc(
        color = color, startAngle = from, sweepAngle = sweep, useCenter = false,
        topLeft = Offset(C.x - RING_R, C.y - RING_R), size = Size(RING_R * 2, RING_R * 2),
        style = Stroke(width = width, cap = StrokeCap.Round)
    )
}

/** [tint]를 주면 점수 단계 색 대신 그 색으로 그립니다(연속 기록 단계 아이콘). */
fun DrawScope.drawPowerGauge(score: Float, track: Color = PowerGaugeTrack.dark, tint: Color? = null) {
    val color = tint ?: Color(ScorePalette.fillArgb(score.toInt().coerceIn(1, 100)))
    val u = min(size.width, size.height) / 236f
    withTransform({
        translate(size.width / 2f - C.x * u, size.height / 2f - (C.y - 8f) * u)
        scale(u, u, Offset.Zero)
    }) {
        val fill = SWEEP * score.coerceIn(0f, 100f) / 100f
        ringArc(START, SWEEP, track, W)
        // 고리와 막대
        ringArc(START, fill, color, W)
        drawRoundRect(color, Offset(C.x - 14.5f, 114f), Size(29f, 64f), CornerRadius(14.5f, 14.5f))
        // 막대 윗면 하이라이트
        drawRoundRect(Color.White.copy(alpha = 0.4f), Offset(C.x - 6f, 124f), Size(5f, 34f), CornerRadius(2.5f, 2.5f))
    }
}

/** 점수가 바뀔 때 찬 고리 위를 한 번 훑고 지나가는 빛. 처음과 끝에는 보이지 않습니다. */
internal object GaugeShine {
    private const val LENGTH = 46f

    /** 고리 시작점에서 잰 빛 조각의 (시작각, 길이). 찬 부분([fill]) 밖으로 나가지 않습니다. */
    fun segment(fill: Float, progress: Float): Pair<Float, Float> {
        val head = (fill + LENGTH) * progress.coerceIn(0f, 1f)
        val from = (head - LENGTH).coerceIn(0f, fill)
        return from to (head.coerceAtMost(fill) - from).coerceAtLeast(0f)
    }

    /** 밝기이자 살짝 커지는 정도: 0 → 1 → 0 */
    fun strength(progress: Float): Float = kotlin.math.sin(progress.coerceIn(0f, 1f) * Math.PI).toFloat().coerceAtLeast(0f)
}

fun DrawScope.drawPowerGaugeShine(score: Float, progress: Float) {
    if (progress <= 0f || progress >= 1f) return
    val (from, length) = GaugeShine.segment(SWEEP * score.coerceIn(0f, 100f) / 100f, progress)
    val u = min(size.width, size.height) / 236f
    withTransform({
        translate(size.width / 2f - C.x * u, size.height / 2f - (C.y - 8f) * u)
        scale(u, u, Offset.Zero)
    }) {
        val light = Color.White.copy(alpha = 0.75f * GaugeShine.strength(progress))
        ringArc(START + from, length, light, W * 0.55f)
        drawRoundRect(light.copy(alpha = light.alpha * 0.6f), Offset(C.x - 14.5f, 114f), Size(29f, 64f), CornerRadius(14.5f, 14.5f))
    }
}

/** 앱 밖(위젯·공유 이미지)에서 쓰는 게이지 그림. 대시보드 게이지와 같은 그리기 코드를 씁니다. */
object PowerGaugeBitmap {
    fun create(score: Int, sizePx: Int, track: Color = PowerGaugeTrack.dark, tint: Color? = null): android.graphics.Bitmap {
        val image = ImageBitmap(sizePx, sizePx)
        val scope = androidx.compose.ui.graphics.drawscope.CanvasDrawScope()
        scope.draw(
            androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr,
            androidx.compose.ui.graphics.Canvas(image), Size(sizePx.toFloat(), sizePx.toFloat())
        ) {
            drawPowerGauge(score.coerceIn(0, 100).toFloat(), track, tint)
        }
        return image.asAndroidBitmap()
    }
}
