package com.example.database

import android.content.Context
import androidx.room.Room
import net.sqlcipher.database.SupportFactory
import java.security.SecureRandom

object DatabaseProvider {
    @Volatile
    private var INSTANCE: AppDatabase? = null

    private fun getDbPassword(context: Context): ByteArray {
        val prefs = com.example.util.SecurePreferencesHelper.getPrefs(context, "NexusSecureDB")
        var pwd = prefs.getString("db_pwd", null)
        if (pwd == null) {
            val bytes = ByteArray(32)
            SecureRandom().nextBytes(bytes)
            pwd = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            prefs.edit().putString("db_pwd", pwd).apply()
        }
        return android.util.Base64.decode(pwd, android.util.Base64.NO_WRAP)
    }

    fun getDatabase(context: Context): AppDatabase {
        return INSTANCE ?: synchronized(this) {
            val dbFile = context.getDatabasePath("nexus_database_secure")
            
            val buildDatabase = {
                val factory = SupportFactory(getDbPassword(context))
                Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "nexus_database_secure"
                )
                .openHelperFactory(factory)
                .fallbackToDestructiveMigration(dropAllTables = false)
                .build()
            }

            val instance = try {
                val db = buildDatabase()
                // Force open the database to check if it's corrupt
                db.openHelper.writableDatabase
                db
            } catch (e: Exception) {
                e.printStackTrace()
                // If it fails (e.g. file is not a database due to key change), delete and start over
                if (dbFile.exists()) {
                    dbFile.delete()
                    // Also delete journals/shm/wal
                    context.getDatabasePath("nexus_database_secure-journal").delete()
                    context.getDatabasePath("nexus_database_secure-shm").delete()
                    context.getDatabasePath("nexus_database_secure-wal").delete()
                }
                buildDatabase()
            }
            
            INSTANCE = instance
            instance
        }
    }
}

