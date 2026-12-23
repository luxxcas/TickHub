package com.luxxcas.tickhub.ui.theme
/**
 * Miuix theme and haptic routing. Uses official color/text roles; no app-local palette or font scaling.
 */

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalHapticFeedback
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.defaultTextStyles
import top.yukonga.miuix.kmp.theme.lightColorScheme
import com.luxxcas.tickhub.util.TickHubHapticFeedback

/**
 * TickHub's palette expressed with Miuix colors. The app uses Miuix components
 * exclusively, so the theme is a Miuix Colors instance rather than Material3.
 */
/**
 * Miuix owns the palette: no app-local overrides. The only app concern here
 * is routing component haptics through TickHub's single haptics preference.
 */
@Composable
fun TickHubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MiuixTheme(
        // Self-design (sampled from original HyperOS settings screenshot):
            // align Miuix's surface role with the page canvas #F3F3F3 so the
            // glass progressive band, scrim and backdrop share one continuous
            // tone. Card foreground stays surfaceContainer (#FFFFFF).
            colors = if (darkTheme) {
                darkColorScheme()
            } else {
                lightColorScheme(surface = com.luxxcas.tickhub.ui.HyperOsLightPageSurface)
            },
        textStyles = defaultTextStyles(),
    ) {
        // All component-level haptics (miuix Checkbox/Slider/PullToRefresh,
        // combinedClickable long-press, ...) go through our single tick so the
        // in-app haptics switch governs everything and feedback never doubles.
        CompositionLocalProvider(LocalHapticFeedback provides TickHubHapticFeedback()) {
            content()
        }
    }
}
