package app.signkorean.ui.plan

import org.junit.Assert.assertEquals
import org.junit.Test

/** QA-22: 일본어로 바꿔도 샘플 여행 이름이 "Sample day in Seoul"(만든 때의 언어)로 남았다. */
class SampleTripTitleTest {

    private val known = setOf("Sample day in Seoul", "ソウルのサンプルの一日")

    @Test
    fun `이름을 바꾸지 않은 샘플 여행은 지금 언어의 샘플 이름으로 보인다`() {
        assertEquals("ソウルのサンプルの一日", SampleTripTitle.display("Sample day in Seoul", known, current = "ソウルのサンプルの一日"))
        assertEquals("Sample day in Seoul", SampleTripTitle.display("ソウルのサンプルの一日", known, current = "Sample day in Seoul"))
    }

    @Test
    fun `사용자가 지은 이름은 그대로 둔다`() {
        assertEquals("Autumn in Seoul", SampleTripTitle.display("Autumn in Seoul", known, current = "ソウルのサンプルの一日"))
    }
}
