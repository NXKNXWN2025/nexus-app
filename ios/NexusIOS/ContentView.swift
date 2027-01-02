import SwiftUI
import UIKit
import PhotosUI
import UniformTypeIdentifiers
import LocalAuthentication
import AuthenticationServices
import AVFoundation

struct PendingAttachment: Identifiable {
    let id: UUID
    let base64: String
    let mimeType: String
    let label: String
    let thumbnailData: Data?
    let fileSizeLabel: String?

    init(id: UUID = UUID(), base64: String, mimeType: String, label: String, thumbnailData: Data? = nil, fileSizeLabel: String? = nil) {
        self.id = id
        self.base64 = base64
        self.mimeType = mimeType
        self.label = label
        self.thumbnailData = thumbnailData
        self.fileSizeLabel = fileSizeLabel
    }

    var isImage: Bool { mimeType.lowercased().hasPrefix("image/") }
    var isAudio: Bool { mimeType.lowercased().hasPrefix("audio/") }
    var typeBadge: String {
        let m = mimeType.lowercased()
        if m == "application/pdf" { return "PDF" }
        if m.contains("wordprocessingml") { return "DOCX" }
        if m.contains("spreadsheetml") { return "XLSX" }
        if m.contains("presentationml") { return "PPTX" }
        if m.hasPrefix("image/") { return "IMG" }
        if m.hasPrefix("audio/") { return "AUDIO" }
        return "DOC"
    }
}

private func nexusStripMarkdownForWord(_ raw: String) -> String {
    var s = raw
    s = s.replacingOccurrences(of: "```[a-zA-Z0-9]*\\n?", with: "", options: .regularExpression)
    s = s.replacingOccurrences(of: "```", with: "")
    s = s.replacingOccurrences(of: "(?m)^#{1,6}\\s+", with: "", options: .regularExpression)
    s = s.replacingOccurrences(of: "\\*\\*(.*?)\\*\\*", with: "$1", options: .regularExpression)
    s = s.replacingOccurrences(of: "\\*(.*?)\\*", with: "$1", options: .regularExpression)
    s = s.replacingOccurrences(of: "`([^`]+)`", with: "$1", options: .regularExpression)
    return s.trimmingCharacters(in: .whitespacesAndNewlines)
}

struct ChatBubbleItem: Identifiable, Codable {
    let id: UUID
    let isUser: Bool
    let text: String
    let hasImage: Bool
    let attachmentTag: String?
    let attachmentThumbnails: [Data]?
    let attachmentMimeType: String?
    let timestamp: Date

    enum CodingKeys: String, CodingKey {
        case id, isUser, text, hasImage, attachmentTag, attachmentThumbnails, attachmentMimeType, timestamp
    }

    init(
        id: UUID = UUID(),
        isUser: Bool,
        text: String,
        hasImage: Bool,
        attachmentTag: String? = nil,
        attachmentThumbnails: [Data]? = nil,
        attachmentMimeType: String? = nil,
        timestamp: Date = Date()
    ) {
        self.id = id
        self.isUser = isUser
        self.text = text
        self.hasImage = hasImage
        self.attachmentTag = attachmentTag
        self.attachmentThumbnails = attachmentThumbnails
        self.attachmentMimeType = attachmentMimeType
        self.timestamp = timestamp
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        self.id = try c.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        self.isUser = try c.decode(Bool.self, forKey: .isUser)
        self.text = try c.decode(String.self, forKey: .text)
        self.hasImage = try c.decodeIfPresent(Bool.self, forKey: .hasImage) ?? false
        self.attachmentTag = try c.decodeIfPresent(String.self, forKey: .attachmentTag)
        self.attachmentThumbnails = try c.decodeIfPresent([Data].self, forKey: .attachmentThumbnails)
        self.attachmentMimeType = try c.decodeIfPresent(String.self, forKey: .attachmentMimeType)
        self.timestamp = try c.decodeIfPresent(Date.self, forKey: .timestamp) ?? Date()
    }
}

extension Notification.Name {
    static let nexusClearChatHistory = Notification.Name("nexus_clear_chat_history")
}

enum ChatHistoryStore {
    static let key = "nexus_ios_chat_history_v1"

    static func load() -> [ChatBubbleItem] {
        guard let data = UserDefaults.standard.data(forKey: key),
              let list = try? JSONDecoder().decode([ChatBubbleItem].self, from: data) else { return [] }
        return list
    }

    static func save(_ items: [ChatBubbleItem]) {
        let trimmed = Array(items.suffix(120))
        let cutoff = max(0, trimmed.count - 20)
        let compact: [ChatBubbleItem] = trimmed.enumerated().map { index, item in
            if index < cutoff, item.attachmentThumbnails != nil {
                return ChatBubbleItem(
                    id: item.id,
                    isUser: item.isUser,
                    text: item.text,
                    hasImage: item.hasImage,
                    attachmentTag: item.attachmentTag,
                    attachmentThumbnails: nil,
                    attachmentMimeType: item.attachmentMimeType,
                    timestamp: item.timestamp
                )
            }
            return item
        }
        if let data = try? JSONEncoder().encode(compact) {
            UserDefaults.standard.set(data, forKey: key)
        }
    }

    static func clear() {
        UserDefaults.standard.removeObject(forKey: key)
    }
}

struct ContentView: View {
    @EnvironmentObject var faceID: FaceIDManager
    @EnvironmentObject var api: NexusAPIClient

    @State private var showSplash = true
    @State private var showOnboarding = !UserDefaults.standard.bool(forKey: "nexus_onboarding_done")
    @State private var isProfessionalMode = false
    @State private var selectedTab = 0
    @State private var showAuthSheet = false
    @State private var showDeluxePaywall = false
    @State private var pendingChatPrompt: String? = nil
    @State private var updateBannerDismissed = false
    @State private var isChatSidebarOpen = false

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()

            if showSplash {
                NexusSplashView {
                    NexusSoundEngine.shared.playAppOpen()
                    withAnimation(.easeOut(duration: 0.35)) {
                        showSplash = false
                    }
                }
            } else if !faceID.isUnlocked {
                FaceIDLockView()
            } else if showOnboarding {
                NexusOnboardingView { openPlans in
                    showOnboarding = false
                    if openPlans {
                        showDeluxePaywall = true
                    }
                }
            } else {
                ZStack {
                VStack(spacing: 0) {
                    if let newVer = api.availableUpdateVersion, !updateBannerDismissed {
                        HStack(spacing: 10) {
                            Image(systemName: "arrow.down.circle.fill")
                                .foregroundColor(.black)
                            VStack(alignment: .leading, spacing: 1) {
                                Text(tr(api.appLanguage, "Nueva versión \(newVer) disponible", "Version \(newVer) available", "Version \(newVer) verfügbar", "Version \(newVer) disponible", "Versão \(newVer) disponível", "Versione \(newVer) disponibile"))
                                    .font(.caption.bold())
                                    .foregroundColor(.black)
                                if let notes = api.availableUpdateNotes, !notes.isEmpty {
                                    Text(notes)
                                        .font(.caption2)
                                        .foregroundColor(Color(white: 0.25))
                                        .lineLimit(1)
                                }
                            }
                            Spacer()
                            if let urlStr = api.availableUpdateUrl, let url = URL(string: urlStr) {
                                Button(tr(api.appLanguage, "Actualizar", "Update", "Aktualisieren", "Mettre à jour", "Atualizar", "Aggiorna")) {
                                    UIApplication.shared.open(url)
                                }
                                .font(.caption.bold())
                                .padding(.horizontal, 10)
                                .padding(.vertical, 5)
                                .background(Color.black)
                                .foregroundColor(.white)
                                .cornerRadius(8)
                            }
                            Button(action: { updateBannerDismissed = true }) {
                                Image(systemName: "xmark")
                                    .font(.caption2.bold())
                                    .foregroundColor(.black)
                            }
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 9)
                        .background(Color.white)
                    }
                    TabView(selection: $selectedTab) {
                    NexusChatView(
                        isProfessional: $isProfessionalMode,
                        pendingPrompt: $pendingChatPrompt,
                        isSidebarOpen: $isChatSidebarOpen,
                        onRequestProfessionalUpgrade: { showDeluxePaywall = true }
                    )
                    .tabItem {
                        Label(isProfessionalMode ? tr(api.appLanguage, "Copiloto", "Copilot", "Kopilot", "Copilote", "Copiloto", "Copilota") : "Nexus", systemImage: "bubble.left.and.bubble.right")
                    }
                    .tag(0)

                    if isProfessionalMode && api.isPremium {
                        NexusProWorkspaceView()
                            .tabItem {
                                Label(tr(api.appLanguage, "Suite Pro", "Pro Suite", "Pro-Suite", "Suite Pro", "Suíte Pro", "Suite Pro"), systemImage: "cross.case")
                            }
                            .tag(1)
                    } else {
                        NexusWellnessView(onSendToChat: { prompt in
                            pendingChatPrompt = prompt
                            selectedTab = 0
                        })
                        .tabItem {
                            Label(tr(api.appLanguage, "Bienestar", "Wellness"), systemImage: "wind")
                        }
                        .tag(1)
                    }

                    NexusProgressView(onSendToChat: { prompt in
                        pendingChatPrompt = prompt
                        selectedTab = 0
                    })
                    .tabItem {
                        Label(tr(api.appLanguage, "Progreso", "Progress", "Fortschritt", "Progrès", "Progresso", "Progressi"), systemImage: "chart.line.uptrend.xyaxis")
                    }
                    .tag(2)

                    NexusSettingsView(
                        isProfessional: $isProfessionalMode,
                        showAuthSheet: $showAuthSheet,
                        showPlansSheet: $showDeluxePaywall
                    )
                    .tabItem {
                        Label(tr(api.appLanguage, "Ajustes", "Settings"), systemImage: "gearshape")
                    }
                    .tag(3)
                }
                .tint(.white)
                }
                .simultaneousGesture(
                    DragGesture(minimumDistance: 28, coordinateSpace: .local)
                        .onEnded { value in
                            // No interferir con el sidebar vertical cuando está abierto
                            guard !isChatSidebarOpen else { return }
                            let dx = value.translation.width
                            let dy = value.translation.height
                            let predX = value.predictedEndTranslation.width
                            // Solo cambia de pestaña cuando el deslizamiento es claramente horizontal
                            guard abs(dx) > abs(dy) * 1.65 else { return }
                            if selectedTab == 0 && (dx > 55 || predX > 110) && value.startLocation.x < 46 {
                                // Deslizar desde el borde izquierdo en Chat → abrir sidebar vertical estilo ChatGPT
                                NexusHaptics.light()
                                withAnimation(.spring(response: 0.30, dampingFraction: 0.88)) {
                                    isChatSidebarOpen = true
                                }
                                return
                            }
                            if dx < -65 || predX < -130 {
                                // Deslizar hacia la izquierda → siguiente apartado (Nexus → Bienestar → Progreso → Ajustes)
                                if selectedTab < 3 {
                                    NexusHaptics.light()
                                    withAnimation(.spring(response: 0.30, dampingFraction: 0.86)) {
                                        selectedTab += 1
                                    }
                                }
                            } else if dx > 65 || predX > 130 {
                                // Deslizar hacia la derecha → apartado anterior (Ajustes → Progreso → Bienestar → Nexus)
                                if selectedTab > 0 {
                                    NexusHaptics.light()
                                    withAnimation(.spring(response: 0.30, dampingFraction: 0.86)) {
                                        selectedTab -= 1
                                    }
                                }
                            }
                        }
                )
                .sheet(isPresented: $showAuthSheet) {
                    NexusAuthView()
                }
                .sheet(isPresented: $showDeluxePaywall) {
                    NexusSubscriptionView()
                }
                .onChange(of: api.isPremium) { premium in
                    if !premium && isProfessionalMode {
                        isProfessionalMode = false
                    }
                }
                .task {
                    // Auto-sincronización silenciosa con Neon al abrir la app
                    _ = await api.syncSubscription()
                    if !api.currentUserEmail.isEmpty {
                        let existing = ChatThreadStore.loadThreads()
                        let hasMessages = existing.contains { !$0.messages.isEmpty }
                        if !hasMessages {
                            NexusCloudSyncManager.shared.restoreNow(api: api) { _, _ in }
                        }
                    }
                }
                if api.forceUpdateRequired, let latest = api.availableUpdateVersion {
                    NexusForceUpdateView(latestVersion: latest)
                }
                }
            }
        }
    }
}

struct NexusForceUpdateView: View {
    @EnvironmentObject var api: NexusAPIClient
    let latestVersion: String

    private var currentVersion: String {
        (Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String) ?? "1.0.1"
    }

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()
            VStack(spacing: 22) {
                Spacer()
                Image(systemName: "arrow.down.app.fill")
                    .font(.system(size: 56))
                    .foregroundColor(.white)

                VStack(spacing: 8) {
                    Text(tr(
                        api.appLanguage,
                        "Actualización obligatoria",
                        "Update required",
                        "Update erforderlich",
                        "Mise à jour obligatoire",
                        "Atualização obrigatória",
                        "Aggiornamento obbligatorio"
                    ))
                    .font(.title2.bold())
                    .foregroundColor(.white)

                    Text("v\(currentVersion)  →  v\(latestVersion)")
                        .font(.caption.bold())
                        .padding(.horizontal, 12)
                        .padding(.vertical, 5)
                        .background(Color.white.opacity(0.14))
                        .foregroundColor(.white)
                        .clipShape(Capsule())
                }

                if let notes = api.availableUpdateNotes, !notes.isEmpty {
                    Text(notes)
                        .font(.subheadline)
                        .foregroundColor(Color(white: 0.78))
                        .multilineTextAlignment(.center)
                        .padding(.horizontal, 28)
                } else {
                    Text(tr(
                        api.appLanguage,
                        "Para seguir usando Nexus con seguridad y tus datos al día, instala la versión más reciente desde el repositorio oficial.",
                        "To keep using Nexus safely, please install the latest version from the official repository.",
                        "Bitte installiere die neueste Version aus dem offiziellen Repository.",
                        "Installez la dernière version depuis le dépôt officiel pour continuer.",
                        "Instale a versão mais recente no repositório oficial para continuar.",
                        "Installa l'ultima versione dal repository ufficiale per continuare."
                    ))
                    .font(.subheadline)
                    .foregroundColor(Color(white: 0.78))
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 28)
                }

                Spacer()

                VStack(spacing: 12) {
                    Button(action: {
                        let rawUrl = api.availableUpdateUrl ?? "https://github.com/NXKNXWN2025/nexus-app/releases/latest"
                        if let url = URL(string: rawUrl) {
                            UIApplication.shared.open(url)
                        }
                    }) {
                        Text(tr(
                            api.appLanguage,
                            "Actualizar ahora",
                            "Update now",
                            "Jetzt aktualisieren",
                            "Mettre à jour",
                            "Atualizar agora",
                            "Aggiorna ora"
                        ))
                        .font(.headline)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 15)
                        .background(Color.white)
                        .foregroundColor(.black)
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                    }

                    Button(action: { api.checkForAppUpdate() }) {
                        Text(tr(
                            api.appLanguage,
                            "Comprobar de nuevo",
                            "Check again",
                            "Erneut prüfen",
                            "Vérifier à nouveau",
                            "Verificar novamente",
                            "Controlla di nuovo"
                        ))
                        .font(.subheadline)
                        .foregroundColor(Color(white: 0.7))
                        .padding(.vertical, 8)
                    }
                }
                .padding(.horizontal, 24)
                .padding(.bottom, 32)
            }
        }
        .interactiveDismissDisabled(true)
    }
}

struct NexusSplashView: View {
    var onFinished: () -> Void
    @State private var rotateOuter = false
    @State private var rotateInner = false
    @State private var revealBrand = false

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()

            RadialGradient(
                gradient: Gradient(colors: [Color.white.opacity(0.11), Color.clear]),
                center: .center,
                startRadius: 10,
                endRadius: 210
            )
            .ignoresSafeArea()

            VStack(spacing: 28) {
                ZStack {
                    Circle()
                        .stroke(Color.white.opacity(0.14), lineWidth: 1)
                        .frame(width: 92, height: 92)

                    Circle()
                        .trim(from: 0.08, to: 0.86)
                        .stroke(
                            AngularGradient(colors: [.clear, .white.opacity(0.35), .white], center: .center),
                            style: StrokeStyle(lineWidth: 2, lineCap: .round)
                        )
                        .frame(width: 92, height: 92)
                        .rotationEffect(.degrees(rotateOuter ? 360 : 0))
                        .animation(.linear(duration: 3.6).repeatForever(autoreverses: false), value: rotateOuter)

                    Circle()
                        .trim(from: 0.15, to: 0.78)
                        .stroke(
                            AngularGradient(colors: [.clear, .white.opacity(0.8)], center: .center),
                            style: StrokeStyle(lineWidth: 1.4, lineCap: .round)
                        )
                        .frame(width: 64, height: 64)
                        .rotationEffect(.degrees(rotateInner ? -360 : 0))
                        .animation(.linear(duration: 2.6).repeatForever(autoreverses: false), value: rotateInner)

                    Circle()
                        .fill(Color.white)
                        .frame(width: 7, height: 7)
                        .shadow(color: .white.opacity(0.8), radius: 8)
                }

                VStack(spacing: 14) {
                    Text("NEXUS")
                        .font(.system(size: 28, weight: .semibold))
                        .tracking(11)
                        .foregroundColor(.white)

                    ZStack(alignment: .leading) {
                        Capsule()
                            .fill(Color.white.opacity(0.14))
                            .frame(width: 96, height: 1.5)
                        Capsule()
                            .fill(Color.white)
                            .frame(width: revealBrand ? 96 : 16, height: 1.5)
                            .animation(.easeInOut(duration: 1.1), value: revealBrand)
                    }
                }
                .opacity(revealBrand ? 1 : 0)
                .scaleEffect(revealBrand ? 1 : 0.92)
                .animation(.easeOut(duration: 0.55), value: revealBrand)
            }
        }
        .onAppear {
            rotateOuter = true
            rotateInner = true
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.2) {
                revealBrand = true
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) {
                onFinished()
            }
        }
    }
}

struct FaceIDLockView: View {
    @EnvironmentObject var api: NexusAPIClient
    @EnvironmentObject var faceID: FaceIDManager

    private var biometrySymbol: String {
        faceID.biometryLabel.lowercased().contains("touch") ? "touchid" : "faceid"
    }

    var body: some View {
        VStack(spacing: 0) {
            Spacer()

            Text("NEXUS")
                .font(.system(size: 26, weight: .semibold))
                .tracking(8)
                .foregroundColor(.white)

            Spacer()

            VStack(spacing: 16) {
                Button(action: {
                    NexusHaptics.light()
                    faceID.authenticate()
                }) {
                    ZStack {
                        Circle()
                            .fill(Color(white: 0.12))
                            .frame(width: 92, height: 92)
                        Circle()
                            .stroke(Color.white.opacity(0.24), lineWidth: 1)
                            .frame(width: 92, height: 92)
                        Image(systemName: biometrySymbol)
                            .font(.system(size: 42, weight: .thin))
                            .foregroundColor(.white)
                    }
                }
                .buttonStyle(.plain)
                .accessibilityLabel(tr(api.appLanguage, "Desbloquear con \(faceID.biometryLabel)", "Unlock with \(faceID.biometryLabel)", "Entsperren mit \(faceID.biometryLabel)", "Déverrouiller avec \(faceID.biometryLabel)", "Desbloquear com \(faceID.biometryLabel)", "Sblocca con \(faceID.biometryLabel)"))

                Text(faceID.biometryLabel)
                    .font(.footnote.weight(.medium))
                    .foregroundColor(.white.opacity(0.75))

                if let err = faceID.errorMessage, !err.isEmpty {
                    Text(err)
                        .font(.caption)
                        .foregroundColor(.red.opacity(0.9))
                        .multilineTextAlignment(.center)
                        .padding(.horizontal, 36)
                        .padding(.top, 4)
                }
            }

            Spacer()

            Button(action: {
                NexusHaptics.light()
                faceID.authenticateWithPasscode()
            }) {
                Text(tr(api.appLanguage, "Usar código", "Use passcode", "Code verwenden", "Utiliser le code", "Usar código", "Usa codice"))
                    .font(.footnote.weight(.medium))
                    .foregroundColor(.gray)
                    .padding(.vertical, 12)
                    .padding(.horizontal, 24)
            }
            .padding(.bottom, 32)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color.black.ignoresSafeArea())
    }
}

/// Reproductor de voz natural de la IA (Gemini TTS / OpenAI TTS) con pipelining por frases para inicio en ~1 s.
final class NexusChatSpeechPlayer: NSObject, ObservableObject, AVAudioPlayerDelegate {
    @Published var playingMessageId: UUID? = nil
    @Published var loadingMessageId: UUID? = nil
    @Published var lastError: String? = nil

    private var player: AVAudioPlayer?
    private var loadTask: Task<Void, Never>?
    private var didActivateSession = false
    private var chunkContinuation: CheckedContinuation<Void, Never>?
    private var playbackToken: Int = 0

    private static func cleanForSpeech(_ raw: String) -> String {
        var s = raw
        if let codeRx = try? NSRegularExpression(pattern: "```[\\s\\S]*?```") {
            s = codeRx.stringByReplacingMatches(in: s, range: NSRange(s.startIndex..., in: s), withTemplate: " ")
        }
        s = s.replacingOccurrences(of: "[#*_`>|]", with: " ", options: .regularExpression)
        s = s.replacingOccurrences(of: "\\s+", with: " ", options: .regularExpression)
            .trimmingCharacters(in: .whitespacesAndNewlines)
        return String(s.prefix(2400))
    }

    private static func splitChunks(_ clean: String) -> [String] {
        var sentences: [String] = []
        clean.enumerateSubstrings(in: clean.startIndex..<clean.endIndex, options: .bySentences) { sub, _, _, _ in
            if let s = sub?.trimmingCharacters(in: .whitespacesAndNewlines), !s.isEmpty {
                sentences.append(s)
            }
        }
        if sentences.isEmpty { return [clean] }
        var chunks: [String] = []
        var cur = ""
        for s in sentences {
            let limit = chunks.isEmpty ? 180 : 420
            if !cur.isEmpty && (cur.count + s.count + 1) > limit {
                chunks.append(cur)
                cur = s
            } else {
                cur = cur.isEmpty ? s : "\(cur) \(s)"
            }
        }
        if !cur.isEmpty { chunks.append(cur) }
        return chunks
    }

