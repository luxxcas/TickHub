package com.luxxcas.tickhub.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.defaultTextStyles
import top.yukonga.miuix.kmp.theme.lightColorScheme
import com.luxxcas.tickhub.util.TickHubHapticFeedback

/**
 * TickHub's palette expressed with Miuix colors. The app uses Miuix components
 * exclusively, so the theme is a Miuix Colors instance rather than Material3.
 */
private val LightColors = lightColorScheme(
    primary = androidx.compose.ui.graphics.Color(0xFF3B7CFF),
    onPrimary = androidx.compose.ui.graphics.Color.White,
    primaryVariant = androidx.compose.ui.graphics.Color(0xFF3B7CFF),
    secondary = androidx.compose.ui.graphics.Color(0xFF3B7CFF),
    onSecondary = androidx.compose.ui.graphics.Color.White,
    // Miuix's default secondaryVariant (0xFFF0F0F0) is nearly invisible on
    // TickHub's light background; use a clearly perceptible neutral gray.
    secondaryVariant = androidx.compose.ui.graphics.Color(0xFFE2E5EA),
    onSecondaryVariant = androidx.compose.ui.graphics.Color(0xFF22262C),
    background = androidx.compose.ui.graphics.Color(0xFFF2F3F5),
    onBackground = androidx.compose.ui.graphics.Color(0xFF1A1A1A),
    surface = androidx.compose.ui.graphics.Color(0xFFFFFFFF),
    onSurface = androidx.compose.ui.graphics.Color(0xFF1A1A1A),
    surfaceVariant = androidx.compose.ui.graphics.Color(0xFFEDEEF0),
    onSurfaceVariantSummary = androidx.compose.ui.graphics.Color(0xFF61666D),
    surfaceContainer = androidx.compose.ui.graphics.Color(0xFFFFFFFF),
    onSurfaceContainer = androidx.compose.ui.graphics.Color(0xFF1A1A1A),
    surfaceContainerHigh = androidx.compose.ui.graphics.Color(0xFFF2F3F5),
    surfaceContainerHighest = androidx.compose.ui.graphics.Color(0xFFEDEEF0),
    dividerLine = androidx.compose.ui.graphics.Color(0xFFE3E5E8),
    outline = androidx.compose.ui.graphics.Color(0xFFD9D9D9),
)

private val DarkColors = darkColorScheme(
    primary = androidx.compose.ui.graphics.Color(0xFF8AB4FF),
    onPrimary = androidx.compose.ui.graphics.Color(0xFF101418),
    primaryVariant = androidx.compose.ui.graphics.Color(0xFF8AB4FF),
    secondary = androidx.compose.ui.graphics.Color(0xFF8AB4FF),
    onSecondary = androidx.compose.ui.graphics.Color(0xFF101418),
    secondaryVariant = androidx.compose.ui.graphics.Color(0xFF3A3E45),
    onSecondaryVariant = androidx.compose.ui.graphics.Color(0xFFECEFF1),
    background = androidx.compose.ui.graphics.Color(0xFF17181A),
    onBackground = androidx.compose.ui.graphics.Color(0xFFECEFF1),
    surface = androidx.compose.ui.graphics.Color(0xFF232427),
    onSurface = androidx.compose.ui.graphics.Color(0xFFECEFF1),
    surfaceVariant = androidx.compose.ui.graphics.Color(0xFF2C2D30),
    onSurfaceVariantSummary = androidx.compose.ui.graphics.Color(0xFFAEB4BD),
    surfaceContainer = androidx.compose.ui.graphics.Color(0xFF232427),
    onSurfaceContainer = androidx.compose.ui.graphics.Color(0xFFECEFF1),
    surfaceContainerHigh = androidx.compose.ui.graphics.Color(0xFF2A2B2E),
    surfaceContainerHighest = androidx.compose.ui.graphics.Color(0xFF323337),
    dividerLine = androidx.compose.ui.graphics.Color(0xFF3B3D42),
    outline = androidx.compose.ui.graphics.Color(0xFF44464B),
)

/** tabular numbers keep times/counts aligned without forcing CJK into monospace. */
private fun TextStyle.withTabularNumbers(): TextStyle = copy(fontFeatureSettings = "tnum")

/**
 * Uniform scale for the whole app. Miuix's type hierarchy is defined by the
 * RATIOS between its roles (title2 > headline1 > body1 > body2 > footnote...);
 * shrinking the entire scale by one factor keeps those ratios and the visual
 * hierarchy intact. This is deliberately global — never resize a single role
 * ad hoc, which breaks the hierarchy and makes screens look inconsistent.
 */
private const val TYPE_SCALE = 0.92f

private fun TextStyle.tickHubStyle(): TextStyle = copy(
    fontSize = fontSize * TYPE_SCALE,
    lineHeight = if (lineHeight != androidx.compose.ui.unit.TextUnit.Unspecified) lineHeight * TYPE_SCALE else lineHeight,
    fontFeatureSettings = "tnum",
)

/**
 * Miuix's official roles, uniformly scaled. Screens must pick the semantic
 * role (headline1 for item titles, body2 for descriptions, subtitle for
 * section headers, footnote for metadata) — never pick a style by its size.
 */
private val AppTextStyles = defaultTextStyles().let { s ->
    s.copy(
        main = s.main.tickHubStyle(),
        paragraph = s.paragraph.tickHubStyle(),
        body1 = s.body1.tickHubStyle(),
        body2 = s.body2.tickHubStyle(),
        button = s.button.tickHubStyle(),
        footnote1 = s.footnote1.tickHubStyle(),
        footnote2 = s.footnote2.tickHubStyle(),
        headline1 = s.headline1.tickHubStyle(),
        headline2 = s.headline2.tickHubStyle(),
        subtitle = s.subtitle.tickHubStyle(),
        title1 = s.title1.tickHubStyle(),
        title2 = s.title2.tickHubStyle(),
        title3 = s.title3.tickHubStyle(),
        title4 = s.title4.tickHubStyle(),
    )
}

@Composable
fun TickHubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    MiuixTheme(
        colors = if (darkTheme) DarkColors else LightColors,
        textStyles = AppTextStyles,
    ) {
        // All component-level haptics (miuix Checkbox/Slider/PullToRefresh,
        // combinedClickable long-press, ...) go through our single tick so the
        // in-app haptics switch governs everything and feedback never doubles.
        CompositionLocalProvider(LocalHapticFeedback provides TickHubHapticFeedback(context)) {
            content()
        }
    }
}
