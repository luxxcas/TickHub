package com.luxxcas.tickhub.ui
/**
 * Shared Miuix backdrop and glass card surface. Backdrop records only opaque siblings so glass never samples itself.
 */

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassShadows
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

/**
 * Miuix glass surface for content cards. The backdrop must be recorded by a
 * sibling opaque layer — never by this card or its descendants.
 *
 * Uses the same puredThinGlass material and edge lighting as Miuix's own
 * floating navigation bar, with a neutral opaque fallback when glass is
 * unsupported or no backdrop is available.
 *
 * Content is a [ColumnScope], matching Miuix's official Card: a group of
 * preference rows stacks vertically. Using a Box here would overlap them.
 */
@Composable
fun GlassCardSurface(
    modifier: Modifier = Modifier,
    backdrop: LayerBackdrop? = LocalGlassBackdrop.current,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val shape = GlassShape(20.dp)
    Column(
        modifier = modifier.glassPanel(
            backdrop = backdrop,
            shape = shape,
            style = GlassDefaults.Style,
            material = GlassMaterials.puredThinGlass(isDark),
            stroke = GlassEdgeStrokes.forTheme(isDark),
            shadow = GlassShadows.Float,
            shading = false,
            fallback = Modifier
                .clip(shape)
                .background(MiuixTheme.colorScheme.surfaceContainer),
        ),
        content = content,
    )
}
