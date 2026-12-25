package com.luxxcas.tickhub.ui
/**
 * Backdrop recording for Miuix glass chrome.
 *
 * Glass is a chrome material: it belongs on bars, dialogs, sheets, popups and
 * buttons. Content cards on a page use the ordinary Miuix `Card`. The backdrop
 * records the page's opaque `surface` (official Miuix role); glass chrome
 * samples it and never samples itself.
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

/** Official example setup: backdrop's base color follows `MiuixTheme.colorScheme.surface`. */
@Composable
fun rememberAppGlassBackdrop(): LayerBackdrop =
    rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)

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
            .background(MiuixTheme.colorScheme.surface),
    ) {
        content()
    }
}
