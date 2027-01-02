package com.ping.sms.ui.inbox

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Color
import com.ping.sms.ui.components.ComposeFab
import com.ping.sms.ui.components.composeExpandsOn
import com.ping.sms.ui.components.sky
import com.ping.sms.ui.components.SwipeRow
import com.ping.sms.ui.components.SwipeAction
import com.ping.sms.ui.components.OtpLifeMs
import com.ping.sms.ui.motion.LocalSharedScope
import com.ping.sms.ui.motion.LocalHaptics
import android.content.ClipData
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ping.sms.data.settings.PingSettings
import com.ping.sms.data.sms.InboxSnapshot
import com.ping.sms.data.sms.PhotoRepository
import com.ping.sms.domain.DateText
import com.ping.sms.domain.OtpExtractor
import com.ping.sms.theme.PingMotion
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.components.BarCollapseTracker
import com.ping.sms.ui.components.EdgeBlurStrip
import com.ping.sms.ui.components.PingBottomTabs
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.PingTopBar
import com.ping.sms.ui.components.ScrollDistance
import com.ping.sms.ui.components.Shadows
import com.ping.sms.ui.components.SkeletonList
import com.ping.sms.ui.components.TopProgress
import com.ping.sms.ui.components.cssShadow
import com.ping.sms.ui.components.edgeMask
import com.ping.sms.ui.edgeConfig
import com.ping.sms.ui.glassConfig
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.LucideIcon
import com.ping.sms.ui.icons.PingIcon
import com.ping.sms.ui.nav.NavState
import com.ping.sms.ui.profile.ProfileMenu
import com.ping.sms.ui.profile.ProfileMenuCallbacks
import com.ping.sms.ui.profile.ProfileMenuRules
import com.ping.sms.util.AvatarColors
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The Compose version of InboxColumn.tsx (bars floating over the list) + ConversationList.tsx (the list, the pager, the FAB). */
class InboxCallbacks(
    val onOpenChat: (String) -> Unit,
    val onLongPress: (String) -> Unit,
    val onNewChat: () -> Unit,
    val onSearch: () -> Unit,
    val onProfile: () -> Unit,
    val onShowMore: () -> Unit,
    val onPrivacy: () -> Unit = {},
    val onCredits: () -> Unit = {},
    /** true = "Edit" the current picture, false = choose / change it (the editor itself is built in 3c) */
    val onProfilePhoto: (edit: Boolean) -> Unit = {},
    val onMarkAllRead: () -> Unit = {},
    val onReminders: () -> Unit = {},
    val onBin: () -> Unit = {},
    val onBlockRules: () -> Unit = {},
    val onToggleRead: (InboxConv) -> Unit = {},
    val onArchive: (String) -> Unit = {},
)

/** One tap on a bottom-bar tab: the old list leaves while the new one comes from the side of its tab. */
private class TabTrip(val from: InboxFilter, val side: Int) {
    val enter = Animatable(0f)
    val fade = Animatable(0f)
    var done by mutableStateOf(false)
}

/** What the "Show more" card needs (`olderAvailable && (hasUnloadedYears || loadingYear !== null)`). */
data class HistoryState(val visible: Boolean, val loadingYear: Int?)

