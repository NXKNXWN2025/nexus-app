package com.example.util

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

object SecurePreferencesHelper {
    @Volatile
    private var cachedMasterKey: MasterKey? = null

    private fun getOrCreateMasterKey(context: Context): MasterKey {
        return cachedMasterKey ?: synchronized(this) {
            cachedMasterKey ?: MasterKey.Builder(context.applicationContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
                .also { cachedMasterKey = it }
        }
    }

    fun getPrefs(context: Context, prefName: String): SharedPreferences {
        val appCtx = context.applicationContext
        val masterKey = getOrCreateMasterKey(appCtx)

        return try {
            EncryptedSharedPreferences.create(
                appCtx,
                prefName,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            e.printStackTrace()
            try {
                val parentDir = appCtx.filesDir.parentFile
                if (parentDir != null) {
                    val sharedPrefsFile = java.io.File(parentDir, "shared_prefs/$prefName.xml")
                    if (sharedPrefsFile.exists()) {
                        sharedPrefsFile.delete()
                    }
                }
                EncryptedSharedPreferences.create(
                    appCtx,
                    prefName,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
            } catch (retryException: Exception) {
                retryException.printStackTrace()
                appCtx.getSharedPreferences(prefName, Context.MODE_PRIVATE)
            }
        }
    }
}
