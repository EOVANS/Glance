package dev.standplay

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

internal enum class Appearance {
    System, Light, Dark;
    val title: String get() = when (this) {
        System -> tr("跟随系统", "System", "自動")
        Light -> tr("白天", "Light", "ライト")
        Dark -> tr("黑暗", "Dark", "ダーク")
    }
}

@Immutable
internal data class UiColors(
    val dark: Boolean, val background: Color, val surface: Color, val selected: Color,
    val ink: Color, val note: Color, val accent: Color
)

private val darkUi = UiColors(true, Color(0xFF101112), Color(0xFF1E2022), Color(0xFF233D35),
    Color(0xFFF5F6F7), Color(0xFFAEAFB5), Color(0xFF86E4BD))
private val lightUi = UiColors(false, Color(0xFFF3F4F6), Color.White, Color(0xFFD9F4E9),
    Color(0xFF191B1F), Color(0xFF62666D), Color(0xFF007851))
private val LocalUi = staticCompositionLocalOf { darkUi }
internal val ui: UiColors @Composable get() = LocalUi.current

internal fun Color.contrastingInk() = if (luminance() > .179f) Color.Black else Color.White
internal val UiColors.error get() = if (dark) Color(0xFFFF8989) else Color(0xFFB4232F)

private fun googleSansFlex(weight: FontWeight, wght: Int) = Font(
    R.font.google_sans_flex, weight, FontStyle.Normal,
    variationSettings = FontVariation.Settings(FontVariation.weight(wght)),
)

internal val LatinUiFont: FontFamily = FontFamily(
    googleSansFlex(FontWeight.Normal, 400),
    googleSansFlex(FontWeight.Medium, 500),
    googleSansFlex(FontWeight(550), 550),
    googleSansFlex(FontWeight.SemiBold, 600),
    googleSansFlex(FontWeight.Bold, 700),
    googleSansFlex(FontWeight.Black, 900),
)

// Only opt Latin runs into the bundled font. In particular, CJK glyphs and punctuation
// use Android's default typeface even in a mixed string or an English locale.
private val latinRun = Regex("""[\u0009-\u000d\u0020-\u007e\u00a0-\u024f\u1e00-\u1eff]+""")
private val latinStyle = SpanStyle(fontFamily = LatinUiFont)

internal fun interfaceText(value: String) = buildAnnotatedString {
    append(value)
    for (run in latinRun.findAll(value)) addStyle(latinStyle, run.range.first, run.range.last + 1)
}

// Native controls that only accept a single typeface must also handle pasted CJK text.
internal fun inputFont(value: String) =
    if (latinRun.matches(value)) LatinUiFont else FontFamily.Default

@Composable
internal fun UiText(
    text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified, fontWeight: FontWeight? = null,
    lineHeight: TextUnit = TextUnit.Unspecified, textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE, overflow: TextOverflow = TextOverflow.Clip,
) {
    Text(remember(text) { interfaceText(text) }, modifier, color = color, fontFamily = FontFamily.Default,
        fontSize = fontSize, fontWeight = fontWeight, lineHeight = lineHeight, textAlign = textAlign,
        maxLines = maxLines, overflow = overflow)
}

@Composable
internal fun GlentenUi(mode: Appearance, content: @Composable () -> Unit) {
    val dark = mode == Appearance.Dark || mode == Appearance.System && isSystemInDarkTheme()
    // Transient system bars add their own scrim during the back gesture. Use the
    // transparent navigation bar in secondary UI, returning to immersive standby on exit.
    val window = LocalActivity.current?.window
    val view = LocalView.current
    if (window != null) {
        val bars = remember(window, view) { WindowCompat.getInsetsController(window, view) }
        DisposableEffect(bars) {
            val previous = bars.isAppearanceLightNavigationBars
            bars.show(WindowInsetsCompat.Type.navigationBars())
            onDispose {
                bars.hide(WindowInsetsCompat.Type.navigationBars())
                bars.isAppearanceLightNavigationBars = previous
            }
        }
        SideEffect { bars.isAppearanceLightNavigationBars = !dark }
    }
    val colors = if (dark) darkUi else lightUi
    val scheme = remember(colors) {
        if (dark) darkColorScheme(primary = colors.accent, onPrimary = colors.accent.contrastingInk(),
            onSurface = colors.ink, background = colors.background, surface = colors.surface)
        else lightColorScheme(primary = colors.accent, onPrimary = colors.accent.contrastingInk(),
            onSurface = colors.ink, background = colors.background, surface = colors.surface)
    }
    CompositionLocalProvider(LocalUi provides colors) {
        MaterialTheme(colorScheme = scheme) {
            SecondaryTheme(dark = dark, accent = colors.accent, content = content)
        }
    }
}
