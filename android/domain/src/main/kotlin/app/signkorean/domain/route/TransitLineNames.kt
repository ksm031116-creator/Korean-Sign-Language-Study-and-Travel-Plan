package app.signkorean.domain.route

import app.signkorean.domain.common.LocaleTag

/**
 * 공급자(카카오)가 한국어로 주는 노선 이름을 사용자 언어 표기로 바꾼다 (QA-05).
 *
 * - 번호 지하철 "3호선" → "Line 3" / "3号線"
 * - 버스 번호 뒤 운행 구분 "8111(평일)" → "8111 (weekdays)" / "8111（平日）"
 * - 이름 있는 노선은 아래 표의 공식 표기
 * - 표에 없는 한글 이름은 지어내지 않고 원문 그대로 둔다(한글을 읽는 사용자가 대상).
 * 영어·일본어 외 언어는 영어 표기를 쓴다.
 */
object TransitLineNames {

    fun localize(name: String, language: LocaleTag): String {
        val ja = language.value == "ja"
        val trimmed = name.trim()
        NUMBERED.matchEntire(trimmed)?.let { m ->
            val n = m.groupValues[1]
            return if (ja) "${n}号線" else "Line $n"
        }
        NAMED[trimmed]?.let { return if (ja) it.second else it.first }
        QUALIFIED.matchEntire(trimmed)?.let { m ->
            val base = localize(m.groupValues[1], language)
            val note = QUALIFIERS[m.groupValues[2]] ?: return trimmed
            return if (ja) "$base（${note.second}）" else "$base (${note.first})"
        }
        return trimmed
    }

    private val NUMBERED = Regex("""(\d+)호선""")
    private val QUALIFIED = Regex("""(.+?)\s*\((.+)\)""")

    /** 운행 구분 (영어, 일본어). */
    private val QUALIFIERS = mapOf(
        "평일" to ("weekdays" to "平日"),
        "주말" to ("weekends" to "週末"),
        "공휴일" to ("holidays" to "祝日"),
        "휴일" to ("holidays" to "休日"),
        "심야" to ("late night" to "深夜"),
        "급행" to ("express" to "急行"),
        "일반" to ("local" to "普通"),
        "직행" to ("direct" to "直行"),
    )

    /** 이름 있는 수도권 노선 (영어, 일본어). 서울교통공사·코레일 안내 표기를 따른다. */
    private val NAMED = mapOf(
        "공항철도" to ("AREX (Airport Railroad)" to "空港鉄道"),
        "신분당선" to ("Shinbundang Line" to "新盆唐線"),
        "경의중앙선" to ("Gyeongui–Jungang Line" to "京義・中央線"),
        "수인분당선" to ("Suin–Bundang Line" to "水仁・盆唐線"),
        "경춘선" to ("Gyeongchun Line" to "京春線"),
        "경강선" to ("Gyeonggang Line" to "京江線"),
        "서해선" to ("Seohae Line" to "西海線"),
        "우이신설선" to ("Ui LRT" to "牛耳新設線"),
        "신림선" to ("Sillim Line" to "新林線"),
        "김포골드라인" to ("Gimpo Goldline" to "金浦ゴールドライン"),
        "인천1호선" to ("Incheon Line 1" to "仁川1号線"),
        "인천2호선" to ("Incheon Line 2" to "仁川2号線"),
        "의정부경전철" to ("U Line" to "議政府軽電鉄"),
        "용인경전철" to ("EverLine" to "龍仁軽電鉄"),
        "GTX-A" to ("GTX-A" to "GTX-A"),
    )
}
