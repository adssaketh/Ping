package com.ping.sms.ui.undo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.ping.sms.data.sms.UndoItem
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.components.GlassConfig
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.Shadows
import com.ping.sms.ui.components.cssShadow
import com.ping.sms.ui.components.pingGlass
import dev.chrisbanes.haze.HazeState
import kotlin.math.abs
import kotlin.math.roundToInt

/** Past this many dp of sideways drag the banner is dismissed on release. */
internal const val SWIPE_AWAY_DP = 96

/** "Message deleted   Undo". Drag it left or right to dismiss it (the deleted messages stay in the recycle bin). */
@Composable
fun UndoBanner(
    item: UndoItem?, onUndo: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier,
    glass: GlassConfig? = null, hazeState: HazeState? = null,
) {
    if (item == null) return
    val c = PingTheme.colors
    var dragPx by remember(item.serial) { mutableFloatStateOf(0f) }
    val frosted = glass != null && hazeState != null // Bar style Glass: same frosted pill as the tabs and the search bar
    val limit = with(androidx.compose.ui.platform.LocalDensity.current) { SWIPE_AWAY_DP.dp.toPx() }
    Row(
        modifier.padding(horizontal = 16.dp).fillMaxWidth()
            .offset { IntOffset(dragPx.roundToInt(), 0) }
            .graphicsLayer { alpha = (1f - abs(dragPx) / (limit * 2f)).coerceIn(0.2f, 1f) }
            .pointerInput(item.serial) {
                detectHorizontalDragGestures(
                    onDragEnd = { if (abs(dragPx) >= limit) onDismiss() else dragPx = 0f },
                    onDragCancel = { dragPx = 0f },
                    onHorizontalDrag = { _, delta -> dragPx += delta },
                )
            }
            .then(
                if (frosted) Modifier.pingGlass(hazeState!!, CircleShape, glass!!)
                else Modifier.cssShadow(CircleShape, Shadows.Elevation3).clip(CircleShape).background(if (c.isDark) c.slots.d5 else c.slots.onSurface),
            )
            .padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PingText(item.label, 13f, if (frosted || c.isDark) c.onSurface else Color.White, weight = FontWeight.Medium, maxLines = 1, modifier = Modifier.weight(1f))
        PingText(
            "Undo", 13f, if (frosted || c.isDark) c.accent else c.pill, weight = FontWeight.Bold,
            modifier = Modifier.clip(CircleShape).clickable(onClick = onUndo).padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}
