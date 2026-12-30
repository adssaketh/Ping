package com.ping.sms

import android.app.Application
import android.content.Context
import android.provider.Telephony
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import com.ping.sms.data.db.PingDatabase
import com.ping.sms.data.migration.AndroidLegacyStorage
import com.ping.sms.data.migration.LegacyImporter
import com.ping.sms.data.migration.MigrationOutcome
import com.ping.sms.data.settings.SettingsStore
import kotlinx.coroutines.sync.withLock
import com.ping.sms.data.sms.ContactRepository
import com.ping.sms.data.sms.ConversationActions
import com.ping.sms.data.sms.InboxStore
import com.ping.sms.data.sms.InstrumentStore
import com.ping.sms.data.sms.MessageSender
import com.ping.sms.data.sms.ReadOnlySender
import com.ping.sms.data.sms.PhoneContactsSource
import com.ping.sms.data.sms.PhotoRepository
import com.ping.sms.data.sms.SyncController
import com.ping.sms.data.sms.ProviderSmsWriter
import com.ping.sms.data.sms.ReadOnlySmsWriter
import com.ping.sms.data.sms.SmsRepository
import com.ping.sms.data.sms.SmsWriter
import com.ping.sms.data.sms.TelephonySmsSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Hand-wired dependencies (no framework: fewer moving parts, fastest cold start). Everything is created lazily. */
class AppGraph(private val app: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val db: PingDatabase by lazy { PingDatabase.open(app) }
    val settings: SettingsStore by lazy {
        SettingsStore(PreferenceDataStoreFactory.create(scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)) { app.preferencesDataStoreFile("ping_settings") })
    }

    fun isDefaultSmsApp(): Boolean = com.ping.sms.platform.DefaultSmsRole.isDefault(app)

    /** `dev` is read-only (master prompt A1b): its writer changes nothing on the phone. */
    val writer: SmsWriter by lazy { if (BuildConfig.READ_ONLY) ReadOnlySmsWriter() else ProviderSmsWriter(app, ::isDefaultSmsApp) }

    val smsSource by lazy { TelephonySmsSource(app) }
    val contacts: ContactRepository by lazy { ContactRepository(db, PhoneContactsSource(app)) }
    val sms: SmsRepository by lazy { SmsRepository(db, smsSource, writer, contacts) }
    /** The "Undo" banner after a delete. */
    val undo: com.ping.sms.data.sms.UndoHub by lazy { com.ping.sms.data.sms.UndoHub(db, sms, scope) }

    val photos: PhotoRepository by lazy { PhotoRepository(db) }
    /** Business logos: bundled pack, then Logo.dev / Google when "Fetch business logos" is on (master prompt A6). */
    val logos: com.ping.sms.data.logo.LogoRepository by lazy {
        com.ping.sms.data.logo.LogoRepository(
            pack = com.ping.sms.data.logo.AssetLogoPack(app.assets), cacheRoot = app.cacheDir, token = BuildConfig.LOGO_DEV_KEY,
            onlineAllowed = { settings.current().fetchBusinessLogos },
        )
    }
    /** On-device spam protection (model, verdicts, learned words). Created before the inbox, which asks it who is spam. */
    val spam: com.ping.sms.data.spam.SpamEngine by lazy { com.ping.sms.data.spam.SpamEngine(db, settings, com.ping.sms.data.spam.AndroidSpamModelSource(app)) }
    val inbox: InboxStore by lazy { InboxStore(db, scope, spam) }
    val sync: SyncController by lazy { SyncController(app, this, scope) }
    val instruments: InstrumentStore by lazy {
        // the user's private account names (a git-ignored asset); missing file = empty table
        com.ping.sms.domain.KnownAccountsData.install(runCatching { app.assets.open(com.ping.sms.domain.KnownAccountsData.ASSET_NAME).use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull())
        InstrumentStore(db, scope)
    }
    val actions: ConversationActions by lazy { ConversationActions(db, photos) }
    /** The in-app heads-up banner: Phase 4's receive path calls `banner.show(...)` while the app is open. */
    val banner = com.ping.sms.ui.banner.BannerState()
    /** Phase 6a: the Room outbox of the automatic hand-over to Paddhu Pusthakam and what triggers it (A5.2 item 3). */
    val paddhuOutbox: com.ping.sms.platform.PaddhuOutbox by lazy { com.ping.sms.platform.PaddhuOutbox(db, settings) }
    val paddhuAutoSend: com.ping.sms.platform.PaddhuAutoSend by lazy { com.ping.sms.platform.PaddhuAutoSend(this, app) }
    val otpCleaner by lazy { com.ping.sms.platform.OtpCleaner(this) }
    val sender: MessageSender by lazy { if (BuildConfig.READ_ONLY) ReadOnlySender() else com.ping.sms.platform.PlatformMessageSender(app, db, { if (settings.current().soundEnabled) com.ping.sms.platform.Chime().playSent() }, deliveryReports = { settings.current().smsDeliveryReports }) }

    /** The old app's data lives under package com.ping.sms only: the `dev` build (other package) has nothing to import. */
    val oldAppPackage = "com.ping.sms"
    private val migrationLock = kotlinx.coroutines.sync.Mutex()
    /** One run at a time (AppRoot decides whether to show the setup from it, SyncController runs it again): the second call finds it done. */
    suspend fun migrateOldAppData(): MigrationOutcome = migrationLock.withLock {
        if (app.packageName != oldAppPackage) MigrationOutcome.NothingToMigrate
        else LegacyImporter(db, settings, AndroidLegacyStorage(app)).runIfNeeded()
    }
}

class PingApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        com.ping.sms.platform.AppLog.start(this)
        // Phase 4c: keeps the background alarm for scheduled texts in step with the database (prod only)
        com.ping.sms.platform.ScheduleAlarm.start(this, graph, graph.scope)
        // Phase 6a: switch on = deliver now and every 6 h; it also runs after a boot (BootReceiver starts the app) (prod only)
        graph.paddhuAutoSend.watchSwitch(graph.scope)
    }

    val graph: AppGraph by lazy { AppGraph(this) }
}

val Context.graph: AppGraph get() = (applicationContext as PingApplication).graph
