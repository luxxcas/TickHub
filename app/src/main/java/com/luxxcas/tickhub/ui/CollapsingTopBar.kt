package com.luxxcas.tickhub.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Miuix's official collapsing top bar: a large left-aligned title while the
 * content is at the top, which folds into a compact centered title on scroll —
 * the same behavior as HyperOS settings. Backed by [MiuixScrollBehavior] so the
 * title transition is driven by the nested scroll of the content list.
 */
@Composable
fun rememberCollapsingTopBar(): ScrollBehavior = top.yukonga.miuix.kmp.basic.MiuixScrollBehavior()

/**
 * Collapsing top bar with optional trailing actions. The bar background stays
 * the page background; the large title is left aligned and the compact title
 * is centered when collapsed.
 */
@Composable
fun CollapsingTopBar(
    title: String,
    scrollBehavior: ScrollBehavior,
    modifier: Modifier = Modifier,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = title,
        modifier = modifier,
        expandable = true,
        color = MiuixTheme.colorScheme.background,
        scrollBehavior = scrollBehavior,
        actions = actions,
    )
}
