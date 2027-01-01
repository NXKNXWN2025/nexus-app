package com.example.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "emotional_profile")
data class EmotionalProfile(
    @PrimaryKey val userId: String = "default_user",
    val lastSentiment: String = "neutral",
    val emotionalToneAccumulated: String = "",
    val lastInteractionTimestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "long_term_memory")
data class LongTermMemory(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val category: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val embedding: String? = null // On-device 128-dimensional semantic embedding (serialized as CSV float values)
)

@Entity(tableName = "app_activity_log")
data class AppActivityLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val activityType: String,
    val activityData: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "zen_scan_result")
data class ZenScanResult(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val bpm: Int,
    val temperature: Float,
    val sysPressure: Int,
    val diaPressure: Int,
    val statusIsGood: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "nexus_pillars")
data class NexusPillar(
    @PrimaryKey val number: Int,
    val title: String,
    val description: String,
    val isUpdated: Boolean = false,
    val lastUpdateTimestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "relationship_nodes")
data class RelationshipNode(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val relationType: String = "mencionado",
    val sentiment: String = "neutral",
    val mentionCount: Int = 1,
    val lastMentioned: Long = System.currentTimeMillis()
)

@Entity(tableName = "phq9_results")
data class Phq9Result(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val totalScore: Int,
    val answersJson: String,
    val severity: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "patient_records")
data class PatientRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val fullName: String,
    val documentId: String = "",
    val age: Int = 0,
    val sex: String = "",
    val reasonForConsultation: String = "",
    val clinicalHistory: String = "",
    val diagnosticHypothesis: String = "",
    val emergencyContact: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "clinical_session_entries")
data class ClinicalSessionEntry(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val patientId: Int,
    val entryType: String, // "SOAP", "EEM", "PLAN"
    val title: String,
    val subjective: String = "",
    val objective: String = "",
    val assessment: String = "",
    val plan: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "appointment_records")
data class AppointmentRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val patientId: Int,
    val patientName: String,
    val patientPhone: String = "",
    val dateText: String,       // ej. "2026-12-22"
    val timeText: String,       // ej. "10:00"
    val durationMinutes: Int = 50,
    val status: String = "PROGRAMADA", // PROGRAMADA, COMPLETADA, NO_ASISTIO, CANCELADA
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
