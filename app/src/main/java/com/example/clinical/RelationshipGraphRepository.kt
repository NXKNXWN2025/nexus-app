package com.example.clinical

import android.content.Context
import com.example.database.DatabaseProvider
import com.example.database.RelationshipNode
import kotlinx.coroutines.flow.Flow

class RelationshipGraphRepository(context: Context) {

    private val dao = DatabaseProvider.getDatabase(context).nexusDao()

    fun observeGraph(): Flow<List<RelationshipNode>> = dao.getRelationshipNodes()

    suspend fun mentionPerson(name: String, relationType: String = "mencionado", sentiment: String = "neutral") {
        val normalized = name.trim()
        if (normalized.length < 2) return
        val existing = dao.findRelationshipByName(normalized)
        if (existing != null) {
            dao.updateRelationship(
                existing.copy(
                    mentionCount = existing.mentionCount + 1,
                    sentiment = sentiment,
                    lastMentioned = System.currentTimeMillis()
                )
            )
        } else {
            dao.insertRelationship(
                RelationshipNode(
                    name = normalized,
                    relationType = relationType,
                    sentiment = sentiment
                )
            )
        }
    }

    /** Extrae nombres propios simples del texto del usuario para el grafo. */
    fun extractMentions(text: String): List<String> {
        return Regex("\\b([A-ZÁÉÍÓÚÑ][a-záéíóúñ]{2,})\\b")
            .findAll(text)
            .map { it.groupValues[1] }
            .filter { it !in COMMON_WORDS }
            .distinct()
            .take(3)
            .toList()
    }

    companion object {
        private val COMMON_WORDS = setOf(
            "Nexus", "Hola", "Gracias", "Por", "Como", "Quiero", "Tengo", "Estoy", "Siento"
        )
    }
}
