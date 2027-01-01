package com.example.clinical

import android.content.Context
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.temporal.ChronoUnit

data class NexusBiometricSnapshot(
    val sleepHoursLastNight: Double?,
    val avgHeartRate: Int?,
    val stepsToday: Long?,
    val summary: String
)

class HealthConnectManager(private val context: Context) {

    private val permissions = setOf(
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(StepsRecord::class)
    )

    fun isAvailable(): Boolean {
        return Build.VERSION.SDK_INT >= 28 &&
            HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE
    }

    suspend fun getRequiredPermissions(): Set<String> = permissions

    suspend fun readSnapshot(): NexusBiometricSnapshot? = withContext(Dispatchers.IO) {
        if (!isAvailable()) return@withContext null
        try {
            val client = HealthConnectClient.getOrCreate(context)
            val now = Instant.now()
            val dayAgo = now.minus(24, ChronoUnit.HOURS)
            val weekAgo = now.minus(7, ChronoUnit.DAYS)

            val sleepRecords = client.readRecords(
                ReadRecordsRequest(
                    SleepSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(weekAgo, now)
                )
            ).records

            val sleepHours = sleepRecords.maxByOrNull { it.endTime }?.let { session ->
                val duration = java.time.Duration.between(session.startTime, session.endTime)
                duration.toMinutes() / 60.0
            }

            val hrRecords = client.readRecords(
                ReadRecordsRequest(
                    HeartRateRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(dayAgo, now)
                )
            ).records

            val avgHr = hrRecords.flatMap { it.samples }.map { it.beatsPerMinute }.average()
                .takeIf { !it.isNaN() }?.toInt()

            val stepsRecords = client.readRecords(
                ReadRecordsRequest(
                    StepsRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(dayAgo, now)
                )
            ).records

            val steps = stepsRecords.sumOf { it.count }

            val summary = buildString {
                sleepHours?.let { append("Sueño reciente: ${"%.1f".format(it)}h. ") }
                avgHr?.let { append("FC promedio 24h: ${it}bpm. ") }
                if (steps > 0) append("Pasos hoy: $steps.")
            }.ifBlank { "Datos biométricos conectados." }

            NexusBiometricSnapshot(sleepHours, avgHr, steps, summary.trim())
        } catch (_: Exception) {
            null
        }
    }
}
