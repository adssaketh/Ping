package com.ping.sms

import androidx.test.platform.app.InstrumentationRegistry
import com.ping.sms.data.migration.MigrationOutcome
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Runs ONLY in the emulator job (.github/workflows/native-migration.yml): the OLD Ping was installed and seeded with
 * legacy-fixture.json, then the NEW `prod` APK was installed over it. This test, inside the new app's own process and data,
 * runs the real import (hidden WebView + SharedPreferences) and checks every item arrived. On any other device it is skipped.
 */
class MigrationEmulatorTest {
    @Test fun oldDataSurvivesTheUpdate() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue("only meaningful when the old app was updated in place", ctx.packageName == "com.ping.sms" &&
            InstrumentationRegistry.getArguments().getString("legacyFixture") == "1")
        val fx = Json.parseToJsonElement(MigrationEmulatorTest::class.java.classLoader!!.getResourceAsStream("legacy-fixture.json")!!.readBytes().decodeToString()).jsonObject
        val expect = fx["expect"]!!.jsonObject
        val g = ctx.graph

        // First look at what the hidden WebView can see, so a failure says WHICH part is wrong.
        val seen = com.ping.sms.data.migration.AndroidLegacyStorage(ctx).read()
        val sizes = seen.local.mapValues { it.value?.length }
        assertTrue("web storage read: $sizes; prefs: ${seen.prefs.copy(paddhuOutbox = emptySet())}",
            seen.local[com.ping.sms.data.migration.LegacyKeys.CONVERSATIONS] != null)

        val out = g.migrateOldAppData()
        assertTrue("import outcome: $out", out is MigrationOutcome.Migrated)
        out as MigrationOutcome.Migrated
        assertEquals("report: ${out.report.toText()}", expect["conversations"]!!.jsonPrimitive.int, out.report.conversations)
        val db = g.db
        assertEquals(expect["conversations"]!!.jsonPrimitive.int, db.conversations().getAll().size)
        assertEquals(expect["messages"]!!.jsonPrimitive.int, db.messages().count())
        assertEquals(expect["contacts"]!!.jsonPrimitive.int, db.contacts().count())
        assertEquals(expect["contactPhotos"]!!.jsonPrimitive.int, db.pictures().count("CONTACT"))
        assertEquals(expect["businessPhotos"]!!.jsonPrimitive.int, db.pictures().count("BUSINESS"))
        assertEquals(expect["spamSenders"]!!.jsonPrimitive.int, db.spam().senders().size)
        assertEquals(expect["learnedWords"]!!.jsonPrimitive.int, db.spam().learnedCount())
        assertEquals(expect["years"]!!.jsonArray.map { it.jsonPrimitive.int }, db.loadedYears().years())
        assertEquals(expect["outbox"]!!.jsonPrimitive.int, db.outbox().count())
        val pin = db.conversations().get("conv-dev-7")!!
        assertTrue(pin.isPinned); assertEquals("hello", pin.draftText)
        assertTrue(db.messages().get("m-dev-100")!!.isStarred)
        assertEquals(expect["photoBytes"]!!.jsonPrimitive.int, db.pictures().get("PROFILE", "me")!!.bytes.size)
        val s = g.settings.current()
        assertEquals("Test Person", s.profileName); assertEquals("dark", s.themeMode.key); assertTrue(s.paddhuAutoSend)
        assertTrue(g.settings.currentFlags().setupDone)
        assertTrue(g.settings.migrationDone())
    }
}
