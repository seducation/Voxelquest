package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class SoundEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var musicJob: Job? = null

    @Volatile
    var sfxEnabled: Boolean = true

    @Volatile
    var musicEnabled: Boolean = true
        set(value) {
            field = value
            if (!value) stopMusic() else startMusic()
        }

    fun startMusic() {
        if (!musicEnabled || musicJob?.isActive == true) return
        musicJob = scope.launch {
            val scale = doubleArrayOf(261.63, 293.66, 329.63, 392.00, 440.00, 523.25)
            var step = 0
            while (isActive && musicEnabled) {
                val freq = scale[(step * 3 + (step / 4)) % scale.size]
                playTone(freq, 420, volume = 0.045f, waveType = 0)
                step++
                delay(1800)
            }
        }
    }

    fun stopMusic() {
        musicJob?.cancel()
        musicJob = null
    }

    fun playBlockBreak() {
        if (!sfxEnabled) return
        scope.launch { playNoiseBurst(95, 0.16f, pitchDrop = true) }
    }

    fun playBlockPlace() {
        if (!sfxEnabled) return
        scope.launch { playTone(220.0, 70, 0.16f, waveType = 1) }
    }

    fun playFootstep() {
        if (!sfxEnabled) return
        scope.launch { playNoiseBurst(45, 0.06f, pitchDrop = false) }
    }

    fun playJump() {
        if (!sfxEnabled) return
        scope.launch { playSweep(220.0, 440.0, 110, 0.12f) }
    }

    fun playAttack() {
        if (!sfxEnabled) return
        scope.launch { playSweep(420.0, 160.0, 90, 0.16f) }
    }

    fun playHit() {
        if (!sfxEnabled) return
        scope.launch { playTone(150.0, 90, 0.22f, waveType = 2) }
    }

    fun playHurt() {
        if (!sfxEnabled) return
        scope.launch { playSweep(300.0, 110.0, 150, 0.24f) }
    }

    fun playCreatureSound(isHostile: Boolean) {
        if (!sfxEnabled) return
        scope.launch {
            if (isHostile) playSweep(140.0, 95.0, 200, 0.15f)
            else playSweep(330.0, 390.0, 160, 0.10f)
        }
    }

    fun playBossRoar() {
        if (!sfxEnabled) return
        scope.launch { playSweep(115.0, 58.0, 480, 0.28f) }
    }

    fun playSuccess() {
        if (!sfxEnabled) return
        scope.launch {
            playTone(523.25, 90, 0.16f, 0)
            delay(85)
            playTone(659.25, 130, 0.18f, 0)
        }
    }

    private fun playTone(freq: Double, durationMs: Int, volume: Float, waveType: Int) {
        val sampleRate = 22050
        val count = (sampleRate * durationMs) / 1000
        val buffer = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-4.0 * i / count)
            val raw = when (waveType) {
                1 -> if (sin(2.0 * PI * freq * t) >= 0) 1.0 else -1.0
                2 -> ((t * freq) % 1.0) * 2.0 - 1.0
                else -> sin(2.0 * PI * freq * t)
            }
            buffer[i] = (raw * env * volume * Short.MAX_VALUE).toInt().toShort()
        }
        writeAudio(buffer, sampleRate)
    }

    private fun playSweep(startFreq: Double, endFreq: Double, durationMs: Int, volume: Float) {
        val sampleRate = 22050
        val count = (sampleRate * durationMs) / 1000
        val buffer = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val frac = i.toDouble() / count
            val freq = startFreq + (endFreq - startFreq) * frac
            phase += 2.0 * PI * freq / sampleRate
            val env = 1.0 - frac
            buffer[i] = (sin(phase) * env * volume * Short.MAX_VALUE).toInt().toShort()
        }
        writeAudio(buffer, sampleRate)
    }

    private fun playNoiseBurst(durationMs: Int, volume: Float, pitchDrop: Boolean) {
        val sampleRate = 22050
        val count = (sampleRate * durationMs) / 1000
        val buffer = ShortArray(count)
        var prev = 0.0
        for (i in 0 until count) {
            val env = 1.0 - i.toDouble() / count
            val rnd = Random.nextDouble(-1.0, 1.0)
            prev = if (pitchDrop) prev * 0.7 + rnd * 0.3 else prev * 0.4 + rnd * 0.6
            buffer[i] = (prev * env * volume * Short.MAX_VALUE).toInt().toShort()
        }
        writeAudio(buffer, sampleRate)
    }

    private fun writeAudio(samples: ShortArray, sampleRate: Int) {
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val track = AudioTrack.Builder()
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
                .setBufferSizeInBytes(maxOf(minBuf, samples.size * 2))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep((samples.size * 1000L / sampleRate) + 40L)
            track.stop()
            track.release()
        } catch (_: Throwable) {
            // AudioTrack may be unavailable in headless Robolectric/JVM tests
        }
    }
}
