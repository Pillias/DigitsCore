package com.digitscore.app.i18n

/**
 * 앱 이름처럼 정해지지 않은 말 뒤에 붙는 조사를 고릅니다.
 * 한글로 끝나면 받침에 맞추고, 영문·숫자처럼 읽는 법을 알 수 없으면 '은(는)'으로 둘 다 적습니다.
 */
object KoreanParticle {
    fun topic(word: String): String = word + pick(word, "은", "는")
    fun objective(word: String): String = word + pick(word, "을", "를")

    private fun pick(word: String, withFinal: String, withoutFinal: String): String {
        val last = word.trimEnd().lastOrNull() ?: return withoutFinal
        if (last !in '가'..'힣') return "$withFinal($withoutFinal)"
        return if ((last - '가') % 28 != 0) withFinal else withoutFinal
    }
}
