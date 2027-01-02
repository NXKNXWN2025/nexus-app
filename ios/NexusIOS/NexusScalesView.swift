import SwiftUI

struct ClinicalScaleDef: Identifiable {
    let id: String
    let name: String
    let subtitle: String
    let maxPerItem: Int
    let options: [String]
    let items: [String]
}

struct ScaleResultRecord: Identifiable, Codable {
    let id: UUID
    let scaleId: String
    let scaleName: String
    let patientName: String
    let score: Int
    let maxScore: Int
    let severity: String
    let hasRiskFlag: Bool
    let date: Date

    init(id: UUID = UUID(), scaleId: String, scaleName: String, patientName: String, score: Int, maxScore: Int, severity: String, hasRiskFlag: Bool, date: Date = Date()) {
        self.id = id
        self.scaleId = scaleId
        self.scaleName = scaleName
        self.patientName = patientName
        self.score = score
        self.maxScore = maxScore
        self.severity = severity
        self.hasRiskFlag = hasRiskFlag
        self.date = date
    }

    var percent: Int {
        guard maxScore > 0 else { return 0 }
        return Int((Double(score) / Double(maxScore)) * 100.0)
    }
}

let ALL_CLINICAL_SCALES: [ClinicalScaleDef] = [
    ClinicalScaleDef(
        id: "PHQ9",
        name: "PHQ-9",
        subtitle: "Depresión (DSM-5-TR / CIE-11)",
        maxPerItem: 3,
        options: ["0 · Nunca", "1 · Varios días", "2 · Más de la mitad", "3 · Casi todos los días"],
        items: [
            "1. Poco interés o placer en hacer cosas",
            "2. Sentirse decaído/a, deprimido/a o sin esperanza",
            "3. Dificultad para conciliar o mantener el sueño, o dormir demasiado",
            "4. Sentirse cansado/a o con poca energía",
            "5. Falta de apetito o comer en exceso",
            "6. Sentirse mal consigo mismo/a o sentir que es un fracaso",
            "7. Dificultad para concentrarse en actividades cotidianas",
            "8. Moverse o hablar muy lento, o inquietud motora observable",
            "9. Pensamientos de que estaría mejor muerto/a o de hacerse daño"
        ]
    ),
    ClinicalScaleDef(
        id: "GAD7",
        name: "GAD-7",
        subtitle: "Ansiedad Generalizada (DSM-5-TR)",
        maxPerItem: 3,
        options: ["0 · Nunca", "1 · Varios días", "2 · Más de la mitad", "3 · Casi todos los días"],
        items: [
            "1. Sentirse nervioso/a, ansioso/a o con los nervios de punta",
            "2. No poder dejar de preocuparse o controlar la preocupación",
            "3. Preocuparse demasiado por diferentes cosas",
            "4. Dificultad para relajarse",
            "5. Estar tan inquieto/a que es difícil quedarse sentado/a",
            "6. Irritabilidad o molestarse fácilmente",
            "7. Miedo como si algo terrible pudiera pasar"
        ]
    ),
    ClinicalScaleDef(
        id: "CSSRS",
        name: "C-SSRS",
        subtitle: "Cribado de Riesgo Suicida (Columbia)",
        maxPerItem: 1,
        options: ["0 · No", "1 · Sí"],
        items: [
            "1. ¿Ha deseado estar muerto/a o poder dormirse y no despertar?",
            "2. ¿Ha tenido realmente pensamientos de suicidarse?",
            "3. ¿Ha pensado en cómo podría llevarlo a cabo?",
            "4. ¿Ha tenido estos pensamientos con alguna intención de actuar?",
            "5. ¿Ha comenzado a elaborar detalles de un plan para quitarse la vida?",
            "6. ¿Alguna vez ha hecho algo o se ha preparado para terminar con su vida?"
        ]
    ),
    ClinicalScaleDef(
        id: "PCL5",
        name: "PCL-5",
        subtitle: "Estrés Postraumático (TEPT · DSM-5-TR)",
        maxPerItem: 4,
        options: ["0 · Nada", "1 · Un poco", "2 · Moderado", "3 · Bastante", "4 · Extremo"],
        items: [
            "1. Recuerdos repetidos, perturbadores e involuntarios del evento",
            "2. Sueños repetidos y perturbadores sobre el evento",
            "3. Sentir o actuar repentinamente como si el evento ocurriera de nuevo",
            "4. Evitar recuerdos, pensamientos o sentimientos relacionados",
            "5. Evitar recordatorios externos (lugares, personas, conversaciones)",
            "6. Creencias negativas persistentes sobre sí mismo o el mundo",
            "7. Estado de alerta constante o hipervigilancia",
            "8. Respuestas de sobresalto exageradas o dificultad para dormir"
        ]
    ),
    ClinicalScaleDef(
        id: "ISI",
        name: "ISI",
        subtitle: "Índice de Severidad del Insomnio",
        maxPerItem: 4,
        options: ["0 · Ninguna", "1 · Leve", "2 · Moderada", "3 · Grave", "4 · Muy grave"],
        items: [
            "1. Dificultad para conciliar el sueño",
            "2. Dificultad para mantenerse dormido/a",
            "3. Despertar demasiado temprano por la mañana",
            "4. Insatisfacción con el patrón de sueño actual",
            "5. Interferencia del sueño en el funcionamiento diario",
            "6. Grado en que otros notan el impacto en tu calidad de vida",
            "7. Nivel de preocupación actual por el problema de sueño"
        ]
    ),
    ClinicalScaleDef(
        id: "AUDIT",
        name: "AUDIT",
        subtitle: "Cribado de Consumo de Alcohol (OMS)",
        maxPerItem: 4,
        options: ["0 · Nunca", "1 · Mensual", "2 · 2-4/mes", "3 · 2-3/sem", "4 · 4+/sem"],
        items: [
            "1. Frecuencia con la que consume bebidas alcohólicas",
            "2. Cantidad habitual de bebidas en un día de consumo",
            "3. Frecuencia de consumo de 6 o más bebidas en una ocasión",
            "4. Incapacidad para detener el consumo una vez iniciado",
            "5. Incumplimiento de responsabilidades por causa del alcohol",
            "6. Sentimientos de culpa o preocupación de terceros por el consumo"
        ]
    ),
    ClinicalScaleDef(
        id: "ASRS",
        name: "ASRS-v1.1",
        subtitle: "Cribado TDAH en Adultos (OMS)",
        maxPerItem: 4,
        options: ["0 · Nunca", "1 · Rara vez", "2 · A veces", "3 · A menudo", "4 · Muy a menudo"],
        items: [
            "1. Dificultad para terminar los detalles finales de un proyecto",
            "2. Dificultad para ordenar tareas que requieren organización",
            "3. Dificultad para recordar citas u obligaciones",
            "4. Evitar o retrasar el inicio de tareas que exigen mucha concentración",
            "5. Mover o retorcer manos/pies al permanecer sentado mucho tiempo",
            "6. Sentirse excesivamente activo o impulsado a hacer cosas como un motor"
        ]
    )
]

