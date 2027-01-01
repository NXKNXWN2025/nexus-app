package com.example.util

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object CloudSyncManager {
    private const val BASE_URL = "https://nexus-backend-b0vm.onrender.com"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_LEN = 12
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private fun effectiveUserId(context: Context): Pair<String, String> {
        val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
        val email = prefs.getString("auth_email", "").orEmpty().trim()
        val userId = prefs.getString("user_id", "").orEmpty().trim()
            .ifBlank { email }
            .ifBlank { prefs.getString("user_name", "android_user").orEmpty().trim() }
            .ifBlank { "android_user" }
        return Pair(userId, email)
    }

    private fun deriveKey(userId: String, email: String): SecretKeySpec {
        val seed = "nexus-e2ee-v1:${userId.trim()}:${email.trim().lowercase()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
        return SecretKeySpec(digest, "AES")
    }

    private fun encrypt(plainText: String, userId: String, email: String): String {
        val iv = ByteArray(GCM_IV_LEN).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(userId, email), GCMParameterSpec(GCM_TAG_BITS, iv))
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + encrypted.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(base64Payload: String, userId: String, email: String): String {
        val combined = Base64.decode(base64Payload, Base64.NO_WRAP)
        require(combined.size > GCM_IV_LEN) { "Payload inválido" }
        val iv = combined.copyOfRange(0, GCM_IV_LEN)
        val cipherText = combined.copyOfRange(GCM_IV_LEN, combined.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(userId, email), GCMParameterSpec(GCM_TAG_BITS, iv))
        val plain = cipher.doFinal(cipherText)
        return String(plain, Charsets.UTF_8)
    }

    private fun buildSnapshot(context: Context): String {
        val settings = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
        val chatPrefs = context.getSharedPreferences("NexusChatPrefs", Context.MODE_PRIVATE)
        val json = JSONObject().apply {
            put("ai_assistant_name", settings.getString("ai_assistant_name", "Áurea"))
            put("habits_tracker_json", settings.getString("habits_tracker_json", ""))
            put("journal_notes_json", settings.getString("journal_notes_json", ""))
            put("mood_history_json", settings.getString("mood_history_json", ""))
            put("support_contacts_json", settings.getString("support_contacts_json", ""))
            put("saved_threads", chatPrefs.getString("saved_threads", ""))
        }
        return json.toString()
    }

    private fun applySnapshot(context: Context, snapshotJson: String) {
        val json = JSONObject(snapshotJson)
        val settingsEd = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE).edit()
        val chatEd = context.getSharedPreferences("NexusChatPrefs", Context.MODE_PRIVATE).edit()

        json.optString("ai_assistant_name", "").takeIf { it.isNotBlank() }?.let {
            settingsEd.putString("ai_assistant_name", it)
        }
        listOf("habits_tracker_json", "journal_notes_json", "mood_history_json", "support_contacts_json").forEach { key ->
            val v = json.optString(key, "")
            if (v.isNotBlank()) settingsEd.putString(key, v)
        }
        settingsEd.apply()

        json.optString("saved_threads", "").takeIf { it.isNotBlank() }?.let {
            chatEd.putString("saved_threads", it)
        }
        chatEd.apply()
    }

    suspend fun syncToCloud(context: Context): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        try {
            val (userId, email) = effectiveUserId(context)
            val encodedId = URLEncoder.encode(userId, "UTF-8")
            val encrypted = encrypt(buildSnapshot(context), userId, email)
            val body = JSONObject().put("payload", encrypted).toString().toRequestBody(JSON_MEDIA)
            val req = Request.Builder()
                .url("$BASE_URL/api/backup/$encodedId")
                .put(body)
                .build()
            NexusHttpClient.shared.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
                        .edit()
                        .putLong("last_cloud_sync_ts", System.currentTimeMillis())
                        .apply()
                    Pair(true, "Respaldo cifrado sincronizado correctamente.")
                } else {
                    Pair(false, "No se pudo sincronizar (${resp.code}).")
                }
            }
        } catch (e: Exception) {
            Pair(false, "Error al sincronizar: ${e.localizedMessage ?: "sin conexión"}")
        }
    }

    suspend fun restoreFromCloud(context: Context): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        try {
            val (userId, email) = effectiveUserId(context)
            val encodedId = URLEncoder.encode(userId, "UTF-8")
            val req = Request.Builder()
                .url("$BASE_URL/api/backup/$encodedId")
                .get()
                .build()
            NexusHttpClient.shared.newCall(req).execute().use { resp ->
                if (resp.code == 404) {
                    return@withContext Pair(false, "Aún no existe un respaldo en la nube para esta cuenta.")
                }
                if (!resp.isSuccessful) {
                    return@withContext Pair(false, "No se pudo descargar el respaldo (${resp.code}).")
                }
                val rawBody = resp.body?.string().orEmpty()
                val encrypted = JSONObject(rawBody).optString("payload", "")
                if (encrypted.isBlank()) {
                    return@withContext Pair(false, "Respaldo vacío.")
                }
                val plain = decrypt(encrypted, userId, email)
                applySnapshot(context, plain)
                Pair(true, "Datos restaurados desde la nube correctamente.")
            }
        } catch (e: Exception) {
            Pair(false, "No se pudo descifrar o restaurar el respaldo.")
        }
    }
}
