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

struct QuotaInfo: Codable {
    let used: Int?
    let limit: Int?
    let remaining: Int?
}

struct ChatResponse: Codable {
    let reply: String?
    let error: String?
    let quota: QuotaInfo?
}

struct PaymentReportResponse: Codable {
    let success: Bool?
    let status: String?
    let autoApproved: Bool?
    let premiumActivated: Bool?
    let message: String?
    let error: String?
}

struct PromoRedeemResponse: Codable {
    let success: Bool?
    let durationDays: Int?
    let message: String?
    let error: String?
}

struct PaymentHistoryItem: Identifiable, Codable {
    let id: String
    let amount: String?
    let currency: String?
    let payment_method: String?
    let status: String?
    let reference_id: String?
    let created_at: String?

    enum CodingKeys: String, CodingKey {
        case id, amount, currency, payment_method, method, status, reference_id, reference, created_at, createdAt
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = (try? c.decode(String.self, forKey: .id)) ?? UUID().uuidString
        if let s = try? c.decode(String.self, forKey: .amount) {
            amount = s
        } else if let d = try? c.decode(Double.self, forKey: .amount) {
            amount = String(format: "%.2f", d)
        } else if let i = try? c.decode(Int.self, forKey: .amount) {
            amount = String(i)
        } else {
            amount = nil
        }
        currency = try? c.decode(String.self, forKey: .currency)
        payment_method = (try? c.decode(String.self, forKey: .payment_method)) ?? (try? c.decode(String.self, forKey: .method))
        status = try? c.decode(String.self, forKey: .status)
        reference_id = (try? c.decode(String.self, forKey: .reference_id)) ?? (try? c.decode(String.self, forKey: .reference))
        created_at = (try? c.decode(String.self, forKey: .created_at)) ?? (try? c.decode(String.self, forKey: .createdAt))
    }

    func encode(to encoder: Encoder) throws {
        var c = encoder.container(keyedBy: CodingKeys.self)
        try c.encode(id, forKey: .id)
        try c.encodeIfPresent(amount, forKey: .amount)
        try c.encodeIfPresent(currency, forKey: .currency)
        try c.encodeIfPresent(payment_method, forKey: .payment_method)
        try c.encodeIfPresent(status, forKey: .status)
        try c.encodeIfPresent(reference_id, forKey: .reference_id)
        try c.encodeIfPresent(created_at, forKey: .created_at)
    }
}

struct PaymentHistoryResponse: Codable {
    let success: Bool?
    let history: [PaymentHistoryItem]?
}

struct DolarApiItem: Codable {
    let moneda: String?
    let promedio: Double?
}

func tr(_ lang: String, _ es: String, _ en: String, _ de: String? = nil, _ fr: String? = nil, _ pt: String? = nil, _ it: String? = nil) -> String {
    let norm = lang.lowercased()
    if norm.hasPrefix("en") { return en }
    if norm.hasPrefix("de") { return de ?? en }
    if norm.hasPrefix("fr") { return fr ?? en }
    if norm.hasPrefix("pt") { return pt ?? es }
    if norm.hasPrefix("it") { return it ?? en }
    return es
}

final class NexusAPIClient: ObservableObject {
    private let session: URLSession = {
        let cfg = URLSessionConfiguration.default
        cfg.timeoutIntervalForRequest = 60
        cfg.timeoutIntervalForResource = 90
        cfg.waitsForConnectivity = true
        return URLSession(configuration: cfg)
    }()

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
    @Published var currentUserLicense: String {
        didSet { UserDefaults.standard.set(currentUserLicense, forKey: "nexus_user_license") }
    }
    @Published var isPremium: Bool {
        didSet { UserDefaults.standard.set(isPremium, forKey: "nexus_is_premium") }
    }
    @Published var remainingDays: Int {
        didSet { UserDefaults.standard.set(remainingDays, forKey: "nexus_remaining_days") }
    }
    @Published var appLanguage: String {
        didSet { UserDefaults.standard.set(appLanguage, forKey: "nexus_app_lang") }
    }
    @Published var dailyUsed: Int = 0
    @Published var dailyLimit: Int = 30
    @Published var monthlyAttachmentsUsed: Int = 0

    var monthlyAttachmentLimit: Int {
        isPremium ? 100 : 30
    }

