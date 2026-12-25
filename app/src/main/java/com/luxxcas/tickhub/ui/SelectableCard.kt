package com.luxxcas.tickhub.ui
/**
 * Miuix card with top-bar-driven selection mode. No swipe gestures: deletes
 * happen only through the action buttons in the glass top bar.
 */

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.luxxcas.tickhub.util.Haptics
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/**
 * Card with a single interaction model:
 * - Tap to expand / toggle selection (supplied by the caller). The official
 *   `Card(onClick, pressFeedbackType = Sink)` owns the press feedback and this
 *   composable owns the single tap haptic — callers must NOT tick again.
 * - In selection mode the card shortens from the right by [selectWidth] for a
 *   stock Miuix Checkbox (20.dp hollow circle per the approved visual exception);
 *   height and internal layout are never scaled.
 * - Reordering stays on the explicit drag handle supplied by the caller.
 * - Official page rhythm (SmallTitleDemo / CardSection / SettingsPage):
 *   12.dp horizontal inset, 12.dp bottom gap, 16.dp corner radius.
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
    cardHeight: androidx.compose.ui.unit.Dp? = null,
    content: @Composable () -> Unit,
) {
    val selectWidth = 52.dp
    val showCheckbox = selectionMode && onSelect != null

    Box(modifier = modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        if (showCheckbox) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(selectWidth),
                contentAlignment = Alignment.Center,
            ) {
                AppCheckbox(checked = selected, onCheckedChange = onSelect)
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = if (showCheckbox) selectWidth else 0.dp)
                .then(if (cardHeight != null) Modifier.height(cardHeight) else Modifier)
                .graphicsLayer { alpha = if (dragging) 0.97f else 1f },
            pressFeedbackType = PressFeedbackType.Sink,
            onClick = onClick?.let { callback ->
                {
                    Haptics.tick()
                    callback()
                }
            },
        ) {
            Box(modifier = Modifier.fillMaxWidth().then(dragHandle)) {
                content()
            }
        }
    }
}
