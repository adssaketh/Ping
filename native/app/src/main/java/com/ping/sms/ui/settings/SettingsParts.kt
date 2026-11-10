package com.ping.sms.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ping.sms.theme.PingMotion
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.Shadows
import com.ping.sms.ui.components.cssShadow
import com.ping.sms.ui.components.pressScale
import com.ping.sms.ui.icons.LucideIcon
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.PingIcon

/** Settings colours that are not in `PingColors`: cards are `bg-white dark:bg-m3-d1` (the chat sheets use d2), chips `bg-m3-surface-hi dark:bg-m3-d3`. */
internal object SettingsColors {
    val card @Composable get() = PingTheme.colors.let { if (it.isDark) it.slots.d1 else Color.White }
    val chip @Composable get() = PingTheme.colors.let { if (it.isDark) it.slots.d3 else it.slots.surfaceHi }
    val danger @Composable get() = if (PingTheme.colors.isDark) Color(0xFFFFB4AB) else Color(0xFFBA1A1A)
    val dangerBg @Composable get() = if (PingTheme.colors.isDark) Color(0xFF450A0A).copy(alpha = 0.20f) else Color(0xFFFEF2F2)
    val okBg @Composable get() = if (PingTheme.colors.isDark) Color(0xFF064E3B).copy(alpha = 0.40f) else Color(0xFFD1FAE5)
    val okText @Composable get() = if (PingTheme.colors.isDark) Color(0xFF6EE7B7) else Color(0xFF065F46)
    val warnBg @Composable get() = if (PingTheme.colors.isDark) Color(0xFF78350F).copy(alpha = 0.40f) else Color(0xFFFEF3C7)
    val warnText @Composable get() = if (PingTheme.colors.isDark) Color(0xFFFCD34D) else Color(0xFF92400E)
    val ok get() = Color(0xFF10B981)
}

/** `bg-white dark:bg-m3-d1 rounded-3xl p-4 border border-m3-line dark:border-m3-d4 shadow-xs space-y-4` */
@Composable
internal fun SettingsCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = PingTheme.colors
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.fillMaxWidth().cssShadow(shape, Shadows.Xs).clip(shape).background(SettingsColors.card).border(1.dp, c.cardLine, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

/** Section title: icon 16 dp in the accent, 12 sp semibold uppercase with 0.05 em tracking, a line under it (`pb-2 border-b`). */
@Composable
internal fun SectionHeader(icon: LucideIcon, title: String) {
    val c = PingTheme.colors
    Column {
        Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PingIcon(icon, c.slots.primary, 16.dp)
            PingText(title.uppercase(), 12f, c.outline, weight = FontWeight.SemiBold, letterSpacingEm = 0.05f)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.cardLine))
    }
}

/** `w-11 h-6` track with a 20 dp knob; on = primary, off = `bg-m3-variant-dk dark:bg-m3-variant`; the knob slides 20 dp. */
@Composable
internal fun PingSwitch(checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val c = PingTheme.colors
    val track by animateColorAsState(
        if (checked) c.slots.primary else if (c.isDark) c.slots.variant else c.slots.variantDk,
        tween(PingMotion.ControlMs, easing = PingMotion.Emphasized), label = "switchTrack",
    )
    val knob by animateDpAsState(if (checked) 20.dp else 0.dp, tween(PingMotion.ControlMs, easing = PingMotion.Emphasized), label = "switchKnob")
    Box(
        modifier.size(44.dp, 24.dp).clip(CircleShape).background(track)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onChange(!checked) }
            .padding(2.dp),
    ) { Box(Modifier.offset(x = knob).size(20.dp).clip(CircleShape).background(Color.White)) }
}

/** Label and description on the left, a control on the right, no gap (the text box shrinks like a CSS flex child). */
@Composable
internal fun ToggleRow(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val c = PingTheme.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            PingText(title, 14f, c.strong, weight = FontWeight.Medium)
            PingText(description, 12f, c.outline)
        }
        PingSwitch(checked, onChange)
    }
}

/** A row that starts with a 1 dp line at 70 % and 8 dp of padding (`pt-2 border-t border-m3-line/70`). */
@Composable
internal fun DividedRow(content: @Composable () -> Unit) {
    val c = PingTheme.colors
    Box(
        Modifier.fillMaxWidth().drawBehind { drawRect(c.cardLine.copy(alpha = 0.70f), Offset.Zero, Size(size.width, 1.dp.toPx())) }
            .padding(top = 8.dp),
    ) { content() }
}

