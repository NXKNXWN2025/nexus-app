package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.ai.GeminiClient
import com.example.ai.NexusVoice
import com.example.billing.AdminPaymentService
import com.example.billing.SubscriptionManager
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.io.File

/**
 * Pantalla de Ajustes con diseño minimalista y profesional (estilo ChatGPT 5 / iOS Settings).
 * Sin emojis, sin figuras decorativas ni formularios expuestos; cada configuración compleja
 * se gestiona en su propio diálogo limpio.
 */
@Composable
fun SettingsScreen(
    onLock: () -> Unit,
    onNavigateToSubscription: () -> Unit = {},
    onNavigateToAdmin: () -> Unit = {},
    onNavigateToAuth: () -> Unit = {},
    subscriptionManager: SubscriptionManager? = null,
    isProfessionalMode: Boolean = false
) {
    val settingsViewModel: SettingsViewModel = viewModel()
    val context = LocalContext.current
    val authManager = remember { com.example.auth.AuthManager(context) }

    var adminTapCount by remember { mutableIntStateOf(0) }
    var showAdminKeyDialog by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showAiConfigDialog by remember { mutableStateOf(false) }
    var showVoiceDialog by remember { mutableStateOf(false) }
    var showAiNameDialog by remember { mutableStateOf(false) }
    val settingsPrefs = remember { context.getSharedPreferences("NexusSettings", android.content.Context.MODE_PRIVATE) }
    var aiAssistantNameState by remember {
        mutableStateOf(settingsPrefs.getString("ai_assistant_name", "Áurea")?.trim().orEmpty().ifBlank { "Áurea" })
    }
    var aiVoiceNameState by remember {
        mutableStateOf(settingsPrefs.getString("ai_voice_name", "Aoede")?.trim().orEmpty().ifBlank { "Aoede" })
    }
    var aiStyleState by remember {
        mutableStateOf(settingsPrefs.getString("ai_style", "empathetic")?.trim().orEmpty().ifBlank { "empathetic" })
    }
    var showAiVoiceDialog by remember { mutableStateOf(false) }
    var showAiStyleDialog by remember { mutableStateOf(false) }
    var showMemoryEditorDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showClearChatsDialog by remember { mutableStateOf(false) }
    var showResetAppDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showLegalDialog by remember { mutableStateOf(false) }
    var showVerifyOtpDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var isSyncingCloud by remember { mutableStateOf(false) }
    var emailVerifiedState by remember { mutableStateOf(settingsPrefs.getBoolean("email_verified", false)) }
    val settingsScope = rememberCoroutineScope()
    var isLoggedInState by remember { mutableStateOf(authManager.isLoggedIn()) }
    var loggedEmailState by remember { mutableStateOf(authManager.getCurrentEmail()) }
    val strings = com.example.ui.i18n.LocalNexusStrings.current
    val lang = strings.langCode

    val profileImagePath by settingsViewModel.profileImagePath.collectAsState()
    val userName by settingsViewModel.userName.collectAsState()
    val userSurname by settingsViewModel.userSurname.collectAsState()
    val userAge by settingsViewModel.userAge.collectAsState()
    val userSex by settingsViewModel.userSex.collectAsState()
    val userId by settingsViewModel.userId.collectAsState()

    val historialEnabled by settingsViewModel.historialEnabled.collectAsState()
    val aiMode by settingsViewModel.aiMode.collectAsState()
    val clinicalGroundingEnabled by settingsViewModel.clinicalGroundingEnabled.collectAsState()
    val webSearchAccessEnabled by settingsViewModel.webSearchAccessEnabled.collectAsState()
    val notificationsEnabled by settingsViewModel.notificationsEnabled.collectAsState()
    val appLanguage by settingsViewModel.appLanguage.collectAsState()
    val timeFormat by settingsViewModel.timeFormat.collectAsState()

    val cartesiaVoiceId by settingsViewModel.cartesiaVoiceId.collectAsState()
    val cartesiaSpeed by settingsViewModel.cartesiaSpeed.collectAsState()
    val cartesiaVolume by settingsViewModel.cartesiaVolume.collectAsState()
    val ttsHapticFeedback by settingsViewModel.ttsHapticFeedback.collectAsState()
    val isPreviewPlaying by settingsViewModel.isPreviewPlaying.collectAsState()

    var hasGeminiKey by remember { mutableStateOf(GeminiClient.getApiKey(context).isNotBlank()) }
    val selectedVoice = remember(cartesiaVoiceId) { NexusVoice.fromId(cartesiaVoiceId) }

    val subscriptionMgr = subscriptionManager ?: remember { SubscriptionManager(context) }
    val isPremiumActive by subscriptionMgr.isPremium.collectAsState()
    val remainingDays = subscriptionMgr.getPremiumRemainingDays()
    val expDate = subscriptionMgr.getPremiumExpirationDateFormatted()

    val pickMedia = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            settingsViewModel.saveProfileImage(uri)
        }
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPrimary),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Cabecera limpia (sin repetir "Profesional" cuando la barra superior ya indica el espacio)
        item {
            Text(
                text = strings.settingsTitlePersonal,
                color = TextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.5).sp,
                modifier = Modifier.clickable {
                    adminTapCount++
                    if (adminTapCount >= 5) {
                        adminTapCount = 0
                        showAdminKeyDialog = true
                    }
                }
            )
        }

        // Perfil compacto (1 sola fila limpia)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                    .clickable { showProfileDialog = true }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(SurfaceElevated)
                        .border(1.dp, BorderColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    val file = profileImagePath?.let { File(it.substringBeforeLast("?")) }
                    if (file != null && file.exists()) {
                        AsyncImage(
                            model = file,
                            contentDescription = "Foto de perfil",
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val defaultUserLabel = com.example.ui.i18n.tr(lang, "Usuario", "User", "Benutzer", "Utilisateur", "Usuário", "Utente")
                    val rawFullName = "$userName $userSurname".trim()
                    val fullName = if (rawFullName.isBlank() || rawFullName == "Usuario" || rawFullName == "[Usuario Anónimo]") defaultUserLabel else rawFullName
                    Text(
                        text = fullName,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (userId.isNotBlank()) "ID: $userId · ${strings.editProfileSubtitle}" else strings.editProfileSubtitle,
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = TextTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Cuenta y seguridad
        item {
            val planSubtitle = if (isPremiumActive) {
                strings.planProSub
            } else {
                strings.planFreeSub
            }

            SettingsSectionGroup(title = strings.sectionAccount) {
                SettingsRowItem(
                    icon = Icons.Outlined.AccountCircle,
                    title = if (isLoggedInState) {
                        com.example.ui.i18n.tr(lang, "Cerrar sesión", "Sign out", "Abmelden", "Se déconnecter", "Sair da conta", "Esci")
                    } else {
                        com.example.ui.i18n.tr(lang, "Iniciar sesión o crear cuenta", "Sign in or create account", "Anmelden oder Konto erstellen", "Se connecter ou créer un compte", "Entrar ou criar conta", "Accedi o crea account")
                    },
                    subtitle = if (isLoggedInState && loggedEmailState.isNotBlank()) {
                        loggedEmailState
                    } else {
                        com.example.ui.i18n.tr(lang, "Sincroniza tu perfil y suscripción en la nube", "Sync your profile and subscription in the cloud", "Synchronisiere Profil und Tarif in der Cloud", "Synchronisez votre profil et abonnement", "Sincronize seu perfil e assinatura na nuvem", "Sincronizza profilo e abbonamento nel cloud")
                    },
                    showArrow = true,
                    onClick = {
                        if (isLoggedInState) {
                            authManager.logout()
                            isLoggedInState = false
                            loggedEmailState = ""
                            Toast.makeText(
                                context,
                                com.example.ui.i18n.tr(lang, "Sesión cerrada", "Signed out", "Abgemeldet", "Déconnecté", "Sessão encerrada", "Disconnesso"),
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            onNavigateToAuth()
                        }
                    }
                )
                SettingDivider()
                SettingsRowItem(
                    icon = Icons.Outlined.WorkspacePremium,
                    title = strings.subscription,
                    subtitle = planSubtitle,
                    showArrow = true,
                    onClick = onNavigateToSubscription
                )
                SettingDivider()
                SettingsRowItem(
                    icon = Icons.Outlined.Pin,
                    title = strings.changePin,
                    subtitle = strings.changePinSub,
                    showArrow = true,
                    onClick = { showChangePinDialog = true }
                )
                SettingDivider()
                SettingsRowItem(
                    icon = Icons.Outlined.Lock,
                    title = strings.lockApp,
                    subtitle = strings.lockAppSub,
                    showArrow = true,
                    onClick = onLock
                )
            }
        }

        // Preferencias clínicas (solo en Espacio Profesional; el cliente nunca ve claves ni motores de IA/voz)
        if (isProfessionalMode) {
            item {
                SettingsSectionGroup(title = strings.sectionAssistantPro) {
                    SettingsToggleRow(
                        icon = Icons.Outlined.Assignment,
                        title = strings.clinicalBaseTitle,
                        subtitle = if (clinicalGroundingEnabled) strings.clinicalBaseOn else strings.clinicalBaseOff,
                        checked = clinicalGroundingEnabled,
                        onCheckedChange = { settingsViewModel.toggleClinicalGrounding() }
                    )
                    SettingDivider()
                    SettingsToggleRow(
                        icon = Icons.Outlined.Forum,
                        title = strings.socraticModeTitle,
                        subtitle = if (aiMode == "debate") strings.socraticModeOn else strings.socraticModeOff,
                        checked = aiMode == "debate",
                        onCheckedChange = { settingsViewModel.toggleIntellectMode() }
                    )
                }
            }
        }

        // Privacidad y datos
        item {
            SettingsSectionGroup(title = strings.sectionPrivacy) {
                SettingsToggleRow(
                    icon = Icons.Outlined.History,
                    title = strings.chatHistory,
                    subtitle = if (historialEnabled) strings.chatHistoryOn else strings.chatHistoryOff,
                    checked = historialEnabled,
                    onCheckedChange = { settingsViewModel.toggleHistorial() }
                )
                SettingDivider()
                SettingsRowItem(
                    icon = Icons.Outlined.GraphicEq,
                    title = com.example.ui.i18n.tr(lang, "Nombre de tu IA de voz", "Voice AI name", "Name deiner Sprach-KI", "Nom de votre IA vocale", "Nome da sua IA de voz", "Nome della tua IA vocale"),
                    subtitle = aiAssistantNameState,
                    showArrow = true,
                    onClick = { showAiNameDialog = true }
                )
                SettingDivider()
                SettingsRowItem(
                    icon = Icons.Outlined.RecordVoiceOver,
                    title = com.example.ui.i18n.tr(lang, "Voz de tu IA en vivo", "Live AI voice", "Live-KI-Stimme", "Voix IA en direct", "Voz da IA ao vivo", "Voce IA live"),
                    subtitle = aiVoiceNameState,
                    showArrow = true,
                    onClick = { showAiVoiceDialog = true }
                )
                SettingDivider()
                SettingsRowItem(
                    icon = Icons.Outlined.Tune,
                    title = com.example.ui.i18n.tr(lang, "Estilo de trato de tu IA", "AI conversation style", "KI-Stil", "Style de l'IA", "Estilo da IA", "Stile IA"),
                    subtitle = when (aiStyleState) {
                        "practical" -> com.example.ui.i18n.tr(lang, "Directo / Práctico", "Direct / Practical")
                        "analytical" -> com.example.ui.i18n.tr(lang, "Analítico / Socrático", "Analytical / Socratic")
                        "clinical" -> com.example.ui.i18n.tr(lang, "Clínico profundo", "Deep clinical")
                        else -> com.example.ui.i18n.tr(lang, "Cálido / Empático", "Warm / Empathetic")
                    },
                    showArrow = true,
                    onClick = { showAiStyleDialog = true }
                )
                SettingDivider()
                SettingsRowItem(
                    icon = Icons.Outlined.Psychology,
                    title = com.example.ui.i18n.tr(lang, "Lo que tu IA recuerda", "What your AI remembers", "KI-Erinnerungen", "Ce que l'IA retient", "O que sua IA lembra", "Cosa ricorda l'IA"),
                    subtitle = com.example.ui.i18n.tr(lang, "Ver, añadir, editar o borrar recuerdos y casos", "View, add, edit or delete memories & dossiers"),
                    showArrow = true,
                    onClick = { showMemoryEditorDialog = true }
                )
                SettingDivider()
                SettingsToggleRow(
                    icon = Icons.Outlined.Language,
                    title = strings.webSearch,
                    subtitle = if (webSearchAccessEnabled) strings.webSearchOn else strings.webSearchOff,
                    checked = webSearchAccessEnabled,
                    onCheckedChange = { settingsViewModel.toggleWebSearchAccess() }
                )
                SettingDivider()
                SettingsRowItem(
                    icon = Icons.Outlined.Download,
                    title = strings.exportBackup,
                    subtitle = strings.exportBackupSub,
                    showArrow = true,
                    onClick = { settingsViewModel.exportData(context) }
                )
                SettingDivider()
                SettingsRowItem(
                    icon = Icons.Outlined.CloudUpload,
                    title = com.example.ui.i18n.tr(lang, "Sincronizar respaldo cifrado", "Sync encrypted backup", "Verschlüsseltes Backup sichern", "Synchroniser sauvegarde", "Sincronizar backup", "Sincronizza backup"),
                    subtitle = if (isSyncingCloud) com.example.ui.i18n.tr(lang, "Sincronizando...", "Syncing...", "Synchronisiere...", "Synchronisation...", "Sincronizando...", "Sincronizzazione...") else com.example.ui.i18n.tr(lang, "Guarda tus chats, hábitos y memoria en la nube", "Save chats, habits and memory in the cloud", "Chats, Gewohnheiten & Speicher sichern", "Sauvegarder chats et habitudes", "Salve chats, hábitos e memória", "Salva chat, abitudini e memoria"),
                    showArrow = true,
                    onClick = {
                        if (!isSyncingCloud) {
                            settingsScope.launch {
                                isSyncingCloud = true
                                val (_, msg) = com.example.util.CloudSyncManager.syncToCloud(context)
                                isSyncingCloud = false
                                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                )
                SettingDivider()
                SettingsRowItem(
                    icon = Icons.Outlined.CloudDownload,
                    title = com.example.ui.i18n.tr(lang, "Restaurar desde la nube", "Restore from cloud", "Aus der Cloud wiederherstellen", "Restaurer depuis le cloud", "Restaurar da nuvem", "Ripristina dal cloud"),
                    subtitle = com.example.ui.i18n.tr(lang, "Recupera tu respaldo cifrado en este dispositivo", "Recover your encrypted backup on this device", "Verschlüsseltes Backup wiederherstellen", "Récupérer votre sauvegarde chiffrée", "Recupere seu backup criptografado", "Recupera il backup cifrato"),
                    showArrow = true,
                    onClick = {
                        if (!isSyncingCloud) {
                            settingsScope.launch {
                                isSyncingCloud = true
                                val (ok, msg) = com.example.util.CloudSyncManager.restoreFromCloud(context)
                                isSyncingCloud = false
                                if (ok) {
                                    aiAssistantNameState = settingsPrefs.getString("ai_assistant_name", "Áurea")?.trim().orEmpty().ifBlank { "Áurea" }
                                }
                                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                )
                if (isLoggedInState && loggedEmailState.isNotBlank()) {
                    SettingDivider()
                    SettingsRowItem(
                        icon = Icons.Outlined.MarkEmailRead,
                        title = if (emailVerifiedState)
                            com.example.ui.i18n.tr(lang, "Correo verificado", "Email verified", "E-Mail bestätigt", "E-mail vérifié", "E-mail verificado", "Email verificata")
                        else
                            com.example.ui.i18n.tr(lang, "Verificar correo (código OTP)", "Verify email (OTP code)", "E-Mail bestätigen (OTP)", "Vérifier l'e-mail (OTP)", "Verificar e-mail (OTP)", "Verifica email (OTP)"),
                        subtitle = loggedEmailState,
                        showArrow = true,
                        onClick = { showVerifyOtpDialog = true }
                    )
                    SettingDivider()
                    SettingsRowItem(
                        icon = Icons.Outlined.PersonRemove,
                        title = com.example.ui.i18n.tr(lang, "Eliminar mi cuenta y datos", "Delete my account & data", "Konto & Daten löschen", "Supprimer mon compte", "Excluir minha conta", "Elimina account e dati"),
                        subtitle = com.example.ui.i18n.tr(lang, "Eliminación permanente en la nube y dispositivo", "Permanent deletion on cloud and device", "Dauerhafte Löschung", "Suppression définitive", "Exclusão permanente", "Eliminazione definitiva"),
                        showArrow = false,
                        onClick = { showDeleteAccountDialog = true }
                    )
                }
                SettingDivider()
                SettingsRowItem(
                    icon = Icons.Outlined.DeleteOutline,
                    title = strings.clearChats,
                    subtitle = strings.clearChatsSub,
                    showArrow = false,
                    onClick = { showClearChatsDialog = true }
                )
                SettingDivider()
                SettingsRowItem(
                    icon = Icons.Outlined.Gavel,
                    title = com.example.ui.i18n.tr(lang, "Términos, privacidad y aviso clínico", "Terms, privacy & clinical notice", "Bedingungen, Datenschutz & Hinweis", "Conditions, confidentialité et avis", "Termos, privacidade e aviso clínico", "Termini, privacy e avviso clinico"),
                    subtitle = com.example.ui.i18n.tr(lang, "Uso responsable y protección de tus datos", "Responsible use and protection of your data", "Verantwortungsvolle Nutzung & Datenschutz", "Utilisation responsable et protection des données", "Uso responsável e proteção dos seus dados", "Uso responsabile e protezione dei dati"),
                    showArrow = true,
                    onClick = { showLegalDialog = true }
                )
                SettingDivider()
                SettingsRowItem(
                    icon = Icons.Outlined.RestartAlt,
                    title = strings.resetApp,
                    subtitle = strings.resetAppSub,
                    showArrow = false,
                    onClick = { showResetAppDialog = true }
                )
            }
        }

        // Preferencias generales
        item {
            val currentLangLabel = settingsViewModel.availableLanguages
                .find { it.first == appLanguage }?.second ?: "Español"

            SettingsSectionGroup(title = strings.sectionPreferences) {
                SettingsRowItem(
                    icon = Icons.Outlined.Translate,
                    title = strings.language,
                    subtitle = currentLangLabel,
                    showArrow = true,
                    onClick = { showLanguageDialog = true }
                )
                SettingDivider()
                SettingsToggleRow(
                    icon = Icons.Outlined.Schedule,
                    title = strings.format24h,
                    subtitle = if (timeFormat == "24H") "24h" else "12h",
                    checked = timeFormat == "24H",
                    onCheckedChange = { settingsViewModel.toggleTimeFormat() }
                )
                SettingDivider()
                SettingsToggleRow(
                    icon = Icons.Outlined.Notifications,
                    title = strings.notifications,
                    subtitle = if (notificationsEnabled) strings.notificationsOn else strings.notificationsOff,
                    checked = notificationsEnabled,
                    onCheckedChange = { settingsViewModel.toggleNotifications() }
                )
                SettingDivider()
                val smart4hPrefs = remember { context.getSharedPreferences("NexusSettings", android.content.Context.MODE_PRIVATE) }
                var smart4hEnabled by remember {
                    mutableStateOf(
                        smart4hPrefs.getBoolean(
                            com.example.workers.ProactiveIntelligenceWorker.PREF_SMART_4H_KEY,
                            true
                        )
                    )
                }
                SettingsToggleRow(
                    icon = Icons.Outlined.NotificationsActive,
                    title = "Recordatorios inteligentes (cada 4 h)",
                    subtitle = if (smart4hEnabled) "Sesiones pendientes, pausas psicológicas y diario (08:00–22:00)" else "Desactivados",
                    checked = smart4hEnabled,
                    onCheckedChange = { enabled ->
                        smart4hEnabled = enabled
                        smart4hPrefs.edit()
                            .putBoolean(com.example.workers.ProactiveIntelligenceWorker.PREF_SMART_4H_KEY, enabled)
                            .apply()
                        if (enabled) {
                            com.example.workers.ProactiveIntelligenceWorker.scheduleEvery4Hours(context)
                        } else {
                            com.example.workers.ProactiveIntelligenceWorker.cancelScheduled(context)
                        }
                    }
                )
                SettingDivider()
                var uiSoundsEnabled by remember {
                    mutableStateOf(smart4hPrefs.getBoolean("ui_sounds_enabled", true))
                }
                SettingsToggleRow(
                    icon = Icons.Outlined.VolumeUp,
                    title = "Sonidos estilo Apple",
                    subtitle = if (uiSoundsEnabled) "Intro al abrir la app, envío, respuestas y gestos" else "Silenciados",
                    checked = uiSoundsEnabled,
                    onCheckedChange = { enabled ->
                        uiSoundsEnabled = enabled
                        smart4hPrefs.edit().putBoolean("ui_sounds_enabled", enabled).apply()
                        if (enabled) com.example.util.NexusSoundEngine.playSuccess(context)
                    }
                )
                SettingDivider()
                SettingsRowItem(
                    icon = Icons.Outlined.Send,
                    title = "Probar notificación inteligente",
                    subtitle = "Envía ahora un aviso de prueba a tu barra de notificaciones",
                    showArrow = false,
                    onClick = {
                        com.example.workers.ProactiveIntelligenceWorker.sendTestNotification(context)
                        com.example.util.NexusSoundEngine.playNotificationChime(context)
                        android.widget.Toast.makeText(context, "Notificación inteligente enviada", android.widget.Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }

        // Pie de página discreto
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Nexus Studios · Creado por Jhon Arias",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${com.example.ui.i18n.tr(lang, "Versión", "Version", "Version", "Version", "Versão", "Versione")} ${BuildConfig.VERSION_NAME}",
                    color = TextTertiary,
                    fontSize = 11.sp
                )
            }
        }
    }

    // ─── DIÁLOGO: EDITAR PERFIL ────────────────────────────────────────────────
    if (showProfileDialog) {
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            containerColor = SurfaceCard,
            shape = RoundedCornerShape(18.dp),
            title = { Text(com.example.ui.i18n.tr(lang, "Perfil", "Profile", "Profil", "Profil", "Perfil", "Profilo"), color = Color.White, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(SurfaceElevated)
                                .border(1.dp, BorderColor, CircleShape)
                                .clickable {
                                    pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            val file = profileImagePath?.let { File(it.substringBeforeLast("?")) }
                            if (file != null && file.exists()) {
                                AsyncImage(
                                    model = file,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(Icons.Outlined.Person, contentDescription = null, tint = TextSecondary)
                            }
                        }
                        TextButton(
                            onClick = {
                                pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        ) {
                            Text(com.example.ui.i18n.tr(lang, "Cambiar foto", "Change photo", "Foto ändern", "Changer la photo", "Alterar foto", "Cambia foto"), color = Color.White, fontSize = 13.sp)
                        }
                    }

                    OutlinedTextField(
                        value = userName,
                        onValueChange = { settingsViewModel.updateUserName(it) },
                        label = { Text(com.example.ui.i18n.tr(lang, "Nombre", "First name", "Vorname", "Prénom", "Nome", "Nome")) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = userSurname,
                        onValueChange = { settingsViewModel.updateUserSurname(it) },
                        label = { Text(com.example.ui.i18n.tr(lang, "Apellido", "Last name", "Nachname", "Nom", "Sobrenome", "Cognome")) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = userAge,
                            onValueChange = { settingsViewModel.updateUserAge(it) },
                            label = { Text(com.example.ui.i18n.tr(lang, "Edad", "Age", "Alter", "Âge", "Idade", "Età")) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = userSex,
                            onValueChange = { settingsViewModel.updateUserSex(it) },
                            label = { Text(com.example.ui.i18n.tr(lang, "Sexo", "Gender", "Geschlecht", "Sexe", "Sexo", "Sesso")) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = userId,
                        onValueChange = { settingsViewModel.updateUserId(it) },
                        label = {
                            Text(
                                if (isProfessionalMode) {
                                    com.example.ui.i18n.tr(lang, "Cédula / Registro profesional", "License / Professional ID", "Berufsausweis / ID", "Licence / ID professionnel", "Registro profissional / ID", "Albo / ID professionale")
                                } else {
                                    com.example.ui.i18n.tr(lang, "Identificación o correo (opcional)", "ID or email (optional)", "Ausweis oder E-Mail (optional)", "Identifiant ou e-mail (optionnel)", "Identificação ou e-mail (opcional)", "ID o email (opzionale)")
                                }
                            )
                        },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    TextButton(
                        onClick = {
                            settingsViewModel.updateUserName("")
                            settingsViewModel.updateUserSurname("")
                            settingsViewModel.updateUserAge("")
                            settingsViewModel.updateUserSex("")
                            settingsViewModel.updateUserId("")
                            Toast.makeText(
                                context,
                                com.example.ui.i18n.tr(lang, "Datos de perfil restablecidos", "Profile data cleared", "Profildaten zurückgesetzt", "Données du profil effacées", "Dados do perfil limpos", "Dati profilo cancellati"),
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(com.example.ui.i18n.tr(lang, "Limpiar datos", "Clear data", "Daten löschen", "Effacer les données", "Limpar dados", "Cancella dati"), color = TextSecondary, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showProfileDialog = false
                        Toast.makeText(
                            context,
                            com.example.ui.i18n.tr(lang, "Perfil actualizado", "Profile updated", "Profil aktualisiert", "Profil mis à jour", "Perfil atualizado", "Profilo aggiornato"),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) { Text(strings.done, fontWeight = FontWeight.Bold) }
            }
        )
    }

    // ─── DIÁLOGO: CONEXIÓN DE IA (GEMINI) ──────────────────────────────────────
    if (showAiNameDialog) {
        var nameDraft by remember { mutableStateOf(aiAssistantNameState) }
        AlertDialog(
            onDismissRequest = { showAiNameDialog = false },
            containerColor = SurfaceCard,
            shape = RoundedCornerShape(18.dp),
            title = { Text(com.example.ui.i18n.tr(lang, "Nombre de tu IA de voz", "Voice AI name", "Name deiner Sprach-KI", "Nom de votre IA vocale", "Nome da sua IA de voz", "Nome della tua IA vocale"), color = Color.White, fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    placeholder = { Text(com.example.ui.i18n.tr(lang, "Ej. Sofía, Elena, Áurea", "E.g. Sofia, Elena, Áurea", "Z.B. Sofia, Elena", "Ex. Sofia, Elena", "Ex. Sofia, Elena", "Es. Sofia, Elena"), color = TextTertiary) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = nameDraft.trim().take(32).ifBlank { "Áurea" }
                        aiAssistantNameState = clean
                        settingsPrefs.edit().putString("ai_assistant_name", clean).apply()
                        showAiNameDialog = false
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) { Text(com.example.ui.i18n.tr(lang, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva"), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showAiNameDialog = false }) {
                    Text(com.example.ui.i18n.tr(lang, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), color = TextSecondary)
                }
            }
        )
    }

    if (showVerifyOtpDialog) {
        var codeDraft by remember { mutableStateOf("") }
        var otpMsg by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showVerifyOtpDialog = false },
            containerColor = SurfaceCard,
            title = {
                Text(
                    com.example.ui.i18n.tr(lang, "Verificar correo", "Verify email", "E-Mail bestätigen", "Vérifier l'e-mail", "Verificar e-mail", "Verifica email"),
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(loggedEmailState, color = TextSecondary, fontSize = 12.sp)
                    OutlinedButton(
                        onClick = {
                            settingsScope.launch {
                                val (_, msg, hint) = authManager.requestEmailVerification(loggedEmailState)
                                otpMsg = msg
                                if (!hint.isNullOrBlank()) codeDraft = hint
                            }
                        }
                    ) {
                        Text(com.example.ui.i18n.tr(lang, "Solicitar código (6 dígitos)", "Request 6-digit code", "Code anfordern", "Demander le code", "Solicitar código", "Richiedi codice"), color = Color.White)
                    }
                    OutlinedTextField(
                        value = codeDraft,
                        onValueChange = { codeDraft = it.filter { c -> c.isDigit() }.take(6) },
                        placeholder = { Text("123456", color = Color.Gray) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color(0xFF333333)
                        )
                    )
                    if (otpMsg.isNotBlank()) {
                        Text(otpMsg, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        settingsScope.launch {
                            val (ok, msg) = authManager.confirmEmailVerification(loggedEmailState, codeDraft)
                            otpMsg = msg
                            if (ok) {
                                emailVerifiedState = true
                                showVerifyOtpDialog = false
                                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) {
                    Text(com.example.ui.i18n.tr(lang, "Confirmar", "Confirm", "Bestätigen", "Confirmer", "Confirmar", "Conferma"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showVerifyOtpDialog = false }) {
                    Text(com.example.ui.i18n.tr(lang, "Cerrar", "Close", "Schließen", "Fermer", "Fechar", "Chiudi"), color = TextSecondary)
                }
            }
        )
    }

    if (showDeleteAccountDialog) {
        var pwdDraft by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            containerColor = SurfaceCard,
            title = {
                Text(
                    com.example.ui.i18n.tr(lang, "Eliminar cuenta permanentemente", "Delete account permanently", "Konto dauerhaft löschen", "Supprimer définitivement", "Excluir conta", "Elimina account"),
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        com.example.ui.i18n.tr(
                            lang,
                            "Esta acción elimina tu cuenta, chats y respaldos cifrados sin posibilidad de recuperación.",
                            "This permanently deletes your account, chats and backups.",
                            "Dies löscht Ihr Konto, Chats und Backups dauerhaft.",
                            "Cela supprime définitivement votre compte et vos données.",
                            "Isto exclui permanentemente sua conta e dados.",
                            "Questo elimina definitivamente account e dati."
                        ),
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = pwdDraft,
                        onValueChange = { pwdDraft = it },
                        placeholder = { Text(com.example.ui.i18n.tr(lang, "Contraseña actual", "Current password", "Aktuelles Passwort", "Mot de passe actuel", "Senha atual", "Password attuale"), color = Color.Gray) },
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color(0xFF333333)
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        settingsScope.launch {
                            val (ok, msg) = authManager.deleteAccount(pwdDraft)
                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                            if (ok) {
                                isLoggedInState = false
                                loggedEmailState = ""
                                emailVerifiedState = false
                                showDeleteAccountDialog = false
                                onNavigateToAuth()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) {
                    Text(com.example.ui.i18n.tr(lang, "Eliminar", "Delete", "Löschen", "Supprimer", "Excluir", "Elimina"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) {
                    Text(com.example.ui.i18n.tr(lang, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), color = TextSecondary)
                }
            }
        )
    }

    if (showAiConfigDialog) {
        val aiLang = com.example.ui.i18n.LocalNexusStrings.current.langCode
        var geminiKeyInput by remember { mutableStateOf(GeminiClient.getApiKey(context)) }
        AlertDialog(
            onDismissRequest = { showAiConfigDialog = false },
            containerColor = SurfaceCard,
            shape = RoundedCornerShape(18.dp),
            title = { Text(com.example.ui.i18n.tr(aiLang, "Conexión de IA", "AI Connection", "KI-Verbindung", "Connexion IA", "Conexão de IA", "Connessione IA"), color = Color.White, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = com.example.ui.i18n.tr(aiLang, "Conecta tu clave personal para habilitar chat multimodal (texto, imágenes, PDFs y notas de voz).", "Connect your personal key to enable multimodal chat (text, images, PDFs & voice notes).", "Verbinde deinen persönlichen Schlüssel für multimodalen Chat.", "Connectez votre clé personnelle pour le chat multimodal.", "Conecte sua chave pessoal para o chat multimodal.", "Collega la tua chiave personale per la chat multimodale."),
                        color = TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    OutlinedTextField(
                        value = geminiKeyInput,
                        onValueChange = { geminiKeyInput = it },
                        label = { Text(com.example.ui.i18n.tr(aiLang, "API Key", "API Key", "API-Schlüssel", "Clé API", "Chave API", "Chiave API")) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        GeminiClient.saveApiKey(context, geminiKeyInput)
                        hasGeminiKey = geminiKeyInput.trim().isNotBlank()
                        showAiConfigDialog = false
                        Toast.makeText(context, com.example.ui.i18n.tr(aiLang, "Clave guardada de forma cifrada", "Key saved securely", "Schlüssel sicher gespeichert", "Clé enregistrée", "Chave salva com segurança", "Chiave salvata"), Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) { Text(com.example.ui.i18n.tr(aiLang, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva"), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showAiConfigDialog = false }) {
                    Text(com.example.ui.i18n.tr(aiLang, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), color = TextSecondary)
                }
            }
        )
    }

    // ─── DIÁLOGO: VOZ Y LECTURA (LIMPIO, SIN EMOJIS) ──────────────────────────
    if (showVoiceDialog) {
        val voiceLang = com.example.ui.i18n.LocalNexusStrings.current.langCode
        var previewingVoiceId by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showVoiceDialog = false },
            containerColor = SurfaceCard,
            shape = RoundedCornerShape(18.dp),
            title = { Text(com.example.ui.i18n.tr(voiceLang, "Voz y lectura", "Voice & reading", "Stimme & Vorlesen", "Voix et lecture", "Voz e leitura", "Voce e lettura"), color = Color.White, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(com.example.ui.i18n.tr(voiceLang, "Tono de voz", "Voice tone", "Stimmton", "Ton de voix", "Tom de voz", "Tono di voce"), color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0A0A0A))
                            .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                    ) {
                        settingsViewModel.nexusVoices.forEachIndexed { idx, voice ->
                            val isSelected = cartesiaVoiceId == voice.id
                            val isPlayingThis = previewingVoiceId == voice.id && isPreviewPlaying
                            if (idx > 0) {
                                HorizontalDivider(color = DividerColor)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        settingsViewModel.updateCartesiaVoiceId(voice.id)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = voice.displayName,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                    Text(
                                        text = "${voice.gender} · ${voice.description}",
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        previewingVoiceId = voice.id
                                        settingsViewModel.previewVoice(voice.id, context)
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isPlayingThis) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "Escuchar muestra",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Seleccionada",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Velocidad
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(com.example.ui.i18n.tr(voiceLang, "Velocidad", "Speed", "Geschwindigkeit", "Vitesse", "Velocidade", "Velocità"), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text("${"%.1f".format(cartesiaSpeed)}x", color = TextSecondary, fontSize = 12.sp)
                        }
                        Slider(
                            value = cartesiaSpeed,
                            onValueChange = { settingsViewModel.updateCartesiaSpeed(it) },
                            valueRange = 0.5f..2.0f,
                            steps = 14,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color.White,
                                inactiveTrackColor = BorderColor
                            )
                        )
                    }

                    // Volumen
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(com.example.ui.i18n.tr(voiceLang, "Volumen", "Volume", "Lautstärke", "Volume", "Volume", "Volume"), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text("${(cartesiaVolume * 100).toInt().coerceAtMost(150)}%", color = TextSecondary, fontSize = 12.sp)
                        }
                        Slider(
                            value = cartesiaVolume,
                            onValueChange = { settingsViewModel.updateCartesiaVolume(it) },
                            valueRange = 0.2f..1.5f,
                            steps = 12,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color.White,
                                inactiveTrackColor = BorderColor
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(com.example.ui.i18n.tr(voiceLang, "Vibración al iniciar voz", "Haptic feedback on voice start", "Vibration bei Sprachstart", "Vibration au démarrage vocal", "Vibração ao iniciar voz", "Vibrazione all'avvio vocale"), color = Color.White, fontSize = 13.sp)
                        Switch(
                            checked = ttsHapticFeedback,
                            onCheckedChange = { settingsViewModel.toggleTtsHapticFeedback() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = Color.White,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = SurfaceElevated
                            ),
                            modifier = Modifier.scale(0.85f)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showVoiceDialog = false },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) { Text(com.example.ui.i18n.tr(voiceLang, "Listo", "Done", "Fertig", "Terminé", "Pronto", "Fatto"), fontWeight = FontWeight.Bold) }
            }
        )
    }

    // ─── DIÁLOGO: CAMBIAR PIN ──────────────────────────────────────────────────
    if (showChangePinDialog) {
        var newPin by remember { mutableStateOf("") }
        var confirmPin by remember { mutableStateOf("") }
        var pinErr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            containerColor = SurfaceCard,
            shape = RoundedCornerShape(18.dp),
            title = { Text(strings.changePin, color = Color.White, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) { newPin = it; pinErr = "" } },
                        label = { Text(com.example.ui.i18n.tr(lang, "Nuevo PIN (4 dígitos)", "New PIN (4 digits)", "Neue PIN (4 Ziffern)", "Nouveau PIN (4 chiffres)", "Novo PIN (4 dígitos)", "Nuovo PIN (4 cifre)")) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) { confirmPin = it; pinErr = "" } },
                        label = { Text(com.example.ui.i18n.tr(lang, "Confirmar nuevo PIN", "Confirm new PIN", "Neue PIN bestätigen", "Confirmer le nouveau PIN", "Confirmar novo PIN", "Conferma nuovo PIN")) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinErr.isNotEmpty()) {
                        Text(pinErr, color = ErrorColor, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            newPin.length != 4 -> pinErr = com.example.ui.i18n.tr(lang, "El PIN debe tener exactamente 4 dígitos.", "PIN must be exactly 4 digits.", "PIN muss genau 4 Ziffern haben.", "Le PIN doit contenir exactement 4 chiffres.", "O PIN deve ter exatamente 4 dígitos.", "Il PIN deve avere esattamente 4 cifre.")
                            newPin != confirmPin -> pinErr = com.example.ui.i18n.tr(lang, "Los PIN no coinciden.", "PINs do not match.", "PINs stimmen nicht überein.", "Les PIN ne correspondent pas.", "Os PINs não coincidem.", "I PIN non coincidono.")
                            else -> {
                                val digest = java.security.MessageDigest.getInstance("SHA-256")
                                val hash = digest.digest(newPin.toByteArray()).joinToString("") { "%02x".format(it) }
                                val secPrefs = com.example.util.SecurePreferencesHelper.getPrefs(context, "NexusCoreSecEncrypted")
                                secPrefs.edit().putString("pin_hash", hash).apply()
                                showChangePinDialog = false
                                Toast.makeText(context, com.example.ui.i18n.tr(lang, "PIN actualizado correctamente", "PIN updated successfully", "PIN erfolgreich aktualisiert", "PIN mis à jour", "PIN atualizado com sucesso", "PIN aggiornato"), Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) { Text(strings.save, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showChangePinDialog = false }) {
                    Text(strings.cancel, color = TextSecondary)
                }
            }
        )
    }

    // ─── DIÁLOGO: IDIOMA ───────────────────────────────────────────────────────
    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = SurfaceCard,
            shape = RoundedCornerShape(18.dp),
            title = { Text(strings.language, color = Color.White, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    settingsViewModel.availableLanguages.forEach { langPair ->
                        val isSelected = langPair.first == appLanguage
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) SurfaceElevated else Color.Transparent)
                                .clickable {
                                    settingsViewModel.updateAppLanguage(langPair.first)
                                    showLanguageDialog = false
                                    Toast.makeText(context, "${langPair.second}", Toast.LENGTH_SHORT).show()
                                }
                                .padding(vertical = 13.dp, horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = langPair.second,
                                color = if (isSelected) Color.White else TextSecondary,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text(strings.close, color = TextSecondary)
                }
            }
        )
    }

    // ─── DIÁLOGO: TÉRMINOS, PRIVACIDAD Y AVISO CLÍNICO ─────────────────────────
    if (showLegalDialog) {
        AlertDialog(
            onDismissRequest = { showLegalDialog = false },
            containerColor = SurfaceCard,
            shape = RoundedCornerShape(18.dp),
            title = {
                Text(
                    com.example.ui.i18n.tr(lang, "Términos, Privacidad y Aviso Clínico", "Terms, Privacy & Clinical Notice", "Bedingungen, Datenschutz & Hinweis", "Conditions, Confidentialité & Avis", "Termos, Privacidade e Aviso Clínico", "Termini, Privacy e Avviso Clinico"),
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Nexus Studios · Creado y desarrollado por Jhon Arias",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        "Plataforma de asistencia psicológica inteligente, psicoeducación basada en evidencia (TCC, ACT, DBT, EFT, Terapia Sistémica y Apego) y apoyo clínico/académico.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                    Text(
                        "1. De qué SÍ se hace cargo Nexus",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Text(
                        "• Privacidad y protección de datos: tus diarios, expedientes y respaldos locales se protegen con cifrado; tu cuenta y continuidad en la nube se resguardan bajo retención controlada de hasta 6 meses con eliminación automática.\n• Acompañamiento reflexivo basado en evidencia: escucha activa, psicoeducación, escalas orientativas (PHQ-9, GAD-7, etc.) y herramientas de documentación clínica.\n• Transparencia en planes: Plan Personal gratis (25 mensajes/día) y Plan Profesional ($15/mes o $170/año, 100 mensajes/día contando texto y notas de voz).\n• Orientación en crisis: activación de rutas de contención y líneas de ayuda de emergencia ante señales de riesgo vital.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                    Text(
                        "2. De qué NO se hace cargo Nexus (Límites clínicos y legales)",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Text(
                        "• No sustituye psicoterapia presencial, diagnóstico médico/psiquiátrico definitivo ni prescripción farmacológica.\n• No es un servicio de emergencias 24/7: ante ideación suicida activa, autolesiones graves, psicosis aguda o peligro inminente, debes acudir de inmediato a urgencias locales.\n• Responsabilidad del profesional: en el Plan Profesional (grabadora clínica, notas SOAP, expedientes y consentimientos), el psicólogo o estudiante supervisado es el único responsable ético, deontológico y legal del diagnóstico, consentimiento del paciente y tratamiento.\n• Decisiones personales: cada usuario es responsable de las decisiones afectivas, laborales, legales o financieras que tome tras conversar con la IA.\n• Naturaleza de la IA: aunque Nexus verifica sus respuestas, la IA puede presentar imprecisiones y todo criterio clínico crítico debe contrastarse con un profesional humano.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                    Text(
                        "3. Notificaciones y propiedad intelectual",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Text(
                        "Los recordatorios inteligentes cada 4 horas (08:00–22:00) son opcionales y configurables en Ajustes. Todos los derechos de diseño, arquitectura y marca de Nexus Studios pertenecen a su creador y desarrollador, Jhon Arias.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showLegalDialog = false },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) { Text(strings.close, fontWeight = FontWeight.Bold) }
            }
        )
    }

    // ─── DIÁLOGO: BORRAR CONVERSACIONES ────────────────────────────────────────
    if (showClearChatsDialog) {
        AlertDialog(
            onDismissRequest = { showClearChatsDialog = false },
            containerColor = SurfaceCard,
            shape = RoundedCornerShape(18.dp),
            title = { Text("${strings.clearChats}?", color = Color.White, fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    text = com.example.ui.i18n.tr(
                        lang,
                        "Se eliminará tu historial de chats guardado en este dispositivo. Esta acción no se puede deshacer.",
                        "Your chat history stored on this device will be permanently deleted. This action cannot be undone.",
                        "Dein auf diesem Gerät gespeicherter Chatverlauf wird dauerhaft gelöscht.",
                        "Votre historique de discussions sur cet appareil sera définitivement supprimé.",
                        "Seu histórico de conversas neste dispositivo será excluído permanentemente.",
                        "La cronologia delle chat su questo dispositivo verrà eliminata definitivamente."
                    ),
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearChatsDialog = false
                        settingsViewModel.clearChatHistory()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) { Text(strings.delete, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showClearChatsDialog = false }) {
                    Text(strings.cancel, color = TextSecondary)
                }
            }
        )
    }

    // ─── DIÁLOGO: RESTABLECER APLICACIÓN ──────────────────────────────────────
    if (showResetAppDialog) {
        AlertDialog(
            onDismissRequest = { showResetAppDialog = false },
            containerColor = SurfaceCard,
            shape = RoundedCornerShape(18.dp),
            title = { Text("${strings.resetApp}?", color = Color.White, fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    text = com.example.ui.i18n.tr(
                        lang,
                        "Se eliminarán permanentemente todos los datos locales, historial y configuraciones guardadas en este dispositivo.",
                        "All local data, history, and settings stored on this device will be permanently deleted.",
                        "Alle lokalen Daten, Verlauf und Einstellungen auf diesem Gerät werden dauerhaft gelöscht.",
                        "Toutes les données locales, l'historique et les paramètres seront définitivement supprimés.",
                        "Todos os dados locais, histórico e configurações serão excluídos permanentemente.",
                        "Tutti i dati locali, la cronologia e le impostazioni verranno eliminati definitivamente."
                    ),
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetAppDialog = false
                        settingsViewModel.nuclearWipe()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorColor, contentColor = Color.White)
                ) { Text(strings.reset, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showResetAppDialog = false }) {
                    Text(strings.cancel, color = TextSecondary)
                }
            }
        )
    }

    if (showAiVoiceDialog) {
        val voices = listOf(
            "Aoede" to "Aoede · Cálida",
            "Kore" to "Kore · Serena",
            "Leda" to "Leda · Suave",
            "Zephyr" to "Zephyr · Clara",
            "Puck" to "Puck · Ágil",
            "Fenrir" to "Fenrir · Grave",
            "Orus" to "Orus · Firme",
            "Charon" to "Charon · Profunda"
        )
        AlertDialog(
            onDismissRequest = { showAiVoiceDialog = false },
            containerColor = SurfaceCard,
            title = { Text(com.example.ui.i18n.tr(lang, "Voz de tu IA", "AI Voice"), color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    voices.forEach { (id, label) ->
                        val selected = aiVoiceNameState == id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) Color.White else SurfaceElevated)
                                .clickable {
                                    aiVoiceNameState = id
                                    settingsPrefs.edit().putString("ai_voice_name", id).apply()
                                    showAiVoiceDialog = false
                                }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, color = if (selected) Color.Black else Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAiVoiceDialog = false }) { Text(strings.cancel, color = TextSecondary) }
            }
        )
    }

    if (showAiStyleDialog) {
        val styles = listOf(
            "empathetic" to com.example.ui.i18n.tr(lang, "Cálido / Empático", "Warm / Empathetic"),
            "practical" to com.example.ui.i18n.tr(lang, "Directo / Práctico", "Direct / Practical"),
            "analytical" to com.example.ui.i18n.tr(lang, "Analítico / Socrático", "Analytical / Socratic"),
            "clinical" to com.example.ui.i18n.tr(lang, "Clínico profundo", "Deep clinical")
        )
        AlertDialog(
            onDismissRequest = { showAiStyleDialog = false },
            containerColor = SurfaceCard,
            title = { Text(com.example.ui.i18n.tr(lang, "Estilo de trato", "AI Style"), color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    styles.forEach { (id, label) ->
                        val selected = aiStyleState == id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) Color.White else SurfaceElevated)
                                .clickable {
                                    aiStyleState = id
                                    settingsPrefs.edit().putString("ai_style", id).apply()
                                    showAiStyleDialog = false
                                }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, color = if (selected) Color.Black else Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAiStyleDialog = false }) { Text(strings.cancel, color = TextSecondary) }
            }
        )
    }

    if (showMemoryEditorDialog) {
        val memService = remember { com.example.clinical.ClinicalMemoryService(context) }
        var memList by remember { mutableStateOf<List<com.example.database.LongTermMemory>>(emptyList()) }
        var dossiers by remember { mutableStateOf(com.example.clinical.CaseDossierStore.loadAll(context)) }
        var newMemText by remember { mutableStateOf("") }
        LaunchedEffect(showMemoryEditorDialog) {
            memList = memService.getAllMemories()
            dossiers = com.example.clinical.CaseDossierStore.loadAll(context)
        }
        AlertDialog(
            onDismissRequest = { showMemoryEditorDialog = false },
            containerColor = SurfaceCard,
            title = { Text(com.example.ui.i18n.tr(lang, "Memoria de tu IA", "AI Memory"), color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                    OutlinedTextField(
                        value = newMemText,
                        onValueChange = { newMemText = it },
                        label = { Text(com.example.ui.i18n.tr(lang, "Añadir recuerdo", "Add memory"), fontSize = 11.sp) },
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val clean = newMemText.trim()
                            if (clean.isNotEmpty()) {
                                settingsScope.launch {
                                    memService.storeInsight("nota", clean)
                                    memList = memService.getAllMemories()
                                }
                                newMemText = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(com.example.ui.i18n.tr(lang, "Guardar recuerdo", "Save memory"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    if (dossiers.isNotEmpty()) {
                        Text(com.example.ui.i18n.tr(lang, "Expedientes (2 voces)", "2-voice dossiers"), color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        dossiers.forEach { d ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SurfaceElevated)
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${d.otherPersonName} · ${d.relationship}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(d.summary, color = TextSecondary, fontSize = 10.sp, maxLines = 3)
                                }
                                IconButton(onClick = {
                                    com.example.clinical.CaseDossierStore.deleteByName(context, d.otherPersonName)
                                    dossiers = com.example.clinical.CaseDossierStore.loadAll(context)
                                }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    Text("${com.example.ui.i18n.tr(lang, "Recuerdos", "Memories")} (${memList.size})", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    memList.take(25).forEach { m ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(SurfaceElevated)
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.category.uppercase(), color = TextTertiary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(m.content, color = Color.White, fontSize = 11.sp)
                            }
                            IconButton(onClick = {
                                settingsScope.launch {
                                    memService.deleteMemory(m.id)
                                    memList = memService.getAllMemories()
                                }
                            }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showMemoryEditorDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) { Text(com.example.ui.i18n.tr(lang, "Cerrar", "Close"), fontWeight = FontWeight.Bold) }
            }
        )
    }

    // ─── DIÁLOGO: ACCESO ADMINISTRADOR ─────────────────────────────────────────
    if (showAdminKeyDialog) {
        val admLang = com.example.ui.i18n.LocalNexusStrings.current.langCode
        var adminKey by remember { mutableStateOf("") }
        val scope = rememberCoroutineScope()
        AlertDialog(
            onDismissRequest = { showAdminKeyDialog = false },
            containerColor = SurfaceCard,
            shape = RoundedCornerShape(18.dp),
            title = { Text(stringResource(R.string.admin_verification), color = TextPrimary, fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = adminKey,
                    onValueChange = { adminKey = it },
                    label = { Text(com.example.ui.i18n.tr(admLang, "Clave de administrador", "Admin key", "Admin-Schlüssel", "Clé administrateur", "Chave de administrador", "Chiave admin")) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val adminService = AdminPaymentService(context)
                            adminService.saveAdminApiKey(adminKey)
                            val valid = adminService.verifyAdminKey(adminKey)
                            if (valid) {
                                showAdminKeyDialog = false
                                onNavigateToAdmin()
                            } else {
                                Toast.makeText(context, com.example.ui.i18n.tr(admLang, "Clave inválida", "Invalid key", "Ungültiger Schlüssel", "Clé invalide", "Chave inválida", "Chiave non valida"), Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) { Text(com.example.ui.i18n.tr(admLang, "Verificar", "Verify", "Prüfen", "Vérifier", "Verificar", "Verifica"), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showAdminKeyDialog = false }) {
                    Text(com.example.ui.i18n.tr(admLang, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            color = TextTertiary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(start = 4.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceCard)
                .border(1.dp, BorderColor, RoundedCornerShape(16.dp)),
            content = content
        )
    }
}

@Composable
fun SettingsRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    showArrow: Boolean = true,
    onClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
        if (showArrow) {
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = Color.White,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SurfaceElevated
            ),
            modifier = Modifier.scale(0.85f)
        )
    }
}

@Composable
fun SettingDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 50.dp)
            .height(1.dp)
            .background(DividerColor)
    )
}
