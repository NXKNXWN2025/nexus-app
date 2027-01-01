package com.example.util

import android.content.Context
import com.google.android.play.core.integrity.IntegrityManagerFactory

/**
 * Play Integrity — verificación de dispositivo.
 * La validación del token debe hacerse en servidor; aquí solo comprobamos disponibilidad.
 */
object PlayIntegrityHelper {

    fun isIntegrityApiAvailable(context: Context): Boolean {
        return try {
            IntegrityManagerFactory.create(context)
            true
        } catch (_: Exception) {
            false
        }
    }
}