    var canSendAttachment: Bool {
        refreshAttachmentMonthIfNeeded()
        return monthlyAttachmentsUsed < monthlyAttachmentLimit
    }

    func recordAttachmentSent() {
        refreshAttachmentMonthIfNeeded()
        monthlyAttachmentsUsed += 1
        UserDefaults.standard.set(monthlyAttachmentsUsed, forKey: "nexus_monthly_attachments")
    }

    private func refreshAttachmentMonthIfNeeded() {
        let fmt = DateFormatter()
        fmt.dateFormat = "yyyy-MM"
        let currentMonth = fmt.string(from: Date())
        let savedMonth = UserDefaults.standard.string(forKey: "nexus_attachment_month") ?? ""
        if savedMonth != currentMonth {
            UserDefaults.standard.set(currentMonth, forKey: "nexus_attachment_month")
            UserDefaults.standard.set(0, forKey: "nexus_monthly_attachments")
            monthlyAttachmentsUsed = 0
        }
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
        self.currentUserLicense = UserDefaults.standard.string(forKey: "nexus_user_license") ?? ""
        self.isPremium = UserDefaults.standard.bool(forKey: "nexus_is_premium")
        self.remainingDays = UserDefaults.standard.integer(forKey: "nexus_remaining_days")
        self.appLanguage = UserDefaults.standard.string(forKey: "nexus_app_lang") ?? "es"
        self.dailyLimit = self.isPremium ? 100 : 30
        self.monthlyAttachmentsUsed = UserDefaults.standard.integer(forKey: "nexus_monthly_attachments")
        self.refreshAttachmentMonthIfNeeded()
        // Silent background warm-up ping so Render is already hot before the first photo/audio
        let warmURL = self.backendURL
        let warmSession = self.session
        Task.detached(priority: .utility) {
            if let url = URL(string: "\(warmURL)/health") {
                _ = try? await warmSession.data(from: url)
            }
        }
    }

    var effectiveUserId: String {
        let clean = currentUserEmail.trimmingCharacters(in: .whitespacesAndNewlines)
        if !clean.isEmpty { return clean }
        let cleanName = currentUserName.trimmingCharacters(in: .whitespacesAndNewlines)
        return cleanName.isEmpty ? "ios_user" : cleanName
    }

    func logout() {
        authToken = nil
        currentUserEmail = ""
        isPremium = false
        remainingDays = 0
        dailyLimit = 30
    }

    func login(email: String, password: String) async -> (Bool, String) {
        await authRequest(path: "/api/auth/login", body: ["email": email, "password": password])
    }

    func register(name: String, email: String, password: String, role: String) async -> (Bool, String) {
        await authRequest(path: "/api/auth/register", body: ["name": name, "email": email, "password": password, "role": role])
    }

