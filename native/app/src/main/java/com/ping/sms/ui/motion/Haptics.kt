// Ported from Taar (GPL-3.0) by Dhananjay Bhosale, https://github.com/DhananjayBhosale/taar (0.3.6, 6a4a9ec).
// Source: core/design/src/main/kotlin/com/dhananjaytech/messages/design/motion/AppHaptics.kt
package com.ping.sms.ui.motion

import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.staticCompositionLocalOf
import com.ping.sms.data.settings.HapticLevel

/** Touch feedback. The phone's own touch feedback setting always wins. */
class PingHaptics(private val view: View?, private val level: HapticLevel) {
    private var lastTick = 0L

    /** A finger crossed into a new slot or threshold. At most one each 60 ms. */
    fun tick() {
        val now = SystemClock.uptimeMillis()
        if (now - lastTick < 60) return
        lastTick = now
        val soft = if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else HapticFeedbackConstants.CLOCK_TICK
        play(soft, HapticFeedbackConstants.CLOCK_TICK, HapticFeedbackConstants.KEYBOARD_TAP)
    }

    /** Something worked: copied, archived, paid. */
    fun confirm() = play(HapticFeedbackConstants.CLOCK_TICK, HapticFeedbackConstants.CONFIRM, HapticFeedbackConstants.LONG_PRESS)

    private fun play(light: Int, normal: Int, strong: Int) {
        val constant = when (level) {
            HapticLevel.OFF -> return
            HapticLevel.LIGHT -> light
            HapticLevel.NORMAL -> normal
            HapticLevel.STRONG -> strong
        }
        view?.performHapticFeedback(constant)
    }
}

val LocalHaptics = staticCompositionLocalOf { PingHaptics(null, HapticLevel.OFF) }
