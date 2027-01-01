package com.example.auth

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AuthResult(
    val success: Boolean,
    val message: String,
    val email: String = "",
    val name: String = "",
    val role: String = "personal",
    val isPremium: Boolean = false
)

class AuthManager(private val context: Context) {
    private val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
    private val client = com.example.util.NexusHttpClient.shared

    private fun backendBase(): String {
        val raw = prefs.getString("backend_url", "https://nexus-backend-b0vm.onrender.com")?.trim()?.trimEnd('/').orEmpty()
        return if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://nexus-backend-b0vm.onrender.com"
    }

    fun isLoggedIn(): Boolean = prefs.getBoolean("auth_logged_in", false) &&
        !prefs.getString("auth_token", "").isNullOrBlank()

    fun hasCompletedAuthChoice(): Boolean = prefs.getBoolean("auth_choice_done", false)

    fun getCurrentEmail(): String = prefs.getString("auth_email", "").orEmpty()

    fun getCurrentName(): String = prefs.getString("user_name", "").orEmpty()

    fun continueAsGuest() {
        prefs.edit()
            .putBoolean("auth_choice_done", true)
            .apply()
    }

    fun googleOAuthStartUrl(): String = "${backendBase()}/api/auth/google/start?platform=android"

    fun applyGoogleCallbackUri(uri: android.net.Uri): AuthResult {
        val err = uri.getQueryParameter("error").orEmpty()
        if (err.isNotBlank()) return AuthResult(false, err)
        val token = uri.getQueryParameter("token").orEmpty()
        val email = uri.getQueryParameter("email").orEmpty().trim().lowercase()
        val name = uri.getQueryParameter("name").orEmpty().ifBlank { email.substringBefore("@").ifBlank { "Usuario" } }
        val isPremium = uri.getQueryParameter("isPremium") == "1"
        if (token.isBlank() || email.isBlank()) {
            return AuthResult(false, "No se recibió sesión válida de Google.")
        }
        prefs.edit()
            .putString("auth_token", token)
            .putString("auth_email", email)
            .putString("user_id", email)
            .putString("user_name", name)
            .putBoolean("auth_logged_in", true)
            .putBoolean("auth_choice_done", true)
            .putBoolean("is_premium", isPremium)
            .apply()
        return AuthResult(true, "Bienvenido, $name", email = email, name = name, isPremium = isPremium)
    }

    fun logout() {
        prefs.edit()
            .remove("auth_token")
            .remove("auth_email")
            .remove("auth_user_id")
            .remove("user_id")
            .putBoolean("auth_logged_in", false)
            .putBoolean("auth_choice_done", false)
            .apply()
    }

