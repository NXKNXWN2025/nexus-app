import SwiftUI
import PhotosUI
import UniformTypeIdentifiers
import LocalAuthentication

struct PendingAttachment: Identifiable {
    let id: UUID
    let base64: String
    let mimeType: String
    let label: String
    let thumbnailData: Data?

    init(id: UUID = UUID(), base64: String, mimeType: String, label: String, thumbnailData: Data? = nil) {
        self.id = id
        self.base64 = base64
        self.mimeType = mimeType
        self.label = label
        self.thumbnailData = thumbnailData
    }

    var isImage: Bool { mimeType.lowercased().hasPrefix("image/") }
    var isAudio: Bool { mimeType.lowercased().hasPrefix("audio/") }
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

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()

            if showSplash {
                NexusSplashView {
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
                TabView(selection: $selectedTab) {
                    NexusChatView(
                        isProfessional: $isProfessionalMode,
                        pendingPrompt: $pendingChatPrompt,
                        onRequestProfessionalUpgrade: { showDeluxePaywall = true }
                    )
                    .tabItem {
                        Label(isProfessionalMode ? "Copiloto" : "Nexus", systemImage: "bubble.left.and.bubble.right")
                    }
                    .tag(0)

                    if isProfessionalMode && api.isPremium {
                        NexusProWorkspaceView()
                            .tabItem {
                                Label("Suite Pro", systemImage: "cross.case")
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
                .simultaneousGesture(
                    DragGesture(minimumDistance: 24, coordinateSpace: .local)
                        .onEnded { value in
                            if selectedTab > 0 &&
                                value.startLocation.x < 44 &&
                                value.translation.width > 70 &&
                                abs(value.translation.height) < 55 {
                                NexusHaptics.light()
                                withAnimation(.interactiveSpring()) {
                                    selectedTab = 0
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
                }
            }
        }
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
                .accessibilityLabel("Desbloquear con \(faceID.biometryLabel)")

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
                Text("Usar código")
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

struct NexusChatView: View {
    @EnvironmentObject var api: NexusAPIClient
    @Binding var isProfessional: Bool
    @Binding var pendingPrompt: String?
    var onRequestProfessionalUpgrade: () -> Void

    @State private var messages: [ChatBubbleItem] = ChatHistoryStore.load()
    @State private var inputText: String = ""
    @State private var isSending: Bool = false
    @State private var streamingMessageId: UUID? = nil
    @State private var selectedPhotoItems: [PhotosPickerItem] = []
    @State private var showPhotoPicker = false
    @State private var showFileImporter = false
    @State private var showClearConfirm = false
    @State private var showAttachmentLimitAlert = false
    @State private var showAureaVoice = false
    @State private var mediaErrorMessage: String? = nil
    @State private var pendingAttachments: [PendingAttachment] = []
    @FocusState private var isInputFocused: Bool
    @StateObject private var voiceRecorder = VoiceNoteRecorder()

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
                // Barra superior limpia: Personal vs Profesional (Deluxe) + cuota diaria
                HStack {
                    HStack(spacing: 4) {
                        Button("Personal") {
                            isProfessional = false
                        }
                        .font(.caption.bold())
                        .padding(.horizontal, 12)
                        .padding(.vertical, 6)
                        .background(!isProfessional ? Color.white : Color.clear)
                        .foregroundColor(!isProfessional ? .black : .gray)
                        .cornerRadius(12)

                        Button(action: {
                            if api.isPremium {
                                isProfessional = true
                            } else {
                                onRequestProfessionalUpgrade()
                            }
                        }) {
                            HStack(spacing: 4) {
                                Text("Profesional")
                                if !api.isPremium {
                                    Image(systemName: "lock.fill").font(.system(size: 9))
                                }
                            }
                            .font(.caption.bold())
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .background(isProfessional ? Color.white : Color.clear)
                            .foregroundColor(isProfessional ? .black : .gray)
                            .cornerRadius(12)
                        }
                    }
                    .padding(3)
                    .background(Color(white: 0.1))
                    .cornerRadius(14)

                    Spacer()

                    Text("\(api.dailyUsed)/\(api.dailyLimit) hoy")
                        .font(.caption2.monospacedDigit())
                        .foregroundColor(.gray)
                }
                .padding(.horizontal)
                .padding(.vertical, 8)

                Divider().background(Color(white: 0.16))

                ScrollViewReader { proxy in
                    ScrollView {
                        LazyVStack(alignment: .leading, spacing: 12) {
                        if messages.isEmpty {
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

                                VStack(spacing: 8) {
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

                        ForEach(messages) { msg in
                            HStack {
                                if msg.isUser { Spacer(minLength: 40) }
                                VStack(alignment: .leading, spacing: 6) {
                                    if let thumbs = msg.attachmentThumbnails, !thumbs.isEmpty {
                                        if thumbs.count == 1, let uiImg = UIImage(data: thumbs[0]) {
                                            Image(uiImage: uiImg)
                                                .resizable()
                                                .scaledToFit()
                                                .frame(maxWidth: 240, maxHeight: 240)
                                                .cornerRadius(12)
                                        } else if thumbs.count >= 5 {
                                            LazyVGrid(
                                                columns: [
                                                    GridItem(.fixed(76), spacing: 5),
                                                    GridItem(.fixed(76), spacing: 5),
                                                    GridItem(.fixed(76), spacing: 5)
                                                ],
                                                spacing: 5
                                            ) {
                                                ForEach(Array(thumbs.enumerated()), id: \.offset) { _, data in
                                                    if let uiImg = UIImage(data: data) {
                                                        Image(uiImage: uiImg)
                                                            .resizable()
                                                            .scaledToFill()
                                                            .frame(width: 76, height: 76)
                                                            .clipped()
                                                            .cornerRadius(8)
                                                    }
                                                }
                                            }
                                        } else {
                                            LazyVGrid(
                                                columns: [GridItem(.fixed(110), spacing: 6), GridItem(.fixed(110), spacing: 6)],
                                                spacing: 6
                                            ) {
                                                ForEach(Array(thumbs.enumerated()), id: \.offset) { _, data in
                                                    if let uiImg = UIImage(data: data) {
                                                        Image(uiImage: uiImg)
                                                            .resizable()
                                                            .scaledToFill()
                                                            .frame(width: 110, height: 110)
                                                            .clipped()
                                                            .cornerRadius(10)
                                                    }
                                                }
                                            }
                                        }
                                    } else if msg.hasImage {
                                        let lowerTag = (msg.attachmentTag ?? "").lowercased()
                                        let lowerMime = (msg.attachmentMimeType ?? "").lowercased()
                                        let isVoice = lowerTag.contains("voz") || lowerMime.hasPrefix("audio/")
                                        let isDoc = lowerMime == "application/pdf" || lowerTag.hasSuffix(".pdf") || lowerTag.hasSuffix(".txt")
                                        Label(
                                            msg.attachmentTag ?? tr(api.appLanguage, "Archivo adjunto", "Attachment", "Anhang", "Pièce jointe", "Anexo", "Allegato"),
                                            systemImage: isVoice ? "waveform" : (isDoc ? "doc.fill" : "paperclip")
                                        )
                                        .font(.caption.bold())
                                        .foregroundColor(msg.isUser ? .black.opacity(0.8) : .gray)
                                    }
                                    let isRedundantCaption = msg.isUser && msg.hasImage && (
                                        msg.text == "Analiza esta imagen." ||
                                        msg.text == "Analiza estas imágenes." ||
                                        msg.text == "Nota de voz" ||
                                        msg.text.hasPrefix("Escucha esta nota de voz")
                                    )
                                    if !isRedundantCaption {
                                        if streamingMessageId == msg.id {
                                            ChatGptFadeInStreamTextIOS(text: msg.text)
                                        } else {
                                            Text(msg.text)
                                                .font(.body)
                                                .foregroundColor(msg.isUser ? .black : .white)
                                                .textSelection(.enabled)
                                        }
                                    }
                                }
                                .padding(.horizontal, 14)
                                .padding(.vertical, 10)
                                .background(msg.isUser ? Color.white : Color(white: 0.12))
                                .cornerRadius(16)
                                .contextMenu {
                                    Button(action: {
                                        UIPasteboard.general.string = msg.text
                                        NexusHaptics.light()
                                    }) {
                                        Label(tr(api.appLanguage, "Copiar mensaje", "Copy message", "Kopieren", "Copier", "Copiar", "Copia"), systemImage: "doc.on.doc")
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
                                }
                                if !msg.isUser { Spacer(minLength: 30) }
                            }
                        }

                        if isSending {
                            HStack(spacing: 8) {
                                ProgressView().tint(.white)
                                Text("Nexus está respondiendo...")
                                    .font(.caption)
                                    .foregroundColor(.gray)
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
                        withAnimation(.easeOut(duration: 0.2)) {
                            proxy.scrollTo("chat_bottom", anchor: .bottom)
                        }
                    }
                }
                }

                if !pendingAttachments.isEmpty && !voiceRecorder.isRecording {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 10) {
                            ForEach(pendingAttachments) { item in
                                ZStack(alignment: .topTrailing) {
                                    if let thumbData = item.thumbnailData, let uiImg = UIImage(data: thumbData) {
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
                                        VStack(alignment: .leading, spacing: 6) {
                                            Image(systemName: item.isAudio ? "waveform" : "doc.fill")
                                                .font(.system(size: 18, weight: .medium))
                                                .foregroundColor(.white)
                                            Text(item.label)
                                                .font(.caption2)
                                                .foregroundColor(.white.opacity(0.85))
                                                .lineLimit(1)
                                                .truncationMode(.middle)
                                        }
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 8)
                                        .frame(width: 118, height: 64, alignment: .leading)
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
                        }
                        .padding(.horizontal)
                        .padding(.vertical, 6)
                    }
                    .background(Color.black)
                }

                if voiceRecorder.isRecording {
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
                        .overlay(
                            Capsule()
                                .stroke(Color.white.opacity(0.16), lineWidth: 1)
                        )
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
                } else {
                    HStack(spacing: 8) {
                        Menu {
                            Button(action: {
                                if api.canSendAttachment {
                                    isInputFocused = false
                                    showPhotoPicker = true
                                } else {
                                    showAttachmentLimitAlert = true
                                }
                            }) {
                                Label(tr(api.appLanguage, "Fotos y galería", "Photos & gallery", "Fotos & Galerie", "Photos & galerie", "Fotos e galeria", "Foto e galleria"), systemImage: "photo")
                            }
                            Button(action: {
                                if api.canSendAttachment {
                                    isInputFocused = false
                                    showFileImporter = true
                                } else {
                                    showAttachmentLimitAlert = true
                                }
                            }) {
                                Label(tr(api.appLanguage, "Documentos PDF y archivos", "PDF documents & files", "PDF-Dokumente & Dateien", "Documents PDF et fichiers", "Documentos PDF e arquivos", "Documenti PDF e file"), systemImage: "doc.fill")
                            }
                        } label: {
                            Image(systemName: "plus")
                                .font(.system(size: 16, weight: .bold))
                                .frame(width: 38, height: 38)
                                .background(Color(white: 0.14))
                                .foregroundColor(.white)
                                .clipShape(Circle())
                        }

                        TextField(
                            tr(api.appLanguage, "Escribe un mensaje a Nexus...", "Message Nexus...", "Nachricht an Nexus...", "Écrivez à Nexus...", "Escreva para o Nexus...", "Scrivi a Nexus..."),
                            text: $inputText
                        )
                        .focused($isInputFocused)
                        .padding(11)
                        .background(Color(white: 0.12))
                        .foregroundColor(.white)
                        .cornerRadius(22)

                        if inputText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && pendingAttachments.isEmpty {
                            Button(action: {
                                isInputFocused = false
                                if api.canSendAttachment {
                                    NexusHaptics.light()
                                    voiceRecorder.startRecording()
                                } else {
                                    showAttachmentLimitAlert = true
                                }
                            }) {
                                Image(systemName: "waveform")
                                    .font(.system(size: 15, weight: .bold))
                                    .frame(width: 38, height: 38)
                                    .background(Color.white)
                                    .foregroundColor(.black)
                                    .clipShape(Circle())
                            }
                        } else {
                            Button(action: send) {
                                Image(systemName: "arrow.up")
                                    .font(.system(size: 16, weight: .bold))
                                    .frame(width: 38, height: 38)
                                    .background(Color.white)
                                    .foregroundColor(.black)
                                    .clipShape(Circle())
                            }
                            .disabled(isSending)
                        }
                    }
                    .padding(.horizontal)
                    .padding(.vertical, 10)
                    .background(Color.black)
                }
            }
            .photosPicker(
                isPresented: $showPhotoPicker,
                selection: $selectedPhotoItems,
                maxSelectionCount: max(1, 15 - pendingAttachments.count),
                matching: .images
            )
            .onChange(of: selectedPhotoItems) { newItems in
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
            .fileImporter(isPresented: $showFileImporter, allowedContentTypes: [.pdf, .plainText, .image, .audio]) { result in
                if case .success(let url) = result {
                    Task.detached(priority: .userInitiated) {
                        let granted = url.startAccessingSecurityScopedResource()
                        defer { if granted { url.stopAccessingSecurityScopedResource() } }
                        do {
                            let values = try url.resourceValues(forKeys: [.fileSizeKey])
                            if let size = values.fileSize, size > 10 * 1024 * 1024 {
                                await MainActor.run {
                                    mediaErrorMessage = "El archivo supera el límite de 10 MB."
                                }
                                return
                            }
                            let data = try Data(contentsOf: url, options: .mappedIfSafe)
                            if data.count > 10 * 1024 * 1024 {
                                await MainActor.run {
                                    mediaErrorMessage = "El archivo supera el límite de 10 MB."
                                }
                                return
                            }
                            let ext = url.pathExtension.lowercased()
                            let encoded: String
                            let mime: String
                            var thumb: Data? = nil
                            if ["jpg", "jpeg", "png", "heic", "webp"].contains(ext) {
                                thumb = nexusCompressImageToData(data, maxDimension: 360, quality: 0.72)
                                encoded = nexusCompressImageToBase64(data, maxDimension: 1024, quality: 0.72)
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
                            } else {
                                encoded = data.base64EncodedString()
                                mime = "text/plain"
                            }
                            let fileName = url.lastPathComponent
                            let newAttachment = PendingAttachment(base64: encoded, mimeType: mime, label: fileName, thumbnailData: thumb)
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
            .background(Color.black)
            .navigationTitle(isProfessional ? "Nexus Profesional" : "Nexus")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button(action: {
                        isInputFocused = false
                        NexusHaptics.light()
                        showAureaVoice = true
                    }) {
                        HStack(spacing: 4) {
                            Image(systemName: "waveform.circle")
                                .font(.system(size: 16, weight: .medium))
                            Text("Áurea")
                                .font(.caption.weight(.semibold))
                        }
                        .foregroundColor(.white)
                    }
                    .accessibilityLabel("Hablar con Áurea")
                }
                if !messages.isEmpty {
                    ToolbarItem(placement: .topBarTrailing) {
                        Button(action: { showClearConfirm = true }) {
                            Image(systemName: "square.and.pencil").foregroundColor(.white)
                        }
                    }
                }
                ToolbarItemGroup(placement: .keyboard) {
                    Spacer()
                    Button(action: { isInputFocused = false }) {
                        Image(systemName: "keyboard.chevron.compact.down")
                            .foregroundColor(.white)
                    }
                }
            }
            .fullScreenCover(isPresented: $showAureaVoice) {
                AureaLiveVoiceView()
            }
            .alert(tr(api.appLanguage, "¿Nueva conversación?", "Start new chat?", "Neuer Chat?", "Nouvelle discussion ?", "Nova conversa?", "Nuova chat?"), isPresented: $showClearConfirm) {
                Button(tr(api.appLanguage, "Borrar chat actual", "Clear current chat", "Chat löschen", "Effacer le chat", "Limpar chat", "Cancella chat"), role: .destructive) {
                    messages.removeAll()
                    ChatHistoryStore.clear()
                }
                Button(tr(api.appLanguage, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), role: .cancel) {}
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
                if messages.isEmpty {
                    messages = ChatHistoryStore.load()
                }
            }
            .onReceive(NotificationCenter.default.publisher(for: .nexusClearChatHistory)) { _ in
                messages.removeAll()
                streamingMessageId = nil
            }
            .onChange(of: pendingPrompt) { prompt in
                if let p = prompt, !p.isEmpty {
                    pendingPrompt = nil
                    if p.hasPrefix("__THERAPY_OPEN__:") {
                        let opening = String(p.dropFirst("__THERAPY_OPEN__:".count))
                        messages = [ChatBubbleItem(isUser: false, text: opening, hasImage: false)]
                        ChatHistoryStore.save(messages)
                    } else {
                        inputText = p
                        send()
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
        ChatHistoryStore.save(messages)
        inputText = ""
        pendingAttachments = []
        selectedPhotoItems = []
        isSending = true
        let apiAttachments = currentAttachments.map { (mimeType: $0.mimeType, data: $0.base64, name: $0.label) }
        Task {
            let reply = await api.sendChatMessage(
                userText,
                history: priorHistory,
                isProfessional: isProfessional,
                imageBase64: primary?.base64,
                attachmentMimeType: primary?.mimeType ?? "image/jpeg",
                attachments: apiAttachments
            )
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
            while idx < words.count {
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
                ChatHistoryStore.save(messages)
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
    @State private var showClearAllChatsAlert = false
    @State private var adminTapCount = 0
    @State private var showAdminPrompt = false
    @State private var adminKeyInput = ""
    @State private var showAdminPanel = false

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
                            Image(systemName: "person.crop.circle.fill")
                                .font(.system(size: 36))
                                .foregroundColor(.white)
                            VStack(alignment: .leading, spacing: 3) {
                                Text(api.currentUserName.isEmpty ? tr(api.appLanguage, "Usuario", "User", "Benutzer", "Utilisateur", "Usuário", "Utente") : api.currentUserName)
                                    .font(.headline)
                                    .foregroundColor(.white)
                                Text(api.currentUserLicense.isEmpty
                                     ? tr(api.appLanguage, "Editar nombre y cédula / registro profesional", "Edit name & professional license ID", "Name & Berufsausweis bearbeiten", "Modifier nom et licence", "Editar nome e registro profissional", "Modifica nome e albo professionale")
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
                            Text(api.isPremium ? "Plan Profesional" : "Gratis · Personal")
                                .font(.caption)
                                .foregroundColor(.gray)
                            Image(systemName: "chevron.right").foregroundColor(.gray)
                        }
                    }

                    Button(action: { faceID.isUnlocked = false }) {
                        Label("Bloquear con \(faceID.biometryLabel)", systemImage: "faceid")
                    }
                }

                Section(tr(api.appLanguage, "Preferencias", "Preferences")) {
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

                Section(tr(api.appLanguage, "Privacidad y Legal", "Privacy & Legal", "Datenschutz & Rechtliches", "Confidentialité & Légal", "Privacidade e Legal", "Privacy e Legale")) {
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
                    Button(action: { showLegalSheet = true }) {
                        HStack {
                            Label(tr(api.appLanguage, "Términos, privacidad y aviso clínico", "Terms, privacy & clinical notice", "Bedingungen, Datenschutz & Hinweis", "Conditions, confidentialité et avis", "Termos, privacidade e aviso clínico", "Termini, privacy e avviso clinico"), systemImage: "doc.text.magnifyingglass")
                            Spacer()
                            Image(systemName: "chevron.right").foregroundColor(.gray)
                        }
                    }
                }

                Section {
                    Text("Nexus · \(tr(api.appLanguage, "Versión", "Version", "Version", "Version", "Versão", "Versione")) 1.0.1")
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
            .alert("Acceso Administrador", isPresented: $showAdminPrompt) {
                SecureField("Clave de administrador", text: $adminKeyInput)
                Button("Entrar") {
                    if !adminKeyInput.trimmingCharacters(in: .whitespaces).isEmpty {
                        showAdminPanel = true
                    }
                }
                Button("Cancelar", role: .cancel) {}
            }
            .sheet(isPresented: $showAdminPanel) {
                NexusAdminPaymentsView(adminKey: adminKeyInput.trimmingCharacters(in: .whitespaces))
            }
            .sheet(isPresented: $showProfileSheet) {
                NavigationStack {
                    Form {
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
                    .navigationTitle(tr(api.appLanguage, "Perfil", "Profile", "Profil", "Profil", "Perfil", "Profilo"))
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button(tr(api.appLanguage, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla")) { showProfileSheet = false }
                        }
                        ToolbarItem(placement: .confirmationAction) {
                            Button(tr(api.appLanguage, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva")) {
                                api.currentUserName = editName.trimmingCharacters(in: .whitespacesAndNewlines)
                                api.currentUserLicense = editLicense.trimmingCharacters(in: .whitespacesAndNewlines)
                                showProfileSheet = false
                            }
                            .fontWeight(.bold)
                        }
                    }
                }
            }
            .alert(tr(api.appLanguage, "¿Borrar historial de chats?", "Clear chat history?", "Chatverlauf löschen?", "Effacer l'historique ?", "Limpar histórico?", "Cancellare la cronologia?"), isPresented: $showClearAllChatsAlert) {
                Button(tr(api.appLanguage, "Borrar", "Delete", "Löschen", "Supprimer", "Excluir", "Elimina"), role: .destructive) {
                    ChatHistoryStore.clear()
                    NotificationCenter.default.post(name: .nexusClearChatHistory, object: nil)
                }
                Button(tr(api.appLanguage, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), role: .cancel) {}
            }
            .sheet(isPresented: $showLegalSheet) {
                NavigationStack {
                    ScrollView {
                        VStack(alignment: .leading, spacing: 14) {
                            Text("1. Aviso clínico").font(.headline).foregroundColor(.white)
                            Text("Nexus es una herramienta de apoyo emocional y documentación clínica. No sustituye diagnóstico médico, psicoterapia presencial ni atención de emergencia.")
                                .font(.subheadline).foregroundColor(.gray)
                            Text("2. Privacidad y retención").font(.headline).foregroundColor(.white)
                            Text("Tu diario personal, expedientes y red de apoyo se guardan localmente en tu iPhone protegidos con Face ID. Tu cuenta, suscripción y el historial de conversaciones con Nexus se conservan de forma segura en la nube hasta por 6 meses para continuidad, seguridad y prevención de abuso, eliminándose automáticamente al cumplirse ese plazo.")
                                .font(.subheadline).foregroundColor(.gray)
                            Text("3. Planes y límites").font(.headline).foregroundColor(.white)
                            Text("El Plan Gratuito cubre el Espacio Personal (30 mensajes/24 h). El Plan Profesional ($20/mes) habilita el Espacio Profesional completo y 100 consultas/24 h.")
                                .font(.subheadline).foregroundColor(.gray)
                        }
                        .padding()
                    }
                    .background(Color.black)
                    .navigationTitle("Información legal")
                    .toolbar {
                        ToolbarItem(placement: .confirmationAction) {
                            Button("Cerrar") { showLegalSheet = false }
                        }
                    }
                }
            }
        }
    }

    private func exportLocalBackup() {
        let payload: [String: Any] = [
            "app": "Nexus iOS",
            "version": "1.0.1",
            "exportedAt": ISO8601DateFormatter().string(from: Date()),
            "profile": [
                "name": api.currentUserName,
                "email": api.currentUserEmail,
                "license": api.currentUserLicense
            ],
            "chatMessagesCount": ChatHistoryStore.load().count,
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

    private func authenticateFaceIDForReset() {
        let context = LAContext()
        context.localizedFallbackTitle = "Usar código"
        var err: NSError?
        let reason = "Confirma con Face ID para cambiar tu contraseña de Nexus."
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
                        resetStatus = "No se pudo verificar con Face ID. Intenta nuevamente."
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
            context.evaluatePolicy(.deviceOwnerAuthentication, localizedReason: "Confirma con tu código del iPhone para cambiar tu contraseña de Nexus.") { success, _ in
                DispatchQueue.main.async {
                    if success {
                        resetVerified = true
                        resetStatus = ""
                    } else {
                        resetStatus = "No se pudo verificar tu identidad. Intenta nuevamente."
                    }
                }
            }
        } else {
            resetStatus = "Activa Face ID o un código en tu iPhone para cambiar tu contraseña."
        }
    }

    var body: some View {
        NavigationStack {
            Form {
                Picker("Modo", selection: $isRegister) {
                    Text("Iniciar sesión").tag(false)
                    Text("Crear cuenta").tag(true)
                }
                .pickerStyle(.segmented)

                if isRegister {
                    TextField("Nombre completo", text: $name)
                }
                TextField("Correo electrónico", text: $email)
                    .keyboardType(.emailAddress)
                    .autocapitalization(.none)
                SecureField("Contraseña", text: $password)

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
                        Label("¿Olvidaste tu contraseña? Cambiar con Face ID", systemImage: "faceid")
                            .font(.caption)
                            .foregroundColor(.gray)
                    }
                }

                if !status.isEmpty {
                    Text(status).foregroundColor(.red).font(.caption)
                }

                Button(isLoading ? "Conectando..." : (isRegister ? "Crear cuenta" : "Iniciar sesión")) {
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
            .navigationTitle(isRegister ? "Crear cuenta" : "Iniciar sesión")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cerrar") { dismiss() }
                }
            }
            .sheet(isPresented: $showResetSheet) {
                NavigationStack {
                    Form {
                        if !resetVerified {
                            Text("Verifica tu identidad con Face ID o el código de tu iPhone para cambiar tu contraseña.")
                                .font(.caption)
                                .foregroundColor(.gray)
                            Button(action: authenticateFaceIDForReset) {
                                Label("Verificar con Face ID", systemImage: "faceid")
                                    .fontWeight(.bold)
                            }
                        } else {
                            TextField("Correo electrónico", text: $resetEmail)
                                .keyboardType(.emailAddress)
                                .autocapitalization(.none)
                            SecureField("Nueva contraseña (mín. 6 caracteres)", text: $resetNewPassword)
                            Button("Guardar nueva contraseña") {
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
                    .navigationTitle("Cambiar contraseña")
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button("Cancelar") { showResetSheet = false }
                        }
                    }
                }
            }
        }
    }
}
