package com.ping.sms.platform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ChimeSynthTest {
    @Test fun receivedIs180msAndBelowItsGain() {
        val pcm = ChimeSynth.received()
        assertEquals((ChimeSynth.SAMPLE_RATE * 0.18).toInt(), pcm.size)
        val peak = pcm.maxOf { abs(it.toInt()) }
        assertTrue("peak $peak", peak <= 0.14 * Short.MAX_VALUE + 1)
        assertTrue("peak $peak", peak > 0.10 * Short.MAX_VALUE)
        val tail = pcm.takeLast(200).maxOf { abs(it.toInt()) }
        assertTrue("decays to near silence: $tail", tail < 0.01 * Short.MAX_VALUE)
    }

    @Test fun sentIs120msAndStartsLoudThenFades() {
        val pcm = ChimeSynth.sent()
        assertEquals((ChimeSynth.SAMPLE_RATE * 0.12).toInt(), pcm.size)
        val head = pcm.take(400).maxOf { abs(it.toInt()) }
        val tail = pcm.takeLast(100).maxOf { abs(it.toInt()) }
        assertTrue(head <= 0.12 * Short.MAX_VALUE + 1 && head > 0.08 * Short.MAX_VALUE)
        assertTrue(tail < head / 10)
    }

    @Test fun deterministic() {
        assertTrue(ChimeSynth.received().contentEquals(ChimeSynth.received()))
    }
}
