package com.ping.sms.platform

import android.app.Activity
import android.provider.Telephony
import org.junit.Assert.*
import org.junit.Test

/** The rules of the send path, read from SmsSender.java, SmsStatusReceiver.java, HeadlessSmsSendService.java and SMSContext.tsx. */
class SendRulesTest {
    private val ok = Activity.RESULT_OK
    private val fail = Activity.RESULT_FIRST_USER // any non-OK code

    @Test fun simChoice() {
        val valid = { id: Int -> id in 1..3 }
        assertEquals(2, SendRules.resolveSubscriptionId(2, valid, 1)) // the conversation's SIM
        assertEquals(1, SendRules.resolveSubscriptionId(null, valid, 1)) // none: the default SMS SIM
        assertEquals(1, SendRules.resolveSubscriptionId(-1, valid, 1))
        assertEquals(1, SendRules.resolveSubscriptionId(9, valid, 1)) // a SIM that is gone: the default
        assertEquals(-1, SendRules.resolveSubscriptionId(9, valid, -1)) // nothing usable
    }

    @Test fun deliveryReportOnTheLastPartOnly() {
        assertTrue(SendRules.wantsDeliveryReport(0, 1))
        assertFalse(SendRules.wantsDeliveryReport(0, 3)); assertFalse(SendRules.wantsDeliveryReport(1, 3)); assertTrue(SendRules.wantsDeliveryReport(2, 3))
    }

    @Test fun sentReports() {
        // single part
        assertEquals(StatusOutcome("sent", Telephony.Sms.MESSAGE_TYPE_SENT, null), SendRules.outcome(SendAction.SENT, ok, 0, 1))
        // multipart: only the last part says "sent"
        assertEquals(StatusOutcome(null, null, null), SendRules.outcome(SendAction.SENT, ok, 0, 3))
        assertEquals(StatusOutcome(null, null, null), SendRules.outcome(SendAction.SENT, ok, 1, 3))
        assertEquals("sent", SendRules.outcome(SendAction.SENT, ok, 2, 3).uiStatus)
        // any failed part fails the whole message
        assertEquals(StatusOutcome("failed", Telephony.Sms.MESSAGE_TYPE_FAILED, null), SendRules.outcome(SendAction.SENT, fail, 0, 3))
        assertEquals("failed", SendRules.outcome(SendAction.SENT, fail, 2, 3).uiStatus)
    }

    @Test fun deliveryReports() {
        assertEquals(StatusOutcome("delivered", null, Telephony.Sms.STATUS_COMPLETE), SendRules.outcome(SendAction.DELIVERED, ok, 2, 3))
        // a failed delivery report only changes the phone's status column; Ping keeps showing "sent"
        assertEquals(StatusOutcome(null, null, Telephony.Sms.STATUS_FAILED), SendRules.outcome(SendAction.DELIVERED, fail, 0, 1))
    }

    @Test fun messageIdLooksLikeTheOldOne() = assertEquals("m-1794000000000-ab12c", SendRules.newMessageId(1_794_000_000_000L, "ab12c"))

    @Test fun respondViaMessageRecipient() {
        // like android.net.Uri.decode: percent-decoding only, a plus sign stays a plus sign
        val dec = { s: String -> java.net.URLDecoder.decode(s.replace("+", "%2B"), "UTF-8") }
        assertEquals("+919876500006", SendRules.respondRecipient("+919876500006", dec))
        assertEquals("+919876500006", SendRules.respondRecipient("+919876500006?body=hi", dec)) // query dropped
        assertEquals("+919876500006", SendRules.respondRecipient("+919876500006,+919876500007", dec)) // first of many
        assertEquals("+919876500006", SendRules.respondRecipient("%2B919876500006", dec)) // percent-decoded
        assertEquals("12345", SendRules.respondRecipient(" 12345 ", dec)) // trimmed
        assertNull(SendRules.respondRecipient("", dec)); assertNull(SendRules.respondRecipient(null, dec)); assertNull(SendRules.respondRecipient("?x=1", dec))
    }

    @Test fun respondViaMessageText() {
        assertEquals("Can't talk now", SendRules.respondText("Can't talk now", "other"))
        assertEquals("from body", SendRules.respondText(null, "from body"))
        assertNull(SendRules.respondText("   ", null)); assertNull(SendRules.respondText(null, null))
    }

    @Test fun dueScheduledTexts() {
        val list = listOf("a" to 1000L, "b" to 5000L, "c" to null, "d" to 2000L)
        assertEquals(listOf("a", "d"), SendRules.dueIds(list, 2000L, emptySet())) // due means time <= now
        assertEquals(listOf("d"), SendRules.dueIds(list, 2000L, setOf("a"))) // never twice
        assertEquals(emptyList<String>(), SendRules.dueIds(list, 999L, emptySet()))
    }
}
