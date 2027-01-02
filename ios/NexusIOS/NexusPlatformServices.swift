import Foundation
import UIKit
import CryptoKit
import UserNotifications
import HealthKit
import Network

// MARK: - 0. Monitor de conexión en tiempo real & sesión HTTP optimizada

enum NexusSharedSession {
    static let session: URLSession = {
        let cfg = URLSessionConfiguration.default
        cfg.timeoutIntervalForRequest = 20
        cfg.timeoutIntervalForResource = 45
        cfg.waitsForConnectivity = true
        return URLSession(configuration: cfg)
    }()
}

final class NexusNetworkMonitor: ObservableObject {
    static let shared = NexusNetworkMonitor()
    private let monitor = NWPathMonitor()
    private let queue = DispatchQueue(label: "com.nexus.studios.network")
    @Published var isOnline: Bool = true

    private init() {
        monitor.pathUpdateHandler = { [weak self] path in
            let online = path.status == .satisfied
            DispatchQueue.main.async {
                self?.isOnline = online
            }
        }
        monitor.start(queue: queue)
    }
}

// MARK: - 1. Telemetría automática de crashes (sin PII)

final class NexusCrashReporter {
    static let shared = NexusCrashReporter()
    private static let pendingKey = "nexus_pending_crash_report_v1"
    private static let baseURL = "https://nexus-backend-b0vm.onrender.com"
    private var installed = false

    private init() {}

    func install() {
        guard !installed else { return }
        installed = true

        NSSetUncaughtExceptionHandler { exception in
            let info: [String: String] = [
                "platform": "ios",
                "appVersion": Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "1.0.1",
                "osVersion": UIDevice.current.systemVersion,
                "screen": "runtime",
                "errorType": exception.name.rawValue,
                "message": NexusCrashReporter.sanitize(exception.reason ?? "Uncaught NSException"),
                "stack": exception.callStackSymbols.prefix(20).joined(separator: "\n")
            ]
            if let data = try? JSONSerialization.data(withJSONObject: info) {
                UserDefaults.standard.set(data, forKey: NexusCrashReporter.pendingKey)
            }
        }

        uploadPendingIfNeeded()
    }

    private static func sanitize(_ raw: String) -> String {
        let emailPattern = "[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}"
        let cleaned = raw.replacingOccurrences(of: emailPattern, with: "[EMAIL]", options: [.regularExpression, .caseInsensitive])
        return String(cleaned.prefix(400))
    }

    func uploadPendingIfNeeded() {
        guard let data = UserDefaults.standard.data(forKey: Self.pendingKey),
              let url = URL(string: "\(Self.baseURL)/api/telemetry/crash") else { return }
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.httpBody = data

        NexusSharedSession.session.dataTask(with: req) { _, resp, _ in
            if let http = resp as? HTTPURLResponse, (200...299).contains(http.statusCode) {
                UserDefaults.standard.removeObject(forKey: Self.pendingKey)
            }
        }.resume()
    }

    func reportNonFatal(screen: String, errorType: String, message: String) {
        guard let url = URL(string: "\(Self.baseURL)/api/telemetry/crash") else { return }
        let payload: [String: String] = [
            "platform": "ios",
            "appVersion": Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "1.0.1",
            "osVersion": UIDevice.current.systemVersion,
            "screen": screen,
            "errorType": errorType,
            "message": Self.sanitize(message),
            "stack": ""
        ]
        guard let data = try? JSONSerialization.data(withJSONObject: payload) else { return }
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.httpBody = data
        NexusSharedSession.session.dataTask(with: req).resume()
    }
}

// MARK: - 2. Hábitos, sueño y medicación diaria

struct NexusHabitItem: Identifiable, Codable, Equatable {
    let id: UUID
    var title: String
    var category: String
    var reminderEnabled: Bool
    var reminderHour: Int
    var reminderMinute: Int
    var completedDates: [String] // "yyyy-MM-dd"

    init(
        id: UUID = UUID(),
        title: String,
        category: String = "bienestar",
        reminderEnabled: Bool = false,
        reminderHour: Int = 20,
        reminderMinute: Int = 0,
        completedDates: [String] = []
    ) {
        self.id = id
        self.title = title
        self.category = category
        self.reminderEnabled = reminderEnabled
        self.reminderHour = reminderHour
        self.reminderMinute = reminderMinute
        self.completedDates = completedDates
    }
}

