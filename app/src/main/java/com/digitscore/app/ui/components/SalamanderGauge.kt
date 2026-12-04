package com.digitscore.app.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import com.digitscore.app.model.ScoreTier
import com.digitscore.app.ui.theme.SalamanderColors
import kotlin.math.min

/**
 * 앱 아이콘과 같은 '빨간 링을 먹어 가는 도룡뇽' 지수 게이지.
 * 몸(초록)은 지수만큼 링을 덮고, 머리는 아이콘 4종의 머리를 곡선(벡터)으로 다시 그린 것([SalamanderHeadArt])을
 * 링을 따라 돌려 몸 끝에 붙입니다. 벡터라 어떤 크기에서도 선명합니다. 좌표 단위는 아이콘 전경 이미지(432px)의 픽셀입니다.
 * 머리 그림을 고칠 때: scripts/art/gauge_heads_vector.py 를 고치고 다시 실행 → SalamanderHeadArt.kt
 */
private val C = Offset(216f, 218f)   // 링 중심
private const val RING_R = 85.5f          // 링 반지름
private const val W = 29f            // 링 두께
private const val BACK = 34f         // 머리 그림이 덮는 목 뒤 각도
private val ART_BOUNDS = Rect(0f, 0f, 432f, 432f)

/** 머리 그림 한 조각의 칠 (색은 ARGB). */
internal sealed class HeadPaint {
    class Solid(val argb: Long) : HeadPaint()
    class Linear(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val stops: FloatArray, val colors: LongArray) : HeadPaint()
    class Radial(val cx: Float, val cy: Float, val r: Float, val stops: FloatArray, val colors: LongArray) : HeadPaint()
}

internal class HeadPart(private val d: String, paint: HeadPaint) {
    val path: Path by lazy { PathParser().parsePathString(d).toPath() }
    val brush: Brush = when (paint) {
        is HeadPaint.Solid -> SolidColor(Color(paint.argb))
        is HeadPaint.Linear -> Brush.linearGradient(
            colorStops = Array(paint.stops.size) { paint.stops[it] to Color(paint.colors[it]) },
            start = Offset(paint.x1, paint.y1), end = Offset(paint.x2, paint.y2)
        )
        is HeadPaint.Radial -> Brush.radialGradient(
            colorStops = Array(paint.stops.size) { paint.stops[it] to Color(paint.colors[it]) },
            center = Offset(paint.cx, paint.cy), radius = paint.r
        )
    }
}

/**
 * 한 단계의 머리: 뒤(발·아가미·입 속) → 몸통(목이 링 속으로 흐려지며 사라짐) → 앞(먹이·얼굴) 순서로 그립니다.
 * [mouth]는 그림 속 입의 각도, [fadeFrom]→[fadeTo]는 목이 투명→불투명해지는 구간입니다.
 */
internal class HeadArt(
    val mouth: Float,
    fadeFrom: FloatArray,
    fadeTo: FloatArray,
    val back: List<HeadPart>,
    val body: List<HeadPart>,
    val front: List<HeadPart>
) {
    val neckFade: Brush = Brush.linearGradient(
        listOf(Color.Transparent, Color.Black),
        start = Offset(fadeFrom[0], fadeFrom[1]), end = Offset(fadeTo[0], fadeTo[1])
    )
}

private fun DrawScope.drawHead(art: HeadArt) {
    art.back.forEach { drawPath(it.path, it.brush) }
    drawIntoCanvas { canvas ->
        canvas.saveLayer(ART_BOUNDS, Paint())
        art.body.forEach { drawPath(it.path, it.brush) }
        drawRect(art.neckFade, ART_BOUNDS.topLeft, ART_BOUNDS.size, blendMode = BlendMode.DstIn)
        canvas.restore()
    }
    art.front.forEach { drawPath(it.path, it.brush) }
}

private fun DrawScope.ringArc(from: Float, to: Float, color: Color, width: Float, r: Float = RING_R) {
    if (to - from <= 0.5f) return
    drawArc(
        color = color, startAngle = from, sweepAngle = to - from, useCenter = false,
        topLeft = Offset(C.x - r, C.y - r), size = Size(r * 2, r * 2),
        style = Stroke(width = width, cap = StrokeCap.Round)
    )
}

fun DrawScope.drawSalamanderGauge(score: Float, tier: ScoreTier) {
    val tone = when (tier) {
        ScoreTier.STABLE -> SalamanderColors.Stable
        ScoreTier.FAIR -> SalamanderColors.Fair
        ScoreTier.CAUTION -> SalamanderColors.Caution
        ScoreTier.REST -> SalamanderColors.Rest
    }
    val art = SalamanderHeadArt.heads.getValue(tier)
    val u = min(size.width, size.height) / 236f
    withTransform({
        translate(size.width / 2f - C.x * u, size.height / 2f - (C.y - 8f) * u)
        scale(u, u, Offset.Zero)
    }) {
        val mouth = -60f + 300f * score.coerceIn(6f, 100f) / 100f
        val neck = mouth - BACK + 4f
        ringArc(-60f, 240f, SalamanderColors.Ring, W)                 // 남은 빨간 링
        ringArc(-60f, neck, tone.rim, W)                              // 몸
        ringArc(-60f, neck, tone.body, W - 7f, RING_R - 1.5f)
        if (neck > -40f) ringArc(-48f, neck - 2f, tone.stripe.copy(alpha = 0.8f), 4f, RING_R - 6.5f) // 등줄기 선
        // 머리: 링 중심 기준으로 돌려 입이 지수 위치에 오게 함
        rotate(mouth - art.mouth, C) { drawHead(art) }
        // 가운데 막대 (단계 색)
        drawRoundRect(tone.stem, Offset(C.x - 13f, 114f), Size(26f, 64f), CornerRadius(13f, 13f))
    }
}

/** 앱 밖(위젯·알림)에서 쓰는 도룡뇽 게이지 그림. 대시보드 게이지와 같은 그리기 코드를 씁니다. */
object SalamanderGaugeBitmap {
    /** [context]는 예전 그림 파일 방식과 호출 모양을 맞추려고 남겨 둔 인자입니다(지금은 쓰지 않음). */
    @Suppress("UNUSED_PARAMETER")
    fun create(context: android.content.Context, score: Int, sizePx: Int): android.graphics.Bitmap {
        val image = ImageBitmap(sizePx, sizePx)
        val scope = androidx.compose.ui.graphics.drawscope.CanvasDrawScope()
        scope.draw(
            androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr,
            androidx.compose.ui.graphics.Canvas(image), Size(sizePx.toFloat(), sizePx.toFloat())
        ) {
            drawSalamanderGauge(score.coerceIn(0, 100).toFloat(), ScoreTier.fromScore(score.coerceIn(1, 100)))
        }
        return image.asAndroidBitmap()
    }
}
