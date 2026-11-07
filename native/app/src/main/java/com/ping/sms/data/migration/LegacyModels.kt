package com.ping.sms.data.migration

/** The localStorage keys of the old (web) app, exactly as written by src/context/SMSContext.tsx, setupFlag.ts and appLog.ts. */
object LegacyKeys {
    const val CONVERSATIONS = "gm_sms_conversations_v2"
    const val MESSAGES = "gm_sms_messages_v2"
    const val CONTACTS = "gm_sms_contacts_v2"
    const val SETTINGS = "gm_sms_settings_v2"
    const val CONTACT_PHOTOS = "gm_sms_contact_photos_v1"
    const val BUSINESS_PHOTOS = "gm_sms_business_photos_v1"
    const val SETUP_DONE = "ping_setup_done_v1"
    const val RESTRICTED_ACK = "ping_restricted_ack_v1"
    /** read only to report what is NOT migrated (the in-app log is rebuilt from scratch) */
    const val APP_LOG = "ping_applog_v1"

    val migrated = listOf(CONVERSATIONS, MESSAGES, CONTACTS, SETTINGS, CONTACT_PHOTOS, BUSINESS_PHOTOS, SETUP_DONE, RESTRICTED_ACK)
    val all = migrated + APP_LOG
}

/** SharedPreferences of the old native layer (PaddhuInbox.java, PingSmsPlugin.java): `ping_paddhu` and `ping_setup`. */
data class LegacyPrefs(
    val paddhuAutoSend: Boolean? = null,
    val paddhuLastSentAt: Long? = null,
    val paddhuLastError: String? = null,
    /** the outbox: a string set of JSON texts, each a one-message Paddhu export */
    val paddhuOutbox: Set<String> = emptySet(),
    /** `asked_sms`, `asked_contacts`, `asked_notifications` of `ping_setup` */
    val askedGroups: Set<String> = emptySet(),
)

/** Everything the old app left on the phone. Values are the raw strings (null = key absent). */
data class LegacySnapshot(val local: Map<String, String?>, val prefs: LegacyPrefs)

/** Where the old data is read from (the WebView's localStorage and SharedPreferences on a phone; a fake in tests). */
interface LegacyStorage {
    suspend fun read(): LegacySnapshot
}
