package com.ping.sms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.ping.sms.data.sms.YearCount
import com.ping.sms.theme.LocalPingColors
import com.ping.sms.theme.PingColors
import com.ping.sms.theme.PingSlots
import com.ping.sms.ui.sheets.HistoryRules
import com.ping.sms.ui.sheets.HistorySheetContent
import com.ping.sms.ui.sheets.YearRowState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.text.NumberFormat
import java.util.Locale

/** Rules READ from HistorySheet.tsx, and its look on invented years. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h900dp-xxhdpi", sdk = [35])
class HistorySheetTest {
    @get:Rule val rule = createComposeRule()

    @Test fun rowStateFollowsLoadedAndLoading() {
        assertEquals(YearRowState.Loaded, HistoryRules.rowState(2025, listOf(2025), null))
        assertEquals(YearRowState.Loading, HistoryRules.rowState(2024, listOf(2025), 2024))
        assertEquals(YearRowState.Load, HistoryRules.rowState(2023, listOf(2025), 2024))
        assertEquals(YearRowState.Loaded, HistoryRules.rowState(2025, listOf(2025), 2024)) // loaded wins
    }

    @Test fun onlyAnUnloadedYearIsTappableAndOnlyWhenNothingElseLoads() {
        assertTrue(HistoryRules.enabled(2024, listOf(2025), null))
        assertFalse(HistoryRules.enabled(2025, listOf(2025), null))
        assertFalse(HistoryRules.enabled(2024, listOf(2025), 2023))
    }

    @Test fun messageCountIsGroupedAndSingular() {
        val f = NumberFormat.getIntegerInstance(Locale.US)
        assertEquals("1 message", HistoryRules.messagesLabel(1, f))
        assertEquals("0 messages", HistoryRules.messagesLabel(0, f))
        assertEquals("1,234 messages", HistoryRules.messagesLabel(1234, f))
    }

    @Test fun rowsRiseInOneAfterAnotherAndTheNinthOnwardShareADelay() {
        assertEquals(50, HistoryRules.staggerDelayMs(0)); assertEquals(90, HistoryRules.staggerDelayMs(1))
        assertEquals(370, HistoryRules.staggerDelayMs(8)); assertEquals(370, HistoryRules.staggerDelayMs(20))
    }

    private fun render(name: String, dark: Boolean, years: List<YearCount>?, finding: Boolean = false, loaded: List<Int> = emptyList(), loading: Int? = null) {
        rule.setContent {
            val colors = PingColors(PingSlots.Baseline, dark)
            CompositionLocalProvider(LocalPingColors provides colors) {
                Box(Modifier.size(412.dp, 900.dp).background(Color.Black.copy(alpha = 0.45f).compositeOver(colors.screen)), contentAlignment = Alignment.BottomCenter) {
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).background(colors.card)) { HistorySheetContent(years, finding, loaded, loading, {}) }
                }
            }
        }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1500) // let the rows finish rising in
        rule.waitForIdle()
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/renders").also { it.mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val years = listOf(YearCount(2026, 412), YearCount(2025, 1893), YearCount(2024, 1), YearCount(2023, 2650))
    @Test fun yearsLight() = render("history-years-light", false, years, loaded = listOf(2026), loading = 2025)
    @Test fun yearsDark() = render("history-years-dark", true, years, loaded = listOf(2026, 2025))
    @Test fun findingLight() = render("history-finding-light", false, null, finding = true)
}
