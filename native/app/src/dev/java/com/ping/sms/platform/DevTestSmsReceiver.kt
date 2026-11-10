package com.ping.sms.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ping.sms.graph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** `dev` only: pushes a made-up text through the real receive pipeline (notification, banner, chime) without touching the phone's messages. */
class DevTestSmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val sender = intent?.getStringExtra("sender") ?: "AX-TESTBK-S"
        val body = intent?.getStringExtra("body") ?: "Your OTP is 482913. Do not share it."
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { ReceivePipeline(app.graph, Notifier(app)).handle(app, IncomingSms(sender, body, System.currentTimeMillis(), -1), storeInProvider = false) }
            finally { pending.finish() }
        }
    }
}
