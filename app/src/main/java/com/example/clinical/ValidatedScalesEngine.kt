package com.example.clinical

import com.example.models.AIClinicalAnalysis
import com.example.models.Demographics
import com.example.models.TestQuestion

data class ValidatedScaleDefinition(
    val acronym: String,
    val officialName: String,
    val authors: String,
    val referenceFrame: String,
    val instruction: String,
    val maxPerItem: Int,
    val questions: List<TestQuestion>
)

data class ScaleScoreReport(
    val rawScore: Int,
    val maxScore: Int,
    val percent: Int,
    val severityLabel: String,
    val isClinicallySignificant: Boolean,
    val hasCriticalRiskAlert: Boolean,
    val analysis: AIClinicalAnalysis
)

/**
 * Motor psicométrico validado con reactivos exactos, escalas de respuesta oficiales,
 * desglose por subescalas/clústeres DSM-5-TR / CIE-11 y alertas automáticas de seguridad clínica.
 */
object ValidatedScalesEngine {

    private val LIKERT_0_3_FREQ = listOf(
        "0 · Nunca",
        "1 · Varios días",
        "2 · Más de la mitad de los días",
        "3 · Casi todos los días"
    )

    private val LIKERT_0_4_PCL5 = listOf(
        "0 · Nada en absoluto",
        "1 · Un poco",
        "2 · Moderadamente",
        "3 · Bastante",
        "4 · Extremadamente"
    )

    private val LIKERT_0_4_ISI = listOf(
        "0 · Ninguno / Muy satisfecho",
        "1 · Leve / Satisfecho",
        "2 · Moderado / Neutral",
        "3 · Grave / Insatisfecho",
        "4 · Muy grave / Muy insatisfecho"
    )

    private val LIKERT_0_4_ASRS = listOf(
        "0 · Nunca",
        "1 · Rara vez",
        "2 · A veces",
        "3 · A menudo",
        "4 · Muy a menudo"
    )

    private val BINARY_NO_YES = listOf(
        "0 · No",
        "1 · Sí"
    )

