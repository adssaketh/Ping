// Ported from Taar (GPL-3.0) by Dhananjay Bhosale, https://github.com/DhananjayBhosale/taar (0.3.6, 6a4a9ec).
// Source: core/design/src/main/kotlin/com/dhananjaytech/messages/design/component/Surfaces.kt
package com.ping.sms.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform

/** The page background with soft oval glows. [hue] (top and bottom) is read while drawing. Off on a pure black page. */
fun Modifier.sky(background: Color, dark: Boolean, hue: () -> Color): Modifier = drawBehind {
    drawRect(background)
    if (background == Color.Black) return@drawBehind
    val tint = hue()
    val strength = if (dark) 0.28f else 0.14f
    glow(tint.copy(alpha = strength), 0.10f, -0.03f, 0.75f, 0.38f, 0.73f)
    glow(Color(0xFF1F9E8F).copy(alpha = strength * 0.6f), 1.02f, 0.23f, 0.50f, 0.29f, 0.70f)
    glow(tint.copy(alpha = strength * 0.6f), 0.20f, 1.02f, 0.74f, 0.30f, 0.70f)
}

/** Position and radii are shares of the page; [end] is where it has faded out. */
private fun DrawScope.glow(color: Color, x: Float, y: Float, rx: Float, ry: Float, end: Float) {
    if (size.minDimension <= 0f) return
    val radiusX = rx * size.width * end
    val radiusY = ry * size.height * end
    val centre = Offset(x * size.width, y * size.height)
    withTransform({ translate(centre.x, centre.y); scale(1f, radiusY / radiusX, Offset.Zero) }) {
        drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), Offset.Zero, radiusX), radiusX, Offset.Zero)
    }
}
