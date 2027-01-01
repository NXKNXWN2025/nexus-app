package com.example.ai

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Streaming

data class CartesiaVoice(
    val mode: String = "id",
    val id: String
)

data class CartesiaOutputFormat(
    val container: String = "wav",
    val encoding: String = "pcm_s16le",
    val sample_rate: Int = 44100
)

data class CartesiaGenerationConfig(
    val speed: Double = 1.0,
    val volume: Double = 1.0
)

data class CartesiaRequest(
    val model_id: String = "sonic-multilingual",
    val transcript: String,
    val voice: CartesiaVoice,
    val output_format: CartesiaOutputFormat = CartesiaOutputFormat(),
    val language: String = "es",
    val generation_config: CartesiaGenerationConfig = CartesiaGenerationConfig()
)

interface CartesiaApi {
    @Streaming
    @POST("tts/bytes")
    suspend fun synthesizeSpeech(
        @Header("X-API-Key") apiKey: String,
        @Header("Cartesia-Version") version: String = "2024-06-10",
        @Body request: CartesiaRequest
    ): Response<ResponseBody>
}
