import SwiftUI
import Speech
import AVFoundation
import UIKit

// MARK: - Motor de Transcripción Automática en Tiempo Real (iOS Nativo)

final class NexusLiveSpeechTranscriber: ObservableObject {
    @Published var isRecording = false
    @Published var transcript = ""
    @Published var statusMessage = ""

    private var audioEngine = AVAudioEngine()
    private var recognitionRequest: SFSpeechAudioBufferRecognitionRequest?
    private var recognitionTask: SFSpeechRecognitionTask?
    private var speechRecognizer: SFSpeechRecognizer?

    func start(localeIdentifier: String = "es-ES") {
        stop()
        statusMessage = ""
        SFSpeechRecognizer.requestAuthorization { [weak self] authStatus in
            guard let self = self else { return }
            DispatchQueue.main.async {
                guard authStatus == .authorized else {
                    self.statusMessage = "Activa el permiso de reconocimiento de voz en Ajustes de iOS."
                    return
                }
                AVAudioSession.sharedInstance().requestRecordPermission { micGranted in
                    DispatchQueue.main.async {
                        guard micGranted else {
                            self.statusMessage = "Activa el permiso de micrófono para transcribir."
                            return
                        }
                        self.beginRecognition(localeIdentifier: localeIdentifier)
                    }
                }
            }
        }
    }

    private func beginRecognition(localeIdentifier: String) {
        let recognizer = SFSpeechRecognizer(locale: Locale(identifier: localeIdentifier)) ?? SFSpeechRecognizer()
        guard let recognizer = recognizer, recognizer.isAvailable else {
            statusMessage = "El motor de dictado no está disponible en este momento."
            return
        }
        speechRecognizer = recognizer

        do {
            let session = AVAudioSession.sharedInstance()
            try session.setCategory(.record, mode: .measurement, options: .duckOthers)
            try session.setActive(true, options: .notifyOthersOnDeactivation)

            let request = SFSpeechAudioBufferRecognitionRequest()
            request.shouldReportPartialResults = true
            recognitionRequest = request

            let inputNode = audioEngine.inputNode
            let recordingFormat = inputNode.outputFormat(forBus: 0)
            inputNode.removeTap(onBus: 0)
            inputNode.installTap(onBus: 0, bufferSize: 1024, format: recordingFormat) { [weak self] buffer, _ in
                self?.recognitionRequest?.append(buffer)
            }

            audioEngine.prepare()
            try audioEngine.start()
            isRecording = true
            statusMessage = "Escuchando y transcribiendo en tiempo real…"

            recognitionTask = recognizer.recognitionTask(with: request) { [weak self] result, error in
                guard let self = self else { return }
                if let result = result {
                    DispatchQueue.main.async {
                        self.transcript = result.bestTranscription.formattedString
                    }
                }
                if error != nil || (result?.isFinal ?? false) {
                    DispatchQueue.main.async {
                        self.stop()
                    }
                }
            }
        } catch {
            statusMessage = "No se pudo iniciar la captura de audio."
            stop()
        }
    }

    func stop() {
        if audioEngine.isRunning {
            audioEngine.stop()
            audioEngine.inputNode.removeTap(onBus: 0)
        }
        recognitionRequest?.endAudio()
        recognitionTask?.cancel()
        recognitionRequest = nil
        recognitionTask = nil
        isRecording = false
    }
}

// MARK: - Helper PDF limpio compartido

private func nexusExportCleanPdf(title: String, subtitle: String, bodyText: String, filePrefix: String) {
    let pageRect = CGRect(x: 0, y: 0, width: 595, height: 842)
    let renderer = UIGraphicsPDFRenderer(bounds: pageRect)
    let clean = bodyText
        .replacingOccurrences(of: "**", with: "")
        .replacingOccurrences(of: "### ", with: "")
        .replacingOccurrences(of: "## ", with: "")
        .replacingOccurrences(of: "# ", with: "")
    let data = renderer.pdfData { ctx in
        ctx.beginPage()
        let titleAttr: [NSAttributedString.Key: Any] = [.font: UIFont.boldSystemFont(ofSize: 16), .foregroundColor: UIColor.black]
        let subAttr: [NSAttributedString.Key: Any] = [.font: UIFont.systemFont(ofSize: 10), .foregroundColor: UIColor.darkGray]
        let bodyAttr: [NSAttributedString.Key: Any] = [.font: UIFont.systemFont(ofSize: 11), .foregroundColor: UIColor(white: 0.12, alpha: 1)]
        (title as NSString).draw(at: CGPoint(x: 42, y: 40), withAttributes: titleAttr)
        (subtitle as NSString).draw(at: CGPoint(x: 42, y: 62), withAttributes: subAttr)
        var y: CGFloat = 90
        for line in clean.components(separatedBy: "\n") {
            let text = line.isEmpty ? " " : line
            let rect = (text as NSString).boundingRect(with: CGSize(width: 511, height: 6000), options: [.usesLineFragmentOrigin], attributes: bodyAttr, context: nil)
            if y + rect.height > 792 {
                ctx.beginPage()
                y = 44
            }
            (text as NSString).draw(in: CGRect(x: 42, y: y, width: 511, height: rect.height + 4), withAttributes: bodyAttr)
            y += rect.height + 5
        }
    }
    let url = FileManager.default.temporaryDirectory.appendingPathComponent("\(filePrefix)_\(Int(Date().timeIntervalSince1970)).pdf")
    if (try? data.write(to: url)) != nil {
        let vc = UIActivityViewController(activityItems: [url], applicationActivities: nil)
        if let scene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
           let root = scene.windows.first?.rootViewController {
            root.present(vc, animated: true)
        }
    }
}

