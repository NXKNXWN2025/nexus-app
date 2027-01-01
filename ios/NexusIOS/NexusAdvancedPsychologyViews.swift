import SwiftUI
import UIKit
import PhotosUI
import AVFoundation

// MARK: - Persistent Stores (Genograma, Cápsulas del Futuro, Entrenamiento Cognitivo)

struct NexusRelationshipNode: Identifiable, Codable {
    let id: UUID
    var name: String
    var role: String
    var bondType: String // "sano", "tenso", "distante", "dependiente"
    var notes: String

    init(id: UUID = UUID(), name: String, role: String, bondType: String = "sano", notes: String = "") {
        self.id = id
        self.name = name
        self.role = role
        self.bondType = bondType
        self.notes = notes
    }
}

enum NexusRelationshipGraphStore {
    private static let key = "nexus_relationship_graph_v1"

    static func load() -> [NexusRelationshipNode] {
        guard let data = UserDefaults.standard.data(forKey: key),
              let decoded = try? JSONDecoder().decode([NexusRelationshipNode].self, from: data) else {
            return []
        }
        return decoded
    }

    static func save(_ nodes: [NexusRelationshipNode]) {
        if let data = try? JSONEncoder().encode(nodes) {
            UserDefaults.standard.set(data, forKey: key)
        }
    }

    static func contextSummary() -> String {
        let items = load()
        guard !items.isEmpty else { return "" }
        return items.prefix(12).map { n in
            let extra = n.notes.trimmingCharacters(in: .whitespacesAndNewlines)
            return extra.isEmpty
                ? "- \(n.name) (\(n.role)): vínculo \(n.bondType)"
                : "- \(n.name) (\(n.role)): vínculo \(n.bondType) — \(extra.prefix(120))"
        }.joined(separator: "\n")
    }
}

struct NexusFutureCapsule: Identifiable, Codable {
    let id: UUID
    var title: String
    var text: String
    var createdAt: Date
    var unlockAt: Date
    var reflection: String?

    init(id: UUID = UUID(), title: String, text: String, createdAt: Date = Date(), unlockAt: Date, reflection: String? = nil) {
        self.id = id
        self.title = title
        self.text = text
        self.createdAt = createdAt
        self.unlockAt = unlockAt
        self.reflection = reflection
    }

    var isUnlocked: Bool { Date() >= unlockAt }
}

enum NexusFutureCapsuleStore {
    private static let key = "nexus_future_capsules_v1"

    static func load() -> [NexusFutureCapsule] {
        guard let data = UserDefaults.standard.data(forKey: key),
              let decoded = try? JSONDecoder().decode([NexusFutureCapsule].self, from: data) else {
            return []
        }
        return decoded.sorted { $0.createdAt > $1.createdAt }
    }

    static func save(_ items: [NexusFutureCapsule]) {
        if let data = try? JSONEncoder().encode(items) {
            UserDefaults.standard.set(data, forKey: key)
        }
    }
}

struct NexusCbtSessionRecord: Identifiable, Codable {
    let id: UUID
    var createdAt: Date
    var intrusiveThought: String
    var initialIntensity: Int
    var evidenceFor: String
    var evidenceAgainst: String
    var externalPerspective: String
    var balancedThought: String
    var finalIntensity: Int

    init(
        id: UUID = UUID(),
        createdAt: Date = Date(),
        intrusiveThought: String,
        initialIntensity: Int,
        evidenceFor: String,
        evidenceAgainst: String,
        externalPerspective: String,
        balancedThought: String,
        finalIntensity: Int
    ) {
        self.id = id
        self.createdAt = createdAt
        self.intrusiveThought = intrusiveThought
        self.initialIntensity = initialIntensity
        self.evidenceFor = evidenceFor
        self.evidenceAgainst = evidenceAgainst
        self.externalPerspective = externalPerspective
        self.balancedThought = balancedThought
        self.finalIntensity = finalIntensity
    }
}

enum NexusActiveCbtStore {
    private static let key = "nexus_active_cbt_v1"

    static func load() -> [NexusCbtSessionRecord] {
        guard let data = UserDefaults.standard.data(forKey: key),
              let decoded = try? JSONDecoder().decode([NexusCbtSessionRecord].self, from: data) else {
            return []
        }
        return decoded.sorted { $0.createdAt > $1.createdAt }
    }

    static func save(_ items: [NexusCbtSessionRecord]) {
        if let data = try? JSONEncoder().encode(items) {
            UserDefaults.standard.set(data, forKey: key)
        }
    }
}

// MARK: - Native Clinical PDF Exporter

func nexusGenerateClinicalPDF(title: String, body: String) -> URL? {
    let pageRect = CGRect(x: 0, y: 0, width: 595, height: 842)
    let margin: CGFloat = 44
    let contentWidth = pageRect.width - margin * 2
    let renderer = UIGraphicsPDFRenderer(bounds: pageRect)

    let df = DateFormatter()
    df.dateStyle = .medium
    df.timeStyle = .short
    let dateLine = df.string(from: Date())

    let data = renderer.pdfData { ctx in
        var y: CGFloat = margin

        func beginPage() {
            ctx.beginPage()
            y = margin
            let header = "Ψ NEXUS STUDIOS · DOCUMENTO CLÍNICO"
            let hAttr: [NSAttributedString.Key: Any] = [
                .font: UIFont.systemFont(ofSize: 9, weight: .bold),
                .foregroundColor: UIColor.darkGray
            ]
            header.draw(at: CGPoint(x: margin, y: y), withAttributes: hAttr)
            dateLine.draw(at: CGPoint(x: pageRect.width - margin - 140, y: y), withAttributes: hAttr)
            y += 18
            let line = UIBezierPath()
            line.move(to: CGPoint(x: margin, y: y))
            line.addLine(to: CGPoint(x: pageRect.width - margin, y: y))
            UIColor.black.withAlphaComponent(0.25).setStroke()
            line.lineWidth = 0.75
            line.stroke()
            y += 16
        }

        beginPage()
        let titleAttr: [NSAttributedString.Key: Any] = [
            .font: UIFont.systemFont(ofSize: 16, weight: .bold),
            .foregroundColor: UIColor.black
        ]
        let titleRect = (title as NSString).boundingRect(
            with: CGSize(width: contentWidth, height: 120),
            options: [.usesLineFragmentOrigin, .usesFontLeading],
            attributes: titleAttr,
            context: nil
        )
        (title as NSString).draw(in: CGRect(x: margin, y: y, width: contentWidth, height: titleRect.height + 4), withAttributes: titleAttr)
        y += titleRect.height + 16

        let bodyAttr: [NSAttributedString.Key: Any] = [
            .font: UIFont.systemFont(ofSize: 11, weight: .regular),
            .foregroundColor: UIColor.black
        ]
        let paragraphs = body.replacingOccurrences(of: "**", with: "").components(separatedBy: "\n")
        for para in paragraphs {
            let lineText = para.isEmpty ? " " : para
            let rect = (lineText as NSString).boundingRect(
                with: CGSize(width: contentWidth, height: 2000),
                options: [.usesLineFragmentOrigin, .usesFontLeading],
                attributes: bodyAttr,
                context: nil
            )
            if y + rect.height > pageRect.height - margin {
                beginPage()
            }
            (lineText as NSString).draw(in: CGRect(x: margin, y: y, width: contentWidth, height: rect.height + 4), withAttributes: bodyAttr)
            y += rect.height + 6
        }
    }

    let safeName = "Nexus_Clinico_\(Int(Date().timeIntervalSince1970)).pdf"
    let url = FileManager.default.temporaryDirectory.appendingPathComponent(safeName)
    do {
        try data.write(to: url, options: .atomic)
        return url
    } catch {
        return nil
    }
}

