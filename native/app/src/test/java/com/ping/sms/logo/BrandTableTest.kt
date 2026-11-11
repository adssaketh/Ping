package com.ping.sms.logo

import com.ping.sms.domain.BrandTable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BrandTableTest {
    @Test fun regionPrefixAndTypeSuffixAreIgnored() {
        for (s in listOf("AX-AXISBK-S", "VM-AXISBK-S", "JD-AXISBK-T", "AXISBK", "ax-axisbk-s")) assertEquals(s, "axisbank", BrandTable.forSender(s)?.key)
        assertEquals("sbicard", BrandTable.forSender("VM-SBICRD")?.key)
        assertEquals("sanchar", BrandTable.forSender("JA-ISATHI-G")?.key) // from the Jio-sent DoT text: the brand is the sender, not the carrier
    }

    @Test fun phoneNumbersAndUnknownHeadersHaveNoBrand() {
        for (s in listOf("+919876543210", "09876543210", "98765 43210", "56767", "XX-NOSUCH-S", "", null, "Mom")) assertNull(s, BrandTable.forSender(s))
    }

    @Test fun keysAreStableAndDomainsLookLikeDomains() {
        val seen = HashSet<String>()
        for (b in BrandTable.all) {
            assertTrue(b.key, Regex("^[a-z0-9]+$").matches(b.key))
            assertTrue("duplicate key ${b.key}", seen.add(b.key))
            assertTrue("${b.key}: ${b.domain}", Regex("^[a-z0-9.-]+\\.[a-z]{2,}$").matches(b.domain))
            assertTrue(b.name.isNotBlank())
        }
        assertTrue(BrandTable.coreCount() >= 150)
    }

    @Test fun everyBundledLogoBelongsToABrandAndIsAnImage() {
        val dir = File("src/main/assets/logos")
        val files = dir.listFiles { f -> f.name.endsWith(".webp") }!!.sortedBy { it.name }
        assertTrue("pack missing", files.size >= 25)
        for (f in files) {
            assertNotNull("logo ${f.name} has no brand in BrandTable", BrandTable.byKey(f.name.removeSuffix(".webp")))
            val h = f.readBytes()
            assertTrue(f.name, h.size in 500..40_000)
            assertEquals("RIFF", String(h, 0, 4)); assertEquals("WEBP", String(h, 8, 4))
        }
    }
}
