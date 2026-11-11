package com.ping.sms.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.ping.sms.theme.LocalPingColors
import com.ping.sms.theme.PingColors
import com.ping.sms.theme.PingSlots
import com.ping.sms.ui.inbox.ConversationRow
import com.ping.sms.ui.inbox.InboxConv
import com.ping.sms.ui.inbox.LatestMessageCard
import com.ping.sms.ui.inbox.LatestModel
import com.ping.sms.ui.inbox.RowModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws avatars with business logos (A6) to build/renders so they can be looked at without a phone. Invented senders and texts only. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h900dp-xxhdpi", sdk = [35])
class LogoRenderTest {
    @get:Rule val rule = createComposeRule()

    private fun render(name: String, dark: Boolean, content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent {
            val colors = PingColors(PingSlots.Baseline, dark)
            CompositionLocalProvider(LocalPingColors provides colors) { Column(Modifier.width(412.dp).background(colors.screen)) { content() } }
        }
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/renders").also { it.mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun logo(key: String): ImageBitmap = BitmapFactory.decodeFile("src/main/assets/logos/$key.webp").asImageBitmap()
    private fun photo(): ImageBitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).also { it.eraseColor(0xFF6D4C41.toInt()) }.asImageBitmap()

    private fun conv(id: String, name: String, cat: String, unread: Int, text: String) = InboxConv(id, name, "", cat, unread = unread, lastText = text, lastTimestamp = 1)

    @androidx.compose.runtime.Composable private fun rows() {
        ConversationRow(RowModel(conv("1", "AX-AXISBK-S", "transactions", 1, "INR 50.00 debited A/c no. XX0000 07-11-26, ..."), "7:52 am", "AX"), null, {}, {}, logo = logo("axisbank"))
        ConversationRow(RowModel(conv("2", "JK-SBIINB-S", "transactions", 0, "Dear Customer, your A/c XX0000 is credited with ..."), "Wed", "JK"), null, {}, {}, logo = logo("sbi"))
        ConversationRow(RowModel(conv("3", "AX-PHONPE", "promotions", 0, "You've received Rs.18 cashback from PhonePe..."), "3/2/25", "AX"), null, {}, {}, logo = logo("phonepe"))
        ConversationRow(RowModel(conv("4", "VM-SBICRD", "promotions", 0, "Dear Cardholder, switch on/off international t..."), "28/11/24", "VM"), null, {}, {}, logo = logo("sbicard"))
        ConversationRow(RowModel(conv("5", "VK-NYKAAG", "promotions", 0, "Hi, prices dropped on your cart (no logo found: initials)"), "1/1/25", "VK"), null, {}, {})
        ConversationRow(RowModel(conv("6", "JD-YESBNK-S", "transactions", 0, "Your own picture wins over the logo"), "Tue", "JD"), photo(), {}, {}, logo = logo("yesbank"))
        ConversationRow(RowModel(conv("7", "AD-HDFCBK-S", "transactions", 0, "Account alert (HDFC)"), "Tue", "AD"), null, {}, {}, logo = logo("hdfcbank"))
        ConversationRow(RowModel(conv("8", "JZ-FLPKRT", "promotions", 0, "Your order is out for delivery (Flipkart)"), "Mon", "JZ"), null, {}, {}, logo = logo("flipkart"))
    }

    @androidx.compose.runtime.Composable private fun latest() = LatestMessageCard(
        LatestModel(conv("9", "AX-AXISBK-S", "transactions", 1, "x"), "INR 50.00 debited A/c no. XX0000 07-11-26, 07:52:58 UPI/P2M/000000000001/Test shop", "Sat, 7 Nov, 7:52 am", "AX", null),
        null, null, {}, {}, {}, logo = logo("axisbank"),
    )

    @Test fun lightLogoRows() = render("logo-rows-light", false) { rows() }
    @Test fun darkLogoRows() = render("logo-rows-dark", true) { rows() }
    @Test fun lightLogoLatest() = render("logo-latest-light", false) { latest() }
    @Test fun darkLogoLatest() = render("logo-latest-dark", true) { latest() }
}
