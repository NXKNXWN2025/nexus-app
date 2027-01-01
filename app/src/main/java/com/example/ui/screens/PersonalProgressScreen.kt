package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.example.ai.ChatViewModel
import com.example.database.DatabaseProvider
import com.example.ui.theme.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private data class JournalNote(
    val id: String,
    val timestamp: Long,
    val text: String
)

private data class MoodCheckIn(
    val dayKey: String,
    val dayLabel: String,
    val mood: String
)

private fun loadJournalNotes(prefs: android.content.SharedPreferences): List<JournalNote> {
    val raw = prefs.getString("journal_notes_json", null)
    if (!raw.isNullOrBlank()) {
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                JournalNote(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                    text = o.optString("text", "")
                )
            }.filter { it.text.isNotBlank() }.sortedByDescending { it.timestamp }
        } catch (_: Exception) { emptyList() }
    }
    val legacy = prefs.getStringSet("journal_entries", emptySet())?.toList().orEmpty()
    return legacy.mapIndexed { idx, txt ->
        JournalNote(UUID.randomUUID().toString(), System.currentTimeMillis() - idx * 1000L, txt)
    }
}

private fun saveJournalNotes(prefs: android.content.SharedPreferences, notes: List<JournalNote>) {
    val arr = JSONArray()
    notes.take(100).forEach { n ->
        arr.put(JSONObject().apply {
            put("id", n.id)
            put("timestamp", n.timestamp)
            put("text", n.text)
        })
    }
    prefs.edit().putString("journal_notes_json", arr.toString()).apply()
}

private fun loadMoodHistory(prefs: android.content.SharedPreferences): List<MoodCheckIn> {
    val raw = prefs.getString("mood_history_json", null) ?: return emptyList()
    return try {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            MoodCheckIn(
                dayKey = o.optString("dayKey", ""),
                dayLabel = o.optString("dayLabel", ""),
                mood = o.optString("mood", "")
            )
        }.filter { it.dayKey.isNotBlank() && it.mood.isNotBlank() }
    } catch (_: Exception) { emptyList() }
}

private fun saveMoodHistory(prefs: android.content.SharedPreferences, history: List<MoodCheckIn>) {
    val arr = JSONArray()
    history.take(14).forEach { m ->
        arr.put(JSONObject().apply {
            put("dayKey", m.dayKey)
            put("dayLabel", m.dayLabel)
            put("mood", m.mood)
        })
    }
    prefs.edit().putString("mood_history_json", arr.toString()).apply()
}

private val MOOD_OPTIONS = listOf(
    "En calma",
    "Bien",
    "Pensativo",
    "Cansado",
    "Ansioso",
    "Abrumado"
)

/**
 * Espacio Personal -> "Mi Progreso"
 * Diseñado específicamente para personas normales: lenguaje cálido, cero tecnicismos clínicos,
 * estética minimalista en negro y blanco estilo ChatGPT 5.
 */
