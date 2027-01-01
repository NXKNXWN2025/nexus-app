import Foundation

/// Conversación independiente (texto, voz en vivo o mixta).
struct ChatThreadItem: Identifiable, Codable, Equatable {
    let id: UUID
    var title: String
    var isLiveSession: Bool
    var isPinned: Bool
    var messages: [ChatBubbleItem]
    var createdAt: Date
    var updatedAt: Date

    enum CodingKeys: String, CodingKey {
        case id, title, isLiveSession, isPinned, messages, createdAt, updatedAt
    }

    init(
        id: UUID = UUID(),
        title: String,
        isLiveSession: Bool = false,
        isPinned: Bool = false,
        messages: [ChatBubbleItem] = [],
        createdAt: Date = Date(),
        updatedAt: Date = Date()
    ) {
        self.id = id
        self.title = title
        self.isLiveSession = isLiveSession
        self.isPinned = isPinned
        self.messages = messages
        self.createdAt = createdAt
        self.updatedAt = updatedAt
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        self.id = try c.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        self.title = try c.decodeIfPresent(String.self, forKey: .title) ?? "Conversación"
        self.isLiveSession = try c.decodeIfPresent(Bool.self, forKey: .isLiveSession) ?? false
        self.isPinned = try c.decodeIfPresent(Bool.self, forKey: .isPinned) ?? false
        self.messages = try c.decodeIfPresent([ChatBubbleItem].self, forKey: .messages) ?? []
        self.createdAt = try c.decodeIfPresent(Date.self, forKey: .createdAt) ?? Date()
        self.updatedAt = try c.decodeIfPresent(Date.self, forKey: .updatedAt) ?? self.createdAt
    }

    static func == (lhs: ChatThreadItem, rhs: ChatThreadItem) -> Bool {
        lhs.id == rhs.id &&
        lhs.title == rhs.title &&
        lhs.isLiveSession == rhs.isLiveSession &&
        lhs.isPinned == rhs.isPinned &&
        lhs.updatedAt == rhs.updatedAt &&
        lhs.messages.count == rhs.messages.count
    }
}

/// Almacén local multi-chat con migración automática desde `ChatHistoryStore` (v1).
enum ChatThreadStore {
    static let storageKey = "nexus_ios_chat_threads_v2"
    static let activeIdKey = "nexus_ios_active_thread_id_v2"
    private static let maxThreads = 60
    private static let maxMessagesPerThread = 120

    static func loadThreads() -> [ChatThreadItem] {
        if let data = UserDefaults.standard.data(forKey: storageKey),
           let list = try? JSONDecoder().decode([ChatThreadItem].self, from: data),
           !list.isEmpty {
            return sorted(list)
        }
        // Migración transparente del historial plano anterior
        let legacy = ChatHistoryStore.load()
        let firstTitle = legacy.first(where: { $0.isUser })?.text.prefix(34).trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let initial = ChatThreadItem(
            title: firstTitle.isEmpty ? "Nueva conversación" : String(firstTitle),
            isLiveSession: false,
            messages: legacy
        )
        saveThreads([initial])
        setActiveThreadId(initial.id)
        return [initial]
    }

