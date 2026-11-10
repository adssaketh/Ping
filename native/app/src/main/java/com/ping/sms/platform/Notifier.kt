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
class Notifier(private val context: Context, private val readOnly: Boolean = com.ping.sms.BuildConfig.READ_ONLY) {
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
            .setGroup(ReceiveRules.groupKey(quiet))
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
        val m = manager
        m?.notify(id, build(sms, quiet, id, paddhuActions(sms, quiet, id) + extraActions))
        if (m != null) postSummary(m, quiet)
        return id
    }

    /** "Add to Paddhu": opens Paddhu Pusthakam with the transaction (notification button of the old app, same id rules). */
    fun paddhuActions(sms: IncomingSms, quiet: Boolean, notificationId: Int): List<NotificationCompat.Action> {
        if (!PaddhuShare.offerButton(sms.sender, sms.body, quiet)) return emptyList()
        return runCatching {
            val json = PaddhuShare.exportJson(com.ping.sms.domain.PaddhuIds.smsId(sms.body, sms.timestamp), sms.sender, sms.body, sms.timestamp)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            // `dev` never contacts Paddhu (A1b): its button only logs the JSON
            val pending = if (readOnly) PendingIntent.getBroadcast(context, notificationId + 1, Intent(context, PaddhuDryRunReceiver::class.java).putExtra(PaddhuDryRunReceiver.EXTRA_JSON, json), flags)
            else PendingIntent.getActivity(context, notificationId + 1, PaddhuShare.intentFor(json), flags)
            listOf(NotificationCompat.Action.Builder(0, PaddhuShare.BUTTON_LABEL, pending).build())
        }.getOrDefault(emptyList()) // no button if the message could not be packed (as before)
    }

    /** The group's summary line (silent: only the texts themselves make a sound). Android shows it only when two or more texts wait. */
    fun buildSummary(lines: List<String>, count: Int, quiet: Boolean): Notification {
        val open = Intent(context, MainActivity::class.java).apply { setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP) }
        val style = NotificationCompat.InboxStyle().setSummaryText(ReceiveRules.summaryTitle(count, quiet))
        lines.take(ReceiveRules.SUMMARY_MAX_LINES).forEach { style.addLine(it) }
        return NotificationCompat.Builder(context, ReceiveRules.channelId(quiet))
            .setSmallIcon(R.drawable.ic_stat_ping)
            .setColor(ReceiveRules.ACCENT)
            .setContentTitle(ReceiveRules.summaryTitle(count, quiet))
            .setStyle(style)
            .setGroup(ReceiveRules.groupKey(quiet))
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(context, ReceiveRules.summaryId(quiet), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            .build()
    }

    private fun postSummary(m: NotificationManager, quiet: Boolean) {
        val key = ReceiveRules.groupKey(quiet)
        val waiting = runCatching { m.activeNotifications.filter { it.notification.group == key && it.id != ReceiveRules.summaryId(quiet) } }.getOrDefault(emptyList())
        if (waiting.isEmpty()) return
        val lines = waiting.sortedByDescending { it.postTime }.map {
            val e = it.notification.extras
            ReceiveRules.summaryLine(e.getCharSequence("android.title")?.toString().orEmpty(), e.getCharSequence("android.text")?.toString().orEmpty())
        }
        m.notify(ReceiveRules.summaryId(quiet), buildSummary(lines, waiting.size, quiet))
    }
}