    func toggleSpeak(messageId: UUID, text: String, api: NexusAPIClient) {
        if playingMessageId == messageId || loadingMessageId == messageId {
            stop()
            return
        }
        stop()
        playbackToken += 1
        let myToken = playbackToken
        loadingMessageId = messageId
        NexusHaptics.light()

        let cleaned = Self.cleanForSpeech(text)
        guard !cleaned.isEmpty else {
            loadingMessageId = nil
            lastError = "No hay texto para leer en voz alta."
            return
        }
        let chunks = Self.splitChunks(cleaned)

        loadTask = Task { [weak self] in
            guard let self = self else { return }
            var nextTask: Task<(audioData: Data?, mimeType: String?, error: String?), Never>? = Task {
                await api.synthesizeSpeech(text: chunks[0])
            }

            for i in 0..<chunks.count {
                if Task.isCancelled { return }
                guard let currentResult = await nextTask?.value else { break }
                if Task.isCancelled { return }

                if i + 1 < chunks.count {
                    let nextChunk = chunks[i + 1]
                    nextTask = Task { await api.synthesizeSpeech(text: nextChunk) }
                } else {
                    nextTask = nil
                }

                guard let audioData = currentResult.audioData else {
                    await MainActor.run {
                        guard self.playbackToken == myToken else { return }
                        if i == 0 {
                            self.loadingMessageId = nil
                            self.playingMessageId = nil
                            self.lastError = currentResult.error ?? "No se pudo reproducir la voz de la IA."
                        }
                    }
                    break
                }

                let started = await MainActor.run { () -> Bool in
                    guard self.playbackToken == myToken else { return false }
                    return self.startChunkPlayback(data: audioData, messageId: messageId)
                }
                if !started { break }

                await withCheckedContinuation { (cont: CheckedContinuation<Void, Never>) in
                    DispatchQueue.main.async {
                        if self.playbackToken != myToken || self.player == nil {
                            cont.resume()
                        } else {
                            self.chunkContinuation = cont
                        }
                    }
                }
            }

            await MainActor.run {
                guard self.playbackToken == myToken else { return }
                self.player = nil
                self.loadingMessageId = nil
                self.playingMessageId = nil
                self.releaseSessionIfNeeded()
            }
        }
    }

    private func startChunkPlayback(data: Data, messageId: UUID) -> Bool {
        do {
            if !didActivateSession {
                let session = AVAudioSession.sharedInstance()
                try session.setCategory(.playback, mode: .spokenAudio, options: [.duckOthers])
                try session.setActive(true)
                didActivateSession = true
            }
            let p = try AVAudioPlayer(data: data)
            p.delegate = self
            p.prepareToPlay()
            player = p
            loadingMessageId = nil
            playingMessageId = messageId
            return p.play()
        } catch {
            loadingMessageId = nil
            playingMessageId = nil
            lastError = "No se pudo reproducir el audio."
            return false
        }
    }

    func stop() {
        playbackToken += 1
        loadTask?.cancel()
        loadTask = nil
        player?.stop()
        player = nil
        if let cont = chunkContinuation {
            chunkContinuation = nil
            cont.resume()
        }
        playingMessageId = nil
        loadingMessageId = nil
        releaseSessionIfNeeded()
    }

    private func releaseSessionIfNeeded() {
        guard didActivateSession else { return }
        didActivateSession = false
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
    }

    func audioPlayerDidFinishPlaying(_ player: AVAudioPlayer, successfully flag: Bool) {
        DispatchQueue.main.async { [weak self] in
            guard let self = self else { return }
            self.player = nil
            if let cont = self.chunkContinuation {
                self.chunkContinuation = nil
                cont.resume()
            } else {
                self.playingMessageId = nil
                self.releaseSessionIfNeeded()
            }
        }
    }
}

/// Render editorial de respuestas de la IA: viñetas, encabezados y **negritas** reales.
struct NexusMarkdownMessageView: View {
    let text: String

