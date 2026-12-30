package com.ping.sms.ui.sheets

import android.content.ClipData
import android.content.Intent
import android.provider.ContactsContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import com.ping.sms.AppGraph
import com.ping.sms.data.db.ConversationEntity
import com.ping.sms.data.db.MessageEntity
import com.ping.sms.data.sms.NOT_AVAILABLE_IN_TEST_BUILD_MESSAGE
import com.ping.sms.data.sms.WriteResult
import com.ping.sms.domain.OtpExtractor
import com.ping.sms.domain.Phone
import com.ping.sms.domain.SmsCategory
import com.ping.sms.ui.components.PingBottomSheet
import com.ping.sms.ui.inbox.rememberPhoto
import com.ping.sms.util.AvatarColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private class SheetData(val conv: ConversationEntity, val last: MessageEntity?, val isContact: Boolean, val hasPicture: Boolean)

/**
 * The inbox long-press sheet (ConversationActionSheet.tsx, restyled). Put it at the ROOT of the screen. Every action does what the
 * old one did and then closes (copy shows "Copied" for 650 ms first); the old sheet showed no toast, so neither does this one,
 * except for the messages the test build and the not-yet-built features need.
 */
@Composable
fun ConversationSheetHost(graph: AppGraph, conversationId: String?, onClose: () -> Unit, toast: (String) -> Unit) {
    // keep the content while the sheet slides away
    var shownId by remember { mutableStateOf<String?>(null) }
    if (conversationId != null) shownId = conversationId
    val id = shownId
    val context = LocalContext.current
    val photoEditor = com.ping.sms.ui.photo.LocalPhotoEditor.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val spamIds = graph.inbox.snapshot.collectAsState().value.spamIds
    var copied by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(conversationId) { if (conversationId != null) copied = null }

    val data by produceState<SheetData?>(null, conversationId) {
        val cid = conversationId ?: return@produceState
        val conv = graph.db.conversations().get(cid) ?: run { value = null; return@produceState }
        val last = graph.db.messages().latestNonScheduled(cid)
        val isContact = Phone.isPhoneNumber(conv.address) && graph.db.contacts().byPhoneKey(Phone.key(conv.address)) != null
        val bKey = Phone.businessKey(conv.address)
        val hasPicture = bKey != null && graph.photos.forAddress(conv.address) != null
        value = SheetData(conv, last, isContact, hasPicture)
    }
    val d = data

    PingBottomSheet(visible = conversationId != null && d != null, onDismiss = onClose) {
        if (d != null && id != null) {
            val conv = d.conv
            val photo = rememberPhoto(graph.photos, conv.address)
            val logo = com.ping.sms.ui.components.rememberLogo(conv.address)
            val otp = remember(d.last?.id) { d.last?.takeIf { !it.isMine }?.let { OtpExtractor.extract(it.text) } }
            val state = ConversationSheetState(
                hasUnread = conv.unreadCount > 0, pinned = conv.isPinned, archived = conv.isArchived, blocked = conv.isBlocked, spam = conv.id in spamIds,
                otp = otp, hasLastMessage = d.last != null,
                canAddContact = Phone.isPhoneNumber(conv.address) && !d.isContact,
                businessKey = Phone.businessKey(conv.address), hasPicture = d.hasPicture, copied = copied,
            )
            fun close(block: suspend () -> Unit) { scope.launch { block(); onClose() } }
            ConversationSheetContent(
                ui = ConversationSheetUi(
                    title = conv.displayName, address = conv.address.takeIf { it != conv.displayName },
                    initials = AvatarColors.initials(conv.displayName, conv.address), seed = conv.displayName.ifEmpty { conv.address },
                    photo = photo, lastText = d.last?.text, logo = logo, category = conv.category,
                ),
                state = state,
                onAction = { key ->
                    when (key) {
                        "otp", "copy" -> {
                            val text = if (key == "otp") otp else d.last?.text
                            if (!text.isNullOrEmpty()) scope.launch {
                                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Ping", text)))
                                copied = if (key == "otp") "otp" else "message"
                                delay(650); onClose()
                            }
                        }
                        "read" -> close { if (conv.unreadCount > 0) graph.sms.markConversationRead(conv.id) else graph.actions.markUnread(conv.id) }
                        "pin" -> close { graph.actions.togglePin(conv.id) }
                        "archive" -> close { graph.actions.toggleArchive(conv.id) }
                        "block" -> close { graph.actions.toggleBlock(conv.id) }
                        "add-contact" -> {
                            context.startActivity(Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI).putExtra(ContactsContract.Intents.Insert.PHONE, conv.address).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            onClose()
                        }
                        "business-photo" -> { Phone.businessKey(conv.address)?.let { k -> photoEditor?.choose(com.ping.sms.ui.photo.PhotoTarget.Business(k, k)) }; onClose() }
                        "business-photo-remove" -> close { Phone.businessKey(conv.address)?.let { graph.actions.removeBusinessPicture(it) } }
                        "spam" -> close { if (conv.id in spamIds) graph.spam.markNotSpam(conv.id) else graph.spam.reportSpam(conv.id) }
                        "delete" -> scope.launch {
                            val ids = graph.db.messages().getForConversation(conv.id).map { it.id }
                            when (val r = graph.sms.deleteConversation(conv.id)) {
                                WriteResult.NotAvailableInTestBuild -> toast(NOT_AVAILABLE_IN_TEST_BUILD_MESSAGE)
                                is WriteResult.Failed -> toast(r.reason)
                                else -> graph.undo.offer("Conversation deleted", ids)
                            }
                            onClose()
                        }
                        "move:auto" -> close { graph.actions.moveToTab(conv.id, null); graph.sms.refreshAfterContactsChanged(); toast("Ping will choose the tab again") }
                        else -> if (key.startsWith("move:")) SmsCategory.fromKey(key.removePrefix("move:"))?.let { cat ->
                            close { graph.actions.moveToTab(conv.id, cat); toast("Moved to ${TabNames.of(cat)}. Future messages from this sender go there too.") }
                        }
                    }
                },
            )
        }
    }
}
