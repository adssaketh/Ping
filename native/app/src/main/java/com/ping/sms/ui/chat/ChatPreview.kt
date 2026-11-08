package com.ping.sms.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import com.ping.sms.ui.components.EdgeBlurStrip
import com.ping.sms.ui.components.EdgeConfig
import com.ping.sms.ui.components.EdgeEffectMode
import com.ping.sms.ui.components.GlassConfig
import com.ping.sms.ui.components.edgeMask
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.icons.Lucide

/** Invented data only (no real senders, numbers or texts). Used by the in-app preview and the JVM render test. */
object ChatSamples {
    val personal = listOf<Any>(
        "Yesterday",
        ChatMsgUi("1", "Are we still on for dinner on Saturday?", false, "6:41 pm", first = true, last = false),
        ChatMsgUi("2", "I can book a table for 8 pm", false, "6:41 pm", first = false, last = true),
        ChatMsgUi("3", "Yes! 8 pm works. Book it please", true, "6:44 pm", MsgStatus.Delivered, first = true, last = true),
        "Today",
        ChatMsgUi("4", "Booked. Here is the map: https://maps.example/table-8", false, "9:02 am", starred = true, first = true, last = true),
        ChatMsgUi("5", "Perfect, see you there", true, "9:05 am", MsgStatus.Sent, first = true, last = false),
        ChatMsgUi("6", "I will be about ten minutes late", true, "9:06 am", MsgStatus.Sending, first = false, last = true, pressed = true),
    )
    val business = listOf<Any>(
        "Sat, 7 Nov",
        ChatMsgUi("1", "INR 50.00 debited A/c no. XX0000 07-11-26, 07:52:58 UPI/P2M/000000000000/Demo tiffins. Not you? SMS BLOCKUPI to 000000000", false, "7:52 am", accountChip = "DEMO ••0000", first = true, last = true),
        ChatMsgUi("2", "Your demo login code is below. Do not share it with anyone.", false, "12:10 pm", otp = "482 915", first = true, last = true),
    )
}

@Composable
private fun Feed(items: List<Any>, thread: Boolean, days: Boolean = true) {
    Column {
        if (thread) ThreadStartBlock("AX-DEMOBK-S", "AX-DEMOBK-S", "AX", "AX-DEMOBK-S", "Bank / Alert", "transactions", "2 messages · since 7 Nov 2026")
        else ShowEarlierPill(12)
        items.forEach { if (it is String) { if (days) DayChip(it) } else MessageBubble(it as ChatMsgUi, otpCopied = (it as ChatMsgUi).otp != null && false) }
    }
}

/** The whole redesigned chat screen. [business] switches between a person thread and a bank/service thread. [glass] = Bar style Glass. */
@Composable
fun ChatRedesignPreview(business: Boolean, modifier: Modifier = Modifier, days: Boolean = true, glass: Boolean = true, scrollPx: Int = 0) {
    val c = PingTheme.colors
    val haze = rememberHazeState()
    val density = LocalDensity.current
    var topBar by remember { mutableStateOf(88.dp) }
    var bottomBar by remember { mutableStateOf(if (business) 80.dp else 132.dp) }
    val scroll = androidx.compose.foundation.rememberScrollState(scrollPx)
    val glassCfg = if (glass) GlassConfig(opacityPercent = 67, blurPx = GlassConfig.Soft, border = true) else null
    val edge = EdgeConfig(EdgeEffectMode.Blur, fadeExtraDp = 24, blurDp = 10, glass = glass)
    Box(modifier.fillMaxSize().background(c.screen)) {
        Column(
            Modifier.fillMaxSize().hazeSource(haze).edgeMask(edge, topBar, bottomBar)
                .verticalScroll(scroll).padding(top = topBar, bottom = bottomBar + 12.dp),
        ) {
            if (business) {
                SpamBanner()
                Feed(ChatSamples.business, thread = true)
                ScheduledCard("Sat, 8 Nov, 6:00 pm", "Reminder: send the demo form")
            } else Feed(ChatSamples.personal, thread = false, days = days)
        }
        EdgeBlurStrip(haze, edge, topBar, fromTop = true, modifier = Modifier.align(Alignment.TopCenter))
        EdgeBlurStrip(haze, edge, bottomBar, fromTop = false, modifier = Modifier.align(Alignment.BottomCenter))
        Box(Modifier.align(Alignment.TopCenter).onSizeChanged { topBar = with(density) { it.height.toDp() } }) {
            if (business) ChatHeaderPill("AX-DEMOBK-S", "Bank / Alert · DEMOBK", "AX", "AX-DEMOBK-S", showCall = false, glass = glassCfg, hazeState = haze)
            else ChatHeaderPill("Asha Demo", "+91 00000 00000", "AD", "Asha Demo", showCall = true, scrolled = true, glass = glassCfg, hazeState = haze)
        }
        Column(Modifier.align(Alignment.BottomCenter).onSizeChanged { bottomBar = with(density) { it.height.toDp() } }) {
            if (!business) QuickReplies(listOf("On my way!", "Sounds good!", "Thanks"))
            if (business) ComposerPill("", "Reply (may not reach this sender)", null, glass = glassCfg, hazeState = haze)
            else ComposerPill("", "Text message (SMS)", null, glass = glassCfg, hazeState = haze)
        }
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 150.dp)) { if (!business) ToastPill("Copied") }
    }
}

val SampleMenu = listOf(
    listOf(MenuRow("Conversation details", Lucide.Info), MenuRow("Pin to top", Lucide.Pin, pressed = true), MenuRow("Archive", Lucide.Archive)),
    listOf(MenuRow("Change business picture", Lucide.Camera), MenuRow("Remove business picture", Lucide.X), MenuRow("Add to contacts", Lucide.UserPlus)),
    listOf(MenuRow("Report spam", Lucide.ShieldAlert, MenuTone.Danger), MenuRow("Block number", Lucide.Ban, MenuTone.Amber)),
    listOf(MenuRow("Delete conversation", Lucide.Trash2, MenuTone.Danger)),
)

val SampleDetails = DetailsUi(
    "AX-DEMOBK-S", "AX-DEMOBK-S", "AX", "AX-DEMOBK-S", "Bank / Alert", "transactions", listOf("Pinned"),
    "33", "33 received · 0 sent", "4 Mar 2024, 9:12 am", "7 Nov 2026, 7:52 am", sim = "SIM 1", showCall = false, pinned = true,
)

@Composable
fun MenuPreview(modifier: Modifier = Modifier) {
    val c = PingTheme.colors
    Box(modifier.fillMaxSize().background(c.screen)) {
        Box(Modifier.align(Alignment.TopCenter)) { ChatHeaderPill("Asha Demo", "+91 00000 00000", "AD", "Asha Demo", showCall = true) }
        Box(Modifier.align(Alignment.TopEnd).padding(top = 84.dp, end = 12.dp)) { OverflowMenu(SampleMenu) }
    }
}

@Composable
fun DetailsPreview(modifier: Modifier = Modifier) {
    val c = PingTheme.colors
    Box(modifier.fillMaxSize().background(c.screen)) {
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f)))
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).background(c.card)) {
            ConversationDetailsContent(SampleDetails)
        }
    }
}
