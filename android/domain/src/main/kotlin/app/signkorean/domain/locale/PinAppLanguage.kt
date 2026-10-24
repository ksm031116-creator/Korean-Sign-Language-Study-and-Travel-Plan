package app.signkorean.domain.locale

import app.signkorean.domain.common.LocaleTag

/**
 * 기기 언어가 지원 언어가 아닐 때(예: 한국어 기기) 정한 언어를 앱 언어로 저장한다 (QA-03).
 * 저장하지 않으면 앱 문구는 기준 언어(en)로 나오지만, 시스템 부품(날짜·시간 선택기, 하단 시트 읽기 문구)은
 * 기기 언어를 따라 한 화면에 두 언어가 섞인다. 사용자가 이미 고른 언어는 건드리지 않는다.
 * 돌려주는 값은 새로 저장한 언어(저장하지 않았으면 null).
 */
class PinAppLanguage(private val currentLocale: CurrentLocale) {

    operator fun invoke(supported: List<LocaleTag>): LocaleTag? {
        if (currentLocale.selected() != null || supported.isEmpty()) return null
        val device = currentLocale.deviceTags().firstOrNull()?.let(LanguagePolicy::normalize)
        val resolved = ResolveAppLanguage(currentLocale)(supported)
        if (device == resolved) return null
        currentLocale.select(resolved)
        return resolved
    }
}
