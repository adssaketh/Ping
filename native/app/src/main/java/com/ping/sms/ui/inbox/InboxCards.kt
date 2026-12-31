package com.ping.sms.ui.inbox

import com.ping.sms.ui.components.CategoryArt
import com.ping.sms.ui.components.OtpChip
import com.ping.sms.ui.motion.travels
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.components.AvatarCircle
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.Shadows
import com.ping.sms.ui.components.cssShadow
import com.ping.sms.ui.components.rowPressScale
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.PingIcon
import com.ping.sms.util.AvatarColors

/** Tailwind v4 palette values (OKLCH in theme.css) converted to sRGB; used by the category chips. */
private object ChipPalette {
    class Pair(val lightBg: Color, val lightText: Color, val darkBg: Color, val darkText: Color)
    private fun c(argb: Long) = Color(argb)
    val Teal = Pair(c(0xFFF0FDFA), c(0xFF00786F), c(0xFF022F2E).copy(alpha = 0.4f), c(0xFF46ECD5))
    val Pink = Pair(c(0xFFFDF2F8), c(0xFFC6005C), c(0xFF510424).copy(alpha = 0.4f), c(0xFFFDA5D5))
    val Sky = Pair(c(0xFFF0F9FF), c(0xFF0069A8), c(0xFF052F4A).copy(alpha = 0.4f), c(0xFF74D4FF))
    val Red = Pair(c(0xFFFEF2F2), c(0xFFC10007), c(0xFF460809).copy(alpha = 0.4f), c(0xFFFFA2A2))
}

/** The small rounded label next to a sender: `text-[10px] px-1.5 py-0.2 rounded font-medium`. */
@Composable
fun CategoryChip(label: String, kind: String) {
    val dark = PingTheme.colors.isDark
    val p = when (kind) {
        "transactions" -> ChipPalette.Teal
        "promotions" -> ChipPalette.Pink
        "services" -> ChipPalette.Sky
        else -> ChipPalette.Red // spam
    }
    Box(Modifier.clip(RoundedCornerShape(4.dp)).background(if (dark) p.darkBg else p.lightBg).padding(horizontal = 6.dp, vertical = 0.8.dp)) {
        PingText(label, 10f, if (dark) p.darkText else p.lightText, weight = FontWeight.Medium, maxLines = 1)
    }
}

/** `CATEGORY_LABEL` of LatestMessageCard.tsx: the wording in the card's detail line. */
fun categoryLabel(category: String): String? = when (category) {
    "personal" -> "Personal"
    "transactions" -> "Bank / Alert"
    "services" -> "Service"
    "promotions" -> "Promo"
    else -> null
}

/** What a row shows: everything it needs, nothing it does not (so a row only recomposes when its own data changes). */
data class RowModel(
    val conv: InboxConv,
    val timeText: String,
    val initials: String,
    val isSpam: Boolean = false,
    val isSelected: Boolean = false,
    val otp: String? = null,
    val otpExpired: Boolean = false,
)

/** Where a row sits in its date card. [header] is set on the first row. */
data class CardSlice(val header: String?, val last: Boolean)