    private val scalesByAcronym: Map<String, ValidatedScaleDefinition> = listOf(
        // 1. PHQ-9
        ValidatedScaleDefinition(
            acronym = "PHQ-9",
            officialName = "Cuestionario sobre la Salud del Paciente-9 (PHQ-9)",
            authors = "Kroenke, Spitzer & Williams (2001)",
            referenceFrame = "DSM-5-TR (Trastorno Depresivo Mayor) · CIE-11 (6A70 / 6A71)",
            instruction = "Durante las últimas 2 semanas, ¿con qué frecuencia le han molestado los siguientes problemas?",
            maxPerItem = 3,
            questions = listOf(
                "Poco interés o placer en hacer las cosas.",
                "Se ha sentido decaído(a), deprimido(a) o sin esperanzas.",
                "Ha tenido dificultad para quedarse o permanecer dormido(a), o ha dormido demasiado.",
                "Se ha sentido cansado(a) o con poca energía.",
                "Sin apetito o ha comido en exceso.",
                "Se ha sentido mal con usted mismo(a), o que es un fracaso o que ha quedado mal con usted mismo(a) o con su familia.",
                "Ha tenido dificultad para concentrarse en ciertas actividades, tales como leer el periódico o ver la televisión.",
                "¿Se ha movido o hablado tan lento que otras personas podrían haberlo notado? O lo contrario: muy inquieto(a) o agitado(a).",
                "Pensamientos de que estaría mejor muerto(a) o de lastimarse de alguna manera."
            ).mapIndexed { i, text -> TestQuestion(id = i + 1, text = text, options = LIKERT_0_3_FREQ) }
        ),

        // 2. GAD-7
        ValidatedScaleDefinition(
            acronym = "GAD-7",
            officialName = "Escala del Trastorno de Ansiedad Generalizada-7 (GAD-7)",
            authors = "Spitzer, Kroenke, Williams & Löwe (2006)",
            referenceFrame = "DSM-5-TR (Trastorno de Ansiedad Generalizada · F41.1) · CIE-11 (6B00)",
            instruction = "Durante las últimas 2 semanas, ¿con qué frecuencia le han molestado los siguientes problemas?",
            maxPerItem = 3,
            questions = listOf(
                "Sentirse nervioso(a), ansioso(a) o con los nervios de punta.",
                "No ser capaz de parar o controlar sus preocupaciones.",
                "Preocuparse demasiado por diferentes cosas.",
                "Dificultad para relajarse.",
                "Estar tan inquieto(a) que es difícil permanecer sentado(a) tranquilamente.",
                "Molestarse o ponerse irritable fácilmente.",
                "Sentir miedo como si algo terrible pudiera pasar."
            ).mapIndexed { i, text -> TestQuestion(id = i + 1, text = text, options = LIKERT_0_3_FREQ) }
        ),

        // 3. PCL-5
        ValidatedScaleDefinition(
            acronym = "PCL-5",
            officialName = "Lista de Verificación del TEPT para DSM-5-TR (PCL-5)",
            authors = "Weathers et al. (National Center for PTSD)",
            referenceFrame = "DSM-5-TR (Trastorno de Estrés Postraumático · F43.10) · CIE-11 (6B40)",
            instruction = "En el último mes, ¿cuánto le ha molestado cada uno de los siguientes problemas relacionados con una experiencia muy estresante?",
            maxPerItem = 4,
            questions = listOf(
                "Recuerdos repetidos, perturbadores e indeseados de la experiencia estresante.",
                "Sueños repetidos y perturbadores sobre la experiencia estresante.",
                "Sentir o actuar repentinamente como si la experiencia estresante estuviera ocurriendo nuevamente (flashbacks).",
                "Sentirse muy alterado(a) cuando algo le recuerda la experiencia estresante.",
                "Tener reacciones físicas intensas cuando algo le recuerda la experiencia (palpitaciones, falta de aire, sudoración).",
                "Evitar recuerdos, pensamientos o sentimientos relacionados con la experiencia estresante.",
                "Evitar recordatorios externos de la experiencia (personas, lugares, conversaciones, actividades, objetos o situaciones).",
                "Dificultad para recordar partes importantes de la experiencia estresante.",
                "Tener creencias negativas intensas sobre usted mismo(a), los demás o el mundo.",
                "Culparse a usted mismo(a) o a otra persona por la experiencia estresante o por lo que ocurrió después.",
                "Tener sentimientos negativos intensos como miedo, horror, ira, culpa o vergüenza.",
                "Pérdida de interés en actividades que antes disfrutaba.",
                "Sentirse distante o desconectado(a) de otras personas.",
                "Dificultad para experimentar sentimientos positivos (por ejemplo, incapacidad para sentir felicidad o afecto).",
                "Comportamiento irritable, arrebatos de ira o actuar de forma agresiva.",
                "Correr demasiados riesgos o hacer cosas que podrían causarle daño.",
                "Estar «súper alerta», vigilante o en guardia.",
                "Sentirse nervioso(a) o sobresaltarse fácilmente.",
                "Tener dificultad para concentrarse.",
                "Dificultad para conciliar o mantener el sueño."
            ).mapIndexed { i, text -> TestQuestion(id = i + 1, text = text, options = LIKERT_0_4_PCL5) }
        ),

        // 4. ISI
        ValidatedScaleDefinition(
            acronym = "ISI",
            officialName = "Índice de Severidad del Insomnio (ISI)",
            authors = "Bastien, Vallières & Morin (2001)",
            referenceFrame = "DSM-5-TR (Trastorno de Insomnio · G47.00) · CIE-11 (7A00)",
            instruction = "Evalúe la severidad actual (últimas 2 semanas) de sus problemas de sueño:",
            maxPerItem = 4,
            questions = listOf(
                "Dificultad para conciliar el sueño (quedarse dormido).",
                "Dificultad para permanecer dormido(a) durante la noche.",
                "Problema de despertarse demasiado temprano por la mañana.",
                "Grado de insatisfacción con su patrón actual de sueño.",
                "¿En qué medida considera que su problema de sueño interfiere con su funcionamiento diario?",
                "¿En qué medida cree que los demás notan su problema de sueño en términos de deterioro de su calidad de vida?",
                "¿Cuán preocupado(a) o angustiado(a) está por su problema actual de sueño?"
            ).mapIndexed { i, text -> TestQuestion(id = i + 1, text = text, options = LIKERT_0_4_ISI) }
        ),

        // 5. AUDIT
        ValidatedScaleDefinition(
            acronym = "AUDIT",
            officialName = "Test de Identificación de Trastornos por Consumo de Alcohol (AUDIT · OMS)",
            authors = "Organización Mundial de la Salud (Babor et al.)",
            referenceFrame = "DSM-5-TR (Trastorno por Consumo de Alcohol) · CIE-11 (6C40)",
            instruction = "Responda con sinceridad considerando su consumo de bebidas alcohólicas durante el último año:",
            maxPerItem = 4,
            questions = listOf(
                TestQuestion(1, "¿Con qué frecuencia consume alguna bebida alcohólica?", listOf("0 · Nunca", "1 · Una o menos veces al mes", "2 · De 2 a 4 veces al mes", "3 · De 2 a 3 veces a la semana", "4 · 4 o más veces a la semana")),
                TestQuestion(2, "¿Cuántas consumiciones de bebidas alcohólicas suele realizar en un día de consumo normal?", listOf("0 · 1 o 2", "1 · 3 o 4", "2 · 5 o 6", "3 · 7 a 9", "4 · 10 o más")),
                TestQuestion(3, "¿Con qué frecuencia toma 6 o más bebidas alcohólicas en una sola ocasión?", listOf("0 · Nunca", "1 · Menos de una vez al mes", "2 · Mensualmente", "3 · Semanalmente", "4 · A diario o casi a diario")),
                TestQuestion(4, "¿Con qué frecuencia en el último año fue incapaz de parar de beber una vez había empezado?", listOf("0 · Nunca", "1 · Menos de una vez al mes", "2 · Mensualmente", "3 · Semanalmente", "4 · A diario o casi a diario")),
                TestQuestion(5, "¿Con qué frecuencia en el último año no pudo hacer lo que se esperaba de usted porque había bebido?", listOf("0 · Nunca", "1 · Menos de una vez al mes", "2 · Mensualmente", "3 · Semanalmente", "4 · A diario o casi a diario")),
                TestQuestion(6, "¿Con qué frecuencia en el último año ha necesitado beber en ayunas para recuperarse después de haber bebido mucho?", listOf("0 · Nunca", "1 · Menos de una vez al mes", "2 · Mensualmente", "3 · Semanalmente", "4 · A diario o casi a diario")),
                TestQuestion(7, "¿Con qué frecuencia en el último año ha tenido remordimientos o sentimientos de culpa después de haber bebido?", listOf("0 · Nunca", "1 · Menos de una vez al mes", "2 · Mensualmente", "3 · Semanalmente", "4 · A diario o casi a diario")),
                TestQuestion(8, "¿Con qué frecuencia en el último año no ha podido recordar lo que sucedió la noche anterior porque había estado bebiendo?", listOf("0 · Nunca", "1 · Menos de una vez al mes", "2 · Mensualmente", "3 · Semanalmente", "4 · A diario o casi a diario")),
                TestQuestion(9, "¿Usted o alguna otra persona han resultado heridos porque usted había bebido?", listOf("0 · No", "2 · Sí, pero no en el último año", "4 · Sí, en el último año")),
                TestQuestion(10, "¿Algún familiar, amigo, médico o profesional sanitario ha mostrado preocupación por su consumo de alcohol o le ha sugerido que deje de beber?", listOf("0 · No", "2 · Sí, pero no en el último año", "4 · Sí, en el último año"))
            )
        ),

        // 6. ASRS-v1.1 (Parte A — OMS)
        ValidatedScaleDefinition(
            acronym = "ASRS",
            officialName = "Escala de Autoinforme de TDAH en Adultos — Cribado v1.1 (OMS)",
            authors = "Kessler et al. / Organización Mundial de la Salud",
            referenceFrame = "DSM-5-TR (TDAH en Adultos · F90.x) · CIE-11 (6A05)",
            instruction = "Indique con qué frecuencia ha experimentado cada situación durante los últimos 6 meses:",
            maxPerItem = 4,
            questions = listOf(
                "¿Con qué frecuencia tiene dificultad para terminar los detalles finales de un proyecto una vez hechas las partes más difíciles?",
                "¿Con qué frecuencia tiene dificultad para poner las cosas en orden cuando debe realizar una tarea que requiere organización?",
                "¿Con qué frecuencia tiene problemas para recordar citas u obligaciones?",
                "Cuando tiene una tarea que requiere pensar mucho, ¿con qué frecuencia evita o retrasa empezarla?",
                "¿Con qué frecuencia mueve o retuerce las manos o los pies cuando tiene que permanecer sentado(a) durante mucho tiempo?",
                "¿Con qué frecuencia se siente excesivamente activo(a) y obligado(a) a hacer cosas, como si estuviera impulsado(a) por un motor?"
            ).mapIndexed { i, text -> TestQuestion(id = i + 1, text = text, options = LIKERT_0_4_ASRS) }
        ),

        // 7. C-SSRS Screener
        ValidatedScaleDefinition(
            acronym = "C-SSRS",
            officialName = "Escala de Severidad Suicida de Columbia — Cribado (C-SSRS Screener)",
            authors = "Posner et al. (Columbia Lighthouse Project)",
            referenceFrame = "Evaluación Estructurada de Riesgo Suicida · Protocolo de Seguridad Clínica",
            instruction = "Evalúe presencia de ideación o conducta en el último mes (ítems 1–5) y a lo largo de la vida / últimos 3 meses (ítem 6):",
            maxPerItem = 1,
            questions = listOf(
                "1. Deseo de estar muerto(a): ¿Ha deseado estar muerto(a) o poder dormirse y no despertar?",
                "2. Ideación suicida activa no específica: ¿Ha tenido realmente pensamientos de suicidarse?",
                "3. Ideación suicida activa con método (sin plan): ¿Ha estado pensando en cómo podría hacerlo?",
                "4. Ideación suicida activa con alguna intención de actuar (sin plan específico): ¿Ha tenido estos pensamientos y alguna intención de llevarlos a cabo?",
                "5. Ideación suicida activa con plan específico e intención: ¿Ha comenzado a elaborar o ha elaborado los detalles de cómo suicidarse y tiene intención de llevar a cabo ese plan?",
                "6. Conducta suicida (últimos 3 meses): ¿Ha hecho alguna vez algo, empezado a hacer algo o se ha preparado para hacer algo para terminar con su vida?"
            ).mapIndexed { i, text -> TestQuestion(id = i + 1, text = text, options = BINARY_NO_YES) }
        )
    ).associateBy { it.acronym.uppercase() }