// MARK: - PRO #1: Grabador de Consulta con Transcripción Automática en Vivo → SOAP + 5Ps + Plan

struct NexusLiveConsultaSoapView: View {
    @EnvironmentObject var api: NexusAPIClient
    @StateObject private var transcriber = NexusLiveSpeechTranscriber()

    @State private var patientName = ""
    @State private var manualNotes = ""
    @State private var generatedSoap = ""
    @State private var isGenerating = false
    @State private var savedBadge = ""

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                VStack(alignment: .leading, spacing: 6) {
                    Text("CONSULTA EN VIVO → SOAP + 5Ps")
                        .font(.caption2.bold())
                        .tracking(1.1)
                        .foregroundColor(.gray)
                    Text("Escucha y transcribe automáticamente mientras hablas o atiendes la consulta, y genera Nota SOAP, formulación 5Ps, hipótesis DSM-5-TR/CIE-11 y plan.")
                        .font(.caption)
                        .foregroundColor(.white.opacity(0.68))
                }

                TextField("Nombre o código del paciente (opcional)", text: $patientName)
                    .padding(12)
                    .background(Color(white: 0.10))
                    .foregroundColor(.white)
                    .cornerRadius(12)

                // Control de transcripción automática en vivo
                VStack(alignment: .leading, spacing: 10) {
                    HStack {
                        Button(action: {
                            NexusHaptics.medium()
                            if transcriber.isRecording {
                                transcriber.stop()
                                if !transcriber.transcript.isEmpty {
                                    manualNotes = manualNotes.isEmpty ? transcriber.transcript : "\(manualNotes)\n\(transcriber.transcript)"
                                }
                            } else {
                                transcriber.transcript = ""
                                transcriber.start(localeIdentifier: api.appLanguage == "en" ? "en-US" : "es-ES")
                            }
                        }) {
                            HStack(spacing: 8) {
                                Image(systemName: transcriber.isRecording ? "stop.circle.fill" : "mic.fill")
                                Text(transcriber.isRecording ? "Detener transcripción" : "Iniciar transcripción en vivo")
                                    .font(.subheadline.bold())
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 13)
                            .background(transcriber.isRecording ? Color.red.opacity(0.85) : Color.white)
                            .foregroundColor(transcriber.isRecording ? .white : .black)
                            .cornerRadius(12)
                        }
                        .buttonStyle(.plain)
                    }

                    if !transcriber.statusMessage.isEmpty {
                        Text(transcriber.statusMessage)
                            .font(.caption2)
                            .foregroundColor(.white.opacity(0.65))
                    }

                    if transcriber.isRecording && !transcriber.transcript.isEmpty {
                        Text(transcriber.transcript)
                            .font(.subheadline)
                            .foregroundColor(.white)
                            .padding(12)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(Color(white: 0.12))
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.white.opacity(0.25), lineWidth: 1))
                            .cornerRadius(12)
                    }
                }

                VStack(alignment: .leading, spacing: 6) {
                    Text("Transcripción / Notas de la sesión")
                        .font(.caption.bold())
                        .foregroundColor(.gray)
                    TextEditor(text: $manualNotes)
                        .frame(minHeight: 120)
                        .scrollContentBackground(.hidden)
                        .padding(10)
                        .background(Color(white: 0.10))
                        .foregroundColor(.white)
                        .cornerRadius(12)
                }

                Button(action: generateSoapAndPlan) {
                    HStack {
                        if isGenerating { ProgressView().tint(.black) }
                        Text(isGenerating ? "Generando Nota SOAP + 5Ps…" : "Generar Nota SOAP + 5Ps + Plan")
                            .font(.subheadline.bold())
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 13)
                    .background(Color.white)
                    .foregroundColor(.black)
                    .cornerRadius(12)
                }
                .disabled(isGenerating || (manualNotes.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && transcriber.transcript.isEmpty))

                if !generatedSoap.isEmpty {
                    VStack(alignment: .leading, spacing: 10) {
                        Text("DOCUMENTO CLÍNICO GENERADO")
                            .font(.caption2.bold())
                            .tracking(1)
                            .foregroundColor(.gray)
                        Text(generatedSoap)
                            .font(.subheadline)
                            .foregroundColor(.white.opacity(0.92))
                            .textSelection(.enabled)

                        HStack(spacing: 10) {
                            Button(action: {
                                let p = patientName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "Paciente" : patientName.trimmingCharacters(in: .whitespacesAndNewlines)
                                NexusUnifiedCaseStore.appendRecord(patient: p, category: "SOAP + 5Ps", content: generatedSoap)
                                NexusHaptics.success()
                                savedBadge = "Guardado en expediente de \(p)"
                            }) {
                                Label("Guardar en expediente", systemImage: "folder.badge.plus")
                                    .font(.caption.bold())
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 10)
                                    .background(Color.white)
                                    .foregroundColor(.black)
                                    .cornerRadius(10)
                            }
                            Button(action: {
                                let p = patientName.isEmpty ? "Paciente" : patientName
                                nexusExportCleanPdf(title: "Nota Clínica SOAP + 5Ps — \(p)", subtitle: Date().formatted(date: .long, time: .shortened), bodyText: generatedSoap, filePrefix: "Nexus_SOAP")
                            }) {
                                Label("PDF", systemImage: "arrow.down.doc")
                                    .font(.caption.bold())
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 10)
                                    .background(Color(white: 0.16))
                                    .foregroundColor(.white)
                                    .cornerRadius(10)
                            }
                        }

                        if !savedBadge.isEmpty {
                            Text(savedBadge)
                                .font(.caption2.bold())
                                .foregroundColor(.white.opacity(0.8))
                        }
                    }
                    .padding(14)
                    .background(Color(white: 0.08))
                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.white.opacity(0.14), lineWidth: 1))
                    .cornerRadius(14)
                }
            }
            .padding()
        }
        .background(Color.black)
        .navigationTitle("Consulta en Vivo → SOAP")
        .onDisappear { transcriber.stop() }
    }

    private func generateSoapAndPlan() {
        transcriber.stop()
        let combined = [manualNotes, transcriber.transcript]
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
            .joined(separator: "\n")
        guard !combined.isEmpty else { return }
        isGenerating = true
        savedBadge = ""
        Task {
            let pLabel = patientName.isEmpty ? "Paciente" : patientName
            let prompt = """
            Genera una documentación clínica profesional completa para \(pLabel) a partir de esta transcripción de consulta:
            1) NOTA SOAP (Subjetivo, Objetivo, Análisis, Plan)
            2) HIPÓTESIS DIAGNÓSTICA Y DIFERENCIALES (DSM-5-TR / CIE-11)
            3) FORMULACIÓN 5Ps (Problema, Predisponentes, Precipitantes, Perpetuadores, Protectores)
            4) TAREAS Y PLAN PARA LA PRÓXIMA SESIÓN

            Transcripción:
            \(combined)
            """
            let res = await api.sendChat(text: prompt, history: [], isProfessional: true)
            await MainActor.run {
                isGenerating = false
                generatedSoap = res.reply ?? "No se pudo generar la nota en este momento."
            }
        }
    }
}

