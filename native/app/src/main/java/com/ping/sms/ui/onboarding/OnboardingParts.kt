package com.ping.sms.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ping.sms.R
import com.ping.sms.theme.PingMotion
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.Shadows
import com.ping.sms.ui.components.cssShadow
import com.ping.sms.ui.components.pressScale
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.LucideIcon
import com.ping.sms.ui.icons.PingIcon
import com.ping.sms.ui.settings.SettingsColors
import kotlinx.coroutines.delay

/** The step content is capped at `max-w-sm` = 384 dp. */
internal val StepMaxWidth = 384.dp

private val EaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

/** `.ob-blob` x2: two big soft discs that drift slowly behind the steps (static with "remove animations"). */
@Composable
internal fun OnboardingBlobs(reduceMotion: Boolean, modifier: Modifier = Modifier) {
    val c = PingTheme.colors
    val t = rememberInfiniteTransition(label = "obBlobs")
    // keyframes 0% = 100% (one pose), 50% = the other: so one 7 s / 9 s ease-in-out leg out and the same back
    val a by t.animateFloat(0f, 1f, infiniteRepeatable(tween(7000, easing = EaseInOut), RepeatMode.Reverse), label = "blobA")
    val b by t.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = EaseInOut), RepeatMode.Reverse), label = "blobB")
    val pa = if (reduceMotion) 0f else a
    val pb = if (reduceMotion) 0f else b
    val opacity = if (c.isDark) 0.28f else 0.35f
    Box(modifier.fillMaxSize()) {
        Blob(320.dp, Modifier.align(Alignment.TopStart), c.slots.primaryLight, opacity, { pa }, -0.08f, -0.06f, 1f, 0.10f, 0.08f, 1.15f, -96.dp, -96.dp)
        Blob(384.dp, Modifier.align(Alignment.BottomEnd), c.slots.primary, opacity, { pb }, 0.08f, 0.10f, 1.1f, -0.10f, -0.08f, 0.95f, 96.dp, 112.dp)
    }
}

/**
 * A disc of [size] with CSS `blur(64px)` (sigma 64 px): a gaussian-blurred disc is about 96 % at the centre, 50 % at the old edge and
 * gone about two sigma outside it, which a radial gradient of radius r + 128 reproduces without a blur pass on every frame.
 */
@Composable
private fun Blob(
    size: Dp, modifier: Modifier, color: Color, opacity: Float, progress: () -> Float,
    x0: Float, y0: Float, s0: Float, x1: Float, y1: Float, s1: Float, offsetX: Dp, offsetY: Dp,
) {
    Box(
        modifier.offset(offsetX, offsetY).size(size).graphicsLayer {
            val p = progress()
            translationX = (x0 + (x1 - x0) * p) * this.size.width
            translationY = (y0 + (y1 - y0) * p) * this.size.height
            val s = s0 + (s1 - s0) * p
            scaleX = s; scaleY = s
        }.drawBehind {
            val r = this.size.minDimension / 2f
            val outer = r + 128.dp.toPx()
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val stops = arrayOf(
                0f to color.copy(alpha = 0.96f * opacity),
                (r / outer) to color.copy(alpha = 0.50f * opacity),
                ((r + 64.dp.toPx()) / outer) to color.copy(alpha = 0.16f * opacity),
                1f to color.copy(alpha = 0f),
            )
            drawCircle(Brush.radialGradient(colorStops = stops, center = center, radius = outer), radius = outer, center = center)
        },
    )
}

/** `fade + rise 12 px` of the title and the body text (delay 0.08 s / 0.14 s, 0.3 s). */
@Composable
private fun FadeRise(delayMs: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(300, delayMillis = delayMs)) }
    Box(modifier.graphicsLayer { alpha = p.value; translationY = 12.dp.toPx() * (1f - p.value) }) { content() }
}

@Composable
internal fun StepTitle(text: String) {
    FadeRise(80, Modifier.padding(top = 24.dp)) { PingText(text, 24f, PingTheme.colors.strong, weight = FontWeight.Bold, lineHeightSp = 32f, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }
}

@Composable
internal fun StepBody(text: String) {
    FadeRise(140, Modifier.padding(top = 8.dp).widthIn(max = StepMaxWidth)) { PingText(text, 14f, PingTheme.colors.variant, lineHeightSp = 22.75f, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }
}

/** The step's icon on a 96 dp tonal tile (radius 32, bouncy pop-in), a pulsing ring while something is missing, the Ping logo on the corner, a green check once done. */
@Composable
internal fun IconBubble(ring: Boolean = false, ok: Boolean = false, brand: Boolean = false, reduceMotion: Boolean = false, content: @Composable () -> Unit) {
    val c = PingTheme.colors
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, PingMotion.bouncy()) }
    Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
        if (ring && !reduceMotion) PulseRing()
        val tile = RoundedCornerShape(32.dp)
        Box(
            Modifier.size(96.dp)
                .graphicsLayer { val s = 0.6f + 0.4f * pop.value; scaleX = s; scaleY = s; alpha = pop.value.coerceIn(0f, 1f) }
                .cssShadow(tile, Shadows.Sm).clip(tile).background(c.pill),
            contentAlignment = Alignment.Center,
        ) { content() }
        if (brand) {
            val logo = remember { Animatable(0f) }
            LaunchedEffect(Unit) { delay(100); logo.animateTo(1f, PingMotion.bouncy()) }
            val shape = RoundedCornerShape(12.dp)
            Image(
                painterResource(R.drawable.ping_icon), null,
                Modifier.align(Alignment.TopEnd).size(36.dp)
                    .graphicsLayer { scaleX = logo.value; scaleY = logo.value; alpha = logo.value.coerceIn(0f, 1f) }
                    .cssShadow(shape, Shadows.Md).clip(shape).border(2.dp, c.screen, shape),
                contentScale = ContentScale.Crop,
            )
        }
        CheckBadge(ok, Modifier.align(Alignment.BottomEnd).padding(4.dp))
    }
}

