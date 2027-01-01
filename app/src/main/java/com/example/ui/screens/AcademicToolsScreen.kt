package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

// Data Class representing preset cases for Simulator
data class ClinicalCase(
    val id: String,
    val title: String,
    val subtitle: String,
    val ageSex: String,
    val description: String,
    val history: String,
    val symptoms: List<String>,
    val questions: List<CaseQuestion>
)

data class CaseQuestion(
    val statement: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

// Data Class representing diagnostic criteria for DSM-5-TR & CIE-11 selection
data class DiagnosticCriteriaDoc(
    val id: String,
    val name: String,
    val dsmCode: String,
    val cieCode: String,
    val category: String,
    val dsmDescription: String,
    val cieDescription: String,
    val criteriaList: List<String>,
    val specifiers: List<String>
)

object AcademicCatalog {
    val cases = listOf(
        ClinicalCase(
            id = "case_1",
            title = "Laura S. - Episodio Depresivo con Síntomas Atípicos",
            subtitle = "Estudio Longitudinal sobre Labilidad e Hipersomnia",
            ageSex = "34 Años, Femenino",
            description = "Estudiante universitaria avanzada que consulta reportando letargia profunda y embotamiento cognitivo severo en los últimos 3 meses.",
            history = "La paciente describe que todo esfuerzo le resulta hercúleo. Reporta dormir entre 10 y 11 horas diarias, y aun así experimenta una pesadez intensa en extremidades ('parálisis de plomo'). Experimenta un incremento drástico de apetito, especialmente carbohidratos, ganando 6 kg. Se describe hipersensible al rechazo social, lo que ha afectado su rendimiento académico.",
            symptoms = listOf(
                "Reactividad del estado de ánimo (mejora ante sucesos positivos inmediatos)",
                "Aumento ponderal significativo y aumento del apetito",
                "Hipersomnia (hipersomnolencia diurna y exceso de descanso nocturno)",
                "Pesadez de plomo en miembros superiores e inferiores",
                "Patrón prolongado de sensibilidad al rechazo interpersonal"
            ),
            questions = listOf(
                CaseQuestion(
                    statement = "¿Cuál es el diagnóstico provisional de Laura según los criterios del DSM-5-TR?",
                    options = listOf(
                        "Trastorno Distímico con inicio temprano.",
                        "Trastorno Depresivo Mayor con características atípicas.",
                        "Trastorno Bipolar II en episodio hipomaníaco.",
                        "Trastorno de Depresión Melancólica grave."
                    ),
                    correctIndex = 1,
                    explanation = "La presencia de reactividad del estado de ánimo acompañada de hipersomnia, parálisis de plomo, aumento de apetito y sensibilidad al rechazo son los criterios patognomónicos del especificador 'con características atípicas' del DSM-5-TR."
                ),
                CaseQuestion(
                    statement = "En la CIE-11, ¿cómo se tipifica prioritariamente este cuadro clínico?",
                    options = listOf(
                        "Trastorno depresivo de una sola sección con fatigabilidad.",
                        "Trastorno afectivo orgánico persistente.",
                        "Trastorno Depresivo Moderado, episodio único.",
                        "Trastorno asténico de la personalidad."
                    ),
                    correctIndex = 2,
                    explanation = "La CIE-11 define los episodios depresivos según severidad (leve, moderado, grave) sin un código categorial aislado de características atípicas sino integrándolas clínicamente en el nivel de disfunción (en este caso Moderado)."
                ),
                CaseQuestion(
                    statement = "¿Con qué trastorno de la personalidad coincide frecuentemente la sensibilidad extrema al rechazo observada en la paciente?",
                    options = listOf(
                        "Trastorno de la Personalidad Evitativa (Grupo C).",
                        "Trastorno de la Personalidad Esquizoide (Grupo A).",
                        "Trastorno de la Personalidad Histriónica (Grupo B).",
                        "Trastorno Esquizotípico de la Personalidad."
                    ),
                    correctIndex = 0,
                    explanation = "La hipersensibilidad al rechazo is un rasgo nuclear en la personalidad evitativa, la cual suele presentar comorbilidad con cuadros depresivos de tinte atípico debido a la auto-inhibición social afectiva."
                ),
                CaseQuestion(
                    statement = "¿Cuál es el tratamiento de psicoterapia con mayor nivel de evidencia científica de acuerdo con las guías APA para este tipo de depresión?",
                    options = listOf(
                        "Terapia Psicoanalítica Clásica focalizada en transferencia.",
                        "Terapia Cognitivo-Conductual (TCC) interactiva y Activación Conductual.",
                        "Terapia Sistémica Familiar sin metas individuales.",
                        "Terapia Gestáltica enfocada exclusivamente en catarsis corporal."
                    ),
                    correctIndex = 1,
                    explanation = "La TCC orientada a la reestructuración del autoconcepto, acoplada a la Activación Conductual para romper el ciclo de inactividad, posee el nivel de recomendación Gold-Standard en las guías internacionales."
                )
            )
        ),
        ClinicalCase(
            id = "case_2",
            title = "Javier M. - Preocupación Crónica y Manifestación Somática",
            subtitle = "Estudio sobre Trastorno de Ansiedad Generalizada",
            ageSex = "28 Años, Masculino",
            description = "Paciente reporta tensión muscular incapacitante, insomnio de conciliación y rumiación incontrolable centrada en el porvenir.",
            history = "Javier indica que 'pasa todo el día asustado por cosas malas que podrían ocurrir'. Es incapaz de descansar; experimenta parestesias leves, cefaleas tensionales diarias, colon irritable y fatiga crónica. Manifiesta que lleva más de 8 meses en este estado de hipervigilancia perpetua, viéndose rebasado por preocupaciones cotidianas.",
            symptoms = listOf(
                "Ansiedad y preocupación excesivas persistentes la mayoría de los días",
                "Dificultad sobresaliente para controlar la preocupación (rumiación)",
                "Tensión muscular marcada con incapacidad de relajación",
                "Irritabilidad y fatigabilidad fácil",
                "Alteración notable del sueño (insomnio inicial)"
            ),
            questions = listOf(
                CaseQuestion(
                    statement = "¿Cuál es la duración mínima exigida por el DSM-5-TR para formular un Trastorno de Ansiedad Generalizada (TAG)?",
                    options = listOf(
                        "1 mes con síntomas continuos.",
                        "3 meses de curso intermitente.",
                        "6 meses de persistencia la mayoría de los días.",
                        "12 meses continuos sin remisión alguna."
                    ),
                    correctIndex = 2,
                    explanation = "Tanto el DSM-5-TR como la CIE-11 proponen un umbral temporal riguroso de mínimo 6 meses de duración para evitar falsos positivos ante estrés situacional transitorio."
                ),
                CaseQuestion(
                    statement = "¿Qué componente psicofisiológico es un hallazgo típico en la evaluación psicométrica del TAG?",
                    options = listOf(
                        "Hiperactividad autonómica simpática sostenida (tensión muscular permanente).",
                        "Bradicardia refleja y episodios disociativos catatónicos.",
                        "Anestesia somática localizada en miembros superiores.",
                        "Ausencia absoluta de respuesta galvánica galvánica muscular."
                    ),
                    correctIndex = 0,
                    explanation = "A diferencia de las crisis de pánico que cursan con picos agudos de descarga simpática, el TAG genera una tensión muscular sostenida sorda junto a hiperactividad simpática persistente de baja densidad."
                ),
                CaseQuestion(
                    statement = "De acuerdo con el modelo cognitivo de Borkovec, ¿cuál es la función psicológica primaria de la preocupación en el TAG?",
                    options = listOf(
                        "Generar estimulación de dopamina para contrarrestar la apatía.",
                        "Evitación cognitiva de imágenes afectivas altamente perturbadoras mediante el procesamiento lingüístico abstracto.",
                        "Provocar empatía social mediante conductas secundarias de desamparo.",
                        "Desarrollar capacidades de resolución matemática compleja."
                    ),
                    correctIndex = 1,
                    explanation = "Borkovec formuló que la rumiación verbal o rumiación abstracta actúa como un mecanismo de evitación conductual-cognitiva: impide procesar imágenes emocionales somáticas profundas y mantiene al cerebro anestesiado en un loop lingüístico infértil."
                )
            )
        ),
        ClinicalCase(
            id = "case_3",
            title = "Elena R. - Secuela Traumática con Hiperreactividad Diferida",
            subtitle = "Complejo de Estrés Postraumático Crónico",
            ageSex = "41 Años, Femenino",
            description = "Elena consulta tras experimentar episodios recurrentes de terror nocturno, evitación de estímulos viales y desapego afectivo progresivo.",
            history = "Sobreviviente de un colapso estructural severo en su espacio de trabajo hace 14 meses. Describe pesadillas vívidas en las que revive el estruendo con detalle sensorial absoluto (intrusión). Refuta activamente hablar del evento, evita cruzar cerca de obras civiles y reporta un estado constante de sobresalto (hipervigilancia) que le impide entablar diálogos calmados.",
            symptoms = listOf(
                "Recuerdos intrusivos angustiosos recurrentes (flashbacks sensoriales)",
                "Pesadillas de contenido terrorífico e hiperrealista",
                "Evitación sistemática duradera de pensamientos y lugares asociados",
                "Hipervigilancia y respuesta de sobresalto exagerada",
                "Desapego emocional selectivo de sus familiares"
            ),
            questions = listOf(
                CaseQuestion(
                    statement = "¿Cuál es el núcleo sintomatológico cardinal del TEPT que diferencia este trastorno de un duelo o cuadro ansioso común?",
                    options = listOf(
                        "La presencia de labilidad de humor estacional.",
                        "La tríada de Intrusión (memorias involuntarias), Evitación activa y Alteraciones cognitivas/hiperalerta.",
                        "Labilidad psicomotora diurna y pérdida selectiva de apetito.",
                        "La necesidad compulsiva de realizar rituales de aseo doméstico."
                    ),
                    correctIndex = 1,
                    explanation = "El TEPT se caracteriza por la constelación de re-experimentación traumática (intrusiones), evitación persistente de recordatorios del trauma y un estado de hiperactivación/alerta autonómica refractaria."
                ),
                CaseQuestion(
                    statement = "¿Qué estructura neurobiológica clave del sistema límbico suele mostrar hiperactividad funcional ante la exposición a recordatorios de trauma?",
                    options = listOf(
                        "La corteza cerebral parietal asociativa.",
                        "El lóbulo occipital posterior.",
                        "La amígdala cerebral anterior.",
                        "La glándula pineal reguladora de melatonina."
                    ),
                    correctIndex = 2,
                    explanation = "La amígdala cerebral se encuentra sobre-reactiva en pacientes con TEPT, respondiendo de forma desproporcionada ante señales ambientales neutras interpretándolas como amenazas letales inminentes."
                ),
                CaseQuestion(
                    statement = "¿Cuál es la intervención psicoterapéutica de primera línea altamente recomendada para procesar memorias traumáticas?",
                    options = listOf(
                        "Terapia de Desensibilización y Reprocesamiento por Movimientos Oculares (EMDR).",
                        "Terapia Racional Emotiva Conductual aplicada en círculos comunitarios.",
                        "Terapia Cognitiva Focal en relajación muscular simple sin exposición.",
                        "Psicodrama familiar multidimensional de roles cruzados."
                    ),
                    correctIndex = 0,
                    explanation = "EMDR y la Terapia de Exposición Prolongada cuentan con el máximo nivel de evidencia científica según la OMS y la APA para la flexibilización cognitiva y reprocesamiento de memorias ligadas al trauma."
                )
            )
        )
    )

    val diagnosticCriteriaSet = listOf(
        DiagnosticCriteriaDoc(
            id = "dsm_1",
            name = "Trastorno Depresivo Mayor (TDM)",
            dsmCode = "296.3x (F33)",
            cieCode = "6A70",
            category = "Estado de Ánimo",
            dsmDescription = "Presencia de cinco o más de los síntomas durante un período de dos semanas, representando un cambio del funcionamiento previo. Al menos uno de los síntomas debe ser humor depresivo o pérdida de interés.",
            cieDescription = "Se caracteriza por un episodio de humor depresivo persistente o pérdida marcada de interés/placer la mayor parte de los días de duración mínima de 14 días, acompañado de falta de concentración, fatiga, culpa o cambios basales de peso.",
            criteriaList = listOf(
                "A-1: Estado de ánimo deprimido la mayor parte del día, casi todos los días.",
                "A-2: Disminución acusada del interés o de la capacidad para el placer (anhedonia).",
                "A-3: Pérdida significativa de peso sin régimen o aumento de peso, fluctuación del apetito.",
                "A-4: Insomnio o hipersomnia casi todos los días.",
                "A-5: Agitación o retraso psicomotor casi todos los días (observable por otros).",
                "A-6: Fatiga o pérdida de energía casi todos los días.",
                "A-7: Sentimientos de inutilidad o de culpa excesiva o inapropiada.",
                "A-8: Disminución de la capacidad para pensar o concentrarse, o para tomar decisiones.",
                "A-9: Pensamientos de muerte recurrentes, ideación suicida o plan/intento estructural.",
                "B: Síntomas causan malestar clínicamente significativo o deterioro social/laboral.",
                "C: Episodio no se puede atribuir a efectos fisiológicos de una sustancia."
            ),
            specifiers = listOf(
                "Con Características Atípicas (hipersomnia, parálisis de plomo, aumento apetito)",
                "Con Características Melancólicas (despertar precoz, culpa excesiva, anhedonia total)",
                "Con Ansiedad Coexistente (tensión, inquietud, dificultad de concentración)",
                "Con Rasgos Psicóticos (ideas delirantes o alucinaciones congruentes/incongruentes)",
                "Con Inicio en el Periparto (comienzo durante el embarazo o en las primeras 4 semanas postparto)"
            )
        ),
        DiagnosticCriteriaDoc(
            id = "dsm_2",
            name = "Trastorno de Ansiedad Generalizada (TAG)",
            dsmCode = "300.02 (F41.1)",
            cieCode = "6B00",
            category = "Trastornos de Ansiedad",
            dsmDescription = "Ansiedad y preocupación excesivas (expectativa aprensiva) sobre una amplia gama de eventos, que ocurren la mayoría de los días durante al menos 6 meses.",
            cieDescription = "Preocupación marcada, persistente y generalizada centrado en problemas de la vida cotidiana de duración mínima de seis meses, no asociada a crisis de pánico aisladas.",
            criteriaList = listOf(
                "A: Ansiedad y preocupación excesiva (anticipación aprensiva) por mínimo 6 meses.",
                "B: Al individuo le resulta difícil controlar la preocupación.",
                "C-1: Inquietud o sensación de estar atrapado o con los nervios de punta.",
                "C-2: Facilidad para fatigarse o cansancio inespecífico.",
                "C-3: Dificultad para concentrarse o quedarse con la mente en blanco.",
                "C-4: Irritabilidad marcada ante eventos cotidianos.",
                "C-5: Tensión muscular palpable o contracturas asociadas.",
                "C-6: Problemas de sueño (dificultad para conciliar o mantener el sueño).",
                "D: Provoca deterioro funcional clínicamente significativo.",
                "E: Descarte de consumo de sustancias u otra afección médica (tiroidismo, etc.)"
            ),
            specifiers = listOf(
                "Curso Episódico o Intermitente",
                "Comorbilidad con Sintomatología Depresiva",
                "Asociado a Rasgos de Personalidad Evitativa"
            )
        ),
        DiagnosticCriteriaDoc(
            id = "dsm_3",
            name = "Trastorno Límite de la Personalidad (TLP)",
            dsmCode = "301.83 (F60.3)",
            cieCode = "6D11.0",
            category = "Personalidad",
            dsmDescription = "Un patrón dominante de inestabilidad de las relaciones interpersonales, de la autoimagen y de los afectos, e impulsividad intensa, que comienza en las primeras etapas de la edad adulta y está presente en diversos contextos.",
            cieDescription = "Disfunción de la personalidad caracterizada por inestabilidad afectiva recurrente, dificultades en el control de impulsos perjudiciales y autoimagen deficitaria fluctuante.",
            criteriaList = listOf(
                "1: Esfuerzos desesperados para evitar el desamparo real o imaginado.",
                "2: Relaciones interpersonales inestables e intensas (extremos de idealización y devaluación).",
                "3: Alteración de la identidad: autoimagen o sentido del yo marcadamente inestable.",
                "4: Impulsividad en dos o más áreas potencialmente autolesivas (gastos, sexo, drogas).",
                "5: Comportamiento, actitud o amenazas recurrentes de suicidio, o automutilación.",
                "6: Inestabilidad afectiva debida a una reactividad notable del estado de ánimo (episodios agudos de disforia).",
                "7: Sensación crónica de vacío existencial.",
                "8: Enfado inapropiado e intenso, o dificultad para controlar la ira.",
                "9: Ideas paranoides transitorias relacionadas con el estrés o síntomas disociativos graves."
            ),
            specifiers = listOf(
                "Manifestación de Tipo Impulsivo",
                "Manifestación de Tipo Límite Clásico",
                "Asociado a Trastorno por Estrés Postraumático Complejo"
            )
        )
    )
}

// Bottom bar toggle or top bar toggle inside test screen
@Composable
fun TestScreenModeHeader(
    isAcademic: Boolean,
    onToggleAcademic: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 24.dp, vertical = 14.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0C0C0E))
            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
            .padding(4.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(if (!isAcademic) Color.White else Color.Transparent)
                .clickable { onToggleAcademic(false) }
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "EVALUACIÓN CLÍNICA",
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.5.sp,
                color = if (!isAcademic) Color.Black else Color.White.copy(alpha = 0.45f)
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(if (isAcademic) Color.White else Color.Transparent)
                .clickable { onToggleAcademic(true) }
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.School,
                    contentDescription = null,
                    tint = if (isAcademic) Color.Black else Color.White.copy(alpha = 0.45f),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    "PRACTICA ACADEMICA",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.5.sp,
                    color = if (isAcademic) Color.Black else Color.White.copy(alpha = 0.45f)
                )
            }
        }
    }
}

