package com.ping.sms.data.sms

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.ping.sms.data.db.PictureKind
import com.ping.sms.data.db.PingDatabase
import com.ping.sms.domain.Phone
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

/**
 * The picture shown in an avatar (`getContactPhoto` in SMSContext.tsx): a phone number shows its contact's photo, a business
 * sender ("AX-AXISBK-S" -> AXISBK) shows the picture the user chose for it. Decoded once and kept in a small memory cache, so
 * scrolling never touches the database for a row seen before. Business logos (master prompt A6) are added in Phase 6.
 */
class PhotoRepository(private val db: PingDatabase, private val io: CoroutineDispatcher = Dispatchers.IO) {
    private val cache = LruCache<String, ImageBitmap>(160)
    private val none = HashSet<String>()

    /** Bumped whenever pictures change, so rows that showed initials look again. */
    val changes = MutableStateFlow(0)

    private fun cacheKey(address: String): String? =
        if (Phone.isPhoneNumber(address)) Phone.key(address).ifEmpty { null }?.let { "p:$it" }
        else Phone.businessKey(address)?.let { "b:$it" }

    /** Already decoded? (no I/O, so a row can draw its photo in the very first frame). */
    fun peek(address: String): ImageBitmap? = cacheKey(address)?.let { synchronized(cache) { cache.get(it) } }

    suspend fun forAddress(address: String): ImageBitmap? {
        val key = cacheKey(address) ?: return null
        synchronized(cache) { cache.get(key)?.let { return it }; if (key in none) return null }
        val decoded = withContext(io) {
            val bytes = if (key.startsWith("b:")) db.pictures().get(PictureKind.BUSINESS, key.substring(2))?.bytes
            else {
                val contact = db.contacts().byPhoneKey(key.substring(2))
                contact?.deviceContactId?.let { db.pictures().get(PictureKind.CONTACT, it)?.bytes }
            }
            bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
        }
        synchronized(cache) { if (decoded != null) cache.put(key, decoded) else none.add(key) }
        return decoded
    }

    /** The user's own picture (top bar and profile menu). */
    suspend fun profile(): ImageBitmap? = withContext(io) {
        db.pictures().get(PictureKind.PROFILE, PictureKind.PROFILE_KEY)?.bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }

    /** Call after contacts or business pictures changed. */
    fun invalidate() {
        synchronized(cache) { cache.evictAll(); none.clear() }
        changes.value++
    }
}
