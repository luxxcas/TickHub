package com.luxxcas.tickhub.util

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/**
 * Routes every Compose-level haptic request (miuix Checkbox/Switch toggles,
 * combinedClickable long-press, pickers, pull-to-refresh, ...) to the system's
 * own [android.view.View.performHapticFeedback] with the matching semantic
 * constant. That preserves miuix's native crisp "da" feel (device-tuned,
 * respects the system haptics setting) while the in-app switch can still mute
 * everything via [Haptics.enabled].
 */
class TickHubHapticFeedback : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        Haptics.perform(
            when (hapticFeedbackType) {
                HapticFeedbackType.ToggleOn -> Haptics.TOGGLE_ON
                HapticFeedbackType.ToggleOff -> Haptics.TOGGLE_OFF
                HapticFeedbackType.LongPress -> Haptics.LONG_PRESS
                HapticFeedbackType.SegmentTick,
                HapticFeedbackType.SegmentFrequentTick -> Haptics.SEGMENT_TICK
                else -> Haptics.VIRTUAL_KEY
            }
        )
    }
}
