package com.ping.sms.platform

import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Small in-app log (`src/utils/appLog.ts`): the last 600 lines, each cut at 2000 characters, kept in memory and mirrored to a file so a problem
 * is still there after a crash. Errors are written at once, other lines a moment later. Plus the crash file of the old `installCrashLogger`
 * (a crash with its stack trace, kept up to 200 000 bytes).
 */
object AppLog {
    const val MaxLines = 600
    const val MaxLineLength = 2000
    private const val CrashMax = 200_000L

    private val lines = ArrayDeque<String>()
    private var dir: File? = null
    private var started = false
    private val stampFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")

    private fun logFile() = File(dir, "ping-applog.txt")
    private fun crashFile() = File(dir, "ping-crash.log")

    /** Call once, as early as possible (Application.onCreate). */
    @Synchronized
    fun start(context: Context) {
        if (started) return
        started = true
        dir = context.filesDir
        runCatching { logFile().takeIf { it.exists() }?.readLines()?.takeLast(MaxLines)?.let { lines.addAll(it) } }
        add("INFO", "--- app started ---")
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }
                add("ERROR", "Uncaught on ${thread.name}: $error")
                val f = crashFile()
                if (f.length() > CrashMax) f.delete()
                f.appendText(
                    "=== CRASH ${java.util.Date()} | thread=${thread.name} | ${Build.MANUFACTURER} ${Build.MODEL} | Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) ===\n$trace\n",
                )
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** `appLog('step')`: a line in the in-app log (and in logcat). */
    fun log(message: String, level: String = "LOG") {
        Log.println(if (level == "ERROR") Log.ERROR else Log.INFO, "Ping", message)
        add(level, message)
    }

    @Synchronized
    private fun add(level: String, message: String) {
        val text = if (message.length > MaxLineLength) message.take(MaxLineLength) + "…" else message
        lines.addLast("${stampFormat.format(LocalDateTime.now())} [$level] $text")
        while (lines.size > MaxLines) lines.removeFirst()
        if (dir != null) runCatching { logFile().writeText(lines.joinToString("\n")) }
    }

    @Synchronized fun text(): String = lines.joinToString("\n")

    @Synchronized
    fun clear() {
        lines.clear()
        runCatching { logFile().delete() }
        runCatching { crashFile().delete() }
    }

    /** Saved crash reports, newest last; at most 200 000 bytes read (like the old code). */
    fun crashReports(): String = try {
        val f = crashFile()
        if (f.exists()) f.inputStream().use { it.readNBytes(minOf(f.length(), CrashMax).toInt()) }.toString(Charsets.UTF_8) else ""
    } catch (e: Throwable) { "(could not read crash file: $e)" }
}
