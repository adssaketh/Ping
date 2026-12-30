package com.ping.sms.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpamWhyTest {
    private val phone = "+919000000009"

    @Test fun namesTheSignsThatFired() {
        val r = SpamWhy.reasons(null, phone, "Rs 24,999 debited from your card. Not you? Call +91 90000 00001", emptyMap(), reportedByYou = false)
        assertEquals(listOf(ScamSigns.Reason.NOT_YOU_NUMBER.text), r)
        assertEquals(listOf(ScamSigns.Reason.ASKS_CODE), ScamSigns.reasons(phone, "HDFC customer care: share the OTP to stop the charge"))
    }

    @Test fun sayssoWhenYouReportedIt() {
        val r = SpamWhy.reasons(null, "AX-SHOPXX-S", "hello", emptyMap(), reportedByYou = true)
        assertEquals("You reported this sender as spam.", r.first())
        assertTrue(r.size > 1) // and still says something about the text
    }

    @Test fun neverEmptyForAFlaggedMessage() {
        val r = SpamWhy.reasons(null, phone, "win big now", emptyMap(), reportedByYou = false)
        assertTrue(r.any { it.startsWith("Sent from a personal mobile number") })
        assertTrue(r.any { it.startsWith("The overall wording") })
    }

    @Test fun showsTheMatchedPatternAndTheHeaviestWords() {
        val model = SpamModel(
            1, 0.0, mapOf("claim" to 1.2, "reward" to 0.9, "your" to 0.05),
            listOf(SpamRule(java.util.regex.Pattern.compile("claim\\s+(?:now|your)", java.util.regex.Pattern.CASE_INSENSITIVE), 2.0, true)), emptyList(),
        )
        val r = SpamWhy.reasons(model, "AX-SHOPXX-S", "Claim your reward today", mapOf("today" to 1.0), reportedByYou = false)
        assertEquals(listOf("Matches a known scam pattern: \u201CClaim your\u201D.", "Uses words that are common in spam: claim, today, reward."), r)
    }

    @Test fun namesTheBlockRuleThatCaughtIt() {
        val rule = BlockRule("r", BlockKind.WORD, "cashback")
        val r = SpamWhy.reasons(null, "AX-SHOPXX-S", "Get cashback now", emptyMap(), reportedByYou = false, rule = rule)
        assertEquals("Matches your block rule: Word \u201Ccashback\u201D.", r.first())
        assertTrue(r.size > 1)
    }
}
