import SwiftUI

struct ChatBubbleItem: Identifiable {
    let id = UUID()
    let isUser: Bool
    let text: String
}

struct ContentView: View {
    @EnvironmentObject var faceID: FaceIDManager
    @EnvironmentObject var api: NexusAPIClient

    @State private var isProfessionalMode = false
    @State private var showAuthSheet = false

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()

            if !faceID.isUnlocked {
                FaceIDLockView()
            } else {
                TabView {
                    NexusChatView(isProfessional: $isProfessionalMode)
                        .tabItem {
                            Label(isProfessionalMode ? "Copiloto" : "Nexus", systemImage: "bubble.left.and.bubble.right")
                        }

                    if isProfessionalMode {
                        NexusProWorkspaceView()
                            .tabItem {
                                Label("Suite Pro", systemImage: "cross.case")
                            }
                    } else {
                        NexusWellnessView()
                            .tabItem {
                                Label("Bienestar", systemImage: "wind")
                            }
                    }

                    NexusSettingsView(isProfessional: $isProfessionalMode, showAuthSheet: $showAuthSheet)
                        .tabItem {
                            Label("Ajustes", systemImage: "gearshape")
                        }
                }
                .tint(.white)
                .sheet(isPresented: $showAuthSheet) {
                    NexusAuthView()
                }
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

    @State private var messages: [ChatBubbleItem] = []
    @State private var inputText: String = ""
    @State private var isSending: Bool = false

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 12) {
                        if messages.isEmpty {
                            VStack(spacing: 8) {
                                Text(isProfessional ? "Copiloto Clínico" : "¿Cómo te puedo ayudar hoy?")
                                    .font(.title2.bold())
                                    .foregroundColor(.white)
                                Text(isProfessional
                                     ? "DSM-5-TR / CIE-11, notas SOAP y análisis ético de evolución."
                                     : "Un espacio privado para hablar, calmarte o aclarar tus ideas.")
                                    .font(.subheadline)
                                    .foregroundColor(.gray)
                                    .multilineTextAlignment(.center)
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.top, 90)
                            .padding(.horizontal, 24)
                        }

                        ForEach(messages) { msg in
                            HStack {
                                if msg.isUser { Spacer() }
                                Text(msg.text)
                                    .font(.body)
                                    .foregroundColor(msg.isUser ? .black : .white)
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 10)
                                    .background(msg.isUser ? Color.white : Color(white: 0.12))
                                    .cornerRadius(16)
                                if !msg.isUser { Spacer() }
                            }
                        }
                    }
                    .padding()
                }

                HStack(spacing: 10) {
                    TextField("Escribe un mensaje a Nexus...", text: $inputText)
                        .padding(12)
                        .background(Color(white: 0.12))
                        .foregroundColor(.white)
                        .cornerRadius(22)

                    Button(action: send) {
                        Image(systemName: isSending ? "hourglass" : "arrow.up")
                            .font(.system(size: 16, weight: .bold))
                            .frame(width: 40, height: 40)
                            .background(Color.white)
                            .foregroundColor(.black)
                            .clipShape(Circle())
                    }
                    .disabled(isSending || inputText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
                .padding(.horizontal)
                .padding(.vertical, 10)
                .background(Color.black)
            }
            .background(Color.black)
            .navigationTitle(isProfessional ? "Nexus Profesional" : "Nexus")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button(isProfessional ? "Personal" : "Profesional") {
                        isProfessional.toggle()
                    }
                    .font(.caption.bold())
                    .foregroundColor(.white)
                }
            }
        }
    }

    private func send() {
        let trimmed = inputText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        messages.append(ChatBubbleItem(isUser: true, text: trimmed))
        inputText = ""
        isSending = true
        Task {
            let reply = await api.sendChatMessage(trimmed, isProfessional: isProfessional)
            await MainActor.run {
                messages.append(ChatBubbleItem(isUser: false, text: reply))
                isSending = false
            }
        }
    }
}

struct NexusWellnessView: View {
    @State private var isBreathing = false
    @State private var phaseText = "Toca iniciar (4-7-8)"

