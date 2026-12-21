import SwiftUI

struct SupportContactItem: Identifiable, Codable {
    let id: UUID
    var name: String
    var relation: String
    var phone: String

    init(id: UUID = UUID(), name: String, relation: String, phone: String) {
        self.id = id
        self.name = name
        self.relation = relation
        self.phone = phone
    }
}

struct JournalEntryItem: Identifiable, Codable {
    let id: UUID
    let date: Date
    let mood: String
    let text: String

    init(id: UUID = UUID(), date: Date = Date(), mood: String, text: String) {
        self.id = id
        self.date = date
        self.mood = mood
        self.text = text
    }
}

struct NexusWellnessView: View {
    @EnvironmentObject var api: NexusAPIClient
    var onSendToChat: (String) -> Void

    @State private var selectedPattern = 0 // 0: 4-7-8, 1: 4-4-4-4, 2: 5-5
    @State private var isBreathing = false
    @State private var phaseLabel = "Toca iniciar"
    @State private var secondsLeft = 0
    @State private var breathScale: CGFloat = 0.72
    @State private var breathTask: Task<Void, Never>? = nil

    @State private var groundingChecked: [Bool] = [false, false, false, false, false]
    @State private var worryText = ""
    @State private var reframeText = ""

    @State private var contacts: [SupportContactItem] = []
    @State private var showAddContact = false
    @State private var newName = ""
    @State private var newRelation = "Psicólogo/a"
    @State private var newPhone = ""

