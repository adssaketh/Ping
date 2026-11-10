package com.ping.sms.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.ping.sms.data.sms.PhotoRepository
import com.ping.sms.domain.DateSearch
import com.ping.sms.domain.DateText
import com.ping.sms.theme.PingFonts
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.components.AvatarCircle
import com.ping.sms.ui.components.EdgeConfig
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.edgeMask
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.PingIcon
import com.ping.sms.ui.inbox.InboxConv
import com.ping.sms.ui.inbox.rememberPhoto
import com.ping.sms.util.AvatarColors

/**
 * What the list shows while you search (SearchResults.tsx): matching chats, then matching messages with the words marked,
 * a date banner for date searches, the "load older years" hint, and "Show N more".
 */
@Composable
fun SearchResultsPane(
    outcome: SearchOutcome,
    query: String,
    conversations: Map<String, InboxConv>,
    moreToLoad: Boolean,
    photos: PhotoRepository,
    dates: DateText,
    state: LazyListState,
    topBar: Dp,
    bottomBar: Dp,
    edge: EdgeConfig,
    nested: Modifier,
    onShowOlder: () -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenMessage: (conversationId: String, messageId: String) -> Unit,
) {
    val c = PingTheme.colors
    var shown by remember(query) { mutableIntStateOf(SearchRules.FIRST_PAGE) }
    val parsed = outcome.parsed
    val chats = outcome.chats
    val hits = outcome.hits

    LazyColumn(
        state = state, modifier = nested.fillMaxSize().edgeMask(edge, topBar, bottomBar),
        contentPadding = PaddingValues(top = topBar + 2.dp, bottom = bottomBar + 14.dp),
    ) {
        if (chats.isEmpty() && hits.isEmpty()) {
            item(key = "none", contentType = "none") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp).padding(top = 96.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    PingIcon(Lucide.SearchX, c.outline, 48.dp, strokeWidth = 1f)
                    Box(Modifier.size(12.dp))
                    PingText("No results for “${query.trim()}”", 16f, c.strong, weight = FontWeight.SemiBold)
                    PingText(
                        "Try a word, a number, or a date such as 2025, June 2026, 22 Oct or 22/10/2026.", 12f, c.outline,
                        modifier = Modifier.widthIn(max = 320.dp).padding(top = 8.dp), lineHeightSp = 19.5f,
                    )
                }
            }
            if (moreToLoad) item(key = "older", contentType = "older") { OlderHint(onShowOlder, Modifier.padding(top = 24.dp)) }
            return@LazyColumn
        }

        if (moreToLoad) item(key = "older", contentType = "older") { OlderHint(onShowOlder, Modifier.padding(top = 12.dp)) }
        if (parsed.date != null) item(key = "date", contentType = "date") {
            Row(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(c.pill.copy(alpha = if (c.isDark) 0.4f else 0.7f)).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PingIcon(Lucide.CalendarDays, c.accent, 20.dp)
                Column {
                    PingText("Messages from ${DateSearch.describeDate(parsed.date!!)}", 14f, c.onPill, weight = FontWeight.SemiBold)
                    PingText(SearchRules.hitsHeading(hits.size, parsed.text), 12f, c.onPill.copy(alpha = 0.8f))
                }
            }
        }

        if (chats.isNotEmpty()) {
            item(key = "chats-label", contentType = "label") { ResultsLabel("Chats (${chats.size})", top = 8.dp) }
            items(chats.take(SearchRules.CHAT_CAP), key = { "c-${it.id}" }, contentType = { "chat" }) { conv ->
                ResultRow(conv, photos, onClick = { onOpenChat(conv.id) }, centered = true) {
                    PingText(conv.name, 14f, c.strong, weight = FontWeight.SemiBold, maxLines = 1)
                    PingText(conv.lastText ?: "", 12f, c.variant, maxLines = 1)
                }
            }
        }

        if (hits.isNotEmpty()) {
            item(key = "hits-label", contentType = "label") { ResultsLabel("Messages (${hits.size})", top = 12.dp) }
            items(hits.take(shown), key = { "m-${it.id}" }, contentType = { "hit" }) { m ->
                val conv = conversations[m.conversationId] ?: return@items
                ResultRow(conv, photos, onClick = { onOpenMessage(conv.id, m.id) }, centered = false) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        PingText(conv.name + if (m.mine) " (you)" else "", 14f, c.strong, weight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f))
                        PingText(dates.formatDate(m.timestamp), 11f, c.outline, modifier = Modifier.padding(start = 8.dp))
                    }
                    Snippeted(m.text, parsed.text)
                }
            }
            if (hits.size > shown) item(key = "more", contentType = "more") {
                Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.clip(CircleShape).background(if (c.isDark) c.slots.d2 else c.slots.surfaceHi)
                            .clickable { shown += SearchRules.MORE_STEP }.padding(horizontal = 20.dp, vertical = 10.dp),
                    ) { PingText("Show ${SearchRules.showMoreCount(hits.size, shown)} more", 12f, c.accent, weight = FontWeight.SemiBold) }
                }
            }
        }
    }
}

