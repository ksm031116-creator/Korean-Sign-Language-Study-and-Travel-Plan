package app.signkorean.domain.route

import app.signkorean.domain.common.LocaleTag
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** QA-05: 카카오가 준 노선 이름("3호선", "8111(평일)", "N51(심야)")이 영어·일본어 화면에 그대로 나왔다. */
class TransitLineNamesTest {

    private val en = LocaleTag("en")
    private val ja = LocaleTag("ja")

    @Test
    fun `지하철 번호 노선은 언어별 이름으로 바꾼다`() {
        assertEquals("Line 3", TransitLineNames.localize("3호선", en))
        assertEquals("3号線", TransitLineNames.localize("3호선", ja))
    }

    @Test
    fun `버스 번호 뒤의 운행 구분을 옮긴다`() {
        assertEquals("8111 (weekdays)", TransitLineNames.localize("8111(평일)", en))
        assertEquals("N51 (late night)", TransitLineNames.localize("N51(심야)", en))
        assertEquals("N51（深夜）", TransitLineNames.localize("N51(심야)", ja))
        assertEquals("8111（平日）", TransitLineNames.localize("8111(평일)", ja))
    }

    @Test
    fun `이름 있는 노선은 표의 이름을 쓴다`() {
        assertEquals("AREX (Airport Railroad)", TransitLineNames.localize("공항철도", en))
        assertEquals("新盆唐線", TransitLineNames.localize("신분당선", ja))
    }

    @Test
    fun `숫자·영문 버스 번호는 그대로 둔다`() {
        assertEquals("7212", TransitLineNames.localize("7212", en))
        assertEquals("01A", TransitLineNames.localize("01A", ja))
    }

    @Test
    fun `표에 없는 한글 이름은 지어내지 않고 원문 그대로 둔다`() {
        assertEquals("마을버스", TransitLineNames.localize("마을버스", en))
    }

    @Test
    fun `지원하지 않는 언어는 영어 표기를 쓴다`() {
        assertEquals("Line 2", TransitLineNames.localize("2호선", LocaleTag("fr")))
    }
}
