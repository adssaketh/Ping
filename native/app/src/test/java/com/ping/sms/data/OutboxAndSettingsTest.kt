package com.ping.sms.data

import com.ping.sms.data.db.OutboxEntity
import com.ping.sms.data.settings.PingFlags
import com.ping.sms.data.settings.PingSettings
import com.ping.sms.data.settings.SpamSensitivity
import com.ping.sms.data.settings.ThemeMode
import com.ping.sms.domain.PaddhuIds
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OutboxAndSettingsTest {
    private val db = newDb()
    @After fun close() = db.close()

    private fun item(body: String, date: Long) =
        OutboxEntity(PaddhuIds.smsId(body, date), """{"sms":[{"body":"$body"}]}""", "AX-AXISBK-S", date, createdAt = 1)

    @Test fun outboxStoresBeforeSendingAndDeduplicates() = runBlocking {
        val dao = db.outbox()
        assertTrue(dao.enqueue(item("a", 10))); assertFalse("same id twice", dao.enqueue(item("a", 10)))
        assertTrue(dao.enqueue(item("b", 5)))
        assertEquals(listOf(5L, 10L), dao.pending().map { it.date }) // oldest first
        assertEquals(2, dao.pendingCount())
    }

    @Test fun outboxNeverDropsAMessageSilently() = runBlocking {
        val dao = db.outbox()
        for (i in 1..500) dao.enqueue(item("m$i", i.toLong())) // the old SharedPreferences outbox stopped at 200
        assertEquals(500, dao.pendingCount())
        dao.markFailedAttempt(item("m1", 1).smsId, 99, "Paddhu did not answer")
        val failed = dao.get(item("m1", 1).smsId)!!
        assertEquals("PENDING", failed.state); assertEquals(1, failed.attempts); assertEquals("Paddhu did not answer", failed.lastError)
        dao.markDelivered(item("m2", 2).smsId, 100)
        assertEquals(499, dao.pendingCount())
        assertFalse("a delivered id cannot be queued again", dao.enqueue(item("m2", 2)))
        assertEquals("housekeeping removes only delivered rows", 1, dao.purgeDeliveredBefore(Long.MAX_VALUE))
        assertEquals(499, dao.count())
    }

    @Test fun settingsStartWithTheOldDefaults() = runBlocking {
        val s = newSettings()
        assertEquals(PingSettings(), s.current())
        val d = s.current()
        // DEFAULT_SETTINGS in SMSContext.tsx
        assertTrue(d.showOtpInNotifications && d.headsUpBannerEnabled && d.soundEnabled && d.vibrateEnabled && d.smsDeliveryReports)
        assertFalse(d.autoDeleteOtps24h); assertEquals("fade", d.edgeEffect.key); assertEquals("medium", d.edgeBlurLevel.key); assertEquals("medium", d.edgeFade.key)
        assertEquals("solid", d.barStyle.key); assertEquals(62, d.glassOpacity); assertEquals("strong", d.glassBlur.key); assertTrue(d.glassBorder)
        assertEquals("balanced", d.spamSensitivity.key); assertFalse(d.paddhuAutoSend); assertTrue(d.tappableLinks && d.showCategoriesTabs && d.emergencyAlerts && d.fetchBusinessLogos)
        assertEquals("system", d.themeMode.key); assertEquals(null, d.privacyAcceptedVersion); assertEquals("", d.profileName)
    }

    @Test fun settingsAndFlagsRoundTrip() = runBlocking {
        val s = newSettings()
        s.update { it.copy(themeMode = ThemeMode.DARK, spamSensitivity = SpamSensitivity.STRICT, privacyAcceptedVersion = "2026-10-25", glassOpacity = 80) }
        s.updateFlags { PingFlags(setupDone = true, askedGroups = setOf("sms"), paddhuLastSentAt = 5, paddhuLastError = "x") }
        val r = s.current()
        assertEquals(ThemeMode.DARK, r.themeMode); assertEquals(SpamSensitivity.STRICT, r.spamSensitivity); assertEquals("2026-10-25", r.privacyAcceptedVersion); assertEquals(80, r.glassOpacity)
        assertEquals(PingFlags(setupDone = true, askedGroups = setOf("sms"), paddhuLastSentAt = 5, paddhuLastError = "x"), s.currentFlags())
        s.update { it.copy(privacyAcceptedVersion = null) }
        assertEquals(null, s.current().privacyAcceptedVersion)
    }
}
