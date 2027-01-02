package com.ping.sms.ui.reminders

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.ping.sms.theme.PingFonts
import com.ping.sms.theme.PingMotion
import com.ping.sms.ui.components.CategoryArt
import com.ping.sms.ui.components.CategoryTile
import com.ping.sms.ui.motion.LocalHaptics
import com.ping.sms.ui.motion.RollingText
import com.ping.sms.ui.motion.Stamp
import com.ping.sms.ui.motion.switchNudge
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ping.sms.AppGraph
import com.ping.sms.data.db.ReminderHiddenEntity
import com.ping.sms.domain.Reminder
import com.ping.sms.domain.ReminderGroup
import com.ping.sms.domain.ReminderKind
import com.ping.sms.domain.ReminderSplit
import com.ping.sms.domain.Reminders
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.chat.Tone
import com.ping.sms.ui.chat.TonalCircle
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.pressScale
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.LucideIcon
import com.ping.sms.ui.icons.PingIcon
import com.ping.sms.ui.info.InfoPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val LOOK_BACK_MS = 90L * 86_400_000L

/**
 * Profile menu > Reminders: bills, parcels and trips found in messages of registered senders.
 * Computed from the messages each time, so nothing goes stale. "Done" and "Ignore" are kept in the same small table
 * (done ones under a "~done|" key) so both can be undone from the lists at the bottom.
 */
