package com.ping.sms.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Required to be eligible as the default SMS app for WAP push / MMS. Like the old app it does nothing else (MMS is not shown in Ping). */
class MmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) { /* intentionally empty, same as MmsReceiver.java */ }
}
