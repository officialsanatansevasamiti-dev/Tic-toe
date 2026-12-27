package com.example.data

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var musicJob: Job? = null

    @Volatile
    var enabled: Boolean = true

    @Volatile
    var musicEnabled: Boolean = true
        set(value) {
            field = value
            if (value) startBackgroundMusic() else stopBackgroundMusic()
        }

    fun startBackgroundMusic() {
        if (!musicEnabled || musicJob?.isActive == true) return
        musicJob = scope.launch {
            val sampleRate = 22050
            // Royal golden chord progression: Am - F - C - G (warm, majestic, non-fatiguing)
            val chords = listOf(
                doubleArrayOf(220.00, 261.63, 329.63, 440.00), // A minor
                doubleArrayOf(174.61, 220.00, 261.63, 349.23), // F major
                doubleArrayOf(261.63, 329.63, 392.00, 523.25), // C major
                doubleArrayOf(196.00, 246.94, 293.66, 392.00)  // G major
            )
            val arpeggioNotes = listOf(
                doubleArrayOf(440.00, 523.25, 659.25, 523.25, 440.00, 329.63, 392.00, 440.00),
                doubleArrayOf(349.23, 440.00, 523.25, 440.00, 349.23, 261.63, 329.63, 349.23),
                doubleArrayOf(523.25, 659.25, 783.99, 659.25, 523.25, 392.00, 440.00, 523.25),
                doubleArrayOf(392.00, 493.88, 587.33, 493.88, 392.00, 293.66, 329.63, 392.00)
            )
            val noteDurationSec = 0.42
            val samplesPerNote = (sampleRate * noteDurationSec).toInt()
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(samplesPerNote * 2)

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(minBuf * 2)
                    .build()
            } catch (_: Exception) {
                return@launch
            }

            try {
                track.play()
                val buf = ShortArray(samplesPerNote)
                var barIdx = 0
                while (isActive && musicEnabled) {
                    val chord = chords[barIdx % chords.size]
                    val arp = arpeggioNotes[barIdx % arpeggioNotes.size]
                    for (step in arp.indices) {
                        if (!isActive || !musicEnabled) break
                        val arpFreq = arp[step]
                        val bassFreq = chord[0] / 2.0
                        for (i in 0 until samplesPerNote) {
                            val t = i.toDouble() / sampleRate
                            // Smooth warm royal pad
                            var pad = 0.0
                            for (c in chord) {
                                pad += sin(2.0 * PI * c * t) * 0.25
                            }
                            val padEnv = 0.45 + 0.15 * sin(2.0 * PI * 0.8 * t)
                            // Gentle golden harp pluck
                            val harpEnv = exp(-4.8 * i.toDouble() / samplesPerNote)
                            val harp = (sin(2.0 * PI * arpFreq * t) + 0.25 * sin(4.0 * PI * arpFreq * t)) * harpEnv
                            // Deep soft bass pulse
                            val bass = sin(2.0 * PI * bassFreq * t) * (0.45 + 0.15 * exp(-2.0 * i.toDouble() / samplesPerNote))
                            val sample = (pad * padEnv * 0.12 + harp * 0.14 + bass * 0.16)
                                .coerceIn(-0.95, 0.95)
                            buf[i] = (sample * Short.MAX_VALUE).toInt().toShort()
                        }
                        track.write(buf, 0, buf.size)
                    }
                    barIdx++
                }
            } catch (_: Exception) {
                // Audio unavailable on headless environment
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun stopBackgroundMusic() {
        musicJob?.cancel()
        musicJob = null
    }

    fun playMove(isX: Boolean, profile: String) {
        if (!enabled) return
        val baseFreq = when (profile) {
            "royal" -> if (isX) 523.25 else 392.00
            "crystal" -> if (isX) 880.0 else 659.25
            "retro" -> if (isX) 440.0 else 330.0
            "soft" -> if (isX) 349.23 else 293.66
            "cosmic" -> if (isX) 698.46 else 466.16
            else -> if (isX) 622.25 else 466.16
        }
        playTone(freqHz = baseFreq, durationMs = 80, volume = 0.24f, square = profile == "retro")
    }

    fun playWin(profile: String) {
        if (!enabled) return
        playVictoryFanfare()
    }

    /**
     * Grand royal trumpet/bell victory fanfare for wins and honor celebrations.
     */
    fun playVictoryFanfare() {
        if (!enabled) return
        val notes = listOf(
            523.25 to 110,  // C5
            659.25 to 110,  // E5
            783.99 to 130,  // G5
            1046.50 to 160, // C6
            783.99 to 110,  // G5
            1046.50 to 340  // C6 triumphant hold
        )
        scope.launch {
            notes.forEach { (freq, dur) ->
                playToneSync(freqHz = freq, durationMs = dur, volume = 0.30f, square = false, harmonic = true)
            }
        }
    }

    fun playBonus() {
        if (!enabled) return
        scope.launch {
            listOf(659.25, 880.0, 1174.66).forEachIndexed { idx, freq ->
                playToneSync(freqHz = freq, durationMs = if (idx == 2) 210 else 80, volume = 0.26f, square = false, harmonic = true)
            }
        }
    }

    fun playRevive() {
        if (!enabled) return
        scope.launch {
            listOf(329.63, 440.0, 587.33, 880.0).forEach { freq ->
                playToneSync(freqHz = freq, durationMs = 95, volume = 0.24f, square = false, harmonic = true)
            }
        }
    }

    fun playDraw() {
        if (!enabled) return
        scope.launch {
            playToneSync(392.0, 120, 0.22f, false)
            playToneSync(329.63, 180, 0.22f, false)
        }
    }

    fun playClick() {
        if (!enabled) return
        playTone(freqHz = 760.0, durationMs = 35, volume = 0.14f, square = false)
    }

    private fun playTone(freqHz: Double, durationMs: Int, volume: Float, square: Boolean) {
        scope.launch {
            playToneSync(freqHz, durationMs, volume, square)
        }
    }

    private fun playToneSync(
        freqHz: Double,
        durationMs: Int,
        volume: Float,
        square: Boolean,
        harmonic: Boolean = false
    ) {
        val sampleRate = 22050
        val count = (sampleRate * durationMs) / 1000
        if (count <= 0) return
        val buffer = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-4.0 * i.toDouble() / count)
            val raw = when {
                square -> if (sin(2.0 * PI * freqHz * t) >= 0.0) 1.0 else -1.0
                harmonic -> 0.72 * sin(2.0 * PI * freqHz * t) + 0.28 * sin(4.0 * PI * freqHz * t)
                else -> sin(2.0 * PI * freqHz * t)
            }
            buffer[i] = (raw * env * volume * Short.MAX_VALUE).toInt().toShort()
        }
        try {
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
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(buffer.size * 2)
                .build()
            track.write(buffer, 0, buffer.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 20L)
            track.release()
        } catch (_: Exception) {
            // Audio unavailable on headless environment
        }
    }
}
