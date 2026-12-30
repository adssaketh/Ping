package com.ping.sms.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class RemindersTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val sent = LocalDate.of(2026, 12, 30).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()

    private fun read(text: String, sender: String = "AX-HDFCBK-S") = Reminders.read("m1", "c1", sender, "HDFC Bank", text, sent, zone)

    @Test fun billWithADay() {
        val r = read("Your HDFC Bank credit card bill of Rs 12,450.00 is due on 05-01-2027. Pay now to avoid late fee.")!!
        assertEquals(ReminderKind.BILL, r.kind); assertEquals(LocalDate.of(2027, 1, 5), r.due); assertEquals("Pay \u20B912,450.00", r.title)
        // no year: a day in early January written on 30 December is next year's
        assertEquals(LocalDate.of(2027, 1, 5), read("Your electricity bill of Rs 840 is due on 5 Jan.")!!.due)
        assertEquals(LocalDate.of(2027, 1, 5), read("Bill due: Jan 5. Amount Rs 840")!!.due)
    }

    @Test fun receiptsAndBillsWithoutADayAreNotReminders() {
        assertNull(read("Payment of Rs 840 received towards your electricity bill due 05-01-2027. Thank you"))
        assertNull(read("Your bill is due. Pay soon."))
        assertNull(read("Your bill of Rs 500 is due on 05-01-2027", sender = "+919000000009")) // a person, not a company
    }

    @Test fun parcels() {
        val r = read("Your order is out for delivery today. Track: amzn.in/x1", sender = "VM-AMZNIN-S")!!
        assertEquals(ReminderKind.PARCEL, r.kind); assertEquals(LocalDate.of(2026, 12, 30), r.due)
        assertEquals(LocalDate.of(2027, 1, 2), read("Your parcel will be delivered by 02-01-2027.", sender = "VM-AMZNIN-S")!!.due)
        assertNull(read("Your order has been delivered. Rate us.", sender = "VM-AMZNIN-S"))
    }

    @Test fun trips() {
        val r = read("Your train ticket is confirmed. PNR 1234567890. Date of journey 12-01-2027.", sender = "AD-IRCTCI-S")!!
        assertEquals(ReminderKind.TRIP, r.kind); assertEquals(LocalDate.of(2027, 1, 12), r.due); assertEquals("Trip \u00B7 PNR 1234567890", r.title)
        assertNull(read("Your train ticket is cancelled. Refund initiated. PNR 1234567890. Date of journey 12-01-2027.", sender = "AD-IRCTCI-S"))
    }

    @Test fun aScamNeverBecomesAReminder() {
        assertNull(read("Your bill is due on 05-01-2027. Install https://pay-bill.example/app.apk to pay"))
    }

    @Test fun buildKeepsOneReminderPerBillAndHidesWhatTheUserHid() {
        val a = read("Your HDFC Bank credit card bill of Rs 500 is due on 05-01-2027.")!!
        val again = a.copy(messageId = "m0", sentAt = a.sentAt - 86_400_000) // an older SMS about the same bill
        val other = read("Your order is out for delivery today.", sender = "VM-AMZNIN-S")!!.copy(conversationId = "c2")
        val today = LocalDate.of(2026, 12, 30)
        assertEquals(listOf("m1", "m1"), Reminders.build(listOf(a, again, other), emptySet(), emptySet(), today).map { it.messageId })
        assertEquals(listOf(other.key), Reminders.build(listOf(a, again, other), setOf(a.key), emptySet(), today).map { it.key })
        assertEquals(listOf(a.key), Reminders.build(listOf(a, again, other), emptySet(), setOf("c2"), today).map { it.key })
        assertNotNull(Reminders.build(listOf(a), emptySet(), emptySet(), LocalDate.of(2027, 1, 10)).firstOrNull()) // a week of overdue
        assertEquals(0, Reminders.build(listOf(a), emptySet(), emptySet(), LocalDate.of(2027, 1, 13)).size)
    }

    @Test fun dueLabels() {
        val bill = read("Your HDFC Bank credit card bill of Rs 500 is due on 05-01-2027.")!!
        val en = java.util.Locale.ENGLISH
        assertEquals("Due today", Reminders.dueLabel(bill, LocalDate.of(2027, 1, 5), en))
        assertEquals("Due tomorrow", Reminders.dueLabel(bill, LocalDate.of(2027, 1, 4), en))
        assertEquals("Due in 3 days", Reminders.dueLabel(bill, LocalDate.of(2027, 1, 2), en))
        assertEquals("Due on 5 Jan 2027", Reminders.dueLabel(bill, LocalDate.of(2026, 12, 20), en))
        assertEquals("Overdue by 1 day", Reminders.dueLabel(bill, LocalDate.of(2027, 1, 6), en))
        assertEquals("Overdue by 3 days", Reminders.dueLabel(bill, LocalDate.of(2027, 1, 8), en))
    }
}
