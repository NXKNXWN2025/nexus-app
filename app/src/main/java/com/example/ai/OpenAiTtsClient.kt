package com.example.ai

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Multipart
import retrofit2.http.Part
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class OpenAiTtsRequest(
    val model: String = "tts-1",
    val input: String,
    val voice: String = "nova",
    val response_format: String = "mp3"
)

@JsonClass(generateAdapter = true)
data class WhisperResponse(
    val text: String
)

interface OpenAiTtsApi {
    @POST("v1/audio/speech")
    suspend fun synthesizeSpeech(
        @Header("Authorization") authHeader: String,
        @Body request: OpenAiTtsRequest
    ): Response<ResponseBody>

    @Multipart
    @POST("v1/audio/transcriptions")
    suspend fun transcribeAudio(
        @Header("Authorization") authHeader: String,
        @Part file: MultipartBody.Part,
        @Part("model") model: RequestBody,
        @Part("language") language: RequestBody? = null,
        @Part("response_format") responseFormat: RequestBody? = null
    ): Response<WhisperResponse>
}

object OpenAiTtsClient {
    private const val BASE_URL = "https://api.openai.com/"

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(45, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    val api: OpenAiTtsApi = retrofit.create(OpenAiTtsApi::class.java)

    var _apiKey: String? = null

    fun getApiKey(): String {
        return _apiKey.orEmpty()
    }
}
