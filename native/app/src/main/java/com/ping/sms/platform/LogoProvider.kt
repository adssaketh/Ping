package com.ping.sms.platform

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.ParcelFileDescriptor
import android.os.Process
import com.ping.sms.domain.Brand
import com.ping.sms.domain.BrandTable
import com.ping.sms.graph
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileNotFoundException
import java.security.MessageDigest

/**
 * Who may ask for logos: only Paddhu Pusthakam (master prompt A5.2 item 5). The calling app must be the Paddhu package AND every
 * signing certificate it carries must be on the pinned list. An empty list (digest not known yet) refuses everyone.
 */
object LogoAccess {
    /**
     * SHA-256 of Paddhu Pusthakam's signing certificate (read with apksigner from the user's Paddhu 5.4.15 APK, 11 Nov 2026), 64 lower-case hex
     * digits. A Paddhu signed with another key is refused. If Paddhu is ever re-signed, change it here AND in contract/ping-paddhu/SPEC.md section 10.
     */
    val PADDHU_CERT_SHA256: Set<String> = setOf("946411ac038d0610e8348489d0c61834910d558a50acc4bfe083d27cfc4b0f03")

    /** Pure decision, tested on the JVM. [certsOf] gives the certificate digests of a package, or null when they cannot be read. */
    fun allowed(callerPackages: List<String>?, certsOf: (String) -> Set<String>?, pinned: Set<String>): Boolean {
        if (pinned.isEmpty() || callerPackages.isNullOrEmpty()) return false
        if (PaddhuShare.PACKAGE !in callerPackages) return false
        val certs = certsOf(PaddhuShare.PACKAGE) ?: return false
        return certs.isNotEmpty() && certs.all { it in pinned }
    }

    fun callerAllowed(ctx: Context, uid: Int): Boolean {
        if (uid == Process.myUid()) return true // Ping itself
        val pm = ctx.packageManager
        return allowed(pm.getPackagesForUid(uid)?.toList(), { pkg -> certsOf(pm, pkg) }, PADDHU_CERT_SHA256)
    }

    private fun certsOf(pm: PackageManager, pkg: String): Set<String>? = try {
        val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
        val signing = info.signingInfo ?: return null
        val signers = if (signing.hasMultipleSigners()) signing.apkContentsSigners else signing.signingCertificateHistory
        signers.map { digest(it.toByteArray()) }.toSet()
    } catch (_: Exception) { null }

    fun digest(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** `content://<authority>/brand/axisbank` or `/sender/AX-AXISBK-S` (the sender goes through the same table as the avatars). */
    fun brandOfPath(segments: List<String>): Brand? = when {
        segments.size == 2 && segments[0] == "brand" -> BrandTable.byKey(segments[1])
        segments.size == 2 && segments[0] == "sender" -> BrandTable.forSender(segments[1])
        else -> null
    }
}

/**
 * Read-only logos for Paddhu Pusthakam (authority `${applicationId}.logos`). Exported, so the check is in the code: [LogoAccess].
 * A logo Ping does not have yet is fetched on the spot (same rules as the avatars: only the brand's website name goes out).
 */
class LogoProvider : ContentProvider() {
    override fun onCreate() = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val ctx = context ?: throw FileNotFoundException()
        if (mode != "r") throw SecurityException("read only")
        if (!LogoAccess.callerAllowed(ctx, Binder.getCallingUid())) throw SecurityException("caller not allowed")
        val brand = LogoAccess.brandOfPath(uri.pathSegments) ?: throw FileNotFoundException("no such brand")
        val bytes = runBlocking { withTimeoutOrNull(12_000) { ctx.graph.logos.bytesFor(brand) } } ?: throw FileNotFoundException("no logo")
        val dir = File(ctx.cacheDir, "logo-out").apply { mkdirs() }
        val f = File(dir, brand.key + ".img")
        f.writeBytes(bytes)
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String = "image/*"
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}
