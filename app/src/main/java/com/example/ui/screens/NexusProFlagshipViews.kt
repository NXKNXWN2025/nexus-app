package com.example.ui.screens

import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal suspend fun callNexusBackendPrompt(prompt: String, isPro: Boolean): String = withContext(Dispatchers.IO) {
    runCatching {
        val conn = (URL("https://nexus-backend-b0vm.onrender.com/api/ai/chat").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
            doOutput = true
            connectTimeout = 20000
            readTimeout = 45000
        }
        val body = JSONObject().apply {
            put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
            put("isProfessional", isPro)
            put("language", "es")
        }.toString()
        conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val raw = stream?.bufferedReader()?.readText().orEmpty()
        JSONObject(raw).optString("reply", "").ifBlank { "No se recibió respuesta del servidor." }
    }.getOrElse { "Error de conexión. Intenta nuevamente." }
}

internal fun shareNexusTextAsPdf(context: android.content.Context, heading: String, content: String, filePrefix: String) {
    runCatching {
        val clean = content.replace("**", "").replace("### ", "").replace("## ", "").replace("# ", "")
        val doc = android.graphics.pdf.PdfDocument()
        val headPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.BLACK
            textSize = 15f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val textPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.DKGRAY
            textSize = 11f
            isAntiAlias = true
        }
        var pageIndex = 1
        var page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, pageIndex).create())
        var canvas = page.canvas
        canvas.drawText(heading, 40f, 48f, headPaint)
        var y = 78f
        for (paragraph in clean.split("\n")) {
            var line = ""
            for (word in paragraph.split(" ")) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (textPaint.measureText(candidate) > 515f) {
                    if (y > 790f) {
                        doc.finishPage(page)
                        pageIndex += 1
                        page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, pageIndex).create())
                        canvas = page.canvas
                        y = 48f
                    }
                    canvas.drawText(line, 40f, y, textPaint)
                    y += 16f
                    line = word
                } else {
                    line = candidate
                }
            }
            if (line.isNotEmpty()) {
                if (y > 790f) {
                    doc.finishPage(page)
                    pageIndex += 1
                    page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, pageIndex).create())
                    canvas = page.canvas
                    y = 48f
                }
                canvas.drawText(line, 40f, y, textPaint)
            }
            y += 18f
        }
        doc.finishPage(page)
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val pdfFile = File(outDir, "${filePrefix}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(pdfFile).use { doc.writeTo(it) }
        doc.close()
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Exportar PDF"))
    }.onFailure {
        Toast.makeText(context, "No se pudo crear el archivo PDF.", Toast.LENGTH_SHORT).show()
    }
}

@Composable
internal fun rememberLiveSpeechBridge(onPartial: (String) -> Unit, onFinal: (String) -> Unit): Pair<Boolean, () -> Unit> {
    val context = LocalContext.current
    var listening by remember { mutableStateOf(false) }
    val recognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) SpeechRecognizer.createSpeechRecognizer(context) else null
    }

    DisposableEffect(recognizer) {
        onDispose {
            runCatching { recognizer?.destroy() }
        }
    }

    val toggle = {
        if (listening) {
            runCatching { recognizer?.stopListening() }
            listening = false
        } else {
            val micOk = ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!micOk) {
                Toast.makeText(context, "Activa el permiso de micrófono para transcribir en vivo.", Toast.LENGTH_SHORT).show()
            } else if (recognizer == null) {
                Toast.makeText(context, "Dictado en vivo no disponible en este dispositivo.", Toast.LENGTH_SHORT).show()
            } else {
                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) { listening = true }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() { listening = false }
                    override fun onError(error: Int) { listening = false }
                    override fun onResults(results: Bundle?) {
                        listening = false
                        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        if (text.isNotBlank()) onFinal(text)
                    }
                    override fun onPartialResults(partialResults: Bundle?) {
                        val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        if (text.isNotBlank()) onPartial(text)
                    }
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                }
                recognizer.startListening(intent)
                listening = true
            }
        }
    }
    return listening to toggle
}