final class NexusHabitsStore: ObservableObject {
    static let shared = NexusHabitsStore()
    static let storageKey = "nexus_habits_v1"

    @Published var habits: [NexusHabitItem] = []

    private let dayFormatter: DateFormatter = {
        let f = DateFormatter()
        f.dateFormat = "yyyy-MM-dd"
        f.locale = Locale(identifier: "en_US_POSIX")
        return f
    }()

    private init() {
        reloadFromDisk()
    }

    func todayKey() -> String {
        dayFormatter.string(from: Date())
    }

    func last7DayKeys() -> [String] {
        let cal = Calendar.current
        return (0..<7).reversed().compactMap { offset in
            cal.date(byAdding: .day, value: -offset, to: Date()).map { dayFormatter.string(from: $0) }
        }
    }

    func reloadFromDisk() {
        if let data = UserDefaults.standard.data(forKey: Self.storageKey),
           let decoded = try? JSONDecoder().decode([NexusHabitItem].self, from: data),
           !decoded.isEmpty {
            self.habits = decoded
            return
        }
        // Presets iniciales saludables
        self.habits = [
            NexusHabitItem(title: "Sueño reparador (7–8 h)", category: "sueño"),
            NexusHabitItem(title: "Hidratación suficiente", category: "bienestar"),
            NexusHabitItem(title: "Movimiento / ejercicio (20 min)", category: "actividad"),
            NexusHabitItem(title: "Medicación recetada", category: "salud"),
            NexusHabitItem(title: "Respiración o pausa consciente", category: "mente")
        ]
        save()
    }

    private func save() {
        if let data = try? JSONEncoder().encode(habits) {
            UserDefaults.standard.set(data, forKey: Self.storageKey)
        }
    }

    func isCompletedToday(_ habit: NexusHabitItem) -> Bool {
        habit.completedDates.contains(todayKey())
    }

    func toggleToday(id: UUID) {
        guard let idx = habits.firstIndex(where: { $0.id == id }) else { return }
        let key = todayKey()
        if let existing = habits[idx].completedDates.firstIndex(of: key) {
            habits[idx].completedDates.remove(at: existing)
        } else {
            habits[idx].completedDates.append(key)
        }
        save()
    }

    func addHabit(title: String, category: String = "bienestar", reminderEnabled: Bool = false, hour: Int = 20, minute: Int = 0) {
        let clean = title.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        let item = NexusHabitItem(
            title: String(clean.prefix(64)),
            category: category,
            reminderEnabled: reminderEnabled,
            reminderHour: hour,
            reminderMinute: minute
        )
        habits.append(item)
        save()
        if reminderEnabled {
            NexusSmartAlertManager.shared.scheduleHabitReminder(id: item.id.uuidString, title: item.title, hour: hour, minute: minute)
        }
    }

    func toggleReminder(id: UUID) {
        guard let idx = habits.firstIndex(where: { $0.id == id }) else { return }
        habits[idx].reminderEnabled.toggle()
        let item = habits[idx]
        save()
        if item.reminderEnabled {
            NexusSmartAlertManager.shared.scheduleHabitReminder(id: item.id.uuidString, title: item.title, hour: item.reminderHour, minute: item.reminderMinute)
        } else {
            NexusSmartAlertManager.shared.cancelHabitReminder(id: item.id.uuidString)
        }
    }

    func deleteHabit(id: UUID) {
        habits.removeAll { $0.id == id }
        save()
        NexusSmartAlertManager.shared.cancelHabitReminder(id: id.uuidString)
    }

    func streakDays(for habit: NexusHabitItem) -> Int {
        let set = Set(habit.completedDates)
        var streak = 0
        let cal = Calendar.current
        for offset in 0..<60 {
            guard let date = cal.date(byAdding: .day, value: -offset, to: Date()) else { break }
            let key = dayFormatter.string(from: date)
            if set.contains(key) {
                streak += 1
            } else if offset == 0 {
                continue
            } else {
                break
            }
        }
        return streak
    }

