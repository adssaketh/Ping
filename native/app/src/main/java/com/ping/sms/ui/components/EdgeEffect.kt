package com.ping.sms.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur

enum class EdgeEffectMode { Off, Fade, Blur }

/**
 * Settings > Scroll edge effect / Blur strength / Fade height (InboxColumn.tsx lines 72-82), defaults: Fade + blur, Medium, Medium.
 * [glass] = Bar style Glass: messages show through the bars, so the fade starts at the very edge of the screen.
 */
@Immutable
class EdgeConfig(
    val mode: EdgeEffectMode = EdgeEffectMode.Blur,
    val fadeExtraDp: Int = 24, // Short 12, Medium 24, Tall 44
    val blurDp: Int = 10,      // Light 6, Medium 10, Strong 16
    val glass: Boolean = false,
) {
    /** Where messages are fully hidden / fully visible again, measured from the top and bottom screen edge (InboxColumn.tsx 80-83). */
    fun topHide(bar: Float) = if (glass) 0f else (bar * 0.5f).let { Math.round(it).toFloat() }
    fun topFull(bar: Float) = if (glass) Math.round(bar * 0.8f + fadeExtraDp * 0.6f).toFloat() else Math.round(bar).toFloat() + fadeExtraDp
    fun botHide(bar: Float) = if (glass) 0f else Math.round(bar * 0.45f).toFloat()
    fun botFull(bar: Float) = topFull(bar)
}

/** `.edge-mask` (index.css 360-379): the list fades out under the top and bottom bars. Values in dp. */
fun Modifier.edgeMask(config: EdgeConfig, topBar: Dp, bottomBar: Dp): Modifier {
    if (config.mode == EdgeEffectMode.Off) return this
    return this
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val h = size.height
            if (h <= 0f) return@drawWithContent
            val th = config.topHide(topBar.toPx()) / h
            val tf = config.topFull(topBar.toPx()) / h
            val bf = 1f - config.botFull(bottomBar.toPx()) / h
            val bh = 1f - config.botHide(bottomBar.toPx()) / h
            val a = th.coerceIn(0f, 1f)
            val b = maxOf(tf, a).coerceIn(0f, 1f)
            val d = bh.coerceIn(0f, 1f)
            val c = minOf(bf, d).coerceIn(b, 1f)
            val brush = Brush.verticalGradient(
                0f to Color.Transparent, a to Color.Transparent, b to Color.Black, c to Color.Black, d to Color.Transparent, 1f to Color.Transparent,
            )
            drawRect(brush, blendMode = BlendMode.DstIn)
        }
}

/**
 * The blur part of "Fade + blur" (BlurStrip in InboxColumn.tsx lines 17-40): two blurred layers (soft, then strong), each masked
 * by a gradient that is strongest next to the bar and gone where messages are fully visible. [fromTop] = true for the top strip.
 */
@Composable
fun EdgeBlurStrip(hazeState: HazeState, config: EdgeConfig, barHeight: Dp, fromTop: Boolean, modifier: Modifier = Modifier) {
    if (config.mode != EdgeEffectMode.Blur) return
    val bar = barHeight.value
    val hide = if (fromTop) config.topHide(bar) else config.botHide(bar)
    val full = if (fromTop) config.topFull(bar) else config.botFull(bar)
    val span = maxOf(1f, full - hide)
    val softPx = maxOf(2, Math.round(config.blurDp * 0.45f))
    val input = remember(hazeState) { HazeInput.Sources(hazeState) }
    fun layer(px: Int, opaqueTo: Float, clearAt: Float) = Modifier
        .fillMaxWidth().height(full.dp)
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val s = size.height
            val o = (opaqueTo.dp.toPx() / s).coerceIn(0f, 1f)
            val e = (clearAt.dp.toPx() / s).coerceIn(o, 1f)
            val stops = arrayOf(0f to Color.Black, o to Color.Black, e to Color.Transparent, 1f to Color.Transparent)
            val brush = if (fromTop) Brush.verticalGradient(*stops)
            else Brush.verticalGradient(*stops.map { (1f - it.first) to it.second }.reversed().toTypedArray())
            drawRect(brush, blendMode = BlendMode.DstIn)
        }
        .hazeBlur(input, HazeBlurStyle { blurRadius(px.dp); noiseFactor(0f) })
    Box(modifier.fillMaxWidth().height(full.dp)) {
        Box(layer(softPx, hide + span * 0.15f, full))
        Box(layer(config.blurDp, hide, hide + span * 0.7f))
    }
}
