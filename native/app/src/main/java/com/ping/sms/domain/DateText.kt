package com.ping.sms.domain

import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/**
 * Formats a time with an ICU "skeleton" in the phone's locale and time zone. The old app used the WebView's
 * `toLocaleTimeString([], ...)` which is ICU too; on Android the same ICU data is `android.icu` (see [AndroidIcuDates]).
 */
fun interface IcuDates {
    fun format(skeleton: String, epochMs: Long): String
}

/**
 * Port of formatConversationTime / formatMessageDetailTime / formatFullDateTime (src/utils/smsUtils.ts).
 * The JS options map to ICU skeletons: hour+minute -> "jmm", weekday short -> "EEE", month short + day -> "MMMd",
 * month + day + 2-digit year -> "yyMd", weekday + month + day + hour + minute -> "EEEMMMdjmm".
 */
class DateText(
    private val icu: IcuDates,
    private val zone: ZoneId,
    private val locale: Locale = Locale.getDefault(),
    private val now: () -> Long = System::currentTimeMillis,
) {
    /**
     * The old app showed what Chromium's ICU printed: a plain space before AM/PM (newer CLDR data has a narrow no-break
     * space) and, in English (India), lower-case "am"/"pm" ("7:52 am" in the screenshots). Newer ICU data (what the phone
     * or icu4j carries) can differ, so both are pinned here. The en-IN rule is evidence-based (golden vectors and
     * screenshots); other locales are unverified against the old app.
     */
    private val lowerDayPeriod = locale.language == "en" && locale.country == "IN"
    private val dayPeriod = Regex("\\b(AM|PM)\\b")

    private fun fmt(skeleton: String, ms: Long): String {
        val s = icu.format(skeleton, ms).replace('\u202F', ' ')
        return if (lowerDayPeriod) dayPeriod.replace(s) { it.value.lowercase() } else s
    }

    fun formatConversationTime(timestamp: Long): String {
        if (timestamp == 0L) return ""
        val nowMs = now()
        val nowDate = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val date = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
        val diffDays = Math.floorDiv(nowMs - timestamp, 86_400_000L)

        if (nowDate == date) return fmt("jmm", timestamp)
        if (nowDate.minusDays(1) == date) return "Yesterday"
        if (diffDays < 7) return fmt("EEE", timestamp)
        if (nowDate.year == date.year) return fmt("MMMd", timestamp)
        return fmt("yyMd", timestamp)
    }

    fun formatMessageDetailTime(timestamp: Long): String = fmt("jmm", timestamp)

    fun formatFullDateTime(timestamp: Long): String = fmt("EEEMMMdjmm", timestamp)

    /**
     * The small chip between days in a chat (Appendix E3, new in the redesign): "Today", "Yesterday", "Sat, 7 Nov" (this year),
     * "7 Nov 2025" (older). The ICU skeletons "EEEMMMd" / "yMMMd" give "Sat, 7 Nov" / "7 Nov 2025" in English (India); other locales
     * print their own order. NOT verified on the phone yet (the handoff asks for it).
     */
    fun dayChip(timestamp: Long): String {
        val nowDate = Instant.ofEpochMilli(now()).atZone(zone).toLocalDate()
        val date = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
        return when {
            date == nowDate -> "Today"
            date == nowDate.minusDays(1) -> "Yesterday"
            date.year == nowDate.year -> fmt("EEEMMMd", timestamp)
            else -> fmt("yMMMd", timestamp)
        }
    }

    /** "7 Nov 2026" (thread start: "since ..."). */
    fun formatDate(timestamp: Long): String = fmt("yMMMd", timestamp)

    /** True when both timestamps fall on the same calendar day in the phone's time zone. */
    fun sameDay(a: Long, b: Long): Boolean =
        Instant.ofEpochMilli(a).atZone(zone).toLocalDate() == Instant.ofEpochMilli(b).atZone(zone).toLocalDate()
}
