package com.digitscore.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.action.ActionParameters
import java.time.LocalDate
import java.time.ZoneId

/**
 * 위젯이 놓여 있는지와 위젯을 눌러 앱을 연 횟수(날짜별). 평균 비교에 참여한 사람의 하루 요약에만 쓰입니다.
 * 기기 안에만 두고 8일이 지나면 지웁니다.
 */
object WidgetUseStore {
    /** 위젯 탭으로 연 Intent에 붙는 표시. Glance가 같은 이름의 extra로 넣습니다. */
    const val EXTRA_FROM_WIDGET = "from_widget"
    val FROM_WIDGET = ActionParameters.Key<Boolean>(EXTRA_FROM_WIDGET)

    private const val PREFS = "widget_use"
    private const val KEEP_DAYS = 8L

    private val receivers = listOf(
        ScoreWidgetReceiver::class.java,
        ScoreWidgetSmallReceiver::class.java,
        ScoreWidgetBarReceiver::class.java,
        ScoreWidgetLargeReceiver::class.java
    )

    fun isPlaced(context: Context): Boolean = runCatching {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        receivers.any { manager.getAppWidgetIds(ComponentName(context, it)).isNotEmpty() }
    }.getOrDefault(false)

    fun recordTap(context: Context, today: LocalDate = LocalDate.now(ZoneId.systemDefault())) {
        if (!com.digitscore.app.data.benchmark.BenchmarkStore.includesAppUse(context)) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val key = today.toString()
        val cutoff = today.minusDays(KEEP_DAYS).toString()
        prefs.edit().apply {
            prefs.all.keys.filter { it < cutoff }.forEach { remove(it) }
            putInt(key, prefs.getInt(key, 0) + 1)
        }.apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun taps(context: Context, date: LocalDate): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(date.toString(), 0)
}