    private let groundingSteps = [
        "5 cosas que puedes VER a tu alrededor",
        "4 cosas que puedes TOCAR ahora mismo",
        "3 sonidos que puedes ESCUCHAR",
        "2 olores que puedes PERCIBIR",
        "1 sensación agradable o sabor presente"
    ]

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 18) {
                    // 1. Respiración guiada
                    VStack(spacing: 14) {
                        HStack {
                            Text(tr(api.appLanguage, "Respiración guiada", "Guided breathing"))
                                .font(.headline)
                                .foregroundColor(.white)
                            Spacer()
                            Picker("", selection: $selectedPattern) {
                                Text("4-7-8").tag(0)
                                Text("4-4-4-4").tag(1)
                                Text("5-5").tag(2)
                            }
                            .pickerStyle(.segmented)
                            .frame(width: 170)
                        }

                        ZStack {
                            Circle()
                                .stroke(Color.white.opacity(0.18), lineWidth: 2)
                                .frame(width: 148, height: 148)
                            Circle()
                                .fill(Color.white.opacity(0.1))
                                .frame(width: 148, height: 148)
                                .scaleEffect(breathScale)
                                .animation(.easeInOut(duration: 1.0), value: breathScale)
                            VStack(spacing: 4) {
                                Text(phaseLabel)
                                    .font(.subheadline.bold())
                                    .foregroundColor(.white)
                                if isBreathing && secondsLeft > 0 {
                                    Text("\(secondsLeft)s")
                                        .font(.title2.monospacedDigit().bold())
                                        .foregroundColor(.white)
                                }
                            }
                        }
                        .padding(.vertical, 6)

                        Button(action: toggleBreathing) {
                            Text(isBreathing ? tr(api.appLanguage, "Detener ejercicio", "Stop exercise") : tr(api.appLanguage, "Iniciar respiración", "Start breathing"))
                                .font(.subheadline.bold())
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                                .background(isBreathing ? Color(white: 0.18) : Color.white)
                                .foregroundColor(isBreathing ? .white : .black)
                                .cornerRadius(12)
                        }
                    }
                    .padding(16)
                    .background(Color(white: 0.08))
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(white: 0.18), lineWidth: 1))
                    .cornerRadius(16)

                    // 2. Anclaje 5-4-3-2-1
                    VStack(alignment: .leading, spacing: 10) {
                        Text(tr(api.appLanguage, "Anclaje al presente (5-4-3-2-1)", "5-4-3-2-1 Grounding"))
                            .font(.headline)
                            .foregroundColor(.white)
                        Text(tr(api.appLanguage, "Útil cuando sientes ansiedad o la mente acelerada.", "Helpful for anxiety or racing thoughts."))
                            .font(.caption)
                            .foregroundColor(.gray)

                        ForEach(0..<groundingSteps.count, id: \.self) { idx in
                            Button(action: { groundingChecked[idx].toggle() }) {
                                HStack(alignment: .top, spacing: 10) {
                                    Image(systemName: groundingChecked[idx] ? "checkmark.circle.fill" : "circle")
                                        .foregroundColor(groundingChecked[idx] ? .white : .gray)
                                    Text(groundingSteps[idx])
                                        .font(.subheadline)
                                        .foregroundColor(groundingChecked[idx] ? .gray : .white)
                                        .strikethrough(groundingChecked[idx])
                                        .multilineTextAlignment(.leading)
                                    Spacer()
                                }
                            }
                            .padding(.vertical, 2)
                        }
                    }
                    .padding(16)
                    .background(Color(white: 0.08))
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(white: 0.18), lineWidth: 1))
                    .cornerRadius(16)

                    // 3. Ordenar un pensamiento
                    VStack(alignment: .leading, spacing: 10) {
                        Text(tr(api.appLanguage, "Ordenar un pensamiento", "Reframe a thought"))
                            .font(.headline)
                            .foregroundColor(.white)
                        TextField(tr(api.appLanguage, "¿Qué pensamiento te está dando vueltas?", "What thought is on your mind?"), text: $worryText)
                            .padding(12)
                            .background(Color(white: 0.13))
                            .cornerRadius(10)
                            .foregroundColor(.white)
                        TextField(tr(api.appLanguage, "¿Qué le dirías a un amigo en esta situación?", "What would you tell a friend?"), text: $reframeText)
                            .padding(12)
                            .background(Color(white: 0.13))
                            .cornerRadius(10)
                            .foregroundColor(.white)

                        Button(action: {
                            let prompt = "Quiero ordenar este pensamiento: \"\(worryText)\". Una perspectiva más amable sería: \"\(reframeText)\". ¿Me ayudas a verlo con calma?"
                            worryText = ""
                            reframeText = ""
                            onSendToChat(prompt)
                        }) {
                            Text(tr(api.appLanguage, "Hablarlo con Nexus", "Talk it through with Nexus"))
                                .font(.subheadline.bold())
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                                .background(worryText.isEmpty ? Color(white: 0.2) : Color.white)
                                .foregroundColor(worryText.isEmpty ? .gray : .black)
                                .cornerRadius(12)
                        }
                        .disabled(worryText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                    }
                    .padding(16)
                    .background(Color(white: 0.08))
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(white: 0.18), lineWidth: 1))
                    .cornerRadius(16)

                    // 4. Red de Apoyo Cercana
                    VStack(alignment: .leading, spacing: 12) {
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(tr(api.appLanguage, "Red de apoyo", "Support network"))
                                    .font(.headline)
                                    .foregroundColor(.white)
                                Text(tr(api.appLanguage, "Personas cercanas (psicólogo, pareja, familia).", "Close contacts (therapist, partner, family)."))
                                    .font(.caption)
                                    .foregroundColor(.gray)
                            }
                            Spacer()
                            Button(action: { showAddContact = true }) {
                                Text("+ Agregar")
                                    .font(.caption.bold())
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 7)
                                    .background(Color.white)
                                    .foregroundColor(.black)
                                    .cornerRadius(10)
                            }
                        }

                        if contacts.isEmpty {
                            Text(tr(api.appLanguage, "Agrega tus contactos de confianza para llamarlos o escribirles en un toque.", "Add trusted people to call or message in one tap."))
                                .font(.caption)
                                .foregroundColor(.gray)
                        } else {
                            ForEach(contacts) { c in
                                HStack {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(c.name).font(.subheadline.bold()).foregroundColor(.white)
                                        Text("\(c.relation) · \(c.phone)").font(.caption).foregroundColor(.gray)
                                    }
                                    Spacer()
                                    if let tel = URL(string: "tel://\(c.phone.filter { $0.isNumber || $0 == "+" })") {
                                        Link(destination: tel) {
                                            Image(systemName: "phone.fill")
                                                .padding(8)
                                                .background(Color.white)
                                                .foregroundColor(.black)
                                                .clipShape(Circle())
                                        }
                                    }
                                    if let sms = URL(string: "sms://\(c.phone.filter { $0.isNumber || $0 == "+" })") {
                                        Link(destination: sms) {
                                            Image(systemName: "message.fill")
                                                .padding(8)
                                                .background(Color(white: 0.18))
                                                .foregroundColor(.white)
                                                .clipShape(Circle())
                                        }
                                    }
                                }
                                .padding(10)
                                .background(Color(white: 0.12))
                                .cornerRadius(12)
                            }
                        }
                    }
                    .padding(16)
                    .background(Color(white: 0.08))
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(white: 0.18), lineWidth: 1))
                    .cornerRadius(16)
                }
                .padding()
            }
            .background(Color.black)
            .navigationTitle(tr(api.appLanguage, "Bienestar", "Wellness"))
            .onAppear(perform: loadContacts)
            .onDisappear { breathTask?.cancel() }
            .sheet(isPresented: $showAddContact) {
                NavigationStack {
                    Form {
                        TextField("Nombre", text: $newName)
                        Picker("Relación", selection: $newRelation) {
                            ForEach(["Psicólogo/a", "Pareja", "Familiar", "Amigo/a", "Médico/a"], id: \.self) { Text($0) }
                        }
                        TextField("Teléfono", text: $newPhone)
                            .keyboardType(.phonePad)
                    }
                    .navigationTitle("Agregar contacto")
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button("Cancelar") { showAddContact = false }
                        }
                        ToolbarItem(placement: .confirmationAction) {
                            Button("Guardar") {
                                guard !newName.isEmpty, !newPhone.isEmpty else { return }
                                contacts.append(SupportContactItem(name: newName, relation: newRelation, phone: newPhone))
                                saveContacts()
                                newName = ""
                                newPhone = ""
                                showAddContact = false
                            }
                        }
                    }
                }
            }
        }
    }

    private func toggleBreathing() {
        if isBreathing {
            breathTask?.cancel()
            isBreathing = false
            phaseLabel = "Toca iniciar"
            secondsLeft = 0
            breathScale = 0.72
            return
        }
        isBreathing = true
        let phases: [(String, Int, CGFloat)] = {
            switch selectedPattern {
            case 1: return [("Inhala", 4, 1.0), ("Sostén", 4, 1.0), ("Exhala", 4, 0.7), ("Pausa", 4, 0.7)]
            case 2: return [("Inhala suave", 5, 1.0), ("Exhala despacio", 5, 0.7)]
            default: return [("Inhala suave", 4, 1.0), ("Sostén el aire", 7, 1.0), ("Exhala despacio", 8, 0.7)]
            }
        }()
        breathTask = Task {
            while !Task.isCancelled {
                for (label, secs, scale) in phases {
                    await MainActor.run {
                        phaseLabel = label
                        breathScale = scale
                    }
                    for s in stride(from: secs, through: 1, by: -1) {
                        if Task.isCancelled { return }
                        await MainActor.run { secondsLeft = s }
                        try? await Task.sleep(nanoseconds: 1_000_000_000)
                    }
                }
            }
        }
    }

    private func loadContacts() {
        if let data = UserDefaults.standard.data(forKey: "nexus_support_contacts"),
           let decoded = try? JSONDecoder().decode([SupportContactItem].self, from: data) {
            contacts = decoded
        }
    }

    private func saveContacts() {
        if let data = try? JSONEncoder().encode(contacts) {
            UserDefaults.standard.set(data, forKey: "nexus_support_contacts")
        }
    }
}

