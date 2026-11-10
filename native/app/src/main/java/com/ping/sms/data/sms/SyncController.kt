package com.ping.sms.data.sms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.ping.sms.AppGraph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Keeps Ping's mirror up to date and tells the screens what is going on (the sync parts of SMSContext.tsx): the first read after
 * launch (contacts, then the newest 200 messages), the years loaded earlier a few seconds later, live changes while the app is open,
 * and "Show more" (one older year at a time).
 */
class SyncController(private val app: Context, private val graph: AppGraph, private val scope: CoroutineScope) {
    private val mutex = Mutex()
    private var liveJob: kotlinx.coroutines.Job? = null
    private var migrated = false

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing

    private val _loadingYear = MutableStateFlow<Int?>(null)
    val loadingYear: StateFlow<Int?> = _loadingYear

    /** The last read came back full, so the phone probably holds older messages. */
    private val _olderAvailable = MutableStateFlow(false)
    val olderAvailable: StateFlow<Boolean> = _olderAvailable

    private val _yearCounts = MutableStateFlow<List<YearCount>?>(null)
    val yearCounts: StateFlow<List<YearCount>?> = _yearCounts

    private val _loadingYearCounts = MutableStateFlow(false)
    val loadingYearCounts: StateFlow<Boolean> = _loadingYearCounts

    /** `fetchYearCounts`: counts the messages per year on the phone (the sheet shows skeleton rows until the first answer). */
    fun refreshYearCounts() {
        if (!canReadSms() || _loadingYearCounts.value) return
        scope.launch {
            _loadingYearCounts.value = true
            try { _yearCounts.value = graph.sms.years() } catch (e: Exception) { _lastError.value = "years: ${e.message}" } finally { _loadingYearCounts.value = false }
        }
    }

    /** Years the user already loaded with "Show more". */
    val loadedYears: Flow<List<Int>> get() = graph.db.loadedYears().observeYears()

    /** Last error text, for the Logs screen later. */
    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError

    fun canReadSms() = granted(Manifest.permission.READ_SMS)
    fun canReadContacts() = granted(Manifest.permission.READ_CONTACTS)
    private fun granted(p: String) = ContextCompat.checkSelfPermission(app, p) == PackageManager.PERMISSION_GRANTED

    /** Safe to call again (after a permission was granted, when the app returns): it reads once more and starts watching. */
    fun start() {
        scope.launch {
            mutex.withLock {
                if (!migrated) { migrated = true; runCatching { graph.migrateOldAppData() }.onFailure { _lastError.value = "migration: ${it.message}" } }
                if (!canReadSms()) return@withLock
                _syncing.value = true
                try { readEverything() } catch (e: Exception) { _lastError.value = "sync: ${e.message}" } finally { _syncing.value = false }
            }
            if (canReadSms()) {
                if (liveJob == null) liveJob = scope.launch {
                    graph.sms.liveChanges().collect { mutex.withLock { runCatching { graph.sms.syncLatest() }.onFailure { _lastError.value = "live: ${it.message}" } } }
                }
                delay(3000) // like before: earlier years return a few seconds after the inbox is up
                mutex.withLock { runCatching { graph.sms.reloadSavedYears() }.onFailure { _lastError.value = "years: ${it.message}" } }
            }
        }
    }

    /** A text just arrived (receive path): read the newest messages once so Ping's database is current before the user opens it. */
    suspend fun syncNow() {
        if (!canReadSms()) return
        mutex.withLock { graph.sms.syncLatest() }
    }

    private suspend fun readEverything() {
        var contactsChanged = false
        if (canReadContacts()) {
            val c = runCatching { graph.contacts.sync() }.getOrNull()
            contactsChanged = c?.changed == true
            if (contactsChanged) graph.photos.invalidate()
        }
        val out = graph.sms.syncLatest()
        _olderAvailable.value = out.olderAvailable
        if (contactsChanged) graph.sms.refreshAfterContactsChanged()
        _yearCounts.value = graph.sms.years()
    }

    private val _syncingContacts = MutableStateFlow(false)
    /** "Sync Contacts" is running (the button shows "Syncing..." and spins). */
    val syncingContacts: StateFlow<Boolean> = _syncingContacts

    /** Reads the phone's contacts again and refreshes names everywhere when something changed (`syncDeviceContacts`). */
    suspend fun syncContacts() {
        if (!canReadContacts() || _syncingContacts.value) return
        _syncingContacts.value = true
        try {
            mutex.withLock {
                val c = runCatching { graph.contacts.sync() }.onFailure { _lastError.value = "contacts: ${it.message}" }.getOrNull()
                if (c?.changed == true) { graph.photos.invalidate(); graph.sms.refreshAfterContactsChanged() }
            }
        } finally { _syncingContacts.value = false }
    }

    /** "Show more": loads one older year. */
    fun loadYear(year: Int) {
        if (_loadingYear.value != null) return
        scope.launch {
            _loadingYear.value = year
            try { mutex.withLock { graph.sms.loadYear(year) } } catch (e: Exception) { _lastError.value = "year $year: ${e.message}" } finally { _loadingYear.value = null }
        }
    }
}