@Composable
private fun PulseRing() {
    val c = PingTheme.colors
    val t = rememberInfiniteTransition(label = "obRing")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = PingMotion.EmphasizedDecelerate)), label = "ringP")
    Box(
        Modifier.size(96.dp).graphicsLayer { val s = 0.9f + 0.6f * p; scaleX = s; scaleY = s; alpha = 0.55f * (1f - p) }
            .clip(RoundedCornerShape(34.dp)).background(c.accent.copy(alpha = 0.25f)),
    )
}

@Composable
private fun CheckBadge(visible: Boolean, modifier: Modifier) {
    val c = PingTheme.colors
    val s = remember { Animatable(if (visible) 1f else 0f) }
    LaunchedEffect(visible) { s.animateTo(if (visible) 1f else 0f, PingMotion.bouncy()) }
    if (s.value <= 0.001f) return
    Box(
        modifier.graphicsLayer { scaleX = s.value; scaleY = s.value }.size(36.dp).clip(CircleShape)
            .background(SettingsColors.ok).border(4.dp, c.screen, CircleShape),
        contentAlignment = Alignment.Center,
    ) { PingIcon(Lucide.Check, Color.White, 16.dp, strokeWidth = 3f) }
}

/** "Granted" / "Not granted" status pill. */
@Composable
internal fun StatusChip(ok: Boolean, okLabel: String = "Granted", noLabel: String = "Not granted") {
    val dark = PingTheme.colors.isDark
    val bg = if (ok) (if (dark) Color(0xFF022C22).copy(alpha = 0.5f) else Color(0xFFD1FAE5)) else (if (dark) Color(0xFF451A03).copy(alpha = 0.5f) else Color(0xFFFEF3C7))
    val fg = if (ok) (if (dark) Color(0xFF6EE7B7) else Color(0xFF065F46)) else (if (dark) Color(0xFFFCD34D) else Color(0xFF78350F))
    val dot = if (ok) (if (dark) Color(0xFF34D399) else Color(0xFF059669)) else (if (dark) Color(0xFFFBBF24) else Color(0xFFD97706))
    Row(Modifier.clip(CircleShape).background(bg).padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(dot))
        PingText(if (ok) okLabel else noLabel, 12f, fg, weight = FontWeight.SemiBold)
    }
}

@Composable
private fun ActionButton(onClick: () -> Unit, bg: Color, fg: Color, minHeight: Dp, shadow: Boolean, enabled: Boolean, content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val shape = CircleShape
    Row(
        Modifier.fillMaxWidth().heightIn(min = minHeight)
            .then(if (enabled) Modifier.pressScale(source) else Modifier)
            .then(if (shadow) Modifier.cssShadow(shape, Shadows.Sm) else Modifier)
            .clip(shape).background(bg).alpha(if (enabled) 1f else 0.6f)
            .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
internal fun PrimaryButton(text: String, icon: LucideIcon? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val c = PingTheme.colors
    ActionButton(onClick, c.accent, c.onAccent, 48.dp, true, enabled) {
        if (icon != null) PingIcon(icon, c.onAccent, 16.dp)
        PingText(text, 14f, c.onAccent, weight = FontWeight.SemiBold)
    }
}

@Composable
internal fun TonalButton(text: String, onClick: () -> Unit) {
    val c = PingTheme.colors
    ActionButton(onClick, SettingsColors.chip, c.accent, 48.dp, false, true) { PingText(text, 14f, c.accent, weight = FontWeight.SemiBold) }
}

@Composable
internal fun TextActionButton(text: String, onClick: () -> Unit) {
    val c = PingTheme.colors
    ActionButton(onClick, Color.Transparent, c.variant, 44.dp, false, true) { PingText(text, 14f, c.variant, weight = FontWeight.SemiBold) }
}

/** `rounded-3xl p-4 bg-white dark:bg-m3-d1 border`, 14 sp text in the variant colour. */
@Composable
internal fun StepCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(SettingsColors.card).border(1.dp, PingTheme.colors.cardLine, shape).padding(16.dp),
        content = content,
    )
}

/** Scrollable body (centred, `min-h-full`) with the buttons pinned below, so large font sizes never push the buttons off screen. */
@Composable
internal fun StepLayout(body: @Composable ColumnScope.() -> Unit, actions: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(vertical = 16.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally, content = body,
            )
        }
        Column(Modifier.fillMaxWidth().widthIn(max = StepMaxWidth).padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = actions)
    }
}
