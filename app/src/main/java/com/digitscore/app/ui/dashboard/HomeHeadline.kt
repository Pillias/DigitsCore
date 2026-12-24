package com.digitscore.app.ui.dashboard

import com.digitscore.app.data.InitialScoreSeeder

/** 홈 게이지 바로 아래 큰 한 줄. 여러 비교 가운데 지금 가장 쓸모 있는 하나만 고릅니다. */
sealed interface HomeHeadline {
    /** 쉬고 돌아온 직후 한 번: 쉬는 동안 +nP */
    data class RestGain(val points: Int) : HomeHeadline

    /** 처음 하루: 첫 점수가 무엇으로 만든 값인지 */
    data class FirstScore(val notice: InitialScoreSeeder.Notice) : HomeHeadline

    /** 7일 기록부터: 평소 이 시간보다 */
    data class VersusUsual(val diff: Int) : HomeHeadline

    /** 그 전: 어제 이 시간보다 */
    data class VersusYesterday(val diff: Int) : HomeHeadline

    /** 견줄 기록이 없을 때: 지금 흐름(연속 사용·회복 중) */
    data object Flow : HomeHeadline

    companion object {
        fun choose(
            restGain: Int?,
            firstScore: InitialScoreSeeder.Notice?,
            usualDiff: Int?,
            yesterdayDiff: Int?
        ): HomeHeadline = when {
            restGain != null -> RestGain(restGain)
            usualDiff != null -> VersusUsual(usualDiff)
            firstScore != null -> FirstScore(firstScore)
            yesterdayDiff != null -> VersusYesterday(yesterdayDiff)
            else -> Flow
        }
    }
}
