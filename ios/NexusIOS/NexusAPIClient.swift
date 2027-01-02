import Foundation
import Security

/// Identificador estable del dispositivo persistido en iOS Keychain (sobrevive a reinstalaciones).
enum NexusKeychainDeviceID {
    private static let service = "com.nexus.studios.ios.deviceid"
    private static let account = "promo_device_id"

    static func getOrCreate() -> String {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
            kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne
        ]
        var result: AnyObject?
        if SecItemCopyMatching(query as CFDictionary, &result) == errSecSuccess,
           let data = result as? Data,
           let existing = String(data: data, encoding: .utf8),
           !existing.isEmpty {
            return existing
        }
        let created = "ios_" + UUID().uuidString.replacingOccurrences(of: "-", with: "").lowercased().prefix(16)
        let newData = Data(created.utf8)
        let addQuery: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
            kSecValueData as String: newData,
            kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        ]
        SecItemDelete(addQuery as CFDictionary)
        SecItemAdd(addQuery as CFDictionary, nil)
        return String(created)
    }
}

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
    @Published var aiAssistantName: String {
        didSet {
            let clean = aiAssistantName.trimmingCharacters(in: .whitespacesAndNewlines)
            let finalName = clean.isEmpty ? "Áurea" : String(clean.prefix(32))
            UserDefaults.standard.set(finalName, forKey: "nexus_ai_assistant_name")
        }
    }
    @Published var aiVoiceName: String {
        didSet { UserDefaults.standard.set(aiVoiceName, forKey: "nexus_ai_voice_name") }
    }
    @Published var aiStyle: String {
        didSet { UserDefaults.standard.set(aiStyle, forKey: "nexus_ai_style") }
    }
    @Published var dailyUsed: Int = 0
    @Published var dailyLimit: Int = 30
    @Published var monthlyAttachmentsUsed: Int = 0
    @Published var availableUpdateVersion: String? = nil
    @Published var availableUpdateUrl: String? = nil
    @Published var availableUpdateNotes: String? = nil
    @Published var forceUpdateRequired: Bool = false
    @Published var emailVerified: Bool = UserDefaults.standard.bool(forKey: "nexus_email_verified") {
        didSet { UserDefaults.standard.set(emailVerified, forKey: "nexus_email_verified") }
    }
    @Published var socraticMirrorEnabled: Bool = UserDefaults.standard.bool(forKey: "nexus_socratic_mirror") {
        didSet { UserDefaults.standard.set(socraticMirrorEnabled, forKey: "nexus_socratic_mirror") }
    }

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
        if saved.isEmpty || !saved.hasPrefix("https://") {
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
        let savedAssistant = UserDefaults.standard.string(forKey: "nexus_ai_assistant_name")?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        self.aiAssistantName = savedAssistant.isEmpty ? "Áurea" : savedAssistant
        let savedVoice = UserDefaults.standard.string(forKey: "nexus_ai_voice_name")?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        self.aiVoiceName = savedVoice.isEmpty ? "Aoede" : savedVoice
        let savedStyle = UserDefaults.standard.string(forKey: "nexus_ai_style")?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        self.aiStyle = savedStyle.isEmpty ? "empathetic" : savedStyle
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
        Task { await self.detectUserGeoContextOnce() }
    }

    func detectUserGeoContextOnce() async {
        let savedCountry = UserDefaults.standard.string(forKey: "nexus_geo_country") ?? ""
        if !savedCountry.isEmpty { return }
        guard let url = URL(string: "https://get.geojs.io/v1/ip/geo.json") else { return }
        var req = URLRequest(url: url)
        req.timeoutInterval = 5
        do {
            let (data, resp) = try await session.data(for: req)
            guard (resp as? HTTPURLResponse)?.statusCode == 200,
                  let json = try JSONSerialization.jsonObject(with: data) as? [String: Any] else { return }
            if let city = json["city"] as? String { UserDefaults.standard.set(city, forKey: "nexus_geo_city") }
            if let region = json["region"] as? String { UserDefaults.standard.set(region, forKey: "nexus_geo_region") }
            if let country = json["country"] as? String { UserDefaults.standard.set(country, forKey: "nexus_geo_country") }
        } catch {}
    }

    func buildClientContext() -> [String: String] {
        let tz = TimeZone.current.identifier
        let localeId = appLanguage.isEmpty ? Locale.current.identifier : appLanguage
        let now = Date()
        let dateFmt = DateFormatter()
        dateFmt.locale = Locale(identifier: localeId)
        dateFmt.timeZone = TimeZone.current
        dateFmt.dateFormat = "EEEE, d 'de' MMMM 'de' yyyy"
        let timeFmt = DateFormatter()
        timeFmt.locale = Locale(identifier: localeId)
        timeFmt.timeZone = TimeZone.current
        timeFmt.timeStyle = .short
        timeFmt.dateStyle = .none

        return [
            "isoNow": ISO8601DateFormatter().string(from: now),
            "localDate": dateFmt.string(from: now),
            "localTime": timeFmt.string(from: now),
            "timezone": tz,
            "locale": localeId,
            "city": UserDefaults.standard.string(forKey: "nexus_geo_city") ?? "",
            "region": UserDefaults.standard.string(forKey: "nexus_geo_region") ?? "",
            "country": UserDefaults.standard.string(forKey: "nexus_geo_country") ?? ""
        ]
    }

    var effectiveUserId: String {
        let clean = currentUserEmail.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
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
        emailVerified = false
    }

    func checkForAppUpdate() {
        let base = backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/"))
        guard let url = URL(string: "\(base)/api/app/version") else { return }
        let current = (Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String) ?? "1.0.1"
        session.dataTask(with: url) { [weak self] data, resp, _ in
            guard (resp as? HTTPURLResponse)?.statusCode == 200,
                  let data = data,
                  let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
                  let latest = json["latestVersion"] as? String else { return }
            let iosUrl = (json["iosUrl"] as? String) ?? (json["repoUrl"] as? String) ?? "https://github.com/NXKNXWN2025/nexus-app/releases/latest"
            let notes = (json["releaseNotes"] as? String) ?? ""
            let minSupported = (json["minSupportedVersion"] as? String) ?? "1.0.0"
            let forceFlag = (json["forceUpdate"] as? Bool) ?? true
            if Self.isVersion(latest, newerThan: current) {
                let mustUpdate = forceFlag || Self.isVersion(minSupported, newerThan: current)
                DispatchQueue.main.async {
                    self?.availableUpdateVersion = latest
                    self?.availableUpdateUrl = iosUrl
                    self?.availableUpdateNotes = notes
                    self?.forceUpdateRequired = mustUpdate
                }
            } else {
                DispatchQueue.main.async {
                    self?.availableUpdateVersion = nil
                    self?.forceUpdateRequired = false
                }
            }
        }.resume()
    }

    private static func isVersion(_ candidate: String, newerThan current: String) -> Bool {
        let cParts = candidate.split(separator: ".").compactMap { Int($0) }
        let curParts = current.split(separator: ".").compactMap { Int($0) }
        let maxLen = max(cParts.count, curParts.count)
        for i in 0..<maxLen {
            let a = i < cParts.count ? cParts[i] : 0
            let b = i < curParts.count ? curParts[i] : 0
            if a != b { return a > b }
        }
        return false
    }

    func requestEmailVerification(email: String) async -> (ok: Bool, message: String, hint: String?) {
        let base = backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/"))
        guard let url = URL(string: "\(base)/api/auth/verify-email/request") else {
            return (false, "URL inválida.", nil)
        }
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.httpBody = try? JSONSerialization.data(withJSONObject: ["email": email.trimmingCharacters(in: .whitespacesAndNewlines)])
        do {
            let (data, resp) = try await session.data(for: req)
            let code = (resp as? HTTPURLResponse)?.statusCode ?? 0
            let json = (try? JSONSerialization.jsonObject(with: data) as? [String: Any]) ?? [:]
            if (200...299).contains(code), (json["success"] as? Bool) == true {
                let hint = json["verificationCodeHint"] as? String
                let msg = hint != nil
                    ? "Código generado (verificación en app): \(hint!)"
                    : "Te enviamos un código de 6 dígitos a tu correo."
                return (true, msg, hint)
            }
            return (false, (json["error"] as? String) ?? "No se pudo solicitar el código.", nil)
        } catch {
            return (false, "Sin conexión con el servidor.", nil)
        }
    }

    func confirmEmailVerification(email: String, code: String) async -> (ok: Bool, message: String) {
        let base = backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/"))
        guard let url = URL(string: "\(base)/api/auth/verify-email/confirm") else {
            return (false, "URL inválida.")
        }
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.httpBody = try? JSONSerialization.data(withJSONObject: [
            "email": email.trimmingCharacters(in: .whitespacesAndNewlines),
            "code": code.trimmingCharacters(in: .whitespacesAndNewlines)
        ])
        do {
            let (data, resp) = try await session.data(for: req)
            let status = (resp as? HTTPURLResponse)?.statusCode ?? 0
            let json = (try? JSONSerialization.jsonObject(with: data) as? [String: Any]) ?? [:]
            if (200...299).contains(status), (json["emailVerified"] as? Bool) == true {
                await MainActor.run { self.emailVerified = true }
                return (true, "Correo verificado correctamente.")
            }
            return (false, (json["error"] as? String) ?? "Código inválido o expirado.")
        } catch {
            return (false, "Sin conexión con el servidor.")
        }
    }

    func deleteAccount(password: String) async -> (ok: Bool, message: String) {
        let base = backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/"))
        guard let url = URL(string: "\(base)/api/auth/account") else {
            return (false, "URL inválida.")
        }
        var req = URLRequest(url: url)
        req.httpMethod = "DELETE"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        if let token = authToken, !token.isEmpty {
            req.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        }
        req.httpBody = try? JSONSerialization.data(withJSONObject: [
            "email": currentUserEmail,
            "password": password
        ])
        do {
            let (data, resp) = try await session.data(for: req)
            let status = (resp as? HTTPURLResponse)?.statusCode ?? 0
            let json = (try? JSONSerialization.jsonObject(with: data) as? [String: Any]) ?? [:]
            if (200...299).contains(status), (json["deleted"] as? Bool) == true {
                await MainActor.run {
                    self.logout()
                    self.currentUserName = "Usuario"
                    self.currentUserLicense = ""
                    NexusMemoryStore.clearAll()
                    _ = ChatThreadStore.clearAll()
                    UserDefaults.standard.removeObject(forKey: "nexus_journal_entries")
                    UserDefaults.standard.removeObject(forKey: NexusHabitsStore.storageKey)
                    UserDefaults.standard.removeObject(forKey: NexusHealthKitManager.summaryKey)
                }
                return (true, "Cuenta y datos eliminados permanentemente.")
            }
            return (false, (json["error"] as? String) ?? "No se pudo eliminar la cuenta.")
        } catch {
            return (false, "Sin conexión con el servidor.")
        }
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

    var googleOAuthStartURL: URL? {
        let base = backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/"))
        return URL(string: "\(base)/api/auth/google/start?platform=ios")
    }

    func applyGoogleOAuthCallback(url: URL) async -> (Bool, String) {
        guard let comps = URLComponents(url: url, resolvingAgainstBaseURL: false) else {
            return (false, "Respuesta inválida de Google.")
        }
        let items = comps.queryItems ?? []
        func q(_ key: String) -> String {
            items.first(where: { $0.name == key })?.value ?? ""
        }
        let err = q("error")
        if !err.isEmpty {
            return (false, err)
        }
        let token = q("token")
        let email = q("email")
        let name = q("name")
        let isPrem = q("isPremium") == "1"
        let days = Int(q("remainingDays")) ?? 0
        guard !token.isEmpty, !email.isEmpty else {
            return (false, "No se recibió sesión válida de Google.")
        }
        await MainActor.run {
            self.authToken = token
            self.currentUserEmail = email
            self.currentUserName = name.isEmpty ? (email.split(separator: "@").first.map(String.init) ?? "Usuario") : name
            self.isPremium = isPrem
            self.remainingDays = days
            self.dailyLimit = isPrem ? 100 : 30
            self.emailVerified = true
        }
        _ = await self.syncSubscription()
        return (true, "Bienvenido, \(name.isEmpty ? email : name)")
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
        let cleanCode = code.trimmingCharacters(in: .whitespacesAndNewlines)
        let normCode = cleanCode.lowercased()
        let savedUsed = Set(UserDefaults.standard.stringArray(forKey: "nexus_redeemed_promos") ?? [])
        if savedUsed.contains(normCode) {
            return (false, "Ya has utilizado este código promocional anteriormente.")
        }
        guard let url = URL(string: backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/payments/promo/redeem") else {
            return (false, "URL inválida")
        }
        let deviceId = NexusKeychainDeviceID.getOrCreate()
        let email = currentUserEmail.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let promoUserId = email.contains("@") ? email : deviceId

        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        let body: [String: String] = [
            "user_id": promoUserId,
            "code": cleanCode,
            "device_id": deviceId
        ]
        request.httpBody = try? JSONSerialization.data(withJSONObject: body)

        do {
            let (data, _) = try await session.data(for: request)
            let decoded = try JSONDecoder().decode(PromoRedeemResponse.self, from: data)
            if decoded.success == true {
                let days = decoded.durationDays ?? 7
                var nextUsed = savedUsed
                nextUsed.insert(normCode)
                UserDefaults.standard.set(Array(nextUsed), forKey: "nexus_redeemed_promos")
                await MainActor.run {
                    self.isPremium = true
                    self.remainingDays = days
                    self.dailyLimit = 100
                }
                return (true, decoded.message ?? "¡Cupón activado! Tienes \(days) días de Plan Profesional.")
            }
            let errText = decoded.error ?? "Código inválido o ya utilizado."
            if errText.lowercased().contains("anteriormente") || errText.lowercased().contains("ya has utilizado") {
                var nextUsed = savedUsed
                nextUsed.insert(normCode)
                UserDefaults.standard.set(Array(nextUsed), forKey: "nexus_redeemed_promos")
            }
            return (false, errText)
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

    func sendChat(
        text: String,
        history: [[String: String]] = [],
        isProfessional: Bool = false
    ) async -> (reply: String?, error: String?) {
        let out = await sendChatMessage(text, history: history, isProfessional: isProfessional)
        let trimmed = out.trimmingCharacters(in: .whitespacesAndNewlines)
        return trimmed.isEmpty ? (nil, "Sin respuesta") : (trimmed, nil)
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
        let memoryContext = NexusMemoryStore.buildMemoryContext(query: text, limit: 6)
        let continuity = SessionContinuityStore.latest()
        let habitsSummary = NexusHabitsStore.shared.contextSummary()
        let healthSummary = (UserDefaults.standard.string(forKey: NexusHealthKitManager.summaryKey) ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        var extraBlocks: [String] = []
        if !continuity.isEmpty { extraBlocks.append("Continuidad de la sesión anterior:\n\(continuity)") }
        if !memoryContext.isEmpty { extraBlocks.append("Memoria previa relevante del usuario:\n\(memoryContext)") }
        if !habitsSummary.isEmpty { extraBlocks.append("Rutina actual:\n\(habitsSummary)") }
        if !healthSummary.isEmpty { extraBlocks.append("Bienestar físico reciente (Apple Salud - adapta tu tono si hay poco sueño o estrés):\n\(healthSummary)") }
        extraBlocks.append(NexusAIActionParser.promptInstructions)
        let memoryBlock = extraBlocks.isEmpty ? "" : "\n\n" + extraBlocks.joined(separator: "\n\n")

        let styleInstruction: String = {
            switch aiStyle {
            case "practical": return "Estilo: directo y práctico, prioriza pasos concretos y accionables."
            case "analytical": return "Estilo: analítico y socrático, cuestiona supuestos con respeto y desglosa sesgos."
            case "clinical": return "Estilo: clínico profundo basado en evidencia (TCC, ACT, EFT, sistémica)."
            default: return "Estilo: cálido y empático, prioriza validación emocional y escucha serena."
            }
        }()

        let systemPrompt = isProfessional
            ? "Eres Nexus Profesional, psicólogo clínico senior y copiloto basado en DSM-5-TR y CIE-11. \(styleInstruction) Fecha y hora local actual del usuario: \(currentDateTimeStr). Responde con rigor clínico, estructura clara y trato humano maduro (nada infantil, cero juicios). Analiza el contexto a fondo y mantén seguimiento continuo.\(memoryBlock)"
            : "Eres \(aiAssistantName), psicólogo clínico senior y acompañante emocional maduro. \(styleInstruction) Tu ÚNICO nombre es \(aiAssistantName); no te llames Áurea ni Nexus si el usuario eligió otro nombre, incluso si esos nombres aparecen en recuerdos previos. Fecha y hora local actual del usuario: \(currentDateTimeStr). Combina estructura clara con calidez humana real: nada infantil, sin clichés, sin juicios, sin emojis. Si un audio o mensaje llega poco claro o cortado, pide brevemente que lo aclare en vez de adivinar. Analiza muy bien el contexto de lo que la persona comparte, ten en cuenta la hora actual y haz seguimiento continuo.\(memoryBlock)"

        var apiMessages = Array(history.suffix(12))
        apiMessages.append(["role": "user", "content": text])

        var payload: [String: Any] = [
            "userId": effectiveUserId,
            "isPremium": isPremium,
            "isProfessional": isProfessional,
            "socraticMirror": socraticMirrorEnabled,
            "relationshipGraph": NexusRelationshipGraphStore.contextSummary(),
            "language": appLanguage,
            "reasoningMode": "auto",
            "clientContext": buildClientContext(),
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
            let replyText = decoded.reply ?? decoded.error ?? "Sin respuesta del servidor."
            if let r = decoded.reply, !r.isEmpty {
                NexusMemoryStore.extractAndStoreFromTurn(userText: text, aiText: r)
            }
            return replyText
        } catch {
            return "No se pudo conectar con el servidor de Nexus."
        }
    }

    func requestLiveVoiceToken(
        assistantName: String? = nil,
        sessionTitle: String = "",
        memoryContext: String = "",
        resumeHandle: String? = nil,
        visionEnabled: Bool = false,
        sessionMode: String = "individual",
        otherPersonName: String = "",
        relationshipContext: String = "",
        debateListenMode: Bool = false,
        turnPace: String = "natural"
    ) async -> (wsUrl: String, setupMessage: String?, error: String?) {
        guard let url = URL(string: backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/ai/live-token") else {
            return ("", nil, "Configura la URL del servidor en Ajustes.")
        }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")

        let habitsSummary = NexusHabitsStore.shared.contextSummary()
        let healthSummary = (UserDefaults.standard.string(forKey: NexusHealthKitManager.summaryKey) ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        var mergedMemory = memoryContext
        if !habitsSummary.isEmpty { mergedMemory += (mergedMemory.isEmpty ? "" : "\n") + habitsSummary }
        if !healthSummary.isEmpty { mergedMemory += (mergedMemory.isEmpty ? "" : "\n") + "Apple Salud: \(healthSummary)" }

        let resolvedName = (assistantName ?? aiAssistantName).trimmingCharacters(in: .whitespacesAndNewlines)
        let continuity = SessionContinuityStore.latest()
        let dossier = sessionMode == "mediation" ? RelationshipCaseDossierStore.summaryFor(otherPersonName: otherPersonName) : ""
        var payload: [String: Any] = [
            "userId": effectiveUserId,
            "isPremium": isPremium,
            "language": appLanguage,
            "userName": currentUserName,
            "assistantName": resolvedName.isEmpty ? "Áurea" : resolvedName,
            "voiceName": aiVoiceName,
            "assistantStyle": aiStyle,
            "socraticMirror": socraticMirrorEnabled,
            "relationshipGraph": NexusRelationshipGraphStore.contextSummary(),
            "sessionTitle": sessionTitle,
            "memoryContext": mergedMemory,
            "continuitySummary": continuity,
            "caseDossier": dossier,
            "visionEnabled": visionEnabled,
            "sessionMode": sessionMode == "mediation" ? "mediation" : "individual",
            "otherPersonName": String(otherPersonName.trimmingCharacters(in: .whitespacesAndNewlines).prefix(40)),
            "relationshipContext": String(relationshipContext.trimmingCharacters(in: .whitespacesAndNewlines).prefix(40)),
            "debateListenMode": debateListenMode,
            "turnPace": turnPace,
            "clientContext": buildClientContext()
        ]
        if let handle = resumeHandle, !handle.isEmpty {
            payload["resumeHandle"] = handle
        }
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
            return ("", nil, "No se pudo conectar con \(resolvedName.isEmpty ? "Áurea" : resolvedName). Verifica tu conexión.")
        }
    }

    func recordLiveTurn(sessionTitle: String, userMessage: String, assistantReply: String) {
        let cleanUser = userMessage.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanAi = assistantReply.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleanUser.isEmpty || !cleanAi.isEmpty else { return }
        guard let url = URL(string: backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/ai/live-turn") else { return }

        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        let payload: [String: Any] = [
            "userId": effectiveUserId,
            "sessionTitle": sessionTitle,
            "userMessage": cleanUser,
            "assistantReply": cleanAi
        ]
        request.httpBody = try? JSONSerialization.data(withJSONObject: payload)
        let sess = self.session
        Task.detached(priority: .utility) {
            _ = try? await sess.data(for: request)
        }
    }

    func generateSoapNote(transcript: String, patientContext: String = "") async -> (String?, String?) {
        guard let url = URL(string: backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/ai/soap") else {
            return (nil, "URL inválida")
        }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        let body: [String: Any] = [
            "userId": effectiveUserId,
            "isPremium": isPremium,
            "language": appLanguage,
            "transcript": String(transcript.prefix(12000)),
            "patientContext": patientContext
        ]
        request.httpBody = try? JSONSerialization.data(withJSONObject: body)
        do {
            let (data, resp) = try await session.data(for: request)
            let code = (resp as? HTTPURLResponse)?.statusCode ?? 0
            let json = (try? JSONSerialization.jsonObject(with: data) as? [String: Any]) ?? [:]
            if code >= 400 { return (nil, json["error"] as? String ?? "No se pudo generar la nota SOAP.") }
            return (json["soap"] as? String, nil)
        } catch {
            return (nil, "Sin conexión para generar la nota SOAP.")
        }
    }

    func analyzeThoughts(text: String) async -> (String?, String?) {
        guard let url = URL(string: backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/ai/analyze-thoughts") else {
            return (nil, "URL inválida")
        }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        let body: [String: Any] = [
            "userId": effectiveUserId,
            "isPremium": isPremium,
            "language": appLanguage,
            "text": String(text.prefix(4000))
        ]
        request.httpBody = try? JSONSerialization.data(withJSONObject: body)
        do {
            let (data, resp) = try await session.data(for: request)
            let code = (resp as? HTTPURLResponse)?.statusCode ?? 0
            let json = (try? JSONSerialization.jsonObject(with: data) as? [String: Any]) ?? [:]
            if code >= 400 { return (nil, json["error"] as? String ?? "No se pudo analizar el pensamiento.") }
            return (json["analysis"] as? String, nil)
        } catch {
            return (nil, "Sin conexión para analizar pensamientos.")
        }
    }

    func generateSessionSummary(sessionTitle: String, turns: [(role: String, text: String)], otherPersonName: String = "") async -> String? {
        guard !turns.isEmpty,
              let url = URL(string: backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/ai/session-summary") else {
            return nil
        }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        let mapped = turns.suffix(14).map { ["role": $0.role, "text": String($0.text.prefix(350))] }
        let body: [String: Any] = [
            "sessionTitle": sessionTitle,
            "language": appLanguage,
            "otherPersonName": otherPersonName,
            "turns": mapped
        ]
        request.httpBody = try? JSONSerialization.data(withJSONObject: body)
        do {
            let (data, _) = try await session.data(for: request)
            let json = (try? JSONSerialization.jsonObject(with: data) as? [String: Any]) ?? [:]
            let s = (json["summary"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            return s.isEmpty ? nil : s
        } catch {
            return nil
        }
    }

    func synthesizeSpeech(text: String) async -> (audioData: Data?, mimeType: String?, error: String?) {
        let clean = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty,
              let url = URL(string: backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/ai/tts") else {
            return (nil, nil, "No hay texto para leer en voz alta.")
        }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.timeoutInterval = 45
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        let body: [String: Any] = [
            "text": String(clean.prefix(2600)),
            "voiceName": aiVoiceName,
            "language": appLanguage
        ]
        request.httpBody = try? JSONSerialization.data(withJSONObject: body)
        do {
            let (data, resp) = try await session.data(for: request)
            let code = (resp as? HTTPURLResponse)?.statusCode ?? 0
            let json = (try? JSONSerialization.jsonObject(with: data) as? [String: Any]) ?? [:]
            if code >= 400 {
                return (nil, nil, (json["error"] as? String) ?? "No se pudo reproducir la voz de la IA.")
            }
            guard let b64 = json["audioBase64"] as? String,
                  let audioData = Data(base64Encoded: b64) else {
                return (nil, nil, "Respuesta de audio inválida.")
            }
            let mime = (json["mimeType"] as? String) ?? "audio/wav"
            return (audioData, mime, nil)
        } catch {
            return (nil, nil, "Sin conexión para reproducir la voz.")
        }
    }

    func analyzeChatDynamics(transcript: String, attachments: [(mimeType: String, data: String, name: String)] = []) async -> (String?, String?) {
        guard let url = URL(string: backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/ai/analyze-chat") else {
            return (nil, "URL inválida")
        }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        var body: [String: Any] = [
            "userId": effectiveUserId,
            "isPremium": isPremium,
            "language": appLanguage,
            "transcript": String(transcript.prefix(12000))
        ]
        if !attachments.isEmpty {
            body["attachments"] = attachments.prefix(10).map { ["mimeType": $0.mimeType, "data": $0.data, "name": $0.name] }
        }
        request.httpBody = try? JSONSerialization.data(withJSONObject: body)
        do {
            let (data, resp) = try await session.data(for: request)
            let code = (resp as? HTTPURLResponse)?.statusCode ?? 0
            let json = (try? JSONSerialization.jsonObject(with: data) as? [String: Any]) ?? [:]
            if code >= 400 { return (nil, json["error"] as? String ?? "No se pudo analizar la conversación.") }
            return (json["analysis"] as? String, nil)
        } catch {
            return (nil, "Sin conexión para analizar la conversación.")
        }
    }

    func evaluateRoleplay(partnerName: String, relation: String, scenario: String, turns: [(role: String, text: String)]) async -> (String?, String?) {
        guard let url = URL(string: backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/ai/roleplay-feedback") else {
            return (nil, "URL inválida")
        }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        let body: [String: Any] = [
            "userId": effectiveUserId,
            "isPremium": isPremium,
            "language": appLanguage,
            "partnerName": partnerName,
            "relation": relation,
            "scenario": scenario,
            "turns": turns.suffix(24).map { ["role": $0.role, "text": String($0.text.prefix(500))] }
        ]
        request.httpBody = try? JSONSerialization.data(withJSONObject: body)
        do {
            let (data, resp) = try await session.data(for: request)
            let code = (resp as? HTTPURLResponse)?.statusCode ?? 0
            let json = (try? JSONSerialization.jsonObject(with: data) as? [String: Any]) ?? [:]
            if code >= 400 { return (nil, json["error"] as? String ?? "No se pudo evaluar el ensayo.") }
            return (json["feedback"] as? String, nil)
        } catch {
            return (nil, "Sin conexión para evaluar el ensayo.")
        }
    }

    func semanticHistorySearch(query: String, historyDigest: String) async -> (String?, String?) {
        guard let url = URL(string: backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/ai/semantic-search") else {
            return (nil, "URL inválida")
        }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        let body: [String: Any] = [
            "userId": effectiveUserId,
            "isPremium": isPremium,
            "language": appLanguage,
            "query": String(query.prefix(600)),
            "historyDigest": String(historyDigest.prefix(18000))
        ]
        request.httpBody = try? JSONSerialization.data(withJSONObject: body)
        do {
            let (data, resp) = try await session.data(for: request)
            let code = (resp as? HTTPURLResponse)?.statusCode ?? 0
            let json = (try? JSONSerialization.jsonObject(with: data) as? [String: Any]) ?? [:]
            if code >= 400 { return (nil, json["error"] as? String ?? "No se pudo buscar en el historial.") }
            return (json["answer"] as? String, nil)
        } catch {
            return (nil, "Sin conexión para buscar en el historial.")
        }
    }

    func generateAmbientConsultation(transcript: String, patientName: String) async -> (String?, String?) {
        guard let url = URL(string: backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/ai/ambient-consultation") else {
            return (nil, "URL inválida")
        }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        let body: [String: Any] = [
            "userId": effectiveUserId,
            "isPremium": isPremium,
            "language": appLanguage,
            "patientName": String(patientName.prefix(80)),
            "transcript": String(transcript.prefix(18000))
        ]
        request.httpBody = try? JSONSerialization.data(withJSONObject: body)
        do {
            let (data, resp) = try await session.data(for: request)
            let code = (resp as? HTTPURLResponse)?.statusCode ?? 0
            let json = (try? JSONSerialization.jsonObject(with: data) as? [String: Any]) ?? [:]
            if code >= 400 { return (nil, json["error"] as? String ?? "No se pudo generar la historia clínica.") }
            return (json["report"] as? String, nil)
        } catch {
            return (nil, "Sin conexión para generar la historia clínica.")
        }
    }

    func reflectFutureCapsule(originalText: String, createdAt: String, currentContext: String) async -> (String?, String?) {
        guard let url = URL(string: backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/ai/capsule-reflection") else {
            return (nil, "URL inválida")
        }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        let body: [String: Any] = [
            "userId": effectiveUserId,
            "isPremium": isPremium,
            "language": appLanguage,
            "originalText": String(originalText.prefix(4000)),
            "createdAt": createdAt,
            "currentContext": String(currentContext.prefix(3000))
        ]
        request.httpBody = try? JSONSerialization.data(withJSONObject: body)
        do {
            let (data, resp) = try await session.data(for: request)
            let code = (resp as? HTTPURLResponse)?.statusCode ?? 0
            let json = (try? JSONSerialization.jsonObject(with: data) as? [String: Any]) ?? [:]
            if code >= 400 { return (nil, json["error"] as? String ?? "No se pudo analizar la cápsula.") }
            return (json["reflection"] as? String, nil)
        } catch {
            return (nil, "Sin conexión para analizar la cápsula.")
        }
    }
}