    var todayCompletionRatio: Double {
        guard !habits.isEmpty else { return 0 }
        let done = habits.filter { isCompletedToday($0) }.count
        return Double(done) / Double(habits.count)
    }

    var todayDoneCount: Int {
        habits.filter { isCompletedToday($0) }.count
    }

    func contextSummary() -> String {
        guard !habits.isEmpty else { return "" }
        let doneTitles = habits.filter { isCompletedToday($0) }.map(\.title)
        let pendingTitles = habits.filter { !isCompletedToday($0) }.map(\.title)
        var parts: [String] = ["Hábitos de hoy (\(doneTitles.count)/\(habits.count))"]
        if !doneTitles.isEmpty {
            parts.append("completados: \(doneTitles.prefix(5).joined(separator: ", "))")
        }
        if !pendingTitles.isEmpty {
            parts.append("pendientes: \(pendingTitles.prefix(4).joined(separator: ", "))")
        }
        return parts.joined(separator: "; ")
    }
}

// MARK: - 3. Sincronización cifrada AES-256-GCM en la nube

final class NexusCloudSyncManager: ObservableObject {
    static let shared = NexusCloudSyncManager()
    private static let baseURL = "https://nexus-backend-b0vm.onrender.com"

    @Published var isSyncing = false
    @Published var lastSyncMessage: String = ""
    @Published var lastSyncDate: Date? = UserDefaults.standard.object(forKey: "nexus_last_cloud_sync") as? Date

    private init() {}

    private func deriveKey(userId: String, email: String) -> SymmetricKey {
        let seed = "nexus-e2ee-v1:\(userId.trimmingCharacters(in: .whitespacesAndNewlines)):\(email.trimmingCharacters(in: .whitespacesAndNewlines).lowercased())"
        let digest = SHA256.hash(data: Data(seed.utf8))
        return SymmetricKey(data: digest)
    }

    private func encryptPayload(_ plainData: Data, userId: String, email: String) throws -> String {
        let key = deriveKey(userId: userId, email: email)
        let sealed = try AES.GCM.seal(plainData, using: key)
        guard let combined = sealed.combined else {
            throw NSError(domain: "NexusSync", code: -1, userInfo: [NSLocalizedDescriptionKey: "AES-GCM combine failed"])
        }
        return combined.base64EncodedString()
    }

    private func decryptPayload(_ base64: String, userId: String, email: String) throws -> Data {
        guard let raw = Data(base64Encoded: base64) else {
            throw NSError(domain: "NexusSync", code: -2, userInfo: [NSLocalizedDescriptionKey: "Invalid base64 payload"])
        }
        let key = deriveKey(userId: userId, email: email)
        let box = try AES.GCM.SealedBox(combined: raw)
        return try AES.GCM.open(box, using: key)
    }

    private func buildSnapshot() -> Data? {
        let defaults = UserDefaults.standard
        var map: [String: String] = [:]
        let keys = [
            ChatThreadStore.storageKey,
            NexusMemoryStore.storageKey,
            NexusHabitsStore.storageKey,
            "nexus_journal_entries",
            "nexus_support_contacts"
        ]
        for k in keys {
            if let d = defaults.data(forKey: k) {
                map[k] = d.base64EncodedString()
            }
        }
        if let name = defaults.string(forKey: "nexus_ai_assistant_name") {
            map["nexus_ai_assistant_name"] = name
        }
        if let activeId = defaults.string(forKey: ChatThreadStore.activeIdKey) {
            map[ChatThreadStore.activeIdKey] = activeId
        }
        return try? JSONSerialization.data(withJSONObject: map)
    }

    private func applySnapshot(_ data: Data) {
        guard let map = try? JSONSerialization.jsonObject(with: data) as? [String: String] else { return }
        let defaults = UserDefaults.standard
        let dataKeys = [
            ChatThreadStore.storageKey,
            NexusMemoryStore.storageKey,
            NexusHabitsStore.storageKey,
            "nexus_journal_entries",
            "nexus_support_contacts"
        ]
        for k in dataKeys {
            if let b64 = map[k], let raw = Data(base64Encoded: b64) {
                defaults.set(raw, forKey: k)
            }
        }
        if let name = map["nexus_ai_assistant_name"], !name.isEmpty {
            defaults.set(name, forKey: "nexus_ai_assistant_name")
        }
        if let activeId = map[ChatThreadStore.activeIdKey], !activeId.isEmpty {
            defaults.set(activeId, forKey: ChatThreadStore.activeIdKey)
        }
        DispatchQueue.main.async {
            NexusHabitsStore.shared.reloadFromDisk()
            NotificationCenter.default.post(name: Notification.Name("NexusCloudSyncRestored"), object: nil)
        }
    }

