package com.example.workers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileWriter
import java.util.concurrent.TimeUnit

private const val CHANNEL_ID_WELLNESS = "nexus_wellness_reminders"

/**
 * Worker diario de bienestar:
 * - Si detecta 3+ días recientes en estado Ansioso/Abrumado, sugiere respiración 4-7-8 o Red de Apoyo.
 * - Si no, envía un recordatorio discreto para registrar cómo te sientes hoy.
 */
class DailyWellnessCheckInWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settings = applicationContext.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
        if (!settings.getBoolean("notifications_enabled", true)) {
            return Result.success()
        }

        val journalPrefs = applicationContext.getSharedPreferences("PersonalJournalPrefs", Context.MODE_PRIVATE)
        val rawHistory = journalPrefs.getString("mood_history_json", null)
        var stressedDays = 0
        if (!rawHistory.isNullOrBlank()) {
            try {
                val arr = JSONArray(rawHistory)
                val limit = minOf(arr.length(), 5)
                for (i in 0 until limit) {
                    val mood = arr.optJSONObject(i)?.optString("mood", "")?.lowercase().orEmpty()
                    if (mood.contains("ansios") || mood.contains("abrum") || mood.contains("anxious") ||
                        mood.contains("overwhelm") || mood.contains("ängst") || mood.contains("überford")
                    ) {
                        stressedDays++
                    }
                }
            } catch (_: Exception) {}
        }

        val (title, body) = if (stressedDays >= 3) {
            "Un momento de pausa" to "Has tenido varios días intensos. Prueba 2 minutos de respiración 4-7-8 o escribe a alguien de tu Red de Apoyo."
        } else {
            "¿Cómo te sientes hoy?" to "Tómate 30 segundos para registrar tu estado de ánimo o una nota en tu diario."
        }

        showNotification(applicationContext, title, body)
        return Result.success()
    }

    private fun showNotification(context: Context, title: String, body: String) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID_WELLNESS,
                    "Recordatorios de Bienestar",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
                nm.createNotificationChannel(channel)
            }
            val notification = NotificationCompat.Builder(context, CHANNEL_ID_WELLNESS)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .build()
            nm.notify(4011, notification)
        } catch (_: Exception) {}
    }
}

/**
 * Worker periódico (semanal) de respaldo automático:
 * Guarda un snapshot JSON local en almacenamiento privado de la app y, si el backend
 * de Nexus está disponible, sincroniza una copia en /api/backup/:userId.
 */
class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val settings = applicationContext.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
            val chatPrefs = applicationContext.getSharedPreferences("NexusChatPrefs", Context.MODE_PRIVATE)
            val journalPrefs = applicationContext.getSharedPreferences("PersonalJournalPrefs", Context.MODE_PRIVATE)
            val wellnessPrefs = applicationContext.getSharedPreferences("PersonalWellnessPrefs", Context.MODE_PRIVATE)

            val bundle = JSONObject().apply {
                put("exportedAt", System.currentTimeMillis())
                put("app", "Nexus")
                put("chatsRaw", chatPrefs.getString("saved_threads", "[]") ?: "[]")
                put("journalNotesRaw", journalPrefs.getString("journal_notes_json", "[]") ?: "[]")
                put("moodHistoryRaw", journalPrefs.getString("mood_history_json", "[]") ?: "[]")
                put("supportContactsRaw", wellnessPrefs.getString("support_contacts_json", "[]") ?: "[]")
            }

            val serialized = bundle.toString()
            val backupFile = File(applicationContext.filesDir, "Nexus_AutoBackup.json")
            FileWriter(backupFile).use { it.write(serialized) }
            settings.edit().putLong("last_auto_backup_ts", System.currentTimeMillis()).apply()

            // Sincronización opcional con backend /api/backup/:userId
            val userId = settings.getString("user_id", "")?.trim().orEmpty().ifBlank { "nexus_local_user" }
            val backendBase = settings.getString("backend_url", "")?.trim().orEmpty()
                .ifBlank { "https://nexus-backend-b0vm.onrender.com" }.trimEnd('/')

            try {
                val client = com.example.util.NexusHttpClient.shared.newBuilder()
                    .connectTimeout(6, TimeUnit.SECONDS)
                    .readTimeout(12, TimeUnit.SECONDS)
                    .build()
                val encodedUserId = java.net.URLEncoder.encode(userId, "UTF-8")
                val reqJson = JSONObject().apply { put("payload", serialized) }.toString()
                val req = Request.Builder()
                    .url("$backendBase/api/backup/$encodedUserId")
                    .put(reqJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                client.newCall(req).execute().close()
            } catch (_: Exception) {}

            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

object NexusAutomationScheduler {
    fun ensureScheduled(context: Context) {
        try {
            val wm = WorkManager.getInstance(context.applicationContext)

            val dailyWork = PeriodicWorkRequestBuilder<DailyWellnessCheckInWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(12, TimeUnit.HOURS)
                .build()
            wm.enqueueUniquePeriodicWork(
                "nexus_daily_wellness_checkin",
                ExistingPeriodicWorkPolicy.KEEP,
                dailyWork
            )

            val backupConstraints = Constraints.Builder()
                .setRequiresBatteryNotLow(true)
                .build()
            val backupWork = PeriodicWorkRequestBuilder<AutoBackupWorker>(7, TimeUnit.DAYS)
                .setConstraints(backupConstraints)
                .build()
            wm.enqueueUniquePeriodicWork(
                "nexus_weekly_auto_backup",
                ExistingPeriodicWorkPolicy.KEEP,
                backupWork
            )
        } catch (_: Exception) {}
    }
}