private fun saveUnifiedCaseRecord(context: android.content.Context, patient: String, tag: String, body: String) {
    val sp = context.getSharedPreferences("nexus_unified_cases", android.content.Context.MODE_PRIVATE)
    val arr = runCatching { JSONArray(sp.getString("records", "[]")) }.getOrElse { JSONArray() }
    val entry = JSONObject().apply {
        put("patient", patient.ifBlank { "Paciente" })
        put("tag", tag)
        put("body", body)
        put("date", SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date()))
    }
    val next = JSONArray().put(entry)
    for (i in 0 until arr.length()) next.put(arr.get(i))
    sp.edit().putString("records", next.toString()).apply()
}

@Composable
fun LiveConsultaSoapScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var patient by remember { mutableStateOf("") }
    var livePartial by remember { mutableStateOf("") }
    var transcript by remember { mutableStateOf("") }
    var generatedDoc by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    val (isListening, toggleMic) = rememberLiveSpeechBridge(
        onPartial = { livePartial = it },
        onFinal = { finalText ->
            livePartial = ""
            transcript = if (transcript.isBlank()) finalText else "$transcript\n$finalText"
        }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPrimary)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
            }
            Text("Consulta en Vivo → SOAP + 5Ps", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }

        OutlinedTextField(
            value = patient,
            onValueChange = { patient = it },
            placeholder = { Text("Nombre o código del paciente", color = TextTertiary) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = toggleMic,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isListening) Color(0xFFD93025) else Color.White,
                contentColor = if (isListening) Color.White else Color.Black
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(if (isListening) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (isListening) "Detener transcripción en vivo" else "Iniciar transcripción automática", fontWeight = FontWeight.Bold)
        }

        if (livePartial.isNotBlank()) {
            Text(
                text = livePartial,
                color = Color.White,
                fontSize = 13.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF18181D))
                    .padding(12.dp)
            )
        }

        OutlinedTextField(
            value = transcript,
            onValueChange = { transcript = it },
            placeholder = { Text("La transcripción automática aparecerá aquí...", color = TextTertiary) },
            minLines = 5,
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                val input = listOf(transcript, livePartial).filter { it.isNotBlank() }.joinToString("\n").trim()
                if (input.isEmpty()) return@Button
                loading = true
                scope.launch {
                    val prompt = "Genera documentación clínica profesional completa para ${patient.ifBlank { "Paciente" }}: 1) Nota SOAP, 2) Hipótesis DSM-5-TR/CIE-11 y diferenciales, 3) Formulación 5Ps, 4) Plan de próxima sesión.\n\nTranscripción:\n$input"
                    generatedDoc = callNexusBackendPrompt(prompt, isPro = true)
                    loading = false
                }
            },
            enabled = !loading && (transcript.isNotBlank() || livePartial.isNotBlank()),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (loading) "Generando Nota SOAP + 5Ps..." else "Generar Nota SOAP + 5Ps + Plan", fontWeight = FontWeight.Bold)
        }

        if (generatedDoc.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(generatedDoc, color = Color.White.copy(alpha = 0.92f), fontSize = 13.5.sp, lineHeight = 20.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            saveUnifiedCaseRecord(context, patient.ifBlank { "Paciente" }, "SOAP + 5Ps", generatedDoc)
                            Toast.makeText(context, "Guardado en expediente clínico.", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        modifier = Modifier.weight(1f)
                    ) { Text("Guardar en expediente", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = { shareNexusTextAsPdf(context, "Nota Clínica SOAP — ${patient.ifBlank { "Paciente" }}", generatedDoc, "Nexus_SOAP") },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF222226), contentColor = Color.White)
                    ) { Text("PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
fun UnifiedPatientCasesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val sp = remember { context.getSharedPreferences("nexus_unified_cases", android.content.Context.MODE_PRIVATE) }
    var recordsVersion by remember { mutableIntStateOf(0) }
    var patientInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var filterPatient by remember { mutableStateOf("Todos") }

    val allRecords = remember(recordsVersion) {
        val arr = runCatching { JSONArray(sp.getString("records", "[]")) }.getOrElse { JSONArray() }
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
    }
    val patients = remember(allRecords) { listOf("Todos") + allRecords.map { it.optString("patient", "Paciente") }.distinct().sorted() }
    val shown = remember(allRecords, filterPatient) {
        if (filterPatient == "Todos") allRecords else allRecords.filter { it.optString("patient") == filterPatient }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPrimary)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
            }
            Text("Expedientes Unificados", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            patients.take(5).forEach { name ->
                val sel = filterPatient == name
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) Color.White else SurfaceCard)
                        .clickable { filterPatient = name }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(name, color = if (sel) Color.Black else Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        OutlinedTextField(
            value = patientInput,
            onValueChange = { patientInput = it },
            placeholder = { Text("Paciente / Caso", color = TextTertiary) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = noteInput,
            onValueChange = { noteInput = it },
            placeholder = { Text("Nota de evolución o hallazgo...", color = TextTertiary) },
            minLines = 3,
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    if (patientInput.isBlank() || noteInput.isBlank()) return@Button
                    saveUnifiedCaseRecord(context, patientInput.trim(), "Evolución", noteInput.trim())
                    filterPatient = patientInput.trim()
                    noteInput = ""
                    recordsVersion += 1
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                modifier = Modifier.weight(1f)
            ) { Text("Guardar en expediente", fontWeight = FontWeight.Bold) }
            if (filterPatient != "Todos" && shown.isNotEmpty()) {
                Button(
                    onClick = {
                        val merged = shown.joinToString("\n\n") { "[${it.optString("date")} · ${it.optString("tag")}]\n${it.optString("body")}" }
                        shareNexusTextAsPdf(context, "Informe Clínico — $filterPatient", merged, "Expediente_$filterPatient")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF222226), contentColor = Color.White)
                ) { Text("Informe PDF", fontWeight = FontWeight.Bold) }
            }
        }

        shown.forEach { rec ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("${rec.optString("patient")} · ${rec.optString("tag")} · ${rec.optString("date")}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(rec.optString("body"), color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun CaseExamBankScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var level by remember { mutableStateOf("Clínico") }
    var topic by remember { mutableStateOf("Ansiedad y depresión") }
    var promptCase by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPrimary)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
            }
            Text("Ponme a prueba · Casos", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Estudiante", "Clínico", "Experto").forEach { item ->
                val sel = level == item
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) Color.White else SurfaceCard)
                        .clickable { level = item }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(item, color = if (sel) Color.Black else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        OutlinedTextField(
            value = topic,
            onValueChange = { topic = it },
            placeholder = { Text("Tema del caso (TOC, TLP, pareja, forense...)", color = TextTertiary) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                loading = true
                feedback = ""
                scope.launch {
                    promptCase = callNexusBackendPrompt(
                        "Crea un caso psicológico práctico nivel $level sobre $topic con motivo de consulta, historia y signos clave. Pide diagnóstico diferencial DSM-5-TR/CIE-11, formulación 5Ps y plan de intervención sin dar aún la solución.",
                        isPro = true
                    )
                    loading = false
                }
            },
            enabled = !loading,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Generar caso ($level)", fontWeight = FontWeight.Bold) }

        if (promptCase.isNotBlank()) {
            Text(
                text = promptCase,
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 13.5.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceCard)
                    .padding(14.dp)
            )
            OutlinedTextField(
                value = answer,
                onValueChange = { answer = it },
                placeholder = { Text("Escribe tu diagnóstico, 5Ps y plan de intervención...", color = TextTertiary) },
                minLines = 4,
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    if (answer.isBlank()) return@Button
                    loading = true
                    scope.launch {
                        feedback = callNexusBackendPrompt(
                            "Evalúa esta respuesta nivel $level con nota del 1 al 10, rúbrica (diagnóstico diferencial, 5Ps, plan) y correcciones concretas.\n\nCASO:\n$promptCase\n\nRESPUESTA:\n$answer",
                            isPro = true
                        )
                        loading = false
                    }
                },
                enabled = !loading && answer.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Evaluar con rúbrica (1–10)", fontWeight = FontWeight.Bold) }
        }

        if (feedback.isNotBlank()) {
            Text(
                text = feedback,
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 13.5.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceCard)
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                    .padding(14.dp)
            )
        }
    }
}

