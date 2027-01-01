package com.example.clinical

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Phone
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
import org.json.JSONArray
import java.text.Normalizer
import java.util.Locale

data class CrisisHotline(
    val code: String,
    val country: String,
    val number: String,
    val label: String
)

object CrisisSupportHelper {
    val hotlines: List<CrisisHotline> = listOf(
        CrisisHotline("VE", "Venezuela", "02124163116", "Línea Psicológica (0212-416-3116)"),
        CrisisHotline("CO", "Colombia", "106", "Línea 106 · Salud Mental"),
        CrisisHotline("MX", "México", "8009112000", "Línea de la Vida (800-911-2000)"),
        CrisisHotline("ES", "España", "024", "Línea 024 · Atención Suicida"),
        CrisisHotline("US", "Estados Unidos", "988", "988 Suicide & Crisis Lifeline"),
        CrisisHotline("AR", "Argentina", "135", "Línea 135 / 0800-345-1435"),
        CrisisHotline("CL", "Chile", "*4141", "Línea *4141 · Prevención"),
        CrisisHotline("PE", "Perú", "113", "Línea 113 opción 5"),
        CrisisHotline("BR", "Brasil", "188", "CVV · Ligue 188"),
        CrisisHotline("DE", "Deutschland", "08001110111", "TelefonSeelsorge (0800-111-0-111)"),
        CrisisHotline("FR", "France", "3114", "Numéro national 3114"),
        CrisisHotline("IT", "Italia", "0223272327", "Telefono Amico (02-2327-2327)"),
        CrisisHotline("INTL", "Internacional", "911", "Emergencias locales (112 / 911)")
    )

    private val patterns = listOf(
        // ES
        "suicid", "matarme", "quitarme la vida", "no quiero vivir", "me quiero morir",
        "quiero morir", "autolesion", "cortarme", "hacerme dano", "sin ganas de vivir",
        "acabar con todo", "terminar con mi vida", "no vale la pena vivir",
        // EN
        "kill myself", "end my life", "want to die", "wanna die", "self harm", "self-harm",
        "hurt myself", "no reason to live", "better off dead", "cut myself",
        // DE
        "selbstmord", "suizid", "mich umbringen", "will nicht mehr leben", "selbstverletz",
        // FR
        "me suicider", "mettre fin a mes jours", "je veux mourir", "plus envie de vivre",
        // PT
        "me matar", "tirar minha vida", "nao quero mais viver", "quero morrer", "automutila",
        // IT
        "togliermi la vita", "voglio morire", "non voglio piu vivere", "autolesionism"
    )

    fun defaultCountryCode(): String {
        val code = Locale.getDefault().country.uppercase(Locale.US)
        return if (hotlines.any { it.code == code }) code else "INTL"
    }

    fun hotlineFor(code: String): CrisisHotline =
        hotlines.firstOrNull { it.code == code } ?: hotlines.last()

    fun containsCrisisSignal(text: String): Boolean {
        val cleaned = Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
            .trim()
        if (cleaned.length < 6) return false
        return patterns.any { cleaned.contains(it) }
    }

    fun firstTrustedContact(context: Context): Pair<String, String>? {
        val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
        val raw = prefs.getString("support_contacts_json", null)
        if (!raw.isNullOrBlank()) {
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val phone = obj.optString("phone", "").trim()
                    if (phone.isNotBlank()) {
                        val name = obj.optString("name", "Contacto cercano").trim().ifBlank { "Contacto cercano" }
                        return Pair(name, phone)
                    }
                }
            } catch (_: Exception) {}
        }
        val legacyPhone = prefs.getString("trusted_phone", "")?.trim().orEmpty()
        if (legacyPhone.isNotBlank()) {
            val legacyName = prefs.getString("trusted_name", "Contacto cercano")?.trim().orEmpty().ifBlank { "Contacto cercano" }
            return Pair(legacyName, legacyPhone)
        }
        return null
    }
}

private fun trCrisis(lang: String, es: String, en: String, de: String, fr: String, pt: String, it: String): String {
    val l = lang.lowercase(Locale.ROOT)
    return when {
        l.startsWith("en") -> en
        l.startsWith("de") -> de
        l.startsWith("fr") -> fr
        l.startsWith("pt") -> pt
        l.startsWith("it") -> it
        else -> es
    }
}

@Composable
fun CrisisSupportBanner(
    langCode: String = "es",
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedCode by remember { mutableStateOf(CrisisSupportHelper.defaultCountryCode()) }
    var menuExpanded by remember { mutableStateOf(false) }
    val hotline = remember(selectedCode) { CrisisSupportHelper.hotlineFor(selectedCode) }
    val trusted = remember { CrisisSupportHelper.firstTrustedContact(context) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .border(1.5.dp, Color.Black, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = trCrisis(
                        langCode,
                        "No tienes que pasar por esto a solas",
                        "You don't have to go through this alone",
                        "Du musst da nicht allein durch",
                        "Vous n'avez pas à traverser cela seul",
                        "Você não precisa passar por isso sozinho",
                        "Non devi affrontarlo da solo"
                    ),
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = trCrisis(
                        langCode,
                        "Hay ayuda humana real disponible ahora mismo.",
                        "Real human support is available right now.",
                        "Echte menschliche Hilfe ist jetzt erreichbar.",
                        "Une aide humaine réelle est disponible.",
                        "Ajuda humana real está disponível agora.",
                        "Un aiuto umano reale è disponibile ora."
                    ),
                    color = Color(0xFF333333),
                    fontSize = 12.sp
                )
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(0x18000000))
                    .clickable { onDismiss() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Cerrar",
                    tint = Color.Black,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x18000000))
                        .clickable { menuExpanded = true }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = hotline.country,
                        color = Color.Black,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(14.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    CrisisSupportHelper.hotlines.forEach { item ->
                        DropdownMenuItem(
                            text = { Text("${item.country} · ${item.number}") },
                            onClick = {
                                selectedCode = item.code
                                menuExpanded = false
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black)
                    .clickable {
                        val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${hotline.number}"))
                        dial.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(dial) }
                    }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Phone,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = trCrisis(
                        langCode,
                        "Llamar ${hotline.number}",
                        "Call ${hotline.number}",
                        "${hotline.number} anrufen",
                        "Appeler ${hotline.number}",
                        "Ligar ${hotline.number}",
                        "Chiama ${hotline.number}"
                    ),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }

        Text(
            text = hotline.label,
            color = Color(0xFF444444),
            fontSize = 11.sp
        )

        if (trusted != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x18000000))
                        .clickable {
                            val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${trusted.second}"))
                            dial.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(dial) }
                        }
                        .padding(vertical = 7.dp, horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = trCrisis(
                            langCode,
                            "Llamar a ${trusted.first}",
                            "Call ${trusted.first}",
                            "${trusted.first} anrufen",
                            "Appeler ${trusted.first}",
                            "Ligar para ${trusted.first}",
                            "Chiama ${trusted.first}"
                        ),
                        color = Color.Black,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x18000000))
                        .clickable {
                            val digits = trusted.second.filter { it.isDigit() }
                            val wa = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits"))
                            wa.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(wa) }
                        }
                        .padding(vertical = 7.dp, horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "WhatsApp",
                        color = Color.Black,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}
