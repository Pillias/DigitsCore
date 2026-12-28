package com.digitscore.app.ui.statistics

/**
 * 일별·요일별 그래프에서 이어 그릴 날의 묶음. [models]는 날마다의 점수 모델이고 기록이 없는 날은 null입니다.
 * 기록이 없는 날을 건너뛰거나 점수 계산 모델이 바뀌면 선을 끊습니다.
 */
internal fun dailySegments(models: List<Int?>): List<IntRange> {
    val segments = mutableListOf<IntRange>()
    models.forEachIndexed { i, model ->
        if (model == null) return@forEachIndexed
        val last = segments.lastOrNull()
        if (last != null && last.last == i - 1 && models[i - 1] == model) segments[segments.lastIndex] = last.first..i
        else segments += i..i
    }
    return segments
}
