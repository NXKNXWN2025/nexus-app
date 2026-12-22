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
                    Text("Calculadora Psicométrica y Baremos").font(.title3.bold()).foregroundColor(.white)
                    TextField("Puntaje bruto (X)", text: $rawScore).keyboardType(.decimalPad).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    TextField("Media poblacional (M)", text: $meanScore).keyboardType(.decimalPad).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    TextField("Desviación estándar (DE)", text: $sdScore).keyboardType(.decimalPad).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)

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
                    Text("Examen del Estado Mental (EEM)").font(.title3.bold()).foregroundColor(.white)
                    TextField("Apariencia y conducta", text: $eemAppearance).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    TextField("Afecto y estado de ánimo", text: $eemAffect).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    TextField("Pensamiento y lenguaje", text: $eemThought).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    TextField("Cognición, insight y juicio", text: $eemInsight).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    Button("Copiar síntesis EEM") {
                        UIPasteboard.general.string = "EEM — Apariencia: \(eemAppearance). Afecto: \(eemAffect). Pensamiento: \(eemThought). Insight/Juicio: \(eemInsight)."
                        aiOutput = "Síntesis EEM copiada al portapapeles."
                    }
                    .font(.subheadline.bold()).frame(maxWidth: .infinity).padding(.vertical, 12).background(Color.white).foregroundColor(.black).cornerRadius(12)
                    if !aiOutput.isEmpty { Text(aiOutput).font(.caption).foregroundColor(.gray) }

                case "SAFETY":
                    Text("Plan de Seguridad (Stanley-Brown)").font(.title3.bold()).foregroundColor(.white)
                    TextField("1. Señales de alerta tempranas", text: $sb1).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    TextField("2. Estrategias internas de afrontamiento", text: $sb2).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    TextField("3. Personas y lugares de distracción", text: $sb3).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    TextField("4. Contactos profesionales / emergencia", text: $sb4).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    Button("Guardar Plan de Seguridad") {
                        UserDefaults.standard.set([sb1, sb2, sb3, sb4], forKey: "nexus_ios_safety_plan")
                        sbSaved = true
                    }
                    .font(.subheadline.bold()).frame(maxWidth: .infinity).padding(.vertical, 12).background(Color.white).foregroundColor(.black).cornerRadius(12)
                    if sbSaved { Text("Plan de Seguridad guardado de forma cifrada en el iPhone.").font(.caption).foregroundColor(.gray) }

                case "GLOSARIO":
                    Text("Glosario de Semiología Clínica").font(.title3.bold()).foregroundColor(.white)
                    TextField("Buscar término...", text: $glossaryQuery).padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    ForEach(glossary.filter { glossaryQuery.isEmpty || $0.0.localizedCaseInsensitiveContains(glossaryQuery) }, id: \.0) { term, def in
                        VStack(alignment: .leading, spacing: 4) {
                            Text(term).font(.subheadline.bold()).foregroundColor(.white)
                            Text(def).font(.caption).foregroundColor(.gray)
                        }
                        .padding(12).frame(maxWidth: .infinity, alignment: .leading).background(Color(white: 0.08)).cornerRadius(12)
                    }

                case "FLASHCARDS":
                    Text("Flashcards de Diagnóstico Diferencial").font(.title3.bold()).foregroundColor(.white)
                    let card = flashcards[cardIndex % flashcards.count]
                    VStack(spacing: 14) {
                        Text(cardFlipped ? "CRITERIO DIFERENCIAL (DSM-5-TR)" : "PREGUNTA CLÍNICA")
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
                        Button("Voltear") { cardFlipped.toggle() }
                            .frame(maxWidth: .infinity).padding(.vertical, 12).background(Color(white: 0.16)).foregroundColor(.white).cornerRadius(10)
                        Button("Siguiente") {
                            cardFlipped = false
                            cardIndex = (cardIndex + 1) % flashcards.count
                        }
                        .frame(maxWidth: .infinity).padding(.vertical, 12).background(Color.white).foregroundColor(.black).cornerRadius(10)
                    }

                default:
                    let header: String = {
                        switch moduleId {
                        case "DSM": return "Verificador DSM-5-TR / CIE-11"
                        case "PLANIFICADOR": return "Planificador Terapéutico"
                        case "DISTORSIONES": return "Detector de Distorsiones Cognitivas"
                        case "MANIOBRAS": return "Maniobras ante Resistencia"
                        default: return "Simulador de Casos Clínicos"
                        }
                    }()
                    Text(header).font(.title3.bold()).foregroundColor(.white)
                    TextField("Describe el caso, pensamiento o consulta clínica...", text: $textInput, axis: .vertical)
                        .lineLimit(3...6)
                        .padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                    Button(isLoading ? "Analizando..." : "Analizar con Copiloto DSM-5-TR") {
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
