package com.ping.sms.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import com.ping.sms.ui.icons.LineIcons
import com.ping.sms.ui.motion.LocalHaptics
import com.ping.sms.ui.motion.RollingText
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ping.sms.theme.PingFonts
import com.ping.sms.theme.PingMotion
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.LucideIcon
import com.ping.sms.ui.icons.PingIcon
import dev.chrisbanes.haze.HazeState

class TabSpec(val id: String, val label: String, val icon: ImageVector, val act: IconAct)

/** The one movement of a tab's icon when it is picked. */
enum class IconAct { Squeeze, Hop, Turn }

/** BottomTabs.tsx lines 10-16 */
val PingTabs = listOf(
    TabSpec("all", "All", LineIcons.Message, IconAct.Squeeze),
    TabSpec("personal", "Personal", LineIcons.User, IconAct.Squeeze),
    TabSpec("transactions", "Transactions", LineIcons.Wallet, IconAct.Hop),
    TabSpec("services", "Services", LineIcons.Gear, IconAct.Turn),
    TabSpec("promotions", "Promotions", LineIcons.Tag, IconAct.Squeeze),
)

/** `iconAct` of Taar's LiquidGlassBar.kt (GPL-3.0, Dhananjay Bhosale): plays once, [progress] 0..1 over 420 ms. */
private fun GraphicsLayerScope.iconAct(act: IconAct, progress: Float) {
    if (progress >= 1f) return
    val ms = progress * PingMotion.IconActMs
    // down in 70 ms, then back like the spring Flick
    val push = if (ms < 70f) PingMotion.Beat.transform(ms / 70f) else ((ms - 70f) / 1000f).let { s -> exp(-12.6f * s) * (cos(9.4f * s) + 1.33f * sin(9.4f * s)) }
    when (act) {
        IconAct.Turn -> rotationZ = 60f * PingMotion.House.transform((ms / 260f).coerceAtMost(1f))
        IconAct.Hop -> translationY = -3.dp.toPx() * push
        IconAct.Squeeze -> { scaleX = 1f - 0.12f * push; scaleY = scaleX }
    }
}

/**
 * Floating glass bar, REDESIGNED (user approval 10 Nov 2026, replaces the pixel-faithful `BottomTabs.tsx` look and motion; same tabs,
 * labels, icons, badges and colours). Rest: rounded bar (max 576 dp), tonal pill behind the active icon, bold active label.
 * Tab change: the pill stretches like a liquid between the two tabs (the edge towards the new tab runs ahead with a light bounce,
 * the other edge follows and settles). While the list scrolls: labels fade out and the bar shrinks to an icons-only pill; after
 * [IdleMs] without scrolling it grows back with a bounce.
 *
 * Smoothness: the only moving numbers ([compact], [left], [right]) are Animatables read in the layout and draw phases, never in
 * composition, so scrolling and animating recompose nothing. The bar always REPORTS its full height to its parent, so the list
 * padding and the floating button do not move while it shrinks.
 */
/** Vertical padding of one tab at rest. 2 dp in the old app; 10.5 dp makes the bar 84 dp tall (user request, 10 Nov 2026). */
val TabVPad = 10.5.dp
/** Vertical padding of one tab in the icons-only bar. */
val TabVPadCompact = 6.dp
/** Width of the icons-only bar: 5 x 56 dp icon slots + 4 x 4 dp gaps + 2 x 6 dp padding. */
val CompactBarWidth = 308.dp
/** Bar height incl. its outer padding (top 4 + bottom 6): what the list reserves under the bar before the real height is measured. */
const val BottomBarDefaultDp = 94
/** Quiet time after the last scroll before the bar grows back. */
const val BottomBarIdleMs = 120L