    var body: some View {
        NavigationStack {
            VStack(spacing: 24) {
                Spacer()
                Circle()
                    .stroke(Color.white.opacity(0.6), lineWidth: 2)
                    .frame(width: isBreathing ? 180 : 120, height: isBreathing ? 180 : 120)
                    .animation(.easeInOut(duration: 4).repeatForever(autoreverses: true), value: isBreathing)
                    .overlay(
                        Text(phaseText)
                            .font(.subheadline.bold())
                            .foregroundColor(.white)
                    )

                Button(action: {
                    isBreathing.toggle()
                    phaseText = isBreathing ? "Inhala suave · Exhala lento" : "Toca iniciar (4-7-8)"
                }) {
                    Text(isBreathing ? "Detener ejercicio" : "Iniciar respiración guiada")
                        .fontWeight(.semibold)
                        .padding(.horizontal, 28)
                        .padding(.vertical, 14)
                        .background(Color.white)
                        .foregroundColor(.black)
                        .cornerRadius(14)
                }
                Spacer()
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(Color.black)
            .navigationTitle("Bienestar")
        }
    }
}

struct NexusProWorkspaceView: View {
    var body: some View {
        NavigationStack {
            List {
                Section("Evaluación DSM-5-TR / CIE-11") {
                    Label("Escalas Psicométricas (PHQ-9, GAD-7, C-SSRS, PCL-5)", systemImage: "checklist")
                    Label("Examen del Estado Mental (EEM)", systemImage: "brain.head.profile")
                    Label("Análisis Longitudinal de Evolución Clínica", systemImage: "chart.xyaxis.line")
                }
                Section("Documentación Ética") {
                    Label("Notas SOAP asistidas por IA", systemImage: "doc.text")
                    Label("Plan de Seguridad (Stanley-Brown)", systemImage: "shield.lefthalf.filled")
                }
            }
            .scrollContentBackground(.hidden)
            .background(Color.black)
            .navigationTitle("Suite Profesional")
        }
    }
}

struct NexusSettingsView: View {
    @EnvironmentObject var api: NexusAPIClient
    @EnvironmentObject var faceID: FaceIDManager
    @Binding var isProfessional: Bool
    @Binding var showAuthSheet: Bool

    var body: some View {
        NavigationStack {
            List {
                Section("Cuenta y Seguridad") {
                    Button(action: { showAuthSheet = true }) {
                        HStack {
                            Label(api.currentUserEmail.isEmpty ? "Iniciar sesión / Crear cuenta" : api.currentUserEmail, systemImage: "person.circle")
                            Spacer()
                            Image(systemName: "chevron.right").foregroundColor(.gray)
                        }
                    }
                    HStack {
                        Label("Plan actual", systemImage: "crown")
                        Spacer()
                        Text(api.isPremium ? "Nexus Deluxe" : "Gratuito")
                            .foregroundColor(.gray)
                    }
                    Button(action: { faceID.isUnlocked = false }) {
                        Label("Bloquear con \(faceID.biometryLabel)", systemImage: "faceid")
                    }
                }
                Section("Espacio") {
                    Toggle("Modo Profesional (DSM-5-TR / CIE-11)", isOn: $isProfessional)
                }
                Section("Privacidad y Aviso Clínico") {
                    Text("Nexus es una herramienta de apoyo orientativo y documentación clínica. No sustituye atención médica de emergencia ni psicoterapia presencial.")
                        .font(.footnote)
                        .foregroundColor(.gray)
                }
                Section {
                    Text("Nexus iOS · Versión 3.1.0 (10)")
                        .font(.caption)
                        .foregroundColor(.gray)
                }
            }
            .scrollContentBackground(.hidden)
            .background(Color.black)
            .navigationTitle("Ajustes")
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

                Button(isRegister ? "Crear cuenta" : "Iniciar sesión") {
                    Task {
                        let res = isRegister
                            ? await api.register(name: name, email: email, password: password, role: "personal")
                            : await api.login(email: email, password: password)
                        await MainActor.run {
                            if res.0 { dismiss() } else { status = res.1 }
                        }
                    }
                }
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
