package com.ping.sms.data.sms

import com.ping.sms.data.db.PingDatabase
import com.ping.sms.domain.Instrument
import com.ping.sms.ui.chat.AccountChip
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Which account or card each bank message belongs to (`instrumentIndex` in SMSContext.tsx 1995-2017). The old app indexed ALL
 * received messages of the transaction conversations together, because the resolver merges the same account written two ways
 * (a longer sender, ending digits). The index is rebuilt in the background when messages change and only starts when a chat
 * first asks for it.
 */
@OptIn(FlowPreview::class)
class InstrumentStore(db: PingDatabase, scope: CoroutineScope) {
    /** message id -> instrument key */
    val index: StateFlow<Map<String, String>> = db.messages().observeTransactionTexts()
        .debounce(250)
        .map { rows ->
            val sender = HashMap<String, String>(rows.size * 2)
            for (r in rows) sender[r.id] = r.address
            Instrument.index(rows.map { it.id to it.text }) { sender[it] ?: "" }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Lazily, emptyMap())

    /** `instrumentOfMessage`: the known account name when the table has it, else the generated label. */
    fun chipOf(messageId: String): AccountChip? = chipFor(index.value[messageId])

    companion object {
        fun chipFor(key: String?): AccountChip? {
            if (key == null) return null
            val known = Instrument.known(key)
            val label = known?.name ?: Instrument.label(key) ?: return null
            return AccountChip(label, known?.closed ?: Instrument.isClosed(key))
        }
    }
}