/** One conversation row (ConversationRow in ConversationList.tsx), without the hover buttons (no hover on a phone). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConversationRow(
    model: RowModel, photo: ImageBitmap?, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier, logo: ImageBitmap? = null,
    inCard: Boolean = false, otpCopied: Boolean = false, onCopyOtp: () -> Unit = {},
) {
    val c = PingTheme.colors
    val dark = c.isDark
    val conv = model.conv
    val unread = conv.unread > 0
    val shape = if (inCard) RoundedCornerShape(0.dp) else RoundedCornerShape(28.dp)
    val source = remember { MutableInteractionSource() }
    val bg = when {
        model.isSelected -> (if (dark) c.slots.primaryDeep.copy(alpha = 0.4f) else c.slots.primaryContainer.copy(alpha = 0.6f))
        unread && !inCard -> (if (dark) c.slots.d1 else Color.White)
        else -> Color.Transparent
    }
    Row(
        modifier = modifier
            .then(if (inCard) Modifier else Modifier.padding(start = 8.dp, end = 8.dp, bottom = 2.dp)) // mx-2, and space-y-0.5 between rows
            .rowPressScale(source)
            .then(if (unread && !model.isSelected && !inCard) Modifier.cssShadow(shape, Shadows.Xs) else Modifier)
            .clip(shape)
            .background(bg)
            .combinedClickable(interactionSource = source, indication = null, onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 14.dp), // px-4 py-3.5
        horizontalArrangement = Arrangement.spacedBy(14.dp), // gap-3.5
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            AvatarCircle(
                seed = conv.name.ifEmpty { conv.phone }, initials = model.initials, photo = photo, logo = logo,
                modifier = Modifier.travels("avatar", conv.id, inChat = false),
                art = CategoryArt.of(conv.category, conv.name, conv.lastText, model.otp != null),
            )
            if (conv.isPinned) {
                Box(
                    Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp)
                        .cssShadow(CircleShape, Shadows.Xs)
                        .size(20.dp).clip(CircleShape)
                        .background(if (dark) c.slots.d2 else Color.White)
                        .border(1.dp, c.cardLine, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { PingIcon(Lucide.Pin, c.accent, size = 10.dp, filled = true) }
            }
        }
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    PingText(
                        conv.name, 14f, if (unread) c.strong else c.onSurface,
                        weight = if (unread) FontWeight.Bold else FontWeight.Medium, maxLines = 1, modifier = Modifier.weight(1f, fill = false).travels("name", conv.id, inChat = false),
                    )
                    when (conv.category) {
                        "transactions" -> CategoryChip("Bank / Alert", "transactions")
                        "promotions" -> CategoryChip("Promo", "promotions")
                        "services" -> CategoryChip("Service", "services")
                    }
                    if (model.isSpam) CategoryChip("Spam", "spam")
                }
                PingText(
                    model.timeText, 11f, if (unread) c.accent else c.outline,
                    weight = if (unread) FontWeight.Bold else FontWeight.Normal, maxLines = 1, tabularNums = true,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PingText(
                    InboxRules.preview(conv.lastText), 12f,
                    if (unread) c.onSurface else (if (dark) Color(0xFF9EA2A8) else c.variant),
                    weight = if (unread) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, modifier = Modifier.weight(1f),
                )
                if (model.otp != null) OtpChip(model.otp, otpCopied, model.otpExpired, onCopyOtp)
                if (unread) Box(Modifier.size(10.dp).clip(CircleShape).background(c.accent))
            }
        }
    }
}

/** What the "Latest" card shows. */
data class LatestModel(
    val conv: InboxConv,
    val text: String,
    val fullDateTime: String,
    val initials: String,
    val otp: String?,
)

