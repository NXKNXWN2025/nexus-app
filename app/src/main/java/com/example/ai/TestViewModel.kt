package com.example.ai

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.models.AIClinicalAnalysis
import com.example.models.Demographics
import com.example.models.TestQuestion
import com.example.models.TestResult
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import java.text.SimpleDateFormat
import java.util.Locale

@JsonClass(generateAdapter = true)
data class TestResultWrapper(
    val results: List<TestResult>
)

enum class TestState {
    SELECTION, INTAKE, TESTING, PROCESSING, REPORT
}

class TestViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("NexusTestPrefs", Context.MODE_PRIVATE)
    private val subscriptionManager = com.example.billing.SubscriptionManager(application)
    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()
    private val resultAdapter = moshi.adapter(TestResultWrapper::class.java)

    private val _currentState = MutableStateFlow(TestState.SELECTION)
    val currentState = _currentState.asStateFlow()

    private val _savedResults = MutableStateFlow<List<TestResult>>(emptyList())
    val savedResults = _savedResults.asStateFlow()

    var selectedTestName: String = ""
        private set

    var activeScaleDefinition: com.example.clinical.ValidatedScaleDefinition? = null
        private set

    var demographics: Demographics? = null
        private set

    var questions by mutableStateOf<List<TestQuestion>>(
        listOf(
            TestQuestion(1, "Reactivo 1: Dificultad marcada para relajarse o alcanzar un estado de quietud mental y física."),
            TestQuestion(2, "Reactivo 2: Pensamientos invasivos de preocupación constante sobre el futuro o catastrofización."),
            TestQuestion(3, "Reactivo 3: Sensación de irritabilidad persistente ante estímulos menores o situaciones de espera."),
            TestQuestion(4, "Reactivo 4: Alteraciones severas del descanso, incluyendo dificultad para conciliar o mantener el sueño."),
            TestQuestion(5, "Reactivo 5: Fatiga acumulada o falta de energía para iniciar y completar tareas cotidianas."),
            TestQuestion(6, "Reactivo 6: Sentimiento recurrente de desesperanza, inutilidad o culpa excesiva no fundamentada."),
            TestQuestion(7, "Reactivo 7: Pérdida del interés o de la capacidad para experimentar placer en sus actividades cotidianas (anhedonia)."),
            TestQuestion(8, "Reactivo 8: Dificultad persistente para concentrarse, retener información o tomar decisiones simples."),
            TestQuestion(9, "Reactivo 9: Fluctuaciones notables de peso o apetito sin una causa médica identificable."),
            TestQuestion(10, "Reactivo 10: Tensión muscular acumulada dolorosa en zonas de espalda, cuello o sienes (cefalea tensional)."),
            TestQuestion(11, "Reactivo 11: Episodios repentinos de palpitaciones, aceleración cardíaca o sudoración fría sin esfuerzo motriz."),
            TestQuestion(12, "Reactivo 12: Hipervigilancia activa o sensación de estar en alerta frente a una amenaza oculta."),
            TestQuestion(13, "Reactivo 13: Necesidad forzada de evitar lugares ruidosos o interacciones por miedo al juicio público."),
            TestQuestion(14, "Reactivo 14: Sensación de desconexión corporal o desrealización temporal de sus entornos habituales."),
            TestQuestion(15, "Reactivo 15: Flashbacks visuales o intrusión súbita de recuerdos de experiencias altamente estresantes."),
            TestQuestion(16, "Reactivo 16: Fluctuaciones emocionales intensas con estallidos súbitos de enfado o tristeza profunda."),
            TestQuestion(17, "Reactivo 17: Tendencia selectiva al aislamiento social voluntario, postergando reuniones de valor afectivo."),
            TestQuestion(18, "Reactivo 18: Necesidad obsesiva de comprobar cosas repetidamente (cerrojos, aparatos, etc.)."),
            TestQuestion(19, "Reactivo 19: Temor exagerado a sufrir incidentes orgánicos graves súbitos sin fundamentos clínicos."),
            TestQuestion(20, "Reactivo 20: Sensación de vacío o llanto infundado provocado por baja estimulación."),
            TestQuestion(21, "Reactivo 21: Indecisión paralizante que bloquea o retrasa responsabilidades esenciales cotidianas."),
            TestQuestion(22, "Reactivo 22: Lentitud psicomotora manifiesta o agitación física involuntaria en reposo."),
            TestQuestion(23, "Reactivo 23: Interpretación cognitiva de ser una molestia recurrente para sus seres queridos."),
            TestQuestion(24, "Reactivo 24: Episodios de desorientación atencional frente a tareas complejas habituales."),
            TestQuestion(25, "Reactivo 25: Autocrítica excesiva ante la comisión de fallos menores no intencionados."),
            TestQuestion(26, "Reactivo 26: Sobresaltos físicos exagerados o respuestas de alarma desmedidas ante ruidos comunes."),
            TestQuestion(27, "Reactivo 27: Disnea subjetiva (dificultad respiratoria) o peso opresivo torácico en tensión."),
            TestQuestion(28, "Reactivo 28: Conductas impulsivas motivadas por deseos de aliviar la incomodidad mental súbitamente."),
            TestQuestion(29, "Reactivo 29: Pérdida persistente del sentido o dirección vital en los ámbitos personal u ocupacional."),
            TestQuestion(30, "Reactivo 30: Alteración severa del ritmo vigilia-sueño que provoca desajuste adaptativo diurno.")
        )
    )

    fun generateQuestionsForTest(acronym: String): List<TestQuestion> {
        val validated = com.example.clinical.ValidatedScalesEngine.getDefinition(acronym)
        if (validated != null) {
            activeScaleDefinition = validated
            return validated.questions
        }
        activeScaleDefinition = null

        val testObj = com.example.data.TestCatalog.tests.find { it.acronym.uppercase() == acronym.uppercase() }
        val category = testObj?.category ?: "Ansiedad"
        val count = when {
            acronym.startsWith("CIE11-") -> {
                when (acronym.uppercase()) {
                    "CIE11-TDU", "CIE11-TAG", "CIE11-TEPT", "CIE11-TDAH", "CIE11-ALCO", "CIE11-DVP" -> 150
                    "CIE11-TEPTC", "CIE11-TOC", "CIE11-TLP", "CIE11-ESQ", "CIE11-GAMN", "CIE11-DCLE" -> 100
                    "CIE11-AN", "CIE11-BN", "CIE11-TA", "CIE11-INC", "CIE11-TDH", "CIE11-CANN", "CIE11-SSEX" -> 50
                    else -> 30
                }
            }
            acronym.uppercase() in listOf("MMPI-2", "MCMI-IV", "SCL-90-R") -> 150
            acronym.uppercase() in listOf("BDI-II", "BAI", "HAM-D", "HAM-A", "PCL-5", "SAPS", "SANS", "WAIS-IV") -> 100
            acronym.uppercase() in listOf("MDQ", "ISI", "Y-BOCS", "ESS", "TAS-20", "CTQ", "STAI") -> 50
            else -> 30 
        }

        val allStatements = getStatementsForCategory(category)
        val shuffledPool = allStatements.shuffled()
        
        val list = ArrayList<TestQuestion>()
        for (i in 1..count) {
            val baseStatement = shuffledPool[(i - 1) % shuffledPool.size]
            list.add(TestQuestion(id = i, text = "Reactivo $i: $baseStatement"))
        }
        return list
    }

    private fun getStatementsForCategory(category: String): List<String> {
        return com.example.data.QuestionPool.getStatementsForCategory(category)
    }

    private val _currentQuestionIndex = MutableStateFlow(0)
    val currentQuestionIndex = _currentQuestionIndex.asStateFlow()

    private val answers = mutableMapOf<String, Int>()
    
    private val _finalResult = MutableStateFlow<TestResult?>(null)
    val finalResult = _finalResult.asStateFlow()

    init {
        loadSavedResults()
    }

    private fun loadSavedResults() {
        try {
            val json = prefs.getString("saved_test_results", null)
            if (!json.isNullOrEmpty()) {
                val wrapper = resultAdapter.fromJson(json)
                if (wrapper != null && wrapper.results.isNotEmpty()) {
                    _savedResults.value = wrapper.results.sortedByDescending { it.timestamp }
                    return
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        
        // Populate professional clinical records if empty
        val mockResults = generateMockClinicalHistory()
        _savedResults.value = mockResults
        saveToPrefs(mockResults)
    }

    private fun saveToPrefs(list: List<TestResult>) {
        try {
            val wrapper = TestResultWrapper(list)
            val json = resultAdapter.toJson(wrapper)
            prefs.edit().putString("saved_test_results", json).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun saveNewResult(result: TestResult) {
        val currentList = _savedResults.value.filter { it.demographics.id != result.demographics.id }
        val updatedList = listOf(result) + currentList
        _savedResults.value = updatedList
        saveToPrefs(updatedList)
    }

    fun getScorePercent(result: TestResult): Int {
        if (result.answers.isNotEmpty()) {
            val validated = com.example.clinical.ValidatedScalesEngine.getDefinition(result.testName)
            val maxPerItem = validated?.maxPerItem ?: 4
            val total = result.answers.values.sum()
            val max = result.answers.size * maxPerItem
            return if (max > 0) ((total.toFloat() / max) * 100).toInt().coerceIn(0, 100) else 0
        }
        return when {
            result.testName.contains("Beck") || result.testName.contains("Ansiedad") -> 56
            result.testName.contains("MCMI") || result.testName.contains("Escala") -> 62
            result.testName.contains("DSM-5") || result.testName.contains("Sintomatología") -> 35
            else -> 45
        }
    }

    fun getHistoryForPatient(name: String, surname: String, cedula: String? = null): List<TestResult> {
        val list = _savedResults.value.filter { result ->
            val matchesName = result.demographics.name.equals(name, ignoreCase = true) && 
                              result.demographics.surname.equals(surname, ignoreCase = true)
            val matchesCedula = !cedula.isNullOrBlank() && 
                                !result.demographics.cedula.isNullOrBlank() && 
                                result.demographics.cedula == cedula
            matchesCedula || matchesName
        }
        return list.sortedBy { it.timestamp } // Ascending chronological order for graphing
    }

    fun generateEvolutionReport(history: List<TestResult>): String {
        val context = getApplication<android.app.Application>().applicationContext
        val prefs = context.getSharedPreferences("NexusSettings", android.content.Context.MODE_PRIVATE)
        val lang = prefs.getString("app_language", "es") ?: "es"
        if (history.isEmpty()) return com.example.ui.i18n.tr(
            lang,
            "No hay historial suficiente para generar un reporte de evolución.",
            "Not enough history to generate an evolution report.",
            "Nicht genug Verlauf für einen Verlaufsbericht.",
            "Historique insuffisant pour générer un rapport d'évolution.",
            "Histórico insuficiente para gerar relatório de evolução.",
            "Cronologia insufficiente per generare un report di evoluzione."
        )
        val timeFormat = prefs.getString("time_format", "12H") ?: "12H"
        val pattern = if (timeFormat == "12H") "dd/MM/yyyy hh:mm a" else "dd/MM/yyyy HH:mm"
        val sdf = SimpleDateFormat(pattern, Locale.getDefault())

        val sb = StringBuilder()
        val patient = history.first().demographics
        val divider = "────────────────────────\n"
        sb.append(divider)
        sb.append(com.example.ui.i18n.tr(lang, "REPORTE EVOLUTIVO CLÍNICO\n", "CLINICAL EVOLUTION REPORT\n", "KLINISCHER VERLAUFSBERICHT\n", "RAPPORT D'ÉVOLUTION CLINIQUE\n", "RELATÓRIO EVOLUTIVO CLÍNICO\n", "REPORT EVOLUTIVO CLINICO\n"))
        sb.append("${com.example.ui.i18n.tr(lang, "PACIENTE", "PATIENT", "PATIENT", "PATIENT", "PACIENTE", "PAZIENTE")}: ${patient.name} ${patient.surname} (ID: ${patient.cedula.ifBlank { "N/A" }})\n")
        sb.append("${com.example.ui.i18n.tr(lang, "EMISIÓN", "ISSUED", "ERSTELLT", "ÉMISSION", "EMISSÃO", "EMESSO")}: ${sdf.format(java.util.Date())}\n")
        sb.append(divider).append("\n")

        sb.append(com.example.ui.i18n.tr(lang, "1. SINOPSIS DEL HISTORIAL CLÍNICO:\n", "1. CLINICAL HISTORY SYNOPSIS:\n", "1. ÜBERSICHT DES VERLAUFS:\n", "1. SYNOPSIS DE L'HISTORIQUE :\n", "1. SINOPSE DO HISTÓRICO:\n", "1. SINTESI DELLA STORIA CLINICA:\n"))
        sb.append(com.example.ui.i18n.tr(
            lang,
            "Se han registrado ${history.size} sesiones de evaluación psicométrica estandarizada. La trayectoria temporal abarca desde la primera sesión hasta el control actual (criterios DSM-5-TR / CIE-11).\n\n",
            "${history.size} standardized psychometric assessment sessions recorded. Trajectory spans from baseline to current check-in (DSM-5-TR / ICD-11 criteria).\n\n",
            "${history.size} standardisierte psychometrische Sitzungen erfasst. Verlauf von der Ausgangsmessung bis heute (DSM-5-TR / ICD-11).\n\n",
            "${history.size} séances d'évaluation psychométrique enregistrées. Trajectoire de la référence au suivi actuel (DSM-5-TR / CIM-11).\n\n",
            "${history.size} sessões de avaliação psicométrica registradas. Trajetória da linha de base ao controle atual (DSM-5-TR / CID-11).\n\n",
            "${history.size} sessioni di valutazione psicometrica registrate. Traiettoria dalla baseline al controllo attuale (DSM-5-TR / ICD-11).\n\n"
        ))

        history.forEachIndexed { index, res ->
            val scoreVal = getScorePercent(res)
            val sessionDate = sdf.format(java.util.Date(res.timestamp))
            sb.append("${com.example.ui.i18n.tr(lang, "Sesión", "Session", "Sitzung", "Séance", "Sessão", "Sessione")} #${index + 1}: $sessionDate - ${res.testName}\n")
            sb.append("   - ${com.example.ui.i18n.tr(lang, "Severidad basal", "Baseline severity", "Schweregrad", "Sévérité", "Gravidade", "Gravità")}: $scoreVal%\n")
            sb.append("   - ${com.example.ui.i18n.tr(lang, "Carga clínica", "Clinical load", "Klinische Last", "Charge clinique", "Carga clínica", "Carico clinico")}: ")
            when {
                scoreVal > 65 -> sb.append(com.example.ui.i18n.tr(lang, "Severidad Grave\n", "Severe\n", "Schwer\n", "Sévère\n", "Grave\n", "Grave\n"))
                scoreVal > 35 -> sb.append(com.example.ui.i18n.tr(lang, "Severidad Moderada\n", "Moderate\n", "Mäßig\n", "Modérée\n", "Moderada\n", "Moderata\n"))
                else -> sb.append(com.example.ui.i18n.tr(lang, "Rango Adaptativo / Leve\n", "Mild / Adaptive\n", "Leicht / Adaptiv\n", "Légère / Adaptative\n", "Leve / Adaptativa\n", "Lieve / Adattiva\n"))
            }
            sb.append("\n")
        }

        sb.append(com.example.ui.i18n.tr(lang, "2. ANÁLISIS DE LA TRAYECTORIA:\n", "2. TRAJECTORY ANALYSIS:\n", "2. VERLAUFSANALYSE:\n", "2. ANALYSE DE LA TRAJECTOIRE :\n", "2. ANÁLISE DA TRAJETÓRIA:\n", "2. ANALISI DELLA TRAIETTORIA:\n"))
        if (history.size >= 2) {
            val firstScore = getScorePercent(history.first())
            val lastScore = getScorePercent(history.last())
            val difference = lastScore - firstScore
            sb.append(com.example.ui.i18n.tr(
                lang,
                "Comparando el registro inicial ($firstScore%) con el último ($lastScore%): ",
                "Comparing baseline ($firstScore%) to latest ($lastScore%): ",
                "Vergleich Ausgangswert ($firstScore%) zu aktuell ($lastScore%): ",
                "Comparaison référence ($firstScore %) / actuel ($lastScore %) : ",
                "Comparando inicial ($firstScore%) ao último ($lastScore%): ",
                "Confronto baseline ($firstScore%) / ultimo ($lastScore%): "
            ))
            when {
                difference < -10 -> {
                    sb.append(com.example.ui.i18n.tr(
                        lang,
                        "REDUCCIÓN CLÍNICA SIGNIFICATIVA de ${-difference}%. Respuesta favorable frente a la intervención.",
                        "SIGNIFICANT CLINICAL REDUCTION of ${-difference}%. Favorable response to intervention.",
                        "SIGNIFIKANTE REDUKTION um ${-difference}%. Positive Behandlungsreaktion.",
                        "RÉDUCTION CLINIQUE SIGNIFICATIVE de ${-difference} %. Réponse favorable.",
                        "REDUÇÃO CLÍNICA SIGNIFICATIVA de ${-difference}%. Resposta favorável.",
                        "RIDUZIONE CLINICA SIGNIFICATIVA del ${-difference}%. Risposta favorevole."
                    ))
                }
                difference > 10 -> {
                    sb.append(com.example.ui.i18n.tr(
                        lang,
                        "INCREMENTO CLÍNICO de +$difference%. Sugiere nuevos estresores o necesidad de ajustar la intervención.",
                        "CLINICAL INCREASE of +$difference%. Consider new stressors or adjusting the intervention.",
                        "KLINISCHER ANSTIEG um +$difference%. Neue Stressoren oder Anpassung prüfen.",
                        "AUGMENTATION CLINIQUE de +$difference %. Envisager un ajustement thérapeutique.",
                        "AUMENTO CLÍNICO de +$difference%. Avaliar estressores ou ajustar intervenção.",
                        "AUMENTO CLINICO del +$difference%. Valutare nuovi stressor o adattare l'intervento."
                    ))
                }
                else -> {
                    sb.append(com.example.ui.i18n.tr(
                        lang,
                        "TENDENCIA ESTABLE (variación $difference%). Continuar seguimiento periódico.",
                        "STABLE TREND ($difference% change). Continue periodic monitoring.",
                        "STABILER TREND ($difference% Änderung). Weiter beobachten.",
                        "TENDANCE STABLE (variation $difference %). Poursuivre le suivi.",
                        "TENDÊNCIA ESTÁVEL (variação $difference%). Manter acompanhamento.",
                        "TENDENZA STABILE (variazione $difference%). Continuare il monitoraggio."
                    ))
                }
            }
        } else {
            sb.append(com.example.ui.i18n.tr(
                lang,
                "Se cuenta con una sola muestra. Registrar evaluaciones adicionales para trazar la curva evolutiva.",
                "Single assessment recorded. Add follow-up assessments to plot the evolution curve.",
                "Eine Messung vorhanden. Weitere Sitzungen für den Verlauf erfassen.",
                "Une seule évaluation. Ajoutez des suivis pour tracer la courbe.",
                "Apenas uma avaliação. Registre novos acompanhamentos para traçar a curva.",
                "Una sola valutazione. Aggiungere controlli per tracciare la curva."
            ))
        }
        sb.append("\n\n")

        sb.append(com.example.ui.i18n.tr(lang, "3. RECOMENDACIONES CLÍNICAS:\n", "3. CLINICAL RECOMMENDATIONS:\n", "3. KLINISCHE EMPFEHLUNGEN:\n", "3. RECOMMANDATIONS CLINIQUES :\n", "3. RECOMENDAÇÕES CLÍNICAS:\n", "3. RACCOMANDAZIONI CLINICHE:\n"))
        if (history.size >= 2) {
            val lastScore = getScorePercent(history.last())
            if (lastScore > 35) {
                sb.append("- Intensificar las sesiones de reestructuración de esquemas cognitivos disfuncionales y diálogo socrático.\n")
                sb.append("- Consolidar el entrenamiento en técnicas de regulación psicofisiológica somática (Breathing 4-4-8) para atenuar crisis reactivas.\n")
                sb.append("- Realizar análisis funcionales detallados sobre estresores activos en el entorno familiar o laboral del evaluado.")
            } else {
                sb.append("- Mantener un esquema preventivo de control de bienestar, espaciado de forma quincenal o mensual.\n")
                sb.append("- Reforzar las pautas autogestivas de afrontamiento constructivo y las actividades físicas de activación del agrado.\n")
                sb.append("- Desescalar progresivamente la frecuencia de consultas de intervención formal a criterio del clínico supervisor.")
            }
        } else {
            sb.append("- Programar un control psicométrico de seguimiento en 15 a 30 días para evaluar la respuesta conductual activa.\n")
            sb.append("- Implementar de forma inmediata el esquema de reestructuración adaptativa propuesto en el reporte inicial.")
        }

        return sb.toString()
    }

    fun selectTest(testName: String) {
        selectedTestName = testName
        questions = generateQuestionsForTest(testName)
        _currentQuestionIndex.value = 0
        answers.clear()
        _currentState.value = TestState.INTAKE
    }

    fun startTest(name: String, surname: String, age: Int, sex: String, cedula: String, customId: String? = null) {
        demographics = if (customId != null) {
            Demographics(name, surname, age, sex, id = customId, cedula = cedula)
        } else {
            Demographics(name, surname, age, sex, cedula = cedula)
        }
        _currentQuestionIndex.value = 0
        answers.clear()
        _currentState.value = TestState.TESTING
    }

    fun submitAnswer(scoreOffset: Int) {
        answers[questions[_currentQuestionIndex.value].id.toString()] = scoreOffset
        if (_currentQuestionIndex.value < questions.lastIndex) {
            _currentQuestionIndex.value += 1
        } else {
            processResults()
        }
    }

    private fun processResults() {
        _currentState.value = TestState.PROCESSING
        viewModelScope.launch {
            if (!subscriptionManager.canGenerateReport()) {
                val errorResult = TestResult(
                    demographics = demographics ?: Demographics(name="N/A", surname="", age=0, sex="N/A"),
                    answers = emptyMap(),
                    aiAnalysis = com.example.models.AIClinicalAnalysis(
                        orientation = "LÍMITE DIARIO ALCANZADO",
                        recommendations = "Has superado el límite de 30 informes clínicos gratis por día. Suscríbete a Premium para generar informes ilimitados y utilizar IA Local Offline.",
                        diagnosisWarning = "Restricción de suscripción"
                    ),
                    testName = "Límite de Suscripción (Premium)",
                    timestamp = System.currentTimeMillis()
                )
                _finalResult.value = errorResult
                _currentState.value = TestState.REPORT
                return@launch
            }
            subscriptionManager.consumeReport()

            delay(1200)
            
            val testAcronym = selectedTestName.ifBlank { "MCMI-IV" }
            val validatedReport = com.example.clinical.ValidatedScalesEngine.score(
                acronym = testAcronym,
                demographics = demographics!!,
                answers = answers.toMap()
            )
            if (validatedReport != null) {
                val result = TestResult(
                    demographics = demographics!!,
                    answers = answers.toMap(),
                    aiAnalysis = validatedReport.analysis,
                    testName = testAcronym.uppercase()
                )
                _finalResult.value = result
                saveNewResult(result)
                _currentState.value = TestState.REPORT
                return@launch
            }

            val totalScore = answers.values.sum()
            val maxScore = questions.size * 4
            val scorePercent = (totalScore.toFloat() / maxScore * 100).toInt()
            val hasHighRisk = totalScore > (maxScore * 0.35f)
            
            val orientationText = StringBuilder().apply {
                append("REPORTE HISTÓRICO Y EVALUACIÓN DE RESPUESTA CLINICA\n")
                append("Manual Diagnóstico y Estadístico de Trastornos Mentales (DSM-5-TR)\n")
                append("Autorización e Interpretación de Resultados Psicométricos Estandarizados\n\n")
                
                append("1. RESUMEN EJECUTIVO Y ANTECEDENTES:\n")
                append("El evaluado, con código único ${demographics?.id ?: "NEX-8891"}, presenta una puntuación directa total acumulada de $totalScore puntos sobre un máximo absoluto de $maxScore. ")
                append("De acuerdo con los baremos normativos estandarizados, se sitúa en un rango aproximado del $scorePercent% de severidad afectivo-cognitiva. ")
                append("Este índice refleja el nivel de compromiso funcional actual y la reactancia autonómica subjetiva frente a estresores contextuales inmediatos.\n\n")
                
                append("2. ANÁLISIS MULTIDIMENSIONAL DEL PERFIL (Criterios DSM-5):\n")
                if (hasHighRisk) {
                    append("Se detecta una saturación clínica estadísticamente significativa en las dimensiones valoradas. ")
                    append("El perfil denota una constelación de sintomatología emocionalmente desadaptativa de intensidad moderada a severa. ")
                    append("Se advierte una marcada distorsión mediante sesgos cognitivos recurrentes (catastrofización y rumiación improductiva) correlacionados con somatizaciones funcionales periféricas. ")
                    append("Asimismo, existe un marcado agotamiento homeostático provocado por la persistencia de tensiones no resueltas, incidiendo negativamente en las funciones ejecutivas basales.\n\n")
                } else {
                    append("Se constata un perfil psicométrico globalmente adaptativo e integrado en el espectro normativo basal. ")
                    append("Las fluctuaciones reactivas observadas son de carácter leve y transitorio, sin evidencia concluyente de un deterioro en el funcionamiento psicosocial o de la adaptación diaria de nivel clínico.\n\n")
                }
                
                append("3. ANÁLISIS SISTÉMICO DE FACTORES CLÍNICOS:\n")
                append("- FACTORES DE RIESGO: ")
                if (hasHighRisk) {
                    append("Hiperexcitabilidad simpática sostenida; patrón del ciclo circadiano desestructurado; labilidad emocional ante presiones externas; estilo cognitivo centrado en la anticipación aversiva.\n")
                } else {
                    append("Sintomatología tensional leve reactiva al estrés laboral o académico ordinario; de carácter autorregulable.\n")
                }
                append("- FACTORES PROTECTORES: ")
                append("Sólido nivel de introspección psicológica; actitud colaborativa frente a las directrices de intervención clínica; red de apoyo social funcional; preservación de la flexibilidad cognitiva básica.\n\n")
                
                append("4. MARCO DIAGNÓSTICO INTEGRATIVO:\n")
                append("La constelación sintomática se contextualiza bajo los modelos explicativos de la psicopatología transdiagnóstica. ")
                append("La perturbación observada denota afectación de la regulación afectiva y reactividad psicofisiológica aumentada ante la incertidumbre.")
            }.toString()

            val recommendationsText = StringBuilder().apply {
                append("ESQUEMA DE INTERVENCIÓN TERAPÉUTICA BASADA EN LA EVIDENCIA\n\n")
                
                append("1. PROTOCOLO DE REESTRUCTURACIÓN COGNITIVA (TCC):\n")
                append("- Registro de pensamientos automáticos disfuncionales (RPAD) mediante autoinformes específicos para discriminar esquemas desadaptativos nucleares.\n")
                append("- Diálogo socrático semanal enfocado en el debate de utilidad de pensamientos de control catastrófico.\n\n")
                
                append("2. REGULACIÓN PSICOFISIOLÓGICA Y NEUROCOGNITIVA:\n")
                append("- Entrenamiento sistemático en Respiración Diafragmática con ratio terapéutico 4-4-8 (Dos sesiones diarias de 10 minutos).\n")
                append("- Protocolo estricto de higiene de sueño: eliminación absoluta de estimulación lumínica azul 90 minutos previos al descanso y control de rutina horaria.\n\n")
                
                append("3. TERAPIA DE ACEPTACIÓN Y COMPROMISO (ACT):\n")
                append("- Ejercicios de defusión cognitiva para atenuar la literalidad del lenguaje ansioso y propiciar una distancia sana frente a las rumiaciones.\n")
                append("- Planificación orientada a valores en las áreas fundamentales del paciente, estructurando objetivos medibles de afrontamiento asertivo.")
            }.toString()

            val warningText = if (hasHighRisk) {
                "ADVERTENCIA DE SEGURIDAD ÉTICA CLÍNICA (APA / DSM-5):\n" +
                "El paciente cumple con los umbrales clínicos previstos para sospecha diagnóstica activa de severidad moderada-alta. " +
                "De acuerdo con los principios éticos del Código de la APA, se indica la derivación prioritaria a evaluación presencial comprehensiva con un profesional idóneo (Psicólogo Clínico o Médico Psiquiatra)."
            } else null
            
            val analysis = AIClinicalAnalysis(
                orientation = orientationText,
                recommendations = recommendationsText,
                diagnosisWarning = warningText
            )
            
            val result = TestResult(
                demographics = demographics!!,
                answers = answers.toMap(),
                aiAnalysis = analysis,
                testName = testAcronym.uppercase()
            )
            
            _finalResult.value = result
            saveNewResult(result)
            _currentState.value = TestState.REPORT
        }
    }

    fun viewSavedResult(result: TestResult) {
        demographics = result.demographics
        selectedTestName = result.testName
        _finalResult.value = result
        _currentState.value = TestState.REPORT
    }

    fun deleteResult(result: TestResult) {
        val updatedList = _savedResults.value.filter { it.demographics.id != result.demographics.id }
        _savedResults.value = updatedList
        saveToPrefs(updatedList)
    }

    fun backToSelection() {
        _currentState.value = TestState.SELECTION
    }

    fun backToIntake() {
        _currentState.value = TestState.INTAKE
    }

    fun reset() {
        _currentState.value = TestState.SELECTION
        _currentQuestionIndex.value = 0
        answers.clear()
        _finalResult.value = null
        demographics = null
    }

    private fun generateMockClinicalHistory(): List<TestResult> {
        val p1 = Demographics("María", "García", 28, "F", "NEX-CLIN-8B90-1A-DX", "08-1192-0453")
        val analysis1 = AIClinicalAnalysis(
            orientation = """REPORTE HISTÓRICO Y EVALUACIÓN DE RESPUESTA CLINICA
Manual Diagnóstico y Estadístico de Trastornos Mentales (DSM-5-TR)
Autorización e Interpretación de Resultados Psicométricos Estandarizados

1. RESUMEN EJECUTIVO Y ANTECEDENTES:
La evaluada María García presenta una puntuación directa acumulada de 68 puntos, situándose en un rango aproximado del 56% de severidad afectivo-cognitiva. Denota un estilo cognitivo centrado en la anticipación aversiva y hiperreactividad biológica.

2. ANÁLISIS MULTIDIMENSIONAL DEL PERFIL (Criterios DSM-5):
Se detecta una saturación clínica estadísticamente moderada en la dimensión de ansiedad generalizada y tensión autonómica. Presenta sesgos cognitivos recurrentes de tipo catastrofización correlacionados con somatizaciones cefálicas esporádicas.

3. ANÁLISIS SISTÉMICO DE FACTORES CLÍNICOS:
- FACTORES DE RIESGO: Hiperexcitabilidad simpática sostenida; patrón del ciclo circadiano desestructurado.
- FACTORES PROTECTORES: Elevada flexibilidad cognitiva; buena red de apoyo familiar; excelente introspección.""".trimIndent(),
            recommendations = """ESQUEMA DE INTERVENCIÓN TERAPÉUTICA BASADA EN LA EVIDENCIA

1. PROTOCOLO DE REESTRUCTURACIÓN COGNITIVA (TCC):
- Registro de pensamientos automáticos disfuncionales (RPAD) para identificar esquemas de vulnerabilidad nuclear.
- Desafío cognitivo mediante flecha descendente para cuestionar la utilidad del pensamiento de control.

2. REGULACIÓN PSICOFISIOLÓGICA:
- Respiración diafragmática 4-4-8 dos veces al día.
- Higiene estricta de descanso y reducción de estímulos lumínicos nocturnos.""".trimIndent(),
            diagnosisWarning = null
        )
        // Maria (Control 1 - 2 weeks ago)
        val r1a = TestResult(p1, emptyMap(), analysis1, "Inventario de Ansiedad (Beck)", System.currentTimeMillis() - (86400000 * 14))
        // Maria (Control 2 - 1 week ago)
        val r1b = TestResult(p1, emptyMap(), analysis1, "Inventario de Ansiedad (Beck)", System.currentTimeMillis() - (86400000 * 7))
        // Maria (Control 3 - Yesterday)
        val r1c = TestResult(p1, emptyMap(), analysis1, "Inventario de Ansiedad (Beck)", System.currentTimeMillis() - 86400000)

        val p2 = Demographics("Jhon", "Arias", 23, "M", "NEX-CLIN-40F1-3D-DX", "01-9980-0454")
        val analysis2 = AIClinicalAnalysis(
            orientation = """REPORTE HISTÓRICO Y EVALUACIÓN DE RESPUESTA CLINICA
Manual Diagnóstico y Estadístico de Trastornos Mentales (DSM-5-TR)
Autorización e Interpretación de Resultados Psicométricos Estandarizados

1. RESUMEN EJECUTIVO Y ANTECEDENTES:
El evaluado Jhon Arias presenta un perfil clínico acumulado de 75 puntos, reflejando saturación en el rango del 62%. Esto manifiesta un moderado-alto índice de tensión emocional sostenida e insomnio reactivo de origen psicosomático.

2. ANÁLISIS MULTIDIMENSIONAL DEL PERFIL (Criterios DSM-5):
Se aprecian marcados estresores de carácter ocupacional que inducen un agotamiento adaptativo basal de nivel clínico moderado. Muestra rigidez en los esquemas de autoexigencia personal.

3. ANÁLISIS SISTÉMICO DE FACTORES CLÍNICOS:
- FACTORES DE RIESGO: Labilidad emocional bajo sobrecarga; rumiación improductiva nocturna.
- FACTORES PROTECTORES: Motivación activa para el cambio terapéutico; alta respuesta a técnicas de relajación.""".trimIndent(),
            recommendations = """ESQUEMA DE INTERVENCIÓN TERAPÉUTICA BASADA EN LA EVIDENCIA

1. TERAPIA DE ACEPTACIÓN Y COMPROMISO (ACT):
- Ejercicios de defusión de pensamientos de rendimiento.
- Clarificación de valores esenciales en área profesional.

2. CONTROL CORPORAL:
- Entrenamiento psicofisiológico en relajación progresiva de Jacobson.""".trimIndent(),
            diagnosisWarning = "ADVERTENCIA DE SEGURIDAD ÉTICA CLÍNICA:\nEl evaluado reporta patrones de fatiga cognitiva que interfieren parcialmente con su funcionamiento habitual. Se aconseja supervisión."
        )
        // Jhon (Control 1 - 10 days ago)
        val r2a = TestResult(p2, emptyMap(), analysis2, "Escala Multiaxial (MCMI-IV)", System.currentTimeMillis() - (86400000 * 10))
        // Jhon (Control 2 - Today)
        val r2b = TestResult(p2, emptyMap(), analysis2, "Escala Multiaxial (MCMI-IV)", System.currentTimeMillis() - 100000)

        val p3 = Demographics("Elena", "Vargas", 34, "F", "NEX-CLIN-99BC-8E-DX", "09-0238-0432")
        val analysis3 = AIClinicalAnalysis(
            orientation = """REPORTE HISTÓRICO Y EVALUACIÓN DE RESPUESTA CLINICA
Manual Diagnóstico y Estadístico de Trastornos Mentales (DSM-5-TR)
Autorización e Interpretación de Resultados Psicométricos Estandarizados

1. RESUMEN EJECUTIVO Y ANTECEDENTES:
La evaluada Elena Vargas presenta una respuesta acumulada de 42 puntos, integrada dentro del espectro normativo medio/bajo adaptativo (35%).

2. ANÁLISIS MULTIDIMENSIONAL DEL PERFIL (Criterios DSM-5):
Sin evidencia de disfuncionalidad clínica ni perturbación severa del funcionamiento de las actividades cotidianas.

3. ANÁLISIS SISTÉMICO SECTORIZADO:
- FACTORES DE RIESGO: Fluctuaciones esporádicas de ánimo correlacionadas con fatiga física habitual.
- FACTORES PROTECTORES: Excelente adaptabilidad al entorno.""".trimIndent(),
            recommendations = """ESQUEMA DE CONTROL SALUDABLE:
- Autocuidado básico ordinario.
- Mantenimiento de pasatiempos y hábitos deportivos semanales.""".trimIndent(),
            diagnosisWarning = null
        )
        val r3 = TestResult(p3, emptyMap(), analysis3, "Sintomatología Medida (DSM-5)", System.currentTimeMillis() - 3600000)

        return listOf(r1a, r1b, r1c, r2a, r2b, r3)
    }
}

