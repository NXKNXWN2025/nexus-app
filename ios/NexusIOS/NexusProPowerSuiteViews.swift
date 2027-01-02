import SwiftUI
import AVFoundation
import UIKit

private func nexusPostProPower(path: String, body: [String: Any]) async -> [String: Any]? {
    guard let url = URL(string: "https://nexus-backend-b0vm.onrender.com\(path)") else { return nil }
    var req = URLRequest(url: url)
    req.httpMethod = "POST"
    req.setValue("application/json", forHTTPHeaderField: "Content-Type")
    req.timeoutInterval = 75
    req.httpBody = try? JSONSerialization.data(withJSONObject: body)
    do {
        let (data, _) = try await URLSession.shared.data(for: req)
        return try? JSONSerialization.jsonObject(with: data) as? [String: Any]
    } catch {
        return nil
    }
}

private func nexusShareTempFile(data: Data, filename: String) {
    let url = FileManager.default.temporaryDirectory.appendingPathComponent(filename)
    if (try? data.write(to: url)) != nil {
        let vc = UIActivityViewController(activityItems: [url], applicationActivities: nil)
        if let scene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
           let root = scene.windows.first?.rootViewController {
            root.present(vc, animated: true)
        }
    }
}

// MARK: - 1. Deep Research (Investigación Profunda con Fuentes Reales)

struct NexusDeepResearchView: View {
    @EnvironmentObject var api: NexusAPIClient
    @State private var topic = ""
    @State private var report = ""
    @State private var isLoading = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("Ejecuta una investigación profunda conectada a internet y genera un informe estructurado con evidencia actual y referencias en formato APA 7.")
                    .font(.caption)
                    .foregroundColor(.white.opacity(0.68))

                TextField("Ej. Eficacia de ACT vs TCC en trastorno de pánico 2025–2027", text: $topic)
                    .padding(12)
                    .background(Color(white: 0.10))
                    .foregroundColor(.white)
                    .cornerRadius(12)

                Button(action: runResearch) {
                    HStack {
                        if isLoading { ProgressView().tint(.black) }
                        Text(isLoading ? "Investigando fuentes reales…" : "Iniciar Deep Research")
                            .font(.subheadline.bold())
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 13)
                    .background(Color.white)
                    .foregroundColor(.black)
                    .cornerRadius(12)
                }
                .disabled(isLoading || topic.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)

                if !report.isEmpty {
                    VStack(alignment: .leading, spacing: 10) {
                        Text(report)
                            .font(.subheadline)
                            .foregroundColor(.white.opacity(0.92))
                            .textSelection(.enabled)
                        Button(action: {
                            UIPasteboard.general.string = report
                            NexusHaptics.success()
                        }) {
                            Label("Copiar informe completo", systemImage: "doc.on.doc")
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
                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.white.opacity(0.14), lineWidth: 1))
                    .cornerRadius(14)
                }
            }
            .padding()
        }
        .background(Color.black)
        .navigationTitle("Deep Research")
    }

    private func runResearch() {
        isLoading = true
        Task {
            let res = await nexusPostProPower(path: "/api/ai/deep-research", body: [
                "topic": topic,
                "language": api.appLanguage
            ])
            await MainActor.run {
                isLoading = false
                report = (res?["report"] as? String) ?? (res?["error"] as? String) ?? "No se pudo completar la investigación."
            }
        }
    }
}

// MARK: - 2. Proyectos Multi-Documento (estilo NotebookLM)

struct NexusProjectDocItem: Identifiable, Codable {
    let id: UUID
    let title: String
    let text: String
    init(id: UUID = UUID(), title: String, text: String) {
        self.id = id; self.title = title; self.text = text
    }
}

struct NexusNotebookProjectView: View {
    @EnvironmentObject var api: NexusAPIClient
    @State private var projectTitle = "Mi Proyecto / Materia"
    @State private var docTitle = ""
    @State private var docBody = ""
    @State private var docs: [NexusProjectDocItem] = []
    @State private var question = ""
    @State private var answer = ""
    @State private var isLoading = false

    private let storeKey = "nexus_notebook_docs_v1"

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                TextField("Nombre del proyecto o materia", text: $projectTitle)
                    .padding(11)
                    .background(Color(white: 0.10))
                    .foregroundColor(.white)
                    .cornerRadius(10)

