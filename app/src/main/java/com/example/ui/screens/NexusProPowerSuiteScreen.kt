package com.example.ui.screens

import android.content.Intent
import android.media.MediaPlayer
import android.util.Base64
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

private suspend fun postNexusProPower(path: String, payload: JSONObject): JSONObject = withContext(Dispatchers.IO) {
    runCatching {
        val conn = (URL("https://nexus-backend-b0vm.onrender.com$path").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
            doOutput = true
            connectTimeout = 20000
            readTimeout = 75000
        }
        conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        JSONObject(stream?.bufferedReader()?.readText().orEmpty().ifBlank { "{}" })
    }.getOrElse { JSONObject().put("error", "Error de conexión.") }
}

private fun shareBinaryFile(context: android.content.Context, bytes: ByteArray, filename: String, mime: String) {
    runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, filename)
        FileOutputStream(file).use { it.write(bytes) }
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "Compartir $filename"))
    }.onFailure {
        Toast.makeText(context, "No se pudo compartir el archivo.", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun DeepResearchScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var topic by remember { mutableStateOf("") }
    var report by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().background(BgPrimary).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White) }
            Text("Deep Research · Fuentes Reales", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        OutlinedTextField(
            value = topic, onValueChange = { topic = it },
            placeholder = { Text("Ej. Eficacia de ACT vs TCC en pánico 2025–2027", color = TextTertiary) },
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                if (topic.isBlank()) return@Button
                loading = true
                scope.launch {
                    val res = postNexusProPower("/api/ai/deep-research", JSONObject().put("topic", topic).put("language", "es"))
                    report = res.optString("report", res.optString("error", "Sin respuesta."))
                    loading = false
                }
            },
            enabled = !loading && topic.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (loading) "Investigando fuentes reales..." else "Iniciar Deep Research", fontWeight = FontWeight.Bold) }

        if (report.isNotBlank()) {
            Text(
                text = report, color = Color.White.copy(alpha = 0.92f), fontSize = 13.5.sp, lineHeight = 20.sp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SurfaceCard).padding(14.dp)
            )
        }
    }
}

@Composable
fun NotebookProjectScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var projectTitle by remember { mutableStateOf("Mi Proyecto") }
    var docTitle by remember { mutableStateOf("") }
    var docText by remember { mutableStateOf("") }
    val docs = remember { mutableStateListOf<Pair<String, String>>() }
    var question by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().background(BgPrimary).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White) }
            Text("Proyectos Multi-Documento", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        OutlinedTextField(
            value = projectTitle, onValueChange = { projectTitle = it }, singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = docTitle, onValueChange = { docTitle = it },
            placeholder = { Text("Título del documento", color = TextTertiary) }, singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = docText, onValueChange = { docText = it },
            placeholder = { Text("Pega texto o apuntes del documento...", color = TextTertiary) }, minLines = 3,
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                if (docText.isBlank()) return@Button
                docs.add((docTitle.ifBlank { "Documento ${docs.size + 1}" }) to docText.trim())
                docTitle = ""; docText = ""
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF222226), contentColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Agregar al proyecto (${docs.size} cargados)", fontWeight = FontWeight.Bold) }

        OutlinedTextField(
            value = question, onValueChange = { question = it },
            placeholder = { Text("Pregunta cruzando todos tus documentos...", color = TextTertiary) },
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                if (docs.isEmpty() || question.isBlank()) return@Button
                loading = true
                scope.launch {
                    val arr = JSONArray()
                    docs.forEach { (t, b) -> arr.put(JSONObject().put("title", t).put("text", b)) }
                    val body = JSONObject().put("projectTitle", projectTitle).put("documents", arr).put("question", question).put("language", "es")
                    val res = postNexusProPower("/api/ai/project-chat", body)
                    answer = res.optString("reply", res.optString("error", "Sin respuesta."))
                    loading = false
                }
            },
            enabled = !loading && docs.isNotEmpty() && question.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (loading) "Cruzando documentos..." else "Preguntar al Proyecto", fontWeight = FontWeight.Bold) }

        if (answer.isNotBlank()) {
            Text(
                text = answer, color = Color.White.copy(alpha = 0.92f), fontSize = 13.5.sp, lineHeight = 20.sp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SurfaceCard).padding(14.dp)
            )
        }
    }
}

@Composable
fun OfficeGeneratorScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var format by remember { mutableStateOf("docx") }
    var title by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf("") }
    var fileBytes by remember { mutableStateOf<ByteArray?>(null) }
    var fileName by remember { mutableStateOf("") }
    var fileMime by remember { mutableStateOf("application/octet-stream") }
    var loading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().background(BgPrimary).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White) }
            Text("Crear Word / Slides / Excel", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("docx" to "Word (.docx)", "pptx" to "Slides (.pptx)", "xlsx" to "Excel (.xlsx)").forEach { (id, label) ->
                val sel = format == id
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                        .background(if (sel) Color.White else SurfaceCard)
                        .clickable { format = id }.padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) { Text(label, color = if (sel) Color.Black else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
            }
        }
        OutlinedTextField(
            value = title, onValueChange = { title = it }, placeholder = { Text("Título del documento", color = TextTertiary) },
            singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = instructions, onValueChange = { instructions = it }, placeholder = { Text("Instrucciones o contenido...", color = TextTertiary) },
            minLines = 4, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                if (title.isBlank()) return@Button
                loading = true; fileBytes = null
                scope.launch {
                    val body = JSONObject().put("format", format).put("title", title).put("instructions", instructions.ifBlank { title }).put("language", "es")
                    val res = postNexusProPower("/api/ai/generate-office", body)
                    preview = res.optString("previewText", res.optString("error", ""))
                    val b64 = res.optString("base64", "")
                    if (b64.isNotBlank()) {
                        fileBytes = Base64.decode(b64, Base64.DEFAULT)
                        fileName = res.optString("filename", "Nexus.$format")
                        fileMime = res.optString("mimeType", "application/octet-stream")
                    }
                    loading = false
                }
            },
            enabled = !loading && title.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (loading) "Construyendo .$format..." else "Generar archivo .$format real", fontWeight = FontWeight.Bold) }

        fileBytes?.let { bytes ->
            Button(
                onClick = { shareBinaryFile(context, bytes, fileName, fileMime) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF222226), contentColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Descargar / Compartir $fileName", fontWeight = FontWeight.Bold) }
        }
        if (preview.isNotBlank()) {
            Text(
                text = preview, color = Color.White.copy(alpha = 0.88f), fontSize = 12.5.sp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SurfaceCard).padding(14.dp)
            )
        }
    }
}

