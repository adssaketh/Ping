package com.ping.sms.ui.sheets

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ping.sms.domain.Linkify
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.chat.TonalCircle
import com.ping.sms.ui.chat.Tone
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.pressScale
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.LucideIcon
import com.ping.sms.ui.icons.PingIcon
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/* ------------------------------------------------------------- pure rules */

/** The wording and the red/neutral decision of LinkSheet.tsx. */
object LinkSheetRules {
    class Verdict(val host: String, val risky: Boolean, val note: String)

    private val numericHost = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")

    /** @param warn the chat looks like spam (spam scoring arrives in Phase 5, until then always false) */
    fun verdict(url: String, warn: Boolean): Verdict {
        val host = Linkify.hostOf(url)
        val numeric = numericHost.matches(host)
        val note = when {
            warn -> "This chat looks like spam. Do not open links or enter personal details or OTPs."
            numeric -> "This link goes to a number address, which real services rarely use. Be careful."
            else -> "Links in text messages can be fake. Only open ones you expected, from senders you trust."
        }
        return Verdict(host, warn || numeric, note)
    }
}

/** The quick times of ScheduleModal.tsx, built from the current time exactly as the old code did. */
object SchedulePresets {
    data class Preset(val id: String, val label: String, val timeLabel: String, val timestamp: Long)

    fun build(nowMs: Long, zone: ZoneId): List<Preset> {
        val now = Instant.ofEpochMilli(nowMs).atZone(zone)
        val today = now.toLocalDate()
        fun at(date: LocalDate, hour: Int) = date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
        return buildList {
            if (now.hour < 17) add(Preset("later_today", "Later today", "6:00 PM", at(today, 18)))
            if (now.hour < 20) add(Preset("tonight", "Later tonight", "9:00 PM", at(today, 21)))
            add(Preset("tomorrow_morning", "Tomorrow morning", "8:00 AM", at(today.plusDays(1), 8)))
            // the old code gave this one the id "custom" (harmless); it is just a fourth preset
            add(Preset("tomorrow_afternoon", "Tomorrow afternoon", "1:00 PM", at(today.plusDays(1), 13)))
        }
    }

    /**
     * The date and time the custom picker starts on: the next full hour. The old code took the date from `toISOString()` (the UTC
     * date, wrong for a few hours after local midnight in India) and wrote "24:00" after 11 pm, which made "Schedule" do nothing.
     * Both are deliberate fixes here.
     */
    fun defaultCustom(nowMs: Long, zone: ZoneId): LocalDateTime {
        val now = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDateTime()
        return now.withMinute(0).withSecond(0).withNano(0).plusHours(1)
    }

    fun toMillis(value: LocalDateTime, zone: ZoneId): Long = value.atZone(zone).toInstant().toEpochMilli()
}

/* ------------------------------------------------------------- composables */

@Composable
private fun SheetHandle() {
    Box(Modifier.padding(bottom = 12.dp).height(5.dp).fillMaxWidth(0.12f).clip(CircleShape).background(PingTheme.colors.cardLine))
}

