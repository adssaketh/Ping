package com.ping.sms.ui.settings

import com.ping.sms.data.settings.EdgeBlurLevel
import com.ping.sms.data.settings.EdgeEffect
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Rules of `SettingsModal.tsx` that are plain logic, kept apart from the screen so they can be tested.
 * They were React code (no original function to take golden vectors from), so the tests encode the rules as READ from the code.
 */
object SettingsRules {
    // ---- Send to Paddhu Pusthakam: date range (SettingsModal.tsx lines 108-141) ----
    enum class QuickRange { Month, Year, All }

    /** Initial "From": 30 days back; initial "To": today. */
    fun defaultFrom(today: LocalDate): LocalDate = today.minusDays(30)

    /** `setPaddhuQuickRange`: this month = 1st of the month, this year = 1 Jan, all time = 1 Jan 2000; "To" is always today. */
    fun quickRange(kind: QuickRange, today: LocalDate): Pair<LocalDate, LocalDate> = when (kind) {
        QuickRange.Month -> today.withDayOfMonth(1) to today
        QuickRange.Year -> LocalDate.of(today.year, 1, 1) to today
        QuickRange.All -> LocalDate.of(2000, 1, 1) to today
    }

    data class Range(val fromMs: Long, val toMs: Long, val valid: Boolean)

    /** `paddhuRange`: from 00:00:00 of the first local day to 23:59:59.999 of the last; valid when from <= to. */
    fun range(from: LocalDate, to: LocalDate, zone: ZoneId): Range {
        val f = from.atStartOfDay(zone).toInstant().toEpochMilli()
        val t = to.atTime(23, 59, 59, 999_000_000).atZone(zone).toInstant().toEpochMilli()
        return Range(f, t, f <= t)
    }

    /** Count of the hand-over: business senders only (no phone numbers) and only real money movements (`isTransactionSms`). */
    fun exportCount(rows: List<com.ping.sms.data.db.PaddhuCandidate>): Int =
        rows.count { !com.ping.sms.domain.Phone.isPhoneNumber(it.address) && com.ping.sms.domain.TransactionDetector.isTransactionSms(it.text) }

    /** Text next to the send button (no plural handling in the old app: "1 transaction messages"). */
    fun countText(valid: Boolean, count: Int): String =
        if (valid) "$count transaction messages in this range" else "Check the dates"

    fun sendEnabled(busy: Boolean, valid: Boolean, count: Int): Boolean = !busy && valid && count > 0

    // ---- Automatic hand-over status line (lines 1186-1196) ----
    data class PaddhuStatus(val installed: Boolean, val lastSentAtMs: Long, val pending: Int, val lastError: String)

    private val lastSentFormat = DateTimeFormatter.ofPattern("d/M/yyyy, h:mm:ss a", Locale.ENGLISH)

    /** Like `toLocaleString()` in en-IN: "7/11/2026, 7:53:00 am". Other phone locales are UNKNOWN (the old text followed the WebView locale). */
    fun lastSentLabel(ms: Long, zone: ZoneId): String =
        lastSentFormat.format(java.time.Instant.ofEpochMilli(ms).atZone(zone)).replace("AM", "am").replace("PM", "pm")

    fun paddhuStatusLine(s: PaddhuStatus, zone: ZoneId): String = buildString {
        append(
            when {
                !s.installed -> "Paddhu Pusthakam is not installed on this phone."
                s.lastSentAtMs > 0 -> "Last message sent ${lastSentLabel(s.lastSentAtMs, zone)}."
                else -> "Nothing sent yet. The next bank message will go over."
            },
        )
        if (s.pending > 0) append(" ${s.pending} waiting because Paddhu Pusthakam could not be reached.")
        if (s.lastError.isNotEmpty()) append(" Last problem: ${s.lastError}")
    }

    // ---- Message organization: which controls show (lines 508-560) ----
    fun showBlurStrength(e: EdgeEffect) = e == EdgeEffect.BLUR
    fun showFadeHeight(e: EdgeEffect) = e != EdgeEffect.OFF

    /** The old chips showed "Medium" when the stored blur level was off or missing. */
    fun blurChipValue(level: EdgeBlurLevel): EdgeBlurLevel = if (level == EdgeBlurLevel.OFF) EdgeBlurLevel.MEDIUM else level

    // Glass transparency slider: shows 100 - opacity, range 5..80 step 1 (lines 599-616)
    const val TransparencyMin = 5
    const val TransparencyMax = 80
    fun transparencyOf(glassOpacity: Int): Int = 100 - glassOpacity
    fun opacityOf(transparency: Int): Int = 100 - transparency.coerceIn(TransparencyMin, TransparencyMax)

    // ---- Notifications / spam / links texts ----
    fun tappableLinksText(on: Boolean): String =
        if (on) "On: web links in messages are underlined and can be tapped. Ping asks before opening one in your browser."
        else "Off: links stay plain text and cannot be tapped. You can still copy a message and paste the link yourself."

    fun learnedText(count: Int): String =
        if (count == 0) "Nothing yet. Not spam and Report spam teach Ping on this phone."
        else "$count words adjusted, stored only on this phone"

    fun blockedTitle(count: Int) = "Blocked Numbers ($count)"

    // ---- Backup sections ----
    val BackupSections: List<Pair<String, String>> = listOf(
        "personal" to "Personal", "transactions" to "Transactions", "services" to "Services", "promotions" to "Promotions",
    )

    fun backupLabel(label: String, count: Int) = "$label ($count)"
    fun backupEnabled(busy: Boolean, count: Int) = !busy && count > 0

    // ---- Footer ----
    fun versionLine(name: String?, code: Int?): String =
        (if (name != null && code != null) "Version $name (build $code)" else "Version 2.2") + " · Material You Design 3"

    // ---- Default SMS card ----
    fun defaultSmsText(isDefault: Boolean) =
        if (isDefault) "Ping handles all incoming carrier SMS and native messaging."
        else "Set Ping as default to send real SMS and read SIM messages directly."

    fun notDefaultPackageLine(pkg: String?): String? = pkg?.takeIf { it.isNotEmpty() }?.let { "Android lists $it as the default." }

    /** Profile name field is capped at 40 characters (`slice(0, 40)`). */
    fun clampName(raw: String) = raw.take(40)
}
