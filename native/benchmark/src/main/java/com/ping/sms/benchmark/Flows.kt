package com.ping.sms.benchmark

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until

/** The package of the build under test: the real app id (prod). */
const val TARGET = "com.ping.sms"

/**
 * What a person does in Ping, written with plain screen positions and visible labels (the app has no test tags on purpose).
 * Every flow tolerates a missing element, so an empty inbox gives a short run, not a crash: the CI job fills the inbox first.
 */
object Flows {
    private fun UiDevice.swipeUpList() { swipe(displayWidth / 2, (displayHeight * 0.75).toInt(), displayWidth / 2, (displayHeight * 0.25).toInt(), 24) }
    private fun UiDevice.swipeDownList() { swipe(displayWidth / 2, (displayHeight * 0.25).toInt(), displayWidth / 2, (displayHeight * 0.75).toInt(), 24) }

    fun MacrobenchmarkScope.waitForInbox() {
        device.wait(Until.hasObject(By.pkg(TARGET).depth(0)), 10_000)
        device.waitForIdle()
    }

    /** Scroll the inbox down and back up (the bottom bar shrinks and grows, the top bar collapses). */
    fun MacrobenchmarkScope.scrollInbox(rounds: Int = 3) {
        repeat(rounds) { device.swipeUpList(); device.waitForIdle() }
        repeat(rounds) { device.swipeDownList(); device.waitForIdle() }
    }

    fun MacrobenchmarkScope.switchTabs() {
        for (label in listOf("Transactions", "Services", "Promotions", "Personal", "All")) {
            device.findObject(By.text(label))?.click()
            device.waitForIdle()
        }
    }

    /** Open the chat under the Latest card, scroll it, go back. */
    fun MacrobenchmarkScope.openChatAndScroll() {
        device.click(device.displayWidth / 2, (device.displayHeight * 0.35).toInt())
        device.waitForIdle()
        Thread.sleep(600)
        repeat(2) { device.swipeDownList(); device.waitForIdle() }
        device.pressBack()
        device.waitForIdle()
    }
}
