package com.ping.sms.ui.phase1

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ping.sms.BuildConfig
import com.ping.sms.data.sms.SyncStats
import com.ping.sms.domain.DateText
import com.ping.sms.graph
import com.ping.sms.platform.AndroidIcuDates
import com.ping.sms.theme.PingTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

/**
 * THROW-AWAY Phase 2 check (removed in Phase 3): runs the data layer on the phone and shows COUNTS and timings only, never a
 * message, a name or a number. Lets you verify what no JVM test can: the SMS provider, contacts, the old data import, dates.
 */
@Composable
fun DataCheckScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val g = ctx.graph
    val scope = rememberCoroutineScope()
    var log by remember { mutableStateOf(listOf("flavor ${BuildConfig.FLAVOR}, package ${BuildConfig.APPLICATION_ID}, read-only ${BuildConfig.READ_ONLY}")) }
    var busy by remember { mutableStateOf(false) }
    fun add(s: String) { log = log + s }
    suspend fun counts() = withContext(Dispatchers.IO) {
        val convs = g.db.conversations().getAll()
        val by = convs.groupingBy { it.category }.eachCount()
        "Room: conversations ${convs.size} ($by), messages ${g.db.messages().count()} (from phone ${g.db.messages().countProvider()}), contacts ${g.db.contacts().count()}, " +
            "contact photos ${g.db.pictures().count("CONTACT")}, business pictures ${g.db.pictures().count("BUSINESS")}, pinned ${convs.count { it.isPinned }}, archived ${convs.count { it.isArchived }}, " +
            "blocked ${convs.count { it.isBlocked }}, outbox ${g.db.outbox().count()}, spam senders ${g.db.spam().senders().size}, learned words ${g.db.spam().learnedCount()}, years ${g.db.loadedYears().years()}"
    }
    fun run(label: String, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch { val t = System.nanoTime(); try { block() } catch (e: Exception) { add("$label FAILED: ${e.javaClass.simpleName}: ${e.message}") }; add("$label took ${(System.nanoTime() - t) / 1_000_000} ms"); busy = false }
    }
    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r -> add("permissions: " + r.entries.joinToString { "${it.key.substringAfterLast('.')}=${it.value}" }) }

    PingTheme(com.ping.sms.theme.ThemeMode.System, true) {
        Column(Modifier.fillMaxSize().background(PingTheme.colors.screen).windowInsetsPadding(WindowInsets.safeDrawing).padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Body("Phase 2: data check", size = 22f, weight = FontWeight.SemiBold)
            Body("Shows counts only. Nothing here leaves the phone.", size = 12f, color = PingTheme.colors.variant)
            ToolRow("Steps (in order)") {
                ToolChip("1 Permissions", false) { perms.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.READ_CONTACTS)) }
                ToolChip("2 Import old Ping data", false) { run("import") {
                    val out = g.migrateOldAppData()
                    add("import: $out")
                    add(counts())
                } }
                ToolChip("3 Contacts", false) { run("contacts") { val o = g.contacts.sync(); add("contacts read ${o.count}, changed ${o.changed}"); if (o.changed) add("recomputed ${g.sms.refreshAfterContactsChanged()} chats") } }
                ToolChip("4 Read inbox", false) { run("inbox") { val o = g.sms.syncLatest(); add("read ${o.read}, older available ${o.olderAvailable}, ${o.stats}"); add(counts()) } }
                ToolChip("5 Same again (must write 0)", false) { run("inbox again") { val o = g.sms.syncLatest(); add("${o.stats}" + if (o.stats == SyncStats(0, 0, 0, 0)) "  OK, nothing written" else "  <- should be all zero unless a message arrived") } }
            }
            ToolRow("More") {
                ToolChip("Years on phone", false) { run("years") { add("years: " + g.sms.years().joinToString { "${it.year}=${it.count}" }) } }
                ToolChip("Saved settings", false) { run("settings") { add("settings: ${g.settings.current()}"); add("flags: ${g.settings.currentFlags()}"); add("migration report: ${g.settings.migrationReport()}") } }
                ToolChip("Counts", false) { run("counts") { add(counts()) } }
                ToolChip("Write test (read-only?)", false) { run("write") { add("delete of a missing message -> ${g.sms.deleteMessage("m-dev-0")}  (dev must never touch the phone)") } }
            }
            ToolRow("Date formats (compare with the old Ping)") {
                Body(dateSamples(), size = 12f)
            }
            ToolRow("Log") { Body(log.joinToString("\n"), size = 11f) }
            ToolChip("Back", false, onBack)
        }
    }
}

private fun dateSamples(): String {
    val zone = ZoneId.systemDefault()
    val locale = Locale.getDefault()
    val now = ZonedDateTime.now(zone)
    val text = DateText(AndroidIcuDates(locale, zone), zone, locale)
    fun ms(d: ZonedDateTime) = d.toInstant().toEpochMilli()
    val today = now.withHour(7).withMinute(52).withSecond(0)
    return buildString {
        append("locale $locale, zone ${zone.id}\n")
        append("today 07:52 -> ${text.formatConversationTime(ms(today))}\n")
        append("yesterday -> ${text.formatConversationTime(ms(today.minusDays(1)))}\n")
        append("3 days ago -> ${text.formatConversationTime(ms(today.minusDays(3)))}\n")
        append("40 days ago -> ${text.formatConversationTime(ms(today.minusDays(40)))}\n")
        append("400 days ago -> ${text.formatConversationTime(ms(today.minusDays(400)))}\n")
        append("full -> ${text.formatFullDateTime(ms(today.withHour(12).withMinute(10)))}")
    }
}