@Composable
fun RemindersHost(graph: AppGraph, visible: Boolean, onClose: () -> Unit, onOpenMessage: (conversationId: String, messageId: String) -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val zone = remember { ZoneId.systemDefault() }
    val snapshot by graph.inbox.snapshot.collectAsState()
    val stored by graph.db.reminders().observeHidden().collectAsState(emptyList())
    val sources by remember(visible) {
        if (visible) graph.db.reminders().observeSources(System.currentTimeMillis() - LOOK_BACK_MS) else flowOf(emptyList())
    }.collectAsState(emptyList())

    var filter by remember { mutableStateOf<ReminderKind?>(null) }
    var showDone by remember { mutableStateOf(false) }
    var showIgnored by remember { mutableStateOf(false) }
    var showSnoozed by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    fun flash(msg: String) { note = msg; scope.launch { delay(2600); if (note == msg) note = "" } }
    LaunchedEffect(visible) { if (visible) { note = ""; filter = null } }

    val split by produceState(ReminderSplit.EMPTY, sources, stored, snapshot.spamIds) {
        value = withContext(Dispatchers.Default) {
            val found = sources.mapNotNull { Reminders.read(it.id, it.conversationId, it.address, it.name, it.text, it.timestamp, zone) }
            Reminders.split(found, stored.toSet(), snapshot.spamIds, LocalDate.now(zone))
        }
    }
    val today = LocalDate.now(zone)

    fun mark(key: String, msg: String) = scope.launch { graph.db.reminders().hide(ReminderHiddenEntity(key, System.currentTimeMillis())); flash(msg) }
    fun undo(r: Reminder, msg: String) = scope.launch {
        graph.db.reminders().unhide(Reminders.doneKey(r.key)); graph.db.reminders().unhide(r.key); flash(msg)
    }
    /** The amount of a bill, or the PNR of a trip. */
    fun copyDetail(r: Reminder) {
        val amount = Reminders.plainAmount(r)
        val text = amount ?: Reminders.pnrOf(r) ?: return
        val what = if (amount != null) "Amount" else "PNR"
        val ok = runCatching { (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(what, text)) }.isSuccess
        flash(if (ok) "$what copied" else "Could not copy")
    }
    fun snooze(r: Reminder, days: Long) = scope.launch {
        val until = today.plusDays(days)
        graph.db.reminders().hide(ReminderHiddenEntity(Reminders.snoozeKey(r.key, until), System.currentTimeMillis()))
        flash("Snoozed until ${until.format(DATE_SHORT)}")
    }
    fun wake(r: Reminder) = scope.launch {
        Reminders.snoozeKeysOf(stored, r.key).forEach { graph.db.reminders().unhide(it) }
        flash("Back in your list")
    }
    /** Opens the calendar app's "new event" screen for the day, all day; nothing is written until the user saves it there. */
    fun addToCalendar(r: Reminder) {
        val day = r.due.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() // all-day events are in UTC
        val intent = Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE, "${r.title} \u00B7 ${r.sender}")
            .putExtra(CalendarContract.Events.DESCRIPTION, "From a message in Ping" + (r.amount?.let { ", amount $it" } ?: ""))
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, day)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, day + 86_400_000L)
            .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(intent) }.isFailure) flash("No calendar app found")
    }

    InfoPanel(visible, "Reminders", onClose, note = note.ifEmpty { null }) {
        val c = PingTheme.colors
        fun shown(l: List<Reminder>) = if (filter == null) l else l.filter { it.kind == filter }
        val active = shown(split.active)
        val done = shown(split.done)
        val ignored = shown(split.ignored)
        val snoozed = shown(split.snoozed)
        val billsDue = split.active.filter { it.kind == ReminderKind.BILL }
        val everything = split.active.size + split.snoozed.size + split.done.size + split.ignored.size

        if (everything == 0) {
            Column(Modifier.fillMaxSize()) {
                Intro()
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) { PingText("No reminders right now.", 14f, c.outline) }
            }
        } else LazyColumn(
            Modifier.fillMaxSize().switchNudge(filter?.ordinal ?: -1),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item("intro") { Intro(horizontal = 0.dp) }
            if (billsDue.isNotEmpty()) item("summary") { SummaryCard(billsDue, today) }
            item("filters") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterPill("All ${split.active.size}", filter == null) { filter = null }
                    ReminderKind.values().forEach { k ->
                        val n = split.active.count { it.kind == k }
                        if (n > 0 || filter == k) FilterPill("${kindPlural(k)} $n", filter == k) { filter = if (filter == k) null else k }
                    }
                }
            }
            if (active.isEmpty()) item("empty") {
                Box(Modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
                    PingText(if (split.active.isEmpty()) "All caught up" else "Nothing here. Try another filter.", 14f, c.outline)
                }
            }
            ReminderGroup.values().forEach { g ->
                val rows = active.filter { Reminders.group(it, today) == g }
                if (rows.isNotEmpty()) {
                    item("h:${g.name}") {
                        PingText(
                            "${g.title.uppercase(Locale.ROOT)} \u00B7 ${rows.size}", 11f,
                            if (g == ReminderGroup.OVERDUE) Tone.errorFg(c.isDark) else c.outline,
                            weight = FontWeight.SemiBold, letterSpacingEm = 0.06f, modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                        )
                    }
                    items(rows, key = { "a:${it.key}" }) { r ->
                        Box(Modifier.animateItem()) { ReminderCard(
                            r, g, Reminders.dueLabel(r, today),
                            onDone = { mark(Reminders.doneKey(r.key), if (r.kind == ReminderKind.BILL) "Marked as paid" else "Marked as done") },
                            onIgnore = { mark(r.key, "Ignored") },
                            onOpen = { onOpenMessage(r.conversationId, r.messageId) },
                            onCopy = if (Reminders.plainAmount(r) != null || Reminders.pnrOf(r) != null) ({ copyDetail(r) }) else null,
                            onSnooze = { days -> snooze(r, days.toLong()) },
                            onCalendar = { addToCalendar(r) },
                        ) }
                    }
                }
            }
            if (snoozed.isNotEmpty()) {
                item("snz:h") { FoldHeader("Snoozed", snoozed.size, showSnoozed) { showSnoozed = !showSnoozed } }
                if (showSnoozed) items(snoozed, key = { "s:${it.key}" }) { r ->
                    val back = split.snoozedUntil[r.key]?.format(DATE_SHORT)
                    QuietRow(r, "Wake now", if (back != null) "Back on $back" else Reminders.dueLabel(r, today), onAction = { wake(r) }, onOpen = { onOpenMessage(r.conversationId, r.messageId) })
                }
            }
            if (done.isNotEmpty()) {
                item("done:h") { FoldHeader("Done", done.size, showDone) { showDone = !showDone } }
                if (showDone) items(done, key = { "d:${it.key}" }) { r ->
                    QuietRow(r, "Undo", Reminders.dueLabel(r, today), onAction = { undo(r, "Moved back") }, onOpen = { onOpenMessage(r.conversationId, r.messageId) })
                }
            }
            if (ignored.isNotEmpty()) {
                item("ign:h") { FoldHeader("Ignored", ignored.size, showIgnored) { showIgnored = !showIgnored } }
                if (showIgnored) items(ignored, key = { "i:${it.key}" }) { r ->
                    QuietRow(r, "Bring back", Reminders.dueLabel(r, today), onAction = { undo(r, "Brought back") }, onOpen = { onOpenMessage(r.conversationId, r.messageId) })
                }
            }
        }
    }
}

