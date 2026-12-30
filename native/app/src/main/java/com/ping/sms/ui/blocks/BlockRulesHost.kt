package com.ping.sms.ui.blocks

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ping.sms.AppGraph
import com.ping.sms.data.db.BlockRuleEntity
import com.ping.sms.domain.BlockKind
import com.ping.sms.domain.BlockRule
import com.ping.sms.domain.BlockRules
import com.ping.sms.theme.PingFonts
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.PingIcon
import com.ping.sms.ui.info.InfoPanel
import kotlinx.coroutines.launch

private fun hint(kind: BlockKind) = when (kind) {
    BlockKind.NUMBER -> "Phone number, e.g. 98765 43210"
    BlockKind.SENDER_ID -> "Sender ID, e.g. HDFCBK or VM-HDFCBK-T"
    BlockKind.WORD -> "A word or phrase in the message"
    BlockKind.PATTERN -> "Pattern, e.g. win\\s+rs\\.?\\s*\\d+"
}

/** Profile menu > Block rules. A rule marks matching chats as spam (Spam folder, quiet notification). "Always allow" rules win over every block. */
@Composable
fun BlockRulesHost(graph: AppGraph, visible: Boolean, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val rules by graph.db.blocks().observeAll().collectAsState(emptyList())
    var kind by remember { mutableStateOf(BlockKind.WORD) }
    var allow by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val c = PingTheme.colors

    fun add() = scope.launch {
        error = graph.actions.addBlockRule(kind, text, allow)
        if (error == null) text = ""
    }

    InfoPanel(visible, "Block rules", onClose) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item(key = "intro") {
                PingText(
                    "A message that matches a block rule goes to the Spam folder and its notification stays quiet. Contacts and chats you replied to are never blocked. Rules work while Spam Protection is on.",
                    12f, c.outline,
                )
            }
            item(key = "form") {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (c.isDark) c.slots.d2 else c.slots.surfaceHi).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pick("Block", !allow) { allow = false; error = null }
                        Pick("Always allow", allow) { allow = true; error = null }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BlockKind.entries.forEach { k -> Pick(k.label, kind == k) { kind = k; error = null } }
                    }
                    Row(
                        Modifier.fillMaxWidth().clip(CircleShape).background(if (c.isDark) c.slots.d3 else c.pill).padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BasicTextField(
                            value = text, onValueChange = { text = it; error = null }, singleLine = true,
                            textStyle = TextStyle(color = c.onSurface, fontSize = 14.sp, fontFamily = PingFonts.FullStack),
                            cursorBrush = SolidColor(c.accent),
                            keyboardOptions = KeyboardOptions(keyboardType = if (kind == BlockKind.NUMBER) KeyboardType.Phone else KeyboardType.Text),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (text.isEmpty()) BasicText(hint(kind), style = TextStyle(color = c.outline, fontSize = 14.sp, fontFamily = PingFonts.FullStack), maxLines = 1)
                                    inner()
                                }
                            },
                        )
                        PingText(
                            "Add", 13f, c.accent, weight = FontWeight.Bold,
                            modifier = Modifier.clip(CircleShape).clickable { add() }.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    error?.let { PingText(it, 12f, c.accent) }
                }
            }
            if (rules.isEmpty()) item(key = "none") { PingText("No rules yet.", 13f, c.outline, modifier = Modifier.padding(top = 8.dp)) }
            items(rules, key = { it.id }) { e -> RuleRow(e) { scope.launch { graph.actions.removeBlockRule(e.id) } } }
        }
    }
}

@Composable
private fun Pick(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = PingTheme.colors
    Box(
        Modifier.clip(CircleShape).background(if (selected) c.accent else if (c.isDark) c.slots.d3 else c.pill).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
    ) { PingText(label, 12f, if (selected) c.onAccent else c.onPill, weight = FontWeight.SemiBold) }
}

@Composable
private fun RuleRow(e: BlockRuleEntity, onRemove: () -> Unit) {
    val c = PingTheme.colors
    val rule = BlockKind.entries.firstOrNull { it.name == e.kind }?.let { BlockRule(e.id, it, e.value, e.allow) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (c.isDark) c.slots.d2 else c.slots.surfaceHi).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            PingText(if (rule != null) BlockRules.describe(rule) else e.value, 13f, c.strong, weight = FontWeight.Medium, maxLines = 2)
            PingText(if (e.allow) "Always allow" else "Block", 11f, c.outline)
        }
        Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onRemove), contentAlignment = Alignment.Center) { PingIcon(Lucide.X, c.variant, 18.dp) }
    }
}
