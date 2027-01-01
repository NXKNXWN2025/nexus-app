package com.example.util

object AppLifecycleTracker {
    var isAppInForeground: Boolean = false
        private set

    fun setForeground(inForeground: Boolean) {
        isAppInForeground = inForeground
    }
}
