package com.example.clinical

import android.content.Context
import com.example.ai.SemanticVectorEngine
import com.example.database.DatabaseProvider
import com.example.database.LongTermMemory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * RAG clínico on-device usando memoria vectorial local (SemanticVectorEngine + Room).
 */
class ClinicalMemoryService(context: Context) {

    private val dao = DatabaseProvider.getDatabase(context).nexusDao()

    suspend fun storeInsight(category: String, content: String) = withContext(Dispatchers.IO) {
        val clean = content.trim()
        if (clean.length < 4) return@withContext
        dao.addMemory(
            LongTermMemory(
                category = category.trim().ifBlank { "nota" },
                content = clean.take(400)
            )
        )
    }

    suspend fun getAllMemories(): List<LongTermMemory> = withContext(Dispatchers.IO) {
        runCatching { dao.getLongTermMemory().first() }.getOrDefault(emptyList())
    }

    suspend fun deleteMemory(id: Int) = withContext(Dispatchers.IO) {
        dao.deleteMemory(id)
    }

    suspend fun updateMemory(id: Int, category: String, content: String) = withContext(Dispatchers.IO) {
        val clean = content.trim()
        if (clean.isEmpty()) return@withContext
        val all = runCatching { dao.getLongTermMemory().first() }.getOrDefault(emptyList())
        val existing = all.firstOrNull { it.id == id } ?: return@withContext
        val newVec = SemanticVectorEngine.serializeVector(SemanticVectorEngine.calculateEmbedding(clean))
        dao.insertRawMemory(
            existing.copy(
                category = category.trim().ifBlank { existing.category },
                content = clean.take(400),
                embedding = newVec
            )
        )
    }

    suspend fun retrieveRelevantContext(query: String, topK: Int = 5): String = withContext(Dispatchers.IO) {
        val all = runCatching { dao.getLongTermMemory().first() }.getOrDefault(emptyList())
        if (all.isEmpty()) return@withContext ""
        val queryVector = SemanticVectorEngine.calculateEmbedding(query)
        val kw = extractKeywords(query)

        val scored = all.map { memory ->
            val vecScore = memory.embedding?.let { emb ->
                SemanticVectorEngine.deserializeVector(emb)?.let { v ->
                    SemanticVectorEngine.cosineSimilarity(queryVector, v)
                }
            } ?: 0f
            val kwOverlap = kw.count { k ->
                memory.content.contains(k, ignoreCase = true) || memory.category.contains(k, ignoreCase = true)
            } * 0.25f
            memory to (vecScore + kwOverlap)
        }.sortedWith(
            compareByDescending<Pair<LongTermMemory, Float>> { it.second }
                .thenByDescending { it.first.timestamp }
        ).take(topK)

        if (scored.isEmpty()) return@withContext ""

        buildString {
            appendLine("Memoria previa relevante:")
            scored.forEach { (memory, _) ->
                appendLine("- [${memory.category}] ${memory.content}")
            }
        }
    }

    private fun extractKeywords(text: String): List<String> {
        return text.lowercase()
            .split(Regex("\\W+"))
            .filter { it.length > 3 }
            .distinct()
            .take(5)
    }
}

/** Expedientes de seguimiento continuo para mediación y debates a 2 voces por vínculo. */
data class CaseDossierEntry(
    val otherPersonName: String,
    val relationship: String,
    val summary: String,
    val updatedAt: Long
)

object CaseDossierStore {
    private const val PREFS = "NexusCaseDossiers"
    private const val KEY = "dossiers_json"