@Composable
fun InboxScreen(
    nav: NavState,
    snapshot: InboxSnapshot,
    settings: PingSettings,
    syncing: Boolean,
    history: HistoryState,
    photos: PhotoRepository,
    dates: DateText,
    profilePhoto: ImageBitmap?,
    callbacks: InboxCallbacks,
    search: com.ping.sms.ui.search.SearchUi? = null,
    starred: List<StarredItem> = emptyList(),
    onOpenMessage: (conversationId: String, messageId: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val c = PingTheme.colors
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haze = rememberHazeState()
    val glass = settings.glassConfig()
    val edge = settings.edgeConfig()
    val tabsOn = settings.showCategoriesTabs

    // Bar heights (InboxColumn.tsx: measured, defaults 68 / 76; no bottom bar when the tabs are switched off)
    var topBar by remember { mutableStateOf(68.dp) }
    var bottomBar by remember { mutableStateOf(if (tabsOn) com.ping.sms.ui.components.BottomBarDefaultDp.dp else 0.dp) }

    val filter = nav.filter
    val pagerIndex = PagerFilters.indexOf(filter)
    val searching = nav.searchQuery.isNotBlank()
    var searchFocused by remember { mutableStateOf(false) }
    val searchField = remember { androidx.compose.ui.focus.FocusRequester() }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    // Searching, typing or an open menu keep the bar expanded (TopSearchBar.tsx `holdOpen`)
    var menuOpen by remember { mutableStateOf(false) }
    com.ping.sms.ui.nav.BackLayer(menuOpen, "menu") { menuOpen = false }
    val holdOpen = searchFocused || searching || menuOpen
    val pagerEnabled = tabsOn && pagerIndex >= 0 && !searching

    // one list state per tab, so the list that leaves keeps its place
    val lists = remember { HashMap<InboxFilter, LazyListState>() }
    val curState = lists.getOrPut(filter) { LazyListState() }
    val tracker = remember { BarCollapseTracker() }
    // The "Search" app-icon shortcut: open the bar, then focus the field and show the keyboard (App.tsx: 350 ms)
    LaunchedEffect(nav.searchFocusTick) {
        if (nav.searchFocusTick == 0) return@LaunchedEffect
        tracker.expand()
        delay(com.ping.sms.platform.ShortcutRules.SEARCH_FOCUS_DELAY_MS)
        runCatching { searchField.requestFocus() }
        keyboard?.show()
    }
    val scrollDistance = remember(tracker, density, curState) { ScrollDistance(tracker, density.density) { !curState.canScrollBackward } }

    // ---- the swipe pager (ConversationList.tsx 150-258): three panes side by side, dragged with a finger ----
    var pageW by remember { mutableIntStateOf(0) }
    val x = remember { mutableFloatStateOf(0f) }
    var anim by remember { mutableStateOf<Job?>(null) }
    var neighborsOn by remember { mutableStateOf(false) }
    var swipeCommitted by remember { mutableStateOf(false) }
    val lastFilter = remember { arrayOf(filter) }
    val trip = remember(filter) {
        val from = lastFilter[0]
        lastFilter[0] = filter
        val a = PagerFilters.indexOf(from)
        if (swipeCommitted || a < 0 || pagerIndex < 0 || a == pagerIndex) null else TabTrip(from, if (pagerIndex > a) 1 else -1)
    }
    LaunchedEffect(trip) {
        if (trip == null) return@LaunchedEffect
        launch { trip.fade.animateTo(1f, tween(PingMotion.QuickMs, easing = LinearEasing)) }
        trip.enter.animateTo(1f, tween(PingMotion.SlowMs, easing = PingMotion.House))
        trip.done = true
    }

    fun animateX(target: Float, spec: androidx.compose.animation.core.AnimationSpec<Float>, velocity: Float = 0f, then: () -> Unit = {}) {
        anim?.cancel()
        anim = scope.launch {
            animate(x.floatValue, target, velocity, spec) { v, _ -> x.floatValue = v }
            then()
        }
    }

    // a new tab starts at the top
    LaunchedEffect(filter) {
        curState.scrollToItem(0)
        tracker.reset()
        scrollDistance.reset()
        swipeCommitted = false
    }
    LaunchedEffect(neighborsOn, filter) { if (neighborsOn) { delay(2500); neighborsOn = false } }

    val dragState = rememberDraggableState { delta ->
        anim?.cancel()
        x.floatValue = (x.floatValue + delta).coerceIn(-pageW.toFloat(), pageW.toFloat())
    }

    fun onDragEnd(velocity: Float) {
        val w = if (pageW == 0) 1f else pageW.toFloat()
        val dx = x.floatValue
        var dir = 0
        if (dx < -w * 0.25f || velocity < -450f) dir = 1 else if (dx > w * 0.25f || velocity > 450f) dir = -1
        val target = PagerFilters.getOrNull(pagerIndex + dir)
        if (dir == 0 || target == null) { animateX(0f, PingMotion.bouncy(), velocity); return }
        swipeCommitted = true
        nav.tabHint = target // the bottom bar moves right now, not after the slide
        animateX(-dir * w, PingMotion.standard(), velocity) {
            nav.selectTab(target)
            x.floatValue = 0f
        }
    }

    val hue by animateColorAsState(tabHue(nav.shownTab), tween(PingMotion.SkyMs, easing = LinearEasing), label = "sky")
    Box(modifier.fillMaxSize().background(c.screen)) {
        // ---- the list(s): source of the blur behind the bars ----
        Box(
            // The screen colour is painted INSIDE the blur source: with an opaque base the blur behind a glass bar is opaque too. Without it
            // the blurred copy of the rows is mostly transparent and the sharp rows under the bar show straight through (seen on the phone, 11 Nov).
            Modifier.fillMaxSize().hazeSource(haze).sky(c.screen, c.isDark) { hue }
                .onSizeChanged { pageW = it.width }
                .then(if (pagerEnabled) Modifier.draggable(dragState, Orientation.Horizontal, onDragStarted = { neighborsOn = true }, onDragStopped = { onDragEnd(it) }) else Modifier),
        ) {
            val query = nav.searchQuery
            if (pagerEnabled) {
                val leaving = trip?.takeIf { !it.done }
                val panes = buildList {
                    if (leaving != null) add(leaving.from to 2)
                    for (slot in -1..1) {
                        val f = PagerFilters.getOrNull(pagerIndex + slot) ?: continue
                        if ((slot == 0 || neighborsOn) && f != leaving?.from) add(f to slot)
                    }
                }
                for ((f, slot) in panes) key(f) {
                    val old = slot == 2
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            val t = trip
                            when {
                                old && t != null -> { translationX = -t.side * size.width * PingMotion.TabShift * t.enter.value; alpha = 1f - t.fade.value }
                                slot == 0 && t != null && !t.done -> {
                                    val p = t.enter.value
                                    translationX = t.side * size.width * PingMotion.TabShift * (1f - p)
                                    scaleX = PingMotion.TabScaleFrom + (1f - PingMotion.TabScaleFrom) * p
                                    scaleY = scaleX
                                    alpha = p
                                }
                                else -> translationX = x.floatValue + slot * pageW
                            }
                        },
                    ) {
                        // only the page you are on lends its avatars to the chat
                        CompositionLocalProvider(LocalSharedScope provides if (slot == 0) LocalSharedScope.current else null) {
                            InboxPane(
                                f, query, current = slot == 0, state = if (slot == 0 || old) lists.getOrPut(f) { LazyListState() } else rememberLazyListState(),
                                snapshot, settings, syncing, history, photos, dates, nav.activeConversationId, callbacks, topBar, bottomBar, edge,
                                nested = if (slot == 0) Modifier.nestedScroll(scrollDistance) else Modifier,
                                rowLimit = if (slot == 0 || old) Int.MAX_VALUE else 12,
                            )
                        }
                    }
                }
            } else if (filter == InboxFilter.Starred && !searching) {
                StarredPane(
                    starred, remember(snapshot.conversations) { snapshot.conversations.associate { it.id to it.name } }, dates, curState, topBar, bottomBar, edge,
                    nested = Modifier.nestedScroll(scrollDistance), onOpenChat = callbacks.onOpenChat,
                )
            } else if (searching && search != null) {
                val outcome = search.outcome
                if (outcome == null) {
                    androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxSize().edgeMask(edge, topBar, bottomBar), state = curState, contentPadding = PaddingValues(top = topBar + 2.dp, bottom = bottomBar + 14.dp)) {
                        item(key = "searching", contentType = "skeleton") { SkeletonList(count = 6) }
                    }
                } else {
                    com.ping.sms.ui.search.SearchResultsPane(
                        outcome, nav.searchQuery, search.conversations, search.moreToLoad, photos, dates, curState, topBar, bottomBar, edge,
                        nested = Modifier.nestedScroll(scrollDistance), onShowOlder = callbacks.onShowMore,
                        onOpenChat = { focusManager.clearFocus(); callbacks.onOpenChat(it) },
                        onOpenMessage = { conv, msg -> focusManager.clearFocus(); onOpenMessage(conv, msg) },
                    )
                }
            } else {
                InboxPane(
                    filter, query, current = true, state = curState, snapshot, settings, syncing, history, photos, dates, nav.activeConversationId, callbacks,
                    topBar, bottomBar, edge, nested = Modifier.nestedScroll(scrollDistance), rowLimit = Int.MAX_VALUE,
                )
            }
        }

        // ---- fade + blur strips and the bars (z order of InboxColumn.tsx) ----
        EdgeBlurStrip(haze, edge, topBar, fromTop = true, modifier = Modifier.align(Alignment.TopCenter))
        Column(Modifier.align(Alignment.TopStart).onSizeChanged { topBar = with(density) { it.height.toDp() } }.windowInsetsPadding(WindowInsets.statusBars)) {
            PingTopBar(
                collapsed = tracker.collapsed && !holdOpen,
                onSearchClick = {
                    // collapsed: open the bar first, then focus the field and show the keyboard (`expandAndFocus`, 170 ms)
                    tracker.expand()
                    scope.launch { delay(170); searchField.requestFocus(); keyboard?.show() }
                },
                query = nav.searchQuery, onQueryChange = { nav.searchQuery = it }, onFocusChange = { searchFocused = it }, focusRequester = searchField,
                glass = glass, hazeState = haze,
                avatarInitial = settings.profileName.trim().take(1).uppercase().ifEmpty { "S" },
                profilePhoto = profilePhoto, onProfileClick = { menuOpen = !menuOpen },
            )
            ProfileMenuRules.folderLabel(filter)?.let { FolderChip(it, onBack = { nav.selectTab(InboxFilter.All) }) }
        }
        if (tabsOn) {
            EdgeBlurStrip(haze, edge, bottomBar, fromTop = false, modifier = Modifier.align(Alignment.BottomCenter))
            Box(Modifier.align(Alignment.BottomCenter).onSizeChanged { bottomBar = with(density) { it.height.toDp() } }.windowInsetsPadding(WindowInsets.navigationBars)) {
                val shown = nav.shownTab
                PingBottomTabs(
                    selected = PagerFilters.indexOf(shown).coerceAtLeast(0),
                    unread = snapshot.unreadByTab.take(PagerFilters.size),
                    // the last tab is Reminders: it opens its own screen, the inbox tab stays where it is
                    onSelect = { i -> PagerFilters.getOrNull(i)?.let { nav.selectTab(it) } ?: callbacks.onReminders() },
                    glass = glass, hazeState = haze,
                    scrolling = { curState.isScrollInProgress },
                    compactIntent = { tracker.barCompact },
                )
            }
        }

        if (history.loadingYear != null || (syncing && snapshot.conversations.isEmpty())) TopProgress(Modifier.align(Alignment.TopCenter))

        // ---- floating button: a slim edge tab while you scroll down ----
        val expanded by composeExpandsOn(curState)
        val enter = remember { Animatable(0f) }
        LaunchedEffect(Unit) { enter.animateTo(1f, PingMotion.settle()) }
        ComposeFab(
            expanded, "New message", callbacks.onNewChat,
            Modifier.align(Alignment.BottomEnd).then(if (tabsOn) Modifier else Modifier.windowInsetsPadding(WindowInsets.navigationBars)).padding(bottom = bottomBar + 16.dp).graphicsLayer {
                val s = enter.value
                alpha = s.coerceIn(0f, 1f)
                scaleX = 0.5f + 0.5f * s
                scaleY = scaleX
            },
        )

        // ---- the profile menu (TopSearchBar.tsx): above everything; Settings / Privacy / Credits open after the menu has closed (110 ms) ----
        val counts = remember(snapshot, starred.size) { ProfileMenuRules.counts(snapshot.conversations, snapshot.spamIds, starred.size) }
        fun later(block: () -> Unit) { menuOpen = false; scope.launch { delay(110); block() } }
        ProfileMenu(
            visible = menuOpen, onDismiss = { menuOpen = false }, name = settings.profileName, photo = profilePhoto, counts = counts,
            callbacks = ProfileMenuCallbacks(
                onPhotoEdit = { callbacks.onProfilePhoto(true) }, onPhotoChange = { callbacks.onProfilePhoto(false) },
                onFolder = { f -> menuOpen = false; nav.selectTab(f) },
                onMarkAllRead = { menuOpen = false; callbacks.onMarkAllRead() },
                onSettings = { later(callbacks.onProfile) },
                onReminders = { later(callbacks.onReminders) },
                onBin = { later(callbacks.onBin) },
                onBlockRules = { later(callbacks.onBlockRules) },
            ),
            glass = glass, hazeState = haze,
        )
    }
}

