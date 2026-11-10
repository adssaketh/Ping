package com.ping.sms.platform

import java.util.concurrent.atomic.AtomicInteger

/** True while an activity of Ping is started: the in-app banner and chime only play then (the old web view only ran while open). */
object AppForeground {
    private val started = AtomicInteger(0)
    fun onStart() { started.incrementAndGet() }
    fun onStop() { started.updateAndGet { maxOf(0, it - 1) } }
    val isOpen: Boolean get() = started.get() > 0
}
