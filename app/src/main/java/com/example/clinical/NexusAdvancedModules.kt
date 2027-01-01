package com.example.clinical

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.ai.AttachmentPayload
import com.example.ai.NexusAiRepository
import com.example.ui.components.LiveAudioSpectrum
import com.example.ui.components.NexusSilkWaveVisualizer
import com.example.ui.components.RichMarkdownText
import com.example.ui.i18n.LocalNexusStrings
import com.example.ui.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// MARK: - Persistent Stores

object SocraticMirrorPrefs {
    private const val PREF = "NexusSettings"
    private const val KEY = "nexus_socratic_mirror"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean(KEY, enabled).apply()
    }
}

data class RelationshipNode(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val role: String,
    val bondType: String = "sano", // sano, tenso, distante, dependiente
    val notes: String = ""
)

object RelationshipGraphStore {
    private const val PREF = "NexusAdvancedLab"
    private const val KEY = "relationship_graph_v1"

    fun load(context: Context): List<RelationshipNode> {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val n = o.optString("name", "").trim()
                if (n.isEmpty()) return@mapNotNull null
                RelationshipNode(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    name = n,
                    role = o.optString("role", "Cercano"),
                    bondType = o.optString("bondType", "sano"),
                    notes = o.optString("notes", "")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, list: List<RelationshipNode>) {
        val arr = JSONArray()
        list.forEach { n ->
            arr.put(JSONObject().apply {
                put("id", n.id)
                put("name", n.name)
                put("role", n.role)
                put("bondType", n.bondType)
                put("notes", n.notes)
            })
        }
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }

    fun contextSummary(context: Context): String {
        val items = load(context)
        if (items.isEmpty()) return ""
        return items.take(12).joinToString("\n") { n ->
            val extra = n.notes.trim()
            if (extra.isEmpty()) "- ${n.name} (${n.role}): vínculo ${n.bondType}"
            else "- ${n.name} (${n.role}): vínculo ${n.bondType} — ${extra.take(120)}"
        }
    }
}

data class FutureCapsule(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val text: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val unlockAtMs: Long,
    val reflection: String = ""
) {
    val isUnlocked: Boolean get() = System.currentTimeMillis() >= unlockAtMs
}

object FutureCapsuleStore {
    private const val PREF = "NexusAdvancedLab"
    private const val KEY = "future_capsules_v1"

    fun load(context: Context): List<FutureCapsule> {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val txt = o.optString("text", "").trim()
                if (txt.isEmpty()) return@mapNotNull null
                FutureCapsule(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    title = o.optString("title", "Cápsula"),
                    text = txt,
                    createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                    unlockAtMs = o.optLong("unlockAtMs", System.currentTimeMillis()),
                    reflection = o.optString("reflection", "")
                )
            }.sortedByDescending { it.createdAtMs }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, list: List<FutureCapsule>) {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("title", c.title)
                put("text", c.text)
                put("createdAtMs", c.createdAtMs)
                put("unlockAtMs", c.unlockAtMs)
                put("reflection", c.reflection)
            })
        }
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }
}

data class ActiveCbtRecord(
    val id: String = UUID.randomUUID().toString(),
    val createdAtMs: Long = System.currentTimeMillis(),
    val intrusiveThought: String,
    val initialIntensity: Int,
    val evidenceFor: String,
    val evidenceAgainst: String,
    val externalPerspective: String,
    val balancedThought: String,
    val finalIntensity: Int
)

object ActiveCbtStore {
    private const val PREF = "NexusAdvancedLab"
    private const val KEY = "active_cbt_v1"

    fun load(context: Context): List<ActiveCbtRecord> {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val t = o.optString("intrusiveThought", "").trim()
                if (t.isEmpty()) return@mapNotNull null
                ActiveCbtRecord(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                    intrusiveThought = t,
                    initialIntensity = o.optInt("initialIntensity", 7),
                    evidenceFor = o.optString("evidenceFor", ""),
                    evidenceAgainst = o.optString("evidenceAgainst", ""),
                    externalPerspective = o.optString("externalPerspective", ""),
                    balancedThought = o.optString("balancedThought", ""),
                    finalIntensity = o.optInt("finalIntensity", 3)
                )
            }.sortedByDescending { it.createdAtMs }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, list: List<ActiveCbtRecord>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("createdAtMs", r.createdAtMs)
                put("intrusiveThought", r.intrusiveThought)
                put("initialIntensity", r.initialIntensity)
                put("evidenceFor", r.evidenceFor)
                put("evidenceAgainst", r.evidenceAgainst)
                put("externalPerspective", r.externalPerspective)
                put("balancedThought", r.balancedThought)
                put("finalIntensity", r.finalIntensity)
            })
        }
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }
}