@Composable
fun PingBottomTabs(
    selected: Int,
    unread: List<Int>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    glass: GlassConfig? = null,
    hazeState: HazeState? = null,
    /** True while the list scrolls. Read outside composition. */
    scrolling: () -> Boolean = { false },
    /** True while the user is scrolling DOWN (shrink); false as soon as they scroll up (grow at once). Read outside composition. */
    compactIntent: () -> Boolean = { true },
    /** Fixed 0..1 shrink for renders and tests; null = follow [scrolling]. */
    compactProgress: Float? = null,
) {
    val colors = PingTheme.colors
    val shape = RoundedCornerShape(32.dp)

    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, PingMotion.standard()) }

    val compact = remember { Animatable(compactProgress ?: 0f) }
    val scrollingNow by rememberUpdatedState(scrolling)
    val intentNow by rememberUpdatedState(compactIntent)
    LaunchedEffect(compactProgress) {
        if (compactProgress != null) {
            compact.snapTo(compactProgress)
        } else {
            snapshotFlow { scrollingNow() && intentNow() }.distinctUntilChanged().collectLatest { on ->
                if (on) compact.animateTo(1f, PingMotion.standard())
                // scrolling up: grow immediately; list stopped: grow after a short pause
                else if (scrollingNow()) compact.animateTo(0f, PingMotion.barGrow())
                else { delay(BottomBarIdleMs); compact.animateTo(0f, PingMotion.bouncy()) }
            }
        }
    }

    // the pill is a lens with two edges (tab index units): the leading one is quicker
    val left = remember { Animatable(selected.toFloat()) }
    val right = remember { Animatable(selected.toFloat()) }
    var held by remember { mutableStateOf(false) }
    var landings by remember { mutableIntStateOf(0) }
    val lift by animateFloatAsState(if (held) 1f else 0f, PingMotion.lensLift(), label = "lift")
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val selectNow by rememberUpdatedState(onSelect)
    val selectedNow by rememberUpdatedState(selected)

    fun travel(to: Float, lead: SpringSpec<Float>, trail: SpringSpec<Float>) {
        val forward = to >= (left.value + right.value) / 2f
        scope.launch { (if (forward) right else left).animateTo(to, lead) }
        scope.launch { (if (forward) left else right).animateTo(to, trail) }
    }
    LaunchedEffect(selected, landings) { travel(selected.toFloat(), PingMotion.lensLandLead(), PingMotion.lensLandTrail()) }

    val labelNatural = remember { IntArray(1) } // natural label height in px, written while measuring, read by the wrapper below

    Box(
        modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 6.dp)
            .graphicsLayer {
                translationY = 90.dp.toPx() * (1f - enter.value)
                alpha = enter.value.coerceIn(0f, 1f)
            },
    ) {
        Box(
            Modifier.layout { measurable, constraints ->
                val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                // the height reported to the parent never changes with the shrink
                val fullH = (12.dp + TabVPad * 2 + 32.dp).roundToPx() + labelNatural[0]
                layout(constraints.maxWidth, fullH) { p.place((constraints.maxWidth - p.width) / 2, fullH - p.height) }
            },
        ) {
            val barModifier = Modifier
                .layout { measurable, constraints ->
                    val c = compact.value.coerceIn(0f, 1f)
                    val full = min(constraints.maxWidth, 576.dp.roundToPx())
                    val small = min(full, CompactBarWidth.roundToPx())
                    val w = lerp(full.toFloat(), small.toFloat(), c).roundToInt()
                    val p = measurable.measure(Constraints.fixedWidth(w))
                    layout(w, p.height) { p.place(0, 0) }
                }
                .let { m ->
                    if (glass != null && hazeState != null) m.pingGlass(hazeState, shape, glass)
                    else m.cssShadow(shape, Shadows.withAlpha(Shadows.Md, if (colors.isDark) 0.30f else 0.05f)).clip(shape).background(colors.bar)
                }
                .pointerInput(haptics) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var over = selectedNow
                        fun follow(x: Float) {
                            val pad = 6.dp.toPx()
                            val gap = 4.dp.toPx()
                            val item = (size.width - 2 * pad - 4 * gap) / 5f
                            val place = ((x - pad - item / 2) / (item + gap)).coerceIn(0f, 4f)
                            travel(place, PingMotion.lensFollowLead(), PingMotion.lensFollowTrail())
                            val now = place.roundToInt()
                            if (now != over) { over = now; haptics.tick() }
                        }
                        // below the slop a tap stays a tap; past it the finger owns the pill
                        val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
                        held = true
                        var lifted = false
                        try {
                            follow(start.position.x)
                            lifted = horizontalDrag(start.id) { change -> change.consume(); follow(change.position.x) }
                        } finally {
                            held = false
                            if (lifted && over != selectedNow) selectNow(over) else landings++
                        }
                    }
                }
                .drawBehind {
                    val c = compact.value.coerceIn(0f, 1f)
                    val pad = 6.dp.toPx()
                    val gap = 4.dp.toPx()
                    val itemW = (size.width - 2 * pad - 4 * gap) / 5f
                    val half = 28.dp.toPx()
                    fun centre(i: Float) = pad + (i + 0.5f) * itemW + i * gap
                    val x0 = centre(min(left.value, right.value)) - half
                    val x1 = centre(max(left.value, right.value)) + half
                    val top = pad + lerp(TabVPad.toPx(), TabVPadCompact.toPx(), c)
                    val growX = PingMotion.PillLiftX.dp.toPx() * lift
                    val growY = PingMotion.PillLiftY.dp.toPx() * lift
                    val h = 32.dp.toPx() + 2 * growY
                    drawRoundRect(colors.pill, Offset(x0 - growX, top - growY), Size(x1 - x0 + 2 * growX, h), CornerRadius(h / 2))
                }
            Box(barModifier) {
                Row(Modifier.padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    PingTabs.forEachIndexed { i, tab ->
                        TabCell(tab, i == selected, unread.getOrElse(i) { 0 }, compact, labelNatural) { onSelect(i) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.TabCell(
    tab: TabSpec,
    active: Boolean,
    count: Int,
    compact: Animatable<Float, *>,
    labelNatural: IntArray,
    onClick: () -> Unit,
) {
    val colors = PingTheme.colors
    val source = remember { MutableInteractionSource() }
    val iconColor by animateColorAsState(if (active) colors.onPill else colors.variant, tween(PingMotion.ControlMs), label = "tabIcon")
    val labelColor by animateColorAsState(if (active) colors.strong else colors.variant, tween(PingMotion.ControlMs), label = "tabLabel")
    // plays once when this tab is picked, by tap or by drag; never on the first draw
    val play = remember { Animatable(1f) }
    val wasActive = remember { booleanArrayOf(active) }
    LaunchedEffect(active) {
        if (active && !wasActive[0]) { wasActive[0] = true; play.snapTo(0f); play.animateTo(1f, tween(PingMotion.IconActMs, easing = LinearEasing)) }
        else wasActive[0] = active
    }
    Column(
        Modifier
            .weight(1f)
            .pressScale(source)
            // no clip here: the badge sits 4 dp above the icon and a clip cut its top off (CSS `overflow: visible`)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .layout { measurable, constraints ->
                val vp = lerp(TabVPad.toPx(), TabVPadCompact.toPx(), compact.value.coerceIn(0f, 1f)).roundToInt()
                val p = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
                layout(p.width, p.height + 2 * vp) { p.place(0, vp) }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(width = 56.dp, height = 32.dp), contentAlignment = Alignment.Center) {
            Image(
                rememberVectorPainter(if (active) LineIcons.strong(tab.icon) else tab.icon), null,
                Modifier.size(22.dp).graphicsLayer { iconAct(tab.act, play.value) }, colorFilter = ColorFilter.tint(iconColor),
            )
            if (count > 0) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 0.dp, end = 2.dp)
                        .graphicsLayer { translationY = -4.dp.toPx() }
                        .sizeIn(minWidth = 18.dp, minHeight = 18.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    RollingText(
                        if (count > 99) "99+" else count.toString(), count.toDouble(),
                        style = TextStyle(color = colors.onAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = PingFonts.FullStack),
                    )
                }
            }
        }
        // label: its height shrinks to 0 and it fades out while the bar is compact
        Box(
            Modifier
                .layout { measurable, constraints ->
                    val p = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
                    labelNatural[0] = p.height
                    val h = (p.height * (1f - compact.value.coerceIn(0f, 1f))).roundToInt()
                    layout(p.width, h) { p.place(0, 0) }
                }
                .graphicsLayer { alpha = (1f - compact.value.coerceIn(0f, 1f) * 1.7f).coerceIn(0f, 1f) },
        ) {
            BasicText(
                tab.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
                style = TextStyle(
                    color = labelColor,
                    fontSize = 10.5.sp,
                    lineHeight = 15.75.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    fontFamily = PingFonts.FullStack,
                ),
            )
        }
    }
}
