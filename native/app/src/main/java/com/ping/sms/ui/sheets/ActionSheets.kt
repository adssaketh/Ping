package com.ping.sms.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.chat.Tone
import com.ping.sms.ui.chat.TonalCircle
import com.ping.sms.ui.components.AvatarCircle
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.pressScale
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.LucideIcon

/**
 * The sheets that open from a long-press (Appendix E7: the same language as the redesigned chat menu: 52 dp rows, a 36 dp tonal
 * circle per icon, red / amber tonal for risky actions). Labels, order and conditions are those of ConversationActionSheet.tsx
 * and MessageActionSheet.tsx. The rules below are pure (no Android types), so they are unit-tested.
 */
enum class SheetTone { Neutral, Danger, Amber }

data class SheetAction(val key: String, val label: String, val icon: LucideIcon, val tone: SheetTone = SheetTone.Neutral, val starred: Boolean = false)

/** What the conversation sheet needs to know, already reduced to plain values. */
data class ConversationSheetState(
    val hasUnread: Boolean,
    val pinned: Boolean,
    val archived: Boolean,
    val blocked: Boolean,
    val spam: Boolean,
    val otp: String?,
    val hasLastMessage: Boolean,
    /** phone-number thread whose number is not in the contacts */
    val canAddContact: Boolean,
    /** the business key of a sender with a name (not a phone number), null for people */
    val businessKey: String?,
    val hasPicture: Boolean,
    /** "otp" / "message" while its button shows "Copied" */
    val copied: String? = null,
)

object ConversationSheetRules {
    /** The rows in the old order. "Delete conversation" is NOT in this list: it always comes last, with its own confirm step. */
    fun actions(s: ConversationSheetState): List<SheetAction> = buildList {
        if (s.otp != null) add(SheetAction("otp", if (s.copied == "otp") "Copied" else "Copy OTP ${s.otp}", if (s.copied == "otp") Lucide.Check else Lucide.KeyRound))
        if (s.hasLastMessage) add(SheetAction("copy", if (s.copied == "message") "Copied" else "Copy last message", if (s.copied == "message") Lucide.Check else Lucide.Copy))
        add(SheetAction("read", if (s.hasUnread) "Mark as read" else "Mark as unread", if (s.hasUnread) Lucide.CheckCheck else Lucide.Mail))
        add(SheetAction("pin", if (s.pinned) "Unpin" else "Pin to top", if (s.pinned) Lucide.PinOff else Lucide.Pin))
        add(SheetAction("archive", if (s.archived) "Unarchive" else "Archive", if (s.archived) Lucide.ArchiveRestore else Lucide.Archive))
        if (s.canAddContact) add(SheetAction("add-contact", "Add to contacts", Lucide.UserPlus))
        if (s.businessKey != null) {
            add(SheetAction("business-photo", if (s.hasPicture) "Change business picture" else "Add business picture", Lucide.Camera))
            if (s.hasPicture) add(SheetAction("business-photo-remove", "Remove business picture", Lucide.Trash2))
        }
        add(SheetAction("spam", if (s.spam) "Not spam" else "Report spam", Lucide.ShieldAlert, SheetTone.Danger))
        add(SheetAction("block", if (s.blocked) "Unblock number" else "Block number", Lucide.Ban, SheetTone.Amber))
    }

    val Delete = SheetAction("delete", "Delete conversation", Lucide.Trash2, SheetTone.Danger)
}

data class MessageSheetState(val mine: Boolean, val starred: Boolean, val otp: String?)

object MessageSheetRules {
    /** Old order: Copy OTP, Copy text, Add to Paddhu Pusthakam (received only), Star, Message details; Delete comes last. */
    fun actions(s: MessageSheetState): List<SheetAction> = buildList {
        if (s.otp != null) add(SheetAction("otp", "Copy OTP ${s.otp}", Lucide.KeyRound))
        add(SheetAction("copy", "Copy text", Lucide.Copy))
        if (!s.mine) add(SheetAction("paddhu", "Add to Paddhu Pusthakam", Lucide.Wallet))
        add(SheetAction("star", if (s.starred) "Remove star" else "Star message", Lucide.Star, starred = s.starred))
        add(SheetAction("details", "Message details", Lucide.Info))
    }

