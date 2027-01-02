package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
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
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

@Composable
fun HardDecisionScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var dilemma by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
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
            Text("Decisión Difícil · Puntos Ciegos", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }

        Text(
            text = "Describe el dilema real (trabajo, pareja, dinero, estudios) y recibe un análisis honesto con sesgos ocultos, riesgos y 2 caminos concretos.",
            color = TextSecondary,
            fontSize = 13.sp
        )

        OutlinedTextField(
            value = dilemma,
            onValueChange = { dilemma = it },
            placeholder = { Text("Escribe tu dilema aquí...", color = TextTertiary) },
            minLines = 4,
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                if (dilemma.isBlank()) return@Button
                loading = true
                scope.launch {
                    val prompt = "Analiza esta decisión difícil de forma directa y sin sermones: 1) Lo que está en juego realmente, 2) Puntos ciegos y sesgos, 3) Pros y riesgos reales, 4) 2 caminos concretos con primer paso hoy.\n\nDilema:\n$dilemma"
                    result = callNexusBackendPrompt(prompt, isPro = false)
                    loading = false
                }
            },
            enabled = !loading && dilemma.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (loading) "Analizando..." else "Analizar decisión ahora", fontWeight = FontWeight.Bold) }

        if (result.isNotBlank()) {
            Text(
                text = result,
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            )
        }
    }
}

@Composable
fun VoiceToPlanScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var livePartial by remember { mutableStateOf("") }
    var spokenNotes by remember { mutableStateOf("") }
    var planResult by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    val (isListening, toggleMic) = rememberLiveSpeechBridge(
        onPartial = { livePartial = it },
        onFinal = { text ->
            livePartial = ""
            spokenNotes = if (spokenNotes.isBlank()) text else "$spokenNotes\n$text"
        }
    )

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
            Text("Voz Desordenada → Plan Claro", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }

        Button(
            onClick = toggleMic,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isListening) Color(0xFFD93025) else Color.White,
                contentColor = if (isListening) Color.White else Color.Black
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(if (isListening) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (isListening) "Detener voz" else "Hablar ahora (transcripción en vivo)", fontWeight = FontWeight.Bold)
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
            value = spokenNotes,
            onValueChange = { spokenNotes = it },
            placeholder = { Text("Tus ideas habladas aparecerán aquí...", color = TextTertiary) },
            minLines = 4,
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                val combined = listOf(spokenNotes, livePartial).filter { it.isNotBlank() }.joinToString("\n").trim()
                if (combined.isEmpty()) return@Button
                loading = true
                scope.launch {
                    planResult = callNexusBackendPrompt(
                        "Ordena estas notas habladas en: 1) Ideas clave, 2) Top 3 prioridades de hoy, 3) Pasos concretos accionables.\n\n$combined",
                        isPro = false
                    )
                    loading = false
                }
            },
            enabled = !loading && (spokenNotes.isNotBlank() || livePartial.isNotBlank()),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (loading) "Ordenando ideas..." else "Convertir en Plan Claro", fontWeight = FontWeight.Bold) }

        if (planResult.isNotBlank()) {
            Text(
                text = planResult,
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            )
        }
    }
}

@Composable
fun PersonalMemoryManagerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val sp = remember { context.getSharedPreferences("nexus_personal_memory_v1", android.content.Context.MODE_PRIVATE) }
    var version by remember { mutableIntStateOf(0) }
    var category by remember { mutableStateOf("Personal") }
    var draft by remember { mutableStateOf("") }

    val items = remember(version) {
        val arr = runCatching { JSONArray(sp.getString("items", "[]")) }.getOrElse { JSONArray() }
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
    }

    fun persist(list: List<JSONObject>) {
        val out = JSONArray()
        list.forEach { out.put(it) }
        sp.edit().putString("items", out.toString()).apply()
        version += 1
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
            Text("Memoria Personal de Nexus", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Personal", "Metas", "Personas", "Estudio").forEach { cat ->
                val sel = category == cat
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) Color.White else SurfaceCard)
                        .clickable { category = cat }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(cat, color = if (sel) Color.Black else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            placeholder = { Text("Ej. Estudio psicología, mi meta este mes es...", color = TextTertiary) },
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                val clean = draft.trim()
                if (clean.isEmpty()) return@Button
                val entry = JSONObject().apply {
                    put("id", UUID.randomUUID().toString())
                    put("category", category)
                    put("content", clean)
                }
                persist(listOf(entry) + items)
                draft = ""
                Toast.makeText(context, "Guardado en la memoria de Nexus.", Toast.LENGTH_SHORT).show()
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Guardar recuerdo", fontWeight = FontWeight.Bold) }

        items.forEach { obj ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(obj.optString("category").uppercase(), color = TextTertiary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(obj.optString("content"), color = Color.White, fontSize = 13.5.sp)
                }
                IconButton(onClick = {
                    val id = obj.optString("id")
                    persist(items.filter { it.optString("id") != id })
                }) {
                    Icon(Icons.Default.Delete, contentDescription = "Borrar", tint = TextSecondary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
