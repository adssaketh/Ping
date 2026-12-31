package com.ping.sms.ui.bin

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ping.sms.AppGraph
import com.ping.sms.data.db.TrashEntity
import com.ping.sms.data.sms.NOT_AVAILABLE_IN_TEST_BUILD_MESSAGE
import com.ping.sms.data.sms.SmsRepository
import com.ping.sms.data.sms.WriteResult
import com.ping.sms.domain.DateText
import com.ping.sms.domain.Phone
import com.ping.sms.platform.AndroidIcuDates
import com.ping.sms.theme.PingFonts
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.chat.Tone
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.pressScale
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.LucideIcon
import com.ping.sms.ui.icons.PingIcon
import com.ping.sms.ui.info.InfoPanel
import com.ping.sms.ui.sheets.SheetConfirmDelete
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.util.Locale

private const val DAY_MS = 86_400_000L
private const val SOON_DAYS = 3L

private enum class BinFilter(val label: String) { ALL("All"), RECEIVED("Received"), SENT("Sent"), SOON("Expiring soon") }

/** What the confirm card is asking about. */
private sealed interface BinConfirm {
    object EmptyBin : BinConfirm
    class DeleteThese(val ids: List<String>) : BinConfirm
}

private fun daysLeft(m: TrashEntity, now: Long): Long = (SmsRepository.BIN_DAYS - (now - m.deletedAt) / DAY_MS).coerceAtLeast(0)

