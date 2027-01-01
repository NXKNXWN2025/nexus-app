package com.example.ai

import android.content.Context
import com.example.BuildConfig
import com.example.util.SecurePreferencesHelper
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming
import java.util.concurrent.TimeUnit

interface GeminiApiService {
    @POST("v1beta/models/{model}:streamGenerateContent")
    @Streaming
    suspend fun chatStream(
        @Path("model") model: String,
        @Query("key") apiKey: String,
        @Body request: GeminiRequest,
        @Query("alt") alt: String = "sse"
    ): Response<ResponseBody>

    @POST("v1beta/models/{model}:streamGenerateContent")
    @Streaming
    suspend fun chatAudioStream(
        @Path("model") model: String,
        @Query("key") apiKey: String,
        @Body request: GeminiRequest,
        @Query("alt") alt: String = "sse"
    ): Response<ResponseBody>
}

object GeminiClient {
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"
    private const val PREFS_NAME = "NexusAiKeysSecure"
    private const val KEY_GEMINI = "gemini_api_key"

    val moshi: Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val apiService: GeminiApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GeminiApiService::class.java)
    }

    fun getService(): GeminiApiService = apiService

    fun saveApiKey(context: Context, key: String) {
        val prefs = SecurePreferencesHelper.getPrefs(context, PREFS_NAME)
        prefs.edit().putString(KEY_GEMINI, key.trim()).apply()
    }

    fun getApiKey(context: Context? = null): String {
        if (context != null) {
            val saved = SecurePreferencesHelper.getPrefs(context, PREFS_NAME)
                .getString(KEY_GEMINI, "")?.trim().orEmpty()
            if (saved.isNotBlank()) return saved
        }
        val raw = BuildConfig.GEMINI_API_KEY
        return if (raw == "MY_GEMINI_API_KEY") "" else raw.trim()
    }

    fun getFreeModel(): String = "gemini-3.8-flash"

    fun getMultimodalModels(): List<String> = listOf(
        "gemini-3.8-flash",
        "gemini-3.8-pro",
        "gemini-2.5-flash"
    )
}
