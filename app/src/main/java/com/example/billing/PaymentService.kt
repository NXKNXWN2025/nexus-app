package com.example.billing

import android.content.Context
import android.util.Log
import com.example.util.SecurePreferencesHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class PaymentService(context: Context) {

    private val securePrefs = SecurePreferencesHelper.getPrefs(context, "NexusSecureConfig")
    private val settingsPrefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)

    private var baseUrl: String = resolveBaseUrl()

    private val retrofit: Retrofit by lazy {
        val httpClient = com.example.util.NexusHttpClient.shared.newBuilder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        Retrofit.Builder()
            .baseUrl(if (baseUrl.startsWith("http")) baseUrl else "https://$baseUrl")
            .client(httpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    private val api: PaymentApi by lazy { retrofit.create(PaymentApi::class.java) }

    fun saveClientApiKey(key: String) {
        securePrefs.edit().putString("client_api_key", key.trim()).apply()
    }

    fun getClientApiKey(): String = securePrefs.getString("client_api_key", "")?.trim().orEmpty()

    fun refreshBaseUrl() {
        baseUrl = resolveBaseUrl()
    }

    private fun resolveBaseUrl(): String {
        var url = settingsPrefs.getString("backend_url", "")?.trim().orEmpty()
        if (url.isBlank()) {
            url = "https://nexus-backend-b0vm.onrender.com/"
        }
        if (!url.endsWith("/")) url = "$url/"
        return url
    }

    private fun resolveClientKey(): String = getClientApiKey().ifBlank { "nexus-mobile-client" }

    private fun extractErrorMessage(response: retrofit2.Response<*>, fallback: String): String {
        return try {
            val raw = response.errorBody()?.string().orEmpty()
            if (raw.isNotBlank()) {
                val json = org.json.JSONObject(raw)
                json.optString("error").ifBlank { json.optString("message").ifBlank { fallback } }
            } else fallback
        } catch (_: Exception) {
            fallback
        }
    }

    suspend fun createBinancePayment(userId: String, amount: Double): Result<BinanceCreateResponse> {
        return withContext(Dispatchers.IO) {
            try {
                val key = resolveClientKey()
                val response = api.createBinancePayment(key, BinanceCreateRequest(userId, amount))
                if (response.isSuccessful && response.body()?.success == true) {
                    Result.success(response.body()!!)
                } else {
                    val err = response.body()?.error ?: extractErrorMessage(response, "Error Binance (${response.code()})")
                    Result.failure(Exception(err))
                }
            } catch (e: Exception) {
                Log.e("PaymentService", "Error Binance", e)
                Result.failure(e)
            }
        }
    }

    suspend fun reportManualPayment(
        userId: String,
        amount: Double,
        reference: String,
        phone: String,
        bank: String,
        paymentMethod: String? = null,
        receiptImg: String? = null
    ): Result<ManualPaymentResponse> {
        return withContext(Dispatchers.IO) {
            try {
                val key = resolveClientKey()
                val response = api.reportManualPayment(
                    key,
                    ManualPaymentRequest(userId, amount, reference, phone, bank, paymentMethod, receiptImg)
                )
                if (response.isSuccessful && response.body()?.success == true) {
                    Result.success(response.body()!!)
                } else {
                    val err = response.body()?.error ?: extractErrorMessage(response, "Error al reportar pago (${response.code()})")
                    Result.failure(Exception(err))
                }
            } catch (e: Exception) {
                Log.e("PaymentService", "Error manual payment", e)
                Result.failure(e)
            }
        }
    }

    suspend fun getPaymentHistory(userId: String): Result<List<PaymentHistoryItem>> {
        return withContext(Dispatchers.IO) {
            try {
                val key = resolveClientKey()
                val response = api.getPaymentHistory(key, userId)
                if (response.isSuccessful && response.body()?.success == true) {
                    Result.success(response.body()?.history ?: emptyList())
                } else {
                    val err = response.body()?.error ?: extractErrorMessage(response, "Error al consultar historial (${response.code()})")
                    Result.failure(Exception(err))
                }
            } catch (e: Exception) {
                Log.e("PaymentService", "Error history", e)
                Result.failure(e)
            }
        }
    }

    suspend fun redeemPromo(userId: String, code: String, deviceId: String? = null): Result<PromoRedeemResponse> {
        return withContext(Dispatchers.IO) {
            try {
                val key = resolveClientKey()
                val response = api.redeemPromo(key, PromoRedeemRequest(userId, code, deviceId))
                if (response.isSuccessful && response.body()?.success == true) {
                    Result.success(response.body()!!)
                } else {
                    val err = response.body()?.error ?: extractErrorMessage(response, "Código inválido o ya utilizado (${response.code()})")
                    Result.failure(Exception(err))
                }
            } catch (e: Exception) {
                Log.e("PaymentService", "Error redeem promo", e)
                Result.failure(e)
            }
        }
    }
}

class AdminPaymentService(context: Context) {

    private val securePrefs = SecurePreferencesHelper.getPrefs(context, "NexusSecureConfig")
    private val settingsPrefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)

    private fun baseUrl(): String {
        var url = settingsPrefs.getString("backend_url", "")?.trim().orEmpty()
        if (url.isBlank()) url = "https://nexus-backend-b0vm.onrender.com/"
        if (!url.endsWith("/")) url = "$url/"
        return if (url.startsWith("http")) url else "https://$url"
    }

    private val api: AdminApi by lazy {
        Retrofit.Builder()
            .baseUrl(baseUrl())
            .client(com.example.util.NexusHttpClient.shared.newBuilder().connectTimeout(30, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AdminApi::class.java)
    }

    fun saveAdminApiKey(key: String) {
        securePrefs.edit().putString("admin_api_key", key.trim()).apply()
    }

    fun getAdminApiKey(): String = securePrefs.getString("admin_api_key", "")?.trim().orEmpty()

    suspend fun verifyAdminKey(key: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val response = api.health(key)
            response.isSuccessful && response.body()?.success == true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun listPending(): Result<List<AdminPendingPayment>> = withContext(Dispatchers.IO) {
        try {
            val key = getAdminApiKey()
            if (key.isBlank()) return@withContext Result.failure(IllegalStateException("Sin clave admin"))
            val response = api.listPending(key)
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.payments ?: emptyList())
            } else {
                Result.failure(Exception("Error ${response.code()}: ${response.body()?.error}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun approve(paymentId: String): Result<AdminActionResponse> = withContext(Dispatchers.IO) {
        try {
            val key = getAdminApiKey()
            val response = api.approve(key, paymentId)
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()!!)
            } else {
                Result.failure(Exception(response.body()?.error ?: "Error ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reject(paymentId: String): Result<AdminActionResponse> = withContext(Dispatchers.IO) {
        try {
            val key = getAdminApiKey()
            val response = api.reject(key, paymentId)
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()!!)
            } else {
                Result.failure(Exception(response.body()?.error ?: "Error ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