    fun loadAll(context: Context): List<CaseDossierEntry> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val name = obj.optString("otherPersonName", "").trim()
                val sum = obj.optString("summary", "").trim()
                if (name.isEmpty() || sum.isEmpty()) return@mapNotNull null
                CaseDossierEntry(
                    otherPersonName = name,
                    relationship = obj.optString("relationship", "Vínculo"),
                    summary = sum,
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
            }.sortedByDescending { it.updatedAt }
        }.getOrDefault(emptyList())
    }

    private fun saveAll(context: Context, list: List<CaseDossierEntry>) {
        val arr = JSONArray()
        list.take(30).forEach { e ->
            arr.put(JSONObject().apply {
                put("otherPersonName", e.otherPersonName)
                put("relationship", e.relationship)
                put("summary", e.summary.take(1400))
                put("updatedAt", e.updatedAt)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }

    fun upsert(context: Context, otherPersonName: String, relationship: String, summary: String) {
        val cleanName = otherPersonName.trim()
        val cleanSummary = summary.trim()
        if (cleanName.isEmpty() || cleanSummary.isEmpty()) return
        val existing = loadAll(context).filterNot { it.otherPersonName.equals(cleanName, ignoreCase = true) }
        val updated = listOf(
            CaseDossierEntry(cleanName, relationship.ifBlank { "Vínculo" }, cleanSummary, System.currentTimeMillis())
        ) + existing
        saveAll(context, updated)
    }

    fun getSummaryFor(context: Context, otherPersonName: String): String {
        val key = otherPersonName.trim()
        if (key.isEmpty()) return ""
        return loadAll(context).firstOrNull { it.otherPersonName.equals(key, ignoreCase = true) }?.summary.orEmpty()
    }

    fun deleteByName(context: Context, otherPersonName: String) {
        val remaining = loadAll(context).filterNot { it.otherPersonName.equals(otherPersonName.trim(), ignoreCase = true) }
        saveAll(context, remaining)
    }
}

/** Micro-ficha de continuidad de la última sesión cerrada (voz o mediación). */
object SessionContinuityStore {
    private const val PREFS = "NexusCaseDossiers"
    private const val KEY = "last_session_summary"

    fun save(context: Context, summary: String) {
        val clean = summary.trim()
        if (clean.isEmpty()) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, clean.take(900)).apply()
    }

    fun getLatest(context: Context): String {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "").orEmpty().trim()
    }
}

/** Parser de acciones estructuradas ejecutables dentro de la app (Tool Calling ligero). */
sealed class NexusAIAction {
    data class Journal(val text: String) : NexusAIAction()
    data class Habit(val title: String) : NexusAIAction()
    data class Reminder(val title: String, val hour: Int, val minute: Int) : NexusAIAction()
    data class Breathe(val protocolName: String) : NexusAIAction()
}

object NexusAIActionParser {
    const val PROMPT_INSTRUCTIONS = """
ACCIONES EN LA APP (OPCIONAL):
Solo cuando el usuario te lo pida explícitamente, puedes añadir al final de tu respuesta una etiqueta:
- [[ACTION:JOURNAL|texto breve para el diario]]
- [[ACTION:HABIT|nombre del hábito cumplido]]
- [[ACTION:REMINDER|titulo|HH:MM]]
- [[ACTION:BREATHE|4-7-8]]
Usa estas etiquetas únicamente si el usuario pide anotar, marcar un hábito, programar un recordatorio o iniciar respiración.
"""

    private val tagRegex = Regex("""\[\[ACTION:([A-Z]+)\|([^\]]+)]]""")

    fun parseAndStrip(raw: String): Pair<String, List<NexusAIAction>> {
        if (!raw.contains("[[ACTION:")) return raw to emptyList()
        val actions = mutableListOf<NexusAIAction>()
        for (match in tagRegex.findAll(raw)) {
            val kind = match.groupValues[1]
            val payload = match.groupValues[2].trim()
            when (kind) {
                "JOURNAL" -> if (payload.isNotEmpty()) actions.add(NexusAIAction.Journal(payload.take(400)))
                "HABIT" -> if (payload.isNotEmpty()) actions.add(NexusAIAction.Habit(payload.take(80)))
                "REMINDER" -> {
                    val parts = payload.split("|")
                    val title = parts.getOrNull(0)?.trim().orEmpty().ifBlank { "Pausa de bienestar" }
                    var hour = 20
                    var minute = 0
                    val hm = parts.getOrNull(1)?.trim()?.split(":")
                    if (hm != null && hm.isNotEmpty()) {
                        hm[0].toIntOrNull()?.takeIf { it in 0..23 }?.let { hour = it }
                        hm.getOrNull(1)?.toIntOrNull()?.takeIf { it in 0..59 }?.let { minute = it }
                    }
                    actions.add(NexusAIAction.Reminder(title.take(80), hour, minute))
                }
                "BREATHE" -> actions.add(NexusAIAction.Breathe(payload.ifBlank { "4-7-8" }))
            }
        }
        val cleanText = tagRegex.replace(raw, "").trim()
        return cleanText to actions
    }
}
