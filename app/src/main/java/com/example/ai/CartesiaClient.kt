package com.example.ai

import android.content.Context
import com.example.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object CartesiaClient {
    private const val BASE_URL = "https://api.cartesia.ai/"

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.HEADERS
        })
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val api: CartesiaApi = retrofit.create(CartesiaApi::class.java)

    fun getApiKey(): String {
        val key = try {
            BuildConfig.CARTESIA_API_KEY
        } catch (e: Exception) {
            ""
        }
        if (key.isBlank() || key.contains("MY_CARTESIA_API_KEY")) {
            return "sk_car_tej1cc5oxH6gxbLeKhrHYC"
        }
        return key
    }
}
