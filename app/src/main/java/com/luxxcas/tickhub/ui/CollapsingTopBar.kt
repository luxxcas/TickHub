package com.luxxcas.tickhub.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.glass.GlassTopAppBar

/**
 * Miuix's official glass collapsing top bar: a large left-aligned title while
 * the content is at the top, folding into a compact centered title on scroll —
 * the HyperOS settings behaviour. Uses the shared app backdrop so the bar
 * samples the opaque page content; on API < 33 the glass degrades to opaque.
 */
@Composable
fun rememberCollapsingTopBar(): ScrollBehavior = top.yukonga.miuix.kmp.basic.MiuixScrollBehavior()

@Composable
fun CollapsingTopBar(
    title: String,
    scrollBehavior: ScrollBehavior,
    modifier: Modifier = Modifier,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    // The overload without isContentScrolled derives overlap from scrollBehavior,
    // which each page feeds via nestedScroll. progressiveBlur paints the band
    // that fades in over scrolling content — the HyperOS transparency effect.
    GlassTopAppBar(
        title = title,
        modifier = modifier,
        expandable = true,
        progressiveBlur = true,
        backdrop = LocalGlassBackdrop.current,
        scrollBehavior = scrollBehavior,
        actions = actions,
    )
}
