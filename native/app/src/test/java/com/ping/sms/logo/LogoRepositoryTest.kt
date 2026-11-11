package com.ping.sms.logo

import android.graphics.Bitmap
import com.ping.sms.data.logo.LogoHttp
import com.ping.sms.data.logo.LogoPack
import com.ping.sms.data.logo.LogoRepository
import com.ping.sms.domain.BrandTable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LogoRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun png(w: Int, h: Int): ByteArray {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); b.eraseColor(0xFF2255AA.toInt())
        return ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    private class Fake(val answers: MutableMap<String, LogoHttp.Result> = HashMap()) : LogoHttp {
        val calls = ArrayList<String>()
        override fun get(url: String): LogoHttp.Result { calls += url; return answers.entries.firstOrNull { url.startsWith(it.key) }?.value ?: LogoHttp.Result(404, null) }
    }

    private class FakePack(val files: Map<String, ByteArray>) : LogoPack {
        override fun has(key: String) = key in files
        override fun open(key: String): InputStream? = files[key]?.let { ByteArrayInputStream(it) }
    }

    private var clock = 1_000_000_000L
    private lateinit var http: Fake
    private var online = true
    private lateinit var root: File

    @Before fun setUp() { http = Fake(); online = true; root = tmp.newFolder(); clock = 1_000_000_000L }

    private fun repo(pack: Map<String, ByteArray> = emptyMap(), token: String = "pk_test") =
        LogoRepository(FakePack(pack), root, token, { online }, http, { clock }, Dispatchers.Unconfined)

    private val axis = "AX-AXISBK-S"
    private val kotak = "AX-KOTAKB-S" // not in the bundled pack
    private val logoDev = "https://img.logo.dev/"
    private val google = "https://www.google.com/s2/favicons"

    @Test fun bundledLogoNeverTouchesTheNetwork() = runBlocking {
        val r = repo(mapOf("axisbank" to png(192, 192)))
        val bmp = r.forAddress(axis)
        assertNotNull(bmp); assertEquals(192, bmp!!.width)
        assertTrue(http.calls.isEmpty())
        assertNotNull("second look is served from memory", r.peek(axis))
    }

    @Test fun phoneNumbersAndUnknownSendersAreNeverLookedUp() = runBlocking {
        val r = repo()
        assertNull(r.forAddress("+919876543210")); assertNull(r.forAddress("XX-NOSUCH-S")); assertNull(r.forAddress("Mom"))
        assertTrue(http.calls.isEmpty())
    }

    @Test fun onlyTheBrandWebsiteIsSent() = runBlocking {
        http.answers[logoDev] = LogoHttp.Result(200, png(96, 96))
        repo().forAddress(kotak)
        assertEquals(1, http.calls.size)
        assertEquals(com.ping.sms.data.logo.LogoUrls.logoDev(BrandTable.forSender(kotak)!!.domain, "pk_test"), http.calls[0])
        assertFalse(http.calls[0].contains("KOTAKB", ignoreCase = true)); assertFalse(http.calls[0].contains("AX-"))
    }

    @Test fun onlineLogoIsCachedForADayThenFetchedAgain() = runBlocking {
        http.answers[logoDev] = LogoHttp.Result(200, png(96, 96))
        val first = repo(); assertNotNull(first.forAddress(kotak)); assertEquals(1, http.calls.size)
        val restarted = repo(); assertNotNull("disk cache after a restart", restarted.forAddress(kotak)); assertEquals(1, http.calls.size)
        clock += LogoRepository.TTL_MS + 1
        val later = repo(); assertNotNull(later.forAddress(kotak)); assertEquals("expired: asked again", 2, http.calls.size)
    }

    @Test fun logoIsSquareWithTheSameMargin() = runBlocking {
        http.answers[logoDev] = LogoHttp.Result(200, png(300, 100)) // wide logo
        val bmp = repo().forAddress(kotak)!!.let { it }
        assertEquals(192, bmp.width); assertEquals(192, bmp.height)
    }

    @Test fun notFoundIsRememberedForADay() = runBlocking {
        val r = repo()
        assertNull(r.forAddress(kotak)); val n = http.calls.size; assertEquals("logo.dev then google", 2, n)
        assertNull(repo().forAddress(kotak)); assertEquals("remembered miss, no new request", n, http.calls.size)
        clock += LogoRepository.TTL_MS + 1
        assertNull(repo().forAddress(kotak)); assertEquals("asked again after a day", n * 2, http.calls.size)
    }

    @Test fun tinyGoogleIconsAreRejectedAndBigOnesAccepted() = runBlocking {
        http.answers[logoDev] = LogoHttp.Result(404, null)
        http.answers[google] = LogoHttp.Result(200, png(16, 16))
        assertNull(repo().forAddress(kotak))
        http.answers[google] = LogoHttp.Result(200, png(146, 71))
        root.deleteRecursively(); root = tmp.newFolder()
        assertNotNull(repo().forAddress(kotak))
    }

    @Test fun withoutAKeyOnlyGoogleIsAsked() = runBlocking {
        http.answers[google] = LogoHttp.Result(200, png(128, 128))
        assertNotNull(repo(token = "").forAddress(kotak))
        assertTrue(http.calls.all { it.startsWith(google) })
    }

    @Test fun switchOffMeansNoNetworkButBundledLogosStay() = runBlocking {
        online = false
        val r = repo(mapOf("axisbank" to png(192, 192)))
        assertNotNull(r.forAddress(axis)); assertNull(r.forAddress(kotak)); assertTrue(http.calls.isEmpty())
        online = true; r.retryOnline()
        http.answers[logoDev] = LogoHttp.Result(200, png(96, 96))
        assertNotNull("switched on again: looks again in the same session", r.forAddress(kotak))
    }

    @Test fun networkTroubleIsNotRememberedAsNoLogo() = runBlocking {
        http.answers[logoDev] = LogoHttp.Result(0, null); http.answers[google] = LogoHttp.Result(0, null)
        val r = repo(); assertNull(r.forAddress(kotak))
        assertFalse("no miss file after a failure", File(root, "logos").listFiles()?.any { it.name.endsWith(".miss") } == true)
        clock += LogoRepository.RETRY_MS + 1; http.answers[logoDev] = LogoHttp.Result(200, png(96, 96))
        val again = repo(); assertNotNull("works again once the network is back", again.forAddress(kotak))
    }

    @Test fun clearCacheRemovesDownloadsButKeepsBundled() = runBlocking {
        http.answers[logoDev] = LogoHttp.Result(200, png(96, 96))
        val r = repo(mapOf("axisbank" to png(192, 192)))
        r.forAddress(kotak); r.forAddress(axis)
        r.clearCache()
        assertEquals(0, File(root, "logos").listFiles()?.size ?: 0)
        assertNull(r.peek(kotak)); assertNull("memory is cleared too, bundled logos load again on demand", r.peek(axis))
        assertNotNull(r.forAddress(axis))
    }

    @Test fun bytesForAnotherAppUsePackThenCacheThenDownload() = runBlocking {
        val packed = png(192, 192)
        val r = repo(mapOf("axisbank" to packed))
        assertTrue(r.bytesFor(BrandTable.byKey("axisbank")!!)!!.contentEquals(packed))
        http.answers[logoDev] = LogoHttp.Result(200, png(96, 96))
        assertNotNull(r.bytesFor(BrandTable.byKey("kotak")!!)); assertEquals(1, http.calls.size)
        online = false; root.deleteRecursively(); root = tmp.newFolder()
        assertNull(repo().bytesFor(BrandTable.byKey("kotak")!!))
    }
}