// Dashboard for Academic Tools selection
@Composable
fun AcademicToolsDashboardView(
    onSelectTool: (String) -> Unit,
    onToggleTab: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        TestScreenModeHeader(isAcademic = true, onToggleAcademic = { onToggleTab() })

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Text(
                        "GABINETE ACADÉMICO CLINICO",
                        style = Typography.headlineLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Suite interactiva diseñada para la formación práctica, simulación de diagnóstico y análisis de directrices APA / OMS de estudiantes de psicología y psiquiatría.",
                        style = Typography.bodyMedium,
                        color = Color(0xFFA1A1AA)
                    )
                }
            }

            // TOOL 1: CASE SIMULATOR
            item {
                AcademicToolCard(
                    title = "Simulador de Casos Clínicos",
                    description = "Entrena el ojo clínico. Resuelve viñetas de casos reales, diagnostica specifiers y recibe evaluaciones formales del supervisor clínico.",
                    icon = Icons.Default.Groups,
                    badgeText = "PRÁCTICA INTERACTIVA",
                    onClick = { onSelectTool("CASOS") }
                )
            }

            // TOOL 2: DSM-5-TR / CIE-11 SELECTOR
            item {
                AcademicToolCard(
                    title = "Selector de Criterios Diagnósticos",
                    description = "Consulte, compruebe y formule borradores clínicos de trastornos según criterios del DSM-5-TR y CIE-11 de manera inmediata.",
                    icon = Icons.Default.MenuBook,
                    badgeText = "SINTOMATOLOGÍA COMPARATIVA",
                    onClick = { onSelectTool("CRITERIOS") }
                )
            }

            // TOOL 3: PSYCHOMETRIC CALCULATOR
            item {
                AcademicToolCard(
                    title = "Calculadora de Baremos Psicométricos",
                    description = "Ingrese puntajes directos de inventarios (BDI-II, HAM-A, GAD-7) para computar percentiles, gravedad e implicaciones diagnósticas.",
                    icon = Icons.Default.Calculate,
                    badgeText = "BAREMACIÓN CLÍNICA ESTÁNDAR",
                    onClick = { onSelectTool("BAREMOS") }
                )
            }

            // TOOL 4: COGNITIVE DISTORTIONS
            item {
                AcademicToolCard(
                    title = "Entrenador en Distorsiones Cognitivas",
                    description = "Aprende a identificar sesgos cognitivos en el discurso de pacientes bajo el modelo de Aaron Beck. Práctica interactiva con feedback terapéutico.",
                    icon = Icons.Default.School,
                    badgeText = "ENTRENAMIENTO TCC",
                    onClick = { onSelectTool("DISTORSIONES") }
                )
            }

            // TOOL 5: PSYCHOPATHOLOGICAL SEMIOLOGY
            item {
                AcademicToolCard(
                    title = "Buscador Semiológico y Terminología",
                    description = "Glosario interactivo de signos y síntomas psicopatológicos (labilidad, ecolalia, anhedonia). Incluye micro-desafíos de correlación de términos.",
                    icon = Icons.Default.Search,
                    badgeText = "VOCABULARIO CLÍNICO",
                    onClick = { onSelectTool("GLOSARIO") }
                )
            }

            // TOOL 6: REPORTS & SOAP DOCUMENTER
            item {
                AcademicToolCard(
                    title = "Diseñador de Informes y Notas SOAP",
                    description = "Redacte bitácoras clínicas estructuradas SOAP y reportes de evaluación adaptados a directrices APA. Compila borradores exportables de inmediato.",
                    icon = Icons.Default.MenuBook,
                    badgeText = "REDACCIÓN CLÍNICA",
                    onClick = { onSelectTool("INFORMES") }
                )
            }

            // TOOL 7: DIFFERENTIAL DIAGNOSIS FLASHCARDS
            item {
                AcademicToolCard(
                    title = "Flashcards de Diagnóstico Diferencial",
                    description = "Entrena el diagnóstico comparativo con el sistema de tarjetas interactivas de repetición espaciada. Domina distinciones clave en sintomatología del DSM-5-TR.",
                    icon = Icons.Default.Layers,
                    badgeText = "REPASO ESTUDIANTIL",
                    onClick = { onSelectTool("FLASHCARDS") }
                )
            }

            // TOOL 8: TREATMENT PLANNER
            item {
                AcademicToolCard(
                    title = "Diseñador de Planes de Tratamiento (TCC/ACT)",
                    description = "Generador interactivo de planes de intervención para profesionales. Defina objetivos dinámicos, técnicas psicoterapéuticas basadas en evidencia y exporte directrices clínicas.",
                    icon = Icons.Default.Assignment,
                    badgeText = "SOPORTE PROFESIONAL",
                    onClick = { onSelectTool("PLANIFICADOR") }
                )
            }

            // TOOL 9: MENTAL STATUS EXAM (EEM)
            item {
                AcademicToolCard(
                    title = "Examen del Estado Mental (EEM)",
                    description = "Evaluador secuencial de las 9 funciones psíquicas fundamentales (Aspecto, Actitud, Psicomotricidad, Humor, Pensamiento, Sensopercepción, Cognición, e Insight). Compila narrativas clínicas profesionales.",
                    icon = Icons.Default.Psychology,
                    badgeText = "EVALUACIÓN CLÍNICA COMPLETA",
                    onClick = { onSelectTool("EEM") }
                )
            }

            // TOOL 10: ADVANCED CLINICAL MANEUVERS LABORATORY (EXCLUSIVE)
            item {
                AcademicToolCard(
                    title = "Laboratorio de Maniobras y Resistencia Clínica",
                    description = "Simulador interactivo avanzado de sintonía y paradoja terapéutica. Domine el manejo de transferencia hostil, intelectualización, desvío evasivo y rebelión del encuadre mediante maniobras de contrarresto de élite.",
                    icon = Icons.Default.Bolt,
                    badgeText = "CONTRARRESTO DE ÉLITE - EXCLUSIVO",
                    onClick = { onSelectTool("MANIOBRAS") }
                )
            }
        }
    }
}

@Composable
fun AcademicToolCard(
    title: String,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    badgeText: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0F0F11))
            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(20.dp)
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = icon, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = badgeText,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = Color.White.copy(alpha = 0.60f),
                    modifier = Modifier
                        .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                description,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(
                    "INICIAR HERRAMIENTA",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.5.sp,
                    color = Color.White
                )
                Icon(imageVector = Icons.Default.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
            }
        }
    }
}


