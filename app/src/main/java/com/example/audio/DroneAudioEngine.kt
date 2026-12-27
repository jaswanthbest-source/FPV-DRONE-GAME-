package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural PCM audio engine with brushless motor harmonics, prop wash wind,
 * subtle rainforest/storm rain patter, light bark-brush bounce tap, ring chimes, and crash SFX.
 */
class DroneAudioEngine {

    private val sampleRate = 22050
    private val bufferSamples = 512

    @Volatile private var running = false
    @Volatile private var muted = false
    @Volatile private var targetThrottle = 0f
    @Volatile private var targetSpeed = 0f
    @Volatile private var motorActive = false
    @Volatile private var targetRain = 0f

    @Volatile private var pendingRingFreq = 0f
    @Volatile private var pendingFinishFanfare = false
    @Volatile private var pendingCrashSfx = false
    @Volatile private var pendingBrushSfx = false

    private var audioThread: Thread? = null
    private var track: AudioTrack? = null

    fun setMuted(isMuted: Boolean) { muted = isMuted }

    fun updateTelemetry(throttle: Float, speedMps: Float, active: Boolean, stormRain: Float = 0f) {
        targetThrottle = throttle.coerceIn(0f, 1f)
        targetSpeed = speedMps.coerceIn(0f, 45f)
        motorActive = active
        targetRain = stormRain.coerceIn(0f, 1f)
    }

    fun playRingChime(ringIndex: Int) {
        val notes = floatArrayOf(523.25f, 587.33f, 659.25f, 783.99f, 880.0f, 1046.5f, 1174.66f, 1318.51f, 1567.98f, 1760.0f)
        pendingRingFreq = notes[ringIndex.coerceIn(0, notes.lastIndex)]
    }

    fun playBrushTap() { pendingBrushSfx = true }
    fun playFinishFanfare() { pendingFinishFanfare = true }
    fun playCrash() { pendingCrashSfx = true }

