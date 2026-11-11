package com.ping.sms.logo

import com.ping.sms.data.logo.LogoUrls
import com.ping.sms.platform.LogoAccess
import com.ping.sms.platform.PaddhuShare
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogoUrlsAndAccessTest {
    @Test fun urlsCarryOnlyTheBrandWebsite() {
        assertEquals(
            "https://img.logo.dev/axisbank.com?token=pk_test&size=96&retina=true&format=png&fallback=404",
            LogoUrls.logoDev("axisbank.com", "pk_test"),
        )
        assertEquals("https://www.google.com/s2/favicons?domain=axisbank.com&sz=128", LogoUrls.googleFavicon("axisbank.com"))
    }

    private val good = "a".repeat(64)
    private val other = "b".repeat(64)

    @Test fun onlyPaddhuWithThePinnedCertificateIsAllowed() {
        val pkgs = listOf(PaddhuShare.PACKAGE)
        assertTrue(LogoAccess.allowed(pkgs, { setOf(good) }, setOf(good)))
        assertFalse("wrong certificate", LogoAccess.allowed(pkgs, { setOf(other) }, setOf(good)))
        assertFalse("one good and one unknown signer", LogoAccess.allowed(pkgs, { setOf(good, other) }, setOf(good)))
        assertFalse("another app", LogoAccess.allowed(listOf("com.evil.app"), { setOf(good) }, setOf(good)))
        assertFalse("certificates unreadable", LogoAccess.allowed(pkgs, { null }, setOf(good)))
        assertFalse("no certificates", LogoAccess.allowed(pkgs, { emptySet() }, setOf(good)))
        assertFalse("unknown caller", LogoAccess.allowed(null, { setOf(good) }, setOf(good)))
    }

    @Test fun theRealPinnedDigestIsPaddhusAndNothingElseIsAllowed() {
        val pinned = LogoAccess.PADDHU_CERT_SHA256
        assertEquals(setOf("946411ac038d0610e8348489d0c61834910d558a50acc4bfe083d27cfc4b0f03"), pinned)
        assertTrue(pinned.all { it.matches(Regex("^[0-9a-f]{64}$")) })
        assertTrue(LogoAccess.allowed(listOf(PaddhuShare.PACKAGE), { pinned }, pinned))
        assertFalse(LogoAccess.allowed(listOf(PaddhuShare.PACKAGE), { setOf(other) }, pinned))
        assertFalse("no pinned digest at all refuses everybody", LogoAccess.allowed(listOf(PaddhuShare.PACKAGE), { setOf(good) }, emptySet()))
    }

    @Test fun pathsResolveThroughTheSameBrandTable() {
        assertEquals("axisbank", LogoAccess.brandOfPath(listOf("brand", "axisbank"))?.key)
        assertEquals("axisbank", LogoAccess.brandOfPath(listOf("sender", "AX-AXISBK-S"))?.key)
        assertNull(LogoAccess.brandOfPath(listOf("sender", "+919876543210")))
        assertNull(LogoAccess.brandOfPath(listOf("brand", "nosuch")))
        assertNull(LogoAccess.brandOfPath(listOf("brand")))
        assertNull(LogoAccess.brandOfPath(listOf("../x", "y")))
    }
}

/** The brand in what Paddhu receives comes from the sender header only (never from the text), for all hand-over paths. */
@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
class PaddhuBrandFieldsTest {
    private val body = "INR 50.00 debited A/c no. XX1234 07-11-26, 07:52:58 UPI/P2M/000000000001/Test shop"

    @Test fun knownSendersGetBrandFieldsEverywhere() {
        val single = org.json.JSONObject(PaddhuShare.exportJson("n1-abc", "AX-AXISBK-S", body, 1L)).getJSONArray("sms").getJSONObject(0)
        assertEquals("Axis Bank", single.getString("brand")); assertEquals("axisbank", single.getString("brandKey"))
        val auto = org.json.JSONObject(PaddhuShare.exportJson("n5-abc", "VM-HDFCBK-S", body, 5L, null, null, null, PaddhuShare.kindOf(body), "transactions")).getJSONArray("sms").getJSONObject(0)
        assertEquals("hdfcbank", auto.getString("brandKey")) // the automatic path (PaddhuOutbox.jsonFor) goes through this same call
        val row = com.ping.sms.data.db.PaddhuRangeRow("1", body, 9L, "JD-AXISBK-S", "transactions")
        val range = com.ping.sms.platform.PaddhuRange.items(listOf(row)).single()
        assertEquals("axisbank", range.brandKey); assertEquals("Axis Bank", range.brand)
    }

    @Test fun unknownSendersAndTextsNeverGetABrand() {
        val s = org.json.JSONObject(PaddhuShare.exportJson("n1-abc", "XX-NOSUCH-S", "Axis Bank debited INR 5", 1L)).getJSONArray("sms").getJSONObject(0)
        assertFalse(s.has("brand")); assertFalse(s.has("brandKey"))
    }
}
