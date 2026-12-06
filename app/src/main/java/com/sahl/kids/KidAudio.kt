package com.sahl.kids

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Offline synthesized soft toddler-friendly sound effects and gentle haptics.
 * Uses AudioTrack with smooth attack/decay envelopes and capped amplitude so
 * tones never clip or startle a toddler.
 */
class KidAudio(private val context: Context) {
    private val executor = Executors.newSingleThreadExecutor()

    @Volatile
    var soundEnabled: Boolean = true

    @Volatile
    var hapticsEnabled: Boolean = true

    fun tapHaptic(strong: Boolean = false) {
        if (!hapticsEnabled) return
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (!vibrator.hasVibrator()) return
            val duration = if (strong) 28L else 16L
            val amplitude = if (strong) 90 else 50
            vibrator.vibrate(VibrationEffect.createOneShot(duration, amplitude))
        } catch (_: Exception) {
        }
    }

    /** Clean soft xylophone sine note with smooth attack and warm exponential decay. */
    fun playNote(freqHz: Double, durationMs: Int = 340, volume: Double = 0.24) {
        if (!soundEnabled) return
        executor.execute {
            playPcm(synthesizeSine(freqHz, durationMs, volume, overtone = 0.14))
        }
    }

    /** Soft dual-tone keypad chime for Toy Phone. */
    fun playKeypadTone(digit: Int) {
        if (!soundEnabled) return
        val freqs = doubleArrayOf(
            523.25, // 0
            261.63, // 1
            293.66, // 2
            329.63, // 3
            349.23, // 4
            392.00, // 5
            440.00, // 6
            493.88, // 7
            587.33, // 8
            659.25  // 9
        )
        val base = freqs[digit.coerceIn(0, freqs.lastIndex)]
        executor.execute {
            playPcm(synthesizeDualTone(base, base * 1.5, 160, 0.20))
        }
    }

    /** Playful soft ring chime for Toy Phone calling screen. */
    fun playRingChime() {
        if (!soundEnabled) return
        executor.execute {
            val first = synthesizeSine(587.33, 170, 0.18, overtone = 0.1)
            val gap = ShortArray(SAMPLE_RATE / 12)
            val second = synthesizeSine(783.99, 220, 0.18, overtone = 0.1)
            val combined = ShortArray(first.size + gap.size + second.size)
            first.copyInto(combined, 0)
            gap.copyInto(combined, first.size)
            second.copyInto(combined, first.size + gap.size)
            playPcm(combined)
        }
    }

    /** Gentle pop/click for Busy Board switches, buttons, and bubbles. */
    fun playPop(high: Boolean = true) {
        if (!soundEnabled) return
        val startFreq = if (high) 520.0 else 360.0
        val endFreq = if (high) 860.0 else 240.0
        executor.execute {
            playPcm(synthesizeSweep(startFreq, endFreq, 95, 0.20))
        }
    }

    /** Soft toy camera shutter click. */
    fun playShutterClick() {
        if (!soundEnabled) return
        executor.execute {
            playPcm(synthesizeSweep(900.0, 280.0, 65, 0.22))
        }
    }

    private fun synthesizeSine(freqHz: Double, durationMs: Int, volume: Double, overtone: Double): ShortArray {
        val count = (SAMPLE_RATE * durationMs / 1000).coerceAtLeast(1)
        val samples = ShortArray(count)
        val attackSamples = (SAMPLE_RATE * 0.012).toInt().coerceAtLeast(1)
        val cappedVol = volume.coerceIn(0.0, 0.30)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = if (i < attackSamples) {
                i.toDouble() / attackSamples
            } else {
                exp(-4.5 * (i - attackSamples).toDouble() / count)
            }
            val wave = sin(2.0 * PI * freqHz * t) + overtone * sin(2.0 * PI * freqHz * 2.0 * t)
            val normalized = (wave / (1.0 + overtone)) * env * cappedVol
            samples[i] = (normalized * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return samples
    }

    private fun synthesizeDualTone(f1: Double, f2: Double, durationMs: Int, volume: Double): ShortArray {
        val count = (SAMPLE_RATE * durationMs / 1000).coerceAtLeast(1)
        val samples = ShortArray(count)
        val attackSamples = (SAMPLE_RATE * 0.010).toInt().coerceAtLeast(1)
        val cappedVol = volume.coerceIn(0.0, 0.28)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = if (i < attackSamples) {
                i.toDouble() / attackSamples
            } else {
                exp(-3.5 * (i - attackSamples).toDouble() / count)
            }
            val wave = 0.65 * sin(2.0 * PI * f1 * t) + 0.35 * sin(2.0 * PI * f2 * t)
            samples[i] = (wave * env * cappedVol * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return samples
    }

    private fun synthesizeSweep(startHz: Double, endHz: Double, durationMs: Int, volume: Double): ShortArray {
        val count = (SAMPLE_RATE * durationMs / 1000).coerceAtLeast(1)
        val samples = ShortArray(count)
        val cappedVol = volume.coerceIn(0.0, 0.26)
        var phase = 0.0
        for (i in 0 until count) {
            val progress = i.toDouble() / count
            val freq = startHz + (endHz - startHz) * progress
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = sin(PI * progress)
            samples[i] = (sin(phase) * env * cappedVol * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return samples
    }

    private fun playPcm(pcm: ShortArray) {
        var track: AudioTrack? = null
        try {
            val byteLen = pcm.size * 2
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(byteLen)
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            val sleepMs = (pcm.size * 1000L / SAMPLE_RATE) + 30L
            Thread.sleep(sleepMs)
        } catch (_: Exception) {
        } finally {
            try {
                track?.stop()
                track?.release()
            } catch (_: Exception) {
            }
        }
    }

    fun release() {
        executor.shutdownNow()
    }

    companion object {
        private const val SAMPLE_RATE = 22050
    }
}
