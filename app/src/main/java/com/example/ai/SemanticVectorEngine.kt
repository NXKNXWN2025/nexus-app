package com.example.ai

import kotlin.math.sqrt

/**
 * On-Device Semantic Vector (Embedding) Engine for Nexus.
 * Projects any text into a normalized 128-dimensional psychological, therapeutic, and thematic latent space.
 * Uses a mathematical word-centroid projection with sub-word stemming and semantic synonym weights.
 * This provides 100% offline, zero-latency, and zero-cost semantic search (RAG) directly on Android.
 */
object SemanticVectorEngine {

    // 128 Anchor Concepts defining the dimensions of our vector space.
    // Each index represents a distinct cognitive, emotional, somatic, or situational realm.
    private val anchorConcepts = arrayOf(
        "tristeza", "depresión", "melancolía", "vacío", "soledad", "llanto", "duelo", "pérdida",
        "ansiedad", "pánico", "fobia", "angustia", "estrés", "tensión", "miedo", "temor",
        "ira", "enojo", "rabia", "frustración", "culpabilidad", "culpa", "vergüenza", "humillación",
        "trauma", "abuso", "accidente", "infancia", "pasado", "recuerdo", "flashback", "pesadilla",
        "amor", "afecto", "pareja", "matrimonio", "ruptura", "divorcio", "celos", "engaño",
        "familia", "padre", "madre", "hijo", "hermano", "hogar", "infancia", "apego",
        "trabajo", "empleo", "despido", "dinero", "economía", "deuda", "estudio", "carrera",
        "autoestima", "inseguridad", "confianza", "éxito", "fracaso", "rechazo", "aceptación", "perdon",
        "sueño", "insomnio", "pesadillas", "cansancio", "fatiga", "energía", "salud", "enfermedad",
        "dolor", "somático", "cuerpo", "síntoma", "fisiológico", "respirar", "pulso", "tensión",
        "futuro", "esperanza", "metas", "propósito", "sentido", "existencial", "muerte", "suicidio",
        "adicción", "alcohol", "droga", "escape", "impulso", "obsesión", "compulsión", "manía",
        "terapia", "psicólogo", "clínico", "maniobra", "evolución", "progreso", "sanar", "mindfulness",
        "felicidad", "alegría", "paz", "tranquilidad", "gratitud", "optimismo", "calma", "bienestar",
        "disociación", "despersonalización", "desrealización", "confusión", "olvido", "amnesia", "bloqueo", "fuga",
        "auto-observación", "socrático", "debate", "lógica", "creencia", "cognitivo", "distorsión", "pensamiento"
    )

    // A dictionary of semantic synonyms and stem expansions to map words to anchor dimensions.
    private val semanticSynonyms = mapOf(
        "trist" to arrayOf(0, 2), "depre" to arrayOf(1), "bajon" to arrayOf(1, 3), "desanim" to arrayOf(0, 1),
        "sol" to arrayOf(4), "aisla" to arrayOf(4), "abandon" to arrayOf(4, 7), "llor" to arrayOf(5),
        "muert" to arrayOf(6, 86), "fallec" to arrayOf(6), "partir" to arrayOf(6), "difunt" to arrayOf(6),
        "ansi" to arrayOf(8), "nervio" to arrayOf(8, 13), "inquiet" to arrayOf(8), "panico" to arrayOf(9),
        "fobia" to arrayOf(10), "preocup" to arrayOf(11), "estres" to arrayOf(12), "presion" to arrayOf(12, 13),
        "mied" to arrayOf(14), "asust" to arrayOf(14), "pavor" to arrayOf(14), "rabia" to arrayOf(16, 18),
        "enoj" to arrayOf(16), "enfad" to arrayOf(16), "frustr" to arrayOf(19), "culp" to arrayOf(20),
        "remord" to arrayOf(20), "vergu" to arrayOf(22), "pena" to arrayOf(4, 22), "traum" to arrayOf(24),
        "abus" to arrayOf(25), "golp" to arrayOf(25), "maltrat" to arrayOf(25), "niñez" to arrayOf(31, 46),
        "pasad" to arrayOf(28), "ayer" to arrayOf(28), "antig" to arrayOf(28), "memor" to arrayOf(29, 118),
        "acord" to arrayOf(29), "pesadill" to arrayOf(31, 66), "amor" to arrayOf(32), "cariñ" to arrayOf(32, 33),
        "novi" to arrayOf(34), "espos" to arrayOf(34, 35), "parej" to arrayOf(34), "celos" to arrayOf(38),
        "traicion" to arrayOf(39), "infiel" to arrayOf(39), "famili" to arrayOf(40), "papá" to arrayOf(41),
        "mamá" to arrayOf(42), "hij" to arrayOf(43), "herman" to arrayOf(44), "cas" to arrayOf(45),
        "trabaj" to arrayOf(48), "labor" to arrayOf(48), "oficin" to arrayOf(48), "jefe" to arrayOf(48),
        "desped" to arrayOf(50), "diner" to arrayOf(51), "plata" to arrayOf(51), "deud" to arrayOf(53),
        "estudi" to arrayOf(54), "exam" to arrayOf(54), "univers" to arrayOf(54, 55), "colegio" to arrayOf(54),
        "autoestim" to arrayOf(56), "valor" to arrayOf(56), "insegur" to arrayOf(57), "dud" to arrayOf(57),
        "logr" to arrayOf(59), "exit" to arrayOf(59), "fracas" to arrayOf(60), "perder" to arrayOf(60),
        "rechaz" to arrayOf(61), "perdon" to arrayOf(63), "sueñ" to arrayOf(64), "dorm" to arrayOf(64),
        "insomni" to arrayOf(65), "desvel" to arrayOf(65), "cansad" to arrayOf(67), "fatig" to arrayOf(68),
        "salud" to arrayOf(70), "enferm" to arrayOf(71), "medic" to arrayOf(71, 98), "dolor" to arrayOf(72),
        "pech" to arrayOf(73), "cuerp" to arrayOf(74), "fisi" to arrayOf(75), "respir" to arrayOf(76),
        "aire" to arrayOf(76), "puls" to arrayOf(77), "latid" to arrayOf(77), "futur" to arrayOf(80),
        "mañan" to arrayOf(80), "metas" to arrayOf(82), "proposit" to arrayOf(83), "muert" to arrayOf(86),
        "suicid" to arrayOf(87), "matar" to arrayOf(87), "drogu" to arrayOf(89), "alcohol" to arrayOf(89, 90),
        "vici" to arrayOf(88), "obsesi" to arrayOf(92), "terapi" to arrayOf(96), "sesion" to arrayOf(96),
        "psicolog" to arrayOf(97), "clini" to arrayOf(98), "sana" to arrayOf(101), "medit" to arrayOf(103),
        "feliz" to arrayOf(104), "alegr" to arrayOf(105), "paz" to arrayOf(106), "tranquil" to arrayOf(107),
        "graci" to arrayOf(108), "calm" to arrayOf(110), "bloque" to arrayOf(117), "olvid" to arrayOf(116),
        "pens" to arrayOf(127, 126), "ide" to arrayOf(127), "concienci" to arrayOf(127), "mente" to arrayOf(127)
    )

