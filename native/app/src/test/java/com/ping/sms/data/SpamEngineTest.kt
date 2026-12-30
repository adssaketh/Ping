package com.ping.sms.data

import com.ping.sms.data.db.ContactEntity
import com.ping.sms.data.db.ConversationEntity
import com.ping.sms.data.db.MessageEntity
import com.ping.sms.data.settings.SpamSensitivity
import com.ping.sms.data.spam.SpamEngine
import com.ping.sms.domain.SpamModel
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Spam protection on Room: which conversations are spam, the taps, learning, Reset and the quiet-notification check. Invented data only. */
@RunWith(RobolectricTestRunner::class)
class SpamEngineTest {
    private val db = newDb()
    private val settings = newSettings()
    // the fixed copy next to the golden vectors: CI trains a fresh model for the APK, tests must not move with it
    private val modelJson = SpamEngineTest::class.java.classLoader!!.getResourceAsStream("golden/spam-model.json")!!.use { it.readBytes().toString(Charsets.UTF_8) }
    private val engine = SpamEngine(db, settings) { SpamModel.parse(modelJson) }
    @After fun close() = db.close()

    private val scam = "Dear customer your KYC will expire today. Click here to verify http://kyc-update.xyz/a or your account will be blocked"
    private val otp = "Your OTP is 482913. Do not share it with anyone."

    private fun conv(id: String, address: String, last: Long = 1000) =
        ConversationEntity(id = id, threadId = id, address = address, displayName = address, phoneKey = "", category = "personal", lastMessageTimestamp = last)

    private fun msg(id: String, conv: String, ts: Long, text: String, mine: Boolean = false) =
        MessageEntity(id = id, conversationId = conv, smsId = id, isMine = mine, text = text, timestamp = ts, status = "delivered")

    private fun seed(convs: List<ConversationEntity>, msgs: List<MessageEntity>) = runBlocking {
        db.conversations().insertIgnore(convs); db.messages().insertIgnore(msgs)
    }

    private fun spamIds(): Set<String> = runBlocking {
        val i = withTimeout(5000) { engine.inputs.first() }
        val convs = db.conversations().getAll().map { com.ping.sms.domain.SpamRules.Conv(it.id, it.address) }
        val incoming = db.messages().observeLatestIncoming().first().associate { it.conversationId to com.ping.sms.ui.inbox.Incoming(it.conversationId, it.timestamp, it.text) }
        engine.spamConversations(engine.model(), i, convs, incoming)
    }

    @Test fun theModelBundledInTheAppLoads() {
        // whatever model is in assets (the committed one, or the one CI trained) must parse and carry the rules
        val m = SpamModel.parse(File("src/main/assets/spam-model.json").readText())
        assertTrue(m.weights.size > 20); assertTrue(m.rules.isNotEmpty()); assertTrue(m.safe.isNotEmpty())
    }

    @Test fun theGoldenModelSeparatesAScamFromAnOtp() {
        val m = SpamModel.parse(modelJson)
        assertTrue(m.weights.size > 20); assertTrue(m.rules.isNotEmpty())
        assertTrue(com.ping.sms.domain.SpamScorer.score(m, scam).strong)
        assertTrue(com.ping.sms.domain.SpamScorer.score(m, otp).safe)
    }

    @Test fun aScamFromAnUnknownNumberIsSpamAndAnOtpIsNot() {
        seed(listOf(conv("a", "+919000000001"), conv("b", "+919000000002")), listOf(msg("1", "a", 1000, scam), msg("2", "b", 1000, otp)))
        assertEquals(setOf("a"), spamIds())
    }

    @Test fun aRegisteredSenderIsOnlySpamWhenAStrongScamPatternFires() {
        seed(listOf(conv("a", "AX-SHOPXX-S"), conv("b", "AX-SHOPYY-S")), listOf(msg("1", "a", 1000, scam), msg("2", "b", 1000, "Big sale this weekend, shop now and save more")))
        assertEquals(setOf("a"), spamIds())
    }

    @Test fun contactsAndPeopleYouWroteToAreNeverSpam() = runBlocking {
        seed(listOf(conv("a", "+919000000001"), conv("b", "+919000000002"), conv("c", "+919000000003")),
            listOf(msg("1", "a", 1000, scam), msg("2", "b", 1000, scam), msg("3", "c", 1000, scam), msg("4", "b", 2000, "hi", mine = true)))
        db.contacts().upsert(listOf(ContactEntity("k1", "Someone", "+91 90000 00001", "9000000001")))
        assertEquals(setOf("c"), spamIds())
    }

