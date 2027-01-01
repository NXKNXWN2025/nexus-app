package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.ChatViewModel
import com.example.ai.TestViewModel
import com.example.ui.theme.*
import kotlinx.coroutines.launch

enum class AppWorkspaceMode(val key: String, val label: String) {
    PERSONAL("personal", "Personal"),
    PROFESSIONAL("professional", "Profesional")
}

private data class NavTab(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val requiresDeluxe: Boolean = false
)

private val PERSONAL_TABS = listOf(
    NavTab("chat", "Nexus", Icons.Default.ChatBubbleOutline),
    NavTab("wellness", "Bienestar", Icons.Default.Spa),
    NavTab("progress", "Progreso", Icons.Default.Timeline),
    NavTab("settings", "Ajustes", Icons.Default.Settings)
)

private val PROFESSIONAL_TABS = listOf(
    NavTab("chat", "Copiloto", Icons.Default.ChatBubbleOutline),
    NavTab("tests", "Evaluación", Icons.Default.Assignment),
    NavTab("pro_tools", "Suite Pro", Icons.Default.MedicalServices),
    NavTab("records", "Pacientes", Icons.Default.FolderShared),
    NavTab("settings", "Ajustes", Icons.Default.Settings)
)

@Composable
fun MainScreen(
    subscriptionManager: com.example.billing.SubscriptionManager,
    onLock: () -> Unit,
    onNavigateToSubscription: () -> Unit,
    onNavigateToAdmin: () -> Unit,
    onNavigateToAuth: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE) }

    var workspaceMode by remember {
        val saved = prefs.getString("workspace_mode", null)
        mutableStateOf(
            if (saved == AppWorkspaceMode.PROFESSIONAL.key) AppWorkspaceMode.PROFESSIONAL
            else AppWorkspaceMode.PERSONAL
        )
    }
    var showModeOnboarding by remember {
        mutableStateOf(!prefs.contains("workspace_mode"))
    }
    var currentTabId by remember { mutableStateOf("chat") }
    var wellnessSubTab by remember { mutableIntStateOf(0) } // 0: Zen, 1: Pulso

    val isKeyboardOpen = WindowInsets.ime.asPaddingValues().calculateBottomPadding() > 0.dp
    val testViewModel: TestViewModel = viewModel()
    val chatViewModel: ChatViewModel = viewModel()
    val settingsViewModel: com.example.ui.settings.SettingsViewModel = viewModel()
    val appLanguage by settingsViewModel.appLanguage.collectAsState()
    val isPremium by subscriptionManager.isPremium.collectAsState()
    var showBlockedDialog by remember { mutableStateOf(false) }
    var blockedFeatureName by remember { mutableStateOf("") }
    var showClinicalConsent by remember {
        mutableStateOf(!prefs.getBoolean("consent_accepted_v1", false))
    }
    var updateInfo by remember { mutableStateOf<com.example.utils.AppUpdateInfo?>(null) }
    var updateBannerDismissed by remember { mutableStateOf(false) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    val updateScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        updateInfo = com.example.utils.CrashReporter.checkAppUpdate()
    }

    fun setWorkspaceMode(mode: AppWorkspaceMode) {
        if (mode == AppWorkspaceMode.PROFESSIONAL && !isPremium) {
            blockedFeatureName = com.example.ui.i18n.tr(
                appLanguage,
                "Espacio Profesional (DSM-5-TR, escalas y expedientes)",
                "Professional Space (DSM-5-TR, scales & patient records)",
                "Professioneller Bereich (DSM-5-TR, Skalen & Akten)",
                "Espace Professionnel (DSM-5-TR, échelles et dossiers)",
                "Espaço Profissional (DSM-5-TR, escalas e prontuários)",
                "Spazio Professionale (DSM-5-TR, scale e cartelle)"
            )
            showBlockedDialog = true
            return
        }
        workspaceMode = mode
        prefs.edit().putString("workspace_mode", mode.key).apply()
        showModeOnboarding = false
        currentTabId = "chat"
    }

    LaunchedEffect(isPremium) {
        if (!isPremium && workspaceMode == AppWorkspaceMode.PROFESSIONAL) {
            workspaceMode = AppWorkspaceMode.PERSONAL
            prefs.edit().putString("workspace_mode", AppWorkspaceMode.PERSONAL.key).apply()
            currentTabId = "chat"
        }
    }

    com.example.ui.i18n.ProvideNexusStrings(languageCode = appLanguage) {
    val strings = com.example.ui.i18n.LocalNexusStrings.current
    val activeTabs = if (workspaceMode == AppWorkspaceMode.PERSONAL) {
        listOf(
            NavTab("chat", strings.tabChat, Icons.Default.ChatBubbleOutline),
            NavTab("wellness", strings.tabWellness, Icons.Default.Spa),
            NavTab("progress", strings.tabProgress, Icons.Default.Timeline),
            NavTab("settings", strings.tabSettings, Icons.Default.Settings)
        )
    } else {
        listOf(
            NavTab("chat", strings.tabCopilot, Icons.Default.ChatBubbleOutline),
            NavTab("tests", strings.tabEvaluation, Icons.Default.Assignment),
            NavTab("pro_tools", strings.tabProSuite, Icons.Default.MedicalServices),
            NavTab("records", strings.tabPatients, Icons.Default.FolderShared),
            NavTab("settings", strings.tabSettings, Icons.Default.Settings)
        )
    }

    Scaffold(
        topBar = {
            // Subtle, ultra-compact workspace mode bar so users can switch Personal <-> Profesional in 1 tap
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BgPrimary)
                    .statusBarsPadding()
            ) {
                val activeUpdate = updateInfo
                if (activeUpdate != null && activeUpdate.forceUpdate) {
                    val fCtx = LocalContext.current
                    val currentVer = runCatching { com.example.BuildConfig.VERSION_NAME }.getOrDefault("1.0.1")
                    androidx.compose.ui.window.Dialog(
                        onDismissRequest = {},
                        properties = androidx.compose.ui.window.DialogProperties(
                            dismissOnBackPress = false,
                            dismissOnClickOutside = false,
                            usePlatformDefaultWidth = false
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black)
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Spacer(Modifier.height(12.dp))
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Icon(
                                    imageVector = Icons.Default.SystemUpdate,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(60.dp)
                                )
                                Text(
                                    text = com.example.ui.i18n.tr(
                                        appLanguage,
                                        "Actualización obligatoria",
                                        "Update required",
                                        "Update erforderlich",
                                        "Mise à jour obligatoire",
                                        "Atualização obrigatória",
                                        "Aggiornamento obbligatorio"
                                    ),
                                    color = Color.White,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "v$currentVer  →  v${activeUpdate.latestVersion}",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = activeUpdate.releaseNotes.ifBlank {
                                        com.example.ui.i18n.tr(
                                            appLanguage,
                                            "Para seguir usando Nexus con seguridad, descarga e instala la nueva versión sobre tu app actual sin perder tus datos.",
                                            "To keep using Nexus safely, download and install the latest version over your current app.",
                                            "Lade die neueste Version herunter und installiere sie über deine aktuelle App.",
                                            "Téléchargez et installez la dernière version par-dessus votre application actuelle.",
                                            "Baixe e instale a nova versão sobre seu app atual sem perder seus dados.",
                                            "Scarica e installa l'ultima versione sopra la tua app attuale."
                                        )
                                    },
                                    color = Color(0xFFC8C8C8),
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    enabled = !isDownloadingUpdate,
                                    onClick = {
                                        updateScope.launch {
                                            isDownloadingUpdate = true
                                            val (_, msg) = com.example.utils.CrashReporter.downloadAndInstallOrOpen(
                                                fCtx,
                                                activeUpdate.downloadUrl
                                            )
                                            isDownloadingUpdate = false
                                            android.widget.Toast.makeText(fCtx, msg, android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(52.dp)
                                ) {
                                    Text(
                                        text = if (isDownloadingUpdate)
                                            com.example.ui.i18n.tr(appLanguage, "Descargando...", "Downloading...", "Lädt...", "Téléchargement...", "Baixando...", "Download...")
                                        else
                                            com.example.ui.i18n.tr(appLanguage, "Actualizar ahora", "Update now", "Jetzt aktualisieren", "Mettre à jour", "Atualizar agora", "Aggiorna ora"),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                }
                                TextButton(onClick = {
                                    updateScope.launch {
                                        updateInfo = com.example.utils.CrashReporter.checkAppUpdate()
                                    }
                                }) {
                                    Text(
                                        text = com.example.ui.i18n.tr(appLanguage, "Comprobar de nuevo", "Check again", "Erneut prüfen", "Vérifier à nouveau", "Verificar novamente", "Controlla di nuovo"),
                                        color = Color.White.copy(alpha = 0.72f),
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                } else if (activeUpdate != null && !updateBannerDismissed) {
                    val uCtx = LocalContext.current
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = com.example.ui.i18n.tr(
                                    appLanguage,
                                    "Nueva versión ${activeUpdate.latestVersion} disponible",
                                    "Version ${activeUpdate.latestVersion} available",
                                    "Version ${activeUpdate.latestVersion} verfügbar",
                                    "Version ${activeUpdate.latestVersion} disponible",
                                    "Versão ${activeUpdate.latestVersion} disponível",
                                    "Versione ${activeUpdate.latestVersion} disponibile"
                                ),
                                color = Color.Black,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            if (activeUpdate.releaseNotes.isNotBlank()) {
                                Text(
                                    text = activeUpdate.releaseNotes,
                                    color = Color(0xFF333333),
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black)
                                .clickable {
                                    val i = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(activeUpdate.downloadUrl))
                                    i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                    runCatching { uCtx.startActivity(i) }
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = com.example.ui.i18n.tr(appLanguage, "Actualizar", "Update", "Aktualisieren", "Mettre à jour", "Atualizar", "Aggiorna"),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = Color.Black,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { updateBannerDismissed = true }
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (workspaceMode == AppWorkspaceMode.PROFESSIONAL) "Nexus ${strings.professional}" else "Nexus",
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.2).sp
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceCard)
                            .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                            .padding(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppWorkspaceMode.entries.forEach { mode ->
                            val selected = workspaceMode == mode
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) TextPrimary else Color.Transparent)
                                    .clickable { if (!selected) setWorkspaceMode(mode) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (mode == AppWorkspaceMode.PERSONAL) strings.personal else strings.professional,
                                    color = if (selected) BgPrimary else TextSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = DividerColor, thickness = 0.8.dp)
            }
        },
        bottomBar = {
            if (!isKeyboardOpen) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BgSecondary)
                ) {
                    HorizontalDivider(color = BorderColor, thickness = 1.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        activeTabs.forEach { tab ->
                            val selected = currentTabId == tab.id
                            val isLocked = tab.requiresDeluxe && !isPremium
                            val contentColor by animateColorAsState(
                                targetValue = when {
                                    selected -> TextPrimary
                                    isLocked -> TextTertiary
                                    else -> TextSecondary
                                },
                                label = "navColor"
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) SurfaceElevated else Color.Transparent)
                                    .border(
                                        width = if (selected) 1.dp else 0.dp,
                                        color = if (selected) BorderColor else Color.Transparent,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        if (isLocked) {
                                            blockedFeatureName = "Bienestar (Zen y Pulso)"
                                            showBlockedDialog = true
                                        } else {
                                            currentTabId = tab.id
                                        }
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(contentAlignment = Alignment.TopEnd) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        tint = contentColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    if (isLocked) {
                                        Box(
                                            modifier = Modifier
                                                .offset(x = 5.dp, y = (-3).dp)
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(AccentDeluxe)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = tab.label,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = contentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        containerColor = BgPrimary,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (currentTabId) {
                "chat" -> ConsoleScreen(
                    onSecureLock = onLock,
                    viewModel = chatViewModel,
                    isProfessionalMode = workspaceMode == AppWorkspaceMode.PROFESSIONAL
                )
                "wellness" -> PersonalWellnessScreen(
                    onSendToChat = { prompt ->
                        chatViewModel.sendMessage(prompt)
                        currentTabId = "chat"
                    },
                    onStartContactTherapy = { name, relation, issues ->
                        chatViewModel.startContactTherapySession(name, relation, issues)
                        currentTabId = "chat"
                    }
                )
                "progress" -> PersonalProgressScreen(
                    chatViewModel = chatViewModel
                )
                "records" -> PatientsDirectoryScreen(
                    testViewModel = testViewModel,
                    onNavigateToTests = { currentTabId = "tests" }
                )
                "tests" -> TestScreen(viewModel = testViewModel)
                "pro_tools" -> ProfessionalToolsHubScreen()
                "settings" -> SettingsScreen(
                    onLock = onLock,
                    onNavigateToSubscription = onNavigateToSubscription,
                    onNavigateToAdmin = onNavigateToAdmin,
                    onNavigateToAuth = onNavigateToAuth,
                    subscriptionManager = subscriptionManager,
                    isProfessionalMode = workspaceMode == AppWorkspaceMode.PROFESSIONAL
                )
            }
        }
    }

    // First-launch Workspace Mode selector dialog
    if (showModeOnboarding) {
        AlertDialog(
            onDismissRequest = { setWorkspaceMode(AppWorkspaceMode.PERSONAL) },
            containerColor = SurfaceCard,
            shape = RoundedCornerShape(22.dp),
            title = {
                Column {
                    NexusLabel("BIENVENIDO A NEXUS", active = true)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "¿Cómo vas a usar la app?",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Elige tu espacio principal. Podrás cambiar entre ambos en cualquier momento con un toque.",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    WorkspaceChoiceCard(
                        title = "Espacio Personal",
                        description = "Acompañamiento emocional diario, respiración Zen, seguimiento personal y chat claro sin jerga clínica.",
                        icon = Icons.Outlined.Person,
                        accent = Color.White,
                        onClick = { setWorkspaceMode(AppWorkspaceMode.PERSONAL) }
                    )
                    WorkspaceChoiceCard(
                        title = "Espacio Profesional y Estudiantes",
                        description = "Suite para psicólogos: DSM-5-TR (Texto Revisado), CIE-11, EEM, informes SOAP, baremos, simulador y expedientes.",
                        icon = Icons.Outlined.MedicalServices,
                        accent = Color.White,
                        onClick = { setWorkspaceMode(AppWorkspaceMode.PROFESSIONAL) }
                    )
                }
            },
            confirmButton = {}
        )
    }

    if (showBlockedDialog) {
        AlertDialog(
            onDismissRequest = { showBlockedDialog = false },
            containerColor = SurfaceCard,
            shape = RoundedCornerShape(20.dp),
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = AccentDeluxe,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = com.example.ui.i18n.tr(strings.langCode, "Acceso Profesional", "Professional Access", "Professioneller Zugang", "Accès Professionnel", "Acesso Profissional", "Accesso Professionale"),
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Text(
                    text = com.example.ui.i18n.tr(
                        strings.langCode,
                        "$blockedFeatureName forma parte del Plan Profesional. Actualiza tu plan para desbloquear todas las funciones clínicas.",
                        "$blockedFeatureName is part of the Professional Plan. Upgrade your plan to unlock all clinical features.",
                        "$blockedFeatureName ist Teil des Professionellen Tarifs. Upgrade deinen Tarif für alle klinischen Funktionen.",
                        "$blockedFeatureName fait partie du Forfait Professionnel. Mettez à niveau votre forfait pour tout débloquer.",
                        "$blockedFeatureName faz parte do Plano Profissional. Atualize seu plano para desbloquear todos os recursos.",
                        "$blockedFeatureName fa parte del Piano Professionale. Aggiorna il tuo piano per sbloccare tutte le funzioni."
                    ),
                    color = TextSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockedDialog = false
                        onNavigateToSubscription()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TextPrimary,
                        contentColor = BgPrimary
                    )
                ) {
                    Text(com.example.ui.i18n.tr(strings.langCode, "Ver Planes", "View Plans", "Tarife ansehen", "Voir les forfaits", "Ver Planos", "Vedi Piani"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockedDialog = false }) {
                    Text(com.example.ui.i18n.tr(strings.langCode, "Ahora no", "Not now", "Nicht jetzt", "Pas maintenant", "Agora não", "Non ora"), color = TextSecondary)
                }
            }
        )
    }

    // Aviso clínico y de privacidad (una sola vez al primer ingreso)
    if (showClinicalConsent && !showModeOnboarding) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = SurfaceCard,
            shape = RoundedCornerShape(18.dp),
            title = {
                Text(
                    text = strings.consentTitle,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp
                )
            },
            text = {
                Text(
                    text = strings.consentBody,
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        prefs.edit().putBoolean("consent_accepted_v1", true).apply()
                        showClinicalConsent = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color.Black
                    )
                ) {
                    Text(strings.consentAccept, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
    } // end ProvideNexusStrings
}

@Composable
private fun WorkspaceChoiceCard(
    title: String,
    description: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceElevated)
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(4.dp))
            Text(description, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}