/** One page of the list for a tab (`renderContent`). */
@Composable
private fun InboxPane(
    f: InboxFilter,
    query: String,
    current: Boolean,
    state: LazyListState,
    snapshot: InboxSnapshot,
    settings: PingSettings,
    syncing: Boolean,
    history: HistoryState,
    photos: PhotoRepository,
    dates: DateText,
    activeId: String?,
    callbacks: InboxCallbacks,
    topBar: Dp,
    bottomBar: Dp,
    edge: com.ping.sms.ui.components.EdgeConfig,
    nested: Modifier,
    rowLimit: Int,
) {
    val c = PingTheme.colors
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    var copied by remember { mutableStateOf<Pair<String, String>?>(null) } // conversation id to what was copied

    val list = remember(snapshot, f, query) { snapshot.conversations.filter { InboxRules.matches(it, f, query, it.id in snapshot.spamIds) } }
    val sections = remember(list, snapshot.incoming, f, query) { InboxRules.sections(list, snapshot.incoming, f, query) }
    val loading = !snapshot.ready || (snapshot.conversations.isEmpty() && syncing)

    LazyColumn(
        state = state,
        modifier = nested.fillMaxSize().edgeMask(edge, topBar, bottomBar),
        contentPadding = PaddingValues(top = topBar + 2.dp, bottom = bottomBar + 14.dp),
    ) {
        if (loading) {
            item(key = "skeleton", contentType = "skeleton") { SkeletonList(count = 9) }
            return@LazyColumn
        }
        if (list.isEmpty()) {
            item(key = "empty", contentType = "empty") { EmptyState(f, query.isNotBlank()) }
        } else {
            sections.featured?.let { (conv, msg) ->
                item(key = "latest-${conv.id}", contentType = "latest") {
                    Box(Modifier.animateItem()) {
                    val photo = rememberPhoto(photos, conv.phone)
                    val logo = com.ping.sms.ui.components.rememberLogo(conv.phone)
                    val otp = remember(msg.text) { OtpExtractor.extract(msg.text) }
                    LatestMessageCard(
                        LatestModel(conv, msg.text, dates.formatFullDateTime(msg.timestamp), AvatarColors.initials(conv.name, conv.phone), otp),
                        photo = photo, logo = logo, copied = copied?.takeIf { it.first == conv.id }?.second,
                        onCopy = { kind ->
                            scope.launch {
                                val text = if (kind == "otp") otp ?: msg.text else msg.text
                                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Ping", text)))
                                copied = conv.id to kind
                                delay(2000)
                                copied = null
                            }
                        },
                        onClick = { callbacks.onOpenChat(conv.id) }, onLongClick = { callbacks.onLongPress(conv.id) },
                    )
                    }
                }
            }
            if (sections.pinned.isNotEmpty()) {
                item(key = "pinned-label", contentType = "label") { SectionLabel("Pinned", pinIcon = true) }
                items(sections.pinned.take(rowLimit), key = { it.id }, contentType = { "row" }) { conv ->
                    Box(Modifier.animateItem()) { ConvRowItem(conv, photos, dates, snapshot, activeId, callbacks, settings, slice = null) }
                }
            }
            if (sections.others.isNotEmpty()) {
                val now = System.currentTimeMillis()
                val zone = java.time.ZoneId.systemDefault()
                val groups = sections.others.take(rowLimit).groupBy { DateGroups.label(it.lastTimestamp, now, zone) }
                groups.forEach { (label, rows) ->
                    itemsIndexed(rows, key = { _, it -> it.id }, contentType = { _, _ -> "row" }) { i, conv ->
                        Box(Modifier.animateItem()) {
                            ConvRowItem(conv, photos, dates, snapshot, activeId, callbacks, settings, CardSlice(label.takeIf { i == 0 }, last = i == rows.lastIndex))
                        }
                    }
                }
            }
        }
        if (current && history.visible) item(key = "history", contentType = "history") { HistoryCard(history.loadingYear, callbacks.onShowMore) }
    }
}

