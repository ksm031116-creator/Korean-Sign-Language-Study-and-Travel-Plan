package app.signkorean.ui.plan

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.signkorean.R
import java.util.Locale

/**
 * 샘플 여행 이름은 만든 때의 언어 문구로 저장된다. 사용자가 이름을 바꾸지 않았으면(저장된 이름이 어느 언어의 샘플
 * 이름과 같으면) 지금 언어의 샘플 이름으로 보인다 (QA-22). 사용자가 지은 이름은 건드리지 않는다.
 */
object SampleTripTitle {
    fun display(stored: String, knownSampleTitles: Set<String>, current: String): String =
        if (stored in knownSampleTitles) current else stored
}

/** 화면에 보일 여행 이름. */
@Composable
fun tripTitle(stored: String): String {
    val current = stringResource(R.string.plan_sample_title)
    val context = LocalContext.current
    // 언어 목록을 코드에 두지 않는다(L10N-08). 리소스가 가진 언어마다 샘플 이름을 읽는다 — 문구가 없는 언어는
    // 기본(en)으로 떨어져 같은 값이 되므로 결과는 실제 번역 수만큼이다. 한 번만 계산한다.
    val known = remember(context) {
        context.assets.locales.mapTo(mutableSetOf()) { tag ->
            val config = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
            context.createConfigurationContext(config).getString(R.string.plan_sample_title)
        }
    }
    return SampleTripTitle.display(stored, known, current)
}
