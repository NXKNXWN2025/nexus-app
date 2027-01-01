package com.example.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.ui.notification.NotificationHelper

class ProactiveIntelligenceWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        // En una implementación real, aquí leeríamos la base de datos para detectar decaídas.
        // Simularemos que el motor analizó los datos y detectó un problema en un paciente ficticio o el último.
        
        NotificationHelper.showNotification(
            applicationContext,
            "Nexus Proactive Intelligence",
            "Atención: Un paciente en tu historial presenta una tendencia a la baja en resiliencia. ¿Deseas agendar un cuestionario de seguimiento?"
        )
        
        return Result.success()
    }
}
