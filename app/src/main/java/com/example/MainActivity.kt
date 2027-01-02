package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.ui.theme.NexusTheme
import com.example.ui.theme.BgPrimary
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import com.example.workers.ProactiveIntelligenceWorker

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.util.AppLifecycleTracker
import com.example.util.SecurityUtils
import android.content.Context
import android.content.SharedPreferences
import android.view.WindowManager
import android.widget.Toast

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import com.example.ui.screens.LockoutScreen

class MainActivity : AppCompatActivity() {

    private lateinit var settingsPrefs: SharedPreferences
    private val securityPreferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        if (key == "high_security_mode_enabled") {
            applySecuritySettings(prefs.getBoolean(key, false))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.example.utils.CrashReporter.install(this)
        handleGoogleAuthIntent(intent)

        settingsPrefs = getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
        settingsPrefs.registerOnSharedPreferenceChangeListener(securityPreferenceListener)
        
        // Apply initial security settings
        val isHighSecurity = settingsPrefs.getBoolean("high_security_mode_enabled", false)
        applySecuritySettings(isHighSecurity)
        com.example.util.NexusSoundEngine.playAppOpen(this)
        
        // Track lifecycle to know if app is in foreground
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                AppLifecycleTracker.setForeground(true)
            }
            override fun onStop(owner: LifecycleOwner) {
                AppLifecycleTracker.setForeground(false)
            }
        })

        // Run non-UI initializations in background
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                // Silent warm-up ping so the cloud backend is already hot before the first photo/audio
                try {
                    val req = okhttp3.Request.Builder()
                        .url("https://nexus-backend-b0vm.onrender.com/health")
                        .get()
                        .build()
                    com.example.util.NexusHttpClient.shared.newCall(req).execute().close()
                } catch (_: Exception) {}

                // Track launch event (for installation statistics telemetry)
                com.example.utils.TelemetryLogger.incrementLaunchCount(this@MainActivity)
                com.example.utils.CrashReporter.uploadPendingCrashAsync(this@MainActivity)
                com.example.utils.CrashReporter.pollAccountNotifications(this@MainActivity)
                
                // Schedule Smart 4-Hour Reminders & Automated Wellness/Backup Workers
                val smart4hEnabled = settingsPrefs.getBoolean(
                    ProactiveIntelligenceWorker.PREF_SMART_4H_KEY,
                    true
                )
                if (smart4hEnabled) {
                    ProactiveIntelligenceWorker.scheduleEvery4Hours(this@MainActivity)
                }
                com.example.workers.NexusAutomationScheduler.ensureScheduled(this@MainActivity)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        
        val subscriptionManager = com.example.billing.SubscriptionManager(this)
        
        // Auto-sync subscription status silently in background
        lifecycleScope.launch {
            try {
                subscriptionManager.syncWithSupabase()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        enableEdgeToEdge()
        setContent {
            NexusTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = BgPrimary
                ) {
                    var isLockoutActive by rememberSaveable { mutableStateOf(!SecurityUtils.isEnvironmentSecure()) }
                    
                    if (isLockoutActive) {
                        LockoutScreen(
                            onBypass = {
                                isLockoutActive = false
                            }
                        )
                    } else {
                        NexusApp(subscriptionManager = subscriptionManager)
                    }
                }
            }
        }
    }

    private fun applySecuritySettings(enabled: Boolean) {
        // Screenshots are allowed as per user request ("BUENOS LAS PERSONAS SI PUEDEN HACER CAPTURAS DE PANTALLA SI QUIEREN")
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)

        if (enabled) {
            // Perform environmental audit
            lifecycleScope.launch(kotlinx.coroutines.Dispatchers.Main) {
                if (!SecurityUtils.isEnvironmentSecure()) {
                    val reason = buildString {
                        if (SecurityUtils.isDeviceRooted()) append("Root detectado. ")
                        if (SecurityUtils.isRunningOnEmulator()) append("Entorno Emulado detectado. ")
                        if (SecurityUtils.isDebuggerAttached()) append("Debugger detectado. ")
                    }
                    Toast.makeText(this@MainActivity, "NEXUS: Entorno inseguro detectado ($reason). Modo Sigilo Forzado.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleGoogleAuthIntent(intent)
    }

    private fun handleGoogleAuthIntent(intent: android.content.Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "nexusstudios" && data.host == "auth-callback") {
            val res = com.example.auth.AuthManager(this).applyGoogleCallbackUri(data)
            if (res.success) {
                Toast.makeText(this, res.message, Toast.LENGTH_SHORT).show()
            } else if (res.message.isNotBlank()) {
                Toast.makeText(this, res.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        settingsPrefs.unregisterOnSharedPreferenceChangeListener(securityPreferenceListener)
    }
}
