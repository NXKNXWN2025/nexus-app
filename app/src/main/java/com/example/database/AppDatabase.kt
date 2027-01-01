package com.example.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        EmotionalProfile::class,
        LongTermMemory::class,
        AppActivityLog::class,
        ZenScanResult::class,
        NexusPillar::class,
        RelationshipNode::class,
        Phq9Result::class,
        PatientRecord::class,
        ClinicalSessionEntry::class,
        AppointmentRecord::class
    ],
    version = 7,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun nexusDao(): NexusDao
}
