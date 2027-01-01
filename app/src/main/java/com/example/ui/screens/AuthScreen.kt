package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.auth.AuthManager
import com.example.billing.SubscriptionManager
import com.example.ui.i18n.LocalNexusStrings
import com.example.ui.i18n.tr
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    subscriptionManager: SubscriptionManager,
    onAuthSuccess: () -> Unit,
    onContinueGuest: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authManager = remember { AuthManager(context) }
    val lang = LocalNexusStrings.current.langCode

    var isRegisterMode by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf("personal") }
    var showPassword by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf("") }
    var showResetDialog by remember { mutableStateOf(false) }
    var resetVerified by remember { mutableStateOf(false) }
    var resetPinInput by remember { mutableStateOf("") }
    var resetEmailInput by remember { mutableStateOf("") }
    var resetNewPassInput by remember { mutableStateOf("") }
    var resetError by remember { mutableStateOf("") }
    var isResetting by remember { mutableStateOf(false) }

    val securePinPrefs = remember { com.example.util.SecurePreferencesHelper.getPrefs(context, "NexusCoreSecEncrypted") }
    val savedPinHash = remember { securePinPrefs.getString("pin_hash", "")?.trim().orEmpty() }
    fun hashPinSha256(raw: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        return digest.digest(raw.toByteArray()).joinToString("") { "%02x".format(it) }
    }

    fun launchBiometricForPasswordReset() {
        val activity = context as? androidx.fragment.app.FragmentActivity
        if (activity != null) {
            val biometricManager = androidx.biometric.BiometricManager.from(context)
            val canAuth = biometricManager.canAuthenticate(
                androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            if (canAuth == androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS) {
                val executor = androidx.core.content.ContextCompat.getMainExecutor(context)
                val prompt = androidx.biometric.BiometricPrompt(
                    activity,
                    executor,
                    object : androidx.biometric.BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: androidx.biometric.BiometricPrompt.AuthenticationResult) {
                            resetVerified = true
                            resetError = ""
                        }
                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            resetError = "Puedes usar tu PIN guardado para verificar tu identidad."
                        }
                    }
                )
                val info = androidx.biometric.BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Verificar identidad")
                    .setSubtitle("Confirma con tu huella o bloqueo del dispositivo para cambiar tu contraseña")
                    .setAllowedAuthenticators(
                        androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK or
                            androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                    .build()
                prompt.authenticate(info)
                return
            }
        }
        resetError = "Usa tu PIN guardado para continuar."
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedBorderColor = Color.White,
        unfocusedBorderColor = BorderColor,
        focusedLabelColor = Color.White,
        unfocusedLabelColor = TextSecondary,
        cursorColor = Color.White
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPrimary)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(20.dp))

        Text(
            text = "Nexus",
            color = Color.White,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.8).sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (isRegisterMode) {
                tr(
                    lang,
                    es = "Crea tu cuenta para sincronizar tu perfil y plan",
                    en = "Create your account to sync your profile and plan",
                    de = "Erstelle dein Konto, um Profil und Tarif zu synchronisieren",
                    fr = "Créez votre compte pour synchroniser votre profil et forfait",
                    pt = "Crie sua conta para sincronizar seu perfil e plano",
                    it = "Crea il tuo account per sincronizzare profilo e piano"
                )
            } else {
                tr(
                    lang,
                    es = "Inicia sesión para acceder a tu espacio",
                    en = "Sign in to access your workspace",
                    de = "Melde dich an, um deinen Bereich zu öffnen",
                    fr = "Connectez-vous pour accéder à votre espace",
                    pt = "Entre para acessar seu espaço",
                    it = "Accedi per aprire il tuo spazio"
                )
            },
            color = TextSecondary,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(20.dp))

        // Continuar con Google (OAuth 2.0 oficial vía servidor Nexus)
        Button(
            onClick = {
                try {
                    val uri = android.net.Uri.parse(authManager.googleOAuthStartUrl())
                    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, uri)
                    context.startActivity(intent)
                } catch (_: Exception) {
                    errorMessage = "No se pudo abrir el navegador para iniciar con Google."
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
        ) {
            Text(
                text = tr(
                    lang,
                    es = "G   Continuar con Google",
                    en = "G   Continue with Google",
                    de = "G   Mit Google fortfahren",
                    fr = "G   Continuer avec Google",
                    pt = "G   Continuar com o Google",
                    it = "G   Continua con Google"
                ),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.height(14.dp))

        // Selector Iniciar sesión / Crear cuenta
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceCard)
                .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                .padding(4.dp)
        ) {
            listOf(
                false to tr(lang, "Iniciar sesión", "Sign in", "Anmelden", "Connexion", "Entrar", "Accedi"),
                true to tr(lang, "Crear cuenta", "Sign up", "Registrieren", "Créer un compte", "Criar conta", "Registrati")
            ).forEach { (registerTab, label) ->
                val active = isRegisterMode == registerTab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) Color.White else Color.Transparent)
                        .clickable {
                            isRegisterMode = registerTab
                            errorMsg = ""
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (active) Color.Black else TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            if (isRegisterMode) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = "" },
                    label = { Text(tr(lang, "Nombre completo", "Full name", "Vollständiger Name", "Nom complet", "Nome completo", "Nome completo")) },
                    leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null, tint = TextSecondary) },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it; errorMsg = "" },
                label = { Text(tr(lang, "Correo electrónico", "Email address", "E-Mail-Adresse", "Adresse e-mail", "E-mail", "Indirizzo email")) },
                leadingIcon = { Icon(Icons.Outlined.MailOutline, contentDescription = null, tint = TextSecondary) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it; errorMsg = "" },
                label = { Text(tr(lang, "Contraseña", "Password", "Passwort", "Mot de passe", "Senha", "Password")) },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null, tint = TextSecondary) },
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = null,
                            tint = TextSecondary
                        )
                    }
                },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (!isRegisterMode) {
                TextButton(
                    onClick = {
                        resetEmailInput = email
                        resetPinInput = ""
                        resetNewPassInput = ""
                        resetError = ""
                        resetVerified = false
                        showResetDialog = true
                        launchBiometricForPasswordReset()
                    },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(
                        text = tr(lang, "¿Olvidaste tu contraseña? Cambiar con Huella o PIN", "Forgot password? Reset with Biometrics or PIN"),
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            if (isRegisterMode) {
                Text(
                    text = tr(lang, "Tipo de espacio inicial", "Initial workspace", "Startbereich", "Espace initial", "Espaço inicial", "Spazio iniziale"),
                    color = TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        "personal" to tr(lang, "Personal", "Personal", "Persönlich", "Personnel", "Pessoal", "Personale"),
                        "professional" to tr(lang, "Profesional", "Professional", "Professionell", "Professionnel", "Profissional", "Professionale")
                    ).forEach { (roleKey, roleLabel) ->
                        val active = selectedRole == roleKey
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) SurfaceElevated else SurfaceCard)
                                .border(1.dp, if (active) Color.White else BorderColor, RoundedCornerShape(10.dp))
                                .clickable { selectedRole = roleKey }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = roleLabel,
                                color = if (active) Color.White else TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            if (errorMsg.isNotBlank()) {
                Text(
                    text = errorMsg,
                    color = ErrorColor,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            Spacer(Modifier.height(6.dp))

            Button(
                onClick = {
                    if (isLoading) return@Button
                    errorMsg = ""
                    isLoading = true
                    scope.launch {
                        val res = if (isRegisterMode) {
                            authManager.register(name, email, password, selectedRole)
                        } else {
                            authManager.login(email, password)
                        }
                        isLoading = false
                        if (res.success) {
                            if (res.isPremium) {
                                subscriptionManager.syncWithSupabase()
                            }
                            Toast.makeText(
                                context,
                                tr(lang, "Bienvenido, ${res.name}", "Welcome, ${res.name}", "Willkommen, ${res.name}", "Bienvenue, ${res.name}", "Bem-vindo, ${res.name}", "Benvenuto, ${res.name}"),
                                Toast.LENGTH_SHORT
                            ).show()
                            onAuthSuccess()
                        } else {
                            errorMsg = res.message
                        }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.Black, strokeWidth = 2.dp)
                } else {
                    Text(
                        text = if (isRegisterMode) {
                            tr(lang, "Crear cuenta", "Create account", "Konto erstellen", "Créer un compte", "Criar conta", "Crea account")
                        } else {
                            tr(lang, "Iniciar sesión", "Sign in", "Anmelden", "Se connecter", "Entrar", "Accedi")
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            TextButton(
                onClick = {
                    authManager.continueAsGuest()
                    onContinueGuest()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = tr(
                        lang,
                        es = "Continuar sin cuenta (modo local)",
                        en = "Continue without an account (local mode)",
                        de = "Ohne Konto fortfahren (lokaler Modus)",
                        fr = "Continuer sans compte (mode local)",
                        pt = "Continuar sem conta (modo local)",
                        it = "Continua senza account (modalità locale)"
                    ),
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { if (!isResetting) showResetDialog = false },
            containerColor = SurfaceCard,
            shape = RoundedCornerShape(18.dp),
            title = {
                Text(
                    text = if (resetVerified) "Nueva contraseña" else "Verifica tu identidad",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!resetVerified) {
                        Text(
                            text = "Confirma con tu huella dactilar o escribe el PIN de seguridad que guardaste en Nexus.",
                            color = TextSecondary,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                        Button(
                            onClick = { launchBiometricForPasswordReset() },
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                        ) {
                            Text(tr(lang, "Verificar con Huella / Dispositivo", "Verify with Biometrics / Device", "Mit Biometrie / Gerät prüfen", "Vérifier par biométrie / appareil", "Verificar com Biometria / Dispositivo", "Verifica con Biometria / Dispositivo"), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        if (savedPinHash.isNotBlank()) {
                            OutlinedTextField(
                                value = resetPinInput,
                                onValueChange = { resetPinInput = it.filter { ch -> ch.isDigit() }.take(8); resetError = "" },
                                label = { Text(tr(lang, "O ingresa tu PIN guardado", "Or enter your saved PIN", "Oder gespeicherte PIN eingeben", "Ou entrez votre code PIN", "Ou digite seu PIN salvo", "Oppure inserisci il PIN salvato")) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Text(
                            text = tr(lang, "Identidad verificada. Ingresa tu correo y la nueva contraseña (mínimo 6 caracteres).", "Identity verified. Enter your email and new password (min. 6 characters).", "Identität bestätigt. E-Mail und neues Passwort eingeben (min. 6 Zeichen).", "Identité vérifiée. Entrez votre e-mail et le nouveau mot de passe (min. 6 car.).", "Identidade verificada. Digite seu e-mail e nova senha (mín. 6 caracteres).", "Identità verificata. Inserisci e-mail e nuova password (min. 6 car.)."),
                            color = TextSecondary,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                        OutlinedTextField(
                            value = resetEmailInput,
                            onValueChange = { resetEmailInput = it; resetError = "" },
                            label = { Text(tr(lang, "Correo electrónico", "Email", "E-Mail", "E-mail", "E-mail", "E-mail")) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = resetNewPassInput,
                            onValueChange = { resetNewPassInput = it; resetError = "" },
                            label = { Text(tr(lang, "Nueva contraseña", "New password", "Neues Passwort", "Nouveau mot de passe", "Nova senha", "Nuova password")) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (resetError.isNotBlank()) {
                        Text(resetError, color = ErrorColor, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                if (!resetVerified) {
                    if (savedPinHash.isNotBlank()) {
                        Button(
                            onClick = {
                                if (hashPinSha256(resetPinInput) == savedPinHash) {
                                    resetVerified = true
                                    resetError = ""
                                } else {
                                    resetError = tr(lang, "PIN incorrecto", "Incorrect PIN", "Falsche PIN", "PIN incorrect", "PIN incorreto", "PIN errato")
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                        ) { Text(tr(lang, "Verificar PIN", "Verify PIN", "PIN prüfen", "Vérifier le PIN", "Verificar PIN", "Verifica PIN"), fontWeight = FontWeight.Bold) }
                    }
                } else {
                    Button(
                        onClick = {
                            if (isResetting) return@Button
                            isResetting = true
                            resetError = ""
                            scope.launch {
                                val res = authManager.resetPassword(resetEmailInput, resetNewPassInput)
                                isResetting = false
                                if (res.success) {
                                    showResetDialog = false
                                    Toast.makeText(context, tr(lang, "Contraseña actualizada con éxito", "Password updated successfully", "Passwort erfolgreich aktualisiert", "Mot de passe mis à jour", "Senha atualizada com sucesso", "Password aggiornata"), Toast.LENGTH_LONG).show()
                                    onAuthSuccess()
                                } else {
                                    resetError = res.message
                                }
                            }
                        },
                        enabled = !isResetting,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                    ) { Text(if (isResetting) tr(lang, "Guardando...", "Saving...", "Speichern...", "Enregistrement...", "Salvando...", "Salvataggio...") else tr(lang, "Guardar contraseña", "Save password", "Passwort speichern", "Enregistrer", "Salvar senha", "Salva password"), fontWeight = FontWeight.Bold) }
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text(tr(lang, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), color = TextSecondary) }
            }
        )
    }
}
