package com.example.ai

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class OllamaMessage(
    val role: String,
    val content: String
)

@JsonClass(generateAdapter = true)
data class OllamaChatRequest(
    val model: String = "meta-llama/llama-3.3-70b-instruct:free",
    val messages: List<OllamaMessage>,
    val stream: Boolean = true
)

@JsonClass(generateAdapter = true)
data class OllamaChunkResponse(
    val model: String? = null,
    val created_at: String? = null,
    val message: OllamaMessageChunk? = null,
    val done: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class OllamaMessageChunk(
    val role: String? = null,
    val content: String? = null
)