// MARK: - 1. Protocolo de Pánico / Tierra 1-Toque (Ondas de Seda + 5-4-3-2-1 + Voz Neuronal)

struct NexusPanicGroundingView: View {
    @EnvironmentObject var api: NexusAPIClient
    @Environment(\.dismiss) private var dismiss
    @StateObject private var speechPlayer = NexusChatSpeechPlayer()
    @State private var stepIndex = 0
    @State private var phaseTick = 0
    @State private var isTimerActive = true
    private let meter = LiveAudioLevelMeter()

    private var steps: [(Int, String, String)] {
        let l = api.appLanguage
        return [
            (5, tr(l, "5 cosas que puedes VER", "5 things you can SEE", "5 Dinge, die du SIEHST", "5 choses que tu VOIS", "5 coisas que você VÊ", "5 cose che VEDI"),
             tr(l, "Mira alrededor con calma y nombra 5 objetos reales en la habitación.", "Look around calmly and name 5 real objects in the room.")),
            (4, tr(l, "4 cosas que puedes TOCAR", "4 things you can TOUCH", "4 Dinge, die du SPÜRST", "4 choses que tu TOUCHES", "4 coisas que você TOCA", "4 cose che TOCCHI"),
             tr(l, "Siente tus pies en el suelo, la textura de tu ropa o tus manos juntas.", "Feel your feet on the ground, your clothes, or your hands together.")),
            (3, tr(l, "3 sonidos que puedes OÍR", "3 sounds you can HEAR", "3 Geräusche, die du HÖRST", "3 sons que tu ENTENDS", "3 sons que você OUVE", "3 suoni che SENTI"),
             tr(l, "Escucha sonidos cercanos y lejanos sin juzgarlos.", "Listen to nearby and distant sounds without judging them.")),
            (2, tr(l, "2 olores que puedes PERCIBIR", "2 scents you can SMELL", "2 Gerüche", "2 odeurs", "2 cheiros", "2 odori"),
             tr(l, "Inhala suave por la nariz y nota el aire fresco entrando.", "Inhale softly through your nose and notice the fresh air.")),
            (1, tr(l, "1 cosa buena o segura AHORA", "1 safe thing RIGHT NOW", "1 sicheres Gefühl JETZT", "1 chose sûre MAINTENANT", "1 coisa segura AGORA", "1 cosa sicura ORA"),
             tr(l, "Recuérdate: esto es una ola de adrenalina y ya está bajando.", "Remind yourself: this is an adrenaline wave and it is already subsiding."))
        ]
    }

    private var breathPhase: (label: String, energy: Float) {
        let sec = phaseTick % 12
        let l = api.appLanguage
        if sec < 4 { return (tr(l, "Inhala lento (4s)", "Inhale slowly (4s)"), 0.72) }
        if sec < 6 { return (tr(l, "Sostén suave (2s)", "Hold gently (2s)"), 0.55) }
        return (tr(l, "Exhala largo (6s)", "Exhale long (6s)"), 0.24)
    }

    var body: some View {
        let l = api.appLanguage
        let current = steps[min(stepIndex, steps.count - 1)]
        ZStack {
            Color.black.ignoresSafeArea()
            VStack(spacing: 16) {
                HStack {
                    Text("Ψ GROUNDING")
                        .font(.system(size: 15, weight: .semibold))
                        .tracking(2.2)
                        .foregroundColor(.white)
                    Spacer()
                    Button(action: {
                        speechPlayer.stop()
                        dismiss()
                    }) {
                        Image(systemName: "xmark")
                            .font(.system(size: 15, weight: .bold))
                            .foregroundColor(.black)
                            .frame(width: 34, height: 34)
                            .background(Color.white)
                            .clipShape(Circle())
                    }
                }
                .padding(.horizontal, 22)
                .padding(.top, 16)

                Spacer(minLength: 10)

                Text(breathPhase.label)
                    .font(.title3.weight(.semibold))
                    .foregroundColor(.white)

                NexusSilkWaveVisualizerView(
                    levelMeter: meter,
                    stateMode: 3,
                    isMuted: false
                )
                .frame(height: 185)

                VStack(spacing: 10) {
                    Text("\(current.0)")
                        .font(.system(size: 40, weight: .bold, design: .serif))
                        .foregroundColor(.white)
                    Text(current.1)
                        .font(.headline)
                        .foregroundColor(.white)
                        .multilineTextAlignment(.center)
                    Text(current.2)
                        .font(.subheadline)
                        .foregroundColor(.white.opacity(0.68))
                        .multilineTextAlignment(.center)
                        .padding(.horizontal, 24)
                }

                HStack(spacing: 12) {
                    Button(action: {
                        let guideText = "Estoy aquí contigo. Respira conmigo: inhala despacio por la nariz en cuatro segundos, sostén dos, y suelta el aire muy lento en seis. \(current.1). \(current.2). Estás a salvo."
                        speechPlayer.toggleSpeak(messageId: UUID(), text: guideText, api: api)
                    }) {
                        HStack(spacing: 8) {
                            if speechPlayer.loadingMessageId != nil {
                                ProgressView().tint(.black).scaleEffect(0.75)
                            } else {
                                Image(systemName: speechPlayer.playingMessageId != nil ? "stop.fill" : "speaker.wave.2.fill")
                            }
                            Text(speechPlayer.playingMessageId != nil
                                 ? tr(l, "Detener guía", "Stop guide")
                                 : tr(l, "Voz neuronal", "Neural voice"))
                                .font(.subheadline.bold())
                        }
                        .foregroundColor(.black)
                        .padding(.horizontal, 18)
                        .padding(.vertical, 12)
                        .background(Color.white)
                        .clipShape(Capsule())
                    }

                    Button(action: {
                        NexusHaptics.light()
                        stepIndex = (stepIndex + 1) % steps.count
                    }) {
                        Text(stepIndex == steps.count - 1
                             ? tr(l, "Reiniciar", "Restart")
                             : tr(l, "Siguiente paso", "Next step"))
                            .font(.subheadline.bold())
                            .foregroundColor(.white)
                            .padding(.horizontal, 18)
                            .padding(.vertical, 12)
                            .background(Color(white: 0.14))
                            .overlay(Capsule().stroke(Color.white.opacity(0.25), lineWidth: 1))
                            .clipShape(Capsule())
                    }
                }
                .padding(.top, 8)

                Spacer()
            }
        }
        .onAppear {
            Task {
                while isTimerActive {
                    meter.update(rawLevel: CGFloat(breathPhase.energy))
                    try? await Task.sleep(nanoseconds: 1_000_000_000)
                    await MainActor.run { phaseTick += 1 }
                }
            }
        }
        .onDisappear {
            isTimerActive = false
            speechPlayer.stop()
        }
    }
}

