package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.i18n.tr
import com.example.ui.theme.*

private data class ProToolItem(
    val id: String,
    val title: (String) -> String,
    val subtitle: (String) -> String,
    val category: String,
    val icon: ImageVector,
    val accent: Color = Color.White
)

private val PRO_TOOLS = listOf(
    // Suite Pro Power ($20/mes)
    ProToolItem(
        id = "DEEP_RESEARCH",
        title = { "Deep Research · Fuentes Reales" },
        subtitle = { "Investigación profunda conectada a internet con evidencia actual y APA 7" },
        category = "EVALUACIÓN Y DIAGNÓSTICO",
        icon = Icons.Outlined.Public
    ),
    ProToolItem(
        id = "NOTEBOOK_PROJECTS",
        title = { "Proyectos Multi-Documento" },
        subtitle = { "Cruza varios documentos y apuntes juntos (estilo NotebookLM)" },
        category = "INTERVENCIÓN Y DOCUMENTACIÓN",
        icon = Icons.Outlined.LibraryBooks
    ),
    ProToolItem(
        id = "OFFICE_GEN",
        title = { "Generador Word, Slides y Excel" },
        subtitle = { "Crea archivos .docx, .pptx y .xlsx reales listos para entregar" },
        category = "INTERVENCIÓN Y DOCUMENTACIÓN",
        icon = Icons.Outlined.Description
    ),
    ProToolItem(
        id = "STUDY_AUDIO",
        title = { "Apuntes → Audio de Estudio" },
        subtitle = { "Sintetiza un podcast de estudio narrado y descargable (.wav)" },
        category = "ENTRENAMIENTO CLÍNICO",
        icon = Icons.Outlined.Headphones
    ),
    ProToolItem(
        id = "STATS_CSV",
        title = { "Analizador Estadístico Real (CSV)" },
        subtitle = { "Calcula M, DE, Mediana, Pearson r y resultados APA 7 exactos" },
        category = "EVALUACIÓN Y DIAGNÓSTICO",
        icon = Icons.Outlined.BarChart
    ),
    // Suite Flagship Pro (#1, #2, #3, #5)
    ProToolItem(
        id = "LIVE_CONSULTA_SOAP",
        title = { "Consulta en Vivo → SOAP + 5Ps" },
        subtitle = { "Transcripción automática al hablar + Nota SOAP, DSM-5-TR/CIE-11 y Plan PDF" },
        category = "CONSULTA Y SEGURIDAD",
        icon = Icons.Outlined.Mic
    ),
    ProToolItem(
        id = "UNIFIED_CASES",
        title = { "Expedientes Unificados de Casos" },
        subtitle = { "Notas SOAP y evolución agrupadas por paciente + Informe Completo en 1 PDF" },
        category = "INTERVENCIÓN Y DOCUMENTACIÓN",
        icon = Icons.Outlined.Folder
    ),
    ProToolItem(
        id = "CASE_EXAM_BANK",
        title = { "Banco de Casos «Ponme a prueba»" },
        subtitle = { "Niveles Estudiante / Clínico / Experto con evaluación por rúbrica (1–10)" },
        category = "ENTRENAMIENTO CLÍNICO",
        icon = Icons.Outlined.Verified
    ),
    ProToolItem(
        id = "PATIENT_SHEETS",
        title = { "Consentimiento y Hojas de Tareas" },
        subtitle = { "5 plantillas clínicas listas para PDF o copiar directo a WhatsApp" },
        category = "INTERVENCIÓN Y DOCUMENTACIÓN",
        icon = Icons.Outlined.Description
    ),
    // Consulta y Seguridad
    ProToolItem(
        id = "TIMER",
        title = { tr(it, "Temporizador de Sesión", "Session Timer", "Sitzungs-Timer", "Minuteur de séance", "Temporizador de Sessão", "Timer di Sessione") },
        subtitle = { tr(it, "Control discreto de consulta (45 / 50 / 60 min) con avisos de cierre", "Discreet consultation timer (45 / 50 / 60 min) with wrap-up alerts", "Diskreter Timer (45 / 50 / 60 Min.) mit Abschlusswarnungen", "Minuteur discret (45 / 50 / 60 min) avec alertes de fin", "Controle discreto de sessão (45 / 50 / 60 min) com avisos", "Timer discreto (45 / 50 / 60 min) con avvisi di chiusura") },
        category = "CONSULTA Y SEGURIDAD",
        icon = Icons.Outlined.Timer
    ),
    ProToolItem(
        id = "SAFETY_PLAN",
        title = { tr(it, "Plan de Seguridad (Stanley-Brown)", "Safety Plan (Stanley-Brown)", "Sicherheitsplan (Stanley-Brown)", "Plan de sécurité (Stanley-Brown)", "Plano de Segurança (Stanley-Brown)", "Piano di Sicurezza (Stanley-Brown)") },
        subtitle = { tr(it, "Protocolo de 6 pasos ante crisis, guardado seguro y exportación en PDF", "6-step crisis protocol with secure storage and PDF export", "6-Schritte-Krisenprotokoll mit sicherer Speicherung und PDF-Export", "Protocole de crise en 6 étapes avec export PDF", "Protocolo de crise de 6 passos com exportação em PDF", "Protocollo di crisi in 6 passi con esportazione PDF") },
        category = "CONSULTA Y SEGURIDAD",
        icon = Icons.Outlined.HealthAndSafety
    ),
    ProToolItem(
        id = "CONSENT_PDF",
        title = { tr(it, "Consentimiento Informado en PDF", "Informed Consent PDF", "Einwilligungserklärung (PDF)", "Consentement éclairé PDF", "Consentimento Informado em PDF", "Consenso Informato PDF") },
        subtitle = { tr(it, "Documento ético con confidencialidad, honorarios y doble firma listo para compartir", "Ethical document with confidentiality, fees, and dual signature ready to share", "Ethisches Dokument mit Vertraulichkeit, Honorar und Doppelsignatur", "Document éthique avec confidentialité, honoraires et double signature", "Documento ético com confidencialidade, honorários e dupla assinatura", "Documento etico con riservatezza, onorari e doppia firma") },
        category = "CONSULTA Y SEGURIDAD",
        icon = Icons.Outlined.PictureAsPdf
    ),
    ProToolItem(
        id = "CRISIS",
        title = { tr(it, "Protocolo Rápido de Crisis", "Rapid Crisis Protocol", "Schnelles Krisenprotokoll", "Protocole de crise rapide", "Protocolo Rápido de Crise", "Protocollo Rapido di Crisi") },
        subtitle = { tr(it, "Checklist clínico paso a paso ante riesgo agudo y derivación", "Step-by-step clinical checklist for acute risk and referral", "Schritt-für-Schritt-Checkliste bei akutem Risiko", "Liste clinique étape par étape pour risque aigu", "Checklist clínico passo a passo para risco agudo", "Checklist clinica passo-passo per rischio acuto") },
        category = "CONSULTA Y SEGURIDAD",
        icon = Icons.Outlined.Shield
    ),
    ProToolItem(
        id = "FEES_CONTEXT",
        title = { tr(it, "Control de Consulta, Honorarios y Red", "Attendance, Fees & Support Network", "Anwesenheit, Honorare & Netzwerk", "Présences, honoraires et réseau", "Consultas, Honorários e Rede", "Presenze, Onorari e Rete") },
        subtitle = { tr(it, "Asistencia, pagos por sesión, red familiar y factores protectores", "Attendance, session payments, family network, and protective factors", "Anwesenheit, Zahlungen, Familiennetzwerk und Schutzfaktoren", "Présences, paiements, réseau familial et facteurs protecteurs", "Presença, pagamentos, rede familiar e fatores protetores", "Presenze, pagamenti, rete familiare e fattori protettivi") },
        category = "CONSULTA Y SEGURIDAD",
        icon = Icons.Outlined.AccountBalanceWallet
    ),
    // Evaluación y Diagnóstico
    ProToolItem(
        id = "DSM5TR_CHECK",
        title = { tr(it, "Verificador DSM-5-TR / CIE-11", "DSM-5-TR / ICD-11 Checker", "DSM-5-TR / ICD-11 Prüfer", "Vérificateur DSM-5-TR / CIM-11", "Verificador DSM-5-TR / CID-11", "Verificatore DSM-5-TR / ICD-11") },
        subtitle = { tr(it, "Checklist interactivo de criterios diagnósticos y codificación oficial", "Interactive checklist of diagnostic criteria and official coding", "Interaktive Checkliste diagnostischer Kriterien", "Liste interactive des critères diagnostiques", "Checklist interativo de critérios diagnósticos", "Checklist interattiva dei criteri diagnostici") },
        category = "EVALUACIÓN Y DIAGNÓSTICO",
        icon = Icons.Outlined.FactCheck
    ),
    ProToolItem(
        id = "EEM",
        title = { tr(it, "Examen del Estado Mental (EEM)", "Mental Status Exam (MSE)", "Psychischer Befund (EEM)", "Examen de l'état mental (EEM)", "Exame do Estado Mental (EEM)", "Esame dello Stato Mentale (EEM)") },
        subtitle = { tr(it, "Evaluación estructurada de funciones cognitivas, afecto y pensamiento", "Structured assessment of cognition, affect, perception, and thought", "Strukturierte Erfassung von Kognition, Affekt und Denken", "Évaluation structurée de la cognition, l'affect et la pensée", "Avaliação estruturada de cognição, afeto e pensamento", "Valutazione strutturata di cognizione, affetto e pensiero") },
        category = "EVALUACIÓN Y DIAGNÓSTICO",
        icon = Icons.Outlined.Psychology
    ),
    ProToolItem(
        id = "CRITERIOS",
        title = { tr(it, "Criterios DSM-5-TR y CIE-11", "DSM-5-TR & ICD-11 Reference", "DSM-5-TR & ICD-11 Referenz", "Référence DSM-5-TR & CIM-11", "Critérios DSM-5-TR e CID-11", "Criteri DSM-5-TR e ICD-11") },
        subtitle = { tr(it, "Consulta rápida de criterios diagnósticos (Texto Revisado) y codificación clínica", "Quick reference for diagnostic criteria (Text Revision) and clinical codes", "Schnellreferenz für diagnostische Kriterien und Codes", "Référence rapide des critères et codes cliniques", "Consulta rápida de critérios diagnósticos e códigos", "Riferimento rapido ai criteri diagnostici e codici") },
        category = "EVALUACIÓN Y DIAGNÓSTICO",
        icon = Icons.Outlined.MenuBook
    ),
    ProToolItem(
        id = "BAREMOS",
        title = { tr(it, "Calculadora Psicométrica y Baremos", "Psychometric & Norms Calculator", "Psychometrik- & Normrechner", "Calculatrice psychométrique", "Calculadora Psicométrica e Normas", "Calcolatrice Psicometrica") },
        subtitle = { tr(it, "Conversión de puntajes brutos a percentiles, puntajes T y Z", "Convert raw scores into percentiles, T-scores, and Z-scores", "Rohwerte in Perzentile, T- und Z-Werte umrechnen", "Conversion des scores bruts en percentiles, T et Z", "Conversão de escores brutos em percentis, T e Z", "Conversione punteggi grezzi in percentili, T e Z") },
        category = "EVALUACIÓN Y DIAGNÓSTICO",
        icon = Icons.Outlined.Calculate
    ),
    ProToolItem(
        id = "GLOSARIO",
        title = { tr(it, "Glosario de Semiología", "Semiology Glossary", "Glossar der Semiologie", "Glossaire de sémiologie", "Glossário de Semiologia", "Glossario di Semiologia") },
        subtitle = { tr(it, "Diccionario de signos, síntomas y psicopatología clínica", "Clinical dictionary of signs, symptoms, and psychopathology", "Wörterbuch klinischer Zeichen, Symptome und Psychopathologie", "Dictionnaire clinique des signes, symptômes et psychopathologie", "Dicionário de sinais, sintomas e psicopatologia clínica", "Dizionario clinico di segni, sintomi e psicopatologia") },
        category = "EVALUACIÓN Y DIAGNÓSTICO",
        icon = Icons.Outlined.LibraryBooks
    ),
    // Intervención y Documentación
    ProToolItem(
        id = "INFORMES",
        title = { tr(it, "Diseñador de Informes SOAP", "SOAP Note Designer", "SOAP-Berichtsdesigner", "Concepteur de notes SOAP", "Criador de Notas SOAP", "Designer Note SOAP") },
        subtitle = { tr(it, "Redacción clínica estructurada (Subjetivo, Objetivo, Análisis, Plan)", "Structured clinical notes (Subjective, Objective, Assessment, Plan)", "Strukturierte klinische Notizen (S, O, A, P)", "Notes cliniques structurées (Subjectif, Objectif, Analyse, Plan)", "Redação clínica estruturada (Subjetivo, Objetivo, Análise, Plano)", "Note cliniche strutturate (Soggettivo, Oggettivo, Analisi, Piano)") },
        category = "INTERVENCIÓN Y DOCUMENTACIÓN",
        icon = Icons.Outlined.Description
    ),
    ProToolItem(
        id = "PLANIFICADOR",
        title = { tr(it, "Planificador Terapéutico", "Treatment Planner", "Therapieplaner", "Planificateur thérapeutique", "Planejador Terapêutico", "Pianificatore Terapeutico") },
        subtitle = { tr(it, "Objetivos por fase, técnicas basadas en evidencia y seguimiento", "Phased goals, evidence-based interventions, and follow-up", "Phasenziele, evidenzbasierte Interventionen und Verlauf", "Objectifs par phase, techniques fondées sur preuves et suivi", "Objetivos por fase, técnicas baseadas em evidência e acompanhamento", "Obiettivi per fase, interventi basati su prove e follow-up") },
        category = "INTERVENCIÓN Y DOCUMENTACIÓN",
        icon = Icons.Outlined.EventNote
    ),
    ProToolItem(
        id = "HOMEWORK",
        title = { tr(it, "Tareas Terapéuticas entre Sesiones", "Between-Session Homework", "Therapieaufgaben zwischen Sitzungen", "Tâches thérapeutiques", "Tarefas Terapêuticas entre Sessões", "Compiti Terapeutici") },
        subtitle = { tr(it, "Plantillas ABC, activación conductual, sueño y exposición enviables en 1 toque", "ABC, behavioral activation, sleep, and exposure templates shareable in 1 tap", "ABC-, Aktivierungs-, Schlaf- und Expositionsvorlagen", "Modèles ABC, activation, sommeil et exposition partageables", "Modelos ABC, ativação, sono e exposição compartilháveis", "Modelli ABC, attivazione, sonno ed esposizione condivisibili") },
        category = "INTERVENCIÓN Y DOCUMENTACIÓN",
        icon = Icons.Outlined.Send
    ),
    ProToolItem(
        id = "DISTORSIONES",
        title = { tr(it, "Detector de Distorsiones Cognitivas", "Cognitive Distortion Detector", "Detektor kognitiver Verzerrungen", "Détecteur de distorsions cognitives", "Detector de Distorções Cognitivas", "Rilevatore Distorsioni Cognitive") },
        subtitle = { tr(it, "Identificación y reestructuración de sesgos y pensamientos automáticos", "Identification and restructuring of cognitive biases and automatic thoughts", "Erkennung und Umstrukturierung automatischer Gedanken", "Identification et restructuration des biais cognitifs", "Identificação e reestruturação de vieses cognitivos", "Identificazione e ristrutturazione dei bias cognitivi") },
        category = "INTERVENCIÓN Y DOCUMENTACIÓN",
        icon = Icons.Outlined.Insights
    ),
    ProToolItem(
        id = "MANIOBRAS",
        title = { tr(it, "Maniobras ante Resistencia", "Resistance Maneuvers", "Strategien bei Widerstand", "Manœuvres face à la résistance", "Manobras diante de Resistência", "Manovre di fronte alla Resistenza") },
        subtitle = { tr(it, "Estrategias dialécticas y técnicas para desbloquear resistencia en sesión", "Dialectical strategies and techniques to work through session resistance", "Dialektische Strategien zum Abbau von Widerstand", "Stratégies dialectiques face à la résistance en séance", "Estratégias dialéticas para lidar com resistência", "Strategie dialettiche per la resistenza in sessione") },
        category = "INTERVENCIÓN Y DOCUMENTACIÓN",
        icon = Icons.Outlined.Forum
    ),
    // Entrenamiento Clínico
    ProToolItem(
        id = "CASOS",
        title = { tr(it, "Simulador de Casos Clínicos", "Clinical Case Simulator", "Klinischer Fallsimulator", "Simulateur de cas cliniques", "Simulador de Casos Clínicos", "Simulatore di Casi Clinici") },
        subtitle = { tr(it, "Práctica interactiva de entrevista y formulación de casos reales", "Interactive practice for clinical interviewing and case formulation", "Interaktive Übung für Interview und Fallformulierung", "Pratique interactive d'entretien et formulation de cas", "Prática interativa de entrevista e formulação de casos", "Pratica interattiva di colloquio e formulazione casi") },
        category = "ENTRENAMIENTO CLÍNICO",
        icon = Icons.Outlined.School
    ),
    ProToolItem(
        id = "FLASHCARDS",
        title = { tr(it, "Flashcards de Diagnóstico Diferencial", "Differential Diagnosis Flashcards", "Lernkarten Differenzialdiagnose", "Flashcards diagnostic différentiel", "Flashcards Diagnóstico Diferencial", "Flashcard Diagnosi Differenziale") },
        subtitle = { tr(it, "Repaso activo para distinguir cuadros clínicos con síntomas solapados", "Active recall for distinguishing overlapping clinical presentations", "Aktives Lernen für überlappende klinische Bilder", "Rappel actif pour tableaux cliniques proches", "Revisão ativa para quadros com sintomas sobrepostos", "Ripasso attivo per quadri clinici sovrapposti") },
        category = "ENTRENAMIENTO CLÍNICO",
        icon = Icons.Outlined.Style
    )
)

