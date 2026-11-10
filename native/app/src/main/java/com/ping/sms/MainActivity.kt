package com.ping.sms

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ping.sms.ui.AppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.ping.sms.platform.ShortcutHub.handle(intent) // launched from an app-icon shortcut
        com.ping.sms.platform.OpenSmsHub.handle(intent) // launched by Paddhu Pusthakam's "View SMS in Ping"
        val graph = graph
        setContent { AppRoot(graph) }
    }

    /** Re-opened by a shortcut while already running (launchMode singleTask). */
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        com.ping.sms.platform.ShortcutHub.handle(intent)
        com.ping.sms.platform.OpenSmsHub.handle(intent)
    }

    override fun onStart() { super.onStart(); com.ping.sms.platform.AppForeground.onStart(); graph.paddhuAutoSend.kickIfEnabled(graph.scope) }
    override fun onStop() { com.ping.sms.platform.AppForeground.onStop(); super.onStop() }
}
