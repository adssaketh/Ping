package com.ping.sms.ui.reminders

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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ping.sms.AppGraph
import com.ping.sms.data.db.ReminderHiddenEntity
import com.ping.sms.domain.Reminder
import com.ping.sms.domain.ReminderKind
import com.ping.sms.domain.Reminders
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.chat.TonalCircle
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.pressScale
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.info.InfoPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

private const val LOOK_BACK_MS = 90L * 86_400_000L

/** Profile menu > Reminders: bills, parcels and trips found in messages of registered senders, earliest day first. Computed from the messages each time, so nothing goes stale. */
@Composable
fun RemindersHost(graph: AppGraph, visible: Boolean, onClose: () -> Unit, onOpenMessage: (conversationId: String, messageId: String) -> Unit) {
    val scope = rememberCoroutineScope()
    val zone = remember { ZoneId.systemDefault() }
    val snapshot by graph.inbox.snapshot.collectAsState()
    val hidden by graph.db.reminders().observeHidden().collectAsState(emptyList())
    val sources by remember(visible) {
        if (visible) graph.db.reminders().observeSources(System.currentTimeMillis() - LOOK_BACK_MS) else flowOf(emptyList())
    }.collectAsState(emptyList())

    val list by produceState(emptyList<Reminder>(), sources, hidden, snapshot.spamIds) {
        value = withContext(Dispatchers.Default) {
            val found = sources.mapNotNull { Reminders.read(it.id, it.conversationId, it.address, it.name, it.text, it.timestamp, zone) }
            Reminders.build(found, hidden.toSet(), snapshot.spamIds, LocalDate.now(zone))
        }
    }

    InfoPanel(visible, "Reminders", onClose) {
        val c = PingTheme.colors
        Column(Modifier.fillMaxSize()) {
            PingText(
                "Bills, parcels and trips found in messages from banks and companies. Ping can miss some, so open the message for the details.",
                12f, c.outline, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            if (list.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) { PingText("No reminders right now.", 14f, c.outline) }
            } else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(list, key = { it.key }) { r ->
                    ReminderCard(
                        r, Reminders.dueLabel(r, LocalDate.now(zone)),
                        onDone = { scope.launch { graph.db.reminders().hide(ReminderHiddenEntity(r.key, System.currentTimeMillis())) } },
                        onOpen = { onOpenMessage(r.conversationId, r.messageId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReminderCard(r: Reminder, due: String, onDone: () -> Unit, onOpen: () -> Unit) {
    val c = PingTheme.colors
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (c.isDark) c.slots.d2 else c.slots.surfaceHi).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TonalCircle(if (r.kind == ReminderKind.BILL) Lucide.Bell else Lucide.Calendar, c.pill, c.onPill)
            Column(Modifier.weight(1f)) {
                PingText(r.title, 14f, c.strong, weight = FontWeight.SemiBold, maxLines = 1)
                PingText(r.sender, 12f, c.outline, maxLines = 1)
            }
            PingText(due, 12f, c.accent, weight = FontWeight.SemiBold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(if (r.kind == ReminderKind.BILL) "Mark as paid" else "Done", onDone)
            Chip("Ignore", onDone)
            Chip("View SMS", onOpen)
        }
    }
}

@Composable
private fun Chip(label: String, onClick: () -> Unit) {
    val c = PingTheme.colors
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier.pressScale(source).clip(CircleShape).background(if (c.isDark) c.slots.d3 else c.pill)
            .clickable(interactionSource = source, indication = null, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    ) { PingText(label, 12f, c.accent, weight = FontWeight.SemiBold) }
}
