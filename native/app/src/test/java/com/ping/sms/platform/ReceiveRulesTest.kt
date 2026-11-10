package com.ping.sms.platform

import com.ping.sms.data.settings.PingSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiveRulesTest {
    private val s = PingSettings()

    @Test fun subscriptionPrefersSubscriptionExtraThenIndex() {
        assertEquals(3, ReceiveRules.subscriptionId(3, 1))
        assertEquals(1, ReceiveRules.subscriptionId(-1, 1))
        assertEquals(-1, ReceiveRules.subscriptionId(-1, -1))
        assertEquals(0, ReceiveRules.subscriptionId(0, 5))
    }

    @Test fun senderAndBodyAreTrimmedWithUnknownFallback() {
        assertEquals("Unknown", ReceiveRules.cleanSender(null))
        assertEquals("Unknown", ReceiveRules.cleanSender("  "))
        assertEquals("AX-AXISBK-S", ReceiveRules.cleanSender(" AX-AXISBK-S "))
        assertEquals("hi", ReceiveRules.cleanBody(" hi\n"))
        assertEquals("", ReceiveRules.cleanBody(null))
    }

    @Test fun quietAndTitle() {
        assertTrue(ReceiveRules.isQuiet(spam = true, blocked = false))
        assertTrue(ReceiveRules.isQuiet(spam = false, blocked = true))
        assertFalse(ReceiveRules.isQuiet(false, false))
        assertEquals("Possible spam \u00B7 VM-TEST", ReceiveRules.title("VM-TEST", true))
        assertEquals("VM-TEST", ReceiveRules.title("VM-TEST", false))
        assertEquals(ReceiveRules.SPAM_CHANNEL_ID, ReceiveRules.channelId(true))
        assertEquals("ping_sms_channel_v2", ReceiveRules.channelId(false))
    }

    @Test fun copyOtpOnlyForNotQuietCodes() {
        assertEquals("482913", ReceiveRules.copyOtpFor("Your OTP is 482913", false))
        assertNull(ReceiveRules.copyOtpFor("Your OTP is 482913", true))
        assertNull(ReceiveRules.copyOtpFor("See you at 5", false))
        assertEquals("Copy OTP 482913", ReceiveRules.copyOtpLabel("482913"))
    }

    @Test fun bannerAndChimeOnlyWhileOpenAndNotQuiet() {
        assertTrue(ReceiveRules.showBanner(s, quiet = false, appOpen = true))
        assertFalse(ReceiveRules.showBanner(s, quiet = false, appOpen = false))
        assertFalse(ReceiveRules.showBanner(s, quiet = true, appOpen = true))
        // the old banner showed when EITHER "Copy OTP" or "Heads-up banner" is on
        assertTrue(ReceiveRules.showBanner(s.copy(showOtpInNotifications = false), false, true))
        assertFalse(ReceiveRules.showBanner(s.copy(showOtpInNotifications = false, headsUpBannerEnabled = false), false, true))
        assertTrue(ReceiveRules.playChime(s, false, true))
        assertFalse(ReceiveRules.playChime(s.copy(soundEnabled = false), false, true))
        assertFalse(ReceiveRules.playChime(s, true, true))
    }

    @Test fun notificationIdIsMillisModulo100000() {
        assertEquals(34567, ReceiveRules.notificationId(1_700_000_034_567L))
        assertEquals(0, ReceiveRules.notificationId(200_000L))
    }

    @Test fun expiredOtpNeedsCodeAndAge() {
        val now = 10L * 24 * 3600 * 1000
        val old = now - ReceiveRules.OTP_MAX_AGE_MS - 1
        assertTrue(ReceiveRules.isExpiredOtp("Your OTP is 482913", old, now))
        assertFalse(ReceiveRules.isExpiredOtp("Your OTP is 482913", now - 1000, now))
        assertFalse(ReceiveRules.isExpiredOtp("Lunch at noon", old, now))
        // exactly 24 h old is not yet expired (`<` like the old code)
        assertFalse(ReceiveRules.isExpiredOtp("Your OTP is 482913", now - ReceiveRules.OTP_MAX_AGE_MS, now))
        assertEquals("Cleaned 3 expired OTP messages.", ReceiveRules.cleanedMessage(3))
    }
}
