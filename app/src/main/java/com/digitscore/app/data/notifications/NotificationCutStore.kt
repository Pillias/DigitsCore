package com.digitscore.app.data.notifications

import android.content.Context

/**
 * DigitsCore에서 알림 설정을 연 앱과 시각. 제안을 잠시 쉬고 알림이 얼마나 줄었는지 비교하는 데만 씁니다.
 * 실제로 껐는지는 Android가 알려 주지 않아, 이후 알림 수로 판단합니다. 기기 안에만 두고 30일 지나면 지웁니다.
 */
object NotificationCutStore {
    private const val PREFS = "notification_cuts"
    private const val DAY = 24 * 3_600_000L

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 제안을 쉬는 동안 다시 열면 처음 시각을 지킵니다. 줄어든 뒤를 '열기 전'으로 세지 않게 하려는 것입니다. */
    fun timeToKeep(previous: Long?, now: Long): Long =
        if (previous != null && now - previous in 0 until NotificationInsights.SUGGESTION_REST_DAYS * DAY) previous else now

    fun markOpened(context: Context, packageName: String, now: Long = System.currentTimeMillis()) {
        val saved = all(context, now)
        prefs(context).edit().putLong(packageName, timeToKeep(saved[packageName], now)).apply()
    }

    fun all(context: Context, now: Long = System.currentTimeMillis()): Map<String, Long> {
        val saved = prefs(context).all.mapNotNull { (pkg, at) -> (at as? Long)?.let { pkg to it } }.toMap()
        val (kept, old) = saved.entries.partition { now - it.value < NotificationInsights.RETENTION_DAYS * DAY }
        if (old.isNotEmpty()) prefs(context).edit().apply { old.forEach { remove(it.key) } }.apply()
        return kept.associate { it.key to it.value }
    }

    fun clearAll(context: Context) {
        prefs(context).edit().clear().commit()
    }
}
