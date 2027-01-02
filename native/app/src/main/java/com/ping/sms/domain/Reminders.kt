package com.ping.sms.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class ReminderKind { BILL, PARCEL, TRIP }

/** One thing to remember, read from one SMS. [address] is the raw sender; [due] is the day it matters. */
data class Reminder(
    val messageId: String,
    val conversationId: String,
    val kind: ReminderKind,
    val title: String,
    val sender: String,
    val address: String,
    val due: LocalDate,
    val amount: String?,
    val sentAt: Long,
) {
    /** The same bill announced twice (a second SMS a few days later) has the same key, so one tap hides both. */
    val key: String get() = "${SpamScorer.senderKey(address)}|$kind|$due|${amount ?: ""}"
}

/**
 * Finds bills, parcels and trips in SMS of registered business senders. A message is a reminder only when it also has a day it is
 * about, and never when it is a receipt, a delivery that already happened or a scam ([ScamSigns]).
 *
 * shortcut: English and Hinglish wording only, no notifications; add other languages when real messages in them are missed.
 */
object Reminders {
    private fun rx(p: String) = Regex(p, RegexOption.IGNORE_CASE)

    private val BILL_WORD = rx("""\b(?:bill|premium|emi|instal+ments?|outstanding|statement|due)\b""")
    private val DUE_WORD = rx("""\b(?:due|pay (?:by|before|on)|payable|last date|overdue|unpaid)\b""")
    private val PAID = rx("""\b(?:received|successful(?:ly)?|paid|thank you for (?:your )?payment|credited|debited|has been (?:paid|debited|received))\b""")
    private val PARCEL_WORD = rx("""\b(?:out for delivery|will be delivered|to be delivered|expected (?:delivery|by|on)|delivery (?:is )?(?:scheduled|expected)|arriving|arrives)\b""")
    private val DELIVERED = rx("""\b(?:has been delivered|was delivered|delivered successfully|successfully delivered|delivery completed)\b""")
    private val TRIP_WORD = rx("""\b(?:pnr|e-?ticket|boarding pass|flight|train|bus ticket|ticket (?:is )?confirmed|booking (?:is )?confirmed)\b""")
    private val TRIP_WHEN = rx("""\b(?:doj|date of journey|journey|depart(?:ure|s)?|travel|boarding|trip)\b""")
    private val CANCELLED = rx("""\b(?:cancel(?:l?ed)?|refund(?:ed)?|failed)\b""")
    private val AMOUNT = rx("""(?:rs\.?|inr|\u20B9)\s?(\d[\d,]*(?:\.\d{1,2})?)""")
    private val PNR = rx("""\bpnr\s*(?:no\.?|number)?\s*[:\-]?\s*(\d{10})""")
    private val RELATIVE = rx("""\b(today|tomorrow|tmrw)\b""")
    private val CUE = rx("""(?:due|pay|by|before|last date|till|until|journey|doj|depart|travel|deliver|arriv|expect|on)\W*$""")

    private val MONTHS = mapOf(
        "jan" to 1, "january" to 1, "feb" to 2, "february" to 2, "mar" to 3, "march" to 3, "apr" to 4, "april" to 4, "may" to 5,
        "jun" to 6, "june" to 6, "jul" to 7, "july" to 7, "aug" to 8, "august" to 8, "sep" to 9, "sept" to 9, "september" to 9,
        "oct" to 10, "october" to 10, "nov" to 11, "november" to 11, "dec" to 12, "december" to 12,
    )
    private val NUMERIC = rx("""(?<!\d)(\d{1,2})[-/.](\d{1,2})[-/.](\d{4}|\d{2})(?!\d)""")
    private val DAY_MONTH = rx("""(?<!\d)(\d{1,2})(?:st|nd|rd|th)?[ -]([a-z]{3,9})\b(?:[,. -]+(\d{4}|\d{2})(?!\d))?""")
    private val MONTH_DAY = rx("""\b([a-z]{3,9})[ .-]+(\d{1,2})(?:st|nd|rd|th)?\b(?:,? (\d{4}))?""")

