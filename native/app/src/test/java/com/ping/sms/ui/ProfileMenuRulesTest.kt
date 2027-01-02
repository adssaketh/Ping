package com.ping.sms.ui

import com.ping.sms.ui.inbox.InboxConv
import com.ping.sms.ui.inbox.InboxFilter
import com.ping.sms.ui.profile.ProfileMenuRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The menu numbers READ from TopSearchBar.tsx and SMSContext.tsx `categoryCounts` (React code, not golden vectors). */
class ProfileMenuRulesTest {
    private fun c(id: String, unread: Int = 0, archived: Boolean = false, blocked: Boolean = false) =
        InboxConv(id, id, id, "personal", isArchived = archived, isBlocked = blocked, unread = unread)

    @Test fun countsFollowTheOldDefinitions() {
        val list = listOf(
            c("a", unread = 2), c("b", unread = 1, archived = true), c("c", unread = 3, blocked = true),
            c("d"), c("e", unread = 1), c("f", archived = true), c("g", blocked = true),
        )
        val spam = setOf("e", "f", "g") // e counts as spam; f is archived and g blocked, so they do not
        val n = ProfileMenuRules.counts(list, spam, starredMessages = 4)
        assertEquals(4, n.starred)
        assertEquals(2, n.archived)          // b, f
        assertEquals(2, n.blocked)           // c, g
        assertEquals(1, n.spam)              // e only
        assertEquals(2, n.unread)            // a and e: unread, not archived, not blocked (spam still counts)
    }

    @Test fun promotionsCountIsTheUnreadOnesThatAreNotArchivedBlockedOrSpam() {
        fun promo(id: String, unread: Int, archived: Boolean = false, blocked: Boolean = false) = InboxConv(id, id, id, "promotions", isArchived = archived, isBlocked = blocked, unread = unread)
        val list = listOf(promo("p1", 2), promo("p2", 0), promo("p3", 1, archived = true), promo("p4", 1, blocked = true), promo("p5", 1), c("x", unread = 5))
        assertEquals(1, ProfileMenuRules.counts(list, setOf("p5"), starredMessages = 0).promotions) // p1 only: p5 is spam
        assertEquals(2, ProfileMenuRules.counts(list, emptySet(), starredMessages = 0).promotions)  // p1 and p5
    }

    @Test fun onlyTheFiveFoldersHaveAChipLabel() {
        assertEquals("Promotions", ProfileMenuRules.folderLabel(InboxFilter.Promotions))
        assertEquals("Starred", ProfileMenuRules.folderLabel(InboxFilter.Starred))
        assertEquals("Archived", ProfileMenuRules.folderLabel(InboxFilter.Archived))
        assertEquals("Spam", ProfileMenuRules.folderLabel(InboxFilter.Spam))
        assertEquals("Blocked", ProfileMenuRules.folderLabel(InboxFilter.Blocked))
        for (f in listOf(InboxFilter.All, InboxFilter.Personal, InboxFilter.Transactions, InboxFilter.Services, InboxFilter.Unread)) assertNull(ProfileMenuRules.folderLabel(f))
    }

    @Test fun nameAndEditWording() {
        assertEquals("Your profile", ProfileMenuRules.profileName("")); assertEquals("Asha", ProfileMenuRules.profileName("Asha"))
        assertEquals("Add profile picture", ProfileMenuRules.editLabel(false)); assertEquals("Edit", ProfileMenuRules.editLabel(true))
    }
}
