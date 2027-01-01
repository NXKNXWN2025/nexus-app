package com.example.clinical

import android.content.Context
import com.example.ai.SemanticVectorEngine
import com.example.database.DatabaseProvider
import com.example.database.LongTermMemory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * RAG clínico on-device usando memoria vectorial local (SemanticVectorEngine + Room).
 */
class ClinicalMemoryService(context: Context) {

    private val dao = DatabaseProvider.getDatabase(context).nexusDao()

    suspend fun storeInsight(category: String, content: String) = withContext(Dispatchers.IO) {
        dao.addMemory(
            LongTermMemory(
                category = category,
                content = content
            )
        )
    }

    suspend fun retrieveRelevantContext(query: String, topK: Int = 5): String = withContext(Dispatchers.IO) {
        val queryVector = SemanticVectorEngine.calculateEmbedding(query)
        val memories = dao.getThematicMemories(extractKeywords(query).firstOrNull() ?: query.take(20))
        if (memories.isEmpty()) return@withContext ""

        val scored = memories.mapNotNull { memory ->
            val embedding = memory.embedding ?: return@mapNotNull null
            val vector = SemanticVectorEngine.deserializeVector(embedding) ?: return@mapNotNull null
            val score = SemanticVectorEngine.cosineSimilarity(queryVector, vector)
            memory to score
        }.sortedByDescending { it.second }.take(topK)

        if (scored.isEmpty()) return@withContext ""

        buildString {
            appendLine("=== MEMORIA CLÍNICA RELEVANTE (NEXUS) ===")
            scored.forEach { (memory, _) ->
                appendLine("• [${memory.category}] ${memory.content}")
            }
            appendLine("========================================")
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
