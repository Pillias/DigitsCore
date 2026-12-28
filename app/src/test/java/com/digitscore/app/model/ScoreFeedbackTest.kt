package com.digitscore.app.model

import com.digitscore.app.model.ScoreFeedback.Reason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoreFeedbackTest {
    @Test fun `한국어 메일에는 고른 점수와 이유, 앱 버전만 들어간다`() {
        val message = ScoreFeedback.build(2, Reason.HARD_TO_UNDERSTAND, "1.1.7", english = false)
        assertEquals("[DigitsCore] 점수 의견", message.subject)
        assertEquals("도움이 된 정도: 2/5\n이유: 점수가 이해되지 않음\nDigitsCore 버전: 1.1.7\n\n더 하고 싶은 말:\n\n", message.body)
    }

    @Test fun `영어 메일에는 고른 점수와 이유, 앱 버전만 들어간다`() {
        val message = ScoreFeedback.build(1, Reason.NEEDS_BLOCKING, "1.1.7", english = true)
        assertEquals("[DigitsCore] Score feedback", message.subject)
        assertEquals("How useful: 1/5\nReason: I need app blocking\nDigitsCore version: 1.1.7\n\nAnything else:\n\n", message.body)
    }

    @Test fun `이유 문구는 언어마다 서로 다르다`() {
        for (english in listOf(true, false)) {
            val labels = Reason.entries.map { it.label(english) }
            assertEquals(4, labels.toSet().size)
            assertTrue(labels.none { it.isBlank() })
        }
    }

    @Test fun `3점 이하일 때만 이유를 묻는다`() {
        assertEquals(listOf(1, 2, 3), ScoreFeedback.RATINGS.filter(ScoreFeedback::asksReason))
        assertEquals(listOf(1, 2, 3, 4, 5), ScoreFeedback.RATINGS.toList())
    }
}
