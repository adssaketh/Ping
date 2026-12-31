package com.ping.sms.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Choice settings keep the exact strings the old app stored, so migrated values need no mapping. */
enum class ThemeMode(val key: String) { SYSTEM("system"), LIGHT("light"), DARK("dark") }
enum class EdgeEffect(val key: String) { OFF("off"), FADE("fade"), BLUR("blur") }
enum class EdgeBlurLevel(val key: String) { OFF("off"), LIGHT("light"), MEDIUM("medium"), STRONG("strong") }
enum class EdgeFade(val key: String) { SHORT("short"), MEDIUM("medium"), TALL("tall") }
enum class BarStyle(val key: String) { SOLID("solid"), GLASS("glass") }
enum class GlassBlur(val key: String) { SOFT("soft"), MEDIUM("medium"), STRONG("strong") }
enum class SpamSensitivity(val key: String) { RELAXED("relaxed"), BALANCED("balanced"), STRICT("strict") }

enum class HapticLevel(val key: String) { OFF("off"), LIGHT("light"), NORMAL("normal"), STRONG("strong") }

private inline fun <reified E : Enum<E>> enumByKey(key: String?, default: E, keyOf: (E) -> String): E =
    enumValues<E>().firstOrNull { keyOf(it) == key } ?: default

/**
 * Ping's settings (`SmsAppSettings` in src/types.ts, defaults from DEFAULT_SETTINGS in SMSContext.tsx). Left out on purpose:
 * profilePhoto / profilePhotoSource (pictures table), loadedYears (loaded_year table), spamAllow / spamBlock / spamLearned
 * (spam tables): they are lists or blobs, not preferences.
 */
