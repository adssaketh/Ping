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
        val graph = graph
        setContent { AppRoot(graph) }
    }

    override fun onStart() { super.onStart(); com.ping.sms.platform.AppForeground.onStart() }
    override fun onStop() { com.ping.sms.platform.AppForeground.onStop(); super.onStop() }
}
