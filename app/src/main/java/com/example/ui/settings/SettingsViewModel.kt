package com.example.ui.settings

import android.app.Application
import android.content.Context
import android.location.Geocoder
import android.net.Uri
import android.text.format.DateFormat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.FileWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import android.widget.Toast
import android.content.Intent
import androidx.core.content.FileProvider

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    
    private val ctx = application.applicationContext
    private val prefs = ctx.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
    private val profileFile = File(ctx.filesDir, "profile_avatar.jpg")

    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(ctx)

    private val _profileImagePath = MutableStateFlow<String?>(
        if (profileFile.exists()) profileFile.absolutePath else null
    )
    val profileImagePath: StateFlow<String?> = _profileImagePath.asStateFlow()

    private val _userName = MutableStateFlow(prefs.getString("user_name", "Usuario") ?: "Usuario")
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _userSurname = MutableStateFlow(prefs.getString("user_surname", "") ?: "")
    val userSurname: StateFlow<String> = _userSurname.asStateFlow()

    private val _userAge = MutableStateFlow(prefs.getString("user_age", "") ?: "")
    val userAge: StateFlow<String> = _userAge.asStateFlow()

    private val _userSex = MutableStateFlow(prefs.getString("user_sex", "") ?: "")
    val userSex: StateFlow<String> = _userSex.asStateFlow()

    private val _userId = MutableStateFlow(prefs.getString("user_id", "") ?: "")
    val userId: StateFlow<String> = _userId.asStateFlow()

    private val _historialEnabled = MutableStateFlow(prefs.getBoolean("historial_enabled", true))
    val historialEnabled: StateFlow<Boolean> = _historialEnabled.asStateFlow()

    private val _intellectModeEnabled = MutableStateFlow(prefs.getBoolean("intellect_mode_enabled", false))
    val intellectModeEnabled: StateFlow<Boolean> = _intellectModeEnabled.asStateFlow()

    private val _aiMode = MutableStateFlow(prefs.getString("ai_mode", "asistente") ?: "asistente")
    val aiMode: StateFlow<String> = _aiMode.asStateFlow()

    private val _clinicalGroundingEnabled = MutableStateFlow(prefs.getBoolean("clinical_grounding_enabled", true))
    val clinicalGroundingEnabled: StateFlow<Boolean> = _clinicalGroundingEnabled.asStateFlow()

    private val _webSearchAccessEnabled = MutableStateFlow(prefs.getBoolean("web_search_access_enabled", true))
    val webSearchAccessEnabled: StateFlow<Boolean> = _webSearchAccessEnabled.asStateFlow()

    private val _ttsEnabled = MutableStateFlow(prefs.getBoolean("tts_enabled", true))
    val ttsEnabled: StateFlow<Boolean> = _ttsEnabled.asStateFlow()

    private val _cartesiaVoiceId = MutableStateFlow(
        prefs.getString("cartesia_voice_id", com.example.ai.NexusVoice.NEXUS_CLASSIC.id)
            ?: com.example.ai.NexusVoice.NEXUS_CLASSIC.id
    )
    val cartesiaVoiceId: StateFlow<String> = _cartesiaVoiceId.asStateFlow()

    private val _cartesiaSpeed = MutableStateFlow(prefs.getFloat("cartesia_speed", 1.0f))
    val cartesiaSpeed: StateFlow<Float> = _cartesiaSpeed.asStateFlow()

    private val _cartesiaVolume = MutableStateFlow(prefs.getFloat("cartesia_volume", 1.0f))
    val cartesiaVolume: StateFlow<Float> = _cartesiaVolume.asStateFlow()

    private val _cartesiaPitch = MutableStateFlow(prefs.getFloat("cartesia_pitch", 0.0f))
    val cartesiaPitch: StateFlow<Float> = _cartesiaPitch.asStateFlow()

    private val _ttsHapticFeedback = MutableStateFlow(prefs.getBoolean("tts_haptic_feedback", true))
    val ttsHapticFeedback: StateFlow<Boolean> = _ttsHapticFeedback.asStateFlow()

    private val _ttsEngine = MutableStateFlow(
        prefs.getString("tts_engine", "cartesia") ?: "cartesia"
    )
    val ttsEngine: StateFlow<String> = _ttsEngine.asStateFlow()

    // Lista curada de voces Nexus (Cartesia)
    val nexusVoices: List<com.example.ai.NexusVoice> = com.example.ai.NexusVoice.entries

    // Estado de preview de voz
    private val _isPreviewPlaying = MutableStateFlow(false)
    val isPreviewPlaying: StateFlow<Boolean> = _isPreviewPlaying.asStateFlow()

    private var previewEngine: com.example.ai.NexusVoiceEngine? = null

    private val _notificationsEnabled = MutableStateFlow(prefs.getBoolean("notifications_enabled", true))
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private val _passiveAnalysisEnabled = MutableStateFlow(prefs.getBoolean("passive_analysis_enabled", true))
    val passiveAnalysisEnabled: StateFlow<Boolean> = _passiveAnalysisEnabled.asStateFlow()

    private val _updateUrl = MutableStateFlow(prefs.getString("update_url", "https://ais-pre-zmyzfd3sf7i3urnkshvy7g-140472852325.us-east1.run.app/download/nexus.apk") ?: "https://ais-pre-zmyzfd3sf7i3urnkshvy7g-140472852325.us-east1.run.app/download/nexus.apk")
    val updateUrl: StateFlow<String> = _updateUrl.asStateFlow()

    private val ollamaPrefs = com.example.util.SecurePreferencesHelper.getPrefs(ctx, "NexusOllamaSecurePrefs")

    private val _ollamaIp = MutableStateFlow(ollamaPrefs.getString("ollama_ip", "openrouter.ai") ?: "openrouter.ai")
    val ollamaIp: StateFlow<String> = _ollamaIp.asStateFlow()

    private val _ollamaPort = MutableStateFlow(ollamaPrefs.getString("ollama_port", "443") ?: "443")
    val ollamaPort: StateFlow<String> = _ollamaPort.asStateFlow()

    private val _ollamaModel = MutableStateFlow(
        let {
            val raw = ollamaPrefs.getString("ollama_model", "nexus-noos") ?: "nexus-noos"
            if (raw.isBlank()) "nexus-noos" else raw
        }
    )
    val ollamaModel: StateFlow<String> = _ollamaModel.asStateFlow()

    private val _ollamaApiKey = MutableStateFlow(ollamaPrefs.getString("ollama_api_key", "9962ebb627ed4f9fadd0765540cbc9e5.yK4gBN-dX38L6KRwIxe2Ja2g") ?: "9962ebb627ed4f9fadd0765540cbc9e5.yK4gBN-dX38L6KRwIxe2Ja2g")
    val ollamaApiKey: StateFlow<String> = _ollamaApiKey.asStateFlow()

    private val _backendUrl = MutableStateFlow(prefs.getString("backend_url", "https://ais-dev-zmyzfd3sf7i3urnkshvy7g-140472852325.us-east1.run.app/") ?: "https://ais-dev-zmyzfd3sf7i3urnkshvy7g-140472852325.us-east1.run.app/")
    val backendUrl: StateFlow<String> = _backendUrl.asStateFlow()

    private val _appLanguage = MutableStateFlow(prefs.getString("app_language", "es") ?: "es")
    val appLanguage: StateFlow<String> = _appLanguage.asStateFlow()

    val availableLanguages = listOf(
        Pair("es", "Español"),
        Pair("en", "English"),
        Pair("de", "Deutsch"),
        Pair("fr", "Français"),
        Pair("pt", "Português"),
        Pair("it", "Italiano")
    )

    private val _locationName = MutableStateFlow("Desconocida")
    val locationName: StateFlow<String> = _locationName.asStateFlow()

    private val _timeFormat = MutableStateFlow(
        prefs.getString("time_format", "12H") ?: "12H"
    )
    val timeFormat: StateFlow<String> = _timeFormat.asStateFlow()

    private val _temperature = MutableStateFlow("-- °C")
    val temperature: StateFlow<String> = _temperature.asStateFlow()

    private val _highSecurityModeEnabled = MutableStateFlow(prefs.getBoolean("high_security_mode_enabled", false))
    val highSecurityModeEnabled: StateFlow<Boolean> = _highSecurityModeEnabled.asStateFlow()

    private val _behavioralConsistency = MutableStateFlow(0)
    val behavioralConsistency: StateFlow<Int> = _behavioralConsistency.asStateFlow()

    private val _cognitiveDistortion = MutableStateFlow(0)
    val cognitiveDistortion: StateFlow<Int> = _cognitiveDistortion.asStateFlow()

    private val _memoryWeight = MutableStateFlow(0)
    val memoryWeight: StateFlow<Int> = _memoryWeight.asStateFlow()

    private val _selfUnderstanding = MutableStateFlow(0)
    val selfUnderstanding: StateFlow<Int> = _selfUnderstanding.asStateFlow()

    private val _avgLatency = MutableStateFlow(0)
    val avgLatency: StateFlow<Int> = _avgLatency.asStateFlow()
    
    private val _isCalculating = MutableStateFlow(true)
    val isCalculating: StateFlow<Boolean> = _isCalculating.asStateFlow()

    init {
        // Enforce saved language locale configuration on startup automatically
        val savedLang = prefs.getString("app_language", "es") ?: "es"
        // Only apply saved locale if explicitly changed by user and different from current
        if (prefs.contains("app_language")) {
            setAppLocale(ctx, savedLang)
        }

        val savedTimezone = prefs.getString("timezone_id", null)
        if (savedTimezone != null) {
            try {
                java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(savedTimezone))
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        calculateTelemetry()
    }

    private fun calculateTelemetry() {
        viewModelScope.launch(Dispatchers.IO) {
            _isCalculating.value = true
            // Simulate deep analytical processing
            delay(1500)
            
            // In a real scenario, these would query Room databases
            _behavioralConsistency.value = 85
            _cognitiveDistortion.value = 12
            _memoryWeight.value = 42
            _selfUnderstanding.value = 8
            _avgLatency.value = 245
            
            _isCalculating.value = false
        }
    }

    fun updateUserName(name: String) {
        _userName.value = name
        prefs.edit().putString("user_name", name).apply()
    }

    fun updateUserSurname(surname: String) {
        _userSurname.value = surname
        prefs.edit().putString("user_surname", surname).apply()
    }

    fun updateUserAge(age: String) {
        _userAge.value = age
        prefs.edit().putString("user_age", age).apply()
    }

    fun updateUserSex(sex: String) {
        _userSex.value = sex
        prefs.edit().putString("user_sex", sex).apply()
    }

    fun updateUserId(id: String) {
        _userId.value = id
        prefs.edit().putString("user_id", id).apply()
    }

    fun updateUpdateUrl(url: String) {
        _updateUrl.value = url
        prefs.edit().putString("update_url", url).apply()
    }

    fun toggleTimeFormat() {
        val newFormat = if (_timeFormat.value == "24H") "12H" else "24H"
        _timeFormat.value = newFormat
        prefs.edit().putString("time_format", newFormat).apply()
    }

    fun toggleHistorial() {
        val newVal = !_historialEnabled.value
        _historialEnabled.value = newVal
        prefs.edit().putBoolean("historial_enabled", newVal).apply()
    }

    fun toggleIntellectMode() {
        val newVal = !_intellectModeEnabled.value
        _intellectModeEnabled.value = newVal
        prefs.edit().putBoolean("intellect_mode_enabled", newVal).apply()
        // Sync with ai_mode to avoid fragmentation
        if (newVal) {
            setAiMode("debate")
        } else {
            setAiMode("asistente")
        }
    }

    fun setAiMode(mode: String) {
        _aiMode.value = mode
        prefs.edit().putString("ai_mode", mode).apply()
        _intellectModeEnabled.value = (mode == "debate")
        prefs.edit().putBoolean("intellect_mode_enabled", mode == "debate").apply()
    }

    fun toggleClinicalGrounding() {
        val newVal = !_clinicalGroundingEnabled.value
        _clinicalGroundingEnabled.value = newVal
        prefs.edit().putBoolean("clinical_grounding_enabled", newVal).apply()
    }

    fun toggleWebSearchAccess() {
        val newVal = !_webSearchAccessEnabled.value
        _webSearchAccessEnabled.value = newVal
        prefs.edit().putBoolean("web_search_access_enabled", newVal).apply()
    }

    fun toggleNotifications() {
        val newVal = !_notificationsEnabled.value
        _notificationsEnabled.value = newVal
        prefs.edit().putBoolean("notifications_enabled", newVal).apply()
    }

    fun togglePassiveAnalysis() {
        val newVal = !_passiveAnalysisEnabled.value
        _passiveAnalysisEnabled.value = newVal
        prefs.edit().putBoolean("passive_analysis_enabled", newVal).apply()
    }

    fun toggleHighSecurityMode() {
        val newVal = !_highSecurityModeEnabled.value
        _highSecurityModeEnabled.value = newVal
        prefs.edit().putBoolean("high_security_mode_enabled", newVal).apply()
    }

    fun updateCartesiaVoiceId(id: String) {
        _cartesiaVoiceId.value = id
        prefs.edit().putString("cartesia_voice_id", id).apply()
    }

    fun updateCartesiaSpeed(speed: Float) {
        _cartesiaSpeed.value = speed
        prefs.edit().putFloat("cartesia_speed", speed).apply()
    }

    fun updateCartesiaVolume(volume: Float) {
        _cartesiaVolume.value = volume
        prefs.edit().putFloat("cartesia_volume", volume).apply()
    }

    fun toggleTtsHapticFeedback() {
        val newVal = !_ttsHapticFeedback.value
        _ttsHapticFeedback.value = newVal
        prefs.edit().putBoolean("tts_haptic_feedback", newVal).apply()
    }

    fun updateCartesiaPitch(pitch: Float) {
        _cartesiaPitch.value = pitch
        prefs.edit().putFloat("cartesia_pitch", pitch).apply()
    }

    fun updateTtsEngine(engine: String) {
        _ttsEngine.value = engine
        prefs.edit().putString("tts_engine", engine).apply()
    }

    /**
     * Reproduce una muestra de la voz seleccionada para que el usuario la evalúe
     * antes de confirmar el cambio.
     *
     * @param voiceId  ID de la voz Cartesia a previsualizar
     * @param context  Contexto de la UI (Activity/Fragment)
     */
    fun previewVoice(voiceId: String, context: Context) {
        if (_isPreviewPlaying.value) {
            previewEngine?.stop()
            _isPreviewPlaying.value = false
            return
        }
        if (previewEngine == null) {
            previewEngine = com.example.ai.NexusVoiceEngine(context.applicationContext)
        }
        val voice = com.example.ai.NexusVoice.fromId(voiceId)
        val sampleText = "Hola, soy Nexus. Esta es la voz ${voice.displayName}. ¿Cómo puedo ayudarte hoy?"
        _isPreviewPlaying.value = true
        previewEngine?.speak(
            text = sampleText,
            voiceId = voiceId,
            speed = _cartesiaSpeed.value,
            volume = _cartesiaVolume.value,
            onStart = { _isPreviewPlaying.value = true },
            onDone = { _isPreviewPlaying.value = false }
        )
    }

    fun updateOllamaIp(ip: String) {
        _ollamaIp.value = ip
        ollamaPrefs.edit().putString("ollama_ip", ip.trim()).apply()
    }

    fun updateOllamaPort(port: String) {
        _ollamaPort.value = port
        ollamaPrefs.edit().putString("ollama_port", port.trim()).apply()
    }

    fun updateOllamaModel(model: String) {
        _ollamaModel.value = model
        ollamaPrefs.edit().putString("ollama_model", model.trim()).apply()
    }

    fun updateBackendUrl(url: String) {
        _backendUrl.value = url
        prefs.edit().putString("backend_url", url.trim()).apply()
    }

    fun updateOllamaApiKey(key: String) {
        _ollamaApiKey.value = key
        ollamaPrefs.edit().putString("ollama_api_key", key.trim()).apply()
    }

    fun updateAppLanguage(code: String) {
        _appLanguage.value = code
        prefs.edit().putString("app_language", code).apply()
        setAppLocale(ctx, code)
    }

    fun setAppLocale(context: Context, languageCode: String) {
        try {
            val target = androidx.core.os.LocaleListCompat.forLanguageTags(languageCode)
            val current = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales()
            if (current.toLanguageTags() != target.toLanguageTags()) {
                androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(target)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun fetchLocationAndWeather() {
        try {
            fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                if (location != null) {
                    viewModelScope.launch {
                        val city = getCityName(location.latitude, location.longitude)
                        _locationName.value = city
                        prefs.edit().putString("location_name", city).apply()
                        fetchTemperature(location.latitude, location.longitude)
                    }
                }
            }
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    private suspend fun getCityName(lat: Double, lon: Double): String = withContext(Dispatchers.IO) {
        try {
            val geocoder = Geocoder(ctx, Locale.getDefault())
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            if (!addresses.isNullOrEmpty()) {
                return@withContext addresses!![0].locality ?: addresses!![0].subAdminArea ?: addresses!![0].adminArea ?: "Desconocida"
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return@withContext "Desconocida"
    }

    private suspend fun fetchTemperature(lat: Double, lon: Double) = withContext(Dispatchers.IO) {
        try {
            val urlString = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current_weather=true&timezone=auto"
            val url = URL(urlString)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(response)
                
                if (json.has("timezone")) {
                    val timezoneId = json.getString("timezone")
                    prefs.edit().putString("timezone_id", timezoneId).apply()
                    try {
                        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(timezoneId))
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                
                val current = json.getJSONObject("current_weather")
                val temp = current.getDouble("temperature")
                val tempStr = "$temp °C"
                _temperature.value = tempStr
                prefs.edit().putString("temperature", tempStr).apply()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun saveProfileImage(uri: Uri) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                try {
                    ctx.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(profileFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                    _profileImagePath.value = null
                    _profileImagePath.value = profileFile.absolutePath + "?ts=" + System.currentTimeMillis()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            val chatPrefs = ctx.getSharedPreferences("NexusChatPrefs", Context.MODE_PRIVATE)
            chatPrefs.edit().remove("saved_threads").apply()
            
            withContext(Dispatchers.Main) {
                Toast.makeText(ctx, "Historial y Chats eliminados", Toast.LENGTH_SHORT).show()
                // Require an app restart for changes to reflect on ChatScreen.
            }
        }
    }

    fun nuclearWipe() {
        viewModelScope.launch(Dispatchers.IO) {
            // Delete ChatPrefs
            ctx.getSharedPreferences("NexusChatPrefs", Context.MODE_PRIVATE).edit().clear().apply()
            
            // Delete SettingsPrefs (keeping the User ID if needed? No, wipe means wipe, but we keep Premium)
            prefs.edit().clear().apply()
            
            // Call SubscriptionManager nuclearWipe to keep premium status while clearing other usage data
            com.example.billing.SubscriptionManager(ctx).nuclearWipe()
            
            // Delete Profile Image
            if (profileFile.exists()) {
                profileFile.delete()
            }
            
            // Reset state
            _userName.value = "Usuario"
            _userSurname.value = ""
            _userAge.value = ""
            _userSex.value = ""
            _userId.value = ""
            _profileImagePath.value = null
            
            withContext(Dispatchers.Main) {
                Toast.makeText(ctx, "Borrado Nuclear Completo. Reinicie la App.", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun exportData(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Collect Chats + Journal + Mood + Support Contacts into one structured JSON backup
                val chatPrefs = ctx.getSharedPreferences("NexusChatPrefs", Context.MODE_PRIVATE)
                val journalPrefs = ctx.getSharedPreferences("PersonalJournalPrefs", Context.MODE_PRIVATE)
                val wellnessPrefs = ctx.getSharedPreferences("PersonalWellnessPrefs", Context.MODE_PRIVATE)

                val bundle = org.json.JSONObject().apply {
                    put("exportedAt", System.currentTimeMillis())
                    put("app", "Nexus")
                    put("chatsRaw", chatPrefs.getString("saved_threads", "[]") ?: "[]")
                    put("journalNotesRaw", journalPrefs.getString("journal_notes_json", "[]") ?: "[]")
                    put("moodHistoryRaw", journalPrefs.getString("mood_history_json", "[]") ?: "[]")
                    put("supportContactsRaw", wellnessPrefs.getString("support_contacts_json", "[]") ?: "[]")
                }

                val reportsDir = File(context.cacheDir, "reports")
                if (!reportsDir.exists()) reportsDir.mkdirs()
                val exportFile = File(reportsDir, "Nexus_Respaldo_Datos.json")
                FileWriter(exportFile).use { writer ->
                    writer.write(bundle.toString(2))
                }
                
                withContext(Dispatchers.Main) {
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", exportFile)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Exportar respaldo de Nexus"))
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(ctx, "Error al exportar datos", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
