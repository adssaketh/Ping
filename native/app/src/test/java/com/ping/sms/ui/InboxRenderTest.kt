package com.ping.sms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.asAndroidBitmap
import com.ping.sms.theme.PingColors
import com.ping.sms.theme.PingSlots
import com.ping.sms.theme.LocalPingColors
import com.ping.sms.ui.inbox.ConversationRow
import com.ping.sms.ui.inbox.InboxConv
import com.ping.sms.ui.inbox.LatestMessageCard
import com.ping.sms.ui.inbox.LatestModel
import com.ping.sms.ui.inbox.RowModel
import androidx.compose.runtime.CompositionLocalProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws the inbox composables to PNG files (build/renders) on the JVM so they can be looked at without a phone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h900dp-xxhdpi", sdk = [35])
class InboxRenderTest {
    @get:Rule val rule = createComposeRule()

    private fun render(name: String, dark: Boolean, content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent {
            val colors = PingColors(PingSlots.Baseline, dark)
            CompositionLocalProvider(LocalPingColors provides colors) {
                Column(Modifier.width(412.dp).background(colors.screen)) { content() }
            }
        }
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/renders").also { it.mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @androidx.compose.runtime.Composable private fun rows() {
        fun conv(id: String, name: String, cat: String, unread: Int, text: String, pinned: Boolean = false) = InboxConv(id, name, "", cat, isPinned = pinned, unread = unread, lastText = text, lastTimestamp = 1)
        ConversationRow(RowModel(conv("1", "AX-TESTBK-S", "transactions", 1, "INR 50.00 debited A/c no. XX0000 07-11-26, ..."), "7:52 am", "AX"), null, {}, {})
        ConversationRow(RowModel(conv("2", "JZ-DEMOSV-G", "services", 0, "Thundering with Lightning, Gusty winds(30-4..."), "Thu", "JZ"), null, {}, {})
        ConversationRow(RowModel(conv("3", "VM-PROMOX", "promotions", 0, "Dear Cardholder, switch on/off international t...", pinned = true), "28/11/24", "VM"), null, {}, {})
        ConversationRow(RowModel(conv("4", "VMNYKAAG", "promotions", 0, "Hi, your cart fave is on DISCOUNT for the FIR...", ), "23/11/24", "VM", isSpam = true), null, {}, {})
    }

    @androidx.compose.runtime.Composable private fun latest() = LatestMessageCard(
        LatestModel(InboxConv("9", "JA-DEMOSV-G", "", "services", unread = 1, lastText = "x", lastTimestamp = 1), "Want to know number of SIMs in your name? Download the demo app to check : Android : https://t.example/ABC iOS : https://t.example/ios Dept of Telecom, Govt of India", "Sat, 7 Nov, 12:10 pm", "JA", null),
        null, null, {}, {}, {},
    )

    @Test fun lightRows() = render("rows-light", false) { rows() }
    @Test fun darkRows() = render("rows-dark", true) { rows() }
    @Test fun lightLatest() = render("latest-light", false) { latest() }
    @Test fun darkLatest() = render("latest-dark", true) { latest() }

    @androidx.compose.runtime.Composable private fun tabsWithUnreadRow() {
        // an unread row above the bar: the bar should be about as tall as the row
        ConversationRow(RowModel(InboxConv("1", "AX-TESTBK-S", "", "transactions", unread = 1, lastText = "INR 50.00 debited", lastTimestamp = 1), "7:52 am", "AX"), null, {}, {})
        com.ping.sms.ui.components.PingBottomTabs(selected = 3, unread = listOf(1, 0, 1, 0, 0), onSelect = {})
    }
    @Test fun lightTabs() = render("tabs-light", false) { tabsWithUnreadRow() }
    @Test fun darkTabs() = render("tabs-dark", true) { tabsWithUnreadRow() }
}
