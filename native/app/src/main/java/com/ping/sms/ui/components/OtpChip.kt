// Ported from Taar (GPL-3.0) by Dhananjay Bhosale, https://github.com/DhananjayBhosale/taar (0.3.6, 6a4a9ec).
// Source: core/design/src/main/kotlin/com/dhananjaytech/messages/design/component/Ticket.kt (code chip and brackets)
package com.ping.sms.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ping.sms.theme.PingMotion
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.PingIcon

/** shortcut: a code counts as expired this long after it arrived; read the validity from the message if senders need more. */
const val OtpLifeMs = 10 * 60_000L

/** The dashed code chip of a row. [copied] closes the dashes; [expired] strikes the digits. */
@Composable
fun OtpChip(code: String, copied: Boolean, expired: Boolean, onCopy: () -> Unit, modifier: Modifier = Modifier) {
    val c = PingTheme.colors
    val ink = if (expired) c.outline else c.accent
    val closed = animateFloatAsState(if (copied) 1f else 0f, tween(PingMotion.DashMs, easing = PingMotion.House), label = "edge")
    val struck = animateFloatAsState(if (expired || copied) 1f else 0f, tween(if (expired || copied) PingMotion.StrikeMs else PingMotion.UnstrikeMs, easing = PingMotion.House), label = "strike")
    // two brackets close around a code that replaces another one in this row
    val last = remember { arrayOf(code) }
    val fresh = remember { Animatable(1f) }
    LaunchedEffect(code) {
        if (last[0] != code) { last[0] = code; fresh.snapTo(0f); fresh.animateTo(1f, tween(PingMotion.BracketMs, easing = LinearEasing)) }
    }
    val pop = remember { Animatable(1f) }
    LaunchedEffect(copied) { if (copied) { pop.snapTo(0.6f); pop.animateTo(1f, PingMotion.pop()) } }
    Row(
        modifier
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = "Copy code", onClick = onCopy)
            .drawBehind {
                val line = 1.dp.toPx()
                val on = 4.dp.toPx()
                val gap = 3.dp.toPx()
                val t = closed.value
                val dash = if (t >= 1f) null else PathEffect.dashPathEffect(floatArrayOf(on + gap * t, gap * (1f - t)))
                val r = CornerRadius(8.dp.toPx())
                drawRoundRect(ink.copy(alpha = 0.14f), cornerRadius = r)
                drawRoundRect(ink.copy(alpha = 0.85f), Offset(line / 2, line / 2), Size(size.width - line, size.height - line), r, Stroke(line, pathEffect = dash))
                val f = fresh.value
                if (f < 1f) {
                    val out = (9f - 7f * f).dp.toPx()
                    for (side in intArrayOf(-1, 1)) {
                        val x = if (side < 0) -out else size.width + out
                        val foot = 5.dp.toPx()
                        drawPath(
                            Path().apply { moveTo(x - side * foot, 0f); lineTo(x, 0f); lineTo(x, size.height); lineTo(x - side * foot, size.height) },
                            ink, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                }
            }
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PingText(
            code, 13f, ink, weight = FontWeight.Bold, mono = true, maxLines = 1,
            modifier = Modifier.drawWithContent {
                drawContent()
                val done = struck.value
                if (done > 0f) drawLine(ink, Offset(0f, size.height / 2), Offset(size.width * done, size.height / 2), 1.5.dp.toPx(), StrokeCap.Round)
            },
        )
        PingIcon(if (copied) Lucide.Check else Lucide.Copy, ink, 13.dp, Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value })
    }
}
