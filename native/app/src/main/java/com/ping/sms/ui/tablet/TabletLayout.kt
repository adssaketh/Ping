package com.ping.sms.ui.tablet

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ping.sms.R
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.PingType
import com.ping.sms.ui.components.Shadows
import com.ping.sms.ui.components.cssShadow
import com.ping.sms.ui.components.pressScale
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.PingIcon

/**
 * Layout rules of `App.tsx` for wide screens. The list and the chat sit side by side from 768 dp (`md:`); the list column is
 * 360 / 400 / 420 / 460 dp from 768 / 1024 / 1280 / 1536 dp (`md:w-[360px] lg:w-[400px] xl:w-[420px] 2xl:w-[460px]`).
 * FINDING: the old code has NO third pane. `useIsWide` (1280 dp) exists in motion.ts but nothing uses it, so there is no permanent
 * navigation sidebar to port; the master prompt's "three-pane from 1280 dp" does not match the code.
 */
object TabletRules {
    const val SideBySideDp = 768
    fun sideBySide(widthDp: Int) = widthDp >= SideBySideDp

    fun listWidthDp(widthDp: Int): Int = when {
        widthDp >= 1536 -> 460
        widthDp >= 1280 -> 420
        widthDp >= 1024 -> 400
        else -> 360
    }

    /** The chat pane enters from 40 dp to the right (phones: from the right edge) and, on a tablet, fades in. */
    const val TabletEnterOffsetDp = 40
}

/** Shown on the right while no chat is open (tablet only). */
@Composable
fun EmptyChatPane(onNewChat: () -> Unit, onSettings: () -> Unit, modifier: Modifier = Modifier) {
    val c = PingTheme.colors
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val shape = RoundedCornerShape(24.dp)
            Box(
                Modifier.padding(bottom = 16.dp).size(80.dp).cssShadow(shape, Shadows.Md).clip(shape).background(c.card).border(1.dp, c.cardLine, shape),
                contentAlignment = Alignment.Center,
            ) { Image(painterResource(R.drawable.ping_icon), null, Modifier.size(80.dp), contentScale = ContentScale.Crop) }
            PingText("Ping", 18f, c.strong, weight = FontWeight.Bold, lineHeightSp = 28f)
            PingText(
                "Standard text SMS messaging with category tabs (Personal, Transactions, Services), Promotions and Reminders, Copy OTP notifications, and full settings.",
                12f, c.outline, lineHeightSp = 12f * PingType.Relaxed, modifier = Modifier.widthIn(max = 384.dp).padding(top = 6.dp),
            )
            FlowRow(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val primary = if (c.isDark) c.slots.primaryLight else c.slots.primary
                EmptyButton("Start new chat", Lucide.Plus, primary, c.onAccent, 20.dp, true, onNewChat)
                EmptyButton("Settings", Lucide.Settings, if (c.isDark) c.slots.d3 else c.slots.surfaceHi, c.accent, 16.dp, false, onSettings)
            }
        }
    }
}

@Composable
private fun EmptyButton(label: String, icon: com.ping.sms.ui.icons.LucideIcon, bg: Color, fg: Color, hPad: Dp, shadowSm: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier.pressScale(source, pressedScale = 0.95f).cssShadow(CircleShape, if (shadowSm) Shadows.Sm else Shadows.Xs).clip(CircleShape).background(bg)
            .clickable(interactionSource = source, indication = null, onClick = onClick).padding(horizontal = hPad, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PingIcon(icon, fg, 16.dp)
        PingText(label, 12f, fg, weight = FontWeight.SemiBold)
    }
}
