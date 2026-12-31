// Ported from Taar (GPL-3.0) by Dhananjay Bhosale, https://github.com/DhananjayBhosale/taar (0.3.6, 6a4a9ec).
// Sources: core/design/.../icon/TileIcon.kt, feature/settings/.../IconMoves.kt. Symbols in the tiles: Material Symbols (Apache-2.0).
package com.ping.sms.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ping.sms.R
import com.ping.sms.theme.PingMotion
import kotlin.math.PI
import kotlin.math.sin

internal enum class IconMove { Swing, Close, Slide, Turn, Nod }

internal enum class SettingsTile(val image: Int, val move: IconMove) {
    Theme(R.drawable.ic_tile_theme, IconMove.Turn),
    Organization(R.drawable.ic_tile_category_icons, IconMove.Nod),
    Gestures(R.drawable.ic_tile_learning_controls, IconMove.Turn),
    Notifications(R.drawable.ic_tile_notifications, IconMove.Swing),
    Carrier(R.drawable.ic_tile_sms_inbox, IconMove.Slide),
    Spam(R.drawable.ic_tile_privacy_lock, IconMove.Close),
    Backup(R.drawable.ic_tile_backup_restore, IconMove.Turn),
    Logs(R.drawable.ic_tile_developer_tools, IconMove.Nod),
}

/** How far a movement is at time [p] from 0 to 1: it starts and ends at rest, and each swing is smaller. */
private fun swing(p: Float, swings: Float): Float = (1f - p) * sin(p * swings * 2f * PI.toFloat())

@Composable
internal fun TileImage(tile: SettingsTile, size: Dp) {
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) { time.animateTo(1f, tween(PingMotion.TileMoveMs, PingMotion.TileMoveDelayMs + PingMotion.TileMoveStepMs * tile.ordinal, LinearEasing)) }
    Image(
        painterResource(tile.image), null,
        Modifier.size(size).graphicsLayer {
            val p = time.value
            if (p == 0f || p == 1f) return@graphicsLayer
            when (tile.move) {
                IconMove.Swing -> { transformOrigin = TransformOrigin(0.5f, 0f); rotationZ = 14f * swing(p, 2f) }
                IconMove.Close -> { translationY = -4.dp.toPx() * swing(p, 1f).coerceAtLeast(0f); scaleY = 1f + 0.12f * swing(p, 1f) }
                IconMove.Slide -> translationX = 5.dp.toPx() * swing(p, 1f)
                IconMove.Turn -> rotationZ = 18f * swing(p, 1f)
                IconMove.Nod -> { scaleX = 1f + 0.1f * swing(p, 1f); scaleY = scaleX }
            }
        },
    )
}