    func syncNow(api: NexusAPIClient, completion: ((Bool, String) -> Void)? = nil) {
        let userId = api.effectiveUserId
        guard !userId.isEmpty, let snapshot = buildSnapshot() else {
            completion?(false, "No hay datos para sincronizar.")
            return
        }
        guard let encodedUserId = userId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed),
              let url = URL(string: "\(Self.baseURL)/api/backup/\(encodedUserId)") else {
            completion?(false, "URL inválida.")
            return
        }

        guard let encrypted = try? encryptPayload(snapshot, userId: userId, email: api.currentUserEmail),
              let body = try? JSONSerialization.data(withJSONObject: ["payload": encrypted]) else {
            completion?(false, "No se pudo cifrar el respaldo.")
            return
        }

        DispatchQueue.main.async { self.isSyncing = true }
        var req = URLRequest(url: url)
        req.httpMethod = "PUT"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.httpBody = body

        NexusSharedSession.session.dataTask(with: req) { [weak self] _, resp, err in
            let code = (resp as? HTTPURLResponse)?.statusCode ?? 0
            let ok = err == nil && (200...299).contains(code)
            let msg = ok
                ? "Respaldo cifrado sincronizado correctamente."
                : "No se pudo sincronizar en este momento."
            DispatchQueue.main.async {
                self?.isSyncing = false
                self?.lastSyncMessage = msg
                if ok {
                    let now = Date()
                    self?.lastSyncDate = now
                    UserDefaults.standard.set(now, forKey: "nexus_last_cloud_sync")
                }
                completion?(ok, msg)
            }
        }.resume()
    }

    func restoreNow(api: NexusAPIClient, completion: ((Bool, String) -> Void)? = nil) {
        let userId = api.effectiveUserId
        guard let encodedUserId = userId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed),
              let url = URL(string: "\(Self.baseURL)/api/backup/\(encodedUserId)") else {
            completion?(false, "URL inválida.")
            return
        }

        DispatchQueue.main.async { self.isSyncing = true }
        NexusSharedSession.session.dataTask(with: url) { [weak self] data, resp, err in
            let code = (resp as? HTTPURLResponse)?.statusCode ?? 0
            guard err == nil, code == 200, let data = data,
                  let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
                  let encrypted = json["payload"] as? String else {
                let msg = code == 404
                    ? "Aún no existe un respaldo en la nube para esta cuenta."
                    : "No se pudo descargar el respaldo."
                DispatchQueue.main.async {
                    self?.isSyncing = false
                    self?.lastSyncMessage = msg
                    completion?(false, msg)
                }
                return
            }

            do {
                let plain = try self?.decryptPayload(encrypted, userId: userId, email: api.currentUserEmail)
                if let plain = plain {
                    self?.applySnapshot(plain)
                    let msg = "Datos restaurados desde la nube correctamente."
                    DispatchQueue.main.async {
                        self?.isSyncing = false
                        self?.lastSyncMessage = msg
                        if let name = UserDefaults.standard.string(forKey: "nexus_ai_assistant_name"), !name.isEmpty {
                            api.aiAssistantName = name
                        }
                        completion?(true, msg)
                    }
                    return
                }
            } catch {
                // Error de clave
            }

            let msg = "No se pudo descifrar el respaldo con esta cuenta."
            DispatchQueue.main.async {
                self?.isSyncing = false
                self?.lastSyncMessage = msg
                completion?(false, msg)
            }
        }.resume()
    }
}

// MARK: - 4. Notificaciones inteligentes (locales + alertas de cuenta)

final class NexusSmartAlertManager: ObservableObject {
    static let shared = NexusSmartAlertManager()
    private static let seenAlertsKey = "nexus_seen_account_alerts_v1"
    private static let baseURL = "https://nexus-backend-b0vm.onrender.com"