    @Test fun reportingBlocksTheSenderLearnsWordsAndNotSpamClearsItAgain() = runBlocking {
        seed(listOf(conv("a", "+919000000001")), listOf(msg("1", "a", 1000, "Hello, are you free for coffee tomorrow evening?")))
        assertEquals(emptySet<String>(), spamIds())
        engine.reportSpam("a")
        assertEquals(setOf("a"), spamIds())
        assertTrue("words were learned", db.spam().learnedCount() > 0)
        engine.markNotSpam("a")
        assertEquals(emptySet<String>(), spamIds())
        assertTrue(db.spam().senders().single().verdict == SpamEngine.ALLOW)
    }

    @Test fun resetForgetsTheLearnedWordsButKeepsTheVerdicts() = runBlocking {
        seed(listOf(conv("a", "+919000000001")), listOf(msg("1", "a", 1000, scam)))
        engine.reportSpam("a")
        assertTrue(db.spam().learnedCount() > 0)
        engine.resetLearned()
        assertEquals(0, db.spam().learnedCount())
        assertEquals(1, db.spam().senders().size)
    }

    @Test fun switchingProtectionOffEmptiesTheSpamList() = runBlocking {
        seed(listOf(conv("a", "+919000000001")), listOf(msg("1", "a", 1000, scam)))
        assertEquals(setOf("a"), spamIds())
        settings.update { it.copy(spamProtectionEnabled = false) }
        assertEquals(emptySet<String>(), spamIds())
    }

    @Test fun sensitivityChangesWhatCounts() = runBlocking {
        val text = "Free gift voucher, claim now before it expires"
        seed(listOf(conv("a", "+919000000001")), listOf(msg("1", "a", 1000, text)))
        settings.update { it.copy(spamSensitivity = SpamSensitivity.RELAXED) }
        val relaxed = spamIds()
        settings.update { it.copy(spamSensitivity = SpamSensitivity.STRICT) }
        val strict = spamIds()
        assertTrue("strict never flags less than relaxed", strict.containsAll(relaxed))
    }

    @Test fun aNewTextFromAKnownKindOfSenderKeepsItsNotificationQuiet() = runBlocking {
        assertTrue(engine.isSpam("+919000000009", scam))
        assertFalse(engine.isSpam("+919000000009", otp))
        assertFalse("registered sender, no strong pattern", engine.isSpam("AX-SHOPXX-S", "Big sale this weekend, shop now"))
        seed(listOf(conv("a", "+919000000001")), listOf(msg("1", "a", 1000, "ok", mine = true)))
        assertFalse("you wrote to them", engine.isSpam("+919000000001", scam))
        engine.reportSpam("a")
        assertTrue("reported", engine.isSpam("+919000000001", "hello"))
        assertNotNull(engine.model())
    }

    @Test fun yourOwnRulesBlockAndAllowComesFirst() = runBlocking {
        val actions = com.ping.sms.data.sms.ConversationActions(db, com.ping.sms.data.sms.PhotoRepository(db))
        assertEquals(null, actions.addBlockRule(com.ping.sms.domain.BlockKind.WORD, "Cashback", allow = false))
        assertEquals("You already have that rule.", actions.addBlockRule(com.ping.sms.domain.BlockKind.WORD, " cashback ", allow = false))
        assertEquals("Use at least 3 letters, so ordinary messages are not caught.", actions.addBlockRule(com.ping.sms.domain.BlockKind.WORD, "ab", allow = false))
        val text = "Get cashback on your next order"
        assertTrue("a plain text that the model alone would not flag", !engine.isSpam("AX-SHOPXX-S", "Big sale this weekend"))
        assertTrue(engine.isSpam("AX-SHOPXX-S", text))
        seed(listOf(conv("a", "AX-SHOPXX-S")), listOf(msg("1", "a", 1000, text)))
        assertEquals(setOf("a"), spamIds())
        assertEquals(null, actions.addBlockRule(com.ping.sms.domain.BlockKind.SENDER_ID, "SHOPXX", allow = true))
        assertTrue("allow wins", !engine.isSpam("AX-SHOPXX-S", text))
        assertEquals(emptySet<String>(), spamIds())
        assertTrue(engine.why("a").none { it.startsWith("Matches your block rule") }) // allowed: nothing to explain
    }
}