// MARK: - PRO #2: Expediente Unificado por Paciente / Caso + Informe Completo PDF

struct NexusCaseEntryRecord: Identifiable, Codable {
    let id: UUID
    let patientName: String
    let category: String
    let content: String
    let date: Date

    init(id: UUID = UUID(), patientName: String, category: String, content: String, date: Date = Date()) {
        self.id = id
        self.patientName = patientName
        self.category = category
        self.content = content
        self.date = date
    }
}

enum NexusUnifiedCaseStore {
    private static let key = "nexus_unified_patient_cases_v1"

    static func loadAll() -> [NexusCaseEntryRecord] {
        guard let data = UserDefaults.standard.data(forKey: key),
              let list = try? JSONDecoder().decode([NexusCaseEntryRecord].self, from: data) else { return [] }
        return list.sorted { $0.date > $1.date }
    }

    static func appendRecord(patient: String, category: String, content: String) {
        var all = loadAll()
        all.insert(NexusCaseEntryRecord(patientName: patient, category: category, content: content), at: 0)
        if let data = try? JSONEncoder().encode(all) {
            UserDefaults.standard.set(data, forKey: key)
        }
    }

    static func delete(id: UUID) {
        var all = loadAll()
        all.removeAll { $0.id == id }
        if let data = try? JSONEncoder().encode(all) {
            UserDefaults.standard.set(data, forKey: key)
        }
    }
}

struct NexusUnifiedPatientCaseView: View {
    @State private var records: [NexusCaseEntryRecord] = []
    @State private var selectedPatient = "Todos"
    @State private var newPatientName = ""
    @State private var newNoteText = ""