    func resetPassword(email: String, newPassword: String) async -> (Bool, String) {
        await authRequest(path: "/api/auth/reset-password", body: ["email": email, "newPassword": newPassword])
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
            let (data, _) = try await session.data(for: request)
            let decoded = try JSONDecoder().decode(AuthResponse.self, from: data)
            if decoded.success, let user = decoded.user {
                await MainActor.run {
                    self.authToken = decoded.token
                    self.currentUserEmail = user.email
                    self.currentUserName = user.name
                    self.isPremium = decoded.subscription?.isPremium ?? false
                    self.remainingDays = decoded.subscription?.remainingDays ?? 0
                    self.dailyLimit = self.isPremium ? 100 : 30
                }
                return (true, "Bienvenido, \(user.name)")
            }
            return (false, decoded.error ?? "No se pudo iniciar sesión")
        } catch {
            return (false, "Sin conexión con el servidor Nexus.")
        }
    }

    func syncSubscription() async -> (Bool, String) {
        let encoded = effectiveUserId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? "ios_user"
        guard let url = URL(string: backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/payments/subscription/\(encoded)") else {
            return (false, "URL inválida")
        }
        do {
            let (data, _) = try await session.data(from: url)
            let decoded = try JSONDecoder().decode(SubscriptionInfo.self, from: data)
            await MainActor.run {
                self.isPremium = decoded.isPremium
                self.remainingDays = decoded.remainingDays
                self.dailyLimit = decoded.isPremium ? 100 : 30
            }
            if decoded.isPremium {
                return (true, "Plan Profesional activo (\(decoded.remainingDays) días restantes).")
            }
            return (false, "Cuenta en Plan Gratuito (Espacio Personal).")
        } catch {
            return (false, "No se pudo verificar la suscripción.")
        }
    }

    func reportManualPayment(method: String, reference: String, amount: Double, currency: String) async -> (Bool, String) {
        guard let url = URL(string: backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/payments/manual/report") else {
            return (false, "URL inválida")
        }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        let body: [String: Any] = [
            "user_id": effectiveUserId,
            "payment_method": method,
            "reference": reference.trimmingCharacters(in: .whitespacesAndNewlines),
            "amount": amount,
            "currency": currency
        ]
        request.httpBody = try? JSONSerialization.data(withJSONObject: body)

        do {
            let (data, _) = try await session.data(for: request)
            let decoded = try JSONDecoder().decode(PaymentReportResponse.self, from: data)
            if decoded.success == true {
                if decoded.autoApproved == true || decoded.premiumActivated == true || decoded.status == "SUCCESS" {
                    await MainActor.run {
                        self.isPremium = true
                        self.remainingDays = 30
                        self.dailyLimit = 100
                    }
                    return (true, "¡Pago verificado automáticamente! Tu Plan Profesional está activo.")
                }
                return (true, decoded.message ?? "Pago reportado. Verificando automáticamente...")
            }
            return (false, decoded.error ?? "No se pudo registrar el pago.")
        } catch {
            return (false, "Error de conexión al reportar el pago.")
        }
    }

    func redeemPromoCode(_ code: String) async -> (Bool, String) {
        guard let url = URL(string: backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/payments/promo/redeem") else {
            return (false, "URL inválida")
        }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        let body: [String: String] = [
            "user_id": effectiveUserId,
            "code": code.trimmingCharacters(in: .whitespacesAndNewlines)
        ]
        request.httpBody = try? JSONSerialization.data(withJSONObject: body)

        do {
            let (data, _) = try await session.data(for: request)
            let decoded = try JSONDecoder().decode(PromoRedeemResponse.self, from: data)
            if decoded.success == true {
                let days = decoded.durationDays ?? 7
                await MainActor.run {
                    self.isPremium = true
                    self.remainingDays = days
                    self.dailyLimit = 100
                }
                return (true, decoded.message ?? "¡Cupón activado! Tienes \(days) días de Plan Profesional.")
            }
            return (false, decoded.error ?? "Código inválido o ya utilizado.")
        } catch {
            return (false, "No se pudo conectar con el servidor.")
        }
    }

    func fetchPaymentHistory() async -> [PaymentHistoryItem] {
        let encoded = effectiveUserId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? "ios_user"
        guard let url = URL(string: backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/payments/history/\(encoded)") else {
            return []
        }
        do {
            let (data, _) = try await session.data(from: url)
            let decoded = try JSONDecoder().decode(PaymentHistoryResponse.self, from: data)
            return decoded.history ?? []
        } catch {
            return []
        }
    }

    func fetchEuroRate() async -> Double? {
        guard let url = URL(string: "https://ve.dolarapi.com/v1/cotizaciones") else { return nil }
        do {
            let (data, _) = try await session.data(from: url)
            let list = try JSONDecoder().decode([DolarApiItem].self, from: data)
            if let eur = list.first(where: { ($0.moneda ?? "").uppercased() == "EUR" })?.promedio, eur > 0 {
                return eur
            }
            return list.first(where: { ($0.promedio ?? 0) > 0 })?.promedio
        } catch {
            return nil
        }
    }

    func sendChatMessage(
        _ text: String,
        history: [[String: String]] = [],
        isProfessional: Bool,
        imageBase64: String? = nil,
        attachmentMimeType: String = "image/jpeg",
        attachments: [(mimeType: String, data: String, name: String)] = []
    ) async -> String {
        guard let url = URL(string: backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/ai/chat") else {
            return "Configura la URL del servidor en Ajustes."
        }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")

        let dateFormatter = DateFormatter()
        dateFormatter.locale = Locale(identifier: appLanguage)
        dateFormatter.dateFormat = "EEEE d 'de' MMMM 'de' yyyy, HH:mm"
        let currentDateTimeStr = dateFormatter.string(from: Date())

        let systemPrompt = isProfessional
            ? "Eres Nexus Profesional, psicólogo clínico senior y copiloto basado en DSM-5-TR y CIE-11. Fecha y hora local actual del usuario: \(currentDateTimeStr). Responde con rigor clínico, estructura clara y trato humano maduro (nada infantil, cero juicios). Analiza el contexto a fondo y mantén seguimiento continuo."
            : "Eres Nexus, un psicólogo clínico senior y acompañante emocional maduro. Fecha y hora local actual del usuario: \(currentDateTimeStr). Combina estructura clara con calidez humana real: nada infantil, sin clichés, sin juicios, sin emojis. Analiza muy bien el contexto de lo que la persona comparte, ten en cuenta la hora actual y haz seguimiento continuo."

        var apiMessages = Array(history.suffix(12))
        apiMessages.append(["role": "user", "content": text])

        var payload: [String: Any] = [
            "userId": effectiveUserId,
            "isPremium": isPremium,
            "systemPrompt": systemPrompt,
            "messages": apiMessages
        ]
        let validAttachments: [(mimeType: String, data: String, name: String)] = {
            let filtered = attachments.filter { !$0.data.isEmpty }
            if !filtered.isEmpty { return Array(filtered.prefix(15)) }
            if let b64 = imageBase64, !b64.isEmpty {
                return [(mimeType: attachmentMimeType, data: b64, name: "")]
            }
            return []
        }()
        if let first = validAttachments.first {
            payload["attachment"] = [
                "mimeType": first.mimeType,
                "data": first.data
            ]
        }
        if validAttachments.count > 1 {
            payload["attachments"] = validAttachments.map { item in
                [
                    "mimeType": item.mimeType,
                    "data": item.data,
                    "name": item.name
                ]
            }
        }
        request.httpBody = try? JSONSerialization.data(withJSONObject: payload)

        do {
            let (data, _) = try await session.data(for: request)
            let decoded = try JSONDecoder().decode(ChatResponse.self, from: data)
            if let q = decoded.quota {
                await MainActor.run {
                    if let u = q.used { self.dailyUsed = u }
                    if let l = q.limit, l > 0 { self.dailyLimit = l }
                }
            }
            return decoded.reply ?? decoded.error ?? "Sin respuesta del servidor."
        } catch {
            return "No se pudo conectar con el servidor de Nexus."
        }
    }

    func requestLiveVoiceToken() async -> (wsUrl: String, setupMessage: String?, error: String?) {
        guard let url = URL(string: backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/ai/live-token") else {
            return ("", nil, "Configura la URL del servidor en Ajustes.")
        }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")

        let payload: [String: Any] = [
            "userId": effectiveUserId,
            "isPremium": isPremium,
            "language": appLanguage,
            "userName": currentUserName
        ]
        request.httpBody = try? JSONSerialization.data(withJSONObject: payload)

        do {
            let (data, response) = try await session.data(for: request)
            let httpStatus = (response as? HTTPURLResponse)?.statusCode ?? 0
            guard let json = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
                return ("", nil, "Respuesta inválida del servidor de voz.")
            }
            if httpStatus >= 400 {
                let errMsg = (json["error"] as? String) ?? "No se pudo iniciar la sesión de voz."
                return ("", nil, errMsg)
            }
            if let quota = json["quota"] as? [String: Any] {
                await MainActor.run {
                    if let u = quota["used"] as? Int { self.dailyUsed = u }
                    if let l = quota["limit"] as? Int, l > 0 { self.dailyLimit = l }
                }
            }
            guard let wsUrl = json["wsUrl"] as? String, !wsUrl.isEmpty else {
                return ("", nil, (json["error"] as? String) ?? "El servidor no devolvió una dirección de voz.")
            }
            var setupMessage: String? = nil
            if let setupObj = json["setupPayload"] as? [String: Any],
               let setupData = try? JSONSerialization.data(withJSONObject: setupObj),
               let setupStr = String(data: setupData, encoding: .utf8) {
                setupMessage = setupStr
            }
            return (wsUrl, setupMessage, nil)
        } catch {
            return ("", nil, "No se pudo conectar con Áurea. Verifica tu conexión.")
        }
    }
}