                VStack(alignment: .leading, spacing: 8) {
                    Text("AÑADIR DOCUMENTO AL PROYECTO (\(docs.count))")
                        .font(.caption2.bold()).tracking(1).foregroundColor(.gray)
                    TextField("Título (ej. Capítulo 1, Expediente A)", text: $docTitle)
                        .padding(10).background(Color(white: 0.12)).foregroundColor(.white).cornerRadius(9)
                    TextEditor(text: $docBody)
                        .frame(minHeight: 80).scrollContentBackground(.hidden)
                        .padding(8).background(Color(white: 0.12)).foregroundColor(.white).cornerRadius(9)
                    Button(action: {
                        let t = docTitle.trimmingCharacters(in: .whitespacesAndNewlines)
                        let b = docBody.trimmingCharacters(in: .whitespacesAndNewlines)
                        guard !b.isEmpty else { return }
                        docs.append(NexusProjectDocItem(title: t.isEmpty ? "Documento \(docs.count + 1)" : t, text: b))
                        saveDocs()
                        docTitle = ""; docBody = ""
                    }) {
                        Text("Agregar al proyecto")
                            .font(.caption.bold()).frame(maxWidth: .infinity).padding(.vertical, 9)
                            .background(Color.white).foregroundColor(.black).cornerRadius(9)
                    }
                }
                .padding(12).background(Color(white: 0.08)).cornerRadius(12)

                ForEach(docs) { d in
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(d.title).font(.caption.bold()).foregroundColor(.white)
                            Text(d.text).font(.caption2).foregroundColor(.gray).lineLimit(1)
                        }
                        Spacer()
                        Button(action: { docs.removeAll { $0.id == d.id }; saveDocs() }) {
                            Image(systemName: "trash").font(.caption).foregroundColor(.gray)
                        }
                    }
                    .padding(10).background(Color(white: 0.09)).cornerRadius(10)
                }

                TextField("Pregunta cruzando todos tus documentos…", text: $question)
                    .padding(12).background(Color(white: 0.10)).foregroundColor(.white).cornerRadius(12)

                Button(action: askProject) {
                    HStack {
                        if isLoading { ProgressView().tint(.black) }
                        Text(isLoading ? "Cruzando documentos…" : "Preguntar al Proyecto")
                            .font(.subheadline.bold())
                    }
                    .frame(maxWidth: .infinity).padding(.vertical, 12)
                    .background(Color.white).foregroundColor(.black).cornerRadius(12)
                }
                .disabled(isLoading || docs.isEmpty || question.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)

                if !answer.isEmpty {
                    Text(answer)
                        .font(.subheadline).foregroundColor(.white.opacity(0.92))
                        .padding(14).frame(maxWidth: .infinity, alignment: .leading)
                        .background(Color(white: 0.08)).cornerRadius(14).textSelection(.enabled)
                }
            }
            .padding()
        }
        .background(Color.black)
        .navigationTitle("Proyectos Multi-Doc")
        .onAppear {
            if let data = UserDefaults.standard.data(forKey: storeKey),
               let saved = try? JSONDecoder().decode([NexusProjectDocItem].self, from: data) {
                docs = saved
            }
        }
    }

    private func saveDocs() {
        if let data = try? JSONEncoder().encode(docs) {
            UserDefaults.standard.set(data, forKey: storeKey)
        }
    }

    private func askProject() {
        isLoading = true
        Task {
            let payloadDocs = docs.map { ["title": $0.title, "text": $0.text] }
            let res = await nexusPostProPower(path: "/api/ai/project-chat", body: [
                "projectTitle": projectTitle,
                "documents": payloadDocs,
                "question": question,
                "language": api.appLanguage
            ])
            await MainActor.run {
                isLoading = false
                answer = (res?["reply"] as? String) ?? (res?["error"] as? String) ?? "Sin respuesta."
            }
        }
    }
}

// MARK: - 3. Generador Real de Archivos Office (.docx / .pptx / .xlsx)

struct NexusOfficeGeneratorView: View {
    @EnvironmentObject var api: NexusAPIClient
    @State private var format = "docx"
    @State private var title = ""
    @State private var instructions = ""
    @State private var previewText = ""
    @State private var lastFilename = ""
    @State private var lastFileData: Data? = nil
    @State private var isLoading = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Picker("Formato", selection: $format) {
                    Text("Word (.docx)").tag("docx")
                    Text("Slides (.pptx)").tag("pptx")
                    Text("Excel (.xlsx)").tag("xlsx")
                }
                .pickerStyle(.segmented)

                TextField("Título del archivo", text: $title)
                    .padding(12).background(Color(white: 0.10)).foregroundColor(.white).cornerRadius(12)

                TextEditor(text: $instructions)
                    .frame(minHeight: 110).scrollContentBackground(.hidden)
                    .padding(10).background(Color(white: 0.10)).foregroundColor(.white).cornerRadius(12)

