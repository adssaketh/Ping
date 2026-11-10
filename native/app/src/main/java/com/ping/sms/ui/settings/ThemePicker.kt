package com.ping.sms.ui.settings

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ping.sms.data.settings.ThemeMode
import com.ping.sms.theme.PingMotion
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.icons.LucideIcon
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.PingIcon

/** Fixed preview colours (ThemePicker.tsx lines 11-14): the Light card always looks light, the Dark card always dark. */
private class MockColors(val bg: Color, val bar: Color, val card: Color, val line: Color, val text: Color, val accent: Color)

private val LightMock = MockColors(Color(0xFFF8FAFD), Color(0xFFE0E2EC), Color(0xFFD3E3FD), Color(0xFFC4C7C5), Color(0xFF1F1F1F), Color(0xFF0B57D0))
private val DarkMock = MockColors(Color(0xFF111318), Color(0xFF2D3139), Color(0xFF004A77), Color(0xFF444746), Color(0xFFE2E2E2), Color(0xFFA8C7FA))

/** A tiny inbox: search bar, "Latest" card and a few rows. Fills its parent. */
@Composable
private fun Mock(dark: Boolean, rows: Int = 2, modifier: Modifier = Modifier) {
    val c = if (dark) DarkMock else LightMock
    Column(modifier.fillMaxSize().background(c.bg).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape).background(c.bar))
        Row(
            Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(12.dp)).background(c.card).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(c.accent))
            Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(c.text.copy(alpha = 0.7f)))
        }
        repeat(rows) { i ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(c.line))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.fillMaxWidth(if (i % 2 == 1) 0.55f else 0.75f).height(6.dp).clip(CircleShape).background(c.text.copy(alpha = 0.55f)))
                    Box(Modifier.fillMaxWidth(0.5f).height(4.dp).clip(CircleShape).background(c.line))
                }
            }
        }
    }
}

/** `clip-path: polygon(58% 0, 100% 0, 100% 100%, 38% 100%)` */
private val DarkWedge = GenericShape { size, _ ->
    moveTo(size.width * 0.58f, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height); lineTo(size.width * 0.38f, size.height); close()
}

private val Options: List<Triple<ThemeMode, String, LucideIcon>> = listOf(
    Triple(ThemeMode.SYSTEM, "System default", Lucide.Smartphone),
    Triple(ThemeMode.LIGHT, "Light", Lucide.Sun),
    Triple(ThemeMode.DARK, "Dark", Lucide.Moon),
)

/** System default / Light / Dark as preview cards, with a larger live preview underneath (`ThemePicker.tsx`). */
@Composable
fun ThemePicker(current: ThemeMode, resolvedDark: Boolean, onSelect: (ThemeMode) -> Unit, modifier: Modifier = Modifier) {
    val c = PingTheme.colors
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Options.forEach { (mode, label, icon) ->
                val selected = current == mode
                val shape = RoundedCornerShape(24.dp)
                val border = if (selected) c.accent else c.cardLine
                val bg = if (selected) (if (c.isDark) c.slots.primaryDeep.copy(alpha = 0.40f) else c.slots.primaryContainer.copy(alpha = 0.60f)) else SettingsColors.card
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(shape).background(SettingsColors.card).background(bg).border(2.dp, border, shape)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(mode) }
                        .padding(6.dp),
                ) {
                    Column {
                        Box(Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(18.dp))) {
                            if (mode == ThemeMode.SYSTEM) {
                                Mock(false)
                                Box(Modifier.fillMaxSize().clip(DarkWedge)) { Mock(true) }
                            } else Mock(mode == ThemeMode.DARK)
                        }
                        Row(Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 2.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            PingIcon(icon, c.accent, 14.dp, Modifier.padding(top = 1.dp))
                            PingText(label, 11f, c.onSurface, weight = FontWeight.SemiBold, lineHeightSp = 13.75f)
                        }
                    }
                    // the check badge: scales in with the bouncy spring (it is simply shown or hidden here, scale 0 -> 1)
                    val scale = remember { Animatable(if (selected) 1f else 0f) }
                    LaunchedEffect(selected) { scale.animateTo(if (selected) 1f else 0f, PingMotion.bouncy()) }
                    if (scale.value > 0.001f) {
                        Box(
                            Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value }
                                .size(20.dp).clip(CircleShape).background(c.slots.primary.let { if (c.isDark) c.slots.primaryLight else it }),
                            contentAlignment = Alignment.Center,
                        ) { PingIcon(Lucide.Check, c.onAccent, 12.dp, strokeWidth = 3f) }
                    }
                }
            }
        }

        Column(Modifier.padding(top = 16.dp)) {
            PingText(
                "Live preview: ${if (resolvedDark) "Dark" else "Light"}${if (current == ThemeMode.SYSTEM) " (from your phone)" else ""}",
                12f, c.variant, weight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp),
            )
            val shape = RoundedCornerShape(24.dp)
            Box(Modifier.fillMaxWidth().height(144.dp).clip(shape).border(1.dp, c.cardLine, shape)) {
                Crossfade(resolvedDark, animationSpec = tween(250), label = "themePreview") { dark -> Mock(dark, rows = 3) }
            }
            if (current == ThemeMode.SYSTEM) {
                PingText(
                    "System default follows your phone and changes by itself when you switch your phone between light and dark.",
                    12f, c.variant, modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}
