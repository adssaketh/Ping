package com.ping.sms.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ping.sms.AppGraph
import com.ping.sms.data.settings.BarStyle
import com.ping.sms.data.settings.EdgeEffect
import com.ping.sms.data.settings.PingSettings
import com.ping.sms.domain.DateText
import com.ping.sms.platform.AndroidIcuDates
import com.ping.sms.theme.PingMotion
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.chat.ChatController
import com.ping.sms.ui.chat.ChatScreen
import com.ping.sms.ui.chat.ToastPill
import com.ping.sms.ui.components.PingBottomSheet
import com.ping.sms.ui.inbox.HistoryState
import com.ping.sms.ui.inbox.InboxCallbacks
import com.ping.sms.ui.inbox.InboxFilter
import com.ping.sms.ui.inbox.InboxScreen
import com.ping.sms.ui.nav.BackLayer
import com.ping.sms.ui.nav.BackLayers
import com.ping.sms.ui.nav.LocalBackLayers
import com.ping.sms.ui.nav.NavState
import com.ping.sms.ui.phase1.Body
import com.ping.sms.ui.phase1.ToolChip
import com.ping.sms.ui.phase1.ToolRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZoneId

/**
 * The app (App.tsx): theme, the inbox, and the chat sliding over it on a phone (SLIDE_MS 320, the inbox shifts 32 dp left and is
 * hidden once the slide is done). Back closes the newest layer first (BackLayers); the chat follows the finger with predictive back.
 * Tablet two-pane / three-pane layouts come in 3c.
 */
@Composable
fun AppRoot(graph: AppGraph) {
    val settings by graph.settings.settings.collectAsState(PingSettings())
    val mode = when (settings.themeMode) {
        com.ping.sms.data.settings.ThemeMode.LIGHT -> com.ping.sms.theme.ThemeMode.Light
        com.ping.sms.data.settings.ThemeMode.DARK -> com.ping.sms.theme.ThemeMode.Dark
        else -> com.ping.sms.theme.ThemeMode.System
    }
    PingTheme(mode, true) { Shell(graph, settings) }
}

