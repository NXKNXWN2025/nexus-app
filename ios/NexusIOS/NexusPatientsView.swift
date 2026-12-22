import SwiftUI
import UIKit

struct PatientNoteItem: Identifiable, Codable {
    let id: UUID
    let type: String // SOAP, EEM, PLAN
    let title: String
    let s: String
    let o: String
    let a: String
    let p: String
    let date: Date

    init(id: UUID = UUID(), type: String, title: String, s: String, o: String, a: String, p: String, date: Date = Date()) {
        self.id = id
        self.type = type
        self.title = title
        self.s = s
        self.o = o
        self.a = a
        self.p = p
        self.date = date
    }
}

struct PatientAppointmentItem: Identifiable, Codable {
    let id: UUID
    let dateText: String
    let phone: String
    let notes: String
    var attendance: String
    var paid: Bool
    var fee: String

    init(id: UUID = UUID(), dateText: String, phone: String, notes: String, attendance: String = "Programada", paid: Bool = false, fee: String = "") {
        self.id = id
        self.dateText = dateText
        self.phone = phone
        self.notes = notes
        self.attendance = attendance
        self.paid = paid
        self.fee = fee
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        dateText = try c.decodeIfPresent(String.self, forKey: .dateText) ?? ""
        phone = try c.decodeIfPresent(String.self, forKey: .phone) ?? ""
        notes = try c.decodeIfPresent(String.self, forKey: .notes) ?? ""
        attendance = try c.decodeIfPresent(String.self, forKey: .attendance) ?? "Programada"
        paid = try c.decodeIfPresent(Bool.self, forKey: .paid) ?? false
        fee = try c.decodeIfPresent(String.self, forKey: .fee) ?? ""
    }
}

struct PatientRecordItem: Identifiable, Codable {
    let id: UUID
    var fullName: String
    var documentId: String
    var age: String
    var sex: String
    var reason: String
    var hypothesis: String
    var history: String
    var familyNetwork: String
    var protectiveFactors: String
    var triggers: String
    var notes: [PatientNoteItem]
    var appointments: [PatientAppointmentItem]

    init(id: UUID = UUID(), fullName: String, documentId: String = "", age: String = "", sex: String = "", reason: String = "", hypothesis: String = "", history: String = "", familyNetwork: String = "", protectiveFactors: String = "", triggers: String = "", notes: [PatientNoteItem] = [], appointments: [PatientAppointmentItem] = []) {
        self.id = id
        self.fullName = fullName
        self.documentId = documentId
        self.age = age
        self.sex = sex
        self.reason = reason
        self.hypothesis = hypothesis
        self.history = history
        self.familyNetwork = familyNetwork
        self.protectiveFactors = protectiveFactors
        self.triggers = triggers
        self.notes = notes
        self.appointments = appointments
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        fullName = try c.decodeIfPresent(String.self, forKey: .fullName) ?? ""
        documentId = try c.decodeIfPresent(String.self, forKey: .documentId) ?? ""
        age = try c.decodeIfPresent(String.self, forKey: .age) ?? ""
        sex = try c.decodeIfPresent(String.self, forKey: .sex) ?? ""
        reason = try c.decodeIfPresent(String.self, forKey: .reason) ?? ""
        hypothesis = try c.decodeIfPresent(String.self, forKey: .hypothesis) ?? ""
        history = try c.decodeIfPresent(String.self, forKey: .history) ?? ""
        familyNetwork = try c.decodeIfPresent(String.self, forKey: .familyNetwork) ?? ""
        protectiveFactors = try c.decodeIfPresent(String.self, forKey: .protectiveFactors) ?? ""
        triggers = try c.decodeIfPresent(String.self, forKey: .triggers) ?? ""
        notes = try c.decodeIfPresent([PatientNoteItem].self, forKey: .notes) ?? []
        appointments = try c.decodeIfPresent([PatientAppointmentItem].self, forKey: .appointments) ?? []
    }
}

enum NexusClinicalStore {
    static func loadPatients() -> [PatientRecordItem] {
        guard let data = UserDefaults.standard.data(forKey: "nexus_ios_patients"),
              let list = try? JSONDecoder().decode([PatientRecordItem].self, from: data) else { return [] }
        return list
    }

    static func savePatients(_ list: [PatientRecordItem]) {
        if let data = try? JSONEncoder().encode(list) {
            UserDefaults.standard.set(data, forKey: "nexus_ios_patients")
        }
    }

    static func loadScaleResults() -> [ScaleResultRecord] {
        guard let data = UserDefaults.standard.data(forKey: "nexus_ios_scale_results"),
              let list = try? JSONDecoder().decode([ScaleResultRecord].self, from: data) else { return [] }
        return list
    }

    static func saveScaleResults(_ list: [ScaleResultRecord]) {
        if let data = try? JSONEncoder().encode(list) {
            UserDefaults.standard.set(data, forKey: "nexus_ios_scale_results")
        }
    }
}

struct NexusPatientsView: View {
    @EnvironmentObject var api: NexusAPIClient
    @State private var patients: [PatientRecordItem] = []
    @State private var search = ""
    @State private var showNewPatient = false

    @State private var newName = ""
    @State private var newDoc = ""
    @State private var newAge = ""
    @State private var newReason = ""
    @State private var newHypothesis = ""

