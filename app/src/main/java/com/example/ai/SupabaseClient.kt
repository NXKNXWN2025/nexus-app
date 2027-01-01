package com.example.ai

import com.example.BuildConfig
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object SupabaseClient {

    fun getBaseUrl(): String {
        val url = BuildConfig.SUPABASE_URL?.trim().orEmpty()
        return if (url.isBlank() || url == "YOUR_SUPABASE_URL") "" else url
    }

    fun getAnonKey(): String {
        val key = BuildConfig.SUPABASE_ANON_KEY?.trim().orEmpty()
        return if (key.isBlank() || key == "YOUR_SUPABASE_ANON_KEY") "" else key
    }

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(getBaseUrl())
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
    }

    val api: SupabaseApi by lazy {
        retrofit.create(SupabaseApi::class.java)
    }

    fun isConfigured(): Boolean {
        return getBaseUrl().isNotBlank() && getAnonKey().isNotBlank()
    }
}
