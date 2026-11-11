package com.ping.sms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.ping.sms.theme.LocalPingColors
import com.ping.sms.theme.PingColors
import com.ping.sms.theme.PingSlots
import com.ping.sms.ui.components.PingBottomTabs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The redesigned bottom bar (rest, shrinking, liquid pill mid-stretch) drawn on the JVM; and the rule that its reported height never changes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h900dp-xxhdpi", sdk = [35])
class BottomBarRenderTest {
    @get:Rule val rule = createComposeRule()
    private val unread = listOf(1, 0, 1, 0, 0)

    private fun save(name: String) {
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/renders").also { it.mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun render(name: String, dark: Boolean, compact: Float) {
        rule.setContent {
            val colors = PingColors(PingSlots.Baseline, dark)
            CompositionLocalProvider(LocalPingColors provides colors) {
                Column(Modifier.width(412.dp).background(colors.screen)) { PingBottomTabs(selected = 2, unread = unread, onSelect = {}, compactProgress = compact) }
            }
        }
        rule.waitForIdle()
        save(name)
    }

    @Test fun restLight() = render("bottombar-rest-light", false, 0f)
    @Test fun restDark() = render("bottombar-rest-dark", true, 0f)
    @Test fun halfLight() = render("bottombar-half-light", false, 0.5f)
    @Test fun compactLight() = render("bottombar-compact-light", false, 1f)
    @Test fun compactDark() = render("bottombar-compact-dark", true, 1f)

    @Test fun liquidPillMidStretch() {
        var sel by mutableIntStateOf(0)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val colors = PingColors(PingSlots.Baseline, false)
            CompositionLocalProvider(LocalPingColors provides colors) {
                Column(Modifier.width(412.dp).background(colors.screen)) { PingBottomTabs(selected = sel, unread = unread, onSelect = {}) }
            }
        }
        rule.mainClock.advanceTimeBy(600) // finish the enter animation
        rule.runOnUiThread { sel = 3 }
        rule.mainClock.advanceTimeByFrame() // recompose with the new tab
        rule.mainClock.advanceTimeByFrame() // start the springs
        rule.mainClock.advanceTimeBy(48) // leading edge is on its way, trailing edge still near tab 0
        save("bottombar-stretch-light")
    }

    @Test fun reportedHeightDoesNotChangeWhileShrinking() {
        var c by mutableFloatStateOf(0f)
        rule.setContent {
            val colors = PingColors(PingSlots.Baseline, false)
            CompositionLocalProvider(LocalPingColors provides colors) {
                Column(Modifier.width(412.dp)) { PingBottomTabs(selected = 1, unread = unread, onSelect = {}, compactProgress = c) }
            }
        }
        val heights = mutableListOf<Int>()
        for (v in listOf(0f, 0.5f, 1f)) {
            c = v
            rule.waitForIdle()
            heights += rule.onRoot().fetchSemanticsNode().size.height
        }
        assertTrue("heights $heights", heights.all { it == heights[0] })
        assertTrue(heights[0] > 0)
    }
}
