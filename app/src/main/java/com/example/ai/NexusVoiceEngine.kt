package com.example.ai

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * NexusVoiceEngine — Motor TTS unificado y centralizado para Nexus AI.
 *
 * Gestiona la jerarquía de síntesis:
 *   1. Cartesia API  (principal — latencia ~90ms, calidad premium)
 *   2. OpenAI TTS    (fallback — voz "nova" en español, muy natural)
 *   3. Android TTS   (último recurso — solo sin internet)
 *
 * Características:
 * - Cola de reproducción con mutex para evitar superposición
 * - Cancelación limpia al recibir nueva solicitud
 * - Feedback háptico configurable
 * - Estado observable [isPlaying] para actualizar la UI
 */
class NexusVoiceEngine(private val context: Context) : TextToSpeech.OnInitListener {

    companion object {
        private const val TAG = "NexusVoiceEngine"
        private const val AUDIO_CACHE_FILE = "nexus_tts_chunk.wav"
    }

    // ─── Estado observable ────────────────────────────────────────────────────
    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentEngine = MutableStateFlow("Cartesia")
    val currentEngine: StateFlow<String> = _currentEngine.asStateFlow()

    // ─── Internos ─────────────────────────────────────────────────────────────
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val playbackMutex = Mutex()
    private var currentJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null

    // Android TTS como último recurso
    private var androidTts: TextToSpeech? = null
    private var isTtsInitialized = false
    private var pendingText: String? = null

    init {
        try {
            androidTts = TextToSpeech(context, this)
        } catch (e: Exception) {
            Log.e(TAG, "Error inicializando Android TTS: ${e.message}")
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = androidTts?.setLanguage(Locale("es", "ES"))
            if (result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED) {
                isTtsInitialized = true

                // Buscar la mejor voz neural disponible
                try {
                    val voices = androidTts?.voices
                    val bestVoice = voices
                        ?.filter { it.locale.language == "es" }
                        ?.sortedWith(
                            compareByDescending<android.speech.tts.Voice> {
                                it.name.contains("neural", ignoreCase = true)
                            }.thenByDescending {
                                it.name.contains("network", ignoreCase = true)
                            }.thenByDescending {
                                it.name.contains("-x-")
                            }
                        )
                        ?.firstOrNull()
                    if (bestVoice != null) {
                        androidTts?.voice = bestVoice
                        Log.d(TAG, "Voz Android TTS seleccionada: ${bestVoice.name}")
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "No se pudo seleccionar voz neural: ${e.message}")
                }

                androidTts?.setPitch(1.05f)
                androidTts?.setSpeechRate(0.95f)

                androidTts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) { _isPlaying.value = true }
                    override fun onDone(utteranceId: String?) { _isPlaying.value = false }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { _isPlaying.value = false }
                })