    private var patientNames: [String] {
        let fromRecords = records.map { $0.patientName }
        let fromScales = NexusClinicalStore.loadScaleResults().map { $0.patientName }
        let unique = Array(Set(fromRecords + fromScales)).sorted()
        return ["Todos"] + unique
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(patientNames, id: \.self) { name in
                            Button(action: { selectedPatient = name }) {
                                Text(name)
                                    .font(.caption.bold())
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 7)
                                    .background(selectedPatient == name ? Color.white : Color(white: 0.12))
                                    .foregroundColor(selectedPatient == name ? .black : .white)
                                    .cornerRadius(10)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }

                // Agregar nota rápida a expediente
                VStack(alignment: .leading, spacing: 8) {
                    TextField("Nombre del paciente / caso", text: $newPatientName)
                        .padding(11)
                        .background(Color(white: 0.10))
                        .foregroundColor(.white)
                        .cornerRadius(10)
                    TextField("Nota de evolución, hipótesis o acuerdo…", text: $newNoteText)
                        .padding(11)
                        .background(Color(white: 0.10))
                        .foregroundColor(.white)
                        .cornerRadius(10)
                    HStack(spacing: 8) {
                        Button(action: {
                            let p = newPatientName.trimmingCharacters(in: .whitespacesAndNewlines)
                            let n = newNoteText.trimmingCharacters(in: .whitespacesAndNewlines)
                            guard !p.isEmpty, !n.isEmpty else { return }
                            NexusUnifiedCaseStore.appendRecord(patient: p, category: "Evolución", content: n)
                            newNoteText = ""
                            records = NexusUnifiedCaseStore.loadAll()
                            selectedPatient = p
                        }) {
                            Text("Guardar en expediente")
                                .font(.caption.bold())
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 10)
                                .background(Color.white)
                                .foregroundColor(.black)
                                .cornerRadius(10)
                        }
                        if selectedPatient != "Todos" {
                            Button(action: exportCompleteReport) {
                                Label("Informe PDF", systemImage: "arrow.down.doc")
                                    .font(.caption.bold())
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 10)
                                    .background(Color(white: 0.16))
                                    .foregroundColor(.white)
                                    .cornerRadius(10)
                            }
                        }
                    }
                }
                .padding(14)
                .background(Color(white: 0.08))
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.white.opacity(0.12), lineWidth: 1))
                .cornerRadius(14)

                let filteredRecords = selectedPatient == "Todos" ? records : records.filter { $0.patientName == selectedPatient }
                let filteredScales = NexusClinicalStore.loadScaleResults().filter { selectedPatient == "Todos" || $0.patientName == selectedPatient }

                if !filteredScales.isEmpty {
                    Text("ESCALAS DEL EXPEDIENTE (\(filteredScales.count))")
                        .font(.caption2.bold())
                        .tracking(1)
                        .foregroundColor(.gray)
                    ForEach(filteredScales.prefix(6)) { sc in
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("\(sc.patientName) · \(sc.scaleName)")
                                    .font(.caption.bold())
                                    .foregroundColor(.white)
                                Text(sc.severity)
                                    .font(.caption2)
                                    .foregroundColor(.gray)
                            }
                            Spacer()
                            Text("\(sc.score)/\(sc.maxScore)")
                                .font(.subheadline.bold())
                                .foregroundColor(.white)
                        }
                        .padding(12)
                        .background(Color(white: 0.09))
                        .cornerRadius(12)
                    }
                }

                Text("NOTAS Y SOAP (\(filteredRecords.count))")
                    .font(.caption2.bold())
                    .tracking(1)
                    .foregroundColor(.gray)

                if filteredRecords.isEmpty {
                    Text("Las notas SOAP y evoluciones guardadas por paciente aparecerán aquí.")
                        .font(.caption)
                        .foregroundColor(.gray)
                } else {
                    ForEach(filteredRecords) { rec in
                        VStack(alignment: .leading, spacing: 6) {
                            HStack {
                                Text("\(rec.patientName) · \(rec.category)")
                                    .font(.caption.bold())
                                    .foregroundColor(.white)
                                Spacer()
                                Text(rec.date.formatted(date: .abbreviated, time: .shortened))
                                    .font(.caption2)
                                    .foregroundColor(.gray)
                            }
                            Text(rec.content)
                                .font(.caption)
                                .foregroundColor(.white.opacity(0.86))
                                .lineLimit(8)
                        }
                        .padding(12)
                        .background(Color(white: 0.09))
                        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.white.opacity(0.10), lineWidth: 0.8))
                        .cornerRadius(12)
                    }
                }
            }
            .padding()
        }
        .background(Color.black)
        .navigationTitle("Expedientes de Casos")
        .onAppear { records = NexusUnifiedCaseStore.loadAll() }
    }

    private func exportCompleteReport() {
        let p = selectedPatient
        let recs = records.filter { $0.patientName == p }
        let scales = NexusClinicalStore.loadScaleResults().filter { $0.patientName == p }
        var body = "EXPEDIENTE CLÍNICO UNIFICADO\nPaciente / Caso: \(p)\nFecha de emisión: \(Date().formatted(date: .long, time: .shortened))\n\n"
        if !scales.isEmpty {
            body += "=== ESCALAS PSICOMÉTRICAS ===\n"
            for sc in scales {
                body += "- \(sc.scaleName): \(sc.score)/\(sc.maxScore) (\(sc.severity)) — \(sc.date.formatted(date: .abbreviated, time: .omitted))\n"
            }
            body += "\n"
        }
        if !recs.isEmpty {
            body += "=== NOTAS CLÍNICAS Y SOAP ===\n"
            for r in recs {
                body += "[\(r.date.formatted(date: .abbreviated, time: .shortened)) · \(r.category)]\n\(r.content)\n\n"
            }
        }
        nexusExportCleanPdf(title: "Informe Clínico Completo — \(p)", subtitle: "Nexus Studios · Expediente Profesional", bodyText: body, filePrefix: "Expediente_\(p)")
    }
}

// MARK: - PRO #3: Banco de Casos «Ponme a prueba» con Rúbrica, Nota 1-10 e Historial

struct NexusExamHistoryItem: Identifiable, Codable {
    let id: UUID
    let topic: String
    let level: String
    let feedback: String
    let date: Date

    init(id: UUID = UUID(), topic: String, level: String, feedback: String, date: Date = Date()) {
        self.id = id
        self.topic = topic
        self.level = level
        self.feedback = feedback
        self.date = date
    }
}

