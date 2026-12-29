package dev.standplay

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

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

// 界面字体使用 Google Sans Flex 可变字库，表盘与相册仍沿用各自选择的样式字体。
private fun googleSansFlex(weight: FontWeight, wght: Int) = Font(
    R.font.google_sans_flex, weight, FontStyle.Normal,
    variationSettings = FontVariation.Settings(FontVariation.weight(wght)),
)

internal val AppFont: FontFamily = FontFamily(
    googleSansFlex(FontWeight.Normal, 400),
    googleSansFlex(FontWeight.Medium, 500),
    googleSansFlex(FontWeight(550), 550),
    googleSansFlex(FontWeight.SemiBold, 600),
    googleSansFlex(FontWeight.Bold, 700),
    googleSansFlex(FontWeight.Black, 900),
)

private val baseTypography = Typography()
internal val AppTypography = Typography(
    displayLarge = baseTypography.displayLarge.copy(fontFamily = AppFont),
    displayMedium = baseTypography.displayMedium.copy(fontFamily = AppFont),
    displaySmall = baseTypography.displaySmall.copy(fontFamily = AppFont),
    headlineLarge = baseTypography.headlineLarge.copy(fontFamily = AppFont),
    headlineMedium = baseTypography.headlineMedium.copy(fontFamily = AppFont),
    headlineSmall = baseTypography.headlineSmall.copy(fontFamily = AppFont),
    titleLarge = baseTypography.titleLarge.copy(fontFamily = AppFont),
    titleMedium = baseTypography.titleMedium.copy(fontFamily = AppFont),
    titleSmall = baseTypography.titleSmall.copy(fontFamily = AppFont),
    bodyLarge = baseTypography.bodyLarge.copy(fontFamily = AppFont),
    bodyMedium = baseTypography.bodyMedium.copy(fontFamily = AppFont),
    bodySmall = baseTypography.bodySmall.copy(fontFamily = AppFont),
    labelLarge = baseTypography.labelLarge.copy(fontFamily = AppFont),
    labelMedium = baseTypography.labelMedium.copy(fontFamily = AppFont),
    labelSmall = baseTypography.labelSmall.copy(fontFamily = AppFont),
)

@Composable
internal fun GlanceUi(mode: Appearance, content: @Composable () -> Unit) {
    val dark = mode == Appearance.Dark || mode == Appearance.System && isSystemInDarkTheme()
    val colors = if (dark) darkUi else lightUi
    val scheme = remember(colors) {
        if (dark) darkColorScheme(primary = colors.accent, background = colors.background, surface = colors.surface)
        else lightColorScheme(primary = colors.accent, background = colors.background, surface = colors.surface)
    }
    CompositionLocalProvider(LocalUi provides colors) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography) {
            SecondaryTheme(dark = dark, accent = colors.accent, content = content)
        }
    }
}