    private var filtered: [PatientRecordItem] {
        if search.trimmingCharacters(in: .whitespaces).isEmpty { return patients }
        return patients.filter {
            $0.fullName.localizedCaseInsensitiveContains(search) ||
            $0.documentId.localizedCaseInsensitiveContains(search) ||
            $0.hypothesis.localizedCaseInsensitiveContains(search)
        }
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                HStack {
                    TextField(tr(api.appLanguage, "Buscar paciente o diagnóstico...", "Search patient or diagnosis...", "Patient oder Diagnose suchen...", "Rechercher un patient...", "Buscar paciente ou diagnóstico...", "Cerca paziente o diagnosi..."), text: $search)
                        .padding(11)
                        .background(Color(white: 0.12))
                        .cornerRadius(10)
                        .foregroundColor(.white)

                    Button(action: { showNewPatient = true }) {
                        Text(tr(api.appLanguage, "+ Nuevo", "+ New", "+ Neu", "+ Nouveau", "+ Novo", "+ Nuovo"))
                            .font(.caption.bold())
                            .padding(.horizontal, 14)
                            .padding(.vertical, 11)
                            .background(Color.white)
                            .foregroundColor(.black)
                            .cornerRadius(10)
                    }
                }

                if filtered.isEmpty {
                    VStack(spacing: 8) {
                        Image(systemName: "folder.badge.person.crop")
                            .font(.largeTitle)
                            .foregroundColor(.gray)
                        Text(tr(api.appLanguage, "Sin expedientes registrados", "No patient records yet", "Keine Patientenakten", "Aucun dossier patient", "Nenhum prontuário cadastrado", "Nessuna cartella paziente"))
                            .font(.headline)
                            .foregroundColor(.white)
                        Text(tr(api.appLanguage, "Crea historias clínicas con notas SOAP, EEM, citas, análisis ético de evolución y exportación en PDF.", "Create clinical records with SOAP notes, MSE, appointments, evolution analysis, and PDF export.", "Erstelle klinische Akten mit SOAP-Notizen, EEM, Terminen, Verlauf und PDF-Export.", "Créez des dossiers avec notes SOAP, EEM, rendez-vous, suivi et export PDF.", "Crie prontuários com notas SOAP, EEM, consultas, análise de evolução e PDF.", "Crea cartelle con note SOAP, EEM, appuntamenti, evoluzione e PDF."))
                            .font(.caption)
                            .foregroundColor(.gray)
                            .multilineTextAlignment(.center)
                    }
                    .padding(.vertical, 50)
                } else {
                    ForEach(filtered) { p in
                        NavigationLink(destination: PatientDetailView(patient: p, onUpdate: { updated in
                            if let idx = patients.firstIndex(where: { $0.id == updated.id }) {
                                patients[idx] = updated
                                NexusClinicalStore.savePatients(patients)
                            }
                        })) {
                            HStack {
                                VStack(alignment: .leading, spacing: 4) {
                                    Text(p.fullName).font(.headline).foregroundColor(.white)
                                    Text(p.hypothesis.isEmpty ? tr(api.appLanguage, "En evaluación clínica", "Under clinical evaluation", "In klinischer Evaluation", "En évaluation clinique", "Em avaliação clínica", "In valutazione clinica") : p.hypothesis)
                                        .font(.caption)
                                        .foregroundColor(.gray)
                                    Text("\(p.notes.count) \(tr(api.appLanguage, "notas", "notes", "Notizen", "notes", "notas", "note")) · \(p.appointments.count) \(tr(api.appLanguage, "citas", "appointments", "Termine", "rendez-vous", "consultas", "appuntamenti"))")
                                        .font(.caption2)
                                        .foregroundColor(.gray)
                                }
                                Spacer()
                                Image(systemName: "chevron.right").foregroundColor(.gray)
                            }
                            .padding(14)
                            .background(Color(white: 0.08))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(white: 0.18), lineWidth: 1))
                            .cornerRadius(14)
                        }
                    }
                }
            }
            .padding()
        }
        .background(Color.black)
        .navigationTitle(tr(api.appLanguage, "Pacientes", "Patients", "Patienten", "Patients", "Pacientes", "Pazienti"))
        .onAppear { patients = NexusClinicalStore.loadPatients() }
        .sheet(isPresented: $showNewPatient) {
            NavigationStack {
                Form {
                    TextField(tr(api.appLanguage, "Nombre completo *", "Full name *", "Vollständiger Name *", "Nom complet *", "Nome completo *", "Nome completo *"), text: $newName)
                    TextField(tr(api.appLanguage, "Documento / Cédula", "ID / Document", "Ausweis / ID", "Pièce d'identité", "Documento / CPF", "Documento / ID"), text: $newDoc)
                    TextField(tr(api.appLanguage, "Edad", "Age", "Alter", "Âge", "Idade", "Età"), text: $newAge).keyboardType(.numberPad)
                    TextField(tr(api.appLanguage, "Motivo de consulta", "Presenting complaint", "Beratungsanlass", "Motif de consultation", "Queixa principal", "Motivo della visita"), text: $newReason)
                    TextField(tr(api.appLanguage, "Impresión provisional (DSM-5-TR / CIE-11)", "Provisional impression (DSM-5-TR / ICD-11)", "Vorläufiger Eindruck (DSM-5-TR / ICD-11)", "Impression provisoire (DSM-5-TR / CIM-11)", "Impressão provisória (DSM-5-TR / CID-11)", "Impressione provvisoria (DSM-5-TR / ICD-11)"), text: $newHypothesis)
                }
                .navigationTitle(tr(api.appLanguage, "Nuevo paciente", "New patient", "Neuer Patient", "Nouveau patient", "Novo paciente", "Nuovo paziente"))
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button(tr(api.appLanguage, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla")) { showNewPatient = false } }
                    ToolbarItem(placement: .confirmationAction) {
                        Button(tr(api.appLanguage, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva")) {
                            guard !newName.trimmingCharacters(in: .whitespaces).isEmpty else { return }
                            patients.insert(PatientRecordItem(fullName: newName, documentId: newDoc, age: newAge, reason: newReason, hypothesis: newHypothesis), at: 0)
                            NexusClinicalStore.savePatients(patients)
                            newName = ""; newDoc = ""; newAge = ""; newReason = ""; newHypothesis = ""
                            showNewPatient = false
                        }
                    }
                }
            }
        }
    }
}