    @Published var isAuthorized = false

    private init() {}

    func requestAuthorization() {
        UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .badge, .sound]) { [weak self] granted, _ in
            DispatchQueue.main.async {
                self?.isAuthorized = granted
            }
        }
    }

    func scheduleHabitReminder(id: String, title: String, hour: Int, minute: Int) {
        requestAuthorization()
        let content = UNMutableNotificationContent()
        content.title = "Nexus · Hábito diario"
        content.body = title
        content.sound = .default

        var dateComponents = DateComponents()
        dateComponents.hour = max(0, min(23, hour))
        dateComponents.minute = max(0, min(59, minute))

        let trigger = UNCalendarNotificationTrigger(dateMatching: dateComponents, repeats: true)
        let req = UNNotificationRequest(identifier: "habit_\(id)", content: content, trigger: trigger)
        UNUserNotificationCenter.current().add(req)
    }

    func cancelHabitReminder(id: String) {
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: ["habit_\(id)"])
    }

    func scheduleAppointmentReminder(id: String, patientName: String, date: Date) {
        requestAuthorization()
        let fireDate = date.addingTimeInterval(-3600) // 1 hora antes
        guard fireDate > Date() else { return }

        let content = UNMutableNotificationContent()
        content.title = "Recordatorio de cita"
        content.body = "Tienes una sesión próxima con \(patientName)."
        content.sound = .default

        let comps = Calendar.current.dateComponents([.year, .month, .day, .hour, .minute], from: fireDate)
        let trigger = UNCalendarNotificationTrigger(dateMatching: comps, repeats: false)
        let req = UNNotificationRequest(identifier: "appt_\(id)", content: content, trigger: trigger)
        UNUserNotificationCenter.current().add(req)
    }

    func pollAccountAlerts(api: NexusAPIClient) {
        let userId = api.effectiveUserId
        guard let encoded = userId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed),
              let url = URL(string: "\(Self.baseURL)/api/notifications/\(encoded)") else { return }

        NexusSharedSession.session.dataTask(with: url) { data, resp, _ in
            guard (resp as? HTTPURLResponse)?.statusCode == 200,
                  let data = data,
                  let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
                  let items = json["notifications"] as? [[String: Any]] else { return }

            var seen = Set(UserDefaults.standard.stringArray(forKey: Self.seenAlertsKey) ?? [])
            var changed = false

            for item in items {
                guard let id = item["id"] as? String, !seen.contains(id) else { continue }
                let title = (item["title"] as? String) ?? "Nexus"
                let body = (item["body"] as? String) ?? ""

                let content = UNMutableNotificationContent()
                content.title = title
                content.body = body
                content.sound = .default
                let trigger = UNTimeIntervalNotificationTrigger(timeInterval: 1, repeats: false)
                let req = UNNotificationRequest(identifier: "alert_\(id)", content: content, trigger: trigger)
                UNUserNotificationCenter.current().add(req)

                seen.insert(id)
                changed = true
            }

            if changed {
                UserDefaults.standard.set(Array(seen.suffix(100)), forKey: Self.seenAlertsKey)
            }
        }.resume()
    }
}

// MARK: - 5. Integración opcional con Apple Salud (HealthKit)

final class NexusHealthKitManager: ObservableObject {
    static let shared = NexusHealthKitManager()
    static let summaryKey = "nexus_health_summary"
    private let store = HKHealthStore()

    @Published var isAvailable = HKHealthStore.isHealthDataAvailable()
    @Published var isConnected = false
    @Published var sleepHours: Double?
    @Published var heartRateBpm: Double?
    @Published var stepsToday: Int?
    @Published var summaryText: String = UserDefaults.standard.string(forKey: summaryKey) ?? ""

    private init() {
        self.isConnected = UserDefaults.standard.bool(forKey: "nexus_healthkit_connected")
    }

