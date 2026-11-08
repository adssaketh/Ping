package com.ping.sms.data

import com.ping.sms.data.db.PictureKind
import com.ping.sms.data.migration.LegacyImporter
import com.ping.sms.data.migration.LegacyKeys
import com.ping.sms.data.migration.LegacyPrefs
import com.ping.sms.data.migration.LegacySnapshot
import com.ping.sms.data.migration.LegacyStorage
import com.ping.sms.data.migration.MigrationOutcome
import com.ping.sms.data.settings.BarStyle
import com.ping.sms.data.settings.SpamSensitivity
import com.ping.sms.data.settings.ThemeMode
import com.ping.sms.data.sms.SmsSyncer
import com.ping.sms.data.sms.SyncWindow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Base64

/** The old app's data (invented, in exactly the shapes SMSContext.tsx writes) must survive the move: every item, byte for byte. */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val db = newDb()
    private val settings = newSettings()
    @After fun close() = db.close()

    private val photoBytes = ByteArray(300) { (it * 7).toByte() }
    private val dataUrl = "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(photoBytes)

    private fun snapshot(overrides: Map<String, String?> = emptyMap(), prefs: LegacyPrefs = defaultPrefs): LegacySnapshot {
        val local = mutableMapOf<String, String?>(
            LegacyKeys.CONVERSATIONS to """[
              {"id":"conv-dev-7","contactName":"AX-AXISBK-S","phoneNumber":"AX-AXISBK-S","avatarColor":"x","category":"transactions","isPinned":true,"isArchived":false,"isBlocked":false,"unreadCount":2,"draftText":"hello","lastMessageText":"INR 5 debited","lastMessageTimestamp":1794000000000,"subscriptionId":2},
              {"id":"conv-dev-9","contactName":"Mom","phoneNumber":"+919876500006","avatarColor":"x","category":"personal","isPinned":false,"isArchived":true,"isBlocked":true,"unreadCount":0,"lastMessageTimestamp":1793000000000},
              {"id":"conv-1794000000001","contactName":"+919876500077","phoneNumber":"+919876500077","avatarColor":"x","category":"personal","isPinned":false,"isArchived":false,"isBlocked":false,"unreadCount":0,"lastMessageText":"Draft conversation","lastMessageTimestamp":1794000000001,"subscriptionId":-1}
            ]""",
            LegacyKeys.MESSAGES to """[
              {"id":"m-dev-100","conversationId":"conv-dev-7","sender":"them","text":"INR 5 debited","timestamp":1794000000000,"status":"delivered","isStarred":true},
              {"id":"m-dev-101","conversationId":"conv-dev-9","sender":"them","text":"hi","timestamp":1793000000000,"status":"delivered"},
              {"id":"m-1794000000002-ab12c","conversationId":"conv-1794000000001","sender":"me","text":"unsent one","timestamp":1794000000002,"status":"failed"},
              {"id":"m-sched-1794000000003","conversationId":"conv-1794000000001","sender":"me","text":"later","timestamp":1794000000003,"status":"sending","isScheduled":true,"scheduledFor":1794100000000},
              {"id":"m-dev-999","conversationId":"conv-gone","sender":"them","text":"orphan","timestamp":1,"status":"delivered"}
            ]""",
            LegacyKeys.CONTACTS to """[
              {"id":"contact-5-9876500006","name":"Mom","phoneNumber":"+919876500006","avatarColor":"x","initials":"MO","deviceContactId":"5","photoFileId":"77"},
              {"id":"contact-web-1794","name":"Handmade","phoneNumber":"1234567","avatarColor":"x","initials":"HA"}
            ]""",
            LegacyKeys.SETTINGS to """{"themeMode":"dark","barStyle":"glass","glassOpacity":150,"glassBlur":"soft","spamSensitivity":"strict","profileName":"Test Person",
              "profilePhoto":"$dataUrl","profilePhotoSource":"$dataUrl","loadedYears":[2024,2023],"spamAllow":["axisbk"],"spamBlock":["9876500006","shop"],
              "spamLearned":{"offer":0.5,"otp":-0.25},"paddhuAutoSend":false,"edgeEffect":"nonsense","privacyAcceptedVersion":"2026-10-25","soundEnabled":false}""",
            LegacyKeys.CONTACT_PHOTOS to """{"5":{"fileId":"77","data":"$dataUrl"}}""",
            LegacyKeys.BUSINESS_PHOTOS to """{"AXISBK":"$dataUrl","BROKEN":"not-a-data-url"}""",
            LegacyKeys.SETUP_DONE to "1",
            LegacyKeys.RESTRICTED_ACK to "1",
            LegacyKeys.APP_LOG to """["a line"]""",
        )
        local.putAll(overrides)
        return LegacySnapshot(local, prefs)
    }

    private val outboxJson = """{"app":"Ping","type":"paddhu-sms-export","version":1,"from":1794000000000,"to":1794000000000,"sms":[{"id":"n1794000000000-1f","address":"AX-AXISBK-S","body":"INR 5 debited","date":1794000000000}]}"""
    private val defaultPrefs = LegacyPrefs(paddhuAutoSend = true, paddhuLastSentAt = 1794000005000, paddhuLastError = "boom", paddhuOutbox = setOf(outboxJson, "not json"), askedGroups = setOf("sms", "contacts"))

    private fun importer(s: LegacySnapshot?) = LegacyImporter(db, settings, object : LegacyStorage { override suspend fun read() = s ?: LegacySnapshot(emptyMap(), LegacyPrefs()) }) { 1_800_000_000_000 }

    @Test fun everythingArrives() = runBlocking {
        val out = importer(snapshot()).runIfNeeded()
        assertTrue(out.toString(), out is MigrationOutcome.Migrated)
        val r = (out as MigrationOutcome.Migrated).report
        assertEquals(3, r.conversations); assertEquals(4, r.messages); assertEquals(1, r.messagesSkippedNoConversation)
        assertEquals(2, r.contacts); assertEquals(1, r.contactPhotos); assertEquals(1, r.businessPhotos); assertEquals(1, r.pictureUnreadable)

        val c7 = db.conversations().get("conv-dev-7")!!
        assertTrue(c7.isPinned); assertEquals(2, c7.unreadCount); assertEquals("hello", c7.draftText); assertEquals(2, c7.subscriptionId); assertEquals("7", c7.threadId); assertEquals("transactions", c7.category)
        val c9 = db.conversations().get("conv-dev-9")!!
        assertTrue(c9.isArchived && c9.isBlocked); assertEquals("9876500006".takeLast(10), c9.phoneKey.takeLast(10))
        val chat = db.conversations().get("conv-1794000000001")!!
        assertNull(chat.threadId); assertNull(chat.subscriptionId) // -1 means "none"

        assertTrue(db.messages().get("m-dev-100")!!.isStarred); assertEquals("100", db.messages().get("m-dev-100")!!.smsId)
        val failed = db.messages().get("m-1794000000002-ab12c")!!; assertEquals("failed", failed.status); assertNull(failed.smsId); assertTrue(failed.isMine)
        val sched = db.messages().get("m-sched-1794000000003")!!; assertTrue(sched.isScheduled); assertEquals(1794100000000, sched.scheduledFor)
        assertTrue(db.contacts().getAll().first { it.id == "contact-web-1794" }.isManual)

        // pictures: identical bytes
        assertArrayEquals(photoBytes, db.pictures().get(PictureKind.PROFILE, "me")!!.bytes)
        assertArrayEquals(photoBytes, db.pictures().get(PictureKind.PROFILE_SOURCE, "me")!!.bytes)
        assertArrayEquals(photoBytes, db.pictures().get(PictureKind.BUSINESS, "AXISBK")!!.bytes)
        val cp = db.pictures().get(PictureKind.CONTACT, "5")!!; assertEquals("77", cp.fileId); assertArrayEquals(photoBytes, cp.bytes)
        assertNull(db.pictures().get(PictureKind.BUSINESS, "BROKEN"))

        // settings (+ out-of-range and unknown values fall back / clamp), flags, spam, years, outbox
        val s = settings.current()
        assertEquals(ThemeMode.DARK, s.themeMode); assertEquals(BarStyle.GLASS, s.barStyle); assertEquals(100, s.glassOpacity); assertEquals(SpamSensitivity.STRICT, s.spamSensitivity)
        assertEquals("fade", s.edgeEffect.key); assertFalse(s.soundEnabled); assertEquals("Test Person", s.profileName); assertEquals("2026-10-25", s.privacyAcceptedVersion)
        assertTrue("the native switch wins over the web copy", s.paddhuAutoSend)
        val f = settings.currentFlags()
        assertTrue(f.setupDone && f.restrictedAck); assertEquals(setOf("sms", "contacts"), f.askedGroups); assertEquals(1794000005000, f.paddhuLastSentAt); assertEquals("boom", f.paddhuLastError)
        assertEquals(mapOf("axisbk" to "ALLOW", "9876500006" to "BLOCK", "shop" to "BLOCK"), db.spam().senders().associate { it.senderKey to it.verdict })
        assertEquals(mapOf("offer" to 0.5, "otp" to -0.25), db.spam().learned().associate { it.word to it.weight })
        assertEquals(listOf(2024, 2023), db.loadedYears().years())
        val o = db.outbox().get("n1794000000000-1f")!!
        assertEquals(outboxJson, o.json); assertEquals("AX-AXISBK-S", o.address); assertEquals(1794000000000, o.date); assertEquals("PENDING", o.state); assertEquals(1, r.outboxUnreadable)
        assertTrue(settings.migrationDone()); assertNotNull(settings.migrationReport())
    }

    @Test fun runningAgainChangesNothing() = runBlocking {
        val imp = importer(snapshot())
        imp.runIfNeeded()
        db.conversations().setPinned("conv-dev-7", false) // the user changes something after the import
        assertEquals(MigrationOutcome.AlreadyDone, imp.runIfNeeded())
        assertFalse(db.conversations().get("conv-dev-7")!!.isPinned)
        // even a forced second import (crash between the steps) never overwrites rows that exist
        val again = importer(snapshot())
        assertTrue(again.import(snapshot()) is MigrationOutcome.Migrated)
        assertFalse("rows that exist are never overwritten", db.conversations().get("conv-dev-7")!!.isPinned)
        assertEquals(3, db.conversations().getAll().size); assertEquals(4, db.messages().count())
    }

    @Test fun unreadableKeyWritesNothing() = runBlocking {
        val out = importer(snapshot(mapOf(LegacyKeys.MESSAGES to "{oops"))).runIfNeeded()
        assertTrue(out is MigrationOutcome.Failed)
        assertEquals(0, db.conversations().getAll().size); assertEquals(0, db.messages().count()); assertFalse(settings.migrationDone())
        val notAList = importer(snapshot(mapOf(LegacyKeys.CONVERSATIONS to """{"a":1}"""))).runIfNeeded()
        assertTrue(notAList is MigrationOutcome.Failed)
    }

    @Test fun freshInstallHasNothingToMigrate() = runBlocking {
        assertEquals(MigrationOutcome.NothingToMigrate, importer(null).runIfNeeded())
        assertFalse(settings.migrationDone())
    }

    @Test fun preferencesWithoutAnyWebDataAreNotTrusted() = runBlocking {
        val out = importer(LegacySnapshot(emptyMap(), LegacyPrefs(paddhuAutoSend = true, paddhuOutbox = setOf(outboxJson)))).runIfNeeded()
        assertTrue(out.toString(), out is MigrationOutcome.Failed)
        assertFalse(settings.migrationDone()); assertEquals(0, db.outbox().count())
        // a later launch that can read the web storage then succeeds
        val ok = importer(snapshot()).runIfNeeded()
        assertTrue(ok is MigrationOutcome.Migrated); assertTrue(settings.migrationDone())
    }

    /** The first sync after the migration must keep pins/archives/stars, also for a business sender (a bug of the old sync). */
    @Test fun firstSyncKeepsMigratedState() = runBlocking {
        importer(snapshot()).runIfNeeded()
        val raw = listOf(sms(100, 7, "AX-AXISBK-S", "INR 5 debited A/c XX0000", 1794000000000, read = false), sms(101, 9, "+919876500006", "hi", 1793000000000))
        val stats = SmsSyncer(db).apply(raw, SyncWindow.of(raw, 200, 0, 0), mapOf("9876500006" to "Mom"))
        assertEquals(0, stats.inserted) // both already mirrored by the migration; text equal, read flag differs on 100
        val c7 = db.conversations().get("conv-dev-7")!!
        assertTrue(c7.isPinned); assertEquals("hello", c7.draftText); assertEquals(1, c7.unreadCount)
        assertTrue(db.messages().get("m-dev-100")!!.isStarred)
        val c9 = db.conversations().get("conv-dev-9")!!
        assertTrue(c9.isArchived && c9.isBlocked); assertEquals("Mom", c9.displayName); assertEquals("personal", c9.category)
        assertEquals(2, db.messages().scheduled().size + 1) // scheduled + failed copies are untouched by the sync
    }
}