struct NexusProgressView: View {
    @EnvironmentObject var api: NexusAPIClient
    @State private var selectedMood = "En calma"
    @State private var noteText = ""
    @State private var entries: [JournalEntryItem] = []

    private let moods = ["En calma", "Bien", "Pensativo", "Cansado", "Ansioso", "Abrumado"]

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    VStack(alignment: .leading, spacing: 12) {
                        Text(tr(api.appLanguage, "¿Cómo te sientes hoy?", "How do you feel today?"))
                            .font(.headline)
                            .foregroundColor(.white)

                        LazyVGrid(columns: [GridItem(.adaptive(minimum: 95), spacing: 8)], spacing: 8) {
                            ForEach(moods, id: \.self) { mood in
                                Button(action: { selectedMood = mood }) {
                                    Text(mood)
                                        .font(.caption.bold())
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 9)
                                        .background(selectedMood == mood ? Color.white : Color(white: 0.14))
                                        .foregroundColor(selectedMood == mood ? .black : .white)
                                        .cornerRadius(10)
                                }
                            }
                        }

                        TextField(tr(api.appLanguage, "Escribe una nota en tu diario personal...", "Write a note in your personal journal..."), text: $noteText, axis: .vertical)
                            .lineLimit(3...6)
                            .padding(12)
                            .background(Color(white: 0.13))
                            .cornerRadius(10)
                            .foregroundColor(.white)