    func requestAuthorizationAndRefresh() {
        guard HKHealthStore.isHealthDataAvailable() else {
            DispatchQueue.main.async { self.isAvailable = false }
            return
        }

        var readTypes: Set<HKObjectType> = []
        if let sleepType = HKObjectType.categoryType(forIdentifier: .sleepAnalysis) {
            readTypes.insert(sleepType)
        }
        if let hrType = HKObjectType.quantityType(forIdentifier: .heartRate) {
            readTypes.insert(hrType)
        }
        if let stepsType = HKObjectType.quantityType(forIdentifier: .stepCount) {
            readTypes.insert(stepsType)
        }

        store.requestAuthorization(toShare: nil, read: readTypes) { [weak self] success, _ in
            guard let self = self else { return }
            DispatchQueue.main.async {
                self.isConnected = success
                UserDefaults.standard.set(success, forKey: "nexus_healthkit_connected")
            }
            if success {
                self.refreshMetrics()
            }
        }
    }

    func refreshMetrics() {
        guard HKHealthStore.isHealthDataAvailable() else { return }
        let group = DispatchGroup()
        let cal = Calendar.current
        let startOfDay = cal.startOfDay(for: Date())
        let yesterday = cal.date(byAdding: .hour, value: -24, to: Date()) ?? startOfDay

        var fetchedSleep: Double?
        var fetchedHr: Double?
        var fetchedSteps: Int?

        // Sueño últimas 24h
        if let sleepType = HKObjectType.categoryType(forIdentifier: .sleepAnalysis) {
            group.enter()
            let pred = HKQuery.predicateForSamples(withStart: yesterday, end: Date(), options: .strictEndDate)
            let q = HKSampleQuery(sampleType: sleepType, predicate: pred, limit: 100, sortDescriptors: nil) { _, samples, _ in
                if let catSamples = samples as? [HKCategorySample] {
                    let asleepSeconds = catSamples.reduce(0.0) { acc, s in
                        if s.value != HKCategoryValueSleepAnalysis.inBed.rawValue &&
                           s.value != HKCategoryValueSleepAnalysis.awake.rawValue {
                            return acc + s.endDate.timeIntervalSince(s.startDate)
                        }
                        return acc
                    }
                    if asleepSeconds > 60 {
                        fetchedSleep = asleepSeconds / 3600.0
                    }
                }
                group.leave()
            }
            store.execute(q)
        }

        // Frecuencia cardíaca más reciente
        if let hrType = HKObjectType.quantityType(forIdentifier: .heartRate) {
            group.enter()
            let sort = NSSortDescriptor(key: HKSampleSortIdentifierEndDate, ascending: false)
            let q = HKSampleQuery(sampleType: hrType, predicate: nil, limit: 1, sortDescriptors: [sort]) { _, samples, _ in
                if let sample = samples?.first as? HKQuantitySample {
                    fetchedHr = sample.quantity.doubleValue(for: HKUnit(from: "count/min"))
                }
                group.leave()
            }
            store.execute(q)
        }

        // Pasos hoy
        if let stepsType = HKObjectType.quantityType(forIdentifier: .stepCount) {
            group.enter()
            let pred = HKQuery.predicateForSamples(withStart: startOfDay, end: Date(), options: .strictStartDate)
            let q = HKStatisticsQuery(quantityType: stepsType, quantitySamplePredicate: pred, options: .cumulativeSum) { _, stats, _ in
                if let sum = stats?.sumQuantity() {
                    fetchedSteps = Int(sum.doubleValue(for: .count()))
                }
                group.leave()
            }
            store.execute(q)
        }

        group.notify(queue: .main) { [weak self] in
            guard let self = self else { return }
            self.sleepHours = fetchedSleep
            self.heartRateBpm = fetchedHr
            self.stepsToday = fetchedSteps

            var parts: [String] = []
            if let s = fetchedSleep { parts.append(String(format: "Sueño: %.1f h", s)) }
            if let h = fetchedHr { parts.append(String(format: "Pulso: %.0f bpm", h)) }
            if let st = fetchedSteps { parts.append("Pasos hoy: \(st)") }

            let summary = parts.joined(separator: " · ")
            self.summaryText = summary
            UserDefaults.standard.set(summary, forKey: Self.summaryKey)
        }
    }
}

// MARK: - 6. Notificaciones Inteligentes cada 4 horas (Sesiones, Bienestar y Reflexión)

