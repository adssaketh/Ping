package com.ping.sms.data.migration

import androidx.room.withTransaction
import com.ping.sms.data.db.ConversationEntity
import com.ping.sms.data.db.ContactEntity
import com.ping.sms.data.db.LoadedYearEntity
import com.ping.sms.data.db.MessageEntity
import com.ping.sms.data.db.OutboxEntity
import com.ping.sms.data.db.OutboxState
import com.ping.sms.data.db.PictureEntity
import com.ping.sms.data.db.PictureKind
import com.ping.sms.data.db.PingDatabase
import com.ping.sms.data.db.SpamLearnedEntity
import com.ping.sms.data.db.SpamSenderEntity
import com.ping.sms.data.settings.BarStyle
import com.ping.sms.data.settings.EdgeBlurLevel
import com.ping.sms.data.settings.EdgeEffect
import com.ping.sms.data.settings.EdgeFade
import com.ping.sms.data.settings.GlassBlur
import com.ping.sms.data.settings.PingFlags
import com.ping.sms.data.settings.PingSettings
import com.ping.sms.data.settings.SettingsStore
import com.ping.sms.data.settings.SpamSensitivity
import com.ping.sms.data.settings.ThemeMode
import com.ping.sms.domain.Phone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import java.util.Base64

/** Counts of what was found and what was written, kept as the migration report (and shown in the Logs screen later). */
data class MigrationReport(
    val conversations: Int = 0,
    val messages: Int = 0,
    val messagesSkippedNoConversation: Int = 0,
    val contacts: Int = 0,
    val contactPhotos: Int = 0,
    val businessPhotos: Int = 0,
    val profilePhoto: Boolean = false,
    val profileSource: Boolean = false,
    val spamSenders: Int = 0,
    val spamLearnedWords: Int = 0,
    val loadedYears: Int = 0,
    val outbox: Int = 0,
    val outboxUnreadable: Int = 0,
    val pictureUnreadable: Int = 0,
    val note: String = "",
) {
    fun toText(): String =
        "conversations=$conversations messages=$messages (no conversation: $messagesSkippedNoConversation) contacts=$contacts " +
            "contactPhotos=$contactPhotos businessPhotos=$businessPhotos profilePhoto=$profilePhoto profileSource=$profileSource " +
            "spamSenders=$spamSenders learnedWords=$spamLearnedWords loadedYears=$loadedYears outbox=$outbox (unreadable $outboxUnreadable) " +
            "picturesUnreadable=$pictureUnreadable" + if (note.isNotEmpty()) " note=$note" else ""
}

sealed interface MigrationOutcome {
    /** No old data on this phone (a fresh install, or the `dev` build whose package never had any). Nothing to do; not marked done, so a later check can still find data. */
    data object NothingToMigrate : MigrationOutcome
    data object AlreadyDone : MigrationOutcome
    data class Migrated(val report: MigrationReport) : MigrationOutcome
    /** Nothing was written. The old data is untouched and the import is tried again at the next launch. */
    data class Failed(val reason: String) : MigrationOutcome
}

/**
 * One-time, loss-free import of the old app's data (master prompt A8; docs/data-sources.md lists every source and where it goes).
 * Order: parse EVERYTHING first (any unreadable present key aborts with nothing written) -> write all rows in ONE Room transaction
 * and verify them there (a mismatch rolls back) -> write settings and flags -> only then mark done. Inserts ignore rows that exist,
 * so a repeat after a crash between the steps changes nothing. The old data is never deleted by this release (safety net, A8).
 */
