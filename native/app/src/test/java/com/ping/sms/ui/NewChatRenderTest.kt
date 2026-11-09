package com.ping.sms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.ping.sms.domain.ContactRecord
import com.ping.sms.theme.LocalPingColors
import com.ping.sms.theme.PingColors
import com.ping.sms.theme.PingSlots
import com.ping.sms.ui.newchat.NewChatPanel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The New conversation panel on invented contacts, light and dark (no data access: [NewChatPanel] is stateless). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h900dp-xxhdpi", sdk = [35])
class NewChatRenderTest {
    @get:Rule val rule = createComposeRule()

    private val people = listOf(
        ContactRecord("1", "Asha Demo", "+91 90000 00001"), ContactRecord("2", "Ravi Sample", "+91 90000 00002"),
        ContactRecord("3", "Meera Test", "+91 90000 00003"), ContactRecord("4", "Kiran Example", "+91 90000 00004"),
        ContactRecord("5", "Zoya Invented", "+91 90000 00005"),
    )

    private fun render(name: String, dark: Boolean, query: String = "", list: List<ContactRecord> = people, syncing: Boolean = false) {
        rule.setContent {
            val colors = PingColors(PingSlots.Baseline, dark)
            CompositionLocalProvider(LocalPingColors provides colors) {
                Column(Modifier.size(412.dp, 900.dp).background(colors.screen)) {
                    NewChatPanel(query, {}, list, 40, syncing, FocusRequester(), { null }, {}, { _, _ -> }, {}, {}, {})
                }
            }
        }
        rule.waitForIdle()
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/renders").also { it.mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun listLight() = render("newchat-list-light", false)
    @Test fun listDark() = render("newchat-list-dark", true)
    @Test fun numberLight() = render("newchat-number-light", false, query = "90000 00009", list = emptyList())
    @Test fun syncingDark() = render("newchat-syncing-dark", true, syncing = true)
}