/**
 * Profile menu > Recycle bin: deleted messages stay [SmsRepository.BIN_DAYS] days. Restoring needs Ping to be the default SMS app.
 * Search, filters, long-press to select several, and a confirm card before anything is deleted for good.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BinHost(graph: AppGraph, visible: Boolean, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val items by graph.db.trash().observeAll().collectAsState(emptyList())
    val dates = remember { DateText(AndroidIcuDates(), ZoneId.systemDefault()) }
    val names by produceState(emptyMap<String, String>(), visible, items.size) {
        value = if (visible) runCatching { graph.contacts.nameMap() }.getOrDefault(emptyMap()) else emptyMap()
    }
    var note by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(BinFilter.ALL) }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var expanded by remember { mutableStateOf(emptySet<String>()) }
    var confirm by remember { mutableStateOf<BinConfirm?>(null) }
    fun flash(msg: String) { note = msg; scope.launch { delay(2600); if (note == msg) note = "" } }
    LaunchedEffect(visible) {
        if (visible) { note = ""; query = ""; filter = BinFilter.ALL; selected = emptySet(); expanded = emptySet(); confirm = null; runCatching { graph.sms.emptyExpiredBin() } }
    }
    // a message restored or deleted elsewhere must not stay selected
    LaunchedEffect(items) { val ids = items.mapTo(HashSet()) { it.id }; selected = selected.filterTo(HashSet()) { it in ids } }

    fun restore(ids: List<String>) = scope.launch {
        when (graph.sms.restoreFromBin(ids)) {
            is WriteResult.Done -> { selected = selected - ids.toSet(); flash(if (ids.size == 1) "Restored" else "Restored ${ids.size} messages") }
            is WriteResult.NotAvailableInTestBuild -> flash(NOT_AVAILABLE_IN_TEST_BUILD_MESSAGE)
            else -> flash("Could not restore. Make Ping your default SMS app first.")
        }
    }
    fun deleteForGood(ids: List<String>) = scope.launch {
        graph.db.trash().delete(ids); selected = selected - ids.toSet()
        flash(if (ids.size == 1) "Deleted for good" else "Deleted ${ids.size} messages for good")
    }
    fun toggle(id: String) { selected = if (id in selected) selected - id else selected + id }

    InfoPanel(visible, "Recycle bin", onClose, note = note.ifEmpty { null }) {
        val c = PingTheme.colors
        val now = System.currentTimeMillis()
        val q = query.trim().lowercase(Locale.ROOT)
        val shown = items.filter { m ->
            val kindOk = when (filter) {
                BinFilter.ALL -> true
                BinFilter.RECEIVED -> !m.isSent
                BinFilter.SENT -> m.isSent
                BinFilter.SOON -> daysLeft(m, now) <= SOON_DAYS
            }
            kindOk && (q.isEmpty() || m.body.lowercase(Locale.ROOT).contains(q) || m.address.lowercase(Locale.ROOT).contains(q) ||
                (names[Phone.key(m.address)]?.lowercase(Locale.ROOT)?.contains(q) == true))
        }
        val soonCount = items.count { daysLeft(it, now) <= SOON_DAYS }
        Column(Modifier.fillMaxSize()) {
            PingText(
                "Deleted messages stay here for ${SmsRepository.BIN_DAYS} days, then are removed for good.",
                12f, c.outline, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            val pending = confirm
            if (pending != null) {
                val ids = when (pending) { is BinConfirm.DeleteThese -> pending.ids; BinConfirm.EmptyBin -> emptyList() }
                SheetConfirmDelete(
                    title = when (pending) {
                        BinConfirm.EmptyBin -> "Empty the recycle bin?"
                        is BinConfirm.DeleteThese -> if (ids.size == 1) "Delete this message for good?" else "Delete ${ids.size} messages for good?"
                    },
                    body = "This cannot be undone.",
                    onCancel = { confirm = null },
                    onConfirm = {
                        confirm = null
                        when (pending) {
                            BinConfirm.EmptyBin -> scope.launch { graph.db.trash().deleteAll(); selected = emptySet(); flash("Bin emptied") }
                            is BinConfirm.DeleteThese -> deleteForGood(ids)
                        }
                    },
                )
            }
            if (items.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) { PingText("The recycle bin is empty.", 14f, c.outline) }
            } else {
                SearchField(query) { query = it }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BinFilter.values().forEach { f ->
                        val label = if (f == BinFilter.SOON && soonCount > 0) "${f.label} $soonCount" else f.label
                        Pill(label, filter == f) { filter = f }
                    }
                }
                if (selected.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(20.dp)).background(c.pill).padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PingText("${selected.size} selected", 13f, c.onPill, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        BinButton(Lucide.RotateCcw, "Restore") { restore(selected.toList()) }
                        BinButton(Lucide.Trash2, "Delete") { confirm = BinConfirm.DeleteThese(selected.toList()) }
                        BinButton(Lucide.X, "") { selected = emptySet() }
                    }
                } else {
                    val oldest = items.minOf { daysLeft(it, now) }
                    PingText(
                        "${items.size} ${if (items.size == 1) "message" else "messages"} \u00B7 next goes in ${if (oldest == 1L) "1 day" else "$oldest days"}. Long-press to select.",
                        12f, c.outline, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BinButton(Lucide.RotateCcw, "Restore all") { restore(items.map { it.id }) }
                        BinButton(Lucide.Trash2, "Empty bin") { confirm = BinConfirm.EmptyBin }
                    }
                }
                if (shown.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) { PingText("No deleted messages match.", 14f, c.outline) }
                } else LazyColumn(
                    Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(shown, key = { it.id }) { m ->
                        val selecting = selected.isNotEmpty()
                        BinCard(
                            m = m, name = names[Phone.key(m.address)], dates = dates, left = daysLeft(m, now),
                            isSelected = m.id in selected, selecting = selecting, isExpanded = m.id in expanded,
                            onTap = { if (selecting) toggle(m.id) else expanded = if (m.id in expanded) expanded - m.id else expanded + m.id },
                            onLong = { toggle(m.id) },
                            onRestore = { restore(listOf(m.id)) },
                            onDelete = { confirm = BinConfirm.DeleteThese(listOf(m.id)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(text: String, onChange: (String) -> Unit) {
    val c = PingTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(CircleShape).background(if (c.isDark) c.slots.d3 else c.pill).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PingIcon(Lucide.Search, c.outline, 16.dp)
        BasicTextField(
            value = text, onValueChange = onChange, singleLine = true,
            textStyle = TextStyle(color = c.onSurface, fontSize = 14.sp, fontFamily = PingFonts.FullStack),
            cursorBrush = SolidColor(c.accent),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (text.isEmpty()) BasicText("Search deleted messages", style = TextStyle(color = c.outline, fontSize = 14.sp, fontFamily = PingFonts.FullStack), maxLines = 1)
                    inner()
                }
            },
        )
        if (text.isNotEmpty()) {
            val source = remember { MutableInteractionSource() }
            Box(Modifier.clip(CircleShape).clickable(interactionSource = source, indication = null) { onChange("") }.padding(2.dp)) { PingIcon(Lucide.X, c.outline, 16.dp) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BinCard(
    m: TrashEntity, name: String?, dates: DateText, left: Long, isSelected: Boolean, selecting: Boolean, isExpanded: Boolean,
    onTap: () -> Unit, onLong: () -> Unit, onRestore: () -> Unit, onDelete: () -> Unit,
) {
    val c = PingTheme.colors
    val dark = c.isDark
    val soon = left <= SOON_DAYS
    val title = name?.takeIf { it.isNotBlank() } ?: m.address
    val initial = title.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "#"
    val source = remember { MutableInteractionSource() }
    val bg = if (isSelected) c.pill else if (dark) c.slots.d2 else c.slots.surfaceHi
    Column(
        Modifier.fillMaxWidth().pressScale(source).clip(RoundedCornerShape(20.dp)).background(bg)
            .combinedClickable(interactionSource = source, indication = null, onClick = onTap, onLongClick = onLong).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(if (isSelected) c.accent else if (dark) c.slots.d3 else c.pill), contentAlignment = Alignment.Center) {
                if (isSelected) PingIcon(Lucide.Check, c.onAccent, 18.dp) else PingText(initial, 15f, c.accent, weight = FontWeight.SemiBold)
            }
            Column(Modifier.weight(1f)) {
                PingText(title, 14f, c.strong, weight = FontWeight.SemiBold, maxLines = 1)
                PingText(
                    "${if (m.isSent) "You sent" else "Received"} \u00B7 deleted ${dates.formatConversationTime(m.deletedAt)}", 11f, c.outline, maxLines = 1,
                )
            }
            Box(Modifier.clip(CircleShape).background(if (soon) Tone.errorBg(dark) else if (dark) c.slots.d3 else c.pill).padding(horizontal = 10.dp, vertical = 4.dp)) {
                PingText(if (left == 1L) "1 day left" else "$left days left", 11f, if (soon) Tone.errorFg(dark) else c.accent, weight = FontWeight.SemiBold, maxLines = 1)
            }
        }
        PingText(m.body, 13f, c.onSurface, maxLines = if (isExpanded) Int.MAX_VALUE else 3)
        if (!selecting) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BinButton(Lucide.RotateCcw, "Restore", onClick = onRestore)
            BinButton(Lucide.Trash2, "Delete forever", onClick = onDelete)
        }
    }
}

@Composable
private fun Pill(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = PingTheme.colors
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier.pressScale(source).clip(CircleShape).background(if (selected) c.accent else if (c.isDark) c.slots.d3 else c.pill)
            .clickable(interactionSource = source, indication = null, onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
    ) { PingText(label, 12f, if (selected) c.onAccent else c.accent, weight = FontWeight.SemiBold, maxLines = 1) }
}

@Composable
private fun BinButton(icon: LucideIcon, label: String, onClick: () -> Unit) {
    val c = PingTheme.colors
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier.pressScale(source).clip(CircleShape).background(if (c.isDark) c.slots.d3 else c.pill)
            .clickable(interactionSource = source, indication = null, onClick = onClick).padding(horizontal = if (label.isEmpty()) 10.dp else 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PingIcon(icon, c.accent, 14.dp)
        if (label.isNotEmpty()) PingText(label, 12f, c.accent, weight = FontWeight.SemiBold, maxLines = 1)
    }
}
