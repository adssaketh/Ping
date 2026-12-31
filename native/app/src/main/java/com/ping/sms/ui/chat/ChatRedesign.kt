package com.ping.sms.ui.chat

import com.ping.sms.ui.icons.LineIcons
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.Image
import com.ping.sms.ui.motion.travels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.withLink
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ping.sms.theme.PingFonts
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.components.AvatarCircle
import com.ping.sms.ui.components.GlassConfig
import com.ping.sms.ui.components.pingGlass
import dev.chrisbanes.haze.HazeState
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.Shadows
import com.ping.sms.ui.components.cssShadow
import com.ping.sms.ui.components.pressScale
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.LucideIcon
import com.ping.sms.ui.icons.PingIcon
import com.ping.sms.ui.inbox.CategoryChip

/* ---------- Appendix E (chat redesign): view models on invented data. Wiring to repositories comes after approval. ---------- */

enum class MsgStatus { Sending, Sent, Delivered, Failed }

data class ChatMsgUi(
    val id: String,
    val text: String,
    val sent: Boolean,
    val timeText: String,
    val status: MsgStatus = MsgStatus.Delivered,
    val starred: Boolean = false,
    val otp: String? = null,
    val accountChip: String? = null,
    val accountClosed: Boolean = false,
    val first: Boolean = true,   // first bubble of its group
    val last: Boolean = true,    // last bubble of its group (shows the meta line)
    val metaOpen: Boolean = false, // tapped open (inner bubbles)
    val pressed: Boolean = false,
)

/** Error / amber tonal colours (the old code used the #BA1A1A family for errors). */
internal object Tone {
    fun errorFg(dark: Boolean) = if (dark) Color(0xFFFFB4AB) else Color(0xFFBA1A1A)
    fun errorBg(dark: Boolean) = if (dark) Color(0xFF3B1F1E) else Color(0xFFFDECEA)
    fun amberFg(dark: Boolean) = if (dark) Color(0xFFFFC857) else Color(0xFF8A5A00)
    fun amberBg(dark: Boolean) = if (dark) Color(0xFF3D3015) else Color(0xFFFFF1D6)
    val Star = Color(0xFFF5A524)
}

@Composable
internal fun RoundButton(icon: LucideIcon, size: Dp = 40.dp, tonal: Boolean = false, onClick: () -> Unit = {}, tint: Color? = null) {
    val c = PingTheme.colors
    RoundBox(size, tonal, onClick) { PingIcon(icon, tint ?: (if (tonal) c.onPill else c.onSurface), size = 22.dp) }
}

/** Same button with one of Taar's line icons. */
@Composable
internal fun RoundButton(icon: ImageVector, label: String, tonal: Boolean = false, onClick: () -> Unit) {
    val c = PingTheme.colors
    RoundBox(40.dp, tonal, onClick) {
        Image(icon, label, Modifier.size(22.dp), colorFilter = ColorFilter.tint(if (tonal) c.onPill else c.onSurface))
    }
}

