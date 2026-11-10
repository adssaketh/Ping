package com.ping.sms.ui

import com.ping.sms.data.settings.EdgeBlurLevel
import com.ping.sms.data.settings.EdgeEffect
import com.ping.sms.ui.settings.SettingsRules
import com.ping.sms.ui.settings.SettingsRules.QuickRange
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rules as READ from SettingsModal.tsx (React code: no original function, so no golden vectors). Invented dates and texts only. */
class SettingsRulesTest {
    private val today = LocalDate.of(2026, 11, 7)
    private val ist = ZoneId.of("Asia/Kolkata")

    @Test fun defaultRangeIs30DaysBack() {
        assertEquals(LocalDate.of(2026, 10, 8), SettingsRules.defaultFrom(today))
    }

    @Test fun quickRanges() {
        assertEquals(LocalDate.of(2026, 11, 1) to today, SettingsRules.quickRange(QuickRange.Month, today))
        assertEquals(LocalDate.of(2026, 1, 1) to today, SettingsRules.quickRange(QuickRange.Year, today))
        assertEquals(LocalDate.of(2000, 1, 1) to today, SettingsRules.quickRange(QuickRange.All, today))
    }

    @Test fun rangeCoversWholeDays() {
        val r = SettingsRules.range(LocalDate.of(2026, 11, 7), LocalDate.of(2026, 11, 7), ist)
        assertTrue(r.valid)
        assertEquals(24 * 3600 * 1000L - 1, r.toMs - r.fromMs)
    }

    @Test fun reversedRangeIsInvalid() {
        assertFalse(SettingsRules.range(LocalDate.of(2026, 11, 8), LocalDate.of(2026, 11, 7), ist).valid)
    }

    @Test fun countTextAndSendButton() {
        assertEquals("120 transaction messages in this range", SettingsRules.countText(true, 120))
        assertEquals("1 transaction messages in this range", SettingsRules.countText(true, 1))
        assertEquals("Check the dates", SettingsRules.countText(false, 5))
        assertTrue(SettingsRules.sendEnabled(false, true, 1))
        assertFalse(SettingsRules.sendEnabled(true, true, 1))
        assertFalse(SettingsRules.sendEnabled(false, false, 1))
        assertFalse(SettingsRules.sendEnabled(false, true, 0))
    }

    @Test fun paddhuStatusLine() {
        val z = ist
        assertEquals(
            "Paddhu Pusthakam is not installed on this phone.",
            SettingsRules.paddhuStatusLine(SettingsRules.PaddhuStatus(false, 0, 0, ""), z),
        )
        assertEquals(
            "Nothing sent yet. The next bank message will go over.",
            SettingsRules.paddhuStatusLine(SettingsRules.PaddhuStatus(true, 0, 0, ""), z),
        )
        // 7 Nov 2026 07:53:00 IST
        val ms = LocalDate.of(2026, 11, 7).atTime(7, 53).atZone(z).toInstant().toEpochMilli()
        assertEquals("Last message sent 7/11/2026, 7:53:00 am.", SettingsRules.paddhuStatusLine(SettingsRules.PaddhuStatus(true, ms, 0, ""), z))
        assertEquals(
            "Nothing sent yet. The next bank message will go over. 3 waiting because Paddhu Pusthakam could not be reached. Last problem: boom",
            SettingsRules.paddhuStatusLine(SettingsRules.PaddhuStatus(true, 0, 3, "boom"), z),
        )
    }

    @Test fun edgeControlVisibility() {
        assertTrue(SettingsRules.showBlurStrength(EdgeEffect.BLUR))
        assertFalse(SettingsRules.showBlurStrength(EdgeEffect.FADE))
        assertFalse(SettingsRules.showFadeHeight(EdgeEffect.OFF))
        assertTrue(SettingsRules.showFadeHeight(EdgeEffect.FADE))
        assertEquals(EdgeBlurLevel.MEDIUM, SettingsRules.blurChipValue(EdgeBlurLevel.OFF))
        assertEquals(EdgeBlurLevel.STRONG, SettingsRules.blurChipValue(EdgeBlurLevel.STRONG))
    }

    @Test fun glassTransparencyMapping() {
        assertEquals(38, SettingsRules.transparencyOf(62))
        assertEquals(33, SettingsRules.transparencyOf(67))
        assertEquals(62, SettingsRules.opacityOf(38))
        assertEquals(95, SettingsRules.opacityOf(0)) // clamped to the slider minimum 5
        assertEquals(20, SettingsRules.opacityOf(99)) // clamped to the slider maximum 80
    }

    @Test fun texts() {
        assertTrue(SettingsRules.tappableLinksText(true).startsWith("On: "))
        assertTrue(SettingsRules.tappableLinksText(false).startsWith("Off: "))
        assertEquals("130 words adjusted, stored only on this phone", SettingsRules.learnedText(130))
        assertEquals("Blocked Numbers (0)", SettingsRules.blockedTitle(0))
        assertEquals("Services (1089)", SettingsRules.backupLabel("Services", 1089))
        assertFalse(SettingsRules.backupEnabled(false, 0))
        assertEquals("Version 2.2 (build 52) · Material You Design 3", SettingsRules.versionLine("2.2", 52))
        assertEquals("Version 2.2 · Material You Design 3", SettingsRules.versionLine(null, null))
        assertNull(SettingsRules.notDefaultPackageLine(""))
        assertEquals("Android lists com.example.sms as the default.", SettingsRules.notDefaultPackageLine("com.example.sms"))
        assertEquals(40, SettingsRules.clampName("x".repeat(60)).length)
    }
}
