package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.TestViewModel
import com.example.database.AppointmentRecord
import com.example.database.ClinicalSessionEntry
import com.example.database.DatabaseProvider
import com.example.database.PatientRecord
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import com.example.models.TestResult
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PatientsDirectoryScreen(
    testViewModel: TestViewModel,
    onNavigateToTests: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { DatabaseProvider.getDatabase(context).nexusDao() }

    val patients by dao.getAllPatients().collectAsStateWithLifecycle(initialValue = emptyList())
    val allTestResults by testViewModel.savedResults.collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedPatient by remember { mutableStateOf<PatientRecord?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showNewPatientDialog by remember { mutableStateOf(false) }

    // Keep selectedPatient synced with latest DB row
    val currentPatient = selectedPatient?.let { sel ->
        patients.find { it.id == sel.id } ?: sel
    }

    if (currentPatient != null) {
        PatientClinicalRecordView(
            patient = currentPatient,
            allTestResults = allTestResults,
            testViewModel = testViewModel,
            onBack = { selectedPatient = null },
            onNavigateToTests = onNavigateToTests,
            onPatientUpdated = { updated ->
                scope.launch {
                    dao.upsertPatient(updated.copy(updatedAt = System.currentTimeMillis()))
                }
            },
            onPatientDeleted = {
                scope.launch {
                    dao.deleteEntriesForPatient(currentPatient.id)
                    dao.deletePatient(currentPatient.id)
                    selectedPatient = null
                    Toast.makeText(context, "Historia clínica eliminada", Toast.LENGTH_SHORT).show()
                }
            }
        )
        return
    }

    val filteredPatients = remember(patients, searchQuery) {
        if (searchQuery.isBlank()) patients
        else patients.filter {
            it.fullName.contains(searchQuery, ignoreCase = true) ||
                it.documentId.contains(searchQuery, ignoreCase = true) ||
                it.diagnosticHypothesis.contains(searchQuery, ignoreCase = true)
        }
    }

    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale("es", "ES")) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pacientes",
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.5).sp
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Historias clínicas, notas SOAP, EEM y pruebas.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            }
            Button(
                onClick = { showNewPatientDialog = true },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Nuevo", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }

        Spacer(Modifier.height(16.dp))

        // Buscador limpio
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceCard)
                .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text("Buscar por nombre, documento o diagnóstico...", color = TextTertiary, fontSize = 14.sp)
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                    cursorBrush = SolidColor(Color.White),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        if (filteredPatients.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FolderShared,
                        contentDescription = null,
                        tint = TextTertiary,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = if (patients.isEmpty()) "Aún no tienes pacientes registrados" else "Sin resultados",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (patients.isEmpty()) {
                            "Crea tu primera historia clínica para registrar notas SOAP, Examen del Estado Mental, pruebas DSM-5-TR / CIE-11 e informes en PDF."
                        } else {
                            "Intenta con otro nombre o documento."
                        },
                        color = TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    if (patients.isEmpty()) {
                        Spacer(Modifier.height(20.dp))
                        Button(
                            onClick = { showNewPatientDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                        ) {
                            Text("Crear primer paciente", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filteredPatients, key = { it.id }) { patient ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SurfaceCard)
                            .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                            .clickable { selectedPatient = patient }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(SurfaceElevated)
                                .border(1.dp, BorderColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = patient.fullName.trim().take(2).uppercase().ifEmpty { "P" },
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = patient.fullName,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            val meta = listOfNotNull(
                                patient.documentId.takeIf { it.isNotBlank() }?.let { "ID: $it" },
                                patient.age.takeIf { it > 0 }?.let { "$it años" },
                                patient.sex.takeIf { it.isNotBlank() }
                            ).joinToString(" · ")
                            if (meta.isNotEmpty()) {
                                Text(meta, color = TextSecondary, fontSize = 12.sp)
                            }
                            if (patient.diagnosticHypothesis.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = patient.diagnosticHypothesis,
                                    color = Color(0xFFD4D4D8),
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Actualizado: ${dateFormatter.format(Date(patient.updatedAt))}",
                                color = TextTertiary,
                                fontSize = 11.sp
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Abrir historia",
                            tint = TextTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    if (showNewPatientDialog) {
        PatientEditorDialog(
            initial = null,
            onDismiss = { showNewPatientDialog = false },
            onSave = { record ->
                scope.launch {
                    val insertedId = dao.upsertPatient(record).toInt()
                    showNewPatientDialog = false
                    selectedPatient = record.copy(id = insertedId)
                }
            }
        )
    }
}

@Composable
private fun PatientClinicalRecordView(
    patient: PatientRecord,
    allTestResults: List<TestResult>,
    testViewModel: TestViewModel,
    onBack: () -> Unit,
    onNavigateToTests: () -> Unit,
    onPatientUpdated: (PatientRecord) -> Unit,
    onPatientDeleted: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { DatabaseProvider.getDatabase(context).nexusDao() }
    val entries by dao.getSessionEntriesForPatient(patient.id).collectAsStateWithLifecycle(initialValue = emptyList())
    val appointments by dao.getAppointmentsForPatient(patient.id).collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedTab by remember { mutableIntStateOf(0) } // 0: SOAP, 1: EEM/Plan, 2: Pruebas, 3: Citas
    var showEditPatient by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showNewAppointment by remember { mutableStateOf(false) }
    var newEntryType by remember { mutableStateOf<String?>(null) } // "SOAP", "EEM", "PLAN"

    val patientTests = remember(allTestResults, patient) {
        allTestResults.filter { result ->
            val fullResName = "${result.demographics.name} ${result.demographics.surname}".trim()
            val matchDoc = patient.documentId.isNotBlank() &&
                result.demographics.cedula.equals(patient.documentId, ignoreCase = true)
            val matchName = fullResName.isNotBlank() &&
                (fullResName.equals(patient.fullName, ignoreCase = true) ||
                    patient.fullName.contains(result.demographics.name, ignoreCase = true) &&
                    result.demographics.surname.isNotBlank() &&
                    patient.fullName.contains(result.demographics.surname, ignoreCase = true))
            matchDoc || matchName
        }
    }

    val soapEntries = remember(entries) { entries.filter { it.entryType == "SOAP" } }
    val eemAndPlanEntries = remember(entries) { entries.filter { it.entryType == "EEM" || it.entryType == "PLAN" } }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy · HH:mm", Locale("es", "ES")) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Cabecera de Historia Clínica
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = patient.fullName,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                val info = listOfNotNull(
                    patient.documentId.takeIf { it.isNotBlank() },
                    patient.age.takeIf { it > 0 }?.let { "$it años" },
                    patient.sex.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
                if (info.isNotEmpty()) {
                    Text(info, color = TextSecondary, fontSize = 12.sp)
                }
            }
            IconButton(onClick = {
                scope.launch {
                    exportPatientRecordPdf(context, patient, entries, patientTests, testViewModel)
                }
            }) {
                Icon(Icons.Outlined.PictureAsPdf, contentDescription = "Exportar PDF", tint = Color.White)
            }
            IconButton(onClick = { showEditPatient = true }) {
                Icon(Icons.Outlined.Edit, contentDescription = "Editar ficha", tint = Color.White)
            }
            IconButton(onClick = { showDeleteConfirm = true }) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar", tint = TextSecondary)
            }
        }

        // Resumen de ficha clínica
        if (patient.reasonForConsultation.isNotBlank() || patient.diagnosticHypothesis.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (patient.diagnosticHypothesis.isNotBlank()) {
                    Text(
                        text = "Impresión diagnóstica: ${patient.diagnosticHypothesis}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                if (patient.reasonForConsultation.isNotBlank()) {
                    Text(
                        text = "Motivo de consulta: ${patient.reasonForConsultation}",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
                if (patient.emergencyContact.isNotBlank()) {
                    Text(
                        text = "Contacto de emergencia: ${patient.emergencyContact}",
                        color = TextTertiary,
                        fontSize = 11.sp
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        // Sub-pestañas de la Historia Clínica
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceCard)
                .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                "SOAP (${soapEntries.size})",
                "EEM (${eemAndPlanEntries.size})",
                "Tests (${patientTests.size})",
                "Citas (${appointments.size})"
            ).forEachIndexed { idx, label ->
                val sel = selectedTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (sel) Color.White else Color.Transparent)
                        .clickable { selectedTab = idx }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (sel) Color.Black else TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Button(
                            onClick = { newEntryType = "SOAP" },
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Nueva nota de evolución (SOAP)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                    if (soapEntries.isEmpty()) {
                        item {
                            EmptyClinicalHint("Sin notas SOAP registradas para este paciente.")
                        }
                    } else {
                        items(soapEntries, key = { it.id }) { entry ->
                            SessionEntryCard(
                                entry = entry,
                                dateText = dateFmt.format(Date(entry.timestamp)),
                                onDelete = { scope.launch { dao.deleteSessionEntry(entry.id) } }
                            )
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { newEntryType = "EEM" },
                                modifier = Modifier.weight(1f).height(46.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                            ) {
                                Text("+ Nuevo EEM", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            OutlinedButton(
                                onClick = { newEntryType = "PLAN" },
                                modifier = Modifier.weight(1f).height(46.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, BorderColor),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                            ) {
                                Text("+ Plan Terapéutico", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                        }
                    }
                    if (eemAndPlanEntries.isEmpty()) {
                        item {
                            EmptyClinicalHint("Registra un Examen del Estado Mental (EEM) o un Plan Terapéutico vinculado a este paciente.")
                        }
                    } else {
                        items(eemAndPlanEntries, key = { it.id }) { entry ->
                            SessionEntryCard(
                                entry = entry,
                                dateText = dateFmt.format(Date(entry.timestamp)),
                                onDelete = { scope.launch { dao.deleteSessionEntry(entry.id) } }
                            )
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }

            2 -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Button(
                            onClick = onNavigateToTests,
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                        ) {
                            Icon(Icons.Outlined.Assignment, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Aplicar prueba psicométrica", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                    if (patientTests.isEmpty()) {
                        item {
                            EmptyClinicalHint("No hay pruebas vinculadas aún. Al aplicar una prueba en Evaluación con el nombre o documento de este paciente, aparecerá aquí automáticamente.")
                        }
                    } else {
                        // Alerta automática de recaída / riesgo clínico
                        val orderedTests = patientTests.sortedBy { it.timestamp }
                        val latestTest = orderedTests.last()
                        val latestPct = testViewModel.getScorePercent(latestTest)
                        val prevPct = if (orderedTests.size >= 2) testViewModel.getScorePercent(orderedTests[orderedTests.size - 2]) else null
                        val deltaPct = if (prevPct != null) latestPct - prevPct else 0
                        val hasRelapseOrRisk = deltaPct >= 15 || latestTest.aiAnalysis?.diagnosisWarning != null

                        if (hasRelapseOrRisk) {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(ErrorColor.copy(alpha = 0.12f))
                                        .border(1.dp, ErrorColor.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Alerta clínica automática",
                                        color = ErrorColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = if (deltaPct >= 15) {
                                            "Aumento significativo de sintomatología (+${deltaPct}% respecto a la evaluación previa). Considera revisar el Plan de Seguridad y ajustar el plan terapéutico."
                                        } else {
                                            "Se detectó indicador de riesgo en la última evaluación (${latestTest.testName}). Revisa el Plan de Seguridad."
                                        },
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp
                                    )
                                }
                            }
                        }

                        // Análisis Profesional de Evolución Clínica (Cuantitativo + Síntesis Ética IA)
                        item {
                            val baselinePct = testViewModel.getScorePercent(orderedTests.first())
                            val totalDelta = latestPct - baselinePct
                            val spanDays = ((latestTest.timestamp - orderedTests.first().timestamp) / (24L * 60L * 60L * 1000L)).toInt().coerceAtLeast(0)
                            val trajectoryLabel = when {
                                orderedTests.size < 2 -> "Línea base establecida (se requieren ≥ 2 aplicaciones para tendencia)"
                                totalDelta <= -10 -> "Evolución favorable (reducción sintomática de ${-totalDelta}%)"
                                totalDelta >= 10 -> "Incremento sintomático (+${totalDelta}%) — requiere reevaluación terapéutica"
                                else -> "Estabilidad clínica (variación de ${if (totalDelta >= 0) "+$totalDelta" else "$totalDelta"}%)"
                            }
                            var aiEvolutionSynthesis by remember(patient.id) { mutableStateOf("") }
                            var isGeneratingSynthesis by remember(patient.id) { mutableStateOf(false) }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SurfaceCard)
                                    .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "ANÁLISIS CLÍNICO DE EVOLUCIÓN",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    letterSpacing = 0.8.sp
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("Línea base", color = TextTertiary, fontSize = 11.sp)
                                        Text("$baselinePct%", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("Última medición", color = TextTertiary, fontSize = 11.sp)
                                        Text("$latestPct%", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Seguimiento", color = TextTertiary, fontSize = 11.sp)
                                        Text("${orderedTests.size} pruebas · ${spanDays}d", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    }
                                }
                                HorizontalDivider(color = DividerColor)
                                Text(
                                    text = trajectoryLabel,
                                    color = if (totalDelta >= 10 && orderedTests.size >= 2) ErrorColor else Color(0xFFE5E5E5),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Criterio ético: los puntajes reflejan sintomatología autorreportada y deben integrarse con entrevista clínica, contexto psicosocial y criterio profesional (DSM-5-TR / CIE-11).",
                                    color = TextTertiary,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                )
                                if (aiEvolutionSynthesis.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF0A0A0A))
                                            .border(1.dp, DividerColor, RoundedCornerShape(10.dp))
                                            .padding(12.dp)
                                    ) {
                                        Text(
                                            text = aiEvolutionSynthesis,
                                            color = Color(0xFFE5E5E5),
                                            fontSize = 12.sp,
                                            lineHeight = 18.sp
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (isGeneratingSynthesis) return@OutlinedButton
                                        isGeneratingSynthesis = true
                                        scope.launch {
                                            val summary = generateClinicalEvolutionSynthesisWithAi(
                                                context = context,
                                                patient = patient,
                                                entries = entries,
                                                tests = orderedTests,
                                                testViewModel = testViewModel
                                            )
                                            isGeneratingSynthesis = false
                                            if (!summary.isNullOrBlank()) {
                                                aiEvolutionSynthesis = summary
                                            } else {
                                                Toast.makeText(context, "No se pudo generar la síntesis clínica", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    enabled = !isGeneratingSynthesis,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderColor),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                ) {
                                    Text(
                                        text = if (isGeneratingSynthesis) "Redactando síntesis clínica ética..." else "Generar síntesis de evolución clínica (IA)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        // Gráfica longitudinal de evolución (mínimo 2 evaluaciones)
                        if (orderedTests.size >= 2) {
                            item {
                                val points = orderedTests.takeLast(8).map {
                                    it.testName.take(6) to testViewModel.getScorePercent(it).coerceIn(0, 100)
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(SurfaceCard)
                                        .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Evolución longitudinal (%)",
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    )
                                    androidx.compose.foundation.Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(120.dp)
                                    ) {
                                        val padX = 16.dp.toPx()
                                        val padY = 12.dp.toPx()
                                        val w = size.width - padX * 2
                                        val h = size.height - padY * 2
                                        // Líneas guía horizontales
                                        listOf(0f, 0.5f, 1f).forEach { ratio ->
                                            val gy = padY + h * ratio
                                            drawLine(
                                                color = Color(0xFF262626),
                                                start = androidx.compose.ui.geometry.Offset(padX, gy),
                                                end = androidx.compose.ui.geometry.Offset(size.width - padX, gy),
                                                strokeWidth = 1.dp.toPx()
                                            )
                                        }
                                        val stepX = if (points.size > 1) w / (points.size - 1) else 0f
                                        val offsets = points.mapIndexed { idx, (_, pct) ->
                                            val x = padX + stepX * idx
                                            val y = padY + h * (1f - pct / 100f)
                                            androidx.compose.ui.geometry.Offset(x, y)
                                        }
                                        for (i in 0 until offsets.size - 1) {
                                            drawLine(
                                                color = Color.White,
                                                start = offsets[i],
                                                end = offsets[i + 1],
                                                strokeWidth = 2.dp.toPx()
                                            )
                                        }
                                        offsets.forEach { pt ->
                                            drawCircle(color = Color.White, radius = 4.dp.toPx(), center = pt)
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        points.forEach { (lbl, pct) ->
                                            Text("$lbl ($pct%)", color = TextTertiary, fontSize = 9.sp)
                                        }
                                    }
                                }
                            }
                        }

                        items(patientTests, key = { "${it.testName}_${it.timestamp}" }) { test ->
                            val pct = testViewModel.getScorePercent(test)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SurfaceCard)
                                    .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                                    .padding(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(test.testName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text("$pct%", color = TextSecondary, fontFamily = NexusMono, fontSize = 12.sp)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(test.formattedDate, color = TextTertiary, fontSize = 12.sp)
                                if (test.aiAnalysis?.diagnosisWarning != null) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = test.aiAnalysis.diagnosisWarning,
                                        color = ErrorColor,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp
                                    )
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }

            3 -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Button(
                            onClick = { showNewAppointment = true },
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                        ) {
                            Icon(Icons.Outlined.Event, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Agendar nueva cita", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                    if (appointments.isEmpty()) {
                        item {
                            EmptyClinicalHint("Sin citas programadas. Agenda la próxima consulta y envía recordatorios en 1 toque.")
                        }
                    } else {
                        items(appointments, key = { it.id }) { appt ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SurfaceCard)
                                    .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${appt.dateText} · ${appt.timeText} (${appt.durationMinutes} min)",
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    )
                                    val nextStatus = when (appt.status) {
                                        "PROGRAMADA" -> "COMPLETADA"
                                        "COMPLETADA" -> "NO_ASISTIO"
                                        "NO_ASISTIO" -> "CANCELADA"
                                        else -> "PROGRAMADA"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (appt.status == "COMPLETADA") Color.White.copy(alpha = 0.18f) else SurfaceElevated)
                                            .clickable {
                                                scope.launch { dao.upsertAppointment(appt.copy(status = nextStatus)) }
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = appt.status,
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (appt.notes.isNotBlank()) {
                                    Text(appt.notes, color = TextSecondary, fontSize = 12.sp)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (appt.patientPhone.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = {
                                                try {
                                                    val msg = "Hola ${patient.fullName}, te recuerdo nuestra sesión agendada para el ${appt.dateText} a las ${appt.timeText}."
                                                    val intent = Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("smsto:${appt.patientPhone}")).apply {
                                                        putExtra("sms_body", msg)
                                                    }
                                                    context.startActivity(intent)
                                                } catch (_: Exception) {
                                                    Toast.makeText(context, "No se pudo abrir mensajes", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(10.dp),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, BorderColor),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                        ) {
                                            Text("Enviar recordatorio", fontSize = 12.sp)
                                        }
                                    }
                                    IconButton(onClick = { scope.launch { dao.deleteAppointment(appt.id) } }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar cita", tint = TextTertiary)
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }

    if (showNewAppointment) {
        var dateText by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())) }
        var timeText by remember { mutableStateOf("10:00") }
        var duration by remember { mutableIntStateOf(50) }
        var phoneText by remember { mutableStateOf(patient.emergencyContact) }
        var notesText by remember { mutableStateOf("") }
        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = Color.White,
            unfocusedBorderColor = BorderColor,
            focusedLabelColor = Color.White,
            unfocusedLabelColor = TextSecondary,
            cursorColor = Color.White
        )
        AlertDialog(
            onDismissRequest = { showNewAppointment = false },
            containerColor = SurfaceCard,
            shape = RoundedCornerShape(18.dp),
            title = { Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Agendar cita", "Schedule appointment", "Termin planen", "Planifier un RDV", "Agendar consulta", "Pianifica appuntamento"), color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                val dlgLang = com.example.ui.i18n.LocalNexusStrings.current.langCode
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = dateText, onValueChange = { dateText = it }, label = { Text(com.example.ui.i18n.tr(dlgLang, "Fecha (AAAA-MM-DD)", "Date (YYYY-MM-DD)", "Datum (JJJJ-MM-TT)", "Date (AAAA-MM-JJ)", "Data (AAAA-MM-DD)", "Data (AAAA-MM-GG)")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = timeText, onValueChange = { timeText = it }, label = { Text(com.example.ui.i18n.tr(dlgLang, "Hora (ej. 10:00)", "Time (e.g. 10:00)", "Uhrzeit (z.B. 10:00)", "Heure (ex. 10:00)", "Hora (ex. 10:00)", "Ora (es. 10:00)")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phoneText, onValueChange = { phoneText = it }, label = { Text(com.example.ui.i18n.tr(dlgLang, "Teléfono para recordatorio", "Reminder phone", "Erinnerungstelefon", "Téléphone de rappel", "Telefone para lembrete", "Telefono promemoria")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notesText, onValueChange = { notesText = it }, label = { Text(com.example.ui.i18n.tr(dlgLang, "Notas (opcional)", "Notes (optional)", "Notizen (optional)", "Notes (facultatif)", "Notas (opcional)", "Note (opzionale)")) }, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            dao.upsertAppointment(
                                AppointmentRecord(
                                    patientId = patient.id,
                                    patientName = patient.fullName,
                                    patientPhone = phoneText.trim(),
                                    dateText = dateText.trim(),
                                    timeText = timeText.trim(),
                                    durationMinutes = duration,
                                    notes = notesText.trim()
                                )
                            )
                            showNewAppointment = false
                            Toast.makeText(context, "Cita agendada", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) { Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva"), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showNewAppointment = false }) { Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), color = TextSecondary) }
            }
        )
    }

    if (showEditPatient) {
        PatientEditorDialog(
            initial = patient,
            onDismiss = { showEditPatient = false },
            onSave = { updated ->
                onPatientUpdated(updated)
                showEditPatient = false
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = SurfaceCard,
            title = { Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Eliminar historia clínica", "Delete clinical record", "Klinische Akte löschen", "Supprimer le dossier", "Excluir prontuário", "Elimina cartella clinica"), color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Se eliminarán la ficha de ${patient.fullName} y todas sus notas SOAP, EEM y planes guardados. Esta acción no se puede deshacer.", "This will delete ${patient.fullName}'s record and all saved SOAP, MSE, and treatment notes. This action cannot be undone.", "Die Akte von ${patient.fullName} und alle Notizen werden unwiderruflich gelöscht.", "Le dossier de ${patient.fullName} et toutes ses notes seront définitivement supprimés.", "O prontuário de ${patient.fullName} e todas as notas serão excluídos permanentemente.", "La cartella di ${patient.fullName} e tutte le note saranno eliminate definitivamente."),
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onPatientDeleted()
                }) {
                    Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Eliminar", "Delete", "Löschen", "Supprimer", "Excluir", "Elimina"), color = ErrorColor, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), color = TextSecondary)
                }
            }
        )
    }

    newEntryType?.let { type ->
        SessionEntryDialog(
            entryType = type,
            onDismiss = { newEntryType = null },
            onSave = { title, s, o, a, p ->
                scope.launch {
                    dao.insertSessionEntry(
                        ClinicalSessionEntry(
                            patientId = patient.id,
                            entryType = type,
                            title = title,
                            subjective = s,
                            objective = o,
                            assessment = a,
                            plan = p
                        )
                    )
                    dao.upsertPatient(patient.copy(updatedAt = System.currentTimeMillis()))
                    newEntryType = null
                }
            }
        )
    }
}

@Composable
private fun EmptyClinicalHint(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCard)
            .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
            .padding(20.dp)
    ) {
        Text(text = text, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
    }
}

@Composable
private fun SessionEntryCard(
    entry: ClinicalSessionEntry,
    dateText: String,
    onDelete: () -> Unit
) {
    val labels = when (entry.entryType) {
        "EEM" -> listOf("Apariencia y conducta", "Afecto y lenguaje", "Pensamiento y percepción", "Cognición, insight y juicio")
        "PLAN" -> listOf("Enfoque y objetivos", "Intervenciones técnicas", "Indicadores de logro", "Tareas entre sesiones")
        else -> listOf("Subjetivo (S)", "Objetivo (O)", "Evaluación (A)", "Plan (P)")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCard)
            .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${entry.entryType} · ${entry.title}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(dateText, color = TextTertiary, fontSize = 11.sp)
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar", tint = TextTertiary, modifier = Modifier.size(16.dp))
            }
        }
        listOf(entry.subjective, entry.objective, entry.assessment, entry.plan)
            .zip(labels)
            .filter { (value, _) -> value.isNotBlank() }
            .forEach { (value, label) ->
                Column {
                    Text(label, color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text(value, color = Color(0xFFE5E5E5), fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
    }
}

@Composable
private fun PatientEditorDialog(
    initial: PatientRecord?,
    onDismiss: () -> Unit,
    onSave: (PatientRecord) -> Unit
) {
    var fullName by remember { mutableStateOf(initial?.fullName ?: "") }
    var documentId by remember { mutableStateOf(initial?.documentId ?: "") }
    var ageText by remember { mutableStateOf(initial?.age?.takeIf { it > 0 }?.toString() ?: "") }
    var sex by remember { mutableStateOf(initial?.sex ?: "") }
    var reason by remember { mutableStateOf(initial?.reasonForConsultation ?: "") }
    var history by remember { mutableStateOf(initial?.clinicalHistory ?: "") }
    var hypothesis by remember { mutableStateOf(initial?.diagnosticHypothesis ?: "") }
    var emergency by remember { mutableStateOf(initial?.emergencyContact ?: "") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedBorderColor = Color.White,
        unfocusedBorderColor = BorderColor,
        focusedLabelColor = Color.White,
        unfocusedLabelColor = TextSecondary,
        cursorColor = Color.White
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCard,
        shape = RoundedCornerShape(18.dp),
        title = {
            Text(
                text = if (initial == null) "Nuevo paciente" else "Editar ficha clínica",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            val edLang = com.example.ui.i18n.LocalNexusStrings.current.langCode
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text(com.example.ui.i18n.tr(edLang, "Nombre completo *", "Full name *", "Vollständiger Name *", "Nom complet *", "Nome completo *", "Nome completo *")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = documentId, onValueChange = { documentId = it }, label = { Text(com.example.ui.i18n.tr(edLang, "Documento / Cédula", "ID / Document", "Ausweis / ID", "Pièce d'identité", "Documento / CPF", "Documento / ID")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { ageText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(com.example.ui.i18n.tr(edLang, "Edad", "Age", "Alter", "Âge", "Idade", "Età")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(value = sex, onValueChange = { sex = it }, label = { Text(com.example.ui.i18n.tr(edLang, "Sexo", "Sex", "Geschlecht", "Sexe", "Sexo", "Sesso")) }, singleLine = true, colors = fieldColors, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text(com.example.ui.i18n.tr(edLang, "Motivo de consulta", "Presenting complaint", "Beratungsanlass", "Motif de consultation", "Queixa principal", "Motivo visita")) }, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = hypothesis, onValueChange = { hypothesis = it }, label = { Text(com.example.ui.i18n.tr(edLang, "Impresión diagnóstica (DSM-5-TR / CIE-11)", "Diagnostic impression (DSM-5-TR / ICD-11)", "Diagnoseverdacht (DSM-5-TR / ICD-11)", "Impression diagnostique (DSM-5-TR / CIM-11)", "Impressão diagnóstica (DSM-5-TR / CID-11)", "Impressione diagnostica (DSM-5-TR / ICD-11)")) }, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = history, onValueChange = { history = it }, label = { Text(com.example.ui.i18n.tr(edLang, "Antecedentes relevantes", "Relevant history", "Relevante Vorgeschichte", "Antécédents pertinents", "Antecedentes relevantes", "Anamnesi rilevante")) }, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = emergency, onValueChange = { emergency = it }, label = { Text(com.example.ui.i18n.tr(edLang, "Contacto de emergencia", "Emergency contact", "Notfallkontakt", "Contact d'urgence", "Contato de emergência", "Contatto di emergenza")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (fullName.isNotBlank()) {
                        onSave(
                            PatientRecord(
                                id = initial?.id ?: 0,
                                fullName = fullName.trim(),
                                documentId = documentId.trim(),
                                age = ageText.toIntOrNull() ?: 0,
                                sex = sex.trim(),
                                reasonForConsultation = reason.trim(),
                                clinicalHistory = history.trim(),
                                diagnosticHypothesis = hypothesis.trim(),
                                emergencyContact = emergency.trim(),
                                createdAt = initial?.createdAt ?: System.currentTimeMillis(),
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                },
                enabled = fullName.isNotBlank(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
            ) {
                Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), color = TextSecondary) }
        }
    )
}

@Composable
private fun SessionEntryDialog(
    entryType: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    val defaultTitle = when (entryType) {
        "EEM" -> "Examen del Estado Mental"
        "PLAN" -> "Plan Terapéutico"
        else -> "Sesión de seguimiento"
    }
    val labels = when (entryType) {
        "EEM" -> listOf("Apariencia y conducta", "Afecto y lenguaje", "Pensamiento y percepción", "Cognición, insight y juicio")
        "PLAN" -> listOf("Enfoque y objetivos terapéuticos", "Técnicas e intervenciones", "Criterios de progreso", "Tareas entre sesiones")
        else -> listOf("Subjetivo (relato del paciente)", "Objetivo (observación clínica)", "Evaluación / Análisis", "Plan e indicaciones")
    }

    var title by remember { mutableStateOf(defaultTitle) }
    var f1 by remember { mutableStateOf("") }
    var f2 by remember { mutableStateOf("") }
    var f3 by remember { mutableStateOf("") }
    var f4 by remember { mutableStateOf("") }
    var isGeneratingSoap by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedBorderColor = Color.White,
        unfocusedBorderColor = BorderColor,
        focusedLabelColor = Color.White,
        unfocusedLabelColor = TextSecondary,
        cursorColor = Color.White
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCard,
        shape = RoundedCornerShape(18.dp),
        title = { Text(defaultTitle, color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Título") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = f1, onValueChange = { f1 = it }, label = { Text(labels[0]) }, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                if (entryType == "SOAP") {
                    OutlinedButton(
                        onClick = {
                            if (f1.isBlank()) {
                                Toast.makeText(context, "Escribe un resumen breve en Subjetivo primero", Toast.LENGTH_SHORT).show()
                                return@OutlinedButton
                            }
                            isGeneratingSoap = true
                            scope.launch {
                                val generated = generateSoapDraftWithAi(context, f1)
                                isGeneratingSoap = false
                                if (generated != null) {
                                    f1 = generated.first.ifBlank { f1 }
                                    f2 = generated.second
                                    f3 = generated.third
                                    f4 = generated.fourth
                                } else {
                                    Toast.makeText(context, "No se pudo conectar con la IA", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        enabled = !isGeneratingSoap,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderColor),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Text(
                            text = if (isGeneratingSoap) "Generando borrador SOAP..." else "Autocompletar SOAP con IA",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                OutlinedTextField(value = f2, onValueChange = { f2 = it }, label = { Text(labels[1]) }, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = f3, onValueChange = { f3 = it }, label = { Text(labels[2]) }, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = f4, onValueChange = { f4 = it }, label = { Text(labels[3]) }, colors = fieldColors, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title.trim().ifBlank { defaultTitle }, f1.trim(), f2.trim(), f3.trim(), f4.trim()) },
                enabled = listOf(f1, f2, f3, f4).any { it.isNotBlank() },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
            ) {
                Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), color = TextSecondary) }
        }
    )
}

private suspend fun exportPatientRecordPdf(
    context: Context,
    patient: PatientRecord,
    entries: List<ClinicalSessionEntry>,
    tests: List<TestResult>,
    testViewModel: TestViewModel
) {
    try {
        val pdfFile = withContext(Dispatchers.IO) {
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            var page = doc.startPage(pageInfo)
            var canvas = page.canvas

            val titlePaint = Paint().apply {
                color = android.graphics.Color.BLACK
                textSize = 16f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val sectionPaint = Paint().apply {
                color = android.graphics.Color.BLACK
                textSize = 12f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyPaint = Paint().apply {
                color = android.graphics.Color.DKGRAY
                textSize = 10f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }

            var y = 48f
            val margin = 42f
            val maxWidth = 510f

            fun ensureSpace(needed: Float) {
                if (y + needed > 800f) {
                    doc.finishPage(page)
                    page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, doc.pages.size + 1).create())
                    canvas = page.canvas
                    y = 48f
                }
            }

            fun drawWrapped(text: String, paint: Paint, lineHeight: Float = 15f) {
                text.split("\n").forEach { paragraph ->
                    var current = ""
                    paragraph.split(" ").forEach { word ->
                        val candidate = if (current.isEmpty()) word else "$current $word"
                        if (paint.measureText(candidate) > maxWidth) {
                            ensureSpace(lineHeight)
                            canvas.drawText(current, margin, y, paint)
                            y += lineHeight
                            current = word
                        } else {
                            current = candidate
                        }
                    }
                    if (current.isNotEmpty()) {
                        ensureSpace(lineHeight)
                        canvas.drawText(current, margin, y, paint)
                        y += lineHeight
                    }
                }
            }

            val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
            val clinicianName = "${prefs.getString("user_name", "") ?: ""} ${prefs.getString("user_surname", "") ?: ""}".trim()
            val clinicianLicense = prefs.getString("user_id", "")?.trim().orEmpty()
            val dateFmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            val folioCode = "NXS-${patient.id}-${System.currentTimeMillis().toString().takeLast(5)}"

            val headerLinePaint = Paint().apply {
                color = android.graphics.Color.BLACK
                strokeWidth = 1.5f
            }
            val subHeaderPaint = Paint().apply {
                color = android.graphics.Color.rgb(90, 90, 90)
                textSize = 9f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }

            canvas.drawText("INFORME CLÍNICO PSICOLÓGICO Y ANÁLISIS DE EVOLUCIÓN", margin, y, titlePaint)
            y += 14f
            canvas.drawText("DOCUMENTO CONFIDENCIAL · PROTEGIDO POR SECRETO PROFESIONAL", margin, y, subHeaderPaint)
            y += 10f
            canvas.drawLine(margin, y, margin + maxWidth, y, headerLinePaint)
            y += 16f
            drawWrapped("Folio de registro: $folioCode   |   Fecha de emisión: ${dateFmt.format(Date())}", bodyPaint)
            if (clinicianName.isNotBlank()) {
                val licText = if (clinicianLicense.isNotBlank()) " · Registro/Cédula: $clinicianLicense" else ""
                drawWrapped("Profesional tratante: $clinicianName$licText", bodyPaint)
            }
            y += 12f

            canvas.drawText("I. IDENTIFICACIÓN DEL PACIENTE Y MOTIVO DE CONSULTA", margin, y, sectionPaint)
            y += 16f
            drawWrapped("Paciente: ${patient.fullName}", bodyPaint)
            if (patient.documentId.isNotBlank()) drawWrapped("Documento de identidad: ${patient.documentId}", bodyPaint)
            if (patient.age > 0 || patient.sex.isNotBlank()) drawWrapped("Edad / Sexo: ${patient.age} años · ${patient.sex}", bodyPaint)
            if (patient.reasonForConsultation.isNotBlank()) drawWrapped("Motivo de consulta: ${patient.reasonForConsultation}", bodyPaint)
            if (patient.emergencyContact.isNotBlank()) drawWrapped("Contacto de referencia / emergencia: ${patient.emergencyContact}", bodyPaint)
            y += 12f

            ensureSpace(40f)
            canvas.drawText("II. IMPRESIÓN DIAGNÓSTICA PROVISIONAL (DSM-5-TR / CIE-11) Y ANTECEDENTES", margin, y, sectionPaint)
            y += 16f
            drawWrapped(
                "Hipótesis / Impresión clínica: " + patient.diagnosticHypothesis.ifBlank { "En proceso de evaluación clínica." },
                bodyPaint
            )
            if (patient.clinicalHistory.isNotBlank()) {
                drawWrapped("Antecedentes clínicos y psicosociales relevantes: ${patient.clinicalHistory}", bodyPaint)
            }
            y += 12f

            val orderedTestsPdf = tests.sortedBy { it.timestamp }
            ensureSpace(50f)
            canvas.drawText("III. ANÁLISIS LONGITUDINAL DE EVOLUCIÓN CLÍNICA", margin, y, sectionPaint)
            y += 16f
            if (orderedTestsPdf.isNotEmpty()) {
                val basePct = testViewModel.getScorePercent(orderedTestsPdf.first())
                val lastPct = testViewModel.getScorePercent(orderedTestsPdf.last())
                val delta = lastPct - basePct
                val spanDays = ((orderedTestsPdf.last().timestamp - orderedTestsPdf.first().timestamp) / (24L * 60L * 60L * 1000L)).toInt().coerceAtLeast(0)
                val trend = when {
                    orderedTestsPdf.size < 2 -> "Evaluación inicial (línea base). Se recomienda seguimiento periódico para valorar respuesta terapéutica."
                    delta <= -10 -> "Trayectoria favorable: reducción sintomática observada de ${-delta}% entre la línea base ($basePct%) y la medición más reciente ($lastPct%)."
                    delta >= 10 -> "Alerta de evolución: incremento sintomático de +$delta% respecto a la línea base ($basePct% → $lastPct%). Se sugiere revisar factores precipitantes y plan terapéutico."
                    else -> "Trayectoria estable: variación acotada (${if (delta >= 0) "+$delta" else "$delta"}%) durante $spanDays días de seguimiento."
                }
                drawWrapped("Periodo de seguimiento documentado: $spanDays días · Evaluaciones psicométricas: ${orderedTestsPdf.size} · Registros clínicos: ${entries.size}", bodyPaint)
                drawWrapped("Interpretación longitudinal: $trend", bodyPaint)
            } else {
                drawWrapped("Sesiones y registros documentados: ${entries.size}. Aún no se han vinculado evaluaciones psicométricas seriadas.", bodyPaint)
            }
            y += 12f

            if (orderedTestsPdf.isNotEmpty()) {
                ensureSpace(30f)
                canvas.drawText("IV. RESULTADOS PSICOMÉTRICOS APLICADOS", margin, y, sectionPaint)
                y += 16f
                orderedTestsPdf.takeLast(10).forEach { t ->
                    drawWrapped("• ${t.testName} (${t.formattedDate}) — Índice cuantitativo: ${testViewModel.getScorePercent(t)}%", bodyPaint)
                    t.aiAnalysis?.diagnosisWarning?.let { drawWrapped("  Indicador de atención clínica: $it", bodyPaint) }
                }
                y += 12f
            }

            if (entries.isNotEmpty()) {
                ensureSpace(30f)
                canvas.drawText("V. REGISTRO CRONOLÓGICO DE SESIONES (SOAP / EEM / PLAN)", margin, y, sectionPaint)
                y += 16f
                entries.take(12).forEach { e ->
                    drawWrapped("${e.entryType} · ${e.title} (${dateFmt.format(Date(e.timestamp))})", sectionPaint, 16f)
                    if (e.subjective.isNotBlank()) drawWrapped("  S / Apariencia y conducta: ${e.subjective}", bodyPaint)
                    if (e.objective.isNotBlank()) drawWrapped("  O / Afecto y observación: ${e.objective}", bodyPaint)
                    if (e.assessment.isNotBlank()) drawWrapped("  A / Evaluación clínica: ${e.assessment}", bodyPaint)
                    if (e.plan.isNotBlank()) drawWrapped("  P / Plan e indicaciones: ${e.plan}", bodyPaint)
                    y += 8f
                }
            }

            ensureSpace(70f)
            y += 8f
            canvas.drawText("VI. CONSIDERACIONES ÉTICAS Y ALCANCE DEL INFORME", margin, y, sectionPaint)
            y += 15f
            drawWrapped(
                "El presente informe responde a los principios de confidencialidad, rigor clínico y consentimiento informado. Las impresiones diagnósticas tienen carácter provisional y deben interpretarse dentro del proceso terapéutico integral conforme a los criterios vigentes del DSM-5-TR y CIE-11.",
                bodyPaint
            )

            val proName = clinicianName.ifBlank { "Psicólogo/a tratante" }
            ensureSpace(75f)
            y += 26f
            canvas.drawLine(margin, y, margin + 220f, y, bodyPaint)
            y += 14f
            canvas.drawText("Profesional: $proName", margin, y, sectionPaint)
            y += 14f
            if (clinicianLicense.isNotBlank()) {
                canvas.drawText("Cédula / Registro Profesional: $clinicianLicense", margin, y, bodyPaint)
                y += 14f
            }
            canvas.drawText("Documento clínico confidencial · Folio $folioCode", margin, y, subHeaderPaint)

            doc.finishPage(page)
            val safeName = patient.fullName.replace(Regex("[^A-Za-z0-9]"), "_").take(24)
            val outFile = File(context.cacheDir, "Historia_Clinica_${safeName}.pdf")
            FileOutputStream(outFile).use { doc.writeTo(it) }
            doc.close()
            outFile
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Historia Clínica — ${patient.fullName}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Compartir Historia Clínica PDF"))
    } catch (e: Exception) {
        Toast.makeText(context, "Error al generar PDF: ${e.message}", Toast.LENGTH_LONG).show()
    }
}

private data class SoapDraftResult(
    val first: String,
    val second: String,
    val third: String,
    val fourth: String
)

private suspend fun generateSoapDraftWithAi(context: Context, brief: String): SoapDraftResult? =
    withContext(Dispatchers.IO) {
        try {
            val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
            val savedBackend = prefs.getString("backend_url", "")?.trim().orEmpty()
            val baseUrl = (if (savedBackend.isNotBlank()) savedBackend else "https://nexus-backend-b0vm.onrender.com").trimEnd('/')
            val userId = prefs.getString("user_id", "")?.trim().orEmpty().ifBlank { "nexus_pro_user" }

            val prompt = """
                Redacta una nota clínica SOAP breve, profesional y en español (terminología DSM-5-TR / CIE-11) a partir de este resumen de sesión:
                "$brief"
                Responde EXCLUSIVAMENTE en formato JSON válido con exactamente estas 4 claves:
                {"S":"...","O":"...","A":"...","P":"..."}
            """.trimIndent()

            val body = org.json.JSONObject().apply {
                put("userId", userId)
                put("isPremium", com.example.billing.SubscriptionManager(context).isPremium.value)
                put("systemPrompt", "Eres un asistente de documentación clínica psicológica. Responde solo JSON puro.")
                put("messages", org.json.JSONArray().put(org.json.JSONObject().apply {
                    put("role", "user")
                    put("content", prompt)
                }))
            }

            val client = okhttp3.OkHttpClient.Builder()
                .connectTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .build()

            val req = okhttp3.Request.Builder()
                .url("$baseUrl/api/ai/chat")
                .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val raw = resp.body?.string().orEmpty()
                val reply = org.json.JSONObject(raw).optString("reply", "")
                val startIdx = reply.indexOf('{')
                val endIdx = reply.lastIndexOf('}')
                if (startIdx == -1 || endIdx <= startIdx) return@withContext null
                val json = org.json.JSONObject(reply.substring(startIdx, endIdx + 1))
                SoapDraftResult(
                    first = json.optString("S", brief),
                    second = json.optString("O", ""),
                    third = json.optString("A", ""),
                    fourth = json.optString("P", "")
                )
            }
        } catch (_: Exception) {
            null
        }
    }

private suspend fun generateClinicalEvolutionSynthesisWithAi(
    context: Context,
    patient: PatientRecord,
    entries: List<ClinicalSessionEntry>,
    tests: List<TestResult>,
    testViewModel: TestViewModel
): String? = withContext(Dispatchers.IO) {
    try {
        val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
        val savedBackend = prefs.getString("backend_url", "")?.trim().orEmpty()
        val baseUrl = (if (savedBackend.isNotBlank()) savedBackend else "https://nexus-backend-b0vm.onrender.com").trimEnd('/')
        val userId = prefs.getString("user_id", "")?.trim().orEmpty().ifBlank { "nexus_pro_user" }

        val testsSummary = tests.takeLast(6).joinToString("\n") { t ->
            "- ${t.testName} (${t.formattedDate}): ${testViewModel.getScorePercent(t)}%"
        }
        val notesSummary = entries.take(5).joinToString("\n") { e ->
            "- [${e.entryType}] ${e.title}: ${e.assessment.ifBlank { e.subjective }.take(180)}"
        }

        val prompt = """
            Redacta una síntesis clínica de evolución breve, rigurosa y ética (máximo 180 palabras, en español) siguiendo estándares APA y DSM-5-TR / CIE-11.
            Reglas éticas estrictas:
            - No emitas diagnósticos definitivos; formula impresiones clínicas provisionales.
            - Destaca tendencia evolutiva, factores protectores, adherencia y recomendaciones terapéuticas prudentes.
            Datos anónimos del caso:
            - Motivo de consulta: ${patient.reasonForConsultation.ifBlank { "No especificado" }}
            - Impresión provisional: ${patient.diagnosticHypothesis.ifBlank { "En evaluación" }}
            - Evaluaciones seriadas:
            $testsSummary
            - Notas recientes:
            ${notesSummary.ifBlank { "Sin notas SOAP previas" }}
        """.trimIndent()

        val body = org.json.JSONObject().apply {
            put("userId", userId)
            put("isPremium", com.example.billing.SubscriptionManager(context).isPremium.value)
            put("systemPrompt", "Eres un supervisor clínico de psicología basado en evidencia (DSM-5-TR / CIE-11). Responde de forma sobria, ética y estructurada en 3 párrafos cortos sin markdown excesivo.")
            put("messages", org.json.JSONArray().put(org.json.JSONObject().apply {
                put("role", "user")
                put("content", prompt)
            }))
        }

        val client = okhttp3.OkHttpClient.Builder()
            .connectTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(35, java.util.concurrent.TimeUnit.SECONDS)
            .build()

        val req = okhttp3.Request.Builder()
            .url("$baseUrl/api/ai/chat")
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext null
            val raw = resp.body?.string().orEmpty()
            org.json.JSONObject(raw).optString("reply", "").trim().ifBlank { null }
        }
    } catch (_: Exception) {
        null
    }
}
