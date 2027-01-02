package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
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
import com.example.billing.SubscriptionManager
import com.example.ui.components.PremiumUpsellModal
import com.example.ui.i18n.LocalNexusStrings
import com.example.ui.i18n.tr
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun SubscriptionScreen(
    onBack: () -> Unit,
    onManageSubscription: () -> Unit,
    subscriptionManager: SubscriptionManager,
    onNavigateToHistory: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalNexusStrings.current
    val lang = strings.langCode
    val exchangeRateApi = remember {
        retrofit2.Retrofit.Builder()
            .baseUrl("https://ve.dolarapi.com/v1/")
            .addConverterFactory(retrofit2.converter.gson.GsonConverterFactory.create())
            .build()
            .create(com.example.billing.ExchangeRateApi::class.java)
    }
    var euroRate by remember { mutableStateOf<Double?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        try {
            val rates = exchangeRateApi.getRates()
            euroRate = rates.find { it.moneda.equals("EUR", ignoreCase = true) && it.promedio > 0 }?.promedio
                ?: rates.firstOrNull { it.promedio > 0 }?.promedio
        } catch (_: Exception) {
        }
    }

    val isPremium by subscriptionManager.isPremium.collectAsState()
    var showRedeemDialog by remember { mutableStateOf(false) }
    var showUpsellModal by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPrimary)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(top = 12.dp, start = 20.dp, end = 20.dp, bottom = 32.dp)
    ) {
        IconButton(onClick = onBack, modifier = Modifier.offset(x = (-12).dp)) {
            Icon(Icons.Default.Close, contentDescription = strings.close, tint = Color.White)
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = tr(lang, "Actualiza tu plan", "Upgrade your plan", "Tarif upgraden", "Mettre à niveau votre forfait", "Atualize seu plano", "Aggiorna il tuo piano"),
            color = Color.White,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = tr(lang, "Desbloquea el potencial total de Nexus", "Unlock the full potential of Nexus", "Schalte das volle Potenzial von Nexus frei", "Débloquez tout le potentiel de Nexus", "Desbloqueie todo o potencial do Nexus", "Sblocca tutto il potenziale di Nexus"),
            color = Color.LightGray,
            fontSize = 16.sp
        )

        Spacer(modifier = Modifier.height(16.dp))

        val remainingDays = subscriptionManager.getPremiumRemainingDays()
        val expirationDate = subscriptionManager.getPremiumExpirationDateFormatted()

        if (isPremium) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .background(Color(0xFF111111), RoundedCornerShape(12.dp))
                    .border(1.dp, Color.White, RoundedCornerShape(12.dp))
                    .padding(16.dp)
            ) {
                Column {
                    Text(
                        text = tr(lang, "Plan Profesional activo", "Professional Plan Active", "Professioneller Tarif aktiv", "Forfait Professionnel actif", "Plano Profissional ativo", "Piano Professionale attivo"),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (remainingDays == -1) {
                            tr(lang, "Acceso ilimitado activado", "Unlimited access active", "Unbegrenzter Zugang aktiv", "Accès illimité activé", "Acesso ilimitado ativado", "Accesso illimitato attivo")
                        } else {
                            tr(
                                lang,
                                "Quedan $remainingDays días de suscripción.\nVence el $expirationDate.",
                                "$remainingDays days of subscription remaining.\nExpires on $expirationDate.",
                                "Noch $remainingDays Tage Abo aktiv.\nLäuft am $expirationDate ab.",
                                "$remainingDays jours d'abonnement restants.\nExpire le $expirationDate.",
                                "Restam $remainingDays dias de assinatura.\nVence em $expirationDate.",
                                "Rimangono $remainingDays giorni di abbonamento.\nScade il $expirationDate."
                            )
                        },
                        color = Color.LightGray,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        val currentBadge = tr(lang, "PLAN ACTUAL", "CURRENT PLAN", "AKTUELLER TARIF", "FORFAIT ACTUEL", "PLANO ATUAL", "PIANO ATTUALE")

        // Plan Gratuito (Espacio Personal)
        PlanCard(
            title = tr(lang, "Gratis · Personal", "Free · Personal", "Kostenlos · Persönlich", "Gratuit · Personnel", "Gratuito · Pessoal", "Gratuito · Personale"),
            price = tr(lang, "$0 / mes", "$0 / month", "0 $ / Monat", "0 $ / mois", "$0 / mês", "0 $ / mese"),
            isActive = !isPremium,
            currentBadge = currentBadge,
            features = listOf(
                tr(lang, "Espacio Personal completo: Bienestar, Respiración guiada, Diario emocional, Resumen semanal y Red de apoyo", "Full Personal Space: Wellness, Guided Breathing, Emotional Journal, Weekly Summary & Support Network", "Voller persönlicher Bereich: Wohlbefinden, Atmung, Tagebuch, Wochenübersicht & Netzwerk", "Espace Personnel complet : Bien-être, Respiration, Journal, Résumé hebdomadaire & Soutien", "Espaço Pessoal completo: Bem-estar, Respiração, Diário, Resumo semanal e Rede de apoio", "Spazio Personale completo: Benessere, Respirazione, Diario, Riepilogo settimanale e Rete"),
                tr(lang, "30 mensajes cada 24 horas en el chat multimodal", "30 messages every 24 hours in multimodal chat", "30 Nachrichten alle 24 Stunden im multimodalen Chat", "30 messages toutes les 24 heures en chat multimodal", "30 mensagens a cada 24 horas no chat multimodal", "30 messaggi ogni 24 ore in chat multimodale"),
                tr(lang, "Hasta 30 archivos adjuntos al mes (fotos, documentos PDF y notas de voz)", "Up to 30 file attachments/month (photos, PDFs & voice notes)", "Bis zu 30 Dateianhänge/Monat (Fotos, PDFs & Sprachnotizen)", "Jusqu'à 30 pièces jointes/mois (photos, PDF et notes vocales)", "Até 30 anexos por mês (fotos, PDFs e notas de voz)", "Fino a 30 allegati al mese (foto, PDF e note vocali)"),
                tr(lang, "Historial persistente, recordatorios diarios, respaldo JSON y 6 idiomas", "Persistent history, daily reminders, JSON backup & 6 languages", "Dauerhafter Verlauf, tägliche Erinnerungen, JSON-Backup & 6 Sprachen", "Historique persistant, rappels quotidiens, sauvegarde JSON et 6 langues", "Histórico persistente, lembretes diários, backup JSON e 6 idiomas", "Cronologia persistente, promemoria giornalieri, backup JSON e 6 lingue")
            )
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Plan Profesional (Espacio Profesional completo + cuota moderada)
        PlanCard(
            title = tr(lang, "Plan Profesional", "Professional Plan", "Professioneller Tarif", "Forfait Professionnel", "Plano Profissional", "Piano Professionale"),
            price = tr(lang, "$15 / mes · $170 / año", "$15 / mo · $170 / yr", "15 $ / Monat · 170 $ / Jahr", "15 $ / mois · 170 $ / an", "$15 / mês · $170 / ano", "15 $ / mese · 170 $ / anno"),
            isActive = isPremium,
            currentBadge = currentBadge,
            features = listOf(
                tr(lang, "Todo el Espacio Profesional (17 módulos: DSM-5-TR / CIE-11, Consentimiento Informado PDF, Tareas Terapéuticas y Protocolo de Crisis)", "Full Professional Space (17 modules: DSM-5-TR / ICD-11, Informed Consent PDF, Therapeutic Homework & Crisis Protocol)", "Voller professioneller Bereich (17 Module: DSM-5-TR / ICD-11, Einwilligungs-PDF, Therapieaufgaben & Krisenprotokoll)", "Tout l'Espace Professionnel (17 modules : DSM-5-TR / CIM-11, Consentement PDF, Tâches thérapeutiques et Protocole de crise)", "Todo o Espaço Profissional (17 módulos: DSM-5-TR / CID-11, Consentimento PDF, Tarefas Terapêuticas e Protocolo de Crise)", "Tutto lo Spazio Professionale (17 moduli: DSM-5-TR / ICD-11, Consenso PDF, Compiti Terapeutici e Protocollo di Crisi)"),
                tr(lang, "100 consultas cada 24 horas en el chat multimodal y hasta 100 archivos adjuntos al mes (fotos, PDF y audio)", "100 queries every 24 hours in multimodal chat & up to 100 attachments/month (photos, PDF & audio)", "100 Anfragen alle 24 Stunden & bis zu 100 Anhänge/Monat (Fotos, PDF & Audio)", "100 requêtes toutes les 24 heures et jusqu'à 100 pièces jointes/mois (photos, PDF et audio)", "100 consultas a cada 24 horas e até 100 anexos/mês (fotos, PDF e áudio)", "100 richieste ogni 24 ore e fino a 100 allegati/mese (foto, PDF e audio)"),
                tr(lang, "7 escalas psicométricas oficiales (PHQ-9, GAD-7, C-SSRS, PCL-5, ISI, AUDIT, ASRS)", "7 official psychometric scales (PHQ-9, GAD-7, C-SSRS, PCL-5, ISI, AUDIT, ASRS)", "7 offizielle psychometrische Skalen (PHQ-9, GAD-7, C-SSRS, PCL-5, ISI, AUDIT, ASRS)", "7 échelles psychométriques officielles (PHQ-9, GAD-7, C-SSRS, PCL-5, ISI, AUDIT, ASRS)", "7 escalas psicométricas oficiais (PHQ-9, GAD-7, C-SSRS, PCL-5, ISI, AUDIT, ASRS)", "7 scale psicometriche ufficiali (PHQ-9, GAD-7, C-SSRS, PCL-5, ISI, AUDIT, ASRS)"),
                tr(lang, "Expedientes de pacientes, evolución longitudinal, red familiar, asistencia y honorarios", "Patient records, longitudinal evolution, family network, attendance & fees tracker", "Patientenakten, Verlaufsdiagramm, Familiennetzwerk, Anwesenheit & Honorare", "Dossiers patients, suivi longitudinal, réseau familial, présences et honoraires", "Prontuários, evolução longitudinal, rede familiar, presença e honorários", "Cartelle pazienti, evoluzione longitudinale, rete familiare, presenze e onorari"),
                tr(lang, "Notas SOAP, síntesis clínica ética y hasta 30 informes PDF firmados al mes", "SOAP notes, ethical clinical synthesis & up to 30 signed PDF reports/month", "SOAP-Notizen, ethische klinische Synthese & bis zu 30 signierte PDF-Berichte/Monat", "Notes SOAP, synthèse clinique éthique et jusqu'à 30 rapports PDF signés/mois", "Notas SOAP, síntese clínica ética e até 30 relatórios PDF assinados/mês", "Note SOAP, sintesi clinica etica e fino a 30 report PDF firmati/mese")
            )
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                if (isPremium) onManageSubscription() else showUpsellModal = true
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TextPrimary, contentColor = BgPrimary),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = if (isPremium) {
                    tr(lang, "Ver Historial y Estado", "View History & Status", "Verlauf & Status ansehen", "Voir l'historique et le statut", "Ver Histórico e Status", "Vedi Cronologia e Stato")
                } else {
                    tr(lang, "Activar Plan Profesional", "Activate Professional Plan", "Professionellen Tarif aktivieren", "Activer le Forfait Professionnel", "Ativar Plano Profissional", "Attiva Piano Professionale")
                },
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        TextButton(
            onClick = onNavigateToHistory,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                tr(lang, "Ver Historial de Pagos", "View Payment History", "Zahlungsverlauf ansehen", "Voir l'historique des paiements", "Ver Histórico de Pagamentos", "Vedi Cronologia Pagamenti"),
                color = Color.Gray,
                fontSize = 14.sp
            )
        }

        if (!subscriptionManager.hasUsedPromo) {
            Spacer(modifier = Modifier.height(4.dp))

            TextButton(
                onClick = { showRedeemDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    tr(lang, "¿Tienes un código? Canjear código", "Have a code? Redeem code", "Hast du einen Code? Code einlösen", "Vous avez un code ? Utiliser un code", "Tem um código? Resgatar código", "Hai un codice? Riscatta codice"),
                    color = Color.Gray,
                    fontSize = 14.sp
                )
            }
        }

        var isSyncing by remember { mutableStateOf(false) }
        val lastSyncStatus by subscriptionManager.lastSyncStatus.collectAsState()

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TextButton(
                onClick = {
                    isSyncing = true
                    scope.launch {
                        val result = subscriptionManager.syncWithSupabase()
                        Toast.makeText(context, result.second, Toast.LENGTH_LONG).show()
                        isSyncing = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSyncing
            ) {
                Text(
                    if (isSyncing) {
                        tr(lang, "Verificando suscripción...", "Checking subscription...", "Abo wird geprüft...", "Vérification de l'abonnement...", "Verificando assinatura...", "Verifica abbonamento...")
                    } else {
                        tr(lang, "Sincronizar suscripción", "Sync subscription", "Abo synchronisieren", "Synchroniser l'abonnement", "Sincronizar assinatura", "Sincronizza abbonamento")
                    },
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 12.sp
                )
            }
            Text(
                text = lastSyncStatus,
                color = Color.Gray,
                fontSize = 10.sp
            )
        }
    }

    if (showUpsellModal) {
        PremiumUpsellModal(
            subscriptionManager = subscriptionManager,
            euroRate = euroRate,
            onDismiss = { showUpsellModal = false },
            onPaymentSuccess = { message ->
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        )
    }

    if (showRedeemDialog) {
        RedeemDeluxeDialog(
            lang = lang,
            onDismiss = { showRedeemDialog = false },
            onRedeem = { code ->
                scope.launch {
                    val result = subscriptionManager.redeemCode(code)
                    if (result.first) {
                        Toast.makeText(context, result.second, Toast.LENGTH_LONG).show()
                        showRedeemDialog = false
                    } else {
                        Toast.makeText(context, result.second, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }
}

@Composable
fun RedeemDeluxeDialog(
    lang: String = "es",
    onDismiss: () -> Unit,
    onRedeem: (String) -> Unit
) {
    var code by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCard,
        title = { Text(tr(lang, "Canjear código", "Redeem code", "Code einlösen", "Utiliser un code", "Resgatar código", "Riscatta codice"), color = Color.White) },
        text = {
            Column {
                Text(
                    tr(lang, "Introduce tu código para activar el Plan Profesional.", "Enter your code to activate the Professional Plan.", "Gib deinen Code ein, um den Professionellen Tarif zu aktivieren.", "Entrez votre code pour activer le Forfait Professionnel.", "Digite seu código para ativar o Plano Profissional.", "Inserisci il codice per attivare il Piano Professionale."),
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    singleLine = true,
                    label = { Text(tr(lang, "Código de activación", "Activation code", "Aktivierungscode", "Code d'activation", "Código de ativação", "Codice di attivazione")) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = BorderColor,
                        focusedLabelColor = Color.White,
                        unfocusedLabelColor = TextSecondary,
                        cursorColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onRedeem(code) }) { Text(tr(lang, "Canjear", "Redeem", "Einlösen", "Valider", "Resgatar", "Riscatta"), color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr(lang, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), color = TextSecondary) }
        }
    )
}

@Composable
fun PlanCard(
    title: String,
    price: String,
    isActive: Boolean,
    currentBadge: String = "PLAN ACTUAL",
    features: List<String>
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isActive) SurfaceElevated else SurfaceCard)
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) Color.White else BorderColor,
                shape = RoundedCornerShape(14.dp)
            )
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (isActive) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = currentBadge,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            Text(text = price, color = TextSecondary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            HorizontalDivider(color = BorderColor.copy(alpha = 0.6f))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                features.forEach { feature ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = if (isActive) Color.White else TextTertiary,
                            modifier = Modifier.padding(top = 3.dp).size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = feature,
                            color = TextPrimary.copy(alpha = 0.92f),
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
