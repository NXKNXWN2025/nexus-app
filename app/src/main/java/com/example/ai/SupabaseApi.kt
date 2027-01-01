package com.example.ai

import com.squareup.moshi.JsonClass
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class SupabaseProfile(
    val id: String,
    val is_premium: Boolean,
    val premium_until: String? = null
)

@JsonClass(generateAdapter = true)
data class SupabasePillar(
    val number: Int,
    val title: String,
    val description: String,
    val updated_at: String? = null
)

interface SupabaseApi {
    @GET("rest/v1/profiles")
    suspend fun getProfile(
        @Header("apikey") apiKey: String,
        @Header("Authorization") auth: String,
        @Query("id") id: String,
        @Query("select") select: String = "*"
    ): Response<List<SupabaseProfile>>

    @GET("rest/v1/nexus_pillars")
    suspend fun getPillars(
        @Header("apikey") apiKey: String,
        @Header("Authorization") auth: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "number.asc"
    ): Response<List<SupabasePillar>>

    @POST("rest/v1/nexus_pillars")
    suspend fun upsertPillar(
        @Header("apikey") apiKey: String,
        @Header("Authorization") auth: String,
        @Header("Prefer") prefer: String = "resolution=merge-duplicates",
        @retrofit2.http.Body pillar: SupabasePillar
    ): Response<ResponseBody>

    @POST("rest/v1/nexus_pillars")
    suspend fun upsertPillars(
        @Header("apikey") apiKey: String,
        @Header("Authorization") auth: String,
        @Header("Prefer") prefer: String = "resolution=merge-duplicates",
        @retrofit2.http.Body pillars: List<SupabasePillar>
    ): Response<ResponseBody>
}
