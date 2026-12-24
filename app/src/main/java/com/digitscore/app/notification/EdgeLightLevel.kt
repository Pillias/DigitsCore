package com.digitscore.app.notification

/**
 * 화면 신호등 단계. 쉬지 않고 이어 쓰는 동안 켜질 때마다 테두리가 넓어지고 한 번 더 깜빡입니다.
 * 세 번째에서 멈춥니다. 더 키우면 화면을 가려 막는 것과 다르지 않기 때문입니다.
 */
object EdgeLightLevel {
    const val MAX = 3

    /** 가로 화면은 높이가 낮아 영상·게임을 덜 가리도록 줄입니다. */
    private const val LANDSCAPE_RATIO = 0.6f

    /** [breathMillis]는 한 번 밝아졌다 어두워지는 시간, [strength]는 가장 밝을 때의 세기(0~1)입니다. */
    data class Spec(
        val depthDp: Float,
        val rimDp: Float,
        val blurDp: Float,
        val strength: Float,
        val breaths: Int,
        val breathMillis: Long
    ) {
        val totalMillis: Long get() = breaths * breathMillis
        fun depthFor(landscape: Boolean): Float = scaled(depthDp, landscape)
        fun rimFor(landscape: Boolean): Float = scaled(rimDp, landscape)
        private fun scaled(value: Float, landscape: Boolean) = if (landscape) value * LANDSCAPE_RATIO else value
    }

    private val specs = listOf(
        Spec(depthDp = 22f, rimDp = 14f, blurDp = 14f, strength = 0.8f, breaths = 2, breathMillis = 2_400L),
        Spec(depthDp = 38f, rimDp = 28f, blurDp = 22f, strength = 0.9f, breaths = 3, breathMillis = 2_300L),
        Spec(depthDp = 54f, rimDp = 40f, blurDp = 28f, strength = 1f, breaths = 4, breathMillis = 2_000L)
    )

    fun spec(level: Int): Spec = specs[level.coerceIn(1, MAX) - 1]

    /** 지난 신호등이 이번 연속 사용([stretchStartedAt]부터) 안에 켜졌으면 한 단계 올리고, 쉬었다 다시 쓰는 것이면 1단계부터. */
    fun next(previousLevel: Int, previousAt: Long, stretchStartedAt: Long): Int =
        if (previousLevel > 0 && previousAt >= stretchStartedAt) (previousLevel + 1).coerceAtMost(MAX) else 1
}
