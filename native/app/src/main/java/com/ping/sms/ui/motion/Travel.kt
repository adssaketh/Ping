// Ported from Taar (GPL-3.0) by Dhananjay Bhosale, https://github.com/DhananjayBhosale/taar (0.3.6, 6a4a9ec).
// Source: core/design/src/main/kotlin/com/dhananjaytech/messages/design/motion/Travel.kt (switchTravel)
package com.ping.sms.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.ping.sms.theme.PingMotion

/** A small change inside a page (a filter): 1/24 of the width plus a fade, from the side of the new choice [position]. */
@Composable
fun Modifier.switchNudge(position: Int): Modifier {
    val last = remember { intArrayOf(position) }
    val side = remember { intArrayOf(1) }
    val p = remember { Animatable(1f) }
    LaunchedEffect(position) {
        if (position == last[0]) return@LaunchedEffect
        side[0] = if (position > last[0]) 1 else -1
        last[0] = position
        p.snapTo(0f)
        p.animateTo(1f, tween(PingMotion.SwitchMs, easing = PingMotion.House))
    }
    return graphicsLayer {
        alpha = p.value
        translationX = side[0] * size.width * PingMotion.SwitchShift * (1f - p.value)
    }
}
