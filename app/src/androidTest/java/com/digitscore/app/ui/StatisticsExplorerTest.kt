package com.digitscore.app.ui

import android.graphics.Bitmap
import android.content.ContentValues
import android.provider.MediaStore
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.digitscore.app.data.*
import com.digitscore.app.data.entity.*
import com.digitscore.app.i18n.AppLocale
import com.digitscore.app.ui.statistics.StatisticsScreen
import com.digitscore.app.ui.theme.DigitsCoreTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

class StatisticsExplorerTest {
    @get:Rule val compose = createComposeRule()

    @Test fun chartPeriodsRankingsAndDarkLargeTextRender() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val db = Room.inMemoryDatabaseBuilder(context, DigitsDatabase::class.java).build()
        val locale = Locale.getDefault()
        // 화면 글자는 기기 언어가 아니라 앱에 저장된 언어를 따릅니다.
        val language = AppLocale.currentLanguage(context)
        Locale.setDefault(Locale.ENGLISH)
        AppLocale.saveLanguage(context, AppLocale.ENGLISH)
        try {
            val now = System.currentTimeMillis()
            val hour = statisticHour(now)
            val usage = mutableListOf<UsageHourEntity>()
            val scores = mutableListOf<ScoreHourEntity>()
            val impacts = mutableListOf<ScoreImpactHourEntity>()
            // 5시간 전 한 시간은 비워 둡니다. 기록이 없는 시간을 골랐을 때를 봅니다.
            val gap = 5
            for (i in 0 until 14*24) {
                if (i == gap) continue
                val h = hour - (i+1)*STAT_HOUR
                val score = 72.0 + kotlin.math.sin(i/8.0)*5
                scores.add(ScoreHourEntity(h,5,h,h+STAT_HOUR-1,score,score+1,score-2,score+2))
                usage.add(UsageHourEntity(h,"","",900_000,600_000,5,2,3,2))
                usage.add(UsageHourEntity(h,"youtube.test","YouTube",600_000,600_000,3,1))
                usage.add(UsageHourEntity(h,"study.test","Duolingo",300_000,0,2,1))
                impacts.add(ScoreImpactHourEntity(h,"",1.2,0.3,STAT_HOUR,h,h+STAT_HOUR-1))
                impacts.add(ScoreImpactHourEntity(h,"youtube.test",1.2,0.0,0,h,h+STAT_HOUR-1))
                if(i<24) {
                    val date=Instant.ofEpochMilli(h).atZone(ZoneId.systemDefault()).toLocalDate().toString()
                    db.foregroundUsageSessionDao().insertAll(listOf(ForegroundUsageSessionEntity(
                        "youtube.test",h,h+600_000,date,"YouTube",3,isLateNight=false)))
                    db.coreIndexSampleDao().insertOrUpdate(CoreIndexSampleEntity(h,h,date,score.toInt(),score,0.0,0.0,"balanced",5))
                }
            }
            db.statisticsDao().putUsage(usage); db.statisticsDao().putScores(scores); db.statisticsDao().putImpacts(impacts)
            val dark = mutableStateOf(false)
            compose.setContent {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, if(dark.value) 1.3f else 1f)) {
                    DigitsCoreTheme(darkTheme=dark.value) { StatisticsScreen({}, db) }
                }
            }
            compose.waitUntil(15_000) { compose.onAllNodesWithText("Core Index").fetchSemanticsNodes().isNotEmpty() }
            compose.waitUntil(15_000) {
                compose.onAllNodes(hasTestTag("statistics-score") and hasText("72.0")).fetchSemanticsNodes().isNotEmpty()
            }
            compose.waitForIdle()
            fun screenshot(name: String) {
                instrumentation.uiAutomation.takeScreenshot().also { image ->
                    // AGP removes the test app after the suite; keep synthetic screenshots
                    // in the disposable emulator's media collection for visual QA.
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, "statistics-$name.png")
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/DigitsCoreTests")
                    }
                    val uri = checkNotNull(context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
                    checkNotNull(context.contentResolver.openOutputStream(uri)).use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
                    image.recycle()
                }
            }
            screenshot("light")
            // Selecting an hour without a reading must show missing data,
            // never a made-up score or the score of another hour.
            val end = System.currentTimeMillis()
            val period = 30L*24*STAT_HOUR
            val gapCenter = hour - (gap+1)*STAT_HOUR + STAT_HOUR/2
            compose.onNodeWithContentDescription("Core Index Chart").performTouchInput {
                click(Offset(width * ((gapCenter - (end - period)).toFloat() / period), height / 2f))
            }
            compose.waitForIdle()
            compose.onNodeWithTag("statistics-score").assertTextEquals("—")
            compose.onAllNodesWithText("80.0", substring = true).assertCountEquals(0)
            compose.onNodeWithText("Clear").performClick()
            compose.onNodeWithTag("statistics-list").performScrollToNode(hasText("Impact"))
            compose.onNodeWithText("Impact").performClick()
            compose.onNodeWithTag("statistics-list").performScrollToNode(hasText("YouTube"))
            compose.onNodeWithText("YouTube").performClick()
            compose.waitForIdle(); screenshot("app")
            compose.onNode(hasContentDescription("Back") and hasAnyAncestor(isDialog())).performClick()
            compose.onNodeWithTag("statistics-list").performScrollToNode(hasText("Daily (4W)"))
            compose.onNodeWithText("Daily (4W)").performClick()
            compose.waitForIdle(); screenshot("daily")
            compose.runOnIdle { dark.value=true }
            compose.onNodeWithTag("statistics-list").performScrollToIndex(0)
            compose.waitForIdle(); screenshot("dark-large")
        } finally { AppLocale.saveLanguage(context, language); Locale.setDefault(locale); db.close() }
    }
}