    private class Found(val at: Int, val date: LocalDate)

    private fun make(y: String?, m: Int, d: Int, sent: LocalDate): LocalDate? {
        if (m !in 1..12 || d !in 1..31) return null
        val explicit = y?.let { if (it.length == 2) 2000 + it.toInt() else it.toInt() }
        val build = { year: Int -> runCatching { LocalDate.of(year, m, d) }.getOrNull() }
        val first = build(explicit ?: sent.year) ?: return null
        // "5 Jan" in a message of 28 Dec is next year's.
        return if (explicit == null && first < sent.minusDays(45)) build(sent.year + 1) else first
    }

    private fun dates(text: String, sent: LocalDate): List<Found> {
        val out = ArrayList<Found>()
        for (m in NUMERIC.findAll(text)) make(m.groupValues[3], m.groupValues[2].toInt(), m.groupValues[1].toInt(), sent)?.let { out += Found(m.range.first, it) }
        for (m in DAY_MONTH.findAll(text)) {
            val mon = MONTHS[m.groupValues[2].lowercase()] ?: continue
            make(m.groupValues[3].ifEmpty { null }, mon, m.groupValues[1].toInt(), sent)?.let { out += Found(m.range.first, it) }
        }
        for (m in MONTH_DAY.findAll(text)) {
            val mon = MONTHS[m.groupValues[1].lowercase()] ?: continue
            make(m.groupValues[3].ifEmpty { null }, mon, m.groupValues[2].toInt(), sent)?.let { out += Found(m.range.first, it) }
        }
        return out.sortedBy { it.at }
    }

    /** The day the text is about: the first date that follows a word like "due" or "by", else the first date. */
    private fun dayOf(text: String, sent: LocalDate): LocalDate? {
        val all = dates(text, sent)
        return (all.firstOrNull { CUE.containsMatchIn(text.substring(maxOf(0, it.at - 40), it.at)) } ?: all.firstOrNull())?.date
    }

    private fun amountOf(text: String): String? = AMOUNT.find(text)?.groupValues?.get(1)?.trimEnd('.', ',')?.let { "\u20B9$it" }

    /** The reminder this message makes, or null. */
    fun read(id: String, conversationId: String, address: String, name: String, text: String, sentAt: Long, zone: ZoneId): Reminder? {
        if (!SpamScorer.isRegisteredSender(address) || ScamSigns.isScam(address, text)) return null
        val sent = Instant.ofEpochMilli(sentAt).atZone(zone).toLocalDate()
        fun reminder(kind: ReminderKind, title: String, due: LocalDate, amount: String? = null) =
            Reminder(id, conversationId, kind, title, name, address, due, amount, sentAt)

        if (TRIP_WORD.containsMatchIn(text) && TRIP_WHEN.containsMatchIn(text) && !CANCELLED.containsMatchIn(text)) {
            val due = dayOf(text, sent)
            if (due != null && due >= sent.minusDays(1) && due <= sent.plusDays(365)) {
                return reminder(ReminderKind.TRIP, PNR.find(text)?.let { "Trip \u00B7 PNR ${it.groupValues[1]}" } ?: "Trip", due)
            }
        }
        if (PARCEL_WORD.containsMatchIn(text) && !DELIVERED.containsMatchIn(text) && !CANCELLED.containsMatchIn(text)) {
            val relative = RELATIVE.find(text)?.groupValues?.get(1)?.lowercase()
            val due = dayOf(text, sent) ?: when (relative) {
                "today" -> sent
                "tomorrow", "tmrw" -> sent.plusDays(1)
                else -> if (text.contains("out for delivery", true)) sent else null
            }
            if (due != null && due >= sent.minusDays(1) && due <= sent.plusDays(60)) return reminder(ReminderKind.PARCEL, "Parcel arriving", due)
        }
        if (BILL_WORD.containsMatchIn(text) && DUE_WORD.containsMatchIn(text) && !PAID.containsMatchIn(text)) {
            val due = dayOf(text, sent)
            if (due != null && due >= sent.minusDays(30) && due <= sent.plusDays(120)) {
                val amount = amountOf(text)
                return reminder(ReminderKind.BILL, if (amount != null) "Pay $amount" else "Pay bill", due, amount)
            }
        }
        return null
    }