// MARK: - Native Android Clinical PDF Exporter

fun exportClinicalPdfAndShare(context: Context, title: String, body: String) {
    try {
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 44f
        val maxWidth = pageWidth - margin * 2

        val headerPaint = Paint().apply { textSize = 9f; isFakeBoldText = true; color = android.graphics.Color.DKGRAY }
        val titlePaint = Paint().apply { textSize = 15f; isFakeBoldText = true; color = android.graphics.Color.BLACK }
        val bodyPaint = Paint().apply { textSize = 11f; color = android.graphics.Color.BLACK }
        val linePaint = Paint().apply { strokeWidth = 0.8f; color = android.graphics.Color.LTGRAY }

        val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin

        fun drawHeader() {
            canvas.drawText("Ψ NEXUS STUDIOS · DOCUMENTO CLÍNICO", margin, y, headerPaint)
            canvas.drawText(dateStr, pageWidth - margin - 95f, y, headerPaint)
            y += 12f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 20f
        }

        drawHeader()
        canvas.drawText(title.take(70), margin, y, titlePaint)
        y += 24f

        val cleaned = body.replace("**", "")
        val rawLines = cleaned.split("\n")
        for (rawLine in rawLines) {
            val words = rawLine.split(" ")
            var current = ""
            for (w in words) {
                val cand = if (current.isEmpty()) w else "$current $w"
                if (bodyPaint.measureText(cand) > maxWidth && current.isNotEmpty()) {
                    if (y > pageHeight - margin) {
                        pdf.finishPage(page)
                        pageNum++
                        page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                        canvas = page.canvas
                        y = margin
                        drawHeader()
                    }
                    canvas.drawText(current, margin, y, bodyPaint)
                    y += 15f
                    current = w
                } else {
                    current = cand
                }
            }
            if (y > pageHeight - margin) {
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = margin
                drawHeader()
            }
            canvas.drawText(current, margin, y, bodyPaint)
            y += 16f
        }

        pdf.finishPage(page)
        val dir = File(context.cacheDir, "clinical_pdfs").apply { mkdirs() }
        val file = File(dir, "Nexus_Clinico_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "Compartir PDF clínico"))
    } catch (_: Exception) {
        Toast.makeText(context, "No se pudo generar el PDF clínico.", Toast.LENGTH_SHORT).show()
    }
}

// MARK: - Launcher Section para Bienestar y Suite Pro

@Composable
fun NexusAdvancedLabSection(
    isPremium: Boolean = false,
    modifier: Modifier = Modifier
) {
    val lang = LocalNexusStrings.current.langCode
    var activeModal by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF111113))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tr(lang, "LABORATORIO PSICOLÓGICO", "ADVANCED PSYCHOLOGY LAB"),
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable { activeModal = "panic" }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Icon(Icons.Outlined.HealthAndSafety, contentDescription = null, tint = Color.Black, modifier = Modifier.size(13.dp))
                Text(
                    tr(lang, "Pánico 1-Toque", "1-Tap Panic"),
                    color = Color.Black,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        val items = buildList {
            add(Triple("chat_dyn", Icons.Outlined.Forum, tr(lang, "Analizar Chats", "Analyze Chats") to tr(lang, "Apego y respuestas", "Attachment & replies")))
            add(Triple("roleplay", Icons.Outlined.RecordVoiceOver, tr(lang, "Roleplay Vivo", "Live Roleplay") to tr(lang, "Ensayo + feedback", "Rehearse + feedback")))
            add(Triple("genogram", Icons.Outlined.Hub, tr(lang, "Mapa Vínculos", "Bond Map") to tr(lang, "Genograma visual", "Visual genogram")))
            add(Triple("cbt", Icons.Outlined.Psychology, tr(lang, "Entrenador TCC", "CBT Trainer") to tr(lang, "4 pasos · 0–10", "4 steps · 0–10")))
            add(Triple("search", Icons.Outlined.Search, tr(lang, "Tu Historia", "History Search") to tr(lang, "Patrones y fechas", "Patterns & dates")))
            add(Triple("capsules", Icons.Outlined.Mail, tr(lang, "Cápsulas Futuro", "Future Capsules") to tr(lang, "7 / 30 / 90 días", "7 / 30 / 90 days")))
            if (isPremium) {
                add(Triple("ambient", Icons.Outlined.PictureAsPdf, tr(lang, "Consulta → PDF", "Session → PDF") to tr(lang, "SOAP + DSM-5-TR", "SOAP + DSM-5-TR")))
            }
        }

        items.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { (id, icon, labels) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF1A1A1D))
                            .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(12.dp))
                            .clickable { activeModal = id }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text(labels.first, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(labels.second, color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }

    when (activeModal) {
        "panic" -> PanicGroundingDialog(onDismiss = { activeModal = null })
        "chat_dyn" -> ChatDynamicsAnalyzerDialog(onDismiss = { activeModal = null })
        "roleplay" -> TherapeuticRoleplayDialog(onDismiss = { activeModal = null })
        "genogram" -> RelationshipGenogramDialog(onDismiss = { activeModal = null })
        "cbt" -> ActiveCbtTrainerDialog(onDismiss = { activeModal = null })
        "search" -> SemanticHistorySearchDialog(onDismiss = { activeModal = null })
        "capsules" -> FutureCapsulesDialog(onDismiss = { activeModal = null })
        "ambient" -> AmbientConsultationDialog(onDismiss = { activeModal = null })
    }
}

