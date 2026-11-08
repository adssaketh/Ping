package com.ping.sms.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import com.ping.sms.data.settings.BarStyle
import com.ping.sms.data.settings.EdgeBlurLevel
import com.ping.sms.data.settings.EdgeEffect
import com.ping.sms.data.settings.EdgeFade
import com.ping.sms.data.settings.GlassBlur
import com.ping.sms.data.settings.PingSettings
import com.ping.sms.ui.chat.BubbleItem
import com.ping.sms.ui.chat.ChatMsgUi
import com.ping.sms.ui.chat.FreshTracker
import com.ping.sms.ui.chat.menuSections
import com.ping.sms.ui.components.BarCollapseTracker
import com.ping.sms.ui.components.EdgeEffectMode
import com.ping.sms.ui.components.GlassConfig
import com.ping.sms.ui.components.ScrollDistance
import com.ping.sms.ui.inbox.InboxConv
import com.ping.sms.ui.inbox.InboxFilter
import com.ping.sms.ui.inbox.InboxRules
import com.ping.sms.ui.inbox.unreadByTab
import com.ping.sms.ui.nav.BackLayers
import com.ping.sms.ui.nav.NavState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackLayersTest {
    @Test fun theNewestLayerClosesFirst() {
        val layers = BackLayers(); val log = ArrayList<String>()
        layers.push("tab") { log.add("tab") }
        layers.push("chat") { log.add("chat") }
        layers.push("menu") { log.add("menu") }
        assertEquals("menu", layers.topTag)
        assertTrue(layers.handleBack()); assertEquals(listOf("menu"), log)
    }

    @Test fun nothingOpenMeansAndroidTakesOver() {
        val layers = BackLayers()
        assertFalse(layers.hasLayers); assertFalse(layers.handleBack()); assertNull(layers.topTag)
    }

    @Test fun aRemovedLayerIsGone_andOrderFollowsWhenItWasOpened() {
        val layers = BackLayers(); val log = ArrayList<String>()
        val removeA = layers.push("a") { log.add("a") }
        layers.push("b") { log.add("b") }
        removeA()                       // a closes by itself
        layers.push("a") { log.add("a2") } // opened again later: it is now the newest
        assertEquals("a", layers.topTag)
        layers.handleBack(); assertEquals(listOf("a2"), log)
    }

    @Test fun removingTwiceIsHarmless() {
        val layers = BackLayers(); val remove = layers.push("x") { }
        remove(); remove(); assertFalse(layers.hasLayers)
    }
}

class NavStateTest {
    @Test fun openingAndLeavingAChat() {
        val nav = NavState()
        nav.openConversation("c1", jumpTo = "m9")
        assertEquals("c1", nav.activeConversationId); assertEquals("m9", nav.jumpToMessageId)
        nav.leaveChat()
        assertNull(nav.activeConversationId); assertNull(nav.jumpToMessageId)
    }

    @Test fun theBottomBarFollowsTheHintUntilTheTabChanges() {
        val nav = NavState()
        nav.tabHint = InboxFilter.Personal
        assertEquals(InboxFilter.Personal, nav.shownTab); assertEquals(InboxFilter.All, nav.filter)
        nav.selectTab(InboxFilter.Personal)
        assertNull(nav.tabHint); assertEquals(InboxFilter.Personal, nav.shownTab)
    }
}

class InboxBadgeTest {
    private fun conv(id: String, cat: String, unread: Int, archived: Boolean = false, blocked: Boolean = false) = InboxConv(id, id, id, cat, isArchived = archived, isBlocked = blocked, unread = unread)

    @Test fun unreadConversationsPerTab_likeTheOldBadges() {
        val list = listOf(conv("a", "personal", 2), conv("b", "transactions", 1), conv("c", "services", 1), conv("d", "services", 0), conv("e", "promotions", 3),
            conv("f", "personal", 1, archived = true), conv("g", "transactions", 1, blocked = true), conv("h", "services", 1))
        // archived, blocked and spam conversations never count; "All" counts every unread conversation
        assertEquals(listOf(5, 1, 1, 2, 1), InboxRules.unreadByTab(list, emptySet()))
        assertEquals(listOf(4, 1, 1, 1, 1), InboxRules.unreadByTab(list, setOf("h")))
    }
}

class BarSettingsTest {
    @Test fun solidHasNoGlass() { assertNull(PingSettings().glassConfig()) }