    fun start() {
        if (running) return
        running = true

        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(bufferSamples * 4)

        val audioTrack = try {
            AudioTrack.Builder()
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
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(minBuf)
                .build()
        } catch (_: Throwable) {
            running = false
            return
        }
        track = audioTrack
        audioTrack.play()

        audioThread = Thread({
            val pcm = ShortArray(bufferSamples)
            val twoPiOverSr = (2.0 * PI / sampleRate).toFloat()

            var p1 = 0f; var p2 = 0f; var p3 = 0f; var p4 = 0f
            var smoothedThr = 0f; var smoothedSpd = 0f; var smoothedRain = 0f
            var motorGain = 0f; var windLp = 0f; var rainLp = 0f

            var chimeEnv = 0f; var chimeFreq = 660f; var chimePhase = 0f; var chimePhase2 = 0f
            var brushEnv = 0f; var brushPhase = 0f
            var crashEnv = 0f; var crashPhase = 0f
            var fanfareTime = -1f; var fp1 = 0f; var fp2 = 0f; var fp3 = 0f
            val rng = Random(42)

            while (running) {
                if (pendingRingFreq > 0f) {
                    chimeFreq = pendingRingFreq; pendingRingFreq = 0f
                    chimeEnv = 1.0f; chimePhase = 0f; chimePhase2 = 0f
                }
                if (pendingBrushSfx) {
                    pendingBrushSfx = false; brushEnv = 1.0f; brushPhase = 0f
                }
                if (pendingCrashSfx) {
                    pendingCrashSfx = false; crashEnv = 1.0f; crashPhase = 0f
                }
                if (pendingFinishFanfare) {
                    pendingFinishFanfare = false; fanfareTime = 0f
                    fp1 = 0f; fp2 = 0f; fp3 = 0f
                }

                val thr = targetThrottle
                val spd = targetSpeed
                val rain = targetRain
                val targetGain = if (!muted && motorActive) 1.0f else 0.0f
                val dtPerSample = 1f / sampleRate

                for (i in 0 until bufferSamples) {
                    smoothedThr += (thr - smoothedThr) * 0.0028f
                    smoothedSpd += (spd - smoothedSpd) * 0.0020f
                    smoothedRain += (rain - smoothedRain) * 0.0012f
                    motorGain += (targetGain - motorGain) * 0.0035f

                    var sample = 0f
                    if (motorGain > 0.002f) {
                        val baseHz = 115f + smoothedThr * 425f + smoothedSpd * 3.8f
                        p1 += baseHz * 0.985f * twoPiOverSr
                        p2 += baseHz * 1.008f * twoPiOverSr
                        p3 += baseHz * 1.022f * twoPiOverSr
                        p4 += baseHz * 0.971f * twoPiOverSr
                        if (p1 > 628f) p1 -= 628f
                        if (p2 > 628f) p2 -= 628f
                        if (p3 > 628f) p3 -= 628f
                        if (p4 > 628f) p4 -= 628f

                        val fundamental = (sin(p1) + sin(p2) + sin(p3) + sin(p4)) * 0.25f
                        val harmonic2 = (sin(p1 * 2f) + sin(p2 * 2f)) * 0.17f
                        val bladeHum = sin(p3 * 3f) * (0.04f + 0.08f * smoothedThr)
                        sample += (fundamental + harmonic2 + bladeHum) * (0.07f + 0.19f * smoothedThr) * motorGain
                    }

                    val white = rng.nextFloat() * 2f - 1f
                    windLp += (white - windLp) * (0.045f + (smoothedSpd / 40f).coerceIn(0f, 1f) * 0.24f)
                    if (!muted) {
                        sample += windLp * ((if (motorActive) 0.024f else 0.030f) + (smoothedSpd / 34f).coerceIn(0f, 1f) * 0.16f * motorGain)
                        if (smoothedRain > 0.02f) {
                            rainLp += (white - rainLp) * 0.34f
                            sample += (white * 0.32f + rainLp * 0.68f) * smoothedRain * 0.11f
                        }
                    }

                    if (!muted && brushEnv > 0.004f) {
                        brushPhase += (135f + 85f * brushEnv) * twoPiOverSr
                        sample += (sin(brushPhase) * 0.55f + white * 0.35f) * brushEnv * 0.24f
                        brushEnv *= 0.9986f
                    }

                    if (!muted && chimeEnv > 0.002f) {
                        chimePhase += chimeFreq * twoPiOverSr
                        chimePhase2 += chimeFreq * 1.5f * twoPiOverSr
                        sample += (sin(chimePhase) * 0.65f + sin(chimePhase2) * 0.28f) * chimeEnv * 0.26f
                        chimeEnv *= 0.99972f
                    }

                    if (!muted && crashEnv > 0.003f) {
                        crashPhase += (48f + 95f * crashEnv * crashEnv) * twoPiOverSr
                        sample += (sin(crashPhase) * 0.68f + white * 0.48f * exp(-(1f - crashEnv) * 4f)) * crashEnv * 0.42f
                        crashEnv *= 0.99955f
                    }

                    if (!muted && fanfareTime >= 0f) {
                        fanfareTime += dtPerSample
                        val env = exp(-fanfareTime * 1.8f)
                        if (env < 0.004f) fanfareTime = -1f
                        else {
                            fp1 += 523.25f * twoPiOverSr; fp2 += 659.25f * twoPiOverSr; fp3 += 783.99f * twoPiOverSr
                            sample += ((sin(fp1) + sin(fp2) + sin(fp3)) * 0.33f) * env * 0.28f
                        }
                    }

                    pcm[i] = (sample.coerceIn(-0.95f, 0.95f) * 32767f).toInt().toShort()
                }
                try { audioTrack.write(pcm, 0, bufferSamples) } catch (_: Throwable) { break }
            }
        }, "DroneAudioThread").apply { priority = Thread.MAX_PRIORITY - 1; start() }
    }

    fun stop() {
        running = false
        try { audioThread?.join(250) } catch (_: InterruptedException) {}
        audioThread = null
        try { track?.stop(); track?.release() } catch (_: Throwable) {}
        track = null
    }
}
