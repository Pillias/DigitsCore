package com.digitscore.app.data.benchmark

import org.json.JSONObject

/**
 * 서버가 하루 두 번 만드는 `benchmark_v1.json`. 형식은 docs/BENCHMARK.md와 같습니다.
 *
 * 서버가 5명 미만 칸을 빼고 보내지만, 앱도 [MIN_PARTICIPANTS] 미만 칸과 다른 점수 모델 표는 버립니다.
 */
data class BenchmarkTable(
    val generatedAt: String,
    val modelVersion: Int,
    val cells: List<Cell>,
    /** true면 서버의 실제 평균이 아니라 앱에 든 [BenchmarkEstimate]. 화면에 '추정 평균'으로 표시합니다. */
    val isEstimate: Boolean = false
) {
    data class Stat(val mean: Double, val sd: Double)

    data class Cell(
        val dayType: DayType,
        val lifestyle: Lifestyle?,
        val ageBand: AgeBand?,
        val gender: Gender?,
        val participants: Int,
        val final: Stat?,
        val avg: Stat?,
        val managedMinutes: Stat?,
        val screenMinutes: Stat?,
        val unlocks: Stat?,
        val longestRestMinutes: Stat?,
        val hourly: List<Stat?>
    ) {
        /** 선택 분류가 없는 '요일 유형만' 칸. 무료 화면은 이 칸만 씁니다. */
        val isDayTypeOnly: Boolean get() = lifestyle == null && ageBand == null && gender == null
    }

    /** 같은 요일 유형 칸 → 없으면 전체 칸. 둘 다 없으면 null(비교를 보여 주지 않음). */
    fun cellFor(dayType: DayType): Cell? =
        cells.firstOrNull { it.dayType == dayType && it.isDayTypeOnly }
            ?: cells.firstOrNull { it.dayType == DayType.ALL && it.isDayTypeOnly }

    companion object {
        const val SCHEMA = 1
        const val MIN_PARTICIPANTS = 5

        /** 형식이 다르거나 읽을 수 없으면 null. 점수 모델이 다르면 섞이지 않게 null. */
        fun parse(json: String, expectedModelVersion: Int): BenchmarkTable? = runCatching {
            val root = JSONObject(json)
            if (root.optInt("schema", -1) != SCHEMA) return null
            val model = root.optInt("modelVersion", -1)
            if (model != expectedModelVersion) return null
            val minAllowed = maxOf(MIN_PARTICIPANTS, root.optInt("minParticipants", MIN_PARTICIPANTS))
            val array = root.optJSONArray("cells") ?: return null
            val cells = (0 until array.length()).mapNotNull { i ->
                val c = array.optJSONObject(i) ?: return@mapNotNull null
                val participants = c.optInt("participants", 0)
                if (participants < minAllowed) return@mapNotNull null
                val dayType = DayType.fromWire(c.optString("dayType", "")) ?: return@mapNotNull null
                val hourlyArray = c.optJSONArray("hourly")
                Cell(
                    dayType = dayType,
                    lifestyle = c.optStringOrNull("lifestyle")?.let(Lifestyle::fromWire)?.takeIf { it != Lifestyle.NONE },
                    ageBand = c.optStringOrNull("ageBand")?.let(AgeBand::fromWire)?.takeIf { it != AgeBand.NONE },
                    gender = c.optStringOrNull("gender")?.let(Gender::fromWire)?.takeIf { it != Gender.NONE },
                    participants = participants,
                    final = c.stat("final"),
                    avg = c.stat("avg"),
                    managedMinutes = c.stat("managedMin"),
                    screenMinutes = c.stat("screenMin"),
                    unlocks = c.stat("unlocks"),
                    longestRestMinutes = c.stat("longestRestMin"),
                    hourly = List(24) { h -> hourlyArray?.optJSONObject(h)?.toStat() }
                )
            }
            BenchmarkTable(root.optString("generatedAt", ""), model, cells)
        }.getOrNull()

        private fun JSONObject.optStringOrNull(key: String): String? =
            if (has(key) && !isNull(key)) optString(key) else null

        private fun JSONObject.stat(key: String): Stat? = optJSONObject(key)?.toStat()

        private fun JSONObject.toStat(): Stat? {
            val mean = optDouble("mean", Double.NaN)
            val sd = optDouble("sd", Double.NaN)
            if (mean.isNaN() || mean.isInfinite()) return null
            return Stat(mean, if (sd.isNaN() || sd.isInfinite() || sd < 0) 0.0 else sd)
        }
    }
}

/** 화면에 숫자로 내지 않고 판정에만 쓰는 '평균보다 많음/비슷/적음' (±0.5 표준편차). */
enum class Versus { MORE, SIMILAR, LESS }

object BenchmarkComparison {
    const val SIMILAR_SD = 0.5

    fun versus(value: Double, stat: BenchmarkTable.Stat): Versus {
        // 표준편차가 0이면 1단위 이내를 '비슷'으로 봅니다.
        val band = maxOf(stat.sd * SIMILAR_SD, 1.0)
        return when {
            value > stat.mean + band -> Versus.MORE
            value < stat.mean - band -> Versus.LESS
            else -> Versus.SIMILAR
        }
    }

    /**
     * 히어로 카드: 지금 지수 − 같은 요일 유형·같은 시간대 다른 사용자 평균(정수 P).
     * 그 시간 칸이 없으면 하루 평균으로, 그것도 없으면 null.
     */
    fun scoreDifference(table: BenchmarkTable?, dayType: DayType, hourOfDay: Int, currentExactScore: Double): Int? {
        val cell = table?.cellFor(dayType) ?: return null
        val reference = cell.hourly.getOrNull(hourOfDay) ?: cell.avg ?: return null
        return kotlin.math.round(currentExactScore - reference.mean).toInt()
    }
}

object BenchmarkTables {
    /** 서버 표에 오늘 쓸 칸(같은 요일 유형 또는 전체)이 있으면 서버 표, 없으면 추정표. 둘을 섞지 않습니다. */
    fun choose(real: BenchmarkTable?, estimate: BenchmarkTable?, dayType: DayType): BenchmarkTable? =
        real?.takeIf { it.cellFor(dayType) != null } ?: estimate
}