struct PatientDetailView: View {
    @EnvironmentObject var api: NexusAPIClient
    @State var patient: PatientRecordItem
    var onUpdate: (PatientRecordItem) -> Void

    @State private var showAddNote = false
    @State private var noteType = "SOAP"
    @State private var noteS = ""
    @State private var noteO = ""
    @State private var noteA = ""
    @State private var noteP = ""

    @State private var showAddAppt = false
    @State private var apptDate = ""
    @State private var apptPhone = ""
    @State private var apptNote = ""
    @State private var apptFee = ""
    @State private var showContextSheet = false
    @State private var editFamily = ""
    @State private var editProtective = ""
    @State private var editTriggers = ""

    @State private var aiSynthesis = ""
    @State private var isGeneratingSynthesis = false
    @State private var exportedPdfURL: URL? = nil

    private var linkedTests: [ScaleResultRecord] {
        NexusClinicalStore.loadScaleResults().filter {
            $0.patientName.localizedCaseInsensitiveContains(patient.fullName)
        }.reversed()
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                // Ficha clínica + Factores protectores y red familiar
                VStack(alignment: .leading, spacing: 6) {
                    HStack {
                        Text(patient.fullName).font(.title3.bold()).foregroundColor(.white)
                        Spacer()
                        Button(tr(api.appLanguage, "Red y factores", "Network & factors", "Netzwerk & Faktoren", "Réseau et facteurs", "Rede e fatores", "Rete e fattori")) {
                            editFamily = patient.familyNetwork
                            editProtective = patient.protectiveFactors
                            editTriggers = patient.triggers
                            showContextSheet = true
                        }
                        .font(.caption2.bold())
                        .padding(.horizontal, 10)
                        .padding(.vertical, 5)
                        .background(Color(white: 0.16))
                        .foregroundColor(.white)
                        .cornerRadius(8)
                    }
                    if !patient.documentId.isEmpty { Text("ID: \(patient.documentId)").font(.caption).foregroundColor(.gray) }
                    if !patient.reason.isEmpty { Text("\(tr(api.appLanguage, "Motivo", "Reason", "Anlass", "Motif", "Motivo", "Motivo")): \(patient.reason)").font(.subheadline).foregroundColor(Color(white: 0.85)) }
                    if !patient.hypothesis.isEmpty { Text("\(tr(api.appLanguage, "Impresión (DSM-5-TR / CIE-11)", "Impression (DSM-5-TR / ICD-11)", "Eindruck (DSM-5-TR / ICD-11)", "Impression (DSM-5-TR / CIM-11)", "Impressão (DSM-5-TR / CID-11)", "Impressione (DSM-5-TR / ICD-11)")): \(patient.hypothesis)").font(.caption).foregroundColor(.white) }
                    if !patient.familyNetwork.isEmpty { Text("\(tr(api.appLanguage, "Red familiar / apoyo", "Family / support network", "Familie / Netzwerk", "Réseau familial / soutien", "Rede familiar / apoio", "Rete familiare / supporto")): \(patient.familyNetwork)").font(.caption).foregroundColor(.gray) }
                    if !patient.protectiveFactors.isEmpty { Text("\(tr(api.appLanguage, "Factores protectores", "Protective factors", "Schutzfaktoren", "Facteurs protecteurs", "Fatores protetores", "Fattori protettivi")): \(patient.protectiveFactors)").font(.caption).foregroundColor(.gray) }
                    if !patient.triggers.isEmpty { Text("\(tr(api.appLanguage, "Detonantes / estresores", "Triggers / stressors", "Auslöser / Stressoren", "Déclencheurs / stresseurs", "Gatilhos / estressores", "Trigger / stressor")): \(patient.triggers)").font(.caption).foregroundColor(.gray) }
                }
                .padding(14)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(Color(white: 0.08))
                .cornerRadius(14)

                // Exportar Informe PDF profesional
                HStack(spacing: 10) {
                    Button(action: generatePDF) {
                        Label(tr(api.appLanguage, "Generar Informe PDF", "Generate PDF Report", "PDF-Bericht erstellen", "Générer le rapport PDF", "Gerar Relatório PDF", "Genera Report PDF"), systemImage: "doc.richtext")
                            .font(.caption.bold())
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 12)
                            .background(Color.white)
                            .foregroundColor(.black)
                            .cornerRadius(10)
                    }
                    if let url = exportedPdfURL {
                        ShareLink(item: url) {
                            Label(tr(api.appLanguage, "Compartir", "Share", "Teilen", "Partager", "Compartilhar", "Condividi"), systemImage: "square.and.arrow.up")
                                .font(.caption.bold())
                                .padding(.horizontal, 14)
                                .padding(.vertical, 12)
                                .background(Color(white: 0.16))
                                .foregroundColor(.white)
                                .cornerRadius(10)
                        }
                    }
                }

