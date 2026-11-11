package com.ping.sms.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ping.sms.benchmark.Flows.openChatAndScroll
import com.ping.sms.benchmark.Flows.scrollInbox
import com.ping.sms.benchmark.Flows.switchTabs
import com.ping.sms.benchmark.Flows.waitForInbox
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cold start, inbox scroll, tab switches and chat open (master prompt Phase 7), each without and with the Baseline Profile.
 * Numbers from the CI emulator only show change between builds, not how a real phone feels.
 */
@RunWith(AndroidJUnit4::class)
class PingBenchmarks {
    @get:Rule val rule = MacrobenchmarkRule()

    private val none = CompilationMode.None()
    private val profile = CompilationMode.Partial(BaselineProfileMode.Require)

    private fun startup(mode: CompilationMode) = rule.measureRepeated(
        packageName = TARGET, metrics = listOf(StartupTimingMetric()), iterations = 8,
        startupMode = StartupMode.COLD, compilationMode = mode,
    ) {
        pressHome()
        startActivityAndWait()
        waitForInbox()
    }

    private fun frames(mode: CompilationMode, flow: androidx.benchmark.macro.MacrobenchmarkScope.() -> Unit) = rule.measureRepeated(
        packageName = TARGET, metrics = listOf(FrameTimingMetric()), iterations = 6,
        startupMode = StartupMode.WARM, compilationMode = mode,
        setupBlock = { pressHome(); startActivityAndWait(); waitForInbox() },
    ) { flow() }

    @Test fun coldStartNoProfile() = startup(none)
    @Test fun coldStartWithProfile() = startup(profile)
    @Test fun inboxScrollNoProfile() = frames(none) { scrollInbox() }
    @Test fun inboxScrollWithProfile() = frames(profile) { scrollInbox() }
    @Test fun tabSwitchWithProfile() = frames(profile) { switchTabs() }
    @Test fun chatOpenNoProfile() = frames(none) { openChatAndScroll() }
    @Test fun chatOpenWithProfile() = frames(profile) { openChatAndScroll() }
}
