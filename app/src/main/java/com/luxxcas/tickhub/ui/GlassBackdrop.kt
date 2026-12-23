package com.luxxcas.tickhub.ui
/**
 * Backdrop recording and the shared section card.
 *
 * Miuix glass is a chrome material: it belongs on bars, dialogs, sheets,
 * popups and buttons. Content cards on a page use the ordinary Miuix `Card`.
 * The backdrop records the page's opaque surface; glass chrome samples it and
 * never samples itself.
 */

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Shared backdrop for the shell's glass top bar and bottom bar. */
val LocalGlassBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

/**
 * Self-design page canvas calibrated from the original HyperOS settings
 * screenshot (sampled with a color picker): page background #F3F3F3,
 * card foreground #FFFFFF, section title #909CAC, blue #4980F7,
 * OFF switch track #E5E5E5. Only the page background is overridden —
 * Miuix's other roles stay within a few RGB units of the sampled values.
 * Dark theme keeps Miuix `surface` (#000000) against Card #242424.
 */
private val HyperOsLightPageSurface = Color(0xFFF3F3F3)

@Composable
fun pageSurface(): Color {
    val scheme = MiuixTheme.colorScheme
    return if (scheme.surface.luminance() < 0.5f) scheme.surface else HyperOsLightPageSurface
}

@Composable
fun rememberAppGlassBackdrop(): LayerBackdrop = rememberLayerBackdrop(
    backgroundColor = pageSurface(),
)

/**
 * The recorded canvas behind every page. Opaque and built only from Miuix
 * theme roles. Glass chrome samples this opaque layer; it never samples itself.
 */
@Composable
fun PageCanvas(
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .layerBackdrop(backdrop)
            .background(pageSurface()),
    ) {
        content()
    }
}

/** Plain opaque recording layer for screens without glass chrome (e.g. login). */
@Composable
fun PageBackdrop(
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .layerBackdrop(backdrop)
            .background(pageSurface()),
    )
}