                // Análisis de Evolución Clínica
                VStack(alignment: .leading, spacing: 10) {
                    Text(tr(api.appLanguage, "ANÁLISIS CLÍNICO DE EVOLUCIÓN", "CLINICAL EVOLUTION ANALYSIS", "KLINISCHE VERLAUFSANALYSE", "ANALYSE CLINIQUE D'ÉVOLUTION", "ANÁLISE CLÍNICA DE EVOLUÇÃO", "ANALISI CLINICA EVOLUZIONE")).font(.caption.bold()).tracking(1).foregroundColor(.white)
                    if let first = linkedTests.first, let last = linkedTests.last {
                        let delta = last.percent - first.percent
                        if delta >= 15 || last.hasRiskFlag {
                            VStack(alignment: .leading, spacing: 4) {
                                Text(tr(api.appLanguage, "ALERTA CLÍNICA AUTOMÁTICA", "AUTOMATIC CLINICAL ALERT", "AUTOMATISCHE KLINISCHE WARNUNG", "ALERTE CLINIQUE AUTOMATIQUE", "ALERTA CLÍNICO AUTOMÁTICO", "ALLERTA CLINICA AUTOMATICA"))
                                    .font(.caption2.bold())
                                    .foregroundColor(.red)
                                Text(delta >= 15
                                     ? tr(api.appLanguage, "Aumento significativo de sintomatología (+\(delta)% respecto a la línea base). Considera revisar el Plan de Seguridad.", "Significant symptom increase (+\(delta)% vs baseline). Consider reviewing the Safety Plan.", "Deutlicher Symptomanstieg (+\(delta)% zur Basis). Sicherheitsplan prüfen.", "Augmentation significative des symptômes (+\(delta) %). Vérifier le plan de sécurité.", "Aumento significativo dos sintomas (+\(delta)%). Revise o Plano de Segurança.", "Aumento significativo dei sintomi (+\(delta)%). Rivedere il Piano di sicurezza.")
                                     : tr(api.appLanguage, "Se detectó indicador de riesgo en la última evaluación (\(last.scaleName)). Revisar Plan de Seguridad.", "Risk indicator detected on latest assessment (\(last.scaleName)). Review Safety Plan.", "Risikoindikator im letzten Test (\(last.scaleName)). Sicherheitsplan prüfen.", "Indicateur de risque détecté (\(last.scaleName)). Vérifier le plan de sécurité.", "Indicador de risco detectado (\(last.scaleName)). Revise o Plano de Segurança.", "Indicatore di rischio rilevato (\(last.scaleName)). Rivedere il Piano di sicurezza."))
                                    .font(.caption)
                                    .foregroundColor(.white)
                            }
                            .padding(10)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(Color.red.opacity(0.14))
                            .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.red.opacity(0.55), lineWidth: 1))
                            .cornerRadius(10)
                        }

                        HStack {
                            VStack(alignment: .leading) {
                                Text(tr(api.appLanguage, "Línea base", "Baseline", "Basis", "Référence", "Linha de base", "Baseline")).font(.caption2).foregroundColor(.gray)
                                Text("\(first.percent)%").font(.headline).foregroundColor(.white)
                            }
                            Spacer()
                            VStack {
                                Text(tr(api.appLanguage, "Última", "Latest", "Letzte", "Dernière", "Última", "Ultima")).font(.caption2).foregroundColor(.gray)
                                Text("\(last.percent)%").font(.headline).foregroundColor(.white)
                            }
                            Spacer()
                            VStack(alignment: .trailing) {
                                Text(tr(api.appLanguage, "Cambio", "Change", "Änderung", "Variation", "Variação", "Variazione")).font(.caption2).foregroundColor(.gray)
                                Text("\(delta >= 0 ? "+\(delta)" : "\(delta)")%")
                                    .font(.headline)
                                    .foregroundColor(delta >= 15 ? .red : .white)
                            }
                        }