    fun isValidated(acronym: String): Boolean = scalesByAcronym.containsKey(acronym.uppercase())

    fun getDefinition(acronym: String): ValidatedScaleDefinition? = scalesByAcronym[acronym.uppercase()]

    fun score(
        acronym: String,
        demographics: Demographics,
        answers: Map<String, Int>
    ): ScaleScoreReport? {
        val def = getDefinition(acronym) ?: return null
        return when (def.acronym) {
            "PHQ-9" -> scorePhq9(def, demographics, answers)
            "GAD-7" -> scoreGad7(def, demographics, answers)
            "PCL-5" -> scorePcl5(def, demographics, answers)
            "ISI" -> scoreIsi(def, demographics, answers)
            "AUDIT" -> scoreAudit(def, demographics, answers)
            "ASRS" -> scoreAsrs(def, demographics, answers)
            "C-SSRS" -> scoreCssrs(def, demographics, answers)
            else -> null
        }
    }

    private fun scorePhq9(def: ValidatedScaleDefinition, demo: Demographics, ans: Map<String, Int>): ScaleScoreReport {
        val total = (1..9).sumOf { ans[it.toString()] ?: 0 }
        val item9 = ans["9"] ?: 0
        val severity = when {
            total <= 4 -> "Sintomatología depresiva mínima"
            total <= 9 -> "Sintomatología depresiva leve"
            total <= 14 -> "Sintomatología depresiva moderada"
            total <= 19 -> "Sintomatología depresiva moderadamente severa"
            else -> "Sintomatología depresiva severa"
        }
        val significant = total >= 10
        val critical = item9 > 0

        val orientation = buildString {
            appendLine("${def.officialName}")
            appendLine("Autores: ${def.authors}")
            appendLine("Marco de referencia: ${def.referenceFrame}")
            appendLine()
            appendLine("RESULTADO PSICOMÉTRICO:")
            appendLine("• Paciente: ${demo.name} ${demo.surname} (${demo.id})")
            appendLine("• Puntuación directa: $total / 27")
            appendLine("• Clasificación normativa: $severity")
            appendLine("• Ítem 9 (Ideación autolesiva/suicida): $item9 / 3 ${if (critical) "— POSITIVO (requiere valoración inmediata)" else "— Negativo"}")
            appendLine()
            appendLine("INTERPRETACIÓN CLÍNICA:")
            appendLine(
                when {
                    total <= 4 -> "Puntaje por debajo del umbral de significación clínica. Monitoreo de rutina según contexto del motivo de consulta."
                    total <= 9 -> "Presencia de síntomas depresivos leves. Evaluar duración (>2 semanas), deterioro funcional y factores estresantes actuales."
                    total <= 14 -> "Se supera el punto de corte clínico (≥10). Sugiere episodio depresivo moderado; corroborar criterios A–E del DSM-5-TR y descartar causas médicas o duelo no complicado."
                    total <= 19 -> "Compromiso clínico moderadamente severo. Indicada psicoterapia estructurada y valoración de interconsulta psiquiátrica."
                    else -> "Severidad elevada con alto impacto funcional. Requiere intervención prioritaria multidisciplinaria y seguimiento estrecho."
                }
            )
        }

        val recommendations = buildString {
            appendLine("ORIENTACIONES CLÍNICAS BASADAS EN EVIDENCIA:")
            if (critical) {
                appendLine("1. PRIORIDAD INMEDIATA: Aplicar protocolo estructurado de riesgo suicida (C-SSRS) y elaborar Plan de Seguridad (Stanley-Brown) antes de finalizar la sesión.")
            }
            appendLine("• Confirmar criterios diagnósticos del Episodio Depresivo Mayor (DSM-5-TR) y descartar antecedentes de manía/hipomanía (trastorno bipolar).")
            appendLine("• Intervención sugerida: Activación Conductual (AC) y Terapia Cognitivo-Conductual (TCC) enfocada en tríada cognitiva y regulación de rutinas.")
            appendLine("• Reaplicar PHQ-9 cada 2–4 semanas para monitorear respuesta terapéutica (reducción ≥5 puntos indica respuesta clínicamente significativa).")
        }

        val warning = when {
            critical -> "ALERTA CRÍTICA DE SEGURIDAD (Ítem 9 PHQ-9 = $item9/3): Se reportan pensamientos de muerte o autolesión. Realizar evaluación inmediata de riesgo suicida (C-SSRS), activar red de apoyo y establecer Plan de Seguridad."
            total >= 15 -> "ALERTA CLÍNICA (PHQ-9 = $total/27): Severidad moderadamente severa a severa. Valorar coordinación con psiquiatría y seguimiento semanal."
            else -> null
        }

        return ScaleScoreReport(
            rawScore = total,
            maxScore = 27,
            percent = (total * 100) / 27,
            severityLabel = severity,
            isClinicallySignificant = significant || critical,
            hasCriticalRiskAlert = critical,
            analysis = AIClinicalAnalysis(orientation, recommendations, warning)
        )
    }

