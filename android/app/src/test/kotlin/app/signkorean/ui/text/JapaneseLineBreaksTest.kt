package app.signkorean.ui.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * QA-19 후속: Galaxy S24+(Android 16)는 플랫폼의 문절 줄바꿈(WordBreak.Phrase)이 동작하지 않아
 * 「まず目に / する看板です」처럼 낱말 가운데서 끊겼다. 문절 안의 일본어 글자 사이에 줄바꿈 금지(U+2060)를 넣는다.
 */
class JapaneseLineBreaksTest {

    private val wj = '\u2060'

    @Test
    fun `문절 안의 일본어 글자 사이에는 줄바꿈 금지 문자를 넣고 문절 경계는 비워 둔다`() {
        assertEquals(
            "ま${wj}ず" + "目${wj}に${wj}す${wj}る" + "看${wj}板${wj}で${wj}す${wj}。",
            JapaneseLineBreaks.join(listOf("まず", "目にする", "看板です。")),
        )
    }

    @Test
    fun `자리표시자와 라틴 문자·숫자 사이에는 아무것도 넣지 않는다`() {
        assertEquals("%1\$sを${wj}追${wj}加", JapaneseLineBreaks.join(listOf("%1\$sを追加")))
        assertEquals("Wi-Fiの${wj}マ${wj}ー${wj}ク", JapaneseLineBreaks.join(listOf("Wi-Fiのマーク")))
    }

    @Test
    fun `실제 문장은 BudouX 문절로 나눠 낱말 가운데에 줄바꿈 기회가 남지 않는다`() {
        val out = JapaneseLineBreaks.apply("ドア、トイレ、営業時間、駅。街に出てまず目にする看板です。")
        assertTrue("目に·する 사이는 끊지 않는다", out.contains("目${wj}に${wj}す${wj}る"))
        assertFalse("문절 경계(まず|目にする)는 끊을 수 있다", out.contains("ず${wj}目"))
        assertEquals("ドア、トイレ、営業時間、駅。街に出てまず目にする看板です。", out.replace(wj.toString(), ""))
    }

    @Test
    fun `일본어가 없는 문장은 그대로`() {
        assertEquals("Find a sign. Find your Seoul.", JapaneseLineBreaks.apply("Find a sign. Find your Seoul."))
    }
}