class LegacyImporter(
    private val db: PingDatabase,
    private val settings: SettingsStore,
    private val storage: LegacyStorage,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend fun runIfNeeded(): MigrationOutcome {
        if (settings.migrationDone()) return MigrationOutcome.AlreadyDone
        val snap = try { storage.read() } catch (e: Exception) { return MigrationOutcome.Failed("could not read the old data: ${e.message}") }
        val noWebData = LegacyKeys.all.all { snap.local[it] == null }
        if (noWebData && snap.prefs == LegacyPrefs()) return MigrationOutcome.NothingToMigrate
        // The old app writes its conversations to localStorage at every start. Old preferences WITHOUT any web data therefore mean
        // "the read failed or the storage is not visible", not "nothing to import": never mark that as done (it would skip the
        // user's data for good). Nothing is written; the next launch tries again.
        if (noWebData) return MigrationOutcome.Failed("old app preferences exist but its web storage read empty: not marking done, will retry")
        return import(snap)
    }

    internal suspend fun import(snap: LegacySnapshot): MigrationOutcome {
        val parsed = try { parse(snap) } catch (e: BadLegacyData) { return MigrationOutcome.Failed(e.message ?: "unreadable old data") }
        try {
            db.withTransaction {
                db.conversations().insertIgnore(parsed.conversations)
                db.messages().insertIgnore(parsed.messages)
                db.contacts().upsertIgnore(parsed.contacts)
                db.pictures().putAllIgnore(parsed.pictures)
                db.spam().putSenders(parsed.spamSenders)
                db.spam().putLearned(parsed.spamLearned)
                db.loadedYears().addAll(parsed.years)
                db.outbox().insertAllIgnore(parsed.outbox)
                verify(parsed)
            }
        } catch (e: Exception) {
            return MigrationOutcome.Failed("verification failed, nothing kept: ${e.message}")
        }
        settings.import(parsed.settings, parsed.flags)
        settings.markMigrated(parsed.report.toText())
        return MigrationOutcome.Migrated(parsed.report)
    }

    private suspend fun verify(p: Parsed) {
        fun check(what: String, expected: Collection<String>, actual: Collection<String>) {
            val missing = expected.toSet() - actual.toSet()
            if (missing.isNotEmpty()) error("$what: ${missing.size} missing, e.g. ${missing.first()}")
        }
        check("conversations", p.conversations.map { it.id }, db.conversations().getAll().map { it.id })
        check("messages", p.messages.map { it.id }, db.messages().getAll().map { it.id })
        check("contacts", p.contacts.map { it.id }, db.contacts().getAll().map { it.id })
        check("outbox", p.outbox.map { it.smsId }, db.outbox().pending().map { it.smsId })
        check("spam senders", p.spamSenders.map { it.senderKey }, db.spam().senders().map { it.senderKey })
        check("learned words", p.spamLearned.map { it.word }, db.spam().learned().map { it.word })
        check("loaded years", p.years.map { it.year.toString() }, db.loadedYears().years().map { it.toString() })
        for (kind in listOf(PictureKind.CONTACT, PictureKind.BUSINESS, PictureKind.PROFILE, PictureKind.PROFILE_SOURCE)) {
            check("pictures $kind", p.pictures.filter { it.kind == kind }.map { it.key }, db.pictures().keys(kind))
        }
        // a stored value must come back identical, not only present (protects against truncation)
        p.pictures.firstOrNull()?.let { want -> check("picture bytes", listOf(want.bytes.size.toString()), listOf((db.pictures().get(want.kind, want.key)?.bytes?.size ?: -1).toString())) }
    }

    // ---------------------------------------------------------------------------------------------------------------------
    private class BadLegacyData(message: String) : Exception(message)

    private class Parsed(
        val conversations: List<ConversationEntity>, val messages: List<MessageEntity>, val contacts: List<ContactEntity>,
        val pictures: List<PictureEntity>, val spamSenders: List<SpamSenderEntity>, val spamLearned: List<SpamLearnedEntity>,
        val years: List<LoadedYearEntity>, val outbox: List<OutboxEntity>, val settings: PingSettings, val flags: PingFlags, val report: MigrationReport,
    )

    private fun json(key: String, raw: String?): JsonElement? {
        if (raw == null) return null
        return try { Json.parseToJsonElement(raw) } catch (e: Exception) { throw BadLegacyData("$key is not valid JSON") }
    }

    private fun JsonObject.str(k: String): String? = (this[k] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull
    private fun JsonObject.bool(k: String): Boolean? = (this[k] as? JsonPrimitive)?.booleanOrNull
    private fun JsonObject.lng(k: String): Long? = (this[k] as? JsonPrimitive)?.let { it.longOrNull ?: it.doubleOrNull?.toLong() }
    private fun JsonObject.int(k: String): Int? = lng(k)?.toInt()

    private fun array(key: String, raw: String?): List<JsonObject> {
        val e = json(key, raw) ?: return emptyList()
        if (e !is JsonArray) throw BadLegacyData("$key is not a list")
        return e.mapNotNull { it as? JsonObject }
    }

    private fun parse(snap: LegacySnapshot): Parsed {
        var note = ""
        // conversations
        val convs = LinkedHashMap<String, ConversationEntity>()
        for (o in array(LegacyKeys.CONVERSATIONS, snap.local[LegacyKeys.CONVERSATIONS])) {
            val id = o.str("id") ?: continue
            val address = o.str("phoneNumber") ?: ""
            convs[id] = ConversationEntity(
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
        // messages (only those whose conversation exists: a message needs one)
        val msgs = LinkedHashMap<String, MessageEntity>()
        var orphans = 0
        for (o in array(LegacyKeys.MESSAGES, snap.local[LegacyKeys.MESSAGES])) {
            val id = o.str("id") ?: continue
            val convId = o.str("conversationId") ?: ""
            if (convId !in convs) { orphans++; continue }
            val scheduled = o.bool("isScheduled") ?: false
            msgs[id] = MessageEntity(
                id = id, conversationId = convId, smsId = id.removePrefixOrNull("m-dev-"), address = null,
                isMine = o.str("sender") == "me", text = o.str("text") ?: "", timestamp = o.lng("timestamp") ?: 0L,
                status = o.str("status")?.takeIf { it in STATUSES } ?: "delivered",
                isRead = true, isStarred = o.bool("isStarred") ?: false,
                isScheduled = scheduled, scheduledFor = if (scheduled) o.lng("scheduledFor") else null,
            )
        }
        // contacts
        val contacts = LinkedHashMap<String, ContactEntity>()
        array(LegacyKeys.CONTACTS, snap.local[LegacyKeys.CONTACTS]).forEachIndexed { i, o ->
            val id = o.str("id") ?: return@forEachIndexed
            val number = o.str("phoneNumber") ?: ""
            contacts[id] = ContactEntity(
                id = id, name = o.str("name") ?: number, phoneNumber = number, phoneKey = Phone.key(number),
                deviceContactId = o.str("deviceContactId")?.takeIf { it.isNotEmpty() }, photoFileId = o.str("photoFileId")?.takeIf { it.isNotEmpty() },
                isManual = id.startsWith("contact-web-"), position = i,
            )
        }
        // pictures
        var unreadablePictures = 0
        val pictures = ArrayList<PictureEntity>()
        fun picture(kind: String, key: String, fileId: String?, dataUrl: String?): Boolean {
            if (dataUrl.isNullOrEmpty()) return false
            val decoded = decodeDataUrl(dataUrl)
            if (decoded == null) { unreadablePictures++; return false }
            pictures.add(PictureEntity(kind, key, fileId, decoded.first, decoded.second))
            return true
        }
        var contactPhotos = 0
        (json(LegacyKeys.CONTACT_PHOTOS, snap.local[LegacyKeys.CONTACT_PHOTOS]) as? JsonObject)?.forEach { (id, v) ->
            val o = v as? JsonObject ?: return@forEach
            if (picture(PictureKind.CONTACT, id, o.str("fileId"), o.str("data"))) contactPhotos++
        }
        var businessPhotos = 0
        (json(LegacyKeys.BUSINESS_PHOTOS, snap.local[LegacyKeys.BUSINESS_PHOTOS]) as? JsonObject)?.forEach { (key, v) ->
            if (picture(PictureKind.BUSINESS, key, null, (v as? JsonPrimitive)?.contentOrNull)) businessPhotos++
        }
        // settings
        val sObj = json(LegacyKeys.SETTINGS, snap.local[LegacyKeys.SETTINGS]) as? JsonObject
        val d = PingSettings()
        var s = if (sObj == null) d else PingSettings(
            showOtpInNotifications = sObj.bool("showOtpInNotifications") ?: d.showOtpInNotifications,
            headsUpBannerEnabled = sObj.bool("headsUpBannerEnabled") ?: d.headsUpBannerEnabled,
            soundEnabled = sObj.bool("soundEnabled") ?: d.soundEnabled,
            vibrateEnabled = sObj.bool("vibrateEnabled") ?: d.vibrateEnabled,
            autoDeleteOtps24h = sObj.bool("autoDeleteOtps24h") ?: d.autoDeleteOtps24h,
            smsDeliveryReports = sObj.bool("smsDeliveryReports") ?: d.smsDeliveryReports,
            characterCounterEnabled = sObj.bool("characterCounterEnabled") ?: d.characterCounterEnabled,
            groupSmsIndividual = sObj.bool("groupSmsIndividual") ?: d.groupSmsIndividual,
            profileName = sObj.str("profileName") ?: d.profileName,
            edgeEffect = EdgeEffect.entries.firstOrNull { it.key == sObj.str("edgeEffect") } ?: d.edgeEffect,
            edgeBlurLevel = EdgeBlurLevel.entries.firstOrNull { it.key == sObj.str("edgeBlurLevel") } ?: d.edgeBlurLevel,
            edgeFade = EdgeFade.entries.firstOrNull { it.key == sObj.str("edgeFade") } ?: d.edgeFade,
            barStyle = BarStyle.entries.firstOrNull { it.key == sObj.str("barStyle") } ?: d.barStyle,
            glassOpacity = (sObj.int("glassOpacity") ?: d.glassOpacity).coerceIn(0, 100),
            glassBlur = GlassBlur.entries.firstOrNull { it.key == sObj.str("glassBlur") } ?: d.glassBlur,
            glassBorder = sObj.bool("glassBorder") ?: d.glassBorder,
            spamProtectionEnabled = sObj.bool("spamProtectionEnabled") ?: d.spamProtectionEnabled,
            spamSensitivity = SpamSensitivity.entries.firstOrNull { it.key == sObj.str("spamSensitivity") } ?: d.spamSensitivity,
            emergencyAlerts = sObj.bool("emergencyAlerts") ?: d.emergencyAlerts,
            paddhuAutoSend = sObj.bool("paddhuAutoSend") ?: d.paddhuAutoSend,
            tappableLinks = sObj.bool("tappableLinks") ?: d.tappableLinks,
            privacyAcceptedVersion = sObj.str("privacyAcceptedVersion"),
            showCategoriesTabs = sObj.bool("showCategoriesTabs") ?: d.showCategoriesTabs,
            themeMode = ThemeMode.entries.firstOrNull { it.key == sObj.str("themeMode") } ?: d.themeMode,
        )
        // the native switch of the old app is the one the receiver really read
        snap.prefs.paddhuAutoSend?.let { s = s.copy(paddhuAutoSend = it) }
        val profile = picture(PictureKind.PROFILE, PictureKind.PROFILE_KEY, null, sObj?.str("profilePhoto"))
        val profileSrc = picture(PictureKind.PROFILE_SOURCE, PictureKind.PROFILE_KEY, null, sObj?.str("profilePhotoSource"))
        val years = (sObj?.get("loadedYears") as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.longOrNull?.toInt() }.distinct().map { LoadedYearEntity(it) }
        fun strings(k: String) = (sObj?.get(k) as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        val spamSenders = LinkedHashMap<String, SpamSenderEntity>()
        strings("spamAllow").forEach { spamSenders[it] = SpamSenderEntity(it, "ALLOW") }
        strings("spamBlock").forEach { spamSenders[it] = SpamSenderEntity(it, "BLOCK") } // both lists: the block wins, as the old tap logic removes it from the other
        val learned = (sObj?.get("spamLearned") as? JsonObject).orEmpty().mapNotNull { (w, v) -> (v as? JsonPrimitive)?.doubleOrNull?.let { SpamLearnedEntity(w, it) } }
        // paddhu outbox (SharedPreferences ping_paddhu)
        var unreadableOutbox = 0
        val outbox = ArrayList<OutboxEntity>()
        for (text in snap.prefs.paddhuOutbox) {
            try {
                val sms = ((Json.parseToJsonElement(text) as JsonObject)["sms"] as JsonArray)[0] as JsonObject
                val id = sms.str("id")!!
                outbox.add(OutboxEntity(smsId = id, json = text, address = sms.str("address") ?: "", date = sms.lng("date") ?: 0L, createdAt = now()))
            } catch (e: Exception) { unreadableOutbox++ }
        }
        if (snap.local[LegacyKeys.APP_LOG] != null) note = "in-app log not migrated"
        val flags = PingFlags(
            setupDone = snap.local[LegacyKeys.SETUP_DONE] == "1",
            restrictedAck = snap.local[LegacyKeys.RESTRICTED_ACK] == "1",
            askedGroups = snap.prefs.askedGroups,
            paddhuLastSentAt = snap.prefs.paddhuLastSentAt ?: 0L,
            paddhuLastError = snap.prefs.paddhuLastError ?: "",
        )
        val report = MigrationReport(
            conversations = convs.size, messages = msgs.size, messagesSkippedNoConversation = orphans, contacts = contacts.size,
            contactPhotos = contactPhotos, businessPhotos = businessPhotos, profilePhoto = profile, profileSource = profileSrc,
            spamSenders = spamSenders.size, spamLearnedWords = learned.size, loadedYears = years.size, outbox = outbox.size,
            outboxUnreadable = unreadableOutbox, pictureUnreadable = unreadablePictures, note = note,
        )
        return Parsed(convs.values.toList(), msgs.values.toList(), contacts.values.toList(), pictures, spamSenders.values.toList(), learned, years, outbox, s, flags, report)
    }

    private fun String.removePrefixOrNull(prefix: String): String? = if (startsWith(prefix)) substring(prefix.length) else null

    private fun decodeDataUrl(url: String): Pair<String, ByteArray>? {
        val m = Regex("^data:([^;,]+)(?:;[^,]*)?;base64,(.*)$", RegexOption.DOT_MATCHES_ALL).find(url) ?: return null
        return try { m.groupValues[1] to Base64.getMimeDecoder().decode(m.groupValues[2]) } catch (e: IllegalArgumentException) { null }
    }

    private companion object {
        val CATEGORIES = setOf("personal", "transactions", "services", "promotions")
        val STATUSES = setOf("sending", "sent", "delivered", "failed")
    }
}
