package com.example.ai

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ui.components.LiveAudioSpectrum
import com.example.ui.components.NexusLiveHaptics
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody

@JsonClass(generateAdapter = true)
data class ChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val isSystemLog: Boolean = false,
    val attachmentUri: String? = null,
    val attachmentMimeType: String? = null,
    val attachmentName: String? = null,
    val attachmentUris: List<String> = emptyList(),
    val attachmentMimeTypes: List<String> = emptyList(),
    val attachmentNames: List<String> = emptyList()
)

data class PendingAttachmentItem(
    val uri: String,
    val mimeType: String,
    val name: String
)

@JsonClass(generateAdapter = true)
data class ChatThread(
    val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val messages: List<ChatMessage>,
    val apiHistory: List<OllamaMessage>,
    val timestamp: Long = System.currentTimeMillis(),
    val isLiveSession: Boolean = false,
    val isPinned: Boolean = false
)

data class InAppNotificationState(
    val isVisible: Boolean = false,
    val title: String = "",
    val body: String = "",
    val timestamp: Long = 0
)

@JsonClass(generateAdapter = true)
data class ChatThreadWrapper(
    val threads: List<ChatThread>
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val _inAppNotification = MutableStateFlow(InAppNotificationState())
    val inAppNotification: StateFlow<InAppNotificationState> = _inAppNotification.asStateFlow()

    fun triggerInAppNotification(title: String, body: String) {
        if (title.isBlank() && body.isBlank()) {
            dismissInAppNotification()
            return
        }
        val currTime = System.currentTimeMillis()
        _inAppNotification.value = InAppNotificationState(
            isVisible = true,
            title = title,
            body = body,
            timestamp = currTime
        )
        viewModelScope.launch {
            delay(4000)
            if (_inAppNotification.value.timestamp == currTime) {
                _inAppNotification.value = _inAppNotification.value.copy(isVisible = false)
            }
        }
    }

    fun dismissInAppNotification() {
        _inAppNotification.value = _inAppNotification.value.copy(isVisible = false)
    }

    private val repository = NexusAiRepository(application)
    private val prefs = application.getSharedPreferences("NexusChatPrefs", Context.MODE_PRIVATE)
    private val audioRecorderHelper = AudioRecorderHelper(application)
    val subscriptionManager = com.example.billing.SubscriptionManager(application)

    fun getQuotaLimitTimeRemaining(): String {
        return subscriptionManager.getBlockedTimeRemaining()
    }
    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()
    private val threadListAdapter = moshi.adapter(ChatThreadWrapper::class.java)

    private val _threads = MutableStateFlow<List<ChatThread>>(emptyList())
    val threads: StateFlow<List<ChatThread>> = _threads.asStateFlow()

    private val _currentThreadId = MutableStateFlow<String?>(null)
    val currentThreadId: StateFlow<String?> = _currentThreadId.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isTyping = MutableStateFlow(false)
    val isTyping: StateFlow<Boolean> = _isTyping.asStateFlow()

    private val _streamingMessageId = MutableStateFlow<String?>(null)
    val streamingMessageId: StateFlow<String?> = _streamingMessageId.asStateFlow()

    private val _showQuotaLimitAlert = MutableStateFlow(false)
    val showQuotaLimitAlert: StateFlow<Boolean> = _showQuotaLimitAlert.asStateFlow()

    fun dismissQuotaLimitAlert() {
        _showQuotaLimitAlert.value = false
    }

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _isAudioPlaying = MutableStateFlow(false)
    val isAudioPlaying: StateFlow<Boolean> = _isAudioPlaying.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<String?>(null)
    val speakingMessageId: StateFlow<String?> = _speakingMessageId.asStateFlow()

    private val _loadingAudioMessageId = MutableStateFlow<String?>(null)
    val loadingAudioMessageId: StateFlow<String?> = _loadingAudioMessageId.asStateFlow()

    private var chatSpeechJob: kotlinx.coroutines.Job? = null
    private var chatMediaPlayer: android.media.MediaPlayer? = null
    private var tempSpeechFile: java.io.File? = null

    private var lastUserActivityTime = System.currentTimeMillis()
    private var inactivityJob: kotlinx.coroutines.Job? = null
    private var currentGenerationJob: kotlinx.coroutines.Job? = null
    private var speechRecognizer: SpeechRecognizer? = null

    /** Voz en vivo nativa neuronal (sin TTS robótico local) */

    private val mainHandler = Handler(Looper.getMainLooper())
    
    // Live API integration (voz bidireccional con memoria, reanudación, nombre editable y FFT multibanda)
    private var liveAudioEngine: LiveAudioEngine? = null
    private var geminiLiveClient: GeminiLiveClient? = null
    private var amplitudePollJob: kotlinx.coroutines.Job? = null
    private var liveAiSpeakingResetJob: kotlinx.coroutines.Job? = null
    private var liveReconnectJob: kotlinx.coroutines.Job? = null
    private var liveInactivityJob: kotlinx.coroutines.Job? = null
    private var liveResumptionHandle: String? = null
    private var liveReconnectAttempts: Int = 0
    private var liveSessionThreadId: String? = null
    private var liveHistoryToInject: List<Pair<String, String>> = emptyList()
    private var didInjectLiveHistory = false
    private var lastLiveActivityMs: Long = 0L
    private var pendingLiveUserUtterance = StringBuilder()
    private var pendingLiveAiUtterance = StringBuilder()

    @Volatile
    private var isLiveSetupComplete = false

    /** Espectro reactivo lock-free (0..1) leído directamente por el shader AGSL/Canvas a 60–120 fps. */
    @Volatile
    private var liveSpectrumLevel: Float = 0f

    @Volatile
    private var liveSpectrumLow: Float = 0f

    @Volatile
    private var liveSpectrumMid: Float = 0f

    @Volatile
    private var liveSpectrumHigh: Float = 0f

    @Volatile
    private var liveAudioLastUpdateMs: Long = 0L

    fun readLiveAudioLevelDecayed(): Float = readLiveAudioSpectrumDecayed().level

    fun readLiveAudioSpectrumDecayed(): LiveAudioSpectrum {
        if (_isLiveMuted.value) return LiveAudioSpectrum()
        val age = System.currentTimeMillis() - liveAudioLastUpdateMs
        if (age > 120L) {
            liveSpectrumLevel *= 0.88f
            liveSpectrumLow *= 0.88f
            liveSpectrumMid *= 0.86f
            liveSpectrumHigh *= 0.84f
            if (liveSpectrumLevel < 0.005f) liveSpectrumLevel = 0f
            if (liveSpectrumLow < 0.005f) liveSpectrumLow = 0f
            if (liveSpectrumMid < 0.005f) liveSpectrumMid = 0f
            if (liveSpectrumHigh < 0.005f) liveSpectrumHigh = 0f
        }
        return LiveAudioSpectrum(
            level = liveSpectrumLevel.coerceIn(0f, 1f),
            low = liveSpectrumLow.coerceIn(0f, 1f),
            mid = liveSpectrumMid.coerceIn(0f, 1f),
            high = liveSpectrumHigh.coerceIn(0f, 1f)
        )
    }

    private val _vocalProsodyLabel = MutableStateFlow("")
    val vocalProsodyLabel: StateFlow<String> = _vocalProsodyLabel.asStateFlow()

    @Volatile
    private var lastProsodyUpdateMs: Long = 0L

    private val _socraticMirrorEnabled = MutableStateFlow(
        com.example.clinical.SocraticMirrorPrefs.isEnabled(application)
    )
    val socraticMirrorEnabled: StateFlow<Boolean> = _socraticMirrorEnabled.asStateFlow()

    fun setSocraticMirrorEnabled(enabled: Boolean) {
        _socraticMirrorEnabled.value = enabled
        com.example.clinical.SocraticMirrorPrefs.setEnabled(getApplication(), enabled)
    }

    private fun updateLiveAudioSpectrum(spec: LiveAudioSpectrum) {
        liveSpectrumLevel = if (spec.level >= liveSpectrumLevel) liveSpectrumLevel * 0.25f + spec.level * 0.75f else liveSpectrumLevel * 0.68f + spec.level * 0.32f
        liveSpectrumLow = if (spec.low >= liveSpectrumLow) liveSpectrumLow * 0.25f + spec.low * 0.75f else liveSpectrumLow * 0.68f + spec.low * 0.32f
        liveSpectrumMid = if (spec.mid >= liveSpectrumMid) liveSpectrumMid * 0.22f + spec.mid * 0.78f else liveSpectrumMid * 0.65f + spec.mid * 0.35f
        liveSpectrumHigh = if (spec.high >= liveSpectrumHigh) liveSpectrumHigh * 0.20f + spec.high * 0.80f else liveSpectrumHigh * 0.62f + spec.high * 0.38f
        val now = System.currentTimeMillis()
        liveAudioLastUpdateMs = now
        if (!_isLiveMuted.value && !_isAiSpeakingLive.value && liveSpectrumLevel > 0.14f && (now - lastProsodyUpdateMs) > 1200L) {
            lastProsodyUpdateMs = now
            val nextLabel = when {
                liveSpectrumHigh > 0.58f && liveSpectrumLevel > 0.52f -> "Tono tenso"
                liveSpectrumMid > 0.60f && liveSpectrumLevel > 0.44f -> "Ritmo acelerado"
                liveSpectrumLevel < 0.25f -> "Voz pausada"
                else -> "Tono sereno"
            }
            if (_vocalProsodyLabel.value != nextLabel) {
                _vocalProsodyLabel.value = nextLabel
            }
        }
    }

    private fun resetLiveSpectrum() {
        liveSpectrumLevel = 0f
        liveSpectrumLow = 0f
        liveSpectrumMid = 0f
        liveSpectrumHigh = 0f
        _vocalProsodyLabel.value = ""
        liveAudioLastUpdateMs = System.currentTimeMillis()
    }

    private val settingsPrefs by lazy {
        application.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
    }

    private val _aiAssistantName = MutableStateFlow(
        application.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
            .getString("ai_assistant_name", "Áurea")?.trim().orEmpty().ifBlank { "Áurea" }
    )
    val aiAssistantName: StateFlow<String> = _aiAssistantName.asStateFlow()

    private val _aiVoiceName = MutableStateFlow(
        application.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
            .getString("ai_voice_name", "Aoede")?.trim().orEmpty().ifBlank { "Aoede" }
    )
    val aiVoiceName: StateFlow<String> = _aiVoiceName.asStateFlow()

    fun updateLiveVoiceName(newVoice: String) {
        val clean = newVoice.trim().ifBlank { "Aoede" }
        if (_aiVoiceName.value == clean) return
        _aiVoiceName.value = clean
        settingsPrefs.edit().putString("ai_voice_name", clean).apply()
        if (_isLiveMode.value) {
            liveResumptionHandle = null
            didInjectLiveHistory = false
            _isLiveReconnecting.value = true
            _isLiveConnecting.value = true
            _liveStatus.value = "Cambiando voz a $clean..."
            viewModelScope.launch {
                connectLiveSocket(isResume = false)
            }
        }
    }

    private val _debateTensionLevel = MutableStateFlow(0f)
    val debateTensionLevel: StateFlow<Float> = _debateTensionLevel.asStateFlow()

    private val _calmPauseSecondsRemaining = MutableStateFlow(0)
    val calmPauseSecondsRemaining: StateFlow<Int> = _calmPauseSecondsRemaining.asStateFlow()

    private val _thoughtAnalysisResult = MutableStateFlow<String?>(null)
    val thoughtAnalysisResult: StateFlow<String?> = _thoughtAnalysisResult.asStateFlow()

    private val _isAnalyzingThoughts = MutableStateFlow(false)
    val isAnalyzingThoughts: StateFlow<Boolean> = _isAnalyzingThoughts.asStateFlow()

    private val _realSoapResult = MutableStateFlow<String?>(null)
    val realSoapResult: StateFlow<String?> = _realSoapResult.asStateFlow()

    private val _isGeneratingSoap = MutableStateFlow(false)
    val isGeneratingSoap: StateFlow<Boolean> = _isGeneratingSoap.asStateFlow()

    private var calmPauseJob: kotlinx.coroutines.Job? = null
    private var wasMutedBeforeCalmPause = false
    private val recentSpeakerSwitches = mutableListOf<Long>()
    @Volatile private var tensionScore = 0f
    private val sessionCommittedTurns = mutableListOf<Pair<String, String>>()

    fun startCalmPause30s() {
        calmPauseJob?.cancel()
        wasMutedBeforeCalmPause = _isLiveMuted.value
        if (!_isLiveMuted.value) toggleLiveMute()
        if (_isAiSpeakingLive.value) interruptLiveAi()
        calmPauseJob = viewModelScope.launch {
            for (sec in 30 downTo 1) {
                _calmPauseSecondsRemaining.value = sec
                delay(1000L)
            }
            _calmPauseSecondsRemaining.value = 0
            tensionScore = 0f
            _debateTensionLevel.value = 0f
            if (!wasMutedBeforeCalmPause && _isLiveMuted.value) toggleLiveMute()
            NexusLiveHaptics.playConnect(getApplication())
        }
    }

    fun cancelCalmPause() {
        calmPauseJob?.cancel()
        calmPauseJob = null
        _calmPauseSecondsRemaining.value = 0
        if (!wasMutedBeforeCalmPause && _isLiveMuted.value) toggleLiveMute()
    }

    fun dismissThoughtAnalysis() {
        _thoughtAnalysisResult.value = null
        _isAnalyzingThoughts.value = false
    }

    fun analyzeThoughtsForText(text: String) {
        if (text.isBlank()) return
        _isAnalyzingThoughts.value = true
        _thoughtAnalysisResult.value = null
        viewModelScope.launch {
            val (analysis, err) = repository.analyzeThoughts(text)
            _isAnalyzingThoughts.value = false
            _thoughtAnalysisResult.value = analysis ?: err ?: "No se pudo analizar el pensamiento."
        }
    }

    fun generateRealSoapFromCurrentThread() {
        val aiName = _aiAssistantName.value
        val transcript = _messages.value
            .filter { !it.isSystemLog && it.text.isNotBlank() }
            .takeLast(24)
            .joinToString("\n") { "${if (it.isUser) "Usuario" else aiName}: ${it.text}" }
        if (transcript.isBlank()) {
            _realSoapResult.value = "Envía o graba al menos una conversación antes de generar la nota SOAP."
            return
        }
        _isGeneratingSoap.value = true
        _realSoapResult.value = null
        viewModelScope.launch {
            val (soap, err) = repository.generateSoapNote(transcript)
            _isGeneratingSoap.value = false
            _realSoapResult.value = soap ?: err ?: "No se pudo generar la nota SOAP."
        }
    }

    private fun executeInAppActions(actions: List<com.example.clinical.NexusAIAction>) {
        val app = getApplication<Application>()
        for (act in actions) {
            when (act) {
                is com.example.clinical.NexusAIAction.Journal -> {
                    viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        com.example.clinical.ClinicalMemoryService(app).storeInsight("diario", act.text)
                    }
                    triggerInAppNotification("Guardado en tu diario", act.text.take(60))
                }
                is com.example.clinical.NexusAIAction.Habit -> {
                    runCatching {
                        val existing = com.example.clinical.HabitsStore.load(app)
                        val match = existing.firstOrNull { it.title.contains(act.title, ignoreCase = true) }
                        if (match != null) {
                            if (!match.completedDates.contains(com.example.clinical.HabitsStore.todayKey())) {
                                com.example.clinical.HabitsStore.toggleToday(app, match.id)
                            }
                        } else {
                            com.example.clinical.HabitsStore.addHabit(app, act.title, false)
                        }
                    }
                    triggerInAppNotification("Hábito actualizado", act.title)
                }
                is com.example.clinical.NexusAIAction.Reminder -> {
                    val timeLabel = "%02d:%02d".format(act.hour, act.minute)
                    triggerInAppNotification("Recordatorio sugerido", "${act.title} ($timeLabel)")
                }
                is com.example.clinical.NexusAIAction.Breathe -> {
                    triggerInAppNotification("Respiración guiada", "Prueba ${act.protocolName} en Bienestar.")
                }
            }
        }
    }

    fun updateAiAssistantName(newName: String) {
        val clean = newName.trim().take(32).ifBlank { "Áurea" }
        _aiAssistantName.value = clean
        settingsPrefs.edit().putString("ai_assistant_name", clean).apply()
        if (_isLiveMode.value && isLiveSetupComplete) {
            lastLiveActivityMs = System.currentTimeMillis()
            geminiLiveClient?.sendClientContent(
                listOf("user" to "[ACTUALIZACIÓN DE IDENTIDAD]: El usuario acaba de cambiar tu nombre. A partir de este momento tu ÚNICO nombre es \"$clean\". Olvida cualquier nombre anterior (como Áurea o Nexus) y preséntate siempre como $clean."),
                turnComplete = false
            )
            _liveStatus.value = when {
                _isAiSpeakingLive.value -> "$clean está hablando"
                _isLiveMuted.value -> "Micrófono en silencio"
                else -> "$clean te escucha"
            }
        }
    }

    private val _liveSessionTitle = MutableStateFlow("Sesión de voz")
    val liveSessionTitle: StateFlow<String> = _liveSessionTitle.asStateFlow()

    fun updateLiveSessionTitle(newTitle: String) {
        val clean = newTitle.trim().take(60)
        if (clean.isBlank()) return
        _liveSessionTitle.value = clean
        val tid = liveSessionThreadId ?: _currentThreadId.value
        if (tid != null) {
            renameThread(tid, clean)
        }
    }

    private val _isLiveMode = MutableStateFlow(false)
    val isLiveMode: StateFlow<Boolean> = _isLiveMode.asStateFlow()

    private val _isLiveConnecting = MutableStateFlow(false)
    val isLiveConnecting: StateFlow<Boolean> = _isLiveConnecting.asStateFlow()

    private val _isLiveReconnecting = MutableStateFlow(false)
    val isLiveReconnecting: StateFlow<Boolean> = _isLiveReconnecting.asStateFlow()

    private val _isLiveMuted = MutableStateFlow(false)
    val isLiveMuted: StateFlow<Boolean> = _isLiveMuted.asStateFlow()

    private val _isAiSpeakingLive = MutableStateFlow(false)
    val isAiSpeakingLive: StateFlow<Boolean> = _isAiSpeakingLive.asStateFlow()

    private val _liveVisualState = MutableStateFlow(0) // 0 conectando, 1 escuchando, 2 pensando, 3 hablando
    val liveVisualState: StateFlow<Int> = _liveVisualState.asStateFlow()

    private val _liveStatus = MutableStateFlow("Listo para hablar")
    val liveStatus: StateFlow<String> = _liveStatus.asStateFlow()

    private val _liveUserTranscript = MutableStateFlow("")
    val liveUserTranscript: StateFlow<String> = _liveUserTranscript.asStateFlow()

    private val _liveAiTranscript = MutableStateFlow("")
    val liveAiTranscript: StateFlow<String> = _liveAiTranscript.asStateFlow()

    private val _liveError = MutableStateFlow<String?>(null)
    val liveError: StateFlow<String?> = _liveError.asStateFlow()

    private val _isLiveCameraEnabled = MutableStateFlow(false)
    val isLiveCameraEnabled: StateFlow<Boolean> = _isLiveCameraEnabled.asStateFlow()

    private val _useFrontLiveCamera = MutableStateFlow(true)
    val useFrontLiveCamera: StateFlow<Boolean> = _useFrontLiveCamera.asStateFlow()

    private val _crisisBannerVisible = MutableStateFlow(false)
    val crisisBannerVisible: StateFlow<Boolean> = _crisisBannerVisible.asStateFlow()

    // Mediación clínica y diferenciación de 2 voces (Terapia Sistémica / Debate)
    private val _isMediationMode = MutableStateFlow(false)
    val isMediationMode: StateFlow<Boolean> = _isMediationMode.asStateFlow()

    private val _otherPersonName = MutableStateFlow("Otra persona")
    val otherPersonName: StateFlow<String> = _otherPersonName.asStateFlow()

    private val _relationshipContext = MutableStateFlow("Pareja")
    val relationshipContext: StateFlow<String> = _relationshipContext.asStateFlow()

    private val _debateListenMode = MutableStateFlow(false)
    val debateListenMode: StateFlow<Boolean> = _debateListenMode.asStateFlow()

    private val _speakerSelectionMode = MutableStateFlow(0) // 0=Auto, 1=Usuario, 2=Otra persona
    val speakerSelectionMode: StateFlow<Int> = _speakerSelectionMode.asStateFlow()

    private val _detectedSpeakerLabel = MutableStateFlow("")
    val detectedSpeakerLabel: StateFlow<String> = _detectedSpeakerLabel.asStateFlow()

    private val _isCalibratingVoice = MutableStateFlow(false)
    val isCalibratingVoice: StateFlow<Boolean> = _isCalibratingVoice.asStateFlow()

    private val _calibrationProgress = MutableStateFlow(0f)
    val calibrationProgress: StateFlow<Float> = _calibrationProgress.asStateFlow()

    private val _calibrationStatusMessage = MutableStateFlow<String?>(null)
    val calibrationStatusMessage: StateFlow<String?> = _calibrationStatusMessage.asStateFlow()

    private val _hasVoiceCalibration = MutableStateFlow(
        application.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
            .getFloat("user_voice_centroid_hz", 0f) > 80f
    )
    val hasVoiceCalibration: StateFlow<Boolean> = _hasVoiceCalibration.asStateFlow()

    @Volatile
    private var userVoiceBaselineHz: Float = application.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
        .getFloat("user_voice_centroid_hz", 0f)
    private val calibrationLock = Any()
    private val calibrationSamples = mutableListOf<Float>()
    @Volatile private var calibrationStartMs: Long = 0L
    @Volatile private var calibrationDeadlineMs: Long = 0L
    @Volatile private var lastAutoSpeaker: String = ""
    @Volatile private var candidateSpeaker: String = ""
    @Volatile private var candidateSinceMs: Long = 0L
    @Volatile private var lastSentSpeakerCue: String = ""
    @Volatile private var currentSpeakerName: String = ""

    private fun resolveUserDisplayName(): String {
        val raw = settingsPrefs.getString("user_name", "Usuario")?.trim().orEmpty()
        return raw.ifBlank { "Usuario" }.take(40)
    }

    private fun processAcousticVoiceCentroid(centroidHz: Float) {
        val now = System.currentTimeMillis()
        if (_isCalibratingVoice.value) {
            var finishedHz: Float? = null
            var timedOut = false
            var progress = 0f
            synchronized(calibrationLock) {
                if (centroidHz in 85f..1150f) {
                    calibrationSamples.add(centroidHz)
                }
                val elapsed = (now - calibrationStartMs).coerceAtLeast(0L)
                progress = maxOf(calibrationSamples.size / 20f, elapsed / 2200f).coerceIn(0f, 1f)
                if (calibrationSamples.size >= 20 || (elapsed >= 2200L && calibrationSamples.size >= 5)) {
                    val sorted = calibrationSamples.sorted()
                    val trim = if (sorted.size >= 6) maxOf(1, sorted.size / 6) else 0
                    val core = sorted.subList(trim, sorted.size - trim)
                    finishedHz = core.average().toFloat()
                    calibrationSamples.clear()
                } else if (now >= calibrationDeadlineMs) {
                    calibrationSamples.clear()
                    timedOut = true
                }
            }
            val doneHz = finishedHz
            if (doneHz != null) {
                userVoiceBaselineHz = doneHz
                settingsPrefs.edit().putFloat("user_voice_centroid_hz", doneHz).apply()
                viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                    _isCalibratingVoice.value = false
                    _calibrationProgress.value = 1f
                    _hasVoiceCalibration.value = true
                    _calibrationStatusMessage.value = "Voz calibrada correctamente."
                }
            } else if (timedOut) {
                viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                    _isCalibratingVoice.value = false
                    _calibrationProgress.value = 0f
                    _calibrationStatusMessage.value = "No se detectó tu voz; habla más cerca e inténtalo de nuevo."
                }
            } else {
                viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                    _calibrationProgress.value = progress
                }
            }
            return
        }

        if (!_isMediationMode.value || _speakerSelectionMode.value != 0 || userVoiceBaselineHz <= 80f) return
        if (centroidHz < 85f) return
        val userName = resolveUserDisplayName()
        val otherName = _otherPersonName.value
        val tolerance = maxOf(48f, userVoiceBaselineHz * 0.22f)
        val candidate = if (kotlin.math.abs(centroidHz - userVoiceBaselineHz) <= tolerance) userName else otherName

        if (candidate != candidateSpeaker) {
            candidateSpeaker = candidate
            candidateSinceMs = now
        } else if (candidate != lastAutoSpeaker && (now - candidateSinceMs) >= 650L) {
            val prevSpeaker = currentSpeakerName.ifBlank { userName }
            if (lastAutoSpeaker.isNotEmpty() && prevSpeaker != candidate) {
                flushCurrentSpeakerUtteranceIfMediation(prevSpeaker)
                recentSpeakerSwitches.add(now)
                recentSpeakerSwitches.removeAll { now - it > 20_000L }
                if (recentSpeakerSwitches.size >= 4) {
                    tensionScore = (tensionScore + 0.22f).coerceIn(0f, 1f)
                    _debateTensionLevel.value = tensionScore
                }
            }
            lastAutoSpeaker = candidate
            currentSpeakerName = candidate
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                _detectedSpeakerLabel.value = candidate
            }
            if (isLiveSetupComplete && lastSentSpeakerCue != candidate) {
                lastSentSpeakerCue = candidate
                lastLiveActivityMs = now
                geminiLiveClient?.sendClientContent(
                    listOf("user" to "[Hablante activo ahora: $candidate]"),
                    turnComplete = false
                )
            }
        }
    }

    private fun appendTranscriptChunk(sb: StringBuilder, chunk: String) {
        if (chunk.isEmpty()) return
        if (sb.isNotEmpty()) {
            val lastChar = sb[sb.length - 1]
            val firstChar = chunk[0]
            if (!lastChar.isWhitespace() && !firstChar.isWhitespace() && ".!?,;:".indexOf(lastChar) >= 0 && firstChar.isLetterOrDigit()) {
                sb.append(' ')
            }
        }
        sb.append(chunk)
    }

    private fun flushCurrentSpeakerUtteranceIfMediation(previousSpeaker: String) {
        if (!_isMediationMode.value) return
        val raw = pendingLiveUserUtterance.toString().trim()
        if (raw.isEmpty()) return
        pendingLiveUserUtterance.clear()
        val tagged = if (raw.startsWith("[")) raw else "[$previousSpeaker]: $raw"
        synchronized(sessionCommittedTurns) {
            sessionCommittedTurns.add("user" to tagged)
            if (sessionCommittedTurns.size > 24) sessionCommittedTurns.removeAt(0)
        }
        val tid = liveSessionThreadId ?: _currentThreadId.value ?: return
        val aiName = _aiAssistantName.value
        val sessionName = _liveSessionTitle.value
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
            _liveUserTranscript.value = ""
            val msg = ChatMessage(text = tagged, isUser = true, attachmentMimeType = "audio/live", attachmentName = aiName)
            val updated = _threads.value.map { thread ->
                if (thread.id == tid) {
                    thread.copy(
                        isLiveSession = true,
                        messages = thread.messages + msg,
                        apiHistory = thread.apiHistory + OllamaMessage("user", tagged),
                        timestamp = System.currentTimeMillis()
                    )
                } else thread
            }
            _threads.value = sortThreadsPinnedFirst(updated)
            if (_currentThreadId.value == tid) {
                _messages.value = _threads.value.firstOrNull { it.id == tid }?.messages ?: _messages.value
            }
            saveThreads()
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            repository.recordLiveTurn(sessionTitle = sessionName, userMessage = tagged, assistantReply = "")
        }
    }

    fun startVoiceCalibration() {
        if (!_isLiveMode.value) {
            _calibrationStatusMessage.value = "Inicia la sesión de voz primero para calibrar."
            return
        }
        if (_isLiveMuted.value) {
            toggleLiveMute()
        }
        val now = System.currentTimeMillis()
        synchronized(calibrationLock) {
            calibrationSamples.clear()
            calibrationStartMs = now
            calibrationDeadlineMs = now + 3600L
        }
        _isCalibratingVoice.value = true
        _calibrationProgress.value = 0.05f
        _calibrationStatusMessage.value = "Habla con normalidad durante 2 segundos..."
    }

    fun setSpeakerSelectionMode(mode: Int) {
        val clamped = mode.coerceIn(0, 2)
        val userName = resolveUserDisplayName()
        val otherName = _otherPersonName.value
        val prevSpeaker = currentSpeakerName.ifBlank { userName }
        _speakerSelectionMode.value = clamped
        val cueName: String?
        val label: String
        when (clamped) {
            1 -> {
                label = userName
                currentSpeakerName = userName
                lastSentSpeakerCue = userName
                cueName = userName
            }
            2 -> {
                label = otherName
                currentSpeakerName = otherName
                lastSentSpeakerCue = otherName
                cueName = otherName
            }
            else -> {
                label = lastAutoSpeaker
                cueName = null
            }
        }
        if (cueName != null && cueName != prevSpeaker) {
            flushCurrentSpeakerUtteranceIfMediation(prevSpeaker)
        }
        _detectedSpeakerLabel.value = label
        if (cueName != null && _isLiveMode.value && isLiveSetupComplete) {
            lastLiveActivityMs = System.currentTimeMillis()
            geminiLiveClient?.sendClientContent(
                listOf("user" to "[Hablante activo ahora: $cueName]"),
                turnComplete = false
            )
        }
    }

    fun configureMediationMode(enabled: Boolean, otherName: String, relationship: String, debateMode: Boolean) {
        val wasEnabled = _isMediationMode.value
        val cleanOther = otherName.trim().take(40).ifBlank { "Otra persona" }
        val cleanRel = relationship.trim().take(40).ifBlank { "Pareja" }
        _isMediationMode.value = enabled
        _otherPersonName.value = cleanOther
        _relationshipContext.value = cleanRel
        _debateListenMode.value = enabled && debateMode
        lastAutoSpeaker = ""
        candidateSpeaker = ""
        lastSentSpeakerCue = ""
        val userLabel = resolveUserDisplayName()
        if (!enabled) {
            _speakerSelectionMode.value = 0
            _detectedSpeakerLabel.value = ""
            currentSpeakerName = userLabel
        }
        if (_isLiveMode.value && isLiveSetupComplete) {
            lastLiveActivityMs = System.currentTimeMillis()
            if (enabled) {
                val debateNote = if (debateMode) {
                    " [MODO DEBATE: ESCUCHA ACTIVA SIN INTERRUMPIR hasta recibir solicitud de intervención]"
                } else {
                    " [MODO MEDIACIÓN INTERACTIVA: responde con ritmo pausado y neutral]"
                }
                geminiLiveClient?.sendClientContent(
                    listOf("user" to "[MODO MEDIACIÓN 2 VOCES ACTIVADO] Participantes: \"$userLabel\" y \"$cleanOther\" ($cleanRel). Diferencia ambas voces y trabaja el caso con terapia sistémica neutral (EFT, Gottman y CNV).$debateNote"),
                    turnComplete = false
                )
            } else if (wasEnabled) {
                geminiLiveClient?.sendClientContent(
                    listOf("user" to "[MODO MEDIACIÓN 2 VOCES DESACTIVADO] Vuelve a conversación individual cálida y enfocada en $userLabel."),
                    turnComplete = false
                )
            }
        }
    }

    fun toggleDebateListenMode() {
        if (!_isMediationMode.value) return
        val next = !_debateListenMode.value
        _debateListenMode.value = next
        if (_isLiveMode.value && isLiveSetupComplete) {
            lastLiveActivityMs = System.currentTimeMillis()
            val cue = if (next) {
                "[MODO DEBATE: ESCUCHA ACTIVA] Quédate en silencio analizando ambas posturas, emociones y patrones SIN interrumpir hasta que te lo pidamos."
            } else {
                "[MODO MEDIACIÓN INTERACTIVA] Puedes intervenir de forma breve, neutral y equilibrada entre ambos."
            }
            geminiLiveClient?.sendClientContent(listOf("user" to cue), turnComplete = false)
        }
    }

    fun requestTherapeuticMediationNow() {
        if (!_isLiveMode.value || !isLiveSetupComplete) return
        if (_isAiSpeakingLive.value) interruptLiveAi()
        val uName = resolveUserDisplayName()
        val oName = _otherPersonName.value
        val rel = _relationshipContext.value
        lastLiveActivityMs = System.currentTimeMillis()
        NexusLiveHaptics.playTurnSwitch(getApplication())
        geminiLiveClient?.sendClientContent(
            listOf(
                "user" to "[SOLICITUD DE INTERVENCIÓN TERAPÉUTICA] Intervén ahora como terapeuta sistémico neutral entre $uName y $oName ($rel). 1) Valida brevemente la emoción central de ambos por nombre. 2) Señala con tacto la dinámica o ciclo relacional que observas. 3) Formula una pregunta circular de empatía para avanzar y desescalar."
            ),
            turnComplete = true
        )
    }

    fun requestCaseSummaryAndPlan() {
        if (!_isLiveMode.value || !isLiveSetupComplete) return
        if (_isAiSpeakingLive.value) interruptLiveAi()
        val uName = resolveUserDisplayName()
        val oName = _otherPersonName.value
        val rel = _relationshipContext.value
        lastLiveActivityMs = System.currentTimeMillis()
        NexusLiveHaptics.playTurnSwitch(getApplication())
        geminiLiveClient?.sendClientContent(
            listOf(
                "user" to "[SOLICITUD DE RESUMEN Y PLAN DEL CASO] Realiza un resumen terapéutico claro del caso entre $uName y $oName ($rel): postura y necesidad de cada uno, patrón relacional detectado, y 2 micro-acuerdos concretos y verificables para trabajar esta semana."
            ),
            turnComplete = true
        )
    }

    fun dismissCrisisBanner() {
        _crisisBannerVisible.value = false
    }

    fun toggleLiveCamera(enabled: Boolean? = null) {
        val next = enabled ?: !_isLiveCameraEnabled.value
        _isLiveCameraEnabled.value = next
        if (next && _isLiveMode.value && isLiveSetupComplete) {
            geminiLiveClient?.sendClientContent(
                listOf(
                    "user" to "Nota de sesión: El usuario acaba de activar su cámara emocional opcional para que puedas observar sus expresiones faciales, mirada, postura y gestos con calidez y empatía."
                ),
                turnComplete = false
            )
        }
    }

    fun flipLiveCamera() {
        _useFrontLiveCamera.value = !_useFrontLiveCamera.value
    }

    fun sendLiveVideoFrame(jpegBytes: ByteArray) {
        if (_isLiveCameraEnabled.value && _isLiveMode.value && isLiveSetupComplete) {
            geminiLiveClient?.sendRealtimeVideo(jpegBytes)
        }
    }

    fun reloadThreadsFromDisk() {
        loadThreads()
    }

    private val aiNamePrefListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
        if (key == "ai_assistant_name") {
            val updated = sp.getString("ai_assistant_name", "Áurea")?.trim().orEmpty().ifBlank { "Áurea" }
            _aiAssistantName.value = updated
        } else if (key == "ai_voice_name") {
            val updatedVoice = sp.getString("ai_voice_name", "Aoede")?.trim().orEmpty().ifBlank { "Aoede" }
            _aiVoiceName.value = updatedVoice
        }
    }

    init {
        settingsPrefs.registerOnSharedPreferenceChangeListener(aiNamePrefListener)
        loadThreads()
        initSpeechRecognizer()
        startInactivityMonitor()

        // Motor TTS robótico local eliminado: las voces Live son 100% neuronales nativas.

        liveAudioEngine = LiveAudioEngine(
            context = application,
            onAudioDataCaptured = { pcmData ->
                if (_isLiveMode.value && isLiveSetupComplete && !_isLiveMuted.value) {
                    lastLiveActivityMs = System.currentTimeMillis()
                    geminiLiveClient?.sendRealtimeAudio(pcmData)
                }
            },
            onUserSpectrum = { spec ->
                if (_isLiveMode.value && !_isLiveMuted.value && !_isAiSpeakingLive.value) {
                    updateLiveAudioSpectrum(spec)
                    if (_isMediationMode.value) {
                        val delta = when {
                            spec.level > 0.58f -> 0.045f
                            spec.level > 0.42f -> 0.012f
                            else -> -0.02f
                        }
                        tensionScore = (tensionScore + delta).coerceIn(0f, 1f)
                        _debateTensionLevel.value = tensionScore
                    }
                }
            },
            onAiSpectrum = { spec ->
                if (_isLiveMode.value) {
                    updateLiveAudioSpectrum(spec)
                }
            },
            onAiSpeakingChanged = { speaking ->
                viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                    if (!_isLiveMode.value) return@launch
                    val wasSpeaking = _isAiSpeakingLive.value
                    _isAiSpeakingLive.value = speaking
                    if (speaking && !wasSpeaking) {
                        NexusLiveHaptics.playTurnSwitch(getApplication())
                    }
                    _liveVisualState.value = if (speaking) 3 else 1
                    val aiName = _aiAssistantName.value
                    _liveStatus.value = when {
                        speaking -> "$aiName está hablando"
                        _isLiveMuted.value -> "Micrófono en silencio"
                        else -> "$aiName te escucha"
                    }
                }
            },
            onAudioError = { msg ->
                viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                    _isLiveConnecting.value = false
                    _isLiveReconnecting.value = false
                    _liveVisualState.value = 0
                    _liveError.value = msg
                    _liveStatus.value = "Error de micrófono"
                }
            },
            onUserVoiceCentroidHz = { hz ->
                if (_isLiveMode.value && !_isLiveMuted.value && !_isAiSpeakingLive.value) {
                    processAcousticVoiceCentroid(hz)
                }
            }
        )

        geminiLiveClient = GeminiLiveClient(
            onAudioReceived = { pcmData ->
                if (_isLiveMode.value) {
                    liveAudioEngine?.playAudio(pcmData)
                    viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                        if (!_isLiveMode.value) return@launch
                        _isLiveConnecting.value = false
                        _isLiveReconnecting.value = false
                    }
                }
            },
            onUserTranscript = { text ->
                appendTranscriptChunk(pendingLiveUserUtterance, text)
                val full = pendingLiveUserUtterance.toString().trim()
                val hasCrisis = com.example.clinical.CrisisSupportHelper.containsCrisisSignal(full)
                viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                    _liveUserTranscript.value = full
                    if (hasCrisis) {
                        _crisisBannerVisible.value = true
                    }
                    if (!_isAiSpeakingLive.value) {
                        _liveVisualState.value = 2
                    }
                }
            },
            onAiTranscript = { text ->
                appendTranscriptChunk(pendingLiveAiUtterance, text)
                val full = pendingLiveAiUtterance.toString().trim()
                viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                    _liveAiTranscript.value = full
                }
            },
            onInterrupted = {
                liveAudioEngine?.flushPlayback()
                commitLiveTurn()
            },
            onSessionResumptionHandle = { handle ->
                liveResumptionHandle = handle
            },
            onGoAway = {
                if (_isLiveMode.value) {
                    scheduleLiveReconnect("Renovando sesión...")
                }
            },
            onConnected = {
                isLiveSetupComplete = true
                liveReconnectAttempts = 0
                lastLiveActivityMs = System.currentTimeMillis()
                if (!didInjectLiveHistory && liveResumptionHandle == null && liveHistoryToInject.isNotEmpty()) {
                    didInjectLiveHistory = true
                    geminiLiveClient?.sendClientContent(liveHistoryToInject, turnComplete = false)
                }
                NexusLiveHaptics.playConnect(getApplication())
                viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                    _isLiveConnecting.value = false
                    _isLiveReconnecting.value = false
                    _liveError.value = null
                    _liveVisualState.value = 1
                    val aiName = _aiAssistantName.value
                    _liveStatus.value = if (_isLiveMuted.value) "Micrófono en silencio" else "$aiName te escucha"
                }
            },
            onTurnComplete = {
                commitLiveTurn()
            },
            onError = { err ->
                isLiveSetupComplete = false
                resetLiveSpectrum()
                if (_isLiveMode.value) {
                    scheduleLiveReconnect(err)
                }
            },
            onDisconnected = { code, reason ->
                isLiveSetupComplete = false
                resetLiveSpectrum()
                if (_isLiveMode.value && code != 1000) {
                    scheduleLiveReconnect(reason.ifBlank { "Reconectando..." })
                } else {
                    viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                        _isLiveConnecting.value = false
                        _isLiveReconnecting.value = false
                        _isAiSpeakingLive.value = false
                    }
                }
            }
        )
    }

    private fun isDefaultThreadTitle(title: String): Boolean {
        val lower = title.trim().lowercase()
        return lower.isBlank() ||
            lower == "nueva consulta" ||
            lower == "nueva conversación" ||
            lower == "sesión de voz" ||
            lower == "consulta reiniciada"
    }

    private fun sortThreadsPinnedFirst(list: List<ChatThread>): List<ChatThread> {
        return list.sortedWith(
            compareByDescending<ChatThread> { it.isPinned }
                .thenByDescending { it.timestamp }
        )
    }

    private fun commitLiveTurn() {
        val rawUserText = pendingLiveUserUtterance.toString().trim()
        val aiText = pendingLiveAiUtterance.toString().trim()
        pendingLiveUserUtterance.clear()
        pendingLiveAiUtterance.clear()
        if (rawUserText.isBlank() && aiText.isBlank()) return

        val speakerLabel = currentSpeakerName.ifBlank { resolveUserDisplayName() }
        val userText = if (_isMediationMode.value && rawUserText.isNotBlank() && !rawUserText.startsWith("[")) {
            "[$speakerLabel]: $rawUserText"
        } else {
            rawUserText
        }

        if (userText.isNotBlank()) synchronized(sessionCommittedTurns) {
            sessionCommittedTurns.add("user" to userText)
            if (sessionCommittedTurns.size > 24) sessionCommittedTurns.removeAt(0)
        }
        if (aiText.isNotBlank()) synchronized(sessionCommittedTurns) {
            sessionCommittedTurns.add("model" to aiText)
            if (sessionCommittedTurns.size > 24) sessionCommittedTurns.removeAt(0)
        }
        val tid = liveSessionThreadId ?: _currentThreadId.value ?: return
        val sessionName = _liveSessionTitle.value
        val aiName = _aiAssistantName.value

        viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
            val newMsgs = mutableListOf<ChatMessage>()
            val newApi = mutableListOf<OllamaMessage>()
            if (userText.isNotBlank()) {
                newMsgs.add(ChatMessage(text = userText, isUser = true, attachmentMimeType = "audio/live", attachmentName = aiName))
                newApi.add(OllamaMessage("user", userText))
            }
            if (aiText.isNotBlank()) {
                newMsgs.add(ChatMessage(text = aiText, isUser = false, attachmentMimeType = "audio/live", attachmentName = aiName))
                newApi.add(OllamaMessage("assistant", aiText))
            }

            val updated = _threads.value.map { thread ->
                if (thread.id == tid) {
                    val autoTitle = if (userText.isNotBlank() && isDefaultThreadTitle(thread.title)) {
                        userText.take(38)
                    } else thread.title
                    if (autoTitle != _liveSessionTitle.value && tid == liveSessionThreadId && isDefaultThreadTitle(_liveSessionTitle.value)) {
                        _liveSessionTitle.value = autoTitle
                    }
                    thread.copy(
                        title = autoTitle,
                        isLiveSession = true,
                        messages = thread.messages + newMsgs,
                        apiHistory = thread.apiHistory + newApi,
                        timestamp = System.currentTimeMillis()
                    )
                } else thread
            }
            _threads.value = sortThreadsPinnedFirst(updated)
            if (_currentThreadId.value == tid) {
                _messages.value = _threads.value.firstOrNull { it.id == tid }?.messages ?: _messages.value
            }
            saveThreads()
        }

        // Persistir en memoria vectorial local + nube (Neon)
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            if (userText.length >= 16) {
                val summary = if (aiText.isNotBlank()) {
                    "Usuario: ${userText.take(150)} | Seguimiento ($aiName): ${aiText.take(120)}"
                } else {
                    "Usuario: ${userText.take(200)}"
                }
                com.example.clinical.ClinicalMemoryService(getApplication())
                    .storeInsight("voz", summary)
            }
            repository.recordLiveTurn(
                sessionTitle = sessionName,
                userMessage = userText,
                assistantReply = aiText
            )
        }
    }

    private fun startLiveInactivityWatchdog() {
        liveInactivityJob?.cancel()
        liveInactivityJob = viewModelScope.launch {
            while (_isLiveMode.value) {
                delay(20_000)
                if (!_isLiveMode.value || !isLiveSetupComplete) continue
                val idleMs = System.currentTimeMillis() - lastLiveActivityMs
                if (idleMs > 102_000L) {
                    lastLiveActivityMs = System.currentTimeMillis()
                    scheduleLiveReconnect("Pausa prolongada")
                }
            }
        }
    }

    private fun scheduleLiveReconnect(reason: String) {
        if (!_isLiveMode.value) return
        if (liveReconnectAttempts >= 4) {
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                _isLiveConnecting.value = false
                _isLiveReconnecting.value = false
                _isAiSpeakingLive.value = false
                _liveVisualState.value = 0
                _liveError.value = reason
                _liveStatus.value = "Sesión interrumpida"
            }
            return
        }
        val attempt = liveReconnectAttempts++
        val delayMs = minOf(4000L, 800L * (attempt + 1))
        liveReconnectJob?.cancel()
        liveReconnectJob = viewModelScope.launch {
            _isLiveReconnecting.value = true
            _isLiveConnecting.value = true
            _liveVisualState.value = 0
            _liveStatus.value = "Reconectando..."
            delay(delayMs)
            if (!_isLiveMode.value) return@launch
            connectLiveSocket(isResume = true)
        }
    }

    private suspend fun connectLiveSocket(isResume: Boolean) {
        val aiName = _aiAssistantName.value
        val title = _liveSessionTitle.value
        val baseMemoryContext = try {
            com.example.clinical.ClinicalMemoryService(getApplication())
                .retrieveRelevantContext(title, topK = 5)
        } catch (_: Exception) {
            ""
        }
        val habitsSummary = runCatching {
            com.example.clinical.HabitsStore.buildContextSummary(getApplication())
        }.getOrDefault("")
        val healthSummary = settingsPrefs.getString("health_connect_summary", "").orEmpty().trim()
        val memoryContext = listOfNotNull(
            baseMemoryContext.takeIf { it.isNotBlank() },
            habitsSummary.takeIf { it.isNotBlank() },
            healthSummary.takeIf { it.isNotBlank() }?.let { "Salud reciente: $it" }
        ).joinToString("\n")
        val tokenResult = repository.requestLiveVoiceToken(
            assistantName = aiName,
            sessionTitle = title,
            memoryContext = memoryContext,
            resumeHandle = if (isResume) liveResumptionHandle else null,
            visionEnabled = _isLiveCameraEnabled.value,
            sessionMode = if (_isMediationMode.value) "mediation" else "individual",
            otherPersonName = _otherPersonName.value,
            relationshipContext = _relationshipContext.value,
            debateListenMode = _debateListenMode.value
        )
        if (!_isLiveMode.value) return
        if (!tokenResult.error.isNullOrBlank() || tokenResult.wsUrl.isBlank()) {
            _isLiveConnecting.value = false
            _isLiveReconnecting.value = false
            _liveError.value = tokenResult.error ?: "No se pudo conectar con $aiName."
            _liveStatus.value = "No se pudo conectar"
            return
        }
        if (!isResume) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                liveAudioEngine?.startPlayback()
                liveAudioEngine?.startRecording()
            }
            if (!_isLiveMode.value) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    liveAudioEngine?.stopRecording()
                    liveAudioEngine?.stopPlayback()
                }
                return
            }
        }
        geminiLiveClient?.connectWithToken(tokenResult.wsUrl, tokenResult.setupMessage)
        startLiveInactivityWatchdog()
    }

    fun startLiveSession(customTitle: String? = null, startNewThread: Boolean = false) {
        if (_isLiveConnecting.value && !_isLiveReconnecting.value) return

        // Asegurar un hilo dedicado o continuar el activo
        val activeThread = if (startNewThread || _currentThreadId.value == null) {
            val clean = customTitle?.trim().takeIf { !it.isNullOrBlank() } ?: "Sesión de voz"
            val newT = ChatThread(
                title = clean,
                messages = emptyList(),
                apiHistory = emptyList(),
                isLiveSession = true
            )
            _threads.value = sortThreadsPinnedFirst(listOf(newT) + _threads.value)
            _currentThreadId.value = newT.id
            _messages.value = emptyList()
            saveThreads()
            newT
        } else {
            val current = _threads.value.firstOrNull { it.id == _currentThreadId.value }
            if (current != null && !customTitle.isNullOrBlank()) {
                renameThread(current.id, customTitle)
                _threads.value.firstOrNull { it.id == current.id } ?: current
            } else {
                current
            }
        }

        liveSessionThreadId = activeThread?.id
        _liveSessionTitle.value = customTitle?.trim().takeIf { !it.isNullOrBlank() }
            ?: activeThread?.title?.takeIf { !isDefaultThreadTitle(it) }
            ?: "Sesión de voz"
        liveHistoryToInject = activeThread?.messages
            ?.filter { it.text.isNotBlank() && !it.isSystemLog }
            ?.takeLast(10)
            ?.map { (if (it.isUser) "user" else "model") to it.text }
            ?: emptyList()
        didInjectLiveHistory = false
        liveResumptionHandle = null
        liveReconnectAttempts = 0
        pendingLiveUserUtterance.clear()
        pendingLiveAiUtterance.clear()

        isLiveSetupComplete = false
        resetLiveSpectrum()
        lastLiveActivityMs = System.currentTimeMillis()
        _isLiveMode.value = true
        _isLiveConnecting.value = true
        _isLiveReconnecting.value = false
        _isLiveMuted.value = false
        _isAiSpeakingLive.value = false
        _liveVisualState.value = 0
        _liveError.value = null
        _liveUserTranscript.value = ""
        _liveAiTranscript.value = ""
        _liveStatus.value = "Conectando con ${_aiAssistantName.value}..."
        liveAudioEngine?.isMuted = false

        viewModelScope.launch {
            connectLiveSocket(isResume = false)
        }
    }

    fun interruptLiveAi() {
        NexusLiveHaptics.playInterrupt(getApplication())
        liveAudioEngine?.forceInterruptPlayback()
        commitLiveTurn()
        _isAiSpeakingLive.value = false
        _liveVisualState.value = 1
        _liveStatus.value = if (_isLiveMuted.value) "Micrófono en silencio" else "${_aiAssistantName.value} te escucha"
    }

    fun toggleLiveMute() {
        val nextMuted = !_isLiveMuted.value
        _isLiveMuted.value = nextMuted
        liveAudioEngine?.isMuted = nextMuted
        val aiName = _aiAssistantName.value
        if (nextMuted) {
            resetLiveSpectrum()
            geminiLiveClient?.sendAudioStreamEnd()
            _liveStatus.value = if (_isAiSpeakingLive.value) "$aiName está hablando" else "Micrófono en silencio"
        } else {
            lastLiveActivityMs = System.currentTimeMillis()
            _liveStatus.value = if (_isAiSpeakingLive.value) "$aiName está hablando" else "$aiName te escucha"
        }
    }

    fun stopLiveSession() {
        calmPauseJob?.cancel()
        calmPauseJob = null
        val wasMediation = _isMediationMode.value
        val partnerSnapshot = _otherPersonName.value
        val relSnapshot = _relationshipContext.value
        val titleSnapshot = _liveSessionTitle.value
        val turnsSnapshot = synchronized(sessionCommittedTurns) { sessionCommittedTurns.toList() }
        synchronized(sessionCommittedTurns) { sessionCommittedTurns.clear() }
        recentSpeakerSwitches.clear()
        tensionScore = 0f

        commitLiveTurn()
        if (turnsSnapshot.size >= 2) {
            val app = getApplication<Application>()
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                val summary = repository.generateSessionSummary(
                    sessionTitle = titleSnapshot,
                    turns = turnsSnapshot,
                    otherPersonName = if (wasMediation) partnerSnapshot else ""
                )
                if (!summary.isNullOrBlank()) {
                    com.example.clinical.SessionContinuityStore.save(app, summary)
                    if (wasMediation) {
                        com.example.clinical.CaseDossierStore.upsert(app, partnerSnapshot, relSnapshot, summary)
                    }
                }
            }
        }
        isLiveSetupComplete = false
        resetLiveSpectrum()
        liveAiSpeakingResetJob?.cancel()
        liveAiSpeakingResetJob = null
        liveReconnectJob?.cancel()
        liveReconnectJob = null
        liveInactivityJob?.cancel()
        liveInactivityJob = null
        liveResumptionHandle = null
        liveReconnectAttempts = 0
        _isLiveMode.value = false
        _isLiveConnecting.value = false
        _isLiveReconnecting.value = false
        _isLiveMuted.value = false
        _isAiSpeakingLive.value = false
        _debateTensionLevel.value = 0f
        _calmPauseSecondsRemaining.value = 0
        _liveVisualState.value = 0
        _isLiveCameraEnabled.value = false
        _liveError.value = null
        _liveStatus.value = "Listo para hablar"
        liveAudioEngine?.isMuted = false
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            liveAudioEngine?.stopRecording()
            liveAudioEngine?.stopPlayback()
            geminiLiveClient?.disconnect()
        }
    }

    private fun startInactivityMonitor() {
        inactivityJob?.cancel()
        inactivityJob = viewModelScope.launch {
            while (true) {
                delay(60000) // Check every minute
                val currentTime = System.currentTimeMillis()
                val diff = currentTime - lastUserActivityTime
                // Proactive greeting after 10 minutes (600,000 ms) of inactivity
                if (diff > 600000 && !_isTyping.value && !_isRecording.value && !_isAudioPlaying.value) {
                    triggerProactiveGreeting()
                    lastUserActivityTime = System.currentTimeMillis()
                }
            }
        }
    }

    private fun triggerProactiveGreeting() {
        val activeId = _currentThreadId.value ?: return
        if (_isTyping.value) return
        
        viewModelScope.launch {
            _isTyping.value = true
            delay(1000)
            
            val settingsPrefs = getApplication<Application>().getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
            val userName = settingsPrefs.getString("user_name", "Usuario") ?: "Usuario"
            val lang = settingsPrefs.getString("app_language", "es") ?: "es"
            
            val greetings = when (lang) {
                "en" -> listOf(
                    "How is your day going, $userName? I'm here whenever you want to reflect on something.",
                    "I've been thinking about our last conversation... how are you feeling right now, $userName?",
                    "Hey, $userName. Just checking in to remind you I'm ready to listen if anything comes to mind.",
                    "Everything okay, $userName? If you need a calm moment to talk things through, I'm here."
                )
                "de" -> listOf(
                    "Wie läuft dein Tag, $userName? Ich bin hier, wenn du über etwas nachdenken möchtest.",
                    "Wie fühlst du dich gerade, $userName? Ich bin bereit zuzuhören.",
                    "Hallo $userName. Ich wollte dich nur erinnern, dass ich für dich da bin.",
                    "Alles in Ordnung, $userName? Melde dich jederzeit für einen ruhigen Austausch."
                )
                "fr" -> listOf(
                    "Comment se passe ta journée, $userName ? Je suis là si tu veux réfléchir à quelque chose.",
                    "Comment te sens-tu en ce moment, $userName ?",
                    "Salut $userName. Je voulais juste te rappeler que je suis à l'écoute.",
                    "Tout va bien, $userName ? Je suis là si tu as besoin d'un moment de calme."
                )
                "pt" -> listOf(
                    "Como está seu dia, $userName? Estou aqui se quiser refletir sobre algo.",
                    "Como você está se sentindo agora, $userName?",
                    "Oi, $userName. Só passando para lembrar que estou pronto para ouvir você.",
                    "Tudo bem por aí, $userName? Se precisar conversar com calma, conte comigo."
                )
                "it" -> listOf(
                    "Come va la tua giornata, $userName? Sono qui se vuoi riflettere su qualcosa.",
                    "Come ti senti in questo momento, $userName?",
                    "Ciao $userName. Volevo solo ricordarti che sono pronto ad ascoltarti.",
                    "Tutto bene, $userName? Se hai bisogno di un momento di calma, ci sono."
                )
                else -> listOf(
                    "¿Cómo va tu día, $userName? Aquí sigo disponible por si necesitas reflexionar sobre algo.",
                    "Me he quedado pensando en nuestra última charla... ¿te sientes bien en este momento, $userName?",
                    "Ey, $userName. Solo pasaba por aquí para recordarte que estoy listo para escucharte si surge alguna idea o inquietud.",
                    "¿Todo en orden, $userName? Si necesitas un momento de calma o debate, ya sabes dónde encontrarme."
                )
            }
            val text = greetings.random()
            
            val aiMsg = ChatMessage(text = text, isUser = false)
            _messages.value = _messages.value + aiMsg
            
            val updatedThreads = _threads.value.map {
                if (it.id == activeId) {
                    it.copy(
                        messages = it.messages + aiMsg,
                        apiHistory = it.apiHistory + OllamaMessage("assistant", text)
                    )
                } else it
            }
            _threads.value = updatedThreads
            saveThreads()
            _isTyping.value = false
            
            // TTS
            viewModelScope.launch {
                val settingsPrefs = getApplication<Application>().getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
                playTts(text, settingsPrefs)
            }
        }
    }

    private fun sanitizeTextForTts(rawText: String): String {
        val sb = java.lang.StringBuilder()
        for (i in 0 until rawText.length) {
            val codePoint = rawText.codePointAt(i)
            // Skip surrogate pairs and unassigned/other symbols
            val type = Character.getType(codePoint)
            if (type != Character.SURROGATE.toInt() && 
                type != Character.OTHER_SYMBOL.toInt() && 
                type != Character.UNASSIGNED.toInt() &&
                codePoint < 0xFF00
            ) {
                sb.appendCodePoint(codePoint)
            }
        }
        var clean = sb.toString()
        clean = clean.replace("*", "")
        clean = clean.replace("#", "")
        clean = clean.replace("_", "")
        clean = clean.replace("===", "")
        clean = clean.replace("---", "")
        clean = clean.replace(Regex("\\s+"), " ").trim()
        return clean
    }

    private suspend fun playTts(text: String, settingsPrefs: android.content.SharedPreferences) {
        // Voz automática robótica deshabilitada permanentemente por solicitud del usuario
        _isAudioPlaying.value = false
    }

    fun sendLiveImageFrame(jpegData: ByteArray) {
        // Solo voz en tiempo real con Áurea (el flujo live v1beta usa audio PCM bidireccional)
    }

    private fun initSpeechRecognizer() {
        mainHandler.post {
            if (SpeechRecognizer.isRecognitionAvailable(getApplication())) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(getApplication())
                speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {
                        _rmsLevel.value = rmsdB
                    }
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {
                        _isRecording.value = false
                        _rmsLevel.value = 0f
                    }
                    override fun onError(error: Int) {
                        _isRecording.value = false
                        _rmsLevel.value = 0f
                    }
                    override fun onResults(results: Bundle?) {
                        _isRecording.value = false
                        _rmsLevel.value = 0f
                        // Traditional transcription silenced to allow deep audio processing via processAudio(audioData)
                    }
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
        }
    }

    fun startRecording() {
        lastUserActivityTime = System.currentTimeMillis()
        if (!_isRecording.value) {
            _isRecording.value = true
            audioRecorderHelper.startRecording("nexus_voice_input")
            amplitudePollJob?.cancel()
            amplitudePollJob = viewModelScope.launch {
                while (_isRecording.value) {
                    _rmsLevel.value = audioRecorderHelper.getAmplitudeNormalized() * 14f
                    delay(50)
                }
            }
        }
    }

    fun stopRecording() {
        if (_isRecording.value) {
            _isRecording.value = false
            amplitudePollJob?.cancel()
            amplitudePollJob = null
            _rmsLevel.value = 0f
            val audioBase64 = audioRecorderHelper.stopRecording()
            if (audioBase64 != null) {
                processAudio(audioBase64)
            }
        }
    }

    fun cancelRecording() {
        if (_isRecording.value) {
            _isRecording.value = false
            amplitudePollJob?.cancel()
            amplitudePollJob = null
            _rmsLevel.value = 0f
            audioRecorderHelper.stopRecording()
        }
    }

    private fun processAudio(audioData: String) {
        // Direct native multimodal audio processing (like ChatGPT / Gemini) — no raw transcription step
        runAudioFallback(audioData)
    }

    private fun runAudioFallback(audioData: String) {
        val activeId = _currentThreadId.value ?: return
        
        val userMsg = ChatMessage(
            text = "Nota de voz",
            isUser = true,
            attachmentMimeType = "audio/mp4",
            attachmentName = "Nota de voz"
        )
        _messages.value = _messages.value + userMsg
        
        val refreshedThreads = _threads.value.map {
            if (it.id == activeId) {
                it.copy(
                    messages = it.messages + userMsg,
                    apiHistory = it.apiHistory + OllamaMessage("user", "[Nota de voz enviada]")
                )
            } else it
        }
        _threads.value = refreshedThreads
        saveThreads()
        _isTyping.value = true

        currentGenerationJob?.cancel()
        currentGenerationJob = viewModelScope.launch {
            var aiResponseAccumulated = ""
            val currentAiMessageId = java.util.UUID.randomUUID().toString()

            val currentThreadData = _threads.value.find { it.id == activeId }
            val historyForApi = currentThreadData?.apiHistory ?: emptyList()
            
            repository.streamMessage(
                prompt = "Escucha directamente este audio del usuario y responde de forma natural, clara y empática a lo que dice, sin transcribirlo literalmente.",
                history = historyForApi,
                audioData = audioData,
                attachmentMimeType = "audio/mp4"
            ).collect { event ->
                when (event) {
                    is OllamaResponseEvent.Chunk -> {
                        _isTyping.value = false
                        aiResponseAccumulated += event.text
                        
                        val currentList = _messages.value.toMutableList()
                        val existingIndex = currentList.indexOfFirst { it.id == currentAiMessageId }
                        val updatedMsg = ChatMessage(id = currentAiMessageId, text = aiResponseAccumulated, isUser = false)
                        
                        if (existingIndex != -1) {
                            currentList[existingIndex] = updatedMsg
                        } else {
                            currentList.add(updatedMsg)
                        }
                        _messages.value = currentList
                    }
                    is OllamaResponseEvent.Error -> {
                        _isTyping.value = false
                        val errMsg = ChatMessage(
                            text = "No pude procesar esa nota de voz en este momento. Intenta grabarla nuevamente.",
                            isUser = false
                        )
                        _messages.value = _messages.value + errMsg
                    }
                    is OllamaResponseEvent.Done -> {
                        _isTyping.value = false
                        viewModelScope.launch {
                            val settingsPrefs = getApplication<Application>().getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
                            playTts(aiResponseAccumulated, settingsPrefs)
                        }
                    }
                    else -> {}
                }
            }
        }
    }


    private fun loadThreads() {
        try {
            val json = prefs.getString("saved_threads", null)
            if (!json.isNullOrEmpty()) {
                val wrapper = threadListAdapter.fromJson(json)
                if (wrapper != null && wrapper.threads.isNotEmpty()) {
                    _threads.value = wrapper.threads.sortedByDescending { it.timestamp }
                    val lastThreadId = _threads.value.first().id
                    _currentThreadId.value = lastThreadId
                    _messages.value = _threads.value.first().messages
                    return
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        
        // Default first thread if empty
        val defaultThread = createDefaultThread()
        _threads.value = listOf(defaultThread)
        _currentThreadId.value = defaultThread.id
        _messages.value = defaultThread.messages
        saveThreads()
    }

    private fun getTimeOfDayGreeting(userName: String): String {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val aiName = _aiAssistantName.value
        return when (hour) {
            in 0..5 -> "Hola en esta silenciosa madrugada, $userName. Siento el profundo sosiego de estas horas tardías. Soy $aiName, tu acompañante de bienestar cognitivo. ¿Qué ronda por tu mente en este momento del desvelo o descanso?"
            in 6..11 -> "Buenos días, $userName. Espero que tengas un despertar pacífico y lleno de claridad. Soy $aiName, tu acompañante de bienestar cognitivo. ¿Cómo inicia tu jornada de hoy?"
            12, 13 -> "Hola, $userName. Es mediodía, un momento perfecto para una pausa reflexiva, consciente de tu respiración y ritmo. Soy $aiName, tu acompañante de bienestar cognitivo. ¿Cómo marcha tu día hasta ahora?"
            in 14..18 -> "Buenas tardes, $userName. Acompañándote en el transcurso de este día. Soy $aiName, tu acompañante de bienestar cognitivo y emocional. ¿A qué reflexiones te enfrentas en esta tarde?"
            else -> "Buenas noches, $userName. Al cierre de este día, un espacio seguro para reflexionar, procesar y encontrar calma. Soy $aiName, tu acompañante de bienestar cognitivo. ¿Cómo te sientes al finalizar tu jornada de hoy?"
        }
    }

    private fun createDefaultThread(): ChatThread {
        val settingsPrefs = getApplication<Application>().getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
        val userName = settingsPrefs.getString("user_name", "Usuario") ?: "Usuario"
        val aiName = _aiAssistantName.value
        val greeting = getTimeOfDayGreeting(userName)
        return ChatThread(
            title = "Bienvenido · $aiName",
            messages = listOf(
                ChatMessage(text = greeting, isUser = false)
            ),
            apiHistory = emptyList()
        )
    }

    private fun saveThreads() {
        try {
            val wrapper = ChatThreadWrapper(_threads.value)
            val json = threadListAdapter.toJson(wrapper)
            prefs.edit().putString("saved_threads", json).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun createNewThread() {
        val settingsPrefs = getApplication<Application>().getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
        val userName = settingsPrefs.getString("user_name", "Usuario") ?: "Usuario"
        val greeting = getTimeOfDayGreeting(userName)
        val newThread = ChatThread(
            title = "Nueva Consulta",
            messages = listOf(
                ChatMessage(text = greeting, isUser = false)
            ),
            apiHistory = emptyList()
        )
        _threads.value = listOf(newThread) + _threads.value.filter { it.id != newThread.id }
        _currentThreadId.value = newThread.id
        _messages.value = newThread.messages
        saveThreads()
    }

    /**
     * Abre un chat dedicado de terapia interpersonal para trabajar la relación
     * con un contacto cercano específico. Nexus inicia la conversación como psicólogo clínico.
     */
    fun startContactTherapySession(contactName: String, relation: String, pendingIssues: List<String>) {
        val cleanName = contactName.trim().ifBlank { "esta persona" }
        val cleanRelation = relation.trim().ifBlank { "Cercano" }
        val issuesFormatted = pendingIssues.mapIndexed { i, item -> "${i + 1}. $item" }.joinToString("\n")

        val openingMessage = if (pendingIssues.isNotEmpty()) {
            "Abrí este espacio privado para trabajar con calma tu relación con $cleanName ($cleanRelation).\n\n" +
                "Veo que tienes anotado como pendiente:\n$issuesFormatted\n\n" +
                "Tómate tu tiempo, sin presión ni juicios. Cuéntame qué ha estado ocurriendo recientemente con $cleanName o por cuál de estos puntos prefieres que empecemos."
        } else {
            "Abrí este espacio privado para hablar con calma sobre tu relación con $cleanName ($cleanRelation).\n\n" +
                "Aquí puedes expresarte con total libertad y sin juicios. Cuéntame: ¿qué está sucediendo con $cleanName en este momento, qué te ha generado malestar o qué te gustaría aclarar hoy?"
        }

        val sessionSystemContext = buildString {
            append("[CONTEXTO DE SESIÓN DE TERAPIA INTERPERSONAL]\n")
            append("Este chat es un espacio terapéutico dedicado exclusivamente a trabajar la relación del usuario con $cleanName ($cleanRelation).\n")
            if (pendingIssues.isNotEmpty()) {
                append("Situaciones pendientes que el usuario anotó previamente:\n$issuesFormatted\n")
            }
            append("Tu rol: actúa como un psicólogo clínico senior, maduro, estructurado y profundamente humano. ")
            append("No juzgues a ninguna de las partes; ayuda al usuario a identificar sus emociones, necesidades no cubiertas, dinámicas relacionales, límites sanos y opciones concretas de comunicación asertiva. ")
            append("Haz preguntas reflexivas precisas y da seguimiento continuo a lo que el usuario comparta sobre $cleanName.")
        }

        val newThread = ChatThread(
            title = "Terapia · $cleanName",
            messages = listOf(
                ChatMessage(text = openingMessage, isUser = false)
            ),
            apiHistory = listOf(
                OllamaMessage(role = "system", content = sessionSystemContext),
                OllamaMessage(role = "assistant", content = openingMessage)
            )
        )
        _threads.value = listOf(newThread) + _threads.value.filter { it.id != newThread.id }
        _currentThreadId.value = newThread.id
        _messages.value = newThread.messages
        saveThreads()
    }

    fun selectThread(threadId: String) {
        val thread = _threads.value.find { it.id == threadId }
        if (thread != null) {
            _currentThreadId.value = threadId
            _messages.value = thread.messages
        }
    }

    fun renameThread(threadId: String, newTitle: String) {
        val clean = newTitle.trim().take(60)
        if (clean.isBlank()) return
        val updated = _threads.value.map {
            if (it.id == threadId) it.copy(title = clean, timestamp = System.currentTimeMillis()) else it
        }
        _threads.value = sortThreadsPinnedFirst(updated)
        saveThreads()
    }

    fun togglePinThread(threadId: String) {
        val updated = _threads.value.map {
            if (it.id == threadId) it.copy(isPinned = !it.isPinned) else it
        }
        _threads.value = sortThreadsPinnedFirst(updated)
        saveThreads()
    }

    fun deleteThread(threadId: String) {
        val filtered = _threads.value.filter { it.id != threadId }
        _threads.value = filtered
        
        if (_currentThreadId.value == threadId) {
            if (filtered.isNotEmpty()) {
                val first = filtered.first()
                _currentThreadId.value = first.id
                _messages.value = first.messages
            } else {
                val newThread = createDefaultThread()
                _threads.value = listOf(newThread)
                _currentThreadId.value = newThread.id
                _messages.value = newThread.messages
            }
        }
        saveThreads()
    }

    fun clear() {
        val defaultThread = createDefaultThread()
        val activeId = _currentThreadId.value
        if (activeId != null) {
            val updated = _threads.value.map {
                if (it.id == activeId) {
                    it.copy(
                        title = "Consulta Reiniciada",
                        messages = defaultThread.messages,
                        apiHistory = emptyList()
                    )
                } else it
            }
            _threads.value = updated
            _messages.value = defaultThread.messages
            saveThreads()
        }
    }

    fun addSystemLog(log: String) {
        val sanitized = NexusLogSanitizer.forUserDisplay(log)
        if (!sanitized.startsWith("[SYS_ERR]") && !sanitized.startsWith("[NEXUS]")) return
        val activeId = _currentThreadId.value ?: return
        val logMsg = ChatMessage(text = sanitized, isUser = false, isSystemLog = true)
        val currentMsgs = _messages.value + logMsg
        _messages.value = currentMsgs
        
        val updatedThreads = _threads.value.map {
            if (it.id == activeId) {
                it.copy(messages = currentMsgs)
            } else it
        }
        _threads.value = updatedThreads
        saveThreads()
    }

    fun runNexusDiagnosticTest() {
        val testText = "Test de conexión: verificando matriz cognitiva Nexus."
        val activeId = _currentThreadId.value ?: return

        // addSystemLog("[SYS_TEST]: Capturando string de entrada... OK")
        NexusIntelligenceService.logActivity(getApplication(), "diagnóstico_test", "ejecutado")
        
        val userMsg = ChatMessage(text = testText, isUser = true)
        _messages.value = _messages.value + userMsg
        
        // addSystemLog("[SYS_TEST]: Pintando mensaje de usuario en UI... OK")
        // addSystemLog("[SYS_TEST]: Despachando payload HTTP a Ollama (gpt-oss:120b-cloud)... AWAITING")
        
        var refreshedThreads = _threads.value.map {
            if (it.id == activeId) {
                it.copy(
                    apiHistory = it.apiHistory + OllamaMessage("user", testText)
                )
            } else it
        }
        _threads.value = refreshedThreads
        saveThreads()

        _isTyping.value = true

        viewModelScope.launch {
            var aiResponseAccumulated = ""
            val currentAiMessageId = java.util.UUID.randomUUID().toString()

            val currentThreadData = _threads.value.find { it.id == activeId }
            val historyForApi = currentThreadData?.apiHistory ?: emptyList()
            
            // Check API key first
            val geminiKey = GeminiClient.getApiKey()
            val backupKey = com.example.ai.OpenAiConnectivityService(getApplication()).getSecureApiKey()
            
            if (geminiKey.isBlank() || geminiKey.contains("MY_GEMINI_API_KEY")) {
                if (backupKey.isBlank()) {
                    _isTyping.value = false
                    val errMsg = ChatMessage(
                        text = "No se pudo conectar con el servidor de Nexus. Revisa tu conexión e inténtalo nuevamente.",
                        isUser = false
                    )
                    _messages.value = _messages.value + errMsg
                    return@launch
                }
            }
            
            var connectionEstablished = false

            repository.streamMessage(testText, historyForApi).collect { event ->
                when (event) {
                    is OllamaResponseEvent.SystemLog -> { addSystemLog(event.log) }
                    is OllamaResponseEvent.Chunk -> {
                        if (!connectionEstablished) {
                            connectionEstablished = true
                            // addSystemLog("[SYS_TEST]: Conexión exitosa. Recibiendo stream de datos...")
                        }
                        _isTyping.value = false
                        aiResponseAccumulated += event.text
                        
                        val currentList = _messages.value.toMutableList()
                        val existingIndex = currentList.indexOfFirst { it.id == currentAiMessageId }
                        val updatedMsg = ChatMessage(id = currentAiMessageId, text = aiResponseAccumulated, isUser = false)
                        
                        if (existingIndex != -1) {
                            currentList[existingIndex] = updatedMsg
                        } else {
                            currentList.add(updatedMsg)
                        }
                        _messages.value = currentList
                    }
                    is OllamaResponseEvent.Error -> {
                        _isTyping.value = false
                        addSystemLog("[SYS_TEST_ERR]: HTTP_EXCEPTION o TIMEOUT. Servidor inaccesible. Detalle: ${event.message}")
                    }
                    is OllamaResponseEvent.Done -> {
                        _isTyping.value = false
                        addSystemLog("[SYS_TEST]: Diagnóstico completado exitosamente.")
                    }
                }
            }
        }
    }

    private fun getBase64FromUri(context: android.content.Context, uriString: String): String? {
        return try {
            val uri = android.net.Uri.parse(uriString)
            val inputStream = context.contentResolver.openInputStream(uri)
            val bytes = inputStream?.use { it.readBytes() }
            if (bytes != null) {
                android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            } else null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun sendMessage(text: String, attachmentUri: String? = null, attachmentMimeType: String? = null, attachmentName: String? = null) {
        val list = if (attachmentUri != null) {
            listOf(
                PendingAttachmentItem(
                    uri = attachmentUri,
                    mimeType = attachmentMimeType ?: "application/octet-stream",
                    name = attachmentName ?: "Archivo"
                )
            )
        } else emptyList()
        sendMessageWithAttachments(text, list)
    }

    fun sendMessageWithAttachments(text: String, attachments: List<PendingAttachmentItem>) {
        val safeAttachments = attachments.take(15)
        val primary = safeAttachments.firstOrNull()
        lastUserActivityTime = System.currentTimeMillis()
        if (text.isBlank() && safeAttachments.isEmpty()) return
        if (com.example.clinical.CrisisSupportHelper.containsCrisisSignal(text)) {
            _crisisBannerVisible.value = true
        }

        viewModelScope.launch {
            repository.synthesizeMemoriesIfNecessary()
        }

        val activeId = _currentThreadId.value ?: return

        // Log user questions for local telemetry/security monitoring
        com.example.utils.TelemetryLogger.logUserQuestion(getApplication(), text)

        // CHECK QUOTAS
        if (!subscriptionManager.canSendMessage()) {
            _showQuotaLimitAlert.value = true
            triggerInAppNotification(
                title = "Límite diario alcanzado",
                body = "Has llegado al límite diario del Plan Gratuito (30/30). Actualiza al Plan Profesional para continuar."
            )
            return
        }
        if (safeAttachments.isNotEmpty() && !subscriptionManager.canUploadFile()) {
            triggerInAppNotification(
                title = "Límite de archivos",
                body = "Has alcanzado el límite diario de archivos del Plan Gratuito."
            )
            return
        }

        subscriptionManager.consumeMessage()
        if (safeAttachments.isNotEmpty()) {
            subscriptionManager.consumeUpload()
        }

        val userMsg = ChatMessage(
            text = text,
            isUser = true,
            attachmentUri = primary?.uri,
            attachmentMimeType = primary?.mimeType,
            attachmentName = primary?.name,
            attachmentUris = safeAttachments.map { it.uri },
            attachmentMimeTypes = safeAttachments.map { it.mimeType },
            attachmentNames = safeAttachments.map { it.name }
        )
        val currentMsgs = _messages.value + userMsg
        _messages.value = currentMsgs

        var refreshedThreads = _threads.value.map {
            if (it.id == activeId) {
                val newTitle = if (it.title == "Nueva Consulta" || it.title == "Bienvenido a Nexus" || it.messages.size <= 2) {
                    val previewText = if (text.isNotBlank()) text else (primary?.name ?: "Archivo")
                    if (previewText.length > 25) previewText.take(22) + "..." else previewText
                } else {
                    it.title
                }
                it.copy(
                    title = newTitle,
                    messages = currentMsgs,
                    apiHistory = it.apiHistory + OllamaMessage("user", text)
                )
            } else it
        }
        _threads.value = refreshedThreads
        saveThreads()

        _isTyping.value = true

        currentGenerationJob?.cancel()
        currentGenerationJob = viewModelScope.launch {
            var aiResponseAccumulated = ""
            val currentAiMessageId = java.util.UUID.randomUUID().toString()

            val currentThreadData = _threads.value.find { it.id == activeId }
            var historyForApi = currentThreadData?.apiHistory ?: emptyList()

            // --- Memoria clínica RAG + biometría real ---
            val memoryService = com.example.clinical.ClinicalMemoryService(getApplication())
            val healthManager = com.example.clinical.HealthConnectManager(getApplication())
            val graphRepo = com.example.clinical.RelationshipGraphRepository(getApplication())

            graphRepo.extractMentions(text).forEach { name ->
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    graphRepo.mentionPerson(name)
                }
            }

            val ragContext = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                memoryService.retrieveRelevantContext(text)
            }
            val bioSnapshot = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                healthManager.readSnapshot()
            }

            val telemetryContext = buildString {
                bioSnapshot?.let { append("[NEXUS_BIO]: ${it.summary}\n") }
                if (ragContext.isNotBlank()) append(ragContext)
            }
            if (telemetryContext.isNotBlank()) {
                historyForApi = historyForApi + OllamaMessage("system", telemetryContext)
            }

            // Read up to 15 attachments safely (imagenes, PDFs, documentos y audio)
            var finalPrompt = text
            val appCtx = getApplication<android.app.Application>()
            val imageMaxDim = if (safeAttachments.size > 4) 800 else 1024
            val imageQuality = if (safeAttachments.size > 4) 72 else 85
            val encodedPayloads = mutableListOf<AttachmentPayload>()

            for (att in safeAttachments) {
                val parsedUri = android.net.Uri.parse(att.uri)
                var resolvedMimeType: String? = att.mimeType
                if (resolvedMimeType.isNullOrBlank() || resolvedMimeType == "application/octet-stream") {
                    resolvedMimeType = appCtx.contentResolver.getType(parsedUri) ?: resolvedMimeType
                }

                val isNativeGeminiMedia = resolvedMimeType != null && (
                    resolvedMimeType.startsWith("image/") ||
                        resolvedMimeType.startsWith("audio/") ||
                        resolvedMimeType.equals("application/pdf", ignoreCase = true)
                    )

                var base64Data: String? = null
                if (resolvedMimeType != null && resolvedMimeType.startsWith("image/")) {
                    base64Data = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        com.example.utils.RobustFileProcessor.compressAndResizeImage(
                            appCtx,
                            parsedUri,
                            maxDimension = imageMaxDim,
                            jpegQuality = imageQuality
                        )
                    }
                    if (base64Data != null) {
                        resolvedMimeType = "image/jpeg"
                    }
                } else if (isNativeGeminiMedia) {
                    base64Data = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        try {
                            appCtx.contentResolver.openInputStream(parsedUri)?.use { input ->
                                val bytes = input.readBytes()
                                if (bytes.size <= 10 * 1024 * 1024) {
                                    android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                                } else null
                            }
                        } catch (_: Exception) { null }
                    }
                }

                if (base64Data == null) {
                    val processed = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        com.example.utils.RobustFileProcessor.processFileToPayload(
                            context = appCtx,
                            uriString = att.uri,
                            mimeType = resolvedMimeType,
                            name = att.name
                        )
                    }
                    when (processed) {
                        is com.example.utils.ProcessedFileResult.Success -> {
                            if (processed.base64Data != null) {
                                base64Data = processed.base64Data
                            } else if (processed.structuredDigest.isNotBlank()) {
                                finalPrompt = "$finalPrompt\n\n[CONTENIDO DEL DOCUMENTO ADJUNTO: ${att.name}]\n${processed.structuredDigest}"
                            }
                        }
                        is com.example.utils.ProcessedFileResult.Error -> {
                            addSystemLog("[NEXUS ERROR]: ${processed.errorMsg}")
                        }
                    }
                }

                if (base64Data != null && !resolvedMimeType.isNullOrBlank()) {
                    encodedPayloads.add(AttachmentPayload(resolvedMimeType, base64Data, att.name))
                }
            }

            val firstPayload = encodedPayloads.firstOrNull()
            val extraPayloads = if (encodedPayloads.size > 1) encodedPayloads.drop(1) else emptyList()

            repository.streamMessage(
                finalPrompt,
                historyForApi,
                attachmentData = firstPayload?.data,
                attachmentMimeType = firstPayload?.mimeType,
                attachmentName = firstPayload?.name,
                extraAttachments = extraPayloads
            ).catch { e ->
                _isTyping.value = false
                _streamingMessageId.value = null
                saveThreads()
            }.collect { event ->
                when (event) {
                    is OllamaResponseEvent.SystemLog -> {
                        // Silent in UI per user request
                    }
                    is OllamaResponseEvent.Chunk -> {
                        _isTyping.value = false
                        _streamingMessageId.value = currentAiMessageId
                        // ChatGPT-style smooth word-by-word streaming (keeps 60fps & never blocks touch scroll)
                        val tokens = Regex("\\S+\\s*|\\s+").findAll(event.text).map { it.value }.toList()
                        val stepSize = if (tokens.size > 160) 3 else 2
                        var idx = 0
                        while (idx < tokens.size) {
                            val end = minOf(idx + stepSize, tokens.size)
                            val piece = tokens.subList(idx, end).joinToString("")
                            aiResponseAccumulated += piece
                            idx = end

                            val currentList = _messages.value.toMutableList()
                            val existingIndex = currentList.indexOfFirst { it.id == currentAiMessageId }
                            val updatedMsg = ChatMessage(id = currentAiMessageId, text = aiResponseAccumulated, isUser = false)

                            if (existingIndex != -1) {
                                currentList[existingIndex] = updatedMsg
                            } else {
                                currentList.add(updatedMsg)
                            }
                            _messages.value = currentList
                            delay(28)
                        }
                    }
                    is OllamaResponseEvent.Error -> {
                        _isTyping.value = false
                        _streamingMessageId.value = null
                        val errorMsg = ChatMessage(text = event.message, isUser = false, isSystemLog = true)
                        _messages.value = _messages.value + errorMsg
                        saveThreads()
                    }
                    is OllamaResponseEvent.Done -> {
                        _isTyping.value = false
                        _streamingMessageId.value = null
                        val (cleanedReply, parsedActions) = com.example.clinical.NexusAIActionParser.parseAndStrip(aiResponseAccumulated)
                        if (parsedActions.isNotEmpty()) {
                            aiResponseAccumulated = cleanedReply
                            val curr = _messages.value.toMutableList()
                            val idx = curr.indexOfFirst { it.id == currentAiMessageId }
                            if (idx != -1) {
                                curr[idx] = curr[idx].copy(text = cleanedReply)
                                _messages.value = curr
                            }
                            executeInAppActions(parsedActions)
                        }
                        
                        // Speak output via TTS
                        viewModelScope.launch {
                            val settingsPrefs = getApplication<Application>().getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
                            playTts(aiResponseAccumulated, settingsPrefs)
                        }

                        if (aiResponseAccumulated.isNotBlank()) {
                            viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                com.example.clinical.ClinicalMemoryService(getApplication())
                                    .storeInsight("sesion", "Usuario: ${text.take(200)}\nNexus: ${aiResponseAccumulated.take(400)}")
                            }
                            com.example.ai.NexusIntelligenceService.analyzeAndStoreInteraction(
                                getApplication(), text, aiResponseAccumulated
                            )
                        }

                        val finalizedMsgs = _messages.value.filter { !it.isSystemLog || it.text.contains("[SYS_") }
                        
                        val updatedThreads = _threads.value.map {
                            if (it.id == activeId) {
                                it.copy(
                                    messages = finalizedMsgs,
                                    apiHistory = it.apiHistory + OllamaMessage("assistant", aiResponseAccumulated),
                                    timestamp = System.currentTimeMillis()
                                )
                            } else it
                        }.sortedByDescending { it.timestamp }
                        
                        _threads.value = updatedThreads
                        _messages.value = finalizedMsgs
                        saveThreads()
                    }
                }
            }
        }
    }

    fun stopGeneration() {
        currentGenerationJob?.cancel()
        currentGenerationJob = null
        _isTyping.value = false
        stopAudio()
    }

    fun stopAudio() {
        chatSpeechJob?.cancel()
        chatSpeechJob = null
        try {
            chatMediaPlayer?.apply {
                if (isPlaying) stop()
                release()
            }
        } catch (_: Exception) {}
        chatMediaPlayer = null
        try {
            tempSpeechFile?.delete()
        } catch (_: Exception) {}
        tempSpeechFile = null
        _speakingMessageId.value = null
        _loadingAudioMessageId.value = null
        _isAudioPlaying.value = false
    }

    /** Lee en voz alta un mensaje del chat usando el modelo neuronal de la IA (/api/ai/tts). */
    fun toggleSpeakMessage(messageId: String, text: String) {
        if (_speakingMessageId.value == messageId || _loadingAudioMessageId.value == messageId) {
            stopAudio()
            return
        }
        if (text.isBlank()) return
        stopAudio()
        _loadingAudioMessageId.value = messageId
        chatSpeechJob = viewModelScope.launch {
            val (audioBytes, mimeType, errorMsg) = repository.synthesizeSpeech(
                text = text,
                voiceName = _aiVoiceName.value
            )
            if (audioBytes == null || audioBytes.isEmpty()) {
                _loadingAudioMessageId.value = null
                _isAudioPlaying.value = false
                if (!errorMsg.isNullOrBlank()) {
                    triggerInAppNotification("Lectura por voz", errorMsg)
                }
                return@launch
            }
            val ext = if ((mimeType ?: "").contains("mpeg") || (mimeType ?: "").contains("mp3")) "mp3" else "wav"
            val outFile = try {
                java.io.File(getApplication<Application>().cacheDir, "nexus_tts_${System.currentTimeMillis()}.$ext").apply {
                    writeBytes(audioBytes)
                }
            } catch (_: Exception) {
                null
            }
            if (outFile == null) {
                _loadingAudioMessageId.value = null
                return@launch
            }
            tempSpeechFile = outFile
            try {
                val player = android.media.MediaPlayer().apply {
                    setAudioAttributes(
                        android.media.AudioAttributes.Builder()
                            .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(outFile.absolutePath)
                    setOnCompletionListener {
                        mainHandler.post { stopAudio() }
                    }
                    setOnErrorListener { _, _, _ ->
                        mainHandler.post { stopAudio() }
                        true
                    }
                    prepare()
                    start()
                }
                chatMediaPlayer = player
                _loadingAudioMessageId.value = null
                _speakingMessageId.value = messageId
                _isAudioPlaying.value = true
            } catch (_: Exception) {
                stopAudio()
                triggerInAppNotification("Lectura por voz", "No se pudo reproducir el audio.")
            }
        }
    }

    /** Regenera cualquier respuesta de la IA usando el turno del usuario inmediatamente anterior. */
    fun regenerateMessage(messageId: String) {
        val activeId = _currentThreadId.value ?: return
        val curr = _messages.value
        val aiIdx = curr.indexOfFirst { it.id == messageId }
        if (aiIdx <= 0) {
            regenerateLastResponse()
            return
        }
        val prevUserIdx = (aiIdx - 1 downTo 0).firstOrNull { curr[it].isUser } ?: return
        val userMsg = curr[prevUserIdx]
        stopAudio()

        val trimmedMsgs = curr.take(prevUserIdx)
        _messages.value = trimmedMsgs

        val rebuiltHistory = trimmedMsgs
            .filter { !it.isSystemLog && it.text.isNotBlank() }
            .map { OllamaMessage(if (it.isUser) "user" else "assistant", it.text) }

        _threads.value = _threads.value.map {
            if (it.id == activeId) it.copy(messages = trimmedMsgs, apiHistory = rebuiltHistory) else it
        }
        saveThreads()

        sendMessage(
            userMsg.text,
            userMsg.attachmentUri,
            userMsg.attachmentMimeType,
            userMsg.attachmentName
        )
    }

    fun regenerateLastResponse() {
        val activeId = _currentThreadId.value ?: return
        
        val lastUserMsgIndex = _messages.value.indexOfLast { it.isUser }
        if (lastUserMsgIndex == -1) return
        
        val lastUserMsg = _messages.value[lastUserMsgIndex]
        
        val msgsWithoutLastInteraction = _messages.value.take(lastUserMsgIndex)
        _messages.value = msgsWithoutLastInteraction
        
        val activeThread = _threads.value.find { it.id == activeId } ?: return
        val apiHistoryWithoutLastInteraction = activeThread.apiHistory.dropLastWhile { it.role == "assistant" }
        val finalApiHistory = if (apiHistoryWithoutLastInteraction.isNotEmpty() && apiHistoryWithoutLastInteraction.last().role == "user" && apiHistoryWithoutLastInteraction.last().content == lastUserMsg.text) {
             apiHistoryWithoutLastInteraction.dropLast(1)
        } else {
             apiHistoryWithoutLastInteraction
        }

        val refreshedThreads = _threads.value.map {
            if (it.id == activeId) {
                it.copy(
                    messages = msgsWithoutLastInteraction,
                    apiHistory = finalApiHistory
                )
            } else it
        }
        _threads.value = refreshedThreads
        
        sendMessage(
            lastUserMsg.text,
            lastUserMsg.attachmentUri,
            lastUserMsg.attachmentMimeType,
            lastUserMsg.attachmentName
        )
    }

    /** Edita el último mensaje del usuario y regenera la respuesta desde ese punto. */
    fun editAndResendLastUserMessage(newText: String) {
        val clean = newText.trim()
        if (clean.isEmpty()) return
        val activeId = _currentThreadId.value ?: return
        val lastUserMsgIndex = _messages.value.indexOfLast { it.isUser }
        if (lastUserMsgIndex == -1) {
            sendMessage(clean)
            return
        }
        val lastUserMsg = _messages.value[lastUserMsgIndex]
        val msgsBefore = _messages.value.take(lastUserMsgIndex)
        _messages.value = msgsBefore

        val activeThread = _threads.value.find { it.id == activeId }
        val apiTrimmed = activeThread?.apiHistory
            ?.dropLastWhile { it.role == "assistant" }
            ?.let { hist ->
                if (hist.isNotEmpty() && hist.last().role == "user" && hist.last().content == lastUserMsg.text) {
                    hist.dropLast(1)
                } else hist
            } ?: emptyList()

        _threads.value = _threads.value.map {
            if (it.id == activeId) it.copy(messages = msgsBefore, apiHistory = apiTrimmed) else it
        }
        saveThreads()
        sendMessage(
            clean,
            lastUserMsg.attachmentUri,
            lastUserMsg.attachmentMimeType,
            lastUserMsg.attachmentName
        )
    }

    /** Solicita una versión refinada de la última respuesta (Profundizar, Más breve o Formato APA 7). */
    fun refineLastResponse(directive: String) {
        val clean = directive.trim()
        if (clean.isEmpty()) return
        sendMessage(clean)
    }

    fun startBreathingGuide(modeName: String, onGuideText: (String) -> Unit) {
        viewModelScope.launch {
            stopAudio()
            _isTyping.value = true
            val settingsPrefs = getApplication<Application>().getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
            val userName = settingsPrefs.getString("user_name", "Usuario") ?: "Usuario"
            val text = when (modeName) {
                "5-5" -> "Hola $userName, te guiaré en la Coherencia Cardíaca. Inhalaremos en 5 segundos y exhalaremos en 5 segundos para balancear tu ritmo cardíaco y calmar tu sistema nervioso. Ponte en una posición cómoda, inhala aire fresco ahora... y exhala liberando toda carga. Sigue este ciclo consciente conmigo."
                "4-4-4-4" -> "Hola $userName, vamos a realizar la respiración de Caja. Inhalaremos en 4 tempos, retendremos el aire por 4, exhalaremos en 4 segundos, y esperaremos 4 segundos antes de volver a inhalar. Esto bloqueará la respuesta de estrés en tu cuerpo. Comienza inhalando en 4... retén en 4... exhala en 4... y espera vacío en 4 tempos. Siente la quietud absoluta."
                "4-7-8" -> "Hola $userName, realizaremos la técnica de Sedación 4-7-8. Inhalaremos en 4 segundos de forma suave, retendremos por 7 segundos con quietud mental, y exhalaremos de forma ruidosa por la boca durante 8 segundos completos estimulando tu nervio vago. Respira suavemente en 4... retén con calma en 7... y exhala por completo en 8 segundos. Siente un relax profundo."
                else -> "Hola, prepárate para regularizar tu respiración consciente con Nexus AI."
            }
            onGuideText(text)
            playTts(text, settingsPrefs)
            _isTyping.value = false
        }
    }

    override fun onCleared() {
        super.onCleared()
        try {
            settingsPrefs.unregisterOnSharedPreferenceChangeListener(aiNamePrefListener)
        } catch (_: Exception) {}
        amplitudePollJob?.cancel()
        liveAiSpeakingResetJob?.cancel()
        stopAudio()
        stopLiveSession()
        speechRecognizer?.destroy()
    }
}
