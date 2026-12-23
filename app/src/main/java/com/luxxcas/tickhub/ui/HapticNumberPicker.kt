// Copyright 2025, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

/**
 * 数字轮盘：自主设计（未直接采用 Miuix NumberPicker），基于其视觉与手势结构改写，
 * 按原始手势位移逐格触发短促振动，并把视觉偏移限制在合法范围内，避免快速滑动时出现空白或数字飞出。
 * 颜色与字号仍来自 Miuix NumberPickerDefaults / MiuixTheme，不引入自定义配色。
 */
package com.luxxcas.tickhub.ui


import android.view.HapticFeedbackConstants

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.flow.distinctUntilChanged
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs
import kotlin.math.sign

/**
 * A [NumberPicker] component with Miuix style.
 *
 * A vertical scroll picker that displays a range of numbers with the selected value centered.
 * Items fade out and scale down as they move away from the center.
 *
 * @param value The current selected value. If outside [range], it will be coerced into the range.
 * @param onValueChange The callback invoked when the selected value changes.
 * @param modifier The modifier to be applied to the [NumberPicker].
 * @param enabled Whether the [NumberPicker] is enabled for user interaction.
 * @param range The range of selectable values.
 * @param label A function that converts a value to its display string.
 * @param visibleItemCount The number of visible items. Must be odd and at least 3.
 * @param wrapAround Whether the picker wraps around from the last item to the first (infinite scrolling).
 * @param colors The [NumberPickerColors] for this [NumberPicker].
 * @param textStyle The [TextStyle] for the picker items.
 * @param itemHeight The height of each item in the picker.
 */
