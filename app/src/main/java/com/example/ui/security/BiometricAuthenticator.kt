package com.example.ui.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class BiometricAuthenticator(private val context: Context) {

    private fun findFragmentActivity(ctx: Context): FragmentActivity? {
        var currentCtx = ctx
        while (currentCtx is android.content.ContextWrapper) {
            if (currentCtx is FragmentActivity) {
                return currentCtx
            }
            currentCtx = currentCtx.baseContext
        }
        return if (currentCtx is FragmentActivity) currentCtx else null
    }

    private fun getCipher(): Cipher {
        val keyName = "nexus_biometric_key"
        val keyStore = KeyStore.getInstance("AndroidKeyStore")
        keyStore.load(null)

        if (!keyStore.containsAlias(keyName)) {
            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            val keyGenParameterSpec = KeyGenParameterSpec.Builder(
                keyName,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
            .setBlockModes(KeyProperties.BLOCK_MODE_CBC)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_PKCS7)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
            .build()
            keyGenerator.init(keyGenParameterSpec)
            keyGenerator.generateKey()
        }
        val secretKey = keyStore.getKey(keyName, null) as SecretKey
        val cipher = Cipher.getInstance("${KeyProperties.KEY_ALGORITHM_AES}/${KeyProperties.BLOCK_MODE_CBC}/${KeyProperties.ENCRYPTION_PADDING_PKCS7}")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        return cipher
    }

    fun authenticate(
        onSuccess: (BiometricPrompt.CryptoObject?) -> Unit,
        onError: (Int, CharSequence) -> Unit,
        onFailed: () -> Unit,
        onNotAvailable: () -> Unit
    ) {
        try {
            val fragmentActivity = findFragmentActivity(context)
            val biometricManager = BiometricManager.from(context)
            val strongAuth = BiometricManager.Authenticators.BIOMETRIC_STRONG
            val weakAuth = BiometricManager.Authenticators.BIOMETRIC_WEAK
            val canStrong = biometricManager.canAuthenticate(strongAuth) == BiometricManager.BIOMETRIC_SUCCESS
            val canWeak = biometricManager.canAuthenticate(weakAuth) == BiometricManager.BIOMETRIC_SUCCESS

            if (fragmentActivity == null || (!canStrong && !canWeak)) {
                onNotAvailable()
                return
            }

            val executor = ContextCompat.getMainExecutor(context)
            val biometricPrompt = BiometricPrompt(
                fragmentActivity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        super.onAuthenticationError(errorCode, errString)
                        onError(errorCode, errString)
                    }

                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        super.onAuthenticationSucceeded(result)
                        onSuccess(result.cryptoObject)
                    }

                    override fun onAuthenticationFailed() {
                        super.onAuthenticationFailed()
                        onFailed()
                    }
                }
            )

            val lang = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
                .getString("app_language", "es") ?: "es"

            val promptBuilder = BiometricPrompt.PromptInfo.Builder()
                .setTitle(com.example.ui.i18n.tr(lang, "Desbloquear Nexus", "Unlock Nexus", "Nexus entsperren", "Déverrouiller Nexus", "Desbloquear Nexus", "Sblocca Nexus"))
                .setSubtitle(com.example.ui.i18n.tr(lang, "Usa tu rostro o huella digital para continuar", "Use Face Unlock or Fingerprint to continue", "Nutze Gesichtserkennung oder Fingerabdruck", "Utilisez la reconnaissance faciale ou l'empreinte", "Use reconhecimento facial ou impressão digital", "Usa riconoscimento facciale o impronta"))
                .setNegativeButtonText(com.example.ui.i18n.tr(lang, "Usar PIN", "Use PIN", "PIN verwenden", "Utiliser le PIN", "Usar PIN", "Usa PIN"))
                .setAllowedAuthenticators(if (canStrong) strongAuth else weakAuth)

            val promptInfo = promptBuilder.build()
            if (canStrong) {
                val cryptoObject = runCatching { BiometricPrompt.CryptoObject(getCipher()) }.getOrNull()
                if (cryptoObject != null) {
                    biometricPrompt.authenticate(promptInfo, cryptoObject)
                } else {
                    biometricPrompt.authenticate(promptInfo)
                }
            } else {
                biometricPrompt.authenticate(promptInfo)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            onNotAvailable()
        }
    }
}
