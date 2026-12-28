package com.digitscore.app.model

/**
 * '점수가 도움이 되나요?'에 1~5점으로 답합니다. 3점 이하를 고른 사람에게만 이유를 묻고 메일 초안으로 만듭니다.
 * 자동으로 보내지 않습니다. 사용자가 메일 앱에서 내용을 보고 직접 보냅니다.
 * 고른 점수와 이유, 앱 버전만 넣습니다. 코어 지수·사용 시간·앱 이름·기기 정보는 넣지 않습니다.
 */
object ScoreFeedback {
    val RATINGS = 1..5
    private const val REASON_MAX_RATING = 3

    fun asksReason(rating: Int): Boolean = rating <= REASON_MAX_RATING

    enum class Reason(private val ko: String, private val en: String) {
        HARD_TO_UNDERSTAND("점수가 이해되지 않음", "I don't understand the score"),
        SCREEN_TIME_IS_ENOUGH("기본 스크린타임으로 충분", "Built-in screen time is enough"),
        NEEDS_BLOCKING("차단 기능이 필요", "I need app blocking"),
        OTHER("기타", "Something else");

        fun label(english: Boolean): String = if (english) en else ko
    }

    data class Message(val subject: String, val body: String)

    fun build(rating: Int, reason: Reason, appVersion: String, english: Boolean): Message =
        if (english) Message(
            subject = "[DigitsCore] Score feedback",
            body = "How useful: $rating/${RATINGS.last}\nReason: ${reason.label(true)}\nDigitsCore version: $appVersion\n\nAnything else:\n\n"
        ) else Message(
            subject = "[DigitsCore] 점수 의견",
            body = "도움이 된 정도: $rating/${RATINGS.last}\n이유: ${reason.label(false)}\nDigitsCore 버전: $appVersion\n\n더 하고 싶은 말:\n\n"
        )
}
