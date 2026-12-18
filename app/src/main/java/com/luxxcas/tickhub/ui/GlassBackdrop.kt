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
import top.yukonga.miuix.kmp.basic.Card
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
 * Records the page's opaque surface into the shared backdrop. This is the
 * official sampling layer: plain and opaque, so glass chrome has a clean
 * source and never samples a glass surface of its own.
 */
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