// MARK: - 2. Análisis de Chats / Capturas de WhatsApp

struct NexusChatDynamicsAnalyzerView: View {
    @EnvironmentObject var api: NexusAPIClient
    @Environment(\.dismiss) private var dismiss
    @State private var transcript = ""
    @State private var selectedItems: [PhotosPickerItem] = []
    @State private var encodedImages: [(mimeType: String, data: String, name: String)] = []
    @State private var isLoading = false
    @State private var resultText = ""
    @State private var errorMsg: String? = nil

    var body: some View {
        let l = api.appLanguage
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text(tr(l, "Sube capturas de pantalla o pega un fragmento de chat para detectar apego, manipulación/gaslighting, carga emocional y 3 respuestas asertivas.", "Upload screenshots or paste a chat excerpt to detect attachment patterns, manipulation/gaslighting, emotional load, and 3 assertive replies."))
                        .font(.caption)
                        .foregroundColor(.gray)

                    PhotosPicker(selection: $selectedItems, maxSelectionCount: 10, matching: .images) {
                        HStack(spacing: 8) {
                            Image(systemName: "photo.on.rectangle.angled")
                            Text(encodedImages.isEmpty
                                 ? tr(l, "Seleccionar capturas (hasta 10)", "Select screenshots (up to 10)")
                                 : "\(encodedImages.count) " + tr(l, "capturas cargadas", "screenshots loaded"))
                                .font(.subheadline.bold())
                        }
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                        .background(Color(white: 0.12))
                        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.white.opacity(0.22), lineWidth: 1))
                        .cornerRadius(12)
                    }
                    .onChange(of: selectedItems) { items in
                        Task {
                            var loaded: [(mimeType: String, data: String, name: String)] = []
                            for (i, it) in items.enumerated() {
                                if let data = try? await it.loadTransferable(type: Data.self) {
                                    let b64 = nexusCompressImageToBase64(data, maxDimension: 1024, quality: 0.72)
                                    loaded.append((mimeType: "image/jpeg", data: b64, name: "captura_\(i + 1).jpg"))
                                }
                            }
                            await MainActor.run { encodedImages = loaded }
                        }
                    }

                    TextEditor(text: $transcript)
                        .frame(minHeight: 110)
                        .scrollContentBackground(.hidden)
                        .padding(10)
                        .background(Color(white: 0.1))
                        .foregroundColor(.white)
                        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.white.opacity(0.16), lineWidth: 1))
                        .cornerRadius(12)

                    Button(action: runAnalysis) {
                        HStack {
                            if isLoading { ProgressView().tint(.black).scaleEffect(0.8) }
                            Text(isLoading ? tr(l, "Analizando dinámica...", "Analyzing dynamics...") : tr(l, "Analizar conversación", "Analyze conversation"))
                                .font(.subheadline.bold())
                        }
                        .foregroundColor(.black)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 13)
                        .background(Color.white)
                        .clipShape(Capsule())
                    }
                    .disabled(isLoading || (transcript.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && encodedImages.isEmpty))

                    if let err = errorMsg {
                        Text(err).font(.caption).foregroundColor(.white.opacity(0.75))
                    }

                    if !resultText.isEmpty {
                        VStack(alignment: .leading, spacing: 12) {
                            NexusMarkdownMessageView(text: resultText)
                            Button(action: {
                                UIPasteboard.general.string = resultText
                                NexusHaptics.success()
                            }) {
                                Label(tr(l, "Copiar diagnóstico", "Copy diagnosis"), systemImage: "doc.on.doc")
                                    .font(.caption.bold())
                                    .foregroundColor(.black)
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 8)
                                    .background(Color.white)
                                    .clipShape(Capsule())
                            }
                        }
                        .padding(14)
                        .background(Color(white: 0.08))
                        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.white.opacity(0.14), lineWidth: 1))
                        .cornerRadius(14)
                    }
                }
                .padding(18)
            }
            .background(Color.black)
            .navigationTitle(tr(l, "Análisis de Chats", "Chat Analysis"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(tr(l, "Cerrar", "Close")) { dismiss() }.foregroundColor(.white)
                }
            }
        }
        .preferredColorScheme(.dark)
    }

    private func runAnalysis() {
        isLoading = true
        errorMsg = nil
        Task {
            let (analysis, err) = await api.analyzeChatDynamics(transcript: transcript, attachments: encodedImages)
            await MainActor.run {
                isLoading = false
                if let a = analysis { resultText = a } else { errorMsg = err }
            }
        }
    }
}

// MARK: - 3. Roleplay Terapéutico (Ensayo + Feedback Táctico)

struct NexusTherapeuticRoleplayView: View {
    @EnvironmentObject var api: NexusAPIClient
    @Environment(\.dismiss) private var dismiss
    @State private var partnerName = "Camila"
    @State private var relation = "Pareja"
    @State private var scenario = "Quiero poner un límite sano sin escalar el conflicto."
    @State private var started = false
    @State private var draft = ""
    @State private var turns: [(role: String, text: String)] = []
    @State private var isSending = false
    @State private var feedbackText = ""
    @State private var isEvaluating = false