                pendingText?.let { text ->
                    speakWithAndroidTts(text)
                    pendingText = null
                }
            }
        }
    }

    // ─── API Pública ──────────────────────────────────────────────────────────

    /**
     * Sintetiza texto con voz. Cancela cualquier reproducción activa.
     *
     * @param text      Texto a sintetizar (ya sanitizado)
     * @param voiceId   Voice ID de Cartesia. Si es nulo, usa el guardado en prefs.
     * @param speed     Velocidad (0.5 – 2.0). Por defecto, desde prefs.
     * @param volume    Volumen (0.0 – 1.5). Por defecto, desde prefs.
     * @param onStart   Callback cuando empieza la reproducción
     * @param onDone    Callback cuando termina la reproducción
     */
    fun speak(
        text: String,
        voiceId: String? = null,
        speed: Float? = null,
        volume: Float? = null,
        onStart: () -> Unit = {},
        onDone: () -> Unit = {}
    ) {
        val cleanText = sanitize(text)
        if (cleanText.isBlank()) return

        // Cancelar reproducción activa inmediatamente
        cancelCurrent()

        currentJob = scope.launch {
            playbackMutex.withLock {
                _isPlaying.value = true
                onStart()
                triggerHaptic()

                val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
                val resolvedVoiceId = voiceId
                    ?: prefs.getString("cartesia_voice_id", NexusVoice.NEXUS_CLASSIC.id)
                    ?: NexusVoice.NEXUS_CLASSIC.id
                val resolvedSpeed = speed ?: prefs.getFloat("cartesia_speed", 1.0f)
                val resolvedVolume = volume ?: prefs.getFloat("cartesia_volume", 1.0f)

                val spoke = tryCartesia(cleanText, resolvedVoiceId, resolvedSpeed.toDouble(), resolvedVolume.toDouble())
                val spokeOAI = if (!spoke) tryOpenAiTts(cleanText) else false

                if (!spoke && !spokeOAI) {
                    speakWithAndroidTts(cleanText)
                } else {
                    _isPlaying.value = false
                    onDone()
                }
                if (!spoke && !spokeOAI) {
                    // Android TTS callback maneja onDone
                    onDone()
                }
            }
        }
    }

    /** Detiene inmediatamente cualquier audio en curso. */
    fun stop() {
        cancelCurrent()
    }

    /** Libera todos los recursos. Llamar desde onCleared() del ViewModel. */
    fun release() {
        cancelCurrent()
        try { androidTts?.shutdown() } catch (e: Exception) { /* ignorar */ }
        androidTts = null
    }

    // ─── Cartesia ─────────────────────────────────────────────────────────────

    private suspend fun tryCartesia(
        text: String,
        voiceId: String,
        speed: Double,
        volume: Double
    ): Boolean {
        return try {
            val apiKey = CartesiaClient.getApiKey()
            if (apiKey.isBlank()) return false

            val request = CartesiaRequest(
                transcript = text,
                voice = CartesiaVoice(id = voiceId),
                output_format = CartesiaOutputFormat(
                    container = "wav",
                    encoding = "pcm_s16le",
                    sample_rate = 44100
                ),
                generation_config = CartesiaGenerationConfig(speed = speed, volume = volume)
            )

            val response = withContext(Dispatchers.IO) {
                CartesiaClient.api.synthesizeSpeech(
                    apiKey = apiKey,
                    version = "2024-06-10",
                    request = request
                )
            }

            if (!response.isSuccessful) {
                Log.w(TAG, "Cartesia HTTP ${response.code()}: ${response.errorBody()?.string()}")
                return false
            }

            val audioBytes = withContext(Dispatchers.IO) {
                response.body()?.bytes()
            } ?: return false

            _currentEngine.value = "Nexus Voice"
            playAudioBytes(audioBytes)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Cartesia falló: ${e.message}")
            false
        }
    }

    // ─── OpenAI TTS ───────────────────────────────────────────────────────────

    private suspend fun tryOpenAiTts(text: String): Boolean {
        return try {
            val apiKey = OpenAiTtsClient.getApiKey()
            if (apiKey.isBlank() || !apiKey.startsWith("sk-")) return false

            val request = OpenAiTtsRequest(
                model = "tts-1",
                input = text,
                voice = "nova",
                response_format = "mp3"
            )
            val response = withContext(Dispatchers.IO) {
                OpenAiTtsClient.api.synthesizeSpeech("Bearer $apiKey", request)
            }

            if (!response.isSuccessful) {
                Log.w(TAG, "OpenAI TTS HTTP ${response.code()}")
                return false
            }

            val audioBytes = withContext(Dispatchers.IO) {
                response.body()?.bytes()
            } ?: return false

            _currentEngine.value = "Voz Cloud"
            playAudioBytes(audioBytes)
            true
        } catch (e: Exception) {
            Log.w(TAG, "OpenAI TTS falló: ${e.message}")
            false
        }
    }

    // ─── Reproducción de bytes de audio ──────────────────────────────────────

    private suspend fun playAudioBytes(audioBytes: ByteArray) {
        withContext(Dispatchers.IO) {
            val tempFile = File(context.cacheDir, AUDIO_CACHE_FILE)
            FileOutputStream(tempFile).use { it.write(audioBytes) }
        }
        withContext(Dispatchers.Main) {
            releaseMediaPlayer()
            val tempFile = File(context.cacheDir, AUDIO_CACHE_FILE)
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                        .build()
                )
                setDataSource(tempFile.absolutePath)
                prepare()
                setOnCompletionListener {
                    _isPlaying.value = false
                    releaseMediaPlayer()
                }
                setOnErrorListener { _, what, extra ->
                    Log.e(TAG, "MediaPlayer error: what=$what extra=$extra")
                    _isPlaying.value = false
                    releaseMediaPlayer()
                    false
                }
                start()
            }
            _isPlaying.value = true
        }
    }

    // ─── Android TTS ─────────────────────────────────────────────────────────

    private fun speakWithAndroidTts(text: String) {
        _currentEngine.value = "Sistema"
        if (!isTtsInitialized) {
            pendingText = text
            return
        }
        val params = android.os.Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "NEXUS_UTTERANCE")
        }
        androidTts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, "NEXUS_UTTERANCE")
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    private fun cancelCurrent() {
        currentJob?.cancel()
        currentJob = null
        releaseMediaPlayer()
        try {
            if (androidTts?.isSpeaking == true) androidTts?.stop()
        } catch (e: Exception) { /* ignorar */ }
        _isPlaying.value = false
    }

    private fun releaseMediaPlayer() {
        try {
            if (mediaPlayer?.isPlaying == true) mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (e: Exception) { /* ignorar */ }
        mediaPlayer = null
    }

    private fun triggerHaptic() {
        try {
            val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("tts_haptic_feedback", true)) return
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(80, 140))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(80)
                }
            }
        } catch (e: Exception) { /* ignorar */ }
    }

    /**
     * Limpia el texto para TTS preservando puntuación clave para prosodia natural.
     * Elimina: emojis, markdown, símbolos de control, URLs.
     * Conserva: comas, puntos, interrogaciones, exclamaciones, dos puntos, punto y coma.
     */
    private fun sanitize(rawText: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < rawText.length) {
            val codePoint = rawText.codePointAt(i)
            val type = Character.getType(codePoint)
            // Permitir letras, números, puntuación básica y espacios
            val isAllowed = when {
                type == Character.SURROGATE.toInt() -> false
                type == Character.OTHER_SYMBOL.toInt() -> false
                type == Character.UNASSIGNED.toInt() -> false
                type == Character.CONTROL.toInt() -> false
                type == Character.FORMAT.toInt() -> false
                codePoint >= 0x1F600 && codePoint <= 0x1F64F -> false // Emoticons
                codePoint >= 0x1F300 && codePoint <= 0x1F5FF -> false // Misc Symbols
                codePoint >= 0x1F680 && codePoint <= 0x1F6FF -> false // Transport
                codePoint >= 0x2600 && codePoint <= 0x26FF -> false // Misc symbols
                codePoint >= 0x2700 && codePoint <= 0x27BF -> false // Dingbats
                codePoint >= 0xFE00 && codePoint <= 0xFE0F -> false // Variation selectors
                codePoint >= 0x1F900 && codePoint <= 0x1F9FF -> false // Supplemental symbols
                else -> true
            }
            if (isAllowed) {
                sb.appendCodePoint(codePoint)
            }
            i += Character.charCount(codePoint)
        }
        return sb.toString()
            .replace(Regex("[*#_=\\-~`>]+"), "") // Markdown decorativo
            .replace(Regex("\\[([^]]+)]\\([^)]+\\)"), "$1") // Links markdown [texto](url) -> texto
            .replace(Regex("https?://\\S+"), "") // URLs sueltas
            .replace(Regex("\\s{2,}"), " ") // Espacios múltiples
            .trim()
    }
}