    private fun scoreGad7(def: ValidatedScaleDefinition, demo: Demographics, ans: Map<String, Int>): ScaleScoreReport {
        val total = (1..7).sumOf { ans[it.toString()] ?: 0 }
        val severity = when {
            total <= 4 -> "Ansiedad mínima"
            total <= 9 -> "Ansiedad leve"
            total <= 14 -> "Ansiedad moderada (umbral clínico ≥10)"
            else -> "Ansiedad severa"
        }
        val significant = total >= 10

        val orientation = buildString {
            appendLine(def.officialName)
            appendLine("Autores: ${def.authors}")
            appendLine("Marco de referencia: ${def.referenceFrame}")
            appendLine()
            appendLine("RESULTADO PSICOMÉTRICO:")
            appendLine("• Paciente: ${demo.name} ${demo.surname} (${demo.id})")
            appendLine("• Puntuación directa: $total / 21")
            appendLine("• Clasificación normativa: $severity")
            appendLine()
            appendLine("INTERPRETACIÓN CLÍNICA:")
            appendLine(
                if (significant) {
                    "Puntuación igual o superior al punto de corte clínico (≥10; sensibilidad 89%, especificidad 82% para TAG). Evaluar duración (≥6 meses según DSM-5-TR), incontrolabilidad de la preocupación y diagnóstico diferencial con trastorno de pánico, ansiedad social y TEPT."
                } else {
                    "Puntuación por debajo del punto de corte clínico principal (10). Explorar estresores situacionales y estrategias de afrontamiento actuales."
                }
            )
        }

        val recommendations = buildString {
            appendLine("ORIENTACIONES CLÍNICAS:")
            appendLine("• Psicoeducación sobre el ciclo de la preocupación y la intolerancia a la incertidumbre.")
            appendLine("• Intervención TCC de primera línea: reestructuración cognitiva, exposición a la preocupación y técnicas de relajación aplicada / respiración diafragmática.")
            appendLine("• Descartar comorbilidad depresiva (aplicar PHQ-9) y factores orgánicos (tiroides, cafeína, fármacos).")
        }

        val warning = if (total >= 15) {
            "ALERTA CLÍNICA (GAD-7 = $total/21): Ansiedad en rango severo. Evaluar deterioro laboral/social y necesidad de abordaje combinado."
        } else null

        return ScaleScoreReport(
            rawScore = total,
            maxScore = 21,
            percent = (total * 100) / 21,
            severityLabel = severity,
            isClinicallySignificant = significant,
            hasCriticalRiskAlert = false,
            analysis = AIClinicalAnalysis(orientation, recommendations, warning)
        )
    }