    private var lines: [String] {
        text.components(separatedBy: "\n")
            .map { $0.trimmingCharacters(in: .whitespaces) }
            .filter { !$0.isEmpty && $0 != "---" && $0 != "***" }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            ForEach(Array(lines.enumerated()), id: \.offset) { _, line in
                lineView(line)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .textSelection(.enabled)
    }

    @ViewBuilder
    private func lineView(_ t: String) -> some View {
        if t.hasPrefix("#") {
            Text(inline(String(t.drop(while: { $0 == "#" })).trimmingCharacters(in: .whitespaces)))
                .font(.system(size: 16.5, weight: .semibold))
                .foregroundColor(.white)
                .padding(.top, 4)
        } else if t.hasPrefix("- ") || t.hasPrefix("* ") || t.hasPrefix("• ") {
            HStack(alignment: .top, spacing: 10) {
                Text("•")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundColor(.white)
                Text(inline(String(t.dropFirst(2))))
                    .font(.system(size: 16))
                    .foregroundColor(Color(white: 0.93))
                    .lineSpacing(4)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(.leading, 12)
        } else {
            Text(inline(t))
                .font(.system(size: 16))
                .foregroundColor(Color(white: 0.93))
                .lineSpacing(4)
                .fixedSize(horizontal: false, vertical: true)
        }
    }

    private func inline(_ s: String) -> AttributedString {
        (try? AttributedString(
            markdown: s,
            options: AttributedString.MarkdownParsingOptions(interpretedSyntax: .inlineOnlyPreservingWhitespace)
        )) ?? AttributedString(s)
    }
}

struct NexusChatView: View {
    @EnvironmentObject var api: NexusAPIClient
    @Binding var isProfessional: Bool
    @Binding var pendingPrompt: String?
    @Binding var isSidebarOpen: Bool
    var onRequestProfessionalUpgrade: () -> Void

    @State private var threads: [ChatThreadItem] = []
    @State private var activeThreadId: UUID = UUID()
    @State private var messages: [ChatBubbleItem] = []
    @State private var inputText: String = ""
    @State private var isSending: Bool = false
    @State private var streamingMessageId: UUID? = nil
    @State private var selectedPhotoItems: [PhotosPickerItem] = []
    @State private var showPhotoPicker = false
    @State private var showFileImporter = false
    @State private var isLoadingFile = false
    @State private var liveTurnsCountInSession = 0
    @State private var showInChatSearch = false
    @State private var inChatSearchQuery = ""
    @State private var showEditLastAlert = false
    @State private var editLastDraft = ""
    @State private var previewAttachment: PendingAttachment? = nil
    @State private var showClearConfirm = false
    @State private var showAttachmentLimitAlert = false
    @State private var showAureaVoice = false
    @State private var liveSessionThreadId: UUID? = nil
    @State private var liveInitialTitle: String = "Sesión de voz"
    @State private var liveInitialHistory: [(role: String, text: String)] = []
    @State private var mediaErrorMessage: String? = nil
    @State private var pendingAttachments: [PendingAttachment] = []
    @State private var showCrisisBanner = false
    @State private var fullscreenPreviewImage: UIImage? = nil
    @State private var actionNoticeBanner: String? = nil
    @State private var showThoughtAnalysisSheet = false
    @State private var thoughtAnalysisText = ""
    @State private var isAnalyzingThoughts = false
    @State private var showSoapNoteSheet = false
    @State private var soapNoteText = ""
    @State private var isGeneratingSoap = false
    @ObservedObject private var networkMonitor = NexusNetworkMonitor.shared
    @FocusState private var isInputFocused: Bool
    @StateObject private var voiceRecorder = VoiceNoteRecorder()
    @StateObject private var speechPlayer = NexusChatSpeechPlayer()
    @State private var copiedMessageId: UUID? = nil
    @State private var activeSendTask: Task<Void, Never>? = nil

    private var brandTitle: String {
        let n = api.aiAssistantName.trimmingCharacters(in: .whitespacesAndNewlines)
        return (n.isEmpty || n == "Áurea" || n.lowercased() == "nexus") ? "Nexus" : n
    }

    private var quickPrompts: [String] {
        isProfessional
            ? [
                tr(api.appLanguage, "Estructura una nota SOAP", "Structure a SOAP note", "SOAP-Notiz strukturieren", "Structurer une note SOAP", "Estruturar uma nota SOAP", "Struttura una nota SOAP"),
                tr(api.appLanguage, "Diagnóstico diferencial DSM-5-TR", "DSM-5-TR differential diagnosis", "DSM-5-TR Differenzialdiagnose", "Diagnostic différentiel DSM-5-TR", "Diagnóstico diferencial DSM-5-TR", "Diagnosi differenziale DSM-5-TR"),
                tr(api.appLanguage, "Plan cognitivo-conductual", "CBT treatment plan", "KVT-Behandlungsplan", "Plan cognitivo-comportemental", "Plano cognitivo-comportamental", "Piano cognitivo-comportamentale")
            ]
            : [
                tr(api.appLanguage, "Me siento con ansiedad hoy", "I feel anxious today", "Ich fühle mich heute ängstlich", "Je ressens de l'anxiété aujourd'hui", "Estou me sentindo ansioso hoje", "Mi sento ansioso oggi"),
                tr(api.appLanguage, "Quiero desahogarme un momento", "I need to vent for a moment", "Ich möchte mich kurz aussprechen", "J'ai besoin de me confier", "Quero desabafar um momento", "Vorrei sfogarmi un momento"),
                tr(api.appLanguage, "Ayúdame a ordenar mis ideas", "Help me organize my thoughts", "Hilf mir, meine Gedanken zu ordnen", "Aide-moi à clarifier mes idées", "Ajude-me a organizar minhas ideias", "Aiutami a riordinare le idee")
            ]
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                chatHeaderBar
                if showInChatSearch {
                    let q = inChatSearchQuery.trimmingCharacters(in: .whitespacesAndNewlines)
                    let matches = q.isEmpty ? 0 : messages.filter { $0.text.localizedCaseInsensitiveContains(q) }.count
                    HStack(spacing: 8) {
                        Image(systemName: "magnifyingglass")
                            .font(.system(size: 13))
                            .foregroundColor(.white.opacity(0.45))
                        TextField(tr(api.appLanguage, "Buscar en este chat…", "Search in this chat…"), text: $inChatSearchQuery)
                            .font(.system(size: 13.5))
                            .foregroundColor(.white)
                            .autocorrectionDisabled()
                        if !q.isEmpty {
                            Text("\(matches)")
                                .font(.caption2.monospacedDigit())
                                .foregroundColor(.white.opacity(0.6))
                        }
                        Button(action: {
                            showInChatSearch = false
                            inChatSearchQuery = ""
                        }) {
                            Image(systemName: "xmark.circle.fill")
                                .font(.system(size: 14))
                                .foregroundColor(.white.opacity(0.5))
                        }
                        .buttonStyle(.plain)
                    }
                    .padding(.horizontal, 12)
                    .padding(.vertical, 8)
                    .background(Color(white: 0.11))
                    .overlay(RoundedRectangle(cornerRadius: 11).stroke(Color.white.opacity(0.10), lineWidth: 0.8))
                    .cornerRadius(11)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 6)
                }

                if !networkMonitor.isOnline {
                    HStack(spacing: 8) {
                        Image(systemName: "wifi.slash")
                            .font(.caption.bold())
                            .foregroundColor(.black)
                        Text(tr(api.appLanguage, "Sin conexión a internet. Los mensajes se enviarán al reconectar.", "No internet connection. Reconnect to send messages.", "Keine Internetverbindung.", "Hors ligne.", "Sem conexão com a internet.", "Nessuna connessione."))
                            .font(.caption2.bold())
                            .foregroundColor(.black)
                            .lineLimit(1)
                        Spacer()
                    }
                    .padding(.horizontal, 14)
                    .padding(.vertical, 7)
                    .background(Color.white)
                }
                if showCrisisBanner {
                    NexusCrisisBannerView {
                        showCrisisBanner = false
                    }
                    .padding(.horizontal, 14)
                    .padding(.top, 8)
                }
                if let banner = actionNoticeBanner, !banner.isEmpty {
                    HStack(spacing: 8) {
                        Image(systemName: "checkmark.circle.fill")
                            .font(.caption.bold())
                            .foregroundColor(.black)
                        Text(banner)
                            .font(.caption2.bold())
                            .foregroundColor(.black)
                            .lineLimit(2)
                        Spacer()
                    }
                    .padding(.horizontal, 14)
                    .padding(.vertical, 7)
                    .background(Color.white)
                }
                chatScrollArea
                if !pendingAttachments.isEmpty && !voiceRecorder.isRecording {
                    pendingAttachmentsBar
                }
                if voiceRecorder.isRecording {
                    voiceRecordingBar
                } else {
                    chatInputBar
                }
            }
            .photosPicker(
                isPresented: $showPhotoPicker,
                selection: $selectedPhotoItems,
                maxSelectionCount: max(1, 15 - pendingAttachments.count),
                matching: .images
            )
            .onChange(of: selectedPhotoItems) { newItems in
                handlePickedPhotos(newItems)
            }
            .fileImporter(
                isPresented: $showFileImporter,
                allowedContentTypes: [.pdf, .plainText, .rtf, .commaSeparatedText, .json, .xml, .sourceCode, .image, .audio, .data, .item]
            ) { result in
                handleImportedFile(result)
            }
            .background(Color.black)
            .navigationTitle(isProfessional ? "Nexus Profesional" : "Nexus")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar(.hidden, for: .navigationBar)
            .onChange(of: speechPlayer.lastError) { err in
                if let e = err, !e.isEmpty {
                    showActionBanner(e)
                    speechPlayer.lastError = nil
                }
            }
            .onDisappear {
                speechPlayer.stop()
            }
            .toolbar {
                ToolbarItemGroup(placement: .keyboard) {
                    Spacer()
                    Button(action: { isInputFocused = false }) {
                        Image(systemName: "keyboard.chevron.compact.down")
                            .foregroundColor(.white)
                    }
                }
            }
            .sheet(isPresented: $showThoughtAnalysisSheet) {
                NavigationStack {
                    ScrollView {
                        VStack(alignment: .leading, spacing: 14) {
                            if isAnalyzingThoughts {
                                HStack(spacing: 10) {
                                    ProgressView().tint(.white)
                                    Text(tr(api.appLanguage, "Analizando pensamientos...", "Analyzing thoughts...", "Analysiere Gedanken...", "Analyse en cours...", "Analisando pensamentos...", "Analisi in corso..."))
                                        .foregroundColor(.white.opacity(0.8))
                                }
                                .padding(.top, 20)
                            } else {
                                Text(thoughtAnalysisText)
                                    .font(.body)
                                    .foregroundColor(.white)
                                    .textSelection(.enabled)
                            }
                        }
                        .padding(20)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    }
                    .background(Color.black)
                    .navigationTitle(tr(api.appLanguage, "Análisis cognitivo", "Thought analysis", "Gedankenanalyse", "Analyse cognitive", "Análise cognitiva", "Analisi cognitiva"))
                    .navigationBarTitleDisplayMode(.inline)
                    .toolbar {
                        ToolbarItem(placement: .confirmationAction) {
                            Button(tr(api.appLanguage, "Cerrar", "Close", "Schließen", "Fermer", "Fechar", "Chiudi")) { showThoughtAnalysisSheet = false }
                                .foregroundColor(.white)
                        }
                    }
                }
                .preferredColorScheme(.dark)
            }
            .sheet(isPresented: $showSoapNoteSheet) {
                NavigationStack {
                    ScrollView {
                        VStack(alignment: .leading, spacing: 14) {
                            if isGeneratingSoap {
                                HStack(spacing: 10) {
                                    ProgressView().tint(.white)
                                    Text(tr(api.appLanguage, "Generando nota SOAP real...", "Generating SOAP note...", "SOAP wird erstellt...", "Génération SOAP...", "Gerando nota SOAP...", "Generazione SOAP..."))
                                        .foregroundColor(.white.opacity(0.8))
                                }
                                .padding(.top, 20)
                            } else {
                                Text(soapNoteText)
                                    .font(.system(.footnote, design: .monospaced))
                                    .foregroundColor(.white)
                                    .textSelection(.enabled)
                                Button(action: {
                                    UIPasteboard.general.string = soapNoteText
                                    NexusHaptics.success()
                                }) {
                                    Label(tr(api.appLanguage, "Copiar nota SOAP", "Copy SOAP note", "SOAP kopieren", "Copier SOAP", "Copiar SOAP", "Copia SOAP"), systemImage: "doc.on.doc")
                                        .font(.caption.bold())
                                        .foregroundColor(.black)
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 12)
                                        .background(Color.white)
                                        .clipShape(Capsule())
                                }
                            }
                        }
                        .padding(20)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    }
                    .background(Color.black)
                    .navigationTitle(tr(api.appLanguage, "Nota clínica SOAP", "Clinical SOAP Note", "SOAP-Notiz", "Note SOAP", "Nota SOAP", "Nota SOAP"))
                    .navigationBarTitleDisplayMode(.inline)
                    .toolbar {
                        ToolbarItem(placement: .confirmationAction) {
                            Button(tr(api.appLanguage, "Cerrar", "Close", "Schließen", "Fermer", "Fechar", "Chiudi")) { showSoapNoteSheet = false }
                                .foregroundColor(.white)
                        }
                    }
                }
                .preferredColorScheme(.dark)
            }
            .overlay {
                if isSidebarOpen {
                    ZStack(alignment: .leading) {
                        Color.black.opacity(0.62)
                            .ignoresSafeArea()
                            .onTapGesture {
                                withAnimation(.spring(response: 0.30, dampingFraction: 0.88)) {
                                    isSidebarOpen = false
                                }
                            }

                        ChatThreadsSheetView(
                            threads: $threads,
                            activeThreadId: activeThreadId,
                            onSelect: { selected in
                                selectThread(selected.id)
                                withAnimation(.spring(response: 0.30, dampingFraction: 0.88)) {
                                    isSidebarOpen = false
                                }
                            },
                            onNewChat: {
                                startNewThread(isLive: false)
                                withAnimation(.spring(response: 0.30, dampingFraction: 0.88)) {
                                    isSidebarOpen = false
                                }
                            },
                            onNewLiveChat: { customTitle in
                                withAnimation(.spring(response: 0.30, dampingFraction: 0.88)) {
                                    isSidebarOpen = false
                                }
                                DispatchQueue.main.asyncAfter(deadline: .now() + 0.22) {
                                    if !customTitle.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                                        let newLive = startNewThread(isLive: true, customTitle: customTitle)
                                        liveSessionThreadId = newLive.id
                                        liveInitialTitle = newLive.title
                                        liveInitialHistory = []
                                        showAureaVoice = true
                                    } else {
                                        prepareAndOpenLiveVoice()
                                    }
                                }
                            },
                            onRename: { id, newTitle in
                                renameThread(id: id, to: newTitle)
                            },
                            onTogglePin: { id in
                                togglePinThread(id: id)
                            },
                            onDelete: { id in
                                deleteThread(id: id)
                            },
                            onClose: {
                                withAnimation(.spring(response: 0.30, dampingFraction: 0.88)) {
                                    isSidebarOpen = false
                                }
                            }
                        )
                        .frame(maxWidth: min(UIScreen.main.bounds.width * 0.84, 340))
                        .transition(.move(edge: .leading))
                        .gesture(
                            DragGesture(minimumDistance: 24)
                                .onEnded { val in
                                    if val.translation.width < -50 {
                                        withAnimation(.spring(response: 0.28, dampingFraction: 0.88)) {
                                            isSidebarOpen = false
                                        }
                                    }
                                }
                        )
                    }
                    .zIndex(50)
                }
            }
            .animation(.spring(response: 0.30, dampingFraction: 0.88), value: isSidebarOpen)
            .fullScreenCover(isPresented: $showAureaVoice, onDismiss: {
                let tid = liveSessionThreadId
                let turns = liveTurnsCountInSession
                liveTurnsCountInSession = 0
                if let tid = tid, turns >= 2 {
                    appendLiveSessionSummaryCard(threadId: tid)
                }
            }) {
                AureaLiveVoiceView(
                    initialTitle: liveInitialTitle,
                    initialHistory: liveInitialHistory,
                    onTitleChanged: { newTitle in
                        if let tid = liveSessionThreadId {
                            renameThread(id: tid, to: newTitle)
                        }
                    },
                    onTurnCommitted: { userText, aiText in
                        if let tid = liveSessionThreadId {
                            liveTurnsCountInSession += 1
                            appendLiveTurn(threadId: tid, userText: userText, aiText: aiText)
                        }
                    }
                )
            }
            .alert(tr(api.appLanguage, "¿Nueva conversación?", "Start new chat?", "Neuer Chat?", "Nouvelle discussion ?", "Nova conversa?", "Nuova chat?"), isPresented: $showClearConfirm) {
                Button(tr(api.appLanguage, "Crear nuevo chat", "New chat", "Neuer Chat", "Nouveau chat", "Novo chat", "Nuova chat")) {
                    startNewThread(isLive: false)
                }
                Button(tr(api.appLanguage, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), role: .cancel) {}
            }
            .alert(tr(api.appLanguage, "Editar último mensaje", "Edit last message"), isPresented: $showEditLastAlert) {
                TextField(tr(api.appLanguage, "Tu mensaje", "Your message"), text: $editLastDraft)
                Button(tr(api.appLanguage, "Reenviar", "Resend")) {
                    editAndResendLastUserMessage(editLastDraft)
                }
                Button(tr(api.appLanguage, "Cancelar", "Cancel"), role: .cancel) {}
            }
            .sheet(item: $previewAttachment) { item in
                NavigationStack {
                    ZStack {
                        Color.black.ignoresSafeArea()
                        VStack(spacing: 16) {
                            if let thumbData = item.thumbnailData, let img = NexusImageCache.image(for: thumbData) {
                                Image(uiImage: img)
                                    .resizable()
                                    .scaledToFit()
                                    .cornerRadius(14)
                                    .padding()
                            } else {
                                Image(systemName: item.isAudio ? "waveform" : "doc.fill")
                                    .font(.system(size: 48))
                                    .foregroundColor(.white)
                                Text(item.typeBadge + (item.fileSizeLabel.map { " · \($0)" } ?? ""))
                                    .font(.caption.bold())
                                    .foregroundColor(.white.opacity(0.7))
                                Text(item.label)
                                    .font(.headline)
                                    .foregroundColor(.white)
                                    .multilineTextAlignment(.center)
                                    .padding(.horizontal)
                                Text(tr(api.appLanguage, "Archivo cargado y listo para analizar por Nexus.", "File loaded and ready for Nexus analysis."))
                                    .font(.subheadline)
                                    .foregroundColor(.white.opacity(0.6))
                            }
                        }
                    }
                    .navigationTitle(item.label)
                    .navigationBarTitleDisplayMode(.inline)
                    .toolbar {
                        ToolbarItem(placement: .topBarTrailing) {
                            Button(tr(api.appLanguage, "Cerrar", "Close")) { previewAttachment = nil }
                                .foregroundColor(.white)
                        }
                    }
                }
            }
            .alert(tr(api.appLanguage, "Límite mensual de archivos alcanzado", "Monthly attachment limit reached", "Monatliches Anhang-Limit erreicht", "Limite mensuelle atteinte", "Limite mensal atingido", "Limite mensile raggiunto"), isPresented: $showAttachmentLimitAlert) {
                Button(tr(api.appLanguage, "Ver Plan Profesional", "View Professional Plan", "Professionellen Tarif ansehen", "Voir le Forfait Professionnel", "Ver Plano Profissional", "Vedi Piano Professionale")) {
                    onRequestProfessionalUpgrade()
                }
                Button(tr(api.appLanguage, "Cerrar", "Close", "Schließen", "Fermer", "Fechar", "Chiudi"), role: .cancel) {}
            } message: {
                Text(tr(api.appLanguage, "Has usado \(api.monthlyAttachmentsUsed)/\(api.monthlyAttachmentLimit) archivos adjuntos este mes (fotos, PDFs y notas de voz). Activa el Plan Profesional para tener hasta 100 al mes.", "You've used \(api.monthlyAttachmentsUsed)/\(api.monthlyAttachmentLimit) attachments this month (photos, PDFs & voice notes). Activate the Professional Plan for up to 100/month."))
            }
            .onChange(of: voiceRecorder.errorMessage) { err in
                if let msg = err, !msg.isEmpty {
                    mediaErrorMessage = msg
                    voiceRecorder.errorMessage = nil
                }
            }
            .alert(tr(api.appLanguage, "Aviso de archivo o micrófono", "File or microphone notice"), isPresented: Binding(
                get: { mediaErrorMessage != nil },
                set: { if !$0 { mediaErrorMessage = nil } }
            )) {
                Button(tr(api.appLanguage, "Entendido", "OK"), role: .cancel) {
                    mediaErrorMessage = nil
                }
            } message: {
                Text(mediaErrorMessage ?? "")
            }
            .onAppear {
                bootstrapThreadsIfNeeded()
            }
            .onReceive(NotificationCenter.default.publisher(for: .nexusClearChatHistory)) { _ in
                let fresh = ChatThreadStore.clearAll()
                threads = [fresh]
                activeThreadId = fresh.id
                messages = []
                streamingMessageId = nil
            }
            .onReceive(NotificationCenter.default.publisher(for: Notification.Name("NexusCloudSyncRestored"))) { _ in
                let loaded = ChatThreadStore.loadThreads()
                threads = loaded
                let restoredId = ChatThreadStore.loadActiveThreadId(from: loaded)
                activeThreadId = restoredId
                messages = loaded.first(where: { $0.id == restoredId })?.messages ?? []
                streamingMessageId = nil
            }
            .fullScreenCover(isPresented: Binding(
                get: { fullscreenPreviewImage != nil },
                set: { if !$0 { fullscreenPreviewImage = nil } }
            )) {
                ZStack(alignment: .topTrailing) {
                    Color.black.ignoresSafeArea()
                    if let img = fullscreenPreviewImage {
                        Image(uiImage: img)
                            .resizable()
                            .scaledToFit()
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                    }
                    Button(action: { fullscreenPreviewImage = nil }) {
                        Image(systemName: "xmark")
                            .font(.system(size: 15, weight: .bold))
                            .foregroundColor(.white)
                            .frame(width: 38, height: 38)
                            .background(Color.white.opacity(0.16))
                            .clipShape(Circle())
                    }
                    .padding(20)
                }
            }
            .onChange(of: pendingPrompt) { prompt in
                if let p = prompt, !p.isEmpty {
                    pendingPrompt = nil
                    if p.hasPrefix("__THERAPY_OPEN__:") {
                        let opening = String(p.dropFirst("__THERAPY_OPEN__:".count))
                        let therapyThread = startNewThread(isLive: false, customTitle: tr(api.appLanguage, "Espacio terapéutico", "Therapy space", "Therapieraum", "Espace thérapie", "Espaço terapêutico", "Spazio terapia"))
                        messages = [ChatBubbleItem(isUser: false, text: opening, hasImage: false)]
                        syncCurrentMessagesToActiveThread(threadIdOverride: therapyThread.id)
                    } else {
                        inputText = p
                        send()
                    }
                }
            }
        }
    }

    private var chatHeaderBar: some View {
        let lang = api.appLanguage
        return VStack(spacing: 0) {
            HStack(spacing: 0) {
                Button(action: {
                    isInputFocused = false
                    NexusHaptics.light()
                    NexusSoundEngine.shared.playSoftTap()
                    withAnimation(.spring(response: 0.30, dampingFraction: 0.88)) {
                        isSidebarOpen = true
                    }
                }) {
                    VStack(alignment: .leading, spacing: 5) {
                        Capsule().fill(Color.white).frame(width: 18, height: 1.8)
                        Capsule().fill(Color.white).frame(width: 13, height: 1.8)
                    }
                    .frame(width: 44, height: 44, alignment: .leading)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(tr(lang, "Historial de chats", "Chat history", "Chatverlauf", "Historique", "Histórico", "Cronologia"))

                Spacer(minLength: 8)

                Menu {
                    Button(action: { isProfessional = false }) {
                        Label(tr(lang, "Espacio Personal", "Personal space", "Persönlicher Bereich", "Espace personnel", "Espaço pessoal", "Spazio personale"), systemImage: isProfessional ? "person" : "checkmark")
                    }
                    Button(action: {
                        if api.isPremium { isProfessional = true } else { onRequestProfessionalUpgrade() }
                    }) {
                        Label(tr(lang, "Espacio Profesional", "Professional space", "Professioneller Bereich", "Espace professionnel", "Espaço profissional", "Spazio professionale"), systemImage: isProfessional ? "checkmark" : (api.isPremium ? "cross.case" : "lock"))
                    }
                    Divider()
                    Button(action: {
                        isInputFocused = false
                        NexusHaptics.light()
                        prepareAndOpenLiveVoice()
                    }) {
                        Label(tr(lang, "Chat de voz en vivo", "Live voice chat", "Live-Sprachchat", "Chat vocal en direct", "Chat de voz ao vivo", "Chat vocale live"), systemImage: "waveform")
                    }
                    Button(action: {
                        api.socraticMirrorEnabled.toggle()
                        NexusHaptics.light()
                    }) {
                        Label(
                            tr(lang, "Espejo Socrático (puntos ciegos)", "Socratic Mirror (blind spots)", "Sokratischer Spiegel", "Miroir socratique", "Espelho Socrático", "Specchio Socratico"),
                            systemImage: api.socraticMirrorEnabled ? "checkmark" : "eye"
                        )
                    }
                    if isProfessional || messages.count >= 2 {
                        Button(action: { generateRealSoapFromChat() }) {
                            Label(tr(lang, "Nota clínica SOAP", "Clinical SOAP note", "SOAP-Notiz", "Note SOAP", "Nota SOAP", "Nota SOAP"), systemImage: "doc.text")
                        }
                    }
                    if !messages.isEmpty {
                        Button(action: { exportCurrentChatToPdf() }) {
                            Label(tr(lang, "Exportar chat en PDF", "Export chat as PDF", "Chat als PDF", "Exporter en PDF", "Exportar chat PDF", "Esporta chat PDF"), systemImage: "arrow.down.doc")
                        }
                    }
                    Divider()
                    Text("\(api.dailyUsed)/\(api.dailyLimit) \(tr(lang, "consultas hoy", "queries today", "Anfragen heute", "requêtes aujourd'hui", "consultas hoje", "richieste oggi"))")
                } label: {
                    VStack(spacing: 1) {
                        Text(brandTitle)
                            .font(.system(size: 17, weight: .semibold))
                            .tracking(-0.2)
                            .lineLimit(1)
                            .foregroundColor(.white)
                        Text(tr(lang, "Asistente Clínico", "Clinical Assistant", "Klinischer Assistent", "Assistant Clinique", "Assistente Clínico", "Assistente Clinico"))
                            .font(.system(size: 11.5, weight: .regular))
                            .foregroundColor(.white.opacity(0.55))
                    }
                }

                Spacer(minLength: 8)

                if !messages.isEmpty {
                    Button(action: {
                        NexusHaptics.light()
                        withAnimation(.easeInOut(duration: 0.2)) {
                            showInChatSearch.toggle()
                            if !showInChatSearch { inChatSearchQuery = "" }
                        }
                    }) {
                        Image(systemName: "magnifyingglass")
                            .font(.system(size: 16, weight: .regular))
                            .foregroundColor(showInChatSearch ? .white : .white.opacity(0.68))
                            .frame(width: 34, height: 44)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                }

                Button(action: {
                    isInputFocused = false
                    speechPlayer.stop()
                    startNewThread(isLive: false)
                }) {
                    Image(systemName: "square.and.pencil")
                        .font(.system(size: 19, weight: .regular))
                        .foregroundColor(.white)
                        .frame(width: 44, height: 44, alignment: .trailing)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(tr(lang, "Nueva conversación", "New chat", "Neuer Chat", "Nouvelle discussion", "Nova conversa", "Nuova chat"))
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 6)

            Rectangle()
                .fill(Color.white.opacity(0.09))
                .frame(height: 0.5)
        }
        .background(.ultraThinMaterial)
        .background(Color.black.opacity(0.68))
    }

    private func shouldShowTimeDivider(at index: Int) -> Bool {
        guard index < messages.count else { return false }
        if index == 0 { return true }
        return messages[index].timestamp.timeIntervalSince(messages[index - 1].timestamp) > 1500
    }

    private var chatScrollArea: some View {
        ScrollViewReader { proxy in
            ZStack(alignment: .bottomTrailing) {
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 14) {
                        if messages.isEmpty {
                            chatEmptyState
                        }
                        ForEach(Array(messages.enumerated()), id: \.element.id) { idx, msg in
                            if shouldShowTimeDivider(at: idx) {
                                Text(msg.timestamp.formatted(date: .abbreviated, time: .shortened))
                                    .font(.system(size: 11, weight: .medium))
                                    .foregroundColor(.white.opacity(0.32))
                                    .frame(maxWidth: .infinity, alignment: .center)
                                    .padding(.vertical, 4)
                            }
                            chatMessageRow(msg)
                                .transition(.asymmetric(
                                    insertion: .move(edge: .bottom).combined(with: .opacity),
                                    removal: .opacity
                                ))
                        }
                        if isSending {
                            HStack(spacing: 10) {
                                Text("Ψ")
                                    .font(.system(size: 18, weight: .regular, design: .serif))
                                    .foregroundColor(.white.opacity(0.6))
                                    .frame(width: 24)
                                HStack(spacing: 6) {
                                    Circle().fill(Color.white.opacity(0.75)).frame(width: 5.5, height: 5.5)
                                    Text(tr(api.appLanguage, "Pensando…", "Thinking…", "Denkt nach…", "Réfléchit…", "Pensando…", "Sta pensando…"))
                                        .font(.system(size: 13.5, weight: .medium))
                                        .foregroundColor(.white.opacity(0.55))
                                }
                                .padding(.horizontal, 12)
                                .padding(.vertical, 7)
                                .background(.ultraThinMaterial)
                                .clipShape(Capsule())
                                .overlay(Capsule().stroke(Color.white.opacity(0.10), lineWidth: 0.5))
                            }
                            .padding(.top, 4)
                        }
                        Color.clear
                            .frame(height: 1)
                            .id("chat_bottom")
                    }
                    .padding()
                    .contentShape(Rectangle())
                    .onTapGesture {
                        isInputFocused = false
                    }
                }
                .scrollDismissesKeyboard(.interactively)
                .onChange(of: messages.count) { _ in
                    if messages.last?.isUser == true {
                        withAnimation(.spring(response: 0.30, dampingFraction: 0.86)) {
                            proxy.scrollTo("chat_bottom", anchor: .bottom)
                        }
                    }
                }

                if messages.count >= 5 {
                    Button(action: {
                        NexusHaptics.light()
                        withAnimation(.spring(response: 0.32, dampingFraction: 0.86)) {
                            proxy.scrollTo("chat_bottom", anchor: .bottom)
                        }
                    }) {
                        Image(systemName: "arrow.down")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundColor(.white.opacity(0.88))
                            .frame(width: 34, height: 34)
                            .background(.ultraThinMaterial)
                            .background(Color.black.opacity(0.45))
                            .clipShape(Circle())
                            .overlay(Circle().stroke(Color.white.opacity(0.16), lineWidth: 0.5))
                            .shadow(color: .black.opacity(0.45), radius: 8, x: 0, y: 4)
                    }
                    .buttonStyle(.plain)
                    .padding(.trailing, 16)
                    .padding(.bottom, 12)
                    .accessibilityLabel(tr(api.appLanguage, "Ir al final", "Scroll to bottom"))
                }
            }
        }
    }

    private var chatEmptyState: some View {
        VStack(spacing: 14) {
            Text(isProfessional ? "Copiloto Clínico" : tr(api.appLanguage, "¿Cómo te puedo ayudar hoy?", "How can I help you today?"))
                .font(.title2.bold())
                .foregroundColor(.white)
            Text(isProfessional
                 ? "DSM-5-TR / CIE-11, notas SOAP y análisis ético de evolución."
                 : tr(api.appLanguage, "Un espacio tranquilo y privado para hablar, desahogarte o aclarar tus ideas.", "A calm, private space to talk or clear your mind."))
                .font(.subheadline)
                .foregroundColor(.gray)
                .multilineTextAlignment(.center)

            // 3 accesos directos minimalistas estilo Apple (1 toque)
            VStack(spacing: 8) {
                HStack(spacing: 8) {
                    Button(action: {
                        NexusHaptics.light()
                        inputText = tr(api.appLanguage, "Resuelve este caso psicológico (5Ps, hipótesis DSM-5-TR/CIE-11 y plan de intervención): ", "Solve this psychological case (5Ps, DSM-5-TR/ICD-11 hypotheses, and intervention plan): ")
                        isInputFocused = true
                    }) {
                        HStack(spacing: 6) {
                            Image(systemName: "doc.text.magnifyingglass")
                                .font(.system(size: 12, weight: .semibold))
                            Text(tr(api.appLanguage, "Caso clínico", "Psych case"))
                                .font(.system(size: 12, weight: .medium))
                                .lineLimit(1)
                        }
                        .foregroundColor(.white.opacity(0.92))
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                        .background(Color(white: 0.11))
                        .overlay(RoundedRectangle(cornerRadius: 11).stroke(Color.white.opacity(0.12), lineWidth: 0.8))
                        .cornerRadius(11)
                    }
                    .buttonStyle(.plain)

                    Button(action: {
                        NexusHaptics.medium()
                        prepareAndOpenLiveVoice()
                    }) {
                        HStack(spacing: 6) {
                            Image(systemName: "waveform")
                                .font(.system(size: 12, weight: .semibold))
                            Text(tr(api.appLanguage, "Ponme a prueba", "Test me live"))
                                .font(.system(size: 12, weight: .medium))
                                .lineLimit(1)
                        }
                        .foregroundColor(.white.opacity(0.92))
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                        .background(Color(white: 0.11))
                        .overlay(RoundedRectangle(cornerRadius: 11).stroke(Color.white.opacity(0.12), lineWidth: 0.8))
                        .cornerRadius(11)
                    }
                    .buttonStyle(.plain)

                    Button(action: {
                        NexusHaptics.light()
                        if api.canSendAttachment {
                            showFileImporter = true
                        } else {
                            showAttachmentLimitAlert = true
                        }
                    }) {
                        HStack(spacing: 6) {
                            Image(systemName: "doc.fill")
                                .font(.system(size: 12, weight: .semibold))
                            Text(tr(api.appLanguage, "PDF / Foto", "PDF / Photo"))
                                .font(.system(size: 12, weight: .medium))
                                .lineLimit(1)
                        }
                        .foregroundColor(.white.opacity(0.92))
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                        .background(Color(white: 0.11))
                        .overlay(RoundedRectangle(cornerRadius: 11).stroke(Color.white.opacity(0.12), lineWidth: 0.8))
                        .cornerRadius(11)
                    }
                    .buttonStyle(.plain)
                }

                ForEach(quickPrompts, id: \.self) { prompt in
                    Button(action: {
                        inputText = prompt
                        send()
                    }) {
                        Text(prompt)
                            .font(.subheadline)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(.horizontal, 14)
                            .padding(.vertical, 12)
                            .background(Color(white: 0.1))
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(white: 0.2), lineWidth: 1))
                            .foregroundColor(.white)
                            .cornerRadius(12)
                    }
                }
            }
            .padding(.top, 8)
        }
        .frame(maxWidth: .infinity)
        .padding(.top, 50)
        .padding(.horizontal, 16)
    }

    @ViewBuilder
    private func chatMessageThumbnails(_ thumbs: [Data]) -> some View {
        if thumbs.count == 1, let uiImg = NexusImageCache.image(for: thumbs[0]) {
            Image(uiImage: uiImg)
                .resizable()
                .scaledToFill()
                .frame(minWidth: 160, maxWidth: 250, maxHeight: 280)
                .clipped()
                .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 18, style: .continuous)
                        .stroke(Color.white.opacity(0.14), lineWidth: 1)
                )
                .onTapGesture {
                    fullscreenPreviewImage = uiImg
                }
        } else if thumbs.count >= 5 {
            LazyVGrid(
                columns: [
                    GridItem(.fixed(78), spacing: 4),
                    GridItem(.fixed(78), spacing: 4),
                    GridItem(.fixed(78), spacing: 4)
                ],
                spacing: 4
            ) {
                ForEach(Array(thumbs.enumerated()), id: \.offset) { _, data in
                    if let uiImg = NexusImageCache.image(for: data) {
                        Image(uiImage: uiImg)
                            .resizable()
                            .scaledToFill()
                            .frame(width: 78, height: 78)
                            .clipped()
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                            .overlay(
                                RoundedRectangle(cornerRadius: 12, style: .continuous)
                                    .stroke(Color.white.opacity(0.12), lineWidth: 0.8)
                            )
                            .onTapGesture {
                                fullscreenPreviewImage = uiImg
                            }
                    }
                }
            }
        } else {
            LazyVGrid(
                columns: [GridItem(.fixed(116), spacing: 4), GridItem(.fixed(116), spacing: 4)],
                spacing: 4
            ) {
                ForEach(Array(thumbs.enumerated()), id: \.offset) { _, data in
                    if let uiImg = NexusImageCache.image(for: data) {
                        Image(uiImage: uiImg)
                            .resizable()
                            .scaledToFill()
                            .frame(width: 116, height: 116)
                            .clipped()
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .overlay(
                                RoundedRectangle(cornerRadius: 14, style: .continuous)
                                    .stroke(Color.white.opacity(0.12), lineWidth: 0.8)
                            )
                            .onTapGesture {
                                fullscreenPreviewImage = uiImg
                            }
                    }
                }
            }
        }
    }

    private func chatMessageRow(_ msg: ChatBubbleItem) -> some View {
        let lowerTag = (msg.attachmentTag ?? "").lowercased()
        let lowerMime = (msg.attachmentMimeType ?? "").lowercased()
        let isVoice = lowerTag.contains("voz") || lowerMime.hasPrefix("audio/")
        let isDoc = lowerMime == "application/pdf" || lowerTag.hasSuffix(".pdf") || lowerTag.hasSuffix(".txt")
        let hasPhotos = !(msg.attachmentThumbnails ?? []).isEmpty
        let isRedundantCaption = msg.isUser && msg.hasImage && (
            msg.text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ||
            msg.text == "Analiza esta imagen." ||
            msg.text == "Analiza estas imágenes." ||
            msg.text == "Nota de voz" ||
            msg.text.hasPrefix("Escucha esta nota de voz")
        )

        return HStack(alignment: .top, spacing: 0) {
            if msg.isUser {
                Spacer(minLength: 44)
                VStack(alignment: .trailing, spacing: 6) {
                    if let thumbs = msg.attachmentThumbnails, !thumbs.isEmpty {
                        chatMessageThumbnails(thumbs)
                    }
                    if (!hasPhotos && msg.hasImage) || !isRedundantCaption {
                        VStack(alignment: .leading, spacing: 6) {
                            if !hasPhotos && msg.hasImage {
                                Label(
                                    msg.attachmentTag ?? tr(api.appLanguage, "Archivo adjunto", "Attachment", "Anhang", "Pièce jointe", "Anexo", "Allegato"),
                                    systemImage: isVoice ? "waveform" : (isDoc ? "doc.fill" : "paperclip")
                                )
                                .font(.caption.bold())
                                .foregroundColor(.white.opacity(0.85))
                            }
                            if !isRedundantCaption {
                                Text(msg.text)
                                    .font(.system(size: 15.5))
                                    .foregroundColor(.white)
                                    .textSelection(.enabled)
                            }
                        }
                        .padding(.horizontal, 16)
                        .padding(.vertical, 12)
                        .background(Color(white: 0.11))
                        .overlay(
                            RoundedRectangle(cornerRadius: 20, style: .continuous)
                                .stroke(Color.white.opacity(0.09), lineWidth: 1)
                        )
                        .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
                    }
                }
            } else {
                aiMessageBody(msg)
            }
        }
        .contextMenu {
                if !msg.text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                    Button(action: {
                        UIPasteboard.general.string = msg.text
                        NexusHaptics.light()
                    }) {
                        Label(tr(api.appLanguage, "Copiar mensaje", "Copy message", "Kopieren", "Copier", "Copiar", "Copia"), systemImage: "doc.on.doc")
                    }
                    Button(action: {
                        UIPasteboard.general.string = nexusStripMarkdownForWord(msg.text)
                        NexusHaptics.light()
                        showActionBanner(tr(api.appLanguage, "Copiado limpio para Word / APA", "Copied clean for Word / APA"))
                    }) {
                        Label(tr(api.appLanguage, "Copiar limpio (Word)", "Copy clean (Word)"), systemImage: "doc.plaintext")
                    }
                    Button(action: {
                        exportSingleMessageToPdf(msg.text)
                    }) {
                        Label(tr(api.appLanguage, "Exportar respuesta en PDF", "Export reply as PDF"), systemImage: "arrow.down.doc")
                    }
                    if !msg.isUser {
                        Menu {
                            Button(action: { refineResponseWithDirective("Profundiza más en tu respuesta anterior con ejemplos claros y criterio técnico.") }) {
                                Label(tr(api.appLanguage, "Profundizar", "Go deeper"), systemImage: "plus.magnifyingglass")
                            }
                            Button(action: { refineResponseWithDirective("Resume tu respuesta anterior de forma mucho más breve y directa en 3 a 5 puntos clave.") }) {
                                Label(tr(api.appLanguage, "Más breve", "Shorter"), systemImage: "text.alignleft")
                            }
                            Button(action: { refineResponseWithDirective("Reescribe tu respuesta anterior con redacción académica impecable y estructura en formato APA 7.") }) {
                                Label("Formato APA 7", systemImage: "doc.richtext")
                            }
                        } label: {
                            Label(tr(api.appLanguage, "Refinar respuesta", "Refine reply"), systemImage: "arrow.clockwise")
                        }
                    } else if msg.id == messages.last(where: { $0.isUser })?.id {
                        Button(action: {
                            editLastDraft = msg.text
                            showEditLastAlert = true
                        }) {
                            Label(tr(api.appLanguage, "Editar y reenviar", "Edit & resend"), systemImage: "pencil")
                        }
                    }
                    Button(action: {
                        var saved: [JournalEntryItem] = []
                        if let data = UserDefaults.standard.data(forKey: "nexus_journal_entries"),
                           let decoded = try? JSONDecoder().decode([JournalEntryItem].self, from: data) {
                            saved = decoded
                        }
                        saved.insert(JournalEntryItem(mood: "Pensativo", text: msg.text), at: 0)
                        if let encoded = try? JSONEncoder().encode(saved) {
                            UserDefaults.standard.set(encoded, forKey: "nexus_journal_entries")
                        }
                        NexusHaptics.success()
                    }) {
                        Label(tr(api.appLanguage, "Guardar en mi diario", "Save to journal", "Im Tagebuch speichern", "Enregistrer dans le journal", "Salvar no diário", "Salva nel diario"), systemImage: "bookmark")
                    }
                    Button(action: {
                        speechPlayer.toggleSpeak(messageId: msg.id, text: msg.text, api: api)
                    }) {
                        Label(tr(api.appLanguage, "Escuchar mensaje", "Listen", "Anhören", "Écouter", "Ouvir", "Ascolta"), systemImage: "speaker.wave.2")
                    }
                    Button(action: {
                        NexusMemoryStore.addInsight(category: "destacado", content: msg.text)
                        NexusHaptics.success()
                        showActionBanner(tr(api.appLanguage, "Guardado en la memoria de Nexus", "Saved to Nexus memory"))
                    }) {
                        Label(tr(api.appLanguage, "Guardar en memoria", "Save to memory"), systemImage: "brain")
                    }
                    Button(action: {
                        analyzeThoughtsForText(msg.text)
                    }) {
                        Label(tr(api.appLanguage, "Analizar pensamientos", "Analyze thoughts", "Gedanken analysieren", "Analyser les pensées", "Analisar pensamentos", "Analizza pensieri"), systemImage: "text.magnifyingglass")
                    }
                    if isProfessional || messages.count >= 2 {
                        Button(action: { generateRealSoapFromChat() }) {
                            Label(tr(api.appLanguage, "Convertir en Nota SOAP", "Generate SOAP note"), systemImage: "doc.text")
                        }
                    }
                }
            }
    }

    private func aiMessageBody(_ msg: ChatBubbleItem) -> some View {
        let isStreaming = streamingMessageId == msg.id
        let hasText = !msg.text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        return VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .top, spacing: 10) {
                Text("Ψ")
                    .font(.system(size: 20, weight: .regular, design: .serif))
                    .foregroundColor(.white.opacity(0.72))
                    .frame(width: 24)
                VStack(alignment: .leading, spacing: 8) {
                    if isStreaming {
                        ChatGptFadeInStreamTextIOS(text: msg.text)
                    } else {
                        NexusMarkdownMessageView(text: msg.text)
                    }
                    if msg.text.contains("No se pudo conectar con el servidor") {
                        Button(action: { regenerateResponse(for: msg) }) {
                            Label(
                                tr(api.appLanguage, "Reintentar", "Retry", "Erneut", "Réessayer", "Tentar novamente", "Riprova"),
                                systemImage: "arrow.clockwise"
                            )
                            .font(.caption.bold())
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .background(Color.white)
                            .foregroundColor(.black)
                            .clipShape(Capsule())
                        }
                        .buttonStyle(.plain)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            if !isStreaming && hasText {
                aiActionRow(msg)
                    .padding(.leading, 30)
            }
        }
        .padding(.vertical, 4)
    }

    private func aiActionRow(_ msg: ChatBubbleItem) -> some View {
        let lang = api.appLanguage
        let isCopied = copiedMessageId == msg.id
        let isLoadingSpeech = speechPlayer.loadingMessageId == msg.id
        let isPlaying = speechPlayer.playingMessageId == msg.id
        let canRegenerate: Bool = {
            guard let idx = messages.firstIndex(where: { $0.id == msg.id }) else { return false }
            return messages[..<idx].contains(where: { $0.isUser })
        }()
        return HStack(spacing: 14) {
            Button(action: {
                UIPasteboard.general.string = msg.text
                NexusHaptics.light()
                copiedMessageId = msg.id
                let copiedId = msg.id
                DispatchQueue.main.asyncAfter(deadline: .now() + 1.8) {
                    if copiedMessageId == copiedId { copiedMessageId = nil }
                }
            }) {
                Image(systemName: isCopied ? "checkmark" : "doc.on.doc")
                    .font(.system(size: 15, weight: .regular))
                    .foregroundColor(isCopied ? .white : .white.opacity(0.56))
                    .frame(width: 30, height: 30)
                    .contentShape(Rectangle())
            }
            .accessibilityLabel(tr(lang, "Copiar", "Copy", "Kopieren", "Copier", "Copiar", "Copia"))

            Button(action: {
                speechPlayer.toggleSpeak(messageId: msg.id, text: msg.text, api: api)
            }) {
                Group {
                    if isLoadingSpeech {
                        ProgressView()
                            .tint(.white)
                            .scaleEffect(0.65)
                    } else if isPlaying {
                        Image(systemName: "stop.circle.fill")
                            .font(.system(size: 17, weight: .regular))
                            .foregroundColor(.white)
                    } else {
                        Image(systemName: "speaker.wave.2")
                            .font(.system(size: 15, weight: .regular))
                            .foregroundColor(.white.opacity(0.56))
                    }
                }
                .frame(width: 30, height: 30)
                .contentShape(Rectangle())
            }
            .accessibilityLabel(
                isPlaying
                    ? tr(lang, "Detener lectura", "Stop reading", "Vorlesen stoppen", "Arrêter la lecture", "Parar leitura", "Ferma lettura")
                    : tr(lang, "Escuchar respuesta", "Listen to reply", "Antwort anhören", "Écouter la réponse", "Ouvir resposta", "Ascolta risposta")
            )

            if canRegenerate {
                Button(action: { regenerateResponse(for: msg) }) {
                    Image(systemName: "arrow.triangle.2.circlepath")
                        .font(.system(size: 15, weight: .regular))
                        .foregroundColor(.white.opacity(isSending ? 0.25 : 0.56))
                        .frame(width: 30, height: 30)
                        .contentShape(Rectangle())
                }
                .disabled(isSending)
                .accessibilityLabel(tr(lang, "Regenerar respuesta", "Regenerate reply", "Antwort neu erzeugen", "Régénérer", "Regenerar resposta", "Rigenera risposta"))
            }
        }
        .buttonStyle(.plain)
    }

    private func regenerateResponse(for msg: ChatBubbleItem) {
        guard !isSending,
              let idx = messages.firstIndex(where: { $0.id == msg.id }),
              let userIdx = messages[..<idx].lastIndex(where: { $0.isUser }) else { return }
        let prevUser = messages[userIdx]
        speechPlayer.stop()
        NexusHaptics.light()
        messages = Array(messages.prefix(userIdx))
        syncCurrentMessagesToActiveThread()
        inputText = prevUser.text
        send()
    }

    private var pendingAttachmentsBar: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 10) {
                if isLoadingFile {
                    HStack(spacing: 8) {
                        ProgressView().tint(.white).scaleEffect(0.75)
                        Text(tr(api.appLanguage, "Cargando documento…", "Loading document…"))
                            .font(.caption)
                            .foregroundColor(.white.opacity(0.85))
                    }
                    .padding(.horizontal, 12)
                    .padding(.vertical, 10)
                    .background(Color(white: 0.14))
                    .cornerRadius(12)
                }
                ForEach(pendingAttachments) { item in
                    pendingAttachmentChip(item)
                        .onTapGesture {
                            NexusHaptics.light()
                            previewAttachment = item
                        }
                }
            }
            .padding(.horizontal)
            .padding(.vertical, 6)
        }
        .background(Color.black)
    }

    private func pendingAttachmentChip(_ item: PendingAttachment) -> some View {
        ZStack(alignment: .topTrailing) {
            if let thumbData = item.thumbnailData, let uiImg = NexusImageCache.image(for: thumbData) {
                Image(uiImage: uiImg)
                    .resizable()
                    .scaledToFill()
                    .frame(width: 64, height: 64)
                    .clipped()
                    .cornerRadius(12)
                    .overlay(
                        RoundedRectangle(cornerRadius: 12)
                            .stroke(Color.white.opacity(0.18), lineWidth: 1)
                    )
            } else {
                VStack(alignment: .leading, spacing: 4) {
                    HStack(spacing: 5) {
                        Text(item.typeBadge)
                            .font(.system(size: 9, weight: .bold))
                            .foregroundColor(.black)
                            .padding(.horizontal, 5)
                            .padding(.vertical, 1.5)
                            .background(Color.white)
                            .cornerRadius(4)
                        if let sz = item.fileSizeLabel {
                            Text(sz)
                                .font(.system(size: 9.5, weight: .medium))
                                .foregroundColor(.white.opacity(0.62))
                        }
                    }
                    Text(item.label)
                        .font(.caption2)
                        .foregroundColor(.white.opacity(0.88))
                        .lineLimit(1)
                        .truncationMode(.middle)
                }
                .padding(.horizontal, 10)
                .padding(.vertical, 8)
                .frame(width: 136, height: 64, alignment: .leading)
                .background(Color(white: 0.14))
                .cornerRadius(12)
                .overlay(
                    RoundedRectangle(cornerRadius: 12)
                        .stroke(Color.white.opacity(0.18), lineWidth: 1)
                )
            }

            Button(action: {
                NexusHaptics.light()
                pendingAttachments.removeAll { $0.id == item.id }
            }) {
                Image(systemName: "xmark")
                    .font(.system(size: 9, weight: .bold))
                    .foregroundColor(.white)
                    .frame(width: 20, height: 20)
                    .background(Color.black.opacity(0.85))
                    .clipShape(Circle())
                    .overlay(Circle().stroke(Color.white.opacity(0.35), lineWidth: 0.8))
            }
            .offset(x: 5, y: -5)
        }
        .padding(.top, 6)
        .padding(.trailing, 5)
    }

    private var voiceRecordingBar: some View {
        HStack(spacing: 12) {
            Button(action: {
                NexusHaptics.light()
                voiceRecorder.cancelRecording()
            }) {
                Image(systemName: "trash")
                    .font(.system(size: 15, weight: .medium))
                    .frame(width: 38, height: 38)
                    .background(Color(white: 0.14))
                    .foregroundColor(.white)
                    .clipShape(Circle())
            }

            HStack(spacing: 8) {
                HStack(spacing: 2.5) {
                    ForEach(Array(voiceRecorder.meteringLevels.enumerated()), id: \.offset) { _, level in
                        Capsule()
                            .fill(Color.white)
                            .frame(width: 2.5, height: max(4, level * 26))
                    }
                }
                .frame(maxWidth: .infinity, minHeight: 28, maxHeight: 28, alignment: .center)
                .animation(.easeOut(duration: 0.08), value: voiceRecorder.meteringLevels)

                Text(String(format: "%d:%02d", voiceRecorder.recordingDuration / 60, voiceRecorder.recordingDuration % 60))
                    .font(.caption.monospacedDigit())
                    .foregroundColor(.white.opacity(0.9))
                    .frame(minWidth: 36, alignment: .trailing)
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 6)
            .background(Color(white: 0.12))
            .overlay(Capsule().stroke(Color.white.opacity(0.16), lineWidth: 1))
            .clipShape(Capsule())

            Button(action: {
                NexusHaptics.medium()
                if let b64 = voiceRecorder.stopAndGetBase64() {
                    let voiceItem = PendingAttachment(
                        base64: b64,
                        mimeType: "audio/mp4",
                        label: tr(api.appLanguage, "Nota de voz", "Voice note", "Sprachnotiz", "Note vocale", "Nota de voz", "Nota vocale"),
                        thumbnailData: nil
                    )
                    pendingAttachments = [voiceItem]
                    send()
                }
            }) {
                Image(systemName: "arrow.up")
                    .font(.system(size: 16, weight: .bold))
                    .frame(width: 38, height: 38)
                    .background(Color.white)
                    .foregroundColor(.black)
                    .clipShape(Circle())
            }
        }
        .padding(.horizontal)
        .padding(.vertical, 10)
        .background(Color.black)
    }

    private var chatInputBar: some View {
        let lang = api.appLanguage
        let isEmptyInput = inputText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && pendingAttachments.isEmpty
        return HStack(alignment: .bottom, spacing: 10) {
            Menu {
                Button(action: {
                    isInputFocused = false
                    NexusHaptics.light()
                    prepareAndOpenLiveVoice()
                }) {
                    Label(tr(lang, "Chat de voz en vivo", "Live voice chat", "Live-Sprachchat", "Chat vocal en direct", "Chat de voz ao vivo", "Chat vocale live"), systemImage: "waveform.circle")
                }
                Button(action: {
                    if api.canSendAttachment {
                        isInputFocused = false
                        DispatchQueue.main.asyncAfter(deadline: .now() + 0.16) {
                            showPhotoPicker = true
                        }
                    } else {
                        showAttachmentLimitAlert = true
                    }
                }) {
                    Label(tr(api.appLanguage, "Fotos y galería", "Photos & gallery", "Fotos & Galerie", "Photos & galerie", "Fotos e galeria", "Foto e galleria"), systemImage: "photo")
                }
                Button(action: {
                    if api.canSendAttachment {
                        isInputFocused = false
                        DispatchQueue.main.asyncAfter(deadline: .now() + 0.16) {
                            showFileImporter = true
                        }
                    } else {
                        showAttachmentLimitAlert = true
                    }
                }) {
                    Label(tr(api.appLanguage, "Documentos PDF y archivos", "PDF documents & files", "PDF-Dokumente & Dateien", "Documents PDF et fichiers", "Documentos PDF e arquivos", "Documenti PDF e file"), systemImage: "doc.fill")
                }
                if isProfessional || messages.count >= 2 {
                    Button(action: { generateRealSoapFromChat() }) {
                        Label(tr(lang, "Nota clínica SOAP", "Clinical SOAP note", "SOAP-Notiz", "Note SOAP", "Nota SOAP", "Nota SOAP"), systemImage: "doc.text")
                    }
                }
            } label: {
                Image(systemName: "plus")
                    .font(.system(size: 20, weight: .light))
                    .foregroundColor(.white.opacity(0.78))
                    .frame(width: 32, height: 38)
                    .contentShape(Rectangle())
            }
            .accessibilityLabel(tr(lang, "Adjuntar", "Attach", "Anhängen", "Joindre", "Anexar", "Allega"))

            TextField(
                "",
                text: $inputText,
                prompt: Text(tr(lang, "Escribe a \(brandTitle)...", "Message \(brandTitle)...", "Nachricht an \(brandTitle)...", "Écrivez à \(brandTitle)...", "Escreva para \(brandTitle)...", "Scrivi a \(brandTitle)..."))
                    .foregroundColor(Color.white.opacity(0.45)),
                axis: .vertical
            )
            .lineLimit(1...5)
            .focused($isInputFocused)
            .font(.system(size: 16))
            .foregroundColor(.white)
            .tint(.white)
            .padding(.vertical, 9)

            if isSending {
                Button(action: {
                    activeSendTask?.cancel()
                    activeSendTask = nil
                    isSending = false
                    streamingMessageId = nil
                    NexusHaptics.light()
                }) {
                    Image(systemName: "stop.fill")
                        .font(.system(size: 13, weight: .bold))
                        .frame(width: 38, height: 38)
                        .background(Color.white)
                        .foregroundColor(.black)
                        .clipShape(Circle())
                }
                .accessibilityLabel(tr(lang, "Detener respuesta", "Stop reply", "Antwort stoppen", "Arrêter", "Parar resposta", "Ferma risposta"))
            } else if isEmptyInput {
                HStack(spacing: 6) {
                    Button(action: {
                        isInputFocused = false
                        if api.canSendAttachment {
                            NexusHaptics.light()
                            speechPlayer.stop()
                            voiceRecorder.startRecording()
                        } else {
                            showAttachmentLimitAlert = true
                        }
                    }) {
                        Image(systemName: "mic")
                            .font(.system(size: 17, weight: .regular))
                            .foregroundColor(.white.opacity(0.68))
                            .frame(width: 34, height: 38)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(tr(lang, "Nota de voz", "Voice note", "Sprachnotiz", "Note vocale", "Nota de voz", "Nota vocale"))

                    Button(action: {
                        isInputFocused = false
                        NexusHaptics.medium()
                        NexusSoundEngine.shared.playSoftTap()
                        prepareAndOpenLiveVoice()
                    }) {
                        Image(systemName: "waveform")
                            .font(.system(size: 16, weight: .bold))
                            .frame(width: 38, height: 38)
                            .background(Color.white)
                            .foregroundColor(.black)
                            .clipShape(Circle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(tr(lang, "Iniciar Nexus Live", "Start Nexus Live", "Nexus Live starten", "Démarrer Nexus Live", "Iniciar Nexus Live", "Avvia Nexus Live"))
                }
            } else {
                Button(action: {
                    NexusSoundEngine.shared.playMessageSent()
                    send()
                }) {
                    Image(systemName: "arrow.up")
                        .font(.system(size: 16, weight: .bold))
                        .frame(width: 38, height: 38)
                        .background(Color.white)
                        .foregroundColor(.black)
                        .clipShape(Circle())
                }
                .accessibilityLabel(tr(lang, "Enviar", "Send", "Senden", "Envoyer", "Enviar", "Invia"))
            }
        }
        .padding(.leading, 14)
        .padding(.trailing, 6)
        .padding(.vertical, 5)
        .background(
            RoundedRectangle(cornerRadius: 26, style: .continuous)
                .fill(Color(white: 0.08))
        )
        .overlay(
            RoundedRectangle(cornerRadius: 26, style: .continuous)
                .stroke(Color.white.opacity(0.14), lineWidth: 1)
        )
        .padding(.horizontal, 14)
        .padding(.vertical, 10)
        .background(Color.black)
    }

    private func handlePickedPhotos(_ newItems: [PhotosPickerItem]) {
        guard !newItems.isEmpty else { return }
        let itemsToLoad = newItems
        let existingCount = pendingAttachments.count
        let totalAfter = existingCount + itemsToLoad.count
        let apiMaxDim: CGFloat = totalAfter > 4 ? 800 : 1024
        let apiQuality: CGFloat = totalAfter > 4 ? 0.65 : 0.72
        selectedPhotoItems = []
        Task {
            var loaded: [PendingAttachment] = []
            for (idx, item) in itemsToLoad.enumerated() {
                if let data = try? await item.loadTransferable(type: Data.self) {
                    if data.count > 10 * 1024 * 1024 {
                        await MainActor.run {
                            mediaErrorMessage = "Una imagen supera el límite de 10 MB."
                        }
                        continue
                    }
                    let thumbData = nexusCompressImageToData(data, maxDimension: 360, quality: 0.70)
                    let compressed = nexusCompressImageToBase64(data, maxDimension: apiMaxDim, quality: apiQuality)
                    loaded.append(
                        PendingAttachment(
                            base64: compressed,
                            mimeType: "image/jpeg",
                            label: "Foto \(existingCount + idx + 1)",
                            thumbnailData: thumbData
                        )
                    )
                }
            }
            if !loaded.isEmpty {
                await MainActor.run {
                    let remaining = max(0, 15 - pendingAttachments.count)
                    pendingAttachments.append(contentsOf: loaded.prefix(remaining))
                }
            }
        }
    }

    private func handleImportedFile(_ result: Result<URL, Error>) {
        if case .success(let url) = result {
            isLoadingFile = true
            Task.detached(priority: .userInitiated) {
                let granted = url.startAccessingSecurityScopedResource()
                defer {
                    if granted { url.stopAccessingSecurityScopedResource() }
                    Task { @MainActor in isLoadingFile = false }
                }
                do {
                    // NSFileCoordinator garantiza lectura confiable en iCloud Drive, Archivos, WhatsApp y Descargas
                    var coordError: NSError?
                    var loadedData: Data?
                    var readError: Error?
                    let coordinator = NSFileCoordinator()
                    coordinator.coordinate(readingItemAt: url, options: [], error: &coordError) { readableURL in
                        do {
                            loadedData = try Data(contentsOf: readableURL)
                        } catch {
                            readError = error
                        }
                    }
                    if let err = coordError ?? readError { throw err }
                    guard let data = loadedData else {
                        throw NSError(domain: "NexusFileImport", code: -1)
                    }
                    if data.count > 20 * 1024 * 1024 {
                        await MainActor.run {
                            mediaErrorMessage = "El archivo supera el límite de 20 MB."
                        }
                        return
                    }
                    let ext = url.pathExtension.lowercased()
                    let encoded: String
                    let mime: String
                    var thumb: Data? = nil
                    if ["jpg", "jpeg", "png", "heic", "webp"].contains(ext) {
                        thumb = nexusCompressImageToData(data, maxDimension: 360, quality: 0.72)
                        encoded = nexusCompressImageToBase64(data, maxDimension: 1280, quality: 0.78)
                        mime = "image/jpeg"
                    } else if ext == "m4a" || ext == "mp4" {
                        encoded = data.base64EncodedString()
                        mime = "audio/mp4"
                    } else if ext == "mp3" {
                        encoded = data.base64EncodedString()
                        mime = "audio/mpeg"
                    } else if ext == "wav" {
                        encoded = data.base64EncodedString()
                        mime = "audio/wav"
                    } else if ext == "aac" {
                        encoded = data.base64EncodedString()
                        mime = "audio/aac"
                    } else if ext == "ogg" {
                        encoded = data.base64EncodedString()
                        mime = "audio/ogg"
                    } else if ext == "pdf" {
                        encoded = data.base64EncodedString()
                        mime = "application/pdf"
                    } else if ext == "docx" {
                        encoded = data.base64EncodedString()
                        mime = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                    } else if ext == "xlsx" {
                        encoded = data.base64EncodedString()
                        mime = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                    } else if ext == "pptx" {
                        encoded = data.base64EncodedString()
                        mime = "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                    } else if ext == "json" {
                        encoded = data.base64EncodedString()
                        mime = "application/json"
                    } else if ext == "csv" {
                        encoded = data.base64EncodedString()
                        mime = "text/csv"
                    } else {
                        encoded = data.base64EncodedString()
                        mime = "text/plain"
                    }
                    let fileName = url.lastPathComponent
                    let kb = Double(data.count) / 1024.0
                    let sizeLabel = kb >= 1024.0 ? String(format: "%.1f MB", kb / 1024.0) : String(format: "%.0f KB", max(1.0, kb))
                    let newAttachment = PendingAttachment(base64: encoded, mimeType: mime, label: fileName, thumbnailData: thumb, fileSizeLabel: sizeLabel)
                    await MainActor.run {
                        if pendingAttachments.count >= 15 {
                            mediaErrorMessage = "Puedes adjuntar hasta 15 archivos por mensaje."
                        } else {
                            pendingAttachments.append(newAttachment)
                        }
                    }
                } catch {
                    await MainActor.run {
                        mediaErrorMessage = "No se pudo leer el archivo seleccionado."
                    }
                }
            }
        }
    }

    private func send() {
        let trimmed = inputText.trimmingCharacters(in: .whitespacesAndNewlines)
        let currentAttachments = pendingAttachments
        guard !trimmed.isEmpty || !currentAttachments.isEmpty else { return }
        if !currentAttachments.isEmpty {
            if !api.canSendAttachment {
                showAttachmentLimitAlert = true
                return
            }
            for _ in currentAttachments {
                api.recordAttachmentSent()
            }
        }
        isInputFocused = false

        let primary = currentAttachments.first
        let allImages = !currentAttachments.isEmpty && currentAttachments.allSatisfy { $0.isImage }
        let fallbackText: String = {
            guard let first = primary else { return "" }
            if first.isAudio {
                return "Escucha esta nota de voz y respóndeme con claridad."
            }
            if first.mimeType == "application/pdf" {
                return "Analiza este documento PDF: \(first.label)"
            }
            if allImages && currentAttachments.count > 1 {
                return "Analiza estas imágenes."
            }
            if first.isImage {
                return "Analiza esta imagen."
            }
            return "Analiza este archivo: \(first.label)"
        }()
        let userText = trimmed.isEmpty ? fallbackText : trimmed
        if NexusCrisisDetector.containsCrisisSignal(userText) {
            showCrisisBanner = true
        }
        let priorHistory: [[String: String]] = messages
            .filter { !$0.text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
            .suffix(12)
            .map { ["role": $0.isUser ? "user" : "assistant", "content": $0.text] }

        let thumbs = currentAttachments.compactMap { $0.thumbnailData }
        let displayTag: String? = {
            if currentAttachments.isEmpty { return nil }
            if currentAttachments.count == 1 { return primary?.label }
            return "\(currentAttachments.count) archivos adjuntos"
        }()

        messages.append(
            ChatBubbleItem(
                isUser: true,
                text: userText,
                hasImage: !currentAttachments.isEmpty,
                attachmentTag: displayTag,
                attachmentThumbnails: thumbs.isEmpty ? nil : thumbs,
                attachmentMimeType: primary?.mimeType
            )
        )
        syncCurrentMessagesToActiveThread(autoTitleCandidate: userText)
        inputText = ""
        pendingAttachments = []
        selectedPhotoItems = []
        isSending = true
        let apiAttachments = currentAttachments.map { (mimeType: $0.mimeType, data: $0.base64, name: $0.label) }
        activeSendTask?.cancel()
        activeSendTask = Task {
            let rawReply = await api.sendChatMessage(
                userText,
                history: priorHistory,
                isProfessional: isProfessional,
                imageBase64: primary?.base64,
                attachmentMimeType: primary?.mimeType ?? "image/jpeg",
                attachments: apiAttachments
            )
            if Task.isCancelled {
                await MainActor.run {
                    isSending = false
                    streamingMessageId = nil
                }
                return
            }
            let parsed = NexusAIActionParser.parseAndStrip(rawReply)
            let reply = parsed.cleanText
            if !parsed.actions.isEmpty {
                await MainActor.run { executeInAppActions(parsed.actions) }
            }
            let newItem = ChatBubbleItem(isUser: false, text: "", hasImage: false)
            await MainActor.run {
                isSending = false
                streamingMessageId = newItem.id
                messages.append(newItem)
            }
            // ChatGPT-style smooth word-by-word streaming without locking user scroll
            let words = reply.split(separator: " ", omittingEmptySubsequences: false).map(String.init)
            var built = ""
            let step = words.count > 160 ? 3 : 2
            var idx = 0
            while idx < words.count && !Task.isCancelled {
                let end = min(idx + step, words.count)
                let slice = words[idx..<end].joined(separator: " ")
                built = built.isEmpty ? slice : "\(built) \(slice)"
                idx = end
                let snapshot = built
                await MainActor.run {
                    if let pos = messages.firstIndex(where: { $0.id == newItem.id }) {
                        messages[pos] = ChatBubbleItem(id: newItem.id, isUser: false, text: snapshot, hasImage: false)
                    }
                }
                try? await Task.sleep(nanoseconds: 28_000_000)
            }
            await MainActor.run {
                if let pos = messages.firstIndex(where: { $0.id == newItem.id }) {
                    messages[pos] = ChatBubbleItem(id: newItem.id, isUser: false, text: reply, hasImage: false)
                }
                streamingMessageId = nil
                syncCurrentMessagesToActiveThread()
            }
        }
    }

    // MARK: - AI Tools (Actions, Thought Analysis, Real SOAP)

    private func showActionBanner(_ text: String) {
        actionNoticeBanner = text
        Task {
            try? await Task.sleep(nanoseconds: 3_500_000_000)
            await MainActor.run {
                if actionNoticeBanner == text { actionNoticeBanner = nil }
            }
        }
    }

    private func executeInAppActions(_ actions: [NexusAIAction]) {
        for act in actions {
            switch act {
            case .journal(let text):
                var saved: [JournalEntryItem] = []
                if let data = UserDefaults.standard.data(forKey: "nexus_journal_entries"),
                   let decoded = try? JSONDecoder().decode([JournalEntryItem].self, from: data) {
                    saved = decoded
                }
                saved.insert(JournalEntryItem(mood: "Nota IA", text: text), at: 0)
                if let encoded = try? JSONEncoder().encode(saved) {
                    UserDefaults.standard.set(encoded, forKey: "nexus_journal_entries")
                }
                NexusHaptics.success()
                showActionBanner(tr(api.appLanguage, "Guardado en tu diario.", "Saved to your journal.", "Im Tagebuch gespeichert.", "Enregistré dans le journal.", "Salvo no seu diário.", "Salvato nel diario."))
            case .habit(let title):
                let store = NexusHabitsStore.shared
                if let match = store.habits.first(where: { $0.title.lowercased().contains(title.lowercased()) }) {
                    if !store.isCompletedToday(match) { store.toggleToday(id: match.id) }
                } else {
                    store.addHabit(title: title, category: "bienestar")
                }
                NexusHaptics.success()
                showActionBanner(tr(api.appLanguage, "Hábito actualizado: \(title)", "Habit updated: \(title)", "Gewohnheit aktualisiert: \(title)", "Habitude mise à jour : \(title)", "Hábito atualizado: \(title)", "Abitudine aggiornata: \(title)"))
            case .reminder(let title, let hour, let minute):
                NexusSmartAlertManager.shared.scheduleHabitReminder(id: "ai_rem_\(hour)_\(minute)", title: title, hour: hour, minute: minute)
                let formatted = String(format: "%02d:%02d", hour, minute)
                showActionBanner(tr(api.appLanguage, "Recordatorio activo: \(title) (\(formatted))", "Reminder set: \(title) (\(formatted))", "Erinnerung aktiv: \(title)", "Rappel actif : \(title)", "Lembrete ativo: \(title)", "Promemoria attivo: \(title)"))
            case .breathe(let proto):
                showActionBanner(tr(api.appLanguage, "Respiración sugerida (\(proto)) en Bienestar.", "Suggested breathing (\(proto)) in Wellness.", "Atmung (\(proto)) in Wohlbefinden.", "Respiration (\(proto)) dans Bien-être.", "Respiração (\(proto)) em Bem-estar.", "Respirazione (\(proto)) in Benessere."))
            }
        }
    }

    private func analyzeThoughtsForText(_ text: String) {
        thoughtAnalysisText = ""
        isAnalyzingThoughts = true
        showThoughtAnalysisSheet = true
        Task {
            let (analysis, err) = await api.analyzeThoughts(text: text)
            await MainActor.run {
                isAnalyzingThoughts = false
                thoughtAnalysisText = analysis ?? err ?? tr(api.appLanguage, "No se pudo completar el análisis.", "Could not complete analysis.")
            }
        }
    }

    private func generateRealSoapFromChat() {
        let transcript = messages
            .filter { !$0.text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
            .suffix(24)
            .map { "\($0.isUser ? "Usuario" : api.aiAssistantName): \($0.text)" }
            .joined(separator: "\n")
        guard !transcript.isEmpty else {
            soapNoteText = tr(api.appLanguage, "Envía o graba al menos una conversación antes de generar la nota SOAP.", "Send or record at least one exchange before generating a SOAP note.")
            showSoapNoteSheet = true
            return
        }
        soapNoteText = ""
        isGeneratingSoap = true
        showSoapNoteSheet = true
        Task {
            let (soap, err) = await api.generateSoapNote(transcript: transcript)
            await MainActor.run {
                isGeneratingSoap = false
                soapNoteText = soap ?? err ?? tr(api.appLanguage, "No se pudo generar la nota SOAP.", "Could not generate SOAP note.")
            }
        }
    }

    // MARK: - Multi-Chat Helpers

    private func bootstrapThreadsIfNeeded() {
        guard threads.isEmpty else { return }
        let loaded = ChatThreadStore.loadThreads()
        let activeId = ChatThreadStore.loadActiveThreadId(from: loaded)
        threads = loaded
        activeThreadId = activeId
        messages = loaded.first(where: { $0.id == activeId })?.messages ?? []
    }

    @discardableResult
    private func startNewThread(isLive: Bool, customTitle: String? = nil) -> ChatThreadItem {
        let defaultName = isLive
            ? tr(api.appLanguage, "Sesión de voz", "Voice session", "Sprachsitzung", "Session vocale", "Sessão de voz", "Sessione vocale")
            : tr(api.appLanguage, "Nueva conversación", "New conversation", "Neues Gespräch", "Nouvelle conversation", "Nova conversa", "Nuova conversazione")
        let fresh = ChatThreadStore.createThread(title: customTitle ?? defaultName, isLive: isLive)
        threads.insert(fresh, at: 0)
        threads = ChatThreadStore.sorted(threads)
        activeThreadId = fresh.id
        messages = []
        streamingMessageId = nil
        ChatThreadStore.setActiveThreadId(fresh.id)
        ChatThreadStore.saveThreads(threads)
        return fresh
    }

    private func selectThread(_ id: UUID) {
        guard let target = threads.first(where: { $0.id == id }) else { return }
        activeThreadId = target.id
        messages = target.messages
        streamingMessageId = nil
        ChatThreadStore.setActiveThreadId(target.id)
    }

    private func renameThread(id: UUID, to newTitle: String) {
        let clean = newTitle.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty, let idx = threads.firstIndex(where: { $0.id == id }) else { return }
        threads[idx].title = String(clean.prefix(60))
        threads[idx].updatedAt = Date()
        threads = ChatThreadStore.sorted(threads)
        ChatThreadStore.saveThreads(threads)
    }

    private func togglePinThread(id: UUID) {
        guard let idx = threads.firstIndex(where: { $0.id == id }) else { return }
        threads[idx].isPinned.toggle()
        threads = ChatThreadStore.sorted(threads)
        ChatThreadStore.saveThreads(threads)
    }

    private func deleteThread(id: UUID) {
        threads.removeAll { $0.id == id }
        if threads.isEmpty {
            _ = startNewThread(isLive: false)
            return
        }
        if activeThreadId == id {
            let next = threads[0]
            activeThreadId = next.id
            messages = next.messages
            ChatThreadStore.setActiveThreadId(next.id)
        }
        ChatThreadStore.saveThreads(threads)
    }

    private func syncCurrentMessagesToActiveThread(threadIdOverride: UUID? = nil, autoTitleCandidate: String? = nil) {
        let targetId = threadIdOverride ?? activeThreadId
        if let idx = threads.firstIndex(where: { $0.id == targetId }) {
            threads[idx].messages = messages
            threads[idx].updatedAt = Date()
            if let cand = autoTitleCandidate?.trimmingCharacters(in: .whitespacesAndNewlines),
               !cand.isEmpty,
               ChatThreadStore.isDefaultTitle(threads[idx].title) {
                threads[idx].title = String(cand.prefix(38))
            }
            threads = ChatThreadStore.sorted(threads)
            ChatThreadStore.saveThreads(threads)
        } else {
            let fallback = startNewThread(isLive: false)
            if let idx = threads.firstIndex(where: { $0.id == fallback.id }) {
                threads[idx].messages = messages
                threads[idx].updatedAt = Date()
                ChatThreadStore.saveThreads(threads)
            }
        }
    }

    private func refineResponseWithDirective(_ directive: String) {
        inputText = directive
        send()
    }

    private func editAndResendLastUserMessage(_ newText: String) {
        let clean = newText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        if let lastIdx = messages.lastIndex(where: { $0.isUser }) {
            messages = Array(messages.prefix(lastIdx))
            persistCurrentThread()
        }
        inputText = clean
        send()
    }

    private func exportSingleMessageToPdf(_ rawText: String) {
        let clean = nexusStripMarkdownForWord(rawText)
        guard !clean.isEmpty else { return }
        let pageRect = CGRect(x: 0, y: 0, width: 595, height: 842)
        let renderer = UIGraphicsPDFRenderer(bounds: pageRect)
        let data = renderer.pdfData { ctx in
            ctx.beginPage()
            let titleAttrs: [NSAttributedString.Key: Any] = [.font: UIFont.boldSystemFont(ofSize: 15), .foregroundColor: UIColor.black]
            let subAttrs: [NSAttributedString.Key: Any] = [.font: UIFont.systemFont(ofSize: 9.5), .foregroundColor: UIColor.darkGray]
            let bodyAttrs: [NSAttributedString.Key: Any] = [.font: UIFont.systemFont(ofSize: 11), .foregroundColor: UIColor(white: 0.12, alpha: 1)]
            let df = DateFormatter(); df.dateStyle = .medium; df.timeStyle = .short
            ("Nexus — Documento / Caso Resuelto" as NSString).draw(at: CGPoint(x: 42, y: 40), withAttributes: titleAttrs)
            (df.string(from: Date()) as NSString).draw(at: CGPoint(x: 42, y: 60), withAttributes: subAttrs)
            var y: CGFloat = 86
            for para in clean.components(separatedBy: "\n") {
                let text = para.isEmpty ? " " : para
                let rect = (text as NSString).boundingRect(with: CGSize(width: 511, height: 6000), options: [.usesLineFragmentOrigin], attributes: bodyAttrs, context: nil)
                if y + rect.height > 790 {
                    ctx.beginPage()
                    y = 44
                }
                (text as NSString).draw(in: CGRect(x: 42, y: y, width: 511, height: rect.height + 4), withAttributes: bodyAttrs)
                y += rect.height + 6
            }
        }
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("Nexus_Trabajo_\(Int(Date().timeIntervalSince1970)).pdf")
        if (try? data.write(to: url)) != nil {
            let vc = UIActivityViewController(activityItems: [url], applicationActivities: nil)
            if let scene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
               let root = scene.windows.first?.rootViewController {
                root.present(vc, animated: true)
            }
        }
    }

    private func appendLiveSessionSummaryCard(threadId: UUID) {
        guard let idx = threads.firstIndex(where: { $0.id == threadId }) else { return }
        let recentTurns = threads[idx].messages.suffix(8).filter { !$0.text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
        guard recentTurns.count >= 2 else { return }
        let transcript = recentTurns.map { "\($0.isUser ? "Usuario" : "Nexus"): \($0.text)" }.joined(separator: "\n")
        Task {
            let summaryPrompt = "Genera una ficha breve y estructurada de resumen de esta sesión de voz en vivo (Respuestas o conclusiones clave, puntos importantes y próximos pasos). Sé claro y conciso:\n\n\(transcript)"
            let res = await api.sendChat(text: summaryPrompt, history: [], isProfessional: isProfessional)
            if let reply = res.reply?.trimmingCharacters(in: .whitespacesAndNewlines), !reply.isEmpty {
                await MainActor.run {
                    guard let curIdx = threads.firstIndex(where: { $0.id == threadId }) else { return }
                    let formatted = "**Resumen de sesión en vivo**\n\n\(reply)"
                    threads[curIdx].messages.append(ChatBubbleItem(isUser: false, text: formatted, hasImage: false))
                    threads[curIdx].updatedAt = Date()
                    if threadId == activeThreadId {
                        messages = threads[curIdx].messages
                    }
                    ChatThreadStore.saveThreads(threads)
                }
            }
        }
    }

    private func exportCurrentChatToPdf() {
        guard !messages.isEmpty else { return }
        let title = threads.first(where: { $0.id == activeThreadId })?.title ?? "Conversación Nexus"
        let pageRect = CGRect(x: 0, y: 0, width: 595, height: 842)
        let renderer = UIGraphicsPDFRenderer(bounds: pageRect)
        let data = renderer.pdfData { ctx in
            ctx.beginPage()
            var y: CGFloat = 44
            let headerAttrs: [NSAttributedString.Key: Any] = [.font: UIFont.boldSystemFont(ofSize: 16), .foregroundColor: UIColor.black]
            let subAttrs: [NSAttributedString.Key: Any] = [.font: UIFont.systemFont(ofSize: 10), .foregroundColor: UIColor.darkGray]
            let roleAttrs: [NSAttributedString.Key: Any] = [.font: UIFont.boldSystemFont(ofSize: 11), .foregroundColor: UIColor.black]
            let bodyAttrs: [NSAttributedString.Key: Any] = [.font: UIFont.systemFont(ofSize: 11), .foregroundColor: UIColor(white: 0.15, alpha: 1)]

            ("Ψ NEXUS STUDIOS · " + title).draw(in: CGRect(x: 40, y: y, width: 515, height: 24), withAttributes: headerAttrs)
            y += 22
            Date().formatted(date: .abbreviated, time: .shortened).draw(in: CGRect(x: 40, y: y, width: 515, height: 16), withAttributes: subAttrs)
            y += 26

            for m in messages {
                let speaker = m.isUser ? (api.currentUserName.isEmpty ? "Usuario" : api.currentUserName) : api.aiAssistantName
                let cleanBody = m.text.trimmingCharacters(in: .whitespacesAndNewlines)
                if cleanBody.isEmpty { continue }
                let rect = (cleanBody as NSString).boundingRect(with: CGSize(width: 515, height: 10000), options: [.usesLineFragmentOrigin, .usesFontLeading], attributes: bodyAttrs, context: nil)
                if y + rect.height + 28 > pageRect.height - 44 {
                    ctx.beginPage()
                    y = 44
                }
                speaker.draw(in: CGRect(x: 40, y: y, width: 515, height: 16), withAttributes: roleAttrs)
                y += 16
                cleanBody.draw(in: CGRect(x: 40, y: y, width: 515, height: rect.height + 4), withAttributes: bodyAttrs)
                y += rect.height + 16
            }
        }
        let fileURL = FileManager.default.temporaryDirectory.appendingPathComponent("Nexus-Chat.pdf")
        try? data.write(to: fileURL)
        DispatchQueue.main.async {
            guard let scene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
                  let root = scene.windows.first(where: { $0.isKeyWindow })?.rootViewController else { return }
            let vc = UIActivityViewController(activityItems: [fileURL], applicationActivities: nil)
            root.present(vc, animated: true)
        }
    }

    private func prepareAndOpenLiveVoice() {
        speechPlayer.stop()
        bootstrapThreadsIfNeeded()
        if let current = threads.first(where: { $0.id == activeThreadId }) {
            liveSessionThreadId = current.id
            liveInitialTitle = ChatThreadStore.isDefaultTitle(current.title)
                ? tr(api.appLanguage, "Sesión de voz", "Voice session", "Sprachsitzung", "Session vocale", "Sessão de voz", "Sessione vocale")
                : current.title
            liveInitialHistory = current.messages
                .filter { !$0.text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
                .suffix(10)
                .map { (role: $0.isUser ? "user" : "model", text: $0.text) }
        } else {
            let fresh = startNewThread(isLive: true)
            liveSessionThreadId = fresh.id
            liveInitialTitle = fresh.title
            liveInitialHistory = []
        }
        showAureaVoice = true
    }

    private func appendLiveTurn(threadId: UUID, userText: String, aiText: String) {
        guard let idx = threads.firstIndex(where: { $0.id == threadId }) else { return }
        let cleanUser = userText.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanAi = aiText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleanUser.isEmpty || !cleanAi.isEmpty else { return }

        threads[idx].isLiveSession = true
        if !cleanUser.isEmpty {
            threads[idx].messages.append(
                ChatBubbleItem(isUser: true, text: cleanUser, hasImage: false, attachmentTag: api.aiAssistantName, attachmentMimeType: "audio/live")
            )
            if ChatThreadStore.isDefaultTitle(threads[idx].title) {
                threads[idx].title = String(cleanUser.prefix(38))
            }
        }
        if !cleanAi.isEmpty {
            threads[idx].messages.append(
                ChatBubbleItem(isUser: false, text: cleanAi, hasImage: false, attachmentTag: api.aiAssistantName, attachmentMimeType: "audio/live")
            )
        }
        threads[idx].updatedAt = Date()
        if threadId == activeThreadId {
            messages = threads[idx].messages
        }
        threads = ChatThreadStore.sorted(threads)
        ChatThreadStore.saveThreads(threads)
    }
}

struct ChatThreadsSheetView: View {
    @EnvironmentObject var api: NexusAPIClient

    @Binding var threads: [ChatThreadItem]
    let activeThreadId: UUID
    let onSelect: (ChatThreadItem) -> Void
    let onNewChat: () -> Void
    let onNewLiveChat: (String) -> Void
    let onRename: (UUID, String) -> Void
    let onTogglePin: (UUID) -> Void
    let onDelete: (UUID) -> Void
    var onClose: () -> Void = {}

    @State private var searchText = ""
    @State private var renameTarget: ChatThreadItem? = nil
    @State private var renameDraft = ""
    @State private var deleteTarget: ChatThreadItem? = nil
    @State private var showNewLiveAlert = false
    @State private var newLiveTitleDraft = ""

    private var filteredThreads: [ChatThreadItem] {
        let q = searchText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !q.isEmpty else { return threads }
        return threads.filter { thread in
            thread.title.localizedCaseInsensitiveContains(q) ||
                thread.messages.contains { $0.text.localizedCaseInsensitiveContains(q) }
        }
    }

    private var groupedSections: [(title: String, items: [ChatThreadItem])] {
        let lang = api.appLanguage
        let cal = Calendar.current
        let now = Date()
        let pinned = filteredThreads.filter { $0.isPinned }
        let unpinned = filteredThreads.filter { !$0.isPinned }

        var today: [ChatThreadItem] = []
        var yesterday: [ChatThreadItem] = []
        var last7: [ChatThreadItem] = []
        var older: [ChatThreadItem] = []

        for item in unpinned {
            if cal.isDateInToday(item.updatedAt) {
                today.append(item)
            } else if cal.isDateInYesterday(item.updatedAt) {
                yesterday.append(item)
            } else if let days = cal.dateComponents([.day], from: item.updatedAt, to: now).day, days <= 7 {
                last7.append(item)
            } else {
                older.append(item)
            }
        }

        var result: [(String, [ChatThreadItem])] = []
        if !pinned.isEmpty { result.append((tr(lang, "Fijados", "Pinned", "Angepinnt", "Épinglés", "Fixados", "Fissati"), pinned)) }
        if !today.isEmpty { result.append((tr(lang, "Hoy", "Today", "Heute", "Aujourd'hui", "Hoje", "Oggi"), today)) }
        if !yesterday.isEmpty { result.append((tr(lang, "Ayer", "Yesterday", "Gestern", "Hier", "Ontem", "Ieri"), yesterday)) }
        if !last7.isEmpty { result.append((tr(lang, "Últimos 7 días", "Previous 7 days", "Letzte 7 Tage", "7 derniers jours", "Últimos 7 dias", "Ultimi 7 giorni"), last7)) }
        if !older.isEmpty { result.append((tr(lang, "Anteriores", "Older", "Älter", "Plus anciens", "Anteriores", "Precedenti"), older)) }
        return result
    }

    private func matchedSnippet(for thread: ChatThreadItem) -> String? {
        let q = searchText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !q.isEmpty else { return nil }
        guard let msg = thread.messages.first(where: { $0.text.localizedCaseInsensitiveContains(q) }) else {
            return nil
        }
        let clean = msg.text.replacingOccurrences(of: "\n", with: " ").trimmingCharacters(in: .whitespacesAndNewlines)
        return String(clean.prefix(70))
    }

    var body: some View {
        let lang = api.appLanguage
        VStack(spacing: 0) {
            // Cabecera del sidebar vertical limpia estilo Apple
            HStack(spacing: 10) {
                Text(tr(lang, "Conversaciones", "Conversations", "Unterhaltungen", "Conversations", "Conversas", "Conversazioni"))
                    .font(.system(size: 18, weight: .semibold))
                    .tracking(-0.2)
                    .foregroundColor(.white)
                Spacer()
                Button(action: {
                    NexusSoundEngine.shared.playSoftTap()
                    onClose()
                }) {
                    Image(systemName: "xmark")
                        .font(.system(size: 12.5, weight: .semibold))
                        .foregroundColor(.white.opacity(0.78))
                        .frame(width: 30, height: 30)
                        .background(Color.white.opacity(0.08))
                        .overlay(Circle().stroke(Color.white.opacity(0.10), lineWidth: 0.75))
                        .clipShape(Circle())
                }
                .buttonStyle(.plain)
            }
            .padding(.horizontal, 18)
            .padding(.top, 14)
            .padding(.bottom, 12)

            // Buscador estilo Apple pill
            HStack(spacing: 8) {
                Image(systemName: "magnifyingglass")
                    .font(.system(size: 13.5))
                    .foregroundColor(.white.opacity(0.42))
                TextField(
                    tr(lang, "Buscar conversaciones…", "Search conversations…", "Chats suchen…", "Rechercher…", "Buscar conversas…", "Cerca chat…"),
                    text: $searchText
                )
                .font(.system(size: 14))
                .foregroundColor(.white)
                .autocorrectionDisabled()
                if !searchText.isEmpty {
                    Button(action: { searchText = "" }) {
                        Image(systemName: "xmark.circle.fill")
                            .font(.system(size: 13.5))
                            .foregroundColor(.white.opacity(0.45))
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 10)
            .background(Color(red: 0.08, green: 0.08, blue: 0.095))
            .overlay(RoundedRectangle(cornerRadius: 13).stroke(Color.white.opacity(0.08), lineWidth: 0.75))
            .cornerRadius(13)
            .padding(.horizontal, 14)
            .padding(.bottom, 12)

            // Acciones principales estilo Apple: Nuevo chat + Nexus Live
            VStack(spacing: 8) {
                Button(action: {
                    NexusHaptics.light()
                    NexusSoundEngine.shared.playSoftTap()
                    onNewChat()
                }) {
                    HStack(spacing: 10) {
                        Image(systemName: "square.and.pencil")
                            .font(.system(size: 15, weight: .semibold))
                        Text(tr(lang, "Nuevo chat", "New chat", "Neuer Chat", "Nouveau chat", "Novo chat", "Nuova chat"))
                            .font(.system(size: 14.5, weight: .semibold))
                        Spacer()
                        Image(systemName: "plus")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundColor(.black.opacity(0.55))
                    }
                    .foregroundColor(.black)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 11.5)
                    .background(Color.white)
                    .cornerRadius(13)
                }
                .buttonStyle(.plain)

                Button(action: {
                    NexusHaptics.medium()
                    NexusSoundEngine.shared.playLiveConnect()
                    onNewLiveChat("")
                }) {
                    HStack(spacing: 11) {
                        ZStack {
                            Circle()
                                .fill(Color.white.opacity(0.12))
                                .frame(width: 32, height: 32)
                                .overlay(Circle().stroke(Color.white.opacity(0.22), lineWidth: 0.75))
                            Image(systemName: "waveform")
                                .font(.system(size: 14.5, weight: .semibold))
                                .foregroundColor(.white)
                        }
                        VStack(alignment: .leading, spacing: 1.5) {
                            HStack(spacing: 5) {
                                Text(tr(lang, "Voz en vivo", "Live Voice", "Live-Stimme", "Voix en direct", "Voz ao vivo", "Voce live"))
                                    .font(.system(size: 14, weight: .semibold))
                                    .foregroundColor(.white)
                                Circle()
                                    .fill(Color.white.opacity(0.85))
                                    .frame(width: 5.5, height: 5.5)
                            }
                            Text(tr(lang, "Conversación en tiempo real", "Real-time conversation", "Echtzeit-Gespräch", "Conversation en direct", "Conversa em tempo real", "Conversazione in tempo reale"))
                                .font(.system(size: 11.5))
                                .foregroundColor(.white.opacity(0.52))
                        }
                        Spacer()
                        Image(systemName: "chevron.right")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundColor(.white.opacity(0.38))
                    }
                    .padding(.horizontal, 12)
                    .padding(.vertical, 10)
                    .background(
                        LinearGradient(
                            colors: [Color(red: 0.10, green: 0.10, blue: 0.125), Color(red: 0.075, green: 0.075, blue: 0.09)],
                            startPoint: .leading,
                            endPoint: .trailing
                        )
                    )
                    .overlay(RoundedRectangle(cornerRadius: 13).stroke(Color.white.opacity(0.13), lineWidth: 0.8))
                    .cornerRadius(13)
                }
                .buttonStyle(.plain)
            }
            .padding(.horizontal, 14)
            .padding(.bottom, 12)

            Rectangle()
                .fill(Color.white.opacity(0.08))
                .frame(height: 1)

            // Lista vertical agrupada por fecha con menú ··· visible (Renombrar, Fijar, Eliminar)
            ScrollView(showsIndicators: false) {
                LazyVStack(alignment: .leading, spacing: 14) {
                    if groupedSections.isEmpty {
                        Text(tr(lang, "Sin conversaciones todavía.", "No conversations yet."))
                            .font(.caption)
                            .foregroundColor(.white.opacity(0.45))
                            .frame(maxWidth: .infinity, alignment: .center)
                            .padding(.top, 36)
                    } else {
                        ForEach(groupedSections, id: \.title) { section in
                            VStack(alignment: .leading, spacing: 4) {
                                Text(section.title.uppercased())
                                    .font(.system(size: 10.5, weight: .semibold))
                                    .tracking(0.8)
                                    .foregroundColor(.white.opacity(0.40))
                                    .padding(.horizontal, 16)
                                    .padding(.bottom, 2)

                                ForEach(section.items) { item in
                                    sidebarRow(item)
                                }
                            }
                        }
                    }
                }
                .padding(.vertical, 12)
            }

            Rectangle()
                .fill(Color.white.opacity(0.08))
                .frame(height: 1)

            // Pie de perfil estilo ChatGPT
            HStack(spacing: 10) {
                ZStack {
                    Circle()
                        .fill(Color.white.opacity(0.14))
                        .frame(width: 34, height: 34)
                    Text(String((api.currentUserName.isEmpty ? "N" : api.currentUserName).prefix(1)).uppercased())
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundColor(.white)
                }
                VStack(alignment: .leading, spacing: 1) {
                    Text(api.currentUserName.isEmpty ? tr(lang, "Mi cuenta", "My account") : api.currentUserName)
                        .font(.system(size: 13.5, weight: .semibold))
                        .foregroundColor(.white)
                        .lineLimit(1)
                    Text(api.isPremium
                         ? tr(lang, "Plan Profesional", "Professional Plan")
                         : tr(lang, "Plan Personal", "Personal Plan"))
                        .font(.system(size: 11))
                        .foregroundColor(.white.opacity(0.5))
                }
                Spacer()
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
        }
        .frame(maxHeight: .infinity)
        .background(Color(white: 0.055).ignoresSafeArea())
        .overlay(
            Rectangle()
                .fill(Color.white.opacity(0.10))
                .frame(width: 1),
            alignment: .trailing
        )
        .alert(tr(lang, "Renombrar conversación", "Rename conversation", "Chat umbenennen", "Renommer", "Renomear conversa", "Rinomina"), isPresented: Binding(
            get: { renameTarget != nil },
            set: { if !$0 { renameTarget = nil } }
        )) {
            TextField(tr(lang, "Nuevo nombre", "New name", "Neuer Name", "Nouveau nom", "Novo nome", "Nuovo nome"), text: $renameDraft)
            Button(tr(lang, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva")) {
                if let t = renameTarget {
                    onRename(t.id, renameDraft)
                }
                renameTarget = nil
            }
            Button(tr(lang, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), role: .cancel) { renameTarget = nil }
        }
        .alert(tr(lang, "¿Eliminar conversación?", "Delete conversation?", "Chat löschen?", "Supprimer la discussion ?", "Excluir conversa?", "Eliminare chat?"), isPresented: Binding(
            get: { deleteTarget != nil },
            set: { if !$0 { deleteTarget = nil } }
        )) {
            Button(tr(lang, "Eliminar", "Delete", "Löschen", "Supprimer", "Excluir", "Elimina"), role: .destructive) {
                if let t = deleteTarget {
                    NexusHaptics.light()
                    onDelete(t.id)
                }
                deleteTarget = nil
            }
            Button(tr(lang, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), role: .cancel) { deleteTarget = nil }
        } message: {
            Text(deleteTarget?.title ?? "")
        }
        .alert(tr(lang, "Nuevo chat de voz con \(api.aiAssistantName)", "New voice chat with \(api.aiAssistantName)", "Neuer Sprachchat mit \(api.aiAssistantName)", "Nouveau chat vocal", "Novo chat de voz", "Nuova chat vocale"), isPresented: $showNewLiveAlert) {
            TextField(tr(lang, "Nombre de la sesión (opcional)", "Session name (optional)", "Name (optional)", "Nom (facultatif)", "Nome (opcional)", "Nome (opzionale)"), text: $newLiveTitleDraft)
            Button(tr(lang, "Iniciar", "Start", "Starten", "Démarrer", "Iniciar", "Avvia")) {
                onNewLiveChat(newLiveTitleDraft)
            }
            Button(tr(lang, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), role: .cancel) {}
        }
    }

    @ViewBuilder
    private func sidebarRow(_ item: ChatThreadItem) -> some View {
        let lang = api.appLanguage
        let isActive = item.id == activeThreadId
        HStack(spacing: 10) {
            ZStack {
                RoundedRectangle(cornerRadius: 8)
                    .fill(isActive ? Color.white.opacity(0.14) : Color.white.opacity(0.05))
                    .frame(width: 28, height: 28)
                Image(systemName: item.isLiveSession ? "waveform" : "bubble.left")
                    .font(.system(size: 12.5, weight: .medium))
                    .foregroundColor(isActive ? .white : .white.opacity(0.52))
            }

            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 5) {
                    Text(item.title)
                        .font(.system(size: 14, weight: isActive ? .semibold : .regular))
                        .foregroundColor(isActive ? .white : .white.opacity(0.86))
                        .lineLimit(1)
                    if item.isPinned {
                        Image(systemName: "pin.fill")
                            .font(.system(size: 9))
                            .foregroundColor(.white.opacity(0.55))
                    }
                    if item.isLiveSession {
                        Text("LIVE")
                            .font(.system(size: 8.5, weight: .bold))
                            .padding(.horizontal, 4)
                            .padding(.vertical, 1.5)
                            .background(Color.white.opacity(0.14))
                            .foregroundColor(.white)
                            .cornerRadius(4)
                    }
                }
                if let snippet = matchedSnippet(for: item) {
                    Text("“\(snippet)”")
                        .font(.caption2)
                        .foregroundColor(.white.opacity(0.55))
                        .lineLimit(1)
                }
            }

            Spacer(minLength: 4)

            Menu {
                Button(action: {
                    renameTarget = item
                    renameDraft = item.title
                }) {
                    Label(tr(lang, "Renombrar", "Rename", "Umbenennen", "Renommer", "Renomear", "Rinomina"), systemImage: "pencil")
                }
                Button(action: { onTogglePin(item.id) }) {
                    Label(
                        item.isPinned ? tr(lang, "Desfijar", "Unpin") : tr(lang, "Fijar arriba", "Pin to top"),
                        systemImage: item.isPinned ? "pin.slash" : "pin"
                    )
                }
                Divider()
                Button(role: .destructive, action: {
                    deleteTarget = item
                }) {
                    Label(tr(lang, "Eliminar chat", "Delete chat", "Chat löschen", "Supprimer", "Excluir chat", "Elimina chat"), systemImage: "trash")
                }
            } label: {
                Image(systemName: "ellipsis")
                    .font(.system(size: 13, weight: .medium))
                    .foregroundColor(.white.opacity(0.52))
                    .frame(width: 30, height: 30)
                    .contentShape(Rectangle())
            }
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 9)
        .background(isActive ? Color.white.opacity(0.11) : Color.clear)
        .cornerRadius(10)
        .padding(.horizontal, 8)
        .contentShape(Rectangle())
        .onTapGesture {
            NexusHaptics.light()
            onSelect(item)
        }
        .contextMenu {
            Button(action: {
                renameTarget = item
                renameDraft = item.title
            }) {
                Label(tr(lang, "Renombrar", "Rename"), systemImage: "pencil")
            }
            Button(action: { onTogglePin(item.id) }) {
                Label(item.isPinned ? tr(lang, "Desfijar", "Unpin") : tr(lang, "Fijar", "Pin"), systemImage: item.isPinned ? "pin.slash" : "pin")
            }
            Button(role: .destructive, action: { deleteTarget = item }) {
                Label(tr(lang, "Eliminar chat", "Delete chat"), systemImage: "trash")
            }
        }
    }
}

struct ChatGptFadeInStreamTextIOS: View {
    let text: String

    private func buildFadeText() -> Text {
        let words = text.split(separator: " ", omittingEmptySubsequences: false).map(String.init)
        let total = words.count
        let fadeCount = min(5, total)
        let solidCount = max(0, total - fadeCount)

        let solidPart = words.prefix(solidCount).joined(separator: " ")
        let tailWords = Array(words.suffix(fadeCount))

        var composed = Text(solidPart.isEmpty ? "" : (tailWords.isEmpty ? solidPart : solidPart + " "))
            .foregroundColor(.white)

        for (offset, word) in tailWords.enumerated() {
            let posFromEnd = (tailWords.count - 1) - offset
            let alpha: Double = {
                switch posFromEnd {
                case 0: return 0.35
                case 1: return 0.58
                case 2: return 0.76
                case 3: return 0.90
                default: return 0.96
                }
            }()
            let sep = offset < tailWords.count - 1 ? " " : ""
            composed = composed + Text(word + sep).foregroundColor(Color.white.opacity(alpha))
        }
        return composed
    }

    var body: some View {
        buildFadeText()
            .font(.body)
            .animation(.easeOut(duration: 0.26), value: text)
    }
}

struct NexusSettingsView: View {
    @EnvironmentObject var api: NexusAPIClient
    @EnvironmentObject var faceID: FaceIDManager
    @Binding var isProfessional: Bool
    @Binding var showAuthSheet: Bool
    @Binding var showPlansSheet: Bool

    @State private var showLegalSheet = false
    @State private var showProfileSheet = false
    @State private var editName = ""
    @State private var editLicense = ""
    @State private var backupFileURL: URL? = nil
    @State private var dailyReminderEnabled = UserDefaults.standard.bool(forKey: "nexus_daily_reminder")
    @State private var smart4hRemindersEnabled = NexusSmart4HourNotificationManager.shared.isEnabled
    @State private var smartTestSent = false
    @State private var uiSoundsEnabled = NexusSoundEngine.shared.isEnabled
    @State private var profileAvatarPickerItem: PhotosPickerItem? = nil
    @State private var profileAvatarImage: UIImage? = NexusSettingsView.loadSavedAvatar()
    @State private var showClearAllChatsAlert = false
    @State private var showAiNameSheet = false
    @State private var editAiName = ""
    @State private var showClearMemoryAlert = false
    @State private var showMemoryEditorSheet = false
    @State private var adminTapCount = 0
    @State private var showAdminPrompt = false
    @State private var adminKeyInput = ""
    @State private var showAdminPanel = false
    @ObservedObject private var cloudSync = NexusCloudSyncManager.shared
    @ObservedObject private var healthKit = NexusHealthKitManager.shared
    @State private var syncStatusAlert: String? = nil
    @State private var showVerifyEmailSheet = false
    @State private var otpCodeInput = ""
    @State private var otpMessage = ""
    @State private var showDeleteAccountAlert = false
    @State private var deleteAccountPassword = ""

    var body: some View {
        NavigationStack {
            List {
                // Perfil profesional / personal editable (se usa en la firma de los PDFs)
                Section {
                    Button(action: {
                        editName = api.currentUserName
                        editLicense = api.currentUserLicense
                        showProfileSheet = true
                    }) {
                        HStack(spacing: 12) {
                            if let avatar = profileAvatarImage {
                                Image(uiImage: avatar)
                                    .resizable()
                                    .scaledToFill()
                                    .frame(width: 48, height: 48)
                                    .clipShape(Circle())
                                    .overlay(Circle().stroke(Color.white.opacity(0.25), lineWidth: 1))
                            } else {
                                Image(systemName: "person.crop.circle.fill")
                                    .font(.system(size: 42))
                                    .foregroundColor(.white)
                            }
                            VStack(alignment: .leading, spacing: 3) {
                                Text(api.currentUserName.isEmpty ? tr(api.appLanguage, "Usuario", "User", "Benutzer", "Utilisateur", "Usuário", "Utente") : api.currentUserName)
                                    .font(.headline)
                                    .foregroundColor(.white)
                                Text(api.currentUserLicense.isEmpty
                                     ? tr(api.appLanguage, "Editar foto, nombre y registro profesional", "Edit photo, name & professional ID", "Foto, Name & ID bearbeiten", "Modifier photo, nom et licence", "Editar foto, nome e registro", "Modifica foto, nome e albo")
                                     : "ID: \(api.currentUserLicense)")
                                    .font(.caption)
                                    .foregroundColor(.gray)
                            }
                            Spacer()
                            Image(systemName: "chevron.right").foregroundColor(.gray)
                        }
                        .padding(.vertical, 4)
                    }
                }

                Section(tr(api.appLanguage, "Cuenta y Suscripción", "Account & Subscription", "Konto & Tarif", "Compte & Abonnement", "Conta e Assinatura", "Account e Abbonamento")) {
                    Button(action: {
                        if api.currentUserEmail.isEmpty {
                            showAuthSheet = true
                        } else {
                            api.logout()
                            isProfessional = false
                        }
                    }) {
                        HStack {
                            Label(
                                api.currentUserEmail.isEmpty
                                    ? tr(api.appLanguage, "Iniciar sesión o crear cuenta", "Sign in or create account")
                                    : tr(api.appLanguage, "Cerrar sesión (\(api.currentUserEmail))", "Sign out (\(api.currentUserEmail))"),
                                systemImage: "person.circle"
                            )
                            Spacer()
                            Image(systemName: "chevron.right").foregroundColor(.gray)
                        }
                    }

                    Button(action: { showPlansSheet = true }) {
                        HStack {
                            Label(tr(api.appLanguage, "Suscripción y Planes", "Subscription & Plans"), systemImage: "crown")
                            Spacer()
                            Text(api.isPremium ? tr(api.appLanguage, "Plan Profesional", "Professional Plan", "Professioneller Tarif", "Forfait Professionnel", "Plano Profissional", "Piano Professionale") : tr(api.appLanguage, "Gratis · Personal", "Free · Personal", "Kostenlos · Persönlich", "Gratuit · Personnel", "Gratuito · Pessoal", "Gratuito · Personale"))
                                .font(.caption)
                                .foregroundColor(.gray)
                            Image(systemName: "chevron.right").foregroundColor(.gray)
                        }
                    }

                    Button(action: { faceID.isUnlocked = false }) {
                        Label(tr(api.appLanguage, "Bloquear con \(faceID.biometryLabel)", "Lock with \(faceID.biometryLabel)", "Sperren mit \(faceID.biometryLabel)", "Verrouiller avec \(faceID.biometryLabel)", "Bloquear com \(faceID.biometryLabel)", "Blocca con \(faceID.biometryLabel)"), systemImage: "faceid")
                    }
                }

                Section(tr(api.appLanguage, "Preferencias", "Preferences")) {
                    Button(action: {
                        editAiName = api.aiAssistantName
                        showAiNameSheet = true
                    }) {
                        HStack {
                            Label(tr(api.appLanguage, "Nombre de tu IA de voz", "Voice AI name", "Name deiner Sprach-KI", "Nom de votre IA vocale", "Nome da sua IA de voz", "Nome della tua IA vocale"), systemImage: "waveform.circle")
                            Spacer()
                            Text(api.aiAssistantName)
                                .font(.caption)
                                .foregroundColor(.gray)
                            Image(systemName: "chevron.right").foregroundColor(.gray)
                        }
                    }
                    Picker(tr(api.appLanguage, "Voz de tu IA", "AI Voice", "KI-Stimme", "Voix de l'IA", "Voz da IA", "Voce IA"), selection: $api.aiVoiceName) {
                        Text("Aoede · Cálida").tag("Aoede")
                        Text("Kore · Serena").tag("Kore")
                        Text("Leda · Suave").tag("Leda")
                        Text("Zephyr · Clara").tag("Zephyr")
                        Text("Puck · Ágil").tag("Puck")
                        Text("Fenrir · Grave").tag("Fenrir")
                        Text("Orus · Firme").tag("Orus")
                        Text("Charon · Profunda").tag("Charon")
                    }
                    Picker(tr(api.appLanguage, "Estilo de trato", "AI Style", "KI-Stil", "Style de l'IA", "Estilo da IA", "Stile IA"), selection: $api.aiStyle) {
                        Text(tr(api.appLanguage, "Cálido / Empático", "Warm / Empathetic")).tag("empathetic")
                        Text(tr(api.appLanguage, "Directo / Práctico", "Direct / Practical")).tag("practical")
                        Text(tr(api.appLanguage, "Analítico / Socrático", "Analytical / Socratic")).tag("analytical")
                        Text(tr(api.appLanguage, "Clínico profundo", "Deep clinical")).tag("clinical")
                    }
                    Button(action: { showMemoryEditorSheet = true }) {
                        HStack {
                            Label(tr(api.appLanguage, "Lo que tu IA recuerda", "What your AI remembers", "KI-Erinnerungen", "Ce que l'IA retient", "O que sua IA lembra", "Cosa ricorda l'IA"), systemImage: "brain")
                            Spacer()
                            Image(systemName: "chevron.right").foregroundColor(.gray)
                        }
                    }
                    Picker(tr(api.appLanguage, "Idioma", "Language"), selection: $api.appLanguage) {
                        Text("Español").tag("es")
                        Text("English").tag("en")
                        Text("Deutsch").tag("de")
                        Text("Français").tag("fr")
                        Text("Português").tag("pt")
                        Text("Italiano").tag("it")
                    }
                    Toggle(isOn: Binding(
                        get: { dailyReminderEnabled },
                        set: { newVal in
                            NexusNotificationManager.setDailyReminder(enabled: newVal) { finalState in
                                dailyReminderEnabled = finalState
                                if finalState { NexusHaptics.success() }
                            }
                        }
                    )) {
                        Label(tr(api.appLanguage, "Recordatorio diario (8:00 PM)", "Daily wellness reminder (8:00 PM)", "Tägliche Erinnerung (20:00)", "Rappel quotidien (20h00)", "Lembrete diário (20:00)", "Promemoria giornaliero (20:00)"), systemImage: "bell")
                    }
                    .tint(.white)
                }

                Section(tr(api.appLanguage, "Sincronización y Salud", "Cloud Sync & Health", "Cloud-Sync & Gesundheit", "Sync & Santé", "Sincronização e Saúde", "Sync e Salute")) {
                    Button(action: {
                        cloudSync.syncNow(api: api) { _, msg in
                            syncStatusAlert = msg
                        }
                    }) {
                        HStack {
                            Label(tr(api.appLanguage, "Sincronizar respaldo cifrado", "Sync encrypted backup", "Verschlüsseltes Backup sichern", "Synchroniser sauvegarde chiffrée", "Sincronizar backup criptografado", "Sincronizza backup cifrato"), systemImage: "icloud.and.arrow.up")
                            Spacer()
                            if cloudSync.isSyncing {
                                ProgressView().tint(.white).scaleEffect(0.75)
                            }
                        }
                    }
                    Button(action: {
                        cloudSync.restoreNow(api: api) { _, msg in
                            syncStatusAlert = msg
                        }
                    }) {
                        Label(tr(api.appLanguage, "Restaurar desde la nube", "Restore from cloud", "Aus der Cloud wiederherstellen", "Restaurer depuis le cloud", "Restaurar da nuvem", "Ripristina dal cloud"), systemImage: "icloud.and.arrow.down")
                    }
                    if healthKit.isAvailable {
                        Button(action: {
                            healthKit.requestAuthorizationAndRefresh()
                        }) {
                            HStack {
                                Label(tr(api.appLanguage, "Apple Salud (sueño, pulso, pasos)", "Apple Health (sleep, HR, steps)", "Apple Health (Schlaf, Puls, Schritte)", "Apple Santé (sommeil, FC, pas)", "Apple Saúde (sono, pulso, passos)", "Apple Salute (sonno, FC, passi)"), systemImage: "heart.fill")
                                Spacer()
                                Text(healthKit.isConnected ? tr(api.appLanguage, "Conectado", "Connected", "Verbunden", "Connecté", "Conectado", "Connesso") : tr(api.appLanguage, "Conectar", "Connect", "Verbinden", "Connecter", "Conectar", "Connetti"))
                                    .font(.caption)
                                    .foregroundColor(.gray)
                            }
                        }
                    }
                }

                Section(tr(api.appLanguage, "Notificaciones inteligentes", "Smart notifications", "Intelligente Mitteilungen", "Notifications intelligentes", "Notificações inteligentes", "Notifiche intelligenti")) {
                    Toggle(isOn: $smart4hRemindersEnabled) {
                        VStack(alignment: .leading, spacing: 2) {
                            Label(
                                tr(api.appLanguage, "Recordatorios cada 4 horas", "Every 4 hours reminders", "Alle 4 Stunden erinnern", "Rappels toutes les 4 h", "Lembretes a cada 4 horas", "Promemoria ogni 4 ore"),
                                systemImage: "bell.badge.fill"
                            )
                            Text(tr(api.appLanguage, "Sesiones pendientes, pausas de regulación y diario (08:00–20:00)", "Pending sessions, regulation pauses & journal (08:00–20:00)", "Offene Sitzungen, Pausen & Tagebuch (08:00–20:00)", "Séances en attente, pauses et journal (08:00–20:00)", "Sessões pendentes, pausas e diário (08:00–20:00)", "Sessioni in sospeso, pause e diario (08:00–20:00)"))
                                .font(.caption2)
                                .foregroundColor(.gray)
                        }
                    }
                    .tint(.white)
                    .onChange(of: smart4hRemindersEnabled) { _, newValue in
                        NexusSmart4HourNotificationManager.shared.setEnabled(newValue)
                    }

                    Toggle(isOn: $uiSoundsEnabled) {
                        VStack(alignment: .leading, spacing: 2) {
                            Label(
                                tr(api.appLanguage, "Sonidos estilo Apple", "Apple-style UI sounds"),
                                systemImage: "speaker.wave.2.fill"
                            )
                            Text(tr(api.appLanguage, "Intro al abrir la app, envío, respuestas y gestos", "App launch intro, messages, replies & gestures"))
                                .font(.caption2)
                                .foregroundColor(.gray)
                        }
                    }
                    .tint(.white)
                    .onChange(of: uiSoundsEnabled) { _, newValue in
                        NexusSoundEngine.shared.isEnabled = newValue
                        if newValue { NexusSoundEngine.shared.playSuccess() }
                    }

                    Button(action: {
                        NexusSmart4HourNotificationManager.shared.sendTestNotificationNow()
                        NexusSoundEngine.shared.playNotificationChime()
                        smartTestSent = true
                        DispatchQueue.main.asyncAfter(deadline: .now() + 3) { smartTestSent = false }
                    }) {
                        HStack {
                            Label(
                                smartTestSent
                                    ? tr(api.appLanguage, "Notificación enviada (llega en 2 s)", "Notification sent (arrives in 2 s)")
                                    : tr(api.appLanguage, "Probar notificación inteligente", "Test smart notification"),
                                systemImage: smartTestSent ? "checkmark.circle.fill" : "paperplane"
                            )
                            .foregroundColor(.white)
                            Spacer()
                        }
                    }
                }

                Section(tr(api.appLanguage, "Privacidad y Legal", "Privacy & Legal", "Datenschutz & Rechtliches", "Confidentialité & Légal", "Privacidade e Legal", "Privacy e Legale")) {
                    if !api.currentUserEmail.isEmpty {
                        Button(action: {
                            otpCodeInput = ""
                            otpMessage = ""
                            showVerifyEmailSheet = true
                        }) {
                            HStack {
                                Label(
                                    api.emailVerified
                                        ? tr(api.appLanguage, "Correo verificado", "Email verified", "E-Mail bestätigt", "E-mail vérifié", "E-mail verificado", "Email verificata")
                                        : tr(api.appLanguage, "Verificar correo (código OTP)", "Verify email (OTP code)", "E-Mail bestätigen (OTP)", "Vérifier l'e-mail (OTP)", "Verificar e-mail (OTP)", "Verifica email (OTP)"),
                                    systemImage: api.emailVerified ? "checkmark.seal.fill" : "envelope.badge"
                                )
                                Spacer()
                                Image(systemName: "chevron.right").foregroundColor(.gray)
                            }
                        }
                    }
                    if let url = backupFileURL {
                        ShareLink(item: url) {
                            Label(tr(api.appLanguage, "Compartir respaldo JSON generado", "Share generated JSON backup", "JSON-Backup teilen", "Partager la sauvegarde JSON", "Compartilhar backup JSON", "Condividi backup JSON"), systemImage: "square.and.arrow.up")
                                .foregroundColor(.white)
                        }
                    } else {
                        Button(action: exportLocalBackup) {
                            Label(tr(api.appLanguage, "Exportar respaldo de datos (JSON)", "Export data backup (JSON)", "Daten-Backup exportieren (JSON)", "Exporter la sauvegarde (JSON)", "Exportar backup de dados (JSON)", "Esporta backup dati (JSON)"), systemImage: "arrow.down.doc")
                                .foregroundColor(.white)
                        }
                    }
                    Button(action: { showClearAllChatsAlert = true }) {
                        Label(tr(api.appLanguage, "Borrar historial de chats", "Clear chat history", "Chatverlauf löschen", "Effacer l'historique", "Limpar histórico de chats", "Cancella cronologia chat"), systemImage: "trash")
                            .foregroundColor(.white)
                    }
                    Button(action: { showClearMemoryAlert = true }) {
                        Label(tr(api.appLanguage, "Borrar memoria de la IA", "Clear AI memory", "KI-Speicher löschen", "Effacer la mémoire IA", "Limpar memória da IA", "Cancella memoria IA"), systemImage: "brain.head.profile")
                            .foregroundColor(.white)
                    }
                    Button(action: { showLegalSheet = true }) {
                        HStack {
                            Label(tr(api.appLanguage, "Términos, privacidad y aviso clínico", "Terms, privacy & clinical notice", "Bedingungen, Datenschutz & Hinweis", "Conditions, confidentialité et avis", "Termos, privacidade e aviso clínico", "Termini, privacy e avviso clinico"), systemImage: "doc.text.magnifyingglass")
                            Spacer()
                            Image(systemName: "chevron.right").foregroundColor(.gray)
                        }
                    }
                    if !api.currentUserEmail.isEmpty {
                        Button(role: .destructive, action: {
                            deleteAccountPassword = ""
                            showDeleteAccountAlert = true
                        }) {
                            Label(tr(api.appLanguage, "Eliminar mi cuenta y datos", "Delete my account & data", "Konto & Daten löschen", "Supprimer mon compte", "Excluir minha conta e dados", "Elimina account e dati"), systemImage: "person.crop.circle.badge.xmark")
                                .foregroundColor(.white)
                        }
                    }
                }

                Section {
                    Text("Nexus Studios · Creado y desarrollado por Jhon Arias · \(tr(api.appLanguage, "Versión", "Version", "Version", "Version", "Versão", "Versione")) \((Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String) ?? "2.1.0")")
                        .font(.caption)
                        .foregroundColor(.gray)
                        .onTapGesture {
                            adminTapCount += 1
                            if adminTapCount >= 5 {
                                adminTapCount = 0
                                showAdminPrompt = true
                            }
                        }
                }
            }
            .scrollContentBackground(.hidden)
            .background(Color.black)
            .navigationTitle(tr(api.appLanguage, "Ajustes", "Settings"))
            .alert(tr(api.appLanguage, "Acceso Administrador", "Admin Access", "Admin-Zugang", "Accès administrateur", "Acesso Administrador", "Accesso Admin"), isPresented: $showAdminPrompt) {
                SecureField(tr(api.appLanguage, "Clave de administrador", "Admin key", "Admin-Schlüssel", "Clé administrateur", "Chave de administrador", "Chiave admin"), text: $adminKeyInput)
                Button(tr(api.appLanguage, "Entrar", "Sign in", "Anmelden", "Entrer", "Entrar", "Accedi")) {
                    if !adminKeyInput.trimmingCharacters(in: .whitespaces).isEmpty {
                        showAdminPanel = true
                    }
                }
                Button(tr(api.appLanguage, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), role: .cancel) {}
            }
            .sheet(isPresented: $showAdminPanel) {
                NexusAdminPaymentsView(adminKey: adminKeyInput.trimmingCharacters(in: .whitespaces))
            }
            .sheet(isPresented: $showMemoryEditorSheet) {
                NexusEditableMemorySheet()
            }
            .sheet(isPresented: $showProfileSheet) {
                NavigationStack {
                    Form {
                        Section(tr(api.appLanguage, "Foto de perfil", "Profile photo")) {
                            HStack(spacing: 16) {
                                if let avatar = profileAvatarImage {
                                    Image(uiImage: avatar)
                                        .resizable()
                                        .scaledToFill()
                                        .frame(width: 68, height: 68)
                                        .clipShape(Circle())
                                        .overlay(Circle().stroke(Color.white.opacity(0.3), lineWidth: 1))
                                } else {
                                    Image(systemName: "person.crop.circle.fill")
                                        .font(.system(size: 60))
                                        .foregroundColor(.gray)
                                }
                                VStack(alignment: .leading, spacing: 8) {
                                    PhotosPicker(selection: $profileAvatarPickerItem, matching: .images) {
                                        Label(
                                            tr(api.appLanguage, "Cargar foto de perfil", "Upload profile photo"),
                                            systemImage: "photo.on.rectangle.angled"
                                        )
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundColor(.white)
                                    }
                                    if profileAvatarImage != nil {
                                        Button(role: .destructive) {
                                            NexusSettingsView.deleteSavedAvatar()
                                            profileAvatarImage = nil
                                        } label: {
                                            Text(tr(api.appLanguage, "Quitar foto", "Remove photo"))
                                                .font(.caption)
                                        }
                                    }
                                }
                            }
                            .padding(.vertical, 4)
                        }
                        Section(tr(api.appLanguage, "Datos personales y profesionales", "Personal & professional info", "Persönliche & berufliche Daten", "Données personnelles et pro", "Dados pessoais e profissionais", "Dati personali e professionali")) {
                            TextField(tr(api.appLanguage, "Nombre completo", "Full name", "Vollständiger Name", "Nom complet", "Nome completo", "Nome completo"), text: $editName)
                            TextField(tr(api.appLanguage, "Cédula / Registro profesional (para firma PDF)", "License / Professional ID (for PDF signature)", "Berufsausweis / ID (für PDF)", "Licence / ID pro (pour PDF)", "Registro profissional / ID (para PDF)", "Albo / ID professionale (per PDF)"), text: $editLicense)
                        }
                        Section {
                            Text(tr(api.appLanguage, "Estos datos aparecen automáticamente en el bloque de firma de tus informes clínicos PDF.", "This info appears automatically on the signature block of your clinical PDF reports."))
                                .font(.caption)
                                .foregroundColor(.gray)
                        }
                    }
                    .onChange(of: profileAvatarPickerItem) { _, newItem in
                        guard let newItem else { return }
                        Task {
                            if let data = try? await newItem.loadTransferable(type: Data.self),
                               let img = UIImage(data: data) {
                                NexusSettingsView.saveAvatarImage(img)
                                await MainActor.run {
                                    profileAvatarImage = img
                                    NexusSoundEngine.shared.playSuccess()
                                }
                            }
                        }
                    }
                    .navigationTitle(tr(api.appLanguage, "Perfil", "Profile", "Profil", "Profil", "Perfil", "Profilo"))
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button(tr(api.appLanguage, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla")) { showProfileSheet = false }
                        }
                        ToolbarItem(placement: .confirmationAction) {
                            Button(tr(api.appLanguage, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva")) {
                                api.currentUserName = editName.trimmingCharacters(in: .whitespacesAndNewlines)
                                api.currentUserLicense = editLicense.trimmingCharacters(in: .whitespacesAndNewlines)
                                NexusSoundEngine.shared.playSuccess()
                                showProfileSheet = false
                            }
                            .fontWeight(.bold)
                        }
                    }
                }
            }
            .alert(tr(api.appLanguage, "Nombre de tu IA de voz", "Voice AI name", "Name deiner Sprach-KI", "Nom de votre IA vocale", "Nome da sua IA de voz", "Nome della tua IA vocale"), isPresented: $showAiNameSheet) {
                TextField(tr(api.appLanguage, "Ej. Sofía, Elena, Áurea", "E.g. Sofia, Elena, Áurea", "Z.B. Sofia, Elena", "Ex. Sofia, Elena", "Ex. Sofia, Elena", "Es. Sofia, Elena"), text: $editAiName)
                Button(tr(api.appLanguage, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva")) {
                    let clean = editAiName.trimmingCharacters(in: .whitespacesAndNewlines)
                    if !clean.isEmpty {
                        api.aiAssistantName = String(clean.prefix(32))
                    }
                }
                Button(tr(api.appLanguage, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), role: .cancel) {}
            }
            .alert(tr(api.appLanguage, "¿Borrar memoria de la IA?", "Clear AI memory?", "KI-Speicher löschen?", "Effacer la mémoire IA ?", "Limpar memória da IA?", "Cancellare la memoria IA?"), isPresented: $showClearMemoryAlert) {
                Button(tr(api.appLanguage, "Borrar", "Delete", "Löschen", "Supprimer", "Excluir", "Elimina"), role: .destructive) {
                    NexusMemoryStore.clearAll()
                    NexusHaptics.success()
                }
                Button(tr(api.appLanguage, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), role: .cancel) {}
            }
            .alert(tr(api.appLanguage, "¿Borrar historial de chats?", "Clear chat history?", "Chatverlauf löschen?", "Effacer l'historique ?", "Limpar histórico?", "Cancellare la cronologia?"), isPresented: $showClearAllChatsAlert) {
                Button(tr(api.appLanguage, "Borrar", "Delete", "Löschen", "Supprimer", "Excluir", "Elimina"), role: .destructive) {
                    _ = ChatThreadStore.clearAll()
                    NotificationCenter.default.post(name: .nexusClearChatHistory, object: nil)
                }
                Button(tr(api.appLanguage, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), role: .cancel) {}
            }
            .alert(tr(api.appLanguage, "Sincronización en la nube", "Cloud Sync", "Cloud-Sync", "Sync cloud", "Sincronização", "Sync cloud"), isPresented: Binding(
                get: { syncStatusAlert != nil },
                set: { if !$0 { syncStatusAlert = nil } }
            )) {
                Button("OK", role: .cancel) { syncStatusAlert = nil }
            } message: {
                Text(syncStatusAlert ?? "")
            }
            .alert(tr(api.appLanguage, "Eliminar cuenta permanentemente", "Delete account permanently", "Konto dauerhaft löschen", "Supprimer définitivement", "Excluir conta permanentemente", "Elimina account definitivamente"), isPresented: $showDeleteAccountAlert) {
                SecureField(tr(api.appLanguage, "Contraseña actual", "Current password", "Aktuelles Passwort", "Mot de passe actuel", "Senha atual", "Password attuale"), text: $deleteAccountPassword)
                Button(tr(api.appLanguage, "Eliminar", "Delete", "Löschen", "Supprimer", "Excluir", "Elimina"), role: .destructive) {
                    let pwd = deleteAccountPassword
                    Task {
                        let res = await api.deleteAccount(password: pwd)
                        await MainActor.run {
                            syncStatusAlert = res.message
                            if res.ok {
                                isProfessional = false
                                NotificationCenter.default.post(name: .nexusClearChatHistory, object: nil)
                            }
                        }
                    }
                }
                Button(tr(api.appLanguage, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), role: .cancel) {}
            } message: {
                Text(tr(api.appLanguage, "Esta acción elimina tu cuenta, chats, respaldos y datos locales sin posibilidad de recuperación.", "This permanently deletes your account, chats, backups and local data.", "Dies löscht Ihr Konto, Chats und Backups dauerhaft.", "Cela supprime définitivement votre compte, vos chats et sauvegardes.", "Isto exclui permanentemente sua conta, chats e backups.", "Questo elimina definitivamente account, chat e backup."))
            }
            .sheet(isPresented: $showVerifyEmailSheet) {
                NavigationStack {
                    Form {
                        Section(tr(api.appLanguage, "Verificar correo", "Verify email", "E-Mail bestätigen", "Vérifier l'e-mail", "Verificar e-mail", "Verifica email")) {
                            Text(api.currentUserEmail).font(.footnote).foregroundColor(.gray)
                            Button(tr(api.appLanguage, "Solicitar código de 6 dígitos", "Request 6-digit code", "6-stelligen Code anfordern", "Demander le code", "Solicitar código", "Richiedi codice")) {
                                Task {
                                    let res = await api.requestEmailVerification(email: api.currentUserEmail)
                                    await MainActor.run {
                                        otpMessage = res.message
                                        if let hint = res.hint { otpCodeInput = hint }
                                    }
                                }
                            }
                            TextField(tr(api.appLanguage, "Código de 6 dígitos", "6-digit code", "6-stelliger Code", "Code à 6 chiffres", "Código de 6 dígitos", "Codice a 6 cifre"), text: $otpCodeInput)
                                .keyboardType(.numberPad)
                            Button(tr(api.appLanguage, "Confirmar código", "Confirm code", "Code bestätigen", "Confirmer le code", "Confirmar código", "Conferma codice")) {
                                Task {
                                    let res = await api.confirmEmailVerification(email: api.currentUserEmail, code: otpCodeInput)
                                    await MainActor.run {
                                        otpMessage = res.message
                                        if res.ok { showVerifyEmailSheet = false }
                                    }
                                }
                            }
                            .fontWeight(.bold)
                            if !otpMessage.isEmpty {
                                Text(otpMessage).font(.caption).foregroundColor(.white)
                            }
                        }
                    }
                    .navigationTitle(tr(api.appLanguage, "Verificación", "Verification", "Bestätigung", "Vérification", "Verificação", "Verifica"))
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button(tr(api.appLanguage, "Cerrar", "Close", "Schließen", "Fermer", "Fechar", "Chiudi")) { showVerifyEmailSheet = false }
                        }
                    }
                }
            }
            .sheet(isPresented: $showLegalSheet) {
                NavigationStack {
                    ScrollView {
                        VStack(alignment: .leading, spacing: 14) {
                            Text("Nexus Studios · Asistencia Psicológica Inteligente")
                                .font(.title3.weight(.bold)).foregroundColor(.white)
                            Text("Creador y desarrollador oficial: Jhon Arias. Marco ético alineado con principios deontológicos de la psicología moderna (APA).")
                                .font(.caption).foregroundColor(.gray)

                            Text("1. Naturaleza y propósito del servicio").font(.headline).foregroundColor(.white)
                            Text("Nexus (incluyendo sus asistentes de voz y texto como Nexus y Áurea) es una plataforma tecnológica diseñada por Jhon Arias para brindar asistencia psicológica inteligente, psicoeducación basada en evidencia (TCC, ACT, DBT, EFT, Terapia Sistémica y Apego), acompañamiento reflexivo y herramientas de organización para estudiantes y profesionales de la psicología.")
                                .font(.subheadline).foregroundColor(.gray)

                            Text("2. De qué SÍ se hace cargo Nexus").font(.headline).foregroundColor(.white)
                            Text("• Privacidad y seguridad: tus diarios, expedientes y respaldos locales se protegen con cifrado y biometría; los datos de cuenta y continuidad en la nube se resguardan bajo retención controlada de hasta 6 meses con eliminación automática.\n• Acompañamiento reflexivo basado en evidencia: ofrecer escucha activa, psicoeducación, escalas orientativas (PHQ-9, GAD-7, etc.) y herramientas de documentación clínica.\n• Transparencia comercial: respetar las cuotas diarias (25 mensajes/día en Plan Personal; 100 mensajes/día en Plan Profesional, contando texto y notas de voz) y tarifas claras ($15/mes o $170/año).\n• Protocolo de orientación en crisis: activar rutas de contención y líneas de ayuda de emergencia cuando se detecten señales de riesgo vital.")
                                .font(.subheadline).foregroundColor(.gray)

                            Text("3. De qué NO se hace cargo Nexus (Límites clínicos y legales)").font(.headline).foregroundColor(.white)
                            Text("• No sustituye psicoterapia presencial, diagnóstico médico/psiquiátrico definitivo ni prescripción farmacológica.\n• No es un servicio de emergencias 24/7: ante ideación suicida activa, autolesiones graves, psicosis aguda o peligro inminente, debes acudir inmediatamente a urgencias o a las líneas de emergencia de tu país.\n• Responsabilidad del profesional: en el Plan Profesional (grabadora clínica, notas SOAP, expedientes y consentimientos), el psicólogo o estudiante supervisado es el único responsable ético, clínico y legal del diagnóstico, consentimiento informado del paciente y tratamiento.\n• Decisiones personales: cada usuario es responsable de las decisiones afectivas, laborales, legales o financieras que tome tras interactuar con la plataforma.\n• Naturaleza de la IA: aunque Nexus verifica internamente sus respuestas, los sistemas de IA pueden presentar imprecisiones; toda información clínica crítica debe contrastarse con criterio profesional humano.")
                                .font(.subheadline).foregroundColor(.gray)

                            Text("4. Notificaciones y propiedad intelectual").font(.headline).foregroundColor(.white)
                            Text("Las notificaciones inteligentes cada 4 horas (08:00–20:00) son opcionales y configurables desde Ajustes. Todos los derechos de diseño, arquitectura y marca de Nexus Studios pertenecen a su creador y desarrollador, Jhon Arias.")
                                .font(.subheadline).foregroundColor(.gray)
                        }
                        .padding()
                    }
                    .background(Color.black)
                    .navigationTitle(tr(api.appLanguage, "Información legal", "Legal info", "Rechtliches", "Informations légales", "Informações legais", "Info legali"))
                    .toolbar {
                        ToolbarItem(placement: .confirmationAction) {
                            Button(tr(api.appLanguage, "Cerrar", "Close", "Schließen", "Fermer", "Fechar", "Chiudi")) { showLegalSheet = false }
                        }
                    }
                }
            }
        }
    }

    private static var avatarFileURL: URL {
        FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("nexus_profile_avatar.jpg")
    }

    private static func loadSavedAvatar() -> UIImage? {
        guard let data = try? Data(contentsOf: avatarFileURL) else { return nil }
        return UIImage(data: data)
    }

    private static func saveAvatarImage(_ image: UIImage) {
        let maxDim: CGFloat = 512
        let scale = min(1.0, maxDim / max(image.size.width, image.size.height))
        let targetSize = CGSize(width: image.size.width * scale, height: image.size.height * scale)
        let renderer = UIGraphicsImageRenderer(size: targetSize)
        let resized = renderer.image { _ in image.draw(in: CGRect(origin: .zero, size: targetSize)) }
        if let jpeg = resized.jpegData(compressionQuality: 0.85) {
            try? jpeg.write(to: avatarFileURL, options: .atomic)
        }
    }

    private static func deleteSavedAvatar() {
        try? FileManager.default.removeItem(at: avatarFileURL)
    }

    private func exportLocalBackup() {
        let payload: [String: Any] = [
            "app": "Nexus iOS",
            "version": (Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String) ?? "1.0.1",
            "exportedAt": ISO8601DateFormatter().string(from: Date()),
            "profile": [
                "name": api.currentUserName,
                "email": api.currentUserEmail,
                "license": api.currentUserLicense
            ],
            "chatThreadsCount": ChatThreadStore.loadThreads().count,
            "memoryInsightsCount": NexusMemoryStore.load().count,
            "patientsCount": NexusClinicalStore.loadPatients().count,
            "scaleResultsCount": NexusClinicalStore.loadScaleResults().count
        ]
        if let data = try? JSONSerialization.data(withJSONObject: payload, options: [.prettyPrinted]) {
            let url = FileManager.default.temporaryDirectory.appendingPathComponent("Nexus_Backup_iOS.json")
            try? data.write(to: url)
            backupFileURL = url
            NexusHaptics.success()
        }
    }
}

struct NexusAuthView: View {
    @EnvironmentObject var api: NexusAPIClient
    @Environment(\.dismiss) var dismiss

    @State private var isRegister = false
    @State private var name = ""
    @State private var email = ""
    @State private var password = ""
    @State private var status = ""
    @State private var isLoading = false
    @State private var showResetSheet = false
    @State private var resetVerified = false
    @State private var resetEmail = ""
    @State private var resetNewPassword = ""
    @State private var resetStatus = ""
    @State private var googleCoordinator = NexusGoogleAuthCoordinator()

    private func startGoogleSignIn() {
        guard let url = api.googleOAuthStartURL else {
            status = "URL de Google inválida."
            return
        }
        isLoading = true
        status = ""
        NexusHaptics.light()
        googleCoordinator.start(url: url, callbackScheme: "nexusstudios") { callbackURL, err in
            Task {
                if let cb = callbackURL {
                    let res = await api.applyGoogleOAuthCallback(url: cb)
                    await MainActor.run {
                        isLoading = false
                        if res.0 {
                            NexusHaptics.success()
                            dismiss()
                        } else {
                            status = res.1
                        }
                    }
                } else {
                    await MainActor.run {
                        isLoading = false
                        if let err = err as? ASWebAuthenticationSessionError, err.code == .canceledLogin {
                            status = ""
                        } else if let err = err {
                            status = err.localizedDescription
                        }
                    }
                }
            }
        }
    }

    private func authenticateFaceIDForReset() {
        let context = LAContext()
        context.localizedFallbackTitle = tr(api.appLanguage, "Usar código", "Use passcode", "Code verwenden", "Utiliser le code", "Usar código", "Usa codice")
        var err: NSError?
        let reason = tr(api.appLanguage, "Confirma con Face ID para cambiar tu contraseña de Nexus.", "Confirm with Face ID to change your Nexus password.", "Mit Face ID bestätigen, um dein Passwort zu ändern.", "Confirmez avec Face ID pour changer votre mot de passe.", "Confirme com Face ID para alterar sua senha.", "Conferma con Face ID per cambiare la password.")
        if context.canEvaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, error: &err) {
            context.evaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, localizedReason: reason) { success, authError in
                DispatchQueue.main.async {
                    if success {
                        resetVerified = true
                        resetStatus = ""
                    } else if let laErr = authError as? LAError,
                              laErr.code == .userFallback || laErr.code == .biometryLockout {
                        self.authenticatePasscodeForReset()
                    } else {
                        resetStatus = tr(api.appLanguage, "No se pudo verificar con Face ID. Intenta nuevamente.", "Could not verify with Face ID. Please try again.", "Face ID-Prüfung fehlgeschlagen. Bitte erneut versuchen.", "Impossible de vérifier avec Face ID. Réessayez.", "Não foi possível verificar com Face ID. Tente novamente.", "Impossibile verificare con Face ID. Riprova.")
                    }
                }
            }
        } else {
            authenticatePasscodeForReset()
        }
    }

    private func authenticatePasscodeForReset() {
        let context = LAContext()
        var err: NSError?
        if context.canEvaluatePolicy(.deviceOwnerAuthentication, error: &err) {
            context.evaluatePolicy(.deviceOwnerAuthentication, localizedReason: tr(api.appLanguage, "Confirma con tu código del iPhone para cambiar tu contraseña de Nexus.", "Confirm with your iPhone passcode to change your Nexus password.", "Mit iPhone-Code bestätigen, um dein Passwort zu ändern.", "Confirmez avec le code iPhone pour changer votre mot de passe.", "Confirme com o código do iPhone para alterar sua senha.", "Conferma con il codice iPhone per cambiare la password.")) { success, _ in
                DispatchQueue.main.async {
                    if success {
                        resetVerified = true
                        resetStatus = ""
                    } else {
                        resetStatus = tr(api.appLanguage, "No se pudo verificar tu identidad. Intenta nuevamente.", "Could not verify your identity. Please try again.", "Identität konnte nicht bestätigt werden.", "Impossible de vérifier votre identité.", "Não foi possível verificar sua identidade.", "Impossibile verificare la tua identità.")
                    }
                }
            }
        } else {
            resetStatus = tr(api.appLanguage, "Activa Face ID o un código en tu iPhone para cambiar tu contraseña.", "Enable Face ID or a passcode on your iPhone to change your password.", "Aktiviere Face ID oder einen Code auf deinem iPhone.", "Activez Face ID ou un code sur votre iPhone.", "Ative o Face ID ou um código no seu iPhone.", "Attiva Face ID o un codice sul tuo iPhone.")
        }
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Button(action: startGoogleSignIn) {
                        HStack(spacing: 10) {
                            Spacer()
                            Image(systemName: "g.circle.fill")
                                .font(.system(size: 19, weight: .semibold))
                            Text(tr(api.appLanguage, "Continuar con Google", "Continue with Google", "Mit Google fortfahren", "Continuer avec Google", "Continuar com o Google", "Continua con Google"))
                                .font(.system(size: 15.5, weight: .semibold))
                            Spacer()
                        }
                        .foregroundColor(.black)
                        .padding(.vertical, 6)
                    }
                    .disabled(isLoading)
                    .listRowBackground(Color.white)
                } footer: {
                    Text(tr(api.appLanguage, "Crea tu cuenta o inicia sesión al instante con Google, o usa tu correo manualmente abajo.", "Create or sign in instantly with Google, or use email manually below."))
                        .font(.caption2)
                        .foregroundColor(.white.opacity(0.45))
                }

                Section {
                Picker(tr(api.appLanguage, "Modo", "Mode", "Modus", "Mode", "Modo", "Modalità"), selection: $isRegister) {
                    Text(tr(api.appLanguage, "Iniciar sesión", "Sign in", "Anmelden", "Connexion", "Entrar", "Accedi")).tag(false)
                    Text(tr(api.appLanguage, "Crear cuenta", "Create account", "Konto erstellen", "Créer un compte", "Criar conta", "Crea account")).tag(true)
                }
                .pickerStyle(.segmented)

                if isRegister {
                    TextField(tr(api.appLanguage, "Nombre completo", "Full name", "Vollständiger Name", "Nom complet", "Nome completo", "Nome completo"), text: $name)
                }
                TextField(tr(api.appLanguage, "Correo electrónico", "Email", "E-Mail", "E-mail", "E-mail", "E-mail"), text: $email)
                    .keyboardType(.emailAddress)
                    .autocapitalization(.none)
                SecureField(tr(api.appLanguage, "Contraseña", "Password", "Passwort", "Mot de passe", "Senha", "Password"), text: $password)

                if !isRegister {
                    Button(action: {
                        resetEmail = email
                        resetNewPassword = ""
                        resetStatus = ""
                        resetVerified = false
                        showResetSheet = true
                        DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) {
                            authenticateFaceIDForReset()
                        }
                    }) {
                        Label(tr(api.appLanguage, "¿Olvidaste tu contraseña? Cambiar con Face ID", "Forgot password? Reset with Face ID", "Passwort vergessen? Mit Face ID zurücksetzen", "Mot de passe oublié ? Réinitialiser avec Face ID", "Esqueceu a senha? Redefinir com Face ID", "Password dimenticata? Reimposta con Face ID"), systemImage: "faceid")
                            .font(.caption)
                            .foregroundColor(.gray)
                    }
                }

                if !status.isEmpty {
                    Text(status).foregroundColor(.red).font(.caption)
                }

                Button(isLoading ? tr(api.appLanguage, "Conectando...", "Connecting...", "Verbinde...", "Connexion...", "Conectando...", "Connessione...") : (isRegister ? tr(api.appLanguage, "Crear cuenta", "Create account", "Konto erstellen", "Créer un compte", "Criar conta", "Crea account") : tr(api.appLanguage, "Iniciar sesión", "Sign in", "Anmelden", "Connexion", "Entrar", "Accedi"))) {
                    isLoading = true
                    Task {
                        let res = isRegister
                            ? await api.register(name: name, email: email, password: password, role: "personal")
                            : await api.login(email: email, password: password)
                        await MainActor.run {
                            isLoading = false
                            if res.0 { dismiss() } else { status = res.1 }
                        }
                    }
                }
                .disabled(isLoading)
                .fontWeight(.bold)
                }
            }
            .navigationTitle(isRegister ? tr(api.appLanguage, "Crear cuenta", "Create account", "Konto erstellen", "Créer un compte", "Criar conta", "Crea account") : tr(api.appLanguage, "Iniciar sesión", "Sign in", "Anmelden", "Connexion", "Entrar", "Accedi"))
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(tr(api.appLanguage, "Cerrar", "Close", "Schließen", "Fermer", "Fechar", "Chiudi")) { dismiss() }
                }
            }
            .sheet(isPresented: $showResetSheet) {
                NavigationStack {
                    Form {
                        if !resetVerified {
                            Text(tr(api.appLanguage, "Verifica tu identidad con Face ID o el código de tu iPhone para cambiar tu contraseña.", "Verify your identity with Face ID or your iPhone passcode to change your password.", "Bestätige deine Identität mit Face ID oder iPhone-Code.", "Vérifiez votre identité avec Face ID ou votre code iPhone.", "Verifique sua identidade com Face ID ou código do iPhone.", "Verifica la tua identità con Face ID o codice iPhone."))
                                .font(.caption)
                                .foregroundColor(.gray)
                            Button(action: authenticateFaceIDForReset) {
                                Label(tr(api.appLanguage, "Verificar con Face ID", "Verify with Face ID", "Mit Face ID prüfen", "Vérifier avec Face ID", "Verificar com Face ID", "Verifica con Face ID"), systemImage: "faceid")
                                    .fontWeight(.bold)
                            }
                        } else {
                            TextField(tr(api.appLanguage, "Correo electrónico", "Email", "E-Mail", "E-mail", "E-mail", "E-mail"), text: $resetEmail)
                                .keyboardType(.emailAddress)
                                .autocapitalization(.none)
                            SecureField(tr(api.appLanguage, "Nueva contraseña (mín. 6 caracteres)", "New password (min. 6 characters)", "Neues Passwort (min. 6 Zeichen)", "Nouveau mot de passe (min. 6 car.)", "Nova senha (mín. 6 caracteres)", "Nuova password (min. 6 car.)"), text: $resetNewPassword)
                            Button(tr(api.appLanguage, "Guardar nueva contraseña", "Save new password", "Neues Passwort speichern", "Enregistrer le mot de passe", "Salvar nova senha", "Salva nuova password")) {
                                isLoading = true
                                Task {
                                    let res = await api.resetPassword(email: resetEmail, newPassword: resetNewPassword)
                                    await MainActor.run {
                                        isLoading = false
                                        if res.0 {
                                            showResetSheet = false
                                            dismiss()
                                        } else {
                                            resetStatus = res.1
                                        }
                                    }
                                }
                            }
                            .disabled(isLoading)
                            .fontWeight(.bold)
                        }
                        if !resetStatus.isEmpty {
                            Text(resetStatus).font(.caption).foregroundColor(.red)
                        }
                    }
                    .navigationTitle(tr(api.appLanguage, "Cambiar contraseña", "Reset password", "Passwort ändern", "Changer le mot de passe", "Alterar senha", "Cambia password"))
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button(tr(api.appLanguage, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla")) { showResetSheet = false }
                        }
                    }
                }
            }
        }
    }
}

