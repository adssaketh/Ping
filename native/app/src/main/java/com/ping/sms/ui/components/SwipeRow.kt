// Ported from Taar (GPL-3.0) by Dhananjay Bhosale, https://github.com/DhananjayBhosale/taar (0.3.6, 6a4a9ec).
// Source: core/design/src/main/kotlin/com/dhananjaytech/messages/design/component/SwipeRow.kt
package com.ping.sms.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.ping.sms.theme.PingMotion
import com.ping.sms.ui.icons.LucideIcon
import com.ping.sms.ui.icons.PingIcon
import com.ping.sms.ui.motion.LocalHaptics
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** What a swipe does. With [removes] the row slides away; otherwise it springs back. */
class SwipeAction(val label: String, val icon: LucideIcon, val color: Color, val removes: Boolean = false, val onTrigger: () -> Unit)

private const val TriggerShare = 0.3f

/** A row that follows the finger. The action runs when the finger lifts past 30 % of the width; a quick flick alone never triggers. */
@Composable
fun SwipeRow(right: SwipeAction, left: SwipeAction, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val offset = remember { mutableFloatStateOf(0f) }
    var armed by remember { mutableStateOf(false) }
    var removed by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf<Job?>(null) }
    val rightNow by rememberUpdatedState(right)
    val leftNow by rememberUpdatedState(left)
    val side by remember { derivedStateOf { if (offset.floatValue > 0.5f) 1 else if (offset.floatValue < -0.5f) -1 else 0 } }

    suspend fun home(velocity: Float) {
        val from = offset.floatValue
        animate(from, 0f, if (velocity * from < 0) velocity else 0f, PingMotion.returnHome()) { x, _ ->
            offset.floatValue = if (from > 0) x.coerceAtLeast(0f) else x.coerceAtMost(0f) // never bounces past home
        }
        removed = false
    }

    Box(
        modifier
            .fillMaxWidth()
            .semantics { customActions = listOf(right, left).map { a -> CustomAccessibilityAction(a.label) { a.onTrigger(); true } } }
            .pointerInput(haptics) {
                fun follow(delta: Float) {
                    offset.floatValue = (offset.floatValue + delta).coerceIn(-size.width.toFloat(), size.width.toFloat())
                    val now = abs(offset.floatValue) >= size.width * TriggerShare
                    if (now != armed) { armed = now; haptics.tick() }
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (removed) return@awaitEachGesture // its action has run already
                    val speed = VelocityTracker().apply { addPointerInputChange(down) }
                    var taken = offset.floatValue != 0f // a row on its way home is taken at once
                    if (taken) { moving?.cancel(); down.consume() }
                    var lifted = false
                    try {
                        val start = if (taken) down else awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                            change.consume()
                            speed.addPointerInputChange(change)
                            moving?.cancel()
                            taken = true
                            follow(over)
                        }
                        if (start != null) lifted = horizontalDrag(start.id) { change ->
                            speed.addPointerInputChange(change)
                            follow(change.positionChange().x)
                            change.consume()
                        }
                    } finally {
                        if (taken) {
                            val velocity = speed.calculateVelocity().x
                            val action = (if (offset.floatValue > 0) rightNow else leftNow).takeIf { lifted && armed }
                            armed = false
                            val width = size.width.toFloat()
                            moving = scope.launch {
                                if (action?.removes == true) {
                                    removed = true
                                    val end = if (offset.floatValue > 0) width else -width
                                    // the House curve starts 2.25 times as fast as its average: leave as fast as the finger
                                    val thrown = if (velocity * end > 0) (2250 * abs(end - offset.floatValue) / abs(velocity)).toInt() else PingMotion.LeaveMaxMs
                                    animate(offset.floatValue, end, animationSpec = tween(thrown.coerceIn(PingMotion.LeaveMinMs, PingMotion.LeaveMaxMs), easing = PingMotion.House)) { x, _ -> offset.floatValue = x }
                                    action.onTrigger()
                                    delay(PingMotion.LeaveWaitMs) // still here: the action failed, so come back
                                }
                                home(velocity)
                            }
                            if (action != null && !action.removes) action.onTrigger()
                        }
                    }
                }
            },
    ) {
        val action = if (side > 0) right else if (side < 0) left else null
        if (action != null) SwipeBackground(action, side, { offset.floatValue }, armed || removed, Modifier.matchParentSize())
        Box(Modifier.offset { IntOffset(offset.floatValue.roundToInt(), 0) }) { content() }
    }
}

@Composable
private fun SwipeBackground(action: SwipeAction, side: Int, offset: () -> Float, armed: Boolean, modifier: Modifier) {
    val grow = animateFloatAsState(if (armed) 1f else 0f, PingMotion.pop(), label = "armed")
    Row(
        modifier.drawBehind {
            val x = offset()
            if (x > 0) drawRect(action.color, Offset.Zero, Size(x, size.height))
            else drawRect(action.color, Offset(size.width + x, 0f), Size(-x, size.height))
        }.padding(horizontal = 22.dp),
        if (side > 0) Arrangement.Absolute.Left else Arrangement.Absolute.Right,
        Alignment.CenterVertically,
    ) {
        Row(
            Modifier.graphicsLayer {
                alpha = (abs(offset()) / 56.dp.toPx()).coerceIn(0f, 1f)
                scaleX = 0.88f + 0.24f * grow.value
                scaleY = scaleX
            },
            Arrangement.spacedBy(8.dp),
            Alignment.CenterVertically,
        ) {
            PingIcon(action.icon, Color.White, 22.dp)
            if (armed) PingText(action.label, 13f, Color.White, weight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}
