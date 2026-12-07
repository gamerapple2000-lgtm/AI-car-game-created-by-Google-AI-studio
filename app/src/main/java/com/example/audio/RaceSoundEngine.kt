package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class RaceSoundEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile
    var enabled: Boolean = true

    fun playCountdownTick(finalGo: Boolean) {
        if (!enabled) return
        val freq = if (finalGo) 987.77 else 523.25
        val durationMs = if (finalGo) 220 else 110
        playTone(startFreq = freq, endFreq = freq, durationMs = durationMs, volume = 0.25f)
    }

    fun playCoinPickup() {
        if (!enabled) return
        playTone(startFreq = 880.0, endFreq = 1318.5, durationMs = 95, volume = 0.22f)
    }

    fun playNearMiss() {
        if (!enabled) return
        playTone(startFreq = 660.0, endFreq = 1046.5, durationMs = 120, volume = 0.24f)
    }

    fun playPowerUp() {
        if (!enabled) return
        playTone(startFreq = 440.0, endFreq = 1174.6, durationMs = 180, volume = 0.26f)
    }

    fun playNitroIgnition() {
        if (!enabled) return
        playTone(startFreq = 180.0, endFreq = 420.0, durationMs = 200, volume = 0.28f)
    }

    fun playCrash() {
        if (!enabled) return
        playTone(startFreq = 160.0, endFreq = 48.0, durationMs = 280, volume = 0.35f)
    }

    private fun playTone(startFreq: Double, endFreq: Double, durationMs: Int, volume: Float) {
        scope.launch {
            var track: AudioTrack? = null
            try {
                val sampleRate = 22050
                val sampleCount = (sampleRate * durationMs) / 1000
                if (sampleCount <= 0) return@launch
                val buffer = ShortArray(sampleCount)
                var phase = 0.0
                for (i in 0 until sampleCount) {
                    val progress = i.toDouble() / sampleCount
                    val freq = startFreq + (endFreq - startFreq) * progress
                    val env = exp(-3.5 * progress)
                    phase += 2.0 * PI * freq / sampleRate
                    val sample = (sin(phase) * env * volume * Short.MAX_VALUE).toInt()
                    buffer[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuf, buffer.size * 2))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(buffer, 0, buffer.size)
                track.play()
                Thread.sleep(durationMs.toLong() + 40L)
            } catch (_: Throwable) {
                // Ignore audio hardware failures on headless or muted containers
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }
    }
}