final class NexusGoogleAuthCoordinator: NSObject, ASWebAuthenticationPresentationContextProviding {
    private var authSession: ASWebAuthenticationSession?

    func start(url: URL, callbackScheme: String, completion: @escaping (URL?, Error?) -> Void) {
        let session = ASWebAuthenticationSession(url: url, callbackURLScheme: callbackScheme) { [weak self] callbackURL, error in
            self?.authSession = nil
            completion(callbackURL, error)
        }
        session.presentationContextProvider = self
        session.prefersEphemeralWebBrowserSession = false
        self.authSession = session
        session.start()
    }

    func presentationAnchor(for session: ASWebAuthenticationSession) -> ASPresentationAnchor {
        UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .flatMap { $0.windows }
            .first(where: { $0.isKeyWindow }) ?? ASPresentationAnchor()
    }
}

/// Panel editable de memoria y expedientes de mediación a 2 voces.
struct NexusEditableMemorySheet: View {
    @EnvironmentObject var api: NexusAPIClient
    @Environment(\.dismiss) private var dismiss
    @State private var memories: [MemoryInsightItem] = NexusMemoryStore.load()
    @State private var dossiers: [RelationshipCaseDossier] = RelationshipCaseDossierStore.loadAll()
    @State private var newMemoryText = ""
    @State private var newCategory = "nota"
    @State private var editingItem: MemoryInsightItem? = nil
    @State private var editText = ""

