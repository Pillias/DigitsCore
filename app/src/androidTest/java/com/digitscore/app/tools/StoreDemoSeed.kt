package com.digitscore.app.tools

import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import com.digitscore.app.data.DigitsDatabase
import com.digitscore.app.data.STAT_HOUR
import com.digitscore.app.data.entity.CoreIndexSampleEntity
import com.digitscore.app.data.entity.ScoreHourEntity
import com.digitscore.app.data.entity.ScoreImpactHourEntity
import com.digitscore.app.data.entity.UsageHourEntity
import com.digitscore.app.data.statisticHour
import com.digitscore.app.engine.ScoreModel
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 스토어 스크린샷용 가짜 기록을 '에뮬레이터의 앱 DB'에 넣습니다. 실기기·CI에서는 돌지 않습니다.
 * 실행(에뮬레이터에서만):
 *   ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.digitscore.app.tools.StoreDemoSeed \
 *     -Pandroid.testInstrumentationRunnerArguments.seedStoreDemo=true
 * 14일 치 시간별 지수·사용·지수 영향과 15일 치 5분 간격 지수를 만듭니다(전형적인 하루: 밤에 회복, 저녁에 내려감).
 * 앱 이름은 화면에서 흐리게 가리므로 실제 패키지(YouTube·Chrome·Gmail)를 씁니다.
 */
class StoreDemoSeed {
    private companion object { const val SAMPLE_TABLE = "core_index_samples" }

    @Test fun seed() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue("seedStoreDemo=true일 때만", args.getString("seedStoreDemo") == "true")
        assumeTrue("에뮬레이터에서만", android.os.Build.FINGERPRINT.contains("generic") || android.os.Build.MODEL.contains("sdk", true) ||
            android.os.Build.HARDWARE.contains("ranchu"))
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = DigitsDatabase.getInstance(context)
        val zone = ZoneId.systemDefault()
        val model = ScoreModel.CURRENT_STORED
        val now = System.currentTimeMillis()
        val nowHour = statisticHour(now)
        val rnd = java.util.Random(7)

        // 하루 안의 지수 모양(시각 → 지수). 밤 회복, 낮 소폭 하락, 저녁 크게 하락. 날마다 조금씩 다르게.
        fun circ(a: Double, b: Double): Double { val d = kotlin.math.abs(a - b) % 24.0; return minOf(d, 24.0 - d) }
        fun bump(h: Double, at: Double, width: Double) = kotlin.math.exp(-circ(h, at) * circ(h, at) / width)
        fun curve(hourOfDay: Double, dayShift: Double): Double {
            val evening = 11.0 * bump(hourOfDay, 22.0, 14.0)
            val lunch = 4.0 * bump(hourOfDay, 12.5, 3.0)
            val night = 4.0 * bump(hourOfDay, 5.0, 6.0)
            return (77.0 + dayShift - evening - lunch + night + 1.2 * sin(2 * PI * hourOfDay / 24.0)).coerceIn(40.0, 95.0)
        }
        fun scoreAt(t: Long): Double {
            val z = Instant.ofEpochMilli(t).atZone(zone)
            val day = z.toLocalDate().toEpochDay()
            // 오늘(최근 하루)은 지금 지수와 이어지게 흔들지 않습니다.
            val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toEpochDay()
            val shift = if (day >= today - 1) 3.5 else ((day * 7919) % 11 - 5).toDouble() * 0.9
            return curve(z.hour + z.minute / 60.0, shift)
        }

        val scores = mutableListOf<ScoreHourEntity>()
        val usage = mutableListOf<UsageHourEntity>()
        val impacts = mutableListOf<ScoreImpactHourEntity>()
        for (i in 1..14 * 24) {
            val h = nowHour - i * STAT_HOUR
            val hod = Instant.ofEpochMilli(h).atZone(zone).hour
            val first = scoreAt(h); val last = scoreAt(h + STAT_HOUR - 1)
            scores += ScoreHourEntity(h, model, h, h + STAT_HOUR - 1, first, last, minOf(first, last) - 0.4, maxOf(first, last) + 0.4)
            val awake = hod in 7..23
            if (!awake) continue
            val evening = hod in 19..23
            val yt = ((if (evening) 14 else if (hod in 12..13) 8 else 3) + rnd.nextInt(5)) * 60_000L
            val chrome = (4 + rnd.nextInt(6)) * 60_000L
            val mail = (1 + rnd.nextInt(3)) * 60_000L
            val unlocks = (if (evening) 6 else 4) + rnd.nextInt(3)
            usage += UsageHourEntity(h, "", "", yt + chrome + mail, yt, unlocks + 2, 2, unlocks, 4 + rnd.nextInt(6))
            usage += UsageHourEntity(h, "com.google.android.youtube", "YouTube", yt, yt, 2, 0)
            usage += UsageHourEntity(h, "com.android.chrome", "Chrome", chrome, 0, 2, 1)
            usage += UsageHourEntity(h, "com.google.android.gm", "Gmail", mail, 0, 2, 1)
            val loss = (first - last).coerceAtLeast(0.0); val gain = (last - first).coerceAtLeast(0.0)
            impacts += ScoreImpactHourEntity(h, "", loss, gain, STAT_HOUR, h, h + STAT_HOUR - 1)
            impacts += ScoreImpactHourEntity(h, "com.google.android.youtube", loss * 0.3, 0.0, yt, h, h + STAT_HOUR - 1)
        }
        db.statisticsDao().putScores(scores)
        db.statisticsDao().putUsage(usage)
        db.statisticsDao().putImpacts(impacts)

        val samples = db.coreIndexSampleDao()
        // 넣는 동안 측정 서비스가 자기 지수를 저장하지 못하게 한 번에 바꿉니다.
        db.withTransaction {
        // 앞서 넣은 가짜 지수를 지우고 다시 넣습니다.
        db.openHelper.writableDatabase.execSQL("DELETE FROM $SAMPLE_TABLE WHERE timestampMillis >= ${now - 16 * 24 * STAT_HOUR}")
        // 홈의 '평소보다'와 내 평소 범위는 7일 넘는 기록이 있어야 나옵니다.
        var t = now - 15 * 24 * STAT_HOUR
        while (t < now - 60_000L) {
            val s = scoreAt(t) + (rnd.nextDouble() - 0.5) * 0.6
            val date = Instant.ofEpochMilli(t).atZone(zone).minusHours(5).toLocalDate().toString()
            samples.insertOrUpdate(CoreIndexSampleEntity(t, t, date, s.toInt(), s, 0.0, 0.0, "balanced", model))
            t += 5 * 60_000L
        }
        // 저장된 지수 상태를 지우면 앱이 마지막 가짜 지수에서 이어 계산해, 게이지와 그래프 끝이 맞습니다.
        db.openHelper.writableDatabase.execSQL("DELETE FROM cumulative_score_state")
        }
    }
}