    suspend fun register(name: String, email: String, password: String, role: String): AuthResult {
        return withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject().apply {
                    put("name", name.trim())
                    put("email", email.trim().lowercase())
                    put("password", password)
                    put("role", role)
                }
                val req = Request.Builder()
                    .url("${backendBase()}/api/auth/register")
                    .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()

                client.newCall(req).execute().use { res ->
                    val bodyStr = res.body?.string().orEmpty()
                    val json = runCatching { JSONObject(bodyStr) }.getOrNull()
                    if (res.isSuccessful && json?.optBoolean("success", false) == true) {
                        saveSessionFromJson(json)
                    } else {
                        AuthResult(false, json?.optString("error").takeUnless { it.isNullOrBlank() } ?: "Error (${res.code})")
                    }
                }
            } catch (e: Exception) {
                AuthResult(false, "No se pudo conectar con el servidor de Nexus.")
            }
        }
    }

    suspend fun login(email: String, password: String): AuthResult {
        return withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject().apply {
                    put("email", email.trim().lowercase())
                    put("password", password)
                }
                val req = Request.Builder()
                    .url("${backendBase()}/api/auth/login")
                    .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()

                client.newCall(req).execute().use { res ->
                    val bodyStr = res.body?.string().orEmpty()
                    val json = runCatching { JSONObject(bodyStr) }.getOrNull()
                    if (res.isSuccessful && json?.optBoolean("success", false) == true) {
                        saveSessionFromJson(json)
                    } else {
                        AuthResult(false, json?.optString("error").takeUnless { it.isNullOrBlank() } ?: "Credenciales inválidas")
                    }
                }
            } catch (e: Exception) {
                AuthResult(false, "No se pudo conectar con el servidor de Nexus.")
            }
        }
    }

    suspend fun resetPassword(email: String, newPassword: String): AuthResult {
        return withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject().apply {
                    put("email", email.trim().lowercase())
                    put("newPassword", newPassword)
                }
                val req = Request.Builder()
                    .url("${backendBase()}/api/auth/reset-password")
                    .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()

                client.newCall(req).execute().use { res ->
                    val bodyStr = res.body?.string().orEmpty()
                    val json = runCatching { JSONObject(bodyStr) }.getOrNull()
                    if (res.isSuccessful && json?.optBoolean("success", false) == true) {
                        saveSessionFromJson(json)
                    } else {
                        AuthResult(false, json?.optString("error").takeUnless { it.isNullOrBlank() } ?: "No se pudo actualizar la contraseña")
                    }
                }
            } catch (e: Exception) {
                AuthResult(false, "No se pudo conectar con el servidor de Nexus.")
            }
        }
    }

    private fun saveSessionFromJson(json: JSONObject): AuthResult {
        val token = json.optString("token", "")
        val userObj = json.optJSONObject("user")
        val subObj = json.optJSONObject("subscription")
        val uid = userObj?.optString("id", "").orEmpty()
        val email = userObj?.optString("email", "").orEmpty()
        val name = userObj?.optString("name", "").orEmpty()
        val role = userObj?.optString("role", "personal").orEmpty()
        val isPremium = subObj?.optBoolean("isPremium", false) == true

        prefs.edit()
            .putString("auth_token", token)
            .putString("auth_user_id", uid)
            .putString("auth_email", email)
            .putBoolean("auth_logged_in", true)
            .putBoolean("auth_choice_done", true)
            .putString("user_name", name.ifBlank { "Usuario" })
            .putString("user_id", email)
            .putString("workspace_mode", role)
            .apply()

        return AuthResult(
            success = true,
            message = "OK",
            email = email,
            name = name,
            role = role,
            isPremium = isPremium
        )
    }

    suspend fun requestEmailVerification(email: String): Triple<Boolean, String, String?> = withContext(Dispatchers.IO) {
        try {
            val media = "application/json; charset=utf-8".toMediaType()
            val body = JSONObject().put("email", email.trim()).toString().toRequestBody(media)
            val req = Request.Builder()
                .url("${backendBase()}/api/auth/verify-email/request")
                .post(body)
                .build()
            client.newCall(req).execute().use { resp ->
                val json = JSONObject(resp.body?.string().orEmpty().ifBlank { "{}" })
                if (resp.isSuccessful && json.optBoolean("success", false)) {
                    val hint = json.optString("verificationCodeHint", "").takeIf { it.isNotBlank() }
                    val msg = if (hint != null) "Código generado (en app): $hint" else "Código de 6 dígitos enviado a tu correo."
                    Triple(true, msg, hint)
                } else {
                    Triple(false, json.optString("error", "No se pudo solicitar el código."), null)
                }
            }
        } catch (_: Exception) {
            Triple(false, "Sin conexión con el servidor.", null)
        }
    }

    suspend fun confirmEmailVerification(email: String, code: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        try {
            val media = "application/json; charset=utf-8".toMediaType()
            val body = JSONObject()
                .put("email", email.trim())
                .put("code", code.trim())
                .toString()
                .toRequestBody(media)
            val req = Request.Builder()
                .url("${backendBase()}/api/auth/verify-email/confirm")
                .post(body)
                .build()
            client.newCall(req).execute().use { resp ->
                val json = JSONObject(resp.body?.string().orEmpty().ifBlank { "{}" })
                if (resp.isSuccessful && json.optBoolean("emailVerified", false)) {
                    prefs.edit().putBoolean("email_verified", true).apply()
                    Pair(true, "Correo verificado correctamente.")
                } else {
                    Pair(false, json.optString("error", "Código inválido o expirado."))
                }
            }
        } catch (_: Exception) {
            Pair(false, "Sin conexión con el servidor.")
        }
    }

    suspend fun deleteAccount(password: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        try {
            val token = prefs.getString("auth_token", "").orEmpty()
            val email = prefs.getString("auth_email", "").orEmpty()
            val media = "application/json; charset=utf-8".toMediaType()
            val body = JSONObject()
                .put("email", email)
                .put("password", password)
                .toString()
                .toRequestBody(media)
            val reqBuilder = Request.Builder()
                .url("${backendBase()}/api/auth/account")
                .delete(body)
            if (token.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer $token")
            }
            client.newCall(reqBuilder.build()).execute().use { resp ->
                val json = JSONObject(resp.body?.string().orEmpty().ifBlank { "{}" })
                if (resp.isSuccessful && json.optBoolean("deleted", false)) {
                    prefs.edit().clear().apply()
                    context.getSharedPreferences("NexusChatPrefs", Context.MODE_PRIVATE).edit().clear().apply()
                    Pair(true, "Cuenta y datos eliminados permanentemente.")
                } else {
                    Pair(false, json.optString("error", "No se pudo eliminar la cuenta."))
                }
            }
        } catch (_: Exception) {
            Pair(false, "Sin conexión con el servidor.")
        }
    }
}