    var body: some View {
        let l = api.appLanguage
        NavigationStack {
            VStack(spacing: 0) {
                if !started {
                    ScrollView {
                        VStack(alignment: .leading, spacing: 14) {
                            Text(tr(l, "Ensaya una conversación difícil antes de tenerla. La IA interpretará a la otra persona y al final te dará feedback táctico línea por línea.", "Rehearse a difficult conversation beforehand. The AI will roleplay the other person and give line-by-line tactical feedback."))
                                .font(.caption)
                                .foregroundColor(.gray)

                            TextField(tr(l, "Nombre de la persona", "Person's name"), text: $partnerName)
                                .padding(12).background(Color(white: 0.11)).foregroundColor(.white).cornerRadius(10)
                            TextField(tr(l, "Vínculo (Pareja, Jefe, Familiar...)", "Relationship"), text: $relation)
                                .padding(12).background(Color(white: 0.11)).foregroundColor(.white).cornerRadius(10)
                            TextEditor(text: $scenario)
                                .frame(minHeight: 90).scrollContentBackground(.hidden).padding(10)
                                .background(Color(white: 0.11)).foregroundColor(.white).cornerRadius(10)

                            Button(action: {
                                started = true
                                turns = [("assistant", "(\(partnerName)) — Dime, ¿de qué querías hablar conmigo?")]
                            }) {
                                Text(tr(l, "Iniciar ensayo", "Start rehearsal"))
                                    .font(.subheadline.bold())
                                    .foregroundColor(.black)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 13)
                                    .background(Color.white)
                                    .clipShape(Capsule())
                            }
                        }
                        .padding(18)
                    }
                } else {
                    ScrollView {
                        VStack(alignment: .leading, spacing: 10) {
                            ForEach(Array(turns.enumerated()), id: \.offset) { _, t in
                                HStack {
                                    if t.role == "user" { Spacer(minLength: 40) }
                                    Text(t.text)
                                        .font(.subheadline)
                                        .foregroundColor(.white)
                                        .padding(.horizontal, 14)
                                        .padding(.vertical, 10)
                                        .background(t.role == "user" ? Color(white: 0.15) : Color(white: 0.08))
                                        .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color.white.opacity(0.12), lineWidth: 1))
                                        .cornerRadius(16)
                                    if t.role != "user" { Spacer(minLength: 40) }
                                }
                            }
                            if !feedbackText.isEmpty {
                                VStack(alignment: .leading, spacing: 8) {
                                    Text("FEEDBACK TÁCTICO CLÍNICO")
                                        .font(.caption.bold())
                                        .tracking(1.4)
                                        .foregroundColor(.white.opacity(0.7))
                                    NexusMarkdownMessageView(text: feedbackText)
                                }
                                .padding(14)
                                .background(Color(white: 0.09))
                                .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.white.opacity(0.2), lineWidth: 1))
                                .cornerRadius(14)
                            }
                        }
                        .padding(16)
                    }

                    HStack(spacing: 8) {
                        TextField(tr(l, "Tu respuesta en el ensayo...", "Your reply..."), text: $draft)
                            .padding(11).background(Color(white: 0.11)).foregroundColor(.white).cornerRadius(20)
                        Button(action: sendTurn) {
                            Image(systemName: "arrow.up")
                                .font(.system(size: 15, weight: .bold))
                                .foregroundColor(.black)
                                .frame(width: 38, height: 38)
                                .background(Color.white)
                                .clipShape(Circle())
                        }
                        .disabled(isSending || draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                    }
                    .padding(.horizontal, 14)
                    .padding(.vertical, 8)

                    Button(action: requestFeedback) {
                        HStack {
                            if isEvaluating { ProgressView().tint(.black).scaleEffect(0.75) }
                            Text(tr(l, "Evaluar mi desempeño (Feedback línea por línea)", "Evaluate my performance"))
                                .font(.caption.bold())
                        }
                        .foregroundColor(.black)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 11)
                        .background(Color.white)
                        .clipShape(Capsule())
                    }
                    .disabled(isEvaluating || turns.filter { $0.role == "user" }.isEmpty)
                    .padding(.horizontal, 14)
                    .padding(.bottom, 12)
                }
            }
            .background(Color.black)
            .navigationTitle(tr(l, "Roleplay Terapéutico", "Therapeutic Roleplay"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(tr(l, "Cerrar", "Close")) { dismiss() }.foregroundColor(.white)
                }
            }
        }
        .preferredColorScheme(.dark)
    }

    private func sendTurn() {
        let msg = draft.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !msg.isEmpty else { return }
        draft = ""
        turns.append(("user", msg))
        isSending = true
        let roleplayPrompt = "[ROLEPLAY TERAPÉUTICO] Interpreta de forma realista y humana a \(partnerName) (\(relation)) en este escenario: \(scenario). Responde en primera persona en 1-3 frases naturales, sin salirte del personaje. Mensaje del usuario: \(msg)"
        let hist = turns.dropLast().suffix(8).map { ["role": $0.role, "content": $0.text] }
        Task {
            let reply = await api.sendChatMessage(roleplayPrompt, history: hist, isProfessional: false)
            await MainActor.run {
                isSending = false
                turns.append(("assistant", "(\(partnerName)) — \(reply)"))
            }
        }
    }

    private func requestFeedback() {
        isEvaluating = true
        Task {
            let (fb, err) = await api.evaluateRoleplay(partnerName: partnerName, relation: relation, scenario: scenario, turns: turns)
            await MainActor.run {
                isEvaluating = false
                feedbackText = fb ?? err ?? "No se pudo evaluar el ensayo."
            }
        }
    }
}

// MARK: - 4. Genograma y Mapa de Vínculos Interactivo

struct NexusRelationshipGenogramView: View {
    @EnvironmentObject var api: NexusAPIClient
    @Environment(\.dismiss) private var dismiss
    @State private var nodes: [NexusRelationshipNode] = NexusRelationshipGraphStore.load()
    @State private var name = ""
    @State private var role = "Pareja"
    @State private var bond = "sano"
    @State private var notes = ""

    private let bonds = ["sano", "tenso", "distante", "dependiente"]

