package com.ping.sms.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ping.sms.benchmark.Flows.openChatAndScroll
import com.ping.sms.benchmark.Flows.scrollInbox
import com.ping.sms.benchmark.Flows.switchTabs
import com.ping.sms.benchmark.Flows.waitForInbox
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records which classes and methods the main flows use, so Android can compile them ahead of time (faster first start,
 * smoother first scroll). The file is written to the device; the CI job pulls it and uploads it as `baseline-prof.txt`.
 * Commit it as `native/app/src/main/baseline-prof.txt`; the Android build then packs it into the release APK.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = TARGET, includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()
        waitForInbox()
        scrollInbox()
        switchTabs()
        openChatAndScroll()
    }
}