@Composable
private fun RoundBox(size: Dp, tonal: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val c = PingTheme.colors
    val src = remember { MutableInteractionSource() }
    Box(
        Modifier.size(size).pressScale(src).clip(CircleShape).background(if (tonal) c.pill else Color.Transparent)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
internal fun TonalCircle(icon: LucideIcon, bg: Color, fg: Color, size: Dp = 36.dp, iconSize: Dp = 18.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) { PingIcon(icon, fg, size = iconSize) }
}

/* ---------- Header: floating pill (E3) ---------- */

@Composable
fun ChatHeaderPill(
    title: String, subtitle: String, initials: String, seed: String, showCall: Boolean,
    onBack: () -> Unit = {}, onDetails: () -> Unit = {}, onCall: () -> Unit = {}, onMore: () -> Unit = {},
    scrolled: Boolean = false, glass: GlassConfig? = null, hazeState: HazeState? = null,
    photo: androidx.compose.ui.graphics.ImageBitmap? = null, logo: androidx.compose.ui.graphics.ImageBitmap? = null,
    chatId: String = "", art: com.ping.sms.ui.components.CategoryArt? = null,
) {
    val c = PingTheme.colors
    val shape = CircleShape
    val bar = if (glass != null && hazeState != null) Modifier.pingGlass(hazeState, shape, glass)
    else Modifier.cssShadow(shape, if (scrolled) Shadows.Elevation2 else Shadows.Elevation1).clip(shape).background(c.bar)
    Row(
        Modifier.padding(12.dp).fillMaxWidth().height(64.dp).then(bar)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundButton(LineIcons.Back, "Back", onClick = onBack)
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(28.dp)).clickable(onClick = onDetails).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AvatarCircle(seed = seed, initials = initials, size = 40.dp, textSizeSp = 14f, shadow = false, photo = photo, logo = logo, modifier = Modifier.travels("avatar", chatId, inChat = true), art = art)
            Column(Modifier.weight(1f)) {
                PingText(title, 16f, c.strong, weight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.travels("name", chatId, inChat = true))
                PingText(subtitle, 12f, c.outline, maxLines = 1)
            }
        }
        if (showCall) { RoundButton(LineIcons.Phone, "Call", tonal = true, onClick = onCall); Box(Modifier.width(4.dp)) }
        RoundButton(LineIcons.More, "More options", onClick = onMore)
    }
}

/* ---------- Feed pieces ---------- */

@Composable
fun DayChip(text: String) {
    val c = PingTheme.colors
    Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.clip(CircleShape).background(c.bar).padding(horizontal = 12.dp, vertical = 5.dp)) {
            PingText(text, 11f, c.outline, weight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
fun ShowEarlierPill(count: Int, onClick: () -> Unit = {}) {
    val c = PingTheme.colors
    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.height(40.dp).clip(CircleShape).background(c.pill).clickable(onClick = onClick).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
            PingText("Show earlier messages ($count)", 13f, c.onPill, weight = FontWeight.Medium, maxLines = 1)
        }
    }
}

@Composable
fun ThreadStartBlock(title: String, address: String, initials: String, seed: String, chipLabel: String?, chipKind: String, summary: String, photo: androidx.compose.ui.graphics.ImageBitmap? = null, logo: androidx.compose.ui.graphics.ImageBitmap? = null) {
    val c = PingTheme.colors
    Column(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AvatarCircle(seed = seed, initials = initials, size = 72.dp, textSizeSp = 24f, weight = FontWeight.Bold, photo = photo, logo = logo)
        Box(Modifier.height(6.dp))
        PingText(title, 20f, c.strong, weight = FontWeight.SemiBold, maxLines = 1)
        PingText(address, 12f, c.outline, maxLines = 1)
        if (chipLabel != null) { Box(Modifier.height(2.dp)); CategoryChip(chipLabel, chipKind) }
        PingText(summary, 12f, c.outline, maxLines = 1)
    }
}