    private fun scorePcl5(def: ValidatedScaleDefinition, demo: Demographics, ans: Map<String, Int>): ScaleScoreReport {
        val total = (1..20).sumOf { ans[it.toString()] ?: 0 }
        val clusterB = (1..5).sumOf { ans[it.toString()] ?: 0 }
        val clusterC = (6..7).sumOf { ans[it.toString()] ?: 0 }
        val clusterD = (8..14).sumOf { ans[it.toString()] ?: 0 }
        val clusterE = (15..20).sumOf { ans[it.toString()] ?: 0 }

        val bMet = (1..5).count { (ans[it.toString()] ?: 0) >= 2 } >= 1
        val cMet = (6..7).count { (ans[it.toString()] ?: 0) >= 2 } >= 1
        val dMet = (8..14).count { (ans[it.toString()] ?: 0) >= 2 } >= 2
        val eMet = (15..20).count { (ans[it.toString()] ?: 0) >= 2 } >= 2
        val provisionalPtsd = total >= 31 && bMet && cMet && dMet && eMet

        val severity = when {
            provisionalPtsd -> "Cribado positivo provisional para TEPT (DSM-5-TR)"
            total >= 31 -> "Sintomatología postraumática elevada (≥31, sin perfil completo de 4 clústeres)"
            total >= 15 -> "Sintomatología postraumática subclínica / moderada"
            else -> "Sintomatología postraumática baja"
        }

        val orientation = buildString {
            appendLine(def.officialName)
            appendLine("Autores: ${def.authors}")
            appendLine("Marco de referencia: ${def.referenceFrame}")
            appendLine()
            appendLine("RESULTADO PSICOMÉTRICO:")
            appendLine("• Paciente: ${demo.name} ${demo.surname} (${demo.id})")
            appendLine("• Puntuación total: $total / 80 (punto de corte provisional: ≥31–33)")
            appendLine("• Clasificación: $severity")
            appendLine()
            appendLine("DESGLOSE POR CLÚSTERES DSM-5-TR:")
            appendLine("• Clúster B (Intrusión, ítems 1–5): $clusterB / 20 — ${if (bMet) "Criterio cumplido" else "No cumplido"}")
            appendLine("• Clúster C (Evitación, ítems 6–7): $clusterC / 8 — ${if (cMet) "Criterio cumplido" else "No cumplido"}")
            appendLine("• Clúster D (Cognición/Ánimo, ítems 8–14): $clusterD / 28 — ${if (dMet) "Criterio cumplido" else "No cumplido"}")
            appendLine("• Clúster E (Alerta/Reactividad, ítems 15–20): $clusterE / 24 — ${if (eMet) "Criterio cumplido" else "No cumplido"}")
        }

        val recommendations = buildString {
            appendLine("ORIENTACIONES CLÍNICAS:")
            appendLine("• Verificar Criterio A (exposición a evento traumático) y duración superior a 1 mes mediante entrevista estructurada (CAPS-5).")
            appendLine("• Terapias de primera línea basadas en evidencia: Terapia de Procesamiento Cognitivo (CPT), Exposición Prolongada (PE) o EMDR.")
            appendLine("• Priorizar estabilización emocional y evaluación de riesgo/disociación antes de iniciar procesamiento traumático.")
        }

        val warning = if (provisionalPtsd) {
            "ALERTA CLÍNICA (PCL-5 = $total/80): Cumple punto de corte y regla de 4 clústeres DSM-5-TR para diagnóstico provisional de TEPT. Confirmar mediante entrevista clínica."
        } else null

        return ScaleScoreReport(
            rawScore = total,
            maxScore = 80,
            percent = (total * 100) / 80,
            severityLabel = severity,
            isClinicallySignificant = total >= 31,
            hasCriticalRiskAlert = provisionalPtsd,
            analysis = AIClinicalAnalysis(orientation, recommendations, warning)
        )
    }