private fun kindPlural(k: ReminderKind) = when (k) { ReminderKind.BILL -> "Bills"; ReminderKind.PARCEL -> "Parcels"; ReminderKind.TRIP -> "Trips" }

private fun kindIcon(k: ReminderKind): LucideIcon = when (k) { ReminderKind.BILL -> Lucide.CreditCard; ReminderKind.PARCEL -> Lucide.Clock; ReminderKind.TRIP -> Lucide.CalendarDays }

private val DATE_FMT: DateTimeFormatter get() = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())
private val DATE_SHORT: DateTimeFormatter get() = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())

@Composable
private fun Intro(horizontal: androidx.compose.ui.unit.Dp = 16.dp) {
    PingText(
        "Bills, parcels and trips found in messages from banks and companies. Ping can miss some, so open the message for the details.",
        12f, PingTheme.colors.outline, modifier = Modifier.padding(horizontal = horizontal, vertical = 4.dp),
    )
}

@Composable
private fun SummaryCard(bills: List<Reminder>, today: LocalDate) {
    val c = PingTheme.colors
    val total = Reminders.amountDue(bills)
    val overdue = bills.count { it.due.isBefore(today) }
    val unknown = bills.count { Reminders.amountValue(it) == null }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.pill).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TonalCircle(Lucide.CreditCard, c.accent, c.onAccent, size = 44.dp, iconSize = 22.dp)
        Column(Modifier.weight(1f)) {
            PingText("BILLS TO PAY", 11f, c.onPill, weight = FontWeight.SemiBold, letterSpacingEm = 0.06f)
            RollingText(
                Reminders.rupees(total), Reminders.rupees(total).filter { it.isDigit() || it == '.' }.toDoubleOrNull() ?: 0.0,
                style = TextStyle(color = c.onPill, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, fontFamily = PingFonts.FullStack, fontFeatureSettings = "tnum"),
            )
            val line = buildString {
                append(if (bills.size == 1) "1 bill" else "${bills.size} bills")
                if (overdue > 0) append(" \u00B7 $overdue overdue")
                if (unknown > 0) append(" \u00B7 $unknown without an amount")
            }
            PingText(line, 12f, c.onPill)
        }
    }
}

