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

    init(id: UUID = UUID(), dateText: String, phone: String, notes: String) {
        self.id = id
        self.dateText = dateText
        self.phone = phone
        self.notes = notes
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
    var notes: [PatientNoteItem]
    var appointments: [PatientAppointmentItem]

    init(id: UUID = UUID(), fullName: String, documentId: String = "", age: String = "", sex: String = "", reason: String = "", hypothesis: String = "", history: String = "", notes: [PatientNoteItem] = [], appointments: [PatientAppointmentItem] = []) {
        self.id = id
        self.fullName = fullName
        self.documentId = documentId
        self.age = age
        self.sex = sex
        self.reason = reason
        self.hypothesis = hypothesis
        self.history = history
        self.notes = notes
        self.appointments = appointments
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
                    TextField("Buscar paciente o diagnóstico...", text: $search)
                        .padding(11)
                        .background(Color(white: 0.12))
                        .cornerRadius(10)
                        .foregroundColor(.white)

                    Button(action: { showNewPatient = true }) {
                        Text("+ Nuevo")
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
                        Text("Sin expedientes registrados")
                            .font(.headline)
                            .foregroundColor(.white)
                        Text("Crea historias clínicas con notas SOAP, EEM, citas, análisis ético de evolución y exportación en PDF.")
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
                                    Text(p.hypothesis.isEmpty ? "En evaluación clínica" : p.hypothesis)
                                        .font(.caption)
                                        .foregroundColor(.gray)
                                    Text("\(p.notes.count) notas · \(p.appointments.count) citas")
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
        .navigationTitle("Pacientes")
        .onAppear { patients = NexusClinicalStore.loadPatients() }
        .sheet(isPresented: $showNewPatient) {
            NavigationStack {
                Form {
                    TextField("Nombre completo *", text: $newName)
                    TextField("Documento / Cédula", text: $newDoc)
                    TextField("Edad", text: $newAge).keyboardType(.numberPad)
                    TextField("Motivo de consulta", text: $newReason)
                    TextField("Impresión provisional (DSM-5-TR / CIE-11)", text: $newHypothesis)
                }
                .navigationTitle("Nuevo paciente")
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { showNewPatient = false } }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Guardar") {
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
                // Ficha clínica
                VStack(alignment: .leading, spacing: 6) {
                    Text(patient.fullName).font(.title3.bold()).foregroundColor(.white)
                    if !patient.documentId.isEmpty { Text("ID: \(patient.documentId)").font(.caption).foregroundColor(.gray) }
                    if !patient.reason.isEmpty { Text("Motivo: \(patient.reason)").font(.subheadline).foregroundColor(Color(white: 0.85)) }
                    if !patient.hypothesis.isEmpty { Text("Impresión (DSM-5-TR / CIE-11): \(patient.hypothesis)").font(.caption).foregroundColor(.white) }
                }
                .padding(14)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(Color(white: 0.08))
                .cornerRadius(14)

                // Exportar Informe PDF profesional
                HStack(spacing: 10) {
                    Button(action: generatePDF) {
                        Label("Generar Informe PDF", systemImage: "doc.richtext")
                            .font(.caption.bold())
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 12)
                            .background(Color.white)
                            .foregroundColor(.black)
                            .cornerRadius(10)
                    }
                    if let url = exportedPdfURL {
                        ShareLink(item: url) {
                            Label("Compartir", systemImage: "square.and.arrow.up")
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
                    Text("ANÁLISIS CLÍNICO DE EVOLUCIÓN").font(.caption.bold()).tracking(1).foregroundColor(.white)
                    if let first = linkedTests.first, let last = linkedTests.last {
                        let delta = last.percent - first.percent
                        HStack {
                            VStack(alignment: .leading) {
                                Text("Línea base").font(.caption2).foregroundColor(.gray)
                                Text("\(first.percent)%").font(.headline).foregroundColor(.white)
                            }
                            Spacer()
                            VStack {
                                Text("Última").font(.caption2).foregroundColor(.gray)
                                Text("\(last.percent)%").font(.headline).foregroundColor(.white)
                            }
                            Spacer()
                            VStack(alignment: .trailing) {
                                Text("Cambio").font(.caption2).foregroundColor(.gray)
                                Text("\(delta >= 0 ? "+\(delta)" : "\(delta)")%")
                                    .font(.headline)
                                    .foregroundColor(delta >= 15 ? .red : .white)
                            }
                        }
                    } else {
                        Text("Aplica escalas psicométricas con el nombre del paciente para graficar evolución.").font(.caption).foregroundColor(.gray)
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
                        Text(isGeneratingSynthesis ? "Redactando síntesis clínica ética..." : "Generar síntesis ética de evolución (IA)")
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
                    Text("Notas Clínicas (\(patient.notes.count))").font(.headline).foregroundColor(.white)
                    Spacer()
                    Button("+ Nota") { showAddNote = true }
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

                // Citas
                HStack {
                    Text("Citas (\(patient.appointments.count))").font(.headline).foregroundColor(.white)
                    Spacer()
                    Button("+ Cita") { showAddAppt = true }
                        .font(.caption.bold())
                        .padding(.horizontal, 12)
                        .padding(.vertical, 6)
                        .background(Color(white: 0.16))
                        .foregroundColor(.white)
                        .cornerRadius(8)
                }

                ForEach(patient.appointments) { ap in
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(ap.dateText).font(.subheadline.bold()).foregroundColor(.white)
                            if !ap.notes.isEmpty { Text(ap.notes).font(.caption).foregroundColor(.gray) }
                        }
                        Spacer()
                        if !ap.phone.isEmpty, let url = URL(string: "sms://\(ap.phone.filter { $0.isNumber || $0 == "+" })") {
                            Link("Recordatorio SMS", destination: url)
                                .font(.caption2.bold())
                                .padding(.horizontal, 10)
                                .padding(.vertical, 6)
                                .background(Color.white)
                                .foregroundColor(.black)
                                .cornerRadius(8)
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
        .navigationTitle("Expediente")
        .sheet(isPresented: $showAddNote) {
            NavigationStack {
                Form {
                    Picker("Tipo", selection: $noteType) {
                        Text("SOAP").tag("SOAP")
                        Text("EEM").tag("EEM")
                        Text("PLAN").tag("PLAN")
                    }.pickerStyle(.segmented)
                    TextField("Subjetivo / Apariencia", text: $noteS)
                    TextField("Objetivo / Afecto", text: $noteO)
                    TextField("Evaluación / Pensamiento", text: $noteA)
                    TextField("Plan / Indicaciones", text: $noteP)
                }
                .navigationTitle("Nueva nota clínica")
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { showAddNote = false } }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Guardar") {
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
                    TextField("Fecha y hora (ej. 24/12 · 4:00 PM)", text: $apptDate)
                    TextField("Teléfono del paciente", text: $apptPhone).keyboardType(.phonePad)
                    TextField("Nota de sesión", text: $apptNote)
                }
                .navigationTitle("Agendar cita")
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { showAddAppt = false } }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Guardar") {
                            guard !apptDate.isEmpty else { return }
                            patient.appointments.insert(PatientAppointmentItem(dateText: apptDate, phone: apptPhone, notes: apptNote), at: 0)
                            onUpdate(patient)
                            apptDate = ""; apptPhone = ""; apptNote = ""
                            showAddAppt = false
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
            "Motivo: \(patient.reason.isEmpty ? "No registrado" : patient.reason)".draw(at: CGPoint(x: 40, y: y), withAttributes: bodyAttr)
            y += 22
            "II. IMPRESIÓN PROVISIONAL (DSM-5-TR / CIE-11)".draw(at: CGPoint(x: 40, y: y), withAttributes: secAttr)
            y += 16
            "\(patient.hypothesis.isEmpty ? "En proceso de evaluación clínica." : patient.hypothesis)".draw(at: CGPoint(x: 40, y: y), withAttributes: bodyAttr)
            y += 24
            "III. NOTAS Y EVALUACIONES (\(patient.notes.count) notas · \(linkedTests.count) escalas)".draw(at: CGPoint(x: 40, y: y), withAttributes: secAttr)
            y += 16
            for n in patient.notes.prefix(6) {
                "• [\(n.type)] S: \(n.s.prefix(70)) | A: \(n.a.prefix(70))".draw(at: CGPoint(x: 40, y: y), withAttributes: bodyAttr)
                y += 15
            }
            if !aiSynthesis.isEmpty {
                y += 14
                "IV. SÍNTESIS ÉTICA DE EVOLUCIÓN".draw(at: CGPoint(x: 40, y: y), withAttributes: secAttr)
                y += 16
                aiSynthesis.draw(in: CGRect(x: 40, y: y, width: 515, height: 140), withAttributes: bodyAttr)
                y += 145
            }
            y = min(y + 24, 740)
            "CONSIDERACIONES ÉTICAS: Informe confidencial sujeto a criterio profesional (DSM-5-TR / CIE-11).".draw(at: CGPoint(x: 40, y: y), withAttributes: bodyAttr)
            y += 32
            "_____________________________\nProfesional: \(api.currentUserName)".draw(at: CGPoint(x: 40, y: y), withAttributes: secAttr)
        }
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("Informe_Clinico_\(folio).pdf")
        try? data.write(to: url)
        exportedPdfURL = url
    }
}
