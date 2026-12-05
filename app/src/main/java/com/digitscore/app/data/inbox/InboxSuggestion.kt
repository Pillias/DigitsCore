package com.digitscore.app.data.inbox

/**
 * 알림함 '써 볼 만한 기능'. 설정 안쪽에 있어 찾기 어려운 기능을 첫날부터 조용히 알려 둡니다.
 * 기록이 아니라 지금 상태라서, 사용자가 켜거나 참여하면 저절로 사라집니다.
 * 새 소식 점은 처음 한 번만 켭니다(알림함을 열어 본 뒤에는 점을 다시 켜지 않음).
 */
enum class InboxSuggestion {
    /** 다른 사용자 평균과 비교(서버 주소가 있는 빌드에서, 참여하지 않았을 때) */
    BENCHMARK;

    fun title(english: Boolean): String = when (this) {
        BENCHMARK -> if (english) "Compare with other users" else "다른 사용자 평균과 비교해 볼 수 있어요"
    }

    fun body(english: Boolean): String = when (this) {
        BENCHMARK -> if (english) "See where your index sits against the average. No app names or account are sent, and you can stop anytime."
        else "내 지수가 평균과 비교해 어디쯤인지 보여 줍니다. 앱 이름이나 계정은 보내지 않고, 언제든 그만둘 수 있습니다."
    }

    fun action(english: Boolean): String = when (this) {
        BENCHMARK -> if (english) "Take a look" else "살펴보기"
    }

    companion object {
        fun resolve(benchmarkAvailable: Boolean, benchmarkJoined: Boolean): List<InboxSuggestion> = buildList {
            if (benchmarkAvailable && !benchmarkJoined) add(BENCHMARK)
        }
    }
}