// MARK: - Dialog Shell

@Composable
private fun FullscreenDarkModal(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = Color.Black, modifier = Modifier.size(18.dp))
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content
            )
        }
    }
}

@Composable
private fun darkFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = Color.White.copy(alpha = 0.7f),
    unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
    focusedContainerColor = Color(0xFF141416),
    unfocusedContainerColor = Color(0xFF141416),
    focusedLabelColor = Color.White,
    unfocusedLabelColor = Color.White.copy(alpha = 0.55f)
)

// MARK: - 1. Protocolo de Pánico / Tierra 1-Toque

@Composable
fun PanicGroundingDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lang = LocalNexusStrings.current.langCode
    val scope = rememberCoroutineScope()
    val repo = remember { NexusAiRepository(context) }

    var stepIndex by remember { mutableIntStateOf(0) }
    var tick by remember { mutableIntStateOf(0) }
    var isLoadingVoice by remember { mutableStateOf(false) }
    var isPlayingVoice by remember { mutableStateOf(false) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    val steps = listOf(
        Triple(5, tr(lang, "5 cosas que puedes VER", "5 things you can SEE"), tr(lang, "Mira alrededor con calma y nombra 5 objetos reales.", "Look around calmly and name 5 real objects.")),
        Triple(4, tr(lang, "4 cosas que puedes TOCAR", "4 things you can TOUCH"), tr(lang, "Siente tus pies en el suelo o la textura de tus manos.", "Feel your feet on the floor or your hands together.")),
        Triple(3, tr(lang, "3 sonidos que puedes OÍR", "3 sounds you can HEAR"), tr(lang, "Escucha sonidos cercanos y lejanos sin juzgarlos.", "Listen to near and far sounds without judging.")),
        Triple(2, tr(lang, "2 olores que puedes PERCIBIR", "2 scents you can SMELL"), tr(lang, "Inhala despacio por la nariz y siente el aire fresco.", "Inhale slowly through your nose.")),
        Triple(1, tr(lang, "1 cosa segura AHORA", "1 safe thing RIGHT NOW"), tr(lang, "Esta ola de adrenalina ya está bajando. Estás a salvo.", "This adrenaline wave is already subsiding."))
    )

    val phaseSec = tick % 12
    val breathLabel = when {
        phaseSec < 4 -> tr(lang, "Inhala lento (4s)", "Inhale slowly (4s)")
        phaseSec < 6 -> tr(lang, "Sostén suave (2s)", "Hold gently (2s)")
        else -> tr(lang, "Exhala largo (6s)", "Exhale long (6s)")
    }
    val breathEnergy = when {
        phaseSec < 4 -> 0.72f
        phaseSec < 6 -> 0.55f
        else -> 0.24f
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            tick++
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try { mediaPlayer?.stop(); mediaPlayer?.release() } catch (_: Exception) {}
        }
    }

    val current = steps[stepIndex.coerceIn(0, steps.lastIndex)]

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Ψ GROUNDING", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
                Box(
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(Color.White).clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = Color.Black, modifier = Modifier.size(18.dp))
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(breathLabel, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                NexusSilkWaveVisualizer(
                    readSpectrum = { LiveAudioSpectrum(breathEnergy, breathEnergy * 0.85f, breathEnergy * 0.7f, breathEnergy * 0.45f) },
                    stateMode = 3,
                    isMuted = false,
                    modifier = Modifier.fillMaxWidth().height(185.dp)
                )
                Text("${current.first}", color = Color.White, fontSize = 40.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
                Text(current.second, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text(
                    current.third,
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 28.dp)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(bottom = 32.dp)
            ) {
                Button(
                    onClick = {
                        if (isPlayingVoice) {
                            try { mediaPlayer?.stop(); mediaPlayer?.release() } catch (_: Exception) {}
                            mediaPlayer = null
                            isPlayingVoice = false
                            return@Button
                        }
                        isLoadingVoice = true
                        scope.launch {
                            val voice = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE).getString("ai_voice_name", "Aoede") ?: "Aoede"
                            val guide = "Estoy aquí contigo. Respira conmigo: inhala despacio en cuatro segundos, sostén dos, y exhala largo en seis. ${current.second}. ${current.third}."
                            val (bytes, mime, _) = repo.synthesizeSpeech(guide, voice)
                            isLoadingVoice = false
                            if (bytes != null) {
                                val ext = if ((mime ?: "").contains("mp3") || (mime ?: "").contains("mpeg")) "mp3" else "wav"
                                val f = File(context.cacheDir, "panic_tts_${System.currentTimeMillis()}.$ext").apply { writeBytes(bytes) }
                                try {
                                    val mp = MediaPlayer().apply {
                                        setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                                        setDataSource(f.absolutePath)
                                        setOnCompletionListener { isPlayingVoice = false }
                                        prepare()
                                        start()
                                    }
                                    mediaPlayer = mp
                                    isPlayingVoice = true
                                } catch (_: Exception) {}
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    shape = CircleShape
                ) {
                    if (isLoadingVoice) {
                        CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    } else {
                        Text(if (isPlayingVoice) tr(lang, "Detener guía", "Stop guide") else tr(lang, "Voz neuronal", "Neural voice"), fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(
                    onClick = { stepIndex = (stepIndex + 1) % steps.size },
                    shape = CircleShape,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                ) {
                    Text(if (stepIndex == steps.lastIndex) tr(lang, "Reiniciar", "Restart") else tr(lang, "Siguiente", "Next"), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// MARK: - 2. Análisis de Chats / Capturas de WhatsApp

@Composable
fun ChatDynamicsAnalyzerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lang = LocalNexusStrings.current.langCode
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val repo = remember { NexusAiRepository(context) }

    var transcript by remember { mutableStateOf("") }
    var pickedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var resultText by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        if (uris.isNotEmpty()) pickedUris = uris
    }

    FullscreenDarkModal(title = tr(lang, "Análisis de Chats", "Chat Analysis"), onDismiss = onDismiss) {
        Text(
            tr(lang, "Sube capturas o pega un fragmento de chat para detectar apego, manipulación/gaslighting, carga emocional y 3 respuestas asertivas.", "Upload screenshots or paste chat text for attachment, manipulation & assertive reply analysis."),
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 12.sp
        )
        OutlinedButton(
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
        ) {
            Text(if (pickedUris.isEmpty()) tr(lang, "Seleccionar capturas (hasta 10)", "Select screenshots (up to 10)") else "${pickedUris.size} capturas listas")
        }
        OutlinedTextField(
            value = transcript,
            onValueChange = { transcript = it },
            label = { Text(tr(lang, "O pega el fragmento de conversación", "Or paste conversation")) },
            minLines = 4,
            colors = darkFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                isLoading = true
                scope.launch {
                    val encoded = withContext(Dispatchers.IO) {
                        pickedUris.take(10).mapIndexedNotNull { idx, uri ->
                            runCatching {
                                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@mapIndexedNotNull null
                                AttachmentPayload("image/jpeg", android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP), "cap_${idx + 1}.jpg")
                            }.getOrNull()
                        }
                    }
                    val (res, err) = repo.analyzeChatDynamics(transcript, encoded)
                    isLoading = false
                    resultText = res ?: err ?: "No se pudo analizar la conversación."
                }
            },
            enabled = !isLoading && (transcript.isNotBlank() || pickedUris.isNotEmpty()),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isLoading) CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            else Text(tr(lang, "Analizar conversación", "Analyze conversation"), fontWeight = FontWeight.Bold)
        }
        if (resultText.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF121214))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RichMarkdownText(resultText, MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFEDEDED), lineHeight = 21.sp), Color(0xFFEDEDED), {})
                Button(
                    onClick = {
                        clipboard.setText(AnnotatedString(resultText))
                        Toast.makeText(context, "Copiado", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    shape = CircleShape
                ) { Text(tr(lang, "Copiar diagnóstico", "Copy diagnosis"), fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

// MARK: - 3. Roleplay Terapéutico

@Composable
fun TherapeuticRoleplayDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lang = LocalNexusStrings.current.langCode
    val scope = rememberCoroutineScope()
    val repo = remember { NexusAiRepository(context) }

    var partner by remember { mutableStateOf("Camila") }
    var relation by remember { mutableStateOf("Pareja") }
    var scenario by remember { mutableStateOf("Quiero poner un límite sano sin escalar el conflicto.") }
    var started by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var turns by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var isSending by remember { mutableStateOf(false) }
    var isEvaluating by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf("") }

    FullscreenDarkModal(title = tr(lang, "Roleplay Terapéutico", "Therapeutic Roleplay"), onDismiss = onDismiss) {
        if (!started) {
            Text(tr(lang, "Ensaya una conversación difícil antes de tenerla. Al final recibe feedback táctico línea por línea.", "Practice a tough conversation and get line-by-line tactical feedback."), color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
            OutlinedTextField(value = partner, onValueChange = { partner = it }, label = { Text("Persona") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = relation, onValueChange = { relation = it }, label = { Text("Vínculo") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = scenario, onValueChange = { scenario = it }, label = { Text("Escenario") }, minLines = 3, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
            Button(
                onClick = {
                    started = true
                    turns = listOf("assistant" to "($partner) — Dime, ¿de qué querías hablar conmigo?")
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) { Text(tr(lang, "Iniciar ensayo", "Start rehearsal"), fontWeight = FontWeight.Bold) }
        } else {
            turns.forEach { (role, text) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (role == "user") Arrangement.End else Arrangement.Start
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 290.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (role == "user") Color(0xFF1F1F22) else Color(0xFF111113))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(text, color = Color.White, fontSize = 14.sp)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Tu respuesta...", color = Color.White.copy(alpha = 0.45f)) },
                    singleLine = true,
                    colors = darkFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        val m = draft.trim()
                        if (m.isEmpty() || isSending) return@IconButton
                        draft = ""
                        turns = turns + ("user" to m)
                        isSending = true
                        scope.launch {
                            val reply = repo.roleplayReply(partner, relation, scenario, turns)
                            isSending = false
                            turns = turns + ("assistant" to "($partner) — $reply")
                        }
                    },
                    modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.White)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar", tint = Color.Black, modifier = Modifier.size(18.dp))
                }
            }
            Button(
                onClick = {
                    isEvaluating = true
                    scope.launch {
                        val (fb, err) = repo.evaluateRoleplay(partner, relation, scenario, turns)
                        isEvaluating = false
                        feedback = fb ?: err ?: "No se pudo evaluar el ensayo."
                    }
                },
                enabled = !isEvaluating && turns.any { it.first == "user" },
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isEvaluating) CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                else Text(tr(lang, "Evaluar mi desempeño (Feedback)", "Evaluate performance"), fontWeight = FontWeight.Bold)
            }
            if (feedback.isNotBlank()) {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF121214)).border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp)).padding(14.dp)
                ) {
                    RichMarkdownText(feedback, MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFEDEDED), lineHeight = 21.sp), Color(0xFFEDEDED), {})
                }
            }
        }
    }
}

