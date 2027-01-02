package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Motor de micro-sonidos sutiles estilo Apple para Nexus Studios (Android).
 * Sintetiza tonos cristalinos muy breves en memoria sin bloquear la UI,
 * respeta el modo silencio/vibración del dispositivo y no interfiere con Nexus Live.
 */
object NexusSoundEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private const val SAMPLE_RATE = 24000

    private fun canPlay(context: Context): Boolean {
        return try {
            val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("ui_sounds_enabled", true)) return false
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
            am.ringerMode == AudioManager.RINGER_MODE_NORMAL && am.mode != AudioManager.MODE_IN_COMMUNICATION
        } catch (_: Exception) {
            false
        }
    }

    fun playAppOpen(context: Context) {
        if (!canPlay(context)) return
        playChord(
            notes = listOf(
                ToneSpec(523.25, 0.0, 0.24, 0.14),
                ToneSpec(659.25, 0.045, 0.26, 0.12),
                ToneSpec(783.99, 0.09, 0.30, 0.10)
            )
        )
    }

    fun playMessageSent(context: Context) {
        if (!canPlay(context)) return
        playChord(
            notes = listOf(
                ToneSpec(680.0, 0.0, 0.09, 0.11),
                ToneSpec(920.0, 0.03, 0.11, 0.09)
            )
        )
    }

    fun playReplyReady(context: Context) {
        if (!canPlay(context)) return
        playChord(
            notes = listOf(
                ToneSpec(587.33, 0.0, 0.16, 0.10),
                ToneSpec(880.0, 0.04, 0.20, 0.08)
            )
        )
    }

    fun playLiveConnect(context: Context) {
        if (!canPlay(context)) return
        playChord(
            notes = listOf(
                ToneSpec(440.0, 0.0, 0.18, 0.13),
                ToneSpec(659.25, 0.05, 0.22, 0.11),
                ToneSpec(880.0, 0.10, 0.26, 0.09)
            )
        )
    }

    fun playLiveEnd(context: Context) {
        if (!canPlay(context)) return
        playChord(
            notes = listOf(
                ToneSpec(659.25, 0.0, 0.14, 0.11),
                ToneSpec(440.0, 0.05, 0.19, 0.10)
            )
        )
    }

    fun playTabSwitch(context: Context) {
        if (!canPlay(context)) return
        playChord(
            notes = listOf(
                ToneSpec(587.33, 0.0, 0.048, 0.07),
                ToneSpec(783.99, 0.02, 0.055, 0.06)
            )
        )
    }

    fun playSuccess(context: Context) {
        if (!canPlay(context)) return
        playChord(
            notes = listOf(
                ToneSpec(587.33, 0.0, 0.12, 0.10),
                ToneSpec(880.0, 0.05, 0.18, 0.11),
                ToneSpec(1174.66, 0.10, 0.22, 0.08)
            )
        )
    }

    fun playNotificationChime(context: Context) {
        if (!canPlay(context)) return
        playChord(
            notes = listOf(
                ToneSpec(880.0, 0.0, 0.14, 0.11),
                ToneSpec(1318.51, 0.08, 0.22, 0.09)
            )
        )
    }

    fun playSoftTap(context: Context) {
        if (!canPlay(context)) return
        playChord(
            notes = listOf(
                ToneSpec(760.0, 0.0, 0.045, 0.07)
            )
        )
    }

    private data class ToneSpec(
        val freqHz: Double,
        val delaySec: Double,
        val durationSec: Double,
        val gain: Double
    )

    private fun playChord(notes: List<ToneSpec>) {
        scope.launch {
            try {
                val totalSec = notes.maxOf { it.delaySec + it.durationSec } + 0.02
                val totalSamples = (totalSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
                val pcm = ShortArray(totalSamples)

                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / SAMPLE_RATE
                    var sample = 0.0
                    for (n in notes) {
                        val local = t - n.delaySec
                        if (local >= 0.0 && local <= n.durationSec) {
                            val attack = (local / 0.008).coerceIn(0.0, 1.0)
                            val decay = exp(-local * (5.8 / n.durationSec))
                            val env = attack * decay
                            val fundamental = sin(2.0 * PI * n.freqHz * local)
                            val overtone = 0.22 * sin(2.0 * PI * (n.freqHz * 2.0) * local)
                            sample += (fundamental + overtone) * env * n.gain
                        }
                    }
                    val clamped = sample.coerceIn(-0.95, 0.95)
                    pcm[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
                }

                val byteLen = pcm.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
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
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(byteLen)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep((totalSec * 1000).toLong() + 40L)
                track.stop()
                track.release()
            } catch (_: Exception) {
                // Silencioso si el hardware de audio está ocupado
            }
        }
    }
}