// --- 1. CLINICAL CASE SIMULATOR VIEW ---
@Composable
fun ClinicalCaseSimulatorView(onBack: () -> Unit) {
    val customCases = remember { androidx.compose.runtime.mutableStateListOf(*AcademicCatalog.cases.toTypedArray()) }
    var activeCaseIndex by remember { mutableStateOf<Int?>(null) }
    
    // CASE GENERATOR CONTROLLER STATES
    var customAge by remember { mutableStateOf(35f) }
    var customComplexity by remember { mutableStateOf("Moderada") }
    var customSymptom by remember { mutableStateOf("Ansiedad Aguda") }

    if (activeCaseIndex != null) {
        ActiveCasePlaythroughView(
            clinicalCase = customCases[activeCaseIndex!!],
            onExit = { activeCaseIndex = null }
        )
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF18181B))
                ) {
                    Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Atrás", tint = Color.White, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text("SIMULADOR DE CASOS", fontSize = 10.sp, letterSpacing = 1.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                    Text("Historiales Clínicos Interactivos", fontSize = 18.sp, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                // AUTOGENERADOR INTELIGENTE DE CASOS CLÍNICOS (NIVEL DOCENTE)
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0C0C0E), RoundedCornerShape(12.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                            .padding(16.dp)
                    ) {
                        Text(
                            "AUTOGENERADOR DE CASOS CLÍNICOS DOCENTE",
                            color = Color.Cyan,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.2.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Configure parámetros para autogenerar expedientes de estudio multi-dimensionales únicos.",
                            color = Color.LightGray,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Sliders & Toggles segment
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Edad estimada:", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("${customAge.toInt()} años", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        }
                        Slider(
                            value = customAge,
                            onValueChange = { customAge = it },
                            valueRange = 18f..80f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color.White,
                                inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                            )
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Complexity Button Selector
                            Column(modifier = Modifier.weight(1.3f)) {
                                Text("Complejidad:", color = Color.Gray, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(3.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color.Black, RoundedCornerShape(6.dp))
                                        .border(0.5.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                        .clickable {
                                            customComplexity = when (customComplexity) {
                                                "Fácil" -> "Moderada"
                                                "Moderada" -> "Crítica"
                                                else -> "Fácil"
                                            }
                                        }
                                        .padding(8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(customComplexity.uppercase(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }

                            // Symptom Selector
                            Column(modifier = Modifier.weight(1.7f)) {
                                Text("Manifestación principal:", color = Color.Gray, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(3.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color.Black, RoundedCornerShape(6.dp))
                                        .border(0.5.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                        .clickable {
                                            customSymptom = when (customSymptom) {
                                                "Ansiedad Aguda" -> "Delirios Persecutorios"
                                                "Delirios Persecutorios" -> "Depresión Mayor"
                                                "Depresión Mayor" -> "Somatización"
                                                else -> "Ansiedad Aguda"
                                            }
                                        }
                                        .padding(8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(customSymptom.uppercase(), color = Color.Cyan, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = {
                                val newId = "custom_case_" + customCases.size
                                val isFemale = (customAge.toInt() % 2 == 0)
                                val ageLabel = "${customAge.toInt()} años, ${if (isFemale) "Femenino" else "Masculino"}"
                                
                                val newCase = ClinicalCase(
                                    id = newId,
                                    title = "Caso Clínico: ${customSymptom} Reactivo",
                                    subtitle = "Evaluación Didáctica - Grado: ${customComplexity.uppercase()}",
                                    ageSex = ageLabel,
                                    description = "Paciente cursa un cuadro de ${customSymptom.lowercase()} severa con repercusiones funcionales del estado de ánimo.",
                                    history = "Presenta hace dos meses incremento gradual en la hipervigilancia cognitiva acoplada con disturbios del sueno. El docente evaluará abordajes y criterio diferenciado.",
                                    symptoms = listOf(customSymptom, "Hipervigilancia cognitiva", "Insomnio reactivo"),
                                    questions = listOf(
                                        CaseQuestion(
                                            statement = "¿Cuál es la recomendación semiológica prioritaria para este cuadro?",
                                            options = listOf(
                                                "Evaluar patrones de ideación y rigidez rítmica de-escalando estímulos", 
                                                "Prescribir terapia somática pasiva", 
                                                "Remisión inmediata sin de-escalar"
                                            ),
                                            correctIndex = 0,
                                            explanation = "Se requiere de-escalar los ciclos rítmicos cognitivos mediante canalización consciente estructurada."
                                        ),
                                        CaseQuestion(
                                            statement = "¿Qué parámetro facial en local del HUD de LiveVision estima reactividad somatizada?",
                                            options = listOf(
                                                "La temperatura y rastro autonómico periférico", 
                                                "El parpadeo cognitivo y tensión moderada de fibras mandibulares", 
                                                "El pulso capilar carotídeo"
                                            ),
                                            correctIndex = 1,
                                            explanation = "La tensión mandibular local (HUD LiveVision) refleja fielmente el grado de estimulación autonómica cerebral."
                                        )
                                    )
                                )
                                customCases.add(0, newCase)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(imageVector = Icons.Default.Description, contentDescription = null, tint = Color.Black)
                                Text("COMPILAR CASO DOCENTE INTEGRAL", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                items(customCases.size) { index ->
                    val c = customCases[index]
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0F0F11))
                            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                            .clickable { activeCaseIndex = index }
                            .padding(18.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = c.ageSex.uppercase(),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp,
                                    color = Color.White.copy(alpha = 0.5f)
                                )
                                Box(
                                    modifier = Modifier
                                        .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("Caso Académico ${index+1}", fontSize = 8.sp, color = Color.White, fontWeight = FontWeight.Black)
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(c.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(c.subtitle, fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(top = 2.dp))
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(c.description, fontSize = 11.sp, color = TextSecondary, maxLines = 2)
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("ANALIZAR EXPEDIENTE", fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, color = Color.White)
                                Icon(imageVector = Icons.Default.Launch, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ActiveCasePlaythroughView(
    clinicalCase: ClinicalCase,
    onExit: () -> Unit
) {
    var stepIndex by remember { mutableStateOf(-1) } // -1: Viñeta/Caso, >=0: Preguntas, -2: Feedback final
    val totalQuestions = clinicalCase.questions.size
    val userAnswers = remember { mutableStateListOf<Int>() }
    var currentSelectedOption by remember { mutableStateOf<Int?>(null) }
    var score by remember { mutableStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        // Upper Title Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        if (stepIndex == -1) onExit() else {
                            if (stepIndex == -2) onExit() else {
                                stepIndex = -1
                                userAnswers.clear()
                                currentSelectedOption = null
                            }
                        }
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF18181B))
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Salir", tint = Color.White, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text("EJECUCIÓN DE SIMULACIÓN", fontSize = 8.sp, letterSpacing = 1.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                    Text(clinicalCase.title.split("-").first().trim(), fontSize = 15.sp, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }

            if (stepIndex >= 0) {
                Text(
                    "Pregunta ${stepIndex + 1}/$totalQuestions",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        // Simulated Stage Play area
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(20.dp))

            when (stepIndex) {
                -1 -> { // Showcase Vignette
                    Text(
                        "INFORME INICIAL Y ANTECEDENTES",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = Color.White.copy(alpha = 0.45f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0C0C0E))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                            .padding(16.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(modifier = Modifier.size(8.dp).background(Color.White, CircleShape))
                                Text(clinicalCase.ageSex, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = clinicalCase.history,
                                fontSize = 12.sp,
                                lineHeight = 19.sp,
                                color = TextSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        "CUADRO SINTOMATOLÓGICO INDUCIDO",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = Color.White.copy(alpha = 0.45f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    clinicalCase.symptoms.forEach { sym ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text(sym, fontSize = 11.sp, color = TextSecondary)
                        }
                    }

                    Spacer(modifier = Modifier.height(32.dp))

                    Button(
                        onClick = { stepIndex = 0 },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("EMPEZAR EVALUACIÓN FORMAL", fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp)
                    }
                }

                -2 -> { // Grading Screen
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    ) {
                        Icon(imageVector = Icons.Default.WorkspacePremium, contentDescription = null, tint = Color.White, modifier = Modifier.size(64.dp))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "HOJA DE EVALUACIÓN ACADÉMICA",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.sp,
                            color = Color.White.copy(alpha = 0.4f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Calificación: $score / $totalQuestions Correctas",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        val passPercent = (score.toFloat() / totalQuestions * 100).toInt()
                        Text(
                            text = if (passPercent >= 75) "APTO - EXCELENCIA CLÍNICA" else "REQUERIMIENTO DE RETROALIMENTACIÓN",
                            color = if (passPercent >= 75) Color.White else Color.Gray,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        )

                        Spacer(modifier = Modifier.height(28.dp))
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.15f)))
                        Spacer(modifier = Modifier.height(20.dp))

                        Text(
                            "DICTAMEN EXPLICATIVO DE MATRICES",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp,
                            color = Color.White,
                            modifier = Modifier.align(Alignment.Start)
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        clinicalCase.questions.forEachIndexed { i, q ->
                            val userAnswer = userAnswers.getOrNull(i)
                            val isCorrect = userAnswer == q.correctIndex

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF09090B))
                                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                                    .padding(14.dp)
                            ) {
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isCorrect) Icons.Default.CheckCircle else Icons.Default.Cancel,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            "Reactivo ${i + 1}: ${if (isCorrect) "CRITERIO LOGRADO" else "DISCREPANCIA"}",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color.White
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(q.statement, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        "Tu respuesta: ${q.options.getOrNull(userAnswer ?: -1) ?: "N/A"}",
                                        fontSize = 11.sp,
                                        color = if (isCorrect) Color.White.copy(alpha = 0.8f) else Color.Gray
                                    )
                                    if (!isCorrect) {
                                        Text(
                                            "Opción correcta: ${q.options[q.correctIndex]}",
                                            fontSize = 11.sp,
                                            color = Color.White,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Justificación: ${q.explanation}",
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        color = Color.Gray
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(30.dp))

                        Button(
                            onClick = onExit,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        ) {
                            Text("VOLVER AL GABINETE", fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }

                else -> { // Active questions layout
                    val currentQuestion = clinicalCase.questions[stepIndex]

                    Text(
                        "REQUISICIÓN DE ANÁLISIS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = Color.White.copy(alpha = 0.45f)
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = currentQuestion.statement,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 22.sp,
                        color = Color.White
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    currentQuestion.options.forEachIndexed { optIndex, optionText ->
                        val isSelected = currentSelectedOption == optIndex
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) Color.White else Color(0xFF0F0F11))
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { currentSelectedOption = optIndex }
                                .padding(16.dp)
                        ) {
                            Text(
                                text = optionText,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold,
                                color = if (isSelected) Color.Black else Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(36.dp))

                    Button(
                        onClick = {
                            if (currentSelectedOption != null) {
                                userAnswers.add(currentSelectedOption!!)
                                if (currentSelectedOption == currentQuestion.correctIndex) {
                                    score++
                                }

                                if (stepIndex + 1 < totalQuestions) {
                                    stepIndex++
                                    currentSelectedOption = null
                                } else {
                                    stepIndex = -2 // End playthrough, show grades
                                }
                            }
                        },
                        enabled = currentSelectedOption != null,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Text(
                            text = if (stepIndex + 1 == totalQuestions) "EFECTUAR EVALUACIÓN" else "SIGUIENTE PREGUNTA",
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}


// --- 2. CLINICAL CRITERIA SELECTOR VIEW ---
@Composable
fun ClinicalCriteriaSelectorView(onBack: () -> Unit) {
    val catalog = AcademicCatalog.diagnosticCriteriaSet
    var selectedDocIndex by remember { mutableStateOf(0) }
    val criteriaSet = catalog[selectedDocIndex]

    // Local checklist criteria indices selected
    val checkedIndices = remember(selectedDocIndex) { mutableStateListOf<Int>() }
    var noteText by remember { mutableStateOf("") }
    val clipboardManager = LocalClipboardManager.current

    var generatedReport by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        // Top Back Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF18181B))
            ) {
                Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Atrás", tint = Color.White, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text("GABINETE DE CRITERIOS", fontSize = 8.sp, letterSpacing = 1.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                Text("Selector DSM-5-TR y CIE-11", fontSize = 18.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        // Horizontal Row Selector for Disorders
        androidx.compose.foundation.lazy.LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(catalog.size) { idx ->
                val doc = catalog[idx]
                val isSelected = selectedDocIndex == idx
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(32.dp))
                        .background(if (isSelected) Color.White else Color(0xFF121214))
                        .border(
                            width = 1.dp,
                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(32.dp)
                        )
                        .clickable {
                            selectedDocIndex = idx
                            generatedReport = ""
                            noteText = ""
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = doc.name,
                        color = if (isSelected) Color.Black else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Contents layout
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // Unified comparative codification card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0C0C0E))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                    .padding(16.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("CÓDIGO DSM-5-TR", fontSize = 9.sp, fontWeight = FontWeight.Black, color = Color.LightGray)
                            Text(criteriaSet.dsmCode, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("CÓDIGO CIE-11", fontSize = 9.sp, fontWeight = FontWeight.Black, color = Color.LightGray)
                            Text(criteriaSet.cieCode, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    Spacer(modifier = Modifier.height(10.dp))

                    Text("DESCRIPCIÓN OPERATIVA DSM-5-TR", fontSize = 10.sp, fontWeight = FontWeight.Black, color = Color.White)
                    Text(criteriaSet.dsmDescription, fontSize = 11.sp, lineHeight = 16.sp, color = TextSecondary, modifier = Modifier.padding(top = 4.dp))

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("DESCRIPCIÓN OPERATIVA CIE-11", fontSize = 10.sp, fontWeight = FontWeight.Black, color = Color.White)
                    Text(criteriaSet.cieDescription, fontSize = 11.sp, lineHeight = 16.sp, color = TextSecondary, modifier = Modifier.padding(top = 4.dp))
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                "CHECKLIST DE SÍNTOMAS COTEJADOS",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text("Seleccione cuáles de los siguientes criterios obligatorios observa en su paciente hipotético:", fontSize = 11.sp, color = Color.Gray)

            Spacer(modifier = Modifier.height(12.dp))

            // Checklist lists
            criteriaSet.criteriaList.forEachIndexed { index, criterion ->
                val isChecked = checkedIndices.contains(index)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isChecked) Color.White.copy(alpha = 0.05f) else Color.Transparent)
                        .clickable {
                            if (checkedIndices.contains(index)) checkedIndices.remove(index) else checkedIndices.add(index)
                        }
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .border(1.2.dp, if (isChecked) Color.White else Color.Gray, RoundedCornerShape(4.dp))
                            .background(if (isChecked) Color.White else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isChecked) {
                            Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                        }
                    }
                    Text(
                        text = criterion,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = if (isChecked) Color.White else TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                "ESPECIFICADORES DIAGNÓSTICOS CLINIK",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(8.dp))

            criteriaSet.specifiers.forEach { spec ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(14.dp))
                    Text(spec, fontSize = 11.sp, color = TextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                "HISTORIAL/EVIDENCIAS DE OBSERVACIÓN CLÍNICA",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(10.dp))

            // TextField for clinical records notes
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Escribe tus fundamentaciones o síntomas adicionales...", fontSize = 11.sp) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                    focusedLabelColor = Color.White,
                    unfocusedLabelColor = Color.Gray,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                )
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    val count = checkedIndices.size
                    val total = criteriaSet.criteriaList.size
                    val report = """
                        ===================================================
                        IMPRESIÓN DIAGNÓSTICA FORMAL (GABINETE ACADÉMICO)
                        NEXUS COGNITIVE ENGINE v2.8-NXS
                        ===================================================
                        Fórmula Diagnóstica: ${criteriaSet.name}
                        Código DSM-5-TR: ${criteriaSet.dsmCode} | CIE-11: ${criteriaSet.cieCode}
                        ---------------------------------------------------
                        SÍNTOMAS CRITERIALES CONSTATADOS: $count de $total criterios cumplidos.
                        
                        CRITERIOS COMPILADOS:
                        ${checkedIndices.joinToString("\n") { " [✓] " + criteriaSet.criteriaList[it] }}
                        
                        EVIDENCIA DE ANÁLISIS CLÍNICO REGISTRADA:
                        ${noteText.ifBlank { "Ninguna observación adicional ingresada." }}
                        ---------------------------------------------------
                        Emitido por Psicólogo/Estudiante en adiestramiento clínico.
                        Fecha de la simulación: ${java.text.SimpleDateFormat("dd/MM/yyyy HH:mm").format(java.util.Date())}
                        ===================================================
                    """.trimIndent()
                    generatedReport = report
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("COMPILAR IMPRESIÓN DIAGNÓSTICA", fontSize = 11.sp, fontWeight = FontWeight.Black)
            }

            if (generatedReport.isNotBlank()) {
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0F0F12))
                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                        .padding(16.dp)
                ) {
                    Column {
                        Text(
                            text = generatedReport,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = Color.LightGray,
                            lineHeight = 14.sp
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(generatedReport))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("COPIAR AL PORTAPAPELES", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}


// --- 3. PSYCHOMETRIC CALCULATOR VIEW ---
@Composable
fun PsychometricCalculatorView(onBack: () -> Unit) {
    var selectedScale by remember { mutableStateOf("BDI-II") } // "BDI-II", "HAM-A", "GAD-7"
    var rawScoreInput by remember { mutableStateOf("") }

    var calculationPerformed by remember { mutableStateOf(false) }
    var severityText by remember { mutableStateOf("") }
    var percentileStr by remember { mutableStateOf("") }
    var recommendationText by remember { mutableStateOf("") }

    val numericScore = rawScoreInput.toIntOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        // Back toolbar Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF18181B))
            ) {
                Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Atrás", tint = Color.White, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text("HERRAMIENTAS DE BAREMACIÓN", fontSize = 8.sp, letterSpacing = 1.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                Text("Calculadora Psicométrica", fontSize = 18.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                "1. SELECCIONAR ESCALA A BAREMAR",
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(12.dp))

            // Selector Tabs for Scales
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0F0F11))
                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("BDI-II", "HAM-A", "GAD-7").forEach { scale ->
                    val isSelected = selectedScale == scale
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) Color.White else Color.Transparent)
                            .clickable {
                                selectedScale = scale
                                calculationPerformed = false
                                rawScoreInput = ""
                            }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = scale,
                            color = if (isSelected) Color.Black else Color.Gray,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Brief scale descriptions
            val descriptionAndLimits = when (selectedScale) {
                "BDI-II" -> "Inventario de Depresión de Beck. Mide síntomas cognitivos, somáticos y afectivos de depresión. Rango: 0 a 63 puntos."
                "HAM-A" -> "Escala de Ansiedad de Hamilton. Útil para valorar sintomatología de ansiedad de forma somática y psíquica. Rango: 0 a 56 puntos."
                else -> "Cuestionario de Diagnóstico de Ansiedad Generalizada GAD-7. Sensible a variaciones funcionales rápidas. Rango: 0 a 21 puntos."
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF0E0E10))
                    .padding(14.dp)
            ) {
                Text(descriptionAndLimits, fontSize = 11.sp, color = TextSecondary, lineHeight = 16.sp)
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                "2. INGRESAR PUNTAJE BRUTO DIRECTO",
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = rawScoreInput,
                onValueChange = {
                    if (it.isEmpty() || it.toIntOrNull() != null) {
                        rawScoreInput = it
                        calculationPerformed = false
                    }
                },
                label = { Text("Puntaje Directo / Bruto", fontSize = 11.sp) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                    focusedLabelColor = Color.White,
                    unfocusedLabelColor = Color.Gray,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                )
            )

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = {
                    if (numericScore != null) {
                        calculationPerformed = true
                        when (selectedScale) {
                            "BDI-II" -> {
                                val score = numericScore.coerceIn(0, 63)
                                when {
                                    score <= 13 -> {
                                        severityText = "SINTOMATOLOGÍA MÍNIMA / AUSENTE"
                                        percentileStr = "Rango de Normatividad (Percentil 10 a 45)"
                                        recommendationText = "Patrón dentro de desviaciones comunes de control. No se detectan indicadores críticos clínicos. Plan de mantenimiento estándar."
                                    }
                                    score <= 19 -> {
                                        severityText = "DEPRESIÓN LEVE"
                                        percentileStr = "Percentil 50 a 65 (Z-Score: +0.25)"
                                        recommendationText = "Psicoterapia cognitivo-conductual (TCC) de baja intensidad con enfoque en psicoeducación y hábitos adaptativos."
                                    }
                                    score <= 28 -> {
                                        severityText = "DEPRESIÓN MODERADA"
                                        percentileStr = "Percentil 70 a 88 (Z-Score: +1.15)"
                                        recommendationText = "Intervención terapéutica prioritaria estructurada. Es crucial evaluar el descarte de sesgos disfuncionales arraigados y comorbilidades afectivas."
                                    }
                                    else -> {
                                        severityText = "DEPRESIÓN SEVERA / GRAVE"
                                        percentileStr = "Percentil 90 a 98 (Z-Score: +2.10)"
                                        recommendationText = "Atención psiquiátrica concomitante con psicoterapia clínica intensiva. Evaluar de forma obligatoria y continua el protocolo de descarte de riesgo de autolesión."
                                    }
                                }
                            }
                            "HAM-A" -> {
                                val score = numericScore.coerceIn(0, 56)
                                when {
                                    score <= 17 -> {
                                        severityText = "SINTOMATOLOGÍA LEVE"
                                        percentileStr = "Rango de Tolerancia (Percentil 15 a 52)"
                                        recommendationText = "Reactividad simpática transitoria de baja intensidad. Se sugiere entrenamiento autógeno o técnicas de relajación progresiva Jacobson."
                                    }
                                    score <= 24 -> {
                                        severityText = "ANSIEDAD MODERADA"
                                        percentileStr = "Percentil 60 a 82 (Z-Score: +0.80)"
                                        recommendationText = "Intervención basada en reestructuración cognitiva para rumiación, control psicofisiológico integrado y desensibilización sistemática de estresores directos."
                                    }
                                    else -> {
                                        severityText = "ANSIEDAD SEVERA / GRAVE"
                                        percentileStr = "Percentil 86 a 99 (Z-Score: +2.35)"
                                        recommendationText = "Cuadro clínico con alta somatización y riesgo de crisis de angustia recurrentes. Requiere derivación para evaluación farmacológica redundante de soporte psicoterapéutico."
                                    }
                                }
                            }
                            "GAD-7" -> {
                                val score = numericScore.coerceIn(0, 21)
                                when {
                                    score <= 4 -> {
                                        severityText = "SINTOMATOLOGÍA MÍNIMA"
                                        percentileStr = "Percentil 0 a 35"
                                        recommendationText = "No amerita intervenciones directas sobre estructura ansiosa. Se sugiere monitorización diurna común."
                                    }
                                    score <= 9 -> {
                                        severityText = "ANSIEDAD LEVE"
                                        percentileStr = "Percentil 45 a 68 (Z-Score: +0.40)"
                                        recommendationText = "Sugerencias de seguimiento situacional. Práctica de respiración diafragmática y rutinas ordenadas para conciliar sueño."
                                    }
                                    score <= 14 -> {
                                        severityText = "ANSIEDAD MODERADA"
                                        percentileStr = "Percentil 72 a 89 (Z-Score: +1.20)"
                                        recommendationText = "Recomendado abordaje psicoterapéutico individual para evitar la cronificación del cuadro y mitigación de evitación conductual obsesiva."
                                    }
                                    else -> {
                                        severityText = "ANSIEDAD GRAVE"
                                        percentileStr = "Percentil 92 a 99 (Z-Score: +2.45)"
                                        recommendationText = "Presencia de sintomatología clínica altamente disfuncional. Plan de intervención riguroso con control psiquiátrico de estabilización simpática."
                                    }
                                }
                            }
                        }
                    }
                },
                enabled = rawScoreInput.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("CALCULAR BAREMACIÓN CLÍNICA", fontSize = 11.sp, fontWeight = FontWeight.Black)
            }

            if (calculationPerformed) {
                Spacer(modifier = Modifier.height(28.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0F0F12))
                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "RESULTADOS DEL EXAMEN",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.5.sp,
                                color = Color.Gray
                            )
                            Box(
                                modifier = Modifier
                                    .background(Color.White, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "SCORE: $numericScore",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.Black
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = severityText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = percentileStr,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.6f)
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.1f)))
                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            "RECOMENDACIÓN DIRECTIVA",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = recommendationText,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = TextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}


// --- 4. COGNITIVE DISTORTIONS PRACTICE VIEW ---

data class DistortionItem(
    val id: String,
    val name: String,
    val definition: String,
    val example: String,
    val challenge: String
)

data class DistortionQuestion(
    val thought: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

object CognitiveCatalog {
    val distortions = listOf(
        DistortionItem(
            "cat", "Catastrofismo",
            "Pensar en el peor escenario posible de forma desproporcionada, asumiendo lo peor sin base empírica.",
            "\"Si cometo un error menor en mi práctica, suspenderé mi rotación, arruinaré mi carrera por completo y terminaré en la miseria.\"",
            "Preguntarse: ¿Cuál es el desenlace más realista o probable? ¿Qué haría si ocurre lo peor?"
        ),
        DistortionItem(
            "todonada", "Pensamiento Polarizado (Todo o Nada)",
            "Interpretar la experiencia en categorías extremas de blanco o negro, sin matices grises intermedios.",
            "\"Si este tratamiento no funciona de inmediato, significa que soy un terapeuta inútil y todo mi estudio es en vano.\"",
            "Buscar porcentajes e intermedios: ¿Se puede lograr un éxito parcial? ¿Existen alternativas moderadas?"
        ),
        DistortionItem(
            "pers", "Personalización",
            "Atribuirse la culpa absoluta o responsabilidad de eventos externos sin justificación empírica.",
            "\"Mi paciente se vio muy reservado e inquieto hoy. Debe ser porque soy aburrido y es mi culpa total por no captar su atención.\"",
            "Evaluar variables externas e independientes: ¿Qué otros factores del paciente afectaron su conducta habitual hoy?"
        ),
        DistortionItem(
            "lectura", "Lectura de Mente Inferencia",
            "Asumir que conocemos exactamente los juicios negativos que otras personas hacen de nosotros, sin evidencias sólidas.",
            "\"El tutor miró mi informe clínico y frunció el ceño. Seguro que piensa que soy tonto y no valgo la pena para el servicio.\"",
            "Examinar pruebas objetivas: ¿Se frunció el ceño por mí o por otra preocupación de su agenda de trabajo?"
        ),
        DistortionItem(
            "filtro", "Abstracción Selectiva (Filtro Mental)",
            "Enfocarse obsesivamente en un único detalle negativo de la realidad, borrando o filtrando toda la experiencia positiva.",
            "\"Obtuve excelentes comentarios de 4 tutores, pero uno indicó sugerencias de redacción. Todo es horrible; mi informe es un desastre.\"",
            "Ampliar la perspectiva clínica: ¿Qué porcentaje de eventos positivos estoy ignorando activamente por este sesgo?"
        )
    )

    val questions = listOf(
        DistortionQuestion(
            "\"Si mis notas bajan hoy en este examen, significa que soy un fracaso absoluto en mi carrera y nunca podré ser un terapeuta competente.\"",
            listOf("Abstracción Selectiva", "Pensamiento Polarizado (Todo o Nada)", "Personalización", "Catastrofismo"),
            1,
            "El pensamiento divide la realidad en extremos rígidos (éxito total o fracaso absoluto), ignorando que el aprendizaje es longitudinal y lleno de intermedios."
        ),
        DistortionQuestion(
            "\"El supervisor del hospital se tocó la cabeza durante mi exposición. Estoy 100% seguro de que está aburridísimo de mí y piensa que mi técnica de entrevista es una tontería.\"",
            listOf("Lectura de Mente Inferencia", "Personalización", "Catastrofismo", "Filtro Mental"),
            0,
            "El estudiante asume conocer exactamente las opiniones y pensamientos desfavorables de la otra persona sin poseer pruebas tangibles."
        ),
        DistortionQuestion(
            "\"Mi tutor de carrera sugirió que debía corregir la bibliografía del informe académico final. Siento que arruiné todo el trabajo, todo lo demás está mal y soy pésimo redactando.\"",
            listOf("Abstracción Selectiva (Filtro Mental)", "Personalización", "Lectura de Mente", "Pensamiento Polarizado"),
            0,
            "Filtra selectivamente el único comentario con carácter de retroalimentación constructiva, ignorando el resto del informe aprobado."
        ),
        DistortionQuestion(
            "\"Mi paciente no asistió a la terapia hoy por problemas de tráfico. Siento que es mi responsabilidad absoluta, soy un mal psicólogo y fallé al no prever y resolver su transporte.\"",
            listOf("Lectura de Mente", "Abstracción Selectiva", "Personalización", "Catastrofismo"),
            2,
            "Atribuye de manera irracional e injustificada un acontecimiento exógeno y ajeno (el tráfico vehicular o decisión del paciente) a su actuar clínico particular."
        ),
        DistortionQuestion(
            "\"Mi paciente canceló su cita de esta tarde. El proceso psicoterapéutico colapsará, nunca se sanará, y yo perderé mi primera licencia de servicio clínico.\"",
            listOf("Pensamiento Polarizado", "Abstracción Selectiva", "Personalización", "Catastrofismo"),
            3,
            "Magnifica exponencialmente un evento transitorio menor de la terapia hasta derivar de forma dramática en consecuencias trágicas irrealistas."
        )
    )
}

@Composable
fun CognitiveDistortionsView(onBack: () -> Unit) {
    var activeTab by remember { mutableStateOf("ESTUDIO") } // "ESTUDIO", "PRACTICA"
    
    // Study states
    var expandedId by remember { mutableStateOf<String?>(null) }
    
    // Practice states
    var currentItemIdx by remember { mutableStateOf(0) }
    var selectedOptionIdx by remember { mutableStateOf<Int?>(null) }
    var isAnswered by remember { mutableStateOf(false) }
    var practiceScore by remember { mutableStateOf(0) }
    var showsResultDetails by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        // Toolbar Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF18181B))
            ) {
                Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Atrás", tint = Color.White, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text("GABINETE COGNITIVO-CONDUCTUAL", fontSize = 8.sp, letterSpacing = 1.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                Text("Entrenador en Sesgos e Intervención", fontSize = 18.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        // Toggle Switch Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0C0C0E))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                .padding(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (activeTab == "ESTUDIO") Color.White else Color.Transparent)
                    .clickable { activeTab = "ESTUDIO" }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "COMPRENDER SESGOS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = if (activeTab == "ESTUDIO") Color.Black else Color.White.copy(alpha = 0.5f)
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (activeTab == "PRACTICA") Color.White else Color.Transparent)
                    .clickable { 
                        activeTab = "PRACTICA"
                        // Reset practice state on tab switch
                        currentItemIdx = 0
                        selectedOptionIdx = null
                        isAnswered = false
                        practiceScore = 0
                        showsResultDetails = false
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "PRACTICAR CLÍNICA",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = if (activeTab == "PRACTICA") Color.Black else Color.White.copy(alpha = 0.5f)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            if (activeTab == "ESTUDIO") {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    "MODELO COGNITIVO DE BECK (TCC)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.LightGray,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Las distorsiones cognitivas son patrones de procesamiento sesgados o irracionales que originan estados de afecto disfuncional. Estudiarlos capacita al terapeuta para realizar la reestructuración oportuna.",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(20.dp))

                CognitiveCatalog.distortions.forEach { dist ->
                    val isExpanded = expandedId == dist.id
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0F0F11))
                            .border(1.dp, if (isExpanded) Color.White else Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                            .clickable { expandedId = if (isExpanded) null else dist.id }
                            .padding(16.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(dist.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                Icon(
                                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(dist.definition, fontSize = 11.sp, color = TextSecondary, lineHeight = 16.sp)

                            if (isExpanded) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Divider(color = Color.White.copy(alpha = 0.1f))
                                Spacer(modifier = Modifier.height(10.dp))

                                Text("DISCURSO DE PACIENTE (EJEMPLO):", fontSize = 9.sp, fontWeight = FontWeight.Black, color = Color.Gray)
                                Text(
                                    dist.example,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                    color = Color.White,
                                    modifier = Modifier.padding(top = 2.dp)
                                )

                                Spacer(modifier = Modifier.height(12.dp))
                                Text("REESTRUCTURACIÓN DE SOPORTE:", fontSize = 9.sp, fontWeight = FontWeight.Black, color = Color.Gray)
                                Text(
                                    dist.challenge,
                                    fontSize = 11.sp,
                                    color = Color.LightGray,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                // Practice Game Layout
                val totalQuestions = CognitiveCatalog.questions.size
                
                if (showsResultDetails) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    ) {
                        Icon(imageVector = Icons.Default.WorkspacePremium, contentDescription = null, tint = Color.White, modifier = Modifier.size(64.dp))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "EVALUACIÓN EN REESTRUCTURACIÓN COGNITIVA",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.5.sp,
                            color = Color.White.copy(alpha = 0.4f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Aciertos: $practiceScore / $totalQuestions Frases",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        val performance = (practiceScore.toFloat() / totalQuestions * 100).toInt()
                        Text(
                            text = if (performance >= 80) "DESEMPEÑO CLÍNICO EXCELENTE" else "AJUSTE CURRICULAR SUGERIDO",
                            color = if (performance >= 80) Color.White else Color.Gray,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        )

                        Spacer(modifier = Modifier.height(28.dp))
                        Button(
                            onClick = {
                                currentItemIdx = 0
                                selectedOptionIdx = null
                                isAnswered = false
                                practiceScore = 0
                                showsResultDetails = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        ) {
                            Text("COMENZAR NUEVO DESAFÍO", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                } else {
                    val q = CognitiveCatalog.questions[currentItemIdx]
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "IDENTIFICACIÓN DE DISCURSO",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White.copy(alpha = 0.5f),
                            letterSpacing = 1.sp
                        )
                        Text(
                            "Frase ${currentItemIdx + 1}/$totalQuestions",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0A0A0B))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                            .padding(20.dp)
                    ) {
                        Column {
                            Text("“", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color.White.copy(alpha = 0.4f), modifier = Modifier.height(24.dp))
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = q.thought,
                                fontSize = 14.sp,
                                lineHeight = 21.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        "¿QUÉ DISTORSIÓN COGNITIVA PREDOMINA?",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.LightGray
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    q.options.forEachIndexed { optIdx, name ->
                        val isSelected = selectedOptionIdx == optIdx
                        val isCorrect = optIdx == q.correctIndex
                        
                        val containerBg = when {
                            isAnswered && isCorrect -> Color.White.copy(alpha = 0.12f)
                            isAnswered && isSelected && !isCorrect -> Color.White.copy(alpha = 0.05f)
                            isSelected -> Color.White
                            else -> Color(0xFF0F0F11)
                        }

                        val borderCol = when {
                            isAnswered && isCorrect -> Color.White
                            isAnswered && isSelected && !isCorrect -> Color.White.copy(alpha = 0.4f)
                            isSelected -> Color.White
                            else -> Color.White.copy(alpha = 0.12f)
                        }

                        val textCol = when {
                            isSelected && !isAnswered -> Color.Black
                            else -> Color.White
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(containerBg)
                                .border(1.dp, borderCol, RoundedCornerShape(8.dp))
                                .clickable(enabled = !isAnswered) {
                                    selectedOptionIdx = optIdx
                                }
                                .padding(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = name,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                                    color = textCol
                                )
                                if (isAnswered) {
                                    if (isCorrect) {
                                        Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    } else if (isSelected) {
                                        Icon(imageVector = Icons.Default.Cancel, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    if (isAnswered) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF0F0F12))
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(8.dp))
                                .padding(14.dp)
                        ) {
                            Column {
                                Text(
                                    text = if (selectedOptionIdx == q.correctIndex) "¡EXCELENTE IDENTIFICACIÓN!" else "DISCREPANCIA CLÍNICA",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = q.explanation,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    Button(
                        onClick = {
                            if (!isAnswered) {
                                isAnswered = true
                                if (selectedOptionIdx == q.correctIndex) {
                                    practiceScore++
                                }
                            } else {
                                if (currentItemIdx + 1 < totalQuestions) {
                                    currentItemIdx++
                                    selectedOptionIdx = null
                                    isAnswered = false
                                } else {
                                    showsResultDetails = true
                                }
                            }
                        },
                        enabled = selectedOptionIdx != null,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Text(
                            text = if (!isAnswered) "EVALUAR SELECCIÓN" else if (currentItemIdx + 1 == totalQuestions) "COMPILAR RESULTADOS" else "SIGUIENTE FRASE",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}


// --- 5. PSYCHOPATHOLOGICAL SEMIOLOGY GLOSSARY & CHALLENGE VIEW ---

data class GlossaryTerm(
    val id: String,
    val name: String,
    val category: String, // "Afecto", "Pensamiento", "Percepción", "Lenguaje"
    val definition: String,
    val detailedExample: String
)

data class SemiologyChallenge(
    val definition: String,
    val correctTerm: String,
    val options: List<String>,
    val explanation: String
)

object SemiologyCatalog {
    val terms = listOf(
        GlossaryTerm("anh", "Anhedonia", "Afecto", "Incapacidad para experimentar placer en actividades biológicas o sociales que previamente resultaban reconfortantes.", "El paciente reporta que mirar a sus hijos jugar o saborear su comida preferida le produce lo mismo que ver una pared; se siente emocionalmente vacío."),
        GlossaryTerm("abu", "Abulia", "Lenguaje/Conducta", "Amortiguación o falta marcada de energía, voluntad o iniciativa motriz para comenzar o completar cualquier objetivo voluntario.", "Experimenta que levantarse de la silla o servirse un vaso de agua le demanda una lucha interna de horas, desistiendo en la mayoría de intentos."),
        GlossaryTerm("lab", "Labilidad Afectiva", "Afecto", "Fluctuaciones rápidas, erráticas y desproporcionadas del estado de ánimo expresado, sin un disparador ambiental aparente.", "Pasa de la risa estrepitosa al llanto desconsolado en cuestión de dos minutos mientras describe su rutina de aseo neutra."),
        GlossaryTerm("fuga", "Fuga de Ideas", "Pensamiento", "Taquipsiquia extrema y saltos incesantes de un tema a otro. Las asociaciones se abren por asonancia o distracción marginal, perdiendo la meta del discurso.", "\"Quiero comer manzana, las manzanas son rojas, roja es la sangre de Cristo, el templo está viejo, los viejos mueren jóvenes, corre el viento...\""),
        GlossaryTerm("eco", "Ecolalia", "Lenguaje/Conducta", "Repetición patológica y mecánica de las últimas palabras o sílabas pronunciadas por el interlocutor o terapeuta.", "Terapeuta: \"¿Cómo durmió anoche, Elena?\". Paciente: \"Anoche, Elena... Elena... anoche...\""),
        GlossaryTerm("desp", "Despersonalización", "Percepción", "Experiencia subjetiva de extrañeza o distanciamiento de los propios procesos mentales o del propio cuerpo, como si fuera un observador ajeno.", "Siente que sus brazos y piernas no le pertenecen, o que sus palabras se pronuncian mecánicamente fuera de su propia voluntad consciente."),
        GlossaryTerm("alu", "Alucinación", "Percepción", "Percepción sensorial estructurada y vívida que toma lugar en ausencia de un estímulo físico externo correspondiente.", "Escucha de forma nítida la voz de un hombre desconocido que le susurra al oído ofensas, proviniendo físicamente de la esquina vacía de la oficina."),
        GlossaryTerm("del", "Aplanamiento Afectivo", "Afecto", "Reducción significativa o ausencia crónica de toda reactividad emocional externa, gesticulación facial, lenguaje corporal y modulación tonal de la voz.", "Relata con el mismo tono monótono de voz y rostro inexpresivo inmóvil tanto el fallecimiento trágico de su hermano como el desayuno de hoy.")
    )

    val challenges = listOf(
        SemiologyChallenge(
            "Ausencia marcada de expresividad emocional voluntaria o reactiva, cursando con gesticulación inerte y entonación monótona fija.",
            "Aplanamiento Afectivo",
            listOf("Anhedonia", "Aplanamiento Afectivo", "Abulia", "Despersonalización"),
            "El aplanamiento interviene silenciando o amortiguando los canales habituales de expresión no verbal del afecto."
        ),
        SemiologyChallenge(
            "Curso asociativo del pensamiento sumamente acelerado, con digresiones constantes que impiden estructurar una conclusión lógica concreta.",
            "Fuga de Ideas",
            listOf("Fuga de Ideas", "Ecolalia", "Abulia", "Labilidad Afectiva"),
            "La fuga de ideas representa la máxima desorganización formal taquipsíquica en el espectro bipolar."
        ),
        SemiologyChallenge(
            "Incapacidad refractaria para sentir agrado o disfrute en escenarios de alta recompensa natural o conductual afectiva.",
            "Anhedonia",
            listOf("Abulia", "Anhedonia", "Despersonalización", "Labilidad Afectiva"),
            "La anhedonia imposibilita mecánicamente la movilización del placer hedonista hedónico basal."
        ),
        SemiologyChallenge(
            "Eco o réplica involuntaria inmediata en espejo de expresiones del terapeuta.",
            "Ecolalia",
            listOf("Abulia", "Ecolalia", "Fuga de Ideas", "Aplanamiento Afectivo"),
            "El comportamiento de imitación automática verbal es un rasgo característico en el estudio de la ecolalia."
        ),
        SemiologyChallenge(
            "Anulación de los resortes conativos para proyectar e iniciar comportamientos dirigidos a metas mínimas higiénicas o de autocuidado.",
            "Abulia",
            listOf("Anhedonia", "Aplanamiento Afectivo", "Despersonalización", "Abulia"),
            "La abulia inhibe el acto voluntario central y conativo por encima del propio deseo verbal expresado."
        )
    )
}

@Composable
fun SemiologyGlossaryView(onBack: () -> Unit) {
    val hapticFeedback = androidx.compose.ui.platform.LocalHapticFeedback.current
    var mode by remember { mutableStateOf("CATALOG") } // "CATALOG", "CHALLENGE"
    
    // Catalog states
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Todos") }
    var favoriteTerms by remember { mutableStateOf(setOf<String>()) }
    var expandedTermName by remember { mutableStateOf<String?>(null) }
    
    // Challenge states
    var currentChalIdx by remember { mutableStateOf(0) }
    var chosenOptIdx by remember { mutableStateOf<Int?>(null) }
    var challengeAnswered by remember { mutableStateOf(false) }
    var scoreTracker by remember { mutableStateOf(0) }
    var showReportCard by remember { mutableStateOf(false) }
    
    // Multiplayer gamification states
    var multiplayerMode by remember { mutableStateOf(false) }
    var currentPlayer by remember { mutableStateOf(1) }
    var scorePlayer1 by remember { mutableStateOf(0) }
    var scorePlayer2 by remember { mutableStateOf(0) }

    val categories = listOf("Todos", "★ Favoritos", "Afecto", "Pensamiento", "Percepción", "Lenguaje/Conducta")

    val filteredGlossary = SemiologyCatalog.terms.filter { term ->
        (selectedCategory == "Todos" || 
         (selectedCategory == "★ Favoritos" && favoriteTerms.contains(term.name)) ||
         term.category == selectedCategory || 
         (selectedCategory == "Lenguaje/Conducta" && term.category == "Lenguaje/Conducta")) &&
        (term.name.contains(searchQuery, ignoreCase = true) || term.definition.contains(searchQuery, ignoreCase = true))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        // Back toolbar Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF18181B))
            ) {
                Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Atrás", tint = Color.White, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text("DICCIONARIO DE SEMIOLOGÍA CLÍNICA", fontSize = 8.sp, letterSpacing = 1.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                Text("Glosario de Signos y Síntomas", fontSize = 18.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        // Tabs SELECTOR mode
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0C0C0E))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                .padding(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (mode == "CATALOG") Color.White else Color.Transparent)
                    .clickable { mode = "CATALOG" }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "GLOSARIO SEMIOLÓGICO",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = if (mode == "CATALOG") Color.Black else Color.White.copy(alpha = 0.5f)
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (mode == "CHALLENGE") Color.White else Color.Transparent)
                    .clickable { 
                        mode = "CHALLENGE"
                        currentChalIdx = 0
                        chosenOptIdx = null
                        challengeAnswered = false
                        scoreTracker = 0
                        showReportCard = false
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "DESAFÍO ACADÉMICO",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = if (mode == "CHALLENGE") Color.Black else Color.White.copy(alpha = 0.5f)
                )
            }
        }

        if (mode == "CATALOG") {
            // Filter Bar Search
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Buscar término semiológico...", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLabelColor = Color.White,
                    unfocusedLabelColor = Color.Gray
                ),
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                }
            )

            // Category list selector
            androidx.compose.foundation.lazy.LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(categories.size) { index ->
                    val cat = categories[index]
                    val isSelected = selectedCategory == cat
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isSelected) Color.White else Color(0xFF0F0F11))
                            .border(1.dp, if (isSelected) Color.White else Color.White.copy(alpha = 0.10f), RoundedCornerShape(20.dp))
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(cat, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (isSelected) Color.Black else Color.White)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 32.dp, top = 8.dp)
            ) {
                if (filteredGlossary.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No se encontraron conceptos semiológicos con estos criterios.", fontSize = 12.sp, color = Color.Gray)
                        }
                    }
                } else {
                    items(filteredGlossary) { term ->
                        val isExpanded = expandedTermName == term.name
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0F0F12))
                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                                .clickable {
                                    expandedTermName = if (isExpanded) null else term.name
                                    hapticFeedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                }
                                .padding(16.dp)
                                .animateContentSize()
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(term.name, fontSize = 15.sp, fontWeight = FontWeight.Black, color = Color.White)
                                    
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        // Bookmark / Favorites Star
                                        IconButton(
                                            onClick = {
                                                hapticFeedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                                favoriteTerms = if (favoriteTerms.contains(term.name)) favoriteTerms - term.name else favoriteTerms + term.name
                                            },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (favoriteTerms.contains(term.name)) Icons.Default.Star else Icons.Default.StarBorder,
                                                contentDescription = "Favorito",
                                                tint = if (favoriteTerms.contains(term.name)) Color.Yellow else Color.Gray,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }

                                        Box(
                                            modifier = Modifier
                                                .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(4.dp))
                                                .padding(horizontal = 6.dp, vertical = 3.dp)
                                        ) {
                                            Text(term.category.uppercase(), fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color.LightGray)
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(term.definition, fontSize = 11.sp, color = TextSecondary, lineHeight = 16.sp)
                                
                                Spacer(modifier = Modifier.height(8.dp))
                                
                                if (isExpanded) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                                            .padding(10.dp)
                                    ) {
                                        Column {
                                            Text("MANIFIESTO / CUADRO EVALUATIVO:", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                term.detailedExample,
                                                fontSize = 11.sp,
                                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                                color = Color.LightGray,
                                                lineHeight = 15.sp
                                            )
                                        }
                                    }
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(top = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ExpandMore,
                                            contentDescription = null,
                                            tint = Color.Gray,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            "Toca para expandir manifiesto clínico",
                                            color = Color.Gray,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // CHALLENGE GAMEPLAY
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                val totalChallenges = SemiologyCatalog.challenges.size

                // GAME MODE TABS SELECTOR (Only show if not currently inside active quiz deck)
                if (currentChalIdx == 0 && !showReportCard && !challengeAnswered) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                            .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(8.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Button(
                            onClick = { 
                                hapticFeedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                multiplayerMode = false 
                            },
                            colors = ButtonColors(
                                containerColor = if (!multiplayerMode) Color.White else Color.Transparent,
                                contentColor = if (!multiplayerMode) Color.Black else Color.White,
                                disabledContainerColor = Color.Transparent,
                                disabledContentColor = Color.Transparent
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            Text("SOLO (1 JUGADOR)", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { 
                                hapticFeedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                multiplayerMode = true 
                            },
                            colors = ButtonColors(
                                containerColor = if (multiplayerMode) Color.White else Color.Transparent,
                                contentColor = if (multiplayerMode) Color.Black else Color.White,
                                disabledContainerColor = Color.Transparent,
                                disabledContentColor = Color.Transparent
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(imageVector = Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(14.dp), tint = if (multiplayerMode) Color.Black else Color.LightGray)
                                Text("VERSUS LOCAL (2P)", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (showReportCard) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    ) {
                        Icon(imageVector = Icons.Default.WorkspacePremium, contentDescription = null, tint = Color.White, modifier = Modifier.size(64.dp))
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        if (multiplayerMode) {
                            Text(
                                "FIN DE COMBATE MULTIJUGADOR LOCAL",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.5.sp,
                                color = Color.White.copy(alpha = 0.4f)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            
                            val resultTitle = when {
                                scorePlayer1 > scorePlayer2 -> "🏆 ¡GANADOR ESTUDIANTE A!"
                                scorePlayer2 > scorePlayer1 -> "🏆 ¡GANADOR ESTUDIANTE B!"
                                else -> "🤝 ¡EMPATE SEMIOLÓGICO CLÁSICO!"
                            }
                            
                            Text(
                                text = resultTitle,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.Cyan
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.White.copy(alpha = 0.04f), RoundedCornerShape(12.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("ESTUDIANTE A", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                                    Text("$scorePlayer1 pts", fontSize = 16.sp, fontWeight = FontWeight.Black, color = Color.White)
                                }
                                Box(modifier = Modifier.width(1.dp).height(30.dp).background(Color.White.copy(alpha = 0.2f)))
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("ESTUDIANTE B", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                                    Text("$scorePlayer2 pts", fontSize = 16.sp, fontWeight = FontWeight.Black, color = Color.White)
                                }
                            }
                        } else {
                            Text(
                                "HOJA DE PUNTOS SEMIOLÓGICOS",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.5.sp,
                                color = Color.White.copy(alpha = 0.4f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$scoreTracker / $totalChallenges Términos Logrados",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )

                            Spacer(modifier = Modifier.height(14.dp))
                            val finalPct = (scoreTracker.toFloat() / totalChallenges * 100).toInt()
                            Text(
                                text = if (finalPct >= 80) "PREPARACIÓN SEMIOLÓGICA CORRECTA" else "ESTUDIO ADICIONAL RECOMENDADO",
                                color = if (finalPct >= 80) Color.White else Color.Gray,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(28.dp))
                        Button(
                            onClick = {
                                currentChalIdx = 0
                                chosenOptIdx = null
                                challengeAnswered = false
                                scoreTracker = 0
                                scorePlayer1 = 0
                                scorePlayer2 = 0
                                currentPlayer = 1
                                showReportCard = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        ) {
                            Text("VOLVER A INTERACTUAR", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                } else {
                    val sc = SemiologyCatalog.challenges[currentChalIdx]
                    Spacer(modifier = Modifier.height(10.dp))

                    // MULTIPLAYER SPLIT TURNS SCOREBOARD
                    if (multiplayerMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Student A
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .background(
                                        if (currentPlayer == 1) Color.White.copy(alpha = 0.08f) else Color.Transparent,
                                        RoundedCornerShape(6.dp)
                                    )
                                    .padding(vertical = 4.dp)
                            ) {
                                Text(
                                    "[A] ESTUDIANTE A",
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (currentPlayer == 1) Color.Cyan else Color.Gray
                                )
                                Text("$scorePlayer1 PUNTOS", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color.White)
                            }

                            Text("VS", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color.LightGray, modifier = Modifier.padding(horizontal = 12.dp))

                            // Student B
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .background(
                                        if (currentPlayer == 2) Color.White.copy(alpha = 0.08f) else Color.Transparent,
                                        RoundedCornerShape(6.dp)
                                    )
                                    .padding(vertical = 4.dp)
                            ) {
                                Text(
                                    "[B] ESTUDIANTE B",
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (currentPlayer == 2) Color.Cyan else Color.Gray
                                )
                                Text("$scorePlayer2 PUNTOS", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color.White)
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (multiplayerMode) "COMBATE CLÍNICO DUAL" else "MICRO-EXAMEN DE SIGNOS",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White.copy(alpha = 0.5f),
                            letterSpacing = 1.sp
                        )
                        Text(
                            "Pregunta ${currentChalIdx + 1}/$totalChallenges",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))

                    if (multiplayerMode) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.Cyan.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
                                .border(1.dp, Color.Cyan.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "TURNO DE: ESTUDIANTE " + (if (currentPlayer == 1) "A" else "B") + " • RESPONDA AHORA",
                                color = Color.Cyan,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.5.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF09090A))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                            .padding(20.dp)
                    ) {
                        Column {
                            Text("DEFINICIÓN CLÍNICA ESTIMADA:", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                sc.definition,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    Text("SELECCIONE EL CONCEPTO ASOCIADO:", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color.LightGray)
                    Spacer(modifier = Modifier.height(8.dp))

                    sc.options.forEachIndexed { opIdx, targetName ->
                        val isChosen = chosenOptIdx == opIdx
                        val isCorrect = targetName == sc.correctTerm

                        val bg = when {
                            challengeAnswered && isCorrect -> Color.White.copy(alpha = 0.12f)
                            challengeAnswered && isChosen && !isCorrect -> Color.White.copy(alpha = 0.05f)
                            isChosen -> Color.White
                            else -> Color(0xFF0F0F11)
                        }

                        val stroke = when {
                            challengeAnswered && isCorrect -> Color.White
                            challengeAnswered && isChosen && !isCorrect -> Color.White.copy(alpha = 0.4f)
                            isChosen -> Color.White
                            else -> Color.White.copy(alpha = 0.12f)
                        }

                        val labelCol = when {
                            isChosen && !challengeAnswered -> Color.Black
                            else -> Color.White
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(bg)
                                .border(1.dp, stroke, RoundedCornerShape(8.dp))
                                .clickable(enabled = !challengeAnswered) {
                                    chosenOptIdx = opIdx
                                }
                                .padding(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(targetName, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = labelCol)
                                if (challengeAnswered) {
                                    if (isCorrect) {
                                        Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    } else if (isChosen) {
                                        Icon(imageVector = Icons.Default.Cancel, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    if (challengeAnswered) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF0F0F12))
                                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                                .padding(14.dp)
                        ) {
                            Column {
                                val isChosenCorrect = sc.options[chosenOptIdx ?: 0] == sc.correctTerm
                                Text(
                                    text = if (isChosenCorrect) "ACIERTO SATISFACTORIO" else "REVISAR DEFINICIÓN",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (isChosenCorrect) Color.White else Color(0xFFA1A1AA)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(sc.explanation, fontSize = 11.sp, lineHeight = 15.sp, color = TextSecondary)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    Button(
                        onClick = {
                            if (!challengeAnswered) {
                                val correctSelected = sc.options[chosenOptIdx ?: 0] == sc.correctTerm
                                challengeAnswered = true
                                if (correctSelected) {
                                    // High pitch soft long-press vibration
                                    hapticFeedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                    if (multiplayerMode) {
                                        if (currentPlayer == 1) scorePlayer1++ else scorePlayer2++
                                    } else {
                                        scoreTracker++
                                    }
                                } else {
                                    // Custom series of short dry vibrations representing incorrect error feedback
                                    hapticFeedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                }
                            } else {
                                if (currentChalIdx + 1 < totalChallenges) {
                                    currentChalIdx++
                                    chosenOptIdx = null
                                    challengeAnswered = false
                                    if (multiplayerMode) {
                                        currentPlayer = if (currentPlayer == 1) 2 else 1
                                    }
                                } else {
                                    showReportCard = true
                                }
                            }
                        },
                        enabled = chosenOptIdx != null,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Text(
                            text = if (!challengeAnswered) "CALIFICAR RESPUESTA" else if (currentChalIdx + 1 == totalChallenges) "VER RESULTADOS ACADÉMICOS" else "SIGUIENTE PREGUNTA",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}


// --- 6. CLINICAL SOAP Evolution Note & APA Academic Report Builder ---

@Composable
fun SoapReportDesignerView(onBack: () -> Unit) {
    var formatType by remember { mutableStateOf("SOAP") } // "SOAP", "REPORT"
    val clipboardManager = LocalClipboardManager.current

    // SOAP notes variables
    var subjInput by remember { mutableStateOf("") }
    var objInput by remember { mutableStateOf("") }
    var assessInput by remember { mutableStateOf("") }
    var planInput by remember { mutableStateOf("") }

    // Academic report variables
    var rptName by remember { mutableStateOf("") }
    var rptAgeSex by remember { mutableStateOf("") }
    var rptReason by remember { mutableStateOf("") }
    var rptTools by remember { mutableStateOf("") }
    var rptSymptoms by remember { mutableStateOf("") }
    var rptDiagnosis by remember { mutableStateOf("") }
    var rptRecs by remember { mutableStateOf("") }

    // Compiled Document Screen Holder
    var compiledDraft by remember { mutableStateOf("") }

    val presetSubjective = listOf(
        "Paciente reporta letargia persistente y pesadez de plomo en extremidades.",
        "Refiere rumiación continua centrada en fracasos académicos pasados.",
        "Describe crisis ansiosa espontánea con dificultad para respirar el lunes."
    )

    val presetObjective = listOf(
        "Gesticulación inexpresiva, lenguaje monótono y contacto visual disminuido.",
        "Afecto lábil, llanto fácil durante el discurso y agitación motriz.",
        "Se aplicó reactivo BDI-II arrojando un puntaje total de 24 (Severidad Moderada)."
    )

    val presetAssessment = listOf(
        "Evolución clínicamente congruente con episodio depresivo atípico persistente.",
        "Se confirma comorbilidad con sintomatología somática de ansiedad generalizada.",
        "Presenta avances significativos tras reestructurar distorsiones de todo o nada."
    )

    val presetPlan = listOf(
        "Continuar con auto-registro de activación conductual diario.",
        "Entrenar técnicas de respiración diafragmática en picos somáticos ansiosos.",
        "Agendar décima sesión longitudinal de cierre clínico."
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        // Toolbar Row Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF18181B))
            ) {
                Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Atrás", tint = Color.White, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text("DOCUMENTACIÓN CLÍNICA PROFESIONAL", fontSize = 8.sp, letterSpacing = 1.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                Text("Diseñador de Informes APA y SOAP", fontSize = 18.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        // Horizontal Switches SOAP vs REPORT
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0C0C0E))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                .padding(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (formatType == "SOAP") Color.White else Color.Transparent)
                    .clickable { 
                        formatType = "SOAP"
                        compiledDraft = ""
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "NOTA EVOLUCIÓN SOAP",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = if (formatType == "SOAP") Color.Black else Color.White.copy(alpha = 0.5f)
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (formatType == "REPORT") Color.White else Color.Transparent)
                    .clickable { 
                        formatType = "REPORT"
                        compiledDraft = ""
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "INFORME CLÍNICO APA",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = if (formatType == "REPORT") Color.Black else Color.White.copy(alpha = 0.5f)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            if (formatType == "SOAP") {
                // Section S
                Text("SUBJETIVO (S)", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color.White)
                Text("Qué experimenta, describe o expone textualmente el paciente sobre su condición actual:", fontSize = 10.sp, color = Color.Gray)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = subjInput,
                    onValueChange = { subjInput = it },
                    textStyle = TextStyle(fontSize = 12.sp, color = Color.White),
                    modifier = Modifier.fillMaxWidth().height(80.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                    )
                )
                // Autocompletes chips S
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                    items(presetSubjective.size) { idx ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable { subjInput = (subjInput + " " + presetSubjective[idx]).trim() }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text("+ Insertar término", fontSize = 9.sp, color = Color.LightGray)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Section O
                Text("OBJETIVO (O)", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color.White)
                Text("Signos medibles, observación física, reactivos ejecutados, postura y examen mental directo:", fontSize = 10.sp, color = Color.Gray)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = objInput,
                    onValueChange = { objInput = it },
                    textStyle = TextStyle(fontSize = 12.sp, color = Color.White),
                    modifier = Modifier.fillMaxWidth().height(80.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                    )
                )
                // Autocompletes chips O
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                    items(presetObjective.size) { idx ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable { objInput = (objInput + " " + presetObjective[idx]).trim() }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text("+ Observación", fontSize = 9.sp, color = Color.LightGray)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Section A
                Text("ANÁLISIS DE EVOLUCIÓN (A)", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color.White)
                Text("Evaluación clínica teórica, progreso de objetivos clínicos e hipótesis integradora:", fontSize = 10.sp, color = Color.Gray)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = assessInput,
                    onValueChange = { assessInput = it },
                    textStyle = TextStyle(fontSize = 12.sp, color = Color.White),
                    modifier = Modifier.fillMaxWidth().height(80.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                    )
                )
                // Autocompletes chips A
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                    items(presetAssessment.size) { idx ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable { assessInput = (assessInput + " " + presetAssessment[idx]).trim() }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text("+ Integ. teórica", fontSize = 9.sp, color = Color.LightGray)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Section P
                Text("PLAN TERAPÉUTICO (P)", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color.White)
                Text("Planificación de tareas extracongruentes, enfoques técnicos de la próxima sesión y citas:", fontSize = 10.sp, color = Color.Gray)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = planInput,
                    onValueChange = { planInput = it },
                    textStyle = TextStyle(fontSize = 12.sp, color = Color.White),
                    modifier = Modifier.fillMaxWidth().height(80.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                    )
                )
                // Autocompletes chips P
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                    items(presetPlan.size) { idx ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable { planInput = (planInput + " " + presetPlan[idx]).trim() }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text("+ Asignar Plan", fontSize = 9.sp, color = Color.LightGray)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                Button(
                    onClick = {
                        val buildText = """
                            =====================================================
                            NOTA CLÍNICA DE CONTINUIDAD Y EVOLUCIÓN (SOAP)
                            GABINETE ACADÉMICO CLINIK - REGISTRO DE ADIESTRAMIENTO
                            =====================================================
                            Fecha UTC: ${java.text.SimpleDateFormat("dd/MM/yyyy HH:mm").format(java.util.Date())}
                            Formulación del Expediente Académico
                            -----------------------------------------------------
                            [S] SUBJETIVO:
                            ${subjInput.ifBlank { "No ingresado." }}
                            
                            [O] OBJETIVO:
                            ${objInput.ifBlank { "No ingresado." }}
                            
                            [A] ANÁLISIS DE EVOLUCIÓN:
                            ${assessInput.ifBlank { "No ingresado." }}
                            
                            [P] PLAN DE INTERVENCIÓN:
                            ${planInput.ifBlank { "No ingresado." }}
                            -----------------------------------------------------
                            ESTADO DE LA EVOLUCIÓN CLÍNICA: Documentado
                            
                            Firma del Psicoterapeuta en Adiestramiento:
                            X____________________________________________________
                                    Estudiante de Psicología Aplicada
                            =====================================================
                        """.trimIndent()
                        compiledDraft = buildText
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Text("COMPILAR BITÁCORA SOAP CLÍNICA", fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
            } else {
                // APA Academic Report Section Form 
                Text("DATOS DE CONTROL DE CASO DE ESTUDIO", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(modifier = Modifier.height(6.dp))

                Text("PLANTILLAS RÁPIDAS DE ADIESTRAMIENTO:", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                Spacer(modifier = Modifier.height(4.dp))
                androidx.compose.foundation.lazy.LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 10.dp)
                ) {
                    item {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable {
                                    rptName = "Laura S."
                                    rptAgeSex = "34 Años, Femenino"
                                    rptReason = "Letargia persistente y pesadez de plomo en miembros que compromete su rendimiento académico universitario."
                                    rptTools = "Inventario de Depresión de Beck (BDI-II): 24 (Severidad Moderada)."
                                    rptSymptoms = "Episodios recurrentes de hipersomnia, ganancia ponderal de peso, sensibilidad patológica al rechazo interpersonal."
                                    rptDiagnosis = "Trastorno Depresivo Mayor, con características atípicas [F32.8]"
                                    rptRecs = "Activación conductual longitudinal diaria, terapia cognitiva de reestructuración de distorsiones de todo o nada."
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text("1. Depresión Atípica", fontSize = 9.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                    item {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable {
                                    rptName = "Andrés M."
                                    rptAgeSex = "28 Años, Masculino"
                                    rptReason = "Ataques de pánico espontáneos recurrentes con rumiación ansiosa y miedo a morir."
                                    rptTools = "Escala de Ansiedad de Hamilton (HAM-A): 28 (Severidad Severa)."
                                    rptSymptoms = "Hiperventilación paroxística, taquicardia, sensación inminente de desvanecimiento, evitación agorafóbica."
                                    rptDiagnosis = "Trastorno de Pánico con Agorafobia [F41.0]"
                                    rptRecs = "Psicoeducación de la hiperventilación, desensibilización sistemática interoceptiva y respiración diafragmática."
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text("2. Trastorno de Pánico", fontSize = 9.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                    item {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable {
                                    rptName = "Sofía G."
                                    rptAgeSex = "22 Años, Femenino"
                                    rptReason = "Dificultad neurocognitiva persistente para fijar el foco atencional y organizar tareas de pregrado."
                                    rptTools = "Escala de TDAH de Conners para Adultos (CAARS): Percentil 92."
                                    rptSymptoms = "Olvidos cotidianos continuos, postergación crónica de quehaceres obligatorios, labilidad atencional extrema."
                                    rptDiagnosis = "Trastorno por Déficit de Atención/Hiperactividad, Tipo Inatento [F90.0]"
                                    rptRecs = "Entrenamiento formal en funciones ejecutivas cognitivas, modelado de agendas, descansos bajo técnica Pomodoro."
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text("3. TDAH Adulto", fontSize = 9.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))

                OutlinedTextField(
                    value = rptName,
                    onValueChange = { rptName = it },
                    label = { Text("Paciente (Iniciales o Seudónimo)", fontSize = 11.sp) },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 12.sp, color = Color.White),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.White, unfocusedBorderColor = Color.White.copy(alpha = 0.15f))
                )

                OutlinedTextField(
                    value = rptAgeSex,
                    onValueChange = { rptAgeSex = it },
                    label = { Text("Edad y Sexo Biológico (e.g. 24 Años, Femenino)", fontSize = 11.sp) },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 12.sp, color = Color.White),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.White, unfocusedBorderColor = Color.White.copy(alpha = 0.15f))
                )

                OutlinedTextField(
                    value = rptReason,
                    onValueChange = { rptReason = it },
                    label = { Text("Motivo de Consulta Clínico", fontSize = 11.sp) },
                    textStyle = TextStyle(fontSize = 12.sp, color = Color.White),
                    modifier = Modifier.fillMaxWidth().height(65.dp).padding(vertical = 4.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.White, unfocusedBorderColor = Color.White.copy(alpha = 0.15f))
                )

                OutlinedTextField(
                    value = rptTools,
                    onValueChange = { rptTools = it },
                    label = { Text("Batería de Pruebas Integradas (BDI-II, WAIS-IV, etc.)", fontSize = 11.sp) },
                    textStyle = TextStyle(fontSize = 12.sp, color = Color.White),
                    modifier = Modifier.fillMaxWidth().height(65.dp).padding(vertical = 4.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.White, unfocusedBorderColor = Color.White.copy(alpha = 0.15f))
                )

                OutlinedTextField(
                    value = rptSymptoms,
                    onValueChange = { rptSymptoms = it },
                    label = { Text("Signos y Síntomas de Criterio Observados", fontSize = 11.sp) },
                    textStyle = TextStyle(fontSize = 12.sp, color = Color.White),
                    modifier = Modifier.fillMaxWidth().height(65.dp).padding(vertical = 4.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.White, unfocusedBorderColor = Color.White.copy(alpha = 0.15f))
                )

                OutlinedTextField(
                    value = rptDiagnosis,
                    onValueChange = { rptDiagnosis = it },
                    label = { Text("Impresión Diagnóstica Provisional (DSM-5-TR)", fontSize = 11.sp) },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 12.sp, color = Color.White),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.White, unfocusedBorderColor = Color.White.copy(alpha = 0.15f))
                )

                OutlinedTextField(
                    value = rptRecs,
                    onValueChange = { rptRecs = it },
                    label = { Text("Directrices e Intervención Sugerida", fontSize = 11.sp) },
                    textStyle = TextStyle(fontSize = 12.sp, color = Color.White),
                    modifier = Modifier.fillMaxWidth().height(65.dp).padding(vertical = 4.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.White, unfocusedBorderColor = Color.White.copy(alpha = 0.15f))
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        val buildText = """
                            =====================================================
                            INFORME ACADÉMICO DE EVALUACIÓN PSICOLÓGICA CLINIK 
                            DIRECTRICES DE FORMULACIÓN CLÍNICA PROFESIONAL APA
                            =====================================================
                            DOCUMENTO DE REFERENCIA ESTUDIANTIL - CONFIDENCIAL
                            Fecha de Compilación: ${java.text.SimpleDateFormat("dd/MM/yyyy HH:mm").format(java.util.Date())}
                            -----------------------------------------------------
                            I. DATOS DE IDENTIFICACIÓN:
                            Paciente: ${rptName.ifBlank { "N/A" }}
                            Edad/Sexo: ${rptAgeSex.ifBlank { "N/A" }}
                            
                            II. MOTIVO DE CONSULTA ESPECIFICADOR:
                            ${rptReason.ifBlank { "Sin especificar." }}
                            
                            III. INSTRUMENTOS APLICADOS Y PUNTUACIONES:
                            ${rptTools.ifBlank { "Ninguno consignado." }}
                            
                            IV. DESCRIPCIÓN CONDUCTUAL Y SÍNTOMAS:
                            ${rptSymptoms.ifBlank { "Sin descripción de criterios." }}
                            
                            V. IMPRESIÓN DIAGNÓSTICA FORMAL (DSM-5-TR / CIE-11):
                            ${rptDiagnosis.ifBlank { "No determinado presuntivamente." }}
                            
                            VI. INTERVENCIÓN SUGERIDA Y RECOMENDACIONES CLAVE:
                            ${rptRecs.ifBlank { "Ninguna recomendación ingresada." }}
                            -----------------------------------------------------
                            El presente es un borrador del portafolios académico.
                            Emisor: Psicólogo/Estudiante Practicante de Pregrado
                            
                            Sello de Validación del Coordinador Clínico:
                            [ ] COORDINACIÓN ACADÉMICA VALIDADA Y EXPEDIDA
                            =====================================================
                        """.trimIndent()
                        compiledDraft = buildText
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Text("GENERAR INFORME CLÍNICO APA", fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
            }

            if (compiledDraft.isNotBlank()) {
                Spacer(modifier = Modifier.height(24.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0F0F12))
                        .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(8.dp))
                        .padding(16.dp)
                ) {
                    Column {
                        Text(
                            text = compiledDraft,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = Color.LightGray,
                            lineHeight = 14.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(compiledDraft))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("COPIAR AL PORTAPAPELES", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}


// --- 7. DIFFERENTIAL DIAGNOSIS FLASHCARDS (For Students) ---

data class DifferentialCard(
    val id: String,
    val title: String,
    val category: String,
    val vignette: String,
    val dsmCriteriaA: String,
    val dsmCriteriaB: String,
    val differentialClave: String,
    val challengeQuestion: String,
    val challengeOptions: List<String>,
    val correctIndex: Int,
    val explanation: String
)

object FlashcardCatalog {
    val cards = listOf(
        DifferentialCard(
            "dup_tdm",
            "T. Depresivo Mayor (TDM) vs. Reacción de Duelo",
            "Afecto y Ánimo",
            "Paciente que asiste a consulta a 3 meses del fallecimiento de su esposo. Presenta llanto recurrente, anhedonia severa, insomnio de conciliación y amargura profunda.",
            "Trastorno Depresivo Mayor: Ánimo deprimido persistente ausente de estímulos positivos, centrado en ideación autodespreciativa, minusvalía generalizada y culpa.",
            "Reacción de Duelo Normal o Complejo: Tristeza profunda de carácter paroxístico relacionada al recuerdo del finado. Se preserva intacta la autoestima basal.",
            "Evaluación de la Autoestima: En el duelo la autoestima suele estar sana y preservada. En el TDM, impera un sentimiento penetrante de inutilidad y desprecio personal generalizado.",
            "¿Cuál es el factor psicopatológico principal que distingue el TDM del Duelo normal?",
            listOf("La duración de la tristeza por más de 30 días", "La conservación del amor propio y autoestima en el Duelo", "La presencia de labilidad afectiva aguda", "La incapacidad psicomotora para dormir"),
            1,
            "En el Duelo, la autoestima se preserva. Si hay autorreproches, suelen limitarse a omisiones en relación con el finado, no un desprecio personal global autodestructivo."
        ),
        DifferentialCard(
            "sch_esqz",
            "Esquizofrenia vs. T. Esquizofreniforme",
            "Espectro de la Psicosis",
            "Joven universitario de 20 años presenta inicio súbito de delirios místicos de persecución, alucinaciones auditivas complejas y discurrir desorganizado por 3 meses de evolución.",
            "Esquizofrenia: Requiere la persistencia de signos continuos de la alteración psicótica por un lapso mínimo y obligatorio de 6 meses (incluyendo fases prodrómicas o residuales).",
            "Trastorno Esquizofreniforme: Sintomatología activa idéntica a la esquizofrenia, pero cuya duración es de por lo menos 1 mes y menor a 6 meses de evolución clínica total.",
            "Factor temporal: Si el cuadro se resuelve antes de los 6 meses, se clasifica como esquizofreniforme. Al superar la barrera de 6 meses de duración continua, migra a esquizofrenia.",
            "¿Qué lapso temporal mínimo de alteración continua exige el DSM-5-TR para diagnosticar Esquizofrenia?",
            listOf("1 mes de sintomatología activa", "3 meses de signos y síntomas continuos", "6 meses de signos continuos de alteración", "2 semanas de síntomas delirantes"),
            2,
            "El DSM-5-TR exige al menos 6 meses de duración total (incluyendo fases activas, prodrómicas o residuales) para formalizar el diagnóstico clínico de esquizofrenia."
        ),
        DifferentialCard(
            "bip_i_ii",
            "Trastorno Bipolar I vs. Bipolar II",
            "Trastornos Bipolares",
            "Paciente que describe una semana previa de energía desbordante, euforia y compras desmedidas, pero sin delirios ni disfunción laboral severa que requiriera su hospitalización previa.",
            "Trastorno Bipolar I: Requiere el cumplimiento de al menos un episodio maníaco completo. La manía causa disfunción grave en roles o suele cursar con características psicóticas/hospitalización.",
            "Trastorno Bipolar II: Exige la alternancia de por lo menos un episodio hipomaníaco (sin disfunción severa, psicosis ni hospitalización) y un episodio depresivo mayor.",
            "Presencia de Manía: La ocurrencia de un único episodio maníaco (con o sin psicosis/hospitalización) anula el diagnóstico de Bipolar II e instaura el diagnóstico de Bipolar I.",
            "¿Qué antecedente clínico excluye de manera fulminante el diagnóstico de Trastorno Bipolar II?",
            listOf("Haber tenido psicosis clínica durante la depresión", "El antecedente de un solo episodio de manía o internamiento por euforia", "Tener alternancia rápida de ánimo por estrés", "No haber recibido terapia de litio"),
            1,
            "Cualquier episodio maníaco previo anula de manera absoluta la categoría Bipolar II, clasificando el caso como Trastorno Bipolar I."
        ),
        DifferentialCard(
            "ans_pan",
            "Ansiedad Generalizada (TAG) vs. T. de Pánico",
            "Espectro de Ansiedad",
            "Paciente varón de 30 años aqueja constante inquietud cotidiana, cansancio por rumiar sobre el futuro financiero y miedo de fallecer por una crisis repentina de taquicardia.",
            "Trastorno de Ansiedad Generalizada: Estado de preocupación crónico, difuso e incontrolable focalizado en incidentes cotidianos variados (trabajo, salud) por al menos 6 meses.",
            "Trastorno de Pánico: Aparición súbita e inesperada de ataques autonómicos de pánico con picos y remisiones agudas, acompañados de miedo de intensidad extrema a futuras crisis.",
            "Estructura temporal y foco: El TAG es una aprensión flotante prolongada a varios eventos de vida cotidianos. El Pánico es un paroxismo agudo con miedo anticipatorio corporal.",
            "¿Cómo se diferencia el foco de la ansiedad de un paciente con TAG frente a uno con Pánico?",
            listOf("El TAG cursa con fobias ante insectos específicos", "El TAG es preocupación difusa por incidentes de vida; el Pánico es terror agudo a la crisis fisiológica", "El Pánico ocurre solo ante de estímulos sociales externos", "El TAG es exclusivamente nocturno"),
            1,
            "El TAG es una preocupación globalizada y sostenida ante eventos de la vida diaria, mientras que el Trastorno de Pánico se centra en el miedo recurrente a la activación física catastrófica de las crisis."
        ),
        DifferentialCard(
            "toc_tpoc",
            "TOC vs. T. Personalidad Obsesivo-Compulsiva",
            "Obsesivos y Personalidad",
            "Paciente extremadamente obsesionado con el orden exacto de sus libros en repisas; se frustra si alguien los toca, pero niega tener pensamientos intrusivos egodistónicos recurrentes.",
            "Trastorno Obsesivo-Compulsivo (TOC): Presencia de obsesiones verdaderas (ideas o imágenes invasivas egodistónicas que causan gran angustia) y/o compulsiones neutralizadoras.",
            "T. de Personalidad Obsesivo-Compulsiva (TPOC): Patrón generalizado de inflexibilidad, perfeccionamiento extremo y control interpersonal egosintónico, sin obsesiones mágicas.",
            "Egosintonía vs. Egodistonía: En el TOC la idea invasiva es egodistónica (sentida como ajena y contraria a su voluntad). En el TPOC, la pulcritud y el perfeccionismo son egosintónicos (asumidos como correctos).",
            "¿Qué rasgo psicopatológico define la egosintonía en el TPOC frente al TOC?",
            listOf("El paciente con TPOC sufre de alucinaciones auditivas", "El paciente con TOC percibe sus rituales como necesarios y parte de su identidad", "El paciente con TPOC asume su rigidez y control como virtudes útiles u óptimas", "No existe diferencia entre egodistonía y egosintonía"),
            2,
            "El TPOC vive su orden como virtuoso y parte armónica de su identidad (egosintónico). El TOC se siente asaltado por obsesiones absurdas y martirizantes (egodistónico)."
        )
    )
}

@Composable
fun DifferentialDiagnosisFlashcardsView(onBack: () -> Unit) {
    val hapticFeedback = androidx.compose.ui.platform.LocalHapticFeedback.current
    var currentIndex by remember { mutableStateOf(0) }
    var isFlipped by remember { mutableStateOf(false) }
    var selectedOption by remember { mutableStateOf<Int?>(null) }
    var answerChecked by remember { mutableStateOf(false) }
    
    // Set of mastered card IDs
    var masteredCardIds by remember { mutableStateOf(setOf<String>()) }
    var viewModeMatrix by remember { mutableStateOf(false) }
    
    val totalCards = FlashcardCatalog.cards.size
    val activeCard = FlashcardCatalog.cards[currentIndex]
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        // Toolbar Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF18181B))
            ) {
                Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Atrás", tint = Color.White, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text("REPASO DE DIAGNÓSTICO RETROALIMENTADO", fontSize = 8.sp, letterSpacing = 1.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                Text("Tarjetas de Diagnóstico Diferencial", fontSize = 18.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        // GABINETE / MODE SWITCHER CAPSULE
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp)
                .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(8.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Button(
                onClick = { 
                    hapticFeedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    viewModeMatrix = false 
                },
                colors = ButtonColors(
                    containerColor = if (!viewModeMatrix) Color.White else Color.Transparent,
                    contentColor = if (!viewModeMatrix) Color.Black else Color.White,
                    disabledContainerColor = Color.Transparent,
                    disabledContentColor = Color.Transparent
                ),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                Text("CUESTIONARIO FLASHCARDS", fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = { 
                    hapticFeedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    viewModeMatrix = true 
                },
                colors = ButtonColors(
                    containerColor = if (viewModeMatrix) Color.White else Color.Transparent,
                    contentColor = if (viewModeMatrix) Color.Black else Color.White,
                    disabledContainerColor = Color.Transparent,
                    disabledContentColor = Color.Transparent
                ),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.weight(1.3f),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(imageVector = Icons.Default.Dashboard, contentDescription = null, modifier = Modifier.size(12.dp), tint = if (viewModeMatrix) Color.Black else Color.LightGray)
                    Text("DIAGNÓSTICO DIFERENCIAL", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (viewModeMatrix) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    "GABINETE DE DIAGNÓSTICO DIFERENCIAL INTERACTIVO",
                    color = Color.Cyan,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp
                )
                Text(
                    "Examine el solapamiento de criterios semiológicos cruzados entre diagnósticos diferenciales afines.",
                    color = Color.LightGray,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Custom Matrix State
                var selectedSymptomOverview by remember { mutableStateOf<String?>(null) }
                val diagnoses = listOf("TOC", "TPOC", "ANS. GEN.", "PÁNICO", "DEPRESIÓN")
                val overlapSymptoms = listOf(
                    "Obsesiones Egodistónicas" to listOf(true, false, false, false, false),
                    "Egosintonía de Orden" to listOf(false, true, false, false, false),
                    "Rumiación Somática" to listOf(true, true, true, false, true),
                    "Paroxismo Autonómico" to listOf(false, false, true, true, false),
                    "Anhedonia Persistente" to listOf(false, false, false, false, true)
                )

                // Matrix Table Heading
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(4.dp))
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("SÍNTOMA SOLAPADO", color = Color.Gray, fontSize = 7.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(100.dp))
                    diagnoses.forEach { dLabel ->
                        Text(dLabel, color = Color.White, fontSize = 7.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, modifier = Modifier.width(36.dp))
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Table Rows
                overlapSymptoms.forEach { (symLabel, presenceList) ->
                    val isSymSelected = selectedSymptomOverview == symLabel
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { 
                                hapticFeedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                selectedSymptomOverview = symLabel 
                            }
                            .background(if (isSymSelected) Color.White.copy(alpha = 0.05f) else Color.Transparent)
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            symLabel,
                            color = if (isSymSelected) Color.Cyan else Color.LightGray,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(100.dp)
                        )
                        presenceList.forEach { hasPresence ->
                            Box(
                                modifier = Modifier.width(36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (hasPresence) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Presente",
                                        tint = Color.Cyan,
                                        modifier = Modifier.size(12.dp)
                                    )
                                } else {
                                    Text("-", color = Color.Gray.copy(alpha = 0.3f), fontSize = 10.sp)
                                }
                            }
                        }
                    }
                    Divider(color = Color.White.copy(alpha = 0.04f))
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Distinction Insight Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0C0C0E), RoundedCornerShape(12.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                        .padding(16.dp)
                ) {
                    Column {
                        Text(
                            "DIFERENCIACIÓN CLÍNICA ACADÉMICA",
                            color = Color.Gray,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        if (selectedSymptomOverview == null) {
                            Text(
                                "Toca cualquier síntoma solapado para desplegar los criterios de diagnóstico diferencial (DSM-5-TR / CIE-11).",
                                color = Color.DarkGray,
                                fontSize = 11.sp,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                            )
                        } else {
                            val detailExcerpt = when (selectedSymptomOverview) {
                                "Obsesiones Egodistónicas" -> "El TOC se caracteriza por pensamientos invasivos recurrentes que el paciente vive como ajenos y extraños a su auto-concepto (egodistónicos), empujando rituales neutralizadores compulsivos obligatorios."
                                "Egosintonía de Orden" -> "El TPOC (Personalidad) no experimenta obsessividad absurda autocrítica; sus pautas obsesivas e inflexibilidad son consideradas óptimas, correctas e integradas a su identidad (egosintónicas)."
                                "Rumiación Somática" -> "Mientras que en el TOC y TPOC responde a dudas existenciales o perfeccionismo moral, en Ansiedad Generalizada es un estado de rumiación somática generalizada (preocupación catastrofista irreal) y en Depresión es rumiación culposa o desvalimiento."
                                "Paroxismo Autonómico" -> "El Trastorno de Pánico presenta paroxismos imprevistos de terror sin detonante focal inmediato. En Ansiedad Generalizada es una tensión sostenida fluyente donde los paroxismos somáticos escalan secundarios a preocupaciones."
                                else -> "La anhedonia severa es patognomónica de episodios de Depresión Mayor, ausente en trastornos puros de ansiedad u obsesivos, informando desregulación sináptica profunda."
                            }
                            Text(
                                "Signo evaluado: " + selectedSymptomOverview!!.uppercase(),
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                detailExcerpt,
                                color = Color.LightGray,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(30.dp))
            }
        } else {
            // Mastery Indicator Progress Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0F0F12))
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Progreso General de Dominio", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(
                        text = "${masteredCardIds.size} / $totalCards Dominadas",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                val percent = if (totalCards > 0) masteredCardIds.size.toFloat() / totalCards else 0f
                LinearProgressIndicator(
                    progress = { percent },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.12f)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
            // Cards Carousel Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Dilema Clínico ${currentIndex + 1}/$totalCards",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.LightGray
                )
                
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = {
                            if (currentIndex > 0) {
                                currentIndex--
                                isFlipped = false
                                selectedOption = null
                                answerChecked = false
                            }
                        },
                        enabled = currentIndex > 0,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(if (currentIndex > 0) Color(0xFF1E1E1F) else Color(0xFF0F0F10))
                    ) {
                        Icon(imageVector = Icons.Default.ChevronLeft, contentDescription = "Prev", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    IconButton(
                        onClick = {
                            if (currentIndex < totalCards - 1) {
                                currentIndex++
                                isFlipped = false
                                selectedOption = null
                                answerChecked = false
                            }
                        },
                        enabled = currentIndex < totalCards - 1,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(if (currentIndex < totalCards - 1) Color(0xFF1E1E1F) else Color(0xFF0F0F10))
                    ) {
                        Icon(imageVector = Icons.Default.ChevronRight, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Main Flashcard Frame
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0F0F12))
                    .border(
                        width = 1.5.dp,
                        color = if (masteredCardIds.contains(activeCard.id)) Color.White else Color.White.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable { isFlipped = !isFlipped }
                    .padding(20.dp)
                    .animateContentSize()
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeCard.category.uppercase(),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Gray,
                            letterSpacing = 1.sp
                        )
                        Box(
                            modifier = Modifier
                                .background(
                                    if (masteredCardIds.contains(activeCard.id)) Color.White else Color.White.copy(alpha = 0.08f),
                                    RoundedCornerShape(4.dp)
                                )
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (masteredCardIds.contains(activeCard.id)) "DOMINADA" else "POR REPASAR",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (masteredCardIds.contains(activeCard.id)) Color.Black else Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = activeCard.title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    Divider(color = Color.White.copy(alpha = 0.08f))
                    Spacer(modifier = Modifier.height(12.dp))

                    if (!isFlipped) {
                        // FRONT: Clinical Vignette
                        Text("PRESENTACIÓN CLÍNICA / SÍNTOMAS:", fontSize = 9.sp, fontWeight = FontWeight.Black, color = Color.Gray)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = activeCard.vignette,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            color = Color.LightGray
                        )
                        
                        Spacer(modifier = Modifier.height(28.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "↩ TOQUE LA TARJETA PARA VER LOS CRITERIOS DIFERENCIALES",
                                fontSize = 9.sp,
                                color = Color.White.copy(alpha = 0.6f),
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        // BACK: Comparison
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color.White.copy(alpha = 0.03f), RoundedCornerShape(6.dp))
                                        .border(0.5.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
                                        .padding(8.dp)
                                ) {
                                    Column {
                                        Text("ENFOQUE DIAGNÓSTICO A", fontSize = 9.sp, fontWeight = FontWeight.Black, color = Color.White)
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(activeCard.dsmCriteriaA, fontSize = 11.sp, color = Color.LightGray, lineHeight = 15.sp)
                                    }
                                }
                            }

                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color.White.copy(alpha = 0.03f), RoundedCornerShape(6.dp))
                                        .border(0.5.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
                                        .padding(8.dp)
                                ) {
                                    Column {
                                        Text("ENFOQUE DIAGNÓSTICO B", fontSize = 9.sp, fontWeight = FontWeight.Black, color = Color.Gray)
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(activeCard.dsmCriteriaB, fontSize = 11.sp, color = Color.LightGray, lineHeight = 15.sp)
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(8.dp))
                                    .padding(10.dp)
                            ) {
                                Text("CLAVE DIFERENCIAL CLÍNICA:", fontSize = 8.sp, fontWeight = FontWeight.Black, color = Color.White)
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = activeCard.differentialClave,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Only reveal differential Quiz when card has been flipped (student learned the criteria)
            if (isFlipped) {
                Spacer(modifier = Modifier.height(20.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF070709))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        "VALORACIÓN DE CONOCIMIENTO (DSM-5-TR / CIE-11)",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.Gray,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = activeCard.challengeQuestion,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    activeCard.challengeOptions.forEachIndexed { idx, option ->
                        val isSelected = selectedOption == idx
                        val isCorrect = idx == activeCard.correctIndex

                        val containerColor = when {
                            answerChecked && isCorrect -> Color.White.copy(alpha = 0.15f)
                            answerChecked && isSelected && !isCorrect -> Color.White.copy(alpha = 0.05f)
                            isSelected -> Color.White
                            else -> Color(0xFF0F0F12)
                        }

                        val borderColor = when {
                            answerChecked && isCorrect -> Color.White
                            answerChecked && isSelected && !isCorrect -> Color.White.copy(alpha = 0.3f)
                            isSelected -> Color.White
                            else -> Color.White.copy(alpha = 0.12f)
                        }

                        val textColor = when {
                            isSelected && !answerChecked -> Color.Black
                            else -> Color.White
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(containerColor)
                                .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                .clickable(enabled = !answerChecked) {
                                    selectedOption = idx
                                }
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = option,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = textColor,
                                    modifier = Modifier.weight(1f)
                                )
                                if (answerChecked) {
                                    if (isCorrect) {
                                        Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    } else if (isSelected) {
                                        Icon(imageVector = Icons.Default.Cancel, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    if (answerChecked) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.Black, RoundedCornerShape(6.dp))
                                .border(0.5.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
                                .padding(10.dp)
                        ) {
                            Column {
                                Text(
                                    text = if (selectedOption == activeCard.correctIndex) "RESPUESTA EXCELENTE" else "REPASO RECOMENDADO",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = activeCard.explanation,
                                    fontSize = 11.sp,
                                    color = Color.LightGray,
                                    lineHeight = 15.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            if (!answerChecked) {
                                answerChecked = true
                            } else {
                                // Toggle mastery after seeing answer
                                val isCorrectlyAnswered = selectedOption == activeCard.correctIndex
                                if (isCorrectlyAnswered) {
                                    masteredCardIds = masteredCardIds + activeCard.id
                                } else {
                                    masteredCardIds = masteredCardIds - activeCard.id
                                }
                                
                                // Advance to next card automatically if possible
                                if (currentIndex < totalCards - 1) {
                                    currentIndex++
                                    isFlipped = false
                                    selectedOption = null
                                    answerChecked = false
                                } else {
                                    // Reset at the end
                                    currentIndex = 0
                                    isFlipped = false
                                    selectedOption = null
                                    answerChecked = false
                                }
                            }
                        },
                        enabled = selectedOption != null,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                    ) {
                        Text(
                            text = if (!answerChecked) "VERIFICAR SELECCIÓN" else if (currentIndex == totalCards - 1) "REGISTRAR Y REINICIAR" else "SIGUIENTE TARJETA",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(40.dp))
        }
        }
    }
}


// --- 8. CLINICAL TREATMENT PLANNER AND INTERVENTION DESIGNER (For Professionals) ---

data class SymptomIntervention(
    val symptom: String,
    val tccIntervention: String,
    val actIntervention: String,
    val dbtIntervention: String
)

object TreatmentPlannerCatalog {
    val focusSymptoms = mapOf(
        "Depresión Mayor" to listOf(
            SymptomIntervention(
                "Tristeza / Ánimo Deprimido",
                "Programación de actividades placenteras y de dominio (Activación Conductual).",
                "Aceptación compasiva de la ola emocional y reconstrucción del día apuntando a valores.",
                "Abordaje conductual de tolerancia al malestar y técnicas de activación fisiológica dialéctica."
            ),
            SymptomIntervention(
                "Anhedonia clínica persistente",
                "Autorregistro conductual diario graduado de agrado y competencia personal (escala de 0-10).",
                "Hacer florecer la acción comprometida (valores prioritarios) incluso sin motivación fisiológica previa.",
                "Estructurar un ambiente rico en reforzadores naturales con límites de tiempo interactivos obligatorios."
            ),
            SymptomIntervention(
                "Rumiación obsesiva de autodesprecio",
                "Identificación clínica sistemática de ideas disfuncionales automáticas y debate socrático de reestructuración.",
                "Defusión cognitiva verbal extrema (por ejemplo, cantar el pensamiento o repetirlo 60 veces velozmente).",
                "Pautas de Mindfulness de Mente Sabia: balancear la agitación afectiva con la mente razonable."
            ),
            SymptomIntervention(
                "Retraimiento Psicosocial",
                "Tareas asignadas asertivas graduadas de reestablecimiento de redes de apoyo de menor a mayor esfuerzo.",
                "Exposición relacional deliberada basada en el valor de la conexión interpersonal genuina.",
                "Entrenamiento explícito de efectividad personal en interpersonalidad (fórmula DEAR MAN de DBT)."
            )
        ),
        "Trastorno de Pánico / Ansiedad" to listOf(
            SymptomIntervention(
                "Ataques de pánico espontáneos continuos",
                "Psicoeducación de la respuesta simpática (hiperventilación) y reestructuración de la catástrofe somática.",
                "Práctica consciente de la aceptación radical y anclaje físico durante la curva máxima autonómica.",
                "Estrategias intensas de choque adaptativo TIP (Cambio drástico de temperatura, respiración pausada)."
            ),
            SymptomIntervention(
                "Ansiedad anticipatoria y evitación sutil",
                "Exposición in vivo gradual sistemática prescindiendo rigurosamente de toda conducta de seguridad asociada.",
                "Expansión deliberada del rango vital: viajar o accionar permitiendo que la ansiedad viaje como pasajera.",
                "Ensayo de afrontamiento de control y exposición prolongada monitorizando de manera constante los recursos propios."
            ),
            SymptomIntervention(
                "Hipervigilancia sensoriomotora interna",
                "Procedimientos de reentrenamiento atencional externo (focalizarse de manera voluntaria en sonidos exógenos).",
                "Mapear las sensaciones corporales sin juzgarlas, tratándolas simplemente como acontecimientos climáticos pasajeros.",
                "Fijar el foco en la actividad activa con consciencia plena (mindfulness del momento presente)."
            )
        ),
        "TOC (Obsesivo Compulsivo)" to listOf(
            SymptomIntervention(
                "Obsesiones intrusivas egodistónicas",
                "Exposición con Prevención de Respuesta (EPR): evocar la duda obsesiva sin emitir conductas de neutralización.",
                "Defusión cognitiva: observar el pensamiento como un software mental inofensivo mas no de carácter literal.",
                "Reconocimiento de la intromisión atencional sin forcejeo obsesivo para extinguirla mecánicamente."
            ),
            SymptomIntervention(
                "Compulsiones y rituales motores/mentales",
                "Establecer prórrogas temporales progresivas para la ejecución del ritual hasta consolidar la extinción total.",
                "Elección consciente de un curso libre de acción alineada al valor presente en lugar de la sumisión al ritual.",
                "Interrupción del círculo compulsivo mediante el recurso de un alto consciente ('Mindfulness del Impulso')."
            ),
            SymptomIntervention(
                "Fusión pensamiento-acción disfuncional",
                "Experimentos conductuales diseñados para probar que pensar algo no altera la física ni la realidad objetiva.",
                "Desliteralizar el lenguaje: comprender que las palabras 'culpa' u 'horno' no tienen poder físico de materialización.",
                "Aceptación incondicional de los propios pensamientos internos, cancelando batallas morales de control mental."
            )
        )
    )

    val paradigms = listOf(
        "Cognitivo Conductual (TCC)",
        "Terapia de Aceptación y Compromiso (ACT)",
        "Terapia Dialéctica Conductual (DBT)"
    )
    
    val clinicalFocuses = listOf(
        "Depresión Mayor",
        "Trastorno de Pánico / Ansiedad",
        "TOC (Obsesivo Compulsivo)"
    )
}

@Composable
fun TreatmentPlannerView(onBack: () -> Unit) {
    var selectedParadigm by remember { mutableStateOf(TreatmentPlannerCatalog.paradigms[0]) }
    var selectedFocus by remember { mutableStateOf(TreatmentPlannerCatalog.clinicalFocuses[0]) }
    
    // Checked status of the offered symptoms
    var checkedSymptoms by remember { mutableStateOf(setOf<String>()) }
    
    // Selected frequencies maps symptom_id -> frequency string
    var symptomFrequencies by remember { mutableStateOf(mapOf<String, String>()) }
    
    // Custom goals entered by user
    var customGoalInput by remember { mutableStateOf("") }
    var customGoalsList by remember { mutableStateOf(listOf<String>()) }
    
    var compiledPlanDraft by remember { mutableStateOf("") }
    
    val clipboardManager = LocalClipboardManager.current
    
    // Whenever the clinical focus shifts, we reset checked symptoms to offer fresh presets
    LaunchedEffect(selectedFocus) {
        val currentSymptoms = TreatmentPlannerCatalog.focusSymptoms[selectedFocus]?.map { it.symptom } ?: emptyList()
        checkedSymptoms = currentSymptoms.toSet() // Auto-select all by default for premium usability
        symptomFrequencies = currentSymptoms.associateWith { "Tarea (Diario)" }
    }
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        // Toolbar Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF18181B))
            ) {
                Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Atrás", tint = Color.White, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text("ASISTENTE DE FORMULACIÓN PSICOTERAPÉUTICA", fontSize = 8.sp, letterSpacing = 1.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                Text("Diseñador de Planes de Tratamiento", fontSize = 18.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(14.dp))
            
            // PANEL 1: SELECCIÓN DE ENFOQUE TERAPÉUTICO
            Text("1. PARADIGMA PSICOTERAPÉUTICO", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.LightGray)
            Spacer(modifier = Modifier.height(8.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TreatmentPlannerCatalog.paradigms.forEach { parad ->
                    val isSelected = selectedParadigm == parad
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) Color.White else Color(0xFF0F0F12))
                            .border(1.dp, if (isSelected) Color.White else Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                            .clickable { selectedParadigm = parad }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when (parad) {
                                "Cognitivo Conductual (TCC)" -> "TCC"
                                "Terapia de Aceptación y Compromiso (ACT)" -> "ACT"
                                else -> "DBT"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isSelected) Color.Black else Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            
            // PANEL 2: FOCO SINDROMÁTICO PRINCIPAL
            Text("2. FOCO CLÍNICO PRINCIPAL", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.LightGray)
            Spacer(modifier = Modifier.height(8.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TreatmentPlannerCatalog.clinicalFocuses.forEach { focs ->
                    val isSelected = selectedFocus == focs
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) Color.White else Color(0xFF0F0F12))
                            .border(1.dp, if (isSelected) Color.White else Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                            .clickable { selectedFocus = focs }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when (focs) {
                                "Depresión Mayor" -> "Depresión"
                                "Trastorno de Pánico / Ansiedad" -> "Pánico / Ans"
                                else -> "TOC"
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isSelected) Color.Black else Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            
            // PANEL 3: SÍNTOMAS BLANCO Y SELECCIÓN DE INTERVENCIÓN RECOMENDADA
            Text("3. DETECIÓN DE SÍNTOMAS BLANCO", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.LightGray)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Seleccione los síntomas dominantes observados en su paciente. Se acoplará la técnica psicoterapéutica recomendada basada en el paradigma de intervención elegido.",
                fontSize = 10.sp,
                color = TextSecondary,
                lineHeight = 15.sp
            )
            Spacer(modifier = Modifier.height(12.dp))

            val currentFocusItems = TreatmentPlannerCatalog.focusSymptoms[selectedFocus] ?: emptyList()
            currentFocusItems.forEach { item ->
                val isSymptomChecked = checkedSymptoms.contains(item.symptom)
                
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0F0F12))
                        .border(
                            1.dp,
                            if (isSymptomChecked) Color.White.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.08f),
                            RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            checkedSymptoms = if (isSymptomChecked) {
                                checkedSymptoms - item.symptom
                            } else {
                                checkedSymptoms + item.symptom
                            }
                        }
                        .padding(14.dp)
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = isSymptomChecked,
                                onCheckedChange = { _ ->
                                    checkedSymptoms = if (isSymptomChecked) {
                                        checkedSymptoms - item.symptom
                                    } else {
                                        checkedSymptoms + item.symptom
                                    }
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = Color.White,
                                    uncheckedColor = Color.Gray,
                                    checkmarkColor = Color.Black
                                )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = item.symptom,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        }

                        if (isSymptomChecked) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Divider(color = Color.White.copy(alpha = 0.08f))
                            Spacer(modifier = Modifier.height(10.dp))

                            Text("INTERVENCIÓN SELECCIONADA:", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                            Spacer(modifier = Modifier.height(4.dp))
                            
                            val recommendedIntervention = when (selectedParadigm) {
                                "Cognitivo Conductual (TCC)" -> item.tccIntervention
                                "Terapia de Aceptación y Compromiso (ACT)" -> item.actIntervention
                                else -> item.dbtIntervention
                            }
                            
                            Text(
                                text = recommendedIntervention,
                                fontSize = 11.sp,
                                color = Color.LightGray,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                            Text("FRECUENCIA ASIGNADA Y MARCO:", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                            Spacer(modifier = Modifier.height(6.dp))

                            // Frequency selection pills
                            val frequencies = listOf("Durante la sesión", "Tarea (Diario)", "Semanal")
                            val currentFreq = symptomFrequencies[item.symptom] ?: "Tarea (Diario)"

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                frequencies.forEach { freq ->
                                    val isFreqSelected = currentFreq == freq
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (isFreqSelected) Color.White else Color.Black)
                                            .border(0.5.dp, if (isFreqSelected) Color.White else Color.White.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                            .clickable {
                                                symptomFrequencies = symptomFrequencies + (item.symptom to freq)
                                            }
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = freq,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isFreqSelected) Color.Black else Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // PANEL 4: CUSTOM OBJETIVES EDITOR
            Text("4. OBJETIVOS CLÍNICOS ADICIONALES", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.LightGray)
            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = customGoalInput,
                onValueChange = { customGoalInput = it },
                label = { Text("Escriba un objetivo clínico personalizado...", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLabelColor = Color.White,
                    unfocusedLabelColor = Color.Gray
                ),
                trailingIcon = {
                    IconButton(
                        onClick = {
                            if (customGoalInput.isNotBlank()) {
                                customGoalsList = customGoalsList + customGoalInput.trim()
                                customGoalInput = ""
                            }
                        },
                        enabled = customGoalInput.isNotBlank()
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Añadir", tint = if (customGoalInput.isNotBlank()) Color.White else Color.Gray)
                    }
                }
            )

            if (customGoalsList.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                customGoalsList.forEachIndexed { iIndex, goal ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.04f))
                            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "• $goal",
                            fontSize = 11.sp,
                            color = Color.LightGray,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                customGoalsList = customGoalsList.filterIndexed { index, _ -> index != iIndex }
                            },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Remove", tint = Color.Gray, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(30.dp))

            // COMPILE PLAN BUTTON
            Button(
                onClick = {
                    val sb = StringBuilder()
                    sb.append("====================================================\n")
                    sb.append("   PLAN INDIVIDUAL PSICOTERAPÉUTICO DE INTERVENCIÓN  \n")
                    sb.append("====================================================\n\n")
                    sb.append("PARADIGMA PRINCIPAL: $selectedParadigm\n")
                    sb.append("FOCO CLÍNICO SINDROMÁTICO: $selectedFocus\n")
                    sb.append("FECHA DE PLANIFICACIÓN: ${java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()).format(java.util.Date())}\n\n")
                    
                    sb.append("----------------------------------------------------\n")
                    sb.append("SÍNTOMAS BLANCO Y TÉCNICAS RECOMENDADAS:\n")
                    sb.append("----------------------------------------------------\n")
                    
                    if (checkedSymptoms.isEmpty()) {
                        sb.append("Ninguno seleccionado.\n")
                    } else {
                        currentFocusItems.forEach { item ->
                            if (checkedSymptoms.contains(item.symptom)) {
                                val intv = when (selectedParadigm) {
                                    "Cognitivo Conductual (TCC)" -> item.tccIntervention
                                    "Terapia de Aceptación y Compromiso (ACT)" -> item.actIntervention
                                    else -> item.dbtIntervention
                                }
                                val freq = symptomFrequencies[item.symptom] ?: "Tarea (Diario)"
                                sb.append("• SÍNTOMA: ${item.symptom}\n")
                                sb.append("  TÉCNICA: $intv\n")
                                sb.append("  MARCO DE EJECUCIÓN: $freq\n\n")
                            }
                        }
                    }
                    
                    if (customGoalsList.isNotEmpty()) {
                        sb.append("----------------------------------------------------\n")
                        sb.append("OBJETIVOS COMPLEMENTARIOS ESTABLECIDOS:\n")
                        sb.append("----------------------------------------------------\n")
                        customGoalsList.forEach { goal ->
                            sb.append("• OBJETIVO: $goal\n")
                        }
                        sb.append("\n")
                    }
                    
                    sb.append("----------------------------------------------------\n")
                    sb.append("RECOMENDACIONES COMPLEMENTARIAS GENERALES DE ALIANZA:\n")
                    sb.append("----------------------------------------------------\n")
                    sb.append("1. Consolidar la psicoeducación del síntoma antes de implementar la exposición.\n")
                    sb.append("2. Ajustar la dosis conductual de tareas según el nivel de fatiga del paciente.\n")
                    sb.append("3. Monitorizar la adherencia del autorregistro y validar la desmotivación sistémica.\n\n")
                    sb.append("FIRMADO ELECTRÓNICAMENTE POR CO-TERAPEUTA CLÍNICO AUTÓNOMO")
                    
                    compiledPlanDraft = sb.toString()
                },
                enabled = checkedSymptoms.isNotEmpty() || customGoalsList.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("COMPILAR PLAN GENERAL TERAPÉUTICO", fontSize = 11.sp, fontWeight = FontWeight.Black)
            }

            if (compiledPlanDraft.isNotBlank()) {
                Spacer(modifier = Modifier.height(24.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0F0F12))
                        .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(8.dp))
                        .padding(16.dp)
                ) {
                    Column {
                        Text(
                            text = compiledPlanDraft,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = Color.LightGray,
                            lineHeight = 14.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(compiledPlanDraft))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("COPIAR AL PORTAPAPELES", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}


// --- 9. EXAMEN DEL ESTADO MENTAL (EEM) INTERACTIVO (For Students & Professionals) ---

data class MseOption(
    val title: String,
    val details: String,
    val snippet: String
)

data class MseDomain(
    val key: String,
    val number: String,
    val title: String,
    val subtitle: String,
    val options: List<MseOption>
)

object MseCatalog {
    val domains = listOf(
        MseDomain(
            key = "aspecto",
            number = "1",
            title = "Aspecto, Porte e Higiene",
            subtitle = "Presentación física, vestimenta y cuidado general del paciente",
            options = listOf(
                MseOption("Adecuado / Pulcro", "Aliño de acuerdo a edad, género, estación y entorno socio-fisiológico.", "Presenta adecuado estado de higiene general y aliño. Vestimenta limpia y apropiada para las circunstancias climáticas y sociales de la consulta física."),
                MseOption("Descuido o Deterioro", "Falta visible de aseo personal, olor corporal, ropa visiblemente deslucida u rota.", "Se observa marcado descuido en el arreglo personal y la higiene personal, vistiendo ropa desaliñada, con manchas e higiene comprometida."),
                MseOption("Extravagante / Bizarro", "Ropa inusual, maquillaje recargado, adornos o combinaciones raras.", "Llama la atención un porte extravagante y bizarro, caracterizado por el uso de prendas incongruentes con la época del año o combinaciones cromáticas discordantes con afeites excesivos."),
                MseOption("Dermotrofia / Desgaste", "Evidencia de desnutrición severa, emaciación, palidez orgánica o fragilidad física extrema.", "Se aprecia con una severa palidez mucocutánea y emaciación física saliente, sugiriendo susceptibilidad somática subyacente profunda o desatención orgánica severa.")
            )
        ),
        MseDomain(
            key = "actitud",
            number = "2",
            title = "Actitud ante el Entrevistador",
            subtitle = "Tipo de interacción establecida durante la exploración clínica",
            options = listOf(
                MseOption("Colaboradora / Abierta", "Se muestra dispuesto a entablar diálogo, responde a consignas voluntariamente.", "Establece una actitud abiertamente colaboradora y empática con el clínico evaluador, facilitando el interrogatorio clínico."),
                MseOption("Defensiva / Sospechosa", "Recelo generalizado, vigila los movimientos del clínico, retiene información.", "Adopta una actitud defensiva y suspicaz, interrogando con frecuencia los propósitos de la exploración y vigilando permanentemente el entorno."),
                MseOption("Evasiva / Distante", "Ignora selectivamente preguntas, responde con monosílabos u hostilidad pasiva.", "Interacción marcada por el distanciamiento afectivo y evasividad voluntaria, respondiendo habitualmente con monosílabos concretos."),
                MseOption("Sumisa / Complaciente", "Muestra sumisión excesiva, busca aprobación recurrente de sus dichos.", "Se presenta con una actitud sumisa, pasiva y complaciente que revela marcada timidez o una constante necesidad de reaseguro interpersonal frente a cada directriz.")
            )
        ),
        MseDomain(
            key = "motor",
            number = "3",
            title = "Actividad Psicomotora y Conducta",
            subtitle = "Movilización voluntaria, tics, rigidez o agitación corporal",
            options = listOf(
                MseOption("Eutónica / Normal", "Tono muscular preservado, coordinación normal, ausencia de movimientos patológicos.", "Su motilidad espontánea es eutónica y armónica, sin presencia visible de movimientos involuntarios, temblores o rigideces segmentarias."),
                MseOption("Hipercinética / Inquieta", "Incapacidad de reposo sostenido, micro-movimientos ansiosos o agitación franca.", "Muestra una marcada inquietud psicomotriz e hipercinética generalizada, con gesticulación excesiva y constantes reajustes posturales en silla."),
                MseOption("Hipoactiva / Retardo Psicomotor", "Lentitud psicomotora marcada, fijeza postural, mirada perdida, bradicinesia.", "Se observa lentificación psicomotora extrema e inhibición motriz voluntaria, evidenciando escasa mímica facial (hipomimia) y adinamia de la conducta."),
                MseOption("Temblores de Reposo / Acción", "Fasciculaciones, temblores distales en dedos u oscilaciones rítmicas involuntarias.", "Evidencia finos temblores distales oscilatorios en miembros superiores, los cuales se incrementan ante la demanda de tareas o bajo presión evaluadora.")
            )
        ),
        MseDomain(
            key = "discurso",
            number = "4",
            title = "Discurso y Lenguaje Verbal",
            subtitle = "Dinámica verbal, volumen de voz, ritmo, articulación y curso",
            options = listOf(
                MseOption("Coherente / Modulado", "Volumen conversacional medio, ritmo preservado, latencia estándar.", "El discurso es normolálico, coherente y congruente, expresado con un volumen e intensidad conversacional adecuados y con un tono de voz modulado."),
                MseOption("Taquilálico / Excesivo", "Velocidad acelerada de habla, cuesta modular el discurso, verborrea.", "Presenta un discurso taquilálico y verborreico de difícil interrupción, acompañado por una constante presión para la expresión verbal."),
                MseOption("Bradilálico / Pobre", "Lentitud del lenguaje clínico verbal, silencios prolongados antes de responder.", "El habla es marcadamente bradilálica y enlentecida, con un tono de voz sordo, volumen disminuido y pausas latentes extremadamente prolongadas."),
                MseOption("Mutista / Inhibido", "Ausencia de diálogo articulado voluntario de forma transitorio o sostenido.", "Adopta una posición de mutismo selectivo parcial, emitiendo escasas palabras solo bajo ruego constante, con marcadas fallas de la iniciativa lingüística.")
            )
        ),
        MseDomain(
            key = "afecto",
            number = "5",
            title = "Estado de Ánimo y Afectividad",
            subtitle = "Tono emocional dominante expresado y subjetivo",
            options = listOf(
                MseOption("Eutímico / Ajustado", "Estado de ánimo simétrico, fluctuante coherente ante el tema.", "Evaluado afectivamente como eutímico. Muestra un afecto plenamente resonante, coherente y en sintonía racional con los tópicos abordados en sesión."),
                MseOption("Triste / Deprimido", "Microclima de llanto o desesperanza, amargura o devaluación personal activa.", "Se exhibe con un afecto hipotímico, deprimido y con pérdida saliente de la vivacidad expresiva, describiendo anhedonia y desesperanza subjetiva intensa."),
                MseOption("Expansivo / Disfórico", "Irritabilidad latente, intolerancia a la frustración, humor de confrontación.", "Estado emocional expansivo de tinte disfórico, reaccionando con irritabilidad severa y respuestas de enojo desproporcionadas a los límites conversacionales."),
                MseOption("Aplanado / Embotado", "Nula modulación física del rostro, mirada inmóvil, distancia afectiva severa.", "Se constata un severo embotamiento afectivo, con un plano de expresión facial rígido e impermeable, refractaria a temas de alta carga emotiva."),
                MseOption("Lábil / Fluctuante", "Dificultad para contener mareas afectivas, risa y llanto súbito.", "Muestra una marcada inestabilidad o labilidad afectiva, alternando entre risas de tinte histriónico, llanto incontenible y queja somática desproporcionada.")
            )
        ),
        MseDomain(
            key = "pensamiento",
            number = "6",
            title = "Curso y Contenido del Pensamiento",
            subtitle = "Lógica asociativa, velocidad cognitiva e ideación",
            options = listOf(
                MseOption("Lógico / Dirigido a Metas", "Estructura asociativa lógica con coherencia pragmática terminal.", "El curso del pensamiento es lógico, coherente, bien organizado y firmemente orientado a metas diagnósticas útiles, sin distorsiones asociativas."),
                MseOption("Taquipsíquico / Fuga de Ideas", "Ideación acelerada, asociaciones laxas por vecindad or rima auditiva.", "Se documenta taquipsiquia saliente con transiciones sumamente lábiles de un tópico a otro, sugiriendo leve fuga de ideas con asociación laxa."),
                MseOption("Delirante / Persecutorio", "Expresión indudable de tramas de daño, espionaje, celotipia irreal.", "Su contenido del pensamiento se encuentra invadido por ideas delirantes de corte predominantemente persecutorio y místico-megalómano irrebatibles."),
                MseOption("Obsesivo / Rumiador", "Retorno automático a un dilema moral, duda, suciedad o control.", "Estructura de rumiación obsesiva marcada, enfocada de manera reiterativa en dudas de tinte patológico o preocupaciones sobre el control y la pulcritud.")
            )
        ),
        MseDomain(
            key = "percepcion",
            number = "7",
            title = "Sensopercepción",
            subtitle = "Experiencias alucinatorias u distorsiones auditivo-visuales",
            options = listOf(
                MseOption("Normal / Sin Alteraciones", "No se detecta actitud de escucha, desmiente falsas sensaciones.", "Actualmente no se observan indicios clínicos de alteraciones sensoperceptivas. Niega alucinaciones en todas las esferas de exploración sensorial."),
                MseOption("Alucinaciones Auditivas", "Actitud de soliloquio activo, responde de manera audible a murmullos fantasmas.", "Manifiesta de manera abierta alucinaciones auditivo-verbales complejas de carácter imperativo o peyorativo, acompañadas de conducta de soliloquio."),
                MseOption("Alucinaciones Visuales", "Mapeo ocular de trayectorias ausentes, visiones místicas singulares.", "Relata episodios de alucinaciones visuales deformantes en campo periférico, con mímica de seguimiento visual a vectores inexistentes en el gabinete."),
                MseOption("Ilusiones de Deformación", "Distorsión sutil del entorno real, alteración perceptiva objetual.", "Reporta distorsiones en la escala de volumen y formas (ilusiones somato-sensoriales), gatilladas frecuentemente bajo cansancio o luces medias.")
            )
        ),
        MseDomain(
            key = "cognicion",
            number = "8",
            title = "Sensorio, Orientación y Cognición",
            subtitle = "Orientación tridimensional, memoria, atención y abstracción",
            options = listOf(
                MseOption("Lúcida / Orientado x3", "Orientado en Tiempo, Espacio y Persona con lucidez cabal.", "Paciente sumamente lúcido, vigil y plenamente orientado en tiempo, espacio y autopsíquicamente en persona (Orientación en las tres esferas)."),
                MseOption("Orientado Parcial / Temporal", "Sabe quién es pero ignora la fecha precisa o el año lectivo actual.", "Se documenta desorientación temporal relativa, confundiendo de forma de manera persistente la fecha actual y manifestando dudas sobre la ubicación del centro clínico."),
                MseOption("Déficit de Atención y Foco", "Distraibilidad notoria ante ruidos mecánicos leves de fondo.", "Atención marcadamente dispersa e hipoproséxica, requiriendo que se le repitan las preguntas simples reiteradamente durante el transcurso evaluatorio.")
            )
        ),
        MseDomain(
            key = "juicio",
            number = "9",
            title = "Juicio de Realidad e Insight",
            subtitle = "Razonamiento práctico de vida e introspección diagnóstica",
            options = listOf(
                MseOption("Buen Juicio e Insight", "Comprensión excelente de su malestar, busca tratamiento, juicio intacto.", "Conserva juicio de realidad sano e exacto. Manifiesta un insight profundo (introspección patológica conservada) sobre la raíz y alivio de su disturbio."),
                MseOption("Juicio Suspendido", "Comportamiento riesgoso derivado del contenido ilusorio mental.", "El juicio práctico de realidad se encuentra severamente alterado y suspendido por la impronta de su ideación delirante, con alto compromiso de la auto-regulación cognitiva."),
                MseOption("Insight Nulo / Anosognosia", "Incapacidad total de ver el malestar propio como un trastorno.", "Presenta un insight clínico nulo o anosognosia (ausencia total de consciencia de enfermedad de origen psíquico), aduciendo complots exteriores.")
            )
        )
    )
}

@Composable
fun MentalStatusExamView(onBack: () -> Unit) {
    // Stores selected option index for each domain. Key = domain.key, Value = Option index
    var selectedOptions by remember { mutableStateOf(mapOf<String, Int>()) }
    
    // Auto-select Adequate/Neutral presets by default to boost student & clinical UX swiftness
    LaunchedEffect(Unit) {
        val initialMap = MseCatalog.domains.associate { it.key to 0 }
        selectedOptions = initialMap
    }
    
    var compiledNarrative by remember { mutableStateOf("") }
    val clipboardManager = LocalClipboardManager.current
    
    var targetDate by remember { mutableStateOf("") }
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        // Toolbar Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF18181B))
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack, 
                    contentDescription = "Atrás", 
                    tint = Color.White, 
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "GABINETE EXAMEN DEL ESTADO MENTAL", 
                    fontSize = 8.sp, 
                    letterSpacing = 1.sp, 
                    color = Color.Gray, 
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Compilador del Estado Mental (EEM)", 
                    fontSize = 18.sp, 
                    color = Color.White, 
                    fontWeight = FontWeight.Bold
                )
            }
            
            // Custom Tailwind Dark Date Selector for Historical Filtering
            Box(
                modifier = Modifier
                    .width(105.dp)
                    .height(36.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF18181B))
                    .border(1.dp, Color(0xFF27272A), RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = "Fecha Histórica",
                        tint = Color(0xFFA1A1AA),
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    androidx.compose.foundation.text.BasicTextField(
                        value = targetDate,
                        onValueChange = { newText ->
                            val cleanText = newText.filter { it.isDigit() }.take(8)
                            val formatted = buildString {
                                for (i in cleanText.indices) {
                                    append(cleanText[i])
                                    if ((i == 1 || i == 3) && i != cleanText.lastIndex) {
                                        append("/")
                                    }
                                }
                            }
                            targetDate = formatted
                        },
                        textStyle = TextStyle(
                            color = Color(0xFFE4E4E7),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        decorationBox = { innerTextField ->
                            if (targetDate.isEmpty()) {
                                Text("DD/MM/AA", color = Color(0xFF52525B), fontSize = 11.sp, maxLines = 1)
                            }
                            innerTextField()
                        }
                    )
                }
            }
        }

        Divider(color = Color.White.copy(alpha = 0.15f))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "VALORACIÓN SISTEMÁTICA MULTIORGÁNICA", 
                fontSize = 11.sp, 
                fontWeight = FontWeight.ExtraBold, 
                color = Color.LightGray
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Seleccione un indicador semiológico clínico para cada una de las 9 esferas del examen mental. Al finalizar, pulse compilar para generar una narrativa terminológica profesional perfecta.",
                fontSize = 10.sp,
                color = Color(0xFFA1A1AA),
                lineHeight = 15.sp
            )
            
            Spacer(modifier = Modifier.height(20.dp))

            // Render selectors for all 9 domains
            MseCatalog.domains.forEach { domain ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0F0F12))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                        .padding(16.dp)
                ) {
                    // Domain Header Label
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = domain.number,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = domain.title.uppercase(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = domain.subtitle,
                                fontSize = 9.sp,
                                color = Color.Gray
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Divider(color = Color.White.copy(alpha = 0.04f))
                    Spacer(modifier = Modifier.height(12.dp))

                    // Option Row / Column Multi-Selectors
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        domain.options.forEachIndexed { optIndex, option ->
                            val isSelected = selectedOptions[domain.key] == optIndex
                            
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) Color.White else Color.Black)
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        selectedOptions = selectedOptions + (domain.key to optIndex)
                                    }
                                    .padding(12.dp)
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = option.title,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) Color.Black else Color.White
                                        )
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Seleccionado",
                                                tint = Color.Black,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = option.details,
                                        fontSize = 9.sp,
                                        color = if (isSelected) Color.DarkGray else Color.Gray,
                                        lineHeight = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Compilar Button
            Button(
                onClick = {
                    val sb = StringBuilder()
                    sb.append("====================================================\n")
                    sb.append("EXAMEN GENERAL DEL ESTADO MENTAL CO-TERAPÉUTICO\n")
                    sb.append("GABINETE: NEXUS PLATFORM CLINICAL CORE\n")
                    sb.append("SISTEMA DE REFERENCIA INTERNACIONAL: DSM-5-TR / CIE-11\n")
                    sb.append("====================================================\n\n")

                    MseCatalog.domains.forEach { dom ->
                        val selectedOptIdx = selectedOptions[dom.key] ?: 0
                        val opt = dom.options.getOrNull(selectedOptIdx) ?: dom.options[0]
                        sb.append("${dom.number}. ${dom.title.uppercase()}:\n")
                        sb.append("   • IMPRESIÓN CLÍNICA: ${opt.title}\n")
                        sb.append("   • SINOPSIS SINTOMÁTICA: ${opt.snippet}\n\n")
                    }

                    sb.append("----------------------------------------------------\n")
                    sb.append("NOTAS DE VALORACIÓN PROCEDIMENTAL DE SEGUIMIENTO:\n")
                    sb.append("Se aconseja re-evaluar de manera longitudinal bajo\n")
                    sb.append("fases críticas de estrés agudo o internación laboral.\n")
                    sb.append("----------------------------------------------------")
                    
                    compiledNarrative = sb.toString()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("COMPILAR EXAMEN DEL ESTADO MENTAL", fontSize = 11.sp, fontWeight = FontWeight.Black)
            }

            // Display Compiled narrative snippet
            if (compiledNarrative.isNotBlank()) {
                Spacer(modifier = Modifier.height(24.dp))
                
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0F0F12))
                        .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(8.dp))
                        .padding(16.dp)
                ) {
                    Column {
                        Text(
                            text = compiledNarrative,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = Color.LightGray,
                            lineHeight = 14.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(compiledNarrative))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy, 
                                contentDescription = null, 
                                tint = Color.Black, 
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("COPIAR AL PORTAPAPELES", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}


