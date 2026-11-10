package com.ping.sms.platform

import com.ping.sms.data.db.OutboxState
import com.ping.sms.data.newDb
import com.ping.sms.data.newSettings
import com.ping.sms.domain.PaddhuIds
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PaddhuDeliveryTest {
    private val db = newDb()
    private val settings = newSettings()
    private var clock = 1_000L
    private val outbox = PaddhuOutbox(db, settings, log = {}, now = { clock++ })
    @After fun close() = db.close()

    private val debit = "INR 50.00 debited A/c no. XX1234 07-11-26 UPI/P2M/000000000001/Test shop"
    private fun store(body: String = debit, ts: Long = 100L, sender: String = "AX-AXISBK-S") = runBlocking { outbox.store(sender, body, ts, "transactions") }

    @Test fun aMessageIsStoredBeforeAnyAttemptAndOnlyOnce() = runBlocking {
        assertTrue(store()); assertFalse(store())
        assertEquals(1, db.outbox().count())
        val row = db.outbox().get(PaddhuIds.smsId(debit, 100L))!!
        assertEquals(OutboxState.PENDING, row.state); assertEquals(0, row.attempts)
        assertTrue(row.json.contains("\"kind\":\"transaction\"")); assertTrue(row.json.contains("\"category\":\"transactions\""))
        assertEquals("AX-AXISBK-S", row.address) // raw sender
    }

    @Test fun deliveredMessagesLeaveTheWaitingListAndUpdateTheStatus() = runBlocking {
        store(ts = 1); store(body = "INR 9.00 credited to A/c XX1", ts = 2)
        val sent = ArrayList<String>()
        val report = outbox.deliverPending { sent += it; PaddhuAnswer.Stored }
        assertEquals(2, report.delivered); assertEquals(0, report.remaining); assertFalse(report.needsRetry)
        assertEquals(2, sent.size)
        assertTrue(sent[0].contains("\"date\":1")) // oldest first
        assertEquals(0, db.outbox().pendingCount()); assertEquals(2, db.outbox().count()) // delivered rows stay for housekeeping, not dropped
        val flags = settings.currentFlags()
        assertTrue(flags.paddhuLastSentAt > 0); assertEquals("", flags.paddhuLastError)
    }

    @Test fun anUnreachablePaddhuStopsTheRunAndKeepsEverythingQueued() = runBlocking {
        store(ts = 1); store(body = "INR 9.00 credited to A/c XX1", ts = 2); store(body = "INR 7.00 spent at X", ts = 3)
        var calls = 0
        val report = outbox.deliverPending { calls++; PaddhuAnswer.Unreachable("IllegalArgumentException: Unknown URI") }
        assertEquals(1, calls) // it did not hammer the provider once for each message
        assertEquals(0, report.delivered); assertEquals(3, report.remaining); assertTrue(report.needsRetry)
        assertEquals("IllegalArgumentException: Unknown URI", settings.currentFlags().paddhuLastError)
        val first = db.outbox().pending().first()
        assertEquals(1, first.attempts); assertEquals("IllegalArgumentException: Unknown URI", first.lastError)
    }

    @Test fun aRefusalAboutOneMessageDoesNotBlockTheOthers() = runBlocking {
        store(ts = 1); store(body = "INR 9.00 credited to A/c XX1", ts = 2)
        var n = 0
        val report = outbox.deliverPending { if (n++ == 0) PaddhuAnswer.RefusedMessage("nothing usable was sent") else PaddhuAnswer.Stored }
        assertEquals(1, report.delivered); assertEquals(1, report.remaining) // the refused one is still there, never dropped
        assertEquals("nothing usable was sent", db.outbox().pending().single().lastError)
    }

    @Test fun recoveryAfterAFailureDeliversTheWaitingMessagesAndClearsTheError() = runBlocking {
        store(ts = 1)
        outbox.deliverPending { PaddhuAnswer.Unreachable("caller not allowed") }
        assertEquals("caller not allowed", settings.currentFlags().paddhuLastError)
        val report = outbox.deliverPending { PaddhuAnswer.Stored }
        assertEquals(1, report.delivered)
        assertEquals("", settings.currentFlags().paddhuLastError)
        assertNull(db.outbox().get(PaddhuIds.smsId(debit, 1L))!!.lastError)
    }

    @Test fun nothingIsDroppedBeyondTheOldTwoHundredLimit() = runBlocking {
        for (i in 1..250) store(body = "INR $i.00 debited A/c XX1", ts = i.toLong())
        assertEquals(250, db.outbox().pendingCount())
    }

    @Test fun shouldSendFollowsTheOldRules() {
        assertTrue(outbox.shouldSend(true, "AX-AXISBK-S", debit))
        assertFalse(outbox.shouldSend(false, "AX-AXISBK-S", debit)) // switch off
        assertFalse(outbox.shouldSend(true, "+919999999999", debit)) // a person
        assertFalse(outbox.shouldSend(true, "AX-AXISBK-S", "Your OTP is 482913")) // not a transaction
        assertTrue(outbox.shouldSend(true, "AD-AXISBK-S", "Your FD no. X0001 is booked for INR 30000 for 12 months")) // fixed deposit
    }

    @Test fun providerAnswersAreClassified() {
        assertEquals(PaddhuAnswer.RefusedMessage("nothing usable was sent"), ProviderTransport.classify("nothing usable was sent"))
        for (e in listOf("caller not allowed", "unknown method", "the inbox is full, open Paddhu Pusthakam to empty it", "no context"))
            assertEquals(PaddhuAnswer.Unreachable(e), ProviderTransport.classify(e))
        assertEquals("com.mansaketh.paddhupusthakam.pinginbox", ProviderTransport.AUTHORITY)
    }

    @Test fun theJsonOfAMessageEqualsTheOldFormatPlusTheOptionalFields() {
        val json = outbox.jsonFor("AX-AXISBK-S", debit, 100L, "transactions")
        assertTrue(json.startsWith("{\"app\":\"Ping\",\"type\":\"paddhu-sms-export\",\"version\":1,\"from\":100,\"to\":100,\"sms\":[{\"id\":\"n100-"))
    }
}