    var body: some View {
        let l = api.appLanguage
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    Text(tr(l, "Tu mapa relacional se sincroniza automáticamente con la IA para entender tus vínculos y dinámicas familiares.", "Your relationship map automatically syncs with the AI to understand your bonds and dynamics."))
                        .font(.caption).foregroundColor(.gray)

                    // Grafo visual interactivo monocromático
                    Canvas { ctx, size in
                        let center = CGPoint(x: size.width * 0.5, y: size.height * 0.5)
                        let orbitR = min(size.width, size.height) * 0.35
                        let count = max(1, nodes.count)

                        for (idx, node) in nodes.enumerated() {
                            let angle = (Double(idx) / Double(count)) * Double.pi * 2.0 - Double.pi / 2.0
                            let pt = CGPoint(
                                x: center.x + CGFloat(cos(angle)) * orbitR,
                                y: center.y + CGFloat(sin(angle)) * orbitR
                            )
                            var line = Path()
                            line.move(to: center)
                            line.addLine(to: pt)

                            switch node.bondType {
                            case "tenso":
                                ctx.stroke(line, with: .color(.white.opacity(0.85)), style: StrokeStyle(lineWidth: 2.2, dash: [4, 3]))
                            case "distante":
                                ctx.stroke(line, with: .color(.white.opacity(0.35)), style: StrokeStyle(lineWidth: 1.2, dash: [2, 6]))
                            case "dependiente":
                                ctx.stroke(line, with: .color(.white.opacity(0.7)), style: StrokeStyle(lineWidth: 3.4))
                            default:
                                ctx.stroke(line, with: .color(.white.opacity(0.65)), style: StrokeStyle(lineWidth: 1.5))
                            }

                            let nodeRect = CGRect(x: pt.x - 22, y: pt.y - 22, width: 44, height: 44)
                            ctx.fill(Path(ellipseIn: nodeRect), with: .color(Color(white: 0.14)))
                            ctx.stroke(Path(ellipseIn: nodeRect), with: .color(.white.opacity(0.85)), lineWidth: 1.2)
                            ctx.draw(Text(String(node.name.prefix(8))).font(.system(size: 9, weight: .semibold)).foregroundColor(.white), at: pt)
                        }

                        let meRect = CGRect(x: center.x - 26, y: center.y - 26, width: 52, height: 52)
                        ctx.fill(Path(ellipseIn: meRect), with: .color(.white))
                        ctx.draw(Text(tr(l, "TÚ", "YOU")).font(.system(size: 11, weight: .bold)).foregroundColor(.black), at: center)
                    }
                    .frame(height: 230)
                    .background(Color(white: 0.06))
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color.white.opacity(0.14), lineWidth: 1))
                    .cornerRadius(16)

                    VStack(alignment: .leading, spacing: 10) {
                        Text(tr(l, "Añadir vínculo", "Add bond")).font(.caption.bold()).foregroundColor(.white.opacity(0.75))
                        TextField(tr(l, "Nombre", "Name"), text: $name)
                            .padding(10).background(Color(white: 0.11)).foregroundColor(.white).cornerRadius(10)
                        TextField(tr(l, "Rol (Pareja, Madre, Amigo, Jefe...)", "Role"), text: $role)
                            .padding(10).background(Color(white: 0.11)).foregroundColor(.white).cornerRadius(10)
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                ForEach(bonds, id: \.self) { b in
                                    Button(b.capitalized) { bond = b }
                                        .font(.caption.bold())
                                        .padding(.horizontal, 12).padding(.vertical, 7)
                                        .background(bond == b ? Color.white : Color(white: 0.14))
                                        .foregroundColor(bond == b ? .black : .white)
                                        .clipShape(Capsule())
                                }
                            }
                        }
                        TextField(tr(l, "Nota breve (opcional)", "Brief note (optional)"), text: $notes)
                            .padding(10).background(Color(white: 0.11)).foregroundColor(.white).cornerRadius(10)
                        Button(action: {
                            let clean = name.trimmingCharacters(in: .whitespacesAndNewlines)
                            guard !clean.isEmpty else { return }
                            nodes.append(NexusRelationshipNode(name: clean, role: role.isEmpty ? "Cercano" : role, bondType: bond, notes: notes))
                            NexusRelationshipGraphStore.save(nodes)
                            name = ""; notes = ""
                            NexusHaptics.success()
                        }) {
                            Text(tr(l, "Guardar en mi mapa", "Save to my map"))
                                .font(.subheadline.bold()).foregroundColor(.black)
                                .frame(maxWidth: .infinity).padding(.vertical, 12)
                                .background(Color.white).clipShape(Capsule())
                        }
                    }

                    ForEach(nodes) { n in
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("\(n.name) · \(n.role)").font(.subheadline.bold()).foregroundColor(.white)
                                Text("\(n.bondType.capitalized)\(n.notes.isEmpty ? "" : " · \(n.notes)")")
                                    .font(.caption).foregroundColor(.gray)
                            }
                            Spacer()
                            Button(action: {
                                nodes.removeAll { $0.id == n.id }
                                NexusRelationshipGraphStore.save(nodes)
                            }) {
                                Image(systemName: "trash").font(.caption).foregroundColor(.gray)
                            }
                        }
                        .padding(12)
                        .background(Color(white: 0.09))
                        .cornerRadius(12)
                    }
                }
                .padding(18)
            }
            .background(Color.black)
            .navigationTitle(tr(l, "Mapa de Vínculos", "Relationship Map"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(tr(l, "Cerrar", "Close")) { dismiss() }.foregroundColor(.white)
                }
            }
        }
        .preferredColorScheme(.dark)
    }
}

// MARK: - 5. Entrenamiento Cognitivo Activo (4 Pasos + Intensidad 0–10)

struct NexusActiveCbtTrainerView: View {
    @EnvironmentObject var api: NexusAPIClient
    @Environment(\.dismiss) private var dismiss
    @State private var records: [NexusCbtSessionRecord] = NexusActiveCbtStore.load()
    @State private var thought = ""
    @State private var initialScore: Double = 7
    @State private var evFor = ""
    @State private var evAgainst = ""
    @State private var externalView = ""
    @State private var balanced = ""
    @State private var finalScore: Double = 3

    var body: some View {
        let l = api.appLanguage
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text(tr(l, "Reestructuración cognitiva guiada en 4 pasos con medición de alivio emocional.", "Guided 4-step cognitive restructuring with emotional relief tracking."))
                        .font(.caption).foregroundColor(.gray)

                    TextField(tr(l, "Pensamiento intrusivo o preocupante...", "Intrusive thought..."), text: $thought)
                        .padding(12).background(Color(white: 0.11)).foregroundColor(.white).cornerRadius(10)

                    VStack(alignment: .leading, spacing: 4) {
                        Text("\(tr(l, "Intensidad emocional inicial", "Initial distress")): \(Int(initialScore))/10")
                            .font(.caption.bold()).foregroundColor(.white)
                        Slider(value: $initialScore, in: 0...10, step: 1).tint(.white)
                    }

                    TextField(tr(l, "1. Evidencia objetiva a favor", "1. Objective evidence for"), text: $evFor)
                        .padding(10).background(Color(white: 0.11)).foregroundColor(.white).cornerRadius(10)
                    TextField(tr(l, "2. Evidencia objetiva en contra", "2. Objective evidence against"), text: $evAgainst)
                        .padding(10).background(Color(white: 0.11)).foregroundColor(.white).cornerRadius(10)
                    TextField(tr(l, "3. ¿Qué le dirías a un amigo cercano?", "3. What would you tell a close friend?"), text: $externalView)
                        .padding(10).background(Color(white: 0.11)).foregroundColor(.white).cornerRadius(10)
                    TextField(tr(l, "4. Pensamiento alternativo realista", "4. Realistic balanced thought"), text: $balanced)
                        .padding(10).background(Color(white: 0.11)).foregroundColor(.white).cornerRadius(10)

                    VStack(alignment: .leading, spacing: 4) {
                        Text("\(tr(l, "Intensidad emocional final", "Final distress")): \(Int(finalScore))/10")
                            .font(.caption.bold()).foregroundColor(.white)
                        Slider(value: $finalScore, in: 0...10, step: 1).tint(.white)
                    }

                    Button(action: {
                        guard !thought.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return }
                        let rec = NexusCbtSessionRecord(
                            intrusiveThought: thought,
                            initialIntensity: Int(initialScore),
                            evidenceFor: evFor,
                            evidenceAgainst: evAgainst,
                            externalPerspective: externalView,
                            balancedThought: balanced,
                            finalIntensity: Int(finalScore)
                        )
                        records.insert(rec, at: 0)
                        NexusActiveCbtStore.save(records)
                        thought = ""; evFor = ""; evAgainst = ""; externalView = ""; balanced = ""
                        NexusHaptics.success()
                    }) {
                        Text(tr(l, "Guardar reestructuración", "Save restructuring"))
                            .font(.subheadline.bold()).foregroundColor(.black)
                            .frame(maxWidth: .infinity).padding(.vertical, 13)
                            .background(Color.white).clipShape(Capsule())
                    }

