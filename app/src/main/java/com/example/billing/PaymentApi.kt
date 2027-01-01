package com.example.billing

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

data class BinanceCreateRequest(
    val user_id: String,
    val amount: Double
)

data class BinanceCreateResponse(
    val success: Boolean,
    val checkoutUrl: String?,
    val qrcodeLink: String?,
    val paymentId: String?,
    val error: String?
)

data class ManualPaymentRequest(
    val user_id: String,
    val amount: Double,
    val reference: String,
    val phone: String,
    val bank: String,
    val payment_method: String? = null,
    val receipt_img: String? = null
)

data class ManualPaymentResponse(
    val success: Boolean,
    val status: String? = null,
    val autoApproved: Boolean? = null,
    val premiumActivated: Boolean? = null,
    val message: String?,
    val error: String?,
    val paymentId: String?
)

data class PaymentHistoryItem(
    val id: String,
    val amount: Double,
    val currency: String,
    val method: String,
    val status: String,
    val createdAt: String,
    val reference: String?
)

data class PaymentHistoryResponse(
    val success: Boolean,
    val history: List<PaymentHistoryItem>?,
    val error: String?
)

data class AdminPendingPayment(
    val id: String,
    val user_id: String? = null,
    val amount: Double,
    val currency: String,
    val method: String,
    val status: String,
    val createdAt: String,
    val reference: String?
)

data class AdminPendingResponse(
    val success: Boolean,
    val payments: List<AdminPendingPayment>?,
    val error: String?
)

data class AdminActionResponse(
    val success: Boolean,
    val code: String?,
    val premiumActivated: Boolean? = null,
    val error: String?
)

data class AdminHealthResponse(
    val success: Boolean,
    val role: String?
)

data class PromoRedeemRequest(
    val user_id: String,
    val code: String,
    val device_id: String? = null
)

data class PromoRedeemResponse(
    val success: Boolean,
    val durationDays: Int? = null,
    val isPromo: Boolean? = null,
    val message: String? = null,
    val error: String? = null,
    val code: String? = null
)

interface PaymentApi {
    @POST("api/payments/binance/create")
    suspend fun createBinancePayment(
        @Header("X-API-Key") apiKey: String,
        @Body request: BinanceCreateRequest
    ): retrofit2.Response<BinanceCreateResponse>

    @POST("api/payments/manual/report")
    suspend fun reportManualPayment(
        @Header("X-API-Key") apiKey: String,
        @Body request: ManualPaymentRequest
    ): retrofit2.Response<ManualPaymentResponse>

    @GET("api/payments/history/{user_id}")
    suspend fun getPaymentHistory(
        @Header("X-API-Key") apiKey: String,
        @Path("user_id") userId: String
    ): retrofit2.Response<PaymentHistoryResponse>

    @POST("api/payments/promo/redeem")
    suspend fun redeemPromo(
        @Header("X-API-Key") apiKey: String,
        @Body request: PromoRedeemRequest
    ): retrofit2.Response<PromoRedeemResponse>
}

interface AdminApi {
    @GET("api/admin/health")
    suspend fun health(@Header("X-API-Key") adminKey: String): retrofit2.Response<AdminHealthResponse>

    @GET("api/admin/payments/pending")
    suspend fun listPending(@Header("X-API-Key") adminKey: String): retrofit2.Response<AdminPendingResponse>

    @POST("api/admin/payments/{id}/approve")
    suspend fun approve(
        @Header("X-API-Key") adminKey: String,
        @Path("id") paymentId: String
    ): retrofit2.Response<AdminActionResponse>

    @POST("api/admin/payments/{id}/reject")
    suspend fun reject(
        @Header("X-API-Key") adminKey: String,
        @Path("id") paymentId: String
    ): retrofit2.Response<AdminActionResponse>
}
