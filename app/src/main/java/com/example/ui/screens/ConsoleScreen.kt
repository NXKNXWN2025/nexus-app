package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Waves
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.documentfile.provider.DocumentFile
import android.net.Uri
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.ai.ChatMessage
import com.example.ai.ChatViewModel
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.*
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import java.io.File

@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ConsoleScreen(
    paddingValues: PaddingValues = PaddingValues(0.dp),
    onSecureLock: () -> Unit,
    viewModel: ChatViewModel = viewModel(),
    settingsViewModel: SettingsViewModel = viewModel(),
    isProfessionalMode: Boolean = false
) {
    val messages by viewModel.messages.collectAsState()
    val threads by viewModel.threads.collectAsState()
    val context = LocalContext.current
    val hapticFeedback = androidx.compose.ui.platform.LocalHapticFeedback.current
    val currentThreadId by viewModel.currentThreadId.collectAsState()
    val isTyping by viewModel.isTyping.collectAsState()
    val userName by settingsViewModel.userName.collectAsState()
    val profileImagePath by settingsViewModel.profileImagePath.collectAsState()
    val isRecording by viewModel.isRecording.collectAsState()
    val isLiveMode by viewModel.isLiveMode.collectAsState()
    val isLiveConnecting by viewModel.isLiveConnecting.collectAsState()
    val isLiveReconnecting by viewModel.isLiveReconnecting.collectAsState()
    val isLiveMuted by viewModel.isLiveMuted.collectAsState()
    val isAiSpeakingLive by viewModel.isAiSpeakingLive.collectAsState()
    val liveVisualState by viewModel.liveVisualState.collectAsState()
    val liveStatus by viewModel.liveStatus.collectAsState()
    val liveSessionTitle by viewModel.liveSessionTitle.collectAsState()
    val aiAssistantName by viewModel.aiAssistantName.collectAsState()
    val aiVoiceName by viewModel.aiVoiceName.collectAsState()
    val liveUserTranscript by viewModel.liveUserTranscript.collectAsState()
    val liveAiTranscript by viewModel.liveAiTranscript.collectAsState()
    val liveError by viewModel.liveError.collectAsState()
    val isLiveCameraEnabled by viewModel.isLiveCameraEnabled.collectAsState()
    val useFrontLiveCamera by viewModel.useFrontLiveCamera.collectAsState()
    val crisisBannerVisible by viewModel.crisisBannerVisible.collectAsState()
    val isMediationMode by viewModel.isMediationMode.collectAsState()
    val otherPersonName by viewModel.otherPersonName.collectAsState()
    val relationshipContext by viewModel.relationshipContext.collectAsState()
    val debateListenMode by viewModel.debateListenMode.collectAsState()
    val speakerSelectionMode by viewModel.speakerSelectionMode.collectAsState()
    val detectedSpeakerLabel by viewModel.detectedSpeakerLabel.collectAsState()
    val isCalibratingVoice by viewModel.isCalibratingVoice.collectAsState()
    val calibrationProgress by viewModel.calibrationProgress.collectAsState()
    val calibrationStatusMessage by viewModel.calibrationStatusMessage.collectAsState()
    val hasVoiceCalibration by viewModel.hasVoiceCalibration.collectAsState()
    val debateTensionLevel by viewModel.debateTensionLevel.collectAsState()
    val calmPauseSecondsRemaining by viewModel.calmPauseSecondsRemaining.collectAsState()
    val thoughtAnalysisResult by viewModel.thoughtAnalysisResult.collectAsState()
    val isAnalyzingThoughts by viewModel.isAnalyzingThoughts.collectAsState()
    val realSoapResult by viewModel.realSoapResult.collectAsState()
    val isGeneratingSoap by viewModel.isGeneratingSoap.collectAsState()
    val rmsLevel by viewModel.rmsLevel.collectAsState()
    val isAudioPlaying by viewModel.isAudioPlaying.collectAsState()
    val speakingMessageId by viewModel.speakingMessageId.collectAsState()
    val loadingAudioMessageId by viewModel.loadingAudioMessageId.collectAsState()
    val socraticMirrorEnabled by viewModel.socraticMirrorEnabled.collectAsState()
    val vocalProsodyLabel by viewModel.vocalProsodyLabel.collectAsState()
    val showQuotaLimitAlert by viewModel.showQuotaLimitAlert.collectAsState()
    var drawerSearch by remember { mutableStateOf("") }
    var showInChatSearch by remember { mutableStateOf(false) }
    var inChatSearchQuery by remember { mutableStateOf("") }
    var showEditLastDialog by remember { mutableStateOf(false) }
    var editLastDraft by remember { mutableStateOf("") }
    var renameThreadTarget by remember { mutableStateOf<com.example.ai.ChatThread?>(null) }
    var renameThreadDraft by remember { mutableStateOf("") }

    val audioPermissionState = com.google.accompanist.permissions.rememberPermissionState(
        android.Manifest.permission.RECORD_AUDIO
    )
    val aureaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted: Boolean ->
        if (granted) {
            com.example.util.NexusSoundEngine.playLiveConnect(context)
            viewModel.startLiveSession()
        } else {
            android.widget.Toast.makeText(
                context,
                "Activa el micrófono para hablar en Nexus Live.",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }

    val launchNexusLive: () -> Unit = {
        hapticFeedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        viewModel.stopAudio()
        val micGranted = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.RECORD_AUDIO
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (micGranted) {
            com.example.util.NexusSoundEngine.playLiveConnect(context)
            viewModel.startLiveSession()
        } else {
            aureaPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(Unit) {
        com.example.util.NexusSoundEngine.playAppOpen(context)
    }

    var inputText by remember { mutableStateOf("") }
    var selectedFiles by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val appendSelectedUris: (List<Uri>) -> Unit = { uris ->
        val merged = (selectedFiles + uris).distinctBy { it.toString() }.take(15)
        if (selectedFiles.size + uris.size > 15) {
            android.widget.Toast.makeText(context, "Puedes adjuntar hasta 15 archivos por mensaje.", android.widget.Toast.LENGTH_SHORT).show()
        }
        selectedFiles = merged
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(15)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            appendSelectedUris(uris)
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        if (success && pendingCameraUri != null) {
            appendSelectedUris(listOf(pendingCameraUri!!))
        }
    }

    val cameraPermissionState = com.google.accompanist.permissions.rememberPermissionState(
        android.Manifest.permission.CAMERA
    )

    val multimodalFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) {}
            }
            appendSelectedUris(uris)
        }
    }

    val dispatchSelectedMessage: () -> Unit = {
        val txt = inputText.trim()
        val files = selectedFiles
        if (txt.isNotBlank() || files.isNotEmpty()) {
            val commandCandidate = if (files.isEmpty()) txt else ""
            when (commandCandidate) {
                "/clear" -> viewModel.clear()
                "/secure" -> onSecureLock()
                "/test" -> viewModel.runNexusDiagnosticTest()
                else -> {
                    if (files.isNotEmpty()) {
                        val pendingItems = files.take(15).map { uri ->
                            val isNetwork = uri.toString().startsWith("http")
                            val doc = if (isNetwork) null else DocumentFile.fromSingleUri(context, uri)
                            val filename = if (isNetwork) "Imagen_URL" else (doc?.name ?: uri.lastPathSegment ?: "Archivo")
                            val mimeType = if (isNetwork) "image/png" else (doc?.type ?: context.contentResolver.getType(uri) ?: "application/octet-stream")
                            com.example.ai.PendingAttachmentItem(
                                uri = uri.toString(),
                                mimeType = mimeType,
                                name = filename
                            )
                        }
                        val fallbackMsg = if (pendingItems.size > 1) {
                            "He adjuntado ${pendingItems.size} archivos."
                        } else {
                            "He adjuntado un archivo."
                        }
                        viewModel.sendMessageWithAttachments(
                            text = if (txt.isNotBlank()) txt else fallbackMsg,
                            attachments = pendingItems
                        )
                    } else {
                        viewModel.sendMessage(txt)
                    }
                }
            }
            inputText = ""
            selectedFiles = emptyList()
        }
    }
    
    var showVozSesionPanel by remember { mutableStateOf(false) }
    var soapReportText by remember { mutableStateOf("") }
    
    var isRecordingLocked by remember { mutableStateOf(false) }
    var dragOffsetY by remember { mutableStateOf(0f) }
    var dragOffsetX by remember { mutableStateOf(0f) }
    var recordingSeconds by remember { mutableStateOf(0) }
    
    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSeconds = 0
            while (isRecording) {
                kotlinx.coroutines.delay(1000L)
                recordingSeconds++
            }
        }
    }
    val formattedTime = String.format("%02d:%02d", recordingSeconds / 60, recordingSeconds % 60)
    
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val inAppNotification by viewModel.inAppNotification.collectAsState()

    Box(modifier = Modifier.fillMaxSize()) {
        // Instagram-styled In-App Floating Notification Pill (Monochrome & Animated Particle Nucleus)
        androidx.compose.animation.AnimatedVisibility(
            visible = inAppNotification.isVisible,
            enter = androidx.compose.animation.slideInVertically(
                initialOffsetY = { -it },
                animationSpec = tween(600, easing = FastOutSlowInEasing)
            ) + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.slideOutVertically(
                targetOffsetY = { -it },
                animationSpec = tween(400, easing = FastOutSlowInEasing)
            ) + androidx.compose.animation.fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 8.dp, start = 14.dp, end = 14.dp)
                .zIndex(99f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .clip(RoundedCornerShape(30.dp))
                    .background(Color(0xFF0C0C10))
                    .border(1.2.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(30.dp))
                    .clickable { viewModel.dismissInAppNotification() }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Custom animated nucleus inside
                Box(modifier = Modifier.size(32.dp)) {
                    BlackNucleusWithWhiteParticles(modifier = Modifier.fillMaxSize())
                }
                
                Spacer(modifier = Modifier.width(12.dp))
                
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = inAppNotification.title,
                        color = Color.White,
                        style = Typography.bodySmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = inAppNotification.body,
                        color = Color.LightGray,
                        style = Typography.labelSmall.copy(
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        ),
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                
                Spacer(modifier = Modifier.width(8.dp))
                
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss",
                    tint = Color.Gray,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable { viewModel.dismissInAppNotification() }
                )
            }
        }

        ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color(0xFF0A0A0D),
                drawerContentColor = Color.White,
                modifier = Modifier
                    .width(316.dp)
                    .border(
                        width = 0.75.dp,
                        color = Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp)
                    ),
                drawerShape = RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp)
            ) {
                val dStrings = com.example.ui.i18n.LocalNexusStrings.current
                val dLang = dStrings.langCode
                val authMgr = remember(context) { com.example.auth.AuthManager(context) }
                val drawerUserName = remember(context) {
                    authMgr.getCurrentName().ifBlank {
                        com.example.ui.i18n.tr(dLang, "Mi cuenta", "My account", "Mein Konto", "Mon compte", "Minha conta", "Il mio account")
                    }
                }
                val drawerIsPro = remember(context) {
                    context.getSharedPreferences("nexus_subscription", android.content.Context.MODE_PRIVATE)
                        .getBoolean("is_premium", false)
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    // Cabecera limpia estilo Apple (sin repetir marca ni símbolos)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dStrings.conversations,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.2).sp
                        )
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(0.75.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                                .clickable {
                                    com.example.util.NexusSoundEngine.playSoftTap(context)
                                    scope.launch { drawerState.close() }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cerrar",
                                tint = Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    // Buscador estilo Apple pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF141418))
                            .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.42f),
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (drawerSearch.isEmpty()) {
                                Text(
                                    text = com.example.ui.i18n.tr(dLang, "Buscar conversaciones...", "Search conversations...", "Chats suchen...", "Rechercher...", "Buscar conversas...", "Cerca chat..."),
                                    color = Color.White.copy(alpha = 0.38f),
                                    fontSize = 13.5.sp
                                )
                            }
                            BasicTextField(
                                value = drawerSearch,
                                onValueChange = { drawerSearch = it },
                                singleLine = true,
                                textStyle = androidx.compose.ui.text.TextStyle(
                                    color = Color.White,
                                    fontSize = 13.5.sp
                                ),
                                cursorBrush = SolidColor(Color.White),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (drawerSearch.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Limpiar",
                                tint = Color.White.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { drawerSearch = "" }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Acciones principales estilo Apple: Nuevo chat + Nexus Live
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        // 1. Nuevo chat (CTA blanco limpio)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .clickable {
                                    com.example.util.NexusSoundEngine.playSoftTap(context)
                                    viewModel.createNewThread()
                                    scope.launch { drawerState.close() }
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = com.example.ui.i18n.tr(dLang, "Nuevo chat", "New chat", "Neuer Chat", "Nouveau chat", "Novo chat", "Nuova chat"),
                                color = Color.Black,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        // 2. Nexus Live (tarjeta frosted estilo Apple — 1 toque abre Nexus Live directo)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color(0xFF191920), Color(0xFF131317))
                                    )
                                )
                                .border(0.8.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(14.dp))
                                .clickable {
                                    scope.launch { drawerState.close() }
                                    launchNexusLive()
                                }
                                .padding(horizontal = 12.dp, vertical = 11.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .border(0.75.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GraphicEq,
                                    contentDescription = "Nexus Live",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(11.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = com.example.ui.i18n.tr(dLang, "Voz en vivo", "Live Voice", "Live-Stimme", "Voix en direct", "Voz ao vivo", "Voce live"),
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.85f))
                                    )
                                }
                                Text(
                                    text = com.example.ui.i18n.tr(dLang, "Conversación en tiempo real", "Real-time conversation", "Echtzeit-Gespräch", "Conversation en direct", "Conversa em tempo real", "Conversazione in tempo reale"),
                                    color = Color.White.copy(alpha = 0.52f),
                                    fontSize = 11.5.sp
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.40f),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // 3. Espejo Socrático compacto estilo iOS Settings
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF121216))
                                .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White.copy(alpha = 0.08f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Balance,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.82f),
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = com.example.ui.i18n.tr(dLang, "Espejo Socrático", "Socratic Mirror"),
                                        color = Color.White,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = com.example.ui.i18n.tr(dLang, "Puntos ciegos y reflexión", "Blind spots & reflection"),
                                        color = Color.White.copy(alpha = 0.46f),
                                        fontSize = 10.5.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                            Switch(
                                checked = socraticMirrorEnabled,
                                onCheckedChange = {
                                    com.example.util.NexusSoundEngine.playSoftTap(context)
                                    viewModel.setSocraticMirrorEnabled(it)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.Black,
                                    checkedTrackColor = Color.White,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = Color(0xFF28282E),
                                    uncheckedBorderColor = Color.Transparent
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.07f), thickness = 0.75.dp)

                    val filteredThreads = remember(threads, drawerSearch) {
                        val q = drawerSearch.trim()
                        if (q.isEmpty()) threads
                        else threads.filter { thread ->
                            thread.title.contains(q, ignoreCase = true) ||
                                thread.messages.any { it.text.contains(q, ignoreCase = true) }
                        }
                    }

                    val nowMs = remember(filteredThreads) { System.currentTimeMillis() }
                    val oneDayMs = 24L * 60L * 60L * 1000L
                    val pinnedThreads = remember(filteredThreads) { filteredThreads.filter { it.isPinned } }
                    val unpinnedThreads = remember(filteredThreads) { filteredThreads.filter { !it.isPinned } }
                    val todayThreads = remember(unpinnedThreads, nowMs) { unpinnedThreads.filter { nowMs - it.timestamp < oneDayMs } }
                    val weekThreads = remember(unpinnedThreads, nowMs) { unpinnedThreads.filter { nowMs - it.timestamp in oneDayMs until (7L * oneDayMs) } }
                    val olderThreads = remember(unpinnedThreads, nowMs) { unpinnedThreads.filter { nowMs - it.timestamp >= 7L * oneDayMs } }

                    val sections = remember(pinnedThreads, todayThreads, weekThreads, olderThreads, dLang) {
                        buildList {
                            if (pinnedThreads.isNotEmpty()) add(com.example.ui.i18n.tr(dLang, "Fijados", "Pinned") to pinnedThreads)
                            if (todayThreads.isNotEmpty()) add(com.example.ui.i18n.tr(dLang, "Hoy", "Today") to todayThreads)
                            if (weekThreads.isNotEmpty()) add(com.example.ui.i18n.tr(dLang, "Últimos 7 días", "Last 7 days") to weekThreads)
                            if (olderThreads.isNotEmpty()) add(com.example.ui.i18n.tr(dLang, "Anteriores", "Earlier") to olderThreads)
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 12.dp),
                        contentPadding = PaddingValues(vertical = 10.dp)
                    ) {
                        if (sections.isEmpty()) {
                            item {
                                Text(
                                    text = com.example.ui.i18n.tr(dLang, "Sin conversaciones todavía.", "No conversations yet."),
                                    color = Color.White.copy(alpha = 0.42f),
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 28.dp)
                                )
                            }
                        } else {
                            sections.forEach { (sectionTitle, sectionItems) ->
                                item(key = "header_$sectionTitle") {
                                    Text(
                                        text = sectionTitle.uppercase(),
                                        color = Color.White.copy(alpha = 0.38f),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 1.sp,
                                        modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 5.dp)
                                    )
                                }
                                items(sectionItems, key = { it.id }) { thread ->
                                    val isSelected = thread.id == currentThreadId
                                    var rowMenuOpen by remember(thread.id) { mutableStateOf(false) }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isSelected) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                                            .then(
                                                if (isSelected) Modifier.border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                                else Modifier
                                            )
                                            .clickable {
                                                com.example.util.NexusSoundEngine.playSoftTap(context)
                                                viewModel.selectThread(thread.id)
                                                scope.launch { drawerState.close() }
                                            }
                                            .padding(start = 10.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isSelected) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (thread.isLiveSession) Icons.Default.GraphicEq else Icons.Default.ChatBubbleOutline,
                                                contentDescription = null,
                                                tint = if (isSelected) Color.White else Color.White.copy(alpha = 0.52f),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    text = thread.title,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.84f),
                                                    maxLines = 1,
                                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (thread.isLiveSession) {
                                                    Text(
                                                        text = "LIVE",
                                                        fontSize = 8.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(Color.White.copy(alpha = 0.14f))
                                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            val searchQ = drawerSearch.trim()
                                            if (searchQ.isNotEmpty()) {
                                                val matchedMsg = thread.messages.firstOrNull { it.text.contains(searchQ, ignoreCase = true) }
                                                if (matchedMsg != null) {
                                                    Text(
                                                        text = "“${matchedMsg.text.replace("\n", " ").trim().take(72)}”",
                                                        fontSize = 10.5.sp,
                                                        color = Color.White.copy(alpha = 0.55f),
                                                        maxLines = 1,
                                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                        Box {
                                            IconButton(
                                                onClick = { rowMenuOpen = true },
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.MoreHoriz,
                                                    contentDescription = "Opciones",
                                                    tint = Color.White.copy(alpha = 0.48f),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = rowMenuOpen,
                                                onDismissRequest = { rowMenuOpen = false },
                                                containerColor = Color(0xFF1A1A1F)
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text(com.example.ui.i18n.tr(dLang, "Renombrar", "Rename"), color = Color.White, fontSize = 13.sp) },
                                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp)) },
                                                    onClick = {
                                                        rowMenuOpen = false
                                                        renameThreadTarget = thread
                                                        renameThreadDraft = thread.title
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            if (thread.isPinned) com.example.ui.i18n.tr(dLang, "Desfijar", "Unpin")
                                                            else com.example.ui.i18n.tr(dLang, "Fijar arriba", "Pin to top"),
                                                            color = Color.White,
                                                            fontSize = 13.sp
                                                        )
                                                    },
                                                    leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp)) },
                                                    onClick = {
                                                        rowMenuOpen = false
                                                        viewModel.togglePinThread(thread.id)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(com.example.ui.i18n.tr(dLang, "Eliminar chat", "Delete chat"), color = Color(0xFFFF6B6B), fontSize = 13.sp) },
                                                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFFF6B6B), modifier = Modifier.size(16.dp)) },
                                                    onClick = {
                                                        rowMenuOpen = false
                                                        viewModel.deleteThread(thread.id)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Pie de perfil estilo Apple / ChatGPT
                    HorizontalDivider(color = Color.White.copy(alpha = 0.07f), thickness = 0.75.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.13f))
                                .border(0.75.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = drawerUserName.firstOrNull()?.uppercaseChar()?.toString() ?: "N",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = drawerUserName,
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (drawerIsPro) com.example.ui.i18n.tr(dLang, "Plan Profesional", "Professional Plan")
                                else com.example.ui.i18n.tr(dLang, "Plan Personal", "Personal Plan"),
                                color = Color.White.copy(alpha = 0.48f),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
                if (renameThreadTarget != null) {
                    val rLang = com.example.ui.i18n.LocalNexusStrings.current.langCode
                    AlertDialog(
                        onDismissRequest = { renameThreadTarget = null },
                        containerColor = Color(0xFF141414),
                        title = { Text(com.example.ui.i18n.tr(rLang, "Renombrar chat", "Rename chat", "Chat umbenennen", "Renommer", "Renomear chat", "Rinomina chat"), color = Color.White, fontWeight = FontWeight.Bold) },
                        text = {
                            OutlinedTextField(
                                value = renameThreadDraft,
                                onValueChange = { renameThreadDraft = it },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color.White, unfocusedBorderColor = Color(0xFF333333))
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    renameThreadTarget?.let { viewModel.renameThread(it.id, renameThreadDraft) }
                                    renameThreadTarget = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                            ) { Text(com.example.ui.i18n.tr(rLang, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva"), fontWeight = FontWeight.Bold) }
                        },
                        dismissButton = {
                            TextButton(onClick = { renameThreadTarget = null }) {
                                Text(com.example.ui.i18n.tr(rLang, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), color = TextSecondary)
                            }
                        }
                    )
                }
            }
        },
        content = {
            if (showQuotaLimitAlert) {
                androidx.compose.ui.window.Dialog(
                    onDismissRequest = { viewModel.dismissQuotaLimitAlert() }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(SurfaceCard)
                            .border(1.dp, BorderColor, RoundedCornerShape(18.dp))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "LÍMITE DE CONSULTAS ALCANZADO",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        val remTime = viewModel.getQuotaLimitTimeRemaining().ifBlank { "24 horas" }
                        Text(
                            text = "Has alcanzado el límite de 30 mensajes permitidos en tu Plan Gratuito.\n\nEl contador se restablecerá automáticamente en $remTime. Para continuar ahora mismo con hasta 100 consultas diarias y acceso completo al Espacio Profesional, activa el Plan Profesional por $20.00 USD/mes.",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(28.dp))
                        Button(
                            onClick = {
                                viewModel.dismissQuotaLimitAlert()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "ENTENDIDO", "GOT IT", "VERSTANDEN", "COMPRIS", "ENTENDI", "CAPITO"), fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 1.sp)
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .imePadding()
                    .background(Color.Black)
            ) {
                // Barra superior limpia estilo Apple: [=]   Nexus / Asistente Clínico   [📝]
                val headerLang = com.example.ui.i18n.LocalNexusStrings.current.langCode
                val brandHeaderTitle = remember(aiAssistantName) {
                    val trimmed = aiAssistantName.trim()
                    if (trimmed.isEmpty() || trimmed.equals("Áurea", ignoreCase = true) || trimmed.equals("Nexus", ignoreCase = true)) {
                        "Nexus"
                    } else {
                        trimmed
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                        androidx.compose.foundation.Canvas(modifier = Modifier.size(20.dp)) {
                            val strokeW = 1.9.dp.toPx()
                            drawLine(
                                color = Color.White,
                                start = androidx.compose.ui.geometry.Offset(1.dp.toPx(), size.height * 0.34f),
                                end = androidx.compose.ui.geometry.Offset(size.width - 1.dp.toPx(), size.height * 0.34f),
                                strokeWidth = strokeW,
                                cap = androidx.compose.ui.graphics.StrokeCap.Round
                            )
                            drawLine(
                                color = Color.White,
                                start = androidx.compose.ui.geometry.Offset(1.dp.toPx(), size.height * 0.68f),
                                end = androidx.compose.ui.geometry.Offset(size.width * 0.70f, size.height * 0.68f),
                                strokeWidth = strokeW,
                                cap = androidx.compose.ui.graphics.StrokeCap.Round
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { launchNexusLive() }
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = brandHeaderTitle,
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.2).sp,
                            maxLines = 1
                        )
                        Text(
                            text = com.example.ui.i18n.tr(
                                headerLang,
                                "Asistente Clínico",
                                "Clinical Assistant",
                                "Klinischer Assistent",
                                "Assistant Clinique",
                                "Assistente Clínico",
                                "Assistente Clinico"
                            ),
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (messages.any { !it.isSystemLog }) {
                            IconButton(
                                onClick = {
                                    com.example.util.NexusSoundEngine.playSoftTap(context)
                                    showInChatSearch = !showInChatSearch
                                    if (!showInChatSearch) inChatSearchQuery = ""
                                },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Buscar en este chat",
                                    tint = if (showInChatSearch) Color.White else Color.White.copy(alpha = 0.72f),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        IconButton(onClick = {
                            viewModel.stopAudio()
                            viewModel.createNewThread()
                        }) {
                        androidx.compose.foundation.Canvas(modifier = Modifier.size(20.dp)) {
                            val strokeW = 1.65.dp.toPx()
                            val pad = 1.5.dp.toPx()
                            val boxSize = size.width - pad * 2
                            // Cuadrado redondeado abierto en la esquina superior derecha
                            val r = 4.dp.toPx()
                            val path = androidx.compose.ui.graphics.Path().apply {
                                moveTo(pad + boxSize * 0.55f, pad)
                                lineTo(pad + r, pad)
                                quadraticTo(pad, pad, pad, pad + r)
                                lineTo(pad, pad + boxSize - r)
                                quadraticTo(pad, pad + boxSize, pad + r, pad + boxSize)
                                lineTo(pad + boxSize - r, pad + boxSize)
                                quadraticTo(pad + boxSize, pad + boxSize, pad + boxSize, pad + boxSize - r)
                                lineTo(pad + boxSize, pad + boxSize * 0.45f)
                            }
                            drawPath(
                                path = path,
                                color = Color.White,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(
                                    width = strokeW,
                                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                    join = androidx.compose.ui.graphics.StrokeJoin.Round
                                )
                            )
                            // Lápiz diagonal
                            drawLine(
                                color = Color.White,
                                start = androidx.compose.ui.geometry.Offset(size.width * 0.42f, size.height * 0.58f),
                                end = androidx.compose.ui.geometry.Offset(size.width - pad, pad),
                                strokeWidth = strokeW,
                                cap = androidx.compose.ui.graphics.StrokeCap.Round
                            )
                        }
                    }
                    }
                }

                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))

                // Audio Stop Overlay
                if (isAudioPlaying) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF111111))
                            .border(1.dp, Color(0xFF222222), RoundedCornerShape(8.dp))
                            .clickable { viewModel.stopAudio() }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Waves,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                "Nexus está hablando...",
                                style = Typography.bodyMedium,
                                color = Color.White
                            )
                        }
                        Text(
                            "SALTAR / SILENCIAR",
                            style = Typography.labelLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                            color = Color.White
                        )
                    }
                }

                // Stream of text (ChatGPT-style top-to-bottom flow — grows downward so scrolling NEVER stutters or fights the user)
                if (showInChatSearch) {
                    val matchCount = remember(messages, inChatSearchQuery) {
                        val q = inChatSearchQuery.trim()
                        if (q.isEmpty()) 0 else messages.count { !it.isSystemLog && it.text.contains(q, ignoreCase = true) }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF141418))
                            .border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (inChatSearchQuery.isEmpty()) {
                                Text("Buscar dentro de este chat...", color = Color.White.copy(alpha = 0.38f), fontSize = 13.sp)
                            }
                            BasicTextField(
                                value = inChatSearchQuery,
                                onValueChange = { inChatSearchQuery = it },
                                singleLine = true,
                                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 13.sp),
                                cursorBrush = SolidColor(Color.White),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (inChatSearchQuery.isNotBlank()) {
                            Text(
                                text = "$matchCount",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar búsqueda",
                            tint = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier
                                .size(16.dp)
                                .clickable {
                                    showInChatSearch = false
                                    inChatSearchQuery = ""
                                }
                        )
                    }
                }

                if (showEditLastDialog) {
                    AlertDialog(
                        onDismissRequest = { showEditLastDialog = false },
                        containerColor = Color(0xFF141418),
                        title = { Text("Editar último mensaje", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp) },
                        text = {
                            OutlinedTextField(
                                value = editLastDraft,
                                onValueChange = { editLastDraft = it },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = Color.White,
                                    unfocusedBorderColor = Color(0xFF333333)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showEditLastDialog = false
                                    viewModel.editAndResendLastUserMessage(editLastDraft)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                            ) { Text("Reenviar", fontWeight = FontWeight.Bold) }
                        },
                        dismissButton = {
                            TextButton(onClick = { showEditLastDialog = false }) {
                                Text("Cancelar", color = TextSecondary)
                            }
                        }
                    )
                }

                val listState = androidx.compose.foundation.lazy.rememberLazyListState()
                val streamingMessageId by viewModel.streamingMessageId.collectAsState()
                val visibleMessages = remember(messages, inChatSearchQuery) {
                    val q = inChatSearchQuery.trim()
                    messages.filter { msg ->
                        val baseOk = !msg.isSystemLog ||
                            msg.text.startsWith("[SYS_ERR]") ||
                            com.example.ai.NexusLogSanitizer.isUserVisible(msg.text)
                        baseOk && (q.isEmpty() || msg.text.contains(q, ignoreCase = true))
                    }
                }
                val isAtBottom by remember {
                    derivedStateOf {
                        val total = listState.layoutInfo.totalItemsCount
                        if (total <= 1) true
                        else {
                            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()
                            lastVisible != null && lastVisible.index >= total - 1
                        }
                    }
                }

                // Scroll to bottom once when opening a thread
                LaunchedEffect(currentThreadId) {
                    if (visibleMessages.isNotEmpty()) {
                        listState.scrollToItem(visibleMessages.lastIndex)
                    }
                }

                // Scroll ONCE when the user sends a new message — NEVER fight user scroll while AI is streaming
                LaunchedEffect(visibleMessages.size) {
                    val lastIsUser = visibleMessages.lastOrNull()?.isUser == true
                    if (lastIsUser && visibleMessages.isNotEmpty()) {
                        listState.animateScrollToItem(visibleMessages.lastIndex)
                    }
                }

                val isOnline = rememberIsNetworkOnline()
                if (!isOnline) {
                    val netLang = com.example.ui.i18n.LocalNexusStrings.current.langCode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White)
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.WifiOff, contentDescription = null, tint = Color.Black, modifier = Modifier.size(15.dp))
                        Text(
                            text = com.example.ui.i18n.tr(
                                netLang,
                                "Sin conexión a internet. Reconecta para enviar mensajes.",
                                "No internet connection. Reconnect to send messages.",
                                "Keine Internetverbindung.",
                                "Hors ligne.",
                                "Sem conexão com a internet.",
                                "Nessuna connessione."
                            ),
                            color = Color.Black,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
                if (crisisBannerVisible) {
                    val cLang = com.example.ui.i18n.LocalNexusStrings.current.langCode
                    com.example.clinical.CrisisSupportBanner(
                        langCode = cLang,
                        onDismiss = { viewModel.dismissCrisisBanner() },
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (messages.none { !it.isSystemLog }) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            ) {
                                val strings = com.example.ui.i18n.LocalNexusStrings.current
                                Text(
                                    text = if (isProfessionalMode) strings.chatEmptyPro else strings.chatEmptyPersonal,
                                    style = Typography.headlineLarge.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = (-0.5).sp,
                                        fontSize = 26.sp
                                    ),
                                    color = Color.White,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                Text(
                                    text = if (isProfessionalMode) strings.chatSubPro else strings.chatSubPersonal,
                                    style = Typography.bodyMedium.copy(
                                        lineHeight = 20.sp,
                                        fontSize = 14.sp
                                    ),
                                    color = TextSecondary,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(24.dp))

                                val quickPrompts = if (isProfessionalMode) strings.quickPromptsPro else strings.quickPromptsPersonal

                                // 3 accesos directos minimalistas estilo Apple (1 toque)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFF141418))
                                            .border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                            .clickable {
                                                com.example.util.NexusSoundEngine.playSoftTap(context)
                                                inputText = com.example.ui.i18n.tr(strings.langCode, "Resuelve este caso psicológico (5Ps, hipótesis DSM-5-TR/CIE-11 y plan de intervención): ", "Solve this psychological case (5Ps, DSM-5-TR/ICD-11 hypotheses, and intervention plan): ")
                                            }
                                            .padding(horizontal = 8.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = com.example.ui.i18n.tr(strings.langCode, "Caso clínico", "Psych case"),
                                            color = Color.White.copy(alpha = 0.92f),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFF141418))
                                            .border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                            .clickable { launchNexusLive() }
                                            .padding(horizontal = 8.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = com.example.ui.i18n.tr(strings.langCode, "Ponme a prueba", "Test me live"),
                                            color = Color.White.copy(alpha = 0.92f),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFF141418))
                                            .border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                            .clickable {
                                                com.example.util.NexusSoundEngine.playSoftTap(context)
                                                multimodalFilePicker.launch(arrayOf("*/*"))
                                            }
                                            .padding(horizontal = 8.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = com.example.ui.i18n.tr(strings.langCode, "PDF / Foto", "PDF / Photo"),
                                            color = Color.White.copy(alpha = 0.92f),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    quickPrompts.forEach { prompt ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(SurfaceCard)
                                                .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                                                .clickable {
                                                    viewModel.sendMessage(prompt)
                                                }
                                                .padding(horizontal = 16.dp, vertical = 13.dp)
                                        ) {
                                            Text(
                                                text = prompt,
                                                color = Color.White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Normal
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 8.dp, bottom = 36.dp),
                            reverseLayout = false
                        ) {
                            itemsIndexed(
                                items = visibleMessages,
                                key = { _, msg -> msg.id }
                            ) { index, message ->
                                val isStreamingThis = streamingMessageId != null && message.id == streamingMessageId
                                val hasPrecedingUser = !message.isUser && (0 until index).any { visibleMessages[it].isUser }
                                ChatBubbleUI(
                                    message = message,
                                    isStreaming = isStreamingThis,
                                    userName = userName,
                                    profileImgPath = profileImagePath,
                                    showRegenerate = hasPrecedingUser && !isStreamingThis,
                                    isSpeakingThis = speakingMessageId == message.id,
                                    isLoadingSpeechThis = loadingAudioMessageId == message.id,
                                    onToggleSpeak = { viewModel.toggleSpeakMessage(message.id, message.text) },
                                    onRegenerate = { viewModel.regenerateMessage(message.id) },
                                    onReplyWithImage = { uriAsString -> appendSelectedUris(listOf(Uri.parse(uriAsString))) }
                                )
                            }

                            if (isTyping) {
                                item(key = "typing_indicator") {
                                    ChatBubbleUI(
                                        message = ChatMessage(text = "", isUser = false),
                                        isTypingIndicator = true,
                                        userName = userName,
                                        profileImgPath = profileImagePath,
                                        onReplyWithImage = { uriAsString -> appendSelectedUris(listOf(Uri.parse(uriAsString))) }
                                    )
                                }
                            }
                        }
                    }

                    // ChatGPT-style floating scroll-to-bottom button when content extends below viewport
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !isAtBottom && visibleMessages.isNotEmpty(),
                        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(),
                        exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1C1C1E))
                                .border(1.dp, Color(0xFF3A3A3C), CircleShape)
                                .clickable {
                                    scope.launch {
                                        val target = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                        listState.animateScrollToItem(target)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Ir abajo",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                }

                    // Cápsula inferior flotante minimalista (texto + adjuntos + único botón blanco de ondas)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
                            .background(Color(0xFF121214))
                            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                    ) {
                        // Multi-Attachment Preview Strip (hasta 15 archivos)
                        if (selectedFiles.isNotEmpty()) {
                            val ctx = LocalContext.current
                            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(selectedFiles, key = { it.toString() }) { fileUri ->
                                        val documentFile = DocumentFile.fromSingleUri(ctx, fileUri)
                                        val fileName = documentFile?.name ?: fileUri.lastPathSegment ?: "Archivo"
                                        val mimeType = documentFile?.type ?: ctx.contentResolver.getType(fileUri) ?: ""

                                        Box(modifier = Modifier.padding(top = 6.dp, end = 6.dp)) {
                                            if (mimeType.startsWith("image/")) {
                                                AsyncImage(
                                                    model = fileUri,
                                                    contentDescription = "Preview",
                                                    modifier = Modifier
                                                        .size(64.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
                                                    contentScale = ContentScale.Crop
                                                )
                                            } else {
                                                val icon = when {
                                                    mimeType.startsWith("audio/") -> Icons.Default.GraphicEq
                                                    mimeType.contains("pdf") -> Icons.Default.PictureAsPdf
                                                    else -> Icons.Default.Description
                                                }
                                                Column(
                                                    modifier = Modifier
                                                        .width(116.dp)
                                                        .height(64.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(Color(0xFF1F1F1F))
                                                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                                    verticalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Icon(
                                                        imageVector = icon,
                                                        contentDescription = "Documento",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Text(
                                                        text = fileName,
                                                        color = Color.White.copy(alpha = 0.85f),
                                                        fontSize = 10.sp,
                                                        maxLines = 1,
                                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .offset(x = 6.dp, y = (-6).dp)
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.Black)
                                                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                                    .clickable {
                                                        selectedFiles = selectedFiles.filterNot { it == fileUri }
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Remover archivo",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = "${selectedFiles.size}/15 adjuntos",
                                    color = Color.White.copy(alpha = 0.55f),
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(top = 4.dp, start = 2.dp)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (isRecording && isRecordingLocked) {
                                // --- 4. Modo Candado Activo (UI Alternativa al estilo WhatsApp) ---
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                                ) {
                                    // Cancelar (Papelera) a la izquierda, sin color chillón para mantener estética minimalista monocromática
                                    IconButton(
                                        onClick = {
                                            viewModel.cancelRecording()
                                            isRecordingLocked = false
                                            dragOffsetY = 0f
                                            dragOffsetX = 0f
                                        },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Cancelar grabación",
                                            tint = Color.White.copy(alpha = 0.7f)
                                        )
                                    }

                                    // Contador de tiempo y ondas del visualizador en el centro
                                    Row(
                                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val infiniteTransition = rememberInfiniteTransition(label = "pulse_lock")
                                        val alpha by infiniteTransition.animateFloat(
                                            initialValue = 0.2f,
                                            targetValue = 1f,
                                            animationSpec = infiniteRepeatable(
                                                animation = tween(800, easing = LinearEasing),
                                                repeatMode = RepeatMode.Reverse
                                            ),
                                            label = "pulse_alpha"
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = alpha))
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = formattedTime,
                                            style = Typography.bodyMedium.copy(fontWeight = FontWeight.Bold, color = Color.White),
                                            maxLines = 1
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        // Real-time audio waveform visualizer
                                        AudioVisualizer(
                                            rmsLevel = rmsLevel,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(24.dp)
                                                .graphicsLayer(alpha = 0.8f)
                                        )
                                    }

                                    // Enviar (Avión de papel) a la derecha
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                            .clickable {
                                                viewModel.stopRecording()
                                                isRecordingLocked = false
                                                dragOffsetY = 0f
                                                dragOffsetX = 0f
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = "Enviar audio",
                                            tint = Color.Black,
                                            modifier = Modifier.size(18.dp).padding(start = 2.dp)
                                        )
                                    }
                                }
                            } else {
                                // --- NORMAL INPUT OR ACTIVE SLIDING TYPE ---
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    // LEFT COLUMN / PART
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (isRecording) {
                                            // Activamente deslizando (pero sin candado aún)
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                // Pulsing dot + Timer
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(start = 4.dp, end = 12.dp)
                                                ) {
                                                    val infiniteTransition = rememberInfiniteTransition(label = "pulse_slide")
                                                    val alpha by infiniteTransition.animateFloat(
                                                        initialValue = 0.2f,
                                                        targetValue = 1f,
                                                        animationSpec = infiniteRepeatable(
                                                            animation = tween(800, easing = LinearEasing),
                                                            repeatMode = RepeatMode.Reverse
                                                        ),
                                                        label = "pulse_alpha"
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .size(8.dp)
                                                            .clip(CircleShape)
                                                            .background(Color.White.copy(alpha = alpha))
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = formattedTime,
                                                        style = Typography.bodyMedium.copy(fontWeight = FontWeight.Bold, color = Color.White),
                                                        maxLines = 1
                                                    )
                                                }

                                                // Real-time audio visualizer inside simple wave track
                                                AudioVisualizer(
                                                    rmsLevel = rmsLevel,
                                                    modifier = Modifier
                                                        .weight(0.4f)
                                                        .height(24.dp)
                                                        .graphicsLayer(alpha = 0.7f)
                                                )

                                                Spacer(modifier = Modifier.width(8.dp))

                                                // Deslizar para cancelar hint
                                                Box(
                                                    modifier = Modifier.weight(0.6f),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.Center
                                                    ) {
                                                        val arrowTransition = rememberInfiniteTransition(label = "arrow_slide")
                                                        val arrowXOffset by arrowTransition.animateFloat(
                                                            initialValue = 0f,
                                                            targetValue = -12f,
                                                            animationSpec = infiniteRepeatable(
                                                                animation = tween(1000, easing = LinearEasing),
                                                                repeatMode = RepeatMode.Restart
                                                            ),
                                                            label = "arrow_offset"
                                                        )
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                                            contentDescription = null,
                                                            tint = Color.LightGray.copy(alpha = 0.6f),
                                                            modifier = Modifier
                                                                .size(12.dp)
                                                                .offset(x = arrowXOffset.dp)
                                                                .graphicsLayer(rotationZ = 180f)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = "Desliza para cancelar",
                                                            style = Typography.bodySmall.copy(color = Color.LightGray.copy(alpha = 0.8f)),
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            // Campo de entrada limpio + '+' minimalista sin círculo pesado
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .clickable {
                                                            showAttachSheet = true
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Add,
                                                        contentDescription = "Adjuntar imagen, documento o voz en vivo",
                                                        tint = Color.White.copy(alpha = 0.78f),
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                BasicTextField(
                                                    value = inputText,
                                                    onValueChange = { inputText = it },
                                                    modifier = Modifier.weight(1f).padding(vertical = 10.dp, horizontal = 2.dp),
                                                    textStyle = Typography.bodyLarge.copy(color = Color.White, lineHeight = 23.sp, fontSize = 16.sp),
                                                    cursorBrush = SolidColor(Color.White),
                                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                                        imeAction = androidx.compose.ui.text.input.ImeAction.Send
                                                    ),
                                                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                                                        onSend = { dispatchSelectedMessage() }
                                                    ),
                                                    decorationBox = { innerTextField ->
                                                        val strings = com.example.ui.i18n.LocalNexusStrings.current
                                                        if (inputText.isEmpty() && selectedFiles.isEmpty()) {
                                                            Text(
                                                                com.example.ui.i18n.tr(
                                                                    strings.langCode,
                                                                    "Escribe a $brandHeaderTitle...",
                                                                    "Message $brandHeaderTitle...",
                                                                    "Nachricht an $brandHeaderTitle...",
                                                                    "Écrivez à $brandHeaderTitle...",
                                                                    "Escreva para $brandHeaderTitle...",
                                                                    "Scrivi a $brandHeaderTitle..."
                                                                ),
                                                                color = Color.White.copy(alpha = 0.46f),
                                                                style = Typography.bodyLarge.copy(fontSize = 16.sp)
                                                            )
                                                        } else if (inputText.isEmpty() && selectedFiles.isNotEmpty()) {
                                                            Text(strings.chatAttachPlaceholder, color = Color.White.copy(alpha = 0.46f), style = Typography.bodyLarge.copy(fontSize = 16.sp))
                                                        }
                                                        innerTextField()
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(4.dp))

                                    // RIGHT ACTION CONTROLS (Exact ChatGPT 5: Stop / Up-Arrow Send / Mic + Voice)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (isTyping) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White)
                                                    .clickable { viewModel.stopGeneration() },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Default.Stop,
                                                    contentDescription = "Detener",
                                                    tint = Color.Black,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        } else if (inputText.isNotBlank() || selectedFiles.isNotEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White)
                                                    .clickable { dispatchSelectedMessage() },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Default.ArrowUpward,
                                                    contentDescription = "Enviar",
                                                    tint = Color.Black,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        } else {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                // Micrófono discreto para grabar nota de voz rápida
                                                IconButton(
                                                    onClick = {
                                                        hapticFeedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                                        if (audioPermissionState.status.isGranted) {
                                                            if (isRecording) {
                                                                viewModel.stopRecording()
                                                                isRecordingLocked = false
                                                            } else {
                                                                viewModel.stopAudio()
                                                                isRecordingLocked = true
                                                                viewModel.startRecording()
                                                            }
                                                        } else {
                                                            audioPermissionState.launchPermissionRequest()
                                                        }
                                                    },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                                                        contentDescription = if (isRecording) "Detener y enviar audio" else "Grabar nota de voz",
                                                        tint = if (isRecording) Color.White else TextSecondary,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }

                                                // Botón circular blanco con líneas verticales: abre Nexus Live directo en 1 toque
                                                Box(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White)
                                                        .clickable { launchNexusLive() },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.GraphicEq,
                                                        contentDescription = "Iniciar Nexus Live",
                                                        tint = Color.Black,
                                                        modifier = Modifier.size(21.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                }
            }
        }
    )

    androidx.compose.animation.AnimatedVisibility(
        visible = showVozSesionPanel,
        enter = androidx.compose.animation.slideInVertically(initialOffsetY = { it }) + androidx.compose.animation.fadeIn(),
        exit = androidx.compose.animation.slideOutVertically(targetOffsetY = { it }) + androidx.compose.animation.fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter).zIndex(101f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.75f)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(Color(0xFF0C0C0E))
                .border(2.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .padding(20.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Title Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "RESUMEN CLÍNICO DE SESIÓN POR VOZ",
                            color = Color.Gray,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            "Nota de Sesión en Vivo",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    IconButton(
                        onClick = { showVozSesionPanel = false },
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Divider(color = Color.White.copy(alpha = 0.1f))
                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    // Section 1: Transcription Dialogue
                    Text(
                        "REGISTRO DE TRANSCRIPCIÓN VERBAL DE VOZ EN VIVO:",
                        color = Color.LightGray,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            val realTranscriptLines = messages
                                .filter { !it.isSystemLog && it.text.isNotBlank() }
                                .takeLast(12)
                                .map { msg ->
                                    val label = if (msg.isUser) "USUARIO" else aiAssistantName.uppercase()
                                    label to msg.text
                                }
                            if (realTranscriptLines.isEmpty()) {
                                Text(
                                    com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Aún no hay diálogo en esta sesión.", "No dialogue in this session yet."),
                                    color = Color.Gray,
                                    fontSize = 11.sp
                                )
                            } else {
                                realTranscriptLines.forEach { (sender, text) ->
                                    Column {
                                        Text(
                                            sender,
                                            color = if (sender == "USUARIO") Color.LightGray else Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text,
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            lineHeight = 16.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Section 2: SOAP note
                    Text(
                        "PROTOCOLO DE EVOLUCIÓN CLÍNICA FORMATO SOAP:",
                        color = Color.LightGray,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    val activeSoapText = realSoapResult ?: soapReportText
                    if (isGeneratingSoap) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 12.dp)
                        ) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            Text(
                                com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Generando nota SOAP real...", "Generating real SOAP note..."),
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 12.sp
                            )
                        }
                    } else if (activeSoapText.isEmpty()) {
                        Button(
                            onClick = {
                                hapticFeedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                viewModel.generateRealSoapFromCurrentThread()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(imageVector = Icons.Default.Description, contentDescription = null, tint = Color.Black)
                                Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "GENERAR NOTA SOAP REAL", "GENERATE REAL SOAP NOTE", "ECHTE SOAP-NOTIZ ERSTELLEN", "GÉNÉRER NOTE SOAP RÉELLE", "GERAR NOTA SOAP REAL", "GENERA NOTA SOAP REALE"), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF141417), RoundedCornerShape(12.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                .padding(14.dp)
                        ) {
                            Column {
                                Text(
                                    activeSoapText,
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 15.sp
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        hapticFeedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        val clip = android.content.ClipData.newPlainText("Protocolo SOAP", activeSoapText)
                                        clipboard.setPrimaryClip(clip)
                                        viewModel.triggerInAppNotification("Copiado con Éxito", "El protocolo SOAP se ha guardado en el portapapeles.")
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D1B20)),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "COPIAR PROTOCOLO SOAP", "COPY SOAP PROTOCOL", "SOAP-PROTOKOLL KOPIEREN", "COPIER LE PROTOCOLE SOAP", "COPIAR PROTOCOLO SOAP", "COPIA PROTOCOLLO SOAP"), fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Hoja inferior de adjuntos estilo ChatGPT 5 (Galería / Tomar foto / Documento o Audio)
    if (showAttachSheet) {
        val strings = com.example.ui.i18n.LocalNexusStrings.current
        ModalBottomSheet(
            onDismissRequest = { showAttachSheet = false },
            containerColor = SurfaceCard,
            dragHandle = { BottomSheetDefaults.DragHandle(color = Color(0xFF3A3A3A)) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = com.example.ui.i18n.tr(strings.langCode, "Adjuntar", "Attach", "Anhängen", "Joindre", "Anexar", "Allega"),
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 4.dp)
                )

                // 0. Chat de voz en vivo
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceElevated)
                        .clickable {
                            showAttachSheet = false
                            launchNexusLive()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.GraphicEq, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(com.example.ui.i18n.tr(strings.langCode, "Chat de voz en vivo", "Live voice chat", "Live-Sprachchat", "Chat vocal en direct", "Chat de voz ao vivo", "Chat vocale live"), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(com.example.ui.i18n.tr(strings.langCode, "Conversación por voz en tiempo real", "Real-time voice conversation", "Echtzeit-Sprachgespräch", "Conversation vocale en temps réel", "Conversa por voz em tempo real", "Conversazione vocale in tempo reale"), color = TextSecondary, fontSize = 12.sp)
                    }
                }

                // 1. Fotos / Galería
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceElevated)
                        .clickable {
                            showAttachSheet = false
                            photoPickerLauncher.launch(
                                androidx.activity.result.PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(com.example.ui.i18n.tr(strings.langCode, "Fotos y galería", "Photos & gallery", "Fotos & Galerie", "Photos et galerie", "Fotos e galeria", "Foto e galleria"), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(com.example.ui.i18n.tr(strings.langCode, "Analiza capturas, apuntes, imágenes o gráficos", "Analyze screenshots, notes, images or charts", "Screenshots, Notizen oder Bilder analysieren", "Analyser captures, notes, images ou graphiques", "Analise capturas, notas, imagens ou gráficos", "Analizza screenshot, appunti, immagini o grafici"), color = TextSecondary, fontSize = 12.sp)
                    }
                }

                // 2. Tomar foto
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceElevated)
                        .clickable {
                            showAttachSheet = false
                            if (cameraPermissionState.status.isGranted) {
                                try {
                                    val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
                                    val photoFile = File(dir, "photo_${System.currentTimeMillis()}.jpg")
                                    val uri = androidx.core.content.FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        photoFile
                                    )
                                    pendingCameraUri = uri
                                    takePictureLauncher.launch(uri)
                                } catch (_: Exception) {
                                    android.widget.Toast.makeText(context, "No se pudo abrir la cámara", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                cameraPermissionState.launchPermissionRequest()
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Videocam, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(com.example.ui.i18n.tr(strings.langCode, "Tomar foto", "Take photo", "Foto aufnehmen", "Prendre une photo", "Tirar foto", "Scatta foto"), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(com.example.ui.i18n.tr(strings.langCode, "Captura un documento o imagen con la cámara", "Capture a document or image with the camera", "Dokument oder Bild mit der Kamera erfassen", "Capturer un document ou une image", "Capture um documento ou imagem com a câmera", "Acquisisci un documento o un'immagine"), color = TextSecondary, fontSize = 12.sp)
                    }
                }

                // 3. Documento o audio
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceElevated)
                        .clickable {
                            showAttachSheet = false
                            multimodalFilePicker.launch(arrayOf("*/*"))
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(com.example.ui.i18n.tr(strings.langCode, "Documentos y audio", "Documents & audio", "Dokumente & Audio", "Documents et audio", "Documentos e áudio", "Documenti e audio"), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(com.example.ui.i18n.tr(strings.langCode, "PDF, Word, texto, CSV o archivo de audio", "PDF, Word, text, CSV or audio file", "PDF, Word, Text, CSV oder Audiodatei", "PDF, Word, texte, CSV ou fichier audio", "PDF, Word, texto, CSV ou arquivo de áudio", "PDF, Word, testo, CSV o file audio"), color = TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }
    }

    // Pantalla completa de voz en tiempo real con Áurea (partículas B&N de alto contraste a 60 fps)
    androidx.compose.animation.AnimatedVisibility(
        visible = isLiveMode,
        enter = androidx.compose.animation.fadeIn(tween(220)),
        exit = androidx.compose.animation.fadeOut(tween(180)),
        modifier = Modifier.fillMaxSize().zIndex(200f)
    ) {
        AureaLiveVoiceOverlay(
            assistantName = aiAssistantName,
            aiVoiceName = aiVoiceName,
            sessionTitle = liveSessionTitle,
            isConnecting = isLiveConnecting,
            isReconnecting = isLiveReconnecting,
            isMuted = isLiveMuted,
            isAiSpeaking = isAiSpeakingLive,
            visualState = liveVisualState,
            statusText = liveStatus,
            userTranscript = liveUserTranscript,
            aiTranscript = liveAiTranscript,
            errorMessage = liveError,
            isCameraEnabled = isLiveCameraEnabled,
            useFrontCamera = useFrontLiveCamera,
            crisisBannerVisible = crisisBannerVisible,
            isMediationMode = isMediationMode,
            otherPersonName = otherPersonName,
            relationshipContext = relationshipContext,
            debateListenMode = debateListenMode,
            speakerSelectionMode = speakerSelectionMode,
            detectedSpeakerLabel = detectedSpeakerLabel,
            isCalibratingVoice = isCalibratingVoice,
            calibrationProgress = calibrationProgress,
            calibrationStatusMessage = calibrationStatusMessage,
            hasVoiceCalibration = hasVoiceCalibration,
            debateTensionLevel = debateTensionLevel,
            calmPauseSecondsRemaining = calmPauseSecondsRemaining,
            vocalProsodyLabel = vocalProsodyLabel,
            readSpectrum = { viewModel.readLiveAudioSpectrumDecayed() },
            onRenameAssistant = { viewModel.updateAiAssistantName(it) },
            onRenameSession = { viewModel.updateLiveSessionTitle(it) },
            onInterruptAi = { viewModel.interruptLiveAi() },
            onToggleMute = { viewModel.toggleLiveMute() },
            onToggleCamera = { viewModel.toggleLiveCamera(it) },
            onFlipCamera = { viewModel.flipLiveCamera() },
            onVideoFrame = { viewModel.sendLiveVideoFrame(it) },
            onDismissCrisis = { viewModel.dismissCrisisBanner() },
            onConfigureMediation = { enabled, other, rel, debate ->
                viewModel.configureMediationMode(enabled, other, rel, debate)
            },
            onSelectSpeaker = { viewModel.setSpeakerSelectionMode(it) },
            onToggleDebateListen = { viewModel.toggleDebateListenMode() },
            onStartVoiceCalibration = { viewModel.startVoiceCalibration() },
            onRequestMediationNow = { viewModel.requestTherapeuticMediationNow() },
            onRequestCaseSummary = { viewModel.requestCaseSummaryAndPlan() },
            onStartCalmPause = { viewModel.startCalmPause30s() },
            onCancelCalmPause = { viewModel.cancelCalmPause() },
            onSelectVoice = { viewModel.updateLiveVoiceName(it) },
            onRetry = { viewModel.startLiveSession() },
            onClose = { viewModel.stopLiveSession() }
        )
    }

    if (isAnalyzingThoughts || thoughtAnalysisResult != null) {
        val tLang = com.example.ui.i18n.LocalNexusStrings.current.langCode
        AlertDialog(
            onDismissRequest = { viewModel.dismissThoughtAnalysis() },
            containerColor = Color(0xFF141414),
            title = {
                Text(
                    com.example.ui.i18n.tr(tLang, "Análisis cognitivo", "Thought analysis", "Gedankenanalyse", "Analyse cognitive", "Análise cognitiva", "Analisi cognitiva"),
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                if (isAnalyzingThoughts) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        Text(com.example.ui.i18n.tr(tLang, "Analizando pensamientos...", "Analyzing thoughts..."), color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                    }
                } else {
                    Text(
                        text = thoughtAnalysisResult.orEmpty(),
                        color = Color.White,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.dismissThoughtAnalysis() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) {
                    Text(com.example.ui.i18n.tr(tLang, "Cerrar", "Close", "Schließen", "Fermer", "Fechar", "Chiudi"), fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
}

@Composable
fun ChatBubbleUI(
    message: ChatMessage,
    isTypingIndicator: Boolean = false,
    isStreaming: Boolean = false,
    userName: String,
    profileImgPath: String?,
    showRegenerate: Boolean = false,
    isSpeakingThis: Boolean = false,
    isLoadingSpeechThis: Boolean = false,
    onToggleSpeak: (() -> Unit)? = null,
    onRegenerate: (() -> Unit)? = null,
    onReplyWithImage: ((String) -> Unit)? = null
) {
    val isUser = message.isUser
    val isSystemLog = message.isSystemLog

    if (isSystemLog) {
        Text(
            text = message.text,
            color = TextTertiary,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp)
        )
        return
    }

    val textStyle = Typography.bodyLarge.copy(
        fontSize = 15.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Normal,
        color = Color(0xFFECECEC)
    )

    if (isUser) {
        var previewPhotoUri by remember { mutableStateOf<String?>(null) }
        val allUris = if (message.attachmentUris.isNotEmpty()) message.attachmentUris else listOfNotNull(message.attachmentUri)
        val allMimes = if (message.attachmentMimeTypes.isNotEmpty()) message.attachmentMimeTypes else listOfNotNull(message.attachmentMimeType)
        val allNames = if (message.attachmentNames.isNotEmpty()) message.attachmentNames else listOfNotNull(message.attachmentName)
        val mimeType = allMimes.firstOrNull() ?: "application/octet-stream"
        val name = allNames.firstOrNull() ?: "Archivo adjunto"
        val allImages = allUris.isNotEmpty() && allMimes.isNotEmpty() && allMimes.all { it.startsWith("image/") }
        val isAudioOnly = allUris.size <= 1 && mimeType.startsWith("audio/") && (
            message.text.isBlank() ||
                message.text.equals("Nota de voz", ignoreCase = true) ||
                message.text.equals(name, ignoreCase = true) ||
                message.text.startsWith("Escucha esta nota de voz", ignoreCase = true)
            )
        val isImageOnly = allImages && (
            message.text.isBlank() ||
                message.text.equals("Imagen adjunta", ignoreCase = true) ||
                message.text.equals("Analiza esta imagen.", ignoreCase = true) ||
                message.text.equals("Analiza estas imágenes.", ignoreCase = true) ||
                message.text.equals("He adjuntado un archivo.", ignoreCase = true) ||
                message.text.matches(Regex("He adjuntado \\d+ archivos\\."))
            )

        if (previewPhotoUri != null) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { previewPhotoUri = null },
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .clickable { previewPhotoUri = null }
                ) {
                    AsyncImage(
                        model = previewPhotoUri,
                        contentDescription = "Vista previa",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                    IconButton(
                        onClick = { previewPhotoUri = null },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(16.dp)
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White)
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (allImages) {
                // Estilo ChatGPT moderno: fotos limpias SIN fondo ni marco grueso
                if (allUris.size == 1) {
                    AsyncImage(
                        model = allUris.first(),
                        contentDescription = "Imagen adjunta",
                        modifier = Modifier
                            .widthIn(min = 160.dp, max = 250.dp)
                            .heightIn(max = 280.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                            .clickable { previewPhotoUri = allUris.first() },
                        contentScale = ContentScale.Crop
                    )
                } else {
                    val cols = if (allUris.size >= 5) 3 else 2
                    val cellSize = if (allUris.size >= 5) 78.dp else 118.dp
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        allUris.chunked(cols).forEach { rowItems ->
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                rowItems.forEach { uriStr ->
                                    AsyncImage(
                                        model = uriStr,
                                        contentDescription = "Imagen adjunta",
                                        modifier = Modifier
                                            .size(cellSize)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                                            .clickable { previewPhotoUri = uriStr },
                                        contentScale = ContentScale.Crop
                                    )
                                }
                            }
                        }
                    }
                }

                if (!isImageOnly && message.text.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 310.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF1A1A1C))
                            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(20.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        SelectionContainer {
                            Text(text = message.text, style = textStyle.copy(fontSize = 15.5.sp), color = Color.White)
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .widthIn(max = 310.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF1A1A1C))
                        .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    if (allMimes.isNotEmpty() || allUris.isNotEmpty()) {
                        if (allUris.size > 1) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(bottom = 8.dp)
                            ) {
                                allUris.forEachIndexed { idx, uriStr ->
                                    val m = allMimes.getOrNull(idx) ?: "application/octet-stream"
                                    val n = allNames.getOrNull(idx) ?: "Archivo ${idx + 1}"
                                    if (m.startsWith("image/")) {
                                        AsyncImage(
                                            model = uriStr,
                                            contentDescription = n,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 220.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { previewPhotoUri = uriStr },
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color(0xFF2E2E2E))
                                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                        ) {
                                            val icon = when {
                                                m.startsWith("audio/") -> Icons.Default.GraphicEq
                                                m.contains("pdf") -> Icons.Default.PictureAsPdf
                                                else -> Icons.Default.Description
                                            }
                                            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = if (m.startsWith("audio/")) "Nota de voz" else n,
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .padding(bottom = if (isAudioOnly) 0.dp else 8.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF2E2E2E))
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val icon = when {
                                        mimeType.startsWith("audio/") -> Icons.Default.GraphicEq
                                        mimeType.contains("pdf") -> Icons.Default.PictureAsPdf
                                        else -> Icons.Default.Description
                                    }
                                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (mimeType.startsWith("audio/")) "Nota de voz" else name,
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (!isAudioOnly) {
                            SelectionContainer {
                                Text(text = message.text, style = textStyle, color = Color.White)
                            }
                        }
                    } else {
                        SelectionContainer {
                            Text(text = message.text, style = textStyle, color = Color.White)
                        }
                    }
                }
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Ψ",
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 20.sp,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.width(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                if (isTypingIndicator) {
                    val infiniteTransition = rememberInfiniteTransition(label = "chatgpt_typing")
                    val dotScale by infiniteTransition.animateFloat(
                        initialValue = 0.78f,
                        targetValue = 1.15f,
                        animationSpec = infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                        label = "dotScale"
                    )
                    val dotAlpha by infiniteTransition.animateFloat(
                        initialValue = 0.45f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                        label = "dotAlpha"
                    )
                    Box(
                        modifier = Modifier
                            .padding(vertical = 8.dp)
                            .size(12.dp)
                            .graphicsLayer {
                                scaleX = dotScale
                                scaleY = dotScale
                            }
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = dotAlpha))
                    )
                } else {
                    if (isStreaming) {
                        ChatGptFadeInStreamText(
                            text = message.text,
                            textStyle = textStyle.copy(fontSize = 15.5.sp, lineHeight = 23.sp),
                            textColor = Color(0xFFEDEDED)
                        )
                    } else {
                        SelectionContainer {
                            com.example.ui.components.RichMarkdownText(
                                text = message.text,
                                textStyle = textStyle.copy(fontSize = 15.5.sp, lineHeight = 23.sp),
                                textColor = Color(0xFFEDEDED),
                                onReplyWithImage = { uriAsString ->
                                    onReplyWithImage?.invoke(uriAsString)
                                }
                            )
                        }
                    }

                    if (!isStreaming && message.text.isNotBlank()) {
                        val clipboardManager = LocalClipboardManager.current
                        val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                        var justCopied by remember(message.id) { mutableStateOf(false) }
                        LaunchedEffect(justCopied) {
                            if (justCopied) {
                                kotlinx.coroutines.delay(1800)
                                justCopied = false
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // 1. Copiar limpio (sin símbolos Markdown, listo para Word / APA)
                            IconButton(
                                onClick = {
                                    val cleanWord = message.text
                                        .replace(Regex("```[a-zA-Z0-9]*\\n?"), "")
                                        .replace("```", "")
                                        .replace(Regex("(?m)^#{1,6}\\s+"), "")
                                        .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")
                                        .replace(Regex("\\*(.*?)\\*"), "$1")
                                        .replace(Regex("`([^`]+)`"), "$1")
                                        .trim()
                                    clipboardManager.setText(AnnotatedString(cleanWord))
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                    justCopied = true
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = if (justCopied) Icons.Default.Check else Icons.Outlined.ContentCopy,
                                    contentDescription = "Copiar limpio",
                                    tint = if (justCopied) Color.White else Color.White.copy(alpha = 0.56f),
                                    modifier = Modifier.size(17.dp)
                                )
                            }

                            // 1b. Exportar respuesta individual a PDF
                            val pdfContext = LocalContext.current
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                    runCatching {
                                        val cleanText = message.text
                                            .replace(Regex("```[a-zA-Z0-9]*\\n?"), "")
                                            .replace("```", "")
                                            .replace(Regex("(?m)^#{1,6}\\s+"), "")
                                            .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")
                                            .replace(Regex("\\*(.*?)\\*"), "$1")
                                            .replace(Regex("`([^`]+)`"), "$1")
                                            .trim()
                                        val doc = android.graphics.pdf.PdfDocument()
                                        val titlePaint = android.graphics.Paint().apply {
                                            color = android.graphics.Color.BLACK
                                            textSize = 15f
                                            isFakeBoldText = true
                                            isAntiAlias = true
                                        }
                                        val bodyPaint = android.graphics.Paint().apply {
                                            color = android.graphics.Color.DKGRAY
                                            textSize = 11f
                                            isAntiAlias = true
                                        }
                                        var pageNum = 1
                                        var page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                                        var canvas = page.canvas
                                        canvas.drawText("Nexus — Documento / Caso Resuelto", 40f, 48f, titlePaint)
                                        var y = 78f
                                        for (para in cleanText.split("\n")) {
                                            val words = para.split(" ")
                                            var line = ""
                                            for (w in words) {
                                                val test = if (line.isEmpty()) w else "$line $w"
                                                if (bodyPaint.measureText(test) > 515f) {
                                                    if (y > 790f) {
                                                        doc.finishPage(page)
                                                        pageNum += 1
                                                        page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                                                        canvas = page.canvas
                                                        y = 48f
                                                    }
                                                    canvas.drawText(line, 40f, y, bodyPaint)
                                                    y += 16f
                                                    line = w
                                                } else {
                                                    line = test
                                                }
                                            }
                                            if (line.isNotEmpty()) {
                                                if (y > 790f) {
                                                    doc.finishPage(page)
                                                    pageNum += 1
                                                    page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                                                    canvas = page.canvas
                                                    y = 48f
                                                }
                                                canvas.drawText(line, 40f, y, bodyPaint)
                                            }
                                            y += 18f
                                        }
                                        doc.finishPage(page)
                                        val dir = File(pdfContext.cacheDir, "exports").apply { mkdirs() }
                                        val file = File(dir, "Nexus_Trabajo_${System.currentTimeMillis()}.pdf")
                                        java.io.FileOutputStream(file).use { doc.writeTo(it) }
                                        doc.close()
                                        val uri = androidx.core.content.FileProvider.getUriForFile(pdfContext, "${pdfContext.packageName}.fileprovider", file)
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/pdf"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        pdfContext.startActivity(Intent.createChooser(share, "Exportar PDF"))
                                    }.onFailure {
                                        android.widget.Toast.makeText(pdfContext, "No se pudo exportar el PDF", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = "Exportar PDF",
                                    tint = Color.White.copy(alpha = 0.56f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            // 2. Escuchar respuesta por voz
                            if (onToggleSpeak != null) {
                                IconButton(
                                    onClick = { onToggleSpeak() },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    if (isLoadingSpeechThis) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 1.8.dp,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    } else if (isSpeakingThis) {
                                        Icon(
                                            imageVector = Icons.Outlined.StopCircle,
                                            contentDescription = "Detener lectura",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                                            contentDescription = "Escuchar respuesta",
                                            tint = Color.White.copy(alpha = 0.56f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            // 3. Regenerar
                            if (showRegenerate && onRegenerate != null) {
                                IconButton(
                                    onClick = onRegenerate,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Regenerar",
                                        tint = Color.White.copy(alpha = 0.56f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            if (onRegenerate != null && (message.text.contains("No se pudo conectar", ignoreCase = true) ||
                                message.text.contains("Error de conexión", ignoreCase = true))) {
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .clickable { onRegenerate() }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("Reintentar", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberIsNetworkOnline(): Boolean {
    val context = LocalContext.current
    val cm = remember {
        context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
    }
    var online by remember {
        mutableStateOf(
            runCatching {
                val net = cm.activeNetwork
                val caps = cm.getNetworkCapabilities(net)
                caps?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            }.getOrDefault(true)
        )
    }
    DisposableEffect(cm) {
        val callback = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) { online = true }
            override fun onLost(network: android.net.Network) { online = false }
        }
        runCatching { cm.registerDefaultNetworkCallback(callback) }
        onDispose { runCatching { cm.unregisterNetworkCallback(callback) } }
    }
    return online
}

@Composable
private fun ChatGptFadeInStreamText(
    text: String,
    textStyle: androidx.compose.ui.text.TextStyle,
    textColor: Color
) {
    // Suave desvanecimiento progresivo en las palabras recién generadas (estilo ChatGPT)
    val revealAlpha = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(text.length) {
        revealAlpha.snapTo(0.18f)
        revealAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
        )
    }

    val cleanText = remember(text) {
        text.replace("**", "").replace("### ", "").replace("## ", "")
    }

    val annotated = remember(cleanText, revealAlpha.value) {
        androidx.compose.ui.text.buildAnnotatedString {
            val words = Regex("\\S+\\s*|\\s+").findAll(cleanText).map { it.value }.toList()
            val total = words.size
            val fadeTailCount = minOf(5, total)
            val solidCount = (total - fadeTailCount).coerceAtLeast(0)

            if (solidCount > 0) {
                pushStyle(androidx.compose.ui.text.SpanStyle(color = textColor))
                for (i in 0 until solidCount) append(words[i])
                pop()
            }

            val progress = revealAlpha.value
            for (i in solidCount until total) {
                val posFromEnd = (total - 1) - i // 0 = palabra más reciente
                val baseFactor = when (posFromEnd) {
                    0 -> (0.28f + 0.72f * progress)
                    1 -> (0.52f + 0.48f * progress)
                    2 -> (0.74f + 0.26f * progress)
                    3 -> (0.88f + 0.12f * progress)
                    else -> 0.95f
                }.coerceIn(0.15f, 1f)

                pushStyle(androidx.compose.ui.text.SpanStyle(color = textColor.copy(alpha = baseFactor)))
                append(words[i])
                pop()
            }
        }
    }

    Text(
        text = annotated,
        style = textStyle
    )
}

@Composable
fun GeminiStyleThinkingVisualizer(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "gemini_sparkle")
    
    // Orbital rotation
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * 3.14159265f,
        animationSpec = infiniteRepeatable(
            animation = tween(4500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    // Pulse factor for glows and center core
    val pulseFactor by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    // Floating particles offset drift
    val floatingOffset by infiniteTransition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float"
    )

    androidx.compose.foundation.Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val cx = width / 2f
        val cy = height / 2f
        val baseRadius = width * 0.16f

        // Draw ambient background Gemini glow (Sleek Monochrome Grayscale)
        val ambientBrush = androidx.compose.ui.graphics.Brush.radialGradient(
            colors = listOf(
                Color(0x2EFFFFFF),
                Color(0x0EFFFFFF),
                Color.Transparent
            ),
            center = androidx.compose.ui.geometry.Offset(cx, cy),
            radius = baseRadius * 3f * pulseFactor
        )
        drawCircle(brush = ambientBrush, radius = baseRadius * 3f * pulseFactor, center = androidx.compose.ui.geometry.Offset(cx, cy))

        // Draw the main Black Nucleus core
        drawCircle(
            color = Color.Black,
            radius = baseRadius * 1.1f * pulseFactor,
            center = androidx.compose.ui.geometry.Offset(cx, cy)
        )

        // Draw highly polished white-glowing core border (Gemini core outline)
        drawCircle(
            color = Color.White.copy(alpha = 0.75f),
            radius = baseRadius * 1.1f * pulseFactor,
            center = androidx.compose.ui.geometry.Offset(cx, cy),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx())
        )

        // Draw inner nebulous core (pulsating pearlescent white)
        drawCircle(
            color = Color.White.copy(alpha = 0.2f),
            radius = baseRadius * 0.7f,
            center = androidx.compose.ui.geometry.Offset(cx, cy)
        )

        // Let's draw 8 white orbiting dust particles that form the "intelligence analyzing" constellation:
        val numParticles = 8
        for (i in 0 until numParticles) {
            val angleRad = rotationAngle.toDouble() + (i * (2f * 3.14159265f / numParticles))
            
            // Varying orbit radius per particle to look organic, not a simple wheel
            val orbitRadius = (width * 0.32f) + (2f.dp.toPx() * kotlin.math.sin(angleRad * 2f).toFloat())
            
            // Floating offset introduces three-dimensionality
            val px = cx + orbitRadius * kotlin.math.cos(angleRad).toFloat()
            val py = cy + orbitRadius * kotlin.math.sin(angleRad).toFloat() + (floatingOffset * (i % 3 - 1))

            // Draw particle glow
            drawCircle(
                color = Color.White.copy(alpha = 0.12f),
                radius = 4.dp.toPx(),
                center = androidx.compose.ui.geometry.Offset(px, py)
            )
            // Draw actual solid white particle
            drawCircle(
                color = Color.White,
                radius = (1.5 + (i % 2) * 0.8).dp.toPx(),
                center = androidx.compose.ui.geometry.Offset(px, py)
            )
        }

        // Draw inner spinning particle arcs for tech-chic details
        val arcRadius = width * 0.22f
        val radOffset = rotationAngle.toDouble() * 1.8
        val ax = cx + arcRadius * kotlin.math.cos(radOffset).toFloat()
        val ay = cy + arcRadius * kotlin.math.sin(radOffset).toFloat()
        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = 1.8.dp.toPx(),
            center = androidx.compose.ui.geometry.Offset(ax, ay)
        )
    }
}

@Composable
fun BlackNucleusWithWhiteParticles(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "nucleus_orbit")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * 3.14159265f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_angle"
    )

    // Dynamic scale for a organic pulsing effect on the core
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    androidx.compose.foundation.Canvas(
        modifier = modifier
    ) {
        val centerX = size.width / 2f
        val centerY = size.height / 2f
        val coreRadius = (size.width / 5.5f) * pulseScale

        // Draw outer subtle white glow
        drawCircle(
            color = Color.White.copy(alpha = 0.08f),
            radius = coreRadius * 1.6f,
            center = androidx.compose.ui.geometry.Offset(centerX, centerY)
        )

        // Orbit paths (very faint white circular guidelines)
        val r1 = size.width * 0.35f
        val r2 = size.width * 0.45f
        drawCircle(
            color = Color.White.copy(alpha = 0.06f),
            radius = r1,
            center = androidx.compose.ui.geometry.Offset(centerX, centerY),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.5.dp.toPx())
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.04f),
            radius = r2,
            center = androidx.compose.ui.geometry.Offset(centerX, centerY),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.5.dp.toPx())
        )

        // Draw Core (Núcleo Negro)
        drawCircle(
            color = Color.Black,
            radius = coreRadius,
            center = androidx.compose.ui.geometry.Offset(centerX, centerY)
        )
        // Accent border around the black core
        drawCircle(
            color = Color.White.copy(alpha = 0.5f),
            radius = coreRadius,
            center = androidx.compose.ui.geometry.Offset(centerX, centerY),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
        )

        // Orbiter 1 (circular xy plane)
        val x1 = centerX + r1 * kotlin.math.cos(angle.toDouble()).toFloat()
        val y1 = centerY + r1 * kotlin.math.sin(angle.toDouble()).toFloat()
        drawCircle(
            color = Color.White,
            radius = 2.dp.toPx(),
            center = androidx.compose.ui.geometry.Offset(x1, y1)
        )

        // Orbiter 2 (reverse direction, tilted/elliptical orbit)
        val x2 = centerX + r2 * kotlin.math.cos((-angle + 2.1f).toDouble()).toFloat()
        val y2 = centerY + r2 * kotlin.math.sin((-angle + 2.1f).toDouble()).toFloat() * 0.65f
        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = 1.5.dp.toPx(),
            center = androidx.compose.ui.geometry.Offset(x2, y2)
        )

        // Orbiter 3 (fast, distinct inclination orbit)
        val x3 = centerX + r1 * 1.15f * kotlin.math.cos((angle * 1.6f + 4.2f).toDouble()).toFloat() * 0.3f
        val y3 = centerY + r1 * 1.15f * kotlin.math.sin((angle * 1.6f + 4.2f).toDouble()).toFloat()
        drawCircle(
            color = Color.White.copy(alpha = 0.75f),
            radius = 1.2.dp.toPx(),
            center = androidx.compose.ui.geometry.Offset(x3, y3)
        )
    }
}

@Composable
fun AudioVisualizer(rmsLevel: Float, modifier: Modifier = Modifier) {
    val smoothedAmplitude by animateFloatAsState(
        targetValue = (rmsLevel.coerceIn(0f, 15f) / 15f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
        label = "rms_wave"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "audio_visualizer")
    val timePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "time_phase"
    )

    androidx.compose.foundation.Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val centerY = height / 2f
        val maxAmplitude = height * 0.95f

        val barWidth = 3.dp.toPx()
        val spacing = 3.dp.toPx()
        val totalBarSpace = barWidth + spacing
        val numBars = (width / totalBarSpace).toInt().coerceIn(12, 40)

        val actualWaveWidth = numBars * totalBarSpace - spacing
        val startX = (width - actualWaveWidth) / 2f

        val path = androidx.compose.ui.graphics.Path()
        var pathStarted = false

        for (i in 0 until numBars) {
            val x = startX + i * totalBarSpace + barWidth / 2f
            val t = i.toFloat() / (numBars - 1).coerceAtLeast(1)
            val taper = kotlin.math.sin(t * Math.PI).toFloat()

            // Dynamic, lively voice wave using composite sines
            val wave1 = kotlin.math.sin(timePhase + i * 0.25f)
            val wave2 = kotlin.math.cos(timePhase * 1.4f - i * 0.15f)
            val waveNoise = kotlin.math.abs(wave1 * 0.5f + wave2 * 0.5f)

            // Flowing base movement even during silence
            val baseline = 0.12f + waveNoise * 0.08f

            // Dynamic audio scaling
            val audioScale = (0.2f + waveNoise * 0.8f) * smoothedAmplitude * 1.3f

            val totalScale = taper * (baseline + audioScale)
            val barHeight = (totalScale * maxAmplitude).coerceIn(4.dp.toPx(), maxAmplitude)

            val yStart = centerY - barHeight / 2f
            val yEnd = centerY + barHeight / 2f

            val alpha = (0.35f + taper * 0.65f).coerceIn(0f, 1f)

            drawLine(
                color = Color.White.copy(alpha = alpha),
                start = androidx.compose.ui.geometry.Offset(x, yStart),
                end = androidx.compose.ui.geometry.Offset(x, yEnd),
                strokeWidth = barWidth,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )

            val py = centerY + wave1 * (barHeight * 0.35f)
            if (!pathStarted) {
                path.moveTo(x, py)
                pathStarted = true
            } else {
                path.lineTo(x, py)
            }
        }

        drawPath(
            path = path,
            color = Color.White.copy(alpha = 0.35f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = 1.5.dp.toPx(),
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        )
    }
}

private data class Particle3D(
    val initialRadius: Float,
    val rotationSpeed: Float,
    val tiltX: Float,
    val tiltY: Float,
    val tiltZ: Float,
    val phaseOffset: Float,
    val baseSize: Float
)

@Composable
fun ParticleThreeDOrb(modifier: Modifier = Modifier, rmsLevel: Float = 0f) {
    val particles = remember {
        List(18) { index ->
            val random = java.util.Random(index.toLong() * 97)
            Particle3D(
                initialRadius = 0.35f + random.nextFloat() * 0.45f,
                rotationSpeed = 0.5f + random.nextFloat() * 1.5f,
                tiltX = random.nextFloat() * (Math.PI.toFloat() * 2),
                tiltY = random.nextFloat() * (Math.PI.toFloat() * 2),
                tiltZ = random.nextFloat() * (Math.PI.toFloat() * 2),
                phaseOffset = random.nextFloat() * (Math.PI.toFloat() * 2),
                baseSize = 1.5f + random.nextFloat() * 2.5f
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "particle_orb_3d")
    val time by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "time"
    )

    // Calculate a dynamic scale factor based on rmsLevel
    val targetScale = remember(rmsLevel) {
        val normalizedRms = (rmsLevel + 2.0f).coerceIn(0f, 10f) / 10f
        1.0f + (normalizedRms * 0.5f)
    }
    
    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(150, easing = FastOutSlowInEasing),
        label = "orb_scale"
    )

    androidx.compose.foundation.Canvas(modifier = modifier) {
        val diameter = size.minDimension
        val radius = diameter / 2f
        val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)

        // Draw solid background sphere circle
        drawCircle(
            color = Color(0xFF0F0F11),
            radius = radius
        )

        // Draw subtle stroke around the disc
        drawCircle(
            color = Color.White.copy(alpha = 0.35f),
            radius = radius,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
        )
        
        // Render Holographic Spectrogram if audio is playing/recording
        if (rmsLevel > 0f || animatedScale > 1.05f) {
            val numRings = 4
            for (i in 0 until numRings) {
                val ringScale = 1f + (animatedScale - 1f) * (i + 1) * 0.5f
                val ringAlpha = (0.4f - (i * 0.1f)).coerceAtLeast(0f)
                drawCircle(
                    color = Color(0xFFE4E4E7).copy(alpha = ringAlpha),
                    radius = radius * ringScale,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                )
            }
        }

        val maxRadius = radius * 0.85f * animatedScale

        // Draw particles with 3D projection
        particles.forEach { particle ->
            val angle = time * (particle.rotationSpeed * animatedScale) + particle.phaseOffset
            
            // 3D coords
            val x0 = particle.initialRadius * kotlin.math.cos(angle) * animatedScale
            val y0 = 0f
            val z0 = particle.initialRadius * kotlin.math.sin(angle) * animatedScale


            // Tilt X (pitch)
            val cx = kotlin.math.cos(particle.tiltX)
            val sx = kotlin.math.sin(particle.tiltX)
            val x1 = x0
            val y1 = y0 * cx - z0 * sx
            val z1 = y0 * sx + z0 * cx

            // Tilt Y (yaw)
            val cy = kotlin.math.cos(particle.tiltY)
            val sy = kotlin.math.sin(particle.tiltY)
            val x2 = x1 * cy + z1 * sy
            val y2 = y1
            val z2 = -x1 * sy + z1 * cy

            // Tilt Z (roll)
            val cz = kotlin.math.cos(particle.tiltZ)
            val sz = kotlin.math.sin(particle.tiltZ)
            val rx = x2 * cz - y2 * sz
            val ry = x2 * sz + y2 * cz
            val rz = z2 // maps from -1 to 1 basically

            // Projection & depth cues (shading)
            val normalizedZ = (rz + 1f) / 2f // 0f to 1f
            val scale = 0.5f + normalizedZ * 1.1f
            val alpha = 0.15f + normalizedZ * 0.85f

            val screenX = center.x + rx * maxRadius
            val screenY = center.y + ry * maxRadius

            drawCircle(
                color = Color.White.copy(alpha = alpha),
                radius = particle.baseSize.dp.toPx() * scale,
                center = androidx.compose.ui.geometry.Offset(screenX, screenY)
            )
        }
    }
}

private class OrbitParticle(
    val ringIndex: Int,
    val speed: Float,
    val phase: Float,
    val size: Float,
    val alpha: Float,
    val radiusFactor: Float,
    val type: Int, // 0 = Glowing Circle, 1 = Rotating Micro-Diamond, 2 = Tech Coordinate Crosshair
    val color: Color
)

@Composable
fun DynamicNucleusAvatar(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "nucleus_anim")
    
    // Core pulse animation
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    
    // Rotation angle
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(4500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    // Orbit tilt configurations for 5 distinct planes (in radians)
    val tilts = remember {
        listOf(
            0f,                         // Horizontal plane
            0.523f,                     // 30 degrees tilt
            -0.523f,                    // -30 degrees tilt
            1.047f,                     // 60 degrees tilt
            -1.047f                     // -60 degrees tilt
        )
    }

    // High fidelity gyroscopic particle states with modern energetic colors
    val particles = remember {
        List(20) { index ->
            val random = java.util.Random(index.toLong() * 9531)
            val direction = if (index % 2 == 0) 1f else -1f
            // Diverse shapes: Circles, Diamonds, Precision coordinates
            val type = index % 3
            // Dynamic palette: monochromely white with slight silver/gray shading to preserve depth
            val color = when (index % 4) {
                0 -> Color(0xFFFFFFFF) // Pure white
                1 -> Color(0xFFE5E5E5) // Clean white
                2 -> Color(0xFFF2F2F2) // Silver white
                else -> Color.White    // Photonic white
            }
            OrbitParticle(
                ringIndex = index % tilts.size,
                speed = (0.5f + random.nextFloat() * 1.3f) * direction,
                phase = random.nextFloat() * (Math.PI.toFloat() * 2),
                size = 1.2f + random.nextFloat() * 2.5f,
                alpha = 0.45f + random.nextFloat() * 0.55f,
                radiusFactor = 0.4f + random.nextFloat() * 0.5f,
                type = type,
                color = color
            )
        }
    }

    androidx.compose.foundation.Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val center = androidx.compose.ui.geometry.Offset(width / 2f, height / 2f)
        val outerRadius = size.minDimension / 2f
        
        // Helper to draw modern holographic geometric shapes
        fun drawQuantumParticle(
            pos: androidx.compose.ui.geometry.Offset,
            pColor: Color,
            alpha: Float,
            sizePx: Float,
            type: Int
        ) {
            val paintColor = pColor.copy(alpha = alpha)
            when (type) {
                1 -> { // Micro-Diamond
                    val path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(pos.x, pos.y - sizePx * 1.2f)
                        lineTo(pos.x + sizePx * 1.2f, pos.y)
                        lineTo(pos.x, pos.y + sizePx * 1.2f)
                        lineTo(pos.x - sizePx * 1.2f, pos.y)
                        close()
                    }
                    drawPath(path = path, color = paintColor)
                }
                2 -> { // Technical calibration crosshair (+)
                    val len = sizePx * 1.5f
                    drawLine(
                        color = paintColor,
                        start = androidx.compose.ui.geometry.Offset(pos.x - len, pos.y),
                        end = androidx.compose.ui.geometry.Offset(pos.x + len, pos.y),
                        strokeWidth = 0.8.dp.toPx()
                    )
                    drawLine(
                        color = paintColor,
                        start = androidx.compose.ui.geometry.Offset(pos.x, pos.y - len),
                        end = androidx.compose.ui.geometry.Offset(pos.x, pos.y + len),
                        strokeWidth = 0.8.dp.toPx()
                    )
                }
                else -> { // Hyper-glowing circular light node
                    drawCircle(
                        color = paintColor,
                        radius = sizePx,
                        center = pos
                    )
                }
            }
        }

        // 1. Sleek black background glass core sphere
        drawCircle(
            color = Color.Black,
            radius = outerRadius
        )
        
        // 2. High-precision thin outer containment ring
        drawCircle(
            color = Color.White.copy(alpha = 0.45f),
            radius = outerRadius - 1.dp.toPx(),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.8.dp.toPx())
        )

        // 3. Render 3D Wireframe Gyroscopic Path Rings
        tilts.forEach { tilt ->
            val path = androidx.compose.ui.graphics.Path()
            val steps = 48
            for (i in 0..steps) {
                val angle = (2 * Math.PI * i / steps).toFloat()
                // Flatten circles to look like a 3D ellipse
                val ux = outerRadius * 0.75f * kotlin.math.cos(angle)
                val uy = outerRadius * 0.75f * kotlin.math.sin(angle) * 0.28f
                
                // Rotate coordinates using 2D rotation matrix around origin
                val rx = ux * kotlin.math.cos(tilt) - uy * kotlin.math.sin(tilt)
                val ry = ux * kotlin.math.sin(tilt) + uy * kotlin.math.cos(tilt)
                
                val px = center.x + rx
                val py = center.y + ry
                
                if (i == 0) {
                    path.moveTo(px, py)
                } else {
                    path.lineTo(px, py)
                }
            }
            drawPath(
                path = path,
                color = Color.White.copy(alpha = 0.08f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 0.8.dp.toPx(),
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4f, 8f), 0f)
                )
            )
        }

        // 4. Calculate and project all active particle coordinates and visual trails
        val calculated = particles.map { p ->
            val angle = p.speed * rotationAngle + p.phase
            val r = outerRadius * p.radiusFactor
            val tilt = tilts[p.ringIndex]
            
            // Primary node
            val ux = r * kotlin.math.cos(angle)
            val uy = r * kotlin.math.sin(angle) * 0.28f
            val rx = ux * kotlin.math.cos(tilt) - uy * kotlin.math.sin(tilt)
            val ry = ux * kotlin.math.sin(tilt) + uy * kotlin.math.cos(tilt)
            val px = center.x + rx
            val py = center.y + ry
            
            // Lagging motion trail node
            val trailAngle = angle - (0.12f * p.speed)
            val tux = r * kotlin.math.cos(trailAngle)
            val tuy = r * kotlin.math.sin(trailAngle) * 0.28f
            val trx = tux * kotlin.math.cos(tilt) - tuy * kotlin.math.sin(tilt)
            val tryCoord = tux * kotlin.math.sin(tilt) + tuy * kotlin.math.cos(tilt)
            val tx = center.x + trx
            val ty = center.y + tryCoord
            
            // Depth/z-order identifier based on orbit sine wave phase
            val isBehind = kotlin.math.sin(angle) < 0
            
            val finalAlpha = if (isBehind) p.alpha * 0.35f else p.alpha * 0.95f
            val finalSize = if (isBehind) p.size * 0.7f else p.size * 1.3f
            
            // Return structured projections
            com.example.ui.screens.ParticleProjection(
                pos = androidx.compose.ui.geometry.Offset(px, py),
                trailPos = androidx.compose.ui.geometry.Offset(tx, ty),
                alpha = finalAlpha,
                size = finalSize,
                particle = p,
                isBehind = isBehind
            )
        }

        // 5. Draw quantum-mesh neural lines connecting physics-proximate particles
        for (i in calculated.indices) {
            val p1 = calculated[i]
            for (j in (i + 1) until calculated.size) {
                val p2 = calculated[j]
                
                val dx = p1.pos.x - p2.pos.x
                val dy = p1.pos.y - p2.pos.y
                val distSq = dx * dx + dy * dy
                val maxDistPx = 25.dp.toPx()
                val maxDistSq = maxDistPx * maxDistPx
                
                if (distSq < maxDistSq) {
                    val dist = kotlin.math.sqrt(distSq)
                    val proximity = 1f - (dist / maxDistPx)
                    // Faint holographic neural linkage lines
                    val linkAlpha = 0.09f * proximity * p1.alpha * p2.alpha
                    
                    drawLine(
                        color = Color.White.copy(alpha = linkAlpha),
                        start = p1.pos,
                        end = p2.pos,
                        strokeWidth = 0.6.dp.toPx()
                    )
                }
            }
        }
        
        // Pass A: Draw background trails and particles behind central core
        calculated.filter { it.isBehind }.forEach { proj ->
            // Faded motion trail
            drawQuantumParticle(
                pos = proj.trailPos,
                pColor = proj.particle.color,
                alpha = proj.alpha * 0.3f,
                sizePx = (proj.size * 0.75f).dp.toPx(),
                type = proj.particle.type
            )
            // Main node
            drawQuantumParticle(
                pos = proj.pos,
                pColor = proj.particle.color,
                alpha = proj.alpha,
                sizePx = proj.size.dp.toPx(),
                type = proj.particle.type
            )
        }

        // 6. Central Holographic Pulsing Core (with layered radial glow)
        // Layer 1: Soft outer glowing aura
        drawCircle(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.16f * pulseScale), Color.Transparent),
                center = center,
                radius = outerRadius * 0.7f
            ),
            radius = outerRadius * 0.7f,
            center = center
        )
        
        // Layer 2: Middle breathing plasma envelope
        drawCircle(
            color = Color.White.copy(alpha = 0.1f * (2f - pulseScale)),
            radius = outerRadius * 0.42f * pulseScale,
            center = center
        )
        
        // Layer 3: Solid-looking inner core
        drawCircle(
            color = Color.White.copy(alpha = 0.26f),
            radius = outerRadius * 0.28f,
            center = center
        )
        
        // Layer 4: Intense, white-hot center spark
        drawCircle(
            color = Color.White,
            radius = outerRadius * 0.16f * pulseScale,
            center = center
        )

        // Draw the word "US" in the core with native Canvas text capabilities
        val paint = android.graphics.Paint().apply {
            color = android.graphics.Color.BLACK // High-contrast black color on top of white spark core
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = (outerRadius * 0.18f).coerceAtLeast(10f)
            isAntiAlias = true
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
        val fontMetrics = paint.fontMetrics
        val textY = center.y - (fontMetrics.ascent + fontMetrics.descent) / 2f
        drawContext.canvas.nativeCanvas.drawText("US", center.x, textY, paint)

        // Pass B: Draw foreground trails and particles in front of the central core
        calculated.filter { !it.isBehind }.forEach { proj ->
            // Faded motion trail
            drawQuantumParticle(
                pos = proj.trailPos,
                pColor = proj.particle.color,
                alpha = proj.alpha * 0.4f,
                sizePx = (proj.size * 0.8f).dp.toPx(),
                type = proj.particle.type
            )
            // Main node
            drawQuantumParticle(
                pos = proj.pos,
                pColor = proj.particle.color,
                alpha = proj.alpha,
                sizePx = proj.size.dp.toPx(),
                type = proj.particle.type
            )
        }
    }
}

// Help struct to pass modern complex orbital projection data cleanly on Canvas
private data class ParticleProjection(
    val pos: androidx.compose.ui.geometry.Offset,
    val trailPos: androidx.compose.ui.geometry.Offset,
    val alpha: Float,
    val size: Float,
    val particle: OrbitParticle,
    val isBehind: Boolean
)

private data class AureaParticleSeed(
    val radiusFactor: Float,
    val angleOffset: Double,
    val speed: Double,
    val tiltX: Double,
    val tiltY: Double,
    val baseSize: Float,
    val brightness: Float
)

/**
 * Visualizador moderno de partículas 3D + anillos armónicos en blanco y negro puro a 60 fps.
 * Se actualiza directamente con `withFrameNanos` sin recomposiciones de Compose.
 */
@Composable
fun AureaParticleOrbVisualizer(
    readAudioLevel: () -> Float,
    isMuted: Boolean,
    isAiSpeaking: Boolean,
    isConnecting: Boolean,
    modifier: Modifier = Modifier
) {
    val particles = remember {
        List(115) { i ->
            val seed = i.toDouble() * 1.61803398875
            val abs1 = kotlin.math.abs((kotlin.math.sin(seed * 12.9898) * 43758.5453) % 1.0)
            val abs2 = kotlin.math.abs((kotlin.math.sin(seed * 78.233) * 24634.6345) % 1.0)
            val abs3 = kotlin.math.abs((kotlin.math.sin(seed * 39.425) * 19283.4712) % 1.0)
            val dir = if (i % 2 == 0) 1.0 else -1.0
            AureaParticleSeed(
                radiusFactor = 0.56f + abs1.toFloat() * 0.42f,
                angleOffset = abs2 * Math.PI * 2.0,
                speed = (0.28 + abs3 * 0.72) * dir,
                tiltX = (abs1 - 0.5) * 1.55,
                tiltY = (abs2 - 0.5) * 1.15,
                baseSize = 1.1f + abs3.toFloat() * 2.2f,
                brightness = 0.35f + abs1.toFloat() * 0.65f
            )
        }
    }

    var timeSec by remember { mutableDoubleStateOf(0.0) }
    var smoothedEnergy by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        val startNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { frameNanos ->
                timeSec = (frameNanos - startNanos) / 1_000_000_000.0
                val raw = if (isMuted) 0f else readAudioLevel().coerceIn(0f, 1f)
                smoothedEnergy = if (raw > smoothedEnergy) {
                    smoothedEnergy * 0.3f + raw * 0.7f
                } else {
                    smoothedEnergy * 0.85f + raw * 0.15f
                }
            }
        }
    }

    androidx.compose.foundation.Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val center = androidx.compose.ui.geometry.Offset(cx, cy)
        val baseR = size.minDimension * 0.42f
        val energy = smoothedEnergy.coerceIn(0f, 1f)
        val breathe = kotlin.math.sin(timeSec * if (isAiSpeaking) 3.2 else 1.7).toFloat() * 0.035f
        val pulseScale = (1f + breathe) + energy * (if (isAiSpeaking) 0.24f else 0.30f)

        // 1. Halo radial monocromático suave
        val glowR = baseR * (1.05f + energy * 0.55f)
        drawCircle(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.14f + energy * 0.22f),
                    Color.White.copy(alpha = 0.05f + energy * 0.08f),
                    Color.Transparent
                ),
                center = center,
                radius = glowR
            ),
            radius = glowR,
            center = center
        )

        // 2. Anillos armónicos orgánicos reactivos a la voz
        for (rIdx in 0..1) {
            val phase = timeSec * (if (isAiSpeaking) 2.4 else 1.3) + rIdx * 1.4
            val path = androidx.compose.ui.graphics.Path()
            val steps = 72
            for (s in 0..steps) {
                val a = (s.toDouble() / steps) * Math.PI * 2.0
                val wave = kotlin.math.sin(a * (if (rIdx == 0) 6.0 else 4.0) + phase) * (0.02 + energy * 0.11)
                val rr = baseR * (if (rIdx == 0) 0.56f else 0.72f) * (1f + wave.toFloat()) * (1f + energy * 0.14f)
                val px = cx + kotlin.math.cos(a).toFloat() * rr
                val py = cy + kotlin.math.sin(a).toFloat() * rr
                if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            val ringAlpha = if (rIdx == 0) (0.28f + energy * 0.45f) else (0.12f + energy * 0.25f)
            drawPath(
                path = path,
                color = Color.White.copy(alpha = ringAlpha),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = (if (rIdx == 0) 1.2f else 0.8f).dp.toPx())
            )
        }

        // 3. 115 partículas orbitales 3D proyectadas con profundidad
        val speedMult = when {
            isConnecting -> 0.55
            isMuted -> 0.35
            else -> 1.0 + energy * 1.85
        }
        val spread = if (isMuted) 0.78f else (1f + energy * 0.34f)
        for (p in particles) {
            val ang = p.angleOffset + timeSec * p.speed * speedMult
            val rr = baseR * p.radiusFactor * spread
            val x0 = kotlin.math.cos(ang).toFloat() * rr
            val z0 = kotlin.math.sin(ang).toFloat() * rr
            val y0 = kotlin.math.sin(ang * 2.0 + p.tiltX).toFloat() * rr * 0.22f

            val cy1 = kotlin.math.cos(p.tiltX).toFloat()
            val sy1 = kotlin.math.sin(p.tiltX).toFloat()
            val y1 = y0 * cy1 - z0 * sy1
            val z1 = y0 * sy1 + z0 * cy1

            val cx2 = kotlin.math.cos(p.tiltY).toFloat()
            val sx2 = kotlin.math.sin(p.tiltY).toFloat()
            val x2 = x0 * cx2 + z1 * sx2
            val z2 = -x0 * sx2 + z1 * cx2

            val depth = ((z2 / baseR.coerceAtLeast(1f)) * 0.5f + 0.5f).coerceIn(0f, 1f)
            val radiusPx = (p.baseSize * (0.62f + depth * 0.85f) * (1f + energy * 0.42f)).dp.toPx() * 0.5f
            val alpha = (p.brightness * (0.16f + depth * 0.84f) * (if (isMuted) 0.45f else (0.72f + energy * 0.28f))).coerceIn(0f, 1f)

            drawCircle(
                color = Color.White.copy(alpha = alpha),
                radius = radiusPx,
                center = androidx.compose.ui.geometry.Offset(cx + x2, cy + y1)
            )
        }

        // 4. Núcleo central luminoso minimalista
        val coreR = baseR * 0.21f * pulseScale
        drawCircle(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isMuted) 0.35f else 0.98f),
                    Color.White.copy(alpha = if (isMuted) 0.14f else 0.45f),
                    Color.Transparent
                ),
                center = center,
                radius = coreR * 1.4f
            ),
            radius = coreR * 1.4f,
            center = center
        )
        drawCircle(
            color = Color.White.copy(alpha = if (isMuted) 0.45f else 1f),
            radius = coreR * 0.52f,
            center = center
        )
    }
}

/**
 * Interfaz de voz en tiempo real de nueva generación — shader fluido GPU AGSL (Android 13+)
 * con respaldo orgánico Canvas, nombre de IA editable, título de chat editable e interrupción táctil.
 */
@Composable
private fun AureaLiveVoiceOverlay(
    assistantName: String,
    aiVoiceName: String,
    sessionTitle: String,
    isConnecting: Boolean,
    isReconnecting: Boolean,
    isMuted: Boolean,
    isAiSpeaking: Boolean,
    visualState: Int,
    statusText: String,
    userTranscript: String,
    aiTranscript: String,
    errorMessage: String?,
    isCameraEnabled: Boolean,
    useFrontCamera: Boolean,
    crisisBannerVisible: Boolean,
    isMediationMode: Boolean,
    otherPersonName: String,
    relationshipContext: String,
    debateListenMode: Boolean,
    speakerSelectionMode: Int,
    detectedSpeakerLabel: String,
    isCalibratingVoice: Boolean,
    calibrationProgress: Float,
    calibrationStatusMessage: String?,
    hasVoiceCalibration: Boolean,
    debateTensionLevel: Float,
    calmPauseSecondsRemaining: Int,
    vocalProsodyLabel: String = "",
    readSpectrum: () -> com.example.ui.components.LiveAudioSpectrum,
    onRenameAssistant: (String) -> Unit,
    onRenameSession: (String) -> Unit,
    onInterruptAi: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleCamera: (Boolean) -> Unit,
    onFlipCamera: () -> Unit,
    onVideoFrame: (ByteArray) -> Unit,
    onDismissCrisis: () -> Unit,
    onConfigureMediation: (Boolean, String, String, Boolean) -> Unit,
    onSelectSpeaker: (Int) -> Unit,
    onToggleDebateListen: () -> Unit,
    onStartVoiceCalibration: () -> Unit,
    onRequestMediationNow: () -> Unit,
    onRequestCaseSummary: () -> Unit,
    onStartCalmPause: () -> Unit,
    onCancelCalmPause: () -> Unit,
    onSelectVoice: (String) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted: Boolean ->
        if (granted) onToggleCamera(true)
    }
    val lang = com.example.ui.i18n.LocalNexusStrings.current.langCode
    var showRenameAi by remember { mutableStateOf(false) }
    var aiDraft by remember { mutableStateOf("") }
    var showRenameChat by remember { mutableStateOf(false) }
    var chatDraft by remember { mutableStateOf("") }
    var showMediationDialog by remember { mutableStateOf(false) }
    var showLiveSubtitles by remember { mutableStateOf(true) }
    var mediationEnabledDraft by remember { mutableStateOf(isMediationMode) }
    var otherNameDraft by remember { mutableStateOf(otherPersonName) }
    var relationDraft by remember { mutableStateOf(relationshipContext) }
    var debateDraft by remember { mutableStateOf(debateListenMode) }

    val localizedStatus = when {
        isReconnecting -> com.example.ui.i18n.tr(lang, "Reconectando...", "Reconnecting...", "Verbinde neu...", "Reconnexion...", "Reconectando...", "Riconnessione...")
        isConnecting -> com.example.ui.i18n.tr(lang, "Conectando...", "Connecting...", "Verbinde...", "Connexion...", "Conectando...", "Connessione...")
        isAiSpeaking -> com.example.ui.i18n.tr(lang, "Hablando", "Speaking", "Spricht", "Parle", "Falando", "Sta parlando")
        isMuted -> com.example.ui.i18n.tr(lang, "En pausa", "Paused", "Pausiert", "En pause", "Em pausa", "In pausa")
        visualState == 2 -> com.example.ui.i18n.tr(lang, "Pensando...", "Thinking...", "Denkt nach...", "Réfléchit...", "Pensando...", "Sta pensando...")
        errorMessage == null -> com.example.ui.i18n.tr(lang, "Escuchando", "Listening", "Hört zu", "Écoute", "Ouvindo", "In ascolto")
        else -> statusText
    }

    if (showRenameAi) {
        AlertDialog(
            onDismissRequest = { showRenameAi = false },
            containerColor = Color(0xFF141414),
            title = { Text(com.example.ui.i18n.tr(lang, "Nombre de tu IA", "Your AI Name", "KI-Name", "Nom de votre IA", "Nome da sua IA", "Nome della tua IA"), color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = aiDraft,
                    onValueChange = { aiDraft = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color.White, unfocusedBorderColor = Color(0xFF333333))
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (aiDraft.trim().isNotBlank()) onRenameAssistant(aiDraft.trim())
                        showRenameAi = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) { Text(com.example.ui.i18n.tr(lang, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva"), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showRenameAi = false }) {
                    Text(com.example.ui.i18n.tr(lang, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), color = TextSecondary)
                }
            }
        )
    }

    if (showRenameChat) {
        AlertDialog(
            onDismissRequest = { showRenameChat = false },
            containerColor = Color(0xFF141414),
            title = { Text(com.example.ui.i18n.tr(lang, "Nombre de este chat", "Live chat name", "Chat-Name", "Nom de cette session", "Nome desta conversa", "Nome di questa chat"), color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = chatDraft,
                    onValueChange = { chatDraft = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color.White, unfocusedBorderColor = Color(0xFF333333))
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (chatDraft.trim().isNotBlank()) onRenameSession(chatDraft.trim())
                        showRenameChat = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) { Text(com.example.ui.i18n.tr(lang, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva"), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showRenameChat = false }) {
                    Text(com.example.ui.i18n.tr(lang, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), color = TextSecondary)
                }
            }
        )
    }

    if (showMediationDialog) {
        val relationOptions = listOf(
            com.example.ui.i18n.tr(lang, "Pareja", "Partner", "Partner", "Partenaire", "Parceiro(a)", "Partner"),
            com.example.ui.i18n.tr(lang, "Familiar", "Family", "Familie", "Famille", "Família", "Famiglia"),
            com.example.ui.i18n.tr(lang, "Amigo/a", "Friend", "Freund/in", "Ami(e)", "Amigo(a)", "Amico/a"),
            com.example.ui.i18n.tr(lang, "Socio/a", "Business partner", "Geschäftspartner", "Associé(e)", "Sócio(a)", "Socio/a")
        )
        AlertDialog(
            onDismissRequest = { showMediationDialog = false },
            containerColor = Color(0xFF141414),
            title = {
                Text(
                    com.example.ui.i18n.tr(lang, "Sesión en vivo", "Live session", "Live-Sitzung", "Session en direct", "Sessão ao vivo", "Sessione live"),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF222222))
                                .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                                .clickable {
                                    showMediationDialog = false
                                    aiDraft = assistantName
                                    showRenameAi = true
                                }
                                .padding(horizontal = 11.dp, vertical = 7.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                            Text(
                                com.example.ui.i18n.tr(lang, "Renombrar IA", "Rename AI", "KI umbenennen", "Renommer IA", "Renomear IA", "Rinomina IA"),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF222222))
                                .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                                .clickable {
                                    showMediationDialog = false
                                    chatDraft = sessionTitle
                                    showRenameChat = true
                                }
                                .padding(horizontal = 11.dp, vertical = 7.dp)
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                            Text(
                                com.example.ui.i18n.tr(lang, "Título sesión", "Session title", "Sitzungstitel", "Titre session", "Título sessão", "Titolo sessione"),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }

                    Text(
                        text = com.example.ui.i18n.tr(lang, "Voz en vivo", "Live voice", "Live-Stimme", "Voix en direct", "Voz ao vivo", "Voce live"),
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    val neuralVoices = listOf(
                        "Aoede" to "Aoede · Cálida",
                        "Kore" to "Kore · Serena",
                        "Leda" to "Leda · Suave",
                        "Zephyr" to "Zephyr · Clara",
                        "Puck" to "Puck · Ágil",
                        "Fenrir" to "Fenrir · Grave",
                        "Orus" to "Orus · Firme",
                        "Charon" to "Charon · Profunda"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(neuralVoices) { (id, label) ->
                            val selected = aiVoiceName == id
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) Color.White else Color(0xFF222222))
                                    .border(1.dp, Color.White.copy(alpha = if (selected) 1f else 0.2f), CircleShape)
                                    .clickable { onSelectVoice(id) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) Color.Black else Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                com.example.ui.i18n.tr(lang, "Activar terapia / debate", "Enable therapy / debate", "Therapie / Debatte", "Activer thérapie / débat", "Ativar terapia / debate", "Attiva terapia / dibattito"),
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                com.example.ui.i18n.tr(lang, "Diferencia ambas voces y media con neutralidad.", "Separates both voices and mediates neutrally.", "Trennt beide Stimmen neutral.", "Sépare les deux voix de façon neutre.", "Separa ambas as vozes com neutralidade.", "Separa entrambe le voci con neutralità."),
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = mediationEnabledDraft,
                            onCheckedChange = { mediationEnabledDraft = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = Color.White,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = Color(0xFF2B2B2B)
                            )
                        )
                    }

                    if (mediationEnabledDraft) {
                        OutlinedTextField(
                            value = otherNameDraft,
                            onValueChange = { otherNameDraft = it },
                            singleLine = true,
                            label = {
                                Text(
                                    com.example.ui.i18n.tr(lang, "Otra persona", "Other person", "Andere Person", "Autre personne", "Outra pessoa", "Altra persona"),
                                    fontSize = 11.sp
                                )
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color.White,
                                unfocusedBorderColor = Color(0xFF333333),
                                focusedLabelColor = Color.White,
                                unfocusedLabelColor = Color.Gray
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(relationOptions) { rel ->
                                val selected = relationDraft == rel
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (selected) Color.White else Color(0xFF222222))
                                        .border(1.dp, Color.White.copy(alpha = if (selected) 1f else 0.2f), CircleShape)
                                        .clickable { relationDraft = rel }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = rel,
                                        color = if (selected) Color.Black else Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    com.example.ui.i18n.tr(lang, "Escucha sin interrumpir", "Silent debate listening", "Zuhören ohne Unterbrechen", "Écoute sans interrompre", "Escuta sem interromper", "Ascolto senza interrompere"),
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    com.example.ui.i18n.tr(lang, "Interviene al tocar «Mediar ahora».", "Intervenes on “Mediate now”.", "Spricht bei „Jetzt vermitteln“.", "Intervient sur « Médier ».", "Intervém em «Mediar agora».", "Interviene su «Media ora»."),
                                    color = Color.White.copy(alpha = 0.58f),
                                    fontSize = 10.sp
                                )
                            }
                            Switch(
                                checked = debateDraft,
                                onCheckedChange = { debateDraft = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.Black,
                                    checkedTrackColor = Color.White,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = Color(0xFF2B2B2B)
                                )
                            )
                        }

                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF1C1C1C))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = if (hasVoiceCalibration)
                                    com.example.ui.i18n.tr(lang, "Tu voz está calibrada", "Your voice is calibrated", "Stimme kalibriert", "Voix calibrée", "Voz calibrada", "Voce calibrata")
                                else
                                    com.example.ui.i18n.tr(lang, "Calibrar mi voz (2s)", "Calibrate my voice (2s)", "Stimme kalibrieren (2s)", "Calibrer ma voix (2s)", "Calibrar minha voz (2s)", "Calibra la mia voce (2s)"),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = com.example.ui.i18n.tr(lang, "Habla 2 segundos para mejorar la detección automática.", "Speak 2 seconds to improve auto detection.", "2 Sekunden sprechen für bessere Erkennung.", "Parlez 2 secondes pour affiner la détection.", "Fale 2 segundos para melhorar a detecção.", "Parla 2 secondi per migliorare il rilevamento."),
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 10.sp
                            )
                            if (isCalibratingVoice) {
                                LinearProgressIndicator(
                                    progress = { calibrationProgress },
                                    color = Color.White,
                                    trackColor = Color(0xFF333333),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (!calibrationStatusMessage.isNullOrBlank()) {
                                Text(
                                    text = calibrationStatusMessage,
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Button(
                                onClick = onStartVoiceCalibration,
                                enabled = !isCalibratingVoice,
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isCalibratingVoice)
                                        com.example.ui.i18n.tr(lang, "Escuchando...", "Listening...", "Höre zu...", "Écoute...", "Ouvindo...", "Ascolto...")
                                    else
                                        com.example.ui.i18n.tr(lang, "Calibrar mi voz (2s)", "Calibrate my voice (2s)", "Stimme kalibrieren (2s)", "Calibrer ma voix (2s)", "Calibrar minha voz (2s)", "Calibra la mia voce (2s)"),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onConfigureMediation(mediationEnabledDraft, otherNameDraft, relationDraft, debateDraft)
                        showMediationDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) {
                    Text(com.example.ui.i18n.tr(lang, "Aplicar", "Apply", "Anwenden", "Appliquer", "Aplicar", "Applica"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMediationDialog = false }) {
                    Text(com.example.ui.i18n.tr(lang, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), color = TextSecondary)
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Resplandor dinámico blanco en el borde inferior estilo Gemini Live (detrás de la cápsula)
        com.example.ui.components.NexusBottomHorizonGlow(
            readSpectrum = readSpectrum,
            stateMode = visualState,
            isMuted = isMuted,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(185.dp)
        )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Barra superior minimalista limpia: Nexus Live + engranaje
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Nexus Live",
                color = Color.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
                modifier = Modifier.clickable {
                    chatDraft = sessionTitle
                    showRenameChat = true
                }
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (showLiveSubtitles) Color.White else Color.White.copy(alpha = 0.10f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .clickable {
                            com.example.util.NexusSoundEngine.playSoftTap(context)
                            showLiveSubtitles = !showLiveSubtitles
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "CC",
                        color = if (showLiveSubtitles) Color.Black else Color.White.copy(alpha = 0.82f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(
                    onClick = {
                        mediationEnabledDraft = isMediationMode
                        otherNameDraft = otherPersonName
                        relationDraft = relationshipContext
                        debateDraft = debateListenMode
                        showMediationDialog = true
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = com.example.ui.i18n.tr(lang, "Ajustes en vivo", "Live settings", "Live-Einstellungen", "Paramètres live", "Ajustes ao vivo", "Impostazioni live"),
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(23.dp)
                    )
                }
            }
        }

        // Centro: Onda de seda luminosa + partículas como protagonista + estado limpio debajo
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null
                    ) {
                        if (isAiSpeaking) onInterruptAi()
                    }
            ) {
                com.example.ui.components.NexusSilkWaveVisualizer(
                    readSpectrum = readSpectrum,
                    stateMode = visualState,
                    isMuted = isMuted,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            val dotTransition = rememberInfiniteTransition(label = "liveDots")
            val dotPhase by dotTransition.animateFloat(
                initialValue = 0f,
                targetValue = 3f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1200, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "dotPhase"
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (errorMessage != null) localizedStatus else "$localizedStatus...",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.1.sp
                )
                if (isConnecting || isReconnecting) {
                    CircularProgressIndicator(
                        color = Color.White.copy(alpha = 0.75f),
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(15.dp)
                    )
                } else if (errorMessage == null && !isMuted) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        for (idx in 0..2) {
                            val activeDot = ((dotPhase.toInt()) % 3 == idx)
                            Box(
                                modifier = Modifier
                                    .size(if (activeDot) 6.5.dp else 5.5.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (activeDot) 0.92f else 0.34f))
                            )
                        }
                    }
                }
            }

            if (isMediationMode) {
                Spacer(modifier = Modifier.height(12.dp))
                val youLabel = com.example.ui.i18n.tr(lang, "Tú", "You", "Du", "Toi", "Você", "Tu")
                val speakerOptions = listOf(0 to "Auto", 1 to youLabel, 2 to otherPersonName)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    speakerOptions.forEach { (idx, label) ->
                        val active = speakerSelectionMode == idx
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) Color.White else Color(0xFF1E1E1E))
                                .border(1.dp, Color.White.copy(alpha = if (active) 1f else 0.18f), CircleShape)
                                .clickable { onSelectSpeaker(idx) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (active) Color.Black else Color.White.copy(alpha = 0.8f),
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (detectedSpeakerLabel.isNotBlank()) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = com.example.ui.i18n.tr(lang, "Hablando: $detectedSpeakerLabel", "Speaking: $detectedSpeakerLabel", "Spricht: $detectedSpeakerLabel", "Parle : $detectedSpeakerLabel", "Falando: $detectedSpeakerLabel", "Parla: $detectedSpeakerLabel"),
                        color = Color.White.copy(alpha = 0.56f),
                        fontSize = 11.sp
                    )
                }
                if (calmPauseSecondsRemaining > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    val phase = if ((calmPauseSecondsRemaining % 12) >= 6)
                        com.example.ui.i18n.tr(lang, "Inhala lento...", "Inhale slowly...", "Einatmen...", "Inspirez...", "Inspire...", "Inspira...")
                    else
                        com.example.ui.i18n.tr(lang, "Exhala suave...", "Exhale gently...", "Ausatmen...", "Expirez...", "Expire...", "Espira...")
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White)
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("$phase ${calmPauseSecondsRemaining}s", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(
                            com.example.ui.i18n.tr(lang, "Saltar", "Skip", "Weiter", "Passer", "Pular", "Salta"),
                            color = Color.Black.copy(alpha = 0.7f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { onCancelCalmPause() }
                        )
                    }
                } else if (debateTensionLevel >= 0.42f) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF222222))
                            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                            .clickable { onStartCalmPause() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Air, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                        Text(
                            com.example.ui.i18n.tr(lang, "Ritmo intenso · Pausa guiada 30s", "High pace · 30s calm pause", "Hohes Tempo · 30s Pause", "Rythme élevé · Pause 30s", "Ritmo alto · Pausa 30s", "Ritmo alto · Pausa 30s"),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (showLiveSubtitles && userTranscript.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = userTranscript,
                    color = Color.White.copy(alpha = 0.48f),
                    fontSize = 13.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 28.dp)
                )
            }

            if (showLiveSubtitles && aiTranscript.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = aiTranscript,
                    color = Color.White.copy(alpha = 0.84f),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 3,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 28.dp)
                )
            }

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = errorMessage,
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 28.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color.Black
                    ),
                    shape = CircleShape
                ) {
                    Text(com.example.ui.i18n.tr(lang, "Reintentar", "Retry", "Erneut", "Réessayer", "Tentar novamente", "Riprova"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        // Acciones de terapia y mediación (solo con 2 voces activas) + Dock flotante minimalista
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 20.dp)
        ) {
            if (isMediationMode) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable { onRequestMediationNow() }
                            .padding(horizontal = 13.dp, vertical = 9.dp)
                    ) {
                        Icon(Icons.Default.Balance, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                        Text(
                            text = com.example.ui.i18n.tr(lang, "Mediar ahora", "Mediate now", "Vermitteln", "Médier", "Mediar agora", "Media ora"),
                            color = Color.Black,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF1F1F1F))
                            .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                            .clickable { onRequestCaseSummary() }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Icon(Icons.Default.Checklist, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text(
                            text = com.example.ui.i18n.tr(lang, "Plan del caso", "Case plan", "Fallplan", "Plan du cas", "Plano do caso", "Piano del caso"),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (debateListenMode) Color.White else Color(0xFF1F1F1F))
                            .border(1.dp, Color.White.copy(alpha = if (debateListenMode) 1f else 0.24f), CircleShape)
                            .clickable { onToggleDebateListen() }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = com.example.ui.i18n.tr(lang, "Debate", "Debate", "Debatte", "Débat", "Debate", "Dibattito"),
                            color = if (debateListenMode) Color.Black else Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (calmPauseSecondsRemaining > 0) Color.White else Color(0xFF1F1F1F))
                            .border(1.dp, Color.White.copy(alpha = 0.26f), CircleShape)
                            .clickable { if (calmPauseSecondsRemaining > 0) onCancelCalmPause() else onStartCalmPause() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Air,
                            contentDescription = "Pausa 30s",
                            tint = if (calmPauseSecondsRemaining > 0) Color.Black else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Dock flotante minimalista de vidrio esmerilado exacto a la referencia
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(bottom = 28.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF141417).copy(alpha = 0.92f))
                    .border(0.85.dp, Color.White.copy(alpha = 0.13f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                // 1. Cámara (ícono limpio sin círculo)
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(if (isCameraEnabled) Color.White else Color.Transparent)
                        .clickable {
                            if (isCameraEnabled) {
                                onToggleCamera(false)
                            } else {
                                val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                                    context,
                                    android.Manifest.permission.CAMERA
                                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                if (granted) onToggleCamera(true)
                                else cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isCameraEnabled) Icons.Filled.Videocam else Icons.Outlined.Videocam,
                        contentDescription = com.example.ui.i18n.tr(lang, "Cámara", "Camera", "Kamera", "Caméra", "Câmera", "Camera"),
                        tint = if (isCameraEnabled) Color.Black else Color.White.copy(alpha = 0.82f),
                        modifier = Modifier.size(23.dp)
                    )
                }

                // 2. Pausa / Interrumpir (ícono limpio sin círculo)
                val isPausedState = !isAiSpeaking && isMuted
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(if (isPausedState) Color.White else Color.Transparent)
                        .clickable {
                            if (isAiSpeaking) onInterruptAi() else onToggleMute()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPausedState) Icons.Rounded.PlayArrow else Icons.Outlined.Pause,
                        contentDescription = if (isAiSpeaking)
                            com.example.ui.i18n.tr(lang, "Interrumpir", "Interrupt", "Stopp", "Interrompre", "Interromper", "Interrompi")
                        else if (isPausedState)
                            com.example.ui.i18n.tr(lang, "Reanudar", "Resume", "Fortsetzen", "Reprendre", "Retomar", "Riprendi")
                        else
                            com.example.ui.i18n.tr(lang, "Pausar", "Pause", "Pausieren", "Pause", "Pausar", "Pausa"),
                        tint = if (isPausedState) Color.Black else Color.White.copy(alpha = 0.82f),
                        modifier = Modifier.size(23.dp)
                    )
                }

                // 3. Micrófono con resplandor luminoso brumoso cuando está activo
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(
                            brush = if (isMuted) SolidColor(Color.Transparent)
                            else Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.30f),
                                    Color.White.copy(alpha = 0.10f),
                                    Color.Transparent
                                )
                            )
                        )
                        .clickable { onToggleMute() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.Outlined.MicOff else Icons.Default.Mic,
                        contentDescription = if (isMuted)
                            com.example.ui.i18n.tr(lang, "Activar micrófono", "Unmute microphone", "Mikrofon an", "Activer le micro", "Ativar microfone", "Attiva microfono")
                        else
                            com.example.ui.i18n.tr(lang, "Silenciar micrófono", "Mute microphone", "Mikrofon stumm", "Couper le micro", "Silenciar microfone", "Silenzia microfono"),
                        tint = if (isMuted) Color.White.copy(alpha = 0.42f) else Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // 4. Finalizar (único círculo oscuro translúcido como en la referencia)
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable {
                            com.example.util.NexusSoundEngine.playLiveEnd(context)
                            onClose()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = com.example.ui.i18n.tr(lang, "Finalizar", "End", "Beenden", "Terminer", "Encerrar", "Termina"),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }

    if (crisisBannerVisible) {
        com.example.clinical.CrisisSupportBanner(
            langCode = lang,
            onDismiss = onDismissCrisis,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 74.dp, start = 18.dp, end = 18.dp)
        )
    }

    if (isCameraEnabled) {
        var hdCaptureTrigger by remember { mutableIntStateOf(0) }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 78.dp, end = 20.dp)
                .size(width = 112.dp, height = 150.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.2.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                .background(Color.Black)
        ) {
            com.example.ui.components.LiveVisionCamera(
                modifier = Modifier.fillMaxSize(),
                useFrontCamera = useFrontCamera,
                hdCaptureTrigger = hdCaptureTrigger,
                onFrameCaptured = onVideoFrame
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "HD",
                    color = Color.Black,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable {
                            com.example.util.NexusSoundEngine.playSoftTap(context)
                            hdCaptureTrigger += 1
                            android.widget.Toast.makeText(context, "Captura HD enviada a Nexus", android.widget.Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                )
                Icon(
                    imageVector = Icons.Outlined.Cameraswitch,
                    contentDescription = "Flip camera",
                    tint = Color.White,
                    modifier = Modifier
                        .size(14.dp)
                        .clickable { onFlipCamera() }
                )
            }
        }
    }
    }
}