package com.example.ai

import android.content.Context
import com.example.database.DatabaseProvider
import com.example.database.EmotionalProfile
import com.example.database.LongTermMemory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object NexusIntelligenceService {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun analyzeAndStoreInteraction(context: Context, userInput: String, aiResponse: String) {
        val appCtx = context.applicationContext
        serviceScope.launch {
            runCatching {
                val db = DatabaseProvider.getDatabase(appCtx)
                val dao = db.nexusDao()

                val sentiment = when {
                    userInput.contains("triste", ignoreCase = true) ||
                        userInput.contains("mal", ignoreCase = true) ||
                        userInput.contains("dolor", ignoreCase = true) -> "ansioso/triste"
                    userInput.contains("feliz", ignoreCase = true) ||
                        userInput.contains("bien", ignoreCase = true) ||
                        userInput.contains("genial", ignoreCase = true) -> "positivo/alegre"
                    userInput.contains("hola", ignoreCase = true) ||
                        userInput.contains("pregunta", ignoreCase = true) -> "neutral/curioso"
                    else -> "neutral"
                }

                val currentProfile = dao.getEmotionalProfile().first() ?: EmotionalProfile()
                val boundedToneHistory = currentProfile.emotionalToneAccumulated
                    .split(" > ")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .takeLast(19)
                    .plus(sentiment)
                    .joinToString(" > ")

                val newProfile = currentProfile.copy(
                    lastSentiment = sentiment,
                    emotionalToneAccumulated = boundedToneHistory,
                    lastInteractionTimestamp = System.currentTimeMillis()
                )

                dao.updateEmotionalProfile(newProfile)

                if (userInput.length > 30) {
                    dao.addMemory(LongTermMemory(category = "conversación", content = userInput.take(500)))
                }
            }
        }
    }

    fun logActivity(context: Context, type: String, data: String) {
        val appCtx = context.applicationContext
        serviceScope.launch {
            runCatching {
                val db = DatabaseProvider.getDatabase(appCtx)
                db.nexusDao().addActivityLog(
                    com.example.database.AppActivityLog(activityType = type, activityData = data)
                )
            }
        }
    }

    suspend fun getProactiveGreeting(context: Context): String {
        val db = DatabaseProvider.getDatabase(context.applicationContext)
        val profile = db.nexusDao().getEmotionalProfile().first() ?: return "Hola, ¿cómo estás?"

        val hoursSinceInteraction = (System.currentTimeMillis() - profile.lastInteractionTimestamp) / (1000 * 60 * 60)

        return if (hoursSinceInteraction > 4) {
            "Hola, hace tiempo que no hablamos. ${profile.lastSentiment.takeIf { it != "neutral" }?.let { "He notado que te sentías algo $it. " } ?: ""}¿Cómo va todo hoy?"
        } else {
            "Hola de nuevo, ¿en qué puedo ayudarte hoy?"
        }
    }
}
