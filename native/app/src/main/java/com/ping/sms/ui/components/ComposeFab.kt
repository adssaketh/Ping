// Ported from Taar (GPL-3.0) by Dhananjay Bhosale, https://github.com/DhananjayBhosale/taar (0.3.6, 6a4a9ec).
// Source: core/design/src/main/kotlin/com/dhananjaytech/messages/design/component/ComposeButton.kt
package com.ping.sms.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ping.sms.theme.PingMotion
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.PingIcon

private val Big = 56.dp
private val EdgeGap = 30.dp
private val Slim = 34.dp
private val IconSize = 28.dp

/** [expanded]: a 56 dp circle; otherwise a slim tab at the screen's edge. Place at the bottom end with bottom padding only. */
@Composable
fun ComposeFab(expanded: Boolean, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = PingTheme.colors
    val open = animateFloatAsState(if (expanded) 1f else 0f, PingMotion.flick(), label = "compose")
    val source = remember { MutableInteractionSource() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val path = remember { Path() }
    Box(
        modifier
            .size(if (expanded) Big + EdgeGap else Slim + 10.dp, Big)
            .pressScale(source, PingMotion.FabPressScale)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .semantics { contentDescription = label }
            .drawBehind {
                val p = open.value.coerceIn(-0.1f, 1.15f)
                val w = (Slim + (Big - Slim) * p).toPx()
                val h = (52.dp + 4.dp * p).toPx()
                val gap = (EdgeGap * p.coerceAtLeast(0f)).toPx()
                val left = if (rtl) gap else size.width - gap - w
                val top = (size.height - h) / 2
                val near = CornerRadius((14.dp + 14.dp * p).toPx())
                val edge = CornerRadius((28.dp * p.coerceIn(0f, 1f)).toPx())
                path.reset()
                path.addRoundRect(RoundRect(left, top, left + w, top + h, if (rtl) edge else near, if (rtl) near else edge, if (rtl) near else edge, if (rtl) edge else near))
                drawPath(path, c.accent)
            },
    ) {
        PingIcon(
            Lucide.MessageSquarePlus, c.onAccent, IconSize,
            Modifier.align(Alignment.CenterEnd).graphicsLayer {
                val p = open.value
                val w = Slim + (Big - Slim) * p
                val x = (EdgeGap * p.coerceAtLeast(0f) + w / 2 - IconSize / 2).toPx() // stays in the middle of the shape
                translationX = if (rtl) x else -x
                scaleX = 0.86f + 0.14f * p
                scaleY = scaleX
            },
        )
    }
}

/** True at the top of the list and while it moves back up; false once scrolled down more than 12 dp. */
@Composable
fun composeExpandsOn(list: LazyListState): State<Boolean> {
    val expanded = remember(list) { mutableStateOf(true) }
    val threshold = with(LocalDensity.current) { PingMotion.FabScrollDp.dp.toPx() }
    LaunchedEffect(list, threshold) {
        var distance = 0
        var previousKey: Any? = null
        var previousOffset = 0
        snapshotFlow { list.layoutInfo to list.isScrollInProgress }.collect { (info, scrolling) ->
            val current = info.visibleItemsInfo.firstOrNull { it.key == previousKey }
            val delta = if (current == null) 0 else previousOffset - current.offset
            val anchor = info.visibleItemsInfo.let { it.getOrNull(it.size / 2) }
            previousKey = anchor?.key
            previousOffset = anchor?.offset ?: 0
            if (!list.canScrollBackward) expanded.value = true
            if (!scrolling) { distance = 0; return@collect }
            if (delta > 0 && distance < 0 || delta < 0 && distance > 0) distance = 0
            distance += delta
            if (distance >= threshold && list.canScrollBackward) expanded.value = false
            if (distance <= -threshold) expanded.value = true
        }
    }
    return expanded
}
