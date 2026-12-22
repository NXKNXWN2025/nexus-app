import SwiftUI

struct NexusProExtraModulesView: View {
    let moduleId: String
    @EnvironmentObject var api: NexusAPIClient

    // Baremos
    @State private var rawScore = ""
    @State private var meanScore = "50"
    @State private var sdScore = "10"

    // EEM
    @State private var eemAppearance = "Adecuada, colaboradora"
    @State private var eemAffect = "Eutímico, congruente"
    @State private var eemThought = "Lógico, coherente"
    @State private var eemInsight = "Conservado"

    // Plan de Seguridad (Stanley-Brown)
    @State private var sb1 = ""
    @State private var sb2 = ""
    @State private var sb3 = ""
    @State private var sb4 = ""
    @State private var sbSaved = false

    // Glosario & Flashcards
    @State private var glossaryQuery = ""
    @State private var cardIndex = 0
    @State private var cardFlipped = false

    // Distorsiones / Casos IA
    @State private var textInput = ""
    @State private var aiOutput = ""
    @State private var isLoading = false

    private let glossary: [(String, String)] = [
        ("Abulia", "Disminución marcada o ausencia de voluntad e iniciativa para iniciar conductas dirigidas a metas."),
        ("Afecto aplanado", "Reducción severa en la intensidad de la expresión emocional observable."),
        ("Anhedonia", "Incapacidad o disminución notable para experimentar placer en actividades antes gratificantes."),
        ("Despersonalización", "Experiencia persistente de distanciamiento o de ser un observador externo de sí mismo."),
        ("Eutimia", "Estado de ánimo normal, estable y proporcional al contexto."),
        ("Hipervigilancia", "Estado aumentado de alerta y rastreo constante ante posibles amenazas."),
        ("Insight", "Grado de conciencia y comprensión que tiene el paciente sobre su estado emocional o clínico."),
        ("Labilidad afectiva", "Cambios rápidos, bruscos y desproporcionados en el tono emocional."),
        ("Rumiación", "Pensamiento repetitivo y pasivo centrado en el malestar, sus causas y consecuencias.")
    ]

    private let flashcards: [(String, String)] = [
        ("Depresión Mayor vs. Duelo (DSM-5-TR)", "En el duelo predominan sentimientos de vacío y pérdida en oleadas; en el EDM persiste el ánimo deprimido, anhedonia generalizada e inutilidad global."),
        ("TAG vs. Trastorno de Pánico", "En TAG la preocupación es crónica y multifocal (≥6 meses); en Pánico hay crisis súbitas con pico en minutos y miedo a nuevas crisis."),
        ("Bipolar I vs. Bipolar II", "Bipolar I requiere al menos un episodio maníaco completo (≥7 días u hospitalización); Bipolar II requiere hipomanía (≥4 días) + episodio depresivo mayor."),
        ("TEPT vs. Trastorno de Estrés Agudo", "Estrés Agudo dura de 3 días a 1 mes tras el trauma; el TEPT se diagnostica cuando los síntomas persisten más de 1 mes.")
    ]

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                switch moduleId {
                case "BAREMOS":
                    Text(tr(api.appLanguage, "Calculadora Psicométrica y Baremos", "Psychometric & Norms Calculator", "Psychometrischer Rechner", "Calculateur Psychométrique", "Calculadora Psicométrica", "Calcolatore Psicometrico")).font(.title3.bold()).foregroundColor(.white)
                    TextField(tr(api.appLanguage, "Puntaje bruto (X)", "Raw score (X)", "Rohwert (X)", "Score brut (X)", "Pontuação bruta (X)", "Punteggio grezzo (X)"), text: $rawScore).keyboardType(.decimalPad).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    TextField(tr(api.appLanguage, "Media poblacional (M)", "Population mean (M)", "Mittelwert (M)", "Moyenne (M)", "Média (M)", "Media (M)"), text: $meanScore).keyboardType(.decimalPad).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    TextField(tr(api.appLanguage, "Desviación estándar (DE)", "Standard deviation (SD)", "Standardabweichung (SD)", "Écart-type (ET)", "Desvio padrão (DP)", "Deviazione standard (DS)"), text: $sdScore).keyboardType(.decimalPad).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)

