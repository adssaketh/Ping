package com.ping.sms.ui.phase1

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.chat.ChatRedesignPreview
import com.ping.sms.ui.chat.DetailsPreview
import com.ping.sms.ui.chat.MenuPreview

/** Throw-away: the redesigned chat (Appendix E) on invented data. Removed in 3c with the other Phase 1/2 screens. */
@Composable
fun ChatPreviewScreen(onBack: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    BackHandler { onBack() }
    Column(Modifier.fillMaxSize().background(PingTheme.colors.screen)) {
        Row(Modifier.windowInsetsPadding(WindowInsets.safeDrawing).horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Person chat", "Bank chat", "Menu", "Details").forEachIndexed { i, t -> ToolChip(t, tab == i) { tab = i } }
        }
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> ChatRedesignPreview(business = false)
                1 -> ChatRedesignPreview(business = true)
                2 -> MenuPreview()
                else -> DetailsPreview()
            }
        }
    }
}
