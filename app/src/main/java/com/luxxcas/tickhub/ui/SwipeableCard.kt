package com.luxxcas.tickhub.ui
/**
 * Glass card with Miuix-aligned interactions: left-swipe delete, top-bar-driven selection mode and explicit drag handle.
 */

import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.basic.Card
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import com.luxxcas.tickhub.util.t
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Card with Miuix-aligned interactions.
 *
 * - Selection mode is entered ONLY from the top bar's official MultiSelect icon.
 *   A card never slides right to select; in selection mode the card makes room
 *   for a Miuix checkbox and tapping it toggles the selection.
 * - Swiping left still reveals the delete action as a business shortcut.
 * - Reordering stays on the explicit drag handle supplied by the caller.
 */
@Composable
fun SwipeableCard(
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onSelect: ((Boolean) -> Unit)? = null,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    dragging: Boolean = false,
    dragHandle: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val deleteWidth = 76.dp
    val selectWidth = 56.dp
    val deleteWidthPx = with(LocalDensity.current) { deleteWidth.toPx() }
    val ctx = LocalContext.current
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var revealed by remember { mutableStateOf(false) }
    // Selection mode reserves checkbox space with padding, not a layout offset:
    // shifting the whole card would push its trailing actions off-screen.
    LaunchedEffect(selectionMode) {
        revealed = false
        offsetX.animateTo(
            targetValue = 0f,
            animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
        )
    }

    Box(modifier = modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        if (!dragging) {
            // In selection mode the checkbox takes the right edge; the card
            // keeps its size and is only shortened on the right (no scaling).
            if (selectionMode && onSelect != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(selectWidth),
                    contentAlignment = Alignment.Center,
                ) {
                    AppCheckbox(
                        checked = selected,
                        onCheckedChange = onSelect,
                    )
                }
            } else {
                Box(
                    modifier = Modifier.align(Alignment.CenterEnd).width(deleteWidth),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clickable {
                                com.luxxcas.tickhub.util.Haptics.tick(ctx)
                                onDelete()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Delete.toImageVector(SymbolWeights.Light),
                            contentDescription = t("删除"),
                            modifier = Modifier.size(28.dp),
                            tint = MiuixTheme.colorScheme.error,
                        )
                    }
                }
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = if (selectionMode && onSelect != null) selectWidth else 0.dp)
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .graphicsLayer { alpha = if (dragging) 0.97f else 1f }
                .pointerInput(selectionMode) {
                    if (selectionMode) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val target = if (offsetX.value < -deleteWidthPx * 0.4f) -deleteWidthPx else 0f
                            com.luxxcas.tickhub.util.Haptics.tick(ctx)
                            revealed = target < 0
                            scope.launch {
                                offsetX.animateTo(target, spring(dampingRatio = 0.78f, stiffness = 420f))
                            }
                        },
                    ) { change, dragAmount ->
                        val minX = if (revealed) 0f else -deleteWidthPx
                        val next = (offsetX.value + dragAmount).coerceIn(minX, 0f)
                        scope.launch { offsetX.snapTo(next) }
                        change.consume()
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            if (revealed) {
                                revealed = false
                                scope.launch {
                                    offsetX.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 420f))
                                }
                            } else {
                                onClick?.invoke()
                            }
                        },
                    )
                },
        ) {
            // Drag handle lives on an inner element so it doesn't fight the
            // card's horizontal swipe / tap pointer inputs.
            Box(modifier = Modifier.fillMaxWidth().then(dragHandle)) {
                content()
            }
        }
    }
}