                    ForEach(records.prefix(8)) { r in
                        let drop = r.initialIntensity - r.finalIntensity
                        VStack(alignment: .leading, spacing: 4) {
                            HStack {
                                Text(r.intrusiveThought).font(.subheadline.bold()).foregroundColor(.white).lineLimit(1)
                                Spacer()
                                Text("\(r.initialIntensity)→\(r.finalIntensity) (\(drop >= 0 ? "-\(drop)" : "+\(-drop)"))")
                                    .font(.caption2.bold()).foregroundColor(.black)
                                    .padding(.horizontal, 8).padding(.vertical, 3)
                                    .background(Color.white).clipShape(Capsule())
                            }
                            if !r.balancedThought.isEmpty {
                                Text(r.balancedThought).font(.caption).foregroundColor(.white.opacity(0.75))
                            }
                        }
                        .padding(12).background(Color(white: 0.09)).cornerRadius(12)
                    }
                }
                .padding(18)
            }
            .background(Color.black)
            .navigationTitle(tr(l, "Entrenamiento Cognitivo", "Cognitive Trainer"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(tr(l, "Cerrar", "Close")) { dismiss() }.foregroundColor(.white)
                }
            }
        }
        .preferredColorScheme(.dark)
    }
}

// MARK: - 6. Búsqueda Semántica en Toda tu Historia

struct NexusSemanticHistorySearchView: View {
    @EnvironmentObject var api: NexusAPIClient
    @Environment(\.dismiss) private var dismiss
    @State private var query = ""
    @State private var answer = ""
    @State private var isLoading = false

    var body: some View {
        let l = api.appLanguage
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text(tr(l, "Pregunta sobre tu propia historia emocional. Nexus cruza tus chats, sesiones de voz y diario.", "Ask about your emotional history. Nexus cross-references your chats, voice sessions, and journal."))
                        .font(.caption).foregroundColor(.gray)

                    TextField(tr(l, "Ej. ¿Cuándo empezó mi ansiedad? ¿Qué patrón repito?", "E.g. When did my anxiety start?"), text: $query)
                        .padding(12).background(Color(white: 0.11)).foregroundColor(.white).cornerRadius(12)

                    Button(action: runSearch) {
                        HStack {
                            if isLoading { ProgressView().tint(.black).scaleEffect(0.8) }
                            Text(isLoading ? tr(l, "Analizando tu historial...", "Searching history...") : tr(l, "Buscar en mi historia", "Search my history"))
                                .font(.subheadline.bold())
                        }
                        .foregroundColor(.black)
                        .frame(maxWidth: .infinity).padding(.vertical, 13)
                        .background(Color.white).clipShape(Capsule())
                    }
                    .disabled(isLoading || query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)

                    if !answer.isEmpty {
                        NexusMarkdownMessageView(text: answer)
                            .padding(14)
                            .background(Color(white: 0.08))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.white.opacity(0.14), lineWidth: 1))
                            .cornerRadius(14)
                    }
                }
                .padding(18)
            }
            .background(Color.black)
            .navigationTitle(tr(l, "Búsqueda en tu Historia", "History Search"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(tr(l, "Cerrar", "Close")) { dismiss() }.foregroundColor(.white)
                }
            }
        }
        .preferredColorScheme(.dark)
    }

    private func runSearch() {
        isLoading = true
        let threads = ChatThreadStore.loadThreads()
        let df = DateFormatter()
        df.dateStyle = .short
        var lines: [String] = []
        for t in threads.prefix(12) {
            let d = df.string(from: t.updatedAt)
            for m in t.messages.suffix(6) {
                lines.append("[\(d) · \(t.title)] \(m.isUser ? "Usuario" : "IA"): \(String(m.text.prefix(240)))")
            }
        }
        if let data = UserDefaults.standard.data(forKey: "nexus_journal_entries"),
           let journal = try? JSONDecoder().decode([JournalEntryItem].self, from: data) {
            for j in journal.prefix(15) {
                lines.append("[Diario · \(j.mood)] \(String(j.text.prefix(260)))")
            }
        }
        let digest = lines.joined(separator: "\n")
        Task {
            let (res, err) = await api.semanticHistorySearch(query: query, historyDigest: digest)
            await MainActor.run {
                isLoading = false
                answer = res ?? err ?? "No se pudo completar la búsqueda."
            }
        }
    }
}

// MARK: - 7. Cápsulas del Futuro con Análisis de Evolución IA

struct NexusFutureCapsulesView: View {
    @EnvironmentObject var api: NexusAPIClient
    @Environment(\.dismiss) private var dismiss
    @State private var capsules: [NexusFutureCapsule] = NexusFutureCapsuleStore.load()
    @State private var title = ""
    @State private var text = ""
    @State private var days = 30
    @State private var reflectingId: UUID? = nil