// MARK: - 4. Genograma y Mapa de Vínculos Interactivo

@Composable
fun RelationshipGenogramDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lang = LocalNexusStrings.current.langCode
    var nodes by remember { mutableStateOf(RelationshipGraphStore.load(context)) }
    var name by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("Pareja") }
    var bond by remember { mutableStateOf("sano") }
    var notes by remember { mutableStateOf("") }
    val bonds = listOf("sano", "tenso", "distante", "dependiente")

    FullscreenDarkModal(title = tr(lang, "Mapa de Vínculos", "Relationship Map"), onDismiss = onDismiss) {
        Text(tr(lang, "Tu mapa se sincroniza automáticamente con la IA en chat y voz en vivo.", "Your map syncs automatically with the AI in chat and live voice."), color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0E0E10))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val orbit = min(size.width, size.height) * 0.35f
                val count = nodes.size.coerceAtLeast(1)
                nodes.forEachIndexed { idx, node ->
                    val angle = (idx.toFloat() / count) * (2f * PI.toFloat()) - (PI.toFloat() / 2f)
                    val pt = Offset(center.x + cos(angle) * orbit, center.y + sin(angle) * orbit)
                    val effect = when (node.bondType) {
                        "tenso" -> PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        "distante" -> PathEffect.dashPathEffect(floatArrayOf(5f, 14f), 0f)
                        else -> null
                    }
                    val width = if (node.bondType == "dependiente") 7f else 3f
                    drawLine(Color.White.copy(alpha = if (node.bondType == "distante") 0.35f else 0.78f), center, pt, strokeWidth = width, pathEffect = effect)
                    drawCircle(Color(0xFF1F1F22), radius = 24.dp.toPx(), center = pt)
                    drawCircle(Color.White.copy(alpha = 0.85f), radius = 24.dp.toPx(), center = pt, style = Stroke(width = 1.4.dp.toPx()))
                }
                drawCircle(Color.White, radius = 26.dp.toPx(), center = center)
            }
            Text("TÚ", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
        }

        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = role, onValueChange = { role = it }, label = { Text("Rol (Pareja, Madre, Amigo, Jefe)") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(bonds) { b ->
                val sel = bond == b
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (sel) Color.White else Color(0xFF1C1C1E))
                        .clickable { bond = b }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(b.replaceFirstChar { it.uppercase() }, color = if (sel) Color.Black else Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Nota breve (opcional)") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                val c = name.trim()
                if (c.isEmpty()) return@Button
                nodes = nodes + RelationshipNode(name = c, role = role.ifBlank { "Cercano" }, bondType = bond, notes = notes.trim())
                RelationshipGraphStore.save(context, nodes)
                name = ""; notes = ""
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth()
        ) { Text(tr(lang, "Guardar en mi mapa", "Save to my map"), fontWeight = FontWeight.Bold) }

        nodes.forEach { n ->
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF141416)).padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${n.name} · ${n.role}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("${n.bondType.replaceFirstChar { it.uppercase() }}${if (n.notes.isNotBlank()) " · ${n.notes}" else ""}", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                }
                IconButton(onClick = {
                    nodes = nodes.filterNot { it.id == n.id }
                    RelationshipGraphStore.save(context, nodes)
                }) { Icon(Icons.Outlined.Delete, contentDescription = "Borrar", tint = Color.Gray, modifier = Modifier.size(18.dp)) }
            }
        }
    }
}

