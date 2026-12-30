package com.ping.sms.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Ping's own storage. The phone's SMS store stays the SOURCE OF TRUTH for message content (master prompt A8); Room holds
 * (1) a rebuildable mirror of it so lists open instantly and scroll without touching the provider, and
 * (2) everything that exists only in Ping: pins, archives, blocks, stars, drafts, scheduled / unsent messages, pictures,
 * spam learning, the Paddhu outbox. Ids keep the OLD app's formats so migrated state maps one to one.
 */

/** A conversation. `id` is "conv-dev-<threadId>" for a thread in the phone's SMS store, "conv-<millis>" for a chat started in Ping. */
@Entity(tableName = "conversation", indices = [Index("lastMessageTimestamp"), Index("phoneKey"), Index("threadId")])
data class ConversationEntity(
    @PrimaryKey val id: String,
    /** thread_id in the phone's SMS store (null for a chat that only exists in Ping so far) */
    val threadId: String?,
    /** the raw address of the first message: "AX-AXISBK-S", "+919876543210" (shown as the title unless a contact matches) */
    val address: String,
    /** contact name, or the address (old `contactName`) */
    val displayName: String,
    /** Phone.key(address) for phone numbers, "" for sender IDs: matches the same person written differently */
    val phoneKey: String,
    /** personal | transactions | services | promotions */
    val category: String,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isBlocked: Boolean = false,
    val unreadCount: Int = 0,
    val draftText: String? = null,
    val lastMessageText: String? = null,
    val lastMessageTimestamp: Long = 0L,
    /** SIM subscription the last incoming message arrived on (-1/unknown stored as null) */
    val subscriptionId: Int? = null,
)

