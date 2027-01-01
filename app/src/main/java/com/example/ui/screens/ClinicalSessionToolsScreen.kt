package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.ui.theme.*
import com.example.util.SecurePreferencesHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ─── 1. TEMPORIZADOR DE SESIÓN CLÍNICA ──────────────────────────────────────

@Composable
fun SessionTimerView(onBack: () -> Unit) {
    var selectedMinutes by remember { mutableIntStateOf(50) }
    var remainingSeconds by remember { mutableIntStateOf(50 * 60) }
    var isRunning by remember { mutableStateOf(false) }

    LaunchedEffect(isRunning) {
        while (isRunning && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds--
        }
        if (remainingSeconds == 0) {
            isRunning = false
        }
    }

    val totalSeconds = (selectedMinutes * 60).coerceAtLeast(1)
    val progress = remainingSeconds.toFloat() / totalSeconds.toFloat()
    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val formatted = String.format(Locale.US, "%02d:%02d", mins, secs)

    val phaseHint = when {
        remainingSeconds == 0 -> "Tiempo de sesión completado"
        remainingSeconds <= 5 * 60 -> "Últimos 5 minutos · Cierre y acuerdos"
        remainingSeconds <= 10 * 60 -> "Últimos 10 minutos · Preparar cierre"
        isRunning -> "Sesión en curso"
        else -> "Listo para iniciar"
    }
    val phaseColor = when {
        remainingSeconds == 0 -> ErrorColor
        remainingSeconds <= 5 * 60 -> WarningColor
        remainingSeconds <= 10 * 60 -> AccentDeluxe
        isRunning -> Color.White
        else -> TextSecondary
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ToolTopHeader("Temporizador de Sesión", "Control discreto del tiempo en consulta", onBack)
        Spacer(Modifier.height(24.dp))

        // Duraciones estándar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceCard)
                .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(45, 50, 60).forEach { duration ->
                val sel = selectedMinutes == duration
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) Color.White else Color.Transparent)
                        .clickable {
                            isRunning = false
                            selectedMinutes = duration
                            remainingSeconds = duration * 60
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$duration min",
                        color = if (sel) Color.Black else TextSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(36.dp))

        // Reloj minimalista
        Box(
            modifier = Modifier
                .size(230.dp)
                .clip(CircleShape)
                .background(SurfaceCard)
                .border(2.dp, phaseColor.copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = formatted,
                    color = Color.White,
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = NexusMono
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = phaseHint,
                    color = phaseColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = Color.White,
            trackColor = SurfaceElevated
        )

        Spacer(Modifier.height(32.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = { isRunning = !isRunning },
                modifier = Modifier.weight(1f).height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
            ) {
                Text(if (isRunning) "Pausar" else "Iniciar", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            OutlinedButton(
                onClick = {
                    isRunning = false
                    remainingSeconds = selectedMinutes * 60
                },
                modifier = Modifier.weight(1f).height(50.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BorderColor),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
            ) {
                Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Reiniciar", "Reset", "Zurücksetzen", "Réinitialiser", "Reiniciar", "Ripristina"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
        }
    }
}

// ─── 2. PLAN DE SEGURIDAD (STANLEY-BROWN) CON EXPORTACIÓN PDF ───────────────

@Composable
fun SafetyPlanStanleyBrownView(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { SecurePreferencesHelper.getPrefs(context, "NexusSafetyPlanSecure") }

    var patientName by remember { mutableStateOf(prefs.getString("sp_patient", "") ?: "") }
    var step1Warnings by remember { mutableStateOf(prefs.getString("sp_step1", "") ?: "") }
    var step2Coping by remember { mutableStateOf(prefs.getString("sp_step2", "") ?: "") }
    var step3Distraction by remember { mutableStateOf(prefs.getString("sp_step3", "") ?: "") }
    var step4Support by remember { mutableStateOf(prefs.getString("sp_step4", "") ?: "") }
    var step5Professionals by remember { mutableStateOf(prefs.getString("sp_step5", "") ?: "") }
    var step6Environment by remember { mutableStateOf(prefs.getString("sp_step6", "") ?: "") }

    fun savePlan() {
        prefs.edit()
            .putString("sp_patient", patientName.trim())
            .putString("sp_step1", step1Warnings.trim())
            .putString("sp_step2", step2Coping.trim())
            .putString("sp_step3", step3Distraction.trim())
            .putString("sp_step4", step4Support.trim())
            .putString("sp_step5", step5Professionals.trim())
            .putString("sp_step6", step6Environment.trim())
            .apply()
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
            .background(Color.Black)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ToolTopHeader("Plan de Seguridad", "Protocolo Stanley-Brown (6 pasos) exportable en PDF", onBack)

        OutlinedTextField(
            value = patientName,
            onValueChange = { patientName = it },
            label = { Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Nombre del paciente", "Patient name", "Patientenname", "Nom du patient", "Nome do paciente", "Nome paziente")) },
            singleLine = true,
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = step1Warnings,
            onValueChange = { step1Warnings = it },
            label = { Text("1. Señales de alarma (pensamientos, imágenes, estado de ánimo)") },
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = step2Coping,
            onValueChange = { step2Coping = it },
            label = { Text("2. Estrategias internas de afrontamiento (sin contactar a otros)") },
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = step3Distraction,
            onValueChange = { step3Distraction = it },
            label = { Text("3. Personas y lugares sociales que ayudan a distraerse") },
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = step4Support,
            onValueChange = { step4Support = it },
            label = { Text("4. Personas de confianza a quienes pedir ayuda (nombre y teléfono)") },
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = step5Professionals,
            onValueChange = { step5Professionals = it },
            label = { Text("5. Profesionales, urgencias y líneas de crisis 24/7") },
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = step6Environment,
            onValueChange = { step6Environment = it },
            label = { Text("6. Hacer seguro el entorno (restricción de medios letales)") },
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    savePlan()
                    Toast.makeText(context, "Plan de Seguridad guardado", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BorderColor),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
            ) {
                Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva"), fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = {
                    savePlan()
                    scope.launch {
                        exportSafetyPlanPdf(
                            context = context,
                            patientName = patientName.ifBlank { "Paciente" },
                            steps = listOf(
                                "1. Señales de alarma" to step1Warnings,
                                "2. Estrategias internas de afrontamiento" to step2Coping,
                                "3. Personas y lugares de distracción" to step3Distraction,
                                "4. Personas de confianza a quienes pedir ayuda" to step4Support,
                                "5. Profesionales y líneas de crisis" to step5Professionals,
                                "6. Seguridad del entorno" to step6Environment
                            )
                        )
                    }
                },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
            ) {
                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Exportar PDF", "Export PDF", "PDF exportieren", "Exporter PDF", "Exportar PDF", "Esporta PDF"), fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

// ─── 3. VERIFICADOR INTERACTIVO DE CRITERIOS DSM-5-TR / CIE-11 ──────────────

private data class DisorderCriteriaSpec(
    val id: String,
    val name: String,
    val dsmCode: String,
    val icd11Code: String,
    val durationRule: String,
    val minRequired: Int,
    val criteria: List<String>
)

private val DSM5TR_SPECS = listOf(
    DisorderCriteriaSpec(
        id = "TDM",
        name = "Episodio Depresivo Mayor",
        dsmCode = "DSM-5-TR · F32.x / F33.x",
        icd11Code = "CIE-11 · 6A70 / 6A71",
        durationRule = "≥ 5 síntomas durante al menos 2 semanas (incluyendo estado de ánimo deprimido o anhedonia).",
        minRequired = 5,
        criteria = listOf(
            "Estado de ánimo deprimido la mayor parte del día, casi todos los días.",
            "Disminución importante del interés o el placer (anhedonia).",
            "Pérdida o aumento significativo de peso o del apetito.",
            "Insomnio o hipersomnia casi todos los días.",
            "Agitación o retraso psicomotor observable.",
            "Fatiga o pérdida de energía casi todos los días.",
            "Sentimientos de inutilidad o culpabilidad excesiva/inapropiada.",
            "Disminución de la capacidad para pensar, concentrarse o tomar decisiones.",
            "Pensamientos recurrentes de muerte o ideación/intento suicida."
        )
    ),
    DisorderCriteriaSpec(
        id = "TAG",
        name = "Trastorno de Ansiedad Generalizada",
        dsmCode = "DSM-5-TR · 300.02 (F41.1)",
        icd11Code = "CIE-11 · 6B00",
        durationRule = "Preocupación excesiva difícil de controlar durante ≥ 6 meses + ≥ 3 síntomas asociados.",
        minRequired = 4,
        criteria = listOf(
            "Ansiedad y preocupación excesiva difícil de controlar (≥ 6 meses).",
            "Inquietud o sensación de estar atrapado o con los nervios de punta.",
            "Fácilmente fatigado.",
            "Dificultad para concentrarse o quedarse con la mente en blanco.",
            "Irritabilidad.",
            "Tensión muscular.",
            "Problemas de sueño (dificultad para conciliar/mantener o sueño insatisfactorio)."
        )
    ),
    DisorderCriteriaSpec(
        id = "TEPT",
        name = "Trastorno de Estrés Postraumático",
        dsmCode = "DSM-5-TR · 309.81 (F43.10)",
        icd11Code = "CIE-11 · 6B40",
        durationRule = "Exposición a evento traumático (Criterio A) + síntomas > 1 mes en los 4 clústeres B, C, D y E.",
        minRequired = 5,
        criteria = listOf(
            "Criterio A: Exposición a muerte real/amenaza, lesión grave o violencia sexual.",
            "Clúster B: Síntomas intrusivos (recuerdos, pesadillas, flashbacks, malestar intenso).",
            "Clúster C: Evitación persistente de estímulos internos o externos asociados al trauma.",
            "Clúster D: Alteraciones negativas cognitivas y del estado de ánimo (≥ 2).",
            "Clúster E: Alteraciones importantes de la alerta y reactividad (≥ 2).",
            "Duración de la alteración superior a 1 mes con malestar/deterioro clínico."
        )
    ),
    DisorderCriteriaSpec(
        id = "TOC",
        name = "Trastorno Obsesivo-Compulsivo",
        dsmCode = "DSM-5-TR · 300.3 (F42)",
        icd11Code = "CIE-11 · 6B20",
        durationRule = "Presencia de obsesiones, compulsiones o ambas que consumen > 1 hora diaria o causan deterioro.",
        minRequired = 3,
        criteria = listOf(
            "Presencia de obsesiones (pensamientos, impulsos o imágenes recurrentes intrusivas).",
            "Presencia de compulsiones (conductas o actos mentales repetitivos para reducir ansiedad).",
            "Consumen mucho tiempo (> 1 hora/día) o causan deterioro clínicamente significativo.",
            "No se atribuyen a sustancias ni a otra afección médica o trastorno mental."
        )
    ),
    DisorderCriteriaSpec(
        id = "TDAH",
        name = "TDAH en Adultos",
        dsmCode = "DSM-5-TR · 314.0x (F90.x)",
        icd11Code = "CIE-11 · 6A05",
        durationRule = "≥ 5 síntomas de inatención y/o hiperactividad-impulsividad durante ≥ 6 meses, inicio < 12 años, ≥ 2 ámbitos.",
        minRequired = 4,
        criteria = listOf(
            "≥ 5 síntomas persistentes de inatención durante al menos 6 meses.",
            "≥ 5 síntomas persistentes de hiperactividad-impulsividad (si presentación combinada/hiperactiva).",
            "Varios síntomas estuvieron presentes antes de los 12 años.",
            "Síntomas presentes en dos o más contextos (hogar, trabajo, estudios, social).",
            "Evidencia clara de interferencia en el funcionamiento académico, laboral o social."
        )
    )
)

@Composable
fun Dsm5TrCriteriaCheckerView(onBack: () -> Unit) {
    var selectedSpec by remember { mutableStateOf(DSM5TR_SPECS.first()) }
    var checkedIndices by remember(selectedSpec.id) { mutableStateOf(setOf<Int>()) }

    val metThreshold = checkedIndices.size >= selectedSpec.minRequired

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ToolTopHeader("Verificador DSM-5-TR / CIE-11", "Checklist de criterios diagnósticos y codificación", onBack)

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(DSM5TR_SPECS, key = { it.id }) { spec ->
                val sel = spec.id == selectedSpec.id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (sel) Color.White else SurfaceCard)
                        .border(1.dp, if (sel) Color.White else BorderColor, RoundedCornerShape(20.dp))
                        .clickable { selectedSpec = spec }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = spec.id,
                        color = if (sel) Color.Black else TextSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceCard)
                .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(selectedSpec.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("${selectedSpec.dsmCode}  ·  ${selectedSpec.icd11Code}", color = TextSecondary, fontSize = 12.sp, fontFamily = NexusMono)
            Spacer(Modifier.height(4.dp))
            Text(selectedSpec.durationRule, color = Color(0xFFD4D4D8), fontSize = 13.sp, lineHeight = 18.sp)
        }

        selectedSpec.criteria.forEachIndexed { index, criterion ->
            val checked = index in checkedIndices
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (checked) SurfaceElevated else SurfaceCard)
                    .border(1.dp, if (checked) Color.White else BorderColor, RoundedCornerShape(12.dp))
                    .clickable {
                        checkedIndices = if (checked) checkedIndices - index else checkedIndices + index
                    }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = {
                        checkedIndices = if (checked) checkedIndices - index else checkedIndices + index
                    },
                    colors = CheckboxDefaults.colors(
                        checkedColor = Color.White,
                        checkmarkColor = Color.Black,
                        uncheckedColor = TextSecondary
                    )
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = criterion,
                    color = Color.White,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Resultado en vivo
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceCard)
                .border(
                    1.5.dp,
                    if (metThreshold) WarningColor else BorderColor,
                    RoundedCornerShape(14.dp)
                )
                .padding(16.dp)
        ) {
            Text(
                text = "Criterios marcados: ${checkedIndices.size} / ${selectedSpec.criteria.size} (umbral orientativo: ≥ ${selectedSpec.minRequired})",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (metThreshold) {
                    "Cumple umbral sintomático orientativo para ${selectedSpec.name}. Verificar criterios de exclusión médica/sustancias y diagnóstico diferencial."
                } else {
                    "Por debajo del umbral principal. Evaluar presentación subclínica o diagnósticos diferenciales."
                },
                color = if (metThreshold) WarningColor else TextSecondary,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ToolTopHeader(title: String, subtitle: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.offset(x = (-10).dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = TextSecondary, fontSize = 12.sp)
        }
    }
}

private suspend fun exportSafetyPlanPdf(
    context: Context,
    patientName: String,
    steps: List<Pair<String, String>>
) {
    try {
        val pdfFile = withContext(Dispatchers.IO) {
            val doc = PdfDocument()
            val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
            val canvas = page.canvas

            val titlePaint = Paint().apply {
                color = android.graphics.Color.BLACK
                textSize = 16f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val headerPaint = Paint().apply {
                color = android.graphics.Color.BLACK
                textSize = 11.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyPaint = Paint().apply {
                color = android.graphics.Color.DKGRAY
                textSize = 10.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }

            var y = 50f
            val margin = 42f
            val dateStr = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())

            canvas.drawText("PLAN DE SEGURIDAD PERSONAL (STANLEY-BROWN)", margin, y, titlePaint)
            y += 20f
            canvas.drawText("Paciente: $patientName   ·   Fecha: $dateStr", margin, y, bodyPaint)
            y += 26f

            steps.forEach { (heading, content) ->
                if (y > 760f) return@forEach
                canvas.drawText(heading, margin, y, headerPaint)
                y += 16f
                val text = content.ifBlank { "(Sin especificar)" }
                text.chunked(78).forEach { chunk ->
                    if (y < 790f) {
                        canvas.drawText(chunk, margin + 8f, y, bodyPaint)
                        y += 15f
                    }
                }
                y += 12f
            }

            val proPrefs = context.getSharedPreferences("NexusSettings", android.content.Context.MODE_PRIVATE)
            val proName = "${proPrefs.getString("user_name", "") ?: ""} ${proPrefs.getString("user_surname", "") ?: ""}".trim()
                .ifBlank { "Psicólogo/a tratante" }
            val proLicense = proPrefs.getString("user_id", "")?.trim().orEmpty()
            val footerY = (y + 26f).coerceAtMost(790f)
            canvas.drawLine(40f, footerY, 260f, footerY, bodyPaint)
            canvas.drawText("Profesional: $proName" + if (proLicense.isNotBlank()) " · Reg: $proLicense" else "", 40f, footerY + 14f, bodyPaint)

            doc.finishPage(page)
            val outFile = File(context.cacheDir, "Plan_Seguridad_${patientName.replace(Regex("[^A-Za-z0-9]"), "_")}.pdf")
            FileOutputStream(outFile).use { doc.writeTo(it) }
            doc.close()
            outFile
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Plan de Seguridad — $patientName")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Compartir Plan de Seguridad PDF"))
    } catch (e: Exception) {
        Toast.makeText(context, "Error al generar PDF: ${e.message}", Toast.LENGTH_LONG).show()
    }
}
