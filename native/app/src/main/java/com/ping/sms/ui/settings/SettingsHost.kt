package com.ping.sms.ui.settings

import androidx.compose.animation.core.tween
import android.Manifest
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ping.sms.AppGraph
import com.ping.sms.BuildConfig
import com.ping.sms.data.db.PictureKind
import com.ping.sms.data.settings.PingFlags
import com.ping.sms.data.settings.PingSettings
import com.ping.sms.data.sms.NOT_AVAILABLE_IN_TEST_BUILD_MESSAGE
import com.ping.sms.theme.PingMotion
import com.ping.sms.theme.PingTheme
import com.ping.sms.ui.components.Shadows
import com.ping.sms.ui.components.cssShadow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

/** The package of the user's Paddhu Pusthakam. One constant on purpose (master prompt A1b). */
internal const val PADDHU_PACKAGE = com.ping.sms.platform.PaddhuShare.PACKAGE

/**
 * Settings as a panel: from the bottom on a phone (standard spring), a centred dialog from 768 dp (`SettingsModal.tsx` line 215-226:
 * `max-w-2xl`, `h-[90vh]`, `rounded-3xl`). Builds [SettingsUiState] from the stores; the screen itself is stateless.
 * Wired now: every preference, theme, spam reset, unblock, permissions, sync, date-range count, backup and restore (Phase 4c), clean OTPs and
 * set-as-default (4). Waiting for a later phase (its toast says so): sending the date range to Paddhu (6).
 */
