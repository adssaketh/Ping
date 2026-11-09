package com.ping.sms.ui.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ping.sms.domain.DateText
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.chat.Tone
import com.ping.sms.ui.components.EdgeConfig
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.PingType
import com.ping.sms.ui.components.Shadows
import com.ping.sms.ui.components.cssShadow
import com.ping.sms.ui.components.edgeMask
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.PingIcon

/** A starred message as the Starred view needs it. */
data class StarredItem(val id: String, val conversationId: String, val timestamp: Long, val text: String)

/** "Starred Messages (n)": a card per starred message (ConversationList.tsx 480-540). Tapping one opens its chat. */
@Composable
fun StarredPane(
    items: List<StarredItem>,
    names: Map<String, String>,
    dates: DateText,
    state: LazyListState,
    topBar: Dp,
    bottomBar: Dp,
    edge: EdgeConfig,
    nested: Modifier,
    onOpenChat: (String) -> Unit,
) {
    val c = PingTheme.colors
    LazyColumn(
        state = state, modifier = nested.fillMaxSize().edgeMask(edge, topBar, bottomBar),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = topBar + 2.dp + 8.dp, bottom = bottomBar + 14.dp + 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "label", contentType = "label") {
            PingText("STARRED MESSAGES (${items.size})", 11f, c.outline, weight = FontWeight.SemiBold, letterSpacingEm = 0.05f, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
        }
        if (items.isEmpty()) item(key = "empty", contentType = "empty") {
            Column(Modifier.fillMaxWidth().padding(vertical = 64.dp, horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(if (c.isDark) c.slots.d2 else c.slots.surfaceHi), contentAlignment = Alignment.Center) { PingIcon(Lucide.Star, c.outline, 32.dp, strokeWidth = 1f) }
                Box(Modifier.size(12.dp))
                PingText("No starred messages", 14f, c.onSurface, weight = FontWeight.SemiBold)
                PingText("Keep important SMS messages handy by tapping the star icon on any message in a conversation.", 12f, c.outline, modifier = Modifier.widthIn(max = 320.dp).padding(top = 4.dp), lineHeightSp = 16f)
            }
        } else items(items, key = { it.id }, contentType = { "starred" }) { m ->
            val shape = RoundedCornerShape(16.dp)
            Column(
                Modifier.fillMaxWidth().cssShadow(shape, Shadows.Xs).clip(shape).background(if (c.isDark) c.slots.d1 else androidx.compose.ui.graphics.Color.White)
                    .border(1.dp, c.cardLine, shape).clickable { onOpenChat(m.conversationId) }.padding(14.dp),
            ) {
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    PingText(names[m.conversationId] ?: "Conversation", 12f, c.accent, weight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f))
                    PingText(dates.formatConversationTime(m.timestamp), 11f, c.outline, modifier = Modifier.padding(start = 8.dp))
                }
                PingText(m.text, 14f, c.onSurface, lineHeightSp = 14f * PingType.Relaxed)
                Row(Modifier.padding(top = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        PingIcon(Lucide.Star, Tone.Star, 12.dp, filled = true); PingText("Starred", 11f, Tone.Star)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                        PingText("Open chat", 11f, c.outline); PingIcon(Lucide.ArrowRight, c.outline, 12.dp)
                    }
                }
            }
        }
    }
}

/** The chip under the bar while a folder is open: its name and an X that goes back to All (`aria-label="Back to all messages"`). */
@Composable
fun FolderChip(label: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = PingTheme.colors
    Row(
        modifier.padding(start = 16.dp, top = 2.dp).cssShadow(CircleShape, Shadows.Sm).clip(CircleShape).background(c.pill).clickable(onClick = onBack)
            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PingText(label, 12f, c.onPill, weight = FontWeight.SemiBold)
        PingIcon(Lucide.X, c.onPill, 16.dp)
    }
}
