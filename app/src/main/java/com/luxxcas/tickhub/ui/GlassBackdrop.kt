package com.luxxcas.tickhub.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * A single backdrop shared by the app bar, navigation bar and glass surfaces.
 *
 * Miuix's glass components sample this captured layer; the layer must record
 * the OPAQUE page content and must not contain any glass surface itself (that
 * would self-sample). Created once at the composition root and handed to every
 * screen through [LocalGlassBackdrop].
 */
val LocalGlassBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

@Composable
fun rememberAppGlassBackdrop(): LayerBackdrop = rememberLayerBackdrop(
    backgroundColor = MiuixTheme.colorScheme.surface,
)
