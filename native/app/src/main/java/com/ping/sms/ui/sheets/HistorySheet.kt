package com.ping.sms.ui.sheets

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ping.sms.AppGraph
import com.ping.sms.data.sms.YearCount
import com.ping.sms.theme.PingMotion
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.components.PingBottomSheet
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.SkeletonRow
import com.ping.sms.ui.components.TopProgress
import com.ping.sms.ui.components.rememberSkeletonSweep
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.PingIcon
import kotlinx.coroutines.delay
import java.text.NumberFormat

/** What a year row offers (HistorySheet.tsx): "Loaded" (done), "Loading" (this one is running), or the "Load" button. */
enum class YearRowState { Loaded, Loading, Load }

object HistoryRules {
    fun rowState(year: Int, loadedYears: List<Int>, loadingYear: Int?): YearRowState = when {
        year in loadedYears -> YearRowState.Loaded
        loadingYear == year -> YearRowState.Loading
        else -> YearRowState.Load
    }

    /** A row is tappable only when it is not loaded and nothing else is loading (`disabled={loaded || loadingYear !== null}`). */
    fun enabled(year: Int, loadedYears: List<Int>, loadingYear: Int?): Boolean = year !in loadedYears && loadingYear == null

    fun messagesLabel(count: Int, format: NumberFormat = NumberFormat.getIntegerInstance()): String =
        "${format.format(count)} ${if (count == 1) "message" else "messages"}"

    /** Rows rise in one after another: 0.05 s + 0.04 s per row, the 9th and later all use the 9th's delay. */
    fun staggerDelayMs(index: Int): Int = 50 + minOf(index, 8) * 40
}

/** "Show more": older messages are offered one year at a time. Put it at the ROOT of the screen. */
@Composable
fun HistorySheetHost(graph: AppGraph, visible: Boolean, onClose: () -> Unit) {
    val years by graph.sync.yearCounts.collectAsState()
    val loadingCounts by graph.sync.loadingYearCounts.collectAsState()
    val loaded by graph.sync.loadedYears.collectAsState(emptyList())
    val loadingYear by graph.sync.loadingYear.collectAsState()
    LaunchedEffect(visible) { if (visible) graph.sync.refreshYearCounts() }
    PingBottomSheet(visible = visible, onDismiss = onClose) {
        Box {
            HistorySheetContent(years, loadingCounts && years == null, loaded, loadingYear, onLoad = { graph.sync.loadYear(it) })
            if (loadingYear != null) TopProgress(Modifier.align(Alignment.TopCenter))
        }
    }
}

@Composable
fun HistorySheetContent(years: List<YearCount>?, findingYears: Boolean, loaded: List<Int>, loadingYear: Int?, onLoad: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = PingTheme.colors
    Column(modifier.padding(top = 12.dp)) {
        Box(Modifier.align(Alignment.CenterHorizontally).height(5.dp).fillMaxWidth(0.12f).clip(CircleShape).background(c.cardLine))
        Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(c.pill), contentAlignment = Alignment.Center) { PingIcon(Lucide.History, c.accent, 24.dp) }
            Column {
                PingText("Older messages", 18f, c.strong, weight = FontWeight.Bold)
                PingText("Pick a year to load. Loaded years come back every time you open Ping.", 12f, c.variant)
            }
        }
        Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 20.dp)) {
            when {
                findingYears -> { val sweep = rememberSkeletonSweep(); repeat(4) { SkeletonRow(it, sweep) } }
                years != null && years.isEmpty() -> PingText("No messages found on this phone.", 14f, c.variant, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 40.dp))
                else -> (years ?: emptyList()).forEachIndexed { i, y -> YearRow(i, y, HistoryRules.rowState(y.year, loaded, loadingYear), HistoryRules.enabled(y.year, loaded, loadingYear)) { onLoad(y.year) } }
            }
        }
    }
}

@Composable
private fun YearRow(index: Int, y: YearCount, state: YearRowState, enabled: Boolean, onClick: () -> Unit) {
    val c = PingTheme.colors
    val tile = if (c.isDark) c.slots.d3 else c.slots.surfaceHi
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(HistoryRules.staggerDelayMs(index).toLong()); a.animateTo(1f, PingMotion.standard()) }
    val src = remember { MutableInteractionSource() }
    Row(
        Modifier.graphicsLayer { alpha = a.value.coerceIn(0f, 1f); translationY = 14.dp.toPx() * (1f - a.value) }
            .fillMaxWidth().clip(RoundedCornerShape(24.dp)).clickable(enabled = enabled, interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(tile), contentAlignment = Alignment.Center) { PingIcon(Lucide.CalendarDays, c.accent, 20.dp) }
        Column(Modifier.weight(1f)) {
            PingText(y.year.toString(), 16f, c.strong, weight = FontWeight.Bold)
            PingText(HistoryRules.messagesLabel(y.count), 12f, c.variant)
        }
        when (state) {
            YearRowState.Loaded -> Row(Modifier.clip(CircleShape).background(c.pill).padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                PingIcon(Lucide.Check, c.onPill, 14.dp); PingText("Loaded", 12f, c.onPill, weight = FontWeight.SemiBold)
            }
            YearRowState.Loading -> Row(Modifier.clip(CircleShape).background(tile).padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val t = rememberInfiniteTransition(label = "spin")
                val angle by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart), label = "a")
                PingIcon(Lucide.RefreshCw, c.accent, 14.dp, Modifier.graphicsLayer { rotationZ = angle }); PingText("Loading", 12f, c.accent, weight = FontWeight.SemiBold)
            }
            YearRowState.Load -> Box(Modifier.clip(CircleShape).background(c.accent).padding(horizontal = 16.dp, vertical = 8.dp)) { PingText("Load", 12f, c.onAccent, weight = FontWeight.SemiBold) }
        }
    }
}
