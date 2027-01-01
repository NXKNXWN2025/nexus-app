package com.example.billing

import android.content.Context
import com.example.util.SecurePreferencesHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar

class SubscriptionManager(private val context: Context) {
    private val prefs = SecurePreferencesHelper.getPrefs(context, "NexusSubscriptionPrefs")

    private val _isPremium = MutableStateFlow(prefs.getBoolean("is_premium", false))
    val isPremium: StateFlow<Boolean> = _isPremium.asStateFlow()

    private val _lastSyncStatus = MutableStateFlow(prefs.getString("last_sync_status", "Nunca sincronizado") ?: "Nunca sincronizado")
    val lastSyncStatus: StateFlow<String> = _lastSyncStatus.asStateFlow()

    init {
        checkAndResetDailyQuotas()
        checkSubscriptionExpiration()
    }

    private fun checkSubscriptionExpiration() {
        val isPremium = prefs.getBoolean("is_premium", false)
        if (!isPremium) return
        
        val durationDays = prefs.getInt("premium_duration_days", 0)
        if (durationDays < 0) return // Suscripción de por vida

        val startTime = prefs.getLong("premium_start_time", 0L)
        val currentTime = System.currentTimeMillis()
        val durationMillis = durationDays * 24L * 60L * 60L * 1000L

        if (currentTime - startTime > durationMillis) {
            deactivatePremium()
        }
    }

    private fun checkAndResetDailyQuotas() {
        val lastReset = prefs.getLong("last_reset_time", 0L)
        val currentTime = System.currentTimeMillis()
        
        // Verificar si es un nuevo día
        val lastCalendar = Calendar.getInstance().apply { timeInMillis = lastReset }
        val currentCalendar = Calendar.getInstance().apply { timeInMillis = currentTime }
        
        if (lastReset == 0L ||
            lastCalendar.get(Calendar.DAY_OF_YEAR) != currentCalendar.get(Calendar.DAY_OF_YEAR) || 
            lastCalendar.get(Calendar.YEAR) != currentCalendar.get(Calendar.YEAR)) {
            // Restablecer límites a consumos cero para el día
            val blockTime = prefs.getLong("free_limit_blocked_until", 0L)
            val isCurrentlyBlocked = blockTime > 0L && currentTime < blockTime
            
            val editor = prefs.edit()
            if (!isCurrentlyBlocked) {
                editor.putInt("daily_messages", 0)
            }
            editor.putInt("daily_images", 0)
                .putInt("daily_reports", 0)
                .putInt("daily_uploads", 0)
                .putLong("last_reset_time", currentTime)
                .apply()
        }
    }

    // Límites del Plan Gratuito
    val MAX_MESSAGES = 30
    val MAX_IMAGES = 20
    val MAX_REPORTS = 10
    val MAX_UPLOADS = 30

    // Obtener consumo actual
    val messagesUsed get() = prefs.getInt("daily_messages", 0)
    val imagesUsed get() = prefs.getInt("daily_images", 0)
    val reportsUsed get() = prefs.getInt("daily_reports", 0)
    val uploadsUsed get() = prefs.getInt("daily_uploads", 0)
    val isPromoActive get() = prefs.getBoolean("is_promo_nexus2042", false)
    val hasUsedPromo get() = prefs.getBoolean("used_promo_nexus2042", false)

    fun getBlockedTimeRemaining(): String {
        val blockTime = prefs.getLong("free_limit_blocked_until", 0L)
        val currentTime = System.currentTimeMillis()
        val remainingMillis = blockTime - currentTime
        if (remainingMillis <= 0L) return ""
        val hours = remainingMillis / (1000 * 60 * 60)
        val minutes = (remainingMillis % (1000 * 60 * 60)) / (1000 * 60)
        return String.format("%02dh %02dm", hours, minutes)
    }

    fun isFreeLimitBlocked(): Boolean {
        if (isPremium.value) return false
        val blockTime = prefs.getLong("free_limit_blocked_until", 0L)
        val currentTime = System.currentTimeMillis()
        return blockTime > 0L && currentTime < blockTime
    }

