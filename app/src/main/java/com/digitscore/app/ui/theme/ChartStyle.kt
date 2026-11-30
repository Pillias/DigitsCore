package com.digitscore.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * 지수 그래프 공통 표기 (홈·통계가 같은 모양을 씁니다).
 * - 목표 지수: 호박색 짧은 점선
 * - 평균(다른 사용자 또는 추정): 회색 점선
 * - 보통 범위(평균 ± 1 표준편차): 옅은 회색 띠
 * 회색은 반투명이라 밝은·어두운 테마 모두에서 배경 위에 보입니다.
 */
object BenchmarkChartStyle {
    val goalColor = Color(0xFFBA7517)
    val averageColor = Color(0xFF8A8A84)
    val bandColor = Color(0xFF8A8A84).copy(alpha = 0.16f)
}

/** 오늘 목표 링의 색 규칙: 여유 초록, 80% 넘으면 노랑, 넘기면 빨강. 지수 단계 색과 섞지 않습니다. */
object GoalRingStyle {
    fun color(used: Double, limit: Double): Color = when {
        limit <= 0.0 -> ScoreGreen
        used > limit -> ScoreRed
        used >= limit * 0.8 -> ScoreYellow
        else -> ScoreGreen
    }
}
