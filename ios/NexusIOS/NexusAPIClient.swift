import Foundation

struct NexusUser: Codable {
    let id: String
    let email: String
    let name: String
    let role: String
}

struct SubscriptionInfo: Codable {
    let isPremium: Bool
    let plan: String
    let remainingDays: Int
}

struct AuthResponse: Codable {
    let success: Bool
    let token: String?
    let user: NexusUser?
    let subscription: SubscriptionInfo?
    let error: String?
}

struct ChatResponse: Codable {
    let reply: String?
    let error: String?
}

final class NexusAPIClient: ObservableObject {
    @Published var backendURL: String {
        didSet { UserDefaults.standard.set(backendURL, forKey: "nexus_backend_url") }
    }
    @Published var authToken: String? {
        didSet { UserDefaults.standard.set(authToken, forKey: "nexus_auth_token") }
    }
    @Published var currentUserEmail: String {
        didSet { UserDefaults.standard.set(currentUserEmail, forKey: "nexus_user_email") }
    }
    @Published var currentUserName: String {
        didSet { UserDefaults.standard.set(currentUserName, forKey: "nexus_user_name") }
    }
    @Published var isPremium: Bool {
        didSet { UserDefaults.standard.set(isPremium, forKey: "nexus_is_premium") }
    }

    init() {
        let saved = UserDefaults.standard.string(forKey: "nexus_backend_url") ?? ""
        if saved.isEmpty || saved.contains("tu-servidor-nexus.onrender.com") {
            self.backendURL = "https://nexus-backend-b0vm.onrender.com"
        } else {
            self.backendURL = saved
        }
        self.authToken = UserDefaults.standard.string(forKey: "nexus_auth_token")
        self.currentUserEmail = UserDefaults.standard.string(forKey: "nexus_user_email") ?? ""
        self.currentUserName = UserDefaults.standard.string(forKey: "nexus_user_name") ?? "Usuario"
        self.isPremium = UserDefaults.standard.bool(forKey: "nexus_is_premium")
    }

    func login(email: String, password: String) async -> (Bool, String) {
        await authRequest(path: "/api/auth/login", body: ["email": email, "password": password])
    }

    func register(name: String, email: String, password: String, role: String) async -> (Bool, String) {
        await authRequest(path: "/api/auth/register", body: ["name": name, "email": email, "password": password, "role": role])
    }

    private func authRequest(path: String, body: [String: String]) async -> (Bool, String) {
        guard let url = URL(string: backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + path) else {
            return (false, "URL del servidor inválida")
        }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.httpBody = try? JSONSerialization.data(withJSONObject: body)

        do {
            let (data, _) = try await URLSession.shared.data(for: request)
            let decoded = try JSONDecoder().decode(AuthResponse.self, from: data)
            if decoded.success, let user = decoded.user {
                await MainActor.run {
                    self.authToken = decoded.token
                    self.currentUserEmail = user.email
                    self.currentUserName = user.name
                    self.isPremium = decoded.subscription?.isPremium ?? false
                }
                return (true, "Bienvenido, \(user.name)")
            }
            return (false, decoded.error ?? "No se pudo iniciar sesión")
        } catch {
            return (false, "Sin conexión con el servidor Nexus.")
        }
    }

    func sendChatMessage(_ text: String, isProfessional: Bool) async -> String {
        guard let url = URL(string: backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/ai/chat") else {
            return "Configura la URL del servidor en Ajustes."
        }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")

        let systemPrompt = isProfessional
            ? "Eres Nexus Profesional, copiloto clínico basado en DSM-5-TR y CIE-11. Responde de forma ética, estructurada y basada en evidencia."
            : "Eres Nexus, un acompañante empático y claro para bienestar personal. Habla de forma cercana y sin tecnicismos."

        let payload: [String: Any] = [
            "userId": currentUserEmail.isEmpty ? "ios_user" : currentUserEmail,
            "isPremium": isPremium,
            "systemPrompt": systemPrompt,
            "messages": [["role": "user", "content": text]]
        ]
        request.httpBody = try? JSONSerialization.data(withJSONObject: payload)

        do {
            let (data, _) = try await URLSession.shared.data(for: request)
            let decoded = try JSONDecoder().decode(ChatResponse.self, from: data)
            return decoded.reply ?? decoded.error ?? "Sin respuesta del servidor."
        } catch {
            return "No se pudo conectar con el servidor de Nexus."
        }
    }
}