    fun canSendMessage(): Boolean {
        checkAndResetDailyQuotas()
        checkSubscriptionExpiration()
        val isPromo = prefs.getBoolean("is_promo_nexus2042", false)
        if (isPromo) {
            return messagesUsed < 100
        }
        if (isPremium.value) return true

        // check lock/block
        val blockTime = prefs.getLong("free_limit_blocked_until", 0L)
        val currentTime = System.currentTimeMillis()
        if (blockTime > 0L) {
            if (currentTime < blockTime) {
                return false // LOCK-OUT ACTIVE
            } else {
                // Lock expired! Reset and release
                prefs.edit()
                    .putInt("daily_messages", 0)
                    .putLong("free_limit_blocked_until", 0L)
                    .apply()
            }
        }
        return messagesUsed < MAX_MESSAGES
    }
    fun canGenerateImage(): Boolean = isPremium.value || imagesUsed < MAX_IMAGES
    fun canGenerateReport(): Boolean = isPremium.value || reportsUsed < MAX_REPORTS
    fun canUploadFile(): Boolean = isPremium.value || uploadsUsed < MAX_UPLOADS

    fun consumeMessage() {
        val isPromo = prefs.getBoolean("is_promo_nexus2042", false)
        if (isPromo) {
            prefs.edit().putInt("daily_messages", messagesUsed + 1).apply()
            return
        }
        if (!isPremium.value) {
            val newCount = messagesUsed + 1
            val editor = prefs.edit()
            editor.putInt("daily_messages", newCount)
            if (newCount >= MAX_MESSAGES) {
                // Hit the limit! Set a 24-hour lockout block from now
                val blockUntil = System.currentTimeMillis() + (24L * 60L * 60L * 1000L)
                editor.putLong("free_limit_blocked_until", blockUntil)
            }
            editor.apply()
        }
    }

    fun consumeImage() {
         if (!isPremium.value) {
            prefs.edit().putInt("daily_images", imagesUsed + 1).apply()
        }
    }

    fun consumeReport() {
         if (!isPremium.value) {
            prefs.edit().putInt("daily_reports", reportsUsed + 1).apply()
        }
    }

    fun consumeUpload() {
         if (!isPremium.value) {
            prefs.edit().putInt("daily_uploads", uploadsUsed + 1).apply()
        }
    }

    // Gestionar direccion de desembolso USDT
    fun savePayoutAddress(address: String) {
        prefs.edit().putString("payout_usdt_address", address).apply()
    }

    fun getPayoutAddress(): String? {
        return prefs.getString("payout_usdt_address", null)
    }

