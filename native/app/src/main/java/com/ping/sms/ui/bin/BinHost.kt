package com.ping.sms.ui.bin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ping.sms.AppGraph
import com.ping.sms.data.db.TrashEntity
import com.ping.sms.data.sms.NOT_AVAILABLE_IN_TEST_BUILD_MESSAGE
import com.ping.sms.data.sms.SmsRepository
import com.ping.sms.data.sms.WriteResult
import com.ping.sms.domain.DateText
import com.ping.sms.platform.AndroidIcuDates
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.pressScale
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.LucideIcon
import com.ping.sms.ui.icons.PingIcon
import com.ping.sms.ui.info.InfoPanel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZoneId

/** Profile menu > Recycle bin: deleted messages stay [SmsRepository.BIN_DAYS] days. Restoring needs Ping to be the default SMS app. */
@Composable
fun BinHost(graph: AppGraph, visible: Boolean, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val items by graph.db.trash().observeAll().collectAsState(emptyList())
    val dates = remember { DateText(AndroidIcuDates(), ZoneId.systemDefault()) }
    var note by remember { mutableStateOf("") }
    fun flash(msg: String) { note = msg; scope.launch { delay(2600); if (note == msg) note = "" } }
    LaunchedEffect(visible) { if (visible) { note = ""; runCatching { graph.sms.emptyExpiredBin() } } }

    fun restore(ids: List<String>) = scope.launch {
        when (graph.sms.restoreFromBin(ids)) {
            is WriteResult.Done -> flash(if (ids.size == 1) "Restored" else "Restored ${ids.size} messages")
            is WriteResult.NotAvailableInTestBuild -> flash(NOT_AVAILABLE_IN_TEST_BUILD_MESSAGE)
            else -> flash("Could not restore. Make Ping your default SMS app first.")
        }
    }

    InfoPanel(visible, "Recycle bin", onClose, note = note.ifEmpty { null }) {
        val c = PingTheme.colors
        Column(Modifier.fillMaxSize()) {
            PingText(
                "Deleted messages stay here for ${SmsRepository.BIN_DAYS} days, then are removed for good.",
                12f, c.outline, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            if (items.isNotEmpty()) Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BinButton(Lucide.RotateCcw, "Restore all") { restore(items.map { it.id }) }
                BinButton(Lucide.Trash2, "Empty bin") { scope.launch { graph.db.trash().deleteAll(); flash("Bin emptied") } }
            }
            if (items.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) { PingText("The recycle bin is empty.", 14f, c.outline) }
            } else LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(items, key = { it.id }) { m ->
                    BinCard(
                        m, dates, onRestore = { restore(listOf(m.id)) },
                        onDelete = { scope.launch { graph.db.trash().delete(listOf(m.id)); flash("Deleted for good") } },
                    )
                }
            }
        }
    }
}

@Composable
private fun BinCard(m: TrashEntity, dates: DateText, onRestore: () -> Unit, onDelete: () -> Unit) {
    val c = PingTheme.colors
    val daysLeft = (SmsRepository.BIN_DAYS - (System.currentTimeMillis() - m.deletedAt) / 86_400_000L).coerceAtLeast(0)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (c.isDark) c.slots.d2 else c.slots.surfaceHi).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PingText(m.address, 14f, c.strong, weight = FontWeight.SemiBold, maxLines = 1)
        PingText(m.body, 12f, c.onSurface, maxLines = 4)
        PingText("Deleted ${dates.formatConversationTime(m.deletedAt)} \u00B7 $daysLeft days left", 11f, c.outline)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BinButton(Lucide.RotateCcw, "Restore", onClick = onRestore)
            BinButton(Lucide.Trash2, "Delete forever", onClick = onDelete)
        }
    }
}

@Composable
private fun BinButton(icon: LucideIcon, label: String, onClick: () -> Unit) {
    val c = PingTheme.colors
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier.pressScale(source).clip(CircleShape).background(if (c.isDark) c.slots.d3 else c.pill)
            .clickable(interactionSource = source, indication = null, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PingIcon(icon, c.accent, 14.dp)
        PingText(label, 12f, c.accent, weight = FontWeight.SemiBold)
    }
}