    @Test fun glassTakesTransparencyBlurAndRim() {
        val g = PingSettings(barStyle = BarStyle.GLASS, glassOpacity = 67, glassBlur = GlassBlur.SOFT, glassBorder = false).glassConfig()!!
        assertEquals(67, g.opacityPercent); assertEquals(GlassConfig.Soft, g.blurPx); assertFalse(g.border)
        assertEquals(GlassConfig.Strong, PingSettings(barStyle = BarStyle.GLASS, glassBlur = GlassBlur.STRONG).glassConfig()!!.blurPx)
    }

    @Test fun edgeEffectNumbersAreTheOldOnes() {
        val e = PingSettings(edgeEffect = EdgeEffect.BLUR, edgeFade = EdgeFade.TALL, edgeBlurLevel = EdgeBlurLevel.STRONG, barStyle = BarStyle.GLASS).edgeConfig()
        assertEquals(EdgeEffectMode.Blur, e.mode); assertEquals(44, e.fadeExtraDp); assertEquals(16, e.blurDp); assertTrue(e.glass)
        val d = PingSettings().edgeConfig()
        assertEquals(EdgeEffectMode.Fade, d.mode); assertEquals(24, d.fadeExtraDp); assertEquals(10, d.blurDp); assertFalse(d.glass)
    }
}

class ScrollTrackingTest {
    @Test fun theFloatingButtonHidesGoingDownAndReturnsGoingUp() {
        val t = BarCollapseTracker()
        t.onScroll(100f)            // moved 100 down, past 80
        assertTrue(t.fabHidden); assertTrue(t.collapsed)
        t.onScroll(80f)             // moved 20 up
        assertFalse(t.fabHidden); assertFalse(t.collapsed)
    }

    @Test fun smallMovesAreIgnored() {
        val t = BarCollapseTracker()
        t.onScroll(100f); t.onScroll(105f) // only 5 more: no new decision
        assertTrue(t.fabHidden)
    }

    @Test fun realScrollDistanceDoesNotJumpWhenATallItemLeaves() {
        val t = BarCollapseTracker(); var atTop = true
        val sd = ScrollDistance(t, density = 1f) { atTop }
        atTop = false
        // content moves up 300 px (finger up): consumed.y is negative
        sd.onPostScroll(Offset(0f, -300f), Offset.Zero, NestedScrollSource.UserInput)
        sd.onPostScroll(Offset(0f, -40f), Offset.Zero, NestedScrollSource.UserInput)
        assertTrue(t.collapsed) // never expanded by the 300 -> 340 step
        sd.onPostScroll(Offset(0f, 30f), Offset.Zero, NestedScrollSource.UserInput) // back up by 30
        assertFalse(t.collapsed)
    }
}

class ChatUiRulesTest {
    private fun bubble(id: String) = BubbleItem(ChatMsgUi(id, "t", false, "1:00 pm"), "t")

    @Test fun onlyMessagesAfterTheFirstDrawAreFresh() {
        val f = FreshTracker()
        assertEquals(emptySet<String>(), f.update(listOf(bubble("1"), bubble("2"))))
        assertEquals(setOf("3"), f.update(listOf(bubble("1"), bubble("2"), bubble("3"))))
        // older messages added ABOVE (Show earlier) are not fresh
        assertEquals(emptySet<String>(), f.update(listOf(bubble("0"), bubble("1"), bubble("2"), bubble("3"))))
    }

    @Test fun menuRowsFollowTheOldConditionsAndOrder() {
        val person = menuSections(pinned = false, archived = false, blocked = false, business = false, hasPicture = false, canAddContact = true, spam = false)
        assertEquals(listOf("Conversation details", "Pin to top", "Archive"), person[0].map { it.label })
        assertEquals(listOf("Add to contacts"), person[1].map { it.label })
        assertEquals(listOf("Report spam", "Block number"), person[2].map { it.label })
        assertEquals(listOf("Delete conversation"), person[3].map { it.label })

        val bank = menuSections(pinned = true, archived = true, blocked = true, business = true, hasPicture = true, canAddContact = false, spam = true)
        assertEquals(listOf("Conversation details", "Unpin", "Unarchive"), bank[0].map { it.label })
        assertEquals(listOf("Change business picture", "Remove business picture"), bank[1].map { it.label })
        assertEquals(listOf("Not spam", "Unblock number"), bank[2].map { it.label })

        val noPicture = menuSections(false, false, false, business = true, hasPicture = false, canAddContact = false, spam = false)
        assertEquals(listOf("Add business picture"), noPicture[1].map { it.label })
        // nothing to show in the middle section: it is left out, not shown empty
        assertEquals(3, menuSections(false, false, false, false, false, false, false).size)
    }
}
