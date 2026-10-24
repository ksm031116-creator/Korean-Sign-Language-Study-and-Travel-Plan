package app.signkorean.domain.locale

import app.signkorean.domain.common.LocaleTag
import app.signkorean.testing.FakeCurrentLocale
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** QA-03: 기기 언어가 지원 언어가 아니면 시스템 부품(날짜·시간 선택기, 시트 읽기 문구)이 기기 언어로 나온다. */
class PinAppLanguageTest {

    private val en = LocaleTag("en")
    private val ja = LocaleTag("ja")

    @Test
    fun `기기 언어가 지원되지 않으면 정한 언어를 앱 언어로 저장한다`() {
        val locale = FakeCurrentLocale(device = listOf("ko-KR"))
        PinAppLanguage(locale)(listOf(en, ja))
        assertEquals(en, locale.selected())
    }

    @Test
    fun `두 번째 기기 언어가 지원되면 그 언어로 저장한다`() {
        val locale = FakeCurrentLocale(device = listOf("ko-KR", "ja-JP"))
        PinAppLanguage(locale)(listOf(en, ja))
        assertEquals(ja, locale.selected())
    }

    @Test
    fun `기기 언어가 지원 언어면 저장하지 않고 기기 언어를 계속 따른다`() {
        val locale = FakeCurrentLocale(device = listOf("ja-JP"))
        PinAppLanguage(locale)(listOf(en, ja))
        assertNull(locale.selected())
    }

    @Test
    fun `사용자가 이미 고른 언어는 바꾸지 않는다`() {
        val locale = FakeCurrentLocale(device = listOf("ko-KR"), selected = ja)
        PinAppLanguage(locale)(listOf(en, ja))
        assertEquals(ja, locale.selected())
    }
}
