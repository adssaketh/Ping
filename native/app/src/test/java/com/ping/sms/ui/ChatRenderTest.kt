package com.ping.sms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.ping.sms.theme.LocalPingColors
import com.ping.sms.theme.PingColors
import com.ping.sms.theme.PingSlots
import com.ping.sms.ui.chat.ChatRedesignPreview
import com.ping.sms.ui.chat.DetailsPreview
import com.ping.sms.ui.chat.MenuPreview
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders the redesigned chat screens (Appendix E) to PNG in light and dark, on invented data. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h1100dp-xxhdpi", sdk = [35])
class ChatRenderTest {
    @get:Rule val rule = createComposeRule()

    private fun render(name: String, dark: Boolean, h: Int = 860, content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent {
            val colors = PingColors(PingSlots.Baseline, dark)
            CompositionLocalProvider(LocalPingColors provides colors) { Box(Modifier.size(412.dp, h.dp).background(colors.screen)) { content() } }
        }
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/renders").also { it.mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun chatPersonLight() = render("chat-person-light", false) { ChatRedesignPreview(false) }
    @Test fun chatPersonDark() = render("chat-person-dark", true) { ChatRedesignPreview(false) }
    @Test fun chatBusinessLight() = render("chat-business-light", false, 1100) { ChatRedesignPreview(true) }
    @Test fun chatBusinessDark() = render("chat-business-dark", true, 1100) { ChatRedesignPreview(true) }
    @Test fun noDaysLight() = render("chat-person-nodays-light", false) { ChatRedesignPreview(false, days = false) }
    @Test fun noDaysDark() = render("chat-person-nodays-dark", true) { ChatRedesignPreview(false, days = false) }
    @Test fun glassScrolledLight() = render("chat-glass-scrolled-light", false, 860) { ChatRedesignPreview(true, scrollPx = 520) }
    @Test fun glassScrolledDark() = render("chat-glass-scrolled-dark", true, 860) { ChatRedesignPreview(true, scrollPx = 520) }
    @Test fun menuLight() = render("menu-light", false) { MenuPreview() }
    @Test fun menuDark() = render("menu-dark", true) { MenuPreview() }
    @Test fun detailsLight() = render("details-light", false) { DetailsPreview() }
    @Test fun detailsDark() = render("details-dark", true) { DetailsPreview() }
}