@Composable
private fun ResultsLabel(text: String, top: Dp) {
    PingText(text.uppercase(), 11f, PingTheme.colors.outline, weight = FontWeight.Bold, letterSpacingEm = 0.05f, modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = top, bottom = 4.dp))
}

@Composable
private fun ResultRow(conv: InboxConv, photos: PhotoRepository, onClick: () -> Unit, centered: Boolean, content: @Composable () -> Unit) {
    val c = PingTheme.colors
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val photo = rememberPhoto(photos, conv.phone)
    val logo = com.ping.sms.ui.components.rememberLogo(conv.phone)
    val initials = remember(conv.name, conv.phone) { AvatarColors.initials(conv.name, conv.phone) }
    Row(
        Modifier.padding(horizontal = 8.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(if (pressed) (if (c.isDark) c.slots.d2 else c.slots.surfaceHi) else Color.Transparent)
            .clickable(interactionSource = src, indication = null, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = if (centered) Alignment.CenterVertically else Alignment.Top,
    ) {
        AvatarCircle(conv.name.ifEmpty { conv.phone }, initials, size = 44.dp, photo = photo, logo = logo)
        Column(Modifier.weight(1f)) { content() }
    }
}

/** The text of a hit, three lines at most, the matched words marked (`<mark>`: tonal pill colours). */
@Composable
private fun Snippeted(text: String, needle: String) {
    val c = PingTheme.colors
    val s = remember(text, needle) { SearchRules.snippet(text, needle) }
    val annotated = remember(s, c.isDark) {
        buildAnnotatedString {
            if (s.ellipsis) append("…")
            append(s.before)
            if (s.match.isNotEmpty()) withStyle(SpanStyle(background = c.pill, color = c.onPill)) { append(s.match) }
            append(s.after)
        }
    }
    BasicText(
        annotated, Modifier.padding(top = 2.dp), maxLines = 3, overflow = TextOverflow.Ellipsis,
        style = TextStyle(
            color = c.variant, fontSize = 13.sp, fontFamily = PingFonts.FullStack, lineHeight = 17.875.sp, // leading-snug = 1.375
            platformStyle = PlatformTextStyle(includeFontPadding = false), lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        ),
    )
}

/** "Search covers the messages Ping has loaded. Load older years to include them." + Show more. */
@Composable
private fun OlderHint(onShowOlder: () -> Unit, modifier: Modifier = Modifier) {
    val c = PingTheme.colors
    Row(
        modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(if (c.isDark) c.slots.d2 else c.slots.surfaceHi).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PingText("Search covers the messages Ping has loaded. Load older years to include them.", 12f, c.variant, modifier = Modifier.weight(1f))
        Box(Modifier.clip(CircleShape).background(c.accent).clickable(onClick = onShowOlder).padding(horizontal = 16.dp, vertical = 8.dp)) {
            PingText("Show more", 12f, c.onAccent, weight = FontWeight.SemiBold)
        }
    }
}
