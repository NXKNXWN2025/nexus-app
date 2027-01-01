package com.example.ai

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Streaming
import java.util.concurrent.TimeUnit

interface OpenAiCompatibleApi {
    @POST("chat/completions")
    @Streaming
    suspend fun chatStream(
        @Body request: OpenAiChatRequest
    ): Response<ResponseBody>

    @GET("models")
    suspend fun getAvailableModels(): Response<ResponseBody>
}

/**
 * OpenAiConnectivityService is a robust Kotlin service class designed to manage 
 * connectivity to the local Ollama instance running the standard OpenAI compatible API at `/v1/`.
 * 
 * It handles client initialization, secure token insertion, and provides tools to test endpoints.
 */
class OpenAiConnectivityService(private val context: Context) {

    companion object {
        private const val TAG = "OpenAiConnectivity"
        const val DEFAULT_OLLAMA_OPENAI_URL = "http://10.0.2.2:11434/v1/"
        const val LOCALHOST_OLLAMA_OPENAI_URL = "http://localhost:11434/v1/"
        const val SECURE_API_KEY_PRESET = "9962ebb627ed4f9fadd0765540cbc9e5.yK4gBN-dX38L6KRwIxe2Ja2g"
    }

    private val moshi: Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    /**
     * Determines the secure API Key. It defaults to the hardcoded preset provided,
     * but prioritize local environment injection (BuildConfig) or user preference overrides.
     */
    fun getSecureApiKey(): String {
        val raw = BuildConfig.NEXUS_CLOUD
        return if (raw.isBlank() || raw == "MY_NEXUS_CLOUD_KEY") {
            ""
        } else {
            raw
        }
    }

    /**
     * Retrieves the target URL for the OpenAI compatible backend services.
     */
    fun getTargetBaseUrl(): String {
        return "https://openrouter.ai/api/v1/"
    }

    /**
     * Instantiates a fully configured OkHttpClient including robust timeout policies
     * and secure authorization headers for the Ollama OpenAI compatible interface.
     * Integrates extended timeouts and an exponential backoff retry mechanism to
     * handle Llama 3.3 70b response latency and high server load.
     */
    fun buildOkHttpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(45, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .callTimeout(240, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val originalRequest = chain.request()
                val apiKey = getSecureApiKey().trim()
                
                val builder = originalRequest.newBuilder()
                if (apiKey.isNotEmpty()) {
                    // Inject auth headers securely for OpenRouter
                    builder.header("Authorization", "Bearer $apiKey")
                    builder.header("HTTP-Referer", "https://ai.studio/build")
                    builder.header("X-Title", "Nexus AI")
                }
                
                val request = builder.build()
                var response: okhttp3.Response? = null
                var exception: java.io.IOException? = null
                var tryCount = 0
                val maxLimit = 2 // 1 original + 1 retry
                var delayMs = 1000L // 1 second initial backoff delay
                
                while (tryCount < maxLimit) {
                    try {
                        if (tryCount > 0) {
                            Log.w(TAG, "Retrying OpenRouter Request - Attempt ${tryCount + 1}/$maxLimit after delay of ${delayMs}ms due to latency/load")
                            try {
                                Thread.sleep(delayMs)
                            } catch (ie: InterruptedException) {
                                Thread.currentThread().interrupt()
                                throw java.io.IOException("Retry backoff interrupted", ie)
                            }
                            delayMs *= 2 // Exponential backoff: 2s -> 4s -> 8s
                        }
                        
                        response = chain.proceed(request)
                        
                        if (response.isSuccessful) {
                            return@addInterceptor response
                        }
                        
                        val code = response.code
                        // Retry on rate limit (429) or transient server-side errors (500, 502, 503, 504)
                        if (code == 429 || code in 500..599) {
                            Log.w(TAG, "OpenRouter returned transient error HTTP status code $code. Scheduling retry...")
                            response.close()
                            tryCount++
                            continue
                        }
                        
                        return@addInterceptor response
                    } catch (e: java.io.IOException) {
                        exception = e
                        Log.e(TAG, "IOException during OpenRouter call (Attempt ${tryCount + 1}/$maxLimit): ${e.localizedMessage}")
                        tryCount++
                        if (tryCount >= maxLimit) {
                            throw e
                        }
                    }
                }
                
                if (response != null) {
                    return@addInterceptor response
                }
                throw exception ?: java.io.IOException("OpenRouter API request failed after $maxLimit attempts")
            }
            .build()
    }

    /**
     * Builds and initializes the Retrofit-driven OpenAiCompatibleApi client.
     */
    fun getApiService(): OpenAiCompatibleApi {
        val baseUrl = getTargetBaseUrl()
        val client = buildOkHttpClient()
        
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenAiCompatibleApi::class.java)
    }

    /**
     * Performs a dynamic connection/handshake check against the local/remote Ollama OpenAI compatible instance.
     * Useful for checking real-time server readiness before invoking intensive inference streams.
     * Returns true if the service is online and authorizing requests.
     */
    suspend fun checkConnectivity(): Boolean = withContext(Dispatchers.IO) {
        try {
            val service = getApiService()
            val response = service.getAvailableModels()
            val succeeded = response.isSuccessful
            Log.i(TAG, "Connection handshake complete. Succeeded=$succeeded Code=${response.code()}")
            succeeded
        } catch (e: Exception) {
            Log.w(TAG, "Failed to connect to Ollama OpenAI instance at ${getTargetBaseUrl()}: ${e.localizedMessage}")
            false
        }
    }
}
