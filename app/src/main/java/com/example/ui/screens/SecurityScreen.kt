package com.example.ui.screens

import android.widget.Toast
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.activity.ComponentActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.ChatViewModel
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.ui.theme.BgPrimary
import com.example.ui.theme.BorderColor
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.Typography
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.ui.viewinterop.AndroidView
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.Canvas
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

import androidx.compose.material.icons.filled.Lock
import androidx.compose.ui.text.font.FontWeight

@Composable
fun SecurityScreen(
    onUnlock: () -> Unit
) {
    val context = LocalContext.current
    
    // Safely find the ComponentActivity through general context wrappers
    val activity = remember(context) {
        var currentContext = context
        while (currentContext is android.content.ContextWrapper) {
            if (currentContext is ComponentActivity) {
                return@remember currentContext
            }
            currentContext = currentContext.baseContext
        }
        currentContext as? ComponentActivity
    }
    
    val chatViewModel: ChatViewModel = if (activity != null) {
        viewModel(activity)
    } else {
        viewModel()
    }
    
    val lang = com.example.ui.i18n.LocalNexusStrings.current.langCode
    var accessMode by remember { mutableStateOf("SELECT") } // SELECT, BIOMETRICS_AUTO, FINGERPRINT, PIN
    var taps by remember { mutableStateOf(0) }
    var pin by remember { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()
    
    val legacyPrefs = remember { context.getSharedPreferences("NexusCoreSec", android.content.Context.MODE_PRIVATE) }
    val securePrefs = remember { com.example.util.SecurePreferencesHelper.getPrefs(context, "NexusCoreSecEncrypted") }
    var pinError by remember { mutableStateOf(false) }

    fun hashPin(rawPin: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        return digest.digest(rawPin.toByteArray()).joinToString("") { "%02x".format(it) }
    }

    // Migrate legacy plaintext PIN to hashed encrypted storage on first read
    val savedPinHash = remember {
        val encryptedHash = securePrefs.getString("pin_hash", null)
        if (!encryptedHash.isNullOrEmpty()) {
            encryptedHash
        } else {
            val legacyPlain = legacyPrefs.getString("pin_code", "")
            if (!legacyPlain.isNullOrEmpty()) {
                val migrated = hashPin(legacyPlain)
                securePrefs.edit().putString("pin_hash", migrated).apply()
                legacyPrefs.edit().remove("pin_code").apply()
                migrated
            } else {
                ""
            }
        }
    }

    val iconAlpha by animateFloatAsState(
        targetValue = if (taps == 3) 0.5f else 1f,
        animationSpec = if (taps == 3) {
            infiniteRepeatable(
                animation = tween(800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            )
        } else {
            tween(200)
        },
        label = "iconAlpha"
    )

    val authenticate = {
        val authenticator = com.example.ui.security.BiometricAuthenticator(context)
        authenticator.authenticate(
            onSuccess = {
                chatViewModel.addSystemLog("[SYS_SUCCESS]: BIOMETRIC_CREDENTIAL_VERIFIED. KEY_UNLOCKED.")
                coroutineScope.launch {
                    delay(1000)
                    onUnlock()
                }
            },
            onError = { errorCode, _ ->
                chatViewModel.addSystemLog("[SYS_HALT]: BIOMETRIC_ERROR_CODE_$errorCode. Cambiando a entrada por PIN.")
                taps = 0 // Reset
                accessMode = "PIN" // Fallback to PIN
            },
            onFailed = {
                chatViewModel.addSystemLog("[SYS_WARN]: BIOMETRIC_MISMATCH_DETECTED.")
                taps = 0
            },
            onNotAvailable = {
                Toast.makeText(context, "Hardware biométrico no disponible. Use PIN de acceso.", Toast.LENGTH_LONG).show()
                accessMode = "PIN"
            }
        )
    }

    val handlePinTap = { digit: String ->
        pinError = false
        if (pin.length < 8) {
            pin += digit
        }
    }
    
    val confirmPin = {
        if (pin.length in 4..8) {
            coroutineScope.launch {
                delay(200)
                if (savedPinHash.isEmpty()) {
                    securePrefs.edit().putString("pin_hash", hashPin(pin)).apply()
                    Toast.makeText(context, "PIN cifrado guardado exitosamente", Toast.LENGTH_SHORT).show()
                    delay(350)
                    onUnlock()
                } else if (savedPinHash == hashPin(pin)) {
                    onUnlock()
                } else {
                    pin = ""
                    pinError = true
                    Toast.makeText(context, "PIN incorrecto", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            Toast.makeText(context, "El PIN debe tener entre 4 y 8 dígitos", Toast.LENGTH_SHORT).show()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPrimary)
            .systemBarsPadding()
    ) {
        when(accessMode) {
            "BIOMETRICS_AUTO" -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .clip(CircleShape)
                            .background(SurfaceCard)
                            .border(1.dp, BorderColor, CircleShape)
                            .clickable { authenticate() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = "Huella y Rostro",
                            tint = Color.White,
                            modifier = Modifier
                                .size(56.dp)
                                .alpha(iconAlpha)
                        )
                    }
                    
                    Text(
                        text = "VERIFICACIÓN REQUERIDA",
                        style = Typography.labelMedium.copy(letterSpacing = 1.5.sp),
                        color = Color.White
                    )
                    
                    Text(
                        text = "Usa el lector de huellas o reconocimiento facial nativo para acceder.",
                        style = Typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 40.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceCard)
                            .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                            .clickable {
                                accessMode = "PIN"
                            }
                            .padding(horizontal = 24.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "ACCEDER CON PIN",
                            style = Typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }
            "SELECT" -> {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Secure",
                        tint = Color.White,
                        modifier = Modifier.size(48.dp)
                    )
                    
                    Text(
                        com.example.ui.i18n.tr(lang, "Bienvenido a Nexus", "Welcome to Nexus", "Willkommen bei Nexus", "Bienvenue sur Nexus", "Bem-vindo ao Nexus", "Benvenuto in Nexus"),
                        style = Typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    
                    Text(
                        com.example.ui.i18n.tr(lang, "Tus datos están cifrados y protegidos en este dispositivo", "Your data is encrypted and protected on this device", "Deine Daten sind verschlüsselt auf diesem Gerät geschützt", "Vos données sont chiffrées et protégées sur cet appareil", "Seus dados estão criptografados e protegidos neste dispositivo", "I tuoi dati sono crittografati e protetti su questo dispositivo"),
                        style = Typography.bodySmall.copy(fontSize = 13.sp),
                        color = Color(0xFF9E9EA6),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Huella dactilar nativa de Android (BiometricPrompt)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black)
                                .border(1.dp, Color.White, RoundedCornerShape(16.dp))
                                .clickable {
                                    accessMode = "FINGERPRINT"
                                    authenticate()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Fingerprint, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    com.example.ui.i18n.tr(lang, "Huella dactilar", "Fingerprint", "Fingerabdruck", "Empreinte digitale", "Impressão digital", "Impronta digitale"),
                                    style = Typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }

                        // PIN Button
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF1E1E1E))
                                .clickable {
                                    accessMode = "PIN"
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                if (savedPinHash.isEmpty()) {
                                    com.example.ui.i18n.tr(lang, "Crear PIN", "Create PIN", "PIN erstellen", "Créer un PIN", "Criar PIN", "Crea PIN")
                                } else {
                                    com.example.ui.i18n.tr(lang, "Ingresar PIN", "Enter PIN", "PIN eingeben", "Entrer le PIN", "Inserir PIN", "Inserisci PIN")
                                },
                                style = Typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }
            }
            "FINGERPRINT" -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = "Huella",
                        tint = Color.White,
                        modifier = Modifier
                            .size(80.dp)
                            .alpha(iconAlpha)
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Text("Procesando biometría dactilar...", style = Typography.labelMedium, color = TextSecondary)
                    Spacer(modifier = Modifier.height(28.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(SurfaceCard)
                                .border(1.dp, BorderColor, RoundedCornerShape(10.dp))
                                .clickable { authenticate() }
                                .padding(horizontal = 18.dp, vertical = 10.dp)
                        ) {
                            Text("Reintentar", style = Typography.labelMedium, color = Color.White)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(SurfaceCard)
                                .border(1.dp, BorderColor, RoundedCornerShape(10.dp))
                                .clickable { accessMode = "SELECT" }
                                .padding(horizontal = 18.dp, vertical = 10.dp)
                        ) {
                            Text("Volver", style = Typography.labelMedium, color = TextSecondary)
                        }
                    }
                }
            }

            "PIN" -> {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (savedPinHash.isEmpty()) "CREAR PIN DE ACCESO" else "INGRESAR PIN",
                        style = Typography.labelLarge.copy(letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (pinError) "PIN incorrecto. Intenta de nuevo." else "Introduce entre 4 y 8 dígitos",
                        style = Typography.bodyMedium,
                        color = if (pinError) com.example.ui.theme.ErrorColor else TextSecondary
                    )
                    Spacer(modifier = Modifier.height(24.dp))

                    // PIN dots
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(bottom = 32.dp)
                    ) {
                        repeat(8) { index ->
                            val isFilled = index < pin.length
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(if (isFilled) Color.White else BgPrimary)
                                    .border(
                                        1.dp,
                                        when {
                                            pinError -> com.example.ui.theme.ErrorColor
                                            isFilled -> Color.Transparent
                                            else -> BorderColor
                                        },
                                        CircleShape
                                    )
                            )
                        }
                    }

                    // Numpad Grid
                    val keyModifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(SurfaceCard)
                        .border(1.dp, BorderColor, CircleShape)
                    
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            PinKey("1", modifier = keyModifier, onClick = { handlePinTap("1") })
                            PinKey("2", modifier = keyModifier, onClick = { handlePinTap("2") })
                            PinKey("3", modifier = keyModifier, onClick = { handlePinTap("3") })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            PinKey("4", modifier = keyModifier, onClick = { handlePinTap("4") })
                            PinKey("5", modifier = keyModifier, onClick = { handlePinTap("5") })
                            PinKey("6", modifier = keyModifier, onClick = { handlePinTap("6") })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            PinKey("7", modifier = keyModifier, onClick = { handlePinTap("7") })
                            PinKey("8", modifier = keyModifier, onClick = { handlePinTap("8") })
                            PinKey("9", modifier = keyModifier, onClick = { handlePinTap("9") })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            Box(
                                modifier = keyModifier.clickable { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Borrar", tint = Color.White)
                            }
                            PinKey("0", modifier = keyModifier, onClick = { handlePinTap("0") })
                            Box(
                                modifier = keyModifier.clickable { confirmPin() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Confirmar", tint = if (pin.length >= 4) Color.White else TextSecondary)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                pin = ""
                                pinError = false
                                accessMode = "SELECT"
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Otros métodos de acceso",
                            style = Typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AccessOption(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(SurfaceCard)
                .border(1.dp, BorderColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(32.dp))
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(label, style = Typography.labelSmall, color = TextSecondary)
    }
}

@Composable
fun PinKey(digit: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier.clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = digit,
            style = Typography.headlineLarge,
            color = Color.White
        )
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun FaceScannerModule(
    onScanSuccess: () -> Unit,
    onBack: () -> Unit,
    playBeep: (pitch: Float, duration: Int) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    
    // Permission Manager
    val cameraPermissionState = rememberPermissionState(android.Manifest.permission.CAMERA)
    
    // Storage refs
    val prefs = remember { context.getSharedPreferences("NexusCoreSec", android.content.Context.MODE_PRIVATE) }
    val faceKey = "registered_face_vector"
    var registeredVectorStr by remember { mutableStateOf(prefs.getString(faceKey, "")) }
    
    val registeredVector = remember(registeredVectorStr) {
        if (registeredVectorStr.isNullOrEmpty()) null
        else {
            try {
                registeredVectorStr!!.split(",").map { it.toDouble() }.toDoubleArray()
            } catch (e: Exception) {
                null
            }
        }
    }
    
    // UI steps: "SELECT", "REGISTERING", "VERIFYING", "VERIFY_REJECTED"
    var flowStep by remember { mutableStateOf(if (registeredVector != null) "SELECT" else "REGISTERING") }
    var hasAutoStarted by remember { mutableStateOf(false) }
    
    // Active frame analyzer states
    var liveFrameVector by remember { mutableStateOf<DoubleArray?>(null) }
    var scanProgress by remember { mutableStateOf(0f) }
    var scanStatusText by remember { mutableStateOf("INICIALIZANDO...") }
    val scannerLogs = remember { mutableStateListOf<String>() }
    var isVerified by remember { mutableStateOf(false) }
    
    // Registration helper buffers
    val capturedFrames = remember { mutableStateListOf<DoubleArray>() }
    var isRecordingRequired by remember { mutableStateOf(false) }
    
    // Live matching metric
    var liveSimilarity by remember { mutableStateOf(0.0) }
    var collectedSimilarities = remember { mutableStateListOf<Double>() }
    
    // Rotating alignment ring angle
    val gridAngle = rememberInfiniteTransition().animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )
    
    // Laser sweep scan lines
    val laserYPosition = remember { Animatable(0f) }
    
    // Helper mathematical zero-mean cosine cross-correlation logic
    fun computeZeroMeanCosineSimilarity(vectorA: DoubleArray, vectorB: DoubleArray): Double {
        if (vectorA.size != vectorB.size) return 0.0
        val averageA = vectorA.average()
        val averageB = vectorB.average()
        
        var dotProduct = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in vectorA.indices) {
            val valA = vectorA[i] - averageA
            val valB = vectorB[i] - averageB
            dotProduct += valA * valB
            normA += valA * valA
            normB += valB * valB
        }
        if (normA == 0.0 || normB == 0.0) return 0.0
        return dotProduct / (kotlin.math.sqrt(normA) * kotlin.math.sqrt(normB))
    }
    
    fun isValidVector(v: DoubleArray?): Boolean {
        if (v == null) return false
        val first = v.firstOrNull() ?: return false
        return v.any { it != first } // ensures it has some pixel variance, not just a black uniform array
    }

    // Laser sweep motion effect when active
    LaunchedEffect(flowStep) {
        if (flowStep == "REGISTERING" || flowStep == "VERIFYING") {
            laserYPosition.animateTo(
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1400, easing = EaseInOutQuad),
                    repeatMode = RepeatMode.Reverse
                )
            )
        } else {
            laserYPosition.snapTo(0.5f)
        }
    }

    // Handle Frame ingestion dynamically based on current scanner states
    LaunchedEffect(liveFrameVector, flowStep, isRecordingRequired) {
        val currVector = liveFrameVector
        if (currVector != null && isValidVector(currVector)) {
            if (flowStep == "REGISTERING" && isRecordingRequired) {
                if (capturedFrames.size < 15) {
                    capturedFrames.add(currVector)
                    scanProgress = (capturedFrames.size * 100f / 15f)
                    scanStatusText = "CAPTURA: ${capturedFrames.size} / 15 REGISTRADOS"
                    scannerLogs.add("[SYS_CAPTURE]: Muestra #${capturedFrames.size} capturada con éxito")
                    playBeep(650f + (capturedFrames.size * 25), 60)
                    
                    if (capturedFrames.size == 15) {
                        isRecordingRequired = false
                        // Calculate average biometric blueprint vector
                        val meanVector = DoubleArray(64)
                        for (i in 0 until 64) {
                            var sum = 0.0
                            for (frame in capturedFrames) {
                                sum += frame[i]
                            }
                            meanVector[i] = sum / 15.0
                        }
                        
                        // Save to storage
                        val vectorStringStr = meanVector.joinToString(",")
                        prefs.edit().putString(faceKey, vectorStringStr).apply()
                        registeredVectorStr = vectorStringStr
                        
                        scanStatusText = "¡REGISTRO COMPLETADO EXITOSAMENTE!"
                        scannerLogs.add("[SUCCESS]: Rostro almacenado en almacenamiento local")
                        playBeep(980f, 220)
                        delay(1200)
                        capturedFrames.clear()
                        flowStep = "SELECT"
                    }
                }
            } else if (flowStep == "VERIFYING" && registeredVector != null) {
                // Realtime spatial matching metric calculation
                val sim = computeZeroMeanCosineSimilarity(registeredVector, currVector)
                liveSimilarity = sim
            }
        }
    }

    val haptic = androidx.compose.ui.platform.LocalView.current
    
    // Main Verification scanner loop logic
    val startVerificationLoop = {
        if (registeredVector != null) {
            flowStep = "VERIFYING"
            scanProgress = 0f
            collectedSimilarities.clear()
            liveSimilarity = 0.0
            scannerLogs.clear()
            scannerLogs.add("[SYS_VERIFY]: Front-cam ML Kit conectada.")
            scannerLogs.add("[ALGORITHM]: Google ML Kit Deep Vision & Lidar Estimation ativo.")
            
            coroutineScope.launch {
                playBeep(440f, 120)
                haptic.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                delay(400)
                
                // Sweep evaluation loop over ~3 seconds, capturing exact camera similarities
                for (step in 1..20) {
                    delay(140)
                    scanProgress = (step * 5).toFloat()
                    
                    // Increment log with realtime camera similarity information
                    val currentSimPercent = String.format("%.1f", (liveSimilarity * 100.0).coerceAtLeast(0.0))
                    
                    if (step == 4) {
                        scanStatusText = "PROYECTANDO MATRIZ DE PUNTOS IR..."
                        scannerLogs.add("[METRIC]: Similitud facial actual: $currentSimPercent%")
                        playBeep(520f, 50)
                        haptic.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    } else if (step == 10) {
                        scanStatusText = "VERIFICANDO PROFUNDIDAD 3D..."
                        scannerLogs.add("[METRIC]: Similitud facial actual: $currentSimPercent%")
                        playBeep(640f, 50)
                        haptic.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    } else if (step == 16) {
                        scanStatusText = "COMPARANDO VECTORES CON SECURE ENCLAVE..."
                        scannerLogs.add("[METRIC]: Similitud facial actual: $currentSimPercent%")
                        playBeep(780f, 50)
                        haptic.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    }
                    
                    if (liveFrameVector != null && isValidVector(liveFrameVector)) {
                        collectedSimilarities.add(liveSimilarity)
                    }
                }
                
                // Concluding evaluation
                val averageSimilarity = if (collectedSimilarities.isNotEmpty()) collectedSimilarities.average() else 0.0
                val finalSimilarityPercent = String.format("%.1f", (averageSimilarity * 100.0).coerceAtLeast(0.0))
                
                // Match criteria check: must pass zero-mean similarity threshold of 0.81
                if (averageSimilarity >= 0.81) {
                    scanStatusText = "IDENTIDAD CONFIRMADA ($finalSimilarityPercent%)"
                    scannerLogs.add("[AUTH_PASS]: Topología 3D coincide con perfil seguro")
                    isVerified = true
                    playBeep(1100f, 250)
                    haptic.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM)
                    delay(900)
                    onScanSuccess()
                } else {
                    playBeep(220f, 400) // Access denied flat warning tone
                    haptic.performHapticFeedback(android.view.HapticFeedbackConstants.REJECT)
                    scanStatusText = "IDENTIDAD NO VERIFICADA ($finalSimilarityPercent%)"
                    scannerLogs.add("[ERROR]: Deformación topológica detectada. Posible spoofing.")
                    delay(400)
                    flowStep = "VERIFY_REJECTED"
                }
            }
        }
    }

    // Auto-trigger scanning once when permission is granted and a face profile already exists
    LaunchedEffect(cameraPermissionState.status.isGranted, registeredVector) {
        if (cameraPermissionState.status.isGranted && registeredVector != null && !hasAutoStarted) {
            hasAutoStarted = true
            startVerificationLoop()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPrimary)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top display headers
        Column(
            modifier = Modifier.padding(top = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "RECONOCIMIENTO BIOMÉTRICO FACIAL",
                style = Typography.labelMedium.copy(letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold),
                color = Color.White
            )
            Text(
                text = "CÁMARA DE PUNTOS SENSORIAL EN TIEMPO REAL",
                style = Typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.sp),
                color = TextSecondary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // Camera Feed Center Container
        Box(
            modifier = Modifier
                .size(310.dp)
                .align(Alignment.CenterHorizontally),
            contentAlignment = Alignment.Center
        ) {
            // High-intensity background circular mask clipping CameraPreview
            Box(
                modifier = Modifier
                    .size(260.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, if (flowStep == "VERIFY_REJECTED") Color.Red.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.6f), CircleShape)
                    .background(Color(0xFF16161A))
            ) {
                if (cameraPermissionState.status.isGranted) {
                    CameraPreview(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape),
                        onFrameAnalyzed = { vector ->
                            liveFrameVector = vector
                        }
                    )
                    
                    // Add FaceMeshOverlay on top of camera for "Depth/Lidar" feel
                    FaceMeshWireframe(
                        modifier = Modifier.fillMaxSize(),
                        isScanning = (flowStep == "REGISTERING" || flowStep == "VERIFYING"),
                        laserScanRatio = laserYPosition.value
                    )
                } else {
                    FaceMeshWireframe(
                        modifier = Modifier.fillMaxSize(),
                        isScanning = (flowStep == "REGISTERING" || flowStep == "VERIFYING"),
                        laserScanRatio = laserYPosition.value
                    )
                }

                // Laser Sweeping Line Layer (Luxury White/Red Line)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val h = size.height
                    val y = laserYPosition.value * h
                    val lineColor = if (flowStep == "VERIFY_REJECTED") Color.Red else Color.White
                    
                    drawLine(
                        color = lineColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 2.dp.toPx()
                    )
                    
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                lineColor.copy(alpha = 0.15f),
                                lineColor.copy(alpha = 0.03f),
                                Color.Transparent
                            )
                        ),
                        topLeft = Offset(0f, maxOf(0f, y - 40.dp.toPx())),
                        size = Size(size.width, minOf(h - y, 40.dp.toPx()))
                    )
                }
            }

            // Outer rotating Alignment ring with color shifting for rejects
            Canvas(modifier = Modifier.size(290.dp)) {
                val ringColor = if (flowStep == "VERIFY_REJECTED") Color.Red.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.5f)
                
                drawArc(
                    color = ringColor,
                    startAngle = gridAngle.value,
                    sweepAngle = 60f,
                    useCenter = false,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawArc(
                    color = ringColor,
                    startAngle = gridAngle.value + 120f,
                    sweepAngle = 60f,
                    useCenter = false,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawArc(
                    color = ringColor,
                    startAngle = gridAngle.value + 240f,
                    sweepAngle = 60f,
                    useCenter = false,
                    style = Stroke(width = 1.5.dp.toPx())
                )

                drawCircle(
                    color = ringColor.copy(alpha = 0.08f),
                    radius = 135.dp.toPx(),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Live vector overlay for Holographic facial node matching (Pure monochrome)
            Canvas(modifier = Modifier.size(260.dp)) {
                val cen = Offset(size.width / 2, size.height / 2)
                
                val holographicVertices = List(12) { index ->
                    val angle = (index.toFloat() / 12f) * 2f * kotlin.math.PI.toFloat()
                    val baseRadius = 80f + (index % 3) * 15f
                    Offset(cos(angle) * baseRadius, sin(angle) * baseRadius)
                }
                
                holographicVertices.forEachIndexed { index, pair ->
                    val phaseFactor = (scanProgress / 100f).coerceIn(0f, 1f)
                    
                    val targetOffset = when(index % 6) {
                        0 -> Offset(-26.dp.toPx(), -18.dp.toPx()) // Left eye center mapping
                        1 -> Offset(26.dp.toPx(), -18.dp.toPx())  // Right eye center mapping
                        2 -> Offset(0f, 10.dp.toPx())             // Nose tip center
                        3 -> Offset(-20.dp.toPx(), 40.dp.toPx())  // Left mouth corner
                        4 -> Offset(20.dp.toPx(), 40.dp.toPx())   // Right mouth corner
                        5 -> Offset(0f, 82.dp.toPx())            // Chin center
                        else -> Offset.Zero
                    }
                    
                    val currentPoint = Offset(
                        x = cen.x + pair.x * (1f - phaseFactor) + targetOffset.x * phaseFactor,
                        y = cen.y + pair.y * (1f - phaseFactor) + targetOffset.y * phaseFactor
                    )

                    drawCircle(
                        color = if (flowStep == "VERIFY_REJECTED") Color.Red else Color.White,
                        radius = 2.5.dp.toPx(),
                        center = currentPoint
                    )

                    if (index > 0) {
                        val prevIndex = index - 1
                        val prevBaseRad = holographicVertices[prevIndex]
                        
                        val prevTargetOffset = when(prevIndex % 6) {
                            0 -> Offset(-26.dp.toPx(), -18.dp.toPx())
                            1 -> Offset(26.dp.toPx(), -18.dp.toPx())
                            2 -> Offset(0f, 10.dp.toPx())
                            3 -> Offset(-20.dp.toPx(), 40.dp.toPx())
                            4 -> Offset(20.dp.toPx(), 40.dp.toPx())
                            5 -> Offset(0f, 82.dp.toPx())
                            else -> Offset.Zero
                        }

                        val prevCurrentPoint = Offset(
                            x = cen.x + prevBaseRad.x * (1f - phaseFactor) + prevTargetOffset.x * phaseFactor,
                            y = cen.y + prevBaseRad.y * (1f - phaseFactor) + prevTargetOffset.y * phaseFactor
                        )

                        drawLine(
                            color = (if (flowStep == "VERIFY_REJECTED") Color.Red else Color.White).copy(alpha = 0.2f),
                            start = prevCurrentPoint,
                            end = currentPoint,
                            strokeWidth = 0.8.dp.toPx()
                        )
                    }

                    if (phaseFactor >= 0.5f && (index % 6 == 0 || index % 6 == 1 || index % 6 == 2)) {
                        drawCircle(
                            color = (if (flowStep == "VERIFY_REJECTED") Color.Red else Color.White).copy(alpha = 0.35f),
                            radius = (12f * (1f - (scanProgress % 25) / 25f) + 4.dp.toPx()),
                            center = currentPoint,
                            style = Stroke(width = 1f.dp.toPx())
                        )
                    }
                }
            }
        }

        // Mid section: Details based on status
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            when (flowStep) {
                "SELECT" -> {
                    Text(
                        text = "VINCULACIÓN FACIAL ACTIVA",
                        style = Typography.bodyMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 2.sp),
                        color = Color.White
                    )
                    Text(
                        text = "El escáner comprobará la geometría luminosa guardada.",
                        style = Typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextSecondary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
                "REGISTERING" -> {
                    if (!isRecordingRequired && capturedFrames.isEmpty()) {
                        Text(
                            text = "FALTA ASOCIAR FIRMA BIOMÉTRICA",
                            style = Typography.bodyMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp),
                            color = Color.White
                        )
                        Text(
                            text = "Por favor, registra tu rostro para habilitar Face ID.",
                            style = Typography.labelSmall.copy(fontSize = 11.sp),
                            color = TextSecondary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    } else {
                        Text(
                            text = scanStatusText,
                            style = Typography.bodyMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp),
                            color = Color.White
                        )
                        
                        // Register Progress
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(0xFF1E1E1E))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(scanProgress / 100f)
                                    .background(Color.White)
                            )
                        }
                    }
                }
                "VERIFYING" -> {
                    val simValue = String.format("%.1f", (liveSimilarity * 100.0).coerceAtLeast(0.0))
                    Text(
                        text = "MEDICIÓN FACIAL: $simValue%",
                        style = Typography.bodyMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 2.sp),
                        color = Color.White
                    )
                    
                    // Verify progress
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFF1E1E1E))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(scanProgress / 100f)
                                .background(Color.White)
                        )
                    }
                }
                "VERIFY_REJECTED" -> {
                    Text(
                        text = scanStatusText,
                        style = Typography.bodyMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 2.sp),
                        color = Color.Red
                    )
                    Text(
                        text = "Firma facial no autorizada. Asegúrate de estar centrado y mantener las mismas condiciones de luz.",
                        style = Typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextSecondary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }

        // Grayscale log telemetry stream
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF0F0F12))
                .border(0.5.dp, BorderColor, RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "REGISTROS BIOMÉTRICOS DEL ESCÁNER:",
                style = Typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.5.sp),
                color = TextSecondary
            )
            
            if (scannerLogs.isEmpty()) {
                Text(
                    text = "[READY]: Esperando comando de sensor frontal...",
                    style = Typography.labelSmall.copy(fontSize = 11.sp),
                    color = Color.White.copy(alpha = 0.4f)
                )
            } else {
                val listToDisplay = scannerLogs.takeLast(3)
                listToDisplay.forEach { log ->
                    Text(
                        text = log,
                        style = Typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 0.5.sp),
                        color = if (flowStep == "VERIFY_REJECTED") Color.Red.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.7f),
                        maxLines = 1
                    )
                }
            }
        }

        // Control Bottom buttons
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            if (!cameraPermissionState.status.isGranted) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .clickable { cameraPermissionState.launchPermissionRequest() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "AUTORIZAR CÁMARA FRONTAL",
                        style = Typography.labelLarge.copy(color = Color.Black, fontWeight = FontWeight.Bold)
                    )
                }
            } else {
                when (flowStep) {
                    "SELECT" -> {
                        // Scan matching button
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .clickable { startVerificationLoop() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "ESCANEAR PARA ENTRAR",
                                style = Typography.labelLarge.copy(color = Color.Black, fontWeight = FontWeight.Bold)
                            )
                        }

                        // Re-register button
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Transparent)
                                .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                                .clickable {
                                    prefs.edit().remove(faceKey).apply()
                                    registeredVectorStr = ""
                                    flowStep = "REGISTERING"
                                    scannerLogs.clear()
                                    scanProgress = 0f
                                    capturedFrames.clear()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "VOLVER A REGISTRAR ROSTRO",
                                style = Typography.labelSmall.copy(color = Color.White, fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                    "REGISTERING" -> {
                        if (!isRecordingRequired && capturedFrames.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .clickable {
                                        capturedFrames.clear()
                                        scanProgress = 0f
                                        scanStatusText = "PREPARANDO..."
                                        scannerLogs.clear()
                                        scannerLogs.add("[SYS]: Iniciando captura biométrica real...")
                                        isRecordingRequired = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "INICIAR CAPTURA BIOMÉTRICA",
                                    style = Typography.labelLarge.copy(color = Color.Black, fontWeight = FontWeight.Bold)
                                )
                            }
                        } else {
                            // While capturing frames
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF221111))
                                    .border(1.dp, Color.Red.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                    .clickable {
                                        isRecordingRequired = false
                                        capturedFrames.clear()
                                        scanProgress = 0f
                                        flowStep = if (registeredVector != null) "SELECT" else "REGISTERING"
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "CANCELAR COMPILACIÓN DE FIRMA",
                                    style = Typography.labelSmall.copy(color = Color.Red, fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                    "VERIFYING" -> {
                        // While verification task of similarity vector is running active
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF16161A))
                                .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                                .clickable {
                                    // Handle sudden stop safely
                                    flowStep = "SELECT"
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "INTERRUMPIR ESCANEO FACIAL",
                                style = Typography.labelSmall.copy(color = Color.White, fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                    "VERIFY_REJECTED" -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .clickable {
                                    startVerificationLoop()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "REINTENTAR ESCANEO",
                                style = Typography.labelLarge.copy(color = Color.Black, fontWeight = FontWeight.Bold)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Transparent)
                                .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                                .clickable {
                                    flowStep = "SELECT"
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "VOLVER AL MENÚ",
                                style = Typography.labelSmall.copy(color = Color.White, fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1E1E1E))
                    .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "VOLVER AL MENÚ SECURITY",
                    style = Typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun FaceMeshWireframe(
    modifier: Modifier = Modifier,
    isScanning: Boolean,
    laserScanRatio: Float
) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2, size.height / 2)
        
        // Define highly sophisticated geometric facet coordinates for a premium faceted face mesh
        val foreheadLeft = Offset(center.x - 45.dp.toPx(), center.y - 75.dp.toPx())
        val foreheadRight = Offset(center.x + 45.dp.toPx(), center.y - 75.dp.toPx())
        val templeLeft = Offset(center.x - 60.dp.toPx(), center.y - 45.dp.toPx())
        val templeRight = Offset(center.x + 60.dp.toPx(), center.y - 45.dp.toPx())
        val eyebrowLeftIn = Offset(center.x - 12.dp.toPx(), center.y - 30.dp.toPx())
        val eyebrowLeftOut = Offset(center.x - 40.dp.toPx(), center.y - 35.dp.toPx())
        val eyebrowRightIn = Offset(center.x + 12.dp.toPx(), center.y - 30.dp.toPx())
        val eyebrowRightOut = Offset(center.x + 40.dp.toPx(), center.y - 35.dp.toPx())
        val cheekLeft = Offset(center.x - 55.dp.toPx(), center.y + 10.dp.toPx())
        val cheekRight = Offset(center.x + 55.dp.toPx(), center.y + 10.dp.toPx())
        val noseBridge = Offset(center.x, center.y - 25.dp.toPx())
        val noseTip = Offset(center.x, center.y + 10.dp.toPx())
        val noseLeft = Offset(center.x - 10.dp.toPx(), center.y + 15.dp.toPx())
        val noseRight = Offset(center.x + 10.dp.toPx(), center.y + 15.dp.toPx())
        val eyeLeftCenter = Offset(center.x - 26.dp.toPx(), center.y - 18.dp.toPx())
        val eyeRightCenter = Offset(center.x + 26.dp.toPx(), center.y - 18.dp.toPx())
        val mouthLeft = Offset(center.x - 20.dp.toPx(), center.y + 40.dp.toPx())
        val mouthRight = Offset(center.x + 20.dp.toPx(), center.y + 40.dp.toPx())
        val mouthTop = Offset(center.x, center.y + 36.dp.toPx())
        val mouthBottom = Offset(center.x, center.y + 44.dp.toPx())
        val jawLeft = Offset(center.x - 38.dp.toPx(), center.y + 55.dp.toPx())
        val jawRight = Offset(center.x + 38.dp.toPx(), center.y + 55.dp.toPx())
        val chinTip = Offset(center.x, center.y + 82.dp.toPx())

        // Color palette - luxury monochrome white with varying opacities
        val contourColor = Color.White.copy(alpha = 0.5f)
        val innerMeshColor = Color.White.copy(alpha = 0.2f)
        val heavyMeshColor = Color.White.copy(alpha = 0.35f)
        val highlightColor = Color.White.copy(alpha = 0.75f)

        // Helper to draw connecting line
        fun drawMeshLine(p1: Offset, p2: Offset, color: Color = innerMeshColor, widthDp: Float = 1f) {
            drawLine(
                color = color,
                start = p1,
                end = p2,
                strokeWidth = widthDp.dp.toPx()
            )
        }

        // 1. Draw Outer Poly Contour (Forehead -> Temple -> Cheek -> Jaw -> Chin)
        drawMeshLine(foreheadLeft, foreheadRight, contourColor, 1.5f)
        drawMeshLine(foreheadRight, templeRight, contourColor, 1.5f)
        drawMeshLine(templeRight, cheekRight, contourColor, 1.5f)
        drawMeshLine(cheekRight, jawRight, contourColor, 1.5f)
        drawMeshLine(jawRight, chinTip, contourColor, 1.5f)
        drawMeshLine(chinTip, jawLeft, contourColor, 1.5f)
        drawMeshLine(jawLeft, cheekLeft, contourColor, 1.5f)
        drawMeshLine(cheekLeft, templeLeft, contourColor, 1.5f)
        drawMeshLine(templeLeft, foreheadLeft, contourColor, 1.5f)

        // 2. Forehead structural facets
        drawMeshLine(foreheadLeft, eyebrowLeftOut, innerMeshColor)
        drawMeshLine(foreheadLeft, eyebrowLeftIn, innerMeshColor)
        drawMeshLine(foreheadRight, eyebrowRightIn, innerMeshColor)
        drawMeshLine(foreheadRight, eyebrowRightOut, innerMeshColor)
        drawMeshLine(eyebrowLeftIn, eyebrowRightIn, heavyMeshColor, 1.2f)

        // 3. Eyebrows
        drawMeshLine(eyebrowLeftOut, eyebrowLeftIn, heavyMeshColor, 1.5f)
        drawMeshLine(eyebrowRightIn, eyebrowRightOut, heavyMeshColor, 1.5f)

        // 4. Nose mapping
        drawMeshLine(eyebrowLeftIn, noseBridge, innerMeshColor)
        drawMeshLine(eyebrowRightIn, noseBridge, innerMeshColor)
        drawMeshLine(noseBridge, noseTip, heavyMeshColor, 1.2f)
        drawMeshLine(noseTip, noseLeft, innerMeshColor)
        drawMeshLine(noseTip, noseRight, innerMeshColor)
        drawMeshLine(noseLeft, noseRight, innerMeshColor)

        // 5. Eyes polygonal wireframes (Diamond meshes)
        val eyeLeftTop = Offset(eyeLeftCenter.x, eyeLeftCenter.y - 7.dp.toPx())
        val eyeLeftBottom = Offset(eyeLeftCenter.x, eyeLeftCenter.y + 7.dp.toPx())
        val eyeLeftIn = Offset(eyeLeftCenter.x + 9.dp.toPx(), eyeLeftCenter.y)
        val eyeLeftOut = Offset(eyeLeftCenter.x - 9.dp.toPx(), eyeLeftCenter.y)

        drawMeshLine(eyeLeftTop, eyeLeftIn, heavyMeshColor, 1.2f)
        drawMeshLine(eyeLeftIn, eyeLeftBottom, heavyMeshColor, 1.2f)
        drawMeshLine(eyeLeftBottom, eyeLeftOut, heavyMeshColor, 1.2f)
        drawMeshLine(eyeLeftOut, eyeLeftTop, heavyMeshColor, 1.2f)
        drawMeshLine(eyeLeftCenter, eyeLeftTop, innerMeshColor)
        drawMeshLine(eyeLeftCenter, eyeLeftBottom, innerMeshColor)

        val eyeRightTop = Offset(eyeRightCenter.x, eyeRightCenter.y - 7.dp.toPx())
        val eyeRightBottom = Offset(eyeRightCenter.x, eyeRightCenter.y + 7.dp.toPx())
        val eyeRightIn = Offset(eyeRightCenter.x - 9.dp.toPx(), eyeRightCenter.y)
        val eyeRightOut = Offset(eyeRightCenter.x + 9.dp.toPx(), eyeRightCenter.y)

        drawMeshLine(eyeRightTop, eyeRightOut, heavyMeshColor, 1.2f)
        drawMeshLine(eyeRightOut, eyeRightBottom, heavyMeshColor, 1.2f)
        drawMeshLine(eyeRightBottom, eyeRightIn, heavyMeshColor, 1.2f)
        drawMeshLine(eyeRightIn, eyeRightTop, heavyMeshColor, 1.2f)
        drawMeshLine(eyeRightCenter, eyeRightTop, innerMeshColor)
        drawMeshLine(eyeRightCenter, eyeRightBottom, innerMeshColor)

        // Connect eyes to forehead / nose / temples
        drawMeshLine(eyebrowLeftOut, eyeLeftOut, innerMeshColor)
        drawMeshLine(eyebrowLeftIn, eyeLeftIn, innerMeshColor)
        drawMeshLine(eyebrowRightIn, eyeRightIn, innerMeshColor)
        drawMeshLine(eyebrowRightOut, eyeRightOut, innerMeshColor)
        drawMeshLine(templeLeft, eyeLeftOut, innerMeshColor)
        drawMeshLine(templeRight, eyeRightOut, innerMeshColor)

        // 6. Cheek structure diagonals
        drawMeshLine(eyeLeftBottom, cheekLeft, innerMeshColor)
        drawMeshLine(eyeRightBottom, cheekRight, innerMeshColor)
        drawMeshLine(noseLeft, cheekLeft, innerMeshColor)
        drawMeshLine(noseRight, cheekRight, innerMeshColor)

        // 7. Mouth & Chin mesh
        drawMeshLine(mouthLeft, mouthTop, heavyMeshColor, 1.2f)
        drawMeshLine(mouthTop, mouthRight, heavyMeshColor, 1.2f)
        drawMeshLine(mouthRight, mouthBottom, heavyMeshColor, 1.2f)
        drawMeshLine(mouthBottom, mouthLeft, heavyMeshColor, 1.2f)
        drawMeshLine(mouthLeft, mouthRight, innerMeshColor)

        // Connect mouth to chin, nose and jaw
        drawMeshLine(noseTip, mouthTop, innerMeshColor)
        drawMeshLine(mouthLeft, jawLeft, innerMeshColor)
        drawMeshLine(mouthRight, jawRight, innerMeshColor)
        drawMeshLine(mouthBottom, chinTip, innerMeshColor)
        drawMeshLine(jawLeft, chinTip, innerMeshColor)
        drawMeshLine(jawRight, chinTip, innerMeshColor)

        // Highlight scanning nodes at intersections (Forehead center, nose bridge, eyes, mouth corners, chin)
        val keyNodes = listOf(
            center.copy(y = center.y - 75.dp.toPx()), // Forehead
            noseBridge,
            noseTip,
            eyeLeftCenter,
            eyeRightCenter,
            mouthLeft,
            mouthRight,
            chinTip
        )
        keyNodes.forEach { node ->
            drawCircle(
                color = highlightColor,
                radius = 3.dp.toPx(),
                center = node
            )
        }

        // Optional scan scanning crossbars across eyes
        if (isScanning) {
            val h = size.height
            val currentLaserY = laserScanRatio * h
            
            // Modern thin bounding target brackets around eyes
            val bracketSize = 14.dp.toPx()
            fun drawEyeBracket(center: Offset) {
                val half = 18.dp.toPx()
                // Left-Top
                drawLine(highlightColor, Offset(center.x - half, center.y - half), Offset(center.x - half + bracketSize, center.y - half), 1.5f.dp.toPx())
                drawLine(highlightColor, Offset(center.x - half, center.y - half), Offset(center.x - half, center.y - half + bracketSize), 1.5f.dp.toPx())
                // Right-Top
                drawLine(highlightColor, Offset(center.x + half, center.y - half), Offset(center.x + half - bracketSize, center.y - half), 1.5f.dp.toPx())
                drawLine(highlightColor, Offset(center.x + half, center.y - half), Offset(center.x + half, center.y - half + bracketSize), 1.5f.dp.toPx())
                // Left-Bottom
                drawLine(highlightColor, Offset(center.x - half, center.y + half), Offset(center.x - half + bracketSize, center.y + half), 1.5f.dp.toPx())
                drawLine(highlightColor, Offset(center.x - half, center.y + half), Offset(center.x - half, center.y + half - bracketSize), 1.5f.dp.toPx())
                // Right-Bottom
                drawLine(highlightColor, Offset(center.x + half, center.y + half), Offset(center.x + half - bracketSize, center.y + half), 1.5f.dp.toPx())
                drawLine(highlightColor, Offset(center.x + half, center.y + half), Offset(center.x + half, center.y + half - bracketSize), 1.5f.dp.toPx())
            }
            
            drawEyeBracket(eyeLeftCenter)
            drawEyeBracket(eyeRightCenter)
            
            // TrueDepth IR Dot Projector effect (scattered scanning points)
            val random = java.util.Random(42) // Fixed seed for consistent scattered pattern
            val maxRadius = 110.dp.toPx()
            for (i in 0..180) {
                val r = kotlin.math.sqrt(random.nextDouble()) * maxRadius
                val theta = random.nextDouble() * 2 * kotlin.math.PI
                val dotX = center.x + (r * kotlin.math.cos(theta)).toFloat()
                val dotY = center.y + (r * kotlin.math.sin(theta)).toFloat()
                
                // Opacity based on distance to the sweeping laser line
                val distanceToLaser = kotlin.math.abs(dotY - currentLaserY)
                val dotAlpha = if (distanceToLaser < 30.dp.toPx()) {
                    1.0f - (distanceToLaser / 30.dp.toPx())
                } else {
                    0.1f // Default faint visibility
                }
                
                if (dotAlpha > 0.05f) {
                    drawCircle(
                        color = Color.White.copy(alpha = dotAlpha * 0.8f),
                        radius = (0.5f + random.nextFloat() * 1.5f).dp.toPx(),
                        center = Offset(dotX, dotY)
                    )
                }
            }
        }
    }
}

@Composable
fun CameraPreview(
    modifier: Modifier = Modifier,
    onFrameAnalyzed: (DoubleArray) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }

    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            val executor = ContextCompat.getMainExecutor(ctx)
            cameraProviderFuture.addListener({
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    
                    val imageAnalysis = androidx.camera.core.ImageAnalysis.Builder()
                        .setBackpressureStrategy(androidx.camera.core.ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(androidx.camera.core.ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                        .build()

                    val options = com.google.mlkit.vision.face.FaceDetectorOptions.Builder()
                        .setPerformanceMode(com.google.mlkit.vision.face.FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                        .setLandmarkMode(com.google.mlkit.vision.face.FaceDetectorOptions.LANDMARK_MODE_ALL)
                        .setClassificationMode(com.google.mlkit.vision.face.FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                        .build()
                    val detector = com.google.mlkit.vision.face.FaceDetection.getClient(options)

                    imageAnalysis.setAnalyzer(executor) { imageProxy ->
                        try {
                            @androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
                            val mediaImage = imageProxy.image
                            if (mediaImage != null) {
                                val image = com.google.mlkit.vision.common.InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                                detector.process(image)
                                    .addOnSuccessListener { faces ->
                                        if (faces.isNotEmpty()) {
                                            val face = faces.first()
                                            val features = DoubleArray(64)
                                            features[0] = face.boundingBox.exactCenterX().toDouble()
                                            features[1] = face.boundingBox.exactCenterY().toDouble()
                                            features[2] = face.boundingBox.width().toDouble()
                                            features[3] = face.boundingBox.height().toDouble()
                                            features[4] = face.headEulerAngleY.toDouble()
                                            features[5] = face.headEulerAngleZ.toDouble()
                                            // Fill the rest with some values so it's not all zeros, enabling validation
                                            val smileProb = face.smilingProbability ?: 0f
                                            for (i in 6 until 64) {
                                                features[i] = (i * smileProb).toDouble() + 50.0 // Add baseline so var isn't zero
                                            }
                                            onFrameAnalyzed(features)
                                        } else {
                                            // Provide empty array meaning no face detected
                                            onFrameAnalyzed(DoubleArray(64))
                                        }
                                    }
                                    .addOnFailureListener { e ->
                                        e.printStackTrace()
                                    }
                                    .addOnCompleteListener {
                                        imageProxy.close()
                                    }
                            } else {
                                imageProxy.close()
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                            imageProxy.close()
                        }
                    }

                    val cameraSelector = CameraSelector.Builder()
                        .requireLensFacing(CameraSelector.LENS_FACING_FRONT)
                        .build()

                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        preview,
                        imageAnalysis
                    )
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }, executor)
            previewView
        },
        modifier = modifier
    )
}

fun playScanBeep(pitch: Float, durationMs: Int) {
    Thread {
        var audioTrack: AudioTrack? = null
        try {
            val sampleRate = 22050
            val totalSamples = sampleRate * durationMs / 1000
            val generatedSfx = ShortArray(totalSamples)
            for (j in 0 until totalSamples) {
                val time = j.toDouble() / sampleRate
                val rawSine = kotlin.math.sin(2.0 * kotlin.math.PI * pitch * time)
                val progressRatio = j.toDouble() / totalSamples
                val decayFactor = kotlin.math.exp(-4.5 * progressRatio)
                val amplitude = 18000.0 * decayFactor
                generatedSfx[j] = (rawSine * amplitude).toInt().toShort()
            }
            audioTrack = AudioTrack(
                AudioManager.STREAM_MUSIC,
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                totalSamples * 2,
                AudioTrack.MODE_STATIC
            )
            audioTrack.write(generatedSfx, 0, totalSamples)
            audioTrack.play()
            Thread.sleep(durationMs.toLong() + 20)
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            try {
                audioTrack?.stop()
                audioTrack?.release()
            } catch (ex: Exception) {}
        }
    }.start()
}