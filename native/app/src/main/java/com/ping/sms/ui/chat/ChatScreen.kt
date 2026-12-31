package com.ping.sms.ui.chat

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ping.sms.AppGraph
import com.ping.sms.data.db.MessageEntity
import com.ping.sms.data.settings.PingSettings
import com.ping.sms.data.sms.PhotoRepository
import com.ping.sms.domain.OtpExtractor
import com.ping.sms.domain.Phone
import com.ping.sms.domain.SmsCount
import com.ping.sms.theme.PingMotion
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.components.EdgeBlurStrip
import com.ping.sms.ui.components.PingBottomSheet
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.edgeMask
import com.ping.sms.ui.components.rememberSkeletonSweep
import com.ping.sms.ui.components.skeleton
import com.ping.sms.ui.edgeConfig
import com.ping.sms.ui.glassConfig
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.inbox.rememberPhoto
import com.ping.sms.ui.nav.BackLayer
import com.ping.sms.util.AvatarColors
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The chat (ChatView.tsx) in the approved Appendix E design, wired to [ChatController]. The list is a reversed LazyColumn: the newest
 * message sits at the bottom, a chat opens already at the bottom, and older messages added above never move what you are reading.
 * Sheets that arrive in 3b (link, schedule, full message actions) are small stand-ins here and say so.
 */
