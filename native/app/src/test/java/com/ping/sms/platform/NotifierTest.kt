package com.ping.sms.platform

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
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
}
