package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.i18n.LocalNexusStrings
import com.example.ui.i18n.tr
import com.example.ui.theme.*

@Composable
fun OnboardingScreen(
    onFinish: (openPlans: Boolean) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE) }
    val lang = LocalNexusStrings.current.langCode

    var step by remember { mutableIntStateOf(0) } // 0..3
    var nameInput by remember {
        val current = prefs.getString("user_name", "").orEmpty()
        mutableStateOf(if (current == "Usuario" || current == "[Usuario Anónimo]") "" else current)
    }
    var selectedGoal by remember { mutableStateOf("emotional") } // emotional, habits, clinical, student
    var selectedInterests by remember { mutableStateOf(setOf<String>()) }

    val isProRecommended = selectedGoal == "clinical" ||
        selectedGoal == "student" ||
        selectedInterests.any { it == "scales" || it == "soap" || it == "dsm" }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedBorderColor = Color.White,
        unfocusedBorderColor = BorderColor,
        focusedLabelColor = Color.White,
        unfocusedLabelColor = TextSecondary,
        cursorColor = Color.White
    )

    fun saveAndExit(openPlans: Boolean) {
        val editor = prefs.edit()
            .putString("workspace_mode", "personal")
            .putBoolean("onboarding_done_v3", true)
            .putBoolean("consent_accepted_v1", true)
            .putString("onboarding_goal", selectedGoal)
            .putStringSet("onboarding_interests", selectedInterests)
        if (nameInput.trim().isNotBlank()) {
            editor.putString("user_name", nameInput.trim())
        }
        editor.apply()
        onFinish(openPlans)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPrimary)
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Barra de progreso de 4 pasos
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            repeat(4) { idx ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(if (idx <= step) Color.White else BorderColor)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 22.dp),
            verticalArrangement = Arrangement.Center
        ) {
            when (step) {
                0 -> {
                    Text(
                        text = "NEXUS",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 3.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = tr(
                            lang,
                            "Personalicemos tu experiencia",
                            "Let's personalize your experience",
                            "Personalisiere dein Erlebnis",
                            "Personnalisons votre expérience",
                            "Vamos personalizar sua experiência",
                            "Personalizziamo la tua esperienza"
                        ),
                        color = Color.White,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 33.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = tr(
                            lang,
                            "Responde 2 preguntas breves para recomendarte el espacio y las herramientas más útiles para ti.",
                            "Answer 2 quick questions so we can recommend the most useful workspace and tools for you.",
                            "Beantworte 2 kurze Fragen für eine persönliche Empfehlung.",
                            "Répondez à 2 questions rapides pour une recommandation adaptée.",
                            "Responda 2 perguntas rápidas para recomendarmos o espaço ideal para você.",
                            "Rispondi a 2 brevi domande per ricevere una raccomandazione su misura."
                        ),
                        color = TextSecondary,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                    Spacer(Modifier.height(24.dp))
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = {
                            Text(
                                tr(
                                    lang,
                                    "¿Cómo prefieres que te llamemos? (opcional)",
                                    "What should we call you? (optional)",
                                    "Wie sollen wir dich nennen? (optional)",
                                    "Comment souhaitez-vous être appelé(e) ? (optionnel)",
                                    "Como prefere ser chamado(a)? (opcional)",
                                    "Come preferisci essere chiamato? (opzionale)"
                                )
                            )
                        },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                1 -> {
                    Text(
                        text = tr(lang, "PREGUNTA 1 DE 2", "QUESTION 1 OF 2", "FRAGE 1 VON 2", "QUESTION 1 SUR 2", "PERGUNTA 1 DE 2", "DOMANDA 1 DI 2"),
                        color = TextTertiary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = tr(
                            lang,
                            "¿Qué buscas principalmente en Nexus?",
                            "What are you mainly looking for in Nexus?",
                            "Was suchst du hauptsächlich in Nexus?",
                            "Que recherchez-vous principalement dans Nexus ?",
                            "O que você busca principalmente no Nexus?",
                            "Cosa cerchi principalmente in Nexus?"
                        ),
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 30.sp
                    )
                    Spacer(Modifier.height(18.dp))

                    val goals = listOf(
                        Triple(
                            "emotional",
                            Icons.Outlined.Spa,
                            tr(lang, "Bienestar emocional y manejo del estrés", "Emotional wellness & stress relief", "Emotionales Wohlbefinden & Stressabbau", "Bien-être émotionnel et gestion du stress", "Bem-estar emocional e alívio do estresse", "Benessere emotivo e gestione dello stress") to
                                tr(lang, "Calma diaria, acompañamiento empático y apoyo en momentos difíciles.", "Daily calm, empathetic chat, and support during tough moments.", "Tägliche Ruhe und einfühlsame Begleitung.", "Calme quotidien et accompagnement empathique.", "Calma diária e acompanhamento empático.", "Calma quotidiana e supporto empatico.")
                        ),
                        Triple(
                            "habits",
                            Icons.Outlined.Person,
                            tr(lang, "Claridad mental y seguimiento personal", "Mental clarity & personal tracking", "Mentale Klarheit & Tagebuch", "Clarté mentale et suivi personnel", "Clareza mental e acompanhamento pessoal", "Chiarezza mentale e diario personale") to
                                tr(lang, "Ordenar pensamientos, llevar un diario emocional y ver tu progreso.", "Organize thoughts, keep an emotional journal, and track progress.", "Gedanken ordnen und Fortschritte verfolgen.", "Organiser vos pensées et suivre vos progrès.", "Organizar pensamentos e acompanhar seu progresso.", "Organizzare i pensieri e seguire i progressi.")
                        ),
                        Triple(
                            "clinical",
                            Icons.Outlined.MedicalServices,
                            tr(lang, "Práctica clínica profesional en psicología", "Clinical psychology practice", "Klinisch-psychologische Praxis", "Pratique clinique en psychologie", "Prática clínica em psicologia", "Pratica clinica in psicologia") to
                                tr(lang, "DSM-5-TR / CIE-11, escalas psicométricas, notas SOAP y expedientes.", "DSM-5-TR / ICD-11, psychometric scales, SOAP notes & patient records.", "DSM-5-TR / ICD-11, Skalen, SOAP-Notizen & Akten.", "DSM-5-TR / CIM-11, échelles, notes SOAP et dossiers.", "DSM-5-TR / CID-11, escalas, notas SOAP e prontuários.", "DSM-5-TR / ICD-11, scale, note SOAP e cartelle.")
                        ),
                        Triple(
                            "student",
                            Icons.Outlined.School,
                            tr(lang, "Estudios o formación en salud mental", "Psychology / mental health studies", "Psychologiestudium & Ausbildung", "Études en psychologie / santé mentale", "Estudos em psicologia / saúde mental", "Studi in psicologia / salute mentale") to
                                tr(lang, "Simulación de casos clínicos, criterios diagnósticos y baremos.", "Clinical case practice, diagnostic criteria, and psychometric norms.", "Fallsimulationen, Diagnosekriterien und Normwerte.", "Cas cliniques, critères diagnostiques et barèmes.", "Casos clínicos, critérios diagnósticos e baremos.", "Casi clinici, criteri diagnostici e tarature.")
                        )
                    )

                    goals.forEach { (key, icon, textPair) ->
                        val active = selectedGoal == key
                        OnboardingSelectRow(
                            icon = icon,
                            title = textPair.first,
                            subtitle = textPair.second,
                            selected = active,
                            onClick = { selectedGoal = key }
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }

                2 -> {
                    Text(
                        text = tr(lang, "PREGUNTA 2 DE 2", "QUESTION 2 OF 2", "FRAGE 2 VON 2", "QUESTION 2 SUR 2", "PERGUNTA 2 DE 2", "DOMANDA 2 DI 2"),
                        color = TextTertiary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = tr(
                            lang,
                            "¿Qué herramientas te interesan más?",
                            "Which tools interest you most?",
                            "Welche Werkzeuge interessieren dich am meisten?",
                            "Quels outils vous intéressent le plus ?",
                            "Quais ferramentas mais interessam a você?",
                            "Quali strumenti ti interessano di più?"
                        ),
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = tr(lang, "Puedes seleccionar varias opciones.", "You can select multiple options.", "Mehrfachauswahl möglich.", "Vous pouvez choisir plusieurs options.", "Você pode selecionar várias opções.", "Puoi selezionare più opzioni."),
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(16.dp))

                    val interests = listOf(
                        "chat" to tr(lang, "Chat empático y apoyo diario", "Empathetic chat & daily support", "Einfühlsamer Chat", "Chat empathique quotidien", "Chat empático diário", "Chat empatica quotidiana"),
                        "breathing" to tr(lang, "Respiración guiada y anclaje 5-4-3-2-1", "Guided breathing & 5-4-3-2-1 grounding", "Atemübungen & 5-4-3-2-1", "Respiration guidée & ancrage", "Respiração guiada e anclagem", "Respirazione guidata e grounding"),
                        "journal" to tr(lang, "Diario emocional y red de apoyo cercana", "Emotional journal & support network", "Tagebuch & Unterstützungsnetzwerk", "Journal émotionnel et réseau de soutien", "Diário emocional e rede de apoio", "Diario emotivo e rete di supporto"),
                        "scales" to tr(lang, "Escalas psicométricas oficiales (PHQ-9, GAD-7...)", "Official psychometric scales (PHQ-9, GAD-7...)", "Offizielle Skalen (PHQ-9, GAD-7...)", "Échelles psychométriques (PHQ-9, GAD-7...)", "Escalas psicométricas (PHQ-9, GAD-7...)", "Scale psicometriche (PHQ-9, GAD-7...)"),
                        "soap" to tr(lang, "Notas SOAP, expedientes e informes PDF", "SOAP notes, patient records & PDF reports", "SOAP-Notizen, Akten & PDF-Berichte", "Notes SOAP, dossiers et rapports PDF", "Notas SOAP, prontuários e relatórios PDF", "Note SOAP, cartelle e report PDF"),
                        "dsm" to tr(lang, "Criterios DSM-5-TR / CIE-11 y casos clínicos", "DSM-5-TR / ICD-11 criteria & clinical cases", "DSM-5-TR / ICD-11 Kriterien & Fälle", "Critères DSM-5-TR / CIM-11 et cas", "Critérios DSM-5-TR / CID-11 e casos", "Criteri DSM-5-TR / ICD-11 e casi")
                    )

                    interests.forEach { (key, label) ->
                        val checked = selectedInterests.contains(key)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (checked) SurfaceElevated else SurfaceCard)
                                .border(if (checked) 1.5.dp else 1.dp, if (checked) Color.White else BorderColor, RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedInterests = if (checked) selectedInterests - key else selectedInterests + key
                                }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (checked) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (checked) Color.White else TextTertiary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(label, color = if (checked) Color.White else TextSecondary, fontSize = 14.sp, fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal)
                        }
                    }
                }

                3 -> {
                    val greetingName = nameInput.trim().takeIf { it.isNotBlank() }?.let { ", $it" } ?: ""
                    Text(
                        text = tr(lang, "TU RECOMENDACIÓN", "YOUR RECOMMENDATION", "DEINE EMPFEHLUNG", "VOTRE RECOMMANDATION", "SUA RECOMENDAÇÃO", "LA TUA RACCOMANDAZIONE"),
                        color = TextTertiary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (isProRecommended) {
                            tr(lang, "Espacio Profesional es ideal para ti$greetingName", "Professional Space fits you best$greetingName", "Professioneller Bereich passt am besten$greetingName", "L'Espace Professionnel est idéal pour vous$greetingName", "O Espaço Profissional é ideal para você$greetingName", "Lo Spazio Professionale è ideale per te$greetingName")
                        } else {
                            tr(lang, "Espacio Personal es ideal para ti$greetingName", "Personal Space fits you best$greetingName", "Persönlicher Bereich passt am besten$greetingName", "L'Espace Personnel est idéal pour vous$greetingName", "O Espaço Pessoal é ideal para você$greetingName", "Lo Spazio Personale è ideale per te$greetingName")
                        },
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 30.sp
                    )
                    Spacer(Modifier.height(14.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceCard)
                            .border(1.dp, Color.White, RoundedCornerShape(16.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isProRecommended) {
                                tr(lang, "Sugerencia: Plan Profesional ($20 / mes)", "Suggested: Professional Plan ($20 / month)", "Empfohlen: Professioneller Tarif ($20 / Monat)", "Recommandé : Forfait Professionnel (20 $ / mois)", "Sugerido: Plano Profissional ($20 / mês)", "Consigliato: Piano Professionale (20 $ / mese)")
                            } else {
                                tr(lang, "Sugerencia: Plan Gratuito · Personal ($0)", "Suggested: Free Personal Plan ($0)", "Empfohlen: Kostenlos · Persönlich (0 $)", "Recommandé : Gratuit · Personnel (0 $)", "Sugerido: Plano Gratuito · Pessoal ($0)", "Consigliato: Gratuito · Personale (0 $)")
                            },
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isProRecommended) {
                                tr(
                                    lang,
                                    "Según tus respuestas, te beneficiarás de las 17 herramientas DSM-5-TR / CIE-11, las 7 escalas psicométricas oficiales, expedientes con evolución clínica, 100 consultas diarias y hasta 30 informes PDF firmados al mes. También puedes empezar gratis en Espacio Personal.",
                                    "Based on your answers, you'll benefit from 17 DSM-5-TR / ICD-11 clinical tools, 7 official psychometric scales, patient records with evolution tracking, 100 daily queries, and up to 30 signed PDFs/month. You can also start free in Personal Space.",
                                    "Basierend auf deinen Antworten profitierst du von 17 DSM-5-TR / ICD-11 Tools, 7 Skalen, Patientenakten und 100 Anfragen/Tag.",
                                    "Selon vos réponses, vous profiterez des 17 outils DSM-5-TR / CIM-11, 7 échelles, dossiers patients et 100 requêtes/jour.",
                                    "Com base nas suas respostas, você aproveitará as 17 ferramentas DSM-5-TR / CID-11, 7 escalas, prontuários e 100 consultas/dia.",
                                    "In base alle tue risposte, beneficerai dei 17 strumenti DSM-5-TR / ICD-11, 7 scale, cartelle cliniche e 100 richieste/giorno."
                                )
                            } else {
                                tr(
                                    lang,
                                    "Según tus respuestas, el Espacio Personal gratuito tiene todo lo que necesitas hoy: chat empático (30 mensajes/24 h), respiración guiada, anclaje 5-4-3-2-1, diario emocional y tu red de apoyo cercana.",
                                    "Based on your answers, Free Personal Space has everything you need today: empathetic chat (30 messages/24 h), guided breathing, 5-4-3-2-1 grounding, emotional journal, and your close support network.",
                                    "Der kostenlose persönliche Bereich bietet dir genau das Richtige: einfühlsamer Chat (30/Tag), Atemübungen, Tagebuch und dein Unterstützungsnetzwerk.",
                                    "L'Espace Personnel gratuit contient tout ce qu'il vous faut : chat empathique (30/jour), respiration guidée, journal et réseau de soutien.",
                                    "O Espaço Pessoal gratuito tem tudo o que você precisa hoje: chat empático (30/dia), respiração guiada, diário e rede de apoio.",
                                    "Lo Spazio Personale gratuito ha tutto ciò che ti serve oggi: chat empatica (30/giorno), respirazione guidata, diario e rete di supporto."
                                )
                            },
                            color = TextSecondary,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = LocalNexusStrings.current.consentBody,
                        color = TextTertiary,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        // Botones de navegación
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            if (step == 3 && isProRecommended) {
                Button(
                    onClick = { saveAndExit(openPlans = true) },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) {
                    Text(
                        tr(lang, "Ver Plan Profesional", "View Professional Plan", "Professionellen Tarif ansehen", "Voir le Forfait Professionnel", "Ver Plano Profissional", "Vedi Piano Professionale"),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = { saveAndExit(openPlans = false) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderColor)
                ) {
                    Text(
                        tr(lang, "Empezar gratis en Espacio Personal", "Start free in Personal Space", "Kostenlos im persönlichen Bereich starten", "Commencer gratuitement (Personnel)", "Começar grátis no Espaço Pessoal", "Inizia gratis nello Spazio Personale"),
                        color = Color.White,
                        fontSize = 13.sp
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (step > 0) {
                        OutlinedButton(
                            onClick = { step-- },
                            modifier = Modifier.height(52.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, BorderColor)
                        ) {
                            Text(tr(lang, "Atrás", "Back", "Zurück", "Retour", "Voltar", "Indietro"), color = Color.White)
                        }
                    }
                    Button(
                        onClick = {
                            if (step < 3) step++ else saveAndExit(openPlans = false)
                        },
                        modifier = Modifier.weight(1f).height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                    ) {
                        Text(
                            text = if (step < 3) {
                                tr(lang, "Continuar", "Continue", "Weiter", "Continuer", "Continuar", "Continua")
                            } else {
                                tr(lang, "Comenzar en Espacio Personal", "Start in Personal Space", "Starten", "Commencer", "Começar", "Inizia")
                            },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingSelectRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) SurfaceElevated else SurfaceCard)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) Color.White else BorderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text(subtitle, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}