func evaluateScale(scale: ClinicalScaleDef, answers: [Int]) -> (score: Int, maxScore: Int, severity: String, risk: Bool) {
    let total = answers.reduce(0, +)
    let maxScore = scale.items.count * scale.maxPerItem
    switch scale.id {
    case "PHQ9":
        let sev: String
        switch total {
        case 0...4: sev = "Mínima (0–4)"
        case 5...9: sev = "Leve (5–9)"
        case 10...14: sev = "Moderada (10–14)"
        case 15...19: sev = "Moderadamente grave (15–19)"
        default: sev = "Grave (20–27)"
        }
        return (total, maxScore, sev, (answers.count > 8 && answers[8] > 0) || total >= 20)
    case "GAD7":
        let sev: String
        switch total {
        case 0...4: sev = "Mínima (0–4)"
        case 5...9: sev = "Leve (5–9)"
        case 10...14: sev = "Moderada (10–14)"
        default: sev = "Grave (15–21)"
        }
        return (total, maxScore, sev, total >= 15)
    case "CSSRS":
        let high = answers.dropFirst(2).contains(where: { $0 > 0 })
        let sev = total == 0 ? "Sin indicadores en cribado" : (high ? "Riesgo alto — Activar Plan de Seguridad" : "Ideación pasiva — Evaluación clínica")
        return (total, maxScore, sev, total > 0)
    case "ISI":
        let sev: String
        switch total {
        case 0...7: sev = "Sin insomnio clínico (0–7)"
        case 8...14: sev = "Insomnio subumbral (8–14)"
        case 15...21: sev = "Insomnio clínico moderado (15–21)"
        default: sev = "Insomnio clínico grave (22–28)"
        }
        return (total, maxScore, sev, total >= 22)
    case "ASRS":
        let positive = answers.filter { $0 >= 2 }.count
        let sev = positive >= 4 ? "Cribado positivo (\(positive)/6 ítems) — Evaluar TDAH" : "Bajo umbral (\(positive)/6 ítems)"
        return (total, maxScore, sev, false)
    default:
        let pct = maxScore > 0 ? Int((Double(total) / Double(maxScore)) * 100.0) : 0
        let sev = pct < 25 ? "Bajo (\(pct)%)" : (pct < 55 ? "Moderado (\(pct)%)" : "Elevado (\(pct)%)")
        return (total, maxScore, sev, pct >= 65)
    }
}

