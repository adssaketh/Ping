package com.ping.sms.platform

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.PersistableBundle
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat

/** The "Copy OTP" button of a notification (port of `CopyOtpReceiver.java`). */
class CopyOtpReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null || intent.action != ACTION_COPY_OTP) return
        val otp = intent.getStringExtra(EXTRA_OTP)
        if (otp.isNullOrEmpty()) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText("OTP", otp)
        // hide the code in Android's clipboard preview
        clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        clipboard.setPrimaryClip(clip)
        val id = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        if (id != -1) NotificationManagerCompat.from(context).cancel(id)
        Toast.makeText(context, "OTP $otp copied", Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val ACTION_COPY_OTP = "com.ping.sms.COPY_OTP"
        const val EXTRA_OTP = "otp"
        const val EXTRA_NOTIFICATION_ID = "notificationId"
    }
}
