package com.ping.sms.ui

import com.ping.sms.ui.banner.BannerItem
import com.ping.sms.ui.banner.BannerRules
import com.ping.sms.ui.banner.BannerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rules read from NotificationBanner.tsx and the banner parts of SMSContext.tsx (invented messages). */
class BannerRulesTest {
    private val item = BannerItem("n1", "c1", "AX-TESTBK-S", "AX-TESTBK-S", "Your code is 123456", 0L, "123456")

    @Test fun labelsAndTimes() {
        assertEquals("Copy OTP: 123456", BannerRules.copyLabel(item))
        assertEquals("Copied 123456!", BannerRules.copyLabel(item.copy(isCopied = true)))
        assertEquals("OTP 123456 copied to clipboard!", BannerRules.toastText("123456"))
        assertEquals(8000L, BannerRules.AutoDismissMs); assertEquals(1800L, BannerRules.CopiedDismissMs)
    }

    @Test fun dragFollowsOnlyUpwardsAtSixtyPercent() {
        assertEquals(-60f, BannerRules.dragOffset(-100f), 0.001f)
        assertEquals(0f, BannerRules.dragOffset(80f), 0f)
        assertTrue(BannerRules.dismissedByDrag(-25f)); assertFalse(BannerRules.dismissedByDrag(-24f)); assertFalse(BannerRules.dismissedByDrag(10f))
    }

    @Test fun stateShowCopyDismiss() {
        val s = BannerState()
        assertNull(s.active)
        s.show(item); assertEquals("n1", s.active?.id)
        s.markCopied("other"); assertFalse(s.active!!.isCopied)
        s.markCopied("n1"); assertTrue(s.active!!.isCopied)
        s.dismiss(); assertNull(s.active)
    }
}
