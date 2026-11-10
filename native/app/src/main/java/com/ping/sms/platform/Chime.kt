package com.ping.sms.platform

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * The in-app chimes of `SoundEffects` (src/utils/smsUtils.ts), computed the way the Web Audio graph did:
 * received = triangle, 780 Hz then 1040 Hz from 60 ms, gain 0.14 decaying exponentially to 0.001 over 180 ms;
 * sent = sine, 540 -> 860 Hz exponential over 80 ms, gain 0.12 -> 0.001 over 120 ms.
 */
object ChimeSynth {
    const val SAMPLE_RATE = 22050

    private fun gainAt(t: Double, start: Double, end: Double, duration: Double) = start * (end / start).pow(t / duration)

    fun received(): ShortArray {
        val n = (SAMPLE_RATE * 0.18).toInt()
        var phase = 0.0
        return ShortArray(n) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val freq = if (t < 0.06) 780.0 else 1040.0
            phase += freq / SAMPLE_RATE
            val x = phase - Math.floor(phase)
            val tri = 4.0 * kotlin.math.abs(x - 0.5) - 1.0
            (tri * gainAt(t, 0.14, 0.001, 0.18) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    fun sent(): ShortArray {
        val n = (SAMPLE_RATE * 0.12).toInt()
        var phase = 0.0
        return ShortArray(n) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val freq = if (t < 0.08) 540.0 * (860.0 / 540.0).pow(t / 0.08) else 860.0
            phase += freq / SAMPLE_RATE
            (sin(2 * PI * phase) * gainAt(t, 0.12, 0.001, 0.12) * Short.MAX_VALUE).toInt().toShort()
        }
    }
}

class Chime {
    private fun play(pcm: ShortArray) {
        try {
            val format = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(ChimeSynth.SAMPLE_RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
            val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            val track = AudioTrack(attrs, format, pcm.size * 2, AudioTrack.MODE_STATIC, android.media.AudioManager.AUDIO_SESSION_ID_GENERATE)
            track.write(pcm, 0, pcm.size)
            track.setNotificationMarkerPosition(pcm.size)
            track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(t: AudioTrack) { t.release() }
                override fun onPeriodicNotification(t: AudioTrack) {}
            })
            track.play()
        } catch (_: Exception) { /* no sound is better than a crash (the old app swallowed this too) */ }
    }

    fun playReceived() = play(ChimeSynth.received())
    fun playSent() = play(ChimeSynth.sent())
}