    /**
     * Calculates the dense 128-dimensional embedding vector for a given text.
     */
    fun calculateEmbedding(text: String): FloatArray {
        val vector = FloatArray(128) { 0f }
        val tokens = preprocessText(text)

        if (tokens.isEmpty()) {
            // Return an arbitrary normalized baseline vector if input is empty
            vector[107] = 1f // Calm/neutral bias
            return vector
        }

        // 1. Direct Term Frequency & Concept Distance projection
        for (token in tokens) {
            // Check direct exact match with anchors (stemmed match)
            for (i in anchorConcepts.indices) {
                val anchor = anchorConcepts[i]
                if (token == anchor || token.startsWith(anchor) || anchor.startsWith(token)) {
                    vector[i] += 1.5f
                }
            }

            // Check semantic associations and synonym expansions
            for ((key, dimensions) in semanticSynonyms) {
                if (token.startsWith(key) || token.contains(key)) {
                    for (dim in dimensions) {
                        vector[dim] += 1.0f
                    }
                }
            }
        }

        // 2. Perform L2 normalization on the vector to enable quick Cosine Similarity via Dot Product
        normalizeL2(vector)
        return vector
    }

    /**
     * Cleans, lowercases, and tokenizes the text into clean semantic word stems.
     */
    private fun preprocessText(text: String): List<String> {
        val cleaned = text.lowercase()
            .replace(Regex("[^a-z0-9áéíóúñ\\s]"), " ") // Strip punctuation but keep Spanish accents
            .trim()
        
        return cleaned.split(Regex("\\s+")).filter { it.length > 2 }
    }

    private fun normalizeL2(vector: FloatArray) {
        var sumSquares = 0f
        for (v in vector) {
            sumSquares += v * v
        }
        val magnitude = sqrt(sumSquares)
        if (magnitude > 1e-6f) {
            for (i in vector.indices) {
                vector[i] /= magnitude
            }
        } else {
            // Uniform baseline fallback
            val valUniform = 1f / sqrt(128f)
            for (i in vector.indices) {
                vector[i] = valUniform
            }
        }
    }

    /**
     * Calculates the cosine similarity (which is a simple dot product for L2 normalized vectors)
     * between two embedding vectors. Returns a value from -1.0 to 1.0.
     */
    fun cosineSimilarity(vec1: FloatArray, vec2: FloatArray): Float {
        if (vec1.size != 128 || vec2.size != 128) return 0f
        var dotProduct = 0f
        for (i in 0 until 128) {
            dotProduct += vec1[i] * vec2[i]
        }
        return dotProduct
    }

    /**
     * Helper to serialize a FloatArray into a lightweight CSV string.
     */
    fun serializeVector(vector: FloatArray): String {
        return vector.joinToString(",") { it.toString() }
    }

    /**
     * Helper to deserialize a CSV string back into a FloatArray.
     */
    fun deserializeVector(vectorStr: String?): FloatArray? {
        if (vectorStr.isNullOrBlank()) return null
        return try {
            val parts = vectorStr.split(",")
            if (parts.size != 128) return null
            FloatArray(128) { i -> parts[i].toFloat() }
        } catch (e: Exception) {
            null
        }
    }
}