    val Delete = SheetAction("delete", "Delete message", Lucide.Trash2, SheetTone.Danger)

    /** The detail lines (label, value) shown under "Message details". */
    fun detailLines(mine: Boolean, whenText: String, chars: Int, parts: Int, gsm: Boolean, status: String): List<Pair<String, String>> = buildList {
        add((if (mine) "Sent" else "Received") to whenText)
        add("Characters" to chars.toString())
        add("SMS parts" to "$parts (${if (gsm) "standard" else "unicode"})")
        if (mine) add("Status" to status.replaceFirstChar { it.uppercase() })
    }
}

/* ---------------------------------------------------------------- composables */

@Composable
fun SheetActionRow(a: SheetAction, onClick: () -> Unit) {
    val c = PingTheme.colors
    val dark = c.isDark
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val (cb, cf) = when (a.tone) {
        SheetTone.Neutral -> c.pill to c.onPill
        SheetTone.Danger -> Tone.errorBg(dark) to Tone.errorFg(dark)
        SheetTone.Amber -> Tone.amberBg(dark) to Tone.amberFg(dark)
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(52.dp).clip(RoundedCornerShape(20.dp))
            .background(if (pressed) c.pill.copy(alpha = 0.55f) else Color.Transparent)
            .clickable(interactionSource = src, indication = null, onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TonalCircle(a.icon, if (a.starred) Tone.amberBg(dark) else cb, if (a.starred) Tone.Star else cf)
        PingText(a.label, 15f, if (a.tone == SheetTone.Danger) Tone.errorFg(dark) else c.onSurface, weight = FontWeight.Medium, maxLines = 1)
    }
}

/** The thin divider between the actions and the delete row. */
@Composable
fun SheetDivider() {
    Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().height(1.dp).background(PingTheme.colors.cardLine))
}

/** The quoted text box at the top of a sheet (old: `rounded-2xl bg-m3-surface-hi` text-xs, clamped). */
@Composable
fun SheetQuote(text: String, maxLines: Int, modifier: Modifier = Modifier) {
    val c = PingTheme.colors
    Box(modifier.padding(horizontal = 20.dp).padding(bottom = 8.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (c.isDark) c.slots.d3 else c.slots.surfaceHi).padding(horizontal = 14.dp, vertical = 12.dp)) {
        PingText(text, 13f, c.variant, maxLines = maxLines)
    }
}

/** "Delete this …?" confirm card with Cancel / Delete (old: red-50 box, error colours). */
@Composable
fun SheetConfirmDelete(title: String, body: String?, onCancel: () -> Unit, onConfirm: () -> Unit) {
    val c = PingTheme.colors
    val dark = c.isDark
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Tone.errorBg(dark)).padding(16.dp)) {
        PingText(title, 15f, Tone.errorFg(dark), weight = FontWeight.SemiBold)
        if (body != null) PingText(body, 13f, c.variant, modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ConfirmButton("Cancel", Modifier.weight(1f), if (dark) c.slots.d3 else Color.White, c.variant, onCancel)
            ConfirmButton("Delete", Modifier.weight(1f), Tone.errorFg(dark), if (dark) Color(0xFF3B1F1E) else Color.White, onConfirm)
        }
    }
}

@Composable
private fun ConfirmButton(label: String, modifier: Modifier, bg: Color, fg: Color, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Box(modifier.height(44.dp).pressScale(src).clip(CircleShape).background(bg).clickable(interactionSource = src, indication = null, onClick = onClick), contentAlignment = Alignment.Center) {
        PingText(label, 14f, fg, weight = FontWeight.SemiBold)
    }
}

/** Everything the inbox long-press sheet draws. */
data class ConversationSheetUi(
    val title: String,
    val address: String?,
    val initials: String,
    val seed: String,
    val photo: ImageBitmap?,
    val lastText: String?,
    val logo: ImageBitmap? = null,
    /** the conversation's tab key now (personal | transactions | services | promotions), "" = unknown */
    val category: String = "",
)