data class PingSettings(
    val showOtpInNotifications: Boolean = true,
    val headsUpBannerEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val vibrateEnabled: Boolean = true,
    val autoDeleteOtps24h: Boolean = false,
    val smsDeliveryReports: Boolean = true,
    val characterCounterEnabled: Boolean = true,
    val groupSmsIndividual: Boolean = true,
    val profileName: String = "",
    val edgeEffect: EdgeEffect = EdgeEffect.FADE,
    val edgeBlurLevel: EdgeBlurLevel = EdgeBlurLevel.MEDIUM,
    val edgeFade: EdgeFade = EdgeFade.MEDIUM,
    val barStyle: BarStyle = BarStyle.SOLID,
    val glassOpacity: Int = 62,
    val glassBlur: GlassBlur = GlassBlur.STRONG,
    val glassBorder: Boolean = true,
    val spamProtectionEnabled: Boolean = true,
    val spamSensitivity: SpamSensitivity = SpamSensitivity.BALANCED,
    val emergencyAlerts: Boolean = true,
    val paddhuAutoSend: Boolean = false,
    val tappableLinks: Boolean = true,
    val privacyAcceptedVersion: String? = null,
    val showCategoriesTabs: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Look up business logos online (only the brand's website name is sent). Bundled logos show either way. */
    val fetchBusinessLogos: Boolean = true,
    /** A sideways swipe on a message runs a row action instead of changing tab. */
    val rowSwipeActions: Boolean = false,
    val haptics: HapticLevel = HapticLevel.NORMAL,
)

/** Small flags and the state of the Paddhu automatic hand-over (old `ping_setup_done_v1`, `ping_restricted_ack_v1`, `ping_paddhu`, `ping_setup`). */
data class PingFlags(
    val setupDone: Boolean = false,
    val restrictedAck: Boolean = false,
    /** Android permission groups the app already asked for ("sms", "contacts", "notifications"): tells "not asked yet" from "blocked" */
    val askedGroups: Set<String> = emptySet(),
    val paddhuLastSentAt: Long = 0L,
    val paddhuLastError: String = "",
)

object SettingsKeys {
    val rowSwipeActions = booleanPreferencesKey("rowSwipeActions")
    val haptics = stringPreferencesKey("haptics")
    val showOtpInNotifications = booleanPreferencesKey("showOtpInNotifications")
    val headsUpBannerEnabled = booleanPreferencesKey("headsUpBannerEnabled")
    val soundEnabled = booleanPreferencesKey("soundEnabled")
    val vibrateEnabled = booleanPreferencesKey("vibrateEnabled")
    val autoDeleteOtps24h = booleanPreferencesKey("autoDeleteOtps24h")
    val smsDeliveryReports = booleanPreferencesKey("smsDeliveryReports")
    val characterCounterEnabled = booleanPreferencesKey("characterCounterEnabled")
    val groupSmsIndividual = booleanPreferencesKey("groupSmsIndividual")
    val profileName = stringPreferencesKey("profileName")
    val edgeEffect = stringPreferencesKey("edgeEffect")
    val edgeBlurLevel = stringPreferencesKey("edgeBlurLevel")
    val edgeFade = stringPreferencesKey("edgeFade")
    val barStyle = stringPreferencesKey("barStyle")
    val glassOpacity = intPreferencesKey("glassOpacity")
    val glassBlur = stringPreferencesKey("glassBlur")
    val glassBorder = booleanPreferencesKey("glassBorder")
    val spamProtectionEnabled = booleanPreferencesKey("spamProtectionEnabled")
    val spamSensitivity = stringPreferencesKey("spamSensitivity")
    val emergencyAlerts = booleanPreferencesKey("emergencyAlerts")
    val paddhuAutoSend = booleanPreferencesKey("paddhuAutoSend")
    val tappableLinks = booleanPreferencesKey("tappableLinks")
    val privacyAcceptedVersion = stringPreferencesKey("privacyAcceptedVersion")
    val showCategoriesTabs = booleanPreferencesKey("showCategoriesTabs")
    val themeMode = stringPreferencesKey("themeMode")
    val fetchBusinessLogos = booleanPreferencesKey("fetchBusinessLogos")

    val setupDone = booleanPreferencesKey("flag.setupDone")
    val restrictedAck = booleanPreferencesKey("flag.restrictedAck")
    val askedSms = booleanPreferencesKey("flag.asked.sms")
    val askedContacts = booleanPreferencesKey("flag.asked.contacts")
    val askedNotifications = booleanPreferencesKey("flag.asked.notifications")
    val paddhuLastSentAt = longPreferencesKey("paddhu.lastSentAt")
    val paddhuLastError = stringPreferencesKey("paddhu.lastError")

    /** Set once the data of the old (web) app has been imported and verified. */
    val legacyMigrationDone = booleanPreferencesKey("migration.legacy.done")
    val legacyMigrationReport = stringPreferencesKey("migration.legacy.report")
}

/** Reads and writes settings in a Preferences DataStore. Writes are atomic and never block the UI thread. */
class SettingsStore(private val store: DataStore<Preferences>) {
    val settings: Flow<PingSettings> = store.data.map { it.toSettings() }
    val flags: Flow<PingFlags> = store.data.map { it.toFlags() }

    suspend fun current(): PingSettings = settings.first()
    suspend fun currentFlags(): PingFlags = flags.first()

    suspend fun update(change: (PingSettings) -> PingSettings) {
        store.edit { prefs -> prefs.writeSettings(change(prefs.toSettings())) }
    }

    suspend fun updateFlags(change: (PingFlags) -> PingFlags) {
        store.edit { prefs -> prefs.writeFlags(change(prefs.toFlags())) }
    }

    suspend fun migrationDone(): Boolean = store.data.first()[SettingsKeys.legacyMigrationDone] == true
    suspend fun migrationReport(): String? = store.data.first()[SettingsKeys.legacyMigrationReport]
    suspend fun markMigrated(report: String) {
        store.edit { it[SettingsKeys.legacyMigrationDone] = true; it[SettingsKeys.legacyMigrationReport] = report }
    }

    /** Used by the importer: writes settings and flags in ONE atomic edit. */
    suspend fun import(settings: PingSettings, flags: PingFlags) {
        store.edit { it.writeSettings(settings); it.writeFlags(flags) }
    }

    private fun Preferences.toSettings(): PingSettings {
        val d = PingSettings()
        return PingSettings(
            showOtpInNotifications = this[SettingsKeys.showOtpInNotifications] ?: d.showOtpInNotifications,
            headsUpBannerEnabled = this[SettingsKeys.headsUpBannerEnabled] ?: d.headsUpBannerEnabled,
            soundEnabled = this[SettingsKeys.soundEnabled] ?: d.soundEnabled,
            vibrateEnabled = this[SettingsKeys.vibrateEnabled] ?: d.vibrateEnabled,
            autoDeleteOtps24h = this[SettingsKeys.autoDeleteOtps24h] ?: d.autoDeleteOtps24h,
            smsDeliveryReports = this[SettingsKeys.smsDeliveryReports] ?: d.smsDeliveryReports,
            characterCounterEnabled = this[SettingsKeys.characterCounterEnabled] ?: d.characterCounterEnabled,
            groupSmsIndividual = this[SettingsKeys.groupSmsIndividual] ?: d.groupSmsIndividual,
            profileName = this[SettingsKeys.profileName] ?: d.profileName,
            edgeEffect = enumByKey(this[SettingsKeys.edgeEffect], d.edgeEffect) { it.key },
            edgeBlurLevel = enumByKey(this[SettingsKeys.edgeBlurLevel], d.edgeBlurLevel) { it.key },
            edgeFade = enumByKey(this[SettingsKeys.edgeFade], d.edgeFade) { it.key },
            barStyle = enumByKey(this[SettingsKeys.barStyle], d.barStyle) { it.key },
            glassOpacity = this[SettingsKeys.glassOpacity] ?: d.glassOpacity,
            glassBlur = enumByKey(this[SettingsKeys.glassBlur], d.glassBlur) { it.key },
            glassBorder = this[SettingsKeys.glassBorder] ?: d.glassBorder,
            spamProtectionEnabled = this[SettingsKeys.spamProtectionEnabled] ?: d.spamProtectionEnabled,
            spamSensitivity = enumByKey(this[SettingsKeys.spamSensitivity], d.spamSensitivity) { it.key },
            emergencyAlerts = this[SettingsKeys.emergencyAlerts] ?: d.emergencyAlerts,
            paddhuAutoSend = this[SettingsKeys.paddhuAutoSend] ?: d.paddhuAutoSend,
            tappableLinks = this[SettingsKeys.tappableLinks] ?: d.tappableLinks,
            privacyAcceptedVersion = this[SettingsKeys.privacyAcceptedVersion],
            showCategoriesTabs = this[SettingsKeys.showCategoriesTabs] ?: d.showCategoriesTabs,
            themeMode = enumByKey(this[SettingsKeys.themeMode], d.themeMode) { it.key },
            fetchBusinessLogos = this[SettingsKeys.fetchBusinessLogos] ?: d.fetchBusinessLogos,
            rowSwipeActions = this[SettingsKeys.rowSwipeActions] ?: d.rowSwipeActions,
            haptics = enumByKey(this[SettingsKeys.haptics], d.haptics) { it.key },
        )
    }

    private fun MutablePreferences.writeSettings(s: PingSettings) {
        this[SettingsKeys.showOtpInNotifications] = s.showOtpInNotifications
        this[SettingsKeys.headsUpBannerEnabled] = s.headsUpBannerEnabled
        this[SettingsKeys.soundEnabled] = s.soundEnabled
        this[SettingsKeys.vibrateEnabled] = s.vibrateEnabled
        this[SettingsKeys.autoDeleteOtps24h] = s.autoDeleteOtps24h
        this[SettingsKeys.smsDeliveryReports] = s.smsDeliveryReports
        this[SettingsKeys.characterCounterEnabled] = s.characterCounterEnabled
        this[SettingsKeys.groupSmsIndividual] = s.groupSmsIndividual
        this[SettingsKeys.profileName] = s.profileName
        this[SettingsKeys.edgeEffect] = s.edgeEffect.key
        this[SettingsKeys.edgeBlurLevel] = s.edgeBlurLevel.key
        this[SettingsKeys.edgeFade] = s.edgeFade.key
        this[SettingsKeys.barStyle] = s.barStyle.key
        this[SettingsKeys.glassOpacity] = s.glassOpacity
        this[SettingsKeys.glassBlur] = s.glassBlur.key
        this[SettingsKeys.glassBorder] = s.glassBorder
        this[SettingsKeys.spamProtectionEnabled] = s.spamProtectionEnabled
        this[SettingsKeys.spamSensitivity] = s.spamSensitivity.key
        this[SettingsKeys.emergencyAlerts] = s.emergencyAlerts
        this[SettingsKeys.paddhuAutoSend] = s.paddhuAutoSend
        this[SettingsKeys.tappableLinks] = s.tappableLinks
        if (s.privacyAcceptedVersion != null) this[SettingsKeys.privacyAcceptedVersion] = s.privacyAcceptedVersion
        else remove(SettingsKeys.privacyAcceptedVersion)
        this[SettingsKeys.showCategoriesTabs] = s.showCategoriesTabs
        this[SettingsKeys.themeMode] = s.themeMode.key
        this[SettingsKeys.fetchBusinessLogos] = s.fetchBusinessLogos
        this[SettingsKeys.rowSwipeActions] = s.rowSwipeActions
        this[SettingsKeys.haptics] = s.haptics.key
    }

    private fun Preferences.toFlags(): PingFlags {
        val p = this
        return PingFlags(
            setupDone = p[SettingsKeys.setupDone] ?: false,
            restrictedAck = p[SettingsKeys.restrictedAck] ?: false,
            askedGroups = buildSet {
                if (p[SettingsKeys.askedSms] == true) add("sms")
                if (p[SettingsKeys.askedContacts] == true) add("contacts")
                if (p[SettingsKeys.askedNotifications] == true) add("notifications")
            },
            paddhuLastSentAt = p[SettingsKeys.paddhuLastSentAt] ?: 0L,
            paddhuLastError = p[SettingsKeys.paddhuLastError] ?: "",
        )
    }

    private fun MutablePreferences.writeFlags(f: PingFlags) {
        this[SettingsKeys.setupDone] = f.setupDone
        this[SettingsKeys.restrictedAck] = f.restrictedAck
        this[SettingsKeys.askedSms] = "sms" in f.askedGroups
        this[SettingsKeys.askedContacts] = "contacts" in f.askedGroups
        this[SettingsKeys.askedNotifications] = "notifications" in f.askedGroups
        this[SettingsKeys.paddhuLastSentAt] = f.paddhuLastSentAt
        this[SettingsKeys.paddhuLastError] = f.paddhuLastError
    }
}