@Composable
private fun PillButton(label: String, modifier: Modifier, bg: Color, fg: Color, icon: LucideIcon? = null, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Row(
        modifier.height(48.dp).pressScale(src).clip(CircleShape).background(bg).clickable(interactionSource = src, indication = null, onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { PingIcon(icon, fg, 16.dp); Box(Modifier.size(6.dp)) }
        PingText(label, 14f, fg, weight = FontWeight.SemiBold)
    }
}

/** "Open this link?" (LinkSheet.tsx, restyled). */
@Composable
fun LinkSheetContent(url: String, warn: Boolean, onCancel: () -> Unit, onCopy: () -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val c = PingTheme.colors
    val dark = c.isDark
    val v = remember(url, warn) { LinkSheetRules.verdict(url, warn) }
    val tile = if (dark) c.slots.d3 else c.slots.surfaceHi
    Column(modifier.padding(horizontal = 24.dp).padding(top = 14.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        SheetHandle()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (v.risky) TonalCircle(Lucide.ShieldAlert, Tone.errorBg(dark), Tone.errorFg(dark), size = 44.dp, iconSize = 20.dp)
            else TonalCircle(Lucide.ExternalLink, c.pill, c.onPill, size = 44.dp, iconSize = 20.dp)
            Column {
                PingText("Open this link?", 16f, c.onSurface, weight = FontWeight.Bold)
                PingText("It opens in your browser, outside Ping.", 12f, c.variant)
            }
        }
        Column(Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(tile).padding(horizontal = 16.dp, vertical = 12.dp)) {
            PingText(v.host, 14f, c.onSurface, weight = FontWeight.SemiBold)
            PingText(url, 12f, c.variant, maxLines = 4, modifier = Modifier.padding(top = 4.dp))
        }
        PingText(v.note, 12f, if (v.risky) Tone.errorFg(dark) else c.variant, weight = if (v.risky) FontWeight.Medium else FontWeight.Normal, modifier = Modifier.padding(top = 12.dp).fillMaxWidth())
        Row(Modifier.padding(top = 20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Cancel", Modifier.weight(1f), tile, c.variant, onClick = onCancel)
            PillButton("Copy", Modifier.weight(1f), tile, c.onSurface, Lucide.Copy, onClick = onCopy)
            PillButton("Open", Modifier.weight(1.3f), if (v.risky) Tone.errorFg(dark) else c.accent, if (v.risky) (if (dark) Color(0xFF3B1F1E) else Color.White) else c.onAccent, Lucide.ExternalLink, onClick = onOpen)
        }
    }
}

/** "Schedule send" (ScheduleModal.tsx, restyled): quick times, then "Pick date & time". */
@Composable
fun ScheduleSheetContent(nowMs: Long, zone: ZoneId, onPick: (Long) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val c = PingTheme.colors
    val context = LocalContext.current
    val presets = remember(nowMs, zone) { SchedulePresets.build(nowMs, zone) }
    var custom by remember { mutableStateOf(false) }
    var value by remember { mutableStateOf(SchedulePresets.defaultCustom(nowMs, zone)) }
    val is24 = remember { DateFormat.is24HourFormat(context) }
    val dateFmt = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy") }
    val timeFmt = remember(is24) { DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm a") }

    Column(modifier.padding(horizontal = 20.dp).padding(top = 14.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        SheetHandle()
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            TonalCircle(Lucide.Clock, c.pill, c.onPill, size = 36.dp, iconSize = 18.dp)
            PingText("Schedule send", 16f, c.onSurface, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 12.dp))
            val src = remember { MutableInteractionSource() }
            Box(Modifier.size(40.dp).pressScale(src).clip(CircleShape).clickable(interactionSource = src, indication = null, onClick = onClose), contentAlignment = Alignment.Center) { PingIcon(Lucide.X, c.outline, 20.dp) }
        }
        if (!custom) {
            presets.forEach { p ->
                val src = remember { MutableInteractionSource() }
                Row(
                    Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(20.dp)).clickable(interactionSource = src, indication = null) { onPick(p.timestamp) }.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TonalCircle(Lucide.Clock, c.pill, c.onPill)
                    PingText(p.label, 15f, c.onSurface, weight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(start = 14.dp))
                    PingText(p.timeLabel, 12f, c.outline, mono = true)
                }
            }
            Row(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(20.dp)).clickable { custom = true }.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TonalCircle(Lucide.Calendar, c.accent.copy(alpha = 0.14f), c.accent)
                PingText("Pick date & time", 15f, c.accent, weight = FontWeight.SemiBold, modifier = Modifier.padding(start = 14.dp))
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                PickerField("Select Date", value.toLocalDate().format(dateFmt)) {
                    val d = value.toLocalDate()
                    DatePickerDialog(context, { _, y, m, day -> value = value.withYear(y).withMonth(m + 1).withDayOfMonth(day) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                }
                PickerField("Select Time", value.toLocalTime().format(timeFmt)) {
                    TimePickerDialog(context, { _, h, min -> value = value.with(LocalTime.of(h, min)) }, value.hour, value.minute, is24).show()
                }
            }
            Row(Modifier.padding(top = 18.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Back", Modifier.weight(1f), if (c.isDark) c.slots.d3 else c.slots.surfaceHi, c.variant) { custom = false }
                PillButton("Schedule", Modifier.weight(1.3f), c.accent, c.onAccent) { onPick(SchedulePresets.toMillis(value, zone)) }
            }
        }
    }
}

@Composable
private fun PickerField(label: String, shown: String, onClick: () -> Unit) {
    val c = PingTheme.colors
    Column {
        PingText(label, 12f, c.variant, weight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 6.dp))
        Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(16.dp)).border(BorderStroke(1.dp, c.cardLine), RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
            PingText(shown, 15f, c.onSurface)
        }
    }
}