/** The names the tabs show under. */
object TabNames {
    fun of(c: com.ping.sms.domain.SmsCategory): String = when (c) {
        com.ping.sms.domain.SmsCategory.PERSONAL -> "Personal"
        com.ping.sms.domain.SmsCategory.TRANSACTIONS -> "Transactions"
        com.ping.sms.domain.SmsCategory.SERVICES -> "Services"
        com.ping.sms.domain.SmsCategory.PROMOTIONS -> "Promotions"
    }
}

@Composable
fun ConversationSheetContent(
    ui: ConversationSheetUi,
    state: ConversationSheetState,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = PingTheme.colors
    var confirm by remember(ui.seed) { mutableStateOf(false) }
    var picking by remember(ui.seed) { mutableStateOf(false) }
    Column(modifier.padding(top = 14.dp)) {
        // drag handle
        Box(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 10.dp).height(5.dp).fillMaxWidth(0.12f).clip(CircleShape).background(c.cardLine))
        Row(Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            AvatarCircle(ui.seed, ui.initials, size = 48.dp, photo = ui.photo, logo = ui.logo)
            Column(Modifier.weight(1f)) {
                PingText(ui.title, 16f, c.strong, weight = FontWeight.SemiBold, maxLines = 1)
                if (!ui.address.isNullOrEmpty() && ui.address != ui.title) PingText(ui.address, 12f, c.outline, maxLines = 1)
            }
        }
        if (!ui.lastText.isNullOrEmpty()) SheetQuote(ui.lastText, 3)
        if (confirm) {
            SheetConfirmDelete(
                "Delete this conversation?",
                "All its messages are removed. When Ping is your default SMS app they are also removed from your phone.",
                onCancel = { confirm = false }, onConfirm = { onAction("delete") },
            )
        } else if (picking) {
            PingText("Move to tab. Messages from this sender will go there from now on.", 12f, c.outline, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            com.ping.sms.domain.SmsCategory.entries.forEach { cat ->
                val here = cat.key == ui.category
                SheetActionRow(SheetAction("move:${cat.key}", TabNames.of(cat), if (here) Lucide.Check else Lucide.Tag)) { onAction("move:${cat.key}") }
            }
            SheetActionRow(SheetAction("move:auto", "Let Ping decide", Lucide.RotateCcw)) { onAction("move:auto") }
            SheetDivider()
            SheetActionRow(SheetAction("back", "Back", Lucide.ArrowLeft)) { picking = false }
        } else {
            ConversationSheetRules.actions(state).forEach { a -> SheetActionRow(a) { onAction(a.key) } }
            SheetActionRow(SheetAction("move", "Move to tab", Lucide.Tag)) { picking = true }
            SheetDivider()
            SheetActionRow(ConversationSheetRules.Delete) { confirm = true }
        }
    }
}

@Composable
fun MessageSheetContent(
    text: String,
    state: MessageSheetState,
    details: List<Pair<String, String>>,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = PingTheme.colors
    var confirm by remember(text) { mutableStateOf(false) }
    var showDetails by remember(text) { mutableStateOf(false) }
    Column(modifier.padding(top = 14.dp)) {
        Box(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp).height(5.dp).fillMaxWidth(0.12f).clip(CircleShape).background(c.cardLine))
        SheetQuote(text, 4, Modifier.padding(bottom = 4.dp))
        if (confirm) {
            SheetConfirmDelete("Delete this message?", null, onCancel = { confirm = false }, onConfirm = { onAction("delete") })
        } else {
            MessageSheetRules.actions(state).forEach { a ->
                SheetActionRow(a) { if (a.key == "details") showDetails = !showDetails else onAction(a.key) }
                if (a.key == "details" && showDetails) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (c.isDark) c.slots.d3 else c.slots.surfaceHi).padding(horizontal = 16.dp, vertical = 8.dp)) {
                        details.forEach { (k, v) ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                PingText(k, 13f, c.outline)
                                PingText(v, 13f, c.onSurface, weight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
            SheetDivider()
            SheetActionRow(MessageSheetRules.Delete) { confirm = true }
        }
    }
}
