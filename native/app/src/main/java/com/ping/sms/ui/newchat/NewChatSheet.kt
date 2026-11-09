package com.ping.sms.ui.newchat

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ping.sms.AppGraph
import com.ping.sms.data.db.ContactEntity
import com.ping.sms.domain.ContactRecord
import com.ping.sms.domain.ContactSearch
import com.ping.sms.platform.androidCollator
import com.ping.sms.theme.PingFonts
import com.ping.sms.theme.PingMotion
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.components.AvatarCircle
import com.ping.sms.ui.components.PingText
import com.ping.sms.ui.components.Shadows
import com.ping.sms.ui.components.cssShadow
import com.ping.sms.ui.components.pressScale
import com.ping.sms.ui.icons.Lucide
import com.ping.sms.ui.icons.PingIcon
import com.ping.sms.ui.inbox.rememberPhoto
import com.ping.sms.util.AvatarColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "New conversation" (NewChatModal.tsx). A full-height panel that slides up on a phone and a centred card from 640 dp wide.
 * Put it at the ROOT of the screen. Choosing a contact or a typed number opens (or creates) that chat and closes the panel.
 */
@Composable
fun NewChatHost(graph: AppGraph, visible: Boolean, onClose: () -> Unit, onOpenConversation: (String) -> Unit, toast: (String) -> Unit) {
    val state = remember { MutableTransitionState(false) }
    state.targetState = visible
    if (!state.currentState && !state.targetState) return
    val t = updateTransition(state, label = "newchat")
    val fade = t.animateFloat({ tween(PingMotion.FadeMs, easing = PingMotion.Emphasized) }, label = "scrim") { if (it) 1f else 0f }
    val rise = t.animateFloat({ PingMotion.standard() }, label = "rise") { if (it) 1f else 0f }
    val c = PingTheme.colors
    BackHandler(enabled = visible) { onClose() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val centered = maxWidth >= 640.dp
        val maxH = maxHeight * 0.85f
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }.background(Color.Black.copy(alpha = 0.4f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() },
        )
        val shape = if (centered) RoundedCornerShape(24.dp) else RoundedCornerShape(0.dp)
        Box(Modifier.fillMaxSize().then(if (centered) Modifier.padding(16.dp) else Modifier), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .graphicsLayer {
                        val r = rise.value
                        if (centered) { translationY = 56.dp.toPx() * (1f - r); alpha = r.coerceIn(0f, 1f); val s = 0.97f + 0.03f * r; scaleX = s; scaleY = s }
                        else translationY = size.height * (1f - r)
                    }
                    .then(if (centered) Modifier.widthIn(max = 448.dp).heightIn(max = maxH) else Modifier.fillMaxSize())
                    .let { if (centered) it.cssShadow(shape, Shadows.X2l) else it }
                    .clip(shape).background(c.screen)
                    .let { if (centered) it.border(BorderStroke(1.dp, c.cardLine), shape) else it }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                    .let { if (centered) it else it.statusBarsPadding() }
                    .imePadding(),
            ) { NewChatContent(graph, visible, onClose, onOpenConversation, toast) }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.NewChatContent(graph: AppGraph, open: Boolean, onClose: () -> Unit, onOpenConversation: (String) -> Unit, toast: (String) -> Unit) {
    val c = PingTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focus = remember { FocusRequester() }
    var query by remember { mutableStateOf("") }
    var shown by remember { mutableIntStateOf(NewChatRules.FIRST_PAGE) }
    LaunchedEffect(query) { shown = NewChatRules.FIRST_PAGE }

    // raise the keyboard once the panel has finished sliding in, so the two never compete for frames
    LaunchedEffect(open) { if (open) { delay(360); focus.requestFocus(); keyboard?.show() } else focusManager.clearFocus() }

    val contacts by graph.db.contacts().observeAll().collectAsState(emptyList())
    val syncing by graph.sync.syncingContacts.collectAsState()
    val collator = remember { androidCollator() }
    val search = remember { ContactSearch(collator) }
    // Search runs off the main thread; the previous list stays until the new one is ready, so typing never stutters
    val filtered by produceState(emptyList<ContactRecord>(), contacts, query) {
        val records = contacts.map { it.toRecord() }
        value = withContext(Dispatchers.Default) { search.search(records, query) }
    }

    fun start(name: String?, number: String) {
        scope.launch { val id = graph.actions.startNew(name, number); onOpenConversation(id); onClose() }
    }

    val pickDevice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val uri = r.data?.data
        if (r.resultCode != Activity.RESULT_OK || uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val picked = withContext(Dispatchers.IO) {
                context.contentResolver.query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) (it.getString(1) ?: "") to (it.getString(0) ?: "") else null
                }
            }
            if (picked != null && picked.second.isNotBlank()) {
                val num = picked.second.trim()
                val name = picked.first.trim().ifEmpty { num }
                graph.contacts.addManual(name, num)
                start(name, num)
            }
        }
    }
    val askContacts = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) scope.launch { graph.sync.syncContacts() } else toast("Allow Contacts to sync them")
    }

    NewChatPanel(
        query = query, onQueryChange = { query = it }, contacts = filtered, shown = shown, syncing = syncing, focus = focus,
        photoFor = { number -> rememberPhoto(graph.photos, number) },
        onShowMore = { shown += NewChatRules.MORE_STEP },
        onStart = { name, number -> start(name, number) },
        onChooseFromDevice = { pickDevice.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)) },
        onSync = { if (graph.sync.canReadContacts()) scope.launch { graph.sync.syncContacts() } else askContacts.launch(Manifest.permission.READ_CONTACTS) },
        onClose = onClose,
    )
}

