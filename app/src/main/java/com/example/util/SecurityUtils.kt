package com.example.util

import android.content.Context
import android.os.Build
import android.os.Debug
import java.io.File

object SecurityUtils {

    /**
     * Detects if the device is rooted by checking for common su binaries and paths.
     */
    fun isDeviceRooted(): Boolean {
        val paths = arrayOf(
            "/system/app/Superuser.apk",
            "/sbin/su",
            "/system/bin/su",
            "/system/xbin/su",
            "/data/local/xbin/su",
            "/data/local/bin/su",
            "/system/sd/xbin/su",
            "/system/bin/failsafe/su",
            "/data/local/su",
            "/su/bin/su"
        )
        for (path in paths) {
            if (File(path).exists()) return true
        }
        
        // Check for test-keys (common in custom/rooted ROMs)
        val buildTags = Build.TAGS
        if (buildTags != null && buildTags.contains("test-keys")) return true
        
        return false
    }

    /**
     * Detects if the app is running on an emulator.
     */
    fun isRunningOnEmulator(): Boolean {
        return (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic"))
                || Build.FINGERPRINT.startsWith("generic")
                || Build.FINGERPRINT.startsWith("unknown")
                || Build.HARDWARE.contains("goldfish")
                || Build.HARDWARE.contains("ranchu")
                || Build.MODEL.contains("google_sdk")
                || Build.MODEL.contains("Emulator")
                || Build.MODEL.contains("Android SDK built for x86")
                || Build.MANUFACTURER.contains("Genymotion")
                || Build.PRODUCT.contains("sdk_google")
                || Build.PRODUCT.contains("google_sdk")
                || Build.PRODUCT.contains("sdk")
                || Build.PRODUCT.contains("sdk_x86")
                || Build.PRODUCT.contains("vbox86p")
                || Build.PRODUCT.contains("emulator")
                || Build.PRODUCT.contains("simulator")
    }

    /**
     * Detects if a debugger is currently attached to the app.
     */
    fun isDebuggerAttached(): Boolean {
        return Debug.isDebuggerConnected()
    }
    
    /**
     * Comprehensive security health check.
     * Emulated environments (Android Emulator / testing devices) are allowed to pass.
     */
    fun isEnvironmentSecure(): Boolean {
        if (isRunningOnEmulator()) return true
        return !isDeviceRooted() && !isDebuggerAttached()
    }
}
