package com.example.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NexusDao {
    // Emotional Profile
    @Query("SELECT * FROM emotional_profile WHERE userId = :userId")
    fun getEmotionalProfile(userId: String = "default_user"): Flow<EmotionalProfile?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun updateEmotionalProfile(profile: EmotionalProfile)

    // Long Term Memory
    @Query("SELECT * FROM long_term_memory ORDER BY timestamp DESC")
    fun getLongTermMemory(): Flow<List<LongTermMemory>>

    @Query("SELECT * FROM long_term_memory WHERE content LIKE '%' || :query || '%' OR category LIKE '%' || :query || '%' ORDER BY timestamp DESC")
    suspend fun getThematicMemories(query: String): List<LongTermMemory>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRawMemory(memory: LongTermMemory)

    suspend fun addMemory(memory: LongTermMemory) {
        // Automatically calculate local 128-dimensional semantic embedding prior to persistence
        val embeddingStr = memory.embedding ?: run {
            val elementVector = com.example.ai.SemanticVectorEngine.calculateEmbedding(memory.content)
            com.example.ai.SemanticVectorEngine.serializeVector(elementVector)
        }
        insertRawMemory(memory.copy(embedding = embeddingStr))
    }

    @Query("DELETE FROM long_term_memory WHERE id = :id")
    suspend fun deleteMemory(id: Int)

    // App Activity Log
    @Query("SELECT * FROM app_activity_log ORDER BY timestamp DESC")
    fun getAppActivityLog(): Flow<List<AppActivityLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addActivityLog(log: AppActivityLog)

    // Zen Scan Results
    @Query("SELECT * FROM zen_scan_result ORDER BY timestamp DESC")
    fun getZenScanResults(): Flow<List<ZenScanResult>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addZenScanResult(result: ZenScanResult)

    // Nexus Pillars
    @Query("SELECT * FROM nexus_pillars ORDER BY number ASC")
    fun getPillars(): Flow<List<NexusPillar>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPillars(pillars: List<NexusPillar>)

    @Query("DELETE FROM nexus_pillars")
    suspend fun clearPillars()

    // Relationship graph
    @Query("SELECT * FROM relationship_nodes ORDER BY mentionCount DESC, lastMentioned DESC")
    fun getRelationshipNodes(): Flow<List<RelationshipNode>>

    @Query("SELECT * FROM relationship_nodes WHERE name = :name LIMIT 1")
    suspend fun findRelationshipByName(name: String): RelationshipNode?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRelationship(node: RelationshipNode)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun updateRelationship(node: RelationshipNode)

    // PHQ-9
    @Query("SELECT * FROM phq9_results ORDER BY timestamp DESC LIMIT 20")
    fun getPhq9Results(): Flow<List<Phq9Result>>

    @Insert
    suspend fun insertPhq9Result(result: Phq9Result)

    // Patients & Clinical Records (SQLCipher encrypted)
    @Query("SELECT * FROM patient_records ORDER BY updatedAt DESC")
    fun getAllPatients(): Flow<List<PatientRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPatient(patient: PatientRecord): Long

    @Query("DELETE FROM patient_records WHERE id = :patientId")
    suspend fun deletePatient(patientId: Int)

    @Query("SELECT * FROM clinical_session_entries WHERE patientId = :patientId ORDER BY timestamp DESC")
    fun getSessionEntriesForPatient(patientId: Int): Flow<List<ClinicalSessionEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionEntry(entry: ClinicalSessionEntry): Long

    @Query("DELETE FROM clinical_session_entries WHERE id = :entryId")
    suspend fun deleteSessionEntry(entryId: Int)

    @Query("DELETE FROM clinical_session_entries WHERE patientId = :patientId")
    suspend fun deleteEntriesForPatient(patientId: Int)

    @Query("SELECT * FROM appointment_records ORDER BY dateText ASC, timeText ASC")
    fun getAllAppointments(): Flow<List<AppointmentRecord>>

    @Query("SELECT * FROM appointment_records WHERE patientId = :patientId ORDER BY dateText DESC, timeText DESC")
    fun getAppointmentsForPatient(patientId: Int): Flow<List<AppointmentRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppointment(appointment: AppointmentRecord): Long

    @Query("DELETE FROM appointment_records WHERE id = :appointmentId")
    suspend fun deleteAppointment(appointmentId: Int)
}