                Button(action: buildFile) {
                    HStack {
                        if isLoading { ProgressView().tint(.black) }
                        Text(isLoading ? "Construyendo archivo .\(format)…" : "Generar archivo .\(format) real")
                            .font(.subheadline.bold())
                    }
                    .frame(maxWidth: .infinity).padding(.vertical, 13)
                    .background(Color.white).foregroundColor(.black).cornerRadius(12)
                }
                .disabled(isLoading || title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)

                if let fileData = lastFileData {
                    Button(action: { nexusShareTempFile(data: fileData, filename: lastFilename) }) {
                        Label("Descargar / Compartir \(lastFilename)", systemImage: "square.and.arrow.up")
                            .font(.subheadline.bold())
                            .frame(maxWidth: .infinity).padding(.vertical, 12)
                            .background(Color(white: 0.16)).foregroundColor(.white).cornerRadius(12)
                    }
                }

                if !previewText.isEmpty {
                    Text(previewText)
                        .font(.caption).foregroundColor(.white.opacity(0.86))
                        .padding(14).frame(maxWidth: .infinity, alignment: .leading)
                        .background(Color(white: 0.08)).cornerRadius(14).textSelection(.enabled)
                }
            }
            .padding()
        }
        .background(Color.black)
        .navigationTitle("Crear Word / Slides / Excel")
    }

    private func buildFile() {
        isLoading = true
        lastFileData = nil
        Task {
            let res = await nexusPostProPower(path: "/api/ai/generate-office", body: [
                "format": format,
                "title": title,
                "instructions": instructions.isEmpty ? title : instructions,
                "language": api.appLanguage
            ])
            await MainActor.run {
                isLoading = false
                previewText = (res?["previewText"] as? String) ?? (res?["error"] as? String) ?? ""
                if let b64 = res?["base64"] as? String, let data = Data(base64Encoded: b64) {
                    lastFilename = (res?["filename"] as? String) ?? "Nexus.\(format)"
                    lastFileData = data
                    NexusHaptics.success()
                }
            }
        }
    }
}

// MARK: - 4. PDF / Apuntes → Audio de Estudio Narrado (estilo NotebookLM Audio)

struct NexusStudyAudioView: View {
    @EnvironmentObject var api: NexusAPIClient
    @State private var title = ""
    @State private var sourceText = ""
    @State private var script = ""
    @State private var audioData: Data? = nil
    @State private var player: AVAudioPlayer? = nil
    @State private var isPlaying = false
    @State private var isLoading = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("Pega tus apuntes o capítulo de estudio y Nexus sintetiza un audio narrado listo para escuchar caminando o en el carro.")
                    .font(.caption).foregroundColor(.white.opacity(0.68))

                TextField("Tema del audio de estudio", text: $title)
                    .padding(12).background(Color(white: 0.10)).foregroundColor(.white).cornerRadius(12)

                TextEditor(text: $sourceText)
                    .frame(minHeight: 120).scrollContentBackground(.hidden)
                    .padding(10).background(Color(white: 0.10)).foregroundColor(.white).cornerRadius(12)

                Button(action: createAudio) {
                    HStack {
                        if isLoading { ProgressView().tint(.black) }
                        Text(isLoading ? "Sintetizando audio de estudio…" : "Generar Audio de Estudio")
                            .font(.subheadline.bold())
                    }
                    .frame(maxWidth: .infinity).padding(.vertical, 13)
                    .background(Color.white).foregroundColor(.black).cornerRadius(12)
                }
                .disabled(isLoading || sourceText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)

                if let data = audioData {
                    HStack(spacing: 10) {
                        Button(action: { togglePlay(data: data) }) {
                            Label(isPlaying ? "Detener audio" : "Reproducir ahora", systemImage: isPlaying ? "stop.fill" : "play.fill")
                                .font(.subheadline.bold())
                                .frame(maxWidth: .infinity).padding(.vertical, 12)
                                .background(Color.white).foregroundColor(.black).cornerRadius(12)
                        }
                        Button(action: { nexusShareTempFile(data: data, filename: "Nexus_Estudio.wav") }) {
                            Label("WAV", systemImage: "square.and.arrow.up")
                                .font(.caption.bold())
                                .padding(.horizontal, 14).padding(.vertical, 12)
                                .background(Color(white: 0.16)).foregroundColor(.white).cornerRadius(12)
                        }
                    }
                }

