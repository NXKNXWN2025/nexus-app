package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private data class SupportContact(
    val id: String,
    val name: String,
    val relation: String,
    val phone: String,
    val photoUri: String = "",
    val pendingIssues: List<String> = emptyList()
)

private val RELATION_PRESETS = listOf(
    "Psicólogo/a",
    "Pareja",
    "Familiar",
    "Amigo/a",
    "Médico/a",
    "Otro"
)

private fun loadSupportContacts(prefs: android.content.SharedPreferences): List<SupportContact> {
    val raw = prefs.getString("support_contacts_json", null)
    if (!raw.isNullOrBlank()) {
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val phone = obj.optString("phone", "").trim()
                if (phone.isBlank()) return@mapNotNull null
                val issuesArr = obj.optJSONArray("pendingIssues")
                val issuesList = mutableListOf<String>()
                if (issuesArr != null) {
                    for (j in 0 until issuesArr.length()) {
                        val item = issuesArr.optString(j, "").trim()
                        if (item.isNotBlank()) issuesList.add(item)
                    }
                }
                SupportContact(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    name = obj.optString("name", "Contacto cercano").trim(),
                    relation = obj.optString("relation", "Cercano").trim(),
                    phone = phone,
                    photoUri = obj.optString("photoUri", "").trim(),
                    pendingIssues = issuesList
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
    // Migración automática de contacto único anterior si existía
    val legacyPhone = prefs.getString("trusted_phone", "")?.trim().orEmpty()
    if (legacyPhone.isNotBlank()) {
        val legacyName = prefs.getString("trusted_name", "")?.trim().orEmpty().ifBlank { "Persona de confianza" }
        return listOf(SupportContact(UUID.randomUUID().toString(), legacyName, "Cercano", legacyPhone))
    }
    return emptyList()
}

private fun saveSupportContacts(prefs: android.content.SharedPreferences, contacts: List<SupportContact>) {
    val arr = JSONArray()
    contacts.forEach { c ->
        arr.put(JSONObject().apply {
            put("id", c.id)
            put("name", c.name)
            put("relation", c.relation)
            put("phone", c.phone)
            put("photoUri", c.photoUri)
            val issuesArr = JSONArray()
            c.pendingIssues.forEach { issuesArr.put(it) }
            put("pendingIssues", issuesArr)
        })
    }
    prefs.edit().putString("support_contacts_json", arr.toString()).apply()
}

private data class BreathingProtocol(
    val id: String,
    val name: String,
    val subtitle: String,
    val inhaleSec: Int,
    val holdSec: Int,
    val exhaleSec: Int,
    val pauseSec: Int = 0
)

private val BREATHING_PROTOCOLS = listOf(
    BreathingProtocol("4-7-8", "Calma rápida (4-7-8)", "Reduce activación ansiosa y prepara el sueño", 4, 7, 8, 0),
    BreathingProtocol("4-4-4-4", "Respiración cuadrada (4-4-4-4)", "Estabiliza el pulso en momentos de estrés", 4, 4, 4, 4),
    BreathingProtocol("5-5", "Equilibrio (5-5)", "Respiración lenta y continua para recuperar foco", 5, 0, 5, 0)
)

private val GROUNDING_STEPS = listOf(
    "5 cosas que puedes VER ahora mismo a tu alrededor",
    "4 cosas que puedes TOCAR (tu ropa, la silla, la mesa, tus manos)",
    "3 sonidos que puedes ESCUCHAR en este momento",
    "2 olores que puedas PERCIBIR (o 2 aromas que te gusten)",
    "1 cosa que puedas SABOREAR o una sensación agradable en tu cuerpo"
)

/**
 * Espacio Personal -> "Bienestar"
 * Herramientas prácticas y basadas en evidencia para personas que necesitan calma,
 * claridad mental o apoyo inmediato. Estética minimalista en negro y blanco.
 */
@Composable
fun PersonalWellnessScreen(
    onSendToChat: (String) -> Unit,
    onStartContactTherapy: (name: String, relation: String, pendingIssues: List<String>) -> Unit = { name, relation, issues ->
        val block = issues.joinToString("\n")
        onSendToChat("Quiero trabajar en terapia mi relación con $name ($relation). $block")
    }
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("PersonalWellnessPrefs", Context.MODE_PRIVATE) }
    val strings = com.example.ui.i18n.LocalNexusStrings.current

    // 1. Respiración guiada
    var selectedProtocol by remember { mutableStateOf(BREATHING_PROTOCOLS.first()) }
    var isBreathingActive by remember { mutableStateOf(false) }
    var currentPhase by remember(strings.langCode) { mutableStateOf(strings.breathingReady) }
    var phaseSecondsLeft by remember { mutableIntStateOf(0) }
    var targetScale by remember { mutableFloatStateOf(0.72f) }

    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
        label = "breathScale"
    )

    LaunchedEffect(isBreathingActive, selectedProtocol, strings.langCode) {
        if (!isBreathingActive) {
            currentPhase = strings.breathingReady
            phaseSecondsLeft = 0
            targetScale = 0.72f
            return@LaunchedEffect
        }
        val p = selectedProtocol
        while (isBreathingActive) {
            currentPhase = strings.breathingInhale
            targetScale = 1.0f
            for (s in p.inhaleSec downTo 1) {
                phaseSecondsLeft = s
                delay(1000L)
            }
            if (p.holdSec > 0) {
                currentPhase = strings.breathingHold
                for (s in p.holdSec downTo 1) {
                    phaseSecondsLeft = s
                    delay(1000L)
                }
            }
            currentPhase = strings.breathingExhale
            targetScale = 0.68f
            for (s in p.exhaleSec downTo 1) {
                phaseSecondsLeft = s
                delay(1000L)
            }
            if (p.pauseSec > 0) {
                currentPhase = strings.breathingPause
                for (s in p.pauseSec downTo 1) {
                    phaseSecondsLeft = s
                    delay(1000L)
                }
            }
        }
    }

    // 2. Grounding 5-4-3-2-1
    var groundingChecked by remember { mutableStateOf(setOf<Int>()) }

    // 3. Desarmar un pensamiento
    var worryText by remember { mutableStateOf("") }
    var reframeText by remember { mutableStateOf("") }

    // 4. Red de apoyo (múltiples contactos cercanos: psicólogo, pareja, familiar, amigo...)
    var supportContacts by remember { mutableStateOf(loadSupportContacts(prefs)) }
    var editingContact by remember { mutableStateOf<SupportContact?>(null) }
    var showContactDialog by remember { mutableStateOf(false) }
    var therapyContact by remember { mutableStateOf<SupportContact?>(null) }
    var photoTargetContactId by remember { mutableStateOf<String?>(null) }

    // Selector rápido de foto desde galería al tocar el avatar del contacto
    val contactAvatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val targetId = photoTargetContactId ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            try {
                val avatarDir = java.io.File(context.filesDir, "support_avatars").apply { mkdirs() }
                val avatarFile = java.io.File(avatarDir, "${targetId}_${System.currentTimeMillis()}.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    avatarFile.outputStream().use { output -> input.copyTo(output) }
                }
                if (avatarFile.exists() && avatarFile.length() > 0L) {
                    val updated = supportContacts.map { c ->
                        if (c.id == targetId) c.copy(photoUri = avatarFile.absolutePath) else c
                    }
                    supportContacts = updated
                    saveSupportContacts(prefs, updated)
                    Toast.makeText(context, "Foto de perfil actualizada", Toast.LENGTH_SHORT).show()
                }
            } catch (_: Exception) {
                Toast.makeText(context, "No se pudo guardar la foto", Toast.LENGTH_SHORT).show()
            }
        }
        photoTargetContactId = null
    }

    // Helper para extraer la foto real en HD del contacto usando 3 niveles de respaldo
    fun extractContactPhotoToFile(contactId: Long, lookupKey: String?, rawPhotoUri: String, targetId: String): String {
        val avatarDir = java.io.File(context.filesDir, "support_avatars").apply { mkdirs() }
        val avatarFile = java.io.File(avatarDir, "${targetId}_${System.currentTimeMillis()}.jpg")
        val resolver = context.contentResolver
        val lookupUri = if (contactId > 0L && !lookupKey.isNullOrBlank()) {
            ContactsContract.Contacts.getLookupUri(contactId, lookupKey)
        } else if (contactId > 0L) {
            android.content.ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
        } else null

        val stream: java.io.InputStream? = try {
            (if (lookupUri != null) ContactsContract.Contacts.openContactPhotoInputStream(resolver, lookupUri, true) else null)
                ?: (if (lookupUri != null) ContactsContract.Contacts.openContactPhotoInputStream(resolver, lookupUri, false) else null)
                ?: (if (rawPhotoUri.isNotBlank()) resolver.openInputStream(Uri.parse(rawPhotoUri)) else null)
        } catch (_: Exception) {
            try {
                if (rawPhotoUri.isNotBlank()) resolver.openInputStream(Uri.parse(rawPhotoUri)) else null
            } catch (_: Exception) { null }
        }

        if (stream != null) {
            try {
                stream.use { input ->
                    avatarFile.outputStream().use { output -> input.copyTo(output) }
                }
                if (avatarFile.exists() && avatarFile.length() > 0L) {
                    return avatarFile.absolutePath
                }
            } catch (_: Exception) {}
        }
        return ""
    }

    // Auto-sincroniza fotos de contactos guardados que aún no tenían foto (si ya hay permiso READ_CONTACTS)
    LaunchedEffect(Unit) {
        val hasContactsPerm = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.READ_CONTACTS
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (hasContactsPerm && supportContacts.any { it.photoUri.isBlank() || !java.io.File(it.photoUri).exists() }) {
            var changed = false
            val refreshed = supportContacts.map { c ->
                val hasValidFile = c.photoUri.isNotBlank() && java.io.File(c.photoUri).exists()
                if (hasValidFile || c.phone.isBlank()) c else {
                    var newPath = ""
                    try {
                        val lookup = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(c.phone))
                        context.contentResolver.query(
                            lookup,
                            arrayOf(
                                ContactsContract.PhoneLookup._ID,
                                ContactsContract.PhoneLookup.LOOKUP_KEY,
                                ContactsContract.PhoneLookup.PHOTO_URI,
                                ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI
                            ),
                            null, null, null
                        )?.use { cur ->
                            if (cur.moveToFirst()) {
                                val cid = cur.getLong(0)
                                val lkey = cur.getString(1)
                                val pUri = cur.getString(2)?.trim().orEmpty().ifBlank { cur.getString(3)?.trim().orEmpty() }
                                newPath = extractContactPhotoToFile(cid, lkey, pUri, c.id)
                            }
                        }
                    } catch (_: Exception) {}
                    if (newPath.isNotBlank()) {
                        changed = true
                        c.copy(photoUri = newPath)
                    } else c
                }
            }
            if (changed) {
                supportContacts = refreshed
                saveSupportContacts(prefs, refreshed)
            }
        }
    }

    // Selector automático nativo de la agenda de contactos del teléfono (con foto de perfil real en HD)
    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val contactUri = result.data?.data ?: return@rememberLauncherForActivityResult
            try {
                val projection = arrayOf(
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
                    ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI
                )
                context.contentResolver.query(contactUri, projection, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                        val lookupIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
                        val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                        val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                        val fullPhotoIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
                        val thumbIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)
                        val contactId = if (idIdx >= 0) cursor.getLong(idIdx) else -1L
                        val lookupKey = if (lookupIdx >= 0) cursor.getString(lookupIdx) else null
                        val pickedName = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim().orEmpty() else ""
                        val pickedPhone = if (numIdx >= 0) cursor.getString(numIdx)?.trim().orEmpty() else ""
                        val fullPhoto = if (fullPhotoIdx >= 0) cursor.getString(fullPhotoIdx)?.trim().orEmpty() else ""
                        val thumbPhoto = if (thumbIdx >= 0) cursor.getString(thumbIdx)?.trim().orEmpty() else ""
                        val rawPhotoUri = fullPhoto.ifBlank { thumbPhoto }

                        if (pickedPhone.isNotBlank()) {
                            val newId = UUID.randomUUID().toString()
                            val savedPhotoPath = extractContactPhotoToFile(contactId, lookupKey, rawPhotoUri, newId)
                            val newContact = SupportContact(
                                id = newId,
                                name = pickedName.ifBlank { pickedPhone },
                                relation = "Cercano",
                                phone = pickedPhone,
                                photoUri = savedPhotoPath
                            )
                            val updated = supportContacts + newContact
                            supportContacts = updated
                            saveSupportContacts(prefs, updated)
                            Toast.makeText(context, "${newContact.name} añadido a tu red de apoyo", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Este contacto no tiene número de teléfono", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            } catch (_: Exception) {
                Toast.makeText(context, "No se pudo leer el contacto seleccionado", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun openContactPickerIntent() {
        try {
            val intent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
            contactPickerLauncher.launch(intent)
        } catch (_: Exception) {
            editingContact = null
            showContactDialog = true
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        openContactPickerIntent()
    }

    fun launchNativeContactPicker() {
        val hasPerm = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.READ_CONTACTS
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            openContactPickerIntent()
        } else {
            contactsPermissionLauncher.launch(android.Manifest.permission.READ_CONTACTS)
        }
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Cabecera
        item {
            val strings = com.example.ui.i18n.LocalNexusStrings.current
            Column {
                Text(
                    text = strings.wellnessTitle,
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.5).sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = strings.wellnessSubtitle,
                    color = TextSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            }
        }

        // Herramientas Inteligentes Personal / Free (#3, #4, #5)
        item {
            var activeFreeTool by remember { mutableStateOf<String?>(null) }
            if (activeFreeTool != null) {
                androidx.compose.ui.window.Dialog(
                    onDismissRequest = { activeFreeTool = null },
                    properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    when (activeFreeTool) {
                        "DECISION" -> HardDecisionScreen(onBack = { activeFreeTool = null })
                        "VOICE_PLAN" -> VoiceToPlanScreen(onBack = { activeFreeTool = null })
                        "MEMORY" -> PersonalMemoryManagerScreen(onBack = { activeFreeTool = null })
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple("DECISION", "Decisión Difícil · Puntos Ciegos", "Análisis honesto de sesgos, riesgos y 2 caminos en 10s"),
                    Triple("VOICE_PLAN", "Voz Desordenada → Plan Claro", "Transcribe automáticamente lo que dices y ordena tus pasos"),
                    Triple("MEMORY", "Memoria Personal de Nexus", "Revisa, añade o borra lo que Nexus recuerda entre chats")
                ).forEach { (id, title, sub) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SurfaceCard)
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                            .clickable { activeFreeTool = id }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(2.dp))
                            Text(sub, color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // 0. LABORATORIO PSICOLÓGICO AVANZADO (Pánico 1-Toque, Analizar Chats, Roleplay, Genograma, TCC, Historia, Cápsulas)
        item {
            val isPrem = remember {
                com.example.util.SecurePreferencesHelper.getPrefs(context, "NexusSubscriptionPrefs")
                    .getBoolean("is_premium", false)
            }
            com.example.clinical.NexusAdvancedLabSection(isPremium = isPrem)
        }

        // 1. RESPIRACIÓN GUIADA REAL
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.breathingTitle, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(selectedProtocol.id, color = TextSecondary, fontSize = 12.sp)
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BREATHING_PROTOCOLS.forEach { protocol ->
                        val sel = selectedProtocol.id == protocol.id
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (sel) Color.White else SurfaceElevated)
                                .border(1.dp, if (sel) Color.White else BorderColor, RoundedCornerShape(10.dp))
                                .clickable {
                                    isBreathingActive = false
                                    selectedProtocol = protocol
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = protocol.id,
                                color = if (sel) Color.Black else TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))

                Box(
                    modifier = Modifier.size(164.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .scale(animatedScale)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.5.dp, Color.White.copy(alpha = 0.65f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = currentPhase,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (isBreathingActive && phaseSecondsLeft > 0) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${phaseSecondsLeft}s",
                                    color = TextSecondary,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = NexusMono
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = { isBreathingActive = !isBreathingActive },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isBreathingActive) SurfaceElevated else Color.White,
                        contentColor = if (isBreathingActive) Color.White else Color.Black
                    )
                ) {
                    Text(
                        text = if (isBreathingActive) strings.breathingStop else strings.breathingStart,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }

        // 2. ANCLAJE 5-4-3-2-1 (PARA ANSIEDAD AGUDA)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.groundingTitle, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(strings.groundingSub, color = TextSecondary, fontSize = 12.sp)
                    }
                    if (groundingChecked.isNotEmpty()) {
                        Text(
                            text = strings.reset,
                            color = TextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.clickable { groundingChecked = emptySet() }
                        )
                    }
                }

                strings.groundingSteps.forEachIndexed { idx, stepText ->
                    val checked = idx in groundingChecked
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (checked) SurfaceElevated else Color(0xFF0A0A0A))
                            .border(1.dp, if (checked) Color.White.copy(alpha = 0.5f) else BorderColor, RoundedCornerShape(12.dp))
                            .clickable {
                                groundingChecked = if (checked) groundingChecked - idx else groundingChecked + idx
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = {
                                groundingChecked = if (checked) groundingChecked - idx else groundingChecked + idx
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = Color.White,
                                checkmarkColor = Color.Black,
                                uncheckedColor = TextTertiary
                            )
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stepText,
                            color = if (checked) TextSecondary else Color.White,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                }

                if (groundingChecked.size == strings.groundingSteps.size) {
                    Text(
                        text = strings.groundingDone,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // 3. DESARMAR UN PENSAMIENTO (REESTRUCTURACIÓN SIMPLE)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(strings.reframeTitle, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = strings.reframeSub,
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                OutlinedTextField(
                    value = worryText,
                    onValueChange = { worryText = it },
                    label = { Text(strings.reframeField1) },
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reframeText,
                    onValueChange = { reframeText = it },
                    label = { Text(strings.reframeField2) },
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        val prompt = buildString {
                            append("Quiero trabajar este pensamiento que me preocupa: \"$worryText\". ")
                            if (reframeText.isNotBlank()) {
                                append("Una perspectiva más amable que pensé es: \"$reframeText\". ")
                            }
                            append("Ayúdame a verlo con calma y claridad.")
                        }
                        worryText = ""
                        reframeText = ""
                        onSendToChat(prompt)
                    },
                    enabled = worryText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color.Black,
                        disabledContainerColor = SurfaceElevated,
                        disabledContentColor = TextTertiary
                    )
                ) {
                    Text(strings.reframeTalkButton, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }

        // 4. RED DE APOYO (CONTACTOS CERCANOS)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.supportNetworkTitle, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = strings.supportNetworkSub,
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White)
                            .clickable { launchNativeContactPicker() }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(strings.addContact, color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (supportContacts.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0A0A0A))
                            .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.supportEmpty,
                            color = TextSecondary,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                        Button(
                            onClick = { launchNativeContactPicker() },
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                        ) {
                            Icon(Icons.Outlined.Contacts, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(com.example.ui.i18n.tr(strings.langCode, "Elegir de mis contactos", "Choose from contacts", "Aus Kontakten wählen", "Choisir dans les contacts", "Escolher dos contatos", "Scegli dai contatti"), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0A0A0A))
                            .border(1.dp, Color(0xFF1F1F1F), RoundedCornerShape(14.dp))
                    ) {
                        supportContacts.forEachIndexed { contactIndex, contact ->
                            val avatarFile = remember(contact.photoUri) {
                                if (contact.photoUri.isNotBlank()) java.io.File(contact.photoUri).takeIf { it.exists() } else null
                            }
                            val initials = remember(contact.name) {
                                contact.name.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("").ifBlank { "C" }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { therapyContact = contact }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Avatar circular exacto estilo WhatsApp (48.dp) — tocar para actualizar foto
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF1E1E20))
                                        .border(1.dp, Color(0xFF2F2F33), CircleShape)
                                        .clickable {
                                            photoTargetContactId = contact.id
                                            contactAvatarPicker.launch(
                                                androidx.activity.result.PickVisualMediaRequest(
                                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                                )
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (avatarFile != null) {
                                        coil.compose.AsyncImage(
                                            model = avatarFile,
                                            contentDescription = contact.name,
                                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                        )
                                    } else {
                                        Text(initials, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                Spacer(Modifier.width(12.dp))

                                // Texto limpio y ordenado (sin badges apretados)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = contact.name,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                    val displayRelation = if (contact.relation.equals("Cercano", ignoreCase = true)) {
                                        com.example.ui.i18n.tr(strings.langCode, "Cercano", "Close contact", "Vertrauensperson", "Proche", "Próximo", "Contatto vicino")
                                    } else contact.relation
                                    Text(
                                        text = "$displayRelation · ${contact.phone}",
                                        color = TextSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                    if (contact.pendingIssues.isNotEmpty()) {
                                        Text(
                                            text = com.example.ui.i18n.tr(
                                                strings.langCode,
                                                "${contact.pendingIssues.size} pendiente(s) en terapia",
                                                "${contact.pendingIssues.size} pending in therapy",
                                                "${contact.pendingIssues.size} offen in Therapie",
                                                "${contact.pendingIssues.size} en attente en thérapie",
                                                "${contact.pendingIssues.size} pendente(s) em terapia",
                                                "${contact.pendingIssues.size} in sospeso in terapia"
                                            ),
                                            color = Color.White.copy(alpha = 0.72f),
                                            fontSize = 11.sp,
                                            maxLines = 1
                                        )
                                    }
                                }

                                Spacer(Modifier.width(8.dp))

                                // Acciones limpias: Terapia (blanco) + WhatsApp + Llamar
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                            .clickable { therapyContact = contact },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Outlined.Psychology, contentDescription = "Terapia", tint = Color.Black, modifier = Modifier.size(18.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF1F1F22))
                                            .clickable {
                                                try {
                                                    val digits = contact.phone.filter { it.isDigit() }
                                                    val msg = Uri.encode("Hola ${contact.name}, ¿tienes un momento para hablar?")
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits?text=$msg")))
                                                } catch (_: Exception) {
                                                    Toast.makeText(context, "No se pudo abrir WhatsApp", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Outlined.Chat, contentDescription = "WhatsApp", tint = Color.White, modifier = Modifier.size(17.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF1F1F22))
                                            .clickable {
                                                editingContact = contact
                                                showContactDialog = true
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Outlined.MoreVert, contentDescription = "Opciones", tint = TextSecondary, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                            if (contactIndex < supportContacts.lastIndex) {
                                HorizontalDivider(
                                    color = Color(0xFF1B1B1E),
                                    thickness = 0.6.dp,
                                    modifier = Modifier.padding(start = 74.dp, end = 14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            HabitsTrackerSection(langCode = com.example.ui.i18n.LocalNexusStrings.current.langCode)
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showContactDialog) {
        val current = editingContact
        var nameDraft by remember(current) { mutableStateOf(current?.name ?: "") }
        var relationDraft by remember(current) { mutableStateOf(current?.relation ?: RELATION_PRESETS.first()) }
        var phoneDraft by remember(current) { mutableStateOf(current?.phone ?: "") }

        AlertDialog(
            onDismissRequest = { showContactDialog = false },
            containerColor = SurfaceCard,
            shape = RoundedCornerShape(18.dp),
            title = {
                Text(
                    text = if (current == null) "Agregar contacto cercano" else "Editar contacto",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        label = { Text(com.example.ui.i18n.tr(strings.langCode, "Nombre", "Name", "Name", "Nom", "Nome", "Nome")) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(com.example.ui.i18n.tr(strings.langCode, "Relación", "Relation", "Beziehung", "Relation", "Relação", "Relazione"), color = TextSecondary, fontSize = 12.sp)
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(RELATION_PRESETS.size) { idx ->
                            val rel = RELATION_PRESETS[idx]
                            val sel = relationDraft.equals(rel, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (sel) Color.White else SurfaceElevated)
                                    .border(1.dp, if (sel) Color.White else BorderColor, RoundedCornerShape(16.dp))
                                    .clickable { relationDraft = rel }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = rel,
                                    color = if (sel) Color.Black else Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = phoneDraft,
                        onValueChange = { phoneDraft = it },
                        label = { Text(com.example.ui.i18n.tr(strings.langCode, "Teléfono", "Phone", "Telefon", "Téléphone", "Telefone", "Telefono")) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (current != null) {
                        TextButton(
                            onClick = {
                                val updated = supportContacts.filter { it.id != current.id }
                                supportContacts = updated
                                saveSupportContacts(prefs, updated)
                                showContactDialog = false
                                Toast.makeText(context, "Contacto eliminado", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(com.example.ui.i18n.tr(strings.langCode, "Eliminar contacto", "Remove contact", "Kontakt entfernen", "Supprimer le contact", "Remover contato", "Elimina contatto"), color = ErrorColor, fontSize = 13.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanName = nameDraft.trim()
                        val cleanPhone = phoneDraft.trim()
                        if (cleanName.isBlank() || cleanPhone.isBlank()) {
                            Toast.makeText(context, "Ingresa nombre y teléfono", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val updated = if (current == null) {
                            supportContacts + SupportContact(
                                id = UUID.randomUUID().toString(),
                                name = cleanName,
                                relation = relationDraft.trim().ifBlank { "Cercano" },
                                phone = cleanPhone
                            )
                        } else {
                            supportContacts.map {
                                if (it.id == current.id) it.copy(
                                    name = cleanName,
                                    relation = relationDraft.trim().ifBlank { "Cercano" },
                                    phone = cleanPhone
                                ) else it
                            }
                        }
                        supportContacts = updated
                        saveSupportContacts(prefs, updated)
                        showContactDialog = false
                        Toast.makeText(context, "Contacto guardado", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) { Text(com.example.ui.i18n.tr(strings.langCode, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva"), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showContactDialog = false }) { Text(com.example.ui.i18n.tr(strings.langCode, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), color = TextSecondary) }
            }
        )
    }

    // Diálogo: Terapia interpersonal y lista de situaciones pendientes con un contacto cercano
    therapyContact?.let { activeContact ->
        val latestContact = supportContacts.find { it.id == activeContact.id } ?: activeContact
        var newIssueDraft by remember(latestContact.id) { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { therapyContact = null },
            containerColor = SurfaceCard,
            shape = RoundedCornerShape(18.dp),
            title = {
                Column {
                    Text(
                        text = "${com.example.ui.i18n.tr(strings.langCode, "Terapia con", "Therapy with", "Therapie mit", "Thérapie avec", "Terapia com", "Terapia con")} ${latestContact.name}",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    Text(
                        text = "${latestContact.relation} · ${com.example.ui.i18n.tr(strings.langCode, "Situaciones pendientes por resolver", "Pending items to resolve", "Offene Situationen", "Situations en attente", "Situações pendentes", "Situazioni in sospeso")}",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = com.example.ui.i18n.tr(strings.langCode, "Anota lo que te ha molestado o tienes pendiente hablar con ${latestContact.name}. Puedes marcarlo como resuelto o evaluarlo en terapia con Nexus.", "Note what bothered you or remains unresolved with ${latestContact.name}. Mark it resolved or explore it with Nexus.", "Notiere, was dich bei ${latestContact.name} beschäftigt. Markiere es als gelöst oder besprich es mit Nexus.", "Notez ce qui vous a affecté avec ${latestContact.name}. Marquez-le résolu ou explorez-le avec Nexus.", "Anote o que incomodou ou está pendente com ${latestContact.name}. Marque como resolvido ou trabalhe com o Nexus.", "Annota ciò che ti ha turbato con ${latestContact.name}. Segnalo come risolto o affrontalo con Nexus."),
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newIssueDraft,
                            onValueChange = { newIssueDraft = it },
                            placeholder = { Text(com.example.ui.i18n.tr(strings.langCode, "Ej. Me molestó cuando...", "E.g. It bothered me when...", "Z.B. Mich hat gestört, als...", "Ex. Cela m'a gêné quand...", "Ex. Fiquei chateado quando...", "Es. Mi ha dato fastidio quando..."), fontSize = 12.sp, color = TextTertiary) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (newIssueDraft.isNotBlank()) Color.White else SurfaceElevated)
                                .clickable(enabled = newIssueDraft.isNotBlank()) {
                                    val clean = newIssueDraft.trim()
                                    val updated = supportContacts.map { c ->
                                        if (c.id == latestContact.id) c.copy(pendingIssues = c.pendingIssues + clean) else c
                                    }
                                    supportContacts = updated
                                    saveSupportContacts(prefs, updated)
                                    newIssueDraft = ""
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.Add,
                                contentDescription = "Agregar situación",
                                tint = if (newIssueDraft.isNotBlank()) Color.Black else TextTertiary
                            )
                        }
                    }

                    if (latestContact.pendingIssues.isEmpty()) {
                        Text(
                            text = com.example.ui.i18n.tr(strings.langCode, "No tienes situaciones pendientes anotadas todavía.", "No pending situations noted yet.", "Noch keine offenen Situationen notiert.", "Aucune situation en attente notée.", "Nenhuma situação pendente anotada.", "Nessuna situazione in sospeso."),
                            color = TextTertiary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            latestContact.pendingIssues.forEachIndexed { idx, issue ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF0E0E0E))
                                        .border(1.dp, BorderColor, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${idx + 1}. $issue",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = com.example.ui.i18n.tr(strings.langCode, "Resuelto", "Resolved", "Gelöst", "Résolu", "Resolvido", "Risolto"),
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xFF222222))
                                            .clickable {
                                                val updated = supportContacts.map { c ->
                                                    if (c.id == latestContact.id) {
                                                        c.copy(pendingIssues = c.pendingIssues.filterIndexed { i, _ -> i != idx })
                                                    } else c
                                                }
                                                supportContacts = updated
                                                saveSupportContacts(prefs, updated)
                                                Toast.makeText(context, "Marcado como resuelto", Toast.LENGTH_SHORT).show()
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        therapyContact = null
                        onStartContactTherapy(latestContact.name, latestContact.relation, latestContact.pendingIssues)
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) {
                    Text(com.example.ui.i18n.tr(strings.langCode, "Abrir chat de terapia", "Open therapy chat", "Therapie-Chat öffnen", "Ouvrir le chat thérapie", "Abrir chat de terapia", "Apri chat di terapia"), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { therapyContact = null }) { Text(com.example.ui.i18n.tr(strings.langCode, "Cerrar", "Close", "Schließen", "Fermer", "Fechar", "Chiudi"), color = TextSecondary) }
            }
        )
    }
}


@Composable
private fun HabitsTrackerSection(langCode: String) {
    val context = LocalContext.current
    var habits by remember { mutableStateOf(com.example.clinical.HabitsStore.load(context)) }
    var showAddDialog by remember { mutableStateOf(false) }
    var newHabitTitle by remember { mutableStateOf("") }
    val today = remember { com.example.clinical.HabitsStore.todayKey() }
    val dayKeys = remember { com.example.clinical.HabitsStore.last7DayKeys() }
    val doneCount = habits.count { it.completedDates.contains(today) }
    val ratio = if (habits.isEmpty()) 0f else doneCount.toFloat() / habits.size.toFloat()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0E0E0E))
            .border(1.dp, Color(0xFF242424), RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = com.example.ui.i18n.tr(
                        langCode,
                        "Hábitos y medicación diaria",
                        "Daily habits & medication",
                        "Gewohnheiten & Medikamente",
                        "Habitudes & traitement",
                        "Hábitos e medicação",
                        "Abitudini e farmaci"
                    ),
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "$doneCount/${habits.size} " + com.example.ui.i18n.tr(
                        langCode,
                        "completados hoy",
                        "completed today",
                        "heute erledigt",
                        "complétés aujourd'hui",
                        "concluídos hoje",
                        "completati oggi"
                    ),
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White)
                    .clickable {
                        newHabitTitle = ""
                        showAddDialog = true
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    text = "+ " + com.example.ui.i18n.tr(langCode, "Añadir", "Add", "Neu", "Ajouter", "Add", "Aggiungi"),
                    color = Color.Black,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF222222))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White)
            )
        }

        habits.forEach { habit ->
            val isDone = habit.completedDates.contains(today)
            val streak = com.example.clinical.HabitsStore.streakDays(habit)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF151515))
                    .border(1.dp, if (isDone) Color.White.copy(alpha = 0.35f) else Color(0xFF232323), RoundedCornerShape(12.dp))
                    .clickable {
                        habits = com.example.clinical.HabitsStore.toggleToday(context, habit.id)
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (isDone) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isDone) Color.White else Color.Gray,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = habit.title,
                        color = if (isDone) Color.Gray else Color.White,
                        fontSize = 13.sp,
                        maxLines = 1
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        dayKeys.forEach { dk ->
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (habit.completedDates.contains(dk)) Color.White else Color(0xFF333333))
                            )
                        }
                        if (streak > 0) {
                            Text(
                                text = "· ${streak}d",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 10.sp
                            )
                        }
                    }
                }
                Icon(
                    imageVector = if (habit.reminderEnabled) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                    contentDescription = null,
                    tint = if (habit.reminderEnabled) Color.White else Color.Gray,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable {
                            habits = com.example.clinical.HabitsStore.toggleReminder(context, habit.id)
                        }
                )
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = Color.Gray,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable {
                            habits = com.example.clinical.HabitsStore.deleteHabit(context, habit.id)
                        }
                )
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = SurfaceCard,
            title = {
                Text(
                    com.example.ui.i18n.tr(langCode, "Nuevo hábito o rutina", "New habit or routine", "Neue Gewohnheit", "Nouvelle habitude", "Novo hábito", "Nuova abitudine"),
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = newHabitTitle,
                    onValueChange = { newHabitTitle = it },
                    placeholder = { Text(com.example.ui.i18n.tr(langCode, "Ej. Tomar vitaminas, Leer 15 min", "E.g. Vitamins, Read 15 min", "Z.B. Lesen", "Ex. Lire", "Ex. Ler", "Es. Leggere"), color = Color.Gray) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = Color(0xFF333333)
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        habits = com.example.clinical.HabitsStore.addHabit(context, newHabitTitle, reminderEnabled = true)
                        showAddDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) {
                    Text(com.example.ui.i18n.tr(langCode, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(com.example.ui.i18n.tr(langCode, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), color = TextSecondary)
                }
            }
        )
    }
}
