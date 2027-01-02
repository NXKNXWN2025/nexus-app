package com.example.ai

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.ui.components.LiveAudioSpectrum
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sqrt

/**
 * Motor de audio bidireccional NO bloqueante y de baja latencia para Áurea:
 * - Captura: 16 kHz, Mono, PCM 16-bit LE con AEC/NS nativos y respaldo automático a MIC.
 * - Reproducción: 24 kHz, Mono, PCM 16-bit LE en un hilo dedicado vía Channel con
 *   pre-buffer suave de 140 ms y control temporal monotónico (el micrófono jamás queda mudo).
 * - Compatibilidad Android 12+ (`setCommunicationDevice`) + versiones anteriores (`isSpeakerphoneOn`).
 */
class LiveAudioEngine(
    private val context: Context,
    private val onAudioDataCaptured: (ByteArray) -> Unit,
    private val onUserLevel: (Float) -> Unit = {},
    private val onAiLevel: (Float) -> Unit = {},
    private val onUserSpectrum: (LiveAudioSpectrum) -> Unit = {},
    private val onAiSpectrum: (LiveAudioSpectrum) -> Unit = {},
    private val onAiSpeakingChanged: (Boolean) -> Unit = {},
    private val onAudioError: (String) -> Unit = {},
    private val onUserVoiceCentroidHz: (Float) -> Unit = {}
) {
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var recordingJob: Job? = null
    private var playbackJob: Job? = null
    private var playbackChannel: Channel<ByteArray>? = null

    private var previousAudioMode: Int? = null
    private var previousSpeakerphone: Boolean? = null

    @Volatile
    var isMuted: Boolean = false

    @Volatile
    private var usingExternalHeadset: Boolean = false

    @Volatile
    private var aiSpeakingUntilMs: Long = 0L

    @Volatile
    private var isAiSpeakingReported: Boolean = false

    private val echoTailMs: Long = 120L
    private val prebufferTargetBytes = 24000 * 2 * 140 / 1000 // ~140 ms de PCM 24 kHz

    private val inputSampleRate = 16000
    private val outputSampleRate = 24000
    private val captureChunkBytes = 3200 // 100 ms de PCM 16 kHz 16-bit mono

    fun startRecording() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            onAudioError("Permite el acceso al micrófono para iniciar la sesión de voz.")
            return
        }
        stopRecording()

        val minBuf = AudioRecord.getMinBufferSize(
            inputSampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) {
            onAudioError("No se pudo inicializar el micrófono en este dispositivo.")
            return
        }
        val bufferSize = maxOf(minBuf * 2, captureChunkBytes * 2)

        val record = createAudioRecordWithFallback(bufferSize) ?: run {
            onAudioError("El micrófono está ocupado o no disponible.")
            return
        }

        try {
            val sessionId = record.audioSessionId
            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
            }
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = NoiseSuppressor.create(sessionId)?.apply { enabled = true }
            }
        } catch (_: Exception) {}

        audioRecord = record
        try {
            record.startRecording()
        } catch (_: Exception) {
            stopRecording()
            onAudioError("No se pudo iniciar la captura de voz.")
            return
        }

        recordingJob = engineScope.launch {
            val buffer = ByteArray(captureChunkBytes)
            while (isActive) {
                val read = try {
                    audioRecord?.read(buffer, 0, buffer.size) ?: -1
                } catch (_: Exception) {
                    -1
                }
                if (read > 0) {
                    val now = System.currentTimeMillis()
                    val inEchoWindow = !usingExternalHeadset && now < (aiSpeakingUntilMs + echoTailMs)
                    if (isMuted) {
                        onUserLevel(0f)
                        onUserSpectrum(LiveAudioSpectrum())
                    } else {
                        val data = buffer.copyOf(read)
                        val spec = computePcm16Spectrum(data, inputSampleRate, boost = 6.5f)
                        if (!inEchoWindow) {
                            onUserLevel(spec.level)
                            onUserSpectrum(spec)
                            if (spec.level > 0.08f) {
                                val centroid = computePcm16VoiceCentroidHz(data, inputSampleRate)
                                if (centroid >= 85f) {
                                    onUserVoiceCentroidHz(centroid)
                                }
                            }
                            onAudioDataCaptured(data)
                        } else if (spec.level > 0.55f) {
                            // Barge-in claro del usuario: deja pasar la voz real
                            onUserLevel(spec.level)
                            onUserSpectrum(spec)
                            onAudioDataCaptured(data)
                        } else {
                            // Mantener reloj VAD continuo enviando silencio PCM durante la ventana de eco
                            onAudioDataCaptured(ByteArray(read))
                        }
                    }
                } else if (read < 0) {
                    break
                }
            }
        }
    }

    private fun createAudioRecordWithFallback(bufferSize: Int): AudioRecord? {
        val sources = listOf(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            MediaRecorder.AudioSource.MIC
        )
        for (source in sources) {
            val rec = try {
                AudioRecord(
                    source,
                    inputSampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
            } catch (_: Exception) {
                null
            }
            if (rec != null && rec.state == AudioRecord.STATE_INITIALIZED) {
                return rec
            }
            try {
                rec?.release()
            } catch (_: Exception) {}
        }
        return null
    }

    fun stopRecording() {
        recordingJob?.cancel()
        recordingJob = null
        try {
            echoCanceler?.release()
        } catch (_: Exception) {}
        echoCanceler = null
        try {
            noiseSuppressor?.release()
        } catch (_: Exception) {}
        noiseSuppressor = null
        try {
            audioRecord?.stop()
        } catch (_: Exception) {}
        try {
            audioRecord?.release()
        } catch (_: Exception) {}
        audioRecord = null
    }

    @Suppress("DEPRECATION")
    private fun configureAudioRoutingForVoice() {
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (previousAudioMode == null) {
                previousAudioMode = am.mode
                previousSpeakerphone = am.isSpeakerphoneOn
            }
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            val outputs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            } else emptyArray()
            val hasExternalHeadset = outputs.any {
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET
            }
            usingExternalHeadset = hasExternalHeadset
            if (!hasExternalHeadset) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val speaker = am.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    }
                    if (speaker != null) {
                        am.setCommunicationDevice(speaker)
                    } else {
                        am.isSpeakerphoneOn = true
                    }
                } else {
                    am.isSpeakerphoneOn = true
                }
            }
        } catch (_: Exception) {}
    }

    @Suppress("DEPRECATION")
    private fun restoreAudioRouting() {
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                try {
                    am.clearCommunicationDevice()
                } catch (_: Exception) {}
            }
            previousAudioMode?.let { am.mode = it }
            previousSpeakerphone?.let { am.isSpeakerphoneOn = it }
        } catch (_: Exception) {}
        previousAudioMode = null
        previousSpeakerphone = null
    }

    private fun reportSpeaking(speaking: Boolean) {
        if (isAiSpeakingReported != speaking) {
            isAiSpeakingReported = speaking
            onAiSpeakingChanged(speaking)
        }
    }

    fun startPlayback() {
        stopPlayback()
        configureAudioRoutingForVoice()

        val minBuf = AudioTrack.getMinBufferSize(
            outputSampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        // Buffer estable (~250-350 ms) sin provocar retraso ni bloqueo largo de AudioTrack.write()
        val bufferSize = maxOf(minBuf * 3, 14400)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(outputSampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Exception) {
            null
        } ?: run {
            restoreAudioRouting()
            onAudioError("No se pudo inicializar el altavoz para la sesión de voz.")
            return
        }

        audioTrack = track
        try {
            track.play()
        } catch (_: Exception) {
            stopPlayback()
            return
        }

        val channel = Channel<ByteArray>(capacity = 128, onBufferOverflow = BufferOverflow.DROP_OLDEST)
        playbackChannel = channel
        aiSpeakingUntilMs = 0L
        isAiSpeakingReported = false

        playbackJob = engineScope.launch {
            val prebuffer = java.io.ByteArrayOutputStream()
            var prebuffering = true
            while (isActive) {
                val first: ByteArray? = if (prebuffering) {
                    val res = channel.receiveCatching()
                    if (res.isClosed) break
                    res.getOrNull()
                } else {
                    var closed = false
                    val item = kotlinx.coroutines.withTimeoutOrNull(360L) {
                        val res = channel.receiveCatching()
                        if (res.isClosed) {
                            closed = true
                            null
                        } else {
                            res.getOrNull()
                        }
                    }
                    if (closed) break
                    item
                }
                if (first == null) {
                    if (System.currentTimeMillis() >= aiSpeakingUntilMs) {
                        reportSpeaking(false)
                    }
                    prebuffer.reset()
                    prebuffering = true
                    continue
                }

                val payload: ByteArray
                if (prebuffering) {
                    prebuffer.write(first)
                    while (prebuffer.size() < prebufferTargetBytes && isActive) {
                        var closed = false
                        val extra = kotlinx.coroutines.withTimeoutOrNull(110L) {
                            val res = channel.receiveCatching()
                            if (res.isClosed) {
                                closed = true
                                null
                            } else {
                                res.getOrNull()
                            }
                        }
                        if (closed || extra == null) break
                        prebuffer.write(extra)
                    }
                    payload = prebuffer.toByteArray()
                    prebuffer.reset()
                    prebuffering = false
                } else {
                    payload = first
                }

                val durationMs = ((payload.size / 2) * 1000L) / outputSampleRate
                val now = System.currentTimeMillis()
                aiSpeakingUntilMs = maxOf(now, aiSpeakingUntilMs) + maxOf(1L, durationMs)
                reportSpeaking(true)
                val spec = computePcm16Spectrum(payload, outputSampleRate, boost = 5.2f)
                onAiLevel(spec.level)
                onAiSpectrum(spec)
                try {
                    audioTrack?.write(payload, 0, payload.size)
                } catch (_: Exception) {}
            }
        }
    }

    /** Encola audio en milisegundos sin bloquear jamás el hilo WebSocket. */
    fun playAudio(pcmData: ByteArray) {
        if (pcmData.size < 4) return
        playbackChannel?.trySend(pcmData)
    }

    fun flushPlayback() {
        val now = System.currentTimeMillis()
        // En altavoz, si realmente sigue saliendo audio de Áurea, evita auto-corte por eco
        if (!usingExternalHeadset && now < aiSpeakingUntilMs) return
        forceInterruptPlayback()
    }

    /** Interrupción inmediata iniciada por el usuario (ideal en altavoz sin audífonos). */
    fun forceInterruptPlayback() {
        val now = System.currentTimeMillis()
        val ch = playbackChannel
        if (ch != null) {
            while (ch.tryReceive().isSuccess) {
                // vaciar cola pendiente al interrumpir
            }
        }
        aiSpeakingUntilMs = now
        reportSpeaking(false)
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.play()
        } catch (_: Exception) {}
    }

    fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        playbackChannel?.close()
        playbackChannel = null
        aiSpeakingUntilMs = 0L
        reportSpeaking(false)
        try {
            audioTrack?.stop()
        } catch (_: Exception) {}
        try {
            audioTrack?.flush()
        } catch (_: Exception) {}
        try {
            audioTrack?.release()
        } catch (_: Exception) {}
        audioTrack = null
        restoreAudioRouting()
    }

    /** Calcula RMS + 3 bandas espectrales (graves/medios/agudos) con filtros Goertzel ligeros. */
    private fun computePcm16Spectrum(pcmBytes: ByteArray, sampleRate: Int, boost: Float): LiveAudioSpectrum {
        val sampleCount = pcmBytes.size / 2
        if (sampleCount <= 0) return LiveAudioSpectrum()
        var sum = 0.0
        val samples = FloatArray(minOf(sampleCount, 512))
        var i = 0
        var sIdx = 0
        while (i + 1 < pcmBytes.size) {
            val lo = pcmBytes[i].toInt() and 0xFF
            val hi = pcmBytes[i + 1].toInt()
            val sample = ((hi shl 8) or lo).toShort()
            val normalized = (sample / 32768.0).toFloat()
            sum += normalized * normalized
            if (sIdx < samples.size) {
                samples[sIdx] = normalized
                sIdx++
            }
            i += 2
        }
        val rms = sqrt(sum / sampleCount).toFloat()
        val level = (rms * boost).coerceIn(0f, 1f)
        val n = sIdx
        if (n < 32) return LiveAudioSpectrum(level, level * 0.8f, level * 0.6f, level * 0.4f)

        val lowMag = (goertzel(samples, n, 130f, sampleRate) + goertzel(samples, n, 240f, sampleRate)) * 0.5f
        val midMag = (goertzel(samples, n, 600f, sampleRate) + goertzel(samples, n, 1200f, sampleRate)) * 0.5f
        val highMag = (goertzel(samples, n, 2600f, sampleRate) + goertzel(samples, n, 4400f, sampleRate)) * 0.5f

        return LiveAudioSpectrum(
            level = level,
            low = (lowMag * boost * 2.2f).coerceIn(0f, 1f),
            mid = (midMag * boost * 2.8f).coerceIn(0f, 1f),
            high = (highMag * boost * 4.2f).coerceIn(0f, 1f)
        )
    }

    private fun goertzel(samples: FloatArray, count: Int, targetHz: Float, sampleRate: Int): Float {
        if (targetHz >= sampleRate * 0.48f) return 0f
        val omega = (2.0 * PI * targetHz) / sampleRate
        val coeff = 2.0 * cos(omega)
        var sPrev = 0.0
        var sPrev2 = 0.0
        for (i in 0 until count) {
            val s = samples[i] + coeff * sPrev - sPrev2
            sPrev2 = sPrev
            sPrev = s
        }
        val power = sPrev2 * sPrev2 + sPrev * sPrev - coeff * sPrev * sPrev2
        return (sqrt(maxOf(0.0, power)) / count).toFloat()
    }

    /** Estima el centroide vocal (Hz) en la banda fundamental/formante baja con 6 filtros Goertzel. */
    private fun computePcm16VoiceCentroidHz(pcmBytes: ByteArray, sampleRate: Int): Float {
        val sampleCount = pcmBytes.size / 2
        if (sampleCount < 64) return 0f
        val n = minOf(sampleCount, 512)
        val samples = FloatArray(n)
        var i = 0
        var sIdx = 0
        while (i + 1 < pcmBytes.size && sIdx < n) {
            val lo = pcmBytes[i].toInt() and 0xFF
            val hi = pcmBytes[i + 1].toInt()
            val sample = ((hi shl 8) or lo).toShort()
            samples[sIdx] = (sample / 32768.0).toFloat()
            sIdx++
            i += 2
        }
        val freqs = floatArrayOf(110f, 165f, 230f, 320f, 480f, 720f)
        var weightedSum = 0f
        var magSum = 0f
        for (hz in freqs) {
            val mag = goertzel(samples, sIdx, hz, sampleRate)
            weightedSum += hz * mag
            magSum += mag
        }
        return if (magSum > 0.002f) weightedSum / magSum else 0f
    }
}
