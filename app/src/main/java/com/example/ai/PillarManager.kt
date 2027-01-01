package com.example.ai

import android.content.Context
import com.example.database.DatabaseProvider
import com.example.database.NexusPillar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import android.util.Log
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

class PillarManager(private val context: Context) {
    private val dao = DatabaseProvider.getDatabase(context).nexusDao()
    private val supabaseApi = SupabaseClient.api
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()

    fun getPillarsFlow(): Flow<List<NexusPillar>> {
        return dao.getPillars()
    }

    suspend fun updatePillar(pillar: NexusPillar) {
        val updatedPillar = pillar.copy(
            isUpdated = true,
            lastUpdateTimestamp = System.currentTimeMillis()
        )
        dao.upsertPillars(listOf(updatedPillar))
        
        // Sync to Supabase
        if (SupabaseClient.isConfigured()) {
            try {
                supabaseApi.upsertPillar(
                    apiKey = SupabaseClient.getAnonKey(),
                    auth = "Bearer ${SupabaseClient.getAnonKey()}",
                    pillar = SupabasePillar(
                        number = updatedPillar.number,
                        title = updatedPillar.title,
                        description = updatedPillar.description
                    )
                )
            } catch (e: Exception) {
                Log.e("PillarManager", "Failed to sync updated pillar to Supabase", e)
            }
        }
    }

    suspend fun syncWithSupabase() {
        if (!SupabaseClient.isConfigured()) return

        try {
            val response = supabaseApi.getPillars(
                apiKey = SupabaseClient.getAnonKey(),
                auth = "Bearer ${SupabaseClient.getAnonKey()}"
            )

            if (response.isSuccessful) {
                val remotePillars = response.body() ?: emptyList()
                if (remotePillars.isNotEmpty()) {
                    val entities = remotePillars.map {
                        NexusPillar(
                            number = it.number,
                            title = it.title,
                            description = it.description,
                            isUpdated = true,
                            lastUpdateTimestamp = System.currentTimeMillis()
                        )
                    }
                    dao.upsertPillars(entities)
                    Log.d("PillarManager", "Successfully synced ${entities.size} pillars from Supabase")
                }
            } else {
                Log.e("PillarManager", "Failed to sync pillars: ${response.errorBody()?.string()}")
            }
        } catch (e: Exception) {
            Log.e("PillarManager", "Error syncing pillars", e)
        }
    }

    suspend fun uploadToSupabase(pillars: List<NexusPillar>) {
        if (!SupabaseClient.isConfigured()) return

        try {
            val dtos = pillars.map {
                SupabasePillar(
                    number = it.number,
                    title = it.title,
                    description = it.description
                )
            }
            
            // Chunk uploads to avoid payload size limits
            dtos.chunked(50).forEach { chunk ->
                val response = supabaseApi.upsertPillars(
                    apiKey = SupabaseClient.getAnonKey(),
                    auth = "Bearer ${SupabaseClient.getAnonKey()}",
                    pillars = chunk
                )
                if (!response.isSuccessful) {
                    Log.e("PillarManager", "Failed to upload chunk: ${response.errorBody()?.string()}")
                }
            }
        } catch (e: Exception) {
            Log.e("PillarManager", "Error uploading pillars", e)
        }
    }

    /**
     * Extracts pillars from res/raw/pillars.json if the DB is empty.
     */
    suspend fun initializeIfEmpty() {
        val current = dao.getPillars().first()
        if (current.isEmpty()) {
            withContext(Dispatchers.IO) {
                try {
                    val jsonString = context.resources.openRawResource(
                        context.resources.getIdentifier("pillars", "raw", context.packageName)
                    ).bufferedReader().use { it.readText() }

                    val type = Types.newParameterizedType(List::class.java, PillarModel::class.java)
                    val adapter = moshi.adapter<List<PillarModel>>(type)
                    val pillars = adapter.fromJson(jsonString) ?: emptyList()

                    val entities = pillars.map {
                        NexusPillar(
                            number = it.number,
                            title = it.title,
                            description = it.description
                        )
                    }
                    dao.upsertPillars(entities)
                    Log.d("PillarManager", "Initialized database with ${entities.size} pillars from JSON")
                    
                    uploadToSupabase(entities)
                } catch (e: Exception) {
                    Log.e("PillarManager", "Error initializing pillars from JSON", e)
                }
            }
        }
    }
}
