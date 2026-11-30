package com.digitscore.app.data.benchmark

/**
 * 참여자가 5명 모이기 전에 쓰는 '추정 평균'. 실제 사용자 값이 아니며, 화면에는 '추정 평균'으로 표시합니다.
 *
 * 공개 조사 수치(하루 화면 약 4시간, 잠금 해제 약 60회)로 만든 전형적인 하루 사용 패턴을 앱의 실제 코어 지수
 * 계산기에 넣어 산출했습니다. 사용량 수준 0.6~1.5배 다섯 단계를 같은 비중으로 두고 평균·표준편차를 냈습니다.
 * 근거와 다시 만드는 방법은 docs/BENCHMARK.md '참여자가 적을 때: 추정 평균'. 값은 시험
 * `BenchmarkEstimateTest`가 계산기 결과와 같은지 확인합니다(점수 모델이 바뀌면 시험이 알려 줌).
 *
 * 실제 평균과 섞지 않습니다. 추정값이 공개되어 있어 섞으면 적은 인원의 실제 값이 거꾸로 계산되기 때문입니다.
 */
object BenchmarkEstimate {
    /** 이 값을 만든 점수 모델. 현재 모델과 다르면 쓰지 않습니다. */
    const val MODEL_VERSION = 6

    private fun s(mean: Double, sd: Double) = BenchmarkTable.Stat(mean, sd)

    private fun cell(
        dayType: DayType,
        final: BenchmarkTable.Stat,
        avg: BenchmarkTable.Stat,
        managed: BenchmarkTable.Stat,
        screen: BenchmarkTable.Stat,
        unlocks: BenchmarkTable.Stat,
        rest: BenchmarkTable.Stat,
        hourly: List<BenchmarkTable.Stat>
    ) = BenchmarkTable.Cell(
        dayType = dayType, lifestyle = null, ageBand = null, gender = null, participants = 0,
        final = final, avg = avg, managedMinutes = managed, screenMinutes = screen, unlocks = unlocks,
        longestRestMinutes = rest, hourly = hourly
    )

    val cells: Map<DayType, BenchmarkTable.Cell> = mapOf(
        DayType.ALL to cell(DayType.ALL, final = s(75.8, 7.1), avg = s(77.0, 6.3), managed = s(135.0, 44.3), screen = s(249.0, 78.4), unlocks = s(59.0, 16.1), rest = s(22.0, 7.7), hourly = listOf(s(76.0, 6.2), s(76.3, 6.2), s(76.5, 6.1), s(76.8, 6.0), s(77.0, 6.0), s(77.3, 5.9), s(77.5, 5.9), s(77.4, 5.9), s(76.9, 6.0), s(77.0, 6.1), s(77.5, 6.0), s(77.5, 6.1), s(77.0, 6.2), s(77.0, 6.2), s(76.9, 6.5), s(77.3, 6.4), s(77.8, 6.3), s(77.9, 6.4), s(77.6, 6.3), s(77.6, 6.4), s(76.2, 6.9), s(76.2, 7.0), s(76.1, 6.8), s(75.8, 7.1))),
        DayType.WEEKDAY to cell(DayType.WEEKDAY, final = s(76.7, 7.4), avg = s(77.7, 6.5), managed = s(127.0, 43.8), screen = s(245.0, 84.9), unlocks = s(62.0, 17.9), rest = s(22.0, 8.3), hourly = listOf(s(76.7, 6.5), s(77.0, 6.4), s(77.2, 6.4), s(77.5, 6.3), s(77.7, 6.2), s(78.0, 6.2), s(78.2, 6.1), s(77.9, 6.2), s(77.2, 6.6), s(77.6, 6.5), s(78.0, 6.4), s(78.4, 6.3), s(77.5, 6.6), s(77.5, 6.7), s(77.9, 6.6), s(78.3, 6.5), s(78.7, 6.4), s(79.2, 6.3), s(78.5, 6.4), s(78.4, 6.7), s(77.2, 7.1), s(77.1, 7.2), s(76.8, 7.2), s(76.7, 7.4))),
        DayType.WEEKEND to cell(DayType.WEEKEND, final = s(73.7, 8.3), avg = s(75.0, 7.4), managed = s(155.0, 53.5), screen = s(258.0, 89.1), unlocks = s(51.0, 14.3), rest = s(23.0, 8.7), hourly = listOf(s(74.1, 7.3), s(74.4, 7.3), s(74.7, 7.2), s(74.9, 7.1), s(75.2, 7.0), s(75.5, 7.0), s(75.7, 6.9), s(76.0, 6.8), s(76.1, 6.8), s(75.6, 7.0), s(76.1, 6.9), s(75.1, 7.2), s(75.6, 7.1), s(75.8, 7.1), s(74.3, 7.6), s(74.8, 7.6), s(75.3, 7.5), s(74.9, 7.7), s(75.4, 7.5), s(75.6, 7.5), s(73.8, 8.1), s(73.9, 8.2), s(74.4, 8.1), s(73.7, 8.3)))
    )

    /** 현재 점수 모델과 같을 때만 추정표를 돌려줍니다. */
    fun table(modelVersion: Int): BenchmarkTable? =
        if (modelVersion != MODEL_VERSION) null
        else BenchmarkTable(generatedAt = "estimate", modelVersion = MODEL_VERSION, cells = cells.values.toList(), isEstimate = true)
}