    var body: some View {
        NavigationStack {
            List {
                Section(tr(api.appLanguage, "Añadir recuerdo", "Add memory", "Erinnerung hinzufügen", "Ajouter un souvenir", "Adicionar memória", "Aggiungi ricordo")) {
                    TextField(tr(api.appLanguage, "Ej. Me ayuda caminar al sentirme ansioso", "E.g. Walking helps my anxiety"), text: $newMemoryText)
                    Button(tr(api.appLanguage, "Guardar recuerdo", "Save memory")) {
                        let clean = newMemoryText.trimmingCharacters(in: .whitespacesAndNewlines)
                        guard !clean.isEmpty else { return }
                        NexusMemoryStore.addInsight(category: newCategory, content: clean)
                        newMemoryText = ""
                        memories = NexusMemoryStore.load()
                        NexusHaptics.success()
                    }
                    .foregroundColor(.white)
                    .fontWeight(.bold)
                }

                if !dossiers.isEmpty {
                    Section(tr(api.appLanguage, "Expedientes de mediación (2 voces)", "2-voice mediation dossiers")) {
                        ForEach(dossiers) { doc in
                            VStack(alignment: .leading, spacing: 4) {
                                Text("\(doc.otherPersonName) · \(doc.relationship)")
                                    .font(.subheadline.bold())
                                    .foregroundColor(.white)
                                Text(doc.summary)
                                    .font(.caption)
                                    .foregroundColor(.white.opacity(0.75))
                            }
                            .swipeActions {
                                Button(role: .destructive) {
                                    RelationshipCaseDossierStore.delete(id: doc.id)
                                    dossiers = RelationshipCaseDossierStore.loadAll()
                                } label: {
                                    Label(tr(api.appLanguage, "Borrar", "Delete"), systemImage: "trash")
                                }
                            }
                        }
                    }
                }

                Section(tr(api.appLanguage, "Recuerdos guardados (\(memories.count))", "Saved memories (\(memories.count))")) {
                    if memories.isEmpty {
                        Text(tr(api.appLanguage, "Aún no hay recuerdos guardados.", "No saved memories yet."))
                            .font(.caption)
                            .foregroundColor(.gray)
                    } else {
                        ForEach(memories) { item in
                            VStack(alignment: .leading, spacing: 3) {
                                Text(item.category.uppercased())
                                    .font(.caption2.bold())
                                    .foregroundColor(.gray)
                                Text(item.content)
                                    .font(.footnote)
                                    .foregroundColor(.white)
                            }
                            .contentShape(Rectangle())
                            .onTapGesture {
                                editingItem = item
                                editText = item.content
                            }
                            .swipeActions {
                                Button(role: .destructive) {
                                    NexusMemoryStore.delete(id: item.id)
                                    memories = NexusMemoryStore.load()
                                } label: {
                                    Label(tr(api.appLanguage, "Borrar", "Delete"), systemImage: "trash")
                                }
                            }
                        }
                    }
                }
            }
            .scrollContentBackground(.hidden)
            .background(Color.black)
            .navigationTitle(tr(api.appLanguage, "Memoria de tu IA", "AI Memory"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(tr(api.appLanguage, "Cerrar", "Close")) { dismiss() }
                        .foregroundColor(.white)
                }
            }
            .alert(tr(api.appLanguage, "Editar recuerdo", "Edit memory"), isPresented: Binding(
                get: { editingItem != nil },
                set: { if !$0 { editingItem = nil } }
            )) {
                TextField("", text: $editText)
                Button(tr(api.appLanguage, "Guardar", "Save")) {
                    if let target = editingItem {
                        NexusMemoryStore.update(id: target.id, category: target.category, content: editText)
                        memories = NexusMemoryStore.load()
                    }
                    editingItem = nil
                }
                Button(tr(api.appLanguage, "Cancelar", "Cancel"), role: .cancel) { editingItem = nil }
            }
        }
        .preferredColorScheme(.dark)
    }
}
