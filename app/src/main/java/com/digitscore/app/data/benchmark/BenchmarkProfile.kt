package com.digitscore.app.data.benchmark

/**
 * 참여할 때 한 번 묻는 선택 입력 3개. 모두 '응답 안 함'이 기본입니다.
 * [wire]는 서버로 가는 값이고 바꾸면 서버 집계가 깨지므로 고정합니다.
 */
enum class AgeBand(val wire: String, val ko: String, val en: String) {
    NONE("none", "응답 안 함", "Prefer not to say"),
    TEENS("14-19", "14~19세", "14-19"),
    TWENTIES("20s", "20대", "20s"),
    THIRTIES("30s", "30대", "30s"),
    FORTIES("40s", "40대", "40s"),
    FIFTY_PLUS("50+", "50대 이상", "50+");

    companion object {
        fun fromWire(value: String?): AgeBand = entries.firstOrNull { it.wire == value } ?: NONE
    }
}

enum class Gender(val wire: String, val ko: String, val en: String) {
    NONE("none", "응답 안 함", "Prefer not to say"),
    MALE("male", "남", "Male"),
    FEMALE("female", "여", "Female");

    companion object {
        fun fromWire(value: String?): Gender = entries.firstOrNull { it.wire == value } ?: NONE
    }
}

enum class Lifestyle(val wire: String, val ko: String, val en: String) {
    NONE("none", "응답 안 함", "Prefer not to say"),
    WORKER("worker", "직장인", "Working"),
    STUDENT("student", "학생", "Student"),
    OTHER("other", "기타", "Other");

    companion object {
        fun fromWire(value: String?): Lifestyle = entries.firstOrNull { it.wire == value } ?: NONE
    }
}

data class BenchmarkProfile(
    val ageBand: AgeBand = AgeBand.NONE,
    val gender: Gender = Gender.NONE,
    val lifestyle: Lifestyle = Lifestyle.NONE
)

enum class DayType(val wire: String) {
    ALL("all"), WEEKDAY("weekday"), WEEKEND("weekend");

    companion object {
        fun of(date: java.time.LocalDate): DayType = when (date.dayOfWeek) {
            java.time.DayOfWeek.SATURDAY, java.time.DayOfWeek.SUNDAY -> WEEKEND
            else -> WEEKDAY
        }

        fun fromWire(value: String?): DayType? = entries.firstOrNull { it.wire == value }
    }
}
