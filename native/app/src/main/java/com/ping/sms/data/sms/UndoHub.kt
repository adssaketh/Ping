package com.ping.sms.data.sms

import com.ping.sms.data.db.PingDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** What the undo banner offers: [ids] are the recycle-bin ids of what was just deleted. */
class UndoItem(val serial: Long, val label: String, val ids: List<String>)

/**
 * The "Message deleted - Undo" banner. A delete offers its ids here; Undo takes them back out of the recycle bin, so it works exactly
 * as long as they are in the bin. One banner at a time: a newer delete replaces the older one (which stays in the bin for 30 days).
 */
class UndoHub(private val db: PingDatabase, private val sms: SmsRepository, private val scope: CoroutineScope, private val showMs: Long = SHOW_MS) {
    private val _item = MutableStateFlow<UndoItem?>(null)
    val item: StateFlow<UndoItem?> = _item
    private var serial = 0L
    private var timer: Job? = null

    /** Shows the banner when at least one of [ids] really went to the bin (a Ping-only draft never does). Returns whether it did. */
    suspend fun offer(label: String, ids: List<String>): Boolean {
        val binned = db.trash().get(ids).map { it.id }
        if (binned.isEmpty()) return false
        val mine = ++serial
        _item.value = UndoItem(mine, label, binned)
        timer?.cancel()
        timer = scope.launch { delay(showMs); if (_item.value?.serial == mine) _item.value = null }
        return true
    }

    fun dismiss() { timer?.cancel(); _item.value = null }

    /** Puts the messages back. Returns what the restore said, or null when there was nothing to undo. */
    suspend fun undo(): WriteResult? {
        val it = _item.value ?: return null
        dismiss()
        return sms.restoreFromBin(it.ids)
    }

    companion object { const val SHOW_MS = 6_000L }
}