/** Everything the panel draws, with no data access: the same code runs in the render test on invented contacts. */
@Composable
fun androidx.compose.foundation.layout.ColumnScope.NewChatPanel(
    query: String,
    onQueryChange: (String) -> Unit,
    contacts: List<ContactRecord>,
    shown: Int,
    syncing: Boolean,
    focus: FocusRequester,
    photoFor: @Composable (String) -> androidx.compose.ui.graphics.ImageBitmap?,
    onShowMore: () -> Unit,
    onStart: (name: String?, number: String) -> Unit,
    onChooseFromDevice: () -> Unit,
    onSync: () -> Unit,
    onClose: () -> Unit,
) {
    val c = PingTheme.colors
    val filtered = contacts
    // header
    val headerBg = if (c.isDark) c.slots.d1 else Color.White
    Row(
        Modifier.fillMaxWidth().background(headerBg).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        PingText("New conversation", 16f, c.strong, weight = FontWeight.SemiBold)
        Box(Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) { PingIcon(Lucide.X, c.variant, 20.dp) }
    }
    Hairline()
    // "To:" field
    Box(Modifier.fillMaxWidth().background(headerBg).padding(16.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(CircleShape).background(if (c.isDark) c.slots.d3 else c.slots.surfaceHi).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PingText("To:", 12f, c.outline, weight = FontWeight.SemiBold)
            BasicTextField(
                value = query, onValueChange = onQueryChange, singleLine = true,
                textStyle = TextStyle(color = c.onSurface, fontSize = 14.sp, fontFamily = PingFonts.FullStack),
                cursorBrush = SolidColor(c.accent), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                modifier = Modifier.weight(1f).focusRequester(focus),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) BasicText("Type a name or phone number", style = TextStyle(color = c.outline, fontSize = 14.sp, fontFamily = PingFonts.FullStack), maxLines = 1)
                        inner()
                    }
                },
            )
            if (query.isNotEmpty()) Box(Modifier.size(24.dp).clip(CircleShape).clickable { onQueryChange("") }, contentAlignment = Alignment.Center) { PingIcon(Lucide.X, c.outline, 16.dp) }
        }
    }
    Hairline()

    // body
    LazyColumn(Modifier.weight(1f, fill = true).fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (NewChatRules.isNumericQuery(query)) item(key = "direct", contentType = "direct") {
            Row(
                Modifier.padding(bottom = 4.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.pill.copy(alpha = if (c.isDark) 0.3f else 0.5f))
                    .clickable { onStart(null, query.trim()) }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) { PingIcon(Lucide.Phone, c.onAccent, 16.dp) }
                Column(Modifier.weight(1f)) {
                    PingText("Send to $query", 14f, c.accent, weight = FontWeight.SemiBold, maxLines = 1)
                    PingText("Standard SMS text", 12f, c.outline)
                }
                PingIcon(Lucide.ArrowRight, c.accent, 16.dp)
            }
        }
        item(key = "quick", contentType = "quick") {
            Row(Modifier.padding(horizontal = 4.dp).padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val src1 = remember { MutableInteractionSource() }
                Row(
                    Modifier.weight(1f).pressScale(src1).clip(CircleShape).background(if (c.isDark) c.slots.d2 else c.slots.surfaceHi)
                        .clickable(interactionSource = src1, indication = null, onClick = onChooseFromDevice).padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
                ) {
                    PingIcon(Lucide.UserPlus, c.accent, 14.dp)
                    PingText("Choose from Device", 12f, c.accent, weight = FontWeight.SemiBold, maxLines = 1)
                }
                val src2 = remember { MutableInteractionSource() }
                Row(
                    Modifier.pressScale(src2).clip(CircleShape).background(if (c.isDark) c.slots.d1 else Color.White).border(BorderStroke(1.dp, c.cardLine), CircleShape)
                        .clickable(enabled = !syncing, interactionSource = src2, indication = null, onClick = onSync).padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    val spin = rememberInfiniteTransition(label = "spin")
                    val angle by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart), label = "a")
                    PingIcon(Lucide.RefreshCw, c.variant, 14.dp, Modifier.graphicsLayer { rotationZ = if (syncing) angle else 0f })
                    PingText(if (syncing) "Syncing..." else "Sync Contacts", 12f, c.variant, weight = FontWeight.Medium, maxLines = 1)
                }
            }
        }
        item(key = "label", contentType = "label") {
            PingText("CONTACTS (${filtered.size})", 12f, c.outline, weight = FontWeight.SemiBold, letterSpacingEm = 0.05f, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
        }
        if (filtered.isEmpty()) item(key = "none", contentType = "none") {
            Column(Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                PingText("No contacts found", 14f, c.onSurface, weight = FontWeight.Medium)
                PingText("Type a full phone number above to start a standard SMS conversation.", 12f, c.outline, modifier = Modifier.padding(top = 4.dp))
            }
        } else {
            items(filtered.take(shown), key = { it.id }, contentType = { "contact" }) { contact ->
                val photo = photoFor(contact.phoneNumber)
                val initials = remember(contact.name, contact.phoneNumber) { AvatarColors.initials(contact.name, contact.phoneNumber) }
                val src = remember { MutableInteractionSource() }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(interactionSource = src, indication = null) { onStart(contact.name, contact.phoneNumber) }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AvatarCircle(contact.name.ifEmpty { contact.phoneNumber }, initials, size = 44.dp, photo = photo)
                    Column(Modifier.weight(1f)) {
                        PingText(contact.name, 14f, c.strong, weight = FontWeight.Medium, maxLines = 1)
                        PingText(contact.phoneNumber, 12f, c.outline, mono = true, maxLines = 1)
                    }
                }
            }
            if (filtered.size > shown) item(key = "more", contentType = "more") {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onShowMore).padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                    PingText(NewChatRules.showMoreLabel(filtered.size, shown), 12f, c.accent, weight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun Hairline() { Box(Modifier.fillMaxWidth().size(width = 0.dp, height = 1.dp).background(PingTheme.colors.cardLine)) }

private fun ContactEntity.toRecord() = ContactRecord(id = id, name = name, phoneNumber = phoneNumber, deviceContactId = deviceContactId, photoFileId = photoFileId)
