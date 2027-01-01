package com.example.models

import com.squareup.moshi.JsonClass
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@JsonClass(generateAdapter = true)
data class Demographics(
    val name: String,
    val surname: String,
    val age: Int,
    val sex: String,
    val id: String = generateProfessionalId(),
    val cedula: String = ""
) {
    companion object {
        private fun generateProfessionalId(): String {
            val uuid = java.util.UUID.randomUUID().toString().uppercase()
            val block1 = uuid.take(4)
            val block2 = uuid.substring(4, 6)
            return "NEX-CLIN-$block1-$block2-DX"
        }

        fun generateBioId(name: String, surname: String, cedula: String, age: Int): String {
            val rawString = "$name|$surname|$cedula|$age|NEXUS_CLINICAL_SALT"
            return try {
                val digest = java.security.MessageDigest.getInstance("SHA-256")
                val hashBytes = digest.digest(rawString.toByteArray(Charsets.UTF_8))
                val hexString = hashBytes.joinToString("") { "%02X".format(it) }
                "NEX-BIO-E-${hexString.take(12)}-DX"
            } catch (e: Exception) {
                val uuid = java.util.UUID.randomUUID().toString().uppercase()
                "NEX-BIO-E-${uuid.take(8)}-DX"
            }
        }
    }
}

@JsonClass(generateAdapter = true)
data class TestQuestion(
    val id: Int,
    val text: String,
    val options: List<String> = listOf("Nunca", "Casi nunca", "A veces", "Frecuentemente", "Casi siempre")
)

@JsonClass(generateAdapter = true)
data class TestResult(
    val demographics: Demographics,
    val answers: Map<String, Int>, // Question ID Str to Option Index
    val aiAnalysis: AIClinicalAnalysis? = null,
    val testName: String = "",
    val timestamp: Long = System.currentTimeMillis()
) {
    val formattedDate: String
        get() {
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            return sdf.format(Date(timestamp))
        }
}

@JsonClass(generateAdapter = true)
data class AIClinicalAnalysis(
    val orientation: String,
    val recommendations: String,
    val diagnosisWarning: String?
)

