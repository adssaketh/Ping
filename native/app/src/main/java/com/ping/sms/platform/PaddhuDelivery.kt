package com.ping.sms.platform

import android.content.Context
import android.net.Uri
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ping.sms.AppGraph
import com.ping.sms.BuildConfig
import com.ping.sms.data.db.OutboxEntity
import com.ping.sms.data.db.PingDatabase
import com.ping.sms.data.settings.SettingsStore
import com.ping.sms.domain.PaddhuIds
import com.ping.sms.domain.TransactionDetector
import com.ping.sms.graph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/** What one call to Paddhu's provider answered. */
sealed class PaddhuAnswer {
    /** `ok=true`: Paddhu stored the message. */
    object Stored : PaddhuAnswer()
    /** Paddhu answered `ok=false` about THIS message (e.g. "nothing usable was sent"): the next messages may still go through. */
    data class RefusedMessage(val error: String) : PaddhuAnswer()
    /** Paddhu could not be reached or refused everything (not installed, "caller not allowed", inbox full, no answer): stop and try later. */
    data class Unreachable(val error: String) : PaddhuAnswer()
}

/** The one call of path 2 (A5.1). An interface so the queue logic is tested with a fake and `dev` can never reach Paddhu. */
fun interface PaddhuTransport { fun enqueue(json: String): PaddhuAnswer }

/** `ContentResolver.call(content://com.mansaketh.paddhupusthakam.pinginbox, "enqueue", json, null)`: success only when the reply has `ok=true`. Call from a background thread. */
class ProviderTransport(private val context: Context) : PaddhuTransport {
    override fun enqueue(json: String): PaddhuAnswer = try {
        val answer = context.contentResolver.call(Uri.parse("content://$AUTHORITY"), METHOD_ENQUEUE, json, null)
        when {
            answer == null -> PaddhuAnswer.Unreachable("Paddhu Pusthakam did not answer")
            answer.getBoolean("ok", false) -> PaddhuAnswer.Stored
            else -> classify(answer.getString("error", "refused") ?: "refused")
        }
    } catch (e: Throwable) {
        // IllegalArgumentException "Unknown URI" when Paddhu is not installed, SecurityException, ...
        PaddhuAnswer.Unreachable("${e.javaClass.simpleName}: ${e.message}")
    }

    companion object {
        /** Same as PingInboxProvider.AUTHORITY in Paddhu Pusthakam. Built from the one package constant. */
        const val AUTHORITY = PaddhuShare.PACKAGE + ".pinginbox"
        const val METHOD_ENQUEUE = "enqueue"
        /** The only refusal that is about one message (PingInboxProvider: size limit or not a JSON object); all others stop the run. */
        const val ERR_NOTHING_USABLE = "nothing usable was sent"
        fun classify(error: String): PaddhuAnswer =
            if (error == ERR_NOTHING_USABLE) PaddhuAnswer.RefusedMessage(error) else PaddhuAnswer.Unreachable(error)
    }
}

data class PaddhuRunReport(val delivered: Int, val remaining: Int, val lastError: String?) {
    /** WorkManager should schedule a retry with backoff while something is left. */
    val needsRetry: Boolean get() = remaining > 0
}

/**
 * Path 2 of the hand-over (A5.2 item 3): every bank message is STORED in the Room outbox before the first attempt, de-duplicated by its id,
 * and leaves the queue only when Paddhu confirmed it. Nothing is dropped silently (the old app stopped adding at 200). The status in
 * Settings reads from here: last sent, waiting, last error.
 */
class PaddhuOutbox(
    private val db: PingDatabase,
    private val settings: SettingsStore,
    private val log: (String) -> Unit = { AppLog.log("paddhu: $it") },
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** `PaddhuInbox.shouldSend`: switch on, not a phone number, passes the transaction or fixed-deposit test. */
    fun shouldSend(autoSend: Boolean, sender: String, body: String): Boolean =
        autoSend && !TransactionDetector.looksLikePhoneNumber(sender) &&
            (TransactionDetector.isTransactionSms(body) || TransactionDetector.isFixedDepositSms(body))

    /** The JSON of one new message: from = to = its date, id = `PaddhuIds.smsId`, raw sender and body, `kind` and `category` added (SPEC.md). */
    /** The brand fields are filled from the sender header by [PaddhuShare.exportJson] when the caller passes none. */
    fun jsonFor(sender: String, body: String, timestamp: Long, category: String?, brand: String? = null, brandKey: String? = null): String =
        PaddhuShare.exportJson(PaddhuIds.smsId(body, timestamp), sender, body, timestamp, null, brand, brandKey, PaddhuShare.kindOf(body), category)

    suspend fun store(sender: String, body: String, timestamp: Long, category: String?, brand: String? = null, brandKey: String? = null): Boolean {
        val id = PaddhuIds.smsId(body, timestamp)
        return db.outbox().enqueue(OutboxEntity(id, jsonFor(sender, body, timestamp, category, brand, brandKey), sender, timestamp, now()))
    }

    /**
     * Tries every waiting message, oldest first. A refusal about one message is recorded and the run goes on; when Paddhu cannot be reached the run
     * stops (the rest would fail the same way) and everything stays queued. Blocks for the provider calls: call from a background thread.
     */
    suspend fun deliverPending(transport: PaddhuTransport): PaddhuRunReport {
        var delivered = 0
        var lastError: String? = null
        for (item in db.outbox().pending()) {
            when (val a = transport.enqueue(item.json)) {
                PaddhuAnswer.Stored -> {
                    val t = now()
                    db.outbox().markDelivered(item.smsId, t)
                    settings.updateFlags { it.copy(paddhuLastSentAt = t, paddhuLastError = "") }
                    delivered++
                }
                is PaddhuAnswer.RefusedMessage -> { lastError = a.error; db.outbox().markFailedAttempt(item.smsId, now(), a.error) }
                is PaddhuAnswer.Unreachable -> {
                    lastError = a.error
                    db.outbox().markFailedAttempt(item.smsId, now(), a.error)
                    break
                }
            }
        }
        val remaining = db.outbox().pendingCount()
        if (lastError != null) settings.updateFlags { it.copy(paddhuLastError = lastError) }
        log("delivered $delivered, waiting $remaining" + (lastError?.let { ", last error: $it" } ?: ""))
        return PaddhuRunReport(delivered, remaining, lastError)
    }
}