                    if let x = Double(rawScore.replacingOccurrences(of: ",", with: ".")),
                       let m = Double(meanScore.replacingOccurrences(of: ",", with: ".")),
                       let sd = Double(sdScore.replacingOccurrences(of: ",", with: ".")), sd > 0 {
                        let z = (x - m) / sd
                        let t = 50.0 + 10.0 * z
                        let pct = Int((0.5 * (1.0 + erf(z / sqrt(2.0)))) * 100.0)
                        VStack(alignment: .leading, spacing: 6) {
                            Text(String(format: "Puntaje Z: %.2f", z)).font(.headline).foregroundColor(.white)
                            Text(String(format: "Puntaje T: %.1f", t)).font(.subheadline).foregroundColor(.white)
                            Text("Percentil estimado: P\(max(1, min(99, pct)))").font(.subheadline).foregroundColor(.gray)
                        }
                        .padding(14).frame(maxWidth: .infinity, alignment: .leading).background(Color(white: 0.1)).cornerRadius(12)
                    }

                case "EEM":
                    Text(tr(api.appLanguage, "Examen del Estado Mental (EEM)", "Mental Status Exam (MSE)", "Psychischer Befund (MSE)", "Examen de l'État Mental", "Exame do Estado Mental", "Esame dello Stato Mentale")).font(.title3.bold()).foregroundColor(.white)
                    TextField(tr(api.appLanguage, "Apariencia y conducta", "Appearance & behavior", "Erscheinung & Verhalten", "Apparence et comportement", "Aparência e conduta", "Aspetto e condotta"), text: $eemAppearance).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    TextField(tr(api.appLanguage, "Afecto y estado de ánimo", "Affect & mood", "Affekt & Stimmung", "Affect et humeur", "Afeto e humor", "Affetto e umore"), text: $eemAffect).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    TextField(tr(api.appLanguage, "Pensamiento y lenguaje", "Thought & speech", "Denken & Sprache", "Pensée et langage", "Pensamento e linguagem", "Pensiero e linguaggio"), text: $eemThought).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    TextField(tr(api.appLanguage, "Cognición, insight y juicio", "Cognition, insight & judgment", "Kognition, Einsicht & Urteil", "Cognition, insight et jugement", "Cognição, insight e juízo", "Cognizione, insight e giudizio"), text: $eemInsight).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    Button(tr(api.appLanguage, "Copiar síntesis EEM", "Copy MSE summary", "Befund kopieren", "Copier la synthèse", "Copiar síntese", "Copia sintesi")) {
                        UIPasteboard.general.string = "EEM — Apariencia: \(eemAppearance). Afecto: \(eemAffect). Pensamiento: \(eemThought). Insight/Juicio: \(eemInsight)."
                        aiOutput = "Síntesis EEM copiada al portapapeles."
                    }
                    .font(.subheadline.bold()).frame(maxWidth: .infinity).padding(.vertical, 12).background(Color.white).foregroundColor(.black).cornerRadius(12)
                    if !aiOutput.isEmpty { Text(aiOutput).font(.caption).foregroundColor(.gray) }

