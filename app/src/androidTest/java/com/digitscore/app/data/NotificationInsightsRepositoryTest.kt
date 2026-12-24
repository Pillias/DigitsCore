package com.digitscore.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.digitscore.app.data.entity.NotificationEventEntity
import com.digitscore.app.data.notifications.NotificationCutStore
import com.digitscore.app.data.notifications.NotificationInsightsRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** DB에 등급이 저장되지 않은 앱도 기본 등급으로 제안에서 빠지는지, 다시 온 알림의 마지막 기록을 바로 찾는지 확인합니다. */
@RunWith(AndroidJUnit4::class)
class NotificationInsightsRepositoryTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val dao get() = DigitsDatabase.getInstance(context).notificationEventDao()
    private val inserted = mutableListOf<Long>()
    private val hour = 3_600_000L

    @After
    fun removeOnlyTestRows() = runBlocking {
        val db = DigitsDatabase.getInstance(context).openHelper.writableDatabase
        inserted.forEach { db.execSQL("DELETE FROM notification_events WHERE id = $it") }
    }

    private suspend fun add(pkg: String, at: Long, source: Int = NotificationEventEntity.SOURCE_USAGE_EVENTS, key: String? = null) {
        inserted += dao.insert(NotificationEventEntity(packageName = pkg, postedAt = at, source = source, keyHash = key))
    }

    @Test
    fun essentialAppsAndMessengersAreNeverSuggested() = runBlocking {
        val now = System.currentTimeMillis()
        val essential = listOf("com.kakaobank.channel", "com.google.android.dialer", "com.kakao.talk", "com.google.android.apps.messaging")
        // 열어 보지 않은 알림 30회: 등급과 상관없이 모두 '무시함' 후보가 되는 양
        (essential + "com.coupang.mobile").forEach { pkg -> repeat(30) { add(pkg, now - (it * 4L + 1) * hour) } }

        val report = NotificationInsightsRepository.load(context, now - 7 * 24 * hour, now)
        val suggested = report.suggestions.map { it.packageName }

        essential.forEach { pkg ->
            assertTrue("$pkg 목록에는 보여야 합니다", report.apps.any { it.packageName == pkg })
            assertFalse("$pkg 제안에서 빠져야 합니다", pkg in suggested)
        }
        assertTrue("com.coupang.mobile" in suggested)
    }

    @Test
    fun openingSettingsRestsTheSuggestionAndShowsTheEffect() = runBlocking {
        val now = System.currentTimeMillis()
        val pkg = "com.google.android.youtube" // 에뮬레이터에 깔려 있는 관리 앱
        val saved = NotificationCutStore.all(context, now)
        try {
            NotificationCutStore.clearAll(context)
            repeat(48) { add(pkg, now - (it * 2L + 97) * hour) } // 4~8일 전
            repeat(12) { add(pkg, now - (it + 1L) * hour) }
            val start = now - 7 * 24 * hour
            assertTrue(NotificationInsightsRepository.load(context, start, now).suggestions.any { it.packageName == pkg })

            NotificationCutStore.markOpened(context, pkg, now - 4 * 24 * hour)
            val report = NotificationInsightsRepository.load(context, start, now)
            assertFalse(report.suggestions.any { it.packageName == pkg })
            val effect = report.effects.first { it.packageName == pkg }
            assertEquals(12, effect.after)
            assertTrue(effect.before > effect.after)
        } finally {
            NotificationCutStore.clearAll(context)
            saved.forEach { (p, at) -> NotificationCutStore.markOpened(context, p, at) }
        }
    }

    @Test
    fun lastListenerEventKnowsWhetherItWasRemoved() = runBlocking {
        val key = "test-key-${System.nanoTime()}"
        val now = System.currentTimeMillis()
        assertNull(dao.lastListenerEvent(key))
        add("shop.test", now - 2 * hour, NotificationEventEntity.SOURCE_LISTENER, key)
        assertNull(dao.lastListenerEvent(key)!!.removedAt)
        dao.markRemoved(key, now - hour, 2)
        assertNotNull(dao.lastListenerEvent(key)!!.removedAt)
        add("shop.test", now, NotificationEventEntity.SOURCE_LISTENER, key)
        assertEquals(now, dao.lastListenerEvent(key)!!.postedAt)
        assertNull(dao.lastListenerEvent(key)!!.removedAt)
    }
}
