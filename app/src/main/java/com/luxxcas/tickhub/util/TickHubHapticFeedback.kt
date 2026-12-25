package com.luxxcas.tickhub.util

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/**
 * Routes every Compose-level haptic request (Miuix Checkbox/Switch toggles,
 * combinedClickable long-press, official NumberPicker drag, pull-to-refresh,
 * scroll end haptics, ...) to [Haptics.tick] — the single unified tick used by
 * every manual [Haptics.tick] call site too. The in-app switch mutes all of
 * them via [Haptics.enabled]. Miuix components stay untouched.
 */
class TickHubHapticFeedback : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Haptics.tick()
}
