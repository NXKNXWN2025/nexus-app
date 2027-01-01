package com.example.ai

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class OpenAiContentPart(
    val type: String,
    val text: String? = null,
    val image_url: OpenAiImageUrl? = null,
    val input_audio: OpenAiInputAudio? = null
)

@JsonClass(generateAdapter = true)
data class OpenAiInputAudio(
    val data: String,
    val format: String
)

@JsonClass(generateAdapter = true)
data class OpenAiImageUrl(
    val url: String
)

@JsonClass(generateAdapter = true)
data class OpenAiMessage(
    val role: String,
    val content: Any
)

@JsonClass(generateAdapter = true)
data class OpenAiChatRequest(
    val model: String,
    val messages: List<OpenAiMessage>,
    val stream: Boolean = true
)

@JsonClass(generateAdapter = true)
data class OpenAiChunkResponse(
    val id: String? = null,
    val `object`: String? = null,
    val created: Long? = null,
    val model: String? = null,
    val choices: List<OpenAiChoiceChunk>? = null
)

@JsonClass(generateAdapter = true)
data class OpenAiChoiceChunk(
    val index: Int? = null,
    val delta: OpenAiDelta? = null,
    val finish_reason: String? = null
)

@JsonClass(generateAdapter = true)
data class OpenAiDelta(
    val role: String? = null,
    val content: String? = null
)
