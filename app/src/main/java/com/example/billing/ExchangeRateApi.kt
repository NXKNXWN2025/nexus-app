package com.example.billing

import retrofit2.http.GET

data class ExchangeRateItem(
    val moneda: String,
    val promedio: Double
)

interface ExchangeRateApi {
    @GET("cotizaciones")
    suspend fun getRates(): List<ExchangeRateItem>
}