@Composable
fun ChatScreen(
    graph: AppGraph,
    controller: ChatController,
    settings: PingSettings,
    jumpTo: String?,
    onJumpDone: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = PingTheme.colors
    val density = LocalDensity.current
    val context = LocalContext.current
    val photoEditor = com.ping.sms.ui.photo.LocalPhotoEditor.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val haze = rememberHazeState()
    val glass = settings.glassConfig()
    val edge = settings.edgeConfig()
    val photos = graph.photos
    val sims = remember { com.ping.sms.platform.SimLabels(context) }

    val conv by controller.conversation.collectAsState()
    // avatar picture in the header, thread start and details: the user's own picture / contact photo, else the business logo
    val avatarPhoto = com.ping.sms.ui.inbox.rememberPhoto(photos, conv?.address ?: "")
    val avatarLogo = com.ping.sms.ui.components.rememberLogo(conv?.address)
    val feed by controller.feed.collectAsState()
    val stats by controller.stats.collectAsState()
    val toast by controller.toast.collectAsState()
    val spam by controller.isSpam.collectAsState()
    val spamWhy by produceState(emptyList<String>(), spam) { value = if (spam) graph.spam.why(controller.conversationId) else emptyList() }

    var topBar by remember { mutableStateOf(88.dp) }
    var bottomBar by remember { mutableStateOf(80.dp) }
    var text by remember(controller) { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    var detailsOpen by remember { mutableStateOf(false) }
    var linkUrl by remember { mutableStateOf<String?>(null) }
    var scheduleOpen by remember { mutableStateOf(false) }
    var actionMsg by remember { mutableStateOf<MessageEntity?>(null) }
    var copiedOtp by remember { mutableStateOf<String?>(null) }
    val metaOpen = remember(controller) { mutableStateListOf<String>() }
    var flashId by remember { mutableStateOf<String?>(null) }
    var viewportPx by remember { mutableStateOf(0) }

    LaunchedEffect(controller) { text = controller.loadDraft() }
    BackLayer(menuOpen, "menu") { menuOpen = false }

    val items = remember(feed) { feed.orEmpty().asReversed() }
    val list = rememberLazyListState()

    // messages that arrived after the chat was drawn get the little entrance animation (not older ones added above)
    val fresh = remember(controller) { FreshTracker() }
    val freshIds = remember(feed) { fresh.update(feed) }

    // a new message scrolls into view when you are at the bottom
    val newestKey = items.firstOrNull { it is BubbleItem }?.key
    LaunchedEffect(newestKey) { if (list.firstVisibleItemIndex <= 1) list.animateScrollToItem(0) }

    // opened from a search result or Paddhu: show that message in the middle and flash it
    LaunchedEffect(jumpTo, items) {
        val target = jumpTo ?: return@LaunchedEffect
        if (feed == null) return@LaunchedEffect
        val index = items.indexOfFirst { it.key == "m-$target" }
        if (index < 0) { controller.prepareJump(target); return@LaunchedEffect }
        delay(450)
        list.scrollToItem(index, -(viewportPx / 2))
        flashId = target
        onJumpDone()
        delay(PingMotion.FlashMs + 100L)
        flashId = null
    }

    val phoneThread = conv?.let { Phone.isPhoneNumber(it.address) } == true
    val hasPhoto = conv?.let { rememberPhoto(photos, it.address) } != null
    val isContact by produceState(false, conv?.address) { value = conv?.address?.let { a -> Phone.isPhoneNumber(a) && graph.db.contacts().byPhoneKey(Phone.key(a)) != null } == true }

    fun dial() { conv?.let { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + it.address)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    fun copy(value: String, message: String) = scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Ping", value))); controller.showToast(message) }

    Box(modifier.fillMaxSize().background(c.screen)) {
        // screen colour inside the blur source, see InboxScreen
        Box(Modifier.fillMaxSize().hazeSource(haze).background(c.screen).onSizeChanged { viewportPx = it.height }) {
            if (feed == null) ChatSkeleton(topBar)
            else LazyColumn(
                state = list, reverseLayout = true,
                modifier = Modifier.fillMaxSize().edgeMask(edge, topBar, bottomBar),
                contentPadding = PaddingValues(top = topBar + 12.dp, bottom = bottomBar + 12.dp),
            ) {
                items(items, key = { it.key }, contentType = { it.type }) { item ->
                    when (item) {
                        SpamItem -> SpamBanner(onNotSpam = controller::notSpam, onBlock = controller::toggleBlock, why = spamWhy)
                        is ShowEarlierItem -> ShowEarlierPill(item.count, controller::showEarlier)
                        is ThreadStartItem -> conv?.let { cv ->
                            val label = com.ping.sms.ui.inbox.categoryLabel(cv.category)
                            ThreadStartBlock(
                                cv.displayName, if (phoneThread) cv.address else (Phone.businessKey(cv.address) ?: cv.address),
                                AvatarColors.initials(cv.displayName, cv.address), cv.displayName.ifEmpty { cv.address }, label, cv.category, item.summary,
                                photo = avatarPhoto, logo = avatarLogo,
                            )
                        }
                        is DayItem -> DayChip(item.text)
                        is ScheduledItem -> ScheduledCard(item.whenText, item.text, onDelete = { controller.cancelScheduled(item.id) }, onSendNow = { controller.sendScheduledNow(item.id) })
                        is BubbleItem -> FlashRow(flashId == item.ui.id) {
                            val ui = item.ui
                            val open = ui.id in metaOpen
                            MessageBubble(
                                ui.copy(metaOpen = open), onTap = { if (open) metaOpen.remove(ui.id) else metaOpen.add(ui.id) },
                                onLong = { scope.launch { actionMsg = graph.db.messages().get(ui.id) } },
                                onCopyOtp = { ui.otp?.let { code -> copiedOtp = code; copy(code, "Verification code $code copied!"); scope.launch { delay(2000); copiedOtp = null } } },
                                otpCopied = ui.otp != null && copiedOtp == ui.otp,
                                linksEnabled = settings.tappableLinks, onLink = { linkUrl = it },
                                fresh = ui.id in freshIds,
                            )
                        }
                    }
                }
            }
        }

        EdgeBlurStrip(haze, edge, topBar, fromTop = true, modifier = Modifier.align(Alignment.TopCenter))
        EdgeBlurStrip(haze, edge, bottomBar, fromTop = false, modifier = Modifier.align(Alignment.BottomCenter))

        // header pill
        Box(Modifier.align(Alignment.TopCenter).onSizeChanged { topBar = with(density) { it.height.toDp() } }.statusBarsPadding()) {
            conv?.let { cv ->
                ChatHeaderPill(
                    cv.displayName, ChatController.subtitle(cv), AvatarColors.initials(cv.displayName, cv.address), cv.displayName.ifEmpty { cv.address },
                    showCall = phoneThread, onBack = onBack, onDetails = { detailsOpen = true }, onCall = ::dial, onMore = { menuOpen = !menuOpen },
                    scrolled = list.canScrollForward, glass = glass, hazeState = haze,
                    photo = avatarPhoto, logo = avatarLogo,
                    chatId = controller.conversationId,
                    art = com.ping.sms.ui.components.CategoryArt.of(cv.category, cv.displayName, cv.lastMessageText, hasCode = false),
                )
            }
        }

        // quick replies + composer
        Column(Modifier.align(Alignment.BottomCenter).onSizeChanged { bottomBar = with(density) { it.height.toDp() } }.imePadding().navigationBarsPadding()) {
            if (phoneThread && text.isEmpty()) QuickReplies(ChatController.QuickReplyTexts) { text = it }
            val count = remember(text) { SmsCount.calculate(text) }
            val counter = if (settings.characterCounterEnabled) "${count.charCount}/${count.limitPerSegment}" + if (count.segmentCount > 1) " · ${count.segmentCount} SMS" else "" else null
            ComposerPill(
                text, if (phoneThread || conv == null) "Text message (SMS)" else "Reply (may not reach this sender)", counter,
                onTextChange = { text = it; controller.saveDraft(it) },
                onSchedule = { scheduleOpen = true },
                onSend = { scope.launch { if (controller.send(text)) { text = ""; controller.saveDraft("") } } },
                glass = glass, hazeState = haze,
            )
        }

        // toast: a pill above the composer (the top is taken by the header)
        toast?.let { Box(Modifier.align(Alignment.BottomCenter).padding(bottom = bottomBar + 8.dp)) { ToastPill(it) } }

        // overflow menu (E4): bouncy scale from the top-right corner
        if (menuOpen && conv != null) {
            val cv = conv!!
            Box(Modifier.fillMaxSize().clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { menuOpen = false })
            val pop = remember { Animatable(0f) }
            LaunchedEffect(Unit) { pop.animateTo(1f, PingMotion.bouncy()) }
            Box(
                Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 84.dp, end = 12.dp)
                    .graphicsLayer { transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f); val s = 0.92f + 0.08f * pop.value; scaleX = s; scaleY = s; alpha = pop.value.coerceIn(0f, 1f) },
            ) {
                val business = Phone.businessKey(cv.address)
                OverflowMenu(menuSections(cv.isPinned, cv.isArchived, cv.isBlocked, business != null, hasPhoto, phoneThread && !isContact, spam = spam)) { label ->
                    menuOpen = false
                    when (label) {
                        "Conversation details" -> detailsOpen = true
                        "Pin to top", "Unpin" -> controller.togglePin()
                        "Archive", "Unarchive" -> controller.toggleArchive()
                        "Add business picture", "Change business picture" -> business?.let { k -> photoEditor?.choose(com.ping.sms.ui.photo.PhotoTarget.Business(k, k)) }
                        "Remove business picture" -> controller.removeBusinessPicture()
                        "Add to contacts" -> context.startActivity(Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI).putExtra(ContactsContract.Intents.Insert.PHONE, cv.address).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        "Report spam", "Not spam" -> controller.toggleSpam()
                        "Block number", "Unblock number" -> controller.toggleBlock()
                        "Delete conversation" -> controller.deleteConversation(onBack)
                    }
                }
            }
        }

        // conversation details (E5): a bottom sheet
        PingBottomSheet(visible = detailsOpen && conv != null, onDismiss = { detailsOpen = false }) {
            conv?.let { cv ->
                ConversationDetailsContent(
                    ChatController.details(cv, stats, controller.dates, spam = spam, simLabel = sims.label(cv.subscriptionId)), photo = avatarPhoto, logo = avatarLogo, onDone = { detailsOpen = false },
                    onCall = { detailsOpen = false; dial() }, onPin = controller::togglePin, onArchive = controller::toggleArchive, onBlock = controller::toggleBlock,
                )
            }
        }

        // "Open this link?" (LinkSheet.tsx, restyled). `warn` = the chat looks like spam.
        var shownLink by remember { mutableStateOf<String?>(null) }
        if (linkUrl != null) shownLink = linkUrl
        PingBottomSheet(visible = linkUrl != null, onDismiss = { linkUrl = null }) {
            shownLink?.let { u ->
                com.ping.sms.ui.sheets.LinkSheetContent(
                    u, warn = spam, onCancel = { linkUrl = null },
                    onCopy = { copy(u, "Link copied"); linkUrl = null },
                    onOpen = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            .onFailure { controller.showToast("No app can open this link") }
                        linkUrl = null
                    },
                )
            }
        }

        // "Schedule send" (ScheduleModal.tsx, restyled)
        PingBottomSheet(visible = scheduleOpen, onDismiss = { scheduleOpen = false }) {
            com.ping.sms.ui.sheets.ScheduleSheetContent(
                System.currentTimeMillis(), java.time.ZoneId.systemDefault(),
                onPick = { at -> scheduleOpen = false; scope.launch { controller.schedule(text, at); if (text.isNotBlank()) text = "" } },
                onClose = { scheduleOpen = false },
            )
        }

        // message actions (MessageActionSheet.tsx, restyled per Appendix E7)
        PingBottomSheet(visible = actionMsg != null, onDismiss = { actionMsg = null }) {
            actionMsg?.let { m ->
                val otp = remember(m.id) { if (m.isMine) null else com.ping.sms.domain.OtpExtractor.extract(m.text) }
                val sms = remember(m.text) { com.ping.sms.domain.SmsCount.calculate(m.text) }
                val liveStar by produceState(m.isStarred, m.id) { graph.db.messages().observeIsStarred(m.id).collect { value = it ?: false } }
                com.ping.sms.ui.sheets.MessageSheetContent(
                    text = m.text,
                    state = com.ping.sms.ui.sheets.MessageSheetState(mine = m.isMine, starred = liveStar, otp = otp),
                    details = com.ping.sms.ui.sheets.MessageSheetRules.detailLines(m.isMine, controller.dates.formatFullDateTime(m.timestamp), sms.charCount, sms.segmentCount, sms.isGsm, m.status),
                    onAction = { key ->
                        when (key) {
                            "otp" -> { otp?.let { copy(it, "Verification code $it copied!") }; actionMsg = null }
                            "copy" -> { copy(m.text, "Copied to clipboard"); actionMsg = null }
                            "paddhu" -> { val id = m.id; actionMsg = null; scope.launch { controller.showToast(com.ping.sms.platform.PaddhuSingle.send(context, graph, id).message) } }
                            "star" -> { controller.toggleStar(m.id); actionMsg = null }
                            "delete" -> { controller.deleteMessage(m.id); actionMsg = null }
                        }
                    },
                )
            }
        }
    }
}