@Composable
fun SettingsHost(
    graph: AppGraph,
    visible: Boolean,
    profilePhoto: ImageBitmap?,
    onClose: () -> Unit,
    onPrivacy: () -> Unit,
    onLogs: () -> Unit,
    onCredits: () -> Unit,
    onPhotoEdit: () -> Unit,
    onPhotoChoose: () -> Unit,
    onSetupGuide: () -> Unit = {},
) {
    val progress = remember { Animatable(0f) }
    var mounted by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) { mounted = true; progress.animateTo(1f, tween(PingMotion.StandardMs, easing = PingMotion.House)) }
        else if (mounted) { progress.animateTo(0f, tween(PingMotion.StandardMs, easing = PingMotion.House)); mounted = false }
    }
    if (!mounted) return

    val c = PingTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by graph.settings.settings.collectAsState(PingSettings())
    val flags by graph.settings.flags.collectAsState(PingFlags())
    val learned by graph.db.spam().observeLearnedCount().collectAsState(0)
    val pending by graph.db.outbox().observePendingCount().collectAsState(0)
    val conversations by graph.db.conversations().observeAll().collectAsState(emptyList())
    val syncing by graph.sync.syncing.collectAsState()
    val syncingContacts by graph.sync.syncingContacts.collectAsState()

    var toast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(toast) { if (toast != null) { delay(4500); toast = null } }

    // permissions are read again whenever the app comes back (the user may have changed them in Android's settings)
    var permTick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) permTick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    fun has(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
    val permSms = permTick.let { if (BuildConfig.READ_ONLY) has(Manifest.permission.READ_SMS) else has(Manifest.permission.READ_SMS) && has(Manifest.permission.SEND_SMS) }
    val permContacts = permTick.let { has(Manifest.permission.READ_CONTACTS) }
    val permNotifications = permTick.let { NotificationManagerCompat.from(ctx).areNotificationsEnabled() }

    val askAll = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permTick++; toast = "Permissions refreshed"; graph.sync.start()
    }
    val askDefault = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        permTick++; if (graph.isDefaultSmsApp()) toast = "Ping is now your default SMS app!"
    }
    // Backup & restore (a file the user chooses): the phone's messages are streamed, never held in memory
    var backupBusy by remember { mutableStateOf(false) }
    var pendingSection by remember { mutableStateOf<String?>(null) }
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val section = pendingSection
        if (uri == null) { backupBusy = false; toast = com.ping.sms.data.backup.BackupFormat.CANCELLED; return@rememberLauncherForActivityResult }
        scope.launch {
            toast = try {
                val includeSms = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
                val r = withContext(Dispatchers.IO) {
                    ctx.contentResolver.openOutputStream(uri, "wt")!!.use { out -> com.ping.sms.data.backup.BackupWriter(graph.db, ctx.contentResolver).write(out, section, includeSms) }
                }
                com.ping.sms.data.backup.BackupFormat.savedMessage(r.shown, section)
            } catch (e: Throwable) { com.ping.sms.platform.AppLog.log("backup: FAILED ${e.message}", "ERROR"); "Backup failed: ${e.message ?: "unknown error"}" }
            backupBusy = false
        }
    }
    val pickBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) { backupBusy = false; toast = com.ping.sms.data.backup.BackupFormat.NO_FILE; return@rememberLauncherForActivityResult }
        scope.launch {
            toast = try {
                val size = ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)?.use { if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else -1L } ?: -1L
                if (size > com.ping.sms.data.backup.BackupFormat.MAX_BYTES) "Restore failed: ${com.ping.sms.data.backup.BackupFormat.TOO_LARGE}"
                else withContext(Dispatchers.IO) {
                    ctx.contentResolver.openInputStream(uri)!!.use { input ->
                        com.ping.sms.data.backup.BackupRestorer(graph.db, graph.writer, graph::isDefaultSmsApp).restore(input) { graph.sync.syncNow() }.message
                    }
                }
            } catch (e: Throwable) { com.ping.sms.platform.AppLog.log("restore: FAILED ${e.message}", "ERROR"); "Restore failed: ${e.message ?: "unknown error"}" }
            backupBusy = false
        }
    }
    fun startBackup(section: String?) {
        backupBusy = true; pendingSection = section
        toast = com.ping.sms.data.backup.BackupFormat.PREPARING
        saveBackup.launch(com.ping.sms.data.backup.BackupFormat.fileName(section, LocalDate.now().toString()))
    }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permTick++; toast = if (granted) "System notification permission granted!" else "Permission dismissed."
    }

    // Send to Paddhu Pusthakam: date range (local days)
    val today = remember { LocalDate.now() }
    var from by remember { mutableStateOf(SettingsRules.defaultFrom(today)) }
    var to by remember { mutableStateOf(today) }
    val zone = remember { ZoneId.systemDefault() }
    val range = SettingsRules.range(from, to, zone)
    val paddhuCount by produceState(0, range.fromMs, range.toMs, conversations) {
        value = if (!range.valid) 0 else withContext(Dispatchers.IO) { com.ping.sms.platform.PaddhuRange.items(graph.db.messages().paddhuRangeRows(range.fromMs, range.toMs)).size } // the same list the file is built from
    }
    val paddhuInstalled = remember(permTick) { runCatching { ctx.packageManager.getPackageInfo(PADDHU_PACKAGE, 0); true }.getOrDefault(false) }

    val blocked = remember(conversations) { conversations.filter { it.isBlocked }.map { BlockedItem(it.id, it.displayName, it.address) } }
    val counts = remember(conversations) { conversations.groupingBy { it.category }.eachCount() }

    val state = SettingsUiState(
        settings = settings, resolvedDark = c.isDark,
        isDefaultSms = graph.isDefaultSmsApp(), currentDefaultPackage = Telephony.Sms.getDefaultSmsPackage(ctx),
        permSms = permSms, permContacts = permContacts, permNotifications = permNotifications,
        syncing = syncing || syncingContacts, profilePhoto = profilePhoto, learnedCount = learned, blocked = blocked, backupCounts = counts,
        paddhu = SettingsRules.PaddhuStatus(paddhuInstalled, flags.paddhuLastSentAt, pending, flags.paddhuLastError),
        paddhuFrom = from, paddhuTo = to, paddhuCount = paddhuCount, busy = backupBusy,
        versionName = BuildConfig.VERSION_NAME, versionCode = BuildConfig.VERSION_CODE, toast = toast,
    )
    val later = { phase: String -> toast = if (BuildConfig.READ_ONLY) NOT_AVAILABLE_IN_TEST_BUILD_MESSAGE else "This arrives in $phase" }
    val cb = run {
        SettingsCallbacks(
            onBack = onClose,
            onUpdate = { change ->
                scope.launch {
                    val before = graph.settings.current().fetchBusinessLogos
                    graph.settings.update(change)
                    if (!before && graph.settings.current().fetchBusinessLogos) graph.logos.retryOnline() // switched on: look again
                }
            },
            onNameChange = { name -> scope.launch { graph.settings.update { it.copy(profileName = name) } } },
            onPhotoEdit = onPhotoEdit, onPhotoChoose = onPhotoChoose,
            onPhotoRemove = {
                scope.launch {
                    graph.db.pictures().delete(PictureKind.PROFILE, PictureKind.PROFILE_KEY)
                    graph.db.pictures().delete(PictureKind.PROFILE_SOURCE, PictureKind.PROFILE_KEY)
                    graph.photos.invalidate()
                    toast = "Profile picture removed"
                }
            },
            onSetDefault = {
                if (BuildConfig.READ_ONLY) toast = NOT_AVAILABLE_IN_TEST_BUILD_MESSAGE
                else com.ping.sms.platform.DefaultSmsRole.requestIntent(ctx)?.let { askDefault.launch(it) }
            },
            onSetupGuide = onSetupGuide,
            onRequestPermissions = {
                val list = buildList {
                    add(Manifest.permission.READ_SMS); add(Manifest.permission.READ_CONTACTS); add(Manifest.permission.POST_NOTIFICATIONS)
                    if (!BuildConfig.READ_ONLY) add(Manifest.permission.SEND_SMS)
                }
                askAll.launch(list.toTypedArray())
            },
            onSyncAll = { graph.sync.start(); toast = "Syncing device SMS and contacts" },
            onSyncContacts = { scope.launch { graph.sync.syncContacts(); toast = "Synced phone contacts" } },
            onRequestNotifications = { if (!permNotifications) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) },
            onCleanOtps = {
                if (BuildConfig.READ_ONLY) toast = NOT_AVAILABLE_IN_TEST_BUILD_MESSAGE
                else scope.launch { toast = com.ping.sms.platform.ReceiveRules.cleanedMessage(graph.otpCleaner.clean()) }
            },
            onClearLogos = { graph.logos.clearCache(); toast = "Logo cache cleared" },
            onResetLearned = { scope.launch { graph.db.spam().resetLearned(); toast = "Learned spam rules reset" } },
            onUnblock = { id -> scope.launch { graph.actions.toggleBlock(id) } },
            onBackup = { startBackup(null) },
            onRestore = {
                if (BuildConfig.READ_ONLY) toast = NOT_AVAILABLE_IN_TEST_BUILD_MESSAGE // restoring writes to the phone's messages (A1b)
                else { backupBusy = true; pickBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
            },
            onBackupSection = { id -> startBackup(id) },
            onPaddhuFrom = { from = it }, onPaddhuTo = { to = it },
            onPaddhuQuick = { k -> SettingsRules.quickRange(k, LocalDate.now()).let { (f, t) -> from = f; to = t } },
            onSendToPaddhu = {
                scope.launch { toast = com.ping.sms.platform.PaddhuRange.send(ctx, graph, range.fromMs, range.toMs).message }
            },
            onPrivacy = onPrivacy, onLogs = onLogs, onCredits = onCredits,
        )
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 768.dp
        // backdrop `bg-black/40`, fades with the panel
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }.background(Color.Black.copy(alpha = 0.40f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        )
        if (wide) {
            val shape = RoundedCornerShape(24.dp)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.graphicsLayer {
                        val p = progress.value
                        alpha = p.coerceIn(0f, 1f); translationY = 56.dp.toPx() * (1f - p); scaleX = 0.97f + 0.03f * p; scaleY = 0.97f + 0.03f * p
                    }.widthIn(max = 672.dp).fillMaxHeight(0.9f).cssShadow(shape, Shadows.X2l).clip(shape).background(c.screen).border(1.dp, c.cardLine, shape)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
                ) { SettingsScreen(state, cb) }
            }
        } else {
            Box(
                Modifier.fillMaxSize().graphicsLayer { alpha = progress.value.coerceIn(0f, 1f); translationY = PingMotion.PageRiseDp.dp.toPx() * (1f - progress.value) }.background(c.screen)
                    .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars)),
            ) { SettingsScreen(state, cb) }
        }
    }
}
