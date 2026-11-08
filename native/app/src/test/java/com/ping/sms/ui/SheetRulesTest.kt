package com.ping.sms.ui

import com.ping.sms.ui.sheets.ConversationSheetRules
import com.ping.sms.ui.sheets.ConversationSheetState
import com.ping.sms.ui.sheets.MessageSheetRules
import com.ping.sms.ui.sheets.MessageSheetState
import com.ping.sms.ui.sheets.SheetTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rows of the two long-press sheets, in the order and with the conditions READ from ConversationActionSheet.tsx / MessageActionSheet.tsx. */
class SheetRulesTest {
    private fun conv(
        unread: Boolean = false, pinned: Boolean = false, archived: Boolean = false, blocked: Boolean = false, spam: Boolean = false,
        otp: String? = null, last: Boolean = true, addContact: Boolean = false, business: String? = null, picture: Boolean = false, copied: String? = null,
    ) = ConversationSheetState(unread, pinned, archived, blocked, spam, otp, last, addContact, business, picture, copied)

    private fun labels(s: ConversationSheetState) = ConversationSheetRules.actions(s).map { it.label }

    @Test fun aPlainPersonThreadHasTheCoreRowsInTheOldOrder() {
        assertEquals(listOf("Copy last message", "Mark as unread", "Pin to top", "Archive", "Report spam", "Block number"), labels(conv()))
    }

    @Test fun otpComesFirstAndNamesTheCode() {
        assertEquals("Copy OTP 482913", labels(conv(otp = "482913")).first())
    }

    @Test fun unreadOffersMarkAsRead() { assertTrue("Mark as read" in labels(conv(unread = true))) }

    @Test fun stateFlipsTheLabels() {
        val l = labels(conv(pinned = true, archived = true, blocked = true, spam = true))
        assertTrue(l.containsAll(listOf("Unpin", "Unarchive", "Unblock number", "Not spam")))
    }

    @Test fun addToContactsSitsAfterArchiveAndBeforeBusinessPicture() {
        val l = labels(conv(addContact = true, business = "AXISBK"))
        assertEquals(listOf("Archive", "Add to contacts", "Add business picture", "Report spam"), l.subList(l.indexOf("Archive"), l.indexOf("Report spam") + 1))
    }

    @Test fun businessPictureRowsFollowWhetherOneExists() {
        assertTrue("Add business picture" in labels(conv(business = "AXISBK")))
        val with = labels(conv(business = "AXISBK", picture = true))
        assertTrue("Change business picture" in with && "Remove business picture" in with && "Add business picture" !in with)
        assertTrue(labels(conv()).none { it.contains("business picture") })
    }

    @Test fun noLastMessageMeansNoCopyRow() { assertTrue("Copy last message" !in labels(conv(last = false))) }

    @Test fun copiedReplacesTheLabelOfThePressedRow() {
        assertEquals("Copied", labels(conv(otp = "1234", copied = "otp")).first())
        assertEquals("Copied", labels(conv(copied = "message")).first())
    }

    @Test fun riskyRowsAreTonedAndDeleteIsSeparate() {
        val a = ConversationSheetRules.actions(conv())
        assertEquals(SheetTone.Danger, a.first { it.key == "spam" }.tone)
        assertEquals(SheetTone.Amber, a.first { it.key == "block" }.tone)
        assertTrue(a.none { it.key == "delete" })
        assertEquals("Delete conversation", ConversationSheetRules.Delete.label)
    }

    @Test fun messageSheetOrderForAReceivedMessageWithACode() {
        val l = MessageSheetRules.actions(MessageSheetState(mine = false, starred = false, otp = "9911")).map { it.label }
        assertEquals(listOf("Copy OTP 9911", "Copy text", "Add to Paddhu Pusthakam", "Star message", "Message details"), l)
    }

    @Test fun messageSheetForMyOwnMessageHasNoPaddhuAndNoOtp() {
        val l = MessageSheetRules.actions(MessageSheetState(mine = true, starred = true, otp = null)).map { it.label }
        assertEquals(listOf("Copy text", "Remove star", "Message details"), l)
    }

    @Test fun detailLinesFollowTheOldDetailsBlock() {
        assertEquals(
            listOf("Received" to "Sat, 7 Nov, 12:10 pm", "Characters" to "176", "SMS parts" to "2 (standard)"),
            MessageSheetRules.detailLines(false, "Sat, 7 Nov, 12:10 pm", 176, 2, true, "delivered"),
        )
        val mine = MessageSheetRules.detailLines(true, "x", 3, 1, false, "delivered")
        assertEquals("Sent", mine[0].first); assertEquals("1 (unicode)", mine[2].second); assertEquals("Status" to "Delivered", mine[3])
    }
}
