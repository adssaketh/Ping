package com.ping.sms.ui.phase1

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.ClipEntry
import android.content.ClipData
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.ping.sms.domain.DateText
import com.ping.sms.domain.OtpExtractor
import com.ping.sms.platform.AndroidIcuDates
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.inbox.ConversationRow
import com.ping.sms.ui.inbox.Incoming
import com.ping.sms.ui.inbox.InboxConv
import com.ping.sms.ui.inbox.InboxFilter
import com.ping.sms.ui.inbox.InboxRules
import com.ping.sms.ui.inbox.LatestMessageCard
import com.ping.sms.ui.inbox.LatestModel
import com.ping.sms.ui.inbox.RowModel
import com.ping.sms.ui.inbox.SectionLabel
import com.ping.sms.util.AvatarColors
import java.time.ZoneId

/** THROW-AWAY (removed in 3c): the inbox rows and the Latest card on invented data, to compare with the old screenshots. */
@Composable
fun InboxPreviewScreen(onBack: () -> Unit) {
    val c = PingTheme.colors
    val dates = remember { DateText(AndroidIcuDates(), ZoneId.systemDefault()) }
    val now = remember { System.currentTimeMillis() }
    val min = 60_000L
    val day = 24 * 60 * min
    // Invented senders and texts only
    val convs = remember {
        listOf(
            InboxConv("c1", "AX-TESTBK-S", "", "transactions", unread = 1, lastText = "INR 50.00 debited A/c no. XX0000 on 01-01-26. Not you? Call the bank.", lastTimestamp = now - 20 * min),
            InboxConv("c2", "JD-DEMOSV-G", "", "services", unread = 1, lastText = "Your verification code is 482913. Do not share it with anyone.", lastTimestamp = now - 90 * min),
            InboxConv("c3", "VM-SAMPLE-S", "", "services", lastText = "Dear Customer, your demo plan will be discontinued soon.", lastTimestamp = now - 1 * day),
            InboxConv("c4", "AD-TESTBK-S", "", "transactions", isPinned = true, lastText = "Your FD no. X0000 is booked for INR 30000 for 12 months.", lastTimestamp = now - 3 * day),
            InboxConv("c5", "VM-PROMOX", "", "promotions", lastText = "Hi, your cart is on DISCOUNT for the FIRST sale of the season, hurry up!", lastTimestamp = now - 40 * day),
            InboxConv("c6", "AXPIZZAX", "", "promotions", lastText = "Dear customer, your order is Out for delivery.", lastTimestamp = now - 400 * day),
            InboxConv("c7", "Asha Test", "+91 90000 00001", "personal", unread = 2, lastText = "Reaching in ten minutes", lastTimestamp = now - 5 * min),
            InboxConv("c8", "JK-DEMOCRD", "", "promotions", lastText = "", lastTimestamp = 0L),
        ).sortedByDescending { it.lastTimestamp }
    }
    val incoming = remember {
        mapOf(
            "c1" to Incoming("c1", now - 20 * min, convs.first { it.id == "c1" }.lastText!!),
            "c2" to Incoming("c2", now - 90 * min, convs.first { it.id == "c2" }.lastText!!),
            "c7" to Incoming("c7", now - 5 * min, convs.first { it.id == "c7" }.lastText!!),
        )
    }
    var tab by remember { mutableStateOf(InboxFilter.All) }
    var copied by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val list = remember(tab) { convs.filter { InboxRules.matches(it, tab, "", false) } }
    val sections = remember(tab) { InboxRules.sections(list, incoming, tab, "") }

    Box(Modifier.fillMaxSize().background(c.screen).windowInsetsPadding(WindowInsets.safeDrawing)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolChip("Back", false, onBack)
                listOf(InboxFilter.All, InboxFilter.Personal, InboxFilter.Transactions, InboxFilter.Services, InboxFilter.Promotions).forEach { ToolChip(it.name, tab == it) { tab = it } }
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp)) {
                sections.featured?.let { (conv, msg) ->
                    item(key = "latest-${conv.id}", contentType = "latest") {
                        LatestMessageCard(
                            LatestModel(conv, msg.text, dates.formatFullDateTime(msg.timestamp), AvatarColors.initials(conv.name, conv.phone), OtpExtractor.extract(msg.text)),
                            photo = null, copied = copied,
                            onCopy = { kind ->
                                scope.launch {
                                    val text = if (kind == "otp") OtpExtractor.extract(msg.text) ?: msg.text else msg.text
                                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Ping", text)))
                                    copied = kind
                                    kotlinx.coroutines.delay(2000)
                                    copied = null
                                }
                            },
                            onClick = {}, onLongClick = {},
                        )
                    }
                }
                if (sections.pinned.isNotEmpty()) item(key = "pinned-label", contentType = "label") { SectionLabel("Pinned", pinIcon = true) }
                items(sections.pinned, key = { it.id }, contentType = { "row" }) { conv -> Row(conv, dates) }
                if (sections.pinned.isNotEmpty() && sections.others.isNotEmpty()) item(key = "others-label", contentType = "label") { SectionLabel("Conversations") }
                items(sections.others, key = { it.id }, contentType = { "row" }) { conv -> Row(conv, dates) }
                if (list.isEmpty()) item(key = "empty") { Body(InboxRules.emptyTitle(tab, false) + " - " + InboxRules.emptyBody(tab, false), size = 12f, color = c.outline) }
            }
        }
    }
}

@Composable
private fun Row(conv: InboxConv, dates: DateText) {
    ConversationRow(
        RowModel(conv, dates.formatConversationTime(conv.lastTimestamp), AvatarColors.initials(conv.name, conv.phone)),
        photo = null, onClick = {}, onLongClick = {},
    )
}
