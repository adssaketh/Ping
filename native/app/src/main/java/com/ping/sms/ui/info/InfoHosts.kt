package com.ping.sms.ui.info

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.ping.sms.BuildConfig
import com.ping.sms.platform.AppLog
import com.ping.sms.platform.NativeLogs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

private fun copyToClipboard(context: Context, text: String): Boolean = runCatching {
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Ping", text)); true
}.getOrDefault(false)

@Composable
fun PrivacyHost(visible: Boolean, onClose: () -> Unit) {
    InfoPanel(visible, "Privacy Policy", onClose) { PrivacyPolicyScreen() }
}

@Composable
fun CreditsHost(visible: Boolean, onClose: () -> Unit) {
    val ctx = LocalContext.current
    InfoPanel(visible, "Open source & credits", onClose) { CreditsScreen(onCopy = { copyToClipboard(ctx, it) }) }
}

/** Settings > Logs: recent activity and crash reports, with Copy all and Save to file (`LogsModal.tsx`). */
@Composable
fun LogsHost(visible: Boolean, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }

    fun flash(msg: String) { note = msg; scope.launch { delay(2200); if (note == msg) note = "" } }
    suspend fun build(): String = withContext(Dispatchers.IO) {
        LogReport.build(
            created = java.util.Date().toString(),
            app = "${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}, ${BuildConfig.FLAVOR})",
            device = "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            crash = AppLog.crashReports(), exits = NativeLogs.exits(ctx), appLog = AppLog.text(), logcat = NativeLogs.logcat(),
        )
    }
    fun refresh() { scope.launch { busy = true; try { text = build() } finally { busy = false } } }
    LaunchedEffect(visible) { if (visible) { note = ""; refresh() } }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) { flash("Cancelled"); return@rememberLauncherForActivityResult }
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray(Charsets.UTF_8)) } }
            }
            flash(ok.fold({ "Saved" }, { "Could not save: ${it.message ?: "unknown error"}" }))
        }
    }

    InfoPanel(visible, "Logs", onClose, note = note.ifEmpty { null }) {
        LogsScreen(
            text, busy, copiedNote = note == "Copied",
            onCopy = { flash(if (copyToClipboard(ctx, text)) "Copied" else "Could not copy") },
            onSave = { saver.launch(LogReport.fileName(LocalDateTime.now().toString())) },
            onRefresh = { refresh() },
            onClear = { AppLog.clear(); refresh(); flash("Cleared") },
        )
    }
}
