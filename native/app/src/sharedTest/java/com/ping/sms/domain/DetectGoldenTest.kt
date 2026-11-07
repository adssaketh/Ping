package com.ping.sms.domain

import com.ping.sms.Golden
import com.ping.sms.arr
import com.ping.sms.intv
import com.ping.sms.longv
import com.ping.sms.obj
import com.ping.sms.str
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * isTransactionSms / isFixedDepositSms / looksLikePhoneNumber / smsId against the ORIGINAL code:
 *  - transaction: the TypeScript on every body (the Kotlin must equal it); the Java on every body except the ones where
 *    the two old copies disagreed (`divergent`, a JVM-vs-JS regex difference, see handoff);
 *  - fixed deposit and ids: the Java (it only exists there).
 */
class DetectGoldenTest {
    private val g = Golden.load("detect.json").obj()
    private val bodies = g["bodies"]!!.arr().map { it.str() }

    @Test fun transactionMatchesTypeScriptOnEveryBody() {
        val ts = g["txTs"]!!.arr().map { it.intv() }
        bodies.forEachIndexed { i, b -> assertEquals("body[$i] ${b.take(80)}", ts[i] == 1, TransactionDetector.isTransactionSms(b)) }
    }

    @Test fun transactionMatchesJavaExceptWhereTheOldCopiesDisagreed() {
        val java = g["txJava"]!!.arr().map { it.intv() }
        val divergent = g["divergent"]!!.arr().map { it.intv() }.toSet()
        bodies.forEachIndexed { i, b ->
            if (i in divergent) return@forEachIndexed
            assertEquals("body[$i] ${b.take(80)}", java[i] == 1, TransactionDetector.isTransactionSms(b))
        }
        // guards the allow-list: a new disagreement must be looked at by a person
        assertTrue("divergent list changed: $divergent", divergent.size <= 1)
    }

    @Test fun fixedDepositMatchesJava() {
        val fd = g["fd"]!!.arr().map { it.intv() }
        bodies.forEachIndexed { i, b -> assertEquals("body[$i] ${b.take(80)}", fd[i] == 1, TransactionDetector.isFixedDepositSms(b)) }
        assertTrue("some FD cases must be positive", fd.count { it == 1 } >= 8)
        assertTrue("some FD cases must be negative", fd.count { it == 0 } >= 8)
    }

    @Test fun smsIdMatchesJava() {
        val ids = g["ids"]!!.arr()
        assertTrue(ids.size > 500)
        for (row in ids) {
            val r = row.arr()
            assertEquals("body[${r[0].intv()}] @ ${r[1].longv()}", r[2].str(), PaddhuIds.smsId(bodies[r[0].intv()], r[1].longv()))
        }
    }

    @Test fun looksLikePhoneNumberMatchesJava() {
        val senders = g["phoneSenders"]!!.arr().map { it.str() }
        val expected = g["looksLikePhone"]!!.arr().map { it.intv() }
        senders.forEachIndexed { i, s -> assertEquals("sender '$s'", expected[i] == 1, TransactionDetector.looksLikePhoneNumber(s)) }
        assertTrue(TransactionDetector.looksLikePhoneNumber(null))
    }
}
