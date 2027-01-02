import SwiftUI
import UIKit
import ContactsUI
import PhotosUI

struct IOSContactPickerSheet: UIViewControllerRepresentable {
    var onSelect: (String, String, String?) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(onSelect: onSelect) }

    func makeUIViewController(context: Context) -> CNContactPickerViewController {
        let picker = CNContactPickerViewController()
        picker.displayedPropertyKeys = [
            CNContactPhoneNumbersKey,
            CNContactGivenNameKey,
            CNContactFamilyNameKey,
            CNContactImageDataKey,
            CNContactThumbnailImageDataKey
        ]
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ uiViewController: CNContactPickerViewController, context: Context) {}

    final class Coordinator: NSObject, CNContactPickerDelegate {
        let onSelect: (String, String, String?) -> Void
        init(onSelect: @escaping (String, String, String?) -> Void) { self.onSelect = onSelect }

        func contactPicker(_ picker: CNContactPickerViewController, didSelect contact: CNContact) {
            let fullName = [contact.givenName, contact.familyName]
                .map { $0.trimmingCharacters(in: .whitespaces) }
                .filter { !$0.isEmpty }
                .joined(separator: " ")
            let phone = contact.isKeyAvailable(CNContactPhoneNumbersKey)
                ? (contact.phoneNumbers.first?.value.stringValue.trimmingCharacters(in: .whitespacesAndNewlines) ?? "")
                : ""
            // Verifica que la propiedad venga cargada antes de leerla (evita cierre inesperado por CNPropertyNotFetchedException)
            var rawPhotoData: Data? = nil
            if contact.isKeyAvailable(CNContactImageDataKey), let full = contact.imageData {
                rawPhotoData = full
            } else if contact.isKeyAvailable(CNContactThumbnailImageDataKey), let thumb = contact.thumbnailImageData {
                rawPhotoData = thumb
            }
            let photoB64 = rawPhotoData.map { nexusCompressImageToBase64($0, maxDimension: 256, quality: 0.8) }
            if !phone.isEmpty {
                onSelect(fullName.isEmpty ? phone : fullName, phone, photoB64)
            }
        }
    }
}

struct SupportContactItem: Identifiable, Codable {
    let id: UUID
    var name: String
    var relation: String
    var phone: String
    var photoBase64: String?
    var pendingIssues: [String]

    init(id: UUID = UUID(), name: String, relation: String, phone: String, photoBase64: String? = nil, pendingIssues: [String] = []) {
        self.id = id
        self.name = name
        self.relation = relation
        self.phone = phone
        self.photoBase64 = photoBase64
        self.pendingIssues = pendingIssues
    }

