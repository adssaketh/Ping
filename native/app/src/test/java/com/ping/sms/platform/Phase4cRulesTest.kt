package com.ping.sms.platform

import org.junit.Assert.*
import org.junit.Test

/** Phase 4c rules: grouping, delivery-report switch, background alarm, Paddhu single message. */
class Phase4cRulesTest {
    @Test fun groupingKeysAndSummaryIdsAreSeparateForQuietTexts() {
        assertEquals("com.ping.sms.MESSAGES", ReceiveRules.groupKey(false))
        assertEquals("com.ping.sms.SPAM", ReceiveRules.groupKey(true))
        assertNotEquals(ReceiveRules.summaryId(false), ReceiveRules.summaryId(true))
        // a summary id never collides with a message's id (0..99999)
        assertTrue(ReceiveRules.summaryId(false) > 99_999 && ReceiveRules.summaryId(true) > 99_999)
        assertEquals("1 new message", ReceiveRules.summaryTitle(1, false))
        assertEquals("4 new messages", ReceiveRules.summaryTitle(4, false))
        assertEquals("2 possible spam texts", ReceiveRules.summaryTitle(2, true))
        assertEquals("AX-AXISBK-S: INR 5 debited", ReceiveRules.summaryLine("AX-AXISBK-S", "INR 5 debited"))
    }

    @Test fun deliveryReportSwitch() {
        assertTrue(SendRules.wantsDeliveryReport(0, 1)) // default: as the old app always did
        assertTrue(SendRules.wantsDeliveryReport(2, 3, enabled = true))
        assertFalse(SendRules.wantsDeliveryReport(0, 1, enabled = false))
        assertFalse(SendRules.wantsDeliveryReport(2, 3, enabled = false))
        assertFalse(SendRules.wantsDeliveryReport(0, 3, enabled = true)) // still the last part only
    }

    @Test fun backgroundAlarmWakesAtTheEarliestScheduledText() {
        assertNull(ScheduleAlarmRules.nextWake(emptyList(), 1_000L))
        assertEquals(9_000L, ScheduleAlarmRules.nextWake(listOf(20_000L, 9_000L, 30_000L), 1_000L))
        // already due: a second from now, never in the past
        assertEquals(1_000L + 1_000L, ScheduleAlarmRules.nextWake(listOf(500L, 800L), 1_000L))
    }

    @Test fun paddhuButtonRules() {
        val bank = "INR 50.00 debited A/c no. XX6372 on 07-11-26. UPI/P2M/242037265935/Manikanta tiffins"
        assertTrue(PaddhuShare.offerButton("AX-AXISBK-S", bank, quiet = false))
        assertFalse(PaddhuShare.offerButton("AX-AXISBK-S", bank, quiet = true)) // spam: no button
        assertFalse(PaddhuShare.offerButton("+919876500006", bank, quiet = false)) // people: no button
        assertFalse(PaddhuShare.offerButton("AX-AXISBK-S", "Your OTP is 482913", quiet = false))
    }

    @Test fun paddhuLongPressIds() {
        assertEquals("1234", PaddhuShare.longPressId("1234", "m-dev-1234"))
        assertEquals("ping-m-1794000000002-ab12c", PaddhuShare.longPressId(null, "m-1794000000002-ab12c"))
    }

    @Test fun isoNowLikeJavaScript() {
        assertEquals("2026-11-10T07:34:54.517Z", PaddhuShare.isoNow(1794296094517L))
    }
}
