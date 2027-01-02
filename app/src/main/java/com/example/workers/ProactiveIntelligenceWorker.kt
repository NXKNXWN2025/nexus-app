package com.example.workers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.clinical.HabitsStore
import java.util.Calendar
import java.util.concurrent.TimeUnit

class ProactiveIntelligenceWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
        val notificationsEnabled = prefs.getBoolean("notifications_enabled", true)
        val smart4hEnabled = prefs.getBoolean(PREF_SMART_4H_KEY, true)
        if (!notificationsEnabled || !smart4hEnabled) return Result.success()

        // Respetar descanso nocturno (solo enviar entre 08:00 y 22:00)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (hour < 8 || hour >= 22) return Result.success()

        val (title, body) = buildSmartMessage(applicationContext, hour)
        postSmartNotification(applicationContext, title, body, notificationId = 4040 + (hour / 4))
        return Result.success()
    }

    companion object {
        const val PREF_SMART_4H_KEY = "smart_4h_reminders_enabled"
        private const val CHANNEL_ID = "nexus_smart_4h_channel"
        private const val WORK_NAME = "nexus_proactive_intel"

        fun scheduleEvery4Hours(context: Context) {
            val workRequest = PeriodicWorkRequestBuilder<ProactiveIntelligenceWorker>(4, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                workRequest
            )
        }

        fun cancelScheduled(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }

        fun sendTestNotification(context: Context) {
            postSmartNotification(
                context = context,
                title = "Nexus · Recordatorio Inteligente",
                body = "Las notificaciones cada 4 horas están activas (08:00–22:00). Te avisaremos sobre sesiones pendientes, pausas psicológicas y tu diario.",
                notificationId = (System.currentTimeMillis() % 100000).toInt()
            )
        }

        private fun buildSmartMessage(context: Context, hour: Int): Pair<String, String> {
            val pendingHabits = try {
                val store = HabitsStore(context)
                val today = store.todayKey()
                store.load().count { !it.completedDates.contains(today) }
            } catch (_: Exception) {
                0
            }

            if (pendingHabits > 0 && (hour in 8..11 || hour in 16..19)) {
                return "Nexus · Pendientes del día" to
                    "Tienes $pendingHabits ${if (pendingHabits == 1) "seguimiento pendiente" else "seguimientos pendientes"} hoy. Toca para revisarlos y cerrar el bloque con claridad."
            }

            val templates = listOf(
                "Nexus · Inicio con claridad" to "¿Cuál es la decisión o conversación importante que hoy merece tu atención real?",
                "Nexus · Pausa de regulación (60 s)" to "Suelta la mandíbula, baja los hombros y haz 3 exhalaciones más largas que la inhalación. Tu sistema nervioso lo nota al instante.",
                "Nexus · Revisión de sesiones y apuntes" to "Revisa tus notas, casos o sesiones pendientes en Nexus. Si tienes la mente cargada, Nexus Live está listo para escucharte.",
                "Nexus · Pregunta reflexiva" to "¿Qué decisión pequeña estás posponiendo hoy por incomodidad y no por falta de tiempo?",
                "Nexus · Tu Diario Emocional" to "Anota en 30 segundos qué pensamiento se repitió más en las últimas 4 horas. Nombrarlo le quita peso.",
                "Nexus · Cierre consciente" to "Antes de seguir en piloto automático: ¿qué sí salió bien hoy que tu mente pasó por alto?"
            )
            val idx = ((hour / 4) + Calendar.getInstance().get(Calendar.DAY_OF_YEAR)) % templates.size
            return templates[idx]
        }

        private fun postSmartNotification(context: Context, title: String, body: String, notificationId: Int) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Nexus Recordatorios Inteligentes (4 h)",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Recordatorios cada 4 horas sobre sesiones pendientes, pausas psicológicas y bienestar."
                }
                nm.createNotificationChannel(channel)
            }

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .setColor(android.graphics.Color.BLACK)
                .build()

            nm.notify(notificationId, notification)
        }
    }
}
