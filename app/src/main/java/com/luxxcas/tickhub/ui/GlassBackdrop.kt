package com.luxxcas.tickhub.ui
/**
 * Soft-glass visual engine: an ambient glow backdrop recorded into the layer
 * that every glass surface samples, plus the shared glass card surface.
 *
 * Authentic Miuix glass needs rich content behind it to refract. A flat canvas
 * gives the blur/shading passes nothing to work with, so the recorded layer
 * paints soft radial glows derived from the theme. Glass bars and cards live in
 * sibling layers and never sample themselves.
 */

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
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
 * Created once at the composition root; every screen records the same opaque
 * ambient layer into it through [AmbientGlassBackdrop].
 */
val LocalGlassBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

@Composable
fun rememberAppGlassBackdrop(): LayerBackdrop = rememberLayerBackdrop(
    backgroundColor = MiuixTheme.colorScheme.surface,
)

/** Glow intensity multipliers in one place so every page stays consistent. */
private object AmbientGlow {
    const val LIGHT_PRIMARY = 0.38f
    const val LIGHT_CONTAINER = 0.85f
    const val LIGHT_TERTIARY = 0.62f
    const val DARK_PRIMARY = 0.42f
    const val DARK_CONTAINER = 0.28f
    const val DARK_TERTIARY = 0.20f
}

/** One soft radial glow painted into the recorded opaque layer. */
private fun DrawScope.glow(center: Offset, radius: Float, color: Color) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color, color.copy(alpha = 0f)),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}

/**
 * The recorded backdrop layer: an opaque canvas with soft theme-derived glows.
 * Glass components sample this layer, so the glows bleed through the blur and
 * refraction — this is what reads as glass rather than a translucent solid.
 * Sibling to (never an ancestor of) any glass surface, avoiding self-sampling.
 */
@Composable
fun AmbientGlassBackdrop(
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val span = AmbientGlow
    Box(
        modifier = modifier
            .fillMaxSize()
            .layerBackdrop(backdrop)
            .background(scheme.background),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val long = maxOf(w, h)
            if (isDark) {
                glow(Offset(w * 0.02f, h * 0.04f), long * 0.72f, scheme.primary.copy(alpha = span.DARK_PRIMARY))
                glow(Offset(w * 0.98f, h * 0.30f), long * 0.60f, scheme.primaryContainer.copy(alpha = span.DARK_CONTAINER))
                glow(Offset(w * 0.18f, h * 0.98f), long * 0.66f, scheme.tertiaryContainer.copy(alpha = span.DARK_TERTIARY))
            } else {
                glow(Offset(w * 0.02f, h * 0.02f), long * 0.70f, scheme.primaryContainer.copy(alpha = span.LIGHT_CONTAINER))
                glow(Offset(w * 0.99f, h * 0.32f), long * 0.62f, scheme.primary.copy(alpha = span.LIGHT_PRIMARY))
                glow(Offset(w * 0.22f, h * 0.99f), long * 0.66f, scheme.tertiaryContainer.copy(alpha = span.LIGHT_TERTIARY))
            }
        }
    }
}

/**
 * Miuix glass surface for content cards. Thin glass with refraction shading so
 * the ambient glow behind the card is bent and lit along the edge. Falls back
 * to an opaque surface when glass is unavailable or no backdrop is present.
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
            style = GlassDefaults.style(isDark),
            // No colour-body layers: the blurred, refracted backdrop itself is
            // the surface, so the ambient glow stays visible through the card.
            material = null,
            stroke = GlassEdgeStrokes.forTheme(isDark),
            shadow = GlassShadows.Float,
            shading = true,
            fallback = Modifier
                .clip(shape)
                .background(MiuixTheme.colorScheme.surfaceContainer),
        ),
        content = content,
    )
}
