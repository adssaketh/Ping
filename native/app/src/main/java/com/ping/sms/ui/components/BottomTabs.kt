package com.ping.sms.ui.components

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

class TabSpec(val id: String, val label: String, val icon: LucideIcon)

/** BottomTabs.tsx lines 10-16 */
val PingTabs = listOf(
    TabSpec("all", "All", Lucide.MessageSquare),
    TabSpec("personal", "Personal", Lucide.User),
    TabSpec("transactions", "Transactions", Lucide.CreditCard),
    TabSpec("services", "Services", Lucide.Wrench),
    TabSpec("promotions", "Promotions", Lucide.Tag),
)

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

    // the liquid pill: two edges (tab index units) with different springs
    val left = remember { Animatable(selected.toFloat()) }
    val right = remember { Animatable(selected.toFloat()) }
    LaunchedEffect(selected) {
        val target = selected.toFloat()
        val forward = target >= (left.value + right.value) / 2f
        val lead = if (forward) right else left
        val trail = if (forward) left else right
        launch { lead.animateTo(target, PingMotion.liquidLead()) }
        launch { trail.animateTo(target, PingMotion.liquidTrail()) }
    }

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
                    drawRoundRect(colors.pill, Offset(x0, top), Size(x1 - x0, 32.dp.toPx()), CornerRadius(16.dp.toPx()))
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
            PingIcon(tab.icon, iconColor, 22.dp)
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
                    BasicText(
                        if (count > 99) "99+" else count.toString(),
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