struct NexusScalesView: View {
    @EnvironmentObject var api: NexusAPIClient
    @State private var selectedScale: ClinicalScaleDef = ALL_CLINICAL_SCALES[0]
    @State private var answers: [Int] = Array(repeating: 0, count: 9)
    @State private var patientName = ""
    @State private var consentAccepted = false
    @State private var savedBanner = ""

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(ALL_CLINICAL_SCALES) { scale in
                            Button(action: {
                                selectedScale = scale
                                answers = Array(repeating: 0, count: scale.items.count)
                                savedBanner = ""
                            }) {
                                Text(scale.name)
                                    .font(.caption.bold())
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 8)
                                    .background(selectedScale.id == scale.id ? Color.white : Color(white: 0.12))
                                    .foregroundColor(selectedScale.id == scale.id ? .black : .white)
                                    .cornerRadius(10)
                            }
                        }
                    }
                }

                VStack(alignment: .leading, spacing: 6) {
                    Text(selectedScale.name).font(.title3.bold()).foregroundColor(.white)
                    Text(selectedScale.subtitle).font(.caption).foregroundColor(.gray)
                }

                TextField(tr(api.appLanguage, "Nombre del paciente / evaluado", "Patient / examinee name", "Patientenname", "Nom du patient", "Nome do paciente", "Nome del paziente"), text: $patientName)
                    .padding(12)
                    .background(Color(white: 0.12))
                    .cornerRadius(10)
                    .foregroundColor(.white)

                Toggle(isOn: $consentAccepted) {
                    Text(tr(api.appLanguage, "Consentimiento informado: el evaluado autoriza esta escala con fines orientativos/clínicos.", "Informed consent: the examinee authorizes this scale for guidance/clinical purposes.", "Einwilligung: Der Patient stimmt dieser Skala zu.", "Consentement éclairé : le patient autorise cette échelle.", "Consentimento informado: o avaliado autoriza esta escala.", "Consenso informato: il paziente autorizza questa scala."))
                        .font(.caption)
                        .foregroundColor(Color(white: 0.8))
                }
                .tint(.white)

                if consentAccepted {
                    ForEach(0..<selectedScale.items.count, id: \.self) { idx in
                        VStack(alignment: .leading, spacing: 8) {
                            Text(selectedScale.items[idx])
                                .font(.subheadline)
                                .foregroundColor(.white)
                            Picker("", selection: Binding(
                                get: { idx < answers.count ? answers[idx] : 0 },
                                set: { if idx < answers.count { answers[idx] = $0 } }
                            )) {
                                ForEach(0...selectedScale.maxPerItem, id: \.self) { val in
                                    Text("\(val)").tag(val)
                                }
                            }
                            .pickerStyle(.segmented)
                        }
                        .padding(12)
                        .background(Color(white: 0.09))
                        .cornerRadius(12)
                    }

                    let res = evaluateScale(scale: selectedScale, answers: answers)
                    VStack(alignment: .leading, spacing: 6) {
                        Text("\(tr(api.appLanguage, "Resultado", "Result", "Ergebnis", "Résultat", "Resultado", "Risultato")): \(res.score) / \(res.maxScore) · \(res.severity)")
                            .font(.subheadline.bold())
                            .foregroundColor(.white)
                        if res.risk {
                            Text(tr(api.appLanguage, "Alerta clínica: indicador de atención prioritaria. Revisar Plan de Seguridad (Stanley-Brown).", "Clinical alert: priority attention indicator. Review Safety Plan (Stanley-Brown).", "Klinischer Hinweis: Sicherheitsplan prüfen (Stanley-Brown).", "Alerte clinique : vérifier le Plan de Sécurité.", "Alerta clínico: revisar Plano de Segurança.", "Allerta clinica: rivedere Piano di Sicurezza."))
                                .font(.caption.bold())
                                .foregroundColor(.red)
                        }
                        Text(tr(api.appLanguage, "Interpretación sujeta a criterio clínico profesional (DSM-5-TR / CIE-11).", "Interpretation subject to professional clinical judgment (DSM-5-TR / ICD-11).", "Interpretation unterliegt klinischer Beurteilung (DSM-5-TR / ICD-11).", "Interprétation soumise au jugement clinique.", "Interpretação sujeita a critério clínico profissional.", "Interpretazione soggetta a giudizio clinico."))
                            .font(.caption2)
                            .foregroundColor(.gray)
                    }
                    .padding(14)
                    .background(Color(white: 0.12))
                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(res.risk ? Color.red : Color.white, lineWidth: 1))
                    .cornerRadius(12)

                    Button(action: {
                        let rec = ScaleResultRecord(
                            scaleId: selectedScale.id,
                            scaleName: selectedScale.name,
                            patientName: patientName.trimmingCharacters(in: .whitespaces).isEmpty ? "Paciente" : patientName.trimmingCharacters(in: .whitespaces),
                            score: res.score,
                            maxScore: res.maxScore,
                            severity: res.severity,
                            hasRiskFlag: res.risk
                        )
                        var all = NexusClinicalStore.loadScaleResults()
                        all.insert(rec, at: 0)
                        NexusClinicalStore.saveScaleResults(all)
                        savedBanner = tr(api.appLanguage, "Evaluación \(selectedScale.name) guardada en el historial clínico.", "\(selectedScale.name) assessment saved to clinical history.", "\(selectedScale.name)-Auswertung gespeichert.", "Évaluation \(selectedScale.name) enregistrée.", "Avaliação \(selectedScale.name) salva.", "Valutazione \(selectedScale.name) salvata.")
                    }) {
                        Text(tr(api.appLanguage, "Guardar evaluación en expediente", "Save assessment to record", "Auswertung in Akte speichern", "Enregistrer dans le dossier", "Salvar avaliação no prontuário", "Salva in cartella"))
                            .font(.subheadline.bold())
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 13)
                            .background(Color.white)
                            .foregroundColor(.black)
                            .cornerRadius(12)
                    }

                    if !savedBanner.isEmpty {
                        Text(savedBanner).font(.caption).foregroundColor(.white)
                    }
                }

                // Comparador de evolución clínica para la escala seleccionada
                let scaleHistory = NexusClinicalStore.loadScaleResults().filter { $0.scaleId == selectedScale.id }
                if scaleHistory.count >= 2, let latest = scaleHistory.first, let earliest = scaleHistory.last {
                    let delta = latest.score - earliest.score
                    let deltaText = delta < 0 ? "\(delta) pts · Mejoría" : (delta > 0 ? "+\(delta) pts · Incremento" : "Sin cambio")
                    VStack(alignment: .leading, spacing: 10) {
                        HStack {
                            Text(tr(api.appLanguage, "EVOLUCIÓN · \(selectedScale.name)", "PROGRESS · \(selectedScale.name)"))
                                .font(.caption2.bold())
                                .tracking(1)
                                .foregroundColor(.gray)
                            Spacer()
                            Text(deltaText)
                                .font(.caption2.bold())
                                .foregroundColor(delta <= 0 ? .white : .orange)
                                .padding(.horizontal, 8)
                                .padding(.vertical, 3)
                                .background(Color.white.opacity(0.10))
                                .cornerRadius(6)
                        }
                        HStack(spacing: 12) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(tr(api.appLanguage, "Inicial", "Baseline")).font(.caption2).foregroundColor(.gray)
                                Text("\(earliest.score)/\(earliest.maxScore)").font(.headline).foregroundColor(.white.opacity(0.75))
                                Text(earliest.severity).font(.caption2).foregroundColor(.gray)
                            }
                            Spacer()
                            Image(systemName: "arrow.right")
                                .font(.caption.bold())
                                .foregroundColor(.white.opacity(0.45))
                            Spacer()
                            VStack(alignment: .trailing, spacing: 2) {
                                Text(tr(api.appLanguage, "Actual", "Latest")).font(.caption2).foregroundColor(.gray)
                                Text("\(latest.score)/\(latest.maxScore)").font(.headline).foregroundColor(.white)
                                Text(latest.severity).font(.caption2).foregroundColor(.white.opacity(0.8))
                            }
                        }
                    }
                    .padding(14)
                    .background(Color(white: 0.09))
                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.white.opacity(0.14), lineWidth: 0.9))
                    .cornerRadius(12)
                }
            }
            .padding()
        }
        .background(Color.black)
        .navigationTitle(tr(api.appLanguage, "Escalas Oficiales (7)", "Official Scales (7)", "Offizielle Skalen (7)", "Échelles Officielles (7)", "Escalas Oficiais (7)", "Scale Ufficiali (7)"))
    }
}
