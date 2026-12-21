import SwiftUI
import PhotosUI
import UniformTypeIdentifiers

struct ChatBubbleItem: Identifiable {
    let id = UUID()
    let isUser: Bool
    let text: String
    let hasImage: Bool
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

                    NexusProgressView()
                        .tabItem {
                            Label(tr(api.appLanguage, "Progreso", "Progress"), systemImage: "chart.line.uptrend.xyaxis")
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

    var body: some View {
        VStack(spacing: 24) {
            Spacer()
            Image(systemName: "faceid")
                .font(.system(size: 56, weight: .light))
                .foregroundColor(.white)

            Text("Nexus")
                .font(.system(size: 32, weight: .bold))
                .foregroundColor(.white)

            Text("Tus datos están cifrados y protegidos en este iPhone.")
                .font(.subheadline)
                .foregroundColor(.gray)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 36)

            if let err = faceID.errorMessage {
                Text(err)
                    .font(.caption)
                    .foregroundColor(.red)
                    .padding(.horizontal, 24)
            }

            Button(action: { faceID.authenticate() }) {
                HStack(spacing: 10) {
                    Image(systemName: "faceid")
                    Text("Desbloquear con \(faceID.biometryLabel)")
                        .fontWeight(.semibold)
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 15)
                .background(Color.white)
                .foregroundColor(.black)
                .cornerRadius(14)
            }
            .padding(.horizontal, 32)

            Spacer()
        }
        .onAppear {
            faceID.authenticate()
        }
    }
}

struct NexusChatView: View {
    @EnvironmentObject var api: NexusAPIClient
    @Binding var isProfessional: Bool
    @Binding var pendingPrompt: String?
    var onRequestProfessionalUpgrade: () -> Void

    @State private var messages: [ChatBubbleItem] = []
    @State private var inputText: String = ""
    @State private var isSending: Bool = false
    @State private var selectedPhotoItem: PhotosPickerItem? = nil
    @State private var showPhotoPicker = false
    @State private var showFileImporter = false
    @State private var attachedBase64: String? = nil
    @State private var attachedMime: String = "image/jpeg"
    @State private var attachedLabel: String = ""
    @StateObject private var voiceRecorder = VoiceNoteRecorder()

    private var quickPrompts: [String] {
        isProfessional
            ? ["Estructura una nota SOAP", "Diagnóstico diferencial DSM-5-TR", "Plan cognitivo-conductual"]
            : ["Me siento con ansiedad hoy", "Quiero desahogarme un momento", "Ayúdame a ordenar mis ideas"]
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
                                VStack(alignment: .leading, spacing: 4) {
                                    if msg.hasImage {
                                        Label("Imagen adjunta", systemImage: "photo")
                                            .font(.caption2.bold())
                                            .foregroundColor(msg.isUser ? .black.opacity(0.7) : .gray)
                                    }
                                    Text(msg.text)
                                        .font(.body)
                                        .foregroundColor(msg.isUser ? .black : .white)
                                        .textSelection(.enabled)
                                }
                                .padding(.horizontal, 14)
                                .padding(.vertical, 10)
                                .background(msg.isUser ? Color.white : Color(white: 0.12))
                                .cornerRadius(16)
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
                    }
                    .padding()
                }

                if attachedBase64 != nil {
                    HStack {
                        Label(attachedLabel.isEmpty ? "Archivo listo para analizar" : attachedLabel, systemImage: "paperclip")
                            .font(.caption)
                            .foregroundColor(.white)
                        Spacer()
                        Button("Quitar") {
                            attachedBase64 = nil
                            attachedLabel = ""
                            selectedPhotoItem = nil
                        }
                        .font(.caption.bold())
                        .foregroundColor(.gray)
                    }
                    .padding(.horizontal)
                    .padding(.vertical, 6)
                    .background(Color(white: 0.12))
                }

                HStack(spacing: 8) {
                    Menu {
                        Button(action: { showPhotoPicker = true }) {
                            Label("Fotos y galería", systemImage: "photo")
                        }
                        Button(action: { showFileImporter = true }) {
                            Label("Documentos PDF y archivos", systemImage: "doc.fill")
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
                        voiceRecorder.isRecording ? "Grabando nota de voz..." : tr(api.appLanguage, "Escribe un mensaje a Nexus...", "Message Nexus..."),
                        text: $inputText
                    )
                    .padding(11)
                    .background(Color(white: 0.12))
                    .foregroundColor(.white)
                    .cornerRadius(22)

                    if inputText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && attachedBase64 == nil {
                        Button(action: {
                            if voiceRecorder.isRecording {
                                if let b64 = voiceRecorder.stopAndGetBase64() {
                                    attachedBase64 = b64
                                    attachedMime = "audio/mp4"
                                    attachedLabel = "Nota de voz"
                                    send()
                                }
                            } else {
                                voiceRecorder.startRecording()
                            }
                        }) {
                            Image(systemName: voiceRecorder.isRecording ? "stop.fill" : "waveform")
                                .font(.system(size: 15, weight: .bold))
                                .frame(width: 38, height: 38)
                                .background(voiceRecorder.isRecording ? Color.red : Color.white)
                                .foregroundColor(voiceRecorder.isRecording ? .white : .black)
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
                .photosPicker(isPresented: $showPhotoPicker, selection: $selectedPhotoItem, matching: .images)
                .onChange(of: selectedPhotoItem) { newItem in
                    Task {
                        if let data = try? await newItem?.loadTransferable(type: Data.self) {
                            await MainActor.run {
                                attachedBase64 = data.base64EncodedString()
                                attachedMime = "image/jpeg"
                                attachedLabel = "Foto lista para analizar"
                            }
                        }
                    }
                }
                .fileImporter(isPresented: $showFileImporter, allowedContentTypes: [.pdf, .plainText, .image]) { result in
                    if case .success(let url) = result {
                        let granted = url.startAccessingSecurityScopedResource()
                        defer { if granted { url.stopAccessingSecurityScopedResource() } }
                        if let data = try? Data(contentsOf: url) {
                            attachedBase64 = data.base64EncodedString()
                            attachedMime = url.pathExtension.lowercased() == "pdf" ? "application/pdf" : "text/plain"
                            attachedLabel = url.lastPathComponent
                        }
                    }
                }
            }
            .background(Color.black)
            .navigationTitle(isProfessional ? "Nexus Profesional" : "Nexus")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                if !messages.isEmpty {
                    ToolbarItem(placement: .topBarTrailing) {
                        Button(action: { messages.removeAll() }) {
                            Image(systemName: "square.and.pencil").foregroundColor(.white)
                        }
                    }
                }
            }
            .onChange(of: pendingPrompt) { prompt in
                if let p = prompt, !p.isEmpty {
                    inputText = p
                    pendingPrompt = nil
                    send()
                }
            }
        }
    }

    private func send() {
        let trimmed = inputText.trimmingCharacters(in: .whitespacesAndNewlines)
        let b64 = attachedBase64
        let mime = attachedMime
        let lbl = attachedLabel
        guard !trimmed.isEmpty || b64 != nil else { return }
        let fallbackText = mime.hasPrefix("audio") ? "Escucha esta nota de voz y respóndeme con claridad." : (mime == "application/pdf" ? "Analiza este documento PDF: \(lbl)" : "Analiza esta imagen.")
        let userText = trimmed.isEmpty ? fallbackText : trimmed
        messages.append(ChatBubbleItem(isUser: true, text: userText, hasImage: b64 != nil))
        inputText = ""
        attachedBase64 = nil
        attachedLabel = ""
        selectedPhotoItem = nil
        isSending = true
        Task {
            let reply = await api.sendChatMessage(userText, isProfessional: isProfessional, imageBase64: b64, attachmentMimeType: mime)
            await MainActor.run {
                messages.append(ChatBubbleItem(isUser: false, text: reply, hasImage: false))
                isSending = false
            }
        }
    }
}

