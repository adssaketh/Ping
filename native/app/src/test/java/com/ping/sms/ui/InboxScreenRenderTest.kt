package com.ping.sms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import com.ping.sms.data.newDb
import com.ping.sms.data.settings.BarStyle
import com.ping.sms.data.settings.PingSettings
import com.ping.sms.data.sms.InboxSnapshot
import com.ping.sms.data.sms.PhotoRepository
import com.ping.sms.domain.DateText
import com.ping.sms.domain.JvmIcuProvider
import com.ping.sms.theme.LocalPingColors
import com.ping.sms.theme.PingColors
import com.ping.sms.theme.PingSlots
import com.ping.sms.ui.inbox.HistoryState
import com.ping.sms.ui.inbox.InboxCallbacks
import com.ping.sms.ui.inbox.InboxConv
import com.ping.sms.ui.inbox.InboxFilter
import com.ping.sms.ui.inbox.InboxRules
import com.ping.sms.ui.inbox.InboxScreen
import com.ping.sms.ui.inbox.Incoming
import com.ping.sms.ui.inbox.unreadByTab
import com.ping.sms.ui.nav.NavState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

/** The REAL InboxScreen (bars, list, FAB, history card) drawn on invented data. The JVM cannot blur, so glass shows tint, rim and fade only. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h900dp-xxhdpi", sdk = [35])
class InboxScreenRenderTest {
    @get:Rule val rule = createComposeRule()

    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = ZonedDateTime.of(2026, 11, 8, 12, 30, 0, 0, zone).toInstant().toEpochMilli()
    private val min = 60_000L
    private val day = 24 * 60 * min

    private val convs = listOf(
        InboxConv("c1", "AX-TESTBK-S", "AX-TESTBK-S", "transactions", unread = 1, lastText = "INR 50.00 debited A/c no. XX0000 on 08-11-26. Not you? Call the bank.", lastTimestamp = now - 20 * min),
        InboxConv("c2", "JD-DEMOSV-G", "JD-DEMOSV-G", "services", unread = 1, lastText = "Your verification code is 482913. Do not share it with anyone.", lastTimestamp = now - 90 * min),
        InboxConv("c3", "VM-SAMPLE-S", "VM-SAMPLE-S", "services", lastText = "Dear Customer, your demo plan will be discontinued soon.", lastTimestamp = now - 1 * day),
        InboxConv("c4", "AD-TESTBK-S", "AD-TESTBK-S", "transactions", isPinned = true, lastText = "Your FD no. X0000 is booked for INR 30000 for 12 months.", lastTimestamp = now - 3 * day),
        InboxConv("c5", "VM-PROMOX", "VM-PROMOX", "promotions", lastText = "Hi, your cart is on DISCOUNT for the FIRST sale of the season, hurry up!", lastTimestamp = now - 40 * day),
        InboxConv("c6", "Asha Demo", "+91 90000 00001", "personal", unread = 2, lastText = "Reaching in ten minutes", lastTimestamp = now - 5 * min),
        InboxConv("c7", "AXPIZZAX", "AXPIZZAX", "promotions", lastText = "Dear customer, your order is Out for delivery.", lastTimestamp = now - 400 * day),
    ).sortedByDescending { it.lastTimestamp }
    private val incoming = mapOf("c1" to Incoming("c1", now - 20 * min, convs.first { it.id == "c1" }.lastText!!), "c6" to Incoming("c6", now - 5 * min, "Reaching in ten minutes"), "c2" to Incoming("c2", now - 90 * min, convs.first { it.id == "c2" }.lastText!!))

    private val searchMsgs = listOf(
        com.ping.sms.ui.search.SearchMsg("s1", "c5", now - 40 * day, false, "Hi, your cart is on DISCOUNT for the FIRST sale of the season, hurry up!"),
        com.ping.sms.ui.search.SearchMsg("s2", "c7", now - 400 * day, false, "Dear customer, your order is Out for delivery. Use the discount code SAMPLE10 at checkout on your next order, valid for three days only, with free delivery above the minimum value."),
        com.ping.sms.ui.search.SearchMsg("s3", "c6", now - 5 * min, true, "Reaching in ten minutes, save me a discount seat"),
        com.ping.sms.ui.search.SearchMsg("s4", "c1", now - 20 * min, false, "INR 50.00 debited A/c no. XX0000 on 08-11-26."),
    )

    private fun render(name: String, dark: Boolean, tab: InboxFilter = InboxFilter.All, settings: PingSettings = PingSettings(), ready: Boolean = true, history: Boolean = false, list: List<InboxConv> = convs, query: String = "", moreToLoad: Boolean = false, menu: Boolean = false, starred: List<com.ping.sms.ui.inbox.StarredItem> = emptyList()) {
        val db = newDb()
        rule.setContent {
            val colors = PingColors(PingSlots.Baseline, dark)
            val nav = remember { NavState().also { it.selectTab(tab); it.searchQuery = query } }
            val dates = remember { DateText(JvmIcuProvider.dates(Locale("en", "IN"), zone), zone, Locale("en", "IN")) { now } }
            val snap = InboxSnapshot(ready, list, incoming, emptySet(), InboxRules.unreadByTab(list, emptySet()))
            CompositionLocalProvider(LocalPingColors provides colors) {
                Box(Modifier.size(412.dp, 900.dp).background(colors.screen)) {
                    InboxScreen(nav, snap, settings, syncing = !ready, history = HistoryState(history, null), photos = PhotoRepository(db), dates = dates, profilePhoto = null,
                        callbacks = InboxCallbacks({}, {}, {}, {}, {}, {}),
                        starred = starred,
                        search = if (query.isBlank()) null else com.ping.sms.ui.search.SearchUi(
                            com.ping.sms.ui.search.SearchRules.search(list, searchMsgs, query, zone), list.associateBy { it.id }, moreToLoad,
                        ))
                    if (menu) com.ping.sms.ui.profile.ProfileMenu(
                        visible = true, onDismiss = {}, name = "Asha Demo", photo = null,
                        counts = com.ping.sms.ui.profile.ProfileMenuRules.Counts(starred = 3, archived = 2, spam = 5, blocked = 0, unread = 3),
                        callbacks = com.ping.sms.ui.profile.ProfileMenuCallbacks({}, {}, {}, {}, {}, {}, {}),
                    )
                }
            }
        }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1000)
        rule.waitForIdle()
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/renders").also { it.mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        db.close()
    }

    @Test fun allLight() = render("inbox-all-light", false)
    @Test fun allDark() = render("inbox-all-dark", true)
    @Test fun transactionsLight() = render("inbox-transactions-light", false, InboxFilter.Transactions)
    @Test fun glassLight() = render("inbox-glass-light", false, settings = PingSettings(barStyle = BarStyle.GLASS, glassOpacity = 67))
    @Test fun historyLight() = render("inbox-history-light", false, InboxFilter.Promotions, history = true)
    @Test fun loadingLight() = render("inbox-loading-light", false, ready = false)
    @Test fun emptyLight() = render("inbox-empty-light", false, InboxFilter.Personal, list = convs.filter { it.category != "personal" })

    @Test fun searchWordsLight() = render("search-words-light", false, query = "discount", moreToLoad = true)
    @Test fun searchWordsDark() = render("search-words-dark", true, query = "discount")
    @Test fun searchChatLight() = render("search-chat-light", false, query = "asha")
    @Test fun searchDateLight() = render("search-date-light", false, query = "nov 2026")
    @Test fun searchNoneLight() = render("search-none-light", false, query = "zzzz", moreToLoad = true)

    @Test fun menuLight() = render("profile-menu-light", false, menu = true)
    @Test fun menuDark() = render("profile-menu-dark", true, menu = true)
    @Test fun archivedLight() = render("folder-archived-light", false, InboxFilter.Archived, list = convs.map { if (it.id == "c3" || it.id == "c7") it.copy(isArchived = true) else it })
    @Test fun starredLight() = render("folder-starred-light", false, InboxFilter.Starred, starred = listOf(
        com.ping.sms.ui.inbox.StarredItem("m1", "c1", now - 20 * min, "INR 50.00 debited A/c no. XX0000 on 08-11-26. Not you? Call the bank."),
        com.ping.sms.ui.inbox.StarredItem("m2", "c6", now - 3 * day, "Reaching in ten minutes"),
    ))
    @Test fun starredEmptyDark() = render("folder-starred-empty-dark", true, InboxFilter.Starred)
}
