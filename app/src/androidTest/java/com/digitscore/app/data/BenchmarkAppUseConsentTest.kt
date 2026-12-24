package com.digitscore.app.data

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.digitscore.app.data.benchmark.BenchmarkProfile
import com.digitscore.app.data.benchmark.BenchmarkStore
import com.digitscore.app.widget.WidgetUseStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** 앱·위젯 사용은 그 안내를 보고 참여한 사람만 셉니다. 실제 참여 상태를 건드리지 않게 따로 둔 저장소를 씁니다. */
@RunWith(AndroidJUnit4::class)
class BenchmarkAppUseConsentTest {
    private val today = LocalDate.of(2026, 12, 25)
    private val context = object : ContextWrapper(InstrumentationRegistry.getInstrumentation().targetContext) {
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
            super.getSharedPreferences("consent_test_$name", mode)
    }

    @Before
    @After
    fun clear() {
        listOf("benchmark_participation", "widget_use").forEach {
            context.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    @Test
    fun joiningNowIncludesAppUseAndLeavingStopsIt() {
        assertFalse(BenchmarkStore.includesAppUse(context))
        BenchmarkStore.join(context, BenchmarkProfile(), today, 1_000L)
        assertTrue(BenchmarkStore.includesAppUse(context))
        WidgetUseStore.recordTap(context, today)
        assertEquals(1, WidgetUseStore.taps(context, today))

        BenchmarkStore.leave(context)
        assertFalse(BenchmarkStore.includesAppUse(context))
        assertEquals(0, WidgetUseStore.taps(context, today))
    }

    @Test
    fun earlierParticipantsAreNotCounted() {
        // 1.1.5 이하에서 참여한 상태: 참여 중이지만 새 항목 안내를 본 표시가 없습니다.
        context.getSharedPreferences("benchmark_participation", Context.MODE_PRIVATE)
            .edit().putBoolean("enabled", true).commit()
        assertTrue(BenchmarkStore.isEnabled(context))
        assertFalse(BenchmarkStore.includesAppUse(context))
        WidgetUseStore.recordTap(context, today)
        assertEquals(0, WidgetUseStore.taps(context, today))
    }

    @Test
    fun nonParticipantsAreNotCounted() {
        WidgetUseStore.recordTap(context, today)
        assertEquals(0, WidgetUseStore.taps(context, today))
    }
}
