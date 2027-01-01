package com.example.utils

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import com.example.ui.notification.NotificationHelper
import com.example.util.NexusHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.PrintWriter
import java.io.StringWriter
import java.net.URLEncoder

data class AppUpdateInfo(
    val latestVersion: String,
    val downloadUrl: String,
    val releaseNotes: String,
    val forceUpdate: Boolean = true
)

object CrashReporter {
    private const val BASE_URL = "https://nexus-backend-b0vm.onrender.com"
    private const val PREFS_NAME = "NexusCrashPrefs"
    private const val PENDING_KEY = "pending_crash_json"
    private const val SEEN_ALERTS_KEY = "seen_account_alerts"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appCtx = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val stack = sanitize(sw.toString()).take(1800)
                val obj = JSONObject().apply {
                    put("platform", "android")
                    put("appVersion", runCatching { BuildConfig.VERSION_NAME }.getOrDefault("1.0.1"))
                    put("osVersion", "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                    put("screen", thread.name)
                    put("errorType", throwable.javaClass.simpleName)
                    put("message", sanitize(throwable.message ?: "Uncaught exception").take(400))
                    put("stack", stack)
                }
                appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(PENDING_KEY, obj.toString())
                    .commit()
            } catch (_: Exception) {}
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun sanitize(raw: String): String {
        return raw
            .replace(Regex("[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}", RegexOption.IGNORE_CASE), "[EMAIL]")
            .replace(Regex("Bearer\\s+[A-Za-z0-9\\-._~+/]+=*", RegexOption.IGNORE_CASE), "Bearer [TOKEN]")
    }

    suspend fun uploadPendingCrashAsync(context: Context) = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(PENDING_KEY, null) ?: return@withContext
        try {
            val req = Request.Builder()
                .url("$BASE_URL/api/telemetry/crash")
                .post(raw.toRequestBody(JSON_MEDIA))
                .build()
            NexusHttpClient.shared.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    prefs.edit().remove(PENDING_KEY).apply()
                }
            }
        } catch (_: Exception) {}
    }

    suspend fun reportNonFatal(context: Context, screen: String, error: Throwable) = withContext(Dispatchers.IO) {
        try {
            val obj = JSONObject().apply {
                put("platform", "android")
                put("appVersion", runCatching { BuildConfig.VERSION_NAME }.getOrDefault("1.0.1"))
                put("osVersion", "Android ${Build.VERSION.RELEASE}")
                put("screen", screen)
                put("errorType", error.javaClass.simpleName)
                put("message", sanitize(error.message ?: "Non-fatal error").take(400))
                put("stack", "")
            }
            val req = Request.Builder()
                .url("$BASE_URL/api/telemetry/crash")
                .post(obj.toString().toRequestBody(JSON_MEDIA))
                .build()
            NexusHttpClient.shared.newCall(req).execute().close()
        } catch (_: Exception) {}
    }

    suspend fun checkAppUpdate(): AppUpdateInfo? = withContext(Dispatchers.IO) {
        try {
            val current = runCatching { BuildConfig.VERSION_NAME }.getOrDefault("1.0.1")
            val req = Request.Builder().url("$BASE_URL/api/app/version").get().build()
            NexusHttpClient.shared.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val json = JSONObject(resp.body?.string().orEmpty())
                val latest = json.optString("latestVersion", current)
                val repoFallback = json.optString("repoUrl", "https://github.com/NXKNXWN2025/nexus-app/releases/latest")
                val url = json.optString("androidUrl", repoFallback).ifBlank { repoFallback }
                val notes = json.optString("releaseNotes", "")
                val minSupported = json.optString("minSupportedVersion", "1.0.0")
                val forceFlag = json.optBoolean("forceUpdate", true)
                if (isNewerVersion(latest, current)) {
                    val mustUpdate = forceFlag || isNewerVersion(minSupported, current)
                    AppUpdateInfo(latest, url, notes, mustUpdate)
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun isNewerVersion(candidate: String, current: String): Boolean {
        val a = candidate.split(".").mapNotNull { it.toIntOrNull() }
        val b = current.split(".").mapNotNull { it.toIntOrNull() }
        val max = maxOf(a.size, b.size)
        for (i in 0 until max) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    suspend fun downloadAndInstallOrOpen(
        context: Context,
        downloadUrl: String
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val cleanUrl = downloadUrl.trim()
        if (!cleanUrl.lowercase().contains(".apk")) {
            val openIntent = android.content.Intent(
                android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse(cleanUrl)
            ).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return@withContext runCatching {
                context.startActivity(openIntent)
                Pair(true, "Abriendo repositorio de descargas...")
            }.getOrElse {
                Pair(false, "No se pudo abrir el enlace de actualización.")
            }
        }

        try {
            val updatesDir = java.io.File(context.cacheDir, "updates").apply { mkdirs() }
            val apkFile = java.io.File(updatesDir, "nexus-update.apk")
            val req = Request.Builder().url(cleanUrl).get().build()
            NexusHttpClient.shared.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("HTTP ${resp.code}")
                }
                val bodyStream = resp.body?.byteStream() ?: throw IllegalStateException("Empty body")
                apkFile.outputStream().use { out -> bodyStream.copyTo(out) }
            }
            val apkUri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            Pair(true, "Instalador listo. Confirma para actualizar Nexus.")
        } catch (_: Exception) {
            val fallbackIntent = android.content.Intent(
                android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse(cleanUrl)
            ).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallbackIntent) }
            Pair(true, "Abriendo descarga en el navegador...")
        }
    }

    suspend fun pollAccountNotifications(context: Context) = withContext(Dispatchers.IO) {
        try {
            val settings = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
            val userId = settings.getString("user_id", "").orEmpty()
                .ifBlank { settings.getString("auth_email", "").orEmpty() }
                .trim()
            if (userId.isBlank()) return@withContext

            val encoded = URLEncoder.encode(userId, "UTF-8")
            val req = Request.Builder().url("$BASE_URL/api/notifications/$encoded").get().build()
            NexusHttpClient.shared.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext
                val json = JSONObject(resp.body?.string().orEmpty())
                val arr = json.optJSONArray("notifications") ?: return@withContext

                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val seen = prefs.getStringSet(SEEN_ALERTS_KEY, emptySet())?.toMutableSet() ?: mutableSetOf()
                var changed = false

                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val id = item.optString("id", "").trim()
                    if (id.isBlank() || seen.contains(id)) continue
                    val title = item.optString("title", "Nexus")
                    val body = item.optString("body", "")
                    NotificationHelper.showAccountAlert(context, id, title, body)
                    seen.add(id)
                    changed = true
                }

                if (changed) {
                    prefs.edit().putStringSet(SEEN_ALERTS_KEY, seen.take(100).toSet()).apply()
                }
            }
        } catch (_: Exception) {}
    }
}
