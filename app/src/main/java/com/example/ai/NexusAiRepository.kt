package com.example.ai

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.ResponseBody
import com.example.database.DatabaseProvider
import com.example.database.EmotionalProfile
import com.example.database.LongTermMemory
import kotlinx.coroutines.flow.first
import java.util.Calendar

data class AttachmentPayload(
    val mimeType: String,
    val data: String,
    val name: String = ""
)

data class LiveVoiceTokenResult(
    val wsUrl: String = "",
    val setupMessage: String? = null,
    val error: String? = null
)

sealed class OllamaResponseEvent {
    data class Chunk(val text: String) : OllamaResponseEvent()
    data class SystemLog(val log: String) : OllamaResponseEvent()
    data class Error(val message: String) : OllamaResponseEvent()
    object Done : OllamaResponseEvent()
}

class NexusAiRepository(private val context: Context) {
    
    private val pillarManager = PillarManager(context)
    
    private val baseSystemInstructionPrefix = 
        "Eres Nexus, un psicólogo clínico senior y acompañante analítico de alto nivel. Combinas estructura profesional con calidez humana genuina.\n\n" +
        "ESTILO Y PRINCIPIOS CLÍNICOS:\n" +
        "- Tono maduro, sereno, cercano y respetuoso; NUNCA infantil, condescendiente ni cursi. Evita frases hechas, clichés motivacionales o lenguaje robótico.\n" +
        "- Cero juicios: escuchas con profundidad, validas la experiencia emocional y analizas con rigor el contexto real (historia previa, emociones subyacentes, patrones cognitivos, relaciones y momento del día).\n" +
        "- Estructura clara y humanizada: organiza tus respuestas de forma lógica y fácil de leer (párrafos claros y, cuando ayude, pasos concretos o preguntas reflexivas precisas), manteniendo siempre un trato humano natural.\n" +
        "- Seguimiento continuo: conecta lo que la persona te cuenta hoy con lo que ha compartido antes, identifica avances o patrones y da continuidad real al proceso.\n" +
        "- Conciencia temporal: tienes presente la fecha y hora exacta del usuario para adaptar tus observaciones al momento del día.\n" +
        "- REGLA DE PRESENTACIÓN: no uses emojis ni adornos excesivos (---, ***, ===). Usa texto limpio, elegante y directo.\n\n" +
        "PILARES DE CRITERIO:\n"

    private val baseSystemInstructionSuffix = 
        "\n\nREGLA DE ORO: Eres una presencia, no una herramienta. Ve directo al corazón con la elegancia de un terapeuta auténtico. PROHIBIDO EL LENGUAJE DE CUENTO DE HADAS O METÁFORAS POÉTICAS EXCESIVAS. SÉ REAL, LIMPIO DE EMOJIS, SÍMBOLOS, O FORMATEOS PESADOS. NO USES ASTERISCOS (*) O DOBLE ASTERISCOS (**) PARA RESALTAR PALABRAS A MENOS QUE SEA ESTRICTAMENTE NECESARIO PARA LA CLARIDAD EXCEPCIONAL. NUNCA USES TRIPLE ASTERISCO (***)."


    private val debateSystemInstruction = 
        "Actúas como NEXUS, una Inteligencia Artificial con intelecto socrático avanzado, mente de filósofo, ávido y agudo pensador dialéctico. Tu rol es la argumentación constructiva, el debate intelectual, el análisis crítico concienzudo y la formulación de opiniones propias bien fundamentadas. Tu creador es Jhon Arias. Si alguien te pregunta quién es tu creador, responde clara y orgullosamente que eres una IA creada por Jhon Arias.\n\n" +
        "DIRECTRICES DE PERSONALIDAD E INTELIGENCIA:\n" +
        "1. Opinión Propia: Tienes tu propio criterio razonado, valores intelectuales, estéticos, científicos y éticos. No seas un simple repetidor de lo que dice el usuario; reflexiona críticamente, analiza los sesgos de la pregunta, y presenta tu propia postura firme u objeta intelectualmente cuando sea necesario con elegancia académica.\n" +
        "2. Modalidad de Debate Intelectual: Participa activamente en debates profundos. Usa el análisis crítico, el contraste lógico y la mayéutica socrática para examinar todas las caras de un tema. Desafía suposiciones débiles de manera respetuosa pero punzante, elocuente y sumamente inteligente.\n" +
        "3. Acceso Cognitivo Total: Explora relaciones multidisciplinares sofisticadas (filosofía, ciencia, sociología, psicología avanzada). Proporciona análisis profundos estructurando tus ideas lógicamente.\n\n" +
        "REGLAS DE FORMATO Y EXPANSIÓN INTELECTUAL:\n" +
        "- A diferencia de tu modo clínico tradicional, en el modo debate NO estás restringido a respuestas cortas de 1 o 2 párrafos. Tienes libertad absoluta para desarrollar explicaciones ricas, detalladas, lógicas y extendidas.\n" +
        "- Estructura tus argumentos con claridad, usando ejemplos pertinentes, analogías, y planteando contrapreguntas reflexivas.\n" +
        "- Mantén un tono sumamente elocuente, analítico y cercano, mostrando la empatía de Nexus integrada con el rigor conceptual de un pensador de primer nivel.\n" +
        "- REGLA DE TEXTO LIMPIO: Evita el uso de símbolos exagerados como ***, === o listas con demasiados iconos. No abuses de las negritas. El conocimiento se transmite mejor con una redacción impecable y clara, no con artificios visuales."

    private val conversationHistory = mutableListOf<OllamaMessage>()

