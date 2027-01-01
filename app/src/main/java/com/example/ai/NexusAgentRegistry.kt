package com.example.ai

/**
 * Registro público de modos cognitivos Nexus.
 * Los identificadores internos de enrutamiento NUNCA se exponen en UI.
 */
data class NexusCognitiveMode(
    val id: String,
    val displayName: String,
    val tagline: String,
    val description: String,
    val subAgents: List<String>,
    val requiresDeluxe: Boolean = false,
    val icon: String = "◆"
)

object NexusAgentRegistry {

    val modes: List<NexusCognitiveMode> = listOf(
        NexusCognitiveMode(
            id = "nexus-noos",
            displayName = "Nexus Completo",
            tagline = "Máxima profundidad y contexto multimodal",
            description = "Análisis completo con texto, imágenes, documentos y notas de voz.",
            subAgents = listOf("Razonamiento", "Empatía", "Seguridad", "Memoria", "Multimodal"),
            requiresDeluxe = false,
            icon = "◆"
        ),
        NexusCognitiveMode(
            id = "nexus-unreal",
            displayName = "Escucha y Reflexión",
            tagline = "Acompañamiento emocional cercano",
            description = "Ideal para procesar emociones, ordenar ideas y hablar con calma.",
            subAgents = listOf("Empatía", "Reflexión"),
            icon = "◇"
        ),
        NexusCognitiveMode(
            id = "nexus-core",
            displayName = "Análisis Clínico",
            tagline = "DSM-5-TR · CIE-11 · informes SOAP",
            description = "Apoyo estructurado en semiología, diagnóstico diferencial y documentación.",
            subAgents = listOf("DSM-5-TR", "CIE-11", "SOAP"),
            icon = "▣"
        ),
        NexusCognitiveMode(
            id = "nexus-us",
            displayName = "Práctica TCC",
            tagline = "Estrategias cognitivo-conductuales",
            description = "Reestructuración de pensamientos y ejercicios prácticos cotidianos.",
            subAgents = listOf("TCC", "Seguimiento"),
            icon = "○"
        )
    )

    /** Resuelve cualquier valor guardado (legacy o ID interno) a un modo público. */
    fun resolve(storedValue: String): NexusCognitiveMode {
        val normalized = storedValue.trim().lowercase()
        modes.firstOrNull { normalized == it.id || normalized.contains(it.id) }?.let { return it }
        when {
            normalized.contains("noos") -> return modes[0]
            normalized.contains("unreal") || normalized.contains("gpt-oss") || normalized.contains("120b") -> return modes[1]
            normalized.contains("core") || normalized.contains("nex-n2") || normalized.contains("qwen") -> return modes[2]
            normalized.contains("us") || normalized.contains("gemma") || normalized.contains("70b") -> return modes[3]
        }
        return modes[0]
    }

    fun resolveId(storedValue: String): String = resolve(storedValue).id

    /** ID interno para enrutamiento — solo uso en capa de red, nunca en UI. */
    fun toRoutingKey(modeId: String): String = resolveId(modeId)
}