@Composable
private fun ConvRowItem(
    conv: InboxConv, photos: PhotoRepository, dates: DateText, snapshot: InboxSnapshot, activeId: String?, callbacks: InboxCallbacks,
    settings: PingSettings, slice: CardSlice?,
) {
    val c = PingTheme.colors
    val photo = rememberPhoto(photos, conv.phone)
    val logo = com.ping.sms.ui.components.rememberLogo(conv.phone)
    val time = remember(conv.lastTimestamp) { dates.formatConversationTime(conv.lastTimestamp) }
    val initials = remember(conv.name, conv.phone) { AvatarColors.initials(conv.name, conv.phone) }
    val otp = remember(conv.lastText, conv.category) { if (conv.category == "personal") null else conv.lastText?.let { OtpExtractor.extract(it) } }
    var copied by remember(otp) { mutableStateOf(false) }
    val clipboard = LocalClipboard.current
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val row: @Composable () -> Unit = {
        ConversationRow(
            RowModel(conv, time, initials, isSpam = conv.id in snapshot.spamIds, isSelected = activeId == conv.id, otp = otp,
                otpExpired = System.currentTimeMillis() - conv.lastTimestamp > OtpLifeMs),
            photo = photo, logo = logo, onClick = { callbacks.onOpenChat(conv.id) }, onLongClick = { callbacks.onLongPress(conv.id) },
            inCard = slice != null, otpCopied = copied,
            onCopyOtp = {
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("OTP", otp.orEmpty())))
                    haptics.confirm()
                    copied = true
                    delay(2000)
                    copied = false
                }
            },
        )
    }
    val swipeable: @Composable () -> Unit = {
        if (!settings.rowSwipeActions) row()
        else {
            val read = conv.unread > 0
            SwipeRow(
                right = SwipeAction(if (read) "Read" else "Unread", Lucide.MessageSquare, Color(0xFF2F62A8)) { callbacks.onToggleRead(conv) },
                left = SwipeAction(if (conv.isArchived) "Unarchive" else "Archive", Lucide.Archive, Color(0xFF7A5A2E), removes = true) { callbacks.onArchive(conv.id) },
            ) { row() }
        }
    }
    if (slice == null) { swipeable(); return }
    val top = if (slice.header != null) 24.dp else 0.dp
    val bottom = if (slice.last) 24.dp else 0.dp
    Column(
        Modifier.padding(start = 12.dp, end = 12.dp, bottom = if (slice.last) 10.dp else 0.dp)
            .clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom))
            .background(if (c.isDark) c.slots.d1 else Color.White),
    ) {
        if (slice.header != null) Box(Modifier.fillMaxWidth().background(if (c.isDark) c.slots.d3 else c.slots.surfaceHi).padding(horizontal = 16.dp, vertical = 8.dp)) {
            PingText(slice.header, 12f, c.onSurface, weight = FontWeight.SemiBold)
        } else Box(Modifier.fillMaxWidth().padding(start = 78.dp, end = 16.dp).height(1.dp).background(c.cardLine))
        swipeable()
    }
}

