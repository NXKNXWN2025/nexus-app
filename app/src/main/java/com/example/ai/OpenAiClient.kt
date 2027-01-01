package com.example.ai

import android.content.Context
import com.squareup.moshi.Moshi
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Streaming

interface OpenAiApiService {
    @POST("chat/completions")
    @Streaming
    suspend fun chatStream(
        @Body request: OpenAiChatRequest
    ): Response<ResponseBody>
}

object OpenAiClient {
    
    val moshi: Moshi = Moshi.Builder()
        .add(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
        .build()

    /**
     * Grabs the formatted OpenAI base URL using our underlying OpenAiConnectivityService.
     */
    fun getOpenAiBaseUrl(context: Context): String {
        return OpenAiConnectivityService(context).getTargetBaseUrl()
    }

    /**
     * Obtains the secure API token using our centralized OpenAiConnectivityService.
     */
    fun getApiKey(context: Context): String {
        return OpenAiConnectivityService(context).getSecureApiKey()
    }

    /**
     * Instantiates or fetches the OpenAiApiService, delegating construction to OpenAiConnectivityService.
     */
    fun getService(context: Context): OpenAiApiService {
        // Let's reuse the retrofit setup or leverage the service instance dynamically
        val apiService = OpenAiConnectivityService(context).getApiService()
        return object : OpenAiApiService {
            override suspend fun chatStream(request: OpenAiChatRequest): Response<ResponseBody> {
                return apiService.chatStream(request)
            }
        }
    }
}