/** Remembers which bubbles were already on screen, so only messages that arrive later animate in. */
class FreshTracker {
    private var lastNewest: String? = null
    private var started = false

    fun update(feed: List<FeedItem>?): Set<String> {
        if (feed == null) return emptySet()
        val ids = feed.filterIsInstance<BubbleItem>().map { it.ui.id }
        val out = if (!started) emptySet() else {
            val at = ids.indexOf(lastNewest)
            if (lastNewest != null && at >= 0) ids.drop(at + 1).toSet() else emptySet()
        }
        started = true
        lastNewest = ids.lastOrNull() ?: lastNewest
        return out
    }
}

/** The menu rows of Appendix E4, in order, with the old labels and conditions. */
fun menuSections(pinned: Boolean, archived: Boolean, blocked: Boolean, business: Boolean, hasPicture: Boolean, canAddContact: Boolean, spam: Boolean): List<List<MenuRow>> = buildList {
    add(listOf(MenuRow("Conversation details", Lucide.Info), MenuRow(if (pinned) "Unpin" else "Pin to top", if (pinned) Lucide.PinOff else Lucide.Pin), MenuRow(if (archived) "Unarchive" else "Archive", if (archived) Lucide.ArchiveRestore else Lucide.Archive)))
    val mid = buildList {
        if (business) { add(MenuRow(if (hasPicture) "Change business picture" else "Add business picture", Lucide.Camera)); if (hasPicture) add(MenuRow("Remove business picture", Lucide.X)) }
        if (canAddContact) add(MenuRow("Add to contacts", Lucide.UserPlus))
    }
    if (mid.isNotEmpty()) add(mid)
    add(listOf(MenuRow(if (spam) "Not spam" else "Report spam", Lucide.ShieldAlert, MenuTone.Danger), MenuRow(if (blocked) "Unblock number" else "Block number", Lucide.Ban, MenuTone.Amber)))
    add(listOf(MenuRow("Delete conversation", Lucide.Trash2, MenuTone.Danger)))
}