                case "SAFETY":
                    Text(tr(api.appLanguage, "Plan de Seguridad (Stanley-Brown)", "Safety Plan (Stanley-Brown)", "Sicherheitsplan (Stanley-Brown)", "Plan de Sécurité (Stanley-Brown)", "Plano de Segurança (Stanley-Brown)", "Piano di Sicurezza (Stanley-Brown)")).font(.title3.bold()).foregroundColor(.white)
                    TextField(tr(api.appLanguage, "1. Señales de alerta tempranas", "1. Early warning signs", "1. Frühwarnzeichen", "1. Signaux d'alerte", "1. Sinais de alerta", "1. Segnali di allarme"), text: $sb1).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    TextField(tr(api.appLanguage, "2. Estrategias internas de afrontamiento", "2. Internal coping strategies", "2. Eigene Bewältigungsstrategien", "2. Stratégies internes", "2. Estratégias internas", "2. Strategie interne"), text: $sb2).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    TextField(tr(api.appLanguage, "3. Personas y lugares de distracción", "3. People & places for distraction", "3. Menschen & Orte zur Ablenkung", "3. Personnes et lieux", "3. Pessoas e lugares", "3. Persone e luoghi"), text: $sb3).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    TextField(tr(api.appLanguage, "4. Contactos profesionales / emergencia", "4. Professional / emergency contacts", "4. Fach- / Notfallkontakte", "4. Contacts d'urgence", "4. Contatos de emergência", "4. Contatti di emergenza"), text: $sb4).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    Button(tr(api.appLanguage, "Guardar Plan de Seguridad", "Save Safety Plan", "Sicherheitsplan speichern", "Enregistrer le Plan", "Salvar Plano", "Salva Piano")) {
                        UserDefaults.standard.set([sb1, sb2, sb3, sb4], forKey: "nexus_ios_safety_plan")
                        sbSaved = true
                    }
                    .font(.subheadline.bold()).frame(maxWidth: .infinity).padding(.vertical, 12).background(Color.white).foregroundColor(.black).cornerRadius(12)
                    if sbSaved { Text(tr(api.appLanguage, "Plan de Seguridad guardado en el iPhone.", "Safety Plan saved on this iPhone.", "Sicherheitsplan gespeichert.", "Plan enregistré.", "Plano salvo.", "Piano salvato.")).font(.caption).foregroundColor(.gray) }

                case "GLOSARIO":
                    Text(tr(api.appLanguage, "Glosario de Semiología Clínica", "Clinical Semiology Glossary", "Klinisches Glossar", "Glossaire Clinique", "Glossário Clínico", "Glossario Clinico")).font(.title3.bold()).foregroundColor(.white)
                    TextField(tr(api.appLanguage, "Buscar término...", "Search term...", "Begriff suchen...", "Rechercher...", "Buscar termo...", "Cerca termine..."), text: $glossaryQuery).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    ForEach(glossary.filter { glossaryQuery.isEmpty || $0.0.localizedCaseInsensitiveContains(glossaryQuery) }, id: \.0) { term, def in
                        VStack(alignment: .leading, spacing: 4) {
                            Text(term).font(.subheadline.bold()).foregroundColor(.white)
                            Text(def).font(.caption).foregroundColor(.gray)
                        }
                        .padding(12).frame(maxWidth: .infinity, alignment: .leading).background(Color(white: 0.08)).cornerRadius(12)
                    }