@Composable
fun HapticNumberPicker(
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    range: IntRange = 0..10,
    label: (Int) -> String = { it.toString() },
    visibleItemCount: Int = 5,
    wrapAround: Boolean = false,
    colors: NumberPickerColors = NumberPickerDefaults.colors(),
    textStyle: TextStyle = MiuixTheme.textStyles.title1,
    itemHeight: Dp = NumberPickerDefaults.ItemHeight,
) {
    require(visibleItemCount % 2 == 1 && visibleItemCount >= 3) {
        "visibleItemCount must be odd and at least 3, but was $visibleItemCount"
    }
    require(range.first <= range.last) {
        "range must not be empty"
    }

    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val itemCount = range.last - range.first + 1
    val coercedValue = value.coerceIn(range)
    val currentIndex = coercedValue - range.first
    val halfVisibleCount = visibleItemCount / 2
    val density = LocalDensity.current
    val initialItemHeightPx = with(density) { itemHeight.roundToPx() }

    // 拖动偏移：同步更新，不依赖协程
    var dragOffset by remember { mutableFloatStateOf(0f) }
    // 惯性/吸附动画偏移
    val flingAnimatable = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var isUserScrolling by remember { mutableStateOf(false) }
    var itemHeightPx by remember(itemHeight, density) { mutableIntStateOf(initialItemHeightPx) }
    // 总偏移 = 拖动偏移 + 动画偏移
    val totalOffset by remember {
        computedStateOf { dragOffset + flingAnimatable.value }
    }

    // 外部数值变化时同步偏移
    LaunchedEffect(coercedValue) {
        if (!isDragging && dragOffset == 0f) {
            flingAnimatable.snapTo(0f)
        }
    }

    // 振动直接从原始手势位移/惯性位移触发，不受边界 clamp 后的 effectiveIndex 影响。
    val hostView = LocalView.current
    var dragTickAccumulator by remember { mutableFloatStateOf(0f) }
    var lastFlingTick by remember { mutableIntStateOf(0) }

    fun fireTick(source: String) {
        if (!enabled) return
        hostView.performHapticFeedback(
            HapticFeedbackConstants.TEXT_HANDLE_MOVE,
            HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING,
        )
    }

    LaunchedEffect(Unit) {
        snapshotFlow { flingAnimatable.value.fastRoundToInt() }
            .distinctUntilChanged()
            .collect { step ->
                if (!isDragging && step != lastFlingTick) {
                    lastFlingTick = step
                    fireTick("fling")
                }
            }
    }

    val totalHeight = itemHeight * visibleItemCount

    val draggableState = rememberDraggableState { delta ->
        if (itemHeightPx > 0) {
            val before = dragOffset
            val newOffset = before - delta / itemHeightPx
            dragOffset = if (wrapAround) {
                newOffset
            } else {
                newOffset.coerceIn(
                    -(currentIndex.toFloat()),
                    (itemCount - 1 - currentIndex).toFloat(),
                )
            }
            // 即使已到边界，物理滑动仍按每格距离触发一次短促反馈。
            dragTickAccumulator += dragOffset - before
            while (abs(dragTickAccumulator) >= 1f) {
                fireTick("drag")
                dragTickAccumulator -= sign(dragTickAccumulator)
            }
        }
    }

    val displayValue = label(coercedValue)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(totalHeight)
            .clipToBounds()
            .semantics {
                contentDescription = "$displayValue, ${range.first} - ${range.last}"
            }
            .onSizeChanged { size ->
                val measured = size.height / visibleItemCount
                if (measured != itemHeightPx) {
                    itemHeightPx = measured
                }
            }
            .then(
                if (enabled) {
                    Modifier.draggable(
                        orientation = Orientation.Vertical,
                        state = draggableState,
                        onDragStarted = {
                            dragTickAccumulator = 0f
                            // 停止正在进行的惯性动画
                            flingAnimatable.stop()
                            // 把惯性剩余位移并入拖动偏移
                            dragOffset += flingAnimatable.value
                            flingAnimatable.snapTo(0f)
                            isDragging = true
                            isUserScrolling = true
                        },
                        onDragStopped = { velocity ->
                            isDragging = false
                            if (itemHeightPx > 0) {
                                // 松手时把拖动偏移转交惯性动画
                                val currentDragOffset = dragOffset
                                dragOffset = 0f
                                flingAnimatable.snapTo(currentDragOffset)

                                val velocityInItems = -velocity / itemHeightPx
                                val decay = exponentialDecay<Float>(frictionMultiplier = 2f)
                                // 渲染偏移在 fling 阶段也保持合法，避免数字滑飞；边界处的连续反馈由原始拖动位移负责。
                                if (!wrapAround) {
                                    val min = -(currentIndex.toFloat())
                                    val max = (itemCount - 1 - currentIndex).toFloat()
                                    flingAnimatable.updateBounds(min, max)
                                }
                                // 用真实衰减曲线产生自然惯性
                                flingAnimatable.animateDecay(velocityInItems, decay)
                                // 重置动画边界
                                flingAnimatable.updateBounds(Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY)
                                // 吸附到最近一格
                                val snappedTarget = flingAnimatable.value.fastRoundToInt().toFloat()
                                flingAnimatable.animateTo(
                                    targetValue = snappedTarget,
                                    animationSpec = spring(dampingRatio = 1f, stiffness = 400f),
                                )
                                val offsetInt = flingAnimatable.value.fastRoundToInt()
                                val newIndex = if (wrapAround) {
                                    ((currentIndex + offsetInt) % itemCount + itemCount) % itemCount
                                } else {
                                    (currentIndex + offsetInt).coerceIn(0, itemCount - 1)
                                }
                                val newValue = range.first + newIndex
                                // 先把偏移归零再提交新值，避免边界处用旧偏移渲染产生残影数字。
                                flingAnimatable.snapTo(0f)
                                lastFlingTick = 0
                                if (newValue != coercedValue) {
                                    currentOnValueChange(newValue)
                                }
                                isUserScrolling = false
                            }
                        },
                    )
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (itemHeightPx > 0) {
            val roundedOffsetState = remember {
                computedStateOf { totalOffset.fastRoundToInt() }
            }
            val roundedOffset by roundedOffsetState
            val selectedColor = colors.selectedTextColor(enabled)
            val unselectedColor = colors.unselectedTextColor(enabled)
            val resolvedTextStyle = remember(textStyle) {
                if (textStyle.fontWeight == null) textStyle.copy(fontWeight = FontWeight.SemiBold) else textStyle
            }
            val halfSpan = halfVisibleCount + 0.5f

            for (i in -halfVisibleCount - 1..halfVisibleCount + 1) {
                key(i) {
                    val rawItemIndex = currentIndex + i + roundedOffset
                    val itemIndex = if (wrapAround) {
                        ((rawItemIndex % itemCount) + itemCount) % itemCount
                    } else {
                        rawItemIndex
                    }
                    if (wrapAround || itemIndex in 0..<itemCount) {
                        val textColor = remember(i, halfSpan, selectedColor, unselectedColor) {
                            ColorProducer {
                                val distanceFromCenter = i.toFloat() - (totalOffset - roundedOffsetState.value)
                                val normalizedDistance = (abs(distanceFromCenter) / halfSpan).coerceIn(0f, 1f)
                                Color(
                                    red = lerp(selectedColor.red, unselectedColor.red, normalizedDistance),
                                    green = lerp(selectedColor.green, unselectedColor.green, normalizedDistance),
                                    blue = lerp(selectedColor.blue, unselectedColor.blue, normalizedDistance),
                                    alpha = lerp(selectedColor.alpha, unselectedColor.alpha, normalizedDistance),
                                )
                            }
                        }

                        val itemGraphicsModifier = remember(i, halfSpan) {
                            Modifier.graphicsLayer {
                                val distanceFromCenter = i.toFloat() - (totalOffset - roundedOffsetState.value)
                                val normalizedDistance = (abs(distanceFromCenter) / halfSpan).coerceIn(0f, 1f)
                                this.alpha = (1f - normalizedDistance) * (1f - normalizedDistance * 0.5f)
                                val scale = 1f - 0.2f * normalizedDistance
                                scaleX = scale
                                scaleY = scale
                                translationY = distanceFromCenter * itemHeightPx
                            }
                        }

                        Text(
                            text = label(range.first + itemIndex),
                            color = textColor,
                            modifier = itemGraphicsModifier,
                            style = resolvedTextStyle,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Contains default values used by [NumberPicker].
 */
object NumberPickerDefaults {

    val ItemHeight = 45.dp

    /**
     * Creates the default [NumberPickerColors] for a [NumberPicker].
     *
     * @param selectedTextColor The color for the selected (center) item text.
     * @param unselectedTextColor The color for unselected item text.
     * @param disabledSelectedTextColor The color for the selected item text when disabled.
     * @param disabledUnselectedTextColor The color for unselected item text when disabled.
     */
    @Composable
    fun colors(
        selectedTextColor: Color = MiuixTheme.colorScheme.onSurface,
        unselectedTextColor: Color = MiuixTheme.colorScheme.onSurfaceSecondary,
        disabledSelectedTextColor: Color = MiuixTheme.colorScheme.disabledOnSecondary,
        disabledUnselectedTextColor: Color = MiuixTheme.colorScheme.disabledOnSecondary,
    ): NumberPickerColors = remember(
        selectedTextColor,
        unselectedTextColor,
        disabledSelectedTextColor,
        disabledUnselectedTextColor,
    ) {
        NumberPickerColors(
            selectedTextColor = selectedTextColor,
            unselectedTextColor = unselectedTextColor,
            disabledSelectedTextColor = disabledSelectedTextColor,
            disabledUnselectedTextColor = disabledUnselectedTextColor,
        )
    }
}

/**
 * The colors for a [NumberPicker].
 *
 * @see NumberPickerDefaults.colors
 */
@Immutable
data class NumberPickerColors(
    private val selectedTextColor: Color,
    private val unselectedTextColor: Color,
    private val disabledSelectedTextColor: Color,
    private val disabledUnselectedTextColor: Color,
) {

    @Stable
    internal fun selectedTextColor(enabled: Boolean): Color = if (enabled) selectedTextColor else disabledSelectedTextColor

    @Stable
    internal fun unselectedTextColor(enabled: Boolean): Color = if (enabled) unselectedTextColor else disabledUnselectedTextColor
}