    /** Whether it is still worth showing on [today]: bills stay a week after their day (overdue), parcels a day, trips until the day itself. */
    fun isShown(r: Reminder, today: LocalDate): Boolean = when (r.kind) {
        ReminderKind.BILL -> r.due >= today.minusDays(7)
        ReminderKind.PARCEL -> r.due >= today.minusDays(1)
        ReminderKind.TRIP -> r.due >= today
    }

    /** Newest SMS first in, one reminder per [Reminder.key] out, earliest day first. */
    fun build(candidates: List<Reminder>, hiddenKeys: Set<String>, spamConversations: Set<String>, today: LocalDate): List<Reminder> =
        candidates.asSequence()
            .filter { it.conversationId !in spamConversations && it.key !in hiddenKeys && isShown(it, today) }
            .distinctBy { it.key }
            .sortedWith(compareBy({ it.due }, { it.kind }))
            .toList()

    /** "Overdue by 2 days", "Due today", "Arriving tomorrow", "Travel on 12 Jan 2027". */
    fun dueLabel(r: Reminder, today: LocalDate, locale: Locale = Locale.getDefault()): String {
        val days = ChronoUnit.DAYS.between(today, r.due)
        val verb = when (r.kind) { ReminderKind.BILL -> "Due"; ReminderKind.PARCEL -> "Arriving"; ReminderKind.TRIP -> "Travel" }
        return when {
            days < 0 && r.kind == ReminderKind.BILL -> "Overdue by ${-days} day${if (days == -1L) "" else "s"}"
            days == -1L -> "Was yesterday"
            days < 0 -> "Was on ${r.due.format(DateTimeFormatter.ofPattern("d MMM", locale))}"
            days == 0L -> "$verb today"
            days == 1L -> "$verb tomorrow"
            days < 7 -> "$verb in $days days"
            else -> "$verb on ${r.due.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale))}"
        }
    }

    /** The key under which "done" is stored next to the ignored ones. A sender key never starts with "~", so the two never meet. */
    fun doneKey(key: String) = "~done|$key"

    private const val SNOOZE = "~snz|"

    /**
     * "Snooze until [until]" is stored as "~snz|2027-01-05|<key>" in the same table (no migration): the reminder is out of the list
     * until that day and comes back on it. The key keeps its own "|", so the date is the text up to the first one.
     */
    fun snoozeKey(key: String, until: LocalDate) = "$SNOOZE$until|$key"

    /** Every snooze entry stored for [key] (more than one when it was snoozed again), so "Wake now" can remove them all. */
    fun snoozeKeysOf(stored: Collection<String>, key: String): List<String> =
        stored.filter { it.startsWith(SNOOZE) && it.removePrefix(SNOOZE).substringAfter('|') == key }

    /** Reminder key to the latest day it is snoozed until. Entries that do not parse are ignored. */
    private fun snoozeDates(stored: Set<String>): Map<String, LocalDate> {
        val out = HashMap<String, LocalDate>()
        for (s in stored) {
            if (!s.startsWith(SNOOZE)) continue
            val rest = s.removePrefix(SNOOZE)
            val day = runCatching { LocalDate.parse(rest.substringBefore('|')) }.getOrNull() ?: continue
            val key = rest.substringAfter('|', "")
            if (key.isEmpty()) continue
            val old = out[key]
            if (old == null || day.isAfter(old)) out[key] = day
        }
        return out
    }

    private val PNR_IN_TITLE = Regex("""PNR (\d{10})""")