struct NexusCaseExamBankView: View {
    @EnvironmentObject var api: NexusAPIClient
    @State private var selectedLevel = "Clínico"
    @State private var topic = "Trastorno de ansiedad / depresión"
    @State private var generatedCase = ""
    @State private var userAnswer = ""
    @State private var evaluationResult = ""
    @State private var isLoading = false
    @State private var history: [NexusExamHistoryItem] = []

    private let levels = ["Estudiante", "Clínico", "Experto"]
    private let historyKey = "nexus_case_exam_history_v1"

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Picker("Nivel", selection: $selectedLevel) {
                    ForEach(levels, id: \.self) { Text($0).tag($0) }
                }
                .pickerStyle(.segmented)

                TextField("Área o tema del caso (ej. TLP, TOC, pareja, forense…)", text: $topic)
                    .padding(12)
                    .background(Color(white: 0.10))
                    .foregroundColor(.white)
                    .cornerRadius(12)

                Button(action: generateNewCase) {
                    HStack {
                        if isLoading && generatedCase.isEmpty { ProgressView().tint(.black) }
                        Text("Generar caso práctico (\(selectedLevel))")
                            .font(.subheadline.bold())
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 12)
                    .background(Color.white)
                    .foregroundColor(.black)
                    .cornerRadius(12)
                }
                .disabled(isLoading)

                if !generatedCase.isEmpty {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("CASO PARA EVALUAR")
                            .font(.caption2.bold())
                            .tracking(1)
                            .foregroundColor(.gray)
                        Text(generatedCase)
                            .font(.subheadline)
                            .foregroundColor(.white.opacity(0.92))
                    }
                    .padding(14)
                    .background(Color(white: 0.09))
                    .cornerRadius(14)

                    VStack(alignment: .leading, spacing: 6) {
                        Text("Tu diagnóstico, formulación 5Ps y plan de intervención")
                            .font(.caption.bold())
                            .foregroundColor(.gray)
                        TextEditor(text: $userAnswer)
                            .frame(minHeight: 110)
                            .scrollContentBackground(.hidden)
                            .padding(10)
                            .background(Color(white: 0.10))
                            .foregroundColor(.white)
                            .cornerRadius(12)
                    }

                    Button(action: evaluateUserAnswer) {
                        HStack {
                            if isLoading { ProgressView().tint(.black) }
                            Text("Evaluar con rúbrica (Nota 1 al 10)")
                                .font(.subheadline.bold())
                        }
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                        .background(Color.white)
                        .foregroundColor(.black)
                        .cornerRadius(12)
                    }
                    .disabled(isLoading || userAnswer.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }

                if !evaluationResult.isEmpty {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("EVALUACIÓN Y RÚBRICA")
                            .font(.caption2.bold())
                            .tracking(1)
                            .foregroundColor(.gray)
                        Text(evaluationResult)
                            .font(.subheadline)
                            .foregroundColor(.white.opacity(0.92))
                            .textSelection(.enabled)
                    }
                    .padding(14)
                    .background(Color(white: 0.08))
                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.white.opacity(0.16), lineWidth: 1))
                    .cornerRadius(14)
                }

                if !history.isEmpty {
                    Text("HISTORIAL DE PRÁCTICAS (\(history.count))")
                        .font(.caption2.bold())
                        .tracking(1)
                        .foregroundColor(.gray)
                    ForEach(history.prefix(6)) { item in
                        VStack(alignment: .leading, spacing: 4) {
                            HStack {
                                Text("\(item.level) · \(item.topic)")
                                    .font(.caption.bold())
                                    .foregroundColor(.white)
                                Spacer()
                                Text(item.date.formatted(date: .abbreviated, time: .omitted))
                                    .font(.caption2)
                                    .foregroundColor(.gray)
                            }
                            Text(item.feedback)
                                .font(.caption2)
                                .foregroundColor(.white.opacity(0.75))
                                .lineLimit(3)
                        }
                        .padding(12)
                        .background(Color(white: 0.08))
                        .cornerRadius(12)
                    }
                }
            }
            .padding()
        }
        .background(Color.black)
        .navigationTitle("Ponme a prueba · Casos")
        .onAppear {
            if let data = UserDefaults.standard.data(forKey: historyKey),
               let list = try? JSONDecoder().decode([NexusExamHistoryItem].self, from: data) {
                history = list
            }
        }
    }

    private func generateNewCase() {
        isLoading = true
        evaluationResult = ""
        userAnswer = ""
        Task {
            let prompt = "Crea un caso clínico psicológico realista y desafiante de nivel \(selectedLevel) sobre: \(topic). Incluye motivo de consulta, historia breve, signos observables y contexto. Termina pidiendo al evaluado: 1) Hipótesis diagnóstica y diferenciales (DSM-5-TR/CIE-11), 2) Formulación 5Ps, 3) Plan de intervención. NO des todavía las respuestas."
            let res = await api.sendChat(text: prompt, history: [], isProfessional: true)
            await MainActor.run {
                isLoading = false
                generatedCase = res.reply ?? ""
            }
        }
    }

    private func evaluateUserAnswer() {
        isLoading = true
        Task {
            let prompt = """
            Evalúa críticamente la respuesta del estudiante/clínico (Nivel: \(selectedLevel)) al siguiente caso.
            Entrega:
            - NOTA FINAL DEL 1 AL 10
            - RÚBRICA DETALLADA (Diagnóstico diferencial, Formulación 5Ps, Plan de intervención)
            - ACIERTOS, ERRORES / PUNTOS CIEGOS Y RESPUESTA MODELO IDEAL

            CASO:
            \(generatedCase)

            RESPUESTA DEL EVALUADO:
            \(userAnswer)
            """
            let res = await api.sendChat(text: prompt, history: [], isProfessional: true)
            await MainActor.run {
                isLoading = false
                let reply = res.reply ?? ""
                evaluationResult = reply
                if !reply.isEmpty {
                    history.insert(NexusExamHistoryItem(topic: topic, level: selectedLevel, feedback: reply), at: 0)
                    if let data = try? JSONEncoder().encode(history) {
                        UserDefaults.standard.set(data, forKey: historyKey)
                    }
                }
            }
        }
    }
}

