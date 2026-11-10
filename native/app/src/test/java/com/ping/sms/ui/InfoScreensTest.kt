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
import com.ping.sms.platform.AppLog
import com.ping.sms.platform.NativeLogs
import com.ping.sms.theme.LocalPingColors
import com.ping.sms.theme.PingColors
import com.ping.sms.theme.PingSlots
import com.ping.sms.ui.info.CreditsScreen
import com.ping.sms.ui.info.LogReport
import com.ping.sms.ui.info.LogsScreen
import com.ping.sms.ui.info.PolicyBlock
import com.ping.sms.ui.info.PolicyInfo
import com.ping.sms.ui.info.PolicyText
import com.ping.sms.ui.info.PrivacyPolicyScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Logs report text, the policy data, the in-app log, and PNG renders of Privacy, Credits and Logs (invented log text). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h2600dp-xxhdpi", sdk = [35])
class InfoScreensTest {
    @get:Rule val rule = createComposeRule()

    @Test fun reportKeepsOldHeadingsAndFillsEmptyParts() {
        val r = LogReport.build("now", "2.2 (build 52)", "Demo", "  ", "", "", " ").lines()
        assertEquals("===== PING LOG =====", r[0])
        assertEquals("Created: now", r[1]); assertEquals("App: 2.2 (build 52)", r[2]); assertEquals("Device: Demo", r[3])
        assertEquals("===== CRASH REPORTS (saved when the app crashed) =====", r[5]); assertEquals("(none)", r[6])
        assertEquals("(none)", r[9]); assertEquals("(empty)", r[12]); assertEquals("(empty)", r[15])
    }

    @Test fun logFileName() {
        assertEquals("ping-log-2026-11-07-07-53-00.txt", LogReport.fileName("2026-11-07T07:53:00.123456"))
    }

    @Test fun exitReasonNames() {
        assertEquals("CRASH", NativeLogs.exitReasonName(4)); assertEquals("ANR", NativeLogs.exitReasonName(6)); assertEquals("99", NativeLogs.exitReasonName(99))
    }

    @Test fun policyData() {
        assertEquals("2026-10-25", PolicyInfo.Version); assertEquals("25 October 2026", PolicyInfo.Date)
        assertEquals(4, PolicyText.Highlights.size); assertEquals(12, PolicyText.Sections.size)
        // the first list (access) has no bullets, "never" and "choices" have discs
        val lists = PolicyText.Sections.flatMap { it.blocks }.filterIsInstance<PolicyBlock.Bullets>()
        assertEquals(listOf(false, true, true), lists.map { it.disc })
        assertTrue(lists[0].items[0].startsWith("**SMS and MMS**"))
    }

    @Test fun appLogKeepsLast600LinesAndClears() {
        AppLog.start(RuntimeEnvironment.getApplication())
        AppLog.clear()
        repeat(650) { AppLog.log("line $it") }
        val lines = AppLog.text().lines()
        assertEquals(AppLog.MaxLines, lines.size)
        assertTrue(lines.last().endsWith("[LOG] line 649"))
        AppLog.log("x".repeat(3000))
        assertTrue(AppLog.text().lines().last().length < 2100)
        AppLog.clear(); assertEquals("", AppLog.text())
    }

    private fun render(name: String, dark: Boolean, content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent {
            val colors = PingColors(PingSlots.Baseline, dark)
            CompositionLocalProvider(LocalPingColors provides colors) { Box(Modifier.size(412.dp, 2600.dp).background(colors.screen)) { content() } }
        }
        rule.mainClock.advanceTimeBy(1500); rule.waitForIdle()
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/renders").also { it.mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun privacyLight() = render("privacy-light", false) { PrivacyPolicyScreen() }
    @Test fun creditsDark() = render("credits-dark", true) { CreditsScreen { true } }
    @Test fun logsLight() = render("logs-light", false) {
        LogsScreen(LogReport.build("Tue Nov 10 2026", "2.2 (build 52, dev)", "Demo Phone, Android 17 (API 37)", "", "", "2026-11-10 09:00:00.000 [INFO] --- app started ---", "11-10 09:00:00.000 I/Ping: demo"), false, false, {}, {}, {}, {})
    }
}
