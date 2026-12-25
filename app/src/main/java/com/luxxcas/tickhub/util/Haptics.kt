package com.luxxcas.tickhub.util

import android.view.View
import androidx.core.view.HapticFeedbackConstantsCompat

/**
 * Single unified haptic entry for the whole app, using the platform default
 * [HapticFeedbackConstantsCompat.VIRTUAL_KEY] through [View.performHapticFeedback].
 *
 * Every interaction — taps, switches (on AND off), checkboxes, long presses,
 * wheel crossings, pull-to-refresh and scroll boundaries — calls [tick], so the
 * waveform is left 100% to the system / device vendor, exactly like Miuix's
 * official example. No private reflection, no waveform synthesis, no artificial
 * throttling, no per-component branches.
 *
 * [enabled] is the in-app switch; the system haptics setting is always honoured.
 */
object Haptics {
    @Volatile
    var enabled: Boolean = true

    // The Activity decor view is installed once at startup and reused by all ticks.
    @Volatile
    private var view: View? = null

    fun install(view: View) {
        this.view = view
    }

    /** The one and only haptic tick in TickHub. One request per interaction. */
    fun tick() {
        if (!enabled) return
        val v = view ?: return
        try {
            v.performHapticFeedback(HapticFeedbackConstantsCompat.VIRTUAL_KEY)
        } catch (_: Exception) { }
    }
}