@Composable
fun PatientSheetsGeneratorScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var patient by remember { mutableStateOf("") }
    var therapist by remember { mutableStateOf("") }
    var selectedIdx by remember { mutableIntStateOf(0) }

    val titles = listOf("Consentimiento", "Autorregistro TCC", "Plan de Crisis", "Higiene Sueño", "Límites Sanos")
    val p = patient.ifBlank { "Paciente" }
    val t = therapist.ifBlank { "Psicólogo/a Clínico" }
    val sheetText = when (selectedIdx) {
        0 -> "CONSENTIMIENTO INFORMADO\nPaciente: $p\nProfesional: $t\n\n1. Objetivo: evaluación e intervención psicológica basada en evidencia.\n2. Confidencialidad estricta salvo riesgo vital inminente o mandato legal.\n3. Participación voluntaria.\n\nFirma paciente: _____________\nFirma profesional: ___________"
        1 -> "AUTORREGISTRO TCC — $p\n1. Situación exacta:\n2. Emoción (0–10):\n3. Pensamiento automático:\n4. Evidencia a favor y en contra:\n5. Pensamiento alternativo equilibrado:\n6. Emoción final (0–10):"
        2 -> "PLAN DE SEGURIDAD — $p ($t)\n1. Señales tempranas de alerta:\n2. Acciones de regulación inmediata (5 min):\n3. Contactos de confianza:\n4. Servicios de urgencia locales:"
        3 -> "GUÍA DE HIGIENE DEL SUEÑO — $p\n- Despertar siempre a la misma hora.\n- Sin cafeína 6h antes ni pantallas 60 min antes.\n- Usar la cama solo para dormir.\n- Registrar descanso (1–10) durante 7 días."
        else -> "EJERCICIO DE LÍMITES SANOS — $p\nFórmula asertiva:\n1. Hecho concreto: Cuando ocurre...\n2. Impacto personal: Me siento / necesito...\n3. Límite claro: A partir de ahora voy a..."
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPrimary)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
            }
            Text("Consentimiento y Fichas", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            titles.forEachIndexed { idx, label ->
                val sel = selectedIdx == idx
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) Color.White else SurfaceCard)
                        .clickable { selectedIdx = idx }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(label, color = if (sel) Color.Black else Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        OutlinedTextField(
            value = patient,
            onValueChange = { patient = it },
            placeholder = { Text("Nombre del paciente", color = TextTertiary) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = therapist,
            onValueChange = { therapist = it },
            placeholder = { Text("Tu nombre (psicólogo/a)", color = TextTertiary) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = sheetText,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 13.sp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceCard)
                .padding(14.dp)
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    clipboard.setText(AnnotatedString(sheetText))
                    Toast.makeText(context, "Copiado listo para WhatsApp.", Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                modifier = Modifier.weight(1f)
            ) { Text("Copiar para WhatsApp", fontWeight = FontWeight.Bold) }
            Button(
                onClick = { shareNexusTextAsPdf(context, titles[selectedIdx], sheetText, "Nexus_Ficha") },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF222226), contentColor = Color.White)
            ) { Text("PDF", fontWeight = FontWeight.Bold) }
        }
    }
}