/** WorkManager side: ONE unique chain, exponential backoff, kicked by every trigger of A5.2 item 3. */
object PaddhuScheduler {
    const val UNIQUE_NAME = "paddhu-delivery"
    const val PERIODIC_NAME = "paddhu-delivery-periodic"
    const val BACKOFF_SECONDS = 30L
    const val PERIODIC_HOURS = 6L

    /** Scheduling must never crash the app or a receiver (WorkManager can be unavailable, e.g. in unit tests): a failure is logged, the queue stays in Room and the next trigger tries again. */
    private inline fun guarded(what: String, block: () -> Unit) {
        try { block() } catch (e: Throwable) { AppLog.log("paddhu: scheduling ($what) failed: ${e.javaClass.simpleName}: ${e.message}") }
    }

    /** Run the queue now (a new bank SMS, the app opened, the switch turned on, boot). A run already in progress is followed by another, so a message stored meanwhile is never missed. */
    fun kick(context: Context) = guarded("kick") {
        val request = OneTimeWorkRequestBuilder<PaddhuDeliveryWorker>().setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS).build()
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    fun startPeriodic(context: Context) = guarded("periodic") {
        val request = PeriodicWorkRequestBuilder<PaddhuDeliveryWorker>(PERIODIC_HOURS, TimeUnit.HOURS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(PERIODIC_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun stop(context: Context) = guarded("stop") {
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork(PERIODIC_NAME)
        // waiting messages stay in the outbox; they go out when the switch is turned on again
    }
}

class PaddhuDeliveryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val graph = applicationContext.graph
        if (BuildConfig.READ_ONLY) return Result.success() // `dev` never contacts Paddhu
        if (!graph.settings.current().paddhuAutoSend) return Result.success()
        val report = graph.paddhuOutbox.deliverPending(ProviderTransport(applicationContext))
        return if (report.needsRetry) Result.retry() else Result.success()
    }
}

/** What the receive path and the app call. */
class PaddhuAutoSend(private val graph: AppGraph, private val context: Context, private val readOnly: Boolean = BuildConfig.READ_ONLY) {
    /**
     * A new SMS arrived. `dev` only writes the exact JSON to Logs (nothing is queued or sent, A1b). `prod` stores it BEFORE the first attempt, then kicks delivery.
     * Never throws.
     */
    suspend fun onNewSms(sender: String, body: String, timestamp: Long, category: String?) {
        try {
            val outbox = graph.paddhuOutbox
            if (!outbox.shouldSend(graph.settings.current().paddhuAutoSend, sender, body)) return
            if (readOnly) { AppLog.log("paddhu auto-send (dry run, nothing sent): " + outbox.jsonFor(sender, body, timestamp, category)); return }
            outbox.store(sender, body, timestamp, category)
            PaddhuScheduler.kick(context)
        } catch (e: Throwable) {
            AppLog.log("paddhu: could not queue the message: ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    /** The app was opened: try the waiting messages again (A5.2 item 3). `prod` only, and only while the switch is on. */
    fun kickIfEnabled(scope: CoroutineScope) {
        if (readOnly) return
        scope.launch { if (graph.settings.current().paddhuAutoSend) PaddhuScheduler.kick(context) }
    }

    /** Keeps the periodic run and the first run in step with the switch (switch on = run now + every 6 h; off = periodic run stopped). `prod` only. */
    fun watchSwitch(scope: CoroutineScope) {
        if (readOnly) return
        scope.launch {
            graph.settings.settings.map { it.paddhuAutoSend }.distinctUntilChanged().collect { on ->
                if (on) { PaddhuScheduler.startPeriodic(context); PaddhuScheduler.kick(context) } else PaddhuScheduler.stop(context)
            }
        }
    }
}