    enum CodingKeys: String, CodingKey { case id, name, relation, phone, photoBase64, pendingIssues }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        name = try c.decode(String.self, forKey: .name)
        relation = try c.decodeIfPresent(String.self, forKey: .relation) ?? "Cercano"
        phone = try c.decode(String.self, forKey: .phone)
        photoBase64 = try c.decodeIfPresent(String.self, forKey: .photoBase64)
        pendingIssues = try c.decodeIfPresent([String].self, forKey: .pendingIssues) ?? []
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
    @State private var selectedTherapyContactId: UUID? = nil
    @State private var newIssueText = ""
    @State private var photoTargetContactId: UUID? = nil
    @State private var showContactPhotoPicker = false
    @State private var selectedContactPhotoItem: PhotosPickerItem? = nil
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
                    // Herramientas Inteligentes Personal / Free (#3, #4, #5)
                    VStack(spacing: 10) {
                        NavigationLink(destination: NexusHardDecisionView()) {
                            HStack {
                                Image(systemName: "arrow.triangle.branch").foregroundColor(.white)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Decisión Difícil · Puntos Ciegos").font(.subheadline.bold()).foregroundColor(.white)
                                    Text("Análisis honesto de sesgos, riesgos y 2 caminos en 10s").font(.caption).foregroundColor(.gray)
                                }
                                Spacer()
                                Image(systemName: "chevron.right").foregroundColor(.gray)
                            }
                            .padding(14)
                            .background(Color(white: 0.10))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.white.opacity(0.16), lineWidth: 1))
                            .cornerRadius(14)
                        }

                        NavigationLink(destination: NexusVoiceToPlanView()) {
                            HStack {
                                Image(systemName: "waveform.and.mic").foregroundColor(.white)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Voz Desordenada → Plan Claro").font(.subheadline.bold()).foregroundColor(.white)
                                    Text("Transcribe automáticamente lo que dices y ordena tus pasos").font(.caption).foregroundColor(.gray)
                                }
                                Spacer()
                                Image(systemName: "chevron.right").foregroundColor(.gray)
                            }
                            .padding(14)
                            .background(Color(white: 0.10))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.white.opacity(0.16), lineWidth: 1))
                            .cornerRadius(14)
                        }

                        NavigationLink(destination: NexusPersonalMemoryEditorView()) {
                            HStack {
                                Image(systemName: "brain.head.profile").foregroundColor(.white)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Memoria Personal de Nexus").font(.subheadline.bold()).foregroundColor(.white)
                                    Text("Revisa, añade o borra lo que Nexus recuerda entre chats").font(.caption).foregroundColor(.gray)
                                }
                                Spacer()
                                Image(systemName: "chevron.right").foregroundColor(.gray)
                            }
                            .padding(14)
                            .background(Color(white: 0.10))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.white.opacity(0.16), lineWidth: 1))
                            .cornerRadius(14)
                        }
                    }

                    // 0. Laboratorio Psicológico Avanzado (Pánico 1-Toque, Analizar Chats, Roleplay, Genograma, TCC, Búsqueda, Cápsulas)
                    NexusAdvancedLabSectionView()

                    // 1. Respiración guiada
                    VStack(spacing: 14) {
                        HStack {
                            Text(tr(api.appLanguage, "Respiración guiada", "Guided breathing", "Geführte Atmung", "Respiration guidée", "Respiração guiada", "Respirazione guidata"))
                                .font(.headline)
                                .foregroundColor(.white)
                                .lineLimit(1)
                                .minimumScaleFactor(0.85)
                            Spacer()
                            Picker("", selection: $selectedPattern) {
                                Text("4-7-8").tag(0)
                                Text("4-4-4-4").tag(1)
                                Text("5-5").tag(2)
                            }
                            .pickerStyle(.segmented)
                            .frame(maxWidth: 165)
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
                            Text(isBreathing
                                 ? tr(api.appLanguage, "Detener ejercicio", "Stop exercise", "Übung stoppen", "Arrêter l'exercice", "Parar exercício", "Ferma esercizio")
                                 : tr(api.appLanguage, "Iniciar respiración", "Start breathing", "Atmung starten", "Commencer", "Iniciar respiração", "Inizia respirazione"))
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
                        Text(tr(api.appLanguage, "Anclaje al presente (5-4-3-2-1)", "5-4-3-2-1 Grounding", "5-4-3-2-1 Erdung", "Ancrage 5-4-3-2-1", "Ancoragem 5-4-3-2-1", "Grounding 5-4-3-2-1"))
                            .font(.headline)
                            .foregroundColor(.white)
                        Text(tr(api.appLanguage, "Útil cuando sientes ansiedad o la mente acelerada.", "Helpful for anxiety or racing thoughts.", "Hilfreich bei Angst oder Gedankenrasen.", "Utile en cas d'anxiété.", "Útil em momentos de ansiedade.", "Utile in caso di ansia."))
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
                        Text(tr(api.appLanguage, "Ordenar un pensamiento", "Reframe a thought", "Gedanken ordnen", "Recadrer une pensée", "Organizar um pensamento", "Riorganizza un pensiero"))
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
                                Text(tr(api.appLanguage, "Red de apoyo", "Support network", "Unterstützungsnetzwerk", "Réseau de soutien", "Rede de apoio", "Rete di supporto"))
                                    .font(.headline)
                                    .foregroundColor(.white)
                                Text(tr(api.appLanguage, "Personas cercanas (psicólogo, pareja, familia).", "Close contacts (therapist, partner, family).", "Vertrauenspersonen (Therapeut, Partner, Familie).", "Proches de confiance (psy, partenaire, famille).", "Contatos próximos (psicólogo, parceiro, família).", "Persone vicine (psicologo, partner, famiglia)."))
                                    .font(.caption)
                                    .foregroundColor(.gray)
                            }
                            Spacer()
                            Button(action: { showAddContact = true }) {
                                HStack(spacing: 4) {
                                    Image(systemName: "person.crop.circle.badge.plus")
                                    Text(tr(api.appLanguage, "Contactos", "Contacts", "Kontakte", "Contacts", "Contatos", "Contatti"))
                                }
                                .font(.caption.bold())
                                .padding(.horizontal, 12)
                                .padding(.vertical, 7)
                                .background(Color.white)
                                .foregroundColor(.black)
                                .cornerRadius(10)
                            }
                        }

                        if contacts.isEmpty {
                            VStack(spacing: 10) {
                                Text(tr(api.appLanguage, "Elige personas de tu lista de contactos para llamarlas o escribirles por WhatsApp en un toque.", "Pick people from your contacts list to call or message them in one tap."))
                                    .font(.caption)
                                    .foregroundColor(.gray)
                                Button(action: { showAddContact = true }) {
                                    Label(tr(api.appLanguage, "Elegir de mis contactos", "Pick from contacts", "Aus Kontakten wählen", "Choisir dans mes contacts", "Escolher dos contatos", "Scegli dai contatti"), systemImage: "person.crop.circle.badge.plus")
                                        .font(.subheadline.bold())
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 10)
                                        .background(Color.white)
                                        .foregroundColor(.black)
                                        .cornerRadius(10)
                                }
                            }
                        } else {
                            VStack(spacing: 0) {
                                ForEach(Array(contacts.enumerated()), id: \.element.id) { idx, c in
                                    HStack(spacing: 12) {
                                        // Avatar circular exacto estilo WhatsApp (46x46) — tocar para elegir foto
                                        Button(action: {
                                            photoTargetContactId = c.id
                                            showContactPhotoPicker = true
                                        }) {
                                            if let b64 = c.photoBase64, let data = Data(base64Encoded: b64), let uiImg = UIImage(data: data) {
                                                Image(uiImage: uiImg)
                                                    .resizable()
                                                    .scaledToFill()
                                                    .frame(width: 46, height: 46)
                                                    .clipShape(Circle())
                                            } else {
                                                let initials = c.name.split(separator: " ").prefix(2).compactMap { $0.first.map(String.init) }.joined().uppercased()
                                                Text(initials.isEmpty ? "C" : initials)
                                                    .font(.subheadline.bold())
                                                    .frame(width: 46, height: 46)
                                                    .background(Color(white: 0.18))
                                                    .foregroundColor(.white)
                                                    .clipShape(Circle())
                                            }
                                        }
                                        .buttonStyle(.plain)

                                        VStack(alignment: .leading, spacing: 2) {
                                            Text(c.name)
                                                .font(.subheadline.bold())
                                                .foregroundColor(.white)
                                                .lineLimit(1)
                                            Text("\(c.relation.lowercased() == "cercano" ? tr(api.appLanguage, "Cercano", "Close contact", "Vertrauensperson", "Proche", "Próximo", "Contatto vicino") : c.relation) · \(c.phone)")
                                                .font(.caption)
                                                .foregroundColor(.gray)
                                                .lineLimit(1)
                                            if !c.pendingIssues.isEmpty {
                                                Text("\(c.pendingIssues.count) \(tr(api.appLanguage, "pendiente(s) en terapia", "pending in therapy", "offen in Therapie", "en attente", "pendente(s) em terapia", "in sospeso in terapia"))")
                                                    .font(.caption2)
                                                    .foregroundColor(.white.opacity(0.72))
                                            }
                                        }
                                        Spacer()
                                        Button(action: { selectedTherapyContactId = c.id }) {
                                            Image(systemName: "brain.head.profile")
                                                .font(.system(size: 14, weight: .semibold))
                                                .frame(width: 34, height: 34)
                                                .background(Color.white)
                                                .foregroundColor(.black)
                                                .clipShape(Circle())
                                        }
                                        if let wa = URL(string: "https://wa.me/\(c.phone.filter { $0.isNumber })") {
                                            Link(destination: wa) {
                                                Image(systemName: "bubble.left.fill")
                                                    .font(.system(size: 14))
                                                    .frame(width: 34, height: 34)
                                                    .background(Color(white: 0.18))
                                                    .foregroundColor(.white)
                                                    .clipShape(Circle())
                                            }
                                        }
                                    }
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 11)
                                    .contentShape(Rectangle())
                                    .onTapGesture { selectedTherapyContactId = c.id }
                                    .contextMenu {
                                        Button {
                                            selectedTherapyContactId = c.id
                                        } label: {
                                            Label(tr(api.appLanguage, "Terapia y pendientes", "Therapy & pending items", "Therapie & Offenes", "Thérapie et points en cours", "Terapia e pendências", "Terapia e sospesi"), systemImage: "brain.head.profile")
                                        }
                                        if let tel = URL(string: "tel://\(c.phone.filter { $0.isNumber || $0 == "+" })") {
                                            Link(destination: tel) {
                                                Label(tr(api.appLanguage, "Llamar", "Call", "Anrufen", "Appeler", "Ligar", "Chiama"), systemImage: "phone.fill")
                                            }
                                        }
                                        Button(role: .destructive) {
                                            contacts.removeAll { $0.id == c.id }
                                            saveContacts()
                                        } label: {
                                            Label(tr(api.appLanguage, "Eliminar contacto", "Remove contact", "Kontakt entfernen", "Supprimer le contact", "Remover contato", "Elimina contatto"), systemImage: "trash")
                                        }
                                    }

                                    if idx < contacts.count - 1 {
                                        Divider()
                                            .background(Color(white: 0.16))
                                            .padding(.leading, 70)
                                    }
                                }
                            }
                            .background(Color(white: 0.06))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(white: 0.16), lineWidth: 1))
                            .cornerRadius(14)
                        }
                    }
                    .padding(16)
                    .background(Color(white: 0.08))
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(white: 0.18), lineWidth: 1))
                    .cornerRadius(16)

                    // 4. Hábitos, sueño y medicación diaria
                    NexusHabitsSectionView()
                }
                .padding()
            }
            .background(Color.black)
            .navigationTitle(tr(api.appLanguage, "Bienestar", "Wellness", "Wohlbefinden", "Bien-être", "Bem-estar", "Benessere"))
            .onAppear(perform: loadContacts)
            .onDisappear { breathTask?.cancel() }
            .sheet(isPresented: $showAddContact) {
                IOSContactPickerSheet { pickedName, pickedPhone, photoB64 in
                    contacts.append(SupportContactItem(name: pickedName, relation: "Cercano", phone: pickedPhone, photoBase64: photoB64))
                    saveContacts()
                    NexusHaptics.success()
                }
            }
            .photosPicker(isPresented: $showContactPhotoPicker, selection: $selectedContactPhotoItem, matching: .images)
            .onChange(of: selectedContactPhotoItem) { newItem in
                guard let cid = photoTargetContactId, let item = newItem else { return }
                Task {
                    if let raw = try? await item.loadTransferable(type: Data.self) {
                        let compressed = nexusCompressImageToBase64(raw, maxDimension: 256, quality: 0.75)
                        await MainActor.run {
                            if let pos = contacts.firstIndex(where: { $0.id == cid }) {
                                contacts[pos].photoBase64 = compressed
                                saveContacts()
                                NexusHaptics.success()
                            }
                            selectedContactPhotoItem = nil
                            photoTargetContactId = nil
                        }
                    }
                }
            }
            .sheet(isPresented: Binding(
                get: { selectedTherapyContactId != nil },
                set: { if !$0 { selectedTherapyContactId = nil } }
            )) {
                if let cid = selectedTherapyContactId, let idx = contacts.firstIndex(where: { $0.id == cid }) {
                    let contact = contacts[idx]
                    NavigationStack {
                        ScrollView {
                            VStack(alignment: .leading, spacing: 14) {
                                Text(tr(api.appLanguage, "Anota las situaciones que te han molestado o tienes pendientes con \(contact.name). Puedes marcarlas como resueltas o trabajarlas en terapia con Nexus.", "Write down situations that bothered you or remain unresolved with \(contact.name). Mark them resolved or work through them in therapy with Nexus.", "Notiere Situationen, die dich bei \(contact.name) beschäftigt haben. Markiere sie als gelöst oder besprich sie mit Nexus.", "Notez les situations qui vous ont affecté(e) avec \(contact.name). Marquez-les résolues ou explorez-les avec Nexus.", "Anote situações que incomodaram ou estão pendentes com \(contact.name). Marque como resolvidas ou trabalhe com o Nexus.", "Annota le situazioni in sospeso con \(contact.name). Segnale come risolte o affrontale con Nexus."))
                                    .font(.caption)
                                    .foregroundColor(.gray)

                                HStack {
                                    TextField(tr(api.appLanguage, "Ej. Me molestó cuando...", "E.g. It bothered me when...", "Z.B. Mich hat gestört, als...", "Ex. Cela m'a gêné quand...", "Ex. Fiquei chateado quando...", "Es. Mi ha dato fastidio quando..."), text: $newIssueText)
                                        .padding(10)
                                        .background(Color(white: 0.14))
                                        .cornerRadius(10)
                                        .foregroundColor(.white)
                                    Button(action: {
                                        let clean = newIssueText.trimmingCharacters(in: .whitespacesAndNewlines)
                                        guard !clean.isEmpty, idx < contacts.count else { return }
                                        contacts[idx].pendingIssues.append(clean)
                                        saveContacts()
                                        newIssueText = ""
                                    }) {
                                        Image(systemName: "plus")
                                            .font(.headline)
                                            .frame(width: 40, height: 40)
                                            .background(Color.white)
                                            .foregroundColor(.black)
                                            .cornerRadius(10)
                                    }
                                }

                                if contact.pendingIssues.isEmpty {
                                    Text(tr(api.appLanguage, "Aún no tienes situaciones pendientes anotadas.", "No pending situations noted yet.", "Noch keine offenen Situationen notiert.", "Aucune situation en attente notée.", "Nenhuma situação pendente anotada.", "Nessuna situazione in sospeso."))
                                        .font(.caption)
                                        .foregroundColor(.gray)
                                        .padding(.vertical, 8)
                                } else {
                                    ForEach(Array(contact.pendingIssues.enumerated()), id: \.offset) { offset, issue in
                                        HStack {
                                            Text("\(offset + 1). \(issue)")
                                                .font(.subheadline)
                                                .foregroundColor(.white)
                                            Spacer()
                                            Button(tr(api.appLanguage, "Resuelto", "Resolved", "Gelöst", "Résolu", "Resolvido", "Risolto")) {
                                                guard idx < contacts.count, offset < contacts[idx].pendingIssues.count else { return }
                                                contacts[idx].pendingIssues.remove(at: offset)
                                                saveContacts()
                                                NexusHaptics.success()
                                            }
                                            .font(.caption2.bold())
                                            .padding(.horizontal, 8)
                                            .padding(.vertical, 5)
                                            .background(Color(white: 0.2))
                                            .foregroundColor(.white)
                                            .cornerRadius(6)
                                        }
                                        .padding(10)
                                        .background(Color(white: 0.1))
                                        .cornerRadius(10)
                                    }
                                }

                                Button(action: {
                                    let opening: String
                                    if contact.pendingIssues.isEmpty {
                                        opening = "Abrí este espacio privado para hablar con calma sobre tu relación con \(contact.name) (\(contact.relation)).\n\nAquí puedes expresarte con total libertad y sin juicios. Cuéntame: ¿qué está sucediendo con \(contact.name) en este momento, qué te ha generado malestar o qué te gustaría aclarar hoy?"
                                    } else {
                                        let listText = contact.pendingIssues.enumerated().map { "\($0.offset + 1). \($0.element)" }.joined(separator: "\n")
                                        opening = "Abrí este espacio privado para trabajar con calma tu relación con \(contact.name) (\(contact.relation)).\n\nVeo que tienes anotado como pendiente:\n\(listText)\n\nTómate tu tiempo, sin presión ni juicios. Cuéntame qué ha estado ocurriendo recientemente con \(contact.name) o por cuál de estos puntos prefieres que empecemos."
                                    }
                                    selectedTherapyContactId = nil
                                    onSendToChat("__THERAPY_OPEN__:\(opening)")
                                }) {
                                    Text(tr(api.appLanguage, "Abrir chat de terapia con Nexus", "Open therapy chat with Nexus", "Therapie-Chat mit Nexus öffnen", "Ouvrir le chat thérapie avec Nexus", "Abrir chat de terapia com Nexus", "Apri chat di terapia con Nexus"))
                                        .font(.headline)
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 14)
                                        .background(Color.white)
                                        .foregroundColor(.black)
                                        .cornerRadius(12)
                                }
                                .padding(.top, 8)
                            }
                            .padding()
                        }
                        .background(Color.black)
                        .navigationTitle("\(tr(api.appLanguage, "Terapia", "Therapy", "Therapie", "Thérapie", "Terapia", "Terapia")) · \(contact.name)")
                        .toolbar {
                            ToolbarItem(placement: .cancellationAction) {
                                Button(tr(api.appLanguage, "Cerrar", "Close", "Schließen", "Fermer", "Fechar", "Chiudi")) { selectedTherapyContactId = nil }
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
                        NexusHaptics.light()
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
    @ObservedObject private var habitsStore = NexusHabitsStore.shared
    @ObservedObject private var healthKit = NexusHealthKitManager.shared
    var onSendToChat: (String) -> Void = { _ in }
    @State private var selectedMood = "En calma"
    @State private var noteText = ""
    @State private var entries: [JournalEntryItem] = []

    private let moods = ["En calma", "Bien", "Pensativo", "Cansado", "Ansioso", "Abrumado"]

    private func moodScore(_ mood: String) -> Double {
        switch mood {
        case "Bien": return 1.0
        case "En calma": return 0.85
        case "Pensativo": return 0.62
        case "Cansado": return 0.45
        case "Ansioso": return 0.30
        case "Abrumado": return 0.20
        default: return 0.55
        }
    }

    private var activeStreakDays: Int {
        let cal = Calendar.current
        let fmt = DateFormatter()
        fmt.dateFormat = "yyyy-MM-dd"
        let days = Set(entries.map { fmt.string(from: $0.date) })
        var streak = 0
        for offset in 0..<60 {
            guard let d = cal.date(byAdding: .day, value: -offset, to: Date()) else { break }
            if days.contains(fmt.string(from: d)) {
                streak += 1
            } else if offset == 0 {
                continue
            } else {
                break
            }
        }
        return streak
    }

    private var last7Bars: [(label: String, score: Double)] {
        let cal = Calendar.current
        let dayFmt = DateFormatter()
        dayFmt.dateFormat = "E"
        dayFmt.locale = Locale(identifier: api.appLanguage)
        let keyFmt = DateFormatter()
        keyFmt.dateFormat = "yyyy-MM-dd"
        return (0..<7).reversed().compactMap { offset in
            guard let d = cal.date(byAdding: .day, value: -offset, to: Date()) else { return nil }
            let key = keyFmt.string(from: d)
            let dayEntries = entries.filter { keyFmt.string(from: $0.date) == key }
            let score = dayEntries.isEmpty ? 0.0 : dayEntries.map { moodScore($0.mood) }.reduce(0, +) / Double(dayEntries.count)
            return (String(dayFmt.string(from: d).prefix(2)).uppercased(), score)
        }
    }

    private var weeklyEntries: [JournalEntryItem] {
        let cutoff = Calendar.current.date(byAdding: .day, value: -7, to: Date()) ?? Date()
        return entries.filter { $0.date >= cutoff }
    }

    private var stressedDaysCount: Int {
        weeklyEntries.filter { $0.mood == "Ansioso" || $0.mood == "Abrumado" || $0.mood == "Cansado" }.count
    }

    private var predominantMood: String {
        let grouped = Dictionary(grouping: weeklyEntries, by: { $0.mood })
        return grouped.max(by: { $0.value.count < $1.value.count })?.key
            ?? tr(api.appLanguage, "Sin registros", "No entries", "Keine Einträge", "Aucune entrée", "Sem registros", "Nessuna voce")
    }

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

                    // Racha + Gráfica emocional 7 días + Adherencia de hábitos + Salud
                    VStack(alignment: .leading, spacing: 12) {
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(tr(api.appLanguage, "RACHA DE CHECK-INS", "CHECK-IN STREAK", "CHECK-IN-SERIE", "SÉRIE DE SUIVI", "SEQUÊNCIA", "SERIE DI CHECK-IN"))
                                    .font(.caption2.bold())
                                    .tracking(1)
                                    .foregroundColor(.gray)
                                Text("\(activeStreakDays) \(tr(api.appLanguage, "días", "days", "Tage", "jours", "dias", "giorni"))")
                                    .font(.title3.bold())
                                    .foregroundColor(.white)
                            }
                            Spacer()
                            VStack(alignment: .trailing, spacing: 2) {
                                Text(tr(api.appLanguage, "HÁBITOS HOY", "HABITS TODAY", "GEWOHNHEITEN HEUTE", "HABITUDES", "HÁBITOS HOJE", "ABITUDINI OGGI"))
                                    .font(.caption2.bold())
                                    .tracking(1)
                                    .foregroundColor(.gray)
                                Text("\(habitsStore.todayDoneCount)/\(habitsStore.habits.count)")
                                    .font(.title3.bold())
                                    .foregroundColor(.white)
                            }
                        }

                        // Mini barra de adherencia
                        GeometryReader { geo in
                            ZStack(alignment: .leading) {
                                RoundedRectangle(cornerRadius: 4).fill(Color(white: 0.16)).frame(height: 6)
                                RoundedRectangle(cornerRadius: 4).fill(Color.white)
                                    .frame(width: geo.size.width * CGFloat(habitsStore.todayCompletionRatio), height: 6)
                            }
                        }
                        .frame(height: 6)

                        Divider().background(Color(white: 0.18))

                        // Gráfica de barras monocromática (últimos 7 días)
                        HStack(alignment: .bottom, spacing: 8) {
                            ForEach(Array(last7Bars.enumerated()), id: \.offset) { _, bar in
                                VStack(spacing: 4) {
                                    RoundedRectangle(cornerRadius: 4)
                                        .fill(bar.score > 0 ? Color.white : Color(white: 0.16))
                                        .frame(height: max(6, CGFloat(bar.score) * 58))
                                    Text(bar.label)
                                        .font(.system(size: 10, weight: .medium))
                                        .foregroundColor(.gray)
                                }
                                .frame(maxWidth: .infinity)
                            }
                        }
                        .frame(height: 76, alignment: .bottom)

                        if healthKit.isAvailable {
                            Divider().background(Color(white: 0.18))
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(tr(api.appLanguage, "APPLE SALUD", "APPLE HEALTH", "APPLE HEALTH", "APPLE SANTÉ", "APPLE SAÚDE", "APPLE SALUTE"))
                                        .font(.caption2.bold())
                                        .tracking(1)
                                        .foregroundColor(.gray)
                                    Text(
                                        healthKit.summaryText.isEmpty
                                            ? tr(api.appLanguage, "Conecta sueño, pulso y pasos", "Connect sleep, HR and steps", "Schlaf, Puls & Schritte verbinden", "Connecter sommeil, FC et pas", "Conecte sono, pulso e passos", "Connetti sonno, FC e passi")
                                            : healthKit.summaryText
                                    )
                                    .font(.caption)
                                    .foregroundColor(.white.opacity(0.86))
                                }
                                Spacer()
                                Button(action: { healthKit.requestAuthorizationAndRefresh() }) {
                                    Text(healthKit.isConnected ? tr(api.appLanguage, "Actualizar", "Refresh", "Aktualisieren", "Actualiser", "Atualizar", "Aggiorna") : tr(api.appLanguage, "Conectar", "Connect", "Verbinden", "Connecter", "Conectar", "Connetti"))
                                        .font(.caption2.bold())
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 6)
                                        .background(Color.white)
                                        .foregroundColor(.black)
                                        .cornerRadius(8)
                                }
                            }
                        }

                        Button(action: {
                            let summary = "Revisa mi semana con calma: llevo \(activeStreakDays) días de check-in, estado predominante \(predominantMood), hábitos hoy \(habitsStore.todayDoneCount)/\(habitsStore.habits.count)\(healthKit.summaryText.isEmpty ? "" : ", Apple Salud: \(healthKit.summaryText)"). ¿Qué me sugieres?"
                            onSendToChat(summary)
                        }) {
                            Text(tr(api.appLanguage, "Revisar mi semana con \(api.aiAssistantName)", "Review my week with \(api.aiAssistantName)", "Woche mit \(api.aiAssistantName) prüfen", "Analyser ma semaine avec \(api.aiAssistantName)", "Revisar minha semana com \(api.aiAssistantName)", "Rivedi la settimana con \(api.aiAssistantName)"))
                                .font(.caption.bold())
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 9)
                                .background(Color.white)
                                .foregroundColor(.black)
                                .cornerRadius(10)
                        }
                    }
                    .padding(14)
                    .background(Color(white: 0.08))
                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(white: 0.2), lineWidth: 1))
                    .cornerRadius(14)

                    // Resumen emocional semanal automático (últimos 7 días)
                    if !weeklyEntries.isEmpty {
                        VStack(alignment: .leading, spacing: 8) {
                            Text(tr(api.appLanguage, "RESUMEN SEMANAL (7 DÍAS)", "WEEKLY SUMMARY (7 DAYS)", "WOCHENÜBERSICHT (7 TAGE)", "RÉSUMÉ HEBDOMADAIRE", "RESUMO SEMANAL (7 DIAS)", "RIEPILOGO SETTIMANALE"))
                                .font(.caption2.bold())
                                .tracking(1)
                                .foregroundColor(.gray)
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(tr(api.appLanguage, "Registros", "Entries", "Einträge", "Entrées", "Registros", "Voci")).font(.caption2).foregroundColor(.gray)
                                    Text("\(weeklyEntries.count)").font(.headline).foregroundColor(.white)
                                }
                                Spacer()
                                VStack(alignment: .trailing, spacing: 2) {
                                    Text(tr(api.appLanguage, "Estado predominante", "Most frequent mood", "Häufigste Stimmung", "Humeur dominante", "Humor predominante", "Umore predominante")).font(.caption2).foregroundColor(.gray)
                                    Text(predominantMood).font(.headline).foregroundColor(.white)
                                }
                            }
                            if stressedDaysCount >= 3 {
                                Divider().background(Color(white: 0.2))
                                Text(tr(api.appLanguage, "Has registrado varios momentos de tensión o cansancio esta semana. Hablarlo o hacer una pausa de respiración puede ayudarte.", "You've logged several moments of tension or fatigue this week. Talking it through or taking a breathing break may help.", "Du hast diese Woche mehrfach Anspannung oder Müdigkeit eingetragen. Darüber zu sprechen oder eine Atemübung zu machen kann helfen.", "Vous avez enregistré plusieurs moments de tension ou de fatigue cette semaine. En parler ou faire une pause respiratoire peut vous aider.", "Você registrou vários momentos de tensão ou cansaço esta semana. Conversar ou fazer uma pausa de respiração pode ajudar.", "Hai registrato diversi momenti di tensione o stanchezza questa settimana. Parlarne o fare una pausa di respirazione può aiutarti."))
                                    .font(.caption)
                                    .foregroundColor(Color(white: 0.85))
                                Button(action: {
                                    onSendToChat("Esta semana me he sentido con bastante cansancio o ansiedad (\(stressedDaysCount) registros). ¿Podemos hablarlo con calma?")
                                }) {
                                    Text(tr(api.appLanguage, "Hablarlo con Nexus", "Talk it through with Nexus", "Mit Nexus besprechen", "En parler avec Nexus", "Conversar com o Nexus", "Parlane con Nexus"))
                                        .font(.caption.bold())
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 9)
                                        .background(Color.white)
                                        .foregroundColor(.black)
                                        .cornerRadius(10)
                                }
                            }
                        }
                        .padding(14)
                        .background(Color(white: 0.09))
                        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(white: 0.22), lineWidth: 1))
                        .cornerRadius(14)
                    }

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
                                HStack {
                                    Spacer()
                                    Button(action: {
                                        NexusHaptics.light()
                                        NexusSoundEngine.shared.playSoftTap()
                                        let prompt = "Retomemos esta nota de mi diario (\(entry.mood)): \"\(entry.text)\". Ayúdame a analizarla y darme claridad."
                                        onSendToChat(prompt)
                                    }) {
                                        HStack(spacing: 5) {
                                            Image(systemName: "bubble.left.and.bubble.right")
                                                .font(.system(size: 11, weight: .semibold))
                                            Text(tr(api.appLanguage, "Hablar con Nexus", "Talk with Nexus"))
                                                .font(.caption2.bold())
                                        }
                                        .foregroundColor(.white.opacity(0.88))
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 6)
                                        .background(Color.white.opacity(0.10))
                                        .cornerRadius(8)
                                    }
                                    .buttonStyle(.plain)
                                }
                                .padding(.top, 2)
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
            .navigationTitle(tr(api.appLanguage, "Progreso", "Progress", "Fortschritt", "Progrès", "Progresso", "Progressi"))
            .onAppear(perform: loadEntries)
        }
    }

    private func saveEntry() {
        let trimmed = noteText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        entries.insert(JournalEntryItem(mood: selectedMood, text: trimmed), at: 0)
        NexusHaptics.success()
        noteText = ""
        if let data = try? JSONEncoder().encode(entries) {
            UserDefaults.standard.set(data, forKey: "nexus_journal_entries")
        }
        NexusCloudSyncManager.shared.backupNow(api: api) { _, _ in }
    }

    private func loadEntries() {
        if let data = UserDefaults.standard.data(forKey: "nexus_journal_entries"),
           let decoded = try? JSONDecoder().decode([JournalEntryItem].self, from: data) {
            entries = decoded
        }
    }
}