    var body: some View {
        let l = api.appLanguage
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text(tr(l, "Escribe una carta para tu yo futuro. Al abrirla, Nexus comparará cómo te sentías entonces con tu evolución actual.", "Write a letter to your future self. Upon opening, Nexus compares how you felt then with your current growth."))
                        .font(.caption).foregroundColor(.gray)

                    TextField(tr(l, "Título de la cápsula", "Capsule title"), text: $title)
                        .padding(10).background(Color(white: 0.11)).foregroundColor(.white).cornerRadius(10)
                    TextEditor(text: $text)
                        .frame(minHeight: 90).scrollContentBackground(.hidden).padding(10)
                        .background(Color(white: 0.11)).foregroundColor(.white).cornerRadius(10)

                    HStack(spacing: 8) {
                        ForEach([0, 7, 30, 90], id: \.self) { d in
                            Button(d == 0 ? tr(l, "Abrir ya", "Open now") : "\(d)d") { days = d }
                                .font(.caption.bold())
                                .padding(.horizontal, 12).padding(.vertical, 7)
                                .background(days == d ? Color.white : Color(white: 0.14))
                                .foregroundColor(days == d ? .black : .white)
                                .clipShape(Capsule())
                        }
                    }

                    Button(action: {
                        let clean = text.trimmingCharacters(in: .whitespacesAndNewlines)
                        guard !clean.isEmpty else { return }
                        let unlock = Calendar.current.date(byAdding: .day, value: days, to: Date()) ?? Date()
                        let item = NexusFutureCapsule(title: title.isEmpty ? "Cápsula \(days)d" : title, text: clean, unlockAt: unlock)
                        capsules.insert(item, at: 0)
                        NexusFutureCapsuleStore.save(capsules)
                        title = ""; text = ""
                        NexusHaptics.success()
                    }) {
                        Text(tr(l, "Sellar cápsula", "Seal capsule"))
                            .font(.subheadline.bold()).foregroundColor(.black)
                            .frame(maxWidth: .infinity).padding(.vertical, 12)
                            .background(Color.white).clipShape(Capsule())
                    }

                    ForEach(capsules) { c in
                        VStack(alignment: .leading, spacing: 8) {
                            HStack {
                                Text(c.title).font(.subheadline.bold()).foregroundColor(.white)
                                Spacer()
                                Text(c.isUnlocked ? tr(l, "Desbloqueada", "Unlocked") : c.unlockAt.formatted(date: .abbreviated, time: .omitted))
                                    .font(.caption2.bold())
                                    .foregroundColor(c.isUnlocked ? .black : .white.opacity(0.7))
                                    .padding(.horizontal, 8).padding(.vertical, 3)
                                    .background(c.isUnlocked ? Color.white : Color(white: 0.18))
                                    .clipShape(Capsule())
                            }
                            if c.isUnlocked {
                                Text(c.text).font(.caption).foregroundColor(.white.opacity(0.85))
                                if let ref = c.reflection, !ref.isEmpty {
                                    NexusMarkdownMessageView(text: ref)
                                        .padding(10).background(Color(white: 0.06)).cornerRadius(10)
                                } else {
                                    Button(action: { reflectCapsule(c) }) {
                                        HStack {
                                            if reflectingId == c.id { ProgressView().tint(.black).scaleEffect(0.7) }
                                            Text(tr(l, "Analizar mi evolución con IA", "Analyze my evolution"))
                                                .font(.caption.bold())
                                        }
                                        .foregroundColor(.black)
                                        .padding(.horizontal, 12).padding(.vertical, 7)
                                        .background(Color.white).clipShape(Capsule())
                                    }
                                }
                            } else {
                                Text(tr(l, "Sellada hasta su fecha de apertura.", "Sealed until unlock date."))
                                    .font(.caption2).foregroundColor(.gray)
                            }
                        }
                        .padding(12).background(Color(white: 0.09)).cornerRadius(12)
                    }
                }
                .padding(18)
            }
            .background(Color.black)
            .navigationTitle(tr(l, "Cápsulas del Futuro", "Future Capsules"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(tr(l, "Cerrar", "Close")) { dismiss() }.foregroundColor(.white)
                }
            }
        }
        .preferredColorScheme(.dark)
    }

    private func reflectCapsule(_ c: NexusFutureCapsule) {
        reflectingId = c.id
        let ctx = NexusMemoryStore.buildMemoryContext(query: c.title, limit: 6)
        Task {
            let (ref, _) = await api.reflectFutureCapsule(
                originalText: c.text,
                createdAt: c.createdAt.formatted(date: .abbreviated, time: .omitted),
                currentContext: ctx
            )
            await MainActor.run {
                reflectingId = nil
                if let r = ref, let idx = capsules.firstIndex(where: { $0.id == c.id }) {
                    capsules[idx].reflection = r
                    NexusFutureCapsuleStore.save(capsules)
                }
            }
        }
    }
}

// MARK: - 8. Escucha Ambiental de Consulta Presencial -> Historia Clínica + PDF (Modo Pro)

struct NexusAmbientConsultationView: View {
    @EnvironmentObject var api: NexusAPIClient
    @Environment(\.dismiss) private var dismiss
    @State private var patientName = ""
    @State private var consentChecked = false
    @State private var transcript = ""
    @State private var report = ""
    @State private var isGenerating = false
    @State private var pdfUrl: URL? = nil

    var body: some View {
        let l = api.appLanguage
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text(tr(l, "Registra el diálogo de la sesión presencial (diferenciando Terapeuta y Paciente) para generar Historia Clínica + SOAP + DSM-5-TR/CIE-11 + PDF exportable.", "Record or paste the session dialogue (Therapist vs. Patient) to generate Clinical History + SOAP + DSM-5-TR/ICD-11 + exportable PDF."))
                        .font(.caption).foregroundColor(.gray)

                    TextField(tr(l, "Nombre o iniciales del paciente", "Patient name or initials"), text: $patientName)
                        .padding(11).background(Color(white: 0.11)).foregroundColor(.white).cornerRadius(10)

                    Toggle(isOn: $consentChecked) {
                        Text(tr(l, "Confirmo consentimiento informado del paciente para documentación clínica.", "I confirm patient informed consent for clinical documentation."))
                            .font(.caption).foregroundColor(.white.opacity(0.85))
                    }
                    .tint(.white)

                    TextEditor(text: $transcript)
                        .frame(minHeight: 130).scrollContentBackground(.hidden).padding(10)
                        .background(Color(white: 0.11)).foregroundColor(.white).cornerRadius(12)

                    Button(action: generateReport) {
                        HStack {
                            if isGenerating { ProgressView().tint(.black).scaleEffect(0.8) }
                            Text(isGenerating ? tr(l, "Generando historia clínica...", "Generating report...") : tr(l, "Generar Historia Clínica + SOAP", "Generate Clinical History + SOAP"))
                                .font(.subheadline.bold())
                        }
                        .foregroundColor(.black)
                        .frame(maxWidth: .infinity).padding(.vertical, 13)
                        .background(Color.white).clipShape(Capsule())
                    }
                    .disabled(isGenerating || !consentChecked || transcript.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)

                    if !report.isEmpty {
                        VStack(alignment: .leading, spacing: 12) {
                            NexusMarkdownMessageView(text: report)
                            HStack(spacing: 10) {
                                Button(action: {
                                    UIPasteboard.general.string = report
                                    NexusHaptics.success()
                                }) {
                                    Label(tr(l, "Copiar", "Copy"), systemImage: "doc.on.doc")
                                        .font(.caption.bold()).foregroundColor(.black)
                                        .padding(.horizontal, 14).padding(.vertical, 9)
                                        .background(Color.white).clipShape(Capsule())
                                }
                                if let url = pdfUrl {
                                    ShareLink(item: url) {
                                        Label(tr(l, "Exportar PDF", "Export PDF"), systemImage: "square.and.arrow.up")
                                            .font(.caption.bold()).foregroundColor(.white)
                                            .padding(.horizontal, 14).padding(.vertical, 9)
                                            .background(Color(white: 0.16))
                                            .overlay(Capsule().stroke(Color.white.opacity(0.3), lineWidth: 1))
                                            .clipShape(Capsule())
                                    }
                                }
                            }
                        }
                        .padding(14)
                        .background(Color(white: 0.08))
                        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.white.opacity(0.14), lineWidth: 1))
                        .cornerRadius(14)
                    }
                }
                .padding(18)
            }
            .background(Color.black)
            .navigationTitle(tr(l, "Consulta → Historia Clínica", "Consultation → Clinical Report"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(tr(l, "Cerrar", "Close")) { dismiss() }.foregroundColor(.white)
                }
            }
        }
        .preferredColorScheme(.dark)
    }

    private func generateReport() {
        isGenerating = true
        Task {
            let (rep, err) = await api.generateAmbientConsultation(
                transcript: transcript,
                patientName: patientName.isEmpty ? "Paciente" : patientName
            )
            await MainActor.run {
                isGenerating = false
                report = rep ?? err ?? "No se pudo generar el informe."
                if let r = rep, !r.isEmpty {
                    let t = "Historia Clínica · \(patientName.isEmpty ? "Paciente" : patientName)"
                    pdfUrl = nexusGenerateClinicalPDF(title: t, body: r)
                }
            }
        }
    }
}