/** One message. `id` is "m-dev-<smsId>" for a message of the phone's SMS store (old app's id), "m-..." for one made in Ping. */
@Entity(
    tableName = "message",
    foreignKeys = [ForeignKey(entity = ConversationEntity::class, parentColumns = ["id"], childColumns = ["conversationId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["conversationId", "timestamp"]), Index("smsId"), Index("isStarred"), Index("isScheduled"), Index("timestamp")],
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    /** `_id` in the phone's SMS store (null for a message that only exists in Ping: scheduled, failed, unsent) */
    val smsId: String?,
    /** raw address of this message as the phone stores it (null for a message made in Ping) */
    val address: String? = null,
    val isMine: Boolean,
    val text: String,
    val timestamp: Long,
    /** sending | sent | delivered | failed */
    val status: String,
    /** provider's `read` flag (received messages) */
    val isRead: Boolean = true,
    val isStarred: Boolean = false,
    val isScheduled: Boolean = false,
    val scheduledFor: Long? = null,
    val subscriptionId: Int? = null,
)

/** A contact (one entry per number). Contacts read from the phone are re-synced; `isManual` ones were added inside Ping. */
@Entity(tableName = "contact", indices = [Index("phoneKey"), Index("deviceContactId")])
data class ContactEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phoneNumber: String,
    val phoneKey: String,
    val deviceContactId: String? = null,
    val photoFileId: String? = null,
    val isManual: Boolean = false,
    /** order in the phone's list (name order); when one number has two names the later one wins, like before */
    val position: Int = 0,
)

/**
 * A stored picture: the user's profile photo, a picture the user picked for a business, or a contact photo read from the
 * phone. Kept as small JPEG/PNG bytes; list queries never select the bytes.
 */
@Entity(tableName = "picture", primaryKeys = ["kind", "key"])
data class PictureEntity(
    /** PROFILE | PROFILE_SOURCE | BUSINESS | CONTACT (see [PictureKind]) */
    val kind: String,
    /** "me" for the profile, the business key ("AXISBK") or the contact's id on the phone */
    val key: String,
    /** CONTACT: the phone's photo file id (to know when it changed) */
    val fileId: String? = null,
    val mime: String,
    @ColumnInfo(typeAffinity = ColumnInfo.BLOB) val bytes: ByteArray,
) {
    override fun equals(other: Any?) = other is PictureEntity && kind == other.kind && key == other.key && fileId == other.fileId && mime == other.mime && bytes.contentEquals(other.bytes)
    override fun hashCode() = 31 * (31 * kind.hashCode() + key.hashCode()) + bytes.contentHashCode()
}

object PictureKind {
    const val PROFILE = "PROFILE"
    const val PROFILE_SOURCE = "PROFILE_SOURCE"
    const val BUSINESS = "BUSINESS"
    const val CONTACT = "CONTACT"
    const val PROFILE_KEY = "me"
}

/** A sender the user marked "Not spam" (ALLOW) or "Report spam" (BLOCK). `senderKey` as in the old `senderKey()`. */
@Entity(tableName = "spam_sender")
data class SpamSenderEntity(@PrimaryKey val senderKey: String, /** ALLOW | BLOCK */ val verdict: String)

/** One word score learned from the user's Not spam / Report spam taps (stored only on this phone). */
@Entity(tableName = "spam_learned")
data class SpamLearnedEntity(@PrimaryKey val word: String, val weight: Double)

/** A year of older messages the user loaded with "Show more" (loaded again after every launch). */
@Entity(tableName = "loaded_year")
data class LoadedYearEntity(@PrimaryKey val year: Int)

/**
 * Hand-over queue to Paddhu Pusthakam (master prompt A5.2 item 3). Every bank message is stored BEFORE the first attempt,
 * de-duplicated by `smsId` (the id Paddhu de-duplicates on), and never dropped silently: it leaves the queue only when
 * Paddhu confirmed it. Delivery logic (WorkManager, backoff) comes in Phase 6.
 */
@Entity(tableName = "paddhu_outbox", indices = [Index("state"), Index("date")])
data class OutboxEntity(
    /** PaddhuIds.smsId(body, date): "n<millis>-<hex hash>" */
    @PrimaryKey val smsId: String,
    /** the exact JSON that was / will be sent (byte-compatible with the old app, master prompt A5.1) */
    val json: String,
    /** raw sender, exactly as received (never normalised) */
    val address: String,
    /** SMS timestamp (Telephony.Sms.DATE) */
    val date: Long,
    val createdAt: Long,
    /** PENDING | DELIVERED */
    val state: String = OutboxState.PENDING,
    val attempts: Int = 0,
    val lastAttemptAt: Long? = null,
    val lastError: String? = null,
    val deliveredAt: Long? = null,
)

object OutboxState {
    const val PENDING = "PENDING"
    const val DELIVERED = "DELIVERED"
}

/** A message the user deleted, kept for [com.ping.sms.data.sms.SmsRepository.BIN_DAYS] days so it can be restored. Only messages that were in the phone's SMS store. */
@Entity(tableName = "trash_message")
data class TrashEntity(
    /** the message id it had (`m-dev-<smsId>`) */
    @PrimaryKey val id: String,
    val address: String,
    val body: String,
    val date: Long,
    val isSent: Boolean,
    val deletedAt: Long,
)

/** The user's answer to a reminder ("Mark as paid", "Ignore"). `key` is [com.ping.sms.domain.Reminder.key], so a repeated SMS about the same bill stays hidden. */
@Entity(tableName = "reminder_hidden")
data class ReminderHiddenEntity(@PrimaryKey val key: String, val at: Long)

/** A block or allow rule the user wrote ([com.ping.sms.domain.BlockRules]). `kind` is a [com.ping.sms.domain.BlockKind] name; `value` is stored normalised. */
@Entity(tableName = "block_rule", indices = [Index(value = ["kind", "value", "allow"], unique = true)])
data class BlockRuleEntity(@PrimaryKey val id: String, val kind: String, val value: String, val allow: Boolean, val createdAt: Long)

/** "Always put messages from this sender in this tab" ([com.ping.sms.domain.SenderId.tabKey] -> a [com.ping.sms.domain.SmsCategory] key). */
@Entity(tableName = "category_override")
data class CategoryOverrideEntity(@PrimaryKey val senderKey: String, val category: String)