                        Button(action: saveEntry) {
                            Text(tr(api.appLanguage, "Guardar en mi diario", "Save to journal"))
                                .font(.subheadline.bold())
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                                .background(noteText.isEmpty ? Color(white: 0.2) : Color.white)
                                .foregroundColor(noteText.isEmpty ? .gray : .black)
                                .cornerRadius(12)
                        }
                        .disabled(noteText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                    }
                    .padding(16)
                    .background(Color(white: 0.08))
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(white: 0.18), lineWidth: 1))
                    .cornerRadius(16)

                    Text(tr(api.appLanguage, "Historial emocional", "Emotional history"))
                        .font(.headline)
                        .foregroundColor(.white)

                    if entries.isEmpty {
                        Text(tr(api.appLanguage, "Tus notas y estados de ánimo aparecerán aquí de forma privada.", "Your private notes and mood check-ins will appear here."))
                            .font(.caption)
                            .foregroundColor(.gray)
                    } else {
                        ForEach(entries) { entry in
                            VStack(alignment: .leading, spacing: 6) {
                                HStack {
                                    Text(entry.mood)
                                        .font(.caption.bold())
                                        .padding(.horizontal, 8)
                                        .padding(.vertical, 4)
                                        .background(Color(white: 0.18))
                                        .foregroundColor(.white)
                                        .cornerRadius(6)
                                    Spacer()
                                    Text(entry.date.formatted(date: .abbreviated, time: .shortened))
                                        .font(.caption2)
                                        .foregroundColor(.gray)
                                }
                                Text(entry.text)
                                    .font(.subheadline)
                                    .foregroundColor(Color(white: 0.9))
                            }
                            .padding(14)
                            .background(Color(white: 0.08))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(white: 0.18), lineWidth: 1))
                            .cornerRadius(14)
                        }
                    }
                }
                .padding()
            }
            .background(Color.black)
            .navigationTitle(tr(api.appLanguage, "Progreso", "Progress"))
            .onAppear(perform: loadEntries)
        }
    }

    private func saveEntry() {
        let trimmed = noteText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        entries.insert(JournalEntryItem(mood: selectedMood, text: trimmed), at: 0)
        noteText = ""
        if let data = try? JSONEncoder().encode(entries) {
            UserDefaults.standard.set(data, forKey: "nexus_journal_entries")
        }
    }

    private func loadEntries() {
        if let data = UserDefaults.standard.data(forKey: "nexus_journal_entries"),
           let decoded = try? JSONDecoder().decode([JournalEntryItem].self, from: data) {
            entries = decoded
        }
    }
}
