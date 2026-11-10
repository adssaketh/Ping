package com.ping.sms.platform

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ping.sms.AppGraph
import com.ping.sms.BuildConfig

/**
 * Path 1 of the hand-over to Paddhu Pusthakam (A5.1): ONE message, from the long-press sheet of a message (the notification button
 * is built in [Notifier]). `dev` never contacts Paddhu: it builds the exact JSON and writes it to the Logs screen (master prompt A1b).
 */
object PaddhuSingle {
    data class Result(val ok: Boolean, val message: String)

    suspend fun send(context: Context, graph: AppGraph, messageId: String): Result {
        val m = graph.db.messages().get(messageId) ?: return Result(false, PaddhuShare.MSG_NOT_FOUND)
        if (m.isMine) return Result(false, PaddhuShare.MSG_ONLY_RECEIVED)
        val conv = graph.db.conversations().get(m.conversationId)
        val json = PaddhuShare.exportJson(PaddhuShare.longPressId(m.smsId, m.id), conv?.address ?: "Unknown", m.text, m.timestamp, PaddhuShare.isoNow(System.currentTimeMillis()))
        return open(context, json)
    }

    fun open(context: Context, json: String, readOnly: Boolean = BuildConfig.READ_ONLY): Result {
        if (readOnly) { AppLog.log("paddhu (dry run, nothing sent): $json"); return Result(true, PaddhuShare.MSG_DRY_RUN) }
        return try {
            context.startActivity(PaddhuShare.intentFor(json))
            Result(true, PaddhuShare.MSG_OPENING)
        } catch (e: ActivityNotFoundException) {
            Result(false, PaddhuShare.MSG_NOT_INSTALLED)
        } catch (e: Throwable) {
            Result(false, "${PaddhuShare.MSG_COULD_NOT_OPEN}: ${e.message}")
        }
    }
}

/** `dev` notification button "Add to Paddhu": writes the exact JSON to Logs instead of opening Paddhu (nothing leaves the app). */
class PaddhuDryRunReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val json = intent?.getStringExtra(EXTRA_JSON) ?: return
        AppLog.log("paddhu (dry run, nothing sent): $json")
        android.widget.Toast.makeText(context, PaddhuShare.MSG_DRY_RUN, android.widget.Toast.LENGTH_LONG).show()
    }
    companion object { const val EXTRA_JSON = "json" }
}