                        // Gráfica longitudinal visual de evolución (mínimo 2 mediciones)
                        if linkedTests.count >= 2 {
                            let chartItems = Array(linkedTests.suffix(8))
                            VStack(alignment: .leading, spacing: 6) {
                                Text(tr(api.appLanguage, "Curva evolutiva (%)", "Evolution curve (%)", "Verlaufskurve (%)", "Courbe d'évolution (%)", "Curva evolutiva (%)", "Curva evolutiva (%)")).font(.caption2).foregroundColor(.gray)
                                GeometryReader { geo in
                                    let w = max(1, geo.size.width - 24)
                                    let h = max(1, geo.size.height - 20)
                                    let stepX = chartItems.count > 1 ? w / CGFloat(chartItems.count - 1) : 0
                                    ZStack {
                                        // Guías horizontales 0%, 50%, 100%
                                        ForEach([0.0, 0.5, 1.0], id: \.self) { r in
                                            Path { path in
                                                let gy = 10 + h * CGFloat(r)
                                                path.move(to: CGPoint(x: 12, y: gy))
                                                path.addLine(to: CGPoint(x: 12 + w, y: gy))
                                            }
                                            .stroke(Color(white: 0.2), lineWidth: 0.8)
                                        }

                                        // Línea de evolución
                                        Path { path in
                                            for (idx, item) in chartItems.enumerated() {
                                                let x = 12 + stepX * CGFloat(idx)
                                                let y = 10 + h * (1.0 - CGFloat(min(100, max(0, item.percent))) / 100.0)
                                                if idx == 0 { path.move(to: CGPoint(x: x, y: y)) }
                                                else { path.addLine(to: CGPoint(x: x, y: y)) }
                                            }
                                        }
                                        .stroke(Color.white, style: StrokeStyle(lineWidth: 2, lineCap: .round, lineJoin: .round))

                                        // Puntos de medición
                                        ForEach(Array(chartItems.enumerated()), id: \.offset) { idx, item in
                                            let x = 12 + stepX * CGFloat(idx)
                                            let y = 10 + h * (1.0 - CGFloat(min(100, max(0, item.percent))) / 100.0)
                                            Circle()
                                                .fill(Color.white)
                                                .frame(width: 7, height: 7)
                                                .position(x: x, y: y)
                                        }
                                    }
                                }
                                .frame(height: 110)

                                HStack {
                                    ForEach(Array(chartItems.enumerated()), id: \.offset) { _, item in
                                        Text("\(item.scaleName.prefix(5)) \(item.percent)%")
                                            .font(.system(size: 9))
                                            .foregroundColor(.gray)
                                            .frame(maxWidth: .infinity)
                                    }
                                }
                            }
                            .padding(.top, 4)
                        }
                    } else {
                        Text(tr(api.appLanguage, "Aplica escalas psicométricas con el nombre del paciente para graficar evolución.", "Administer psychometric scales with the patient's name to chart evolution.", "Wende Skalen mit dem Patientennamen an, um den Verlauf zu zeichnen.", "Appliquez des échelles au nom du patient pour tracer l'évolution.", "Aplique escalas com o nome do paciente para gerar o gráfico.", "Somministra scale con il nome del paziente per il grafico.")).font(.caption).foregroundColor(.gray)
                    }

                    if !aiSynthesis.isEmpty {
                        Text(aiSynthesis)
                            .font(.caption)
                            .foregroundColor(Color(white: 0.9))
                            .padding(10)
                            .background(Color(white: 0.12))
                            .cornerRadius(10)
                    }

                    Button(action: runEthicalSynthesis) {
                        Text(isGeneratingSynthesis ? tr(api.appLanguage, "Redactando síntesis clínica ética...", "Drafting ethical clinical synthesis...", "Synthese wird erstellt...", "Rédaction en cours...", "Redigindo síntese...", "Redazione sintesi...") : tr(api.appLanguage, "Generar síntesis ética de evolución (IA)", "Generate ethical evolution synthesis (AI)", "Ethische Verlaufssynthese erstellen (KI)", "Générer la synthèse éthique (IA)", "Gerar síntese ética de evolução (IA)", "Genera sintesi etica (IA)"))
                            .font(.caption.bold())
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 10)
                            .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color(white: 0.25), lineWidth: 1))
                            .foregroundColor(.white)
                    }
                    .disabled(isGeneratingSynthesis)
                }
                .padding(14)
                .background(Color(white: 0.08))
                .cornerRadius(14)

                // Notas SOAP / EEM / Plan
                HStack {
                    Text("\(tr(api.appLanguage, "Notas Clínicas", "Clinical Notes", "Klinische Notizen", "Notes cliniques", "Notas Clínicas", "Note Cliniche")) (\(patient.notes.count))").font(.headline).foregroundColor(.white)
                    Spacer()
                    Button(tr(api.appLanguage, "+ Nota", "+ Note", "+ Notiz", "+ Note", "+ Nota", "+ Nota")) { showAddNote = true }
                        .font(.caption.bold())
                        .padding(.horizontal, 12)
                        .padding(.vertical, 6)
                        .background(Color.white)
                        .foregroundColor(.black)
                        .cornerRadius(8)
                }

                ForEach(patient.notes) { n in
                    VStack(alignment: .leading, spacing: 4) {
                        Text("\(n.type) · \(n.date.formatted(date: .abbreviated, time: .shortened))")
                            .font(.caption.bold())
                            .foregroundColor(.white)
                        if !n.s.isEmpty { Text("S: \(n.s)").font(.caption).foregroundColor(.gray) }
                        if !n.o.isEmpty { Text("O: \(n.o)").font(.caption).foregroundColor(.gray) }
                        if !n.a.isEmpty { Text("A: \(n.a)").font(.caption).foregroundColor(.gray) }
                        if !n.p.isEmpty { Text("P: \(n.p)").font(.caption).foregroundColor(.gray) }
                    }
                    .padding(12)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Color(white: 0.08))
                    .cornerRadius(12)
                }

                // Citas, asistencia y honorarios
                HStack {
                    let attendedCount = patient.appointments.filter { $0.attendance == "Asistió" }.count
                    let paidCount = patient.appointments.filter { $0.paid }.count
                    VStack(alignment: .leading, spacing: 2) {
                        Text("\(tr(api.appLanguage, "Citas y Honorarios", "Appointments & Fees", "Termine & Honorare", "Rendez-vous & Honoraires", "Consultas e Honorários", "Appuntamenti e Onorari")) (\(patient.appointments.count))").font(.headline).foregroundColor(.white)
                        if !patient.appointments.isEmpty {
                            Text("\(tr(api.appLanguage, "Asistió", "Attended", "Erschienen", "Présent", "Compareceu", "Presente")): \(attendedCount) · \(tr(api.appLanguage, "Pagadas", "Paid", "Bezahlt", "Payées", "Pagas", "Pagate")): \(paidCount)/\(patient.appointments.count)")
                                .font(.caption2)
                                .foregroundColor(.gray)
                        }
                    }
                    Spacer()
                    Button(tr(api.appLanguage, "+ Cita", "+ Appt", "+ Termin", "+ RDV", "+ Consulta", "+ Appunt.")) { showAddAppt = true }
                        .font(.caption.bold())
                        .padding(.horizontal, 12)
                        .padding(.vertical, 6)
                        .background(Color(white: 0.16))
                        .foregroundColor(.white)
                        .cornerRadius(8)
                }

                ForEach(Array(patient.appointments.enumerated()), id: \.element.id) { idx, ap in
                    VStack(alignment: .leading, spacing: 8) {
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(ap.dateText).font(.subheadline.bold()).foregroundColor(.white)
                                if !ap.notes.isEmpty { Text(ap.notes).font(.caption).foregroundColor(.gray) }
                                if !ap.fee.isEmpty { Text("\(tr(api.appLanguage, "Honorario", "Fee", "Honorar", "Honoraires", "Honorário", "Onorario")): \(ap.fee)").font(.caption2).foregroundColor(.gray) }
                            }
                            Spacer()
                            if !ap.phone.isEmpty, let url = URL(string: "sms://\(ap.phone.filter { $0.isNumber || $0 == "+" })") {
                                Link("SMS", destination: url)
                                    .font(.caption2.bold())
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 6)
                                    .background(Color.white)
                                    .foregroundColor(.black)
                                    .cornerRadius(8)
                            }
                        }

                        HStack(spacing: 8) {
                            Button(ap.attendance) {
                                guard idx < patient.appointments.count else { return }
                                let next = ap.attendance == "Programada" ? "Asistió" : (ap.attendance == "Asistió" ? "Cancelada" : "Programada")
                                patient.appointments[idx].attendance = next
                                onUpdate(patient)
                                NexusHaptics.light()
                            }
                            .font(.caption2.bold())
                            .padding(.horizontal, 10)
                            .padding(.vertical, 5)
                            .background(ap.attendance == "Asistió" ? Color.white : Color(white: 0.16))
                            .foregroundColor(ap.attendance == "Asistió" ? .black : .white)
                            .cornerRadius(6)

                            Button(ap.paid ? tr(api.appLanguage, "Pagada", "Paid", "Bezahlt", "Payée", "Paga", "Pagata") : tr(api.appLanguage, "Pendiente pago", "Payment pending", "Zahlung offen", "Paiement en attente", "Pagamento pendente", "Pagamento in attesa")) {
                                guard idx < patient.appointments.count else { return }
                                patient.appointments[idx].paid.toggle()
                                onUpdate(patient)
                                NexusHaptics.light()
                            }
                            .font(.caption2.bold())
                            .padding(.horizontal, 10)
                            .padding(.vertical, 5)
                            .background(ap.paid ? Color.white : Color(white: 0.16))
                            .foregroundColor(ap.paid ? .black : .gray)
                            .cornerRadius(6)
                        }
                    }
                    .padding(12)
                    .background(Color(white: 0.08))
                    .cornerRadius(12)
                }
            }
            .padding()
        }
        .background(Color.black)
        .navigationTitle(tr(api.appLanguage, "Expediente", "Record", "Akte", "Dossier", "Prontuário", "Cartella"))
        .sheet(isPresented: $showAddNote) {
            NavigationStack {
                Form {
                    Picker(tr(api.appLanguage, "Tipo", "Type", "Typ", "Type", "Tipo", "Tipo"), selection: $noteType) {
                        Text("SOAP").tag("SOAP")
                        Text("EEM").tag("EEM")
                        Text("PLAN").tag("PLAN")
                    }.pickerStyle(.segmented)
                    TextField(tr(api.appLanguage, "Subjetivo / Apariencia", "Subjective / Appearance", "Subjektiv / Erscheinung", "Subjectif / Apparence", "Subjetivo / Aparência", "Soggettivo / Aspetto"), text: $noteS)
                    TextField(tr(api.appLanguage, "Objetivo / Afecto", "Objective / Affect", "Objektiv / Affekt", "Objectif / Affect", "Objetivo / Afeto", "Oggettivo / Affetto"), text: $noteO)
                    TextField(tr(api.appLanguage, "Evaluación / Pensamiento", "Assessment / Thought", "Beurteilung / Denken", "Évaluation / Pensée", "Avaliação / Pensamento", "Valutazione / Pensiero"), text: $noteA)
                    TextField(tr(api.appLanguage, "Plan / Indicaciones", "Plan / Recommendations", "Plan / Empfehlungen", "Plan / Recommandations", "Plano / Indicações", "Piano / Indicazioni"), text: $noteP)
                }
                .navigationTitle(tr(api.appLanguage, "Nueva nota clínica", "New clinical note", "Neue klinische Notiz", "Nouvelle note clinique", "Nova nota clínica", "Nuova nota clinica"))
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button(tr(api.appLanguage, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla")) { showAddNote = false } }
                    ToolbarItem(placement: .confirmationAction) {
                        Button(tr(api.appLanguage, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva")) {
                            patient.notes.insert(PatientNoteItem(type: noteType, title: noteType, s: noteS, o: noteO, a: noteA, p: noteP), at: 0)
                            onUpdate(patient)
                            noteS = ""; noteO = ""; noteA = ""; noteP = ""
                            showAddNote = false
                        }
                    }
                }
            }
        }
        .sheet(isPresented: $showAddAppt) {
            NavigationStack {
                Form {
                    TextField(tr(api.appLanguage, "Fecha y hora (ej. 24/12 · 4:00 PM)", "Date & time (e.g. 24/12 · 4:00 PM)", "Datum & Uhrzeit (z.B. 24.12 · 16:00)", "Date et heure (ex. 24/12 · 16h00)", "Data e hora (ex. 24/12 · 16:00)", "Data e ora (es. 24/12 · 16:00)"), text: $apptDate)
                    TextField(tr(api.appLanguage, "Teléfono del paciente", "Patient phone", "Telefon des Patienten", "Téléphone du patient", "Telefone do paciente", "Telefono paziente"), text: $apptPhone).keyboardType(.phonePad)
                    TextField(tr(api.appLanguage, "Honorario (ej. $30 USD)", "Fee (e.g. $30 USD)", "Honorar (z.B. 30 USD)", "Honoraires (ex. 30 USD)", "Honorário (ex. $30 USD)", "Onorario (es. $30 USD)"), text: $apptFee)
                    TextField(tr(api.appLanguage, "Nota de sesión", "Session note", "Sitzungsnotiz", "Note de séance", "Nota da sessão", "Nota di sessione"), text: $apptNote)
                }
                .navigationTitle(tr(api.appLanguage, "Agendar cita", "Schedule appointment", "Termin planen", "Planifier un RDV", "Agendar consulta", "Pianifica appuntamento"))
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button(tr(api.appLanguage, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla")) { showAddAppt = false } }
                    ToolbarItem(placement: .confirmationAction) {
                        Button(tr(api.appLanguage, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva")) {
                            guard !apptDate.isEmpty else { return }
                            patient.appointments.insert(PatientAppointmentItem(dateText: apptDate, phone: apptPhone, notes: apptNote, fee: apptFee), at: 0)
                            onUpdate(patient)
                            NexusHaptics.success()
                            apptDate = ""; apptPhone = ""; apptNote = ""; apptFee = ""
                            showAddAppt = false
                        }
                    }
                }
            }
        }
        .sheet(isPresented: $showContextSheet) {
            NavigationStack {
                Form {
                    Section(tr(api.appLanguage, "Formulación contextual del paciente", "Patient contextual formulation", "Kontextuelle Fallformulierung", "Formulation contextuelle", "Formulação contextual do paciente", "Formulazione contestuale")) {
                        TextField(tr(api.appLanguage, "Red familiar y vínculos de apoyo", "Family & support network", "Familien- & Unterstützungsnetz", "Réseau familial et de soutien", "Rede familiar e vínculos de apoio", "Rete familiare e supporto"), text: $editFamily, axis: .vertical).lineLimit(2...4)
                        TextField(tr(api.appLanguage, "Factores protectores y recursos", "Protective factors & resources", "Schutzfaktoren & Ressourcen", "Facteurs protecteurs et ressources", "Fatores protetores e recursos", "Fattori protettivi e risorse"), text: $editProtective, axis: .vertical).lineLimit(2...4)
                        TextField(tr(api.appLanguage, "Detonantes y estresores actuales", "Current triggers & stressors", "Aktuelle Auslöser & Stressoren", "Déclencheurs et stresseurs actuels", "Gatilhos e estressores atuais", "Trigger e stressor attuali"), text: $editTriggers, axis: .vertical).lineLimit(2...4)
                    }
                }
                .navigationTitle(tr(api.appLanguage, "Red y Factores", "Network & Factors", "Netzwerk & Faktoren", "Réseau et Facteurs", "Rede e Fatores", "Rete e Fattori"))
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button(tr(api.appLanguage, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla")) { showContextSheet = false } }
                    ToolbarItem(placement: .confirmationAction) {
                        Button(tr(api.appLanguage, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva")) {
                            patient.familyNetwork = editFamily.trimmingCharacters(in: .whitespacesAndNewlines)
                            patient.protectiveFactors = editProtective.trimmingCharacters(in: .whitespacesAndNewlines)
                            patient.triggers = editTriggers.trimmingCharacters(in: .whitespacesAndNewlines)
                            onUpdate(patient)
                            NexusHaptics.success()
                            showContextSheet = false
                        }
                    }
                }
            }
        }
    }

    private func runEthicalSynthesis() {
        isGeneratingSynthesis = true
        let prompt = "Redacta una síntesis clínica ética de evolución (máximo 150 palabras, APA / DSM-5-TR / CIE-11, sin diagnósticos definitivos) para el caso con motivo: '\(patient.reason)', hipótesis provisional: '\(patient.hypothesis)', notas registradas: \(patient.notes.count), evaluaciones: \(linkedTests.count)."
        Task {
            let reply = await api.sendChatMessage(prompt, isProfessional: true)
            await MainActor.run {
                aiSynthesis = reply
                isGeneratingSynthesis = false
            }
        }
    }

    private func generatePDF() {
        let pageRect = CGRect(x: 0, y: 0, width: 595, height: 842)
        let renderer = UIGraphicsPDFRenderer(bounds: pageRect)
        let folio = "NXS-\(Int(Date().timeIntervalSince1970) % 100000)"
        let data = renderer.pdfData { ctx in
            ctx.beginPage()
            let titleAttr: [NSAttributedString.Key: Any] = [.font: UIFont.boldSystemFont(ofSize: 16), .foregroundColor: UIColor.black]
            let secAttr: [NSAttributedString.Key: Any] = [.font: UIFont.boldSystemFont(ofSize: 11), .foregroundColor: UIColor.black]
            let bodyAttr: [NSAttributedString.Key: Any] = [.font: UIFont.systemFont(ofSize: 10), .foregroundColor: UIColor.darkGray]

            var y: CGFloat = 42
            "INFORME CLÍNICO PSICOLÓGICO Y EVOLUCIÓN".draw(at: CGPoint(x: 40, y: y), withAttributes: titleAttr)
            y += 22
            "CONFIDENCIAL · SECRETO PROFESIONAL · Folio: \(folio) · Fecha: \(Date().formatted(date: .numeric, time: .shortened))".draw(at: CGPoint(x: 40, y: y), withAttributes: bodyAttr)
            y += 26
            "I. IDENTIFICACIÓN Y MOTIVO DE CONSULTA".draw(at: CGPoint(x: 40, y: y), withAttributes: secAttr)
            y += 16
            "Paciente: \(patient.fullName) · ID: \(patient.documentId) · Edad: \(patient.age)".draw(at: CGPoint(x: 40, y: y), withAttributes: bodyAttr)
            y += 15
            "Motivo: \(patient.reason.isEmpty ? "No registrado" : patient.reason)".draw(in: CGRect(x: 40, y: y, width: 515, height: 34), withAttributes: bodyAttr)
            y += 36
            "II. IMPRESIÓN PROVISIONAL (DSM-5-TR / CIE-11) Y CONTEXTO".draw(at: CGPoint(x: 40, y: y), withAttributes: secAttr)
            y += 16
            "\(patient.hypothesis.isEmpty ? "En proceso de evaluación clínica." : patient.hypothesis)".draw(in: CGRect(x: 40, y: y, width: 515, height: 34), withAttributes: bodyAttr)
            y += 36
            if !patient.familyNetwork.isEmpty || !patient.protectiveFactors.isEmpty {
                "Red de apoyo: \(patient.familyNetwork.isEmpty ? "N/D" : patient.familyNetwork) · Factores protectores: \(patient.protectiveFactors.isEmpty ? "N/D" : patient.protectiveFactors)".draw(in: CGRect(x: 40, y: y, width: 515, height: 32), withAttributes: bodyAttr)
                y += 34
            }
            y += 6
            "III. NOTAS Y EVALUACIONES (\(patient.notes.count) notas · \(linkedTests.count) escalas)".draw(at: CGPoint(x: 40, y: y), withAttributes: secAttr)
            y += 16
            for n in patient.notes.prefix(5) {
                "• [\(n.type)] S: \(n.s.prefix(70)) | A: \(n.a.prefix(70))".draw(in: CGRect(x: 40, y: y, width: 515, height: 26), withAttributes: bodyAttr)
                y += 28
            }
            if !aiSynthesis.isEmpty {
                y += 14
                "IV. SÍNTESIS ÉTICA DE EVOLUCIÓN".draw(at: CGPoint(x: 40, y: y), withAttributes: secAttr)
                y += 16
                aiSynthesis.draw(in: CGRect(x: 40, y: y, width: 515, height: 140), withAttributes: bodyAttr)
                y += 145
            }
            y = min(y + 24, 730)
            "CONSIDERACIONES ÉTICAS: Informe confidencial sujeto a criterio profesional (DSM-5-TR / CIE-11).".draw(at: CGPoint(x: 40, y: y), withAttributes: bodyAttr)
            y += 28
            let licLine = api.currentUserLicense.trimmingCharacters(in: .whitespaces).isEmpty ? "" : "\nCédula / Registro Profesional: \(api.currentUserLicense)"
            "_____________________________\nProfesional: \(api.currentUserName)\(licLine)".draw(at: CGPoint(x: 40, y: y), withAttributes: secAttr)
        }
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("Informe_Clinico_\(folio).pdf")
        try? data.write(to: url)
        exportedPdfURL = url
    }
}