@Composable
fun StudyAudioScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var sourceText by remember { mutableStateOf("") }
    var script by remember { mutableStateOf("") }
    var wavBytes by remember { mutableStateOf<ByteArray?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var loading by remember { mutableStateOf(false) }

    DisposableEffect(Unit) { onDispose { runCatching { player?.release() } } }

    Column(
        modifier = Modifier.fillMaxSize().background(BgPrimary).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White) }
            Text("Apuntes → Audio de Estudio", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        OutlinedTextField(
            value = title, onValueChange = { title = it }, placeholder = { Text("Tema del audio de estudio", color = TextTertiary) },
            singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = sourceText, onValueChange = { sourceText = it }, placeholder = { Text("Pega tus apuntes o capítulo...", color = TextTertiary) },
            minLines = 4, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                if (sourceText.isBlank()) return@Button
                loading = true
                scope.launch {
                    val body = JSONObject().put("title", title.ifBlank { "Estudio" }).put("sourceText", sourceText).put("language", "es")
                    val res = postNexusProPower("/api/ai/study-audio", body)
                    script = res.optString("script", res.optString("error", ""))
                    val b64 = res.optString("audioBase64", "")
                    if (b64.isNotBlank()) wavBytes = Base64.decode(b64, Base64.DEFAULT)
                    loading = false
                }
            },
            enabled = !loading && sourceText.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (loading) "Sintetizando audio..." else "Generar Audio de Estudio", fontWeight = FontWeight.Bold) }

        wavBytes?.let { bytes ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        runCatching {
                            player?.release()
                            val tmp = File(context.cacheDir, "study_audio.wav")
                            FileOutputStream(tmp).use { it.write(bytes) }
                            player = MediaPlayer().apply { setDataSource(tmp.absolutePath); prepare(); start() }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    modifier = Modifier.weight(1f)
                ) { Text("Reproducir", fontWeight = FontWeight.Bold) }
                Button(
                    onClick = { shareBinaryFile(context, bytes, "Nexus_Estudio.wav", "audio/wav") },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF222226), contentColor = Color.White)
                ) { Text("Compartir WAV", fontWeight = FontWeight.Bold) }
            }
        }
        if (script.isNotBlank()) {
            Text(
                text = script, color = Color.White.copy(alpha = 0.88f), fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SurfaceCard).padding(14.dp)
            )
        }
    }
}

@Composable
fun StatsAnalyzerScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var contextNote by remember { mutableStateOf("") }
    var csvText by remember { mutableStateOf("Paciente,PHQ9,GAD7\nP1,10,8\nP2,14,12\nP3,18,15\nP4,7,6") }
    var statsBox by remember { mutableStateOf("") }
    var narrative by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().background(BgPrimary).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White) }
            Text("Estadística Real · CSV / Tesis", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        OutlinedTextField(
            value = contextNote, onValueChange = { contextNote = it }, placeholder = { Text("Contexto de la muestra", color = TextTertiary) },
            singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = csvText, onValueChange = { csvText = it }, minLines = 5,
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                if (csvText.isBlank()) return@Button
                loading = true
                scope.launch {
                    val body = JSONObject().put("csvText", csvText).put("contextNote", contextNote).put("language", "es")
                    val res = postNexusProPower("/api/ai/analyze-data", body)
                    narrative = res.optString("narrative", res.optString("error", ""))
                    val comp = res.optJSONObject("computed")
                    val lines = mutableListOf<String>()
                    val statsArr = comp?.optJSONArray("stats")
                    if (statsArr != null) {
                        for (i in 0 until statsArr.length()) {
                            val s = statsArr.getJSONObject(i)
                            lines.add("${s.optString("column")}: M=${s.optDouble("mean")} · DE=${s.optDouble("stdDev")} · Mdn=${s.optDouble("median")}")
                        }
                    }
                    val corrArr = comp?.optJSONArray("correlations")
                    if (corrArr != null) {
                        for (i in 0 until corrArr.length()) {
                            val c = corrArr.getJSONObject(i)
                            lines.add("${c.optString("pair")}: r=${c.optDouble("r")}")
                        }
                    }
                    statsBox = lines.joinToString("\n")
                    loading = false
                }
            },
            enabled = !loading && csvText.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (loading) "Calculando estadísticos..." else "Analizar Datos (APA 7)", fontWeight = FontWeight.Bold) }

        if (statsBox.isNotBlank()) {
            Text(
                text = statsBox, color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF18181D)).padding(12.dp)
            )
        }
        if (narrative.isNotBlank()) {
            Text(
                text = narrative, color = Color.White.copy(alpha = 0.92f), fontSize = 13.5.sp, lineHeight = 20.sp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SurfaceCard).padding(14.dp)
            )
        }
    }
}
