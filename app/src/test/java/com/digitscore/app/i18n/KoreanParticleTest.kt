package com.digitscore.app.i18n

import org.junit.Assert.assertEquals
import org.junit.Test

class KoreanParticleTest {
    @Test
    fun particleFollowsFinalConsonant() {
        assertEquals("유튜브는", KoreanParticle.topic("유튜브"))
        assertEquals("쿠팡은", KoreanParticle.topic("쿠팡"))
        assertEquals("유튜브를", KoreanParticle.objective("유튜브"))
        assertEquals("쿠팡을", KoreanParticle.objective("쿠팡"))
        assertEquals("YouTube은(는)", KoreanParticle.topic("YouTube"))
    }
}