@Composable
fun PersonalProgressScreen(
    chatViewModel: ChatViewModel
) {
    val context = LocalContext.current
    val strings = com.example.ui.i18n.LocalNexusStrings.current
    val db = remember { DatabaseProvider.getDatabase(context) }
    val dao = db.nexusDao()

    val memories by dao.getLongTermMemory().collectAsStateWithLifecycle(initialValue = emptyList())
    val people by dao.getRelationshipNodes().collectAsStateWithLifecycle(initialValue = emptyList())
    val chatThreads by chatViewModel.threads.collectAsStateWithLifecycle(initialValue = emptyList())

    val prefs = remember { context.getSharedPreferences("PersonalJournalPrefs", Context.MODE_PRIVATE) }
    val dayKeyFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val dayLabelFormat = remember { SimpleDateFormat("dd MMM", Locale("es", "ES")) }
    val todayKey = remember { dayKeyFormat.format(Date()) }
    val todayLabel = remember { dayLabelFormat.format(Date()) }

    var moodHistory by remember { mutableStateOf(loadMoodHistory(prefs)) }
    var todayMood by remember {
        mutableStateOf(
            moodHistory.firstOrNull { it.dayKey == todayKey }?.mood
                ?: prefs.getString("today_mood", "") ?: ""
        )
    }
    var newEntryText by remember { mutableStateOf("") }
    var journalNotes by remember { mutableStateOf(loadJournalNotes(prefs)) }

    val dateFormatter = remember { SimpleDateFormat("dd MMM · hh:mm a", Locale("es", "ES")) }

    fun saveEntry() {
        val trimmed = newEntryText.trim()
        if (trimmed.isEmpty()) return
        val note = JournalNote(UUID.randomUUID().toString(), System.currentTimeMillis(), trimmed)
        val updated = (listOf(note) + journalNotes).take(100)
        journalNotes = updated
        saveJournalNotes(prefs, updated)
        newEntryText = ""
    }

    fun deleteEntry(id: String) {
        val updated = journalNotes.filter { it.id != id }
        journalNotes = updated
        saveJournalNotes(prefs, updated)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Header limpio
        item {
            val strings = com.example.ui.i18n.LocalNexusStrings.current
            Column {
                Text(
                    text = strings.progressTitle,
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.5).sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = strings.progressSubtitle,
                    color = TextSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            }
        }

        // Check-in emocional de hoy
        item {
            ProgressHabitsAndHealthCard(
                langCode = com.example.ui.i18n.LocalNexusStrings.current.langCode,
                prefs = prefs
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0E0E0E))
                    .border(1.dp, Color(0xFF222222), RoundedCornerShape(16.dp))
                    .padding(18.dp)
            ) {
                Text(
                    text = strings.howDoYouFeel,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(strings.moodOptions) { mood ->
                        val selected = todayMood == mood
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (selected) Color.White else Color(0xFF1A1A1A))
                                .border(
                                    1.dp,
                                    if (selected) Color.White else Color(0xFF2C2C2C),
                                    RoundedCornerShape(20.dp)
                                )
                                .clickable {
                                    todayMood = mood
                                    prefs.edit().putString("today_mood", mood).apply()
                                    val updatedHistory = (listOf(MoodCheckIn(todayKey, todayLabel, mood)) +
                                        moodHistory.filter { it.dayKey != todayKey }).take(14)
                                    moodHistory = updatedHistory
                                    saveMoodHistory(prefs, updatedHistory)
                                }
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = mood,
                                color = if (selected) Color.Black else Color.White,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
                if (moodHistory.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(moodHistory.take(7)) { item ->
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF141414))
                                    .border(1.dp, Color(0xFF242424), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(item.dayLabel, color = TextTertiary, fontSize = 10.sp)
                                Text(item.mood, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }

        // Resumen simple (3 tarjetas minimalistas)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PersonalStatTile(
                    modifier = Modifier.weight(1f),
                    value = chatThreads.size.toString(),
                    label = strings.statChats
                )
                PersonalStatTile(
                    modifier = Modifier.weight(1f),
                    value = journalNotes.size.toString(),
                    label = strings.statNotes
                )
                PersonalStatTile(
                    modifier = Modifier.weight(1f),
                    value = memories.size.toString(),
                    label = strings.statMemories
                )
            }
        }

        // Resumen semanal automático de evolución emocional
        if (moodHistory.isNotEmpty()) {
            item {
                val recent = moodHistory.take(7)
                val dominant = recent.groupingBy { it.mood }.eachCount().maxByOrNull { it.value }?.key ?: recent.first().mood
                val stressedCount = recent.count {
                    val m = it.mood.lowercase()
                    m.contains("ansios") || m.contains("abrum") || m.contains("anxious") ||
                        m.contains("overwhelm") || m.contains("ängst") || m.contains("überford")
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0E0E0E))
                        .border(
                            1.dp,
                            if (stressedCount >= 3) ErrorColor.copy(alpha = 0.5f) else Color(0xFF222222),
                            RoundedCornerShape(16.dp)
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = com.example.ui.i18n.tr(
                            strings.langCode,
                            "Resumen de la semana",
                            "Weekly summary",
                            "Wochenübersicht",
                            "Résumé de la semaine",
                            "Resumo da semana",
                            "Riepilogo della settimana"
                        ),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = com.example.ui.i18n.tr(
                            strings.langCode,
                            "Registros recientes: ${recent.size} · Estado más frecuente: $dominant",
                            "Recent check-ins: ${recent.size} · Most frequent mood: $dominant",
                            "Aktuelle Einträge: ${recent.size} · Häufigste Stimmung: $dominant",
                            "Enregistrements récents : ${recent.size} · Humeur la plus fréquente : $dominant",
                            "Registros recentes: ${recent.size} · Humor mais frequente: $dominant",
                            "Registrazioni recenti: ${recent.size} · Umore più frequente: $dominant"
                        ),
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    if (stressedCount >= 3) {
                        Text(
                            text = com.example.ui.i18n.tr(
                                strings.langCode,
                                "Has registrado $stressedCount días de tensión o ansiedad reciente. Considera hacer 2 minutos de respiración 4-7-8 o contactar a alguien de tu Red de Apoyo.",
                                "You've logged $stressedCount days of recent tension or anxiety. Consider doing 2 minutes of 4-7-8 breathing or reaching out to someone in your Support Network.",
                                "Du hast kürzlich $stressedCount Tage mit Anspannung oder Angst eingetragen. Mach 2 Minuten 4-7-8-Atmung oder kontaktiere jemanden aus deinem Unterstützungsnetzwerk.",
                                "Vous avez enregistré $stressedCount jours de tension ou d'anxiété récemment. Pensez à faire 2 minutes de respiration 4-7-8 ou à contacter un proche de votre réseau de soutien.",
                                "Você registrou $stressedCount dias de tensão ou ansiedade recentemente. Considere fazer 2 minutos de respiração 4-7-8 ou entrar em contato com alguém da sua Rede de Apoio.",
                                "Hai registrato $stressedCount giorni di tensione o ansia recente. Valuta di fare 2 minuti di respirazione 4-7-8 o di contattare qualcuno della tua Rete di Supporto."
                            ),
                            color = ErrorColor,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        }

        // Diario personal
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0E0E0E))
                    .border(1.dp, Color(0xFF222222), RoundedCornerShape(16.dp))
                    .padding(18.dp)
            ) {
                Text(
                    text = strings.diaryTitle,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = strings.diarySub,
                    color = TextSecondary,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF161616))
                        .border(1.dp, Color(0xFF2A2A2A), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (newEntryText.isEmpty()) {
                            Text(
                                text = strings.diaryPlaceholder,
                                color = TextTertiary,
                                fontSize = 14.sp
                            )
                        }
                        BasicTextField(
                            value = newEntryText,
                            onValueChange = { newEntryText = it },
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp, lineHeight = 20.sp),
                            cursorBrush = SolidColor(Color.White),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (newEntryText.isNotBlank()) Color.White else Color(0xFF262626))
                            .clickable(enabled = newEntryText.isNotBlank()) { saveEntry() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Guardar nota",
                            tint = if (newEntryText.isNotBlank()) Color.Black else TextTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (journalNotes.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        journalNotes.take(10).forEach { note ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF141414))
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dateFormatter.format(Date(note.timestamp)),
                                        color = TextTertiary,
                                        fontSize = 11.sp
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = note.text,
                                        color = Color(0xFFE5E5E5),
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp
                                    )
                                }
                                IconButton(
                                    onClick = { deleteEntry(note.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Eliminar nota",
                                        tint = TextTertiary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Lo que Nexus recuerda de ti
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0E0E0E))
                    .border(1.dp, Color(0xFF222222), RoundedCornerShape(16.dp))
                    .padding(18.dp)
            ) {
                Text(
                    text = strings.memoriesTitle,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = strings.memoriesSub,
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(12.dp))
                if (memories.isEmpty()) {
                    Text(
                        text = strings.memoriesEmpty,
                        color = TextTertiary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        memories.take(6).forEach { mem ->
                            Text(
                                text = "• ${mem.content}",
                                color = Color(0xFFE5E5E5),
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }
            }
        }

        // Personas importantes mencionadas
        if (people.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0E0E0E))
                        .border(1.dp, Color(0xFF222222), RoundedCornerShape(16.dp))
                        .padding(18.dp)
                ) {
                    Text(
                        text = strings.peopleTitle,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(people.take(10)) { node ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color(0xFF181818))
                                    .border(1.dp, Color(0xFF2A2A2A), RoundedCornerShape(20.dp))
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = node.name,
                                    color = Color.White,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun PersonalStatTile(
    modifier: Modifier = Modifier,
    value: String,
    label: String
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0E0E0E))
            .border(1.dp, Color(0xFF222222), RoundedCornerShape(14.dp))
            .padding(vertical = 14.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = TextSecondary,
            fontSize = 11.sp,
            maxLines = 1
        )
    }
}