/// Sección de hábitos, sueño, medicación y rutinas diarias (monocromático B&N).
struct NexusHabitsSectionView: View {
    @EnvironmentObject var api: NexusAPIClient
    @ObservedObject private var store = NexusHabitsStore.shared
    @State private var showAddHabit = false
    @State private var newHabitTitle = ""
    @State private var newHabitReminder = false

    var body: some View {
        let dayKeys = store.last7DayKeys()
        let today = store.todayKey()

        VStack(alignment: .leading, spacing: 12) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(tr(api.appLanguage, "Hábitos y medicación diaria", "Daily habits & medication", "Tägliche Gewohnheiten & Medikamente", "Habitudes & traitement", "Hábitos e medicação", "Abitudini e farmaci"))
                        .font(.headline)
                        .foregroundColor(.white)
                    Text("\(store.todayDoneCount)/\(store.habits.count) " + tr(api.appLanguage, "completados hoy", "completed today", "heute erledigt", "complétés aujourd'hui", "concluídos hoje", "completati oggi"))
                        .font(.caption)
                        .foregroundColor(.gray)
                }
                Spacer()
                Button(action: {
                    newHabitTitle = ""
                    newHabitReminder = false
                    showAddHabit = true
                }) {
                    Text("+ " + tr(api.appLanguage, "Añadir", "Add", "Hinzufügen", "Ajouter", "Adicionar", "Aggiungi"))
                        .font(.caption.bold())
                        .padding(.horizontal, 10)
                        .padding(.vertical, 6)
                        .background(Color.white)
                        .foregroundColor(.black)
                        .cornerRadius(8)
                }
            }

            GeometryReader { geo in
                ZStack(alignment: .leading) {
                    RoundedRectangle(cornerRadius: 4).fill(Color(white: 0.16)).frame(height: 5)
                    RoundedRectangle(cornerRadius: 4).fill(Color.white)
                        .frame(width: geo.size.width * CGFloat(store.todayCompletionRatio), height: 5)
                }
            }
            .frame(height: 5)

            VStack(spacing: 8) {
                ForEach(store.habits) { habit in
                    let done = habit.completedDates.contains(today)
                    let streak = store.streakDays(for: habit)
                    HStack(spacing: 10) {
                        Button(action: {
                            store.toggleToday(id: habit.id)
                            NexusHaptics.light()
                        }) {
                            Image(systemName: done ? "checkmark.circle.fill" : "circle")
                                .font(.system(size: 20))
                                .foregroundColor(done ? .white : .gray)
                        }
                        .buttonStyle(.plain)

                        VStack(alignment: .leading, spacing: 4) {
                            Text(habit.title)
                                .font(.subheadline)
                                .strikethrough(done, color: .gray)
                                .foregroundColor(done ? .gray : .white)
                                .lineLimit(1)
                            HStack(spacing: 4) {
                                ForEach(dayKeys, id: \.self) { dk in
                                    Circle()
                                        .fill(habit.completedDates.contains(dk) ? Color.white : Color(white: 0.22))
                                        .frame(width: 6, height: 6)
                                }
                                if streak > 0 {
                                    Text("· \(streak)d")
                                        .font(.caption2)
                                        .foregroundColor(.white.opacity(0.65))
                                }
                            }
                        }

                        Spacer()

                        Button(action: { store.toggleReminder(id: habit.id) }) {
                            Image(systemName: habit.reminderEnabled ? "bell.fill" : "bell.slash")
                                .font(.caption)
                                .foregroundColor(habit.reminderEnabled ? .white : .gray)
                                .padding(6)
                        }
                        .buttonStyle(.plain)

                        Button(action: { store.deleteHabit(id: habit.id) }) {
                            Image(systemName: "trash")
                                .font(.caption)
                                .foregroundColor(.gray)
                                .padding(6)
                        }
                        .buttonStyle(.plain)
                    }
                    .padding(10)
                    .background(Color(white: 0.11))
                    .cornerRadius(10)
                }
            }
        }
        .padding(16)
        .background(Color(white: 0.08))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(white: 0.18), lineWidth: 1))
        .cornerRadius(16)
        .alert(tr(api.appLanguage, "Nuevo hábito o rutina", "New habit or routine", "Neue Gewohnheit", "Nouvelle habitude", "Novo hábito", "Nuova abitudine"), isPresented: $showAddHabit) {
            TextField(tr(api.appLanguage, "Ej. Tomar vitaminas, Leer 15 min", "E.g. Vitamins, Read 15 min", "Z.B. Lesen 15 Min", "Ex. Lire 15 min", "Ex. Ler 15 min", "Es. Leggere 15 min"), text: $newHabitTitle)
            Button(tr(api.appLanguage, "Guardar con aviso", "Save with reminder", "Mit Erinnerung", "Avec rappel", "Com lembrete", "Con promemoria")) {
                store.addHabit(title: newHabitTitle, reminderEnabled: true)
            }
            Button(tr(api.appLanguage, "Guardar", "Save", "Speichern", "Enregistrer", "Salvar", "Salva")) {
                store.addHabit(title: newHabitTitle, reminderEnabled: false)
            }
            Button(tr(api.appLanguage, "Cancelar", "Cancel", "Abbrechen", "Annuler", "Cancelar", "Annulla"), role: .cancel) {}
        }
    }
}
