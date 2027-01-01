package com.example

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.auth.AuthManager
import com.example.billing.SubscriptionManager
import com.example.ui.i18n.ProvideNexusStrings
import com.example.ui.screens.AdminPaymentsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MainScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PaymentHistoryScreen
import com.example.ui.screens.SecurityScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.SubscriptionScreen

@Composable
fun NexusApp(subscriptionManager: SubscriptionManager) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val prefs = remember { context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE) }
    val authManager = remember { AuthManager(context) }

    var appLanguage by remember { mutableStateOf(prefs.getString("app_language", "es") ?: "es") }

    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { shared, key ->
            if (key == "app_language") {
                appLanguage = shared.getString("app_language", "es") ?: "es"
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    fun nextRouteAfterUnlock(): String {
        val onboardingDone = prefs.getBoolean("onboarding_done_v3", false)
        val authDone = authManager.isLoggedIn() || authManager.hasCompletedAuthChoice()
        return when {
            !onboardingDone -> "onboarding"
            !authDone -> "auth"
            else -> "main"
        }
    }

    ProvideNexusStrings(languageCode = appLanguage) {
        NavHost(navController = navController, startDestination = "splash") {
            composable("splash") {
                SplashScreen(
                    onSplashComplete = {
                        navController.navigate("security") {
                            popUpTo("splash") { inclusive = true }
                        }
                    }
                )
            }

            composable("security") {
                SecurityScreen(
                    onUnlock = {
                        val next = nextRouteAfterUnlock()
                        navController.navigate(next) {
                            popUpTo("security") { inclusive = true }
                        }
                    }
                )
            }

            composable("onboarding") {
                OnboardingScreen(
                    onFinish = { openPlans ->
                        val next = if (openPlans) {
                            "subscription"
                        } else if (authManager.isLoggedIn() || authManager.hasCompletedAuthChoice()) {
                            "main"
                        } else {
                            "auth"
                        }
                        navController.navigate(next) {
                            popUpTo("onboarding") { inclusive = true }
                        }
                    }
                )
            }

            composable("auth") {
                AuthScreen(
                    subscriptionManager = subscriptionManager,
                    onAuthSuccess = {
                        navController.navigate("main") {
                            popUpTo("auth") { inclusive = true }
                        }
                    },
                    onContinueGuest = {
                        navController.navigate("main") {
                            popUpTo("auth") { inclusive = true }
                        }
                    }
                )
            }

            composable("main") {
                MainScreen(
                    subscriptionManager = subscriptionManager,
                    onLock = {
                        navController.navigate("security") {
                            popUpTo("main") { inclusive = true }
                        }
                    },
                    onNavigateToSubscription = {
                        navController.navigate("subscription")
                    },
                    onNavigateToAdmin = {
                        navController.navigate("admin_payments")
                    },
                    onNavigateToAuth = {
                        navController.navigate("auth")
                    }
                )
            }

            composable("subscription") {
                SubscriptionScreen(
                    onBack = { navController.popBackStack() },
                    onManageSubscription = { navController.navigate("payment_history") },
                    subscriptionManager = subscriptionManager,
                    onNavigateToHistory = { navController.navigate("payment_history") }
                )
            }

            composable("admin_payments") {
                AdminPaymentsScreen(
                    subscriptionManager = subscriptionManager,
                    onBack = { navController.popBackStack() }
                )
            }

            composable("payment_history") {
                PaymentHistoryScreen(
                    subscriptionManager = subscriptionManager,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
