package com.luxxcas.tickhub.ui
/**
 * Miuix card with top-bar-driven selection mode. No swipe gestures: deletes
 * happen only through the action buttons in the glass top bar.
 */

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.luxxcas.tickhub.util.Haptics
import top.yukonga.miuix.kmp.basic.Card

/**
 * Card with a single interaction model:
 * - Tap to expand / toggle selection (supplied by the caller).
 * - In selection mode the card shortens from the right by [selectWidth] for a
 *   stock 26dp Miuix Checkbox; height and internal layout are never scaled.
 * - Reordering stays on the explicit drag handle supplied by the caller.
 */
@Composable
fun SelectableCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onSelect: ((Boolean) -> Unit)? = null,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    dragging: Boolean = false,
    dragHandle: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val selectWidth = 52.dp
    val ctx = LocalContext.current
    val showCheckbox = selectionMode && onSelect != null

    // Bottom-only 8.dp: keeps the gap from a SectionTitle (bottom 8.dp) to its
    // card at 8.dp and separates consecutive cards by 8.dp, matching NotiLab's
    // established Miuix group rhythm.
    Box(modifier = modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        if (showCheckbox) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(selectWidth),
                contentAlignment = Alignment.Center,
            ) {
                AppCheckbox(checked = selected, onCheckedChange = onSelect!!)
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = if (showCheckbox) selectWidth else 0.dp)
                .graphicsLayer { alpha = if (dragging) 0.97f else 1f }
                // Clip the press indication to the card's squircle corners.
                .then(
                    Modifier.clip(RoundedCornerShape(16.dp)),
                )
                .clickable(enabled = !dragging) {
                    Haptics.tick(ctx)
                    onClick?.invoke()
                },
        ) {
            Box(modifier = Modifier.fillMaxWidth().then(dragHandle)) {
                content()
            }
        }
    }
}
