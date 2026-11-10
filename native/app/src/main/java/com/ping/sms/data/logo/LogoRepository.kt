package com.ping.sms.data.logo

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.ping.sms.domain.Brand
import com.ping.sms.domain.BrandTable
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/** One blocking download. Tests replace it with a fake; nothing in the app calls the network anywhere else for logos. */
interface LogoHttp {
    fun get(url: String): Result

    /** [status] 0 = no connection / timeout. */
    class Result(val status: Int, val bytes: ByteArray?)
}

class UrlConnectionLogoHttp : LogoHttp {
    override fun get(url: String): LogoHttp.Result = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 6000
        c.readTimeout = 8000
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "Ping-SMS-logo-lookup")
        try {
            val status = c.responseCode
            if (status != 200) LogoHttp.Result(status, null)
            else LogoHttp.Result(200, c.inputStream.use { it.readBounded(MAX_BYTES) })
        } finally {
            c.disconnect()
        }
    } catch (_: Exception) {
        LogoHttp.Result(0, null)
    }

    private fun InputStream.readBounded(max: Int): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > max) return null
        }
        return out.toByteArray()
    }

    private companion object { const val MAX_BYTES = 600 * 1024 }
}

/** The logos shipped inside the app (assets/logos/<brandKey>.webp). */
interface LogoPack {
    fun has(key: String): Boolean
    fun open(key: String): InputStream?
}

class AssetLogoPack(private val assets: AssetManager) : LogoPack {
    private val names: Set<String> by lazy { (assets.list("logos") ?: emptyArray()).map { it.removeSuffix(".webp") }.toSet() }
    override fun has(key: String) = key in names
    override fun open(key: String): InputStream? = if (key in names) assets.open("logos/$key.webp") else null
}

/**
 * The business logo of a sender (master prompt A6, order after the user's own picture and the contact photo):
 * memory -> bundled pack -> disk cache -> Logo.dev -> Google favicon -> nothing (the avatar keeps its initials).
 *
 * Privacy: a request carries a brand website name from [BrandTable] and nothing else; phone numbers and unknown senders have no
 * brand and never reach the network. Online logos are kept on disk for 24 hours (what Logo.dev's cache header allows; its free plan
 * has no licence to keep them longer) and a "no logo found" answer is remembered for the same time. Every decoded logo is drawn
 * onto the same transparent square with the same margin, so a bundled logo and an online one look alike in the avatar circle.
 */