internal fun linkified(text: String, linkColor: Color, enabled: Boolean = true, onLink: ((String) -> Unit)? = null): AnnotatedString = buildAnnotatedString {
    if (!enabled) { append(text); return@buildAnnotatedString }
    for (part in com.ping.sms.domain.Linkify.split(text)) {
        val href = part.href
        if (href == null) append(part.text)
        else withLink(
            androidx.compose.ui.text.LinkAnnotation.Clickable(
                tag = href,
                styles = androidx.compose.ui.text.TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)),
            ) { onLink?.invoke(href) },
        ) { append(part.text) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageBubble(
    m: ChatMsgUi, maxBubbleWidth: Dp = 480.dp, onTap: () -> Unit = {}, onLong: () -> Unit = {}, onCopyOtp: () -> Unit = {}, otpCopied: Boolean = false,
    linksEnabled: Boolean = true, onLink: ((String) -> Unit)? = null,
    /** arrived after the chat was drawn: `ping-bubble-in`, 260 ms, rises 12 dp from scale .96 */
    fresh: Boolean = false,
) {
    val enter = remember { androidx.compose.animation.core.Animatable(if (fresh) 0f else 1f) }
    androidx.compose.runtime.LaunchedEffect(Unit) { if (fresh) enter.animateTo(1f, androidx.compose.animation.core.tween(com.ping.sms.theme.PingMotion.BubbleEnterMs, easing = com.ping.sms.theme.PingMotion.EmphasizedDecelerate)) }
    val press = remember { MutableInteractionSource() }
    val isPressed by press.collectIsPressedAsState()
    val ringAlpha by androidx.compose.animation.core.animateFloatAsState(if (isPressed || m.pressed) 1f else 0f, androidx.compose.animation.core.tween(120), label = "ring")
    val c = PingTheme.colors
    val dark = c.isDark
    val big = 22.dp; val small = 6.dp
    val tail = m.last || !m.first
    val shape = if (m.sent) RoundedCornerShape(topStart = big, topEnd = big, bottomEnd = if (tail) small else big, bottomStart = big)
    else RoundedCornerShape(topStart = big, topEnd = big, bottomEnd = big, bottomStart = if (tail) small else big)
    val bg = if (m.sent) c.accent else c.card
    val fg = if (m.sent) c.onAccent else c.onSurface
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    val cap = minOf(maxBubbleWidth, (maxWidth - 32.dp) * 0.82f)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(top = if (m.first) 10.dp else 2.dp)
            .graphicsLayer { alpha = enter.value; translationY = 12.dp.toPx() * (1f - enter.value); val sc = 0.96f + 0.04f * enter.value; scaleX = sc; scaleY = sc },
        horizontalAlignment = if (m.sent) Alignment.End else Alignment.Start,
    ) {
        // a constant 2 dp frame carries the press ring, so the bubble itself never changes size
        Box(
            Modifier.graphicsLayer { val sc = 1f - 0.02f * ringAlpha; scaleX = sc; scaleY = sc }
                .border(2.dp, c.accent.copy(alpha = 0.55f * ringAlpha), RoundedCornerShape(25.dp)).padding(2.dp),
        ) {
            Column(
                Modifier.widthIn(max = cap)
                    .clip(shape).background(bg)
                    .then(if (!m.sent) Modifier.border(BorderStroke(0.5.dp, c.cardLine), shape) else Modifier)
                    .combinedClickable(interactionSource = press, indication = null, onClick = onTap, onLongClick = onLong)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (m.accountChip != null) {
                    val chipBg = if (m.accountClosed) (if (dark) c.slots.d4 else Color(0xFFEAECEF)) else (if (dark) Color(0xFF022F2E) else Color(0xFFE6F6F3))
                    val chipFg = if (m.accountClosed) c.outline else (if (dark) Color(0xFF46ECD5) else Color(0xFF00786F))
                    Box(Modifier.clip(RoundedCornerShape(6.dp)).background(chipBg).padding(horizontal = 6.dp, vertical = 2.dp)) {
                        PingText(m.accountChip + if (m.accountClosed) " · closed" else "", 10f, chipFg, weight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                if (m.otp != null) OtpPanel(m.otp, m.sent, otpCopied, onCopyOtp)
                androidx.compose.foundation.text.BasicText(
                    linkified(m.text, if (m.sent) c.onAccent else c.accent, linksEnabled, onLink),
                    style = TextStyle(color = fg, fontSize = 15.sp, lineHeight = 22.sp, fontFamily = PingFonts.FullStack),
                )
            }
            if (m.starred) Box(
                Modifier.align(if (m.sent) Alignment.TopStart else Alignment.TopEnd).padding(horizontal = 2.dp).size(18.dp)
                    .clip(CircleShape).background(c.card).border(0.5.dp, c.cardLine, CircleShape),
                contentAlignment = Alignment.Center,
            ) { PingIcon(Lucide.Star, Tone.Star, size = 12.dp, filled = true) }
        }
        if (m.last || m.metaOpen) MetaLine(m)
    }
    }
}

@Composable
private fun MetaLine(m: ChatMsgUi) {
    val c = PingTheme.colors
    Row(Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        PingText(m.timeText, 11f, c.outline, maxLines = 1, tabularNums = true)
        if (m.sent) when (m.status) {
            MsgStatus.Sending -> PingIcon(Lucide.Clock, c.outline, size = 13.dp)
            MsgStatus.Sent -> PingIcon(Lucide.Check, c.outline, size = 14.dp)
            MsgStatus.Delivered -> PingIcon(Lucide.CheckCheck, c.accent, size = 14.dp)
            MsgStatus.Failed -> PingIcon(Lucide.AlertCircle, Tone.errorFg(c.isDark), size = 14.dp)
        }
    }
}

@Composable
private fun OtpPanel(code: String, sent: Boolean, copied: Boolean, onCopy: () -> Unit) {
    val c = PingTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (sent) c.onAccent.copy(alpha = 0.16f) else c.pill).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        PingText(code, 22f, if (sent) c.onAccent else c.onPill, weight = FontWeight.Bold, mono = true, letterSpacingEm = 0.18f, maxLines = 1)
        Box(Modifier.size(36.dp).clip(CircleShape).background(c.card).clickable(onClick = onCopy), contentAlignment = Alignment.Center) {
            PingIcon(if (copied) Lucide.Check else Lucide.Copy, c.accent, size = 18.dp)
        }
    }
}

