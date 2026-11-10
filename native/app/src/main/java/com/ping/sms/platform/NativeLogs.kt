package com.ping.sms.platform

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import java.util.Date

/** What the system knows (`getNativeLogs` in PingSmsPlugin.java): why Android ended earlier runs, and this app's recent system log. */
object NativeLogs {
    private val ExitReasons = listOf(
        "UNKNOWN", "EXIT_SELF", "SIGNALED", "LOW_MEMORY", "CRASH", "CRASH_NATIVE", "ANR", "INITIALIZATION_FAILURE", "PERMISSION_CHANGE",
        "EXCESSIVE_RESOURCE_USAGE", "USER_REQUESTED", "USER_STOPPED", "DEPENDENCY_DIED", "OTHER",
    )

    fun exitReasonName(code: Int) = ExitReasons.getOrNull(code) ?: code.toString()

    fun exits(context: Context): String = try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        am.getHistoricalProcessExitReasons(null, 0, 8).joinToString("") { i ->
            "${Date(i.timestamp)} | ${exitReasonName(i.reason)} | status=${i.status} | ${i.description ?: ""}\n"
        }
    } catch (e: Throwable) { "(could not read: $e)" }

    fun logcat(): String = try {
        val proc = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-t", "1500"))
        val sb = StringBuilder()
        proc.inputStream.bufferedReader(Charsets.UTF_8).use { r ->
            while (sb.length < 300_000) { sb.append(r.readLine() ?: break).append('\n') }
        }
        sb.toString()
    } catch (e: Throwable) { "(could not read system log: $e)" }
}