/** The big card for the newest message (LatestMessageCard.tsx). The entrance spring and press handling come with the list. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LatestMessageCard(
    model: LatestModel,
    photo: ImageBitmap?,
    copied: String?,
    onCopy: (kind: String) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    logo: ImageBitmap? = null,
) {
    val c = PingTheme.colors
    val dark = c.isDark
    val conv = model.conv
    val shape = RoundedCornerShape(32.dp)
    val source = remember { MutableInteractionSource() }
    val showNumber = conv.phone.isNotEmpty() && conv.phone != conv.name
    Column(
        modifier
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp) // mx-4 mb-3
            .rowPressScale(source)
            .cssShadow(shape, Shadows.Sm)
            .clip(shape)
            // A CSS box-shadow is never painted inside its box; Compose's drop shadow is, and would show through the translucent
            // fill. The opaque screen colour underneath hides it (the card only ever sits on the screen background).
            .background(c.screen)
            .background(if (dark) c.slots.primaryDeep.copy(alpha = 0.4f) else c.slots.primaryContainer.copy(alpha = 0.7f))
            .border(1.dp, c.slots.primary.copy(alpha = 0.15f), shape)
            .combinedClickable(interactionSource = source, indication = null, onClick = onClick, onLongClick = onLongClick)
            .padding(20.dp), // p-5
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            AvatarCircle(
                seed = conv.name.ifEmpty { conv.phone }, initials = model.initials, size = 56.dp, textSizeSp = 16f, weight = FontWeight.Bold, photo = photo, logo = logo,
                modifier = Modifier.travels("avatar", conv.id, inChat = false),
                art = CategoryArt.of(conv.category, conv.name, model.text, model.otp != null),
            )
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    PingText(conv.name, 16f, c.strong, weight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f, fill = false).travels("name", conv.id, inChat = false))
                    if (conv.unread > 0) Box(Modifier.size(10.dp).clip(CircleShape).background(c.accent))
                }
                if (showNumber) PingText(conv.phone, 11f, c.variant, mono = true, maxLines = 1)
            }
            Box(Modifier.clip(CircleShape).background(c.accent).padding(horizontal = 10.dp, vertical = 4.dp)) {
                PingText("LATEST", 10f, c.onAccent, weight = FontWeight.Bold, letterSpacingEm = 0.05f)
            }
        }
        FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PingText(model.fullDateTime, 11f, c.variant)
            categoryLabel(conv.category)?.let { PingText("\u00B7 $it", 11f, c.variant) }
            PingText("\u00B7 ${model.text.length} characters", 11f, c.variant)
        }
        PingText(model.text, 15f, c.onSurface, lineHeightSp = 15f * 1.625f, maxLines = 6, modifier = Modifier.padding(top = 12.dp).fillMaxWidth())
        if (model.otp != null) {
            Column(
                Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background((if (dark) c.slots.d1 else Color.White).copy(alpha = 0.8f)).padding(16.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    PingIcon(Lucide.KeyRound, c.variant, size = 14.dp)
                    PingText("ONE-TIME CODE", 11f, c.variant, weight = FontWeight.SemiBold, letterSpacingEm = 0.05f)
                }
                PingText(model.otp, 30f, c.accent, weight = FontWeight.Bold, mono = true, letterSpacingEm = 0.22f, modifier = Modifier.padding(top = 4.dp))
                FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CopyButton("otp", if (copied == "otp") "Copied" else "Copy OTP", if (copied == "otp") Lucide.Check else Lucide.Copy, true, onCopy)
                    CopyButton("message", if (copied == "message") "Copied" else "Copy message", if (copied == "message") Lucide.Check else Lucide.MessageSquareText, false, onCopy)
                }
            }
        }
    }
}

@Composable
private fun CopyButton(kind: String, label: String, icon: com.ping.sms.ui.icons.LucideIcon, filled: Boolean, onCopy: (String) -> Unit) {
    val c = PingTheme.colors
    val source = remember { MutableInteractionSource() }
    val bg = if (filled) c.accent else c.pill
    val fg = if (filled) c.onAccent else c.onPill
    Row(
        Modifier.rowPressScale(source).clip(CircleShape).background(bg)
            .combinedClickable(interactionSource = source, indication = null, onClick = { onCopy(kind) })
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        PingIcon(icon, fg, size = 16.dp)
        PingText(label, 12f, fg, weight = FontWeight.SemiBold)
    }
}

/** "PINNED" / "CONVERSATIONS" labels: `px-6 py-1 text-[11px] font-semibold uppercase tracking-wider text-m3-outline`. */
@Composable
fun SectionLabel(text: String, pinIcon: Boolean = false) {
    val c = PingTheme.colors
    Row(Modifier.padding(horizontal = 24.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (pinIcon) PingIcon(Lucide.Pin, c.accent, size = 12.dp, filled = true)
        PingText(text.uppercase(), 11f, c.outline, weight = FontWeight.SemiBold, letterSpacingEm = 0.05f)
    }
}
