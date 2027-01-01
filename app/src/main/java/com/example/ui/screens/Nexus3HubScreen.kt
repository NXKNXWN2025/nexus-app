package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.clinical.HealthConnectManager
import com.example.database.DatabaseProvider
import com.example.database.Phq9Result
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import org.json.JSONArray

private val PHQ9_QUESTIONS = listOf(
    "Poco interés o placer en hacer las cosas",
    "Se sintió decaído, deprimido o sin esperanzas",
    "Dificultad para quedarse o permanecer dormido",
    "Se sintió cansado o con poca energía",
    "Poco apetito o comió en exceso",
    "Se sintió mal consigo mismo",
    "Dificultad para concentrarse",
    "Se movió o habló muy lento, o muy inquieto",
    "Pensamientos de autolesión o muerte"
)

private val PHQ9_OPTIONS = listOf(
    0 to "Nunca",
    1 to "Varios días",
    2 to "> Mitad",
    3 to "Casi diario"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Nexus3HubScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { DatabaseProvider.getDatabase(context).nexusDao() }
    val healthManager = remember { HealthConnectManager(context) }

    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("PULSO", "MEMORIA", "GRAFO", "PHQ-9")

    val memories by dao.getLongTermMemory().collectAsStateWithLifecycle(initialValue = emptyList())
    val graph by dao.getRelationshipNodes().collectAsStateWithLifecycle(initialValue = emptyList())
    val phq9History by dao.getPhq9Results().collectAsStateWithLifecycle(initialValue = emptyList())

    var biometricSummary by remember { mutableStateOf<String?>(null) }
    val healthAvailable = remember { healthManager.isAvailable() }

    LaunchedEffect(Unit) {
        biometricSummary = healthManager.readSnapshot()?.summary
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        NexusLabel("Nexus", active = true)
                        Text("Centro clínico", color = TextSecondary, fontSize = 13.sp)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = TextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BgPrimary)
            )
        },
        containerColor = BgPrimary
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tabs.forEachIndexed { index, label ->
                    val selected = tab == index
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) TextPrimary else Color.Transparent)
                            .clickable { tab = index }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) BgPrimary else TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            fontFamily = NexusMono
                        )
                    }
                }
            }

            when (tab) {
                0 -> PulseTab(healthAvailable, biometricSummary) {
                    scope.launch { biometricSummary = healthManager.readSnapshot()?.summary }
                }
                1 -> MemoryTab(memories)
                2 -> GraphTab(graph)
                3 -> Phq9Tab(phq9History) { score, answers, severity ->
                    scope.launch {
                        dao.insertPhq9Result(
                            Phq9Result(
                                totalScore = score,
                                answersJson = JSONArray(answers.toList()).toString(),
                                severity = severity
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PulseTab(available: Boolean, summary: String?, onRefresh: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        NexusSectionHeader(
            "Biometría conectada",
            "Datos reales de sueño, ritmo cardíaco y actividad vía Health Connect."
        )
        NexusSurface {
            if (!available) {
                Text(
                    "Health Connect no está disponible en este dispositivo.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            } else {
                Text(
                    summary ?: "Sin lecturas recientes. Toca actualizar para sincronizar.",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Spacer(Modifier.height(14.dp))
                NexusGhostButton("Actualizar datos", onRefresh, modifier = Modifier.fillMaxWidth())
            }
        }
        NexusSurface {
            NexusLabel("Integración Nexus", active = true)
            Spacer(Modifier.height(8.dp))
            Text(
                "Estos datos enriquecen el contexto clínico de cada sesión sin salir de tu dispositivo.",
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
    }
}

@Composable
private fun MemoryTab(memories: List<com.example.database.LongTermMemory>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NexusSectionHeader(
                "Memoria clínica",
                "Recuerdos indexados con vectores semánticos on-device."
            )
        }
        if (memories.isEmpty()) {
            item {
                NexusSurface {
                    Text(
                        "Sin memorias registradas aún. Nexus extraerá patrones clínicos relevantes a medida que converses.",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }
            }
        } else {
            items(memories.take(30)) { memory ->
                NexusSurface {
                    NexusLabel(memory.category, active = true)
                    Spacer(Modifier.height(6.dp))
                    Text(memory.content, color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp)
                }
            }
        }
    }
}

@Composable
private fun GraphTab(nodes: List<com.example.database.RelationshipNode>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        NexusSectionHeader(
            "Grafo relacional",
            "Personas y vínculos detectados en tus conversaciones."
        )
        if (nodes.isEmpty()) {
            NexusSurface {
                Text(
                    "Menciona personas en el chat para construir tu mapa relacional.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val cx = size.width / 2
                    val cy = size.height / 2
                    val visibleNodes = nodes.take(8)
                    visibleNodes.forEachIndexed { i, _ ->
                        val angle = (i.toFloat() / visibleNodes.size.coerceAtLeast(1)) * 2 * Math.PI
                        val x = cx + kotlin.math.cos(angle).toFloat() * (size.minDimension * 0.35f)
                        val y = cy + kotlin.math.sin(angle).toFloat() * (size.minDimension * 0.35f)
                        drawLine(AccentCyan.copy(alpha = 0.35f), Offset(cx, cy), Offset(x, y), strokeWidth = 2f)
                        drawCircle(TextPrimary, radius = 14f, center = Offset(x, y))
                    }
                    drawCircle(AccentCyan, radius = 26f, center = Offset(cx, cy))
                }
            }
            NexusSurface {
                nodes.forEachIndexed { index, node ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(node.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(
                            "${node.mentionCount}× · ${node.sentiment}",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            fontFamily = NexusMono
                        )
                    }
                    if (index < nodes.lastIndex) {
                        NexusDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun Phq9Tab(
    history: List<Phq9Result>,
    onSubmit: (Int, IntArray, String) -> Unit
) {
    var answers by remember { mutableStateOf(IntArray(9) { -1 }) }
    var showResult by remember { mutableStateOf(false) }
    var lastScore by remember { mutableIntStateOf(0) }
    var lastSeverity by remember { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        NexusSectionHeader(
            "PHQ-9",
            "Evaluación estandarizada de síntomas depresivos (últimas 2 semanas)."
        )
        PHQ9_QUESTIONS.forEachIndexed { index, question ->
            NexusSurface {
                Text(
                    text = "${index + 1}. $question",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 20.sp
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PHQ9_OPTIONS.forEach { (value, label) ->
                        val selected = answers[index] == value
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) TextPrimary else SurfaceElevated)
                                .border(
                                    1.dp,
                                    if (selected) TextPrimary else BorderColor,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    answers = answers.copyOf().also { it[index] = value }
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "$value",
                                color = if (selected) BgPrimary else TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = label,
                                color = if (selected) NexusGray700 else TextSecondary,
                                fontSize = 9.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        NexusPrimaryButton(
            text = "Calcular resultado",
            onClick = {
                if (answers.all { it >= 0 }) {
                    lastScore = answers.sum()
                    lastSeverity = when {
                        lastScore <= 4 -> "Mínima"
                        lastScore <= 9 -> "Leve"
                        lastScore <= 14 -> "Moderada"
                        lastScore <= 19 -> "Moderadamente severa"
                        else -> "Severa"
                    }
                    onSubmit(lastScore, answers, lastSeverity)
                    showResult = true
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = answers.all { it >= 0 }
        )
        if (showResult) {
            val severityColor = when {
                lastScore <= 4 -> SuccessColor
                lastScore <= 9 -> AccentCyan
                lastScore <= 14 -> WarningColor
                else -> ErrorColor
            }
            NexusSurface {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Puntaje: $lastScore / 27",
                        color = TextPrimary,
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp
                    )
                    Text(
                        lastSeverity.uppercase(),
                        color = severityColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        fontFamily = NexusMono
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Este resultado es orientativo y no sustituye una evaluación clínica profesional.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        }
        if (history.isNotEmpty()) {
            NexusSurface {
                NexusLabel("Historial reciente", active = true)
                Spacer(Modifier.height(8.dp))
                history.take(5).forEachIndexed { i, r ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${r.totalScore} / 27 pts", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(r.severity, color = TextSecondary, fontSize = 12.sp)
                    }
                    if (i < history.take(5).lastIndex) NexusDivider()
                }
            }
        }
    }
}