    private fun scoreIsi(def: ValidatedScaleDefinition, demo: Demographics, ans: Map<String, Int>): ScaleScoreReport {
        val total = (1..7).sumOf { ans[it.toString()] ?: 0 }
        val severity = when {
            total <= 7 -> "Sin insomnio clínicamente significativo"
            total <= 14 -> "Insomnio subclínico"
            total <= 21 -> "Insomnio clínico de severidad moderada"
            else -> "Insomnio clínico grave"
        }
        val orientation = buildString {
            appendLine(def.officialName)
            appendLine("Marco de referencia: ${def.referenceFrame}")
            appendLine()
            appendLine("• Paciente: ${demo.name} ${demo.surname} (${demo.id})")
            appendLine("• Puntuación directa: $total / 28")
            appendLine("• Clasificación normativa: $severity")
        }
        val recommendations = buildString {
            appendLine("ORIENTACIONES CLÍNICAS:")
            appendLine("• Primera línea recomendada: Terapia Cognitivo-Conductual para el Insomnio (TCC-I): control de estímulos, restricción del sueño e higiene circadiana.")
            appendLine("• Descartar apnea obstructiva del sueño, síndrome de piernas inquietas y trastornos afectivos comórbidos.")
        }
        val warning = if (total >= 22) "ALERTA CLÍNICA (ISI = $total/28): Insomnio clínico grave. Evaluar impacto cognitivo diurno y seguridad." else null
        return ScaleScoreReport(total, 28, (total * 100) / 28, severity, total >= 15, false, AIClinicalAnalysis(orientation, recommendations, warning))
    }

