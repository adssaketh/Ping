// Ported from Taar (GPL-3.0) by Dhananjay Bhosale, https://github.com/DhananjayBhosale/taar (0.3.6, 6a4a9ec).
// Sources: core/design/.../motion/RollingText.kt and motion/Marks.kt
package com.ping.sms.ui.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ping.sms.theme.PingFonts
import com.ping.sms.theme.PingMotion

/** A count or amount whose changed digits roll: up when [value] grows, down when it shrinks. */
@Composable
fun RollingText(text: String, value: Double, style: TextStyle, modifier: Modifier = Modifier) {
    val last = remember { doubleArrayOf(value) }
    val up = value >= last[0]
    last[0] = value
    Row(modifier.clearAndSetSemantics { this.text = AnnotatedString(text) }) {
        text.forEachIndexed { index, char ->
            // counted from the end, so the units stay in place when the number gets longer
            key(text.length - index) {
                if (!char.isDigit()) BasicText(char.toString(), style = style, maxLines = 1)
                else AnimatedContent(
                    targetState = char,
                    transitionSpec = {
                        (slideInVertically(tween(PingMotion.RollMs, easing = PingMotion.House)) { if (up) it / 2 else -it / 2 } + fadeIn(tween(PingMotion.QuickMs, easing = LinearEasing))) togetherWith
                            (slideOutVertically(tween(PingMotion.RollMs, easing = PingMotion.House)) { if (up) -it / 2 else it / 2 } + fadeOut(tween(PingMotion.RollFadeOutMs, easing = LinearEasing))) using null
                    },
                    label = "digit",
                ) { BasicText(it.toString(), style = style, maxLines = 1) }
            }
        }
    }
}

private const val RestAngle = -2f

/** A rubber stamp such as PAID: falls, rests, tilted -2 degrees. Lands when it enters the composition. */
@Composable
fun Stamp(label: String, color: Color, modifier: Modifier = Modifier) {
    val land = remember { Animatable(0f) }
    LaunchedEffect(Unit) { land.animateTo(1f, tween(PingMotion.StampFallMs + PingMotion.StampRestMs, easing = LinearEasing)) }
    Box(
        modifier.graphicsLayer {
            val t = land.value
            transformOrigin = TransformOrigin(1f, 0.5f)
            alpha = if (t > 0f) 1f else 0f
            val hit = PingMotion.StampFallMs / (PingMotion.StampFallMs + PingMotion.StampRestMs).toFloat()
            val fall = PingMotion.Beat.transform((t / hit).coerceIn(0f, 1f))
            val rest = PingMotion.House.transform(((t - hit) / (1f - hit)).coerceIn(0f, 1f))
            scaleX = 1.15f - 0.17f * fall + 0.02f * rest
            scaleY = scaleX
            rotationZ = -6f + (RestAngle + 6f) * fall
        }.border(2.dp, color, RoundedCornerShape(6.dp)).padding(horizontal = 9.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) { BasicText(label, style = TextStyle(color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = PingFonts.FullStack), maxLines = 1) }
}
