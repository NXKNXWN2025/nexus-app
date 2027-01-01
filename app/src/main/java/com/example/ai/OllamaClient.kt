package com.example.ai

import android.content.Context
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Streaming
import java.util.concurrent.TimeUnit

interface OllamaApiService {
    @POST("api/chat")
    @Streaming
    suspend fun chatStream(
        @Body request: OllamaChatRequest
    ): Response<ResponseBody>
}

object OllamaClient {
    private var cachedBaseUrl: String? = null
    private var cachedApiKey: String? = null
    private var cachedService: OllamaApiService? = null

    val moshi: Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private fun getPrefs(context: Context) = com.example.util.SecurePreferencesHelper.getPrefs(context, "NexusOllamaSecurePrefs")

    fun getBaseUrl(context: Context): String {
        val prefs = getPrefs(context)
        val ip = prefs.getString("ollama_ip", "openrouter.ai") ?: "openrouter.ai"
        val port = prefs.getString("ollama_port", "443") ?: "443"
        
        val trimmedIp = ip.trim()
        val trimmedPort = port.trim()
        
        if (trimmedIp == "openrouter.ai") {
            return "https://openrouter.ai/api/v1/"
        }
        
        return if (trimmedIp.startsWith("http://") || trimmedIp.startsWith("https://")) {
            if (trimmedPort.isNotEmpty() && !trimmedIp.contains(":$trimmedPort") && !trimmedIp.substringAfter("://").contains("/")) {
                val base = if (trimmedIp.endsWith("/")) trimmedIp.dropLast(1) else trimmedIp
                "$base:$trimmedPort/"
            } else {
                if (trimmedIp.endsWith("/")) trimmedIp else "$trimmedIp/"
            }
        } else {
            if (trimmedPort.isNotEmpty()) {
                val protocol = if (trimmedPort == "443") "https://" else "http://"
                "$protocol$trimmedIp:$trimmedPort/"
            } else {
                "http://$trimmedIp/"
            }
        }
    }

    fun getServerIp(context: Context): String {
        val prefs = getPrefs(context)
        return prefs.getString("ollama_ip", "openrouter.ai") ?: "openrouter.ai"
    }

    fun getServerPort(context: Context): String {
        val prefs = getPrefs(context)
        return prefs.getString("ollama_port", "443") ?: "443"
    }

    fun getModel(context: Context): String {
        val prefs = getPrefs(context)
        val rawModel = prefs.getString("ollama_model", "nexus-noos") ?: "nexus-noos"
        return if (rawModel.isBlank()) {
            "nexus-noos"
        } else {
            rawModel
        }
    }

    fun getApiKey(context: Context): String {
        val prefs = getPrefs(context)
        return prefs.getString("ollama_api_key", "9962ebb627ed4f9fadd0765540cbc9e5.yK4gBN-dX38L6KRwIxe2Ja2g") ?: "9962ebb627ed4f9fadd0765540cbc9e5.yK4gBN-dX38L6KRwIxe2Ja2g"
    }

    fun updateServerSettings(context: Context, ip: String, port: String) {
        val prefs = getPrefs(context)
        prefs.edit()
            .putString("ollama_ip", ip.trim())
            .putString("ollama_port", port.trim())
            .apply()
        cachedBaseUrl = null
        cachedService = null
    }

    fun updateServerSettings(context: Context, ip: String, port: String, model: String) {
        val prefs = getPrefs(context)
        prefs.edit()
            .putString("ollama_ip", ip.trim())
            .putString("ollama_port", port.trim())
            .putString("ollama_model", model.trim())
            .apply()
        cachedBaseUrl = null
        cachedService = null
    }

    fun updateServerSettings(context: Context, ip: String, port: String, model: String, apiKey: String) {
        val prefs = getPrefs(context)
        prefs.edit()
            .putString("ollama_ip", ip.trim())
            .putString("ollama_port", port.trim())
            .putString("ollama_model", model.trim())
            .putString("ollama_api_key", apiKey.trim())
            .apply()
        cachedBaseUrl = null
        cachedService = null
    }

    fun getService(context: Context): OllamaApiService {
        val currentBaseUrl = getBaseUrl(context)
        val currentApiKey = getApiKey(context).trim()
        if (cachedService != null && currentBaseUrl == cachedBaseUrl && currentApiKey == cachedApiKey) {
            return cachedService!!
        }

        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.MINUTES)
            .writeTimeout(10, TimeUnit.MINUTES)
            .addInterceptor { chain ->
                val originalRequest = chain.request()
                val key = getApiKey(context).trim()
                if (key.isNotEmpty()) {
                    val newRequest = originalRequest.newBuilder()
                        .header("Authorization", "Bearer $key")
                        .header("X-API-Key", key)
                        .header("api-key", key)
                        .build()
                    chain.proceed(newRequest)
                } else {
                    chain.proceed(originalRequest)
                }
            }
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl(currentBaseUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()

        cachedBaseUrl = currentBaseUrl
        cachedApiKey = currentApiKey
        cachedService = retrofit.create(OllamaApiService::class.java)
        return cachedService!!
    }
}