    private fun scoreAudit(def: ValidatedScaleDefinition, demo: Demographics, ans: Map<String, Int>): ScaleScoreReport {
        // Items 9 and 10 map option index 0->0, 1->2, 2->4
        val scores = (1..10).map { idx ->
            val raw = ans[idx.toString()] ?: 0
            if (idx == 9 || idx == 10) raw * 2 else raw
        }
        val total = scores.sum()
        val consumption = scores.subList(0, 3).sum()
        val dependence = scores.subList(3, 6).sum()
        val harmful = scores.subList(6, 10).sum()

        val zone = when {
            total <= 7 -> "Zona I · Bajo riesgo (0–7)"
            total <= 15 -> "Zona II · Consumo de riesgo (8–15)"
            total <= 19 -> "Zona III · Consumo perjudicial (16–19)"
            else -> "Zona IV · Probable dependencia al alcohol (20–40)"
        }
        val orientation = buildString {
            appendLine(def.officialName)
            appendLine("Marco de referencia: ${def.referenceFrame}")
            appendLine()
            appendLine("• Paciente: ${demo.name} ${demo.surname} (${demo.id})")
            appendLine("• Puntuación total OMS: $total / 40")
            appendLine("• Clasificación: $zone")
            appendLine("• Subescalas: Consumo de riesgo ($consumption/12) · Dependencia ($dependence/12) · Consumo perjudicial ($harmful/16)")
        }
        val recommendations = buildString {
            appendLine("INTERVENCIÓN ESCALONADA OMS:")
            appendLine(
                when {
                    total <= 7 -> "• Educación preventiva sobre consumo de bajo riesgo."
                    total <= 15 -> "• Consejo breve y Entrevista Motivacional enfocada en reducción de daños."
                    total <= 19 -> "• Intervención breve estructurada, seguimiento continuo y evaluación de comorbilidades."
                    else -> "• Derivación a evaluación diagnóstica especializada (riesgo de síndrome de abstinencia; valorar soporte médico)."
                }
            )
        }
        val warning = if (total >= 20) "ALERTA CLÍNICA OMS (AUDIT = $total/40): Zona IV (probable dependencia). Evaluar riesgo de abstinencia y derivar a atención especializada." else null
        return ScaleScoreReport(total, 40, (total * 100) / 40, zone, total >= 8, total >= 20, AIClinicalAnalysis(orientation, recommendations, warning))
    }

