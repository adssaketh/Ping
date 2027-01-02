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

    @Test fun splitSeparatesWhatIsDoneFromWhatIsIgnored() {
        val bill = read("Your HDFC Bank credit card bill of Rs 500 is due on 05-01-2027.")!!
        val parcel = read("Your order is out for delivery today.", sender = "VM-AMZNIN-S")!!.copy(conversationId = "c2")
        val trip = read("Your train ticket is confirmed. PNR 1234567890. Date of journey 12-01-2027.", sender = "AD-IRCTCI-S")!!.copy(conversationId = "c3")
        val today = LocalDate.of(2026, 12, 30)
        val all = listOf(bill, parcel, trip)

        val s = Reminders.split(all, setOf(Reminders.doneKey(bill.key), parcel.key), emptySet(), today)
        assertEquals(listOf(trip.key), s.active.map { it.key })
        assertEquals(listOf(bill.key), s.done.map { it.key })
        assertEquals(listOf(parcel.key), s.ignored.map { it.key })

        // both stored for one reminder: done wins; nothing is listed twice
        val both = Reminders.split(all, setOf(Reminders.doneKey(bill.key), bill.key), emptySet(), today)
        assertEquals(listOf(bill.key), both.done.map { it.key }); assertEquals(0, both.ignored.size)
        assertEquals(2, both.active.size)

        // a spam chat shows nowhere, and a reminder that is no longer worth showing is not in "done" either
        assertEquals(2, Reminders.split(all, emptySet(), setOf("c2"), today).active.size)
        assertEquals(0, Reminders.split(listOf(bill), setOf(Reminders.doneKey(bill.key)), emptySet(), LocalDate.of(2027, 2, 1)).done.size)
    }

    @Test fun snoozeHidesUntilTheDayAndThenComesBack() {
        val bill = read("Your HDFC Bank credit card bill of Rs 500 is due on 05-01-2027.")!!
        val today = LocalDate.of(2026, 12, 30)
        val snoozed = setOf(Reminders.snoozeKey(bill.key, LocalDate.of(2027, 1, 2))) // the key itself contains "|"

        val before = Reminders.split(listOf(bill), snoozed, emptySet(), today)
        assertEquals(0, before.active.size)
        assertEquals(listOf(bill.key), before.snoozed.map { it.key })
        assertEquals(LocalDate.of(2027, 1, 2), before.snoozedUntil[bill.key])

        // on the day itself it is back in the list
        val back = Reminders.split(listOf(bill), snoozed, emptySet(), LocalDate.of(2027, 1, 2))
        assertEquals(listOf(bill.key), back.active.map { it.key }); assertEquals(0, back.snoozed.size)

        // snoozed twice: the later day counts; done and ignored win over a snooze
        val twice = snoozed + Reminders.snoozeKey(bill.key, LocalDate.of(2027, 1, 4))
        assertEquals(LocalDate.of(2027, 1, 4), Reminders.split(listOf(bill), twice, emptySet(), today).snoozedUntil[bill.key])
        val done = Reminders.split(listOf(bill), snoozed + Reminders.doneKey(bill.key), emptySet(), today)
        assertEquals(listOf(bill.key), done.done.map { it.key }); assertEquals(0, done.snoozed.size)

        // waking early: every snooze entry of that reminder is found, and no other reminder's
        assertEquals(twice.toList().sorted(), Reminders.snoozeKeysOf(twice + Reminders.snoozeKey("other|BILL|2027-01-05|", LocalDate.of(2027, 1, 2)), bill.key).sorted())
        // garbage never hides anything
        assertEquals(1, Reminders.split(listOf(bill), setOf("~snz|not-a-date|${bill.key}", "~snz|"), emptySet(), today).active.size)
    }

    @Test fun pnrIsOnlyForTrips() {
        val trip = read("Your train ticket is confirmed. PNR 1234567890. Date of journey 12-01-2027.", sender = "AD-IRCTCI-S")!!
        assertEquals("1234567890", Reminders.pnrOf(trip))
        assertNull(Reminders.pnrOf(read("Your HDFC Bank credit card bill of Rs 500 is due on 05-01-2027.")!!))
    }

    @Test fun groupsByHowSoonTheDayIs() {
        val bill = read("Your HDFC Bank credit card bill of Rs 500 is due on 05-01-2027.")!!
        assertEquals(ReminderGroup.OVERDUE, Reminders.group(bill, LocalDate.of(2027, 1, 6)))
        assertEquals(ReminderGroup.TODAY, Reminders.group(bill, LocalDate.of(2027, 1, 5)))
        assertEquals(ReminderGroup.WEEK, Reminders.group(bill, LocalDate.of(2026, 12, 29))) // 7 days away
        assertEquals(ReminderGroup.LATER, Reminders.group(bill, LocalDate.of(2026, 12, 20)))
    }

    @Test fun billsAddUpAndAreWrittenInRupees() {
        val a = read("Your HDFC Bank credit card bill of Rs 12,450.00 is due on 05-01-2027.")!!
        val b = read("Your electricity bill of Rs 840 is due on 5 Jan.")!!
        val none = a.copy(amount = null)
        assertEquals(12450.0, Reminders.amountValue(a)!!, 0.001)
        assertEquals("12450.00", Reminders.plainAmount(a))
        assertEquals(null, Reminders.amountValue(none))
        assertEquals(13290.0, Reminders.amountDue(listOf(a, b, none)), 0.001)
        assertEquals("\u20B90", Reminders.rupees(0.0))
        assertEquals("\u20B9999", Reminders.rupees(999.0))
        assertEquals("\u20B912,450", Reminders.rupees(12450.0))
        assertEquals("\u20B91,00,000", Reminders.rupees(100000.0))
        assertEquals("\u20B912,45,000", Reminders.rupees(1245000.0))
        assertEquals("\u20B9840.50", Reminders.rupees(840.5))
    }
}