/** The pill row of `ChoiceChips`: `px-4 py-2.5 rounded-full text-xs font-semibold`, selected = tonal pill. */
@Composable
internal fun <T> ChoiceChips(value: T, options: List<Pair<T, String>>, onChange: (T) -> Unit, modifier: Modifier = Modifier, equalWidth: Boolean = false) {
    val c = PingTheme.colors
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (id, label) ->
            val selected = id == value
            val bg by animateColorAsState(if (selected) c.pill else SettingsColors.chip, tween(PingMotion.ControlMs, easing = PingMotion.Emphasized), label = "chip")
            val source = remember { MutableInteractionSource() }
            Box(
                Modifier.pressScale(source).clip(CircleShape).background(bg)
                    .clickable(interactionSource = source, indication = null) { onChange(id) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) { PingText(label, 12f, if (selected) c.onPill else c.variant, weight = FontWeight.SemiBold) }
        }
    }
}

/** Full-width tonal button of the profile / sync rows: `px-4 py-2 rounded-full text-xs font-semibold`. */
@Composable
internal fun PillButton(
    label: String,
    onClick: () -> Unit,
    background: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
    icon: LucideIcon? = null,
    enabled: Boolean = true,
    border: Color? = null,
    weight: FontWeight = FontWeight.SemiBold,
    hPad: Dp = 16.dp,
    vPad: Dp = 8.dp,
    textSize: Float = 12f,
) {
    val source = remember { MutableInteractionSource() }
    val shape = CircleShape
    Row(
        modifier.pressScale(source).clip(shape).background(background).then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = hPad, vertical = vPad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) PingIcon(icon, textColor, 14.dp)
        PingText(label, textSize, textColor, weight = weight)
    }
}

/** Slider for the glass transparency: `accent-m3-primary` track, a 20 dp thumb; [value] and range are in whole percent. */
@Composable
internal fun PingSlider(value: Int, min: Int, max: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = PingTheme.colors
    val track = if (c.isDark) c.slots.d5 else Color(0xFFE5E7EB)
    Box(
        modifier.fillMaxWidth().height(28.dp)
            .pointerInput(min, max) {
                detectTapGestures { p -> onChange((min + (p.x / size.width).coerceIn(0f, 1f) * (max - min)).toInt()) }
            }
            .pointerInput(min, max) {
                detectDragGestures { change, _ ->
                    change.consume()
                    onChange((min + (change.position.x / size.width).coerceIn(0f, 1f) * (max - min)).toInt())
                }
            },
    ) {
        Canvas(Modifier.fillMaxWidth().height(28.dp)) {
            val r = 10.dp.toPx()
            val usable = size.width - 2 * r
            val x = r + usable * ((value - min).toFloat() / (max - min)).coerceIn(0f, 1f)
            val cy = size.height / 2
            val h = 8.dp.toPx()
            drawRoundRect(track, Offset(0f, cy - h / 2), Size(size.width, h), CornerRadius(h / 2))
            drawRoundRect(c.slots.primary, Offset(0f, cy - h / 2), Size(x, h), CornerRadius(h / 2))
            drawCircle(c.slots.primary, r, Offset(x, cy))
        }
    }
}

/** Round profile picture: the photo, else the first letter of the name, else a person icon (`ProfileAvatar.tsx`). */
@Composable
internal fun ProfileAvatarView(photo: ImageBitmap?, name: String, size: Dp, modifier: Modifier = Modifier) {
    val c = PingTheme.colors
    val initial = name.trim().take(1).uppercase()
    Box(modifier.size(size).clip(CircleShape).background(c.pill), contentAlignment = Alignment.Center) {
        when {
            photo != null -> Image(photo, null, Modifier.size(size), contentScale = ContentScale.Crop)
            initial.isNotEmpty() -> PingText(initial, size.value * 0.42f, c.accent, weight = FontWeight.SemiBold, lineHeightSp = size.value * 0.42f * 1.5f)
            else -> PingIcon(Lucide.User, c.accent, (size.value * 0.52f).dp)
        }
    }
}

/** Privacy Policy / Logs / Open source rows: `rounded-[28px]` card, 44 dp tonal icon tile, title, description, chevron. */
@Composable
internal fun NavCard(icon: LucideIcon, title: String, description: String, onClick: () -> Unit, chevron: LucideIcon) {
    val c = PingTheme.colors
    val shape = RoundedCornerShape(28.dp)
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth().cssShadow(shape, Shadows.Xs).clip(shape).background(SettingsColors.card).border(1.dp, c.cardLine, shape)
            .clickable(interactionSource = source, indication = null, onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(16.dp)).background(c.pill), contentAlignment = Alignment.Center) { PingIcon(icon, c.accent, 20.dp) }
        Column(Modifier.weight(1f)) {
            PingText(title, 14f, c.strong, weight = FontWeight.SemiBold)
            PingText(description, 12f, c.outline, modifier = Modifier.padding(top = 2.dp))
        }
        PingIcon(chevron, c.outline, 20.dp)
    }
}

@Composable internal fun VSpace(h: Dp) = Spacer(Modifier.height(h))
@Composable internal fun HSpace(w: Dp) = Spacer(Modifier.width(w))
