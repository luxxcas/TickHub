package com.luxxcas.tickhub.util

import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.core.view.HapticFeedbackConstantsCompat

/**
 * Single shared haptic entry for the whole app.
 *
 * Uses [View.performHapticFeedback] instead of talking to [android.os.Vibrator]
 * directly. That matters: performHapticFeedback respects the user's system
 * haptics setting and the device's own tuned effect — this is the crisp "da"
 * (哒) feel HyperOS/miuix components produce. A raw Vibrator.vibrate(EFFECT_TICK)
 * bypasses those settings and feels different (usually duller / longer).
 *
 * [enabled] is the in-app switch; the system setting is honoured by the View.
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

    /**
     * Default UI click — the light, crisp tick miuix uses for buttons/rows.
     * The [context] parameter is kept for call-site compatibility; haptics go
     * through the installed decor View so they inherit system tuning.
     */
    fun tick(@Suppress("UNUSED_PARAMETER") context: Context) {
        perform(VIRTUAL_KEY)
    }

    /**
     * Component-level haptic forwarded from Compose's LocalHapticFeedback.
     * Keep the semantic constant so ToggleOn/Off, LongPress and SegmentTick
     * each produce their own system-tuned effect.
     */
    fun perform(type: Int) {
        if (!enabled) return
        val v = view ?: return
        runCatching { v.performHapticFeedback(type) }
    }

    // Semantic constants for TickHubHapticFeedback (miuix component feedback).
    val TOGGLE_ON: Int = HapticFeedbackConstantsCompat.TOGGLE_ON
    val TOGGLE_OFF: Int = HapticFeedbackConstantsCompat.TOGGLE_OFF
    val LONG_PRESS: Int = HapticFeedbackConstants.LONG_PRESS
    val SEGMENT_TICK: Int = HapticFeedbackConstantsCompat.SEGMENT_TICK
    val VIRTUAL_KEY: Int = HapticFeedbackConstantsCompat.VIRTUAL_KEY
}
