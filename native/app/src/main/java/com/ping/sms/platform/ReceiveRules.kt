package com.ping.sms.platform

import com.ping.sms.data.settings.PingSettings
import com.ping.sms.domain.OtpExtractor

/** One incoming text, parts already joined (`SmsReceiver.java` / `handleIncomingDeviceSms`). */
data class IncomingSms(val sender: String, val body: String, val timestamp: Long, val subscriptionId: Int)

/** Everything the receive path DECIDES, free of Android so it is unit-tested (the old code spread it over SmsReceiver.java and SMSContext.tsx). */
object ReceiveRules {
    const val CHANNEL_ID = "ping_sms_channel_v2"
    const val SPAM_CHANNEL_ID = "ping_sms_spam_channel"
    const val CHANNEL_NAME = "SMS Notifications"
    const val CHANNEL_DESCRIPTION = "Incoming SMS and OTP alerts"
    const val SPAM_CHANNEL_NAME = "Possible spam"
    const val SPAM_CHANNEL_DESCRIPTION = "Texts Ping suspects are spam. Shown quietly."
    const val ACCENT = 0xFF0B57D0.toInt()
    const val OTP_MAX_AGE_MS = 24L * 60 * 60 * 1000

    /** `SmsReceiver`: the SIM comes from "subscription", else from the framework's extra; -1 when unknown. */
    fun subscriptionId(subscription: Int, subscriptionIndex: Int): Int = if (subscription >= 0) subscription else subscriptionIndex

    /** The web side trimmed sender and body and fell back to "Unknown" / now; the old receiver did not. Storage keeps the raw text (Paddhu ids hash it). */
    fun cleanSender(sender: String?): String = (sender ?: "").trim().ifEmpty { "Unknown" }
    fun cleanBody(body: String?): String = (body ?: "").trim()

    /** Blocked and suspected-spam senders still arrive, but never sound, pop up or show a banner. */
    fun isQuiet(spam: Boolean, blocked: Boolean): Boolean = spam || blocked

    fun title(sender: String, quiet: Boolean): String = if (quiet) "Possible spam \u00B7 $sender" else sender
    fun channelId(quiet: Boolean): String = if (quiet) SPAM_CHANNEL_ID else CHANNEL_ID
    fun copyOtpLabel(otp: String): String = "Copy OTP $otp"

    /** The notification's "Copy OTP" button: found code and not quiet (the old receiver did not look at the "Show Copy OTP" setting; see handoff). */
    fun copyOtpFor(body: String, quiet: Boolean): String? = if (quiet) null else OtpExtractor.extract(body)

    /** The in-app banner (`dispatchIncomingNotification`): only while the app is open. */
    fun showBanner(settings: PingSettings, quiet: Boolean, appOpen: Boolean): Boolean =
        appOpen && !quiet && (settings.showOtpInNotifications || settings.headsUpBannerEnabled)

    /** The in-app chime (`soundFx.playReceived`), played while the app is open. */
    fun playChime(settings: PingSettings, quiet: Boolean, appOpen: Boolean): Boolean = appOpen && !quiet && settings.soundEnabled

    /** `(System.currentTimeMillis() % 100000)`: also the request code of the buttons. */
    fun notificationId(nowMs: Long): Int = (nowMs % 100000).toInt()

    /** `cleanExpiredOtps`: a message with a one-time code older than 24 hours (sent or received, like before). */
    fun isExpiredOtp(text: String, timestamp: Long, nowMs: Long): Boolean = timestamp < nowMs - OTP_MAX_AGE_MS && OtpExtractor.extract(text) != null

    fun cleanedMessage(count: Int): String = "Cleaned $count expired OTP messages."

    // ---- Phase 4c: grouping (new feature, decided by the user on 10 Nov 2026; the old receiver showed one separate notification per text) ----
    const val GROUP_KEY = "com.ping.sms.MESSAGES"
    const val SPAM_GROUP_KEY = "com.ping.sms.SPAM"
    /** Above the range of [notificationId] (0..99999) so a summary never replaces a message. */
    const val SUMMARY_ID = 100001
    const val SPAM_SUMMARY_ID = 100002
    const val SUMMARY_MAX_LINES = 5

    fun groupKey(quiet: Boolean): String = if (quiet) SPAM_GROUP_KEY else GROUP_KEY
    fun summaryId(quiet: Boolean): Int = if (quiet) SPAM_SUMMARY_ID else SUMMARY_ID
    fun summaryTitle(count: Int, quiet: Boolean): String = if (quiet) (if (count == 1) "1 possible spam text" else "$count possible spam texts") else (if (count == 1) "1 new message" else "$count new messages")
    /** One line of the expanded summary: the newest [SUMMARY_MAX_LINES] first. */
    fun summaryLine(title: String, text: String): String = "$title: $text"
}
