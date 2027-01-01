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
import androidx.compose.foundation.rememberScrollState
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
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun ClinicalExtraHeader(title: String, subtitle: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
        }
        Spacer(Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = TextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
fun InformedConsentPdfView(onBack: () -> Unit) {
    val context = LocalContext.current
    var patientName by remember { mutableStateOf("") }
    var patientDoc by remember { mutableStateOf("") }
    var modality by remember { mutableStateOf("Presencial") }
    var feeText by remember { mutableStateOf("$30 USD por sesión (50 min)") }
    var cancelPolicy by remember { mutableStateOf("Aviso mínimo de 24 horas para reprogramar sin cargo.") }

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
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ClinicalExtraHeader(
            title = "Consentimiento Informado PDF",
            subtitle = "Documento ético listo para firmar o enviar por WhatsApp",
            onBack = onBack
        )

        val cLang = com.example.ui.i18n.LocalNexusStrings.current.langCode
        OutlinedTextField(value = patientName, onValueChange = { patientName = it }, label = { Text(com.example.ui.i18n.tr(cLang, "Nombre completo del paciente *", "Patient full name *", "Vollständiger Name *", "Nom complet du patient *", "Nome completo do paciente *", "Nome completo paziente *")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = patientDoc, onValueChange = { patientDoc = it }, label = { Text(com.example.ui.i18n.tr(cLang, "Documento / Cédula", "ID / Document", "Ausweis / ID", "Pièce d'identité", "Documento / CPF", "Documento / ID")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("Presencial", "Online", "Mixta").forEach { opt ->
                val active = modality == opt
                val label = when (opt) {
                    "Presencial" -> com.example.ui.i18n.tr(cLang, "Presencial", "In-person", "Präsenz", "Présentiel", "Presencial", "In presenza")
                    "Mixta" -> com.example.ui.i18n.tr(cLang, "Mixta", "Hybrid", "Hybrid", "Hybride", "Híbrida", "Ibrida")
                    else -> "Online"
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) Color.White else SurfaceCard)
                        .border(1.dp, if (active) Color.White else BorderColor, RoundedCornerShape(10.dp))
                        .clickable { modality = opt }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = if (active) Color.Black else TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        OutlinedTextField(value = feeText, onValueChange = { feeText = it }, label = { Text(com.example.ui.i18n.tr(cLang, "Honorarios y duración", "Fees & duration", "Honorar & Dauer", "Honoraires et durée", "Honorários e duração", "Onorario e durata")) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = cancelPolicy, onValueChange = { cancelPolicy = it }, label = { Text(com.example.ui.i18n.tr(cLang, "Política de cancelación", "Cancellation policy", "Stornierungsrichtlinie", "Politique d'annulation", "Política de cancelamento", "Politica di cancellazione")) }, colors = fieldColors, modifier = Modifier.fillMaxWidth())

        Spacer(Modifier.height(6.dp))

        Button(
            onClick = {
                exportInformedConsentPdf(context, patientName.trim(), patientDoc.trim(), modality, feeText.trim(), cancelPolicy.trim())
            },
            enabled = patientName.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
        ) {
            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(com.example.ui.i18n.tr(cLang, "Generar y compartir Consentimiento PDF", "Generate & share Consent PDF", "Einwilligung als PDF teilen", "Générer et partager le PDF", "Gerar e compartilhar PDF", "Genera e condividi PDF"), fontWeight = FontWeight.Bold)
        }
    }
}

private fun exportInformedConsentPdf(
    context: Context,
    patientName: String,
    patientDoc: String,
    modality: String,
    feeText: String,
    cancelPolicy: String
) {
    try {
        val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
        val proName = "${prefs.getString("user_name", "") ?: ""} ${prefs.getString("user_surname", "") ?: ""}".trim()
            .ifBlank { "Psicólogo/a tratante" }
        val proLic = prefs.getString("user_id", "")?.trim().orEmpty().ifBlank { "N/D" }
        val dateStr = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val canvas = page.canvas

        val titlePaint = Paint().apply {
            color = android.graphics.Color.BLACK
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val secPaint = Paint().apply {
            color = android.graphics.Color.BLACK
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply {
            color = android.graphics.Color.DKGRAY
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        var y = 48f
        val margin = 42f
        val maxW = 510f

        fun drawWrapped(text: String, paint: Paint, lh: Float = 15f) {
            text.split("\n").forEach { para ->
                var cur = ""
                para.split(" ").forEach { w ->
                    val cand = if (cur.isEmpty()) w else "$cur $w"
                    if (paint.measureText(cand) > maxW) {
                        canvas.drawText(cur, margin, y, paint)
                        y += lh
                        cur = w
                    } else {
                        cur = cand
                    }
                }
                if (cur.isNotEmpty()) {
                    canvas.drawText(cur, margin, y, paint)
                    y += lh
                }
            }
        }

        canvas.drawText("CONSENTIMIENTO INFORMADO PARA ATENCIÓN PSICOLÓGICA", margin, y, titlePaint)
        y += 20f
        drawWrapped("Fecha: $dateStr   |   Modalidad: $modality", bodyPaint)
        y += 14f
        drawWrapped(
            "Yo, $patientName (Documento: ${patientDoc.ifBlank { "____________" }}), autorizo voluntariamente el inicio del proceso de evaluación y/o acompañamiento psicológico con el/la profesional $proName (Registro/Cédula: $proLic).",
            bodyPaint
        )
        y += 16f
        canvas.drawText("1. CONFIDENCIALIDAD Y LÍMITES LEGALES", margin, y, secPaint)
        y += 15f
        drawWrapped(
            "Toda información compartida en consulta está protegida por secreto profesional. Este secreto solo podrá levantarse conforme a la ley y la ética clínica ante riesgo inminente para la vida propia o de terceros, vulneración de derechos de menores o mandato judicial.",
            bodyPaint
        )
        y += 14f
        canvas.drawText("2. NATURALEZA DEL PROCESO Y DERECHOS", margin, y, secPaint)
        y += 15f
        drawWrapped(
            "Comprendo los objetivos generales de la evaluación e intervención psicológica, así como mi derecho a formular preguntas, conocer mi evolución o finalizar el proceso en cualquier momento.",
            bodyPaint
        )
        y += 14f
        canvas.drawText("3. HONORARIOS Y POLÍTICA DE CITAS", margin, y, secPaint)
        y += 15f
        drawWrapped("Tarifa acordada: $feeText\nCancelaciones y reprogramaciones: $cancelPolicy", bodyPaint)

        y += 64f
        canvas.drawLine(margin, y, margin + 210f, y, bodyPaint)
        canvas.drawLine(margin + 275f, y, margin + 490f, y, bodyPaint)
        y += 14f
        canvas.drawText("Firma del Paciente: $patientName", margin, y, secPaint)
        canvas.drawText("Profesional: $proName", margin + 275f, y, secPaint)
        y += 14f
        canvas.drawText("Documento: ${patientDoc.ifBlank { "____________" }}", margin, y, bodyPaint)
        canvas.drawText("Registro / Cédula: $proLic", margin + 275f, y, bodyPaint)

        doc.finishPage(page)
        val safeName = patientName.replace(Regex("[^A-Za-z0-9]"), "_").take(20)
        val outFile = File(context.cacheDir, "Consentimiento_Informado_$safeName.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Consentimiento Informado — $patientName")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "Enviar Consentimiento Informado"))
    } catch (e: Exception) {
        Toast.makeText(context, "Error generando PDF: ${e.message}", Toast.LENGTH_LONG).show()
    }
}

@Composable
fun TherapeuticHomeworkView(onBack: () -> Unit) {
    val context = LocalContext.current
    var selectedIdx by remember { mutableIntStateOf(0) }
    var customNote by remember { mutableStateOf("") }

    val templates = listOf(
        "Registro de Pensamientos (ABC)" to "Tarea terapéutica — Registro ABC:\n1. Situación (A): ¿Qué ocurrió y dónde estabas?\n2. Pensamiento automático (B): ¿Qué pasó por tu mente?\n3. Emoción y conducta (C): ¿Qué sentiste (0-10) y qué hiciste?\n4. Pensamiento alternativo más realista.",
        "Activación Conductual Diaria" to "Tarea terapéutica — Activación Conductual:\nElige 1 actividad pequeña de disfrute o logro al día (caminar 15 min, ordenar un espacio, llamar a alguien cercano).\nRegistra tu nivel de energía antes (0-10) y después (0-10).",
        "Protocolo de Higiene del Sueño" to "Tarea terapéutica — Higiene del Sueño:\n• Hora fija para despertar.\n• Evita pantallas y cafeína 90 min antes de dormir.\n• Si no concilias el sueño en 20 min, sal de la cama, haz una actividad tranquila con luz tenue y regresa cuando sientas sueño.",
        "Exposición Gradual (Jerarquía)" to "Tarea terapéutica — Exposición Gradual:\nPractica el paso acordado en sesión sin conductas de evitación.\nAnota tu ansiedad (SUDS 0-10) al inicio, a los 10 min y al finalizar."
    )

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
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ClinicalExtraHeader(
            title = "Tareas Terapéuticas",
            subtitle = "Plantillas basadas en evidencia enviables en 1 toque",
            onBack = onBack
        )

        templates.forEachIndexed { idx, (title, _) ->
            val active = selectedIdx == idx
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) SurfaceElevated else SurfaceCard)
                    .border(1.dp, if (active) Color.White else BorderColor, RoundedCornerShape(12.dp))
                    .clickable { selectedIdx = idx }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Icon(
                    if (active) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (active) Color.White else TextTertiary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceCard)
                .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                .padding(14.dp)
        ) {
            Text(templates[selectedIdx].second, color = Color(0xFFE0E0E0), fontSize = 13.sp, lineHeight = 19.sp)
        }

        OutlinedTextField(
            value = customNote,
            onValueChange = { customNote = it },
            label = { Text("Indicación personalizada adicional (opcional)") },
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                val extra = customNote.trim()
                val text = if (extra.isEmpty()) templates[selectedIdx].second else "${templates[selectedIdx].second}\n\nIndicación personalizada:\n$extra"
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                context.startActivity(Intent.createChooser(sendIntent, "Enviar tarea al paciente"))
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
        ) {
            Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Enviar tarea (WhatsApp / SMS)", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun CrisisProtocolView(onBack: () -> Unit) {
    val steps = listOf(
        "1. Seguridad inmediata y desescalada verbal" to "Tono sereno, frases cortas, validar la angustia sin juzgar y reducir estímulos ambientales.",
        "2. Cribado estructurado de riesgo (C-SSRS)" to "Explorar ideación, intención, plan estructurado, acceso a medios letales y conductas previas.",
        "3. Activar Plan de Seguridad (Stanley-Brown)" to "Revisar señales de alerta, estrategias internas de regulación y restricción de medios de riesgo.",
        "4. Movilizar red de apoyo y contacto de emergencia" to "Acordar con el paciente a quién contactar bajo criterio ético de protección vital.",
        "5. Criterio de derivación médica / urgencias" to "Ante riesgo inminente, coordinar derivación a urgencias psiquiátricas y documentar en expediente."
    )
    var checked by remember { mutableStateOf(List(steps.size) { false }) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPrimary)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ClinicalExtraHeader(
            title = "Protocolo Rápido de Crisis",
            subtitle = "Checklist clínico de 5 pasos ante riesgo agudo",
            onBack = onBack
        )

        steps.forEachIndexed { idx, (title, desc) ->
            val done = checked[idx]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (done) SurfaceElevated else SurfaceCard)
                    .border(1.dp, if (done) Color.White else BorderColor, RoundedCornerShape(12.dp))
                    .clickable {
                        checked = checked.toMutableList().also { it[idx] = !done }
                    }
                    .padding(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    if (done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (done) Color.White else TextTertiary,
                    modifier = Modifier.size(20.dp).padding(top = 2.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Spacer(Modifier.height(3.dp))
                    Text(desc, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                }
            }
        }

        TextButton(
            onClick = { checked = List(steps.size) { false } },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Reiniciar checklist", color = TextSecondary)
        }
    }
}

@Composable
fun ConsultationFeesAndContextView(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("NexusClinicalExtras", Context.MODE_PRIVATE) }

    var patientName by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    var feeAmount by remember { mutableStateOf("") }
    var familyAndProtective by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf(loadConsultationRows(prefs)) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedBorderColor = Color.White,
        unfocusedBorderColor = BorderColor,
        focusedLabelColor = Color.White,
        unfocusedLabelColor = TextSecondary,
        cursorColor = Color.White
    )

    val attendedCount = entries.count { it.attendance == "Asistió" }
    val paidCount = entries.count { it.paid }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPrimary)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ClinicalExtraHeader(
            title = "Control de Consulta y Red",
            subtitle = "Asistencia, honorarios y factores protectores",
            onBack = onBack
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceCard)
                .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Sesiones", color = TextTertiary, fontSize = 11.sp)
                Text("${entries.size}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Asistió", color = TextTertiary, fontSize = 11.sp)
                Text("$attendedCount", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Pagadas", color = TextTertiary, fontSize = 11.sp)
                Text("$paidCount/${entries.size}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        }

        OutlinedTextField(value = patientName, onValueChange = { patientName = it }, label = { Text("Paciente *") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = dateText, onValueChange = { dateText = it }, label = { Text("Fecha / Hora") }, singleLine = true, colors = fieldColors, modifier = Modifier.weight(1f))
            OutlinedTextField(value = feeAmount, onValueChange = { feeAmount = it }, label = { Text("Honorario") }, singleLine = true, colors = fieldColors, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = familyAndProtective, onValueChange = { familyAndProtective = it }, label = { Text("Red familiar / Factores protectores / Detonantes") }, colors = fieldColors, modifier = Modifier.fillMaxWidth())

        Button(
            onClick = {
                val updated = listOf(
                    ConsultationRow(
                        id = System.currentTimeMillis().toString(),
                        patient = patientName.trim(),
                        date = dateText.trim().ifBlank { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date()) },
                        fee = feeAmount.trim().ifBlank { "N/D" },
                        contextNote = familyAndProtective.trim(),
                        attendance = "Programada",
                        paid = false
                    )
                ) + entries
                entries = updated
                saveConsultationRows(prefs, updated)
                patientName = ""; dateText = ""; feeAmount = ""; familyAndProtective = ""
            },
            enabled = patientName.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
        ) {
            Text("Registrar sesión y contexto", fontWeight = FontWeight.Bold)
        }

        entries.forEachIndexed { idx, row ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(row.patient, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("${row.date} · ${row.fee}", color = TextSecondary, fontSize = 12.sp)
                }
                if (row.contextNote.isNotBlank()) {
                    Text("Red / Factores: ${row.contextNote}", color = TextSecondary, fontSize = 12.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (row.attendance == "Asistió") Color.White else SurfaceElevated)
                            .clickable {
                                val next = when (row.attendance) {
                                    "Programada" -> "Asistió"
                                    "Asistió" -> "Cancelada"
                                    else -> "Programada"
                                }
                                val updated = entries.toMutableList().also { it[idx] = row.copy(attendance = next) }
                                entries = updated
                                saveConsultationRows(prefs, updated)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(row.attendance, color = if (row.attendance == "Asistió") Color.Black else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (row.paid) Color.White else SurfaceElevated)
                            .clickable {
                                val updated = entries.toMutableList().also { it[idx] = row.copy(paid = !row.paid) }
                                entries = updated
                                saveConsultationRows(prefs, updated)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(if (row.paid) "Pagada" else "Pendiente pago", color = if (row.paid) Color.Black else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private data class ConsultationRow(
    val id: String,
    val patient: String,
    val date: String,
    val fee: String,
    val contextNote: String,
    val attendance: String,
    val paid: Boolean
)

private fun loadConsultationRows(prefs: android.content.SharedPreferences): List<ConsultationRow> {
    val raw = prefs.getString("consultation_rows_v1", "[]") ?: "[]"
    return runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            ConsultationRow(
                id = o.optString("id"),
                patient = o.optString("patient"),
                date = o.optString("date"),
                fee = o.optString("fee"),
                contextNote = o.optString("contextNote"),
                attendance = o.optString("attendance", "Programada"),
                paid = o.optBoolean("paid", false)
            )
        }
    }.getOrDefault(emptyList())
}

private fun saveConsultationRows(prefs: android.content.SharedPreferences, rows: List<ConsultationRow>) {
    val arr = JSONArray()
    rows.take(80).forEach { r ->
        arr.put(JSONObject().apply {
            put("id", r.id)
            put("patient", r.patient)
            put("date", r.date)
            put("fee", r.fee)
            put("contextNote", r.contextNote)
            put("attendance", r.attendance)
            put("paid", r.paid)
        })
    }
    prefs.edit().putString("consultation_rows_v1", arr.toString()).apply()
}