@Composable
private fun ReminderCard(
    r: Reminder, group: ReminderGroup, due: String, onDone: () -> Unit, onIgnore: () -> Unit, onOpen: () -> Unit, onCopy: (() -> Unit)?,
    onSnooze: (days: Int) -> Unit, onCalendar: () -> Unit,
) {
    val c = PingTheme.colors
    val dark = c.isDark
    val overdue = group == ReminderGroup.OVERDUE
    val today = group == ReminderGroup.TODAY
    val bg = when { overdue -> Tone.errorBg(dark); today -> Tone.amberBg(dark); else -> if (dark) c.slots.d2 else c.slots.surfaceHi }
    val accent = when { overdue -> Tone.errorFg(dark); today -> Tone.amberFg(dark); else -> c.accent }
    var snoozeOpen by remember(r.key) { mutableStateOf(false) }
    // the stamp lands first, then the card moves to Done
    var stamped by remember(r.key) { mutableStateOf(false) }
    val haptics = LocalHaptics.current
    LaunchedEffect(stamped) {
        if (!stamped) return@LaunchedEffect
        delay((PingMotion.StampFallMs + PingMotion.StampRestMs + PingMotion.QuickMs).toLong())
        onDone()
        delay(PingMotion.LeaveWaitMs) // still here: the write failed
        stamped = false
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(bg).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CategoryTile(when (r.kind) { ReminderKind.BILL -> CategoryArt.Bills; ReminderKind.PARCEL -> CategoryArt.Shopping; ReminderKind.TRIP -> CategoryArt.Trip }, 36.dp)
            Column(Modifier.weight(1f)) {
                PingText(r.title, 14f, c.strong, weight = FontWeight.SemiBold, maxLines = 1)
                PingText(r.sender, 12f, c.outline, maxLines = 1)
            }
            Column(horizontalAlignment = Alignment.End) {
                if (r.amount != null) PingText(r.amount, 14f, c.strong, weight = FontWeight.SemiBold, tabularNums = true, maxLines = 1)
                PingText(due, 12f, accent, weight = FontWeight.SemiBold, maxLines = 1)
            }
        }
        PingText(r.due.format(DATE_FMT), 11f, c.outline)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(
                when (r.kind) { ReminderKind.BILL -> "Mark as paid"; ReminderKind.PARCEL -> "Received"; ReminderKind.TRIP -> "Done" },
                filled = true, onClick = { if (!stamped) { haptics.confirm(); stamped = true } },
            )
            if (stamped) Stamp(if (r.kind == ReminderKind.BILL) "PAID" else "DONE", Color(0xFF2F8F4E))
            Chip("View SMS", onClick = onOpen)
            if (onCopy != null) IconChip(Lucide.Copy, onCopy)
            Box(Modifier.weight(1f))
            val source = remember { MutableInteractionSource() }
            Box(Modifier.pressScale(source).clip(CircleShape).clickable(interactionSource = source, indication = null, onClick = onIgnore).padding(horizontal = 10.dp, vertical = 8.dp)) {
                PingText("Ignore", 12f, c.outline, weight = FontWeight.SemiBold)
            }
        }
        // second row: snooze (pick a day) and the calendar
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (snoozeOpen) {
                Chip("Tomorrow") { snoozeOpen = false; onSnooze(1) }
                Chip("3 days") { snoozeOpen = false; onSnooze(3) }
                Chip("1 week") { snoozeOpen = false; onSnooze(7) }
                IconChip(Lucide.X) { snoozeOpen = false }
            } else {
                Chip("Snooze") { snoozeOpen = true }
                Chip("Add to calendar", onClick = onCalendar)
            }
        }
    }
}

@Composable
private fun QuietRow(r: Reminder, action: String, due: String, onAction: () -> Unit, onOpen: () -> Unit) {
    val c = PingTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (c.isDark) c.slots.d2 else c.slots.surfaceHi)
            .clickable(onClick = onOpen).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PingIcon(kindIcon(r.kind), c.outline, 18.dp)
        Column(Modifier.weight(1f)) {
            PingText(r.title, 13f, c.onSurface, maxLines = 1)
            PingText("${r.sender} \u00B7 $due", 11f, c.outline, maxLines = 1)
        }
        Chip(action, onClick = onAction)
    }
}

@Composable
private fun FoldHeader(label: String, count: Int, open: Boolean, onToggle: () -> Unit) {
    val c = PingTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onToggle).padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PingText("${label.uppercase(Locale.ROOT)} \u00B7 $count", 11f, c.outline, weight = FontWeight.SemiBold, letterSpacingEm = 0.06f, modifier = Modifier.weight(1f))
        PingIcon(if (open) Lucide.ChevronDown else Lucide.ChevronRight, c.outline, 16.dp)
    }
}

@Composable
private fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = PingTheme.colors
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier.pressScale(source).clip(CircleShape).background(if (selected) c.accent else if (c.isDark) c.slots.d3 else c.pill)
            .clickable(interactionSource = source, indication = null, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    ) { PingText(label, 12f, if (selected) c.onAccent else c.accent, weight = FontWeight.SemiBold, maxLines = 1) }
}

@Composable
private fun Chip(label: String, filled: Boolean = false, onClick: () -> Unit) {
    val c = PingTheme.colors
    val source = remember { MutableInteractionSource() }
    val bg: Color = if (filled) c.accent else if (c.isDark) c.slots.d3 else c.pill
    Box(
        Modifier.pressScale(source).clip(CircleShape).background(bg)
            .clickable(interactionSource = source, indication = null, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    ) { PingText(label, 12f, if (filled) c.onAccent else c.accent, weight = FontWeight.SemiBold, maxLines = 1) }
}

@Composable
private fun IconChip(icon: LucideIcon, onClick: () -> Unit) {
    val c = PingTheme.colors
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier.pressScale(source).clip(CircleShape).background(if (c.isDark) c.slots.d3 else c.pill)
            .clickable(interactionSource = source, indication = null, onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
    ) { PingIcon(icon, c.accent, 14.dp) }
}