@Composable
fun ProfessionalToolsHubScreen() {
    var selectedTool by remember { mutableStateOf<String?>(null) }
    var selectedCategory by remember { mutableStateOf("Todas") }
    val categories = listOf("Todas", "CONSULTA Y SEGURIDAD", "EVALUACIÓN Y DIAGNÓSTICO", "INTERVENCIÓN Y DOCUMENTACIÓN", "ENTRENAMIENTO CLÍNICO")

    if (selectedTool != null) {
        when (selectedTool) {
            "DEEP_RESEARCH" -> DeepResearchScreen(onBack = { selectedTool = null })
            "NOTEBOOK_PROJECTS" -> NotebookProjectScreen(onBack = { selectedTool = null })
            "OFFICE_GEN" -> OfficeGeneratorScreen(onBack = { selectedTool = null })
            "STUDY_AUDIO" -> StudyAudioScreen(onBack = { selectedTool = null })
            "STATS_CSV" -> StatsAnalyzerScreen(onBack = { selectedTool = null })
            "LIVE_CONSULTA_SOAP" -> LiveConsultaSoapScreen(onBack = { selectedTool = null })
            "UNIFIED_CASES" -> UnifiedPatientCasesScreen(onBack = { selectedTool = null })
            "CASE_EXAM_BANK" -> CaseExamBankScreen(onBack = { selectedTool = null })
            "PATIENT_SHEETS" -> PatientSheetsGeneratorScreen(onBack = { selectedTool = null })
            "TIMER" -> SessionTimerView(onBack = { selectedTool = null })
            "SAFETY_PLAN" -> SafetyPlanStanleyBrownView(onBack = { selectedTool = null })
            "CONSENT_PDF" -> InformedConsentPdfView(onBack = { selectedTool = null })
            "CRISIS" -> CrisisProtocolView(onBack = { selectedTool = null })
            "FEES_CONTEXT" -> ConsultationFeesAndContextView(onBack = { selectedTool = null })
            "HOMEWORK" -> TherapeuticHomeworkView(onBack = { selectedTool = null })
            "DSM5TR_CHECK" -> Dsm5TrCriteriaCheckerView(onBack = { selectedTool = null })
            "CASOS" -> ClinicalCaseSimulatorView(onBack = { selectedTool = null })
            "CRITERIOS" -> ClinicalCriteriaSelectorView(onBack = { selectedTool = null })
            "BAREMOS" -> PsychometricCalculatorView(onBack = { selectedTool = null })
            "DISTORSIONES" -> CognitiveDistortionsView(onBack = { selectedTool = null })
            "GLOSARIO" -> SemiologyGlossaryView(onBack = { selectedTool = null })
            "INFORMES" -> SoapReportDesignerView(onBack = { selectedTool = null })
            "FLASHCARDS" -> DifferentialDiagnosisFlashcardsView(onBack = { selectedTool = null })
            "PLANIFICADOR" -> TreatmentPlannerView(onBack = { selectedTool = null })
            "EEM" -> MentalStatusExamView(onBack = { selectedTool = null })
            "MANIOBRAS" -> TherapeuticResistanceManeuversView(onBack = { selectedTool = null })
        }
        return
    }

    val filteredTools = remember(selectedCategory) {
        if (selectedCategory == "Todas") PRO_TOOLS
        else PRO_TOOLS.filter { it.category == selectedCategory }
    }

    val groupedTools = remember(filteredTools) {
        filteredTools.groupBy { it.category }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BgPrimary),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            val strings = com.example.ui.i18n.LocalNexusStrings.current
            Column(modifier = Modifier.fillMaxWidth()) {
                NexusLabel(strings.proToolsTag, active = true)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = strings.proToolsTitle,
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.5).sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = strings.proToolsSub,
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }
        }

        item {
            val strings = com.example.ui.i18n.LocalNexusStrings.current
            androidx.compose.foundation.lazy.LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                items(categories) { cat ->
                    val isSelected = cat == selectedCategory
                    val shortLabel = when (cat) {
                        "Todas" -> "${strings.proCatAll} (${PRO_TOOLS.size})"
                        "CONSULTA Y SEGURIDAD" -> strings.proCatSession
                        "EVALUACIÓN Y DIAGNÓSTICO" -> strings.proCatEval
                        "INTERVENCIÓN Y DOCUMENTACIÓN" -> strings.proCatIntervention
                        else -> strings.proCatTraining
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isSelected) TextPrimary else SurfaceCard)
                            .border(
                                1.dp,
                                if (isSelected) TextPrimary else BorderColor,
                                RoundedCornerShape(20.dp)
                            )
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = shortLabel,
                            color = if (isSelected) BgPrimary else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        groupedTools.forEach { (category, tools) ->
            item(key = "header_$category") {
                val strings = com.example.ui.i18n.LocalNexusStrings.current
                val catHeader = when (category) {
                    "CONSULTA Y SEGURIDAD" -> strings.proCatSession.uppercase()
                    "EVALUACIÓN Y DIAGNÓSTICO" -> strings.proCatEval.uppercase()
                    "INTERVENCIÓN Y DOCUMENTACIÓN" -> strings.proCatIntervention.uppercase()
                    else -> strings.proCatTraining.uppercase()
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = catHeader,
                    color = TextTertiary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                    fontFamily = NexusMono
                )
            }

            items(tools, key = { it.id }) { tool ->
                val strings = com.example.ui.i18n.LocalNexusStrings.current
                val lang = strings.langCode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceCard)
                        .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                        .clickable { selectedTool = tool.id }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(tool.accent.copy(alpha = 0.14f))
                            .border(1.dp, tool.accent.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = tool.icon,
                            contentDescription = null,
                            tint = tool.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tool.title(lang),
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = tool.subtitle(lang),
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = tr(lang, "Abrir", "Open", "Öffnen", "Ouvrir", "Abrir", "Apri"),
                        tint = TextTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        item {
            com.example.clinical.NexusAdvancedLabSection(isPremium = true)
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