                if !script.isEmpty {
                    Text(script)
                        .font(.caption).foregroundColor(.white.opacity(0.86))
                        .padding(14).frame(maxWidth: .infinity, alignment: .leading)
                        .background(Color(white: 0.08)).cornerRadius(14)
                }
            }
            .padding()
        }
        .background(Color.black)
        .navigationTitle("Audio de Estudio")
        .onDisappear { player?.stop() }
    }

    private func createAudio() {
        isLoading = true
        player?.stop(); isPlaying = false
        Task {
            let res = await nexusPostProPower(path: "/api/ai/study-audio", body: [
                "title": title.isEmpty ? "Resumen de estudio" : title,
                "sourceText": sourceText,
                "language": api.appLanguage
            ])
            await MainActor.run {
                isLoading = false
                script = (res?["script"] as? String) ?? (res?["error"] as? String) ?? ""
                if let b64 = res?["audioBase64"] as? String, let data = Data(base64Encoded: b64) {
                    audioData = data
                    NexusHaptics.success()
                }
            }
        }
    }

    private func togglePlay(data: Data) {
        if isPlaying {
            player?.stop(); isPlaying = false
        } else {
            try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .spokenAudio)
            try? AVAudioSession.sharedInstance().setActive(true)
            player = try? AVAudioPlayer(data: data)
            player?.play()
            isPlaying = true
        }
    }
}

// MARK: - 5. Analizador Estadístico Real (CSV / Tesis / Escalas)

struct NexusStatsAnalyzerView: View {
    @EnvironmentObject var api: NexusAPIClient
    @State private var contextNote = ""
    @State private var csvText = "Paciente,PHQ9,GAD7\nP1,10,8\nP2,14,12\nP3,18,15\nP4,7,6"
    @State private var statsSummary = ""
    @State private var narrative = ""
    @State private var isLoading = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("Pega tu tabla CSV de encuestas, tesis o resultados psicométricos. Nexus calcula estadísticos exactos (Media, DE, Mediana y correlación de Pearson r) y redacta los resultados en APA 7.")
                    .font(.caption).foregroundColor(.white.opacity(0.68))

                TextField("Contexto (ej. Muestra de 40 universitarios)", text: $contextNote)
                    .padding(11).background(Color(white: 0.10)).foregroundColor(.white).cornerRadius(10)

                TextEditor(text: $csvText)
                    .font(.system(.caption, design: .monospaced))
                    .frame(minHeight: 120).scrollContentBackground(.hidden)
                    .padding(10).background(Color(white: 0.10)).foregroundColor(.white).cornerRadius(12)

                Button(action: runStats) {
                    HStack {
                        if isLoading { ProgressView().tint(.black) }
                        Text(isLoading ? "Calculando estadísticos exactos…" : "Analizar Datos (APA 7)")
                            .font(.subheadline.bold())
                    }
                    .frame(maxWidth: .infinity).padding(.vertical, 13)
                    .background(Color.white).foregroundColor(.black).cornerRadius(12)
                }
                .disabled(isLoading || csvText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)

                if !statsSummary.isEmpty {
                    Text(statsSummary)
                        .font(.system(.caption, design: .monospaced))
                        .foregroundColor(.white)
                        .padding(12).frame(maxWidth: .infinity, alignment: .leading)
                        .background(Color(white: 0.12)).cornerRadius(12)
                }

                if !narrative.isEmpty {
                    Text(narrative)
                        .font(.subheadline).foregroundColor(.white.opacity(0.92))
                        .padding(14).frame(maxWidth: .infinity, alignment: .leading)
                        .background(Color(white: 0.08)).cornerRadius(14).textSelection(.enabled)
                }
            }
            .padding()
        }
        .background(Color.black)
        .navigationTitle("Estadística Real · CSV")
    }

    private func runStats() {
        isLoading = true
        Task {
            let res = await nexusPostProPower(path: "/api/ai/analyze-data", body: [
                "csvText": csvText,
                "contextNote": contextNote,
                "language": api.appLanguage
            ])
            await MainActor.run {
                isLoading = false
                narrative = (res?["narrative"] as? String) ?? (res?["error"] as? String) ?? ""
                if let computed = res?["computed"] as? [String: Any],
                   let stats = computed["stats"] as? [[String: Any]] {
                    var lines: [String] = []
                    for s in stats {
                        let col = s["column"] as? String ?? ""
                        let mean = s["mean"] ?? 0
                        let sd = s["stdDev"] ?? 0
                        let med = s["median"] ?? 0
                        lines.append("\(col): M=\(mean) · DE=\(sd) · Mdn=\(med)")
                    }
                    if let corrs = computed["correlations"] as? [[String: Any]] {
                        for c in corrs {
                            lines.append("\(c["pair"] ?? ""): r=\(c["r"] ?? 0)")
                        }
                    }
                    statsSummary = lines.joined(separator: "\n")
                }
            }
        }
    }
}