/** The glow behind the page follows the tab. */
private fun tabHue(f: InboxFilter): Color = when (f) {
    InboxFilter.Personal -> Color(0xFF3B82F6)
    InboxFilter.Transactions -> Color(0xFF22A55A)
    InboxFilter.Services -> Color(0xFFD08A1E)
    InboxFilter.Promotions -> Color(0xFFD9468F)
    else -> Color(0xFF7C5CE0)
}

/** The picture of an address: what is already decoded shows at once (no flicker while scrolling), the rest is loaded off the main thread. */
@Composable
fun rememberPhoto(photos: PhotoRepository, address: String): ImageBitmap? {
    val version by photos.changes.collectAsState()
    return produceState(photos.peek(address), address, version) { value = photos.forAddress(address) }.value
}

@Composable
private fun EmptyState(f: InboxFilter, searching: Boolean) {
    val c = PingTheme.colors
    val icon: LucideIcon = when (f) {
        InboxFilter.Personal -> Lucide.User
        InboxFilter.Transactions -> Lucide.CreditCard
        InboxFilter.Services -> Lucide.Wrench
        InboxFilter.Promotions -> Lucide.Tag
        InboxFilter.Archived -> Lucide.Archive
        InboxFilter.Blocked, InboxFilter.Spam -> Lucide.ShieldAlert
        else -> Lucide.MessageSquare
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(if (c.isDark) c.slots.d2 else c.slots.surfaceHi), contentAlignment = Alignment.Center) {
            PingIcon(icon, c.outline, 32.dp, strokeWidth = 1f)
        }
        Box(Modifier.size(12.dp))
        PingText(InboxRules.emptyTitle(f, searching), 14f, c.onSurface, weight = FontWeight.SemiBold)
        PingText(InboxRules.emptyBody(f, searching), 12f, c.outline, modifier = Modifier.widthIn(max = 320.dp).padding(top = 4.dp), lineHeightSp = 16f)
    }
}

