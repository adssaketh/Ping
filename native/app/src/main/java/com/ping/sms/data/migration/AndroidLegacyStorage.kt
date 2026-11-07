package com.ping.sms.data.migration

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.ByteArrayInputStream

/**
 * Reads what the old Capacitor app left behind. The old web layer kept its data in localStorage of origin `https://localhost`
 * (capacitor.config.json: androidScheme https, default host localhost). The app's WebView profile survives an update, so a
 * hidden WebView of THIS app that loads the same origin sees the same localStorage. Every request is answered from memory:
 * nothing is fetched from the network. Not testable on the JVM: proven by the emulator job (docs/data-sources.md) and on the phone.
 */
class AndroidLegacyStorage(private val context: Context, private val timeoutMs: Long = 20_000) : LegacyStorage {

    override suspend fun read(): LegacySnapshot = LegacySnapshot(readLocalStorage(), readPrefs())

    private fun readPrefs(): LegacyPrefs {
        val paddhu = context.getSharedPreferences("ping_paddhu", Context.MODE_PRIVATE)
        val setup = context.getSharedPreferences("ping_setup", Context.MODE_PRIVATE)
        return LegacyPrefs(
            paddhuAutoSend = if (paddhu.contains("autoSend")) paddhu.getBoolean("autoSend", false) else null,
            paddhuLastSentAt = if (paddhu.contains("lastSentAt")) paddhu.getLong("lastSentAt", 0L) else null,
            paddhuLastError = paddhu.getString("lastError", null),
            paddhuOutbox = paddhu.getStringSet("outbox", null)?.toSet().orEmpty(),
            askedGroups = listOf("sms", "contacts", "notifications").filter { setup.getBoolean("asked_$it", false) }.toSet(),
        )
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun readLocalStorage(): Map<String, String?> {
        val result = CompletableDeferred<Map<String, String?>>()
        val main = Handler(Looper.getMainLooper())
        var view: WebView? = null
        main.post {
            try {
                val w = WebView(context.applicationContext)
                view = w
                w.settings.javaScriptEnabled = true
                w.settings.domStorageEnabled = true
                w.settings.allowFileAccess = false
                w.settings.blockNetworkLoads = true
                w.webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(v: WebView, request: WebResourceRequest): WebResourceResponse =
                        WebResourceResponse("text/html", "utf-8", ByteArrayInputStream("<!doctype html><html><body></body></html>".toByteArray()))

                    override fun onPageFinished(v: WebView, url: String) {
                        val keys = LegacyKeys.all.joinToString(",") { "'$it'" }
                        val js = "(function(){var o={};[$keys].forEach(function(k){try{o[k]=localStorage.getItem(k)}catch(e){o[k]=null}});return JSON.stringify(o)})()"
                        v.evaluateJavascript(js) { raw ->
                            try {
                                // evaluateJavascript hands back a JSON string literal that itself holds JSON
                                val inner = (Json.parseToJsonElement(raw ?: "null") as? JsonPrimitive)?.contentOrNull ?: "{}"
                                val obj = Json.parseToJsonElement(inner) as JsonObject
                                result.complete(obj.mapValues { (_, v) -> if (v is JsonNull) null else (v as JsonPrimitive).contentOrNull })
                            } catch (e: Exception) {
                                result.completeExceptionally(e)
                            }
                        }
                    }
                }
                w.loadUrl("https://localhost/__ping_migrate")
            } catch (e: Exception) {
                result.completeExceptionally(e)
            }
        }
        try {
            return withTimeout(timeoutMs) { result.await() }
        } finally {
            main.post { view?.destroy(); view = null }
        }
    }
}