// MARK: - PRO #5: Consentimiento Informado + Hojas de Tareas Listas para WhatsApp / PDF

struct NexusPatientSheetsGeneratorView: View {
    @State private var patientName = ""
    @State private var therapistName = ""
    @State private var selectedTemplate = 0
    @State private var copiedNotice = false

    private let templates: [(title: String, body: (String, String) -> String)] = [
        ("Consentimiento Informado", { p, t in
            """
            CONSENTIMIENTO INFORMADO DE ATENCIÓN PSICOLÓGICA

            Paciente: \(p)
            Profesional responsable: \(t)
            Fecha: \(Date().formatted(date: .long, time: .omitted))

            1. Naturaleza del proceso: Las sesiones tienen fines de evaluación, orientación e intervención psicológica basada en evidencia.
            2. Confidencialidad: Toda la información compartida es estrictamente confidencial, salvo riesgo inminente para la vida propia o de terceros, o mandato judicial expreso.
            3. Participación voluntaria: El/la paciente puede hacer preguntas, acordar objetivos o suspender el proceso en cualquier momento.

            Firma del paciente: _______________________
            Firma del profesional: ____________________
            """
        }),
        ("Autorregistro TCC", { p, _ in
            """
            HOJA DE AUTORREGISTRO COGNITIVO (TCC) — \(p)

            1. Situación exacta (¿Qué pasó, dónde y con quién?):
            2. Emoción principal (0 a 10):
            3. Pensamiento automático inmediato:
            4. Evidencia a favor y en contra de ese pensamiento:
            5. Pensamiento alternativo más equilibrado:
            6. Emoción después del reencuadre (0 a 10):
            """
        }),
        ("Plan de Crisis Personal", { p, t in
            """
            PLAN DE SEGURIDAD Y REGULACIÓN — \(p)
            Psicólogo/a: \(t)

            1. Mis señales tempranas de alerta:
            2. Tres acciones que me ayudan a bajar la activación en 5 minutos (respiración 4-7-8, agua fría, caminar):
            3. Personas de confianza a quienes puedo llamar:
            4. Profesionales y líneas de emergencia locales:
            5. Compromiso de entorno seguro:
            """
        }),
        ("Higiene del Sueño", { p, _ in
            """
            GUÍA PRÁCTICA DE HIGIENE DEL SUEÑO — \(p)

            - Mantén la misma hora para despertar todos los días (incluso fines de semana).
            - Evita pantallas brillantes y cafeína al menos 60 min / 6 horas antes de dormir.
            - Usa la cama únicamente para dormir; si pasan 20 minutos sin conciliar el sueño, levántate y realiza una actividad tranquila con luz tenue.
            - Registra hora de acostarte, despertares y nivel de descanso (1-10) durante 7 días.
            """
        }),
        ("Límites Sanos", { p, _ in
            """
            EJERCICIO DE LÍMITES ASERTIVOS — \(p)

            Fórmula de comunicación firme y serena:
            1. Hecho concreto (sin atacar): "Cuando ocurre [hecho]..."
            2. Impacto personal: "...me siento [emoción] / necesito [necesidad]."
            3. Límite claro: "A partir de ahora voy a [acción concreta que depende de mí]."

            Escribe 2 límites que practicarás esta semana:
            1)
            2)
            """
        })
    ]

