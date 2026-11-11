package com.ping.sms.platform

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.ping.sms.AppGraph
import com.ping.sms.BuildConfig
import com.ping.sms.data.db.PaddhuRangeRow
import com.ping.sms.domain.TransactionDetector
import java.io.File

/**
 * Path 3 of the hand-over to Paddhu Pusthakam (A5.1): a date range, as the file `ping-sms-for-paddhu.json` in the cache folder, shared as
 * `application/json` with `EXTRA_STREAM` through the FileProvider `${applicationId}.fileprovider` (read permission granted), in a chooser
 * titled "Send to Paddhu Pusthakam". Only received messages of business senders (conversation not `personal`, address not a phone number) that
 * pass `isTransactionSms`, oldest first, id = the phone's SMS `_id`. `dev` builds the same JSON and writes it to Logs instead (A1b).
 */
object PaddhuRange {
    const val FILE_NAME = "ping-sms-for-paddhu.json"
    const val CHOOSER_TITLE = "Send to Paddhu Pusthakam"

    /**
     * DECISION (6a): fixed-deposit messages stay OUT of the date-range file until the updated Paddhu Pusthakam (6b) can import them from it
     * (A5.2 item 4: Paddhu first, then Ping). Flip this in the release that follows the Paddhu update.
     */
    const val INCLUDE_FIXED_DEPOSITS = false

    const val MSG_NOTHING = "No transaction messages in that date range"
    const val MSG_SHEET_FAILED = "Could not open the share sheet"
    fun msgSharing(n: Int) = "Sharing $n transaction messages. Choose Paddhu Pusthakam."

    /** `paddhuExportRows`: what goes into the file (also what the Settings counter counts), oldest first. */
    fun items(rows: List<PaddhuRangeRow>, includeFixedDeposits: Boolean = INCLUDE_FIXED_DEPOSITS, brand: (String) -> Pair<String, String>? = { a -> com.ping.sms.domain.BrandTable.forSender(a)?.let { it.name to it.key } }): List<PaddhuShare.Item> =
        rows.asSequence()
            .filter { !TransactionDetector.looksLikePhoneNumber(it.address) }
            .filter { TransactionDetector.isTransactionSms(it.text) || (includeFixedDeposits && TransactionDetector.isFixedDepositSms(it.text)) }
            .sortedBy { it.timestamp } // stable, like the old sort
            .map { r ->
                val b = brand(r.address)
                PaddhuShare.Item(r.smsId, r.address, r.text, r.timestamp, b?.first, b?.second, PaddhuShare.kindOf(r.text), r.category)
            }
            .toList()

    fun json(items: List<PaddhuShare.Item>, fromMs: Long, toMs: Long, nowMs: Long): String =
        PaddhuShare.exportJson(items, fromMs, toMs, PaddhuShare.isoNow(nowMs))

    data class Result(val ok: Boolean, val message: String)

    /** Reads the rows, builds the file text and opens the share sheet (or, in `dev`, logs the text). */
    suspend fun send(context: Context, graph: AppGraph, fromMs: Long, toMs: Long, readOnly: Boolean = BuildConfig.READ_ONLY): Result {
        return try {
            val items = items(graph.db.messages().paddhuRangeRows(fromMs, toMs))
            if (items.isEmpty()) return Result(false, MSG_NOTHING)
            val json = json(items, fromMs, toMs, System.currentTimeMillis())
            AppLog.log("paddhu export: ${items.size} messages, ${json.length} chars" + if (readOnly) " (dry run)" else "; opening the share sheet")
            if (readOnly) { AppLog.log("paddhu (dry run, nothing sent): $json"); return Result(true, PaddhuShare.MSG_DRY_RUN) }
            if (!share(context, json)) Result(false, MSG_SHEET_FAILED) else Result(true, msgSharing(items.size))
        } catch (e: Throwable) {
            AppLog.log("paddhu export: FAILED ${e.message}")
            Result(false, "Could not send: ${e.message ?: "unknown error"}")
        }
    }

    private fun share(context: Context, json: String): Boolean = try {
        val file = File(context.cacheDir, FILE_NAME)
        file.writeText(json, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("Ping SMS", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, CHOOSER_TITLE).apply { addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(chooser)
        true
    } catch (e: Throwable) {
        AppLog.log("paddhu export: share failed ${e.message}")
        false
    }
}