// MARK: - 5. Entrenamiento Cognitivo Activo (4 Pasos)

@Composable
fun ActiveCbtTrainerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lang = LocalNexusStrings.current.langCode
    var records by remember { mutableStateOf(ActiveCbtStore.load(context)) }
    var thought by remember { mutableStateOf("") }
    var initialScore by remember { mutableFloatStateOf(7f) }
    var evFor by remember { mutableStateOf("") }
    var evAgainst by remember { mutableStateOf("") }
    var externalView by remember { mutableStateOf("") }
    var balanced by remember { mutableStateOf("") }
    var finalScore by remember { mutableFloatStateOf(3f) }

    FullscreenDarkModal(title = tr(lang, "Entrenador Cognitivo (4 Pasos)", "Active CBT Trainer"), onDismiss = onDismiss) {
        OutlinedTextField(value = thought, onValueChange = { thought = it }, label = { Text("Pensamiento intrusivo") }, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
        Text("Intensidad inicial: ${initialScore.toInt()}/10", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Slider(value = initialScore, onValueChange = { initialScore = it }, valueRange = 0f..10f, steps = 9, colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White))
        OutlinedTextField(value = evFor, onValueChange = { evFor = it }, label = { Text("1. Evidencia a favor") }, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = evAgainst, onValueChange = { evAgainst = it }, label = { Text("2. Evidencia en contra") }, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = externalView, onValueChange = { externalView = it }, label = { Text("3. ¿Qué le dirías a un amigo?") }, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = balanced, onValueChange = { balanced = it }, label = { Text("4. Pensamiento alternativo realista") }, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
        Text("Intensidad final: ${finalScore.toInt()}/10", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Slider(value = finalScore, onValueChange = { finalScore = it }, valueRange = 0f..10f, steps = 9, colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White))
        Button(
            onClick = {
                if (thought.isBlank()) return@Button
                val rec = ActiveCbtRecord(
                    intrusiveThought = thought.trim(),
                    initialIntensity = initialScore.toInt(),
                    evidenceFor = evFor.trim(),
                    evidenceAgainst = evAgainst.trim(),
                    externalPerspective = externalView.trim(),
                    balancedThought = balanced.trim(),
                    finalIntensity = finalScore.toInt()
                )
                records = listOf(rec) + records
                ActiveCbtStore.save(context, records)
                thought = ""; evFor = ""; evAgainst = ""; externalView = ""; balanced = ""
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Guardar reestructuración", fontWeight = FontWeight.Bold) }

        records.take(8).forEach { r ->
            val drop = r.initialIntensity - r.finalIntensity
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF141416)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(r.intrusiveThought, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f))
                    Text("${r.initialIntensity}→${r.finalIntensity} (${if (drop >= 0) "-$drop" else "+${-drop}"})", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(CircleShape).background(Color.White).padding(horizontal = 8.dp, vertical = 2.dp))
                }
                if (r.balancedThought.isNotBlank()) Text(r.balancedThought, color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp)
            }
        }
    }
}