class LogoRepository(
    private val pack: LogoPack,
    cacheRoot: File,
    private val token: String,
    private val onlineAllowed: suspend () -> Boolean,
    private val http: LogoHttp = UrlConnectionLogoHttp(),
    private val now: () -> Long = System::currentTimeMillis,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val dir = File(cacheRoot, "logos")
    private val memory = LruCache<String, ImageBitmap>(96)
    private val absent = HashSet<String>() // this session: nothing to show for this brand
    private val retryAt = ConcurrentHashMap<String, Long>() // network trouble: do not ask again for a while
    private val locks = ConcurrentHashMap<String, Mutex>()
    private val network = Semaphore(3)

    /** Bumped when logos change (cache cleared, new logo arrived) so rows that showed initials look again. */
    val changes = MutableStateFlow(0)

    /** Already decoded? (no I/O, so a row can draw its logo in the very first frame). */
    fun peek(address: String?): ImageBitmap? {
        val brand = BrandTable.forSender(address) ?: return null
        return synchronized(memory) { memory.get(brand.key) }
    }

    suspend fun forAddress(address: String?): ImageBitmap? {
        val brand = BrandTable.forSender(address) ?: return null
        return forBrand(brand)
    }

    suspend fun forBrand(brand: Brand): ImageBitmap? {
        synchronized(memory) {
            memory.get(brand.key)?.let { return it }
            if (brand.key in absent) return null
        }
        val lock = locks.getOrPut(brand.key) { Mutex() }
        return lock.withLock {
            synchronized(memory) { memory.get(brand.key)?.let { return it } }
            val bitmap = withContext(io) { load(brand) }
            synchronized(memory) { if (bitmap != null) memory.put(brand.key, bitmap) else absent.add(brand.key) }
            bitmap
        }
    }

    /**
     * The file bytes for another app (Paddhu Pusthakam): the bundled logo, else a fresh cached one, else, when allowed, a download.
     * Returns null when there is no logo.
     */
    suspend fun bytesFor(brand: Brand): ByteArray? = withContext(io) {
        packBytes(brand.key) ?: freshCached(brand.key) ?: if (onlineAllowed()) download(brand)?.first else null
    }

    /** The "Fetch business logos" switch went on: forget earlier "nothing found" answers of this session. */
    fun retryOnline() {
        synchronized(memory) { absent.clear() }
        retryAt.clear()
        changes.value++
    }

    /** Delete every downloaded logo ("Clear logo cache"). Bundled logos stay. */
    fun clearCache() {
        dir.listFiles()?.forEach { it.delete() }
        synchronized(memory) { memory.evictAll(); absent.clear() }
        retryAt.clear()
        changes.value++
    }

    // ------------------------------------------------------------------ loading

    private suspend fun load(brand: Brand): ImageBitmap? {
        packBytes(brand.key)?.let { decode(it, packed = true) }?.let { return it }
        freshCached(brand.key)?.let { decode(it, packed = false) }?.let { return it }
        if (isMiss(brand.key)) return null
        if (!onlineAllowed()) return null
        if ((retryAt[brand.key] ?: 0L) > now()) return null
        val got = download(brand)
        if (got == null) {
            if (!isMiss(brand.key)) retryAt[brand.key] = now() + RETRY_MS
            return null
        }
        return decode(got.first, packed = false)
    }

    private fun packBytes(key: String): ByteArray? = pack.open(key)?.use { it.readBytes() }

    private fun file(key: String) = File(dir, "$key.png")
    private fun missFile(key: String) = File(dir, "$key.miss")

    private fun freshCached(key: String): ByteArray? {
        val f = file(key)
        if (!f.exists()) return null
        if (now() - f.lastModified() > TTL_MS) { f.delete(); return null }
        return f.readBytes()
    }

    private fun isMiss(key: String): Boolean {
        val f = missFile(key)
        if (!f.exists()) return false
        if (now() - f.lastModified() > TTL_MS) { f.delete(); return false }
        return true
    }

    /** Logo.dev first, then Google. Pair = (image bytes, which source). Null = nothing usable (a "not found" is remembered). */
    private suspend fun download(brand: Brand): Pair<ByteArray, String>? {
        var sawNotFound = false
        var sawFailure = false
        if (token.isNotEmpty()) {
            val r = network.withPermit { http.get(LogoUrls.logoDev(brand.domain, token)) }
            when {
                r.status == 200 && r.bytes != null && usable(r.bytes, minSide = 24) -> return keep(brand.key, r.bytes) to "logo.dev"
                r.status == 404 || r.status == 200 -> sawNotFound = true
                else -> sawFailure = true // 401 (key), 429, 5xx, offline
            }
        }
        val g = network.withPermit { http.get(LogoUrls.googleFavicon(brand.domain)) }
        when {
            // Google answers real but tiny icons (16 px) for many sites: those would look blurry, so they do not count
            g.status == 200 && g.bytes != null && usable(g.bytes, minSide = 32) -> return keep(brand.key, g.bytes) to "google"
            g.status == 404 || g.status == 200 -> sawNotFound = true
            else -> sawFailure = true
        }
        if (sawNotFound && !sawFailure) markMiss(brand.key)
        return null
    }

    private fun keep(key: String, bytes: ByteArray): ByteArray {
        dir.mkdirs()
        file(key).writeBytes(bytes)
        file(key).setLastModified(now())
        missFile(key).delete()
        return bytes
    }

    private fun markMiss(key: String) {
        dir.mkdirs()
        missFile(key).writeBytes(ByteArray(0))
        missFile(key).setLastModified(now())
    }

    private fun usable(bytes: ByteArray, minSide: Int): Boolean {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        return o.outWidth > 0 && o.outHeight > 0 && minOf(o.outWidth, o.outHeight) >= minSide
    }

    private fun decode(bytes: ByteArray, packed: Boolean): ImageBitmap? {
        val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        val out = if (packed && raw.width == SIZE && raw.height == SIZE) raw else normalize(raw)
        return out.asImageBitmap()
    }

    /** Same square, same margin for every logo (the bundled ones are built that way by tools/logos/build-pack.mjs). */
    private fun normalize(src: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val inner = SIZE * (1 - 2 * PADDING)
        val scale = minOf(inner / src.width, inner / src.height)
        val w = src.width * scale
        val h = src.height * scale
        val left = (SIZE - w) / 2f
        val top = (SIZE - h) / 2f
        Canvas(out).drawBitmap(src, null, android.graphics.RectF(left, top, left + w, top + h), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    companion object {
        const val TTL_MS = 24L * 60 * 60 * 1000
        const val RETRY_MS = 10L * 60 * 1000
        const val SIZE = 192
        const val PADDING = 0.14f
    }
}
