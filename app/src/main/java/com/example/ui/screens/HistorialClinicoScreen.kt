package com.example.ui.screens

import androidx.compose.animation.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.TestViewModel
import com.example.database.DatabaseProvider
import com.example.database.LongTermMemory
import com.example.database.ZenScanResult
import com.example.models.TestResult
import com.example.models.Demographics
import com.example.models.AIClinicalAnalysis
import java.text.SimpleDateFormat
import java.util.*
import kotlin.random.Random
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

@Composable
fun BarcodeGraphic(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.height(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        val bars = listOf(3, 1, 4, 2, 8, 2, 1, 5, 3, 2)
        bars.forEach { width ->
            Box(
                modifier = Modifier
                    .width(width.dp)
                    .fillMaxHeight()
                    .background(Color.White)
            )
        }
    }
}

// 3D Neobrutalist Monochrome Card Container - Modernized & Sleekened
@Composable
fun Monochrome3DCard(
    modifier: Modifier = Modifier,
    borderWidth: Dp = 0.8.dp,
    borderColor: Color = Color.White.copy(alpha = 0.15f),
    shadowColor: Color = Color.Transparent,
    shadowOffset: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(modifier = modifier) {
        // Foreground card layer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0F0F12), RoundedCornerShape(12.dp))
                .border(borderWidth, borderColor, RoundedCornerShape(12.dp))
                .padding(16.dp),
            content = content
        )
    }
}