    /** The 10-digit PNR of a trip reminder, for the copy button. */
    fun pnrOf(r: Reminder): String? = if (r.kind == ReminderKind.TRIP) PNR_IN_TITLE.find(r.title)?.groupValues?.get(1) else null

    /**
     * What the screen shows: [ReminderSplit.active] still needs the user, [ReminderSplit.done] was ticked off ("Mark as paid"),
     * [ReminderSplit.ignored] was wrong or unwanted. A done entry wins over an ignored one. Every list: earliest day first.
     * shortcut: done and ignored share the `reminder_hidden` table (done ones carry the "~done|" prefix), so no database migration is needed.
     */
    fun split(candidates: List<Reminder>, stored: Set<String>, spamConversations: Set<String>, today: LocalDate): ReminderSplit {
        val live = candidates.asSequence()
            .filter { it.conversationId !in spamConversations && isShown(it, today) }
            .distinctBy { it.key }
            .sortedWith(compareBy({ it.due }, { it.kind }))
            .toList()
        val done = live.filter { doneKey(it.key) in stored }
        val ignored = live.filter { it.key in stored && doneKey(it.key) !in stored }
        val settled = (done + ignored).map { it.key }.toSet()
        val pending = live.filter { it.key !in settled }
        val until = snoozeDates(stored)
        val snoozed = pending.filter { until[it.key]?.isAfter(today) == true }
        val snoozedKeys = snoozed.map { it.key }.toSet()
        return ReminderSplit(pending.filter { it.key !in snoozedKeys }, done, ignored, snoozed, until.filterKeys { it in snoozedKeys })
    }

    /** The block of the screen it is listed under: a day in the past is overdue, then today, the next 7 days, later. */
    fun group(r: Reminder, today: LocalDate): ReminderGroup {
        val days = ChronoUnit.DAYS.between(today, r.due)
        return when {
            days < 0 -> ReminderGroup.OVERDUE
            days == 0L -> ReminderGroup.TODAY
            days <= 7 -> ReminderGroup.WEEK
            else -> ReminderGroup.LATER
        }
    }

    /** The amount of a bill as a number, or null when the message names none. */
    fun amountValue(r: Reminder): Double? = r.amount?.removePrefix("\u20B9")?.replace(",", "")?.toDoubleOrNull()

    /** The amount as a bank app wants it typed: "12450.00". */
    fun plainAmount(r: Reminder): String? = r.amount?.removePrefix("\u20B9")?.replace(",", "")

    /** What the bills add up to; bills without an amount count nothing. */
    fun amountDue(bills: List<Reminder>): Double = bills.sumOf { amountValue(it) ?: 0.0 }

    /** "12450" gives "\u20B912,450", "1245000" gives "\u20B912,45,000" (Indian grouping), paise only when there are some. */
    fun rupees(value: Double): String {
        val paise = Math.round(value * 100)
        val whole = (paise / 100).toString()
        val fraction = (paise % 100).toInt()
        val head = whole.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
        val grouped = if (head.isEmpty()) whole else "$head,${whole.takeLast(3)}"
        return "\u20B9" + grouped + if (fraction != 0) ".%02d".format(Locale.ROOT, fraction) else ""
    }
}

/** The blocks of the Reminders screen, in order. */
enum class ReminderGroup(val title: String) { OVERDUE("Overdue"), TODAY("Today"), WEEK("Next 7 days"), LATER("Later") }

/** See [Reminders.split]. A done or ignored reminder is never also snoozed. */
class ReminderSplit(
    val active: List<Reminder>,
    val done: List<Reminder>,
    val ignored: List<Reminder>,
    /** Hidden for now; they come back on the day in [snoozedUntil]. */
    val snoozed: List<Reminder> = emptyList(),
    val snoozedUntil: Map<String, LocalDate> = emptyMap(),
) {
    companion object { val EMPTY = ReminderSplit(emptyList(), emptyList(), emptyList()) }
}
