package com.ping.sms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.ping.sms.data.settings.BarStyle
import com.ping.sms.data.settings.EdgeEffect
import com.ping.sms.data.settings.PingSettings
import com.ping.sms.data.settings.ThemeMode
import com.ping.sms.theme.LocalPingColors
import com.ping.sms.theme.PingColors
import com.ping.sms.theme.PingSlots
import com.ping.sms.ui.settings.BlockedItem
import com.ping.sms.ui.settings.SettingsCallbacks
import com.ping.sms.ui.settings.SettingsRules
import com.ping.sms.ui.settings.SettingsScreen
import com.ping.sms.ui.settings.SettingsUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/** The whole Settings screen as one tall PNG (invented name, counts and dates), light and dark. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h4300dp-xxhdpi", sdk = [35])
class SettingsRenderTest {
    @get:Rule val rule = createComposeRule()

    private fun state(dark: Boolean, glass: Boolean, auto: Boolean, def: Boolean) = SettingsUiState(
        settings = PingSettings(
            profileName = "Demo User", paddhuAutoSend = auto,
            barStyle = if (glass) BarStyle.GLASS else BarStyle.SOLID, edgeEffect = if (glass) EdgeEffect.BLUR else EdgeEffect.FADE,
            glassOpacity = 67, themeMode = ThemeMode.SYSTEM,
        ),
        resolvedDark = dark, isDefaultSms = def, currentDefaultPackage = if (def) null else "com.example.sms",
        permSms = def, permContacts = true, permNotifications = def, syncing = false, profilePhoto = null, learnedCount = 130,
        blocked = listOf(BlockedItem("b1", "Demo Sender", "+91 90000 00000")),
        backupCounts = mapOf("personal" to 40, "transactions" to 37, "services" to 108, "promotions" to 2),
        paddhu = SettingsRules.PaddhuStatus(true, 1_700_000_000_000L, if (auto) 3 else 0, ""),
        paddhuFrom = LocalDate.of(2026, 10, 8), paddhuTo = LocalDate.of(2026, 11, 7), paddhuCount = 12, busy = false,
        versionName = "2.2", versionCode = 52, toast = null,
    )

    private fun render(name: String, dark: Boolean, glass: Boolean = false, auto: Boolean = true, def: Boolean = true) {
        rule.mainClock.autoAdvance = true
        rule.setContent {
            val colors = PingColors(PingSlots.Baseline, dark)
            CompositionLocalProvider(LocalPingColors provides colors) {
                androidx.compose.foundation.layout.Box(Modifier.size(412.dp, 4300.dp).background(colors.screen)) {
                    SettingsScreen(state(dark, glass, auto, def), SettingsCallbacks())
                }
            }
        }
        rule.mainClock.advanceTimeBy(800)
        rule.waitForIdle()
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/renders").also { it.mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun light() = render("settings-light", false)
    @Test fun darkGlassNotDefault() = render("settings-dark-glass", true, glass = true, auto = false, def = false)
}
