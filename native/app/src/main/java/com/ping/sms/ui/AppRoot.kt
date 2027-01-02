package com.ping.sms.ui

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.platform.LocalView
import com.ping.sms.data.sms.UndoItem
import com.ping.sms.ui.motion.LocalHaptics
import com.ping.sms.ui.motion.LocalOpenChatId
import com.ping.sms.ui.motion.LocalSharedScope
import com.ping.sms.ui.motion.PingHaptics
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import com.ping.sms.BuildConfig
import kotlinx.coroutines.flow.map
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
import dev.chrisbanes.haze.hazeSource
import com.ping.sms.ui.inbox.HistoryState
import com.ping.sms.ui.inbox.InboxCallbacks
import com.ping.sms.ui.inbox.InboxFilter
import com.ping.sms.ui.inbox.InboxScreen
import com.ping.sms.ui.nav.BackLayer
import com.ping.sms.ui.nav.BackLayers
import com.ping.sms.ui.nav.LocalBackLayers
import com.ping.sms.ui.nav.NavState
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

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Shell(graph: AppGraph, settings: PingSettings) {
    val c = PingTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val nav = remember { NavState() }
    val screenWidthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    val wide = com.ping.sms.ui.tablet.TabletRules.sideBySide(screenWidthDp)
    val listWidth = com.ping.sms.ui.tablet.TabletRules.listWidthDp(screenWidthDp).dp
    val layers = remember { BackLayers() }
    val dates = remember { DateText(AndroidIcuDates(), ZoneId.systemDefault()) }

    // First launch: the setup flow asks for the permissions (OnboardingFlow). It waits until the old app's data was imported, so a
    // returning user whose setup was already finished (flag imported by the migration) never sees it again.
    val flags by graph.settings.flags.collectAsState(null)
    var migrationChecked by remember { mutableStateOf(false) }
    var setupReopened by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        runCatching { graph.migrateOldAppData() }
        migrationChecked = true
        if (graph.sync.canReadSms() && graph.sync.canReadContacts()) graph.sync.start()
    }
    // "Auto-delete OTPs after 24 hours": once when the app opens (or the switch is turned on), then every hour while it is open (old `useEffect`).
    val autoDeleteOtps by graph.settings.settings.map { it.autoDeleteOtps24h }.collectAsState(false)
    LaunchedEffect(autoDeleteOtps, migrationChecked) {
        if (!autoDeleteOtps || !migrationChecked || BuildConfig.READ_ONLY) return@LaunchedEffect
        while (true) {
            runCatching { graph.otpCleaner.clean() }
            delay(60L * 60 * 1000)
        }
    }
    // The recycle bin forgets what is older than its days, once when the app opens.
    LaunchedEffect(migrationChecked) { if (migrationChecked && !BuildConfig.READ_ONLY) runCatching { graph.sms.emptyExpiredBin() } }
    // Scheduled texts: look every 2 seconds while the app is open (old `setInterval`); `dev` never sends, so it never releases.
    LaunchedEffect(migrationChecked) {
        if (!migrationChecked || BuildConfig.READ_ONLY) return@LaunchedEffect
        while (true) {
            runCatching { graph.sender.releaseDue(System.currentTimeMillis()) }
            delay(com.ping.sms.platform.SendRules.SCHEDULE_TICK_MS)
        }
    }
    val setupOpen = setupReopened || com.ping.sms.ui.onboarding.OnboardingRules.showOnLaunch(flags != null, migrationChecked, flags?.setupDone == true)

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
    val photoEditor = remember { com.ping.sms.ui.photo.PhotoEditorState() }
    var settingsOpen by remember { mutableStateOf(false) }
    var privacyOpen by remember { mutableStateOf(false) }
    var creditsOpen by remember { mutableStateOf(false) }
    var logsOpen by remember { mutableStateOf(false) }
    var remindersOpen by remember { mutableStateOf(false) }
    var binOpen by remember { mutableStateOf(false) }
    var blockRulesOpen by remember { mutableStateOf(false) }
    var longPressId by remember { mutableStateOf<String?>(null) }
    var newChatOpen by remember { mutableStateOf(false) }
    var historyOpen by remember { mutableStateOf(false) }

    // App-icon shortcuts (App.tsx `applyShortcut`): leave whatever is open, then go to the requested place.
    LaunchedEffect(migrationChecked) {
        if (!migrationChecked) return@LaunchedEffect
        for (target in com.ping.sms.platform.ShortcutHub.targets) {
            newChatOpen = false; settingsOpen = false; privacyOpen = false; creditsOpen = false; logsOpen = false; remindersOpen = false; binOpen = false; blockRulesOpen = false
            nav.resetForShortcut()
            when (target) {
                com.ping.sms.platform.ShortcutTarget.NewMessage -> { nav.selectTab(InboxFilter.All); delay(com.ping.sms.platform.ShortcutRules.NEW_MESSAGE_DELAY_MS); newChatOpen = true }
                com.ping.sms.platform.ShortcutTarget.Search -> { nav.selectTab(InboxFilter.All); nav.requestSearchFocus() }
                com.ping.sms.platform.ShortcutTarget.Personal -> nav.selectTab(InboxFilter.Personal)
                com.ping.sms.platform.ShortcutTarget.Transactions -> nav.selectTab(InboxFilter.Transactions)
            }
        }
    }

    // Paddhu Pusthakam's "View SMS in Ping" (A5.2 item 6): same path as a search result (open the chat, scroll to the message, highlight it).
    // Anything unusable, or a message that no longer exists, only shows "Message not found".
    LaunchedEffect(migrationChecked) {
        if (!migrationChecked) return@LaunchedEffect
        for (request in com.ping.sms.platform.OpenSmsHub.requests) {
            val target = com.ping.sms.platform.OpenSmsRules.resolve(graph, request)
            if (target == null) { toast = com.ping.sms.platform.OpenSmsRules.MSG_NOT_FOUND; continue }
            newChatOpen = false; settingsOpen = false; privacyOpen = false; creditsOpen = false; logsOpen = false; remindersOpen = false; binOpen = false; blockRulesOpen = false
            nav.openConversation(target.conversationId, jumpTo = target.messageId)
        }
    }

    // ---- the chat pane: slide 0 (hidden) .. 1 (shown) ----
    val active = nav.activeConversationId
    var shownId by remember { mutableStateOf<String?>(null) }
    val slide = remember { Animatable(0f) }
    val backDrag = remember { Animatable(0f) } // the predictive back gesture, 0..1
    var inboxHidden by remember { mutableStateOf(false) }
    LaunchedEffect(active) {
        if (active != null) {
            shownId = active
            if (!wide) launch { delay(PingMotion.StandardMs + 60L); inboxHidden = true } // the inbox underneath is no longer painted once the chat covers it
            backDrag.snapTo(0f)
            slide.animateTo(1f, tween(PingMotion.StandardMs, easing = LinearEasing))
        } else {
            inboxHidden = false
            slide.animateTo(0f, tween(PingMotion.StandardMs, easing = LinearEasing))
            delay(PingMotion.SlowMs - PingMotion.StandardMs + 40L) // the avatar finishes its way home
            shownId = null
            backDrag.snapTo(0f)
        }
    }

    val view = LocalView.current
    val haptics = remember(view, settings.haptics) { PingHaptics(view, settings.haptics) }
    // "Conversation archived - Undo" for the swipe action
    var archived by remember { mutableStateOf<Pair<UndoItem, String>?>(null) }
    LaunchedEffect(archived) { if (archived != null) { delay(com.ping.sms.data.sms.UndoHub.SHOW_MS); archived = null } }

    CompositionLocalProvider(
        LocalHaptics provides haptics,
        LocalOpenChatId provides active,
        LocalBackLayers provides layers, com.ping.sms.ui.photo.LocalPhotoEditor provides photoEditor,
        com.ping.sms.ui.components.LocalLogos provides graph.logos,
    ) {
        BackLayer(active != null, "chat") { nav.leaveChat() }
        BackLayer(nav.filter != InboxFilter.All, "tab") { nav.selectTab(InboxFilter.All) }
        BackLayer(nav.searchQuery.isNotBlank(), "search") { nav.searchQuery = "" }
        BackLayer(settingsOpen, "settings") { settingsOpen = false }
        BackLayer(privacyOpen, "privacy") { privacyOpen = false }
        BackLayer(creditsOpen, "credits") { creditsOpen = false }
        BackLayer(logsOpen, "logs") { logsOpen = false }
        BackLayer(remindersOpen, "reminders") { remindersOpen = false }
        BackLayer(binOpen, "bin") { binOpen = false }
        BackLayer(blockRulesOpen, "blockRules") { blockRulesOpen = false }
        // Anything but the chat: the newest layer closes. When nothing is left Android leaves the app, like `minimizeApp()`.
        BackHandler(enabled = layers.hasLayers && (layers.topTag != "chat" || wide)) { layers.handleBack() }
        // The chat follows the finger: it slides back with the gesture and finishes on release.
        PredictiveBackHandler(enabled = layers.topTag == "chat" && !wide) { progress ->
            try {
                inboxHidden = false
                progress.collect { backDrag.snapTo(it.progress) }
                nav.leaveChat()
            } catch (e: CancellationException) {
                backDrag.animateTo(0f, tween(PingMotion.QuickMs, easing = PingMotion.House))
                inboxHidden = true
                throw e
            }
        }

        val haze = dev.chrisbanes.haze.rememberHazeState()
        Box(Modifier.fillMaxSize().background(c.screen)) {
            // the blur source for the undo banner: inbox and chat, but not the banner itself
            SharedTransitionLayout(Modifier.fillMaxSize().hazeSource(haze)) {
            CompositionLocalProvider(LocalSharedScope provides if (wide) null else this@SharedTransitionLayout) {
            Box(Modifier.fillMaxSize()) {
            // inbox: stays underneath the chat on a phone
            Box(
                (if (wide) Modifier.fillMaxHeight().width(listWidth).drawBehind { drawRect(c.cardLine, Offset(size.width - 1.dp.toPx(), 0f), Size(1.dp.toPx(), size.height)) }
                else Modifier.fillMaxSize().graphicsLayer { alpha = if (inboxHidden) 0f else 1f })
                    // phone: no padding here, so the sky background runs under the status bar (no hard line); InboxScreen pads its own bars
                    .then(if (wide) Modifier.windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars)) else Modifier),
            ) {
                InboxScreen(
                    nav, snapshot, settings, syncing, history, graph.photos, dates, profilePhoto,
                    InboxCallbacks(
                        onOpenChat = { nav.openConversation(it) },
                        onLongPress = { longPressId = it },
                        onNewChat = { newChatOpen = true },
                        onSearch = { },
                        onProfile = { settingsOpen = true },
                        onPrivacy = { privacyOpen = true },
                        onCredits = { creditsOpen = true },
                        onProfilePhoto = { edit -> if (edit) photoEditor.edit() else photoEditor.choose() },
                        onMarkAllRead = { scope.launch { snapshot.conversations.filter { it.unread > 0 }.forEach { graph.sms.markConversationRead(it.id) } } },
                        onShowMore = { historyOpen = true },
                        onReminders = { remindersOpen = true },
                        onBin = { binOpen = true },
                        onBlockRules = { blockRulesOpen = true },
                        onToggleRead = { conv ->
                            haptics.confirm()
                            scope.launch { if (conv.unread > 0) graph.sms.markConversationRead(conv.id) else graph.actions.markUnread(conv.id) }
                        },
                        onArchive = { id ->
                            haptics.confirm()
                            scope.launch {
                                val now = graph.actions.toggleArchive(id)
                                archived = UndoItem(System.nanoTime(), if (now) "Conversation archived" else "Conversation unarchived", emptyList()) to id
                            }
                        },
                    ),
                    search = searchUi,
                    starred = starredItems,
                    onOpenMessage = { conv, msg -> nav.openConversation(conv, jumpTo = msg) },
                )
                toast?.let { Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp)) { ToastPill(it) } }
            }

            if (wide && shownId == null) Box(Modifier.fillMaxSize().padding(start = listWidth).windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars))) {
                com.ping.sms.ui.tablet.EmptyChatPane(onNewChat = { newChatOpen = true }, onSettings = { settingsOpen = true })
            }

            // chat: slides over from the right (phone) or fades in beside the list (tablet)
            val id = shownId
            if (id != null) {
                val controller = remember(id) { ChatController(graph, id, dates, nav.jumpToMessageId) }
                DisposableEffect(controller) { onDispose { controller.close() } }
                Box(
                    (if (wide) Modifier.fillMaxSize().padding(start = listWidth).graphicsLayer { translationX = com.ping.sms.ui.tablet.TabletRules.TabletEnterOffsetDp.dp.toPx() * (1f - slide.value); alpha = (slide.value * 1.6f).coerceIn(0f, 1f) }
                    else Modifier.fillMaxSize().graphicsLayer {
                        // fades in over 180 ms and rises 12 dp over 240 ms; the page underneath stays whole
                        val t = slide.value
                        val drag = backDrag.value
                        alpha = (t * PingMotion.StandardMs / PingMotion.QuickMs).coerceIn(0f, 1f)
                        translationY = PingMotion.PageRiseDp.dp.toPx() * (1f - PingMotion.House.transform(t) + drag)
                        scaleX = 1f - PingMotion.BackDragShrink * drag
                        scaleY = scaleX
                    }).background(c.screen).then(if (wide) Modifier.windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars)) else Modifier),
                ) {
                    ChatScreen(graph, controller, settings, nav.jumpToMessageId, onJumpDone = { nav.jumpToMessageId = null }, onBack = { nav.leaveChat() })
                }
            }

            }
            }
            }

            // "Message deleted  Undo": over the inbox and the chat; drag it sideways to dismiss it
            val undoItem by graph.undo.item.collectAsState()
            com.ping.sms.ui.undo.UndoBanner(
                undoItem ?: archived?.first,
                onUndo = {
                    val back = archived?.second.takeIf { undoItem == null }
                    archived = null
                    if (back != null) scope.launch { graph.actions.toggleArchive(back) }
                    else scope.launch {
                        toast = when (val r = graph.undo.undo()) {
                            null -> null
                            is com.ping.sms.data.sms.WriteResult.Done -> "Restored"
                            is com.ping.sms.data.sms.WriteResult.NotAvailableInTestBuild -> com.ping.sms.data.sms.NOT_AVAILABLE_IN_TEST_BUILD_MESSAGE
                            else -> "Could not restore. Make Ping your default SMS app first."
                        }
                    }
                },
                onDismiss = { if (undoItem == null) archived = null else graph.undo.dismiss() },
                modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 88.dp),
                glass = settings.glassConfig(), hazeState = haze,
            )
            com.ping.sms.ui.banner.NotificationBannerHost(
                graph.banner,
                onOpenChat = { nav.openConversation(it) },
                onMarkRead = { id -> scope.launch { graph.sms.markConversationRead(id) } },
                onCopyOtp = { code -> runCatching { (context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("OTP", code)) }.isSuccess },
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
            )
            com.ping.sms.ui.newchat.NewChatHost(graph, newChatOpen, onClose = { newChatOpen = false }, onOpenConversation = { nav.openConversation(it) }, toast = { toast = it })
            com.ping.sms.ui.sheets.HistorySheetHost(graph, historyOpen, onClose = { historyOpen = false })
            com.ping.sms.ui.sheets.ConversationSheetHost(graph, longPressId, onClose = { longPressId = null }, toast = { toast = it })

            com.ping.sms.ui.settings.SettingsHost(
                graph, settingsOpen, profilePhoto,
                onClose = { settingsOpen = false },
                onPrivacy = { privacyOpen = true },
                onLogs = { logsOpen = true },
                onCredits = { creditsOpen = true },
                onPhotoEdit = { photoEditor.edit() },
                onPhotoChoose = { photoEditor.choose() },
                onSetupGuide = { settingsOpen = false; setupReopened = true },
            )
            com.ping.sms.ui.reminders.RemindersHost(graph, remindersOpen, onClose = { remindersOpen = false }, onOpenMessage = { conv, msg -> remindersOpen = false; nav.openConversation(conv, jumpTo = msg) })
            com.ping.sms.ui.bin.BinHost(graph, binOpen, onClose = { binOpen = false })
            com.ping.sms.ui.blocks.BlockRulesHost(graph, blockRulesOpen, onClose = { blockRulesOpen = false })
            com.ping.sms.ui.photo.PhotoEditorHost(graph, photoEditor) { toast = it }
            com.ping.sms.ui.info.PrivacyHost(privacyOpen) { privacyOpen = false }
            com.ping.sms.ui.info.CreditsHost(creditsOpen) { creditsOpen = false }
            com.ping.sms.ui.info.LogsHost(logsOpen) { logsOpen = false }
            // the first-launch setup covers everything
            com.ping.sms.ui.onboarding.OnboardingHost(graph, setupOpen) { setupReopened = false }
        }
    }
}
