package com.ping.sms.platform

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotifierTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val notifier = Notifier(ctx)

    @Test fun createsBothChannelsWithOldNamesAndImportance() {
        notifier.ensureChannels()
        val m = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val loud = m.getNotificationChannel("ping_sms_channel_v2")
        val quiet = m.getNotificationChannel("ping_sms_spam_channel")
        assertEquals("SMS Notifications", loud.name.toString())
        assertEquals(NotificationManager.IMPORTANCE_HIGH, loud.importance)
        assertEquals("Possible spam", quiet.name.toString())
        assertEquals(NotificationManager.IMPORTANCE_LOW, quiet.importance)
    }

    @Test fun otpMessageGetsCopyButton() {
        val n = notifier.build(IncomingSms("AX-AXISBK-S", "Your OTP is 482913. Do not share.", 1L, -1), quiet = false, notificationId = 42)
        assertEquals("AX-AXISBK-S", n.extras.getString("android.title"))
        assertEquals("ping_sms_channel_v2", n.channelId)
        assertEquals(1, n.actions.size)
        assertEquals("Copy OTP 482913", n.actions[0].title.toString())
    }

    @Test fun quietMessageHasSpamTitleChannelAndNoButton() {
        val n = notifier.build(IncomingSms("VM-PROMO", "Win now! OTP 123456", 1L, -1), quiet = true, notificationId = 7)
        assertEquals("Possible spam \u00B7 VM-PROMO", n.extras.getString("android.title"))
        assertEquals("ping_sms_spam_channel", n.channelId)
        assertTrue(n.actions == null || n.actions.isEmpty())
        assertNotNull(n.contentIntent)
    }

    @Test fun plainMessageHasNoButtons() {
        val n = notifier.build(IncomingSms("+919800000000", "Dinner at 8?", 1L, -1), quiet = false, notificationId = 1)
        assertNull(n.actions)
    }

    private val bank = "INR 50.00 debited A/c no. XX6372 07-11-26. UPI/P2M/242037265935/Manikanta tiffins"

    @Test fun bankMessageGetsAddToPaddhuAfterCopyOtp() {
        val actions = notifier.paddhuActions(IncomingSms("AX-AXISBK-S", bank, 5L, -1), quiet = false, notificationId = 9)
        assertEquals(listOf("Add to Paddhu"), actions.map { it.title.toString() })
        // the button hands the SMS to Paddhu's ShareReceiverActivity itself (`prod`)
        assertNotNull(actions[0].actionIntent)
    }

    @Test fun noPaddhuButtonForSpamPeopleOrOtps() {
        assertTrue(notifier.paddhuActions(IncomingSms("AX-AXISBK-S", bank, 5L, -1), quiet = true, notificationId = 9).isEmpty())
        assertTrue(notifier.paddhuActions(IncomingSms("+919800000000", bank, 5L, -1), quiet = false, notificationId = 9).isEmpty())
        assertTrue(notifier.paddhuActions(IncomingSms("AX-AXISBK-S", "Your OTP is 482913", 5L, -1), quiet = false, notificationId = 9).isEmpty())
    }

    @Test fun devButtonOnlyLogsAndNeverReachesPaddhu() {
        val dev = Notifier(ctx, readOnly = true)
        val a = dev.paddhuActions(IncomingSms("AX-AXISBK-S", bank, 5L, -1), quiet = false, notificationId = 9).single()
        val shadow = org.robolectric.Shadows.shadowOf(a.actionIntent)
        assertTrue(shadow.isBroadcastIntent)
        assertEquals(PaddhuDryRunReceiver::class.java.name, shadow.savedIntents[0].component!!.className)
    }

    @Test fun realButtonTargetsPaddhuShareReceiverWithTheJson() {
        val a = Notifier(ctx, readOnly = false).paddhuActions(IncomingSms("AX-AXISBK-S", bank, 5L, -1), quiet = false, notificationId = 9).single()
        val shadow = org.robolectric.Shadows.shadowOf(a.actionIntent)
        val i = shadow.savedIntents[0]
        assertTrue(shadow.isActivityIntent)
        assertEquals("com.mansaketh.paddhupusthakam", i.component!!.packageName)
        assertEquals("com.mansaketh.paddhupusthakam.ShareReceiverActivity", i.component!!.className)
        assertEquals("text/plain", i.type)
        val json = org.json.JSONObject(i.getStringExtra(android.content.Intent.EXTRA_TEXT)!!)
        assertEquals("paddhu-sms-export", json.getString("type")); assertEquals(1, json.getInt("version")); assertFalse(json.has("createdAt"))
        val sms = json.getJSONArray("sms").getJSONObject(0)
        assertEquals("AX-AXISBK-S", sms.getString("address")); assertEquals(bank, sms.getString("body")); assertEquals(5L, sms.getLong("date"))
        assertEquals(com.ping.sms.domain.PaddhuIds.smsId(bank, 5L), sms.getString("id")) // the id Paddhu de-duplicates on
    }

    @Test fun textsJoinTheirGroupAndTheSummaryIsSilent() {
        val n = notifier.build(IncomingSms("AX-AXISBK-S", bank, 5L, -1), quiet = false, notificationId = 3)
        assertEquals("com.ping.sms.MESSAGES", n.group)
        val spam = notifier.build(IncomingSms("VM-PROMO", "Win now", 5L, -1), quiet = true, notificationId = 4)
        assertEquals("com.ping.sms.SPAM", spam.group)
        val summary = notifier.buildSummary(listOf("A: one", "B: two"), 2, quiet = false)
        assertTrue(summary.flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0)
        assertEquals("com.ping.sms.MESSAGES", summary.group)
        assertEquals(android.app.Notification.GROUP_ALERT_CHILDREN, summary.groupAlertBehavior)
        assertEquals("2 new messages", summary.extras.getString("android.title"))
    }
}