@Composable
fun ScheduledCard(whenText: String, text: String, onDelete: () -> Unit = {}, onSendNow: () -> Unit = {}) {
    val c = PingTheme.colors
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(24.dp)).background(c.pill).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PingIcon(Lucide.Clock, c.onPill, size = 16.dp)
            PingText("Scheduled · $whenText", 12f, c.onPill, weight = FontWeight.SemiBold, maxLines = 1)
        }
        PingText(text, 15f, c.onPill, lineHeightSp = 22f)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.height(40.dp).clip(CircleShape).clickable(onClick = onDelete).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                PingText("Delete", 14f, Tone.errorFg(c.isDark), weight = FontWeight.SemiBold)
            }
            Box(Modifier.width(6.dp))
            Box(Modifier.height(40.dp).clip(CircleShape).background(c.accent).clickable(onClick = onSendNow).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                PingText("Send now", 14f, c.onAccent, weight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun SpamBanner(onNotSpam: () -> Unit = {}, onBlock: () -> Unit = {}, why: List<String> = emptyList()) {
    val c = PingTheme.colors
    val dark = c.isDark
    val showWhy = remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(28.dp)).background(Tone.errorBg(dark)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TonalCircle(Lucide.ShieldAlert, Tone.errorFg(dark).copy(alpha = 0.14f), Tone.errorFg(dark))
            Column {
                PingText("Suspected spam", 14f, Tone.errorFg(dark), weight = FontWeight.Bold)
                PingText("This looks like a scam or unwanted message.", 12f, Tone.errorFg(dark).copy(alpha = 0.85f))
            }
        }
        if (why.isNotEmpty()) {
            PingText(
                if (showWhy.value) "Hide reasons" else "Why was this flagged?", 13f, Tone.errorFg(dark), weight = FontWeight.SemiBold,
                modifier = Modifier.clickable { showWhy.value = !showWhy.value },
            )
            if (showWhy.value) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                why.forEach { PingText("\u2022 $it", 12f, Tone.errorFg(dark).copy(alpha = 0.9f)) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.height(40.dp).clip(CircleShape).border(1.dp, Tone.errorFg(dark).copy(alpha = 0.4f), CircleShape).clickable(onClick = onNotSpam).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                PingText("Not spam", 13f, Tone.errorFg(dark), weight = FontWeight.SemiBold)
            }
            Box(Modifier.height(40.dp).clip(CircleShape).background(Tone.errorFg(dark)).clickable(onClick = onBlock).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                PingText("Block number", 13f, if (dark) Color(0xFF3B1F1E) else Color.White, weight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun ToastPill(text: String) {
    val c = PingTheme.colors
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.cssShadow(CircleShape, Shadows.Elevation3).clip(CircleShape).background(if (c.isDark) c.slots.d5 else c.slots.onSurface).padding(horizontal = 18.dp, vertical = 11.dp)) {
            PingText(text, 13f, if (c.isDark) c.onSurface else Color.White, weight = FontWeight.Medium, maxLines = 1)
        }
    }
}

/* ---------- Quick replies + composer ---------- */

@Composable
fun QuickReplies(replies: List<String>, onPick: (String) -> Unit = {}) {
    val c = PingTheme.colors
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        replies.forEach { r ->
            Box(Modifier.height(36.dp).clip(CircleShape).background(c.pill).clickable { onPick(r) }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                PingText(r, 13f, c.onPill, weight = FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

@Composable
fun ComposerPill(
    text: String, placeholder: String, counter: String?, onTextChange: (String) -> Unit = {},
    onSchedule: () -> Unit = {}, onSend: () -> Unit = {}, glass: GlassConfig? = null, hazeState: HazeState? = null,
) {
    val c = PingTheme.colors
    val multi = text.length > 40
    val shape = RoundedCornerShape(if (multi) 24.dp else 28.dp)
    val canSend = text.isNotBlank()
    Row(
        Modifier.padding(horizontal = 12.dp, vertical = 12.dp).fillMaxWidth().heightIn(min = 56.dp)
            .then(if (glass != null && hazeState != null) Modifier.pingGlass(hazeState, shape, glass) else Modifier.cssShadow(shape, Shadows.Elevation2).clip(shape).background(c.bar))
            .padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundButton(Lucide.Clock, onClick = onSchedule, tint = c.variant)
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Box {
                if (text.isEmpty()) PingText(placeholder, 15f, c.outline, maxLines = 1)
                BasicTextField(
                    value = text, onValueChange = onTextChange, maxLines = 5, cursorBrush = SolidColor(c.accent),
                    textStyle = TextStyle(color = c.onSurface, fontSize = 15.sp, lineHeight = 22.sp, fontFamily = PingFonts.FullStack),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (counter != null && text.isNotEmpty()) PingText(counter, 11f, c.outline, mono = true, maxLines = 1)
        }
        val src = remember { MutableInteractionSource() }
        Box(
            Modifier.size(44.dp).pressScale(src, 0.9f).clip(CircleShape).background(if (canSend) c.accent else c.pill)
                .clickable(interactionSource = src, indication = null, enabled = canSend, onClick = onSend),
            contentAlignment = Alignment.Center,
        ) { PingIcon(Lucide.Send, if (canSend) c.onAccent else c.onSurface.copy(alpha = 0.4f), size = 20.dp, filled = true) }
    }
}

/* ---------- Overflow menu (E4) ---------- */

enum class MenuTone { Neutral, Danger, Amber }
data class MenuRow(val label: String, val icon: LucideIcon, val tone: MenuTone = MenuTone.Neutral, val pressed: Boolean = false)

@Composable
fun OverflowMenu(sections: List<List<MenuRow>>, onPick: (String) -> Unit = {}) {
    val c = PingTheme.colors
    val dark = c.isDark
    val shape = RoundedCornerShape(28.dp)
    Column(Modifier.width(280.dp).cssShadow(shape, Shadows.Elevation3).clip(shape).background(c.card).border(0.5.dp, c.cardLine, shape).padding(8.dp)) {
        sections.forEachIndexed { i, rows ->
            if (i > 0) Box(Modifier.fillMaxWidth().padding(vertical = 6.dp, horizontal = 8.dp).height(1.dp).background(c.cardLine))
            rows.forEach { r ->
                val (cb, cf) = when (r.tone) {
                    MenuTone.Neutral -> c.pill to c.onPill
                    MenuTone.Danger -> Tone.errorBg(dark) to Tone.errorFg(dark)
                    MenuTone.Amber -> Tone.amberBg(dark) to Tone.amberFg(dark)
                }
                Row(
                    Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(20.dp))
                        .background(if (r.pressed) c.pill.copy(alpha = 0.55f) else Color.Transparent)
                        .clickable { onPick(r.label) }.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TonalCircle(r.icon, cb, cf)
                    PingText(r.label, 15f, if (r.tone == MenuTone.Danger) Tone.errorFg(dark) else c.onSurface, weight = FontWeight.Medium, maxLines = 1)
                }
            }
        }
    }
}

/* ---------- Conversation details sheet content (E5) ---------- */

data class DetailsUi(
    val title: String, val address: String, val initials: String, val seed: String,
    val categoryLabel: String?, val categoryKind: String, val flags: List<String>,
    val total: String, val receivedSent: String, val first: String, val last: String,
    val sim: String? = null, val showCall: Boolean = false, val pinned: Boolean = false, val archived: Boolean = false, val blocked: Boolean = false,
)

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier) {
    val c = PingTheme.colors
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(if (c.isDark) c.slots.d3 else c.slots.surfaceHi).padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        PingText(label, 11f, c.outline, weight = FontWeight.SemiBold, maxLines = 1)
        PingText(value, 14f, c.strong, weight = FontWeight.SemiBold, lineHeightSp = 20f)
    }
}

@Composable
private fun QuickAction(icon: LucideIcon, label: String, modifier: Modifier, tone: MenuTone = MenuTone.Neutral, onClick: () -> Unit = {}) {
    val c = PingTheme.colors
    val (cb, cf) = when (tone) { MenuTone.Neutral -> c.pill to c.onPill; MenuTone.Danger -> Tone.errorBg(c.isDark) to Tone.errorFg(c.isDark); MenuTone.Amber -> Tone.amberBg(c.isDark) to Tone.amberFg(c.isDark) }
    Column(modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TonalCircle(icon, cb, cf, size = 52.dp, iconSize = 22.dp)
        PingText(label, 11f, c.variant, weight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun ConversationDetailsContent(d: DetailsUi, photo: androidx.compose.ui.graphics.ImageBitmap? = null, logo: androidx.compose.ui.graphics.ImageBitmap? = null, onDone: () -> Unit = {}, onCall: () -> Unit = {}, onPin: () -> Unit = {}, onArchive: () -> Unit = {}, onBlock: () -> Unit = {}) {
    val c = PingTheme.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.padding(top = 10.dp, bottom = 14.dp).width(36.dp).height(4.dp).clip(CircleShape).background(c.outline.copy(alpha = 0.4f)))
        AvatarCircle(seed = d.seed, initials = d.initials, size = 80.dp, textSizeSp = 28f, weight = FontWeight.Bold, photo = photo, logo = logo)
        Box(Modifier.height(10.dp))
        PingText(d.title, 22f, c.strong, weight = FontWeight.Bold, maxLines = 1)
        PingText(d.address, 13f, c.outline, maxLines = 1)
        Box(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (d.categoryLabel != null) CategoryChip(d.categoryLabel, d.categoryKind)
            d.flags.forEach { f ->
                Box(Modifier.clip(RoundedCornerShape(4.dp)).background(c.pill).padding(horizontal = 6.dp, vertical = 0.8.dp)) { PingText(f, 10f, c.onPill, weight = FontWeight.Medium, maxLines = 1) }
            }
        }
        Box(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("Messages", d.total, Modifier.weight(1f)); StatTile("Received / Sent", d.receivedSent, Modifier.weight(1f))
        }
        Box(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("First message", d.first, Modifier.weight(1f)); StatTile("Last message", d.last, Modifier.weight(1f))
        }
        if (d.sim != null) {
            Box(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (c.isDark) c.slots.d3 else c.slots.surfaceHi).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PingIcon(Lucide.Smartphone, c.variant, size = 18.dp)
                PingText(d.sim, 14f, c.strong, weight = FontWeight.SemiBold)
            }
        }
        Box(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            if (d.showCall) QuickAction(Lucide.Phone, "Call", Modifier, onClick = onCall)
            QuickAction(if (d.pinned) Lucide.PinOff else Lucide.Pin, if (d.pinned) "Unpin" else "Pin", Modifier, onClick = onPin)
            QuickAction(if (d.archived) Lucide.ArchiveRestore else Lucide.Archive, if (d.archived) "Unarchive" else "Archive", Modifier, onClick = onArchive)
            QuickAction(Lucide.Ban, if (d.blocked) "Unblock" else "Block", Modifier, MenuTone.Amber, onBlock)
        }
        Box(Modifier.height(20.dp))
        Box(Modifier.fillMaxWidth().height(52.dp).clip(CircleShape).background(c.accent).clickable(onClick = onDone), contentAlignment = Alignment.Center) {
            PingText("Done", 16f, c.onAccent, weight = FontWeight.SemiBold)
        }
        Box(Modifier.height(12.dp))
    }
}
