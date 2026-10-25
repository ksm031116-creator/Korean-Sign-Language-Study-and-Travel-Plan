package app.signkorean.ui.text

/** 일본어 문절 줄바꿈 (QA-19 후속). */
object JapaneseLineBreaks {
    fun join(phrases: List<String>): String = phrases.joinToString("")
    fun apply(text: String): String = text
}
