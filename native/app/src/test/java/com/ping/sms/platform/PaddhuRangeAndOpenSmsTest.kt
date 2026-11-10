package com.ping.sms.platform

import com.ping.sms.data.db.PaddhuRangeRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PaddhuRangeTest {
    private fun row(id: String, text: String, ts: Long, address: String = "AX-AXISBK-S", category: String = "transactions") = PaddhuRangeRow(id, text, ts, address, category)
    private val debit = "INR 50.00 debited A/c no. XX1234 07-11-26 UPI/P2M/000000000001/Test shop"
    private val fd = "Your FD no. X0001 is booked for INR 30000 for 12 months. Axis Bank"

    @Test fun onlyBusinessTransactionsOldestFirstWithTheSystemId() {
        val items = PaddhuRange.items(listOf(
            row("3", "INR 9.00 credited to A/c XX1", 300), row("1", debit, 100), row("2", "Your OTP is 482913", 200),
            row("4", debit, 150, address = "+919999999999"), row("5", "Rs 20 debited A/c XX2", 120, address = "98765 43210"),
        ))
        assertEquals(listOf("1", "3"), items.map { it.id })
        assertEquals("AX-AXISBK-S", items[0].address)
        assertEquals("transaction", items[0].kind); assertEquals("transactions", items[0].category)
    }

    @Test fun fixedDepositsStayOutOfTheRangeFileUntilPaddhuCanImportThem() {
        val rows = listOf(row("1", debit, 100), row("2", fd, 200))
        assertTrue(!PaddhuRange.INCLUDE_FIXED_DEPOSITS)
        assertEquals(listOf("1"), PaddhuRange.items(rows).map { it.id })
        assertEquals(listOf("1", "2"), PaddhuRange.items(rows, includeFixedDeposits = true).map { it.id })
        assertEquals("fixed_deposit", PaddhuRange.items(rows, includeFixedDeposits = true)[1].kind)
    }

    @Test fun jsonHasCreatedAtAndTheRange() {
        val json = PaddhuRange.json(PaddhuRange.items(listOf(row("1", debit, 100))), 50, 500, 0L)
        assertTrue(json.contains("\"createdAt\":\"1970-01-01T00:00:00.000Z\""))
        assertTrue(json.contains("\"from\":50") && json.contains("\"to\":500"))
    }

    @Test fun theBrandLookupFillsTheOptionalFields() {
        val items = PaddhuRange.items(listOf(row("1", debit, 100)), brand = { "Axis Bank" to "axisbank" })
        assertEquals("Axis Bank", items[0].brand); assertEquals("axisbank", items[0].brandKey)
    }
}

class OpenSmsRulesTest {
    private val A = OpenSmsRules.ACTION
    @Test fun wrongActionIsIgnored() = assertNull(OpenSmsRules.parse("android.intent.action.VIEW", "AX-AXISBK-S", 5L, "12"))
    @Test fun smsIdAloneIsEnough() = assertEquals(OpenSmsRules.Request(null, null, "1201"), OpenSmsRules.parse(A, null, null, "1201"))
    @Test fun addressWithDateIsEnough() = assertEquals(OpenSmsRules.Request("AX-AXISBK-S", 5L, null), OpenSmsRules.parse(A, "AX-AXISBK-S", 5L, null))
    @Test fun addressAloneOrDateAloneIsNotEnough() { assertNull(OpenSmsRules.parse(A, "AX-AXISBK-S", null, null)); assertNull(OpenSmsRules.parse(A, null, 5L, null)) }
    @Test fun badValuesAreDropped() {
        assertNull(OpenSmsRules.parse(A, null, null, "12; DROP TABLE"))
        assertNull(OpenSmsRules.parse(A, null, null, "x".repeat(41)))
        assertNull(OpenSmsRules.parse(A, "a".repeat(65), 5L, null))
        assertNull(OpenSmsRules.parse(A, "AX\nBK", 5L, null))
        assertNull(OpenSmsRules.parse(A, "AX-AXISBK-S", -1L, null))
        assertEquals(OpenSmsRules.Request(null, null, "12"), OpenSmsRules.parse(A, "", 0L, "12")) // bad address/date ignored, valid id kept
    }
    @Test fun theActionNameIsTheContractOne() = assertEquals("com.ping.sms.action.OPEN_SMS", A)
}