/** `ping-flash`: the row behind a message glows for 1.6 s (transparent, 85 % primary container from 20 % to 70 % of the time, transparent). */
@Composable
private fun FlashRow(flash: Boolean, content: @Composable () -> Unit) {
    val c = PingTheme.colors
    val a = remember { Animatable(0f) }
    LaunchedEffect(flash) {
        if (flash) a.animateTo(0f, keyframes { durationMillis = PingMotion.FlashMs; 0f at 0; 1f at 320; 1f at 1120; 0f at PingMotion.FlashMs })
    }
    Box(Modifier.fillMaxWidth().then(if (a.value > 0f) Modifier.background((if (c.isDark) c.slots.primaryDeep else c.slots.primaryContainer).copy(alpha = 0.85f * a.value), RoundedCornerShape(20.dp)) else Modifier)) { content() }
}

@Composable
private fun ChatSkeleton(topBar: androidx.compose.ui.unit.Dp) {
    val sweep = rememberSkeletonSweep()
    Column(Modifier.fillMaxSize().padding(top = topBar + 16.dp, start = 16.dp, end = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(0.55f to false, 0.4f to true, 0.7f to false, 0.35f to true, 0.5f to false).forEach { (w, sent) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (sent) Arrangement.End else Arrangement.Start) {
                Box(Modifier.fillMaxWidth(w).height(44.dp).clip(RoundedCornerShape(22.dp)).skeleton(sweep))
            }
        }
    }
}
