package com.example.ai

/**
 * Elimina referencias a proveedores/modelos antes de mostrar logs al usuario.
 */
object NexusLogSanitizer {

    private val blockedPatterns = listOf(
        Regex("(?i)openai|gemini|gpt-oss|llama|deepseek|qwen|gemma|claude|nemotron|kimi|minimax|glm|devstral|cogito|openrouter|whisper|cartesia|ollama|nvidia|meta-llama|nex-agi"),
        Regex("(?i)\\b[A-Z]{2,}-\\d+(\\.\\d+)?(-[A-Z]+)?\\b"),
        Regex("(?i)/[a-z0-9._-]+:[a-z]+")
    )

    fun forUserDisplay(raw: String): String {
        var text = raw
        blockedPatterns.forEach { text = text.replace(it, "[NEXUS]") }
        return text
            .replace(Regex("(?i)GEMINI_API_KEY"), "credencial Nexus")
            .replace(Regex("(?i)NEXUS_CLOUD"), "credencial Nexus")
            .replace(Regex("\\[SYS_AGENT\\]\\s*\\[[^\\]]+\\]:"), "[NEXUS]:")
            .trim()
    }

    fun isUserVisible(log: String): Boolean {
        return log.startsWith("[SYS_ERR]") || log.startsWith("[NEXUS]")
    }

    fun publicStatusMessage(mode: NexusCognitiveMode): String =
        "[NEXUS]: Modo ${mode.displayName} activo · ${mode.subAgents.size} sub-agentes sincronizados"
}
