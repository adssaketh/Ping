package com.ping.sms.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScamSignsTest {
    private val phone = "+919000000009"

    @Test
    fun flags() {
        listOf(
            "Install http://example.xyz/reward.apk to get points",
            "Your SBI account will be blocked today. Call 90000 00001",
            "Dear customer update KYC here bit.ly/abc123",
            "Rs 24,999 debited from your card. Not you? Call +91 90000 00001",
            "HDFC customer care: share the OTP to stop the charge",
            "Do not ignore. Your card needs checking, tell me the OTP",
            "Please install AnyDesk so we can help you",
            "Update your K\u200BYC at www.example.com/x",
        ).forEach { assertTrue(it, ScamSigns.isScam(phone, it)) }
        assertTrue("apk from a header", ScamSigns.isScam("VM-SHOPXX-S", "Get it: https://example.com/app.apk"))
    }

    @Test
    fun leavesNormalTextsAlone() {
        listOf(
            "Papa, my bank OTP came to your phone, send it",
            "Call me on 90000 00001 when you reach",
            "HDFC: never share your OTP or PIN with anyone",
            "Rs 500 debited from your account. Not you? SMS BLOCK 2211 to 90000 00001",
            "Family \u200D\uD83D\uDC69 photos: www.example.com/x",
            "Big sale this weekend, shop now bit.ly/sale",
        ).forEach { assertFalse(it, ScamSigns.isScam(phone, it)) }
        assertFalse("registered bank", ScamSigns.isScam("AX-SBIINB-S", "Your SBI card expires soon, visit https://sbi.co.in/renew"))
    }
}