final class NexusSmart4HourNotificationManager {
    static let shared = NexusSmart4HourNotificationManager()
    static let enabledKey = "nexus_smart_4h_reminders"
    private let slotHours = [8, 12, 16, 20] // Cada 4 horas en horario diurno (respeta descanso nocturno)
    private let idPrefix = "nexus_smart_4h_slot_"

    private init() {
        if UserDefaults.standard.object(forKey: Self.enabledKey) == nil {
            UserDefaults.standard.set(true, forKey: Self.enabledKey)
        }
    }

    var isEnabled: Bool {
        UserDefaults.standard.bool(forKey: Self.enabledKey)
    }

    func setEnabled(_ enabled: Bool) {
        UserDefaults.standard.set(enabled, forKey: Self.enabledKey)
        if enabled {
            scheduleAllSlots(requestPermission: true)
        } else {
            cancelAllSlots()
        }
    }

    func ensureScheduledIfEnabled() {
        guard isEnabled else { return }
        scheduleAllSlots(requestPermission: false)
    }

    func cancelAllSlots() {
        let ids = slotHours.map { "\(idPrefix)\($0)" }
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: ids)
    }

    func scheduleAllSlots(requestPermission: Bool) {
        let center = UNUserNotificationCenter.current()
        let scheduleBlock: () -> Void = { [weak self] in
            guard let self = self else { return }
            self.cancelAllSlots()
            let pendingCount = NexusHabitsStore.shared.habits.filter {
                !$0.completedDates.contains(NexusHabitsStore.shared.todayKey())
            }.count
            let templates: [(String, String)] = [
                (
                    "Nexus · Inicio con claridad",
                    pendingCount > 0
                        ? "Tienes \(pendingCount) seguimiento(s) pendientes hoy. Empieza el bloque revisando tus prioridades en Nexus."
                        : "¿Cuál es la decisión o conversación importante que hoy merece tu atención real?"
                ),
                (
                    "Nexus · Pausa psicológica (12:00)",
                    "Haz una pausa de 60 segundos: suelta hombros, 3 exhalaciones lentas y registra cómo está tu mente en el Diario."
                ),
                (
                    "Nexus · Revisión de sesiones y pendientes",
                    "Revisa tus casos, apuntes o sesiones pendientes en Nexus. Si necesitas ordenar ideas, Nexus Live está listo."
                ),
                (
                    "Nexus · Cierre consciente del día",
                    "Antes de cerrar el día: ¿qué sí salió bien hoy que tu mente pasó por alto? Regístralo en 30 segundos."
                )
            ]

            for (idx, hour) in self.slotHours.enumerated() {
                let tpl = templates[idx % templates.count]
                let content = UNMutableNotificationContent()
                content.title = tpl.0
                content.body = tpl.1
                content.sound = .default

                var dc = DateComponents()
                dc.hour = hour
                dc.minute = 0
                let trigger = UNCalendarNotificationTrigger(dateMatching: dc, repeats: true)
                let req = UNNotificationRequest(identifier: "\(self.idPrefix)\(hour)", content: content, trigger: trigger)
                center.add(req, withCompletionHandler: nil)
            }
        }

        if requestPermission {
            center.requestAuthorization(options: [.alert, .sound, .badge]) { granted, _ in
                if granted { scheduleBlock() }
            }
        } else {
            center.getNotificationSettings { settings in
                if settings.authorizationStatus == .authorized || settings.authorizationStatus == .provisional {
                    scheduleBlock()
                }
            }
        }
    }

    func sendTestNotificationNow() {
        let center = UNUserNotificationCenter.current()
        center.requestAuthorization(options: [.alert, .sound, .badge]) { granted, _ in
            guard granted else { return }
            let content = UNMutableNotificationContent()
            content.title = "Nexus · Recordatorio Inteligente"
            content.body = "Las notificaciones cada 4 horas están activas. Te avisaremos sobre sesiones pendientes, pausas psicológicas y tu diario."
            content.sound = .default
            let trigger = UNTimeIntervalNotificationTrigger(timeInterval: 2, repeats: false)
            let req = UNNotificationRequest(identifier: "nexus_smart_4h_test_\(UUID().uuidString)", content: content, trigger: trigger)
            center.add(req, withCompletionHandler: nil)
        }
    }
}
