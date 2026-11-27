package com.freelauncher.app.ui.util

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin

/**
 * Lightweight procedural ambient sound generator for Mindful Pause.
 * Plays a soft warm harmonic drone synced gently with breathing cadence.
 */
class SoothingAudioPlayer {

    @Volatile
    private var isRunning = false
    private var thread: Thread? = null
    private var audioTrack: AudioTrack? = null

    fun start() {
        if (isRunning) return
        isRunning = true
        thread = Thread {
            val sampleRate = 22050
            val bufferSamples = 2048
            val minBuf = try {
                AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(bufferSamples * 2)
            } catch (_: Throwable) {
                return@Thread
            }

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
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
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Throwable) {
                null
            } ?: return@Thread

            audioTrack = track
            try {
                track.play()
                val samples = ShortArray(bufferSamples)
                var phase1 = 0.0
                var phase2 = 0.0
                var phase3 = 0.0
                var lfoPhase = 0.0
                var sampleIndex = 0L
                val twoPi = 2.0 * PI
                val inc1 = twoPi * 216.0 / sampleRate
                val inc2 = twoPi * 324.0 / sampleRate
                val inc3 = twoPi * 432.0 / sampleRate
                val lfoInc = twoPi * 0.16 / sampleRate

                while (isRunning) {
                    for (i in 0 until bufferSamples) {
                        val fadeIn = ((sampleIndex++) / (sampleRate * 1.1)).coerceIn(0.0, 1.0)
                        val breathMod = 0.55 + 0.45 * sin(lfoPhase)
                        val wave = (
                            0.52 * sin(phase1) +
                                0.30 * sin(phase2) +
                                0.18 * sin(phase3)
                            ) * breathMod * fadeIn * 0.14
                        samples[i] = (wave * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
                        phase1 = (phase1 + inc1) % twoPi
                        phase2 = (phase2 + inc2) % twoPi
                        phase3 = (phase3 + inc3) % twoPi
                        lfoPhase = (lfoPhase + lfoInc) % twoPi
                    }
                    if (!isRunning) break
                    track.write(samples, 0, bufferSamples)
                }
            } catch (_: Throwable) {
            } finally {
                try {
                    track.pause()
                    track.flush()
                    track.release()
                } catch (_: Throwable) {}
                if (audioTrack === track) audioTrack = null
            }
        }.apply {
            isDaemon = true
            name = "MindfulPauseAudio"
            start()
        }
    }

    fun stop() {
        isRunning = false
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        } catch (_: Throwable) {}
        audioTrack = null
        try {
            thread?.interrupt()
        } catch (_: Throwable) {}
        thread = null
    }
}
