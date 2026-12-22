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
                        Button("Red y factores") {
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
                    if !patient.reason.isEmpty { Text("Motivo: \(patient.reason)").font(.subheadline).foregroundColor(Color(white: 0.85)) }
                    if !patient.hypothesis.isEmpty { Text("Impresión (DSM-5-TR / CIE-11): \(patient.hypothesis)").font(.caption).foregroundColor(.white) }
                    if !patient.familyNetwork.isEmpty { Text("Red familiar / apoyo: \(patient.familyNetwork)").font(.caption).foregroundColor(.gray) }
                    if !patient.protectiveFactors.isEmpty { Text("Factores protectores: \(patient.protectiveFactors)").font(.caption).foregroundColor(.gray) }
                    if !patient.triggers.isEmpty { Text("Detonantes / estresores: \(patient.triggers)").font(.caption).foregroundColor(.gray) }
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
                        if delta >= 15 || last.hasRiskFlag {
                            VStack(alignment: .leading, spacing: 4) {
                                Text("ALERTA CLÍNICA AUTOMÁTICA")
                                    .font(.caption2.bold())
                                    .foregroundColor(.red)
                                Text(delta >= 15
                                     ? "Aumento significativo de sintomatología (+\(delta)% respecto a la línea base). Considera revisar el Plan de Seguridad."
                                     : "Se detectó indicador de riesgo en la última evaluación (\(last.scaleName)). Revisar Plan de Seguridad.")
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

                        // Gráfica longitudinal visual de evolución (mínimo 2 mediciones)
                        if linkedTests.count >= 2 {
                            let chartItems = Array(linkedTests.suffix(8))
                            VStack(alignment: .leading, spacing: 6) {
                                Text("Curva evolutiva (%)").font(.caption2).foregroundColor(.gray)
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

                // Citas, asistencia y honorarios
                HStack {
                    let attendedCount = patient.appointments.filter { $0.attendance == "Asistió" }.count
                    let paidCount = patient.appointments.filter { $0.paid }.count
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Citas y Honorarios (\(patient.appointments.count))").font(.headline).foregroundColor(.white)
                        if !patient.appointments.isEmpty {
                            Text("Asistió: \(attendedCount) · Pagadas: \(paidCount)/\(patient.appointments.count)")
                                .font(.caption2)
                                .foregroundColor(.gray)
                        }
                    }
                    Spacer()
                    Button("+ Cita") { showAddAppt = true }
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
                                if !ap.fee.isEmpty { Text("Honorario: \(ap.fee)").font(.caption2).foregroundColor(.gray) }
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

                            Button(ap.paid ? "Pagada" : "Pendiente pago") {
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
                    TextField("Honorario (ej. $30 USD)", text: $apptFee)
                    TextField("Nota de sesión", text: $apptNote)
                }
                .navigationTitle("Agendar cita")
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { showAddAppt = false } }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Guardar") {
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
                    Section("Formulación contextual del paciente") {
                        TextField("Red familiar y vínculos de apoyo", text: $editFamily, axis: .vertical).lineLimit(2...4)
                        TextField("Factores protectores y recursos", text: $editProtective, axis: .vertical).lineLimit(2...4)
                        TextField("Detonantes y estresores actuales", text: $editTriggers, axis: .vertical).lineLimit(2...4)
                    }
                }
                .navigationTitle("Red y Factores")
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { showContextSheet = false } }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Guardar") {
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