/** "Showing your latest messages / Older messages are grouped by year." with Show more (ConversationList.tsx 510-545). */
@Composable
private fun HistoryCard(loadingYear: Int?, onShowMore: () -> Unit) {
    val c = PingTheme.colors
    val shape = RoundedCornerShape(28.dp)
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp).fillMaxWidth().clip(shape).background(if (c.isDark) c.slots.d2 else c.slots.surfaceHi)) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(if (c.isDark) c.slots.primaryDeep else c.slots.primaryContainer), contentAlignment = Alignment.Center) {
                if (loadingYear != null) {
                    val t = rememberInfiniteTransition(label = "spin")
                    val angle by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart), label = "angle")
                    PingIcon(Lucide.RefreshCw, c.accent, 20.dp, Modifier.graphicsLayer { rotationZ = angle })
                } else PingIcon(Lucide.History, c.accent, 20.dp)
            }
            Column(Modifier.weight(1f)) {
                PingText(if (loadingYear != null) "Loading $loadingYear…" else "Showing your latest messages", 14f, c.strong, weight = FontWeight.SemiBold)
                PingText(if (loadingYear != null) "Older messages are on their way." else "Older messages are grouped by year.", 12f, c.variant)
            }
            if (loadingYear == null) {
                Box(Modifier.clip(CircleShape).background(c.accent).clickable(onClick = onShowMore).padding(horizontal = 16.dp, vertical = 10.dp)) {
                    PingText("Show more", 12f, c.onAccent, weight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
        if (loadingYear != null) SkeletonList(count = 3)
    }
}