// MARK: - 6. Búsqueda Semántica en Toda tu Historia

@Composable
fun SemanticHistorySearchDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lang = LocalNexusStrings.current.langCode
    val scope = rememberCoroutineScope()
    val repo = remember { NexusAiRepository(context) }

    var query by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var answer by remember { mutableStateOf("") }

    FullscreenDarkModal(title = tr(lang, "Búsqueda en tu Historia", "History Search"), onDismiss = onDismiss) {
        Text(tr(lang, "Pregunta sobre patrones, fechas o evolución emocional cruzando tus chats y notas.", "Ask about patterns, dates, or emotional evolution across your chats."), color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
        OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Ej. ¿Cuándo empezó mi ansiedad?") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                isLoading = true
                scope.launch {
                    val digest = withContext(Dispatchers.IO) {
                        val rawThreads = context.getSharedPreferences("NexusChatPrefs", Context.MODE_PRIVATE).getString("saved_threads", "").orEmpty()
                        val rawJournal = context.getSharedPreferences("NexusWellnessPrefs", Context.MODE_PRIVATE).getString("journal_entries", "").orEmpty()
                        "Hilos recientes:\n${rawThreads.take(10000)}\n\nDiario emocional:\n${rawJournal.take(5000)}"
                    }
                    val (ans, err) = repo.semanticHistorySearch(query, digest)
                    isLoading = false
                    answer = ans ?: err ?: "No se pudo completar la búsqueda."
                }
            },
            enabled = !isLoading && query.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isLoading) CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            else Text(tr(lang, "Buscar en mi historia", "Search history"), fontWeight = FontWeight.Bold)
        }
        if (answer.isNotBlank()) {
            Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF121214)).border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp)).padding(14.dp)) {
                RichMarkdownText(answer, MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFEDEDED), lineHeight = 21.sp), Color(0xFFEDEDED), {})
            }
        }
    }
}