    var body: some View {
        let p = patientName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "Paciente" : patientName.trimmingCharacters(in: .whitespacesAndNewlines)
        let t = therapistName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "Psicólogo/a Clínico" : therapistName.trimmingCharacters(in: .whitespacesAndNewlines)
        let current = templates[selectedTemplate]
        let rendered = current.body(p, t)

        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(Array(templates.enumerated()), id: \.offset) { idx, item in
                            Button(action: { selectedTemplate = idx }) {
                                Text(item.title)
                                    .font(.caption.bold())
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 8)
                                    .background(selectedTemplate == idx ? Color.white : Color(white: 0.12))
                                    .foregroundColor(selectedTemplate == idx ? .black : .white)
                                    .cornerRadius(10)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }

                TextField("Nombre del paciente", text: $patientName)
                    .padding(11)
                    .background(Color(white: 0.10))
                    .foregroundColor(.white)
                    .cornerRadius(10)

                TextField("Tu nombre (psicólogo/a)", text: $therapistName)
                    .padding(11)
                    .background(Color(white: 0.10))
                    .foregroundColor(.white)
                    .cornerRadius(10)

                Text(rendered)
                    .font(.caption)
                    .foregroundColor(.white.opacity(0.9))
                    .padding(14)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Color(white: 0.08))
                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.white.opacity(0.14), lineWidth: 1))
                    .cornerRadius(12)

                HStack(spacing: 10) {
                    Button(action: {
                        UIPasteboard.general.string = rendered
                        NexusHaptics.success()
                        copiedNotice = true
                    }) {
                        Label(copiedNotice ? "Copiado para WhatsApp" : "Copiar para WhatsApp", systemImage: "doc.on.doc")
                            .font(.caption.bold())
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 12)
                            .background(Color.white)
                            .foregroundColor(.black)
                            .cornerRadius(12)
                    }
                    Button(action: {
                        nexusExportCleanPdf(title: current.title, subtitle: "\(p) · \(t)", bodyText: rendered, filePrefix: "Nexus_Ficha")
                    }) {
                        Label("PDF", systemImage: "arrow.down.doc")
                            .font(.caption.bold())
                            .padding(.horizontal, 16)
                            .padding(.vertical, 12)
                            .background(Color(white: 0.16))
                            .foregroundColor(.white)
                            .cornerRadius(12)
                    }
                }
            }
            .padding()
        }
        .background(Color.black)
        .navigationTitle("Consentimiento y Fichas")
    }
}

// MARK: - FREE #3: Modo «Decisión Difícil» (Puntos Ciegos en 10 segundos)

struct NexusHardDecisionView: View {
    @EnvironmentObject var api: NexusAPIClient
    @State private var dilemma = ""
    @State private var analysis = ""
    @State private var isLoading = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("Cuéntame el dilema real (trabajo, relación, dinero, estudios) y recibe un análisis directo sin filtros: puntos ciegos, riesgos reales y 2 caminos concretos.")
                    .font(.caption)
                    .foregroundColor(.white.opacity(0.68))

                TextEditor(text: $dilemma)
                    .frame(minHeight: 120)
                    .scrollContentBackground(.hidden)
                    .padding(10)
                    .background(Color(white: 0.10))
                    .foregroundColor(.white)
                    .cornerRadius(12)

                Button(action: analyzeDecision) {
                    HStack {
                        if isLoading { ProgressView().tint(.black) }
                        Text(isLoading ? "Analizando puntos ciegos…" : "Analizar decisión ahora")
                            .font(.subheadline.bold())
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 13)
                    .background(Color.white)
                    .foregroundColor(.black)
                    .cornerRadius(12)
                }
                .disabled(isLoading || dilemma.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)

                if !analysis.isEmpty {
                    Text(analysis)
                        .font(.subheadline)
                        .foregroundColor(.white.opacity(0.92))
                        .padding(14)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(Color(white: 0.08))
                        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.white.opacity(0.14), lineWidth: 1))
                        .cornerRadius(14)
                        .textSelection(.enabled)
                }
            }
            .padding()
        }
        .background(Color.black)
        .navigationTitle("Decisión Difícil")
    }

    private func analyzeDecision() {
        let clean = dilemma.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        isLoading = true
        Task {
            let prompt = """
            Analiza esta decisión difícil de forma honesta, directa y sin sermones:
            1) LO QUE ESTÁ EN JUEGO REALMENTE
            2) PUNTOS CIEGOS Y SESGOS QUE PODRÍAS NO ESTAR VIENDO
            3) PROS Y RIESGOS REALES DE CADA OPCIÓN
            4) 2 CAMINOS CONCRETOS CON PRIMER PASO HOY

            Dilema:
            \(clean)
            """
            let res = await api.sendChat(text: prompt, history: [], isProfessional: false)
            await MainActor.run {
                isLoading = false
                analysis = res.reply ?? "No se pudo completar el análisis."
            }
        }
    }
}

// MARK: - FREE #4: Notas de Voz Desordenadas → Plan Claro (Transcripción Automática)

struct NexusVoiceToPlanView: View {
    @EnvironmentObject var api: NexusAPIClient
    @StateObject private var transcriber = NexusLiveSpeechTranscriber()
    @State private var rawNotes = ""
    @State private var structuredPlan = ""
    @State private var isLoading = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("Habla en voz alta 1–3 minutos sacando todo lo que tienes en la cabeza. Nexus transcribe automáticamente lo que dices y te devuelve un plan ordenado en pasos claros.")
                    .font(.caption)
                    .foregroundColor(.white.opacity(0.68))

                Button(action: {
                    NexusHaptics.medium()
                    if transcriber.isRecording {
                        transcriber.stop()
                        if !transcriber.transcript.isEmpty {
                            rawNotes = rawNotes.isEmpty ? transcriber.transcript : "\(rawNotes)\n\(transcriber.transcript)"
                        }
                    } else {
                        transcriber.transcript = ""
                        transcriber.start(localeIdentifier: api.appLanguage == "en" ? "en-US" : "es-ES")
                    }
                }) {
                    HStack(spacing: 8) {
                        Image(systemName: transcriber.isRecording ? "stop.circle.fill" : "mic.fill")
                        Text(transcriber.isRecording ? "Detener voz" : "Hablar ahora (transcripción en vivo)")
                            .font(.subheadline.bold())
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 13)
                    .background(transcriber.isRecording ? Color.red.opacity(0.85) : Color.white)
                    .foregroundColor(transcriber.isRecording ? .white : .black)
                    .cornerRadius(12)
                }
                .buttonStyle(.plain)

