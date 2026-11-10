package com.ping.sms.platform

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import com.ping.sms.MainActivity
import com.ping.sms.R

/** The system notification of an incoming text (port of `SmsReceiver.showNotification`, same channels, ids, texts and buttons). */
class Notifier(private val context: Context) {
    private val manager: NotificationManager? get() = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    fun ensureChannels() {
        val m = manager ?: return
        val loud = NotificationChannel(ReceiveRules.CHANNEL_ID, ReceiveRules.CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH).apply {
            description = ReceiveRules.CHANNEL_DESCRIPTION
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
            )
        }
        m.createNotificationChannel(loud)
        m.createNotificationChannel(
            NotificationChannel(ReceiveRules.SPAM_CHANNEL_ID, ReceiveRules.SPAM_CHANNEL_NAME, NotificationManager.IMPORTANCE_LOW).apply { description = ReceiveRules.SPAM_CHANNEL_DESCRIPTION },
        )
    }

    /** Builds without showing, so tests can inspect it. [extraActions] is where Phase 4c adds "Add to Paddhu". */
    fun build(sms: IncomingSms, quiet: Boolean, notificationId: Int, extraActions: List<NotificationCompat.Action> = emptyList()): Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = Intent(context, MainActivity::class.java).apply {
            setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("sender", sms.sender)
            putExtra("body", sms.body)
        }
        val builder = NotificationCompat.Builder(context, ReceiveRules.channelId(quiet))
            .setSmallIcon(R.drawable.ic_stat_ping)
            .setColor(ReceiveRules.ACCENT)
            .setContentTitle(ReceiveRules.title(sms.sender, quiet))
            .setContentText(sms.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(sms.body))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(if (quiet) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH)
            .setDefaults(if (quiet) 0 else NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(context, notificationId, open, flags))

        ReceiveRules.copyOtpFor(sms.body, quiet)?.let { otp ->
            val copy = Intent(context, CopyOtpReceiver::class.java).apply {
                action = CopyOtpReceiver.ACTION_COPY_OTP
                putExtra(CopyOtpReceiver.EXTRA_OTP, otp)
                putExtra(CopyOtpReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            }
            builder.addAction(NotificationCompat.Action.Builder(0, ReceiveRules.copyOtpLabel(otp), PendingIntent.getBroadcast(context, notificationId, copy, flags)).build())
        }
        extraActions.forEach { builder.addAction(it) }
        return builder.build()
    }

    fun show(sms: IncomingSms, quiet: Boolean, extraActions: List<NotificationCompat.Action> = emptyList()): Int {
        ensureChannels()
        val id = ReceiveRules.notificationId(System.currentTimeMillis())
        manager?.notify(id, build(sms, quiet, id, extraActions))
        return id
    }
}
