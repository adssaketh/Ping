package com.ping.sms.ui.info

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.rememberCoroutineScope
import com.ping.sms.R
import com.ping.sms.theme.PingFonts
import com.ping.sms.theme.PingMotion
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.PingType
import com.ping.sms.ui.components.Shadows
import com.ping.sms.ui.components.cssShadow
import com.ping.sms.ui.components.pressScale
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.LucideIcon
import com.ping.sms.ui.icons.PingIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The frame shared by Logs, Credits and Privacy (identical in the three modals): backdrop `bg-black/40`, panel fades in while it rises 64 dp
 * and grows from 0.97 with the standard spring; leaving: 40 dp and 0.98. From 640 dp wide it is a centred dialog (`sm:max-w-2xl h-[90vh] rounded-[32px]`).
 */
@Composable
fun InfoPanel(visible: Boolean, title: String, onClose: () -> Unit, modifier: Modifier = Modifier, note: String? = null, content: @Composable () -> Unit) {
    val progress = remember { Animatable(0f) }
    var mounted by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) { mounted = true; progress.animateTo(1f, PingMotion.standard()) }
        else if (mounted) { progress.animateTo(0f, PingMotion.standard()); mounted = false }
    }
    if (!mounted) return
    val c = PingTheme.colors
    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth >= 640.dp
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }.background(Color.Black.copy(alpha = 0.40f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        )
        val shape = if (wide) RoundedCornerShape(32.dp) else RoundedCornerShape(0.dp)
        val panel = Modifier.graphicsLayer {
            val p = progress.value
            val rise = if (visible) 64.dp.toPx() else 40.dp.toPx()
            alpha = p.coerceIn(0f, 1f); translationY = rise * (1f - p)
            val sc = (if (visible) 0.97f else 0.98f) + (1f - (if (visible) 0.97f else 0.98f)) * p
            scaleX = sc; scaleY = sc
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                panel.then(if (wide) Modifier.widthIn(max = 672.dp).fillMaxHeight(0.9f).cssShadow(shape, Shadows.X2l).border(1.dp, c.cardLine, shape) else Modifier.fillMaxSize())
                    .clip(shape).background(c.screen)
                    .then(if (wide) Modifier else Modifier.windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars)))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
            ) {
                Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val source = remember { MutableInteractionSource() }
                    Box(Modifier.pressScale(source).size(40.dp).clip(CircleShape).clickable(interactionSource = source, indication = null, onClick = onClose), contentAlignment = Alignment.Center) {
                        PingIcon(Lucide.ArrowLeft, c.variant, 20.dp)
                    }
                    PingText(title, 16f, c.strong, weight = FontWeight.SemiBold)
                    if (!note.isNullOrEmpty()) {
                        Box(Modifier.weight(1f).padding(end = 8.dp), contentAlignment = Alignment.CenterEnd) { PingText(note, 12f, c.outline) }
                    }
                }
                content()
            }
        }
    }
}

/** Each section rises in (18 dp, fade) with a delay, like the old `motion.section` entrances. */
@Composable
internal fun Rise(delayMs: Int, fromY: Dp = 18.dp, scaleFrom: Float = 1f, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(delayMs.toLong()); p.animateTo(1f, PingMotion.standard()) }
    Box(modifier.graphicsLayer {
        alpha = p.value.coerceIn(0f, 1f); translationY = fromY.toPx() * (1f - p.value)
        val s = scaleFrom + (1f - scaleFrom) * p.value; scaleX = s; scaleY = s
    }) { content() }
}

/** `**bold**` -> bold spans. */
internal fun richText(text: String): AnnotatedString = buildAnnotatedString {
    val parts = text.split("**")
    parts.forEachIndexed { i, part -> if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(part) } else append(part) }
}

@Composable
private fun RichBody(text: String, color: Color, sizeSp: Float, modifier: Modifier = Modifier) {
    BasicText(
        richText(text), modifier,
        style = TextStyle(color = color, fontSize = sizeSp.sp, fontFamily = PingFonts.FullStack, lineHeight = (sizeSp * PingType.Relaxed).sp),
    )
}

/** Icon tile + title above an indented body (`w-9 h-9 rounded-[14px]`, body `pl-12`). */
@Composable
private fun TitledSection(icon: LucideIcon, title: String, content: @Composable () -> Unit) {
    val c = PingTheme.colors
    val chip = if (c.isDark) c.slots.d3 else c.slots.surfaceHi
    Column {
        Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(14.dp)).background(chip), contentAlignment = Alignment.Center) { PingIcon(icon, c.accent, 18.dp) }
            PingText(title, 16f, c.strong, weight = FontWeight.SemiBold)
        }
        Box(Modifier.padding(start = 48.dp)) { content() }
    }
}