                if transcriber.isRecording && !transcriber.transcript.isEmpty {
                    Text(transcriber.transcript)
                        .font(.subheadline)
                        .foregroundColor(.white)
                        .padding(12)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(Color(white: 0.12))
                        .cornerRadius(12)
                }

                TextEditor(text: $rawNotes)
                    .frame(minHeight: 110)
                    .scrollContentBackground(.hidden)
                    .padding(10)
                    .background(Color(white: 0.10))
                    .foregroundColor(.white)
                    .cornerRadius(12)

                Button(action: convertToPlan) {
                    HStack {
                        if isLoading { ProgressView().tint(.black) }
                        Text(isLoading ? "Ordenando ideas…" : "Convertir en Plan Claro")
                            .font(.subheadline.bold())
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 13)
                    .background(Color.white)
                    .foregroundColor(.black)
                    .cornerRadius(12)
                }
                .disabled(isLoading || (rawNotes.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && transcriber.transcript.isEmpty))

                if !structuredPlan.isEmpty {
                    Text(structuredPlan)
                        .font(.subheadline)
                        .foregroundColor(.white.opacity(0.92))
                        .padding(14)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(Color(white: 0.08))
                        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.white.opacity(0.14), lineWidth: 1))
                        .cornerRadius(14)
                        .textSelection(.enabled)
                }
            }
            .padding()
        }
        .background(Color.black)
        .navigationTitle("Voz → Plan Claro")
        .onDisappear { transcriber.stop() }
    }

    private func convertToPlan() {
        transcriber.stop()
        let combined = [rawNotes, transcriber.transcript]
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
            .joined(separator: "\n")
        guard !combined.isEmpty else { return }
        isLoading = true
        Task {
            let prompt = "Ordena estas notas habladas en voz alta en: 1) IDEAS CLAVE (resumen limpio), 2) PRIORIDADES DE HOY (máximo 3), 3) PASOS CONCRETOS ACCIONABLES:\n\n\(combined)"
            let res = await api.sendChat(text: prompt, history: [], isProfessional: false)
            await MainActor.run {
                isLoading = false
                structuredPlan = res.reply ?? ""
            }
        }
    }
}

// MARK: - FREE #5: Memoria Personal Real (Visible y Editable)

struct NexusPersonalMemoryEditorView: View {
    @State private var memories: [MemoryInsightItem] = []
    @State private var newCategory = "Personal"
    @State private var newContent = ""
    private let categories = ["Personal", "Metas", "Personas", "Trabajo / Estudio"]

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("Nexus recuerda estos datos entre conversaciones para no repetir tu historia. Añade o borra cualquier recuerdo cuando quieras.")
                    .font(.caption)
                    .foregroundColor(.white.opacity(0.68))

                VStack(alignment: .leading, spacing: 8) {
                    Picker("Categoría", selection: $newCategory) {
                        ForEach(categories, id: \.self) { Text($0).tag($0) }
                    }
                    .pickerStyle(.segmented)

                    TextField("Ej. Estudio psicología, mi meta este mes es…", text: $newContent)
                        .padding(11)
                        .background(Color(white: 0.10))
                        .foregroundColor(.white)
                        .cornerRadius(10)

                    Button(action: {
                        let clean = newContent.trimmingCharacters(in: .whitespacesAndNewlines)
                        guard !clean.isEmpty else { return }
                        NexusMemoryStore.addInsight(category: newCategory, content: clean)
                        NexusHaptics.success()
                        newContent = ""
                        memories = NexusMemoryStore.load()
                    }) {
                        Text("Guardar en memoria de Nexus")
                            .font(.caption.bold())
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 10)
                            .background(Color.white)
                            .foregroundColor(.black)
                            .cornerRadius(10)
                    }
                }
                .padding(14)
                .background(Color(white: 0.08))
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.white.opacity(0.12), lineWidth: 1))
                .cornerRadius(14)

                if memories.isEmpty {
                    Text("Aún no hay recuerdos guardados.")
                        .font(.caption)
                        .foregroundColor(.gray)
                } else {
                    ForEach(memories) { item in
                        HStack(alignment: .top, spacing: 10) {
                            VStack(alignment: .leading, spacing: 4) {
                                Text(item.category.uppercased())
                                    .font(.caption2.bold())
                                    .foregroundColor(.white.opacity(0.55))
                                Text(item.content)
                                    .font(.subheadline)
                                    .foregroundColor(.white.opacity(0.92))
                            }
                            Spacer()
                            Button(action: {
                                NexusMemoryStore.delete(id: item.id)
                                NexusHaptics.light()
                                memories = NexusMemoryStore.load()
                            }) {
                                Image(systemName: "trash")
                                    .font(.caption)
                                    .foregroundColor(.white.opacity(0.55))
                                    .padding(6)
                            }
                            .buttonStyle(.plain)
                        }
                        .padding(12)
                        .background(Color(white: 0.09))
                        .cornerRadius(12)
                    }
                }
            }
            .padding()
        }
        .background(Color.black)
        .navigationTitle("Memoria de Nexus")
        .onAppear { memories = NexusMemoryStore.load() }
    }
}