/**
 * Catálogo de voces disponibles en Cartesia para Nexus.
 * Todas tienen soporte para español latinoamericano / español de España.
 */
enum class NexusVoice(
    val id: String,
    val displayName: String,
    val gender: String,
    val description: String,
    val emoji: String
) {
    NEXUS_CLASSIC(
        id = "c68a8bd0-f99e-4e7f-915d-a097da6d024c",
        displayName = "Nexus Classic",
        gender = "Neutro",
        description = "Voz por defecto, clara y neutra",
        emoji = "🤖"
    ),
    ANDRES(
        id = "a0e99841-438c-4a64-b679-ae501e7d6091",
        displayName = "Andrés",
        gender = "Masculino",
        description = "Profunda, autoridad, española",
        emoji = "👨"
    ),
    VALENTINA(
        id = "79a125e8-cd45-4c13-8a67-188112f4dd22",
        displayName = "Valentina",
        gender = "Femenino",
        description = "Natural, cálida, latinoamericana",
        emoji = "👩"
    ),
    DIEGO(
        id = "5619d38c-cf51-4d8e-9575-48f61a280413",
        displayName = "Diego",
        gender = "Masculino",
        description = "Energético, joven, dinámico",
        emoji = "🧑"
    ),
    SOFIA(
        id = "ee7ea9f8-c0c1-498c-9279-764d6b56d189",
        displayName = "Sofía",
        gender = "Femenino",
        description = "Suave, empática, profesional",
        emoji = "👩‍⚕️"
    ),
    NEXUS_PRO(
        id = "846d6cb0-2301-48b6-9683-6d5d08cfef46",
        displayName = "Nexus Pro",
        gender = "Masculino",
        description = "Precisa, técnica, ejecutiva",
        emoji = "🧠"
    ),
    LUNA(
        id = "41534e16-2966-4c6b-9ef4-5a081f86c2dc",
        displayName = "Luna",
        gender = "Femenino",
        description = "Juvenil, conversacional, cercana",
        emoji = "🌙"
    );

    companion object {
        fun fromId(id: String): NexusVoice =
            entries.firstOrNull { it.id == id } ?: NEXUS_CLASSIC
    }
}