struct NexusSettingsView: View {
    @EnvironmentObject var api: NexusAPIClient
    @EnvironmentObject var faceID: FaceIDManager
    @Binding var isProfessional: Bool
    @Binding var showAuthSheet: Bool
    @Binding var showPlansSheet: Bool

    @State private var showLegalSheet = false
    @State private var adminTapCount = 0
    @State private var showAdminPrompt = false
    @State private var adminKeyInput = ""
    @State private var showAdminPanel = false

    var body: some View {
        NavigationStack {
            List {
                Section(tr(api.appLanguage, "Cuenta y Suscripción", "Account & Subscription")) {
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
                            Text(api.isPremium ? "Nexus Deluxe" : "Gratis · Personal")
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
                }

                Section(tr(api.appLanguage, "Privacidad y Legal", "Privacy & Legal")) {
                    Button(action: { showLegalSheet = true }) {
                        HStack {
                            Label(tr(api.appLanguage, "Términos, privacidad y aviso clínico", "Terms, privacy & clinical notice"), systemImage: "doc.text.magnifyingglass")
                            Spacer()
                            Image(systemName: "chevron.right").foregroundColor(.gray)
                        }
                    }
                }

                Section {
                    Text("Nexus iOS · Versión 3.2.0 (11)")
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
            .sheet(isPresented: $showLegalSheet) {
                NavigationStack {
                    ScrollView {
                        VStack(alignment: .leading, spacing: 14) {
                            Text("1. Aviso clínico").font(.headline).foregroundColor(.white)
                            Text("Nexus es una herramienta de apoyo emocional y documentación clínica. No sustituye diagnóstico médico, psicoterapia presencial ni atención de emergencia.")
                                .font(.subheadline).foregroundColor(.gray)
                            Text("2. Privacidad").font(.headline).foregroundColor(.white)
                            Text("Tu diario personal y red de apoyo se guardan localmente en tu iPhone protegidos con Face ID. Solo tu cuenta y suscripción se sincronizan con nuestro servidor seguro.")
                                .font(.subheadline).foregroundColor(.gray)
                            Text("3. Planes y límites").font(.headline).foregroundColor(.white)
                            Text("El Plan Gratuito cubre el Espacio Personal (30 mensajes/24 h). El Plan Nexus Deluxe ($20/mes) habilita el Espacio Profesional completo y 100 consultas/24 h.")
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
        }
    }
}