    // Gestionar solicitudes de pago
    fun savePaymentRequest(
        method: String, 
        referenceDigits: String, 
        phone: String = "", 
        bank: String = "", 
        amount: String = "",
        userId: String = "",
        screenshotBase64: String? = null
    ) {
        val currentSet = prefs.getStringSet("payment_requests", emptySet()) ?: emptySet()
        val requests = HashSet(currentSet)
        val timestamp = System.currentTimeMillis()
        val dateStr = java.text.SimpleDateFormat("dd/MM/yyyy hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(timestamp))
        // status: PENDING, APPROVED, REJECTED
        // Format: method|reference|timestamp|status|phone|bank|amount|userId|dateStr|screenshotBase64
        val safeScreenshot = screenshotBase64?.replace("|", " ") ?: ""
        val newRequest = "$method|$referenceDigits|$timestamp|PENDING|$phone|$bank|$amount|$userId|$dateStr|$safeScreenshot"
        requests.add(newRequest)
        prefs.edit().putStringSet("payment_requests", requests).apply()
    }

    fun nuclearWipe() {
        val requests = prefs.getStringSet("payment_requests", emptySet())
        
        prefs.edit().clear().apply()
        
        prefs.edit()
            .putStringSet("payment_requests", requests)
            .apply()

        // Update the state flows to reflect the preserved premium status
        _isPremium.value = false
    }

    fun getPaymentRequests(): List<String> {
        val currentSet = prefs.getStringSet("payment_requests", emptySet()) ?: emptySet()
        return currentSet.toList().sortedByDescending { 
            it.split("|").getOrNull(2)?.toLongOrNull() ?: 0L
        }
    }

    fun updatePaymentStatus(request: String, newStatus: String) {
        val currentSet = prefs.getStringSet("payment_requests", emptySet()) ?: emptySet()
        val requests = HashSet(currentSet)
        
        // Use the whole string as key to remove it
        if (requests.contains(request)) {
            requests.remove(request)
            val parts = request.split("|").toMutableList()
            // Ensure we have enough parts
            while (parts.size < 4) parts.add("")
            parts[3] = newStatus
            requests.add(parts.joinToString("|"))
            prefs.edit().putStringSet("payment_requests", requests).apply()
        }
    }

    fun deletePaymentRequest(request: String) {
        val currentSet = prefs.getStringSet("payment_requests", emptySet()) ?: emptySet()
        val requests = HashSet(currentSet)
        requests.remove(request)
        prefs.edit().putStringSet("payment_requests", requests).apply()
    }

    suspend fun syncWithSupabase(): Pair<Boolean, String> {
        val settingsPrefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
        var userId = (settingsPrefs.getString("user_id", "")
            ?: settingsPrefs.getString("user_name", "")
            ?: "").trim()

        if (userId.isBlank() || userId == "Usuario" || userId == "[Usuario Anónimo]") {
            userId = settingsPrefs.getString("device_promo_id", "")?.trim().orEmpty()
        }

        if (userId.isBlank()) {
            val error = "Configura tu Cédula/ID o Nombre en Ajustes para verificar tu plan."
            _lastSyncStatus.value = error
            prefs.edit().putString("last_sync_status", error).apply()
            return false to error
        }

        val rawBase = settingsPrefs.getString("backend_url", "https://nexus-backend-b0vm.onrender.com")
            ?.trim()
            ?.trimEnd('/')
            .orEmpty()
        val backendBase = if (rawBase.startsWith("http://") || rawBase.startsWith("https://")) {
            rawBase
        } else {
            "https://nexus-backend-b0vm.onrender.com"
        }

        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val encodedId = java.net.URLEncoder.encode(userId, "UTF-8")
                val url = "$backendBase/api/payments/subscription/$encodedId"
                val client = com.example.util.NexusHttpClient.shared
                val request = okhttp3.Request.Builder().url(url).get().build()

                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string().orEmpty()
                        val json = org.json.JSONObject(body)
                        val isPremiumActive = json.optBoolean("isPremium", false)
                        val remainingDays = json.optInt("remainingDays", 30).coerceAtLeast(1)
                        val timeStamp = java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault()).format(java.util.Date())

                        if (isPremiumActive) {
                            applyPremiumFromServer(remainingDays)
                            val successMsg = "Plan Profesional activo ($remainingDays días restantes · $timeStamp)"
                            _lastSyncStatus.value = successMsg
                            prefs.edit().putString("last_sync_status", successMsg).apply()
                            true to "¡Sincronizado! Tu Plan Profesional está activo ($remainingDays días restantes)."
                        } else {
                            val msg = "Plan Gratuito activo ($timeStamp)"
                            _lastSyncStatus.value = msg
                            prefs.edit().putString("last_sync_status", msg).apply()
                            false to "Tu cuenta está en el Plan Gratuito. Si ya pagaste, reporta tu referencia para activar el Plan Profesional."
                        }
                    } else {
                        val errorMsg = "No se pudo verificar el plan (código ${response.code})"
                        _lastSyncStatus.value = errorMsg
                        prefs.edit().putString("last_sync_status", errorMsg).apply()
                        false to errorMsg
                    }
                }
            } catch (e: Exception) {
                val errorMsg = "Sin conexión con el servidor de Nexus"
                _lastSyncStatus.value = errorMsg
                prefs.edit().putString("last_sync_status", errorMsg).apply()
                false to "No se pudo conectar con el servidor de Nexus. Revisa tu conexión."
            }
        }
    }

    /** Solo para sincronización desde el servidor de Nexus (Neon) o promo controlada. */
    private fun applyPremiumFromServer(durationDays: Int, isPromo: Boolean = false) {
        prefs.edit()
            .putBoolean("is_premium", true)
            .putInt("premium_duration_days", durationDays)
            .putLong("premium_start_time", System.currentTimeMillis())
            .putBoolean("is_promo_nexus2042", isPromo)
            .apply()
        _isPremium.value = true
    }

    fun deactivatePremium() {
        prefs.edit()
            .putBoolean("is_premium", false)
            .putBoolean("is_promo_nexus2042", false)
            .apply()
        _isPremium.value = false
    }

    fun getPremiumRemainingDays(): Int {
        val isPremium = prefs.getBoolean("is_premium", false)
        if (!isPremium) return 0
        
        val durationDays = prefs.getInt("premium_duration_days", 0)
        if (durationDays < 0) return -1 // Lifetime / Ilimitado

        val startTime = prefs.getLong("premium_start_time", 0L)
        val currentTime = System.currentTimeMillis()
        val durationMillis = durationDays * 24L * 60L * 60L * 1000L
        
        val elapsed = currentTime - startTime
        val remainingMillis = durationMillis - elapsed
        if (remainingMillis <= 0L) return 0
        
        return kotlin.math.ceil(remainingMillis / (24.0 * 60.0 * 60.0 * 1000.0)).toInt().coerceAtLeast(1)
    }

    fun getPremiumExpirationDateFormatted(): String {
        val isPremium = prefs.getBoolean("is_premium", false)
        if (!isPremium) return ""
        
        val durationDays = prefs.getInt("premium_duration_days", 0)
        if (durationDays < 0) return "Suscripción de por vida"

        val startTime = prefs.getLong("premium_start_time", 0L)
        val durationMillis = durationDays * 24L * 60L * 60L * 1000L
        val expireTime = startTime + durationMillis
        
        val sdf = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault())
        return sdf.format(java.util.Date(expireTime))
    }
    
    private fun getStableDeviceId(): String {
        val settingsPrefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
        val androidId = runCatching {
            android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.ANDROID_ID
            )?.trim().orEmpty()
        }.getOrDefault("")
        if (androidId.length >= 6 && androidId != "9774d56d682e549c") {
            return "android_${androidId.lowercase()}"
        }
        return settingsPrefs.getString("device_promo_id", null) ?: run {
            val created = "android_${java.util.UUID.randomUUID().toString().replace("-", "").take(16)}"
            settingsPrefs.edit().putString("device_promo_id", created).apply()
            created
        }
    }

    suspend fun redeemCode(code: String): Pair<Boolean, String> {
        val settingsPrefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
        val deviceId = getStableDeviceId()
        val authEmail = settingsPrefs.getString("auth_email", "")?.trim()?.lowercase().orEmpty()
        val rawUserId = settingsPrefs.getString("user_id", "")?.trim()?.lowercase().orEmpty()
        val userId = when {
            authEmail.contains("@") -> authEmail
            rawUserId.contains("@") -> rawUserId
            else -> deviceId
        }

        val normalizedCode = code.trim().lowercase()
        val localUsed = prefs.getStringSet("redeemed_promo_codes", emptySet()).orEmpty()
        if (localUsed.contains(normalizedCode)) {
            return false to "Ya has utilizado este código promocional anteriormente."
        }

        val paymentService = PaymentService(context)
        val result = paymentService.redeemPromo(userId, code.trim(), deviceId)

        return if (result.isSuccess) {
            val body = result.getOrNull()!!
            val duration = body.durationDays ?: 3
            val isPromo = body.isPromo ?: true
            applyPremiumFromServer(duration, isPromo)
            if (isPromo) {
                val updatedSet = localUsed.toMutableSet().apply { add(normalizedCode) }
                prefs.edit()
                    .putBoolean("used_promo_nexus2042", true)
                    .putStringSet("redeemed_promo_codes", updatedSet)
                    .apply()
            }
            true to (body.message ?: "Código canjeado con éxito.")
        } else {
            val msg = result.exceptionOrNull()?.message ?: "Error al canjear código."
            if (msg.contains("anteriormente", ignoreCase = true) || msg.contains("ya has utilizado", ignoreCase = true)) {
                val updatedSet = localUsed.toMutableSet().apply { add(normalizedCode) }
                prefs.edit().putStringSet("redeemed_promo_codes", updatedSet).apply()
            }
            false to msg
        }
    }
}
