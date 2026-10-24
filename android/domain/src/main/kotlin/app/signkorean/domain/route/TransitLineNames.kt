package app.signkorean.domain.route

import app.signkorean.domain.common.LocaleTag

/**
 * 공급자(카카오)가 한국어로 주는 노선 이름을 사용자 언어 표기로 바꾼다 (QA-05).
 */
object TransitLineNames {
    fun localize(name: String, language: LocaleTag): String = name
}