// MARK: - Launcher Section para Bienestar y Suite Pro

struct NexusAdvancedLabSectionView: View {
    @EnvironmentObject var api: NexusAPIClient
    @State private var activeModal: String? = nil

    var body: some View {
        let l = api.appLanguage
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text(tr(l, "LABORATORIO PSICOLÓGICO AVANZADO", "ADVANCED PSYCHOLOGY LAB"))
                    .font(.caption.bold())
                    .tracking(1.4)
                    .foregroundColor(.white.opacity(0.62))
                Spacer()
                Button(action: { activeModal = "panic" }) {
                    HStack(spacing: 4) {
                        Image(systemName: "waveform.path.ecg").font(.system(size: 11, weight: .bold))
                        Text(tr(l, "Pánico 1-Toque", "1-Tap Panic")).font(.caption2.bold())
                    }
                    .foregroundColor(.black)
                    .padding(.horizontal, 10).padding(.vertical, 5)
                    .background(Color.white).clipShape(Capsule())
                }
                .buttonStyle(.plain)
            }

            LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)], spacing: 10) {
                labCard(id: "chat_dyn", icon: "message.badge.waveform", title: tr(l, "Analizar Chats", "Analyze Chats"), sub: tr(l, "Apego y respuestas", "Attachment & replies"))
                labCard(id: "roleplay", icon: "theatermasks", title: tr(l, "Roleplay Vivo", "Live Roleplay"), sub: tr(l, "Ensayo + feedback", "Rehearse + feedback"))
                labCard(id: "genogram", icon: "point.3.connected.trianglepath.dotted", title: tr(l, "Mapa Vínculos", "Bond Map"), sub: tr(l, "Genograma visual", "Visual genogram"))
                labCard(id: "cbt", icon: "brain.head.profile", title: tr(l, "Entrenador TCC", "CBT Trainer"), sub: tr(l, "4 pasos · 0–10", "4 steps · 0–10"))
                labCard(id: "search", icon: "magnifyingglass", title: tr(l, "Tu Historia", "History Search"), sub: tr(l, "Patrones y fechas", "Patterns & dates"))
                labCard(id: "capsules", icon: "envelope.badge", title: tr(l, "Cápsulas Futuro", "Future Capsules"), sub: tr(l, "7 / 30 / 90 días", "7 / 30 / 90 days"))
                if api.isPremium {
                    labCard(id: "ambient", icon: "doc.text.magnifyingglass", title: tr(l, "Consulta → PDF", "Session → PDF"), sub: tr(l, "SOAP + DSM-5-TR", "SOAP + DSM-5-TR"))
                }
            }
        }
        .padding(14)
        .background(Color(white: 0.07))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color.white.opacity(0.12), lineWidth: 1))
        .cornerRadius(16)
        .fullScreenCover(isPresented: Binding(get: { activeModal == "panic" }, set: { if !$0 { activeModal = nil } })) {
            NexusPanicGroundingView()
        }
        .sheet(isPresented: Binding(get: { activeModal == "chat_dyn" }, set: { if !$0 { activeModal = nil } })) {
            NexusChatDynamicsAnalyzerView()
        }
        .sheet(isPresented: Binding(get: { activeModal == "roleplay" }, set: { if !$0 { activeModal = nil } })) {
            NexusTherapeuticRoleplayView()
        }
        .sheet(isPresented: Binding(get: { activeModal == "genogram" }, set: { if !$0 { activeModal = nil } })) {
            NexusRelationshipGenogramView()
        }
        .sheet(isPresented: Binding(get: { activeModal == "cbt" }, set: { if !$0 { activeModal = nil } })) {
            NexusActiveCbtTrainerView()
        }
        .sheet(isPresented: Binding(get: { activeModal == "search" }, set: { if !$0 { activeModal = nil } })) {
            NexusSemanticHistorySearchView()
        }
        .sheet(isPresented: Binding(get: { activeModal == "capsules" }, set: { if !$0 { activeModal = nil } })) {
            NexusFutureCapsulesView()
        }
        .sheet(isPresented: Binding(get: { activeModal == "ambient" }, set: { if !$0 { activeModal = nil } })) {
            NexusAmbientConsultationView()
        }
    }

    private func labCard(id: String, icon: String, title: String, sub: String) -> some View {
        Button(action: {
            NexusHaptics.light()
            activeModal = id
        }) {
            VStack(alignment: .leading, spacing: 6) {
                Image(systemName: icon)
                    .font(.system(size: 17, weight: .regular))
                    .foregroundColor(.white)
                Text(title)
                    .font(.caption.bold())
                    .foregroundColor(.white)
                    .lineLimit(1)
                Text(sub)
                    .font(.caption2)
                    .foregroundColor(.white.opacity(0.55))
                    .lineLimit(1)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(12)
            .background(Color(white: 0.11))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.white.opacity(0.12), lineWidth: 1))
            .cornerRadius(12)
        }
        .buttonStyle(.plain)
    }
}