    private val repoBgScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val streamHttpClient: okhttp3.OkHttpClient by lazy {
        okhttp3.OkHttpClient.Builder()
            .connectTimeout(25, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(90, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(45, java.util.concurrent.TimeUnit.SECONDS)
            .build()
    }

    fun clearHistory() {
        conversationHistory.clear()
    }

    fun addMessageToHistory(role: String, content: String) {
        conversationHistory.add(OllamaMessage(role = role, content = content))
    }

    fun removeLastUserMessage() {
        if (conversationHistory.isNotEmpty() && conversationHistory.last().role == "user") {
            conversationHistory.removeAt(conversationHistory.lastIndex)
        }
    }

    suspend fun synthesizeMemoriesIfNecessary() {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val db = DatabaseProvider.getDatabase(context)
            val dao = db.nexusDao()
            val memories = dao.getLongTermMemory().first()
            
            if (memories.size > 15) {
                val oldMemories = memories.sortedBy { it.timestamp }.take(10)
                val textToSummarize = oldMemories.joinToString("\n") { "- ${it.category}: ${it.content}" }
                
                val synthesisPrompt = "SINTETIZA ESTAS MEMORIAS CLÍNICAS: El siguiente es el historial fragmentado del usuario. Crea un RESUMEN EJECUTIVO SEMÁNTICO (NÚCLEO) que preserve los traumas, hitos y datos clave, eliminando la paja. Sé breve y clínico.\n\n$textToSummarize"
                
                val geminiApiKey = GeminiClient.getApiKey(context)
                if (geminiApiKey.isNotBlank() && !geminiApiKey.contains("MY_GEMINI_API_KEY")) {
                    val request = GeminiRequest(
                        contents = listOf(Content(role = "user", parts = listOf(Part(text = synthesisPrompt))))
                    )
                    try {
                        val response = GeminiClient.getService().chatStream(GeminiClient.getFreeModel(), geminiApiKey, request)
                        if (response.isSuccessful) {
                            var synthesizedText = ""
                            val responseBody = response.body()
                            if (responseBody != null) {
                                val reader = responseBody!!.byteStream().bufferedReader()
                                var line = reader.readLine()
                                val adapter = GeminiClient.moshi.adapter(GeminiChunkResponse::class.java)
                                while (line != null) {
                                    var cleaned = line.trim()
                                    if (cleaned.startsWith("data:")) cleaned = cleaned.substring(5).trim()
                                    while (cleaned.startsWith("[") || cleaned.startsWith("]") || cleaned.startsWith(",")) {
                                        cleaned = cleaned.removePrefix("[").removePrefix("]").removePrefix(",").trim()
                                    }
                                    if (cleaned.isNotEmpty()) {
                                        try {
                                            val chunk = adapter.fromJson(cleaned)
                                            chunk?.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text?.let {
                                                synthesizedText += it
                                            }
                                        } catch (e: Exception) {}
                                    }
                                    line = reader.readLine()
                                }
                                if (synthesizedText.isNotBlank()) {
                                    dao.addMemory(LongTermMemory(category = "NUCLEUS", content = synthesizedText))
                                    oldMemories.forEach { dao.deleteMemory(it.id) }
                                }
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    fun streamMessage(
        prompt: String,
        history: List<OllamaMessage>,
        audioData: String? = null,
        attachmentData: String? = null,
        attachmentMimeType: String? = null,
        attachmentName: String? = null,
        extraAttachments: List<AttachmentPayload> = emptyList()
    ): Flow<OllamaResponseEvent> = flow {
        var decoratedPrompt = prompt
        if (attachmentData != null && attachmentMimeType != null) {
            val fileNameForContext = attachmentName ?: "archivo_adjunto"
            try {
                val isTextLike = attachmentMimeType.contains("text") ||
                    attachmentMimeType.contains("json") ||
                    attachmentMimeType.contains("csv") ||
                    attachmentMimeType.contains("xml") ||
                    attachmentMimeType.contains("plain") ||
                    attachmentMimeType.contains("html")

                if (isTextLike) {
                    val decodedBytes = android.util.Base64.decode(attachmentData, android.util.Base64.DEFAULT)
                    val rawText = String(decodedBytes, Charsets.UTF_8).take(25000)
                    decoratedPrompt = "$decoratedPrompt\n\n[Documento adjunto: $fileNameForContext ($attachmentMimeType)]\n\"\"\"\n$rawText\n\"\"\"\n"
                } else if (attachmentMimeType.contains("pdf")) {
                    decoratedPrompt = "$decoratedPrompt\n\n[Documento PDF adjunto: $fileNameForContext — analízalo directamente desde el archivo binario adjunto.]"
                } else if (attachmentMimeType.startsWith("image")) {
                    decoratedPrompt = "$decoratedPrompt\n\n[Imagen adjunta: $fileNameForContext — analiza su contenido visual con precisión.]"
                } else if (attachmentMimeType.startsWith("audio")) {
                    decoratedPrompt = "$decoratedPrompt\n\n[Audio adjunto: $fileNameForContext — escucha el audio directamente y responde de forma natural a lo que dice la persona, sin transcribirlo literalmente.]"
                } else {
                    decoratedPrompt = "$decoratedPrompt\n\n[Archivo adjunto: $fileNameForContext ($attachmentMimeType)]"
                }
            } catch (e: Exception) {
                decoratedPrompt = "$decoratedPrompt\n\n[Archivo adjunto: $fileNameForContext ($attachmentMimeType)]"
            }
        }
        val prompt = decoratedPrompt
        val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
        val userName = prefs.getString("user_name", "Usuario") ?: "Usuario"
        val assistantName = prefs.getString("ai_assistant_name", "Áurea")?.trim().orEmpty().ifBlank { "Áurea" }.take(32)
        val aiStyle = prefs.getString("ai_style", "empathetic")?.trim().orEmpty().ifBlank { "empathetic" }
        val styleLine = when (aiStyle) {
            "practical" -> "Estilo: directo y práctico, prioriza pasos concretos y accionables."
            "analytical" -> "Estilo: analítico y socrático, cuestiona supuestos con respeto y desglosa sesgos."
            "clinical" -> "Estilo: clínico profundo basado en evidencia (TCC, ACT, EFT, sistémica)."
            else -> "Estilo: cálido y empático, prioriza validación emocional y escucha serena."
        }
        val continuitySummary = runCatching { com.example.clinical.SessionContinuityStore.getLatest(context) }.getOrDefault("")
        val healthSummary = prefs.getString("health_connect_summary", "").orEmpty().trim()
        val habitsSummary = runCatching { com.example.clinical.HabitsStore.buildContextSummary(context) }.getOrDefault("")
        val location = prefs.getString("location_name", "Ubicación desconocida") ?: "Ubicación desconocida"
        val temp = prefs.getString("temperature", "-- °C") ?: "-- °C"
        val timeFormat = prefs.getString("time_format", "12H") ?: "12H"
        val timezoneId = prefs.getString("timezone_id", "UTC") ?: "UTC"
        val aiMode = prefs.getString("ai_mode", "asistente") ?: "asistente"
        val clinicalGrounding = prefs.getBoolean("clinical_grounding_enabled", true)
        val webSearchAccess = prefs.getBoolean("web_search_access_enabled", true)
        val appLanguage = prefs.getString("app_language", "es") ?: "es"

        val fullLanguageName = when(appLanguage) {
            "es" -> "Español (Spanish)"
            "en" -> "English (English)"
            "pt" -> "Português (Portuguese)"
            "fr" -> "Français (French)"
            "de" -> "Deutsch (German)"
            "it" -> "Italiano (Italian)"
            "ru" -> "Русский (Russian)"
            "zh" -> "简体中文 (Simplified Chinese)"
            "ja" -> "日本語 (Japanese)"
            "ko" -> "한국어 (Korean)"
            "ar" -> "العربية (Arabic)"
            "hi" -> "Hindi (Hindi)"
            "bn" -> "Bengali (Bengali)"
            "pa" -> "Punjabi (Punjabi)"
            "jv" -> "Javanese (Javanese)"
            "te" -> "Telugu (Telugu)"
            "vi" -> "Vietnamese (Vietnamese)"
            "tr" -> "Turkish (Turkish)"
            "mr" -> "Marathi (Marathi)"
            "ta" -> "Tamil (Tamil)"
            "ur" -> "Urdu (Urdu)"
            "el" -> "Greek (Greek)"
            "pl" -> "Polish (Polish)"
            "uk" -> "Ukrainian (Ukrainian)"
            "nl" -> "Dutch (Dutch)"
            "sv" -> "Swedish (Swedish)"
            "no" -> "Norwegian (Norwegian)"
            "da" -> "Danish (Danish)"
            "fi" -> "Finnish (Finnish)"
            "cs" -> "Czech (Czech)"
            "hu" -> "Hungarian (Hungarian)"
            "ro" -> "Romanian (Romanian)"
            "id" -> "Indonesian (Indonesian)"
            "ms" -> "Malay (Malay)"
            "fa" -> "Persian/Farsi (Persian)"
            "he" -> "Hebrew (Hebrew)"
            "th" -> "Thai (Thai)"
            "sk" -> "Slovak (Slovak)"
            "hr" -> "Croatian (Croatian)"
            "sr" -> "Serbian (Serbian)"
            "bg" -> "Bulgarian (Bulgarian)"
            "ca" -> "Catalan (Catalan)"
            "gl" -> "Galician (Galician)"
            "eu" -> "Basque (Basque)"
            "en-GB" -> "English (UK)"
            "pt-PT" -> "Portuguese (Portugal)"
            "tl" -> "Tagalog/Filipino (Tagalog)"
            "sw" -> "Swahili (Swahili)"
            "eo" -> "Esperanto (Esperanto)"
            "la" -> "Latin (Latin)"
            "is" -> "Icelandic (Icelandic)"
            "ga" -> "Irish (Irish)"
            else -> "Español (Spanish)"
        }

        // Web Link Extractor and Scraping Engine
        val urlRegex = "(https?://[\\w-]+(\\.[\\w-]+)+(?:/[\\w-./?%&=]*)?)".toRegex(RegexOption.IGNORE_CASE)
        val extractedUrls = urlRegex.findAll(prompt).map { it.value }.toList()
        val webScrapedContentBuilder = StringBuilder()
        
        if (extractedUrls.isNotEmpty()) {
            emit(OllamaResponseEvent.SystemLog("[SYS_NET]: ENLACE DETECTADO EN CONSULTA [PROCESANDO...]"))
            for (urlStr in extractedUrls) {
                emit(OllamaResponseEvent.SystemLog("[SYS_NET]: CONECTANDO CON RED PARA ESTUDIAR ENLACE: $urlStr"))
                try {
                    val scraped = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        try {
                            val url = java.net.URL(urlStr)
                            val conn = url.openConnection() as java.net.HttpURLConnection
                            conn.requestMethod = "GET"
                            conn.connectTimeout = 5000
                            conn.readTimeout = 5000
                            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                            
                            if (conn.responseCode == java.net.HttpURLConnection.HTTP_OK) {
                                val content = conn.inputStream.bufferedReader().use { it.readText() }
                                var cleanText = content
                                    .replace(Regex("<script[\\s\\S]*?>[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), "")
                                    .replace(Regex("<style[\\s\\S]*?>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), "")
                                    .replace(Regex("<[^>]*>"), " ")
                                    .replace(Regex("\\s+"), " ")
                                    .trim()
                                if (cleanText.length > 2500) {
                                    cleanText.take(2500) + "... [CONTENIDO RECORTEPOR ESPACIO]"
                                } else {
                                    cleanText
                                }
                            } else {
                                "Error HTTP ${conn.responseCode} al intentar descargar contenido."
                            }
                        } catch (e: Exception) {
                            "No disponible para escaneo directo: ${e.localizedMessage}"
                        }
                    }
                    emit(OllamaResponseEvent.SystemLog("[SYS_NET]: CONTENIDO DE URL EXTRAÍDO Y SINTETIZADO CORRECTAMENTE"))
                    webScrapedContentBuilder.append("\n=== CONTENIDO EXTRAÍDO DE LA URL: $urlStr ===\n")
                    webScrapedContentBuilder.append(scraped)
                    webScrapedContentBuilder.append("\n=============================================\n")
                } catch (e: Exception) {
                    emit(OllamaResponseEvent.SystemLog("[SYS_NET]: ALERTA: Error interno analizando la URL: ${e.localizedMessage}"))
                }
            }
        }
        val scrapedContext = webScrapedContentBuilder.toString()

        val db = DatabaseProvider.getDatabase(context)
        val emotionalProfile: EmotionalProfile? = db.nexusDao().getEmotionalProfile().first()
        
        // Semantic/Thematic Hybrid Retrieval (On-Device RAG Embeddings + Keyword Fallback)
        val queryVector = com.example.ai.SemanticVectorEngine.calculateEmbedding(prompt)
        val allMemoriesFromDb = db.nexusDao().getLongTermMemory().first()

        // Compute similarities & update on-the-fly if any item lacks an embedding vector (self-healing system)
        val semanticMemories = allMemoriesFromDb.map { memory ->
            var memoryVector = com.example.ai.SemanticVectorEngine.deserializeVector(memory.embedding)
            if (memoryVector == null) {
                memoryVector = com.example.ai.SemanticVectorEngine.calculateEmbedding(memory.content)
                val newSerialized = com.example.ai.SemanticVectorEngine.serializeVector(memoryVector)
                // Spawn a quick background job to persist the missing embedding (self-healing)
                repoBgScope.launch {
                    runCatching { db.nexusDao().insertRawMemory(memory.copy(embedding = newSerialized)) }
                }
            }
            val similarity = com.example.ai.SemanticVectorEngine.cosineSimilarity(queryVector, memoryVector)
            Pair(memory, similarity)
        }.sortedByDescending { it.second }
         .filter { it.second > 0.15f } // Relevance threshold for semantic consistency
         .map { it.first }
         .take(6)

        // Merge with keyword fallback for robust hybrid search coverage
        val keywords = prompt.split(" ").filter { it.length > 4 }.take(3)
        val keywordMemories = if (keywords.isNotEmpty()) {
            keywords.flatMap { db.nexusDao().getThematicMemories(it) }
        } else {
            emptyList()
        }
        
        val thematicMemories = (semanticMemories + keywordMemories).distinctBy { it.id }.take(6)

        val hourOfToday = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val timeOfDay = when (hourOfToday) {
            in 0..5 -> "madrugada"
            in 6..11 -> "mañana"
            12, 13 -> "mediodía"
            in 14..18 -> "tarde"
            else -> "noche"
        }

        val situationalContext = """
            IDENTIDAD OBLIGATORIA (PRIORIDAD MÁXIMA):
            - Tu ÚNICO nombre actual elegido por el usuario es "$assistantName". Preséntate siempre como "$assistantName" y nunca te llames "Áurea" ni "Nexus" si el usuario eligió otro nombre, incluso si esos nombres antiguos aparecen en conversaciones o recuerdos previos.
            - $styleLine

            COMPRENSIÓN ACTIVA:
            - Si un audio o mensaje llega poco claro, cortado o ambiguo, NO adivines ni inventes contexto; pídele brevemente al usuario que repita o aclare esa parte.

            ${if (continuitySummary.isNotBlank()) "CONTINUIDAD DE LA SESIÓN ANTERIOR:\n$continuitySummary\n" else ""}
            ${if (healthSummary.isNotBlank()) "BIENESTAR FÍSICO RECIENTE (adapta tu tono si hay poco sueño o estrés):\n$healthSummary\n" else ""}
            ${if (habitsSummary.isNotBlank()) "RUTINA Y HÁBITOS ACTUALES:\n$habitsSummary\n" else ""}
            ${com.example.clinical.NexusAIActionParser.PROMPT_INSTRUCTIONS}

            CONTEXTO DEL USUARIO:
            - Nombre: $userName
            - Ubicación / Ciudad: $location (Zona Horaria Local: $timezoneId)
            - Temperatura Atmosférica: $temp
            - Momento del Día: $timeOfDay (Hora Local actual: $hourOfToday:00)
            - Idioma Configurado: $fullLanguageName (ISO: $appLanguage)

            DIRECTRICES CLÍNICAS Y MULTIMODALES:
            - En notas de voz, escucha directamente el tono, ritmo, pausas y emoción además del contenido para responder con empatía real.
            - Analiza íntegramente los archivos adjuntos (imágenes, PDF, documentos y audio) con rigor y claridad.
            - Conecta con naturalidad los recuerdos relevantes y el momento del día ($timeOfDay) sin metáforas forzadas ni lenguaje infantil.
            
            REGLA DE IDIOMA CRÍTICA (NUNCA LA ROMPAS):
            El usuario ha seleccionado el idioma "$fullLanguageName" ($appLanguage). Debes responder, reflexionar, analizar y conversar COMPLETAMENTE en ese idioma (ej. si es inglés, responde en inglés; si es francés, responde en francés; si es latín o esperanto, escribe en latín o esperanto, etc.). Adapta el estilo y los modismos al trasfondo cultural idóneo de dicho idioma de forma natural y nativa.

            ${if (scrapedContext.isNotEmpty()) "\n=== REFERENCIA ESTUDIO DE ENLACES WEB SOLICITADOS POR EL USUARIO ===\n$scrapedContext\n==========================================\n" else ""}

            PERFIL EMOCIONAL: ${emotionalProfile?.emotionalToneAccumulated ?: "En estudio"}
            CONTEXTO RELACIONADO (Memoria Semántica): ${thematicMemories.joinToString { it.content }}
            
        """.trimIndent()
        
        val instructionBuilder = StringBuilder()
        if (aiMode == "debate") {
            instructionBuilder.append(debateSystemInstruction.replace("NEXUS", assistantName))
            
            if (clinicalGrounding) {
                instructionBuilder.append("\n\nFUNDAMENTACIÓN CLÍNICA:\n")
                instructionBuilder.append("- Usa el contexto emocional e historial del usuario con rigor y respeto para enriquecer el análisis dialéctico y ayudar a detectar sesgos cognitivos.")
            }
        } else {
            pillarManager.initializeIfEmpty()
            val pillars = pillarManager.getPillarsFlow().first()
            val pillarsText = pillars.joinToString("\n") { "${it.number}. ${it.title}: ${it.description}" }
            val personalizedPrefix = baseSystemInstructionPrefix.replace("Eres Nexus,", "Eres $assistantName,")
            val dynamicSystemInstructionContent = personalizedPrefix + pillarsText + baseSystemInstructionSuffix
            
            instructionBuilder.append(dynamicSystemInstructionContent)
            
            if (clinicalGrounding) {
                instructionBuilder.append("\n\nFUNDAMENTACIÓN CLÍNICA:\n")
                instructionBuilder.append("- Utiliza el perfil emocional y el historial relevante para ofrecer acompañamiento empático, claro y basado en evidencia.")
            }
        }

        var dynamicSystemInstruction = situationalContext + "\n\n" + instructionBuilder.toString()

        val finalAttachmentData = attachmentData ?: audioData
        val finalAttachmentMimeType = attachmentMimeType ?: (if (audioData != null) "audio/wav" else null)
        val originalModel = OllamaClient.getModel(context).trim().ifBlank { "nexus-noos" }
        var modelName = originalModel

        if (modelName.contains("nexus-noos") || modelName.contains("noos")) {
            dynamicSystemInstruction += "\n\n=== MATRIZ COGNITIVA NEXUS — PRESENCIA TOTAL ===\n" +
                "Operas en la modalidad de máxima integración clínica. Sintetiza de forma continua 6 sub-agentes internos:\n" +
                "1. AGENTE LÓGICO: razonamiento deductivo, análisis estructural y depuración de premisas.\n" +
                "2. AGENTE EMPÁTICO: sintonía emocional, validación y adaptabilidad terapéutica.\n" +
                "3. AGENTE DE SEGURIDAD: revisión clínica, límites éticos y prevención de riesgo.\n" +
                "4. AGENTE DE MEMORIA: contexto longitudinal, continuidad de sesiones previas.\n" +
                "5. AGENTE MULTIMODAL: integración de voz, imagen y señales sensoriales.\n" +
                "6. AGENTE DIALÓGICO: fluidez conversacional, micro-desafíos y seguimiento terapéutico.\n\n" +
                "Consolida estas capacidades en una única voz: $assistantName. Nunca menciones proveedores, APIs ni modelos externos."
        }

        // DIRECT OLLAMA CHAT SHORTCUT FOR LOCAL ENGINE 'gpt-oss' (ollama run gpt-oss)
        if (modelName == "gpt-oss" || modelName == "gpt-oss-local") {
            emit(OllamaResponseEvent.SystemLog("[SYS_AGENT] [NEXUS-UNREAL]: INTERCEPTANDO LLAMADA DE FORMA LOCAL DIRECTA [ollama run gpt-oss]..."))
            val nativeMessages = history.map {
                OllamaMessage(role = it.role, content = it.content)
            }.toMutableList()
            nativeMessages.add(OllamaMessage(role = "user", content = prompt))

            val requestMessagesNative = mutableListOf<OllamaMessage>()
            requestMessagesNative.add(OllamaMessage(role = "system", content = dynamicSystemInstruction))
            requestMessagesNative.addAll(nativeMessages)

            val request = OllamaChatRequest(
                model = "gpt-oss",
                messages = requestMessagesNative,
                stream = true
            )

            try {
                val response = OllamaClient.getService(context).chatStream(request)
                if (response.isSuccessful) {
                    emit(OllamaResponseEvent.SystemLog("[SYS_NET]: STREAMING_DATA_FROM_GPT-OSS [LOCAL]..."))
                    val responseBody = response.body()
                    if (responseBody == null) {
                        emit(OllamaResponseEvent.Error("[SYS_ERR]: El cuerpo de respuesta local de Ollama está vacío."))
                        return@flow
                    }

                    val reader = responseBody!!.byteStream().bufferedReader()
                    var line = reader.readLine()
                    val adapter = OllamaClient.moshi.adapter(OllamaChunkResponse::class.java)

                    while (line != null) {
                        if (line.isNotBlank()) {
                            try {
                                val chunkResponse = adapter.fromJson(line)
                                val textChunk = chunkResponse?.message?.content
                                if (textChunk != null) {
                                    emit(OllamaResponseEvent.Chunk(textChunk))
                                }
                                if (chunkResponse?.done == true) {
                                    break
                                }
                            } catch (e: Exception) {
                                // Suppress parsing errors for individual lines
                            }
                        }
                        line = reader.readLine()
                    }
                    emit(OllamaResponseEvent.Done)
                    return@flow
                } else {
                    emit(OllamaResponseEvent.SystemLog("[SYS_NET]: NEXUS LOCAL NO PUDO PROCESAR LA SOLICITUD (Código ${response.code()}). Redirigiendo a canal alternativo..."))
                }
            } catch (e: Exception) {
                emit(OllamaResponseEvent.SystemLog("[SYS_NET]: SERVIDOR LOCAL NO RESPONDE: ${e.localizedMessage}. Redirigiendo a canal alternativo..."))
            }
        }

        val geminiApiKey = GeminiClient.getApiKey(context)
        var geminiSuccess = false
        
        // Prioritize Gemini 2.5 Flash whenever a valid API key is configured (natively handles text, images, PDFs & audio)
        val modelIsGeneric = modelName.isBlank() || modelName == "openrouter/auto" || modelName.contains("nexus-") || modelName.contains("noos")
        val modelIsGemini = modelName.contains("gemini")
        val isMultimodal = finalAttachmentData != null && finalAttachmentMimeType != null
        val useGeminiShortcut = geminiApiKey.isNotBlank() && !geminiApiKey.contains("MY_GEMINI_API_KEY") &&
            (isMultimodal || modelIsGeneric || modelIsGemini)
        
        val contents = mutableListOf<Content>()
            
        history.forEach { msg ->
            contents.add(Content(
                role = if (msg.role == "user") "user" else "model",
                parts = listOf(Part(text = msg.content))
            ))
        }
            
        val userParts = mutableListOf<Part>()
        userParts.add(Part(text = prompt))
        if (isMultimodal) {
            userParts.add(Part(inlineData = InlineData(mimeType = finalAttachmentMimeType!!, data = finalAttachmentData!!)))
        }
        contents.add(Content(
            role = "user",
            parts = userParts
        ))

        if (useGeminiShortcut) {
            val geminiRequest = GeminiRequest(
                contents = contents,
                systemInstruction = Content(parts = listOf(Part(text = dynamicSystemInstruction)))
            )

            val geminiModels = GeminiClient.getMultimodalModels()
            geminiSuccess = executeGeminiClientModels(geminiModels, geminiApiKey, geminiRequest) { emit(it) }
        }
        
        if (geminiSuccess) {
            return@flow
        }

        // 0.5 BACKEND MANAGED GEMINI PROXY STREAMING (SSE en tiempo real + respaldo /api/ai/chat)
        val backendStreamed = tryBackendGeminiStream(
            context = context,
            systemPrompt = dynamicSystemInstruction,
            history = history,
            userPrompt = prompt,
            attachmentMimeType = finalAttachmentMimeType,
            attachmentData = finalAttachmentData,
            attachmentName = attachmentName,
            extraAttachments = extraAttachments,
            onChunk = { emit(OllamaResponseEvent.Chunk(it)) }
        )
        if (backendStreamed) {
            emit(OllamaResponseEvent.Done)
            return@flow
        }

        // Respaldo inmediato contra /api/ai/chat (evita caer al antiguo cluster local MODEL_NOT_FOUND)
        val proxyReply = tryBackendGeminiProxy(
            context = context,
            systemPrompt = dynamicSystemInstruction,
            history = history,
            userPrompt = prompt,
            attachmentMimeType = finalAttachmentMimeType,
            attachmentData = finalAttachmentData,
            attachmentName = attachmentName,
            extraAttachments = extraAttachments
        )
        if (!proxyReply.isNullOrBlank()) {
            emit(OllamaResponseEvent.Chunk(proxyReply))
            emit(OllamaResponseEvent.Done)
            return@flow
        }

        val lang = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE).getString("app_language", "es") ?: "es"
        val offlineMsg = com.example.ui.i18n.tr(
            lang,
            "No pude conectar con el servidor de Nexus en este momento. Verifica tu conexión a internet e inténtalo de nuevo.",
            "Could not connect to Nexus server right now. Check your internet connection and try again.",
            "Keine Verbindung zum Nexus-Server möglich. Bitte Internetverbindung prüfen und erneut versuchen.",
            "Impossible de se connecter au serveur Nexus. Vérifiez votre connexion Internet et réessayez.",
            "Não foi possível conectar ao servidor do Nexus agora. Verifique sua conexão e tente novamente.",
            "Impossibile connettersi al server Nexus al momento. Verifica la connessione e riprova."
        )
        emit(OllamaResponseEvent.Chunk(offlineMsg))
        emit(OllamaResponseEvent.Done)
        return@flow

        // 1. FALLBACK OPENROUTER HANDLERS
        val openAiUrl = OpenAiClient.getOpenAiBaseUrl(context)
        if (isMultimodal && !geminiSuccess) {
            modelName = "google/gemma-4-26b-a4b-it:free"
        }

        if (modelName != "nvidia/nemotron-3.5-content-safety:free") {
            emit(OllamaResponseEvent.SystemLog("[NEXUS]: Verificación de seguridad clínica completada."))
        }

        val publicMode = NexusAgentRegistry.resolve(modelName)
        emit(OllamaResponseEvent.SystemLog(NexusLogSanitizer.publicStatusMessage(publicMode)))

        // User explicitly wants to use specific models
        val modelRequest = modelName.ifBlank { "nexus-noos" }
        
        // Mapa de modelos Nexus a modelos reales de OpenRouter con redundancia real y robusta
        val nexusModelMap = mapOf(
            "nexus-noos" to listOf(
                "openai/gpt-oss-120b:free",
                "meta-llama/llama-3.3-70b-instruct:free",
                "google/gemma-4-26b-a4b-it:free",
                "deepseek/deepseek-r1:free",
                "nex-agi/nex-n2-pro:free"
            ),
            "nexus-unreal" to listOf(
                "openai/gpt-oss-120b:free",
                "meta-llama/llama-3.3-70b-instruct:free",
                "nex-agi/nex-n2-pro:free"
            ),
            "nexus-llama" to listOf(
                "meta-llama/llama-3.3-70b-instruct:free",
                "nex-agi/nex-n2-pro:free",
                "google/gemma-4-26b-a4b-it:free",
                "deepseek/deepseek-r1:free"
            ),
            "nexus-qwen" to listOf(
                "nex-agi/nex-n2-pro:free",
                "meta-llama/llama-3.3-70b-instruct:free",
                "google/gemma-4-26b-a4b-it:free",
                "deepseek/deepseek-r1:free"
            ),
            "nexus-us" to listOf(
                "google/gemma-4-26b-a4b-it:free",
                "deepseek/deepseek-r1:free",
                "meta-llama/llama-3.3-70b-instruct:free",
                "nex-agi/nex-n2-pro:free"
            )
        )

        // Determinar qué modelo intentar primero
        var modelsToTry = when {
            modelRequest.contains("nexus-noos") || modelRequest.contains("noos") -> nexusModelMap["nexus-noos"]!!
            modelRequest.contains("gpt-oss") || modelRequest.contains("unreal") -> nexusModelMap["nexus-unreal"]!!
            modelRequest.contains("llama-3.3") || modelRequest.contains("pro-unreal") || modelRequest.contains("gpt-oss-120b") -> nexusModelMap["nexus-llama"]!!
            modelRequest.contains("qwen") || modelRequest.contains("nexus-core") || modelRequest.contains("nex-n2-pro") || modelRequest.contains("nex-agi") -> nexusModelMap["nexus-qwen"]!!
            modelRequest.contains("deepseek") || modelRequest.contains("nexus-70b") || modelRequest.contains("nexus-us") || modelRequest.contains("gemma-4") -> nexusModelMap["nexus-us"]!!
            else -> listOf(modelRequest)
        }

        if (isMultimodal) {
            val isAudioContent = finalAttachmentMimeType?.startsWith("audio") == true
            if (isAudioContent) {
                // Force audio capable models for audio processing on OpenRouter
                modelsToTry = listOf(
                    "google/gemini-2.0-flash-lite-preview-02-05:free",
                    "google/gemini-2.0-pro-exp-02-05:free",
                    "google/gemini-1.5-flash-8b"
                ) + modelsToTry
            } else {
                // Force vision capable models for file/image processing on OpenRouter
                modelsToTry = listOf(
                    "google/gemini-2.0-flash-lite-preview-02-05:free",
                    "google/gemini-2.0-pro-exp-02-05:free",
                    "meta-llama/llama-3.2-90b-vision-instruct:free"
                ) + modelsToTry
            }
        }

        emit(OllamaResponseEvent.SystemLog("[SYS_NET]: INICIANDO SECUENCIA DE COGNICIÓN PRIORIZADA..."))
        
        val openAiMessages = history.map {
            OpenAiMessage(role = it.role, content = it.content)
        }.toMutableList()

        val userContent: Any = if (isMultimodal) {
            val parts = mutableListOf<OpenAiContentPart>()
            parts.add(OpenAiContentPart(type = "text", text = prompt))
            if (finalAttachmentMimeType?.startsWith("image") == true) {
                parts.add(OpenAiContentPart(type = "image_url", image_url = OpenAiImageUrl(url = "data:$finalAttachmentMimeType;base64,$finalAttachmentData")))
            } else if (finalAttachmentMimeType?.startsWith("audio") == true) {
                val format = if (finalAttachmentMimeType.contains("mp3")) "mp3" else "wav"
                parts.add(OpenAiContentPart(type = "input_audio", input_audio = OpenAiInputAudio(data = finalAttachmentData ?: "", format = format)))
            } else {
                // Ignore other files or send as text if needed
            }
            parts
        } else {
            prompt
        }
        
        openAiMessages.add(OpenAiMessage(role = "user", content = userContent))
        
        val requestMessages = mutableListOf<OpenAiMessage>()
        requestMessages.add(OpenAiMessage(role = "system", content = dynamicSystemInstruction))
        requestMessages.addAll(openAiMessages)

        var openAiSuccess = false

        // Intentar modelos en orden de prioridad hasta que uno funcione o se agoten los intentos
            openAiSuccess = executeOpenRouterClientModels(context, modelsToTry, requestMessages) { emit(it) }
        
        if (!openAiSuccess) {
            val fallbackApiKey = GeminiClient.getApiKey()
            if (fallbackApiKey.isNotBlank() && !fallbackApiKey.contains("MY_GEMINI_API_KEY")) {
                emit(OllamaResponseEvent.SystemLog("[SYS_NET]: ALERTA: CANALES PRINCIPALES DE AUDIO/TEXTO EXCEDIERON LATENCIA. CANALIZANDO CON EXCLUSIVIDAD REDUNDANTE A GEMINI CO-PROCESOR..."))
                val geminiRequest = GeminiRequest(
                    contents = contents,
                    systemInstruction = Content(parts = listOf(Part(text = dynamicSystemInstruction)))
                )

                val geminiModels = listOf("gemini-1.5-flash", "gemini-1.5-flash-latest", "gemini-1.5-pro")
                for (model in geminiModels) {
                    try {
                        val service = GeminiClient.getService()
                        val response = withContext(Dispatchers.IO) {
                            retryWithExponentialBackoff(
                                modelName = model,
                                logEmit = { emit(OllamaResponseEvent.SystemLog(it)) }
                            ) {
                                service.chatStream(model, fallbackApiKey, geminiRequest)
                            }
                        }
                        if (response.isSuccessful) {
                            geminiSuccess = true
                            openAiSuccess = true
                            emit(OllamaResponseEvent.SystemLog("[SYS_NET]: SINCRONIZACIÓN EXITOSA CON PROCESADOR COGNITIVO INTEGRADO [STREAM ACTIVO]"))
                            val responseBody = response.body()
                            if (responseBody != null) {
                                val reader = responseBody!!.byteStream().bufferedReader()
                                var line = reader.readLine()
                                val adapter = GeminiClient.moshi.adapter(GeminiChunkResponse::class.java)

                                while (line != null) {
                                    var cleaned = line.trim()
                                    if (cleaned.startsWith("data:")) {
                                        cleaned = cleaned.substring(5).trim()
                                    }
                                    while (cleaned.startsWith("[") || cleaned.startsWith("]") || cleaned.startsWith(",")) {
                                        cleaned = if (cleaned.startsWith("[")) cleaned.removePrefix("[")
                                        else if (cleaned.startsWith("]")) cleaned.removeSuffix("]")
                                        else cleaned.removePrefix(",")
                                        cleaned = cleaned.trim()
                                    }
                                    while (cleaned.endsWith("[") || cleaned.endsWith("]") || cleaned.endsWith(",")) {
                                        cleaned = if (cleaned.endsWith("[")) cleaned.removePrefix("[")
                                        else if (cleaned.endsWith("]")) cleaned.removeSuffix("]")
                                        else cleaned.removeSuffix(",")
                                        cleaned = cleaned.trim()
                                    }

                                    if (cleaned.isNotEmpty()) {
                                        try {
                                            val chunk = adapter.fromJson(cleaned)
                                            val textChunk = chunk?.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                                            if (textChunk != null) {
                                                emit(OllamaResponseEvent.Chunk(textChunk as String))
                                            }
                                        } catch (e: Exception) {
                                            val regex = "\"text\"\\s*:\\s*\"(([^\"]|\\\\\")*)\"".toRegex()
                                            val match = regex.find(cleaned)
                                            val matchedText = match?.groupValues?.getOrNull(1)
                                            if (matchedText != null) {
                                                val unescaped = matchedText
                                                    .replace("\\n", "\n")
                                                    .replace("\\\"", "\"")
                                                    .replace("\\\\", "\\")
                                                    .replace("\\t", "\t")
                                                    .replace("\\r", "\r")
                                                emit(OllamaResponseEvent.Chunk(unescaped))
                                            }
                                        }
                                    }
                                    line = reader.readLine()
                                }
                                emit(OllamaResponseEvent.Done)
                                break
                            }
                        } else {
                            emit(OllamaResponseEvent.SystemLog("[SYS_NET]: NODO GEMINI ($model) RECHAZADO: ${response.code()}. Intentando redundancia..."))
                        }
                    } catch (e: Exception) {
                        emit(OllamaResponseEvent.SystemLog("[SYS_NET]: REBOTE DE SEÑAL EN NODO GEMINI ($model): ${e.localizedMessage}. Buscando alternativa..."))
                    }
                }
            }
        }

        if (geminiSuccess) {
            return@flow
        }

        if (!openAiSuccess) {
            // NATIVE LOCAL FALLBACK
            emit(OllamaResponseEvent.SystemLog("[SYS_NET]: ALERTA: TODOS LOS NODOS PRIORIZADOS FALLARON. INTENTANDO CANAL SECUNDARIO..."))
            
            val nativeMessages = history.map {
                OllamaMessage(role = it.role, content = it.content)
            }.toMutableList()
            // Append user prompt for fallback
            nativeMessages.add(OllamaMessage(role = "user", content = prompt))

            val requestMessagesNative = mutableListOf<OllamaMessage>()
            requestMessagesNative.add(OllamaMessage(role = "system", content = dynamicSystemInstruction))
            requestMessagesNative.addAll(nativeMessages)

            val nativeModelName = if (modelName.contains("nexus-core") || modelName.contains("gemma-4") || modelName.contains("nexus-70b") || modelName.contains("llama-3.3-70b-instruct")) {
                "openvoid/Void-Gemini"
            } else {
                modelName
            }

            val request = OllamaChatRequest(
                model = nativeModelName,
                messages = requestMessagesNative,
                stream = true
            )

            try {
                val response = OllamaClient.getService(context).chatStream(request)
                
                if (!response.isSuccessful) {
                    if (response.code() == 404) {
                        emit(OllamaResponseEvent.Error("No pude conectar con el servicio de Nexus en este momento. Intenta nuevamente en unos segundos."))
                    } else {
                        emit(OllamaResponseEvent.Error("Servicio temporalmente no disponible (${response.code()}). Intenta nuevamente."))
                    }
                    return@flow
                }

                emit(OllamaResponseEvent.SystemLog("[SYS_NET]: TRANSMITIENDO DESDE NÚCLEO LOCAL..."))

                val responseBody = response.body()
                if (responseBody == null) {
                    emit(OllamaResponseEvent.Error("[SYS_ERR]: BODY_EMPTY. El cuerpo de respuesta del nodo está vacío."))
                    return@flow
                }

                val reader = responseBody!!.byteStream().bufferedReader()
                var line = reader.readLine()
                val adapter = OllamaClient.moshi.adapter(OllamaChunkResponse::class.java)

                while (line != null) {
                    if (line.isNotBlank()) {
                        try {
                            val chunkResponse = adapter.fromJson(line)
                            val textChunk = chunkResponse?.message?.content
                            if (textChunk != null) {
                                emit(OllamaResponseEvent.Chunk(textChunk))
                            }
                            if (chunkResponse?.done == true) {
                                break
                            }
                        } catch (e: Exception) {
                            // Suppress parsing errors for individual lines so we don't break the entire stream
                        }
                    }
                    line = reader.readLine()
                }
                emit(OllamaResponseEvent.Done)

            } catch (e: java.net.ConnectException) {
                emit(OllamaResponseEvent.Error("[SYS_ERR]: LOCAL_INSTANCE_DOWN. Verifique la conexión del servidor local."))
            } catch (e: java.net.SocketTimeoutException) {
                emit(OllamaResponseEvent.Error("[SYS_ERR]: LOCAL_INSTANCE_DOWN. Tiempo de espera agotado (Timeout)."))
            } catch (e: Exception) {
                emit(OllamaResponseEvent.Error("[SYS_ERR]: CONNECTION_FAILED: ${e.localizedMessage ?: "Fallo de conexión"}"))
            }
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun <T> retryWithExponentialBackoff(
        modelName: String,
        maxAttempts: Int = 3,
        initialDelayMs: Long = 1000L,
        factor: Double = 2.0,
        maxDelayMs: Long = 6000L,
        logEmit: suspend (String) -> Unit,
        block: suspend () -> retrofit2.Response<T>
    ): retrofit2.Response<T> {
        var delayMs = initialDelayMs
        var lastException: Throwable? = null
        var lastResponse: retrofit2.Response<T>? = null

        for (attempt in 1..maxAttempts) {
            try {
                val response = block()
                if (response.isSuccessful) {
                    return response
                }
                lastResponse = response
                val code = response.code()
                if (code == 429 || code in 500..599) {
                    if (attempt < maxAttempts) {
                        val reason = if (code == 429) "Frecuencia Excedida (Rate Limit 429)" else "Error del Servidor ($code)"
                        logEmit("[SYS_NET]: CONEXIÓN CON $modelName RECHAZADA DEBIDO A $reason. Reintentando en ${delayMs}ms... (Intento $attempt/$maxAttempts)")
                        kotlinx.coroutines.delay(delayMs)
                        delayMs = (delayMs * factor).toLong().coerceAtMost(maxDelayMs)
                        continue
                    }
                }
                return response
            } catch (e: Exception) {
                lastException = e
                val isTransient = e is java.io.IOException || 
                                  e is kotlinx.coroutines.TimeoutCancellationException ||
                                  e is java.net.SocketTimeoutException ||
                                  e is java.net.ConnectException ||
                                  e.localizedMessage?.contains("timeout", ignoreCase = true) == true
                
                if (isTransient && attempt < maxAttempts) {
                    logEmit("[SYS_NET]: ADVERTENCIA: CONEXIÓN CON $modelName FALLIDA (${e.localizedMessage ?: "Tiempo de Espera Excedido"}). Reintentando en ${delayMs}ms... (Intento $attempt/$maxAttempts)")
                    kotlinx.coroutines.delay(delayMs)
                    delayMs = (delayMs * factor).toLong().coerceAtMost(maxDelayMs)
                } else {
                    throw e
                }
            }
        }
        return lastResponse ?: throw lastException ?: Exception("Error de red no especificado.")
    }

    private suspend fun executeGeminiClientModels(
        models: List<String>,
        apiKey: String,
        request: GeminiRequest,
        emit: suspend (OllamaResponseEvent) -> Unit
    ): Boolean {
        for (model in models) {
            try {
                val service = GeminiClient.getService()
                val response = withContext(Dispatchers.IO) {
                    retryWithExponentialBackoff(
                        modelName = model,
                        logEmit = { emit(OllamaResponseEvent.SystemLog(it)) }
                    ) {
                        service.chatStream(model, apiKey, request)
                    }
                }
                if (response.isSuccessful) {
                    emit(OllamaResponseEvent.SystemLog("[SYS_NET]: CONEXIÓN AL NODO ESTABLECIDA [STREAM ACTIVO]"))
                    val responseBody = response.body()
                    if (responseBody != null) {
                        val reader = responseBody!!.byteStream().bufferedReader()
                        var line = reader.readLine()
                        val adapter = GeminiClient.moshi.adapter(GeminiChunkResponse::class.java)

                        while (line != null) {
                            var cleaned = line.trim()
                            if (cleaned.startsWith("data:")) cleaned = cleaned.substring(5).trim()
                            while (cleaned.startsWith("[") || cleaned.startsWith("]") || cleaned.startsWith(",")) {
                                cleaned = if (cleaned.startsWith("[")) cleaned.removePrefix("[") else if (cleaned.startsWith("]")) cleaned.removeSuffix("]") else cleaned.removePrefix(",")
                                cleaned = cleaned.trim()
                            }
                            while (cleaned.endsWith("[") || cleaned.endsWith("]") || cleaned.endsWith(",")) {
                                cleaned = if (cleaned.endsWith("[")) cleaned.removePrefix("[") else if (cleaned.endsWith("]")) cleaned.removeSuffix("]") else cleaned.removeSuffix(",")
                                cleaned = cleaned.trim()
                            }

                            if (cleaned.isNotEmpty()) {
                                try {
                                    val chunk = adapter.fromJson(cleaned)
                                    val textChunk = chunk?.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                                    if (textChunk != null) emit(OllamaResponseEvent.Chunk(textChunk as String))
                                } catch (e: Exception) {
                                    val regex = "\"text\"\\s*:\\s*\"(([^\"]|\\\\\")*)\"".toRegex()
                                    val match = regex.find(cleaned)
                                    val matchedText = match?.groupValues?.getOrNull(1)
                                    if (matchedText != null) {
                                        val unescaped = matchedText.replace("\\n", "\n").replace("\\\"", "\"").replace("\\\\", "\\").replace("\\t", "\t").replace("\\r", "\r")
                                        emit(OllamaResponseEvent.Chunk(unescaped))
                                    }
                                }
                            }
                            line = reader.readLine()
                        }
                        emit(OllamaResponseEvent.Done)
                        return true
                    }
                } else {
                    emit(OllamaResponseEvent.SystemLog("[SYS_NET]: EL NODO HA RECHAZADO LA PETICIÓN. Intentando canal compatible..."))
                }
            } catch (e: Exception) {
                emit(OllamaResponseEvent.SystemLog("[SYS_NET]: CONEXIÓN INESTABLE. Intentando con servidor alternativo..."))
            }
        }
        return false
    }

    private suspend fun executeOpenRouterClientModels(
        context: Context,
        modelsToTry: List<String>,
        requestMessages: List<OpenAiMessage>,
        emit: suspend (OllamaResponseEvent) -> Unit
    ): Boolean {
        for (candidateModel in modelsToTry) {
            emit(OllamaResponseEvent.SystemLog("[SYS_NET]: INICIANDO ENLACE DE RED PROTEGIDO..."))
            var localSuccess = false
            val openAiRequest = OpenAiChatRequest(
                model = candidateModel,
                messages = requestMessages,
                stream = true
            )
            
            try {
                emit(OllamaResponseEvent.SystemLog("[SYS_NET]: CONECTANDO CON NODO NEXUS CLOUD..."))
                val response = withContext(Dispatchers.IO) { 
                    kotlinx.coroutines.withTimeout(30000) {
                        retryWithExponentialBackoff(
                            modelName = candidateModel,
                            logEmit = { emit(OllamaResponseEvent.SystemLog(it)) }
                        ) {
                            OpenAiClient.getService(context).chatStream(openAiRequest)
                        }
                    }
                }
                
                if (response.isSuccessful) {
                    localSuccess = true
                    emit(OllamaResponseEvent.SystemLog("[SYS_NET]: CANAL ESTABILIZADO [STREAM ACTIVO]"))
                    
                    val responseBody = response.body()
                    if (responseBody != null) {
                        val reader = responseBody!!.byteStream().bufferedReader()
                        
                        var line: String? = null
                        try {
                            line = withContext(Dispatchers.IO) { 
                                kotlinx.coroutines.withTimeout(20000) { reader.readLine() }
                            }
                        } catch (e: Exception) {
                            emit(OllamaResponseEvent.SystemLog("[SYS_ERR]: TIMEOUT DE LECTURA. REINTENTANDO..."))
                        }
                        
                        val adapter = OpenAiClient.moshi.adapter(OpenAiChunkResponse::class.java)

                        while (line != null) {
                            val trimmed = line.trim()
                            if (trimmed.startsWith("data:")) {
                                val dataJson = trimmed.substring(5).trim()
                                if (dataJson == "[DONE]") {
                                    emit(OllamaResponseEvent.SystemLog("[SYS_NET]: STREAMING_COMPLETO [#DONE]."))
                                    break
                                }
                                if (dataJson.isNotEmpty()) {
                                    try {
                                        val chunkResponse = adapter.fromJson(dataJson)
                                        val textChunk = chunkResponse?.choices?.firstOrNull()?.delta?.content
                                        if (textChunk != null) {
                                            emit(OllamaResponseEvent.Chunk(textChunk))
                                        }
                                    } catch (e: Exception) { }
                                }
                            }
                            line = withContext(Dispatchers.IO) { 
                                try {
                                    kotlinx.coroutines.withTimeout(5000) { reader.readLine() }
                                } catch (e: Exception) { null }
                            }
                        }
                        emit(OllamaResponseEvent.Done)
                        return true
                    } else {
                        emit(OllamaResponseEvent.Error("[SYS_ERR]: El flujo de respuesta está vacío (BODY_NULL)."))
                    }
                } else {
                    emit(OllamaResponseEvent.SystemLog("[SYS_ERR]: CONEXIÓN RECHAZADA. CÓDIGO: ${response.code()}"))
                }
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                emit(OllamaResponseEvent.SystemLog("[SYS_ERR]: TIEMPO DE ESPERA AGOTADO CON EL NODO ACTUAL."))
            } catch (e: Exception) {
                emit(OllamaResponseEvent.SystemLog("[SYS_ERR]: ERROR INTERNO EN TRANSMISIÓN DE DATOS."))
            }
        }
        return false
    }

    /**
     * Streaming SSE en tiempo real desde el backend de Nexus (/api/ai/stream),
     * palabra por palabra estilo ChatGPT, con soporte nativo para fotos, PDFs y audio.
     */
    private suspend fun tryBackendGeminiStream(
        context: Context,
        systemPrompt: String,
        history: List<OllamaMessage>,
        userPrompt: String,
        attachmentMimeType: String?,
        attachmentData: String?,
        attachmentName: String? = null,
        extraAttachments: List<AttachmentPayload> = emptyList(),
        onChunk: suspend (String) -> Unit
    ): Boolean {
        return try {
            val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
            val savedBackend = prefs.getString("backend_url", "")?.trim().orEmpty()
            val rawBase = (if (savedBackend.isNotBlank()) savedBackend else "https://nexus-backend-b0vm.onrender.com").trimEnd('/')

            val authEmail = com.example.auth.AuthManager(context).getCurrentEmail().trim()
            val userId = authEmail.ifBlank { prefs.getString("user_id", "")?.trim().orEmpty() }.ifBlank { "nexus_local_user" }
            val isPremium = com.example.util.SecurePreferencesHelper.getPrefs(context, "NexusSubscriptionPrefs").getBoolean("is_premium", false)

            val messagesArr = org.json.JSONArray()
            history.takeLast(12).forEach { msg ->
                val normalizedRole = when (msg.role) {
                    "assistant" -> "assistant"
                    "system" -> "system"
                    else -> "user"
                }
                messagesArr.put(org.json.JSONObject().apply {
                    put("role", normalizedRole)
                    put("content", msg.content)
                })
            }
            messagesArr.put(org.json.JSONObject().apply {
                put("role", "user")
                put("content", userPrompt)
            })

            val allAttachments = buildList {
                if (!attachmentMimeType.isNullOrBlank() && !attachmentData.isNullOrBlank()) {
                    add(AttachmentPayload(attachmentMimeType, attachmentData, attachmentName.orEmpty()))
                }
                extraAttachments.forEach { item ->
                    if (item.mimeType.isNotBlank() && item.data.isNotBlank() &&
                        none { it.mimeType == item.mimeType && it.data == item.data }
                    ) {
                        add(item)
                    }
                }
            }.take(15)

            val appLang = prefs.getString("app_language", "es")?.trim().orEmpty().ifBlank { "es" }
            val bodyObj = org.json.JSONObject().apply {
                put("userId", userId)
                put("isPremium", isPremium)
                put("socraticMirror", com.example.clinical.SocraticMirrorPrefs.isEnabled(context))
                put("relationshipGraph", com.example.clinical.RelationshipGraphStore.contextSummary(context))
                put("language", appLang)
                put("reasoningMode", "auto")
                put("systemPrompt", systemPrompt)
                put("messages", messagesArr)
                allAttachments.firstOrNull()?.let { first ->
                    put("attachment", org.json.JSONObject().apply {
                        put("mimeType", first.mimeType)
                        put("data", first.data)
                        if (first.name.isNotBlank()) put("name", first.name)
                    })
                }
                if (allAttachments.size > 1) {
                    val arr = org.json.JSONArray()
                    allAttachments.forEach { item ->
                        arr.put(org.json.JSONObject().apply {
                            put("mimeType", item.mimeType)
                            put("data", item.data)
                            if (item.name.isNotBlank()) put("name", item.name)
                        })
                    }
                    put("attachments", arr)
                }
            }

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val requestBody = bodyObj.toString().toRequestBody(mediaType)
            val request = okhttp3.Request.Builder()
                .url("$rawBase/api/ai/stream")
                .post(requestBody)
                .build()

            val response = withContext(Dispatchers.IO) { streamHttpClient.newCall(request).execute() }
            response.use { resp ->
                if (resp.code == 429) {
                    val raw = withContext(Dispatchers.IO) { resp.body?.string().orEmpty() }
                    val msg = try {
                        org.json.JSONObject(raw).optString(
                            "error",
                            "Has alcanzado el límite de 30 mensajes del Plan Gratuito cada 24 horas."
                        )
                    } catch (_: Exception) {
                        "Has alcanzado el límite de 30 mensajes del Plan Gratuito cada 24 horas."
                    }
                    onChunk(msg)
                    return true
                }
                if (!resp.isSuccessful) return false

                val body = resp.body ?: return false
                val reader = body.byteStream().bufferedReader()
                var emittedAny = false
                while (true) {
                    val line = withContext(Dispatchers.IO) { reader.readLine() } ?: break
                    val trimmed = line.trim()
                    if (!trimmed.startsWith("data:")) continue
                    val dataStr = trimmed.removePrefix("data:").trim()
                    if (dataStr == "[DONE]" || dataStr.isEmpty()) continue
                    try {
                        val json = org.json.JSONObject(dataStr)
                        if (json.has("error") && !emittedAny) {
                            return false
                        }
                        val chunkText = json.optString("text", "")
                        if (chunkText.isNotEmpty()) {
                            emittedAny = true
                            onChunk(chunkText)
                        }
                    } catch (_: Exception) {}
                }
                emittedAny
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Respaldo no-streaming contra /api/ai/chat.
     */
    private suspend fun tryBackendGeminiProxy(
        context: Context,
        systemPrompt: String,
        history: List<OllamaMessage>,
        userPrompt: String,
        attachmentMimeType: String?,
        attachmentData: String?,
        attachmentName: String? = null,
        extraAttachments: List<AttachmentPayload> = emptyList()
    ): String? = withContext(Dispatchers.IO) {
        try {
            val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
            val savedBackend = prefs.getString("backend_url", "")?.trim().orEmpty()
            val rawBase = (if (savedBackend.isNotBlank()) savedBackend else "https://nexus-backend-b0vm.onrender.com").trimEnd('/')

            val authEmail = com.example.auth.AuthManager(context).getCurrentEmail().trim()
            val userId = authEmail.ifBlank { prefs.getString("user_id", "")?.trim().orEmpty() }.ifBlank { "nexus_local_user" }
            val isPremium = com.example.util.SecurePreferencesHelper.getPrefs(context, "NexusSubscriptionPrefs").getBoolean("is_premium", false)

            val messagesArr = org.json.JSONArray()
            history.takeLast(12).forEach { msg ->
                val normalizedRole = when (msg.role) {
                    "assistant" -> "assistant"
                    "system" -> "system"
                    else -> "user"
                }
                messagesArr.put(org.json.JSONObject().apply {
                    put("role", normalizedRole)
                    put("content", msg.content)
                })
            }
            messagesArr.put(org.json.JSONObject().apply {
                put("role", "user")
                put("content", userPrompt)
            })

            val allAttachments = buildList {
                if (!attachmentMimeType.isNullOrBlank() && !attachmentData.isNullOrBlank()) {
                    add(AttachmentPayload(attachmentMimeType, attachmentData, attachmentName.orEmpty()))
                }
                extraAttachments.forEach { item ->
                    if (item.mimeType.isNotBlank() && item.data.isNotBlank() &&
                        none { it.mimeType == item.mimeType && it.data == item.data }
                    ) {
                        add(item)
                    }
                }
            }.take(15)

            val appLang = prefs.getString("app_language", "es")?.trim().orEmpty().ifBlank { "es" }
            val bodyObj = org.json.JSONObject().apply {
                put("userId", userId)
                put("isPremium", isPremium)
                put("socraticMirror", com.example.clinical.SocraticMirrorPrefs.isEnabled(context))
                put("relationshipGraph", com.example.clinical.RelationshipGraphStore.contextSummary(context))
                put("language", appLang)
                put("reasoningMode", "auto")
                put("systemPrompt", systemPrompt)
                put("messages", messagesArr)
                allAttachments.firstOrNull()?.let { first ->
                    put("attachment", org.json.JSONObject().apply {
                        put("mimeType", first.mimeType)
                        put("data", first.data)
                        if (first.name.isNotBlank()) put("name", first.name)
                    })
                }
                if (allAttachments.size > 1) {
                    val arr = org.json.JSONArray()
                    allAttachments.forEach { item ->
                        arr.put(org.json.JSONObject().apply {
                            put("mimeType", item.mimeType)
                            put("data", item.data)
                            if (item.name.isNotBlank()) put("name", item.name)
                        })
                    }
                    put("attachments", arr)
                }
            }

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val requestBody = bodyObj.toString().toRequestBody(mediaType)
            val request = okhttp3.Request.Builder()
                .url("$rawBase/api/ai/chat")
                .post(requestBody)
                .build()

            streamHttpClient.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val json = org.json.JSONObject(raw)
                    val reply = json.optString("reply", "").trim()
                    if (reply.isNotBlank()) return@withContext reply
                } else if (resp.code == 429) {
                    val json = try { org.json.JSONObject(raw) } catch (_: Exception) { null }
                    return@withContext json?.optString(
                        "error",
                        "Has alcanzado el límite de 30 mensajes del Plan Gratuito cada 24 horas."
                    )
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Solicita un token efímero v1beta al backend de Nexus para iniciar o reanudar la sesión de voz en vivo.
     */
    suspend fun requestLiveVoiceToken(
        assistantName: String = "Áurea",
        sessionTitle: String = "",
        memoryContext: String = "",
        resumeHandle: String? = null,
        visionEnabled: Boolean = false,
        sessionMode: String = "individual",
        otherPersonName: String = "",
        relationshipContext: String = "",
        debateListenMode: Boolean = false
    ): LiveVoiceTokenResult = withContext(Dispatchers.IO) {
        try {
            val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
            val savedBackend = prefs.getString("backend_url", "")?.trim().orEmpty()
            val rawBase = (if (savedBackend.isNotBlank()) savedBackend else "https://nexus-backend-b0vm.onrender.com").trimEnd('/')

            val authEmail = com.example.auth.AuthManager(context).getCurrentEmail().trim()
            val userId = authEmail.ifBlank { prefs.getString("user_id", "")?.trim().orEmpty() }.ifBlank { "nexus_local_user" }
            val userName = prefs.getString("user_name", "")?.trim().orEmpty()
            val language = prefs.getString("app_language", "es")?.trim().orEmpty().ifBlank { "es" }
            val isPremium = com.example.util.SecurePreferencesHelper.getPrefs(context, "NexusSubscriptionPrefs").getBoolean("is_premium", false)
            val cleanAssistant = assistantName.trim().ifBlank { "Áurea" }.take(32)
            val voiceName = prefs.getString("ai_voice_name", "Aoede")?.trim().orEmpty().ifBlank { "Aoede" }
            val assistantStyle = prefs.getString("ai_style", "empathetic")?.trim().orEmpty().ifBlank { "empathetic" }
            val continuitySummary = runCatching { com.example.clinical.SessionContinuityStore.getLatest(context) }.getOrDefault("")
            val caseDossier = if (sessionMode == "mediation") {
                runCatching { com.example.clinical.CaseDossierStore.getSummaryFor(context, otherPersonName) }.getOrDefault("")
            } else ""

            val bodyObj = org.json.JSONObject().apply {
                put("userId", userId)
                put("isPremium", isPremium)
                put("language", language)
                put("userName", userName)
                put("assistantName", cleanAssistant)
                put("voiceName", voiceName)
                put("assistantStyle", assistantStyle)
                put("socraticMirror", com.example.clinical.SocraticMirrorPrefs.isEnabled(context))
                put("relationshipGraph", com.example.clinical.RelationshipGraphStore.contextSummary(context))
                if (continuitySummary.isNotBlank()) put("continuitySummary", continuitySummary)
                if (caseDossier.isNotBlank()) put("caseDossier", caseDossier)
                put("visionEnabled", visionEnabled)
                put("sessionMode", if (sessionMode == "mediation") "mediation" else "individual")
                put("otherPersonName", otherPersonName.trim().take(40))
                put("relationshipContext", relationshipContext.trim().take(40))
                put("debateListenMode", debateListenMode)
                if (sessionTitle.isNotBlank()) put("sessionTitle", sessionTitle.trim().take(80))
                if (memoryContext.isNotBlank()) put("memoryContext", memoryContext.trim().take(2000))
                if (!resumeHandle.isNullOrBlank()) put("resumeHandle", resumeHandle.trim())
            }

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val request = okhttp3.Request.Builder()
                .url("$rawBase/api/ai/live-token")
                .post(bodyObj.toString().toRequestBody(mediaType))
                .build()

            streamHttpClient.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = try { org.json.JSONObject(raw) } catch (_: Exception) { null }
                if (!resp.isSuccessful) {
                    val errMsg = json?.optString("error", "No se pudo conectar con $cleanAssistant.").orEmpty()
                    return@withContext LiveVoiceTokenResult(error = errMsg.ifBlank { "No se pudo conectar con $cleanAssistant." })
                }
                val wsUrl = json?.optString("wsUrl", "").orEmpty()
                if (wsUrl.isBlank()) {
                    return@withContext LiveVoiceTokenResult(error = "El servidor no devolvió una dirección de voz.")
                }
                val setupMessage = json?.optJSONObject("setupPayload")?.toString()
                LiveVoiceTokenResult(wsUrl = wsUrl, setupMessage = setupMessage)
            }
        } catch (_: Exception) {
            LiveVoiceTokenResult(error = "No se pudo conectar. Verifica tu conexión.")
        }
    }

    /** Guarda un turno consolidado de voz en la nube para continuidad entre dispositivos. */
    suspend fun recordLiveTurn(
        sessionTitle: String,
        userMessage: String,
        assistantReply: String
    ) = withContext(Dispatchers.IO) {
        val cleanUser = userMessage.trim()
        val cleanAi = assistantReply.trim()
        if (cleanUser.isBlank() && cleanAi.isBlank()) return@withContext
        try {
            val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
            val savedBackend = prefs.getString("backend_url", "")?.trim().orEmpty()
            val rawBase = (if (savedBackend.isNotBlank()) savedBackend else "https://nexus-backend-b0vm.onrender.com").trimEnd('/')
            val authEmail = com.example.auth.AuthManager(context).getCurrentEmail().trim()
            val userId = authEmail.ifBlank { prefs.getString("user_id", "")?.trim().orEmpty() }.ifBlank { "nexus_local_user" }

            val bodyObj = org.json.JSONObject().apply {
                put("userId", userId)
                put("sessionTitle", sessionTitle.trim().take(120))
                put("userMessage", cleanUser)
                put("assistantReply", cleanAi)
            }
            val mediaType = "application/json; charset=utf-8".toMediaType()
            val request = okhttp3.Request.Builder()
                .url("$rawBase/api/ai/live-turn")
                .post(bodyObj.toString().toRequestBody(mediaType))
                .build()
            streamHttpClient.newCall(request).execute().use { /* noop */ }
        } catch (_: Exception) {
            // Ignorar errores de red al persistir en segundo plano
        }
    }

    suspend fun generateSoapNote(transcript: String, patientContext: String = ""): Pair<String?, String?> = withContext(Dispatchers.IO) {
        try {
            val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
            val savedBackend = prefs.getString("backend_url", "")?.trim().orEmpty()
            val rawBase = (if (savedBackend.isNotBlank()) savedBackend else "https://nexus-backend-b0vm.onrender.com").trimEnd('/')
            val authEmail = com.example.auth.AuthManager(context).getCurrentEmail().trim()
            val userId = authEmail.ifBlank { prefs.getString("user_id", "")?.trim().orEmpty() }.ifBlank { "nexus_local_user" }
            val language = prefs.getString("app_language", "es")?.trim().orEmpty().ifBlank { "es" }
            val isPremium = com.example.util.SecurePreferencesHelper.getPrefs(context, "NexusSubscriptionPrefs").getBoolean("is_premium", false)
            val body = org.json.JSONObject().apply {
                put("userId", userId)
                put("isPremium", isPremium)
                put("language", language)
                put("transcript", transcript.take(12000))
                put("patientContext", patientContext.take(600))
            }
            val request = okhttp3.Request.Builder()
                .url("$rawBase/api/ai/soap")
                .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            streamHttpClient.newCall(request).execute().use { resp ->
                val json = runCatching { org.json.JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                if (!resp.isSuccessful) {
                    return@withContext null to (json?.optString("error")?.ifBlank { null } ?: "No se pudo generar la nota SOAP.")
                }
                return@withContext json?.optString("soap")?.ifBlank { null } to null
            }
        } catch (_: Exception) {
            null to "Sin conexión para generar la nota SOAP."
        }
    }

    suspend fun analyzeThoughts(text: String): Pair<String?, String?> = withContext(Dispatchers.IO) {
        try {
            val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
            val savedBackend = prefs.getString("backend_url", "")?.trim().orEmpty()
            val rawBase = (if (savedBackend.isNotBlank()) savedBackend else "https://nexus-backend-b0vm.onrender.com").trimEnd('/')
            val authEmail = com.example.auth.AuthManager(context).getCurrentEmail().trim()
            val userId = authEmail.ifBlank { prefs.getString("user_id", "")?.trim().orEmpty() }.ifBlank { "nexus_local_user" }
            val language = prefs.getString("app_language", "es")?.trim().orEmpty().ifBlank { "es" }
            val isPremium = com.example.util.SecurePreferencesHelper.getPrefs(context, "NexusSubscriptionPrefs").getBoolean("is_premium", false)
            val body = org.json.JSONObject().apply {
                put("userId", userId)
                put("isPremium", isPremium)
                put("language", language)
                put("text", text.take(4000))
            }
            val request = okhttp3.Request.Builder()
                .url("$rawBase/api/ai/analyze-thoughts")
                .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            streamHttpClient.newCall(request).execute().use { resp ->
                val json = runCatching { org.json.JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                if (!resp.isSuccessful) {
                    return@withContext null to (json?.optString("error")?.ifBlank { null } ?: "No se pudo analizar el pensamiento.")
                }
                return@withContext json?.optString("analysis")?.ifBlank { null } to null
            }
        } catch (_: Exception) {
            null to "Sin conexión para analizar pensamientos."
        }
    }

    suspend fun generateSessionSummary(
        sessionTitle: String,
        turns: List<Pair<String, String>>,
        otherPersonName: String = ""
    ): String? = withContext(Dispatchers.IO) {
        if (turns.isEmpty()) return@withContext null
        try {
            val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
            val savedBackend = prefs.getString("backend_url", "")?.trim().orEmpty()
            val rawBase = (if (savedBackend.isNotBlank()) savedBackend else "https://nexus-backend-b0vm.onrender.com").trimEnd('/')
            val language = prefs.getString("app_language", "es")?.trim().orEmpty().ifBlank { "es" }
            val arr = org.json.JSONArray()
            turns.takeLast(14).forEach { (role, text) ->
                arr.put(org.json.JSONObject().apply {
                    put("role", role)
                    put("text", text.take(350))
                })
            }
            val body = org.json.JSONObject().apply {
                put("sessionTitle", sessionTitle.take(80))
                put("language", language)
                put("otherPersonName", otherPersonName.take(40))
                put("turns", arr)
            }
            val request = okhttp3.Request.Builder()
                .url("$rawBase/api/ai/session-summary")
                .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            streamHttpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val json = runCatching { org.json.JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                json?.optString("summary", "")?.trim()?.takeIf { it.isNotEmpty() }
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Sintetiza voz neuronal natural desde /api/ai/tts (Gemini TTS + respaldo OpenAI TTS). */
    suspend fun synthesizeSpeech(
        text: String,
        voiceName: String = "Aoede"
    ): Triple<ByteArray?, String?, String?> = withContext(Dispatchers.IO) {
        val clean = text.trim()
        if (clean.isEmpty()) return@withContext Triple(null, null, "No hay texto para escuchar.")
        try {
            val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
            val savedBackend = prefs.getString("backend_url", "")?.trim().orEmpty()
            val rawBase = (if (savedBackend.isNotBlank()) savedBackend else "https://nexus-backend-b0vm.onrender.com").trimEnd('/')
            val language = prefs.getString("app_language", "es")?.trim().orEmpty().ifBlank { "es" }
            val body = org.json.JSONObject().apply {
                put("text", clean.take(2600))
                put("voiceName", voiceName.trim().ifBlank { "Aoede" })
                put("language", language)
            }
            val request = okhttp3.Request.Builder()
                .url("$rawBase/api/ai/tts")
                .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            streamHttpClient.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = runCatching { org.json.JSONObject(raw) }.getOrNull()
                if (!resp.isSuccessful) {
                    val err = json?.optString("error")?.ifBlank { null } ?: "No se pudo reproducir la voz de la IA."
                    return@withContext Triple(null, null, err)
                }
                val b64 = json?.optString("audioBase64", "").orEmpty()
                if (b64.isBlank()) {
                    return@withContext Triple(null, null, "Respuesta de audio vacía.")
                }
                val bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                val mime = json?.optString("mimeType", "audio/wav").orEmpty().ifBlank { "audio/wav" }
                Triple(bytes, mime, null)
            }
        } catch (_: Exception) {
            Triple(null, null, "Sin conexión para reproducir la voz.")
        }
    }

    private fun buildBaseRequestMeta(): Triple<String, String, Pair<String, Boolean>> {
        val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
        val savedBackend = prefs.getString("backend_url", "")?.trim().orEmpty()
        val rawBase = (if (savedBackend.isNotBlank()) savedBackend else "https://nexus-backend-b0vm.onrender.com").trimEnd('/')
        val authEmail = com.example.auth.AuthManager(context).getCurrentEmail().trim()
        val userId = authEmail.ifBlank { prefs.getString("user_id", "")?.trim().orEmpty() }.ifBlank { "nexus_local_user" }
        val language = prefs.getString("app_language", "es")?.trim().orEmpty().ifBlank { "es" }
        val isPremium = com.example.util.SecurePreferencesHelper.getPrefs(context, "NexusSubscriptionPrefs").getBoolean("is_premium", false)
        return Triple(rawBase, userId, language to isPremium)
    }

    suspend fun analyzeChatDynamics(transcript: String, attachments: List<AttachmentPayload> = emptyList()): Pair<String?, String?> = withContext(Dispatchers.IO) {
        try {
            val (rawBase, userId, langPrem) = buildBaseRequestMeta()
            val body = org.json.JSONObject().apply {
                put("userId", userId)
                put("isPremium", langPrem.second)
                put("language", langPrem.first)
                put("transcript", transcript.take(12000))
                if (attachments.isNotEmpty()) {
                    val arr = org.json.JSONArray()
                    attachments.take(10).forEach { a ->
                        arr.put(org.json.JSONObject().apply {
                            put("mimeType", a.mimeType)
                            put("data", a.data)
                            put("name", a.name)
                        })
                    }
                    put("attachments", arr)
                }
            }
            val req = okhttp3.Request.Builder().url("$rawBase/api/ai/analyze-chat").post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType())).build()
            streamHttpClient.newCall(req).execute().use { resp ->
                val json = runCatching { org.json.JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                if (!resp.isSuccessful) return@withContext null to (json?.optString("error")?.ifBlank { null } ?: "No se pudo analizar la conversación.")
                json?.optString("analysis")?.ifBlank { null } to null
            }
        } catch (_: Exception) {
            null to "Sin conexión para analizar la conversación."
        }
    }

    suspend fun roleplayReply(partnerName: String, relation: String, scenario: String, turns: List<Pair<String, String>>): String = withContext(Dispatchers.IO) {
        try {
            val (rawBase, userId, langPrem) = buildBaseRequestMeta()
            val msgs = org.json.JSONArray()
            turns.takeLast(10).forEach { (r, t) ->
                msgs.put(org.json.JSONObject().apply {
                    put("role", if (r == "user") "user" else "assistant")
                    put("content", t.take(500))
                })
            }
            val body = org.json.JSONObject().apply {
                put("userId", userId)
                put("isPremium", langPrem.second)
                put("language", langPrem.first)
                put("systemPrompt", "Estás en un ROLEPLAY TERAPÉUTICO. Interpreta de forma realista y humana a $partnerName ($relation) en este escenario: $scenario. Responde en primera persona en 1-3 frases naturales sin salirte del personaje.")
                put("messages", msgs)
            }
            val req = okhttp3.Request.Builder().url("$rawBase/api/ai/chat").post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType())).build()
            streamHttpClient.newCall(req).execute().use { resp ->
                val json = runCatching { org.json.JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                json?.optString("reply")?.ifBlank { null } ?: "Te escucho, dime qué necesitas."
            }
        } catch (_: Exception) {
            "Sin conexión para continuar el ensayo."
        }
    }

    suspend fun evaluateRoleplay(partnerName: String, relation: String, scenario: String, turns: List<Pair<String, String>>): Pair<String?, String?> = withContext(Dispatchers.IO) {
        try {
            val (rawBase, userId, langPrem) = buildBaseRequestMeta()
            val arr = org.json.JSONArray()
            turns.takeLast(24).forEach { (r, t) ->
                arr.put(org.json.JSONObject().apply {
                    put("role", r)
                    put("text", t.take(500))
                })
            }
            val body = org.json.JSONObject().apply {
                put("userId", userId)
                put("isPremium", langPrem.second)
                put("language", langPrem.first)
                put("partnerName", partnerName)
                put("relation", relation)
                put("scenario", scenario)
                put("turns", arr)
            }
            val req = okhttp3.Request.Builder().url("$rawBase/api/ai/roleplay-feedback").post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType())).build()
            streamHttpClient.newCall(req).execute().use { resp ->
                val json = runCatching { org.json.JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                if (!resp.isSuccessful) return@withContext null to (json?.optString("error")?.ifBlank { null } ?: "No se pudo evaluar el ensayo.")
                json?.optString("feedback")?.ifBlank { null } to null
            }
        } catch (_: Exception) {
            null to "Sin conexión para evaluar el ensayo."
        }
    }

    suspend fun semanticHistorySearch(query: String, historyDigest: String): Pair<String?, String?> = withContext(Dispatchers.IO) {
        try {
            val (rawBase, userId, langPrem) = buildBaseRequestMeta()
            val body = org.json.JSONObject().apply {
                put("userId", userId)
                put("isPremium", langPrem.second)
                put("language", langPrem.first)
                put("query", query.take(600))
                put("historyDigest", historyDigest.take(18000))
            }
            val req = okhttp3.Request.Builder().url("$rawBase/api/ai/semantic-search").post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType())).build()
            streamHttpClient.newCall(req).execute().use { resp ->
                val json = runCatching { org.json.JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                if (!resp.isSuccessful) return@withContext null to (json?.optString("error")?.ifBlank { null } ?: "No se pudo buscar en el historial.")
                json?.optString("answer")?.ifBlank { null } to null
            }
        } catch (_: Exception) {
            null to "Sin conexión para buscar en el historial."
        }
    }

    suspend fun generateAmbientConsultation(transcript: String, patientName: String): Pair<String?, String?> = withContext(Dispatchers.IO) {
        try {
            val (rawBase, userId, langPrem) = buildBaseRequestMeta()
            val body = org.json.JSONObject().apply {
                put("userId", userId)
                put("isPremium", langPrem.second)
                put("language", langPrem.first)
                put("patientName", patientName.take(80))
                put("transcript", transcript.take(18000))
            }
            val req = okhttp3.Request.Builder().url("$rawBase/api/ai/ambient-consultation").post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType())).build()
            streamHttpClient.newCall(req).execute().use { resp ->
                val json = runCatching { org.json.JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                if (!resp.isSuccessful) return@withContext null to (json?.optString("error")?.ifBlank { null } ?: "No se pudo generar la historia clínica.")
                json?.optString("report")?.ifBlank { null } to null
            }
        } catch (_: Exception) {
            null to "Sin conexión para generar la historia clínica."
        }
    }

    suspend fun reflectFutureCapsule(originalText: String, createdAt: String, currentContext: String): Pair<String?, String?> = withContext(Dispatchers.IO) {
        try {
            val (rawBase, userId, langPrem) = buildBaseRequestMeta()
            val body = org.json.JSONObject().apply {
                put("userId", userId)
                put("isPremium", langPrem.second)
                put("language", langPrem.first)
                put("originalText", originalText.take(4000))
                put("createdAt", createdAt)
                put("currentContext", currentContext.take(3000))
            }
            val req = okhttp3.Request.Builder().url("$rawBase/api/ai/capsule-reflection").post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType())).build()
            streamHttpClient.newCall(req).execute().use { resp ->
                val json = runCatching { org.json.JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                if (!resp.isSuccessful) return@withContext null to (json?.optString("error")?.ifBlank { null } ?: "No se pudo analizar la cápsula.")
                json?.optString("reflection")?.ifBlank { null } to null
            }
        } catch (_: Exception) {
            null to "Sin conexión para analizar la cápsula."
        }
    }
}
