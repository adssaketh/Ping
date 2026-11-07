package com.ping.sms.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.ping.sms.data.db.PingDatabase
import com.ping.sms.data.settings.SettingsStore
import com.ping.sms.data.sms.ContactPhoto
import com.ping.sms.data.sms.ContactsSource
import com.ping.sms.data.sms.RawContact
import com.ping.sms.data.sms.RawSms
import com.ping.sms.data.sms.SmsSource
import com.ping.sms.data.sms.SmsWriter
import com.ping.sms.data.sms.RestoreResult
import com.ping.sms.data.sms.RestoreSms
import com.ping.sms.data.sms.WriteResult
import com.ping.sms.data.sms.YearCount
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import java.io.File
import java.time.ZoneId

fun newDb(): PingDatabase =
    Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), PingDatabase::class.java)
        .allowMainThreadQueries().build()

fun newSettings(): SettingsStore {
    val file = File.createTempFile("ping-settings", ".preferences_pb").also { it.delete(); it.deleteOnExit() }
    return SettingsStore(PreferenceDataStoreFactory.create(scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)) { file })
}

/** A phone's SMS store in memory: same `read` rules as the provider query (newest first, `after <= date < before`, limit). */
class FakeSmsSource(var all: List<RawSms> = emptyList(), private val zone: ZoneId = ZoneId.of("UTC")) : SmsSource {
    val changed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    var reads = 0
    override fun read(limit: Int, after: Long, before: Long): List<RawSms> {
        reads++
        return all.filter { (after <= 0 || it.date >= after) && (before <= 0 || it.date < before) }.sortedByDescending { it.date }.take(limit)
    }
    override fun years(): List<YearCount> =
        all.groupingBy { java.time.Instant.ofEpochMilli(it.date).atZone(zone).year }.eachCount().map { YearCount(it.key, it.value) }.sortedByDescending { it.year }
    override fun changes(): Flow<Unit> = changed
}

class FakeContactsSource(var contacts: List<RawContact> = emptyList(), var photos: Map<String, ByteArray> = emptyMap()) : ContactsSource {
    var photoReads = 0
    override fun read() = contacts
    override fun readPhotos(ids: List<String>, size: Int): List<ContactPhoto> { photoReads += ids.size; return ids.mapNotNull { id -> photos[id]?.let { ContactPhoto(id, it) } } }
}

class RecordingWriter(var result: WriteResult = WriteResult.Done()) : SmsWriter {
    val markRead = ArrayList<String>(); val deleted = ArrayList<String>()
    override fun markThreadRead(address: String): WriteResult { markRead.add(address); return result }
    override fun delete(smsId: String): WriteResult { deleted.add(smsId); return result }
    override fun restore(messages: List<RestoreSms>) = RestoreResult(messages.size, 0, result)
}

fun sms(id: Int, thread: Int, address: String, body: String, date: Long, read: Boolean = true, sent: Boolean = false, sub: Int? = null) =
    RawSms(id.toString(), thread.toString(), address, body, date, read, sent, sub)

const val DAY = 86_400_000L
