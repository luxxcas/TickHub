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
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Shared backdrop for the shell's glass top bar and bottom bar. */
val LocalGlassBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

@Composable
fun rememberAppGlassBackdrop(): LayerBackdrop = rememberLayerBackdrop(
    backgroundColor = MiuixTheme.colorScheme.surface,
)

/**
 * The recorded canvas behind every page.
 *
 * Uses Miuix `surface` (light #F7F7F7) so the default `Card` fill
 * (`surfaceContainer`, white) has a clear foreground/background contrast.
 * A gradient through `surfaceContainer` made cards disappear into the page.
 * Glass chrome samples this opaque layer; it never samples itself.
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
            .background(MiuixTheme.colorScheme.surface),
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
            .background(MiuixTheme.colorScheme.surface),
    )
}
