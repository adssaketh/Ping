package com.ping.sms.data.backup

import com.ping.sms.data.db.ContactEntity
import com.ping.sms.data.db.ConversationEntity
import com.ping.sms.data.db.MessageEntity
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * The backup file (`saveBackupFile` in PingSmsPlugin.java + `backupSmsToFile` in SMSContext.tsx), format version 3, UNCHANGED so a
 * backup of the old app restores here and a backup made here has the same shape:
 * `{"app":"Ping","version":3,"createdAt":ISO,"sms":[{id,threadId,address,body,date,isSent,isRead}...],"section":..,"conversations":[..],"messages":[..],"contacts":[..]}`.
 * The phone's messages are written one row at a time (so a big inbox never sits in memory); the app's own state follows.
 */
object BackupFormat {
    const val VERSION = 3
    /** 80 MB: the old picker refused anything larger. */
    const val MAX_BYTES = 80L * 1024 * 1024
    val SECTIONS = listOf("personal" to "Personal", "transactions" to "Transactions", "services" to "Services", "promotions" to "Promotions")

    fun fileName(section: String?, day: String): String = if (section != null) "ping-sms-backup-$section-$day.json" else "ping-sms-backup-$day.json"

    fun header(createdAtIso: String): String = "{\"app\":\"Ping\",\"version\":$VERSION,\"createdAt\":${JsonPrimitive(createdAtIso)},\"sms\":["

    fun smsRow(id: String, threadId: String, address: String?, body: String?, date: Long, isSent: Boolean, isRead: Boolean): String =
        "{\"id\":${JsonPrimitive(id)},\"threadId\":${JsonPrimitive(threadId)},\"address\":${JsonPrimitive(address ?: "Unknown")},\"body\":${JsonPrimitive(body ?: "")},\"date\":$date,\"isSent\":$isSent,\"isRead\":$isRead}"

    fun conversation(c: ConversationEntity): JsonObject = buildJsonObject {
        put("id", c.id); put("contactName", c.displayName); put("phoneNumber", c.address)
        put("category", c.category); put("isPinned", c.isPinned); put("isArchived", c.isArchived); put("isBlocked", c.isBlocked)
        put("unreadCount", c.unreadCount)
        c.draftText?.let { put("draftText", it) }
        c.lastMessageText?.let { put("lastMessageText", it) }
        put("lastMessageTimestamp", c.lastMessageTimestamp)
        c.subscriptionId?.let { put("subscriptionId", it) }
    }

    fun message(m: MessageEntity): JsonObject = buildJsonObject {
        put("id", m.id); put("conversationId", m.conversationId); put("sender", if (m.isMine) "me" else "them")
        put("text", m.text); put("timestamp", m.timestamp); put("status", m.status)
        if (m.isStarred) put("isStarred", true)
        if (m.isScheduled) { put("isScheduled", true); m.scheduledFor?.let { put("scheduledFor", it) } }
    }

    fun contact(c: ContactEntity): JsonObject = buildJsonObject {
        put("id", c.id); put("name", c.name); put("phoneNumber", c.phoneNumber)
        c.deviceContactId?.let { put("deviceContactId", it) }
        c.photoFileId?.let { put("photoFileId", it) }
    }

    /** The app's own data, after the `sms` list: `],"section":..,"conversations":[..],"messages":[..],"contacts":[..]}`. */
    fun tail(section: String?, conversations: List<ConversationEntity>, messages: List<MessageEntity>, contacts: List<ContactEntity>): String =
        "],\"section\":${if (section == null) JsonNull else JsonPrimitive(section)}," +
            "\"conversations\":${JsonArray(conversations.map(::conversation))},\"messages\":${JsonArray(messages.map(::message))},\"contacts\":${JsonArray(contacts.map(::contact))}}"

    fun savedMessage(count: Int, section: String?): String = "Backed up $count messages${if (section != null) " ($section)" else ""}"
    const val PREPARING = "Preparing your backup..."
    const val CANCELLED = "Backup cancelled"
    const val NOT_VALID = "That file is not a valid Ping backup."
    const val NO_FILE = "No file chosen"
    const val TOO_LARGE = "That file is too large to be a Ping backup"
    const val NEEDS_DEFAULT = " To also put the messages back into your phone, make Ping the default SMS app and restore again."
    const val COULD_NOT_WRITE = " Could not write the messages into your phone's SMS."

    fun restoredConversations(section: String?): String = if (section != null) "Restored your $section conversations in Ping." else "Restored your conversations in Ping."
    fun restoredToPhone(inserted: Int, skipped: Int): String = "Restored $inserted messages to your phone ($skipped were already there)."
}