// 3D Neobrutalist Action Button - Modernized & Sleekened
@Composable
fun Monochrome3DButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shadowColor: Color = Color.Transparent,
    shadowOffset: Dp = 0.dp,
    content: @Composable RowScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) Color.White else Color(0xFF16161A))
            .border(
                width = 0.8.dp,
                color = if (enabled) Color.White else Color.White.copy(alpha = 0.1f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(enabled = enabled) {
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistorialClinicoScreen(
    testViewModel: TestViewModel = viewModel(),
    chatViewModel: com.example.ai.ChatViewModel = viewModel()
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    val db = remember { DatabaseProvider.getDatabase(context) }
    val dao = db.nexusDao()

    val emotionalProfile by dao.getEmotionalProfile("default_user").collectAsStateWithLifecycle(initialValue = null)
    val savedResults by testViewModel.savedResults.collectAsStateWithLifecycle(initialValue = emptyList())
    val zenScanResults by dao.getZenScanResults().collectAsStateWithLifecycle(initialValue = emptyList())
    val memories by dao.getLongTermMemory().collectAsStateWithLifecycle(initialValue = emptyList())
    val chatThreads by chatViewModel.threads.collectAsStateWithLifecycle(initialValue = emptyList())

    // Advanced filtering states
    var dossierSearchQuery by remember { mutableStateOf("") }
    var severityFilter by remember { mutableStateOf("Todos") } 
    var categoryFilter by remember { mutableStateOf("Todos") } 
    var selectedFilterDate by remember { mutableStateOf<String?>(null) } 

    val calendar = remember { java.util.Calendar.getInstance() }
    val datePickerDialog = remember {
        android.app.DatePickerDialog(
            context,
            android.R.style.Theme_DeviceDefault_Dialog_Alert,
            { _, year, month, dayOfMonth ->
                val formatted = String.format("%04d-%02d-%02d", year, month + 1, dayOfMonth)
                selectedFilterDate = formatted
            },
            calendar.get(java.util.Calendar.YEAR),
            calendar.get(java.util.Calendar.MONTH),
            calendar.get(java.util.Calendar.DAY_OF_MONTH)
        )
    }

    var viewMode by remember { mutableStateOf(0) } // 0: Tendencia de Ansiedad, 1: Score Psicométrico
    var selectedResultForDetail by remember { mutableStateOf<TestResult?>(null) }

    // Dynamic Time Format Preferences Retrieval
    val settingsPrefs = remember { context.getSharedPreferences("NexusSettings", android.content.Context.MODE_PRIVATE) }
    val timeFormat = remember { settingsPrefs.getString("time_format", "12H") ?: "12H" }
    val customTimePattern = if (timeFormat == "12H") "dd/MM/yyyy hh:mm a" else "dd/MM/yyyy HH:mm"
    val clinicalDateFormatter = remember(timeFormat) { SimpleDateFormat(customTimePattern, Locale.getDefault()) }

    // Persistent Notes System with Search queries
    val sharedPrefs = remember { context.getSharedPreferences("ClinicalNotesPrefs", android.content.Context.MODE_PRIVATE) }
    var notesText by remember { mutableStateOf("") }
    var noteSearchQuery by remember { mutableStateOf("") }
    var clinicalNotesList by remember {
        mutableStateOf(
            sharedPrefs.getStringSet("clinical_notes", setOf(
                "[03/06/2026 14:22] Fluctuaciones del ciclo de sueño mitigadas mediante protocolo Zen.",
                "[02/06/2026 11:05] Paciente de control reporta incremento en el foco cognitivo post-estimulación."
            ))?.toList()?.sortedByDescending { it } ?: emptyList()
        )
    }

    // Interactive Symptoms / Triggers Selection
    var selectedTriggers by remember {
        mutableStateOf(
            sharedPrefs.getStringSet("selected_triggers", setOf("Ansiedad", "Insomnio"))?.toList() ?: listOf("Ansiedad", "Insomnio")
        )
    }
    var showAdaptiveProtocolCard by remember { mutableStateOf(false) }

    // Methods
    fun saveNote(text: String) {
        if (text.isNotBlank()) {
            val timestamp = clinicalDateFormatter.format(Date())
            val newNote = "[$timestamp] $text"
            val updatedList = (clinicalNotesList + newNote).sortedByDescending { it }
            clinicalNotesList = updatedList
            sharedPrefs.edit().putStringSet("clinical_notes", updatedList.toSet()).apply()
            notesText = ""
        }
    }

    fun deleteNote(noteToDelete: String) {
        val updatedList = clinicalNotesList.filter { it != noteToDelete }
        clinicalNotesList = updatedList
        sharedPrefs.edit().putStringSet("clinical_notes", updatedList.toSet()).apply()
    }

    fun toggleTrigger(trigger: String) {
        val newList = if (selectedTriggers.contains(trigger)) {
            selectedTriggers.filter { it != trigger }
        } else {
            selectedTriggers + trigger
        }
        selectedTriggers = newList
        sharedPrefs.edit().putStringSet("selected_triggers", newList.toSet()).apply()
        // Force update advice if shown
        showAdaptiveProtocolCard = false
    }

    // Note filtration logic
    val filteredClinicalNotes = remember(clinicalNotesList, noteSearchQuery) {
        if (noteSearchQuery.isBlank()) {
            clinicalNotesList
        } else {
            clinicalNotesList.filter { it.contains(noteSearchQuery, ignoreCase = true) }
        }
    }

    // Dynamic Clinical Simulation Generator - Adds real workable database records instantly
    fun executeDiagnosticsSimulation() {
        val randomNames = listOf("Sofia", "Carlos", "Esteban", "Lucía", "Gerardo", "Valeria", "Mateo", "Camila")
        val randomSurnames = listOf("Prado", "Herrera", "Maldonado", "Ortega", "Vargas", "Sanz", "Zárate", "Mendoza")
        val randomCédulas = listOf("01-4432-0921", "08-1123-0492", "09-5431-0941", "03-7721-0422", "02-9900-3452")
        val randomAges = (19..54).random()
        val randomSex = if (Random.nextBoolean()) "F" else "M"
        
        val name = randomNames.random()
        val surname = randomSurnames.random()
        val cedula = randomCédulas.random()
        val testAcronym = listOf("BDI-II", "MCMI-IV", "DSM-5", "SCL-90-R", "HAM-A").random()

        // Construct complete mock answers matrix
        val answersMap = mutableMapOf<String, Int>()
        val totalQuestions = 15
        for (i in 1..totalQuestions) {
            answersMap[i.toString()] = (0..4).random()
        }

        val totalPoints = answersMap.values.sum()
        val maxPoints = totalQuestions * 4
        val scorePercent = (totalPoints.toFloat() / maxPoints * 100).toInt()

        val warningsText = if (scorePercent > 65) {
            "ADVERTENCIA DE SEGURIDAD ÉTICA CLÍNICA (APA):\nEl perfil psicométrico de $name $surname denota índices elevados de agitación y rumiación. Se ordena prioridad médica para consulta comprehensiva presencial."
        } else null

        val orientationReport = """
            REPORTE HISTÓRICO Y EVALUACIÓN DE RESPUESTA CLÍNICA
            Manual Diagnóstico y Estadístico de Trastornos Mentales (DSM-5-TR)
            Autorización e Interpretación de Resultados Psicométricos Estandarizados
            
            1. RESUMEN EJECUTIVO Y ANTECEDENTES:
            El paciente $name $surname ($randomAges años) presenta una respuesta acumulada de $totalPoints puntos sobre un máximo absoluto de $maxPoints.
            De acuerdo con los baremos normativos estandarizados, se sitúa en un rango aproximado del $scorePercent% de severidad afectivo-cognitiva.
            Este índice refleja el nivel de compromiso funcional actual y la reactancia autonómica subjetiva frente a estresores inmediatos.
            
            2. ANÁLISIS MULTIDIMENSIONAL DEL PERFIL:
            Se constata un perfil psicométrico con características propias del rango analizado. Las fluctuaciones reactivas observadas reflejan patrones conductuales que ameritan seguimiento adaptativo.
            
            3. ANÁLISIS SISTÉMICO DE FACTORES CLÍNICOS:
            - FACTORES DE RIESGO: Labilidad emocional ante presiones externas; estilo cognitivo centrado en la anticipación.
            - FACTORES PROTECTORES: Sólido nivel de introspección psicológica; actitud colaborativa frente a las directrices clínicas.
        """.trimIndent()

        val clinicalRecommendations = """
            ESQUEMA DE INTERVENCIÓN TERAPÉUTICA BASADA EN LA EVIDENCIA
            
            1. PROTOCOLO DE REESTRUCTURACIÓN COGNITIVA (TCC):
            - Registro de pensamientos automáticos disfuncionales (RPAD) mediante autoinformes específicos para discriminar esquemas desadaptativos nucleares.
            - Diálogo socrático semanal enfocado en el debate de utilidad de pensamientos negativos y de control catastrófico.
            
            2. REGULACIÓN PSICOFISIOLÓGICA Y NEUROCOGNITIVA:
            - Entrenamiento sistemático en Respiración Diafragmática con ratio terapéutico 4-4-8 (Dos sesiones diarias de 10 minutos).
            - Protocolo estricto de higiene de sueño: eliminación absoluta de estimulación lumínica azul 90 minutos previos al descanso y control de rutina horaria.
            
            3. TERAPIA DE ACEPTACIÓN Y COMPROMISO (ACT):
            - Ejercicios de defusión cognitiva para atenuar la literalidad del lenguaje ansioso y propiciar una sana distancia de la rumiación.
            - Planificación orientada a valores en las áreas operativas del paciente, estructurando objetivos medibles de afrontamiento asertivo.
        """.trimIndent()

        val mockAnalysis = AIClinicalAnalysis(
            orientation = orientationReport,
            recommendations = clinicalRecommendations,
            diagnosisWarning = warningsText
        )

        val simulatedTest = TestResult(
            demographics = Demographics(name, surname, randomAges, randomSex, cedula = cedula),
            answers = answersMap,
            aiAnalysis = mockAnalysis,
            testName = testAcronym,
            timestamp = System.currentTimeMillis()
        )

        testViewModel.saveNewResult(simulatedTest)
    }

    // Pulsing heartbeat dot animation (Monochrome white pulse)
    val pulseTransition = rememberInfiniteTransition(label = "monochrome_pulse")
    val dotAlphaPulse by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotPulse"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black) // Solid absolute black background
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // MONOCHROME 3D DASHBOARD HEADER
        item {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "EXPEDIENTES · DSM-5-TR / CIE-11",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color(0xFFA1A1AA),
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp,
                                fontSize = 10.sp
                            )
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Expedientes Clínicos",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.5).sp,
                                fontSize = 26.sp
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Registro longitudinal de evaluaciones psicométricas, notas de evolución y seguimiento de pacientes.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = Color.White.copy(alpha = 0.7f),
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        }

        // CLINICAL METRICS ROW IN 3D SKEUOMORPHIC CELLS
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Metric Cell 1: Total Studies
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(Color(0xFF0F0F12), RoundedCornerShape(12.dp))
                        .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Column {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Dossiers",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color.White.copy(alpha = 0.5f),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        )
                        Text(
                            text = String.format("%02d", savedResults.size),
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 20.sp
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val progressMax = (savedResults.size / 10f).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .background(Color(0xFF1C1C22), RoundedCornerShape(2.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progressMax)
                                    .fillMaxHeight()
                                    .background(Color.White, RoundedCornerShape(2.dp))
                            )
                        }
                    }
                }

                // Metric Cell 2: Zen Scans
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(Color(0xFF0F0F12), RoundedCornerShape(12.dp))
                        .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Column {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Escaneos Zen",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color.White.copy(alpha = 0.5f),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        )
                        Text(
                            text = String.format("%02d", zenScanResults.size),
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 20.sp
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val scanProgress = (zenScanResults.size / 20f).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .background(Color(0xFF1C1C22), RoundedCornerShape(2.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(scanProgress)
                                    .fillMaxHeight()
                                    .background(Color.White, RoundedCornerShape(2.dp))
                            )
                        }
                    }
                }

                // Metric Cell 3: Device State Coherence
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(Color(0xFF0F0F12), RoundedCornerShape(12.dp))
                        .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Column {
                        Icon(
                            imageVector = Icons.Default.Lens,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Coherencia",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color.White.copy(alpha = 0.5f),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        )
                        Text(
                            text = if (savedResults.size > 2) "MÁXIMA" else "STANDBY",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp
                            )
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(5) { step ->
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (savedResults.size > 2 || step < 2) Color.White else Color(0xFF2C2C35))
                                )
                            }
                        }
                    }
                }
            }
        }

        // CLINICAL SYNTHESIS EXPORTER CARD (PDF for Human Therapist)
        item {
            Monochrome3DCard(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "SÍNTESIS CLÍNICA TRANSVERSAL",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Compila de forma formal las temáticas conversacionales recurrentes con Nexus, sesgos cognitivos y registro de la dinámica de afecto y escaneos somáticos para compartir directamente con tu terapeuta clínico real.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = Color.White.copy(alpha = 0.7f),
                        lineHeight = 16.sp
                    )
                )
                Spacer(modifier = Modifier.height(18.dp))
                Monochrome3DButton(
                    onClick = {
                        val userName = settingsPrefs.getString("user_name", "Usuario de Nexus") ?: "Usuario de Nexus"
                        com.example.utils.ReportGenerator.generateClinicalSynthesisPdf(
                            context = context,
                            userName = userName,
                            emotionalProfile = emotionalProfile,
                            memories = memories,
                            zenScans = zenScanResults,
                            chatThreads = chatThreads,
                            testResults = savedResults
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shadowColor = Color.White
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "EXPORTAR INFORME CLÍNICO TRANSPORTE",
                        color = Color.Black,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp
                        )
                    )
                }
            }
        }

        // VIEW SELECTION SWITCH (Extruded brutalist tab road in monochrome)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF141416), RoundedCornerShape(10.dp))
                    .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                    .padding(3.dp)
            ) {
                // Selector Tab 0
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(if (viewMode == 0) Color.White else Color.Transparent, RoundedCornerShape(8.dp))
                        .clickable { viewMode = 0 }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "REGISTRO TEMPORAL",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = if (viewMode == 0) Color.Black else Color.White.copy(alpha = 0.6f),
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp
                        )
                    )
                }
                // Selector Tab 1
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(if (viewMode == 1) Color.White else Color.Transparent, RoundedCornerShape(8.dp))
                        .clickable { viewMode = 1 }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "VALORACIÓN GENERAL",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = if (viewMode == 1) Color.Black else Color.White.copy(alpha = 0.6f),
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp
                        )
                    )
                }
            }
        }

        // GRAPH PANEL (STUNNING RADIAL WHITE GRAPH CANVAS ON DEEP BLACK)
        item {
            Monochrome3DCard(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (viewMode == 0) "CURVA LONGITUDINAL DE CASOS" else "PROGRESIÓN EVALUATIVA",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp
                        )
                    )
                    Text(
                        text = "MODO VECTORIAL",
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 8.sp
                        )
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (viewMode == 0) "Historial dinámico de variaciones cognitivas capturadas sobre la línea cronológica." else "Evolución porcentual acumulada de los estudios registrados.",
                    style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.6f))
                )

                Spacer(modifier = Modifier.height(18.dp))

                // High Contrast Black and White Oscilloscope Screen
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .background(Color(0xFF060608), RoundedCornerShape(10.dp))
                        .border(0.8.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
                        .padding(8.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val colGap = size.width / 8
                        val rowGap = size.height / 4

                        // Draw white laboratory grid lines
                        for (i in 1..3) {
                            drawLine(
                                color = Color.White.copy(alpha = 0.15f),
                                start = Offset(0f, i * rowGap),
                                end = Offset(size.width, i * rowGap),
                                strokeWidth = 1f,
                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                            )
                        }
                        for (j in 1..7) {
                            drawLine(
                                color = Color.White.copy(alpha = 0.15f),
                                start = Offset(j * colGap, 0f),
                                end = Offset(j * colGap, size.height),
                                strokeWidth = 1f,
                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                            )
                        }

                        // Danger limit alert baseline
                        val alertY = size.height * 0.35f
                        drawLine(
                            color = Color.White.copy(alpha = 0.45f),
                            start = Offset(0f, alertY),
                            end = Offset(size.width, alertY),
                            strokeWidth = 1.5f,
                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                        )

                        // Graph data points
                        val graphPoints = if (savedResults.isNotEmpty()) {
                            savedResults.sortedBy { it.timestamp }.map { res ->
                                testViewModel.getScorePercent(res).toFloat() / 100f
                            }
                        } else {
                            // Standard default wave curve
                            listOf(0.42f, 0.58f, 0.31f, 0.68f, 0.50f, 0.81f, 0.45f)
                        }

                        if (graphPoints.size > 1) {
                            val segmentWidth = size.width / (graphPoints.size - 1)
                            
                            // Bottom gradient area under curve
                            val areaPath = Path().apply {
                                moveTo(0f, size.height)
                                graphPoints.forEachIndexed { idx, pt ->
                                    val x = idx * segmentWidth
                                    val y = size.height * (1f - pt)
                                    lineTo(x, y)
                                }
                                lineTo(size.width, size.height)
                                close()
                            }
                            drawPath(
                                path = areaPath,
                                color = Color.White.copy(alpha = 0.08f)
                            )

                            // Stark white smooth graph path line
                            val linePath = Path().apply {
                                graphPoints.forEachIndexed { idx, pt ->
                                    val x = idx * segmentWidth
                                    val y = size.height * (1f - pt)
                                    if (idx == 0) moveTo(x, y) else lineTo(x, y)
                                }
                            }
                            drawPath(
                                path = linePath,
                                color = Color.White,
                                style = Stroke(width = 3f)
                            )

                            // Anchor points
                            graphPoints.forEachIndexed { idx, pt ->
                                val x = idx * segmentWidth
                                val y = size.height * (1f - pt)
                                drawCircle(
                                    color = Color.Black,
                                    radius = 6f,
                                    center = Offset(x, y)
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = 3.5f,
                                    center = Offset(x, y)
                                )
                            }
                        }
                    }

                    Text(
                        text = "UMBRAL DE CONTROL SEVERO (70%)",
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 7.sp, fontFamily = FontFamily.Monospace),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 10.dp, top = 34.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.2f)))
                Spacer(modifier = Modifier.height(10.dp))

                if (viewMode == 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(text = "ESTADO BIOMETRICO", style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.5f)))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(modifier = Modifier.size(7.dp).background(Color.White, CircleShape))
                                Text(
                                    text = emotionalProfile?.lastSentiment?.uppercase(Locale.getDefault()) ?: "ESTABLE / DIURNO",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.ExtraBold)
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(text = "ID MONITOR COGNITIVO", style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.5f)))
                            Text(
                                text = emotionalProfile?.emotionalToneAccumulated?.ifBlank { "NEXUS_CORE_INIT" } ?: "NEXUS_CORE_INIT",
                                color = Color.Black,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                modifier = Modifier
                                    .background(Color.White, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                } else {
                    val avgScoreIdx = if (savedResults.isNotEmpty()) {
                        savedResults.map { testViewModel.getScorePercent(it) }.average().toInt()
                    } else {
                        54
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(text = "MEDIA CLINICA INTEGRAL", style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.5f)))
                            Text(
                                text = "$avgScoreIdx.0%",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(text = "RANGO DE RIESGO", style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.5f)))
                            Text(
                                text = when {
                                    avgScoreIdx > 65 -> "RIESGO EXTREMO"
                                    avgScoreIdx > 35 -> "ALERTA MEDIA"
                                    else -> "NORMAL RESILIENTE"
                                },
                                color = Color.Black,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                                modifier = Modifier
                                    .background(Color.White, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }

        // CLINICAL TRIGGER CHECKS (Extruded 3D selection grid)
        item {
            Monochrome3DCard(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DETONANTES EVALUADOS",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Seleccione detonantes clínicos para generar un protocolo inmediato adaptado en tiempo real.",
                    style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.6f)),
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                val triggersPool = listOf("Ansiedad", "Insomnio", "Apatía", "Disforia", "Agitación", "Déficit Foco")

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    triggersPool.forEach { trigg ->
                        val isPicked = selectedTriggers.contains(trigg)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isPicked) Color.White else Color(0xFF16161A))
                                .border(0.8.dp, if (isPicked) Color.White else Color.White.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
                                .clickable { toggleTrigger(trigg) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(if (isPicked) Color.Black else Color.White.copy(alpha = 0.7f), CircleShape)
                                )
                                Text(
                                    text = trigg.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (isPicked) Color.Black else Color.White,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Action button to trigger the customized support card
                IconButton(
                    onClick = { showAdaptiveProtocolCard = !showAdaptiveProtocolCard },
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(10.dp))
                        .border(0.8.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
                        .padding(vertical = 8.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Default.MedicalServices, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (showAdaptiveProtocolCard) "OCULTAR RECONVENCIÓN" else "EMITIR PROTOCOLO ADAPTATIVO",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold)
                        )
                    }
                }

                // Smoothly animated dynamic diagnostic advice widget based on user checked state!
                if (showAdaptiveProtocolCard) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF1F1F4), RoundedCornerShape(10.dp))
                            .padding(12.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(imageVector = Icons.Default.FactCheck, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "DIRECTIVA CLINICA GENERADA",
                                    color = Color.Black,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            val adviceText = StringBuilder().apply {
                                append("Detonantes identificados en consola: ${selectedTriggers.joinToString { it.uppercase() }}.\n\n")
                                if (selectedTriggers.contains("Ansiedad")) {
                                    append("- PROTOCOLO DE ANSIEDAD: Aplicar la técnica socrática de distanciamiento y respiración diafragmática 4-4-8 de forma continua durante picos de tensión.\n")
                                }
                                if (selectedTriggers.contains("Insomnio")) {
                                    append("- PROTOCOLO DE INSOMNIO: Interrupción absoluta de pantallas led 60 minutos previo a acostarse. Consolidar ritual físico apagado pacífico.\n")
                                }
                                if (selectedTriggers.contains("Déficit Foco") || selectedTriggers.contains("Agitación")) {
                                    append("- PROTOCOLO EJECUTIVO: Bloquear sesiones de 25 min de foco aislado sin interrupciones somáticas.\n")
                                }
                                if (selectedTriggers.isEmpty()) {
                                    append("No se registran síntomas activos en el monitor. El sistema de adaptación permanece en supervisión latente pasiva.")
                                } else {
                                    append("\nSe sugiere registrar las variaciones de intensidad en su diario clínico analítico.")
                                }
                            }
                            Text(
                                text = adviceText.toString(),
                                color = Color.Black,
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }

        // CLINICAL NOTES MANAGEMENT (With dynamic Search filters)
        item {
            Monochrome3DCard(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ANOTACIONES DIARIAS",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                    Icon(
                        imageVector = Icons.Default.EditNote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Gestione apuntes del estado mental. Escriba y busque libremente registros almacenados en el dispositivo.",
                    style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.6f)),
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                // Search Box Filter - REAL FUNCTION
                OutlinedTextField(
                    value = noteSearchQuery,
                    onValueChange = { noteSearchQuery = it },
                    placeholder = {
                        Text(
                            text = "BUSCAR EN APUNTES...",
                            color = Color.White.copy(alpha = 0.4f),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                        )
                    },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.White, fontWeight = FontWeight.Bold),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.White.copy(alpha = 0.5f),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                        focusedContainerColor = Color(0xFF141416),
                        unfocusedContainerColor = Color(0xFF141416)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Notes Adding Input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val activity = LocalContext.current as? android.app.Activity
                    val launcher = rememberLauncherForActivityResult(
                        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
                    ) { result ->
                        if (result.resultCode == android.app.Activity.RESULT_OK) {
                            val speechResults = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
                            if (speechResults != null && speechResults.isNotEmpty()) {
                                notesText += (if (notesText.isNotEmpty()) " " else "") + speechResults[0]
                            }
                        }
                    }
                    
                    OutlinedTextField(
                        value = notesText,
                        onValueChange = { notesText = it },
                        placeholder = {
                            Text(
                                text = "NUEVA ANOTACIÓN DE CONTROL...",
                                color = Color.White.copy(alpha = 0.4f),
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.White),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.White.copy(alpha = 0.5f),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                            focusedContainerColor = Color(0xFF141416),
                            unfocusedContainerColor = Color(0xFF141416)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )

                    IconButton(
                        onClick = { 
                            val intent = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            }
                            launcher.launch(intent)
                        },
                        modifier = Modifier.size(46.dp).border(0.8.dp, Color.White.copy(0.15f), RoundedCornerShape(10.dp))
                    ) {
                        Icon(imageVector = Icons.Default.Mic, contentDescription = "Dictado por Voz", tint = Color.White)
                    }

                    Button(
                        onClick = { saveNote(notesText) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(46.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Guardar", tint = Color.Black)
                    }
                }

                if (filteredClinicalNotes.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.12f)))
                    Spacer(modifier = Modifier.height(12.dp))

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        filteredClinicalNotes.take(5).forEach { note ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF16161A), RoundedCornerShape(10.dp))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = note,
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp, fontWeight = FontWeight.Bold),
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(
                                    onClick = { deleteNote(note) },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Borrar",
                                        tint = Color.White.copy(alpha = 0.7f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                } else if (noteSearchQuery.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Ningún apunte coincide con tu búsqueda.",
                        color = Color.White.copy(alpha=0.5f),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // REGISTERED DOSSIERS HEADER
        item {
            Column(modifier = Modifier.padding(top = 8.dp)) {
                Text(
                    text = "HISTORIAL DE DOSSIERS REGISTRADOS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp
                    )
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(Color.White)
                )
            }
        }

        // BÚSQUEDA Y FILTRADO AVANZADO (NXS-LOGS)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F0F12), RoundedCornerShape(12.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                    .padding(14.dp)
            ) {
                Text(
                    text = "BÚSQUEDA Y FILTRADO AVANZADO (NXS-LOGS)",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(10.dp))

                // Search Box TextField
                OutlinedTextField(
                    value = dossierSearchQuery,
                    onValueChange = { dossierSearchQuery = it },
                    label = { Text("Buscar por nombre, apellido o tipo prueba...", fontSize = 11.sp, color = Color.Gray) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = Color.Black,
                        unfocusedContainerColor = Color.Black,
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                        focusedLabelColor = Color.White,
                        unfocusedLabelColor = Color.Gray
                    ),
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.White),
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Severity Dropdown Selection
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black)
                            .border(0.5.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                            .clickable {
                                severityFilter = when (severityFilter) {
                                    "Todos" -> "EXTREMO"
                                    "EXTREMO" -> "MEDIO"
                                    "MEDIO" -> "REGULAR"
                                    else -> "Todos"
                                }
                            }
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("SEVERIDAD", fontSize = 7.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(severityFilter, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }

                    // Category Dropdown Selection
                    Box(
                        modifier = Modifier
                            .weight(1.2f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black)
                            .border(0.5.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                            .clickable {
                                categoryFilter = when (categoryFilter) {
                                    "Todos" -> "BDI-II"
                                    "BDI-II" -> "MCMI-IV"
                                    "MCMI-IV" -> "DSM-5"
                                    "DSM-5" -> "SCL-90-R"
                                    else -> "Todos"
                                }
                            }
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("PRUEBA (CÓDIGO)", fontSize = 7.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(categoryFilter, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }

                    // Native-Themed Custom Dark Picker Date Selector
                    Box(
                        modifier = Modifier
                            .weight(1.4f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black)
                            .border(0.5.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                            .clickable {
                                datePickerDialog.show()
                            }
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                Text("FILTRAR FECHA", fontSize = 7.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(selectedFilterDate ?: "TODAS", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (selectedFilterDate != null) Color.Cyan else Color.White)
                            }
                            if (selectedFilterDate != null) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Borrar fecha",
                                    tint = Color.Red,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clickable { selectedFilterDate = null }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Apply filtering logic
        val filteredClinicalNotes = savedResults.filter { result ->
            val resultScorePercent = testViewModel.getScorePercent(result)
            val severityStateLabel = when {
                resultScorePercent > 65 -> "EXTREMO"
                resultScorePercent > 35 -> "MEDIO"
                else -> "REGULAR"
            }
            
            val matchesName = result.demographics.name.contains(dossierSearchQuery, ignoreCase = true) ||
                    result.demographics.surname.contains(dossierSearchQuery, ignoreCase = true) ||
                    result.testName.contains(dossierSearchQuery, ignoreCase = true)
                    
            val matchesSeverity = severityFilter == "Todos" || severityStateLabel == severityFilter
            val matchesCategory = categoryFilter == "Todos" || result.testName.contains(categoryFilter, ignoreCase = true)
            
            val matchesDate = if (selectedFilterDate != null) {
                val dossierDateString = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(result.timestamp))
                dossierDateString == selectedFilterDate
            } else {
                true
            }
            
            matchesName && matchesSeverity && matchesCategory && matchesDate
        }

        // Dynamic Dossiers List (Pulls from Room alternative StateFlow)
        if (filteredClinicalNotes.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0F0F0F), RoundedCornerShape(8.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.5f),
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Búsqueda sin coincidencias",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Presione los filtros superiores o limpie los criterios de búsqueda para visualizar los dossieres.",
                            color = Color.White.copy(alpha = 0.5f),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(filteredClinicalNotes) { result ->
                val resultScorePercent = testViewModel.getScorePercent(result)
                val isSeverityAlert = resultScorePercent > 65
                val severityStateLabel = when {
                    resultScorePercent > 65 -> "EXTREMO"
                    resultScorePercent > 35 -> "MEDIO"
                    else -> "REGULAR"
                }

                // Row element representing a sleek card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .background(Color(0xFF0F0F12), RoundedCornerShape(12.dp))
                        .border(0.8.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                        .clickable { selectedResultForDetail = result }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Diagnostic circular percentage gauge
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(Color.White.copy(alpha = 0.08f), CircleShape)
                                .border(0.8.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${resultScorePercent}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp
                                )
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${result.demographics.name} ${result.demographics.surname}".uppercase(),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Black
                                    )
                                )

                                // Custom capsule tag
                                Text(
                                    text = severityStateLabel,
                                    color = if (isSeverityAlert) Color.Black else Color.White,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Black,
                                        fontSize = 8.sp,
                                        letterSpacing = 0.3.sp
                                    ),
                                    modifier = Modifier
                                        .background(if (isSeverityAlert) Color.White else Color(0xFF1C1C22), RoundedCornerShape(4.dp))
                                        .border(0.5.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Estudio: ${result.testName} • ${clinicalDateFormatter.format(java.util.Date(result.timestamp))}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = 10.sp
                                )
                            )
                        }

                        // Monochrome navigation arrow button
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .background(Color.White.copy(alpha = 0.08f), CircleShape)
                                .border(0.8.dp, Color.White.copy(alpha = 0.15f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowForward,
                                contentDescription = "Ver reporte",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        // --- ZEN SCANS RECORDS SECTION ---
        item {
            Column(modifier = Modifier.padding(top = 18.dp)) {
                Text(
                    text = "HISTORIAL DE ESCANEOS ZEN BIOMÉTRICOS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp
                    )
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(Color.White)
                )
            }
        }

        if (zenScanResults.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0F0F0F), RoundedCornerShape(8.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.5f),
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Aún no hay mediciones",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Realice un escaneo en la pestaña ZEN para inicializar y guardar datos autonómicos biométricos en su historial longitudinal persistente.",
                            color = Color.White.copy(alpha = 0.5f),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(zenScanResults) { result ->
                val dateString = clinicalDateFormatter.format(java.util.Date(result.timestamp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 5.dp)
                        .background(Color(0xFF0C0C0C), RoundedCornerShape(6.dp))
                        .border(1.2.dp, Color.White, RoundedCornerShape(6.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(if (result.statusIsGood) Color.Black else Color.White, CircleShape)
                                .border(1.5.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (result.statusIsGood) Icons.Default.Check else Icons.Outlined.Warning,
                                contentDescription = null,
                                tint = if (result.statusIsGood) Color.White else Color.Black,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "MEDICIÓN AUTONÓMICA".uppercase(),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Black
                                    )
                                )

                                Text(
                                    text = if (result.statusIsGood) "ÓPTIMO" else "ANOMALÍA",
                                    color = if (result.statusIsGood) Color.White else Color.Black,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Black,
                                        fontSize = 8.sp,
                                        letterSpacing = 0.3.sp
                                    ),
                                    modifier = Modifier
                                        .background(if (result.statusIsGood) Color(0xFF222222) else Color.White, RoundedCornerShape(3.dp))
                                        .border(0.5.dp, Color.White, RoundedCornerShape(3.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "BPM: ${result.bpm} | T: ${String.format(Locale.US, "%.1f", result.temperature)}° | BP: ${result.sysPressure}/${result.diaPressure}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Registro: $dateString",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color.White.copy(alpha = 0.5f),
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    // MONOCHROME 3D REPORTE DETALLADO DIALOG (Tactile scientific sheet)
    selectedResultForDetail?.let { result ->
        var excludeSomatics by remember { mutableStateOf(false) }
        var cie11Enabled by remember { mutableStateOf(false) }
        var digitalStamp by remember { mutableStateOf(true) }
        var supervisorNotes by remember { mutableStateOf("") }

        val integrityHash = remember(result, excludeSomatics, cie11Enabled, digitalStamp, supervisorNotes) {
            com.example.utils.ReportGenerator.calculateReportHash(result, supervisorNotes)
        }

        AlertDialog(
            onDismissRequest = { selectedResultForDetail = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .border(2.dp, Color.White),
            title = null,
            text = {
                val formattedStringDate = clinicalDateFormatter.format(java.util.Date(result.timestamp))
                val copyTextBuffer = """
                    === REPORTE OFICIAL DE DIAGNÓSTICO DIGITAL ===
                    CONSOLA NEXUS EXPEDIENTES MONOCHROME
                    ID EXPEDIENTE: ${result.demographics.id}
                    HECHO EL: $formattedStringDate
                    PACIENTE: ${result.demographics.name} ${result.demographics.surname}
                    EDAD: ${result.demographics.age} AÑOS / SEXO: ${result.demographics.sex}
                    SEVERIDAD: ${testViewModel.getScorePercent(result)}%
                    ANÁLISIS COGNITIVO: ${result.aiAnalysis?.orientation ?: "N/A"}
                    RECOMENDACIONES DE APOYO: ${result.aiAnalysis?.recommendations ?: "N/A"}
                    HASH DE INTEGRIDAD: $integrityHash
                    EXCLUSIÓN SOMÁTICA: ${if (excludeSomatics) "SÍ CERTIFICADA" else "PENDIENTE"}
                    MAPEO CIE-11: ${if (cie11Enabled) "ACTIVO" else "DESACTIVADO"}
                """.trimIndent()

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Header items of sheet
                    item {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.clickable { selectedResultForDetail = null }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Regresar",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "REGRESAR",
                                        style = MaterialTheme.typography.labelSmall.copy(color = Color.White, fontWeight = FontWeight.Bold)
                                    )
                                }

                                Text(
                                    text = "CONTROL DE ARCHIVO",
                                    style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.5f), fontWeight = FontWeight.Bold)
                                )

                                // Real dynamic copy-to-clipboard functionality
                                IconButton(
                                    onClick = { clipboardManager.setText(AnnotatedString(copyTextBuffer)) },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(Color.White, CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copiar reporte",
                                        tint = Color.Black,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .background(Color.White.copy(alpha = 0.1f), CircleShape)
                                        .border(1.dp, Color.White, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "DOSSIER CLÍNICO OFICIAL",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 0.5.sp
                                    )
                                )
                                Text(
                                    text = "VALORACIÓN SENSORIAL LONGITUDINAL",
                                    style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.5f), letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Box(modifier = Modifier.fillMaxWidth().height(1.5.dp).background(Color.White))
                        }
                    }

                    // Section 1: Demographics dossier info
                    item {
                        Monochrome3DCard(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "I. REGISTRO SOCIODEBOGRÁFICO",
                                style = MaterialTheme.typography.labelMedium.copy(color = Color.White, fontWeight = FontWeight.Black)
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            val dataRows = listOf(
                                "PACIENTE" to "${result.demographics.name} ${result.demographics.surname}".uppercase(),
                                "CÉDULA REGISTRAL" to result.demographics.cedula.ifBlank { "02-1192-0543 (PROPUESTA)" },
                                "EDAD / GÉNERO" to "${result.demographics.age} AÑOS / ${if (result.demographics.sex == "M") "MASCULINO" else "FEMENINO"}",
                                "SISTEMA ID" to result.demographics.id.uppercase().take(18),
                                "FECHA CONTROL" to clinicalDateFormatter.format(java.util.Date(result.timestamp))
                            )

                            dataRows.forEach { (title, content) ->
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(title, color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold))
                                    Text(content, color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold))
                                }
                                Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.2f)))
                            }
                        }
                    }

                    // Section 2: Severity Circular Progress Ring (High contrast monochrome)
                    item {
                        val scoreValue = testViewModel.getScorePercent(result)
                        val alertTitle = when {
                            scoreValue > 65 -> "RIESGO SINTOMÁTICO CRÍTICO"
                            scoreValue > 35 -> "RIESGO SINTOMÁTICO MEDIO"
                            else -> "RIESGO SINTOMÁTICO ADAPTADO"
                        }

                        Monochrome3DCard(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "II. INDICE COGNITIVO INTEGRAL",
                                        style = MaterialTheme.typography.labelMedium.copy(color = Color.White, fontWeight = FontWeight.Black)
                                    )
                                }
                                Spacer(modifier = Modifier.height(14.dp))

                                Box(
                                    modifier = Modifier.size(92.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    // High contrast Monochrome Circular Loader
                                    CircularProgressIndicator(
                                        progress = { scoreValue / 100f },
                                        modifier = Modifier.fillMaxSize(),
                                        color = Color.White,
                                        strokeWidth = 7.dp,
                                        trackColor = Color(0xFF222222)
                                    )
                                    Text(
                                        text = "$scoreValue%",
                                        style = MaterialTheme.typography.titleLarge.copy(color = Color.White, fontWeight = FontWeight.Black)
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = alertTitle,
                                    color = Color.Black,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                                    modifier = Modifier
                                        .background(Color.White, RoundedCornerShape(3.dp))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                                Text(
                                    text = "Valoración calculada según algoritmos diagnósticos basados en cuestionarios de descarte adaptados.",
                                    color = Color.White.copy(alpha = 0.6f),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(top = 4.dp, start = 10.dp, end = 10.dp)
                                )
                            }
                        }
                    }

                    // Section 3: AI Clinical Insights report
                    item {
                        Monochrome3DCard(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "III. RECOMENDACIÓN DIGITAL ASISTIDA",
                                style = MaterialTheme.typography.labelMedium.copy(color = Color.White, fontWeight = FontWeight.Black)
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            result.aiAnalysis?.let { analysis ->
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "ORIENTACIÓN DIAGNÓSTICA (DSM-5-TR):",
                                        style = MaterialTheme.typography.labelSmall.copy(color = Color.White, fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = analysis.orientation,
                                        style = MaterialTheme.typography.bodyMedium.copy(color = Color.White.copy(alpha = 0.8f), lineHeight = 19.sp)
                                    )

                                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.2f)))

                                    Text(
                                        text = "INTERVENCIÓN RECOMENDADA EN EVIDENCIA:",
                                        style = MaterialTheme.typography.labelSmall.copy(color = Color.White, fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = analysis.recommendations,
                                        style = MaterialTheme.typography.bodyMedium.copy(color = Color.White.copy(alpha = 0.8f), lineHeight = 19.sp)
                                    )

                                    analysis.diagnosisWarning?.let { warning ->
                                        if (warning.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(Color.White, RoundedCornerShape(4.dp))
                                                    .border(1.dp, Color.White, RoundedCornerShape(4.dp))
                                                    .padding(10.dp)
                                            ) {
                                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        Icon(
                                                            imageVector = Icons.Default.Warning,
                                                            contentDescription = null,
                                                            tint = Color.Black,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Text(
                                                            text = "ALERTA SEVERA COMPLEMENTARIA",
                                                            style = MaterialTheme.typography.labelSmall.copy(color = Color.Black, fontWeight = FontWeight.Black)
                                                        )
                                                    }
                                                    Text(
                                                        text = warning,
                                                        style = MaterialTheme.typography.bodySmall.copy(color = Color.Black, lineHeight = 15.sp, fontWeight = FontWeight.Bold)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } ?: run {
                                Text(
                                    text = "Este expediente no registra un diagnóstico procesado en caliente. Use el cuestionario clínico principal para emitir una nueva directiva orientativa.",
                                    color = Color.White.copy(alpha = 0.6f),
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp)
                                )
                            }
                        }
                    }

                    // Section 4: Answers matrix
                    item {
                        Monochrome3DCard(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "IV. MATRIZ RESPUESTAS SENSORIALES",
                                style = MaterialTheme.typography.labelMedium.copy(color = Color.White, fontWeight = FontWeight.Black)
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            if (result.answers.isEmpty()) {
                                Text(
                                    text = "Respuestas retrospectivas estandarizadas o calculadas administrativamente.",
                                    color = Color.White.copy(alpha = 0.6f),
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp)
                                )
                            } else {
                                result.answers.forEach { (questionId, optionIndex) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Reactivo Clínico N° $questionId".uppercase(),
                                            color = Color.White.copy(alpha = 0.6f),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .background(Color.White, RoundedCornerShape(4.dp))
                                                .border(1.dp, Color.White, RoundedCornerShape(4.dp))
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "VALOR: $optionIndex/3",
                                                color = Color.Black,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black, fontSize = 8.sp)
                                            )
                                        }
                                    }
                                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.2f)))
                                }
                            }
                        }
                    }

                    // Section 5: Precision Scientific Controls (Black-and-White)
                    item {
                        Monochrome3DCard(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "V. CONTROLES CLÍNICOS DE ALTA PRECISIÓN",
                                style = MaterialTheme.typography.labelMedium.copy(color = Color.White, fontWeight = FontWeight.Black)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Opciones diagnósticas in situ para personalizar y auditar el expediente de manera profesional.",
                                style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.5f), fontSize = 10.sp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))

                            // Control 1: Clinical Somatic Exclusion
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Exclusión Somática Activa",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    )
                                    Text(
                                        text = "Certifica descarte formal de causas médicas directas.",
                                        color = Color.White.copy(alpha = 0.5f),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp)
                                    )
                                }
                                Switch(
                                    checked = excludeSomatics,
                                    onCheckedChange = { excludeSomatics = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.Black,
                                        checkedTrackColor = Color.White,
                                        uncheckedThumbColor = Color.White.copy(alpha = 0.5f),
                                        uncheckedTrackColor = Color(0xFF1F1F1F)
                                    )
                                )
                            }
                            Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.2f)))

                            // Control 2: CIE-11 Retrospective Codes
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Equivalencia Diagnóstica CIE-11 (OMS)",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    )
                                    Text(
                                        text = "Inserta códigos paralelos OMS para compatibilidad global.",
                                        color = Color.White.copy(alpha = 0.5f),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp)
                                    )
                                }
                                Switch(
                                    checked = cie11Enabled,
                                    onCheckedChange = { cie11Enabled = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.Black,
                                        checkedTrackColor = Color.White,
                                        uncheckedThumbColor = Color.White.copy(alpha = 0.5f),
                                        uncheckedTrackColor = Color(0xFF1F1F1F)
                                    )
                                )
                            }
                            Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.2f)))

                            // Control 3: Digital Security Seal
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Sello Digital Secure-Shield",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    )
                                    Text(
                                        text = "Estampa sello oficial en color azul en la firma del PDF.",
                                        color = Color.White.copy(alpha = 0.5f),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp)
                                    )
                                }
                                Switch(
                                    checked = digitalStamp,
                                    onCheckedChange = { digitalStamp = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.Black,
                                        checkedTrackColor = Color.White,
                                        uncheckedThumbColor = Color.White.copy(alpha = 0.5f),
                                        uncheckedTrackColor = Color(0xFF1F1F1F)
                                    )
                                )
                            }
                            Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.2f)))

                            Spacer(modifier = Modifier.height(10.dp))

                            // Control 4: Supervisor Notes Text field (Live and editable inside monochrome card!)
                            Text(
                                text = "ANOTACIONES COMPLEMENTARIAS DEL SUPERVISOR (PRO)",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = supervisorNotes,
                                onValueChange = { supervisorNotes = it },
                                placeholder = {
                                    Text(
                                        "Ingrese observaciones diagnósticas complementarias para adjuntar al informe...",
                                        fontSize = 11.sp,
                                        color = Color.White.copy(alpha = 0.4f)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().height(75.dp),
                                textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.White, fontSize = 11.sp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    cursorColor = Color.White,
                                    focusedBorderColor = Color.White,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                                    focusedContainerColor = Color(0xFF0F0F0F),
                                    unfocusedContainerColor = Color(0xFF070707)
                                ),
                                maxLines = 3
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            // Real Live Crypto Audit Hash badge
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF111111))
                                    .border(1.dp, Color.White.copy(alpha = 0.15f))
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "HASH DE AUDITORÍA INMUTABLE:",
                                        color = Color.White.copy(alpha = 0.6f),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                    )
                                }
                                Text(
                                    text = integrityHash,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                )
                            }
                        }
                    }

                    // Barcode graphic layout (rendered in monochrome)
                    item {
                        Column(
                             modifier = Modifier
                                 .fillMaxWidth()
                                 .padding(vertical = 12.dp),
                             horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Canvas(modifier = Modifier.width(180.dp).height(38.dp)) {
                                val barCount = 45
                                val barWidth = size.width / barCount
                                val barcodeRandom = java.util.Random(result.demographics.id.hashCode().toLong())
                                for (i in 0 until barCount) {
                                    val drawBar = barcodeRandom.nextBoolean()
                                    if (drawBar) {
                                        val extraWidth = if (barcodeRandom.nextBoolean()) 1.6f else 1.0f
                                        drawRect(
                                            color = Color.White,
                                            topLeft = Offset(i * barWidth, 0f),
                                            size = Size(barWidth * extraWidth, size.height)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "NXS-${result.demographics.id.take(16).uppercase()}",
                                style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.5f), fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Monochrome3DButton(
                        onClick = {
                            com.example.utils.ReportGenerator.generateAndSharePdf(
                                context,
                                result,
                                excludeSomatics = excludeSomatics,
                                cie11Enabled = cie11Enabled,
                                digitalStamp = digitalStamp,
                                supervisorNotes = supervisorNotes
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shadowColor = Color.White
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "EXPORTAR INFORME CLÍNICO (PDF)",
                            color = Color.Black,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black)
                        )
                    }

                    Monochrome3DButton(
                        onClick = {
                            com.example.utils.ReportGenerator.generateAndShareBaremosPdf(
                                context,
                                result
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shadowColor = Color.White.copy(alpha = 0.8f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Assessment,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "DESCARGAR GRÁFICAS Y BAREMOS (PDF)",
                            color = Color.Black,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black)
                        )
                    }

                    Monochrome3DButton(
                        onClick = { selectedResultForDetail = null },
                        modifier = Modifier.fillMaxWidth(),
                        shadowColor = Color.White.copy(alpha = 0.3f)
                    ) {
                        Text(
                            text = "CERRAR EXPEDIENTE",
                            color = Color.Black,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black)
                        )
                    }
                }
            }
        )
    }
}
