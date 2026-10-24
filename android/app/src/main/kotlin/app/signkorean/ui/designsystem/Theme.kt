package app.signkorean.ui.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min

/**
 * 디자인 시스템 "Sign Korean" 토큰 (설계서 §5.4). 이름은 디자인 시스템과 같다.
 * primary 는 판정에 쓰지 않는다. 알아요는 know(초록 채움), 몰라요는 accent(연한 주황 바탕 + 진한 주황).
 */
@Immutable
data class SignKoreanTokens(
    val paper: Color,
    val surface: Color,
    val line: Color,
    /** 누르는 부품의 테두리. 바탕과 3:1 이상이어야 한다(WCAG 1.4.11). line 은 장식용 구분선. */
    val outlineStrong: Color,
    val ink: Color,
    val muted: Color,
    val primary: Color,
    val primaryDark: Color,
    val primarySoft: Color,
    val know: Color,
    val knowSoft: Color,
    val knowInk: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentInk: Color,
    val danger: Color,
    val dangerSoft: Color,
) {
    companion object {
        val Light = SignKoreanTokens(
            paper = Color(0xFFF6F7F9),
            surface = Color(0xFFFFFFFF),
            line = Color(0xFFE3E6EA),
            outlineStrong = Color(0xFF7D8793),
            ink = Color(0xFF1F2933),
            muted = Color(0xFF5B6672),
            primary = Color(0xFF2B4C7E),
            primaryDark = Color(0xFF1D3A63),
            primarySoft = Color(0xFFE8EEF6),
            know = Color(0xFF1E7A4F),
            knowSoft = Color(0xFFE2F3E9),
            knowInk = Color(0xFF17613E),
            accent = Color(0xFFC4661F),
            accentSoft = Color(0xFFFDEEE4),
            accentInk = Color(0xFFA8460F),
            danger = Color(0xFFB42318),
            dangerSoft = Color(0xFFFDECEA),
        )
    }
}

/** WCAG 2 대비 비율. */
object Contrast {
    fun ratio(a: Color, b: Color): Double {
        val la = a.luminance().toDouble() + 0.05
        val lb = b.luminance().toDouble() + 0.05
        return max(la, lb) / min(la, lb)
    }
}

val LocalSignKoreanTokens = staticCompositionLocalOf { SignKoreanTokens.Light }

/**
 * 제목 줄바꿈. 일본어는 글자 단위로 끊겨 "歩こ/う。"처럼 한두 글자가 다음 줄에 남았다 (QA-19). 문절 단위로 끊는다
 * (Android 13+ 에서 동작, 그 아래는 무시된다). 라틴 문자는 원래대로 단어 단위다.
 */
private val HeadingLineBreak = LineBreak.Heading.copy(wordBreak = LineBreak.WordBreak.Phrase)

/** 본문·라벨도 문절 단위로 끊는다. 「まず目に / する看板です」처럼 낱말 가운데서 끊기지 않게 (QA-19 후속). */
private val BodyLineBreak = LineBreak.Paragraph.copy(wordBreak = LineBreak.WordBreak.Phrase)

private val MaterialDefaults = Typography()

/** 본문 16sp, 제목 20~24sp (PRD UX06). */
private val SignKoreanTypography = Typography(
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, lineBreak = HeadingLineBreak),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, lineBreak = HeadingLineBreak),
    titleMedium = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, lineBreak = HeadingLineBreak),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, lineBreak = BodyLineBreak),
    bodyMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, lineBreak = BodyLineBreak),
    labelLarge = TextStyle(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, lineBreak = BodyLineBreak),
    labelMedium = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, lineBreak = BodyLineBreak),
    // 크기는 Material 기본값 그대로, 줄바꿈만 맞춘다.
    titleSmall = MaterialDefaults.titleSmall.copy(lineBreak = HeadingLineBreak),
    bodySmall = MaterialDefaults.bodySmall.copy(lineBreak = BodyLineBreak),
    labelSmall = MaterialDefaults.labelSmall.copy(lineBreak = BodyLineBreak),
)

@Composable
fun SignKoreanTheme(content: @Composable () -> Unit) {
    val t = SignKoreanTokens.Light
    val scheme = lightColorScheme(
        primary = t.primary,
        onPrimary = Color.White,
        primaryContainer = t.primarySoft,
        onPrimaryContainer = t.primaryDark,
        // 흰 글자를 올릴 수 있도록 진한 주황(accentInk)을 secondary 로 쓴다. accent 위 흰 글자는 4:1 이 안 된다.
        secondary = t.accentInk,
        onSecondary = Color.White,
        background = t.paper,
        onBackground = t.ink,
        surface = t.surface,
        onSurface = t.ink,
        surfaceVariant = t.paper,
        onSurfaceVariant = t.muted,
        outline = t.outlineStrong,
        outlineVariant = t.line,
        error = t.danger,
        onError = Color.White,
        errorContainer = t.dangerSoft,
        // 지정하지 않으면 Material 기본 보라빛이 하단 탭·선택 표시·대화상자·날짜/시간 선택기에 나온다 (QA-32).
        // 디자인 시스템은 무채색 바탕 + 남색 primary 다.
        secondaryContainer = t.primarySoft,
        onSecondaryContainer = t.primaryDark,
        tertiaryContainer = t.primarySoft,
        onTertiaryContainer = t.primaryDark,
        surfaceContainerLowest = t.surface,
        surfaceContainerLow = t.paper,
        surfaceContainer = t.surface,
        surfaceContainerHigh = t.surface,
        surfaceContainerHighest = t.paper,
    )
    CompositionLocalProvider(LocalSignKoreanTokens provides t) {
        MaterialTheme(colorScheme = scheme, typography = SignKoreanTypography, content = content)
    }
}

object SignKoreanTheme {
    val tokens: SignKoreanTokens
        @Composable get() = LocalSignKoreanTokens.current
}
