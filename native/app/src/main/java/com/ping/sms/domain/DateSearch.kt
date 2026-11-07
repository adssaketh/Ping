package com.ping.sms.domain

import java.time.Instant
import java.time.ZoneId
import java.util.regex.Matcher

/** What the search bar understood as a date: "2025", "june", "22 oct 2026", "22/10/2026" ... (numeric dates are day first). */
data class DateCriteria(val year: Int? = null, val month: Int? = null, val day: Int? = null)

data class ParsedSearch(val text: String, val date: DateCriteria?)

/** Port of src/utils/dateSearch.ts. Every step replaces only the FIRST match, like JavaScript's `replace` without /g. */
object DateSearch {
    private val MONTH_NAMES: LinkedHashMap<String, Int> = linkedMapOf(
        "january" to 1, "jan" to 1, "february" to 2, "feb" to 2, "march" to 3, "mar" to 3, "april" to 4, "apr" to 4, "may" to 5,
        "june" to 6, "jun" to 6, "july" to 7, "jul" to 7, "august" to 8, "aug" to 8, "september" to 9, "sept" to 9, "sep" to 9,
        "october" to 10, "oct" to 10, "november" to 11, "nov" to 11, "december" to 12, "dec" to 12,
    )
    private val FULL_MONTHS = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    // JS: Object.keys(...).sort((a, b) => b.length - a.length) (stable sort, longest first)
    private val MONTH_PATTERN = MONTH_NAMES.keys.sortedByDescending { it.length }.joinToString("|")

    private val ISO = JsRegex.compile("\\b(\\d{4})[/\\-.](\\d{1,2})[/\\-.](\\d{1,2})\\b")
    private val DMY = JsRegex.compile("\\b(\\d{1,2})[/\\-.](\\d{1,2})[/\\-.](\\d{2,4})\\b")
    private val DM = JsRegex.compile("\\b(\\d{1,2})[/\\-.](\\d{1,2})\\b")
    private val NAMED = JsRegex.compile("\\b(?:(\\d{1,2})(?:st|nd|rd|th)?\\s+)?($MONTH_PATTERN)\\b(?:\\s+(\\d{1,2})(?:st|nd|rd|th)?(?!\\d))?")
    private val YEAR = JsRegex.compile("\\b(19\\d{2}|20\\d{2})\\b")

    private fun validDay(d: Int) = d in 1..31
    private fun validMonth(m: Int) = m in 1..12

    /** Replaces the first match of [p] in [s] by [replacement] (or leaves it when the callback returns null). */
    private inline fun replaceFirst(s: String, p: java.util.regex.Pattern, handle: (Matcher) -> String?): String {
        val m = p.matcher(s)
        if (!m.find()) return s
        val r = handle(m) ?: return s
        return s.substring(0, m.start()) + r + s.substring(m.end())
    }

    fun parseSearchQuery(raw: String): ParsedSearch {
        var s = " ${JsText.trim(raw).lowercase()} "
        var year: Int? = null
        var month: Int? = null
        var day: Int? = null

        // 2026-10-22  /  2026/10/22
        s = replaceFirst(s, ISO) { m ->
            val y = m.group(1)!!.toInt(); val mo = m.group(2)!!.toInt(); val d = m.group(3)!!.toInt()
            if (validMonth(mo) && validDay(d)) { year = y; month = mo; day = d; " " } else null
        }
        // 22/10/2026  /  22-10-26
        if (year == null) {
            s = replaceFirst(s, DMY) { m ->
                val d = m.group(1)!!.toInt(); val mo = m.group(2)!!.toInt(); val ys = m.group(3)!!
                if (validMonth(mo) && validDay(d) && (ys.length == 2 || ys.length == 4)) {
                    day = d; month = mo; year = if (ys.length == 2) 2000 + ys.toInt() else ys.toInt(); " "
                } else null
            }
        }
        // 22/10  (no year)
        if (month == null) {
            s = replaceFirst(s, DM) { m ->
                val d = m.group(1)!!.toInt(); val mo = m.group(2)!!.toInt()
                if (validMonth(mo) && validDay(d)) { day = d; month = mo; " " } else null
            }
        }
        // "22 october", "october 22", "22nd oct", "june"
        if (month == null) {
            s = replaceFirst(s, NAMED) { m ->
                month = MONTH_NAMES[m.group(2)!!]
                val dayBefore = m.group(1)?.toInt()
                val dayAfter = m.group(3)?.toInt()
                val d = dayBefore ?: dayAfter
                if (d != null && validDay(d)) day = d
                " "
            }
        }
        // 2025
        if (year == null) {
            s = replaceFirst(s, YEAR) { m -> year = m.group(1)!!.toInt(); " " }
        }
        val text = s.replace(Regex("[${JsRegex.WS}]+"), " ").let { JsText.trim(it) }
        val has = year != null || month != null || day != null
        return ParsedSearch(text, if (has) DateCriteria(year, month, day) else null)
    }

    /** Local calendar date of [timestamp] in [zone] against the criteria. */
    fun matchesDate(timestamp: Long, c: DateCriteria, zone: ZoneId): Boolean {
        val d = Instant.ofEpochMilli(timestamp).atZone(zone)
        if (c.year != null && d.year != c.year) return false
        if (c.month != null && d.monthValue != c.month) return false
        if (c.day != null && d.dayOfMonth != c.day) return false
        return true
    }

    /** "June 2026", "22 October 2026", "2026", "June (every year)" ... for the results heading. */
    fun describeDate(c: DateCriteria): String {
        val parts = ArrayList<String>()
        if (c.day != null) parts.add(c.day.toString())
        if (c.month != null) parts.add(FULL_MONTHS[c.month - 1])
        if (c.year != null) parts.add(c.year.toString())
        if (c.year == null && c.month != null && c.day == null) parts.add("(every year)")
        return parts.joinToString(" ")
    }
}
