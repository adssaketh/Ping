package com.ping.sms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.ping.sms.theme.LocalPingColors
import com.ping.sms.theme.PingColors
import com.ping.sms.theme.PingSlots
import com.ping.sms.ui.sheets.ConversationSheetContent
import com.ping.sms.ui.sheets.ConversationSheetState
import com.ping.sms.ui.sheets.ConversationSheetUi
import com.ping.sms.ui.sheets.LinkSheetContent
import com.ping.sms.ui.sheets.MessageSheetContent
import com.ping.sms.ui.sheets.ScheduleSheetContent
import com.ping.sms.ui.sheets.MessageSheetState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders the restyled long-press sheets to PNG in light and dark, on invented data. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h900dp-xxhdpi", sdk = [35])
class SheetsRenderTest {
    @get:Rule val rule = createComposeRule()

    private fun render(name: String, dark: Boolean, content: @Composable () -> Unit) {
        rule.setContent {
            val colors = PingColors(PingSlots.Baseline, dark)
            CompositionLocalProvider(LocalPingColors provides colors) {
                Box(Modifier.size(412.dp, 900.dp).background(Color.Black.copy(alpha = 0.45f).compositeOver(colors.screen)), contentAlignment = Alignment.BottomCenter) {
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).background(colors.card)) { content() }
                }
            }
        }
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/renders").also { it.mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val business = ConversationSheetUi("AX-AXISBK-S", null, "AX", "AX-AXISBK-S", null, "INR 50.00 debited A/c no. XX0000 on 07-11-26. UPI/P2M/000000000000/Sample shop. Not you? SMS BLOCKUPI Cust ID to 000000000")
    private val person = ConversationSheetUi("Asha Rao", "+91 90000 00000", "AR", "Asha Rao", null, "Can you call me when you are free?")
    private fun st(otp: String? = null, business: String? = null) =
        ConversationSheetState(true, false, false, false, false, otp, true, business == null, business, false)

    @Test fun conversationBusinessLight() = render("sheet-conversation-business-light", false) { ConversationSheetContent(business, st("482913", "AXISBK"), {}) }
    @Test fun conversationBusinessDark() = render("sheet-conversation-business-dark", true) { ConversationSheetContent(business, st("482913", "AXISBK"), {}) }
    @Test fun conversationPersonLight() = render("sheet-conversation-person-light", false) { ConversationSheetContent(person, st(), {}) }
    @Test fun messageLight() = render("sheet-message-light", false) {
        MessageSheetContent("Your OTP is 482913. Do not share it with anyone.", MessageSheetState(false, false, "482913"), emptyList(), {})
    }
    @Test fun messageDark() = render("sheet-message-dark", true) {
        MessageSheetContent("Your OTP is 482913. Do not share it with anyone.", MessageSheetState(false, true, "482913"), emptyList(), {})
    }

    private val now = java.time.LocalDateTime.of(2026, 11, 8, 14, 35).atZone(java.time.ZoneId.of("Asia/Kolkata")).toInstant().toEpochMilli()
    @Test fun linkLight() = render("sheet-link-light", false) { LinkSheetContent("https://1.hdfc.bank.in/HDFCBK/s/abc123", false, {}, {}, {}) }
    @Test fun linkDark() = render("sheet-link-dark", true) { LinkSheetContent("https://1.hdfc.bank.in/HDFCBK/s/abc123", false, {}, {}, {}) }
    @Test fun linkRiskyLight() = render("sheet-link-risky-light", false) { LinkSheetContent("http://192.168.10.5/login", false, {}, {}, {}) }
    @Test fun linkRiskyDark() = render("sheet-link-risky-dark", true) { LinkSheetContent("http://192.168.10.5/login", true, {}, {}, {}) }
    @Test fun scheduleLight() = render("sheet-schedule-light", false) { ScheduleSheetContent(now, java.time.ZoneId.of("Asia/Kolkata"), {}, {}) }
    @Test fun scheduleDark() = render("sheet-schedule-dark", true) { ScheduleSheetContent(now, java.time.ZoneId.of("Asia/Kolkata"), {}, {}) }
}
