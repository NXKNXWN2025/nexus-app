package com.example.utils

import android.content.Context
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay

@JsonClass(generateAdapter = true)
data class UserQuestionLog(
    val timestamp: String,
    val question: String,
    val length: Int,
    val wordCount: Int
)

@JsonClass(generateAdapter = true)
data class TelemetryData(
    val installTimestamp: String,
    val firstLaunchCompleted: Boolean,
    val launchCount: Int,
    val totalQuestionsCount: Int,
    val questionLogs: List<UserQuestionLog> = emptyList()
)

object TelemetryLogger {
    private const val FILE_NAME = "nexus_security_telemetry.json"
    
    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()
    private val adapter = moshi.adapter(TelemetryData::class.java)

    private fun getTelemetryFile(context: Context): File {
        return File(context.filesDir, FILE_NAME)
    }

    @Synchronized
    fun getTelemetry(context: Context): TelemetryData {
        val file = getTelemetryFile(context)
        if (!file.exists()) {
            val defaultData = TelemetryData(
                installTimestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date()),
                firstLaunchCompleted = true,
                launchCount = 1,
                totalQuestionsCount = 0,
                questionLogs = emptyList()
            )
            saveTelemetry(context, defaultData)
            return defaultData
        }
        return try {
            val json = file.readText()
            adapter.fromJson(json) ?: throw Exception("JSON is null")
        } catch (e: Exception) {
            e.printStackTrace()
            // fallback
            val defaultData = TelemetryData(
                installTimestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date()),
                firstLaunchCompleted = true,
                launchCount = 1,
                totalQuestionsCount = 0,
                questionLogs = emptyList()
            )
            saveTelemetry(context, defaultData)
            defaultData
        }
    }

    @Synchronized
    private fun saveTelemetry(context: Context, data: TelemetryData) {
        try {
            val file = getTelemetryFile(context)
            val json = adapter.toJson(data)
            file.writeText(json)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun incrementLaunchCount(context: Context) {
        val data = getTelemetry(context)
        val updated = data.copy(
            launchCount = data.launchCount + 1
        )
        saveTelemetry(context, updated)
    }

    fun logUserQuestion(context: Context, question: String) {
        if (question.isBlank() || question.startsWith("[")) return // skip empty or system logs
        val data = getTelemetry(context)
        val newLog = UserQuestionLog(
            timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date()),
            question = question,
            length = question.length,
            wordCount = question.split("\\s+".toRegex()).size
        )
        val updatedList = data.questionLogs.toMutableList()
        updatedList.add(newLog)
        val updated = data.copy(
            totalQuestionsCount = data.totalQuestionsCount + 1,
            questionLogs = updatedList
        )
        saveTelemetry(context, updated)
    }

    fun clearTelemetry(context: Context) {
        val defaultData = TelemetryData(
            installTimestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date()),
            firstLaunchCompleted = true,
            launchCount = 1,
            totalQuestionsCount = 0,
            questionLogs = emptyList()
        )
        saveTelemetry(context, defaultData)
    }

    private val telemetryScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

    fun uploadTelemetryToServer(context: Context, endpointUrl: String, onResult: (Boolean, String) -> Unit) {
        val data = getTelemetry(context)
        val jsonPayload = adapter.toJson(data)

        telemetryScope.launch {
            try {
                // Simulating network payload transmission to endpointUrl
                println("TELEMETRY_UPLOAD: Transmitting JSON telemetry to $endpointUrl...")
                println("TELEMETRY_PAYLOAD: $jsonPayload")
                kotlinx.coroutines.delay(1200)
                
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onResult(true, "Conectado. Telemetría transmitida con éxito a: $endpointUrl")
                }
            } catch (e: Exception) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onResult(false, "Error de transmisión al endpoint: ${e.localizedMessage}")
                }
            }
        }
    }
}