                case "FLASHCARDS":
                    Text(tr(api.appLanguage, "Flashcards de Diagnóstico Diferencial", "Differential Diagnosis Flashcards", "Karteikarten Differenzialdiagnose", "Cartes de Diagnostic Différentiel", "Flashcards de Diagnóstico Diferencial", "Flashcard di Diagnosi Differenziale")).font(.title3.bold()).foregroundColor(.white)
                    let card = flashcards[cardIndex % flashcards.count]
                    VStack(spacing: 14) {
                        Text(cardFlipped ? tr(api.appLanguage, "CRITERIO DIFERENCIAL (DSM-5-TR)", "DIFFERENTIAL CRITERION (DSM-5-TR)", "DIFFERENZIALKRITERIUM", "CRITÈRE DIFFÉRENTIEL", "CRITÉRIO DIFERENCIAL", "CRITERIO DIFFERENZIALE") : tr(api.appLanguage, "PREGUNTA CLÍNICA", "CLINICAL QUESTION", "KLINISCHE FRAGE", "QUESTION CLINIQUE", "PERGUNTA CLÍNICA", "DOMANDA CLINICA"))
                            .font(.caption2.bold()).tracking(1.2).foregroundColor(.gray)
                        Text(cardFlipped ? card.1 : card.0)
                            .font(.body.bold()).foregroundColor(.white).multilineTextAlignment(.center)
                    }
                    .frame(maxWidth: .infinity, minHeight: 190)
                    .padding(20)
                    .background(Color(white: 0.1))
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color.white, lineWidth: 1))
                    .cornerRadius(16)
                    .onTapGesture { cardFlipped.toggle() }

                    HStack(spacing: 10) {
                        Button(tr(api.appLanguage, "Voltear", "Flip", "Umdrehen", "Retourner", "Virar", "Gira")) { cardFlipped.toggle() }
                            .frame(maxWidth: .infinity).padding(.vertical, 12).background(Color(white: 0.16)).foregroundColor(.white).cornerRadius(10)
                        Button(tr(api.appLanguage, "Siguiente", "Next", "Weiter", "Suivant", "Próximo", "Avanti")) {
                            cardFlipped = false
                            cardIndex = (cardIndex + 1) % flashcards.count
                        }
                        .frame(maxWidth: .infinity).padding(.vertical, 12).background(Color.white).foregroundColor(.black).cornerRadius(10)
                    }

                default:
                    let header: String = {
                        switch moduleId {
                        case "DSM": return tr(api.appLanguage, "Verificador DSM-5-TR / CIE-11", "DSM-5-TR / ICD-11 Checker", "DSM-5-TR / ICD-11 Prüfer", "Vérificateur DSM-5-TR / CIM-11", "Verificador DSM-5-TR / CID-11", "Verifica DSM-5-TR / ICD-11")
                        case "PLANIFICADOR": return tr(api.appLanguage, "Planificador Terapéutico", "Treatment Planner", "Therapieplaner", "Planificateur Thérapeutique", "Planejador Terapêutico", "Pianificatore Terapeutico")
                        case "DISTORSIONES": return tr(api.appLanguage, "Detector de Distorsiones Cognitivas", "Cognitive Distortion Detector", "Kognitive Verzerrungen", "Détecteur de Distorsions", "Detector de Distorções", "Rilevatore di Distorsioni")
                        case "MANIOBRAS": return tr(api.appLanguage, "Maniobras ante Resistencia", "Resistance Strategies", "Umgang mit Widerstand", "Stratégies de Résistance", "Estratégias de Resistência", "Strategie di Resistenza")
                        default: return tr(api.appLanguage, "Simulador de Casos Clínicos", "Clinical Case Simulator", "Fallsimulator", "Simulateur Clinique", "Simulador de Casos", "Simulatore Clinico")
                        }
                    }()
                    Text(header).font(.title3.bold()).foregroundColor(.white)
                    TextField(tr(api.appLanguage, "Describe el caso, pensamiento o consulta clínica...", "Describe the case, thought, or clinical query...", "Fall oder Frage beschreiben...", "Décrivez le cas clinique...", "Descreva o caso clínico...", "Descrivi il caso clinico..."), text: $textInput, axis: .vertical)
                        .lineLimit(3...6)
                        .padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    Button(isLoading ? tr(api.appLanguage, "Analizando...", "Analyzing...", "Analysiere...", "Analyse...", "Analisando...", "Analisi...") : tr(api.appLanguage, "Analizar con Copiloto DSM-5-TR", "Analyze with DSM-5-TR Copilot", "Mit Kopilot analysieren", "Analyser avec le Copilote", "Analisar com Copiloto", "Analizza con Copilota")) {
                        isLoading = true
                        let prompt = "Módulo: \(header). Responde de forma estructurada, ética y basada en evidencia (DSM-5-TR / CIE-11) sobre: \(textInput)"
                        Task {
                            let res = await api.sendChatMessage(prompt, isProfessional: true)
                            await MainActor.run { aiOutput = res; isLoading = false }
                        }
                    }
                    .disabled(isLoading || textInput.trimmingCharacters(in: .whitespaces).isEmpty)
                    .font(.subheadline.bold()).frame(maxWidth: .infinity).padding(.vertical, 12).background(Color.white).foregroundColor(.black).cornerRadius(12)

                    if !aiOutput.isEmpty {
                        Text(aiOutput).font(.subheadline).foregroundColor(Color(white: 0.9)).padding(14).background(Color(white: 0.09)).cornerRadius(12)
                    }
                }
            }
            .padding()
        }
        .background(Color.black)
        .onAppear {
            if moduleId == "SAFETY", let saved = UserDefaults.standard.stringArray(forKey: "nexus_ios_safety_plan"), saved.count >= 4 {
                sb1 = saved[0]
                sb2 = saved[1]
                sb3 = saved[2]
                sb4 = saved[3]
            }
        }
    }
}