@Composable
private fun Shell(graph: AppGraph, settings: PingSettings) {
    val c = PingTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val nav = remember { NavState() }
    val layers = remember { BackLayers() }
    val dates = remember { DateText(AndroidIcuDates(), ZoneId.systemDefault()) }

    // First launch: ask for what reading needs (the real setup flow is OnboardingFlow, 3c), then read.
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { graph.sync.start() }
    LaunchedEffect(Unit) {
        if (graph.sync.canReadSms() && graph.sync.canReadContacts()) graph.sync.start()
        else permissions.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.READ_CONTACTS))
    }

    val snapshot by graph.inbox.snapshot.collectAsState()
    val syncing by graph.sync.syncing.collectAsState()
    val loadingYear by graph.sync.loadingYear.collectAsState()
    val olderAvailable by graph.sync.olderAvailable.collectAsState()
    val yearCounts by graph.sync.yearCounts.collectAsState()
    val loadedYears by graph.sync.loadedYears.collectAsState(emptyList())
    val profilePhoto by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, graph.photos.changes.collectAsState().value) { value = graph.photos.profile() }

    val hasUnloaded = yearCounts?.let { yc -> yc.any { it.year !in loadedYears } } ?: true
    val history = HistoryState(olderAvailable && (hasUnloaded || loadingYear != null), loadingYear)

    // search: runs off the main thread; covers the messages Ping has loaded (the hint offers older years)
    val searchUi = com.ping.sms.ui.search.rememberSearchUi(graph, nav.searchQuery, snapshot.conversations, olderAvailable && hasUnloaded, ZoneId.systemDefault())

    val starredMessages by graph.db.messages().observeStarred().collectAsState(emptyList())
    val starredItems = remember(starredMessages) { starredMessages.map { com.ping.sms.ui.inbox.StarredItem(it.id, it.conversationId, it.timestamp, it.text) } }

    var toast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(toast) { if (toast != null) { delay(2500); toast = null } }
    var quickSettings by remember { mutableStateOf(false) }
    var longPressId by remember { mutableStateOf<String?>(null) }
    var newChatOpen by remember { mutableStateOf(false) }
    var historyOpen by remember { mutableStateOf(false) }

    // ---- the chat pane: slide 0 (hidden) .. 1 (shown) ----
    val active = nav.activeConversationId
    var shownId by remember { mutableStateOf<String?>(null) }
    val slide = remember { Animatable(0f) }
    var inboxHidden by remember { mutableStateOf(false) }
    LaunchedEffect(active) {
        if (active != null) {
            shownId = active
            launch { delay(PingMotion.SlideMs + 60L); inboxHidden = true } // the inbox underneath is no longer painted once the chat covers it
            slide.animateTo(1f, tween(PingMotion.SlideMs, easing = PingMotion.Emphasized))
        } else {
            inboxHidden = false
            slide.animateTo(0f, tween(PingMotion.SlideMs, easing = PingMotion.Emphasized))
            delay(40)
            shownId = null
        }
    }

    BackLayer(active != null, "chat") { nav.leaveChat() }
    BackLayer(nav.filter != InboxFilter.All, "tab") { nav.selectTab(InboxFilter.All) }
    BackLayer(nav.searchQuery.isNotBlank(), "search") { nav.searchQuery = "" }
    BackLayer(quickSettings, "settings") { quickSettings = false }

    CompositionLocalProvider(LocalBackLayers provides layers) {
        // Anything but the chat: the newest layer closes. When nothing is left Android leaves the app, like `minimizeApp()`.
        BackHandler(enabled = layers.hasLayers && layers.topTag != "chat" && layers.topTag != "settings") { layers.handleBack() }
        // The chat follows the finger: it slides back with the gesture and finishes on release.
        PredictiveBackHandler(enabled = layers.topTag == "chat") { progress ->
            try {
                inboxHidden = false
                progress.collect { slide.snapTo(1f - it.progress * 0.25f) }
                nav.leaveChat()
            } catch (e: CancellationException) {
                slide.animateTo(1f, tween(PingMotion.SlideMs, easing = PingMotion.Emphasized))
                inboxHidden = true
                throw e
            }
        }

        Box(Modifier.fillMaxSize().background(c.screen)) {
            // inbox: stays underneath the chat on a phone
            Box(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars))
                    .graphicsLayer { translationX = -32.dp.toPx() * slide.value; alpha = if (inboxHidden) 0f else 1f },
            ) {
                InboxScreen(
                    nav, snapshot, settings, syncing, history, graph.photos, dates, profilePhoto,
                    InboxCallbacks(
                        onOpenChat = { nav.openConversation(it) },
                        onLongPress = { longPressId = it },
                        onNewChat = { newChatOpen = true },
                        onSearch = { },
                        onProfile = { quickSettings = true },
                        onPrivacy = { toast = "Privacy Policy arrives in 3c" },
                        onCredits = { toast = "Open source & credits arrives in 3c" },
                        onProfilePhoto = { toast = "Profile picture editor arrives in 3c" },
                        onMarkAllRead = { scope.launch { snapshot.conversations.filter { it.unread > 0 }.forEach { graph.sms.markConversationRead(it.id) } } },
                        onShowMore = { historyOpen = true },
                    ),
                    search = searchUi,
                    starred = starredItems,
                    onOpenMessage = { conv, msg -> nav.openConversation(conv, jumpTo = msg) },
                )
                toast?.let { Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp)) { ToastPill(it) } }
            }

            // chat: slides over from the right
            val id = shownId
            if (id != null) {
                val controller = remember(id) { ChatController(graph, id, dates, nav.jumpToMessageId) }
                DisposableEffect(controller) { onDispose { controller.close() } }
                Box(Modifier.fillMaxSize().graphicsLayer { translationX = size.width * (1f - slide.value) }.background(c.screen)) {
                    ChatScreen(graph, controller, settings, nav.jumpToMessageId, onJumpDone = { nav.jumpToMessageId = null }, onBack = { nav.leaveChat() })
                }
            }

            com.ping.sms.ui.newchat.NewChatHost(graph, newChatOpen, onClose = { newChatOpen = false }, onOpenConversation = { nav.openConversation(it) }, toast = { toast = it })
            com.ping.sms.ui.sheets.HistorySheetHost(graph, historyOpen, onClose = { historyOpen = false })
            com.ping.sms.ui.sheets.ConversationSheetHost(graph, longPressId, onClose = { longPressId = null }, toast = { toast = it })

            // INTERIM (removed in 3b/3c): the profile menu and Settings do not exist yet, so the picture opens the few settings that shape the bars
            PingBottomSheet(visible = quickSettings, onDismiss = { quickSettings = false }) {
                Box(Modifier.padding(20.dp)) {
                    androidx.compose.foundation.layout.Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp)) {
                        Body("Test settings (temporary)", weight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                        Body("The real profile menu and Settings come in 3b and 3c.", size = 12f, color = c.outline)
                        ToolRow("Bar style") {
                            ToolChip("Solid", settings.barStyle == BarStyle.SOLID) { scope.launch { graph.settings.update { it.copy(barStyle = BarStyle.SOLID) } } }
                            ToolChip("Glass", settings.barStyle == BarStyle.GLASS) { scope.launch { graph.settings.update { it.copy(barStyle = BarStyle.GLASS, glassOpacity = 67, glassBlur = com.ping.sms.data.settings.GlassBlur.SOFT, edgeEffect = EdgeEffect.BLUR) } } }
                        }
                        ToolRow("Edge effect") {
                            ToolChip("Off", settings.edgeEffect == EdgeEffect.OFF) { scope.launch { graph.settings.update { it.copy(edgeEffect = EdgeEffect.OFF) } } }
                            ToolChip("Fade", settings.edgeEffect == EdgeEffect.FADE) { scope.launch { graph.settings.update { it.copy(edgeEffect = EdgeEffect.FADE) } } }
                            ToolChip("Fade + blur", settings.edgeEffect == EdgeEffect.BLUR) { scope.launch { graph.settings.update { it.copy(edgeEffect = EdgeEffect.BLUR) } } }
                        }
                        ToolRow("Theme") {
                            com.ping.sms.data.settings.ThemeMode.entries.forEach { m -> ToolChip(m.key.replaceFirstChar { it.uppercase() }, settings.themeMode == m) { scope.launch { graph.settings.update { it.copy(themeMode = m) } } } }
                        }
                        ToolRow("Tabs") { ToolChip(if (settings.showCategoriesTabs) "Category tabs on" else "Category tabs off", settings.showCategoriesTabs) { scope.launch { graph.settings.update { it.copy(showCategoriesTabs = !it.showCategoriesTabs) } } } }
                    }
                }
            }
        }
    }
}
