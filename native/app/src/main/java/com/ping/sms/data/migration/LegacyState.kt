package com.ping.sms.data.migration

import com.ping.sms.data.db.ContactEntity
import com.ping.sms.data.db.ConversationEntity
import com.ping.sms.data.db.MessageEntity
import com.ping.sms.domain.Phone
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/**
 * The old app's conversation / message / contact JSON (`src/types.ts`) as Room rows. ONE mapping, used by the one-time migration of
 * the old app's data AND by "Restore SMS" (the backup file carries the same JSON), so a backup made by the old app restores here.
 */
object LegacyState {
    private val CATEGORIES = setOf("personal", "transactions", "services", "promotions")
    private val STATUSES = setOf("sending", "sent", "delivered", "failed")

    private fun JsonObject.str(k: String): String? = (this[k] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull
    private fun JsonObject.bool(k: String): Boolean? = (this[k] as? JsonPrimitive)?.booleanOrNull
    private fun JsonObject.lng(k: String): Long? = (this[k] as? JsonPrimitive)?.let { it.longOrNull ?: it.doubleOrNull?.toLong() }
    private fun JsonObject.int(k: String): Int? = lng(k)?.toInt()
    private fun String.removePrefixOrNull(prefix: String): String? = if (startsWith(prefix)) substring(prefix.length) else null

    fun conversation(o: JsonObject): ConversationEntity? {
        val id = o.str("id") ?: return null
        val address = o.str("phoneNumber") ?: ""
        return ConversationEntity(
            id = id,
            threadId = id.removePrefixOrNull("conv-dev-"),
            address = address,
            displayName = o.str("contactName") ?: address,
            phoneKey = if (Phone.isPhoneNumber(address)) Phone.key(address) else "",
            category = o.str("category")?.takeIf { it in CATEGORIES } ?: "services",
            isPinned = o.bool("isPinned") ?: false, isArchived = o.bool("isArchived") ?: false, isBlocked = o.bool("isBlocked") ?: false,
            unreadCount = (o.int("unreadCount") ?: 0).coerceAtLeast(0),
            draftText = o.str("draftText"), lastMessageText = o.str("lastMessageText"),
            lastMessageTimestamp = o.lng("lastMessageTimestamp") ?: 0L,
            subscriptionId = o.int("subscriptionId")?.takeIf { it >= 0 },
        )
    }

    /** conversationId may point to a conversation that does not exist: the caller decides what that means. */
    fun message(o: JsonObject): MessageEntity? {
        val id = o.str("id") ?: return null
        val convId = o.str("conversationId") ?: ""
        val scheduled = o.bool("isScheduled") ?: false
        return MessageEntity(
            id = id, conversationId = convId, smsId = id.removePrefixOrNull("m-dev-"), address = null,
            isMine = o.str("sender") == "me", text = o.str("text") ?: "", timestamp = o.lng("timestamp") ?: 0L,
            status = o.str("status")?.takeIf { it in STATUSES } ?: "delivered",
            isRead = true, isStarred = o.bool("isStarred") ?: false,
            isScheduled = scheduled, scheduledFor = if (scheduled) o.lng("scheduledFor") else null,
        )
    }

    fun contact(o: JsonObject, position: Int): ContactEntity? {
        val id = o.str("id") ?: return null
        val number = o.str("phoneNumber") ?: ""
        return ContactEntity(
            id = id, name = o.str("name") ?: number, phoneNumber = number, phoneKey = Phone.key(number),
            deviceContactId = o.str("deviceContactId")?.takeIf { it.isNotEmpty() }, photoFileId = o.str("photoFileId")?.takeIf { it.isNotEmpty() },
            isManual = id.startsWith("contact-web-"), position = position,
        )
    }
}
