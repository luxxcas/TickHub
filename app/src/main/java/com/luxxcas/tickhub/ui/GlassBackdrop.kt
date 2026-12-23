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
import androidx.compose.ui.graphics.Brush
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
 * The recorded canvas behind every page. It is opaque and uses only Miuix
 * theme roles, with a restrained vertical tonal gradient from `surface` to
 * `surfaceContainer`. This is the same idea as the official demo's wallpaper:
 * glass chrome needs real tonal variation to refract, otherwise the top bar's
 * band and the bottom capsule are invisible against a flat surface. No custom
 * colours and no colour blobs — just the theme's own surface roles.
 */
@Composable
fun PageCanvas(
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxSize()
            .layerBackdrop(backdrop)
            .background(
                Brush.verticalGradient(
                    listOf(scheme.surface, scheme.surfaceContainer, scheme.surface),
                ),
            ),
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