// ------------------------------------------------------------------ Privacy Policy

@Composable
fun PrivacyPolicyScreen() {
    val c = PingTheme.colors
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 40.dp)) {
        Rise(80, 16.dp) {
            Column(Modifier.padding(top = 8.dp, bottom = 24.dp)) {
                Image(painterResource(R.drawable.ping_icon), null, Modifier.padding(bottom = 16.dp).size(56.dp).cssShadow(RoundedCornerShape(20.dp), Shadows.Xs).clip(RoundedCornerShape(20.dp)), contentScale = ContentScale.Crop)
                PingText("Your messages are yours", 32f, c.strong, weight = FontWeight.Bold, lineHeightSp = 36f, letterSpacingEm = -0.025f)
                PingText(
                    "Ping is an SMS app that works on your phone. This page explains, in plain words, what it can see and what it does with it.",
                    14f, c.variant, lineHeightSp = 14f * PingType.Relaxed, modifier = Modifier.padding(top = 8.dp),
                )
                PingText("Last updated ${PolicyInfo.Date}", 12f, c.outline, modifier = Modifier.padding(top = 12.dp))
            }
        }
        Column(Modifier.padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PolicyText.Highlights.forEachIndexed { i, h ->
                Rise(140 + i * 50, 18.dp, 0.97f) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(if (c.isDark) c.slots.primaryDeep.copy(alpha = 0.40f) else c.slots.primaryContainer.copy(alpha = 0.70f)).padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(16.dp)).background(if (c.isDark) c.slots.primaryLight else c.slots.primary), contentAlignment = Alignment.Center) { PingIcon(h.icon, c.onAccent, 20.dp) }
                        Column {
                            PingText(h.title, 14f, c.onPill, weight = FontWeight.SemiBold)
                            PingText(h.body, 12f, c.onPill.copy(alpha = 0.80f), lineHeightSp = 12f * PingType.Relaxed, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
            PolicyText.Sections.forEachIndexed { i, section ->
                Rise(300 + minOf(i, 8) * 40, 20.dp) {
                    TitledSection(section.icon, section.title) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            section.blocks.forEach { b ->
                                when (b) {
                                    is PolicyBlock.Para -> RichBody(b.text, c.variant, 14f)
                                    is PolicyBlock.Bullets -> Column(verticalArrangement = Arrangement.spacedBy(if (b.disc) 6.dp else 10.dp), modifier = Modifier.padding(start = if (b.disc) 20.dp else 0.dp)) {
                                        b.items.forEach { item ->
                                            Row {
                                                if (b.disc) BasicText("\u2022  ", style = TextStyle(color = c.variant, fontSize = 14.sp, fontFamily = PingFonts.FullStack))
                                                RichBody(item, c.variant, 14f, Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.padding(top = 40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(painterResource(R.drawable.ping_icon), null, Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)), contentScale = ContentScale.Crop)
            PingText("Ping \u00B7 Standard SMS", 12f, c.outline)
        }
    }
}

// ------------------------------------------------------------------ Open source & credits

private const val PingRepo = "github.com/adssaketh/Ping"
private const val DatasetRepo = "github.com/junioralive/india-spam-sms-classification"
internal val BuiltWith = listOf("Kotlin", "Jetpack Compose", "Room", "DataStore", "Kotlin Coroutines", "kotlinx.serialization", "Haze", "Lucide icons", "Your phone\u2019s own system font")

@Composable
private fun LinkRow(label: String, url: String, onCopy: (String) -> Boolean) {
    val c = PingTheme.colors
    var copied by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Row(
        Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (c.isDark) c.slots.d3 else c.slots.surfaceHi).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            PingText(label, 11f, c.outline)
            PingText(url, 12f, c.onSurface, mono = true, maxLines = 1)
        }
        val source = remember { MutableInteractionSource() }
        Row(
            Modifier.pressScale(source).clip(CircleShape).background(if (c.isDark) c.slots.d2 else Color.White)
                .clickable(interactionSource = source, indication = null) { if (onCopy("https://$url")) { copied = true; scope.launch { delay(1800); copied = false } } }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PingIcon(if (copied) Lucide.Check else Lucide.Copy, c.accent, 14.dp)
            PingText(if (copied) "Copied" else "Copy link", 12f, c.accent, weight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun CreditsScreen(onCopy: (String) -> Boolean) {
    val c = PingTheme.colors
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Rise(80) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(if (c.isDark) c.slots.primaryDeep.copy(alpha = 0.40f) else c.slots.primaryContainer.copy(alpha = 0.70f)).padding(20.dp)) {
                Image(painterResource(R.drawable.ping_icon), null, Modifier.padding(bottom = 12.dp).size(48.dp).cssShadow(RoundedCornerShape(16.dp), Shadows.Xs).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
                PingText("Ping is open source", 24f, c.onPill, weight = FontWeight.Bold, lineHeightSp = 32f, letterSpacingEm = -0.025f)
                PingText(
                    "Its complete source code is public, so anyone can read it, check what it does with their messages, report problems and suggest improvements.",
                    14f, c.onPill.copy(alpha = 0.85f), lineHeightSp = 14f * PingType.Relaxed, modifier = Modifier.padding(top = 8.dp),
                )
                PingText(
                    "Ping is free software, licensed under the GNU General Public License v3.0 (GPL-3.0): you may use, study, share and change it, and if you share a changed version you must share its source under the same license.",
                    14f, c.onPill.copy(alpha = 0.85f), lineHeightSp = 14f * PingType.Relaxed, modifier = Modifier.padding(top = 8.dp),
                )
                LinkRow("Ping source code", PingRepo, onCopy)
            }
        }
        Rise(140) {
            TitledSection(Lucide.Database, "Spam protection credits") {
                Column {
                    RichBody(
                        "Ping\u2019s spam protection is built from the **Indian Telecom SMS Spam Collection**, a public dataset of labelled Indian SMS messages created and shared by **junioralive** on GitHub (also published on Kaggle). Many thanks for making it available.",
                        c.variant, 14f,
                    )
                    LinkRow("Dataset repository", DatasetRepo, onCopy)
                    PingText(
                        "The dataset is used under the terms in that repository\u2019s LICENSE file. Only word statistics derived from it are included in Ping; the original messages are not. The model also uses a small set of examples and scam patterns written for Ping, and it keeps learning on your phone from your own Not spam and Report spam choices.",
                        14f, c.variant, lineHeightSp = 14f * PingType.Relaxed, modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        }
        Rise(200) {
            TitledSection(Lucide.Wrench, "Built with") {
                Column {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BuiltWith.forEach { name ->
                            Box(Modifier.clip(CircleShape).background(if (c.isDark) c.slots.d3 else c.slots.surfaceHi).padding(horizontal = 14.dp, vertical = 6.dp)) {
                                PingText(name, 12f, c.variant, weight = FontWeight.Medium)
                            }
                        }
                    }
                    PingText(
                        "Thanks to the people behind these open-source projects. Each is used under its own licence.",
                        12f, c.outline, lineHeightSp = 12f * PingType.Relaxed, modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PingIcon(Lucide.Heart, c.outline, 16.dp)
            PingText("Made with care. Ping never sends your messages anywhere.", 12f, c.outline)
        }
    }
}

// ------------------------------------------------------------------ Logs

@Composable
fun LogsScreen(text: String, busy: Boolean, copiedNote: Boolean, onCopy: () -> Unit, onSave: () -> Unit, onRefresh: () -> Unit, onClear: () -> Unit) {
    val c = PingTheme.colors
    val chip = if (c.isDark) c.slots.d3 else c.slots.surfaceHi
    Column(Modifier.fillMaxSize()) {
        FlowRow(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LogButton(if (copiedNote) Lucide.Check else Lucide.Copy, "Copy all", chip, enabled = !busy && text.isNotEmpty(), onClick = onCopy)
            LogButton(Lucide.Download, "Save to file", chip, enabled = !busy && text.isNotEmpty(), onClick = onSave)
            LogButton(Lucide.RefreshCw, "Refresh", chip, enabled = !busy, onClick = onRefresh)
            LogButton(Lucide.Trash2, "Clear", chip, enabled = !busy, onClick = onClear)
        }
        Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (c.isDark) c.slots.d2 else c.slots.surfaceHi).padding(12.dp)) {
                PingText(if (busy && text.isEmpty()) "Loading\u2026" else text, 11f, c.onSurface, mono = true, lineHeightSp = 11f * 1.375f)
            }
        }
    }
}

@Composable
private fun LogButton(icon: LucideIcon, label: String, bg: Color, enabled: Boolean, onClick: () -> Unit) {
    val c = PingTheme.colors
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier.graphicsLayer { alpha = if (enabled) 1f else 0.5f }.pressScale(source).clip(CircleShape).background(bg)
            .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PingIcon(icon, c.accent, 14.dp)
        PingText(label, 12f, c.accent, weight = FontWeight.SemiBold)
    }
}
