package com.ping.sms.domain

import com.ping.sms.Golden
import com.ping.sms.arr
import com.ping.sms.longv
import com.ping.sms.intOrNull
import com.ping.sms.obj
import com.ping.sms.str
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.util.Locale

/** Supplies the ICU for the engine under test: icu4j on the JVM, `android.icu` on a device (see the two subclasses). */
interface IcuProvider {
    fun dates(locale: Locale, zone: ZoneId): IcuDates
    fun collator(locale: Locale): Comparator<String>
}

/**
 * Dates against the old `toLocale*String([])` output, once per (time zone, locale) the generator ran with: the user's
 * phone (Asia/Kolkata, en-IN, which reproduces the screenshots) and New York / en-US (daylight saving, other patterns).
 */
abstract class DateTextGoldenBase(private val provider: IcuProvider) {
    private fun run(file: String, locale: Locale) {
        val g = Golden.load(file).obj()
        val zone = ZoneId.of(g["tz"]!!.str())
        val icu = provider.dates(locale, zone)
        val rows = g["rows"]!!.arr()
        assertTrue(rows.size > 250)
        for (r in rows) {
            val o = r.obj()
            val now = o["now"]!!.longv()
            val t = o["t"]!!.longv()
            val text = DateText(icu, zone, locale) { now }
            val ctx = "${g["tag"]!!.str()} now=$now t=$t"
            assertEquals("conversation $ctx", o["conv"]!!.str(), text.formatConversationTime(t))
            assertEquals("detail $ctx", o["detail"]!!.str(), text.formatMessageDetailTime(t))
            assertEquals("full $ctx", o["full"]!!.str(), text.formatFullDateTime(t))
        }
        val matchTs = g["matchTs"]!!.arr().map { it.longv() }
        for (m in g["matches"]!!.arr()) {
            val o = m.obj()
            val c = o["c"]!!.obj()
            val crit = DateCriteria(c["year"]?.intOrNull(), c["month"]?.intOrNull(), c["day"]?.intOrNull())
            val expected = o["ts"]!!.arr().map { it.longv() }
            assertEquals("matchesDate $crit in ${zone.id}", expected, matchTs.filter { DateSearch.matchesDate(it, crit, zone) })
        }
    }

    @Test fun indiaEnIn() = run("dates-ist-enin.json", Locale.forLanguageTag("en-IN"))
    @Test fun newYorkEnUs() = run("dates-ny-enus.json", Locale.forLanguageTag("en-US"))

    /** Strings read off the screenshots of the user's phone (Ping inbox, 7 Nov 2026). */
    @Test fun screenshotStrings() {
        val zone = ZoneId.of("Asia/Kolkata")
        val icu = provider.dates(Locale.forLanguageTag("en-IN"), zone)
        fun ms(y: Int, m: Int, d: Int, hh: Int, mm: Int) = java.time.ZonedDateTime.of(y, m, d, hh, mm, 0, 0, zone).toInstant().toEpochMilli()
        val text = DateText(icu, zone, Locale.forLanguageTag("en-IN")) { ms(2026, 11, 7, 14, 17) }
        assertEquals("7:52 am", text.formatConversationTime(ms(2026, 11, 7, 7, 52)))
        assertEquals("Thu", text.formatConversationTime(ms(2026, 11, 5, 9, 0)))
        assertEquals("3/2/25", text.formatConversationTime(ms(2025, 2, 3, 9, 0)))
        assertEquals("28/11/24", text.formatConversationTime(ms(2024, 11, 28, 9, 0)))
        assertEquals("9/2/21", text.formatConversationTime(ms(2021, 2, 9, 9, 0)))
        assertEquals("Sat, 7 Nov, 12:10 pm", text.formatFullDateTime(ms(2026, 11, 7, 12, 10)))
        assertEquals("Sun, 4 May, 4:05 pm", text.formatFullDateTime(ms(2025, 5, 4, 16, 5)))
    }
}

abstract class ContactSearchGoldenBase(private val provider: IcuProvider) {
    @Test fun searchAndDedupeMatchTypeScript() {
        val g = Golden.load("contacts.json").obj()
        val contacts = g["contacts"]!!.arr().map { val o = it.obj(); ContactRecord(o["id"]!!.str(), o["name"]!!.str(), o["phoneNumber"]!!.str()) }
        val search = ContactSearch(provider.collator(Locale.forLanguageTag("en-IN")))
        assertEquals("dedupe", g["dedupe"]!!.arr().map { it.str() }, search.dedupe(contacts).map { it.id })
        var nonEmpty = 0
        for (q in g["queries"]!!.arr()) {
            val o = q.obj()
            val expected = o["ids"]!!.arr().map { it.str() }
            if (expected.isNotEmpty()) nonEmpty++
            assertEquals("query '${o["q"]!!.str()}'", expected, search.search(contacts, o["q"]!!.str()).map { it.id })
        }
        assertTrue(nonEmpty > 30)
    }
}