// MARK: - 7. Cápsulas del Futuro

@Composable
fun FutureCapsulesDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lang = LocalNexusStrings.current.langCode
    val scope = rememberCoroutineScope()
    val repo = remember { NexusAiRepository(context) }

    var capsules by remember { mutableStateOf(FutureCapsuleStore.load(context)) }
    var title by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var days by remember { mutableIntStateOf(30) }
    var reflectingId by remember { mutableStateOf<String?>(null) }

    FullscreenDarkModal(title = tr(lang, "Cápsulas del Futuro", "Future Capsules"), onDismiss = onDismiss) {
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Título") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Carta para tu yo futuro") }, minLines = 3, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 7, 30, 90).forEach { d ->
                val sel = days == d
                Box(
                    modifier = Modifier.clip(CircleShape).background(if (sel) Color.White else Color(0xFF1C1C1E)).clickable { days = d }.padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(if (d == 0) "Abrir ya" else "${d}d", color = if (sel) Color.Black else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Button(
            onClick = {
                if (text.isBlank()) return@Button
                val unlock = System.currentTimeMillis() + days.toLong() * 86_400_000L
                val c = FutureCapsule(title = title.ifBlank { "Cápsula ${days}d" }, text = text.trim(), unlockAtMs = unlock)
                capsules = listOf(c) + capsules
                FutureCapsuleStore.save(context, capsules)
                title = ""; text = ""
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Sellar cápsula", fontWeight = FontWeight.Bold) }

        val fmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
        capsules.forEach { c ->
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF141416)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(c.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(if (c.isUnlocked) "Desbloqueada" else fmt.format(Date(c.unlockAtMs)), color = if (c.isUnlocked) Color.Black else Color.White.copy(alpha = 0.7f), fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(CircleShape).background(if (c.isUnlocked) Color.White else Color(0xFF262629)).padding(horizontal = 8.dp, vertical = 2.dp))
                }
                if (c.isUnlocked) {
                    Text(c.text, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                    if (c.reflection.isNotBlank()) {
                        RichMarkdownText(c.reflection, MaterialTheme.typography.bodySmall.copy(color = Color(0xFFE0E0E0), lineHeight = 19.sp), Color(0xFFE0E0E0), {})
                    } else {
                        Button(
                            onClick = {
                                reflectingId = c.id
                                scope.launch {
                                    val (ref, _) = repo.reflectFutureCapsule(c.text, fmt.format(Date(c.createdAtMs)), RelationshipGraphStore.contextSummary(context))
                                    reflectingId = null
                                    if (!ref.isNullOrBlank()) {
                                        capsules = capsules.map { if (it.id == c.id) it.copy(reflection = ref) else it }
                                        FutureCapsuleStore.save(context, capsules)
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                            shape = CircleShape
                        ) {
                            if (reflectingId == c.id) CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                            else Text("Analizar mi evolución con IA", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Text("Sellada hasta su fecha de apertura.", color = Color.Gray, fontSize = 11.sp)
                }
            }
        }
    }
}

// MARK: - 8. Escucha Ambiental de Consulta Presencial -> Historia Clínica + PDF

@Composable
fun AmbientConsultationDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lang = LocalNexusStrings.current.langCode
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val repo = remember { NexusAiRepository(context) }

    var patientName by remember { mutableStateOf("") }
    var consentChecked by remember { mutableStateOf(false) }
    var transcript by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf("") }

    FullscreenDarkModal(title = tr(lang, "Consulta → Historia Clínica PDF", "Consultation → Clinical PDF"), onDismiss = onDismiss) {
        Text("Registra el diálogo de la sesión presencial (Terapeuta / Paciente) para generar Historia Clínica + SOAP + DSM-5-TR/CIE-11 + PDF compartible.", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
        OutlinedTextField(value = patientName, onValueChange = { patientName = it }, label = { Text("Paciente (nombre o iniciales)") }, singleLine = true, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Checkbox(checked = consentChecked, onCheckedChange = { consentChecked = it }, colors = CheckboxDefaults.colors(checkedColor = Color.White, checkmarkColor = Color.Black))
            Text("Confirmo consentimiento informado del paciente.", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
        }
        OutlinedTextField(value = transcript, onValueChange = { transcript = it }, label = { Text("Registro de consulta (Terapeuta / Paciente)") }, minLines = 5, colors = darkFieldColors(), modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                isLoading = true
                scope.launch {
                    val (rep, err) = repo.generateAmbientConsultation(transcript, patientName.ifBlank { "Paciente" })
                    isLoading = false
                    report = rep ?: err ?: "No se pudo generar el informe."
                }
            },
            enabled = !isLoading && consentChecked && transcript.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isLoading) CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            else Text("Generar Historia Clínica + SOAP", fontWeight = FontWeight.Bold)
        }
        if (report.isNotBlank()) {
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF121214)).border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RichMarkdownText(report, MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFEDEDED), lineHeight = 21.sp), Color(0xFFEDEDED), {})
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            clipboard.setText(AnnotatedString(report))
                            Toast.makeText(context, "Copiado", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        shape = CircleShape
                    ) { Text("Copiar", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = { exportClinicalPdfAndShare(context, "Historia Clínica · ${patientName.ifBlank { "Paciente" }}", report) },
                        shape = CircleShape,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) { Text("Exportar PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
