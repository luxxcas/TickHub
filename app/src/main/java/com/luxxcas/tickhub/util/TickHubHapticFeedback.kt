package com.luxxcas.tickhub.util

import android.content.Context
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/**
 * Routes every Compose-level haptic request (miuix Checkbox toggles,
 * combinedClickable long-press, pickers, pull-to-refresh, ...) through the
 * single shared [Haptics] tick.
 *
 * Without this, those components use the platform's own haptic performer and
 * our explicit Haptics.tick calls stack on top of them — producing a doubled,
 * "off" feeling (most noticeably on long-press delete). Routing everything
 * through one place also makes the in-app haptics switch apply to all feedback.
 */
class TickHubHapticFeedback(private val context: Context) : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        Haptics.tick(context)
    }
}