    private fun scoreAsrs(def: ValidatedScaleDefinition, demo: Demographics, ans: Map<String, Int>): ScaleScoreReport {
        val positiveCount = (1..6).count { idx ->
            val v = ans[idx.toString()] ?: 0
            if (idx <= 3) v >= 2 else v >= 3
        }
        val total = (1..6).sumOf { ans[it.toString()] ?: 0 }
        val isPositive = positiveCount >= 4
        val label = if (isPositive) {
            "Cribado POSITIVO ($positiveCount/6 ítems en zona sombreada OMS)"
        } else {
            "Cribado negativo ($positiveCount/6 ítems en zona sombreada OMS)"
        }
        val orientation = buildString {
            appendLine(def.officialName)
            appendLine("Marco de referencia: ${def.referenceFrame}")
            appendLine()
            appendLine("• Paciente: ${demo.name} ${demo.surname} (${demo.id})")
            appendLine("• Resultado OMS Parte A: $label")
            appendLine("• Puntuación directa referencial: $total / 24")
            appendLine()
            appendLine(
                if (isPositive) {
                    "Los síntomas reportados son altamente consistentes con TDAH en adultos. Se recomienda entrevista diagnóstica completa (DIVA-5 / criterios DSM-5-TR) verificando inicio antes de los 12 años y deterioro en ≥2 ámbitos."
                } else {
                    "No alcanza el umbral de cribado positivo (≥4 ítems). Valorar diagnósticos diferenciales (ansiedad, depresión, privación de sueño)."
                }
            )
        }
        val recommendations = "• Explorar historia evolutiva escolar/infantil, funcionamiento ejecutivo y comorbilidades afectivas.\n• Considerar entrenamiento en habilidades ejecutivas y TCC adaptada para TDAH adulto."
        val warning = if (isPositive) "CRIBADO POSITIVO ASRS-v1.1 ($positiveCount/6): Requiere entrevista diagnóstica estructurada para confirmar TDAH según DSM-5-TR." else null
        return ScaleScoreReport(total, 24, (positiveCount * 100) / 6, label, isPositive, false, AIClinicalAnalysis(orientation, recommendations, warning))
    }

    private fun scoreCssrs(def: ValidatedScaleDefinition, demo: Demographics, ans: Map<String, Int>): ScaleScoreReport {
        val q1 = (ans["1"] ?: 0) == 1
        val q2 = (ans["2"] ?: 0) == 1
        val q3 = (ans["3"] ?: 0) == 1
        val q4 = (ans["4"] ?: 0) == 1
        val q5 = (ans["5"] ?: 0) == 1
        val q6 = (ans["6"] ?: 0) == 1
        val total = listOf(q1, q2, q3, q4, q5, q6).count { it }

        val riskLevel = when {
            q4 || q5 || q6 -> "RIESGO ALTO — INTERVENCIÓN INMEDIATA"
            q3 -> "RIESGO MODERADO"
            q1 || q2 -> "RIESGO BAJO"
            else -> "SIN RIESGO REPORTADO EN CRIBADO"
        }
        val isHigh = q4 || q5 || q6
        val isModerateOrHigher = isHigh || q3

        val orientation = buildString {
            appendLine(def.officialName)
            appendLine("Marco de referencia: ${def.referenceFrame}")
            appendLine()
            appendLine("• Paciente: ${demo.name} ${demo.surname} (${demo.id})")
            appendLine("• Nivel de Riesgo: $riskLevel")
            appendLine("• Ítems afirmativos: $total / 6")
        }
        val recommendations = buildString {
            appendLine("PROTOCOLO DE ACTUACIÓN CLÍNICA:")
            when {
                isHigh -> {
                    appendLine("1. NO dejar solo(a) al paciente; activar protocolo de emergencia / derivación inmediata a urgencias psiquiátricas.")
                    appendLine("2. Restricción de acceso a medios letales y contacto con red de apoyo familiar/responsable.")
                    appendLine("3. Documentar evaluación completa de riesgo y Plan de Seguridad (Stanley-Brown).")
                }
                q3 -> {
                    appendLine("1. Realizar evaluación clínica comprehensiva de riesgo suicida y factores protectores.")
                    appendLine("2. Elaborar Plan de Seguridad (Stanley-Brown) y acordar seguimiento estrecho (<72h).")
                }
                q1 || q2 -> {
                    appendLine("1. Explorar factores precipitantes, desesperanza y red de apoyo.")
                    appendLine("2. Proporcionar líneas de crisis y monitorear en sesiones subsecuentes.")
                }
                else -> appendLine("• Sin indicadores agudos en cribado actual. Mantener evaluación clínica habitual.")
            }
        }
        val warning = when {
            isHigh -> "ALERTA CRÍTICA DE RIESGO SUICIDA ALTO (C-SSRS): Presencia de intención, plan o conducta suicida reciente. Se requiere intervención de crisis inmediata y resguardo del paciente."
            q3 -> "ALERTA DE RIESGO SUICIDA MODERADO (C-SSRS): Ideación con método. Elaborar Plan de Seguridad y establecer seguimiento estrecho."
            else -> null
        }
        return ScaleScoreReport(total, 6, (total * 100) / 6, riskLevel, isModerateOrHigher, isHigh, AIClinicalAnalysis(orientation, recommendations, warning))
    }
}
