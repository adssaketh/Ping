package com.ping.sms.ui.info

/** The text of Settings > Logs (`buildReport` in LogsModal.tsx): same headings, same order. */
object LogReport {
    fun build(created: String, app: String, device: String, crash: String, exits: String, appLog: String, logcat: String): String = listOf(
        "===== PING LOG =====",
        "Created: $created",
        "App: $app",
        "Device: $device",
        "",
        "===== CRASH REPORTS (saved when the app crashed) =====",
        crash.trim().ifEmpty { "(none)" },
        "",
        "===== WHY ANDROID ENDED EARLIER RUNS (newest first) =====",
        exits.trim().ifEmpty { "(none)" },
        "",
        "===== APP LOG (recent activity and errors) =====",
        appLog.ifEmpty { "(empty)" },
        "",
        "===== ANDROID SYSTEM LOG (this app only, recent) =====",
        logcat.trim().ifEmpty { "(empty)" },
    ).joinToString("\n")

    /** `ping-log-2026-11-07-07-53-00.txt` */
    fun fileName(isoLocal: String): String = "ping-log-" + isoLocal.take(19).replace(Regex("[:T]"), "-") + ".txt"
}