    static func saveThreads(_ list: [ChatThreadItem]) {
        let trimmed = sorted(Array(list.prefix(maxThreads))).map { thread -> ChatThreadItem in
            var copy = thread
            let msgs = Array(copy.messages.suffix(maxMessagesPerThread))
            let cutoff = max(0, msgs.count - 12)
            copy.messages = msgs.enumerated().map { idx, item in
                if idx < cutoff, item.attachmentThumbnails != nil {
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
            return copy
        }
        if let data = try? JSONEncoder().encode(trimmed) {
            UserDefaults.standard.set(data, forKey: storageKey)
        }
    }

    static func loadActiveThreadId(from threads: [ChatThreadItem]) -> UUID {
        if let raw = UserDefaults.standard.string(forKey: activeIdKey),
           let uuid = UUID(uuidString: raw),
           threads.contains(where: { $0.id == uuid }) {
            return uuid
        }
        return threads.first?.id ?? UUID()
    }

    static func setActiveThreadId(_ id: UUID) {
        UserDefaults.standard.set(id.uuidString, forKey: activeIdKey)
    }

    static func sorted(_ list: [ChatThreadItem]) -> [ChatThreadItem] {
        list.sorted { lhs, rhs in
            if lhs.isPinned != rhs.isPinned { return lhs.isPinned && !rhs.isPinned }
            return lhs.updatedAt > rhs.updatedAt
        }
    }

    static func createThread(title: String = "Nueva conversación", isLive: Bool = false) -> ChatThreadItem {
        let cleanTitle = title.trimmingCharacters(in: .whitespacesAndNewlines)
        return ChatThreadItem(
            title: cleanTitle.isEmpty ? (isLive ? "Sesión de voz" : "Nueva conversación") : String(cleanTitle.prefix(60)),
            isLiveSession: isLive
        )
    }

    static func isDefaultTitle(_ title: String) -> Bool {
        let lower = title.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        return lower.isEmpty ||
            lower == "nueva conversación" ||
            lower == "new conversation" ||
            lower == "sesión de voz" ||
            lower == "voice session" ||
            lower == "conversación" ||
            lower == "conversation"
    }

    static func clearAll() -> ChatThreadItem {
        UserDefaults.standard.removeObject(forKey: storageKey)
        ChatHistoryStore.clear()
        let fresh = createThread()
        saveThreads([fresh])
        setActiveThreadId(fresh.id)
        return fresh
    }
}

/// Elemento de memoria a largo plazo compartido entre texto y voz en vivo.
struct MemoryInsightItem: Identifiable, Codable {
    let id: UUID
    let category: String
    let content: String
    let createdAt: Date

    init(id: UUID = UUID(), category: String, content: String, createdAt: Date = Date()) {
        self.id = id
        self.category = category
        self.content = content
        self.createdAt = createdAt
    }
}

/// Motor de memoria persistente local en iOS (equivalente ligero a `ClinicalMemoryService` en Android).
enum NexusMemoryStore {
    static let storageKey = "nexus_ios_memory_v1"
    private static let maxEntries = 60

    static func load() -> [MemoryInsightItem] {
        guard let data = UserDefaults.standard.data(forKey: storageKey),
              let items = try? JSONDecoder().decode([MemoryInsightItem].self, from: data) else {
            return []
        }
        return items
    }

    static func save(_ items: [MemoryInsightItem]) {
        let trimmed = Array(items.prefix(maxEntries))
        if let data = try? JSONEncoder().encode(trimmed) {
            UserDefaults.standard.set(data, forKey: storageKey)
        }
    }

    static func addInsight(category: String, content: String) {
        let clean = content.replacingOccurrences(of: "\\s+", with: " ", options: .regularExpression)
            .trimmingCharacters(in: .whitespacesAndNewlines)
        guard clean.count >= 12 else { return }
        var current = load()
        if current.contains(where: { $0.content.lowercased() == clean.lowercased() }) {
            return
        }
        current.insert(MemoryInsightItem(category: category, content: String(clean.prefix(260))), at: 0)
        save(current)
    }

    static func extractAndStoreFromTurn(userText: String, aiText: String, topic: String = "") {
        let cleanUser = userText.replacingOccurrences(of: "\\s+", with: " ", options: .regularExpression)
            .trimmingCharacters(in: .whitespacesAndNewlines)
        guard cleanUser.count >= 18 else { return }
        let lower = cleanUser.lowercased()
        let ignored = ["hola", "hello", "gracias", "ok", "vale", "si", "sí", "no", "buenas", "adiós"]
        if ignored.contains(lower) { return }

        let category: String
        if lower.contains("siento") || lower.contains("ansiedad") || lower.contains("triste") || lower.contains("estrés") || lower.contains("feel") || lower.contains("anxious") {
            category = "emocional"
        } else if lower.contains("trabajo") || lower.contains("estudio") || lower.contains("familia") || lower.contains("pareja") || lower.contains("amigo") || lower.contains("dormir") || lower.contains("sueño") {
            category = "contexto"
        } else if !topic.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            category = topic
        } else {
            category = "sesion"
        }

        let cleanAi = aiText.replacingOccurrences(of: "\\s+", with: " ", options: .regularExpression)
            .trimmingCharacters(in: .whitespacesAndNewlines)
        let compact = cleanAi.isEmpty
            ? "Usuario: \(cleanUser.prefix(160))"
            : "Usuario: \(cleanUser.prefix(130)) | Seguimiento: \(cleanAi.prefix(100))"
        addInsight(category: category, content: compact)
    }

    static func buildMemoryContext(query: String, limit: Int = 6) -> String {
        let all = load()
        guard !all.isEmpty else { return "" }

        let keywords = Set(
            query.lowercased()
                .components(separatedBy: CharacterSet.alphanumerics.inverted)
                .filter { $0.count >= 4 }
        )
        let now = Date()

        let scored = all.map { item -> (MemoryInsightItem, Double) in
            let itemWords = Set(
                item.content.lowercased()
                    .components(separatedBy: CharacterSet.alphanumerics.inverted)
                    .filter { $0.count >= 4 }
            )
            let overlap = keywords.isEmpty ? 0.0 : Double(keywords.intersection(itemWords).count)
            let daysAgo = max(0.0, now.timeIntervalSince(item.createdAt) / 86400.0)
            let recencyBoost = max(0.0, 2.5 - (daysAgo * 0.15))
            return (item, overlap * 2.0 + recencyBoost)
        }
        .sorted { $0.1 > $1.1 }
        .prefix(limit)

        var lines: [String] = []
        var totalChars = 0
        for (item, _) in scored {
            let line = "- [\(item.category)] \(item.content)"
            if totalChars + line.count > 1600 { break }
            lines.append(line)
            totalChars += line.count + 1
        }
        return lines.joined(separator: "\n")
    }

    static func clearAll() {
        UserDefaults.standard.removeObject(forKey: storageKey)
    }
}