@Composable
private fun ProgressHabitsAndHealthCard(
    langCode: String,
    prefs: android.content.SharedPreferences
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val habits = remember { com.example.clinical.HabitsStore.load(context) }
    val today = remember { com.example.clinical.HabitsStore.todayKey() }
    val doneCount = habits.count { it.completedDates.contains(today) }
    val ratio = if (habits.isEmpty()) 0f else doneCount.toFloat() / habits.size.toFloat()

    val healthMgr = remember { com.example.clinical.HealthConnectManager(context) }
    val healthAvailable = remember { healthMgr.isAvailable() }
    var healthSummary by remember { mutableStateOf(prefs.getString("health_connect_summary", "").orEmpty()) }
    var isRefreshing by remember { mutableStateOf(false) }

    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.health.connect.client.PermissionController.createRequestPermissionResultContract()
    ) {
        scope.launch {
            isRefreshing = true
            val snap = healthMgr.readSnapshot()
            if (snap != null) {
                healthSummary = snap.summary
                prefs.edit().putString("health_connect_summary", snap.summary).apply()
            }
            isRefreshing = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0E0E0E))
            .border(1.dp, Color(0xFF222222), RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = com.example.ui.i18n.tr(langCode, "HÁBITOS HOY", "HABITS TODAY", "GEWOHNHEITEN", "HABITUDES", "HÁBITOS HOJE", "ABITUDINI OGGI"),
                color = Color.Gray,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Text(
                text = "$doneCount/${habits.size}",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF202020))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White)
            )
        }

        if (healthAvailable) {
            HorizontalDivider(color = Color(0xFF222222), thickness = 0.8.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = com.example.ui.i18n.tr(langCode, "SALUD DEL DISPOSITIVO", "DEVICE HEALTH", "GERÄTEGESUNDHEIT", "SANTÉ", "SAÚDE", "SALUTE"),
                        color = Color.Gray,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = healthSummary.ifBlank {
                            com.example.ui.i18n.tr(
                                langCode,
                                "Conecta sueño, pulso y pasos",
                                "Connect sleep, HR and steps",
                                "Schlaf, Puls & Schritte verbinden",
                                "Connecter sommeil, FC et pas",
                                "Conecte sono, pulso e passos",
                                "Connetti sonno, FC e passi"
                            )
                        },
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.sp
                    )
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White)
                        .clickable(enabled = !isRefreshing) {
                            scope.launch {
                                val perms = healthMgr.getRequiredPermissions()
                                runCatching {
                                    permissionLauncher.launch(perms)
                                }.onFailure {
                                    val snap = healthMgr.readSnapshot()
                                    if (snap != null) {
                                        healthSummary = snap.summary
                                        prefs.edit().putString("health_connect_summary", snap.summary).apply()
                                    }
                                }
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (isRefreshing) "..."
                        else com.example.ui.i18n.tr(langCode, "Conectar", "Connect", "Verbinden", "Connecter", "Conectar", "Connetti"),
                        color = Color.Black,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
