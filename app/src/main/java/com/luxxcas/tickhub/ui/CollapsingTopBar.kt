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
    isContentScrolled: Boolean,
    modifier: Modifier = Modifier,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    // Official explicit-overlap overload: listState.canScrollBackward drives the
    // floating button material and the progressive band, together with
    // scrollBehavior's title collapse from nestedScroll.
    GlassTopAppBar(
        title = title,
        isContentScrolled = isContentScrolled,
        modifier = modifier,
        expandable = true,
        // HyperOS-classic progressive transparency: the surface band's alpha
        // ramps 0→1 with collapsedFraction (same as NotiLab). `progressiveBlur=true`
        // selects Miuix's newer progressive texture-blur branch, which reads as
        // a Gaussian blur instead of the transparency fade users expect.
        progressiveBlur = false,
        backdrop = LocalGlassBackdrop.current,
        scrollBehavior = scrollBehavior,
        actions = actions,
    )
}

/** Glass bar for secondary pages: large title at rest, folds to the top on scroll. */
@Composable
fun SubPageTopBar(
    title: String,
    scrollBehavior: ScrollBehavior,
    isContentScrolled: Boolean,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    GlassTopAppBar(
        title = title,
        isContentScrolled = isContentScrolled,
        expandable = true,
        // HyperOS-classic progressive transparency: the surface band's alpha
        // ramps 0→1 with collapsedFraction (same as NotiLab). `progressiveBlur=true`
        // selects Miuix's newer progressive texture-blur branch, which reads as
        // a Gaussian blur instead of the transparency fade users expect.
        progressiveBlur = false,
        backdrop = LocalGlassBackdrop.current,
        scrollBehavior = scrollBehavior,
        navigationIcon = navigationIcon,
        actions = actions,
    )
}
