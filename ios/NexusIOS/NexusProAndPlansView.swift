import SwiftUI

struct NexusSubscriptionView: View {
    @EnvironmentObject var api: NexusAPIClient
    @State private var showPaymentSheet = false
    @State private var showHistorySheet = false
    @State private var paymentHistory: [PaymentHistoryItem] = []
    @State private var isLoadingHistory = false
    @State private var showRedeemSheet = false
    @State private var promoInput = ""
    @State private var isRedeeming = false
    @State private var syncStatus = ""
    @State private var isSyncing = false

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    Text(tr(api.appLanguage, "Actualiza tu plan", "Upgrade your plan", "Tarif upgraden", "Mettre à niveau", "Atualize seu plano", "Aggiorna il piano"))
                        .font(.title.bold())
                        .foregroundColor(.white)
                    Text(tr(api.appLanguage, "Espacio Personal gratuito. Espacio Profesional completo con suscripción.", "Free Personal Space. Full Professional Space with subscription.", "Persönlicher Bereich kostenlos. Professioneller Bereich im Abo.", "Espace Personnel gratuit. Espace Professionnel par abonnement.", "Espaço Pessoal gratuito. Espaço Profissional por assinatura.", "Spazio Personale gratuito. Spazio Professionale con abbonamento."))
                        .font(.subheadline)
                        .foregroundColor(.gray)

                    if api.isPremium {
                        HStack {
                            Image(systemName: "checkmark.seal.fill").foregroundColor(.white)
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Plan Profesional activo").font(.subheadline.bold()).foregroundColor(.white)
                                Text("\(max(1, api.remainingDays)) días restantes · 100 consultas / 24 h")
                                    .font(.caption)
                                    .foregroundColor(.gray)
                            }
                            Spacer()
                        }
                        .padding(14)
                        .background(Color(white: 0.12))
                        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.white, lineWidth: 1))
                        .cornerRadius(14)
                    }

                    // Plan Gratuito (Personal)
                    IOSPlanCard(
                        title: tr(api.appLanguage, "Gratis · Personal", "Free · Personal", "Kostenlos · Persönlich", "Gratuit · Personnel", "Gratuito · Pessoal", "Gratuito · Personale"),
                        price: tr(api.appLanguage, "$0 / mes", "$0 / month", "0 $ / Monat", "0 $ / mois", "$0 / mês", "0 $ / mese"),
                        isActive: !api.isPremium,
                        features: [
                            tr(api.appLanguage, "Espacio Personal completo: Bienestar, Respiración guiada, Diario emocional, Resumen semanal y Red de apoyo", "Full Personal Space: Wellness, Guided Breathing, Emotional Journal, Weekly Summary & Support Network", "Voller persönlicher Bereich: Wohlbefinden, Atmung, Tagebuch, Wochenübersicht & Netzwerk", "Espace Personnel complet : Bien-être, Respiration, Journal, Résumé hebdomadaire & Soutien", "Espaço Pessoal completo: Bem-estar, Respiração, Diário, Resumo semanal e Rede de apoio", "Spazio Personale completo: Benessere, Respirazione, Diario, Riepilogo settimanale e Rete"),
                            tr(api.appLanguage, "30 mensajes cada 24 horas en el chat multimodal", "30 messages every 24 hours in multimodal chat", "30 Nachrichten alle 24 Stunden im multimodalen Chat", "30 messages toutes les 24 heures en chat multimodal", "30 mensagens a cada 24 horas no chat multimodal", "30 messaggi ogni 24 ore in chat multimodale"),
                            tr(api.appLanguage, "Hasta 30 archivos adjuntos al mes (fotos, documentos PDF y notas de voz)", "Up to 30 attachments/month (photos, PDFs & voice notes)", "Bis zu 30 Anhänge/Monat (Fotos, PDFs & Sprachnotizen)", "Jusqu'à 30 pièces jointes/mois (photos, PDF & notes vocales)", "Até 30 anexos/mês (fotos, PDFs e notas de voz)", "Fino a 30 allegati/mese (foto, PDF e note vocali)"),
                            tr(api.appLanguage, "Historial persistente, recordatorios diarios, respaldo JSON y 6 idiomas", "Persistent history, daily reminders, JSON backup & 6 languages", "Dauerhafter Verlauf, tägliche Erinnerungen, JSON-Backup & 6 Sprachen", "Historique persistant, rappels quotidiens, sauvegarde JSON et 6 langues", "Histórico persistente, lembretes diários, backup JSON e 6 idiomas", "Cronologia persistente, promemoria giornalieri, backup JSON e 6 lingue")
                        ]
                    )

                    // Plan Profesional (cuota moderada y equilibrada)
                    IOSPlanCard(
                        title: tr(api.appLanguage, "Plan Profesional", "Professional Plan", "Professioneller Tarif", "Forfait Professionnel", "Plano Profissional", "Piano Professionale"),
                        price: tr(api.appLanguage, "$20 / mes", "$20 / month", "20 $ / Monat", "20 $ / mois", "$20 / mês", "20 $ / mese"),
                        isActive: api.isPremium,
                        features: [
                            tr(api.appLanguage, "Todo el Espacio Profesional (16 módulos: DSM-5-TR / CIE-11, Consentimiento Informado PDF, Tareas Terapéuticas y Protocolo de Crisis)", "Full Professional Space (16 modules: DSM-5-TR / ICD-11, Informed Consent PDF, Therapeutic Homework & Crisis Protocol)", "Voller professioneller Bereich (16 Module: DSM-5-TR / ICD-11, Einwilligungs-PDF, Therapieaufgaben & Krisenprotokoll)", "Tout l'Espace Professionnel (16 modules : DSM-5-TR / CIM-11, Consentement PDF, Tâches thérapeutiques et Protocole de crise)", "Todo o Espaço Profissional (16 módulos: DSM-5-TR / CID-11, Consentimento PDF, Tarefas Terapêuticas e Protocolo de Crise)", "Tutto lo Spazio Professionale (16 moduli: DSM-5-TR / ICD-11, Consenso PDF, Compiti Terapeutici e Protocollo di Crisi)"),
                            tr(api.appLanguage, "100 consultas cada 24 horas en el chat multimodal y hasta 100 archivos adjuntos al mes (fotos, PDF y audio)", "100 queries every 24 hours in multimodal chat & up to 100 attachments/month (photos, PDF & audio)", "100 Anfragen alle 24 Stunden & bis zu 100 Anhänge/Monat (Fotos, PDF & Audio)", "100 requêtes toutes les 24 heures et jusqu'à 100 pièces jointes/mois (photos, PDF et audio)", "100 consultas a cada 24 horas e até 100 anexos/mês (fotos, PDF e áudio)", "100 richieste ogni 24 ore e fino a 100 allegati/mese (foto, PDF e audio)"),
                            tr(api.appLanguage, "7 escalas psicométricas oficiales (PHQ-9, GAD-7, C-SSRS, PCL-5, ISI, AUDIT, ASRS)", "7 official psychometric scales (PHQ-9, GAD-7, C-SSRS, PCL-5, ISI, AUDIT, ASRS)", "7 offizielle psychometrische Skalen (PHQ-9, GAD-7, C-SSRS, PCL-5, ISI, AUDIT, ASRS)", "7 échelles psychométriques officielles (PHQ-9, GAD-7, C-SSRS, PCL-5, ISI, AUDIT, ASRS)", "7 escalas psicométricas oficiais (PHQ-9, GAD-7, C-SSRS, PCL-5, ISI, AUDIT, ASRS)", "7 scale psicometriche ufficiali (PHQ-9, GAD-7, C-SSRS, PCL-5, ISI, AUDIT, ASRS)"),
                            tr(api.appLanguage, "Expedientes de pacientes, gráfico longitudinal con alerta de recaída, red familiar y asistencia/honorarios", "Patient records, longitudinal chart with relapse alert, family network & attendance/fees tracker", "Patientenakten, Verlaufsdiagramm mit Rückfallwarnung, Familiennetzwerk & Anwesenheit/Honorare", "Dossiers patients, suivi longitudinal, réseau familial, présences et honoraires", "Prontuários, gráfico longitudinal, rede familiar, presença e honorários", "Cartelle pazienti, grafico longitudinale, rete familiare, presenze e onorari"),
                            tr(api.appLanguage, "Notas SOAP, síntesis clínica ética y hasta 30 informes PDF firmados al mes", "SOAP notes, ethical clinical synthesis & up to 30 signed PDF reports/month", "SOAP-Notizen, ethische klinische Synthese & bis zu 30 signierte PDF-Berichte/Monat", "Notes SOAP, synthèse clinique éthique et jusqu'à 30 rapports PDF signés/mois", "Notas SOAP, síntese clínica ética e até 30 relatórios PDF assinados/mês", "Note SOAP, sintesi clinica etica e fino a 30 report PDF firmati/mese")
                        ]
                    )

                    if !api.isPremium {
                        Button(action: { showPaymentSheet = true }) {
                            Text(tr(api.appLanguage, "Activar Plan Profesional ($20 / mes)", "Activate Professional Plan ($20 / mo)"))
                                .font(.headline)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 15)
                                .background(Color.white)
                                .foregroundColor(.black)
                                .cornerRadius(14)
                        }

                        Button(action: { showRedeemSheet = true }) {
                            Text(tr(api.appLanguage, "¿Tienes un cupón? Canjear código", "Have a coupon? Redeem code"))
                                .font(.subheadline)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 8)
                                .foregroundColor(.gray)
                        }
                    }

                    Button(action: {
                        showHistorySheet = true
                        isLoadingHistory = true
                        Task {
                            let list = await api.fetchPaymentHistory()
                            await MainActor.run {
                                paymentHistory = list
                                isLoadingHistory = false
                            }
                        }
                    }) {
                        Text(tr(api.appLanguage, "Ver historial de pagos", "View payment history", "Zahlungsverlauf ansehen", "Voir l'historique des paiements", "Ver histórico de pagamentos", "Vedi cronologia pagamenti"))
                            .font(.subheadline)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 6)
                            .foregroundColor(.gray)
                    }

                    Button(action: {
                        isSyncing = true
                        Task {
                            let res = await api.syncSubscription()
                            await MainActor.run {
                                syncStatus = res.1
                                isSyncing = false
                            }
                        }
                    }) {
                        Text(isSyncing ? "Verificando suscripción..." : "Sincronizar suscripción")
                            .font(.subheadline)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 10)
                            .foregroundColor(.white.opacity(0.8))
                    }
                    .disabled(isSyncing)

                    if !syncStatus.isEmpty {
                        Text(syncStatus)
                            .font(.caption)
                            .foregroundColor(.gray)
                            .frame(maxWidth: .infinity, alignment: .center)
                    }
                }
                .padding()
            }
            .background(Color.black)
            .navigationTitle(tr(api.appLanguage, "Planes", "Plans", "Tarife", "Forfaits", "Planos", "Piani"))
            .sheet(isPresented: $showPaymentSheet) {
                IOSPaymentCheckoutSheet()
            }
            .sheet(isPresented: $showHistorySheet) {
                NavigationStack {
                    Group {
                        if isLoadingHistory {
                            ProgressView().tint(.white)
                        } else if paymentHistory.isEmpty {
                            Text(tr(api.appLanguage, "Aún no tienes pagos registrados.", "No payments recorded yet."))
                                .font(.subheadline)
                                .foregroundColor(.gray)
                        } else {
                            List(paymentHistory) { item in
                                VStack(alignment: .leading, spacing: 4) {
                                    HStack {
                                        Text(item.payment_method ?? "PAGO").font(.caption.bold()).foregroundColor(.white)
                                        Spacer()
                                        Text(item.status ?? "PENDING")
                                            .font(.caption2.bold())
                                            .padding(.horizontal, 8)
                                            .padding(.vertical, 3)
                                            .background(Color(white: 0.18))
                                            .foregroundColor(.white)
                                            .cornerRadius(6)
                                    }
                                    Text("\(item.amount ?? "0") \(item.currency ?? "") · Ref: \(item.reference_id ?? "-")")
                                        .font(.caption)
                                        .foregroundColor(.gray)
                                }
                                .listRowBackground(Color(white: 0.08))
                            }
                            .scrollContentBackground(.hidden)
                        }
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .background(Color.black)
                    .navigationTitle(tr(api.appLanguage, "Historial de pagos", "Payment history"))
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button(tr(api.appLanguage, "Cerrar", "Close")) { showHistorySheet = false }
                        }
                    }
                }
            }
            .sheet(isPresented: $showRedeemSheet) {
                NavigationStack {
                    VStack(spacing: 16) {
                        Text("Introduce tu cupón promocional para activar el Plan Profesional.")
                            .font(.subheadline)
                            .foregroundColor(.gray)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        TextField("Código (ej. nexus2727)", text: $promoInput)
                            .autocapitalization(.none)
                            .padding(12)
                            .background(Color(white: 0.14))
                            .cornerRadius(12)
                            .foregroundColor(.white)
                        Button(action: {
                            isRedeeming = true
                            Task {
                                let res = await api.redeemPromoCode(promoInput)
                                await MainActor.run {
                                    syncStatus = res.1
                                    isRedeeming = false
                                    if res.0 {
                                        promoInput = ""
                                        showRedeemSheet = false
                                    }
                                }
                            }
                        }) {
                            Text(isRedeeming ? "Verificando cupón..." : "Canjear cupón")
                                .font(.headline)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 14)
                                .background(promoInput.isEmpty ? Color(white: 0.25) : Color.white)
                                .foregroundColor(promoInput.isEmpty ? .gray : .black)
                                .cornerRadius(12)
                        }
                        .disabled(isRedeeming || promoInput.trimmingCharacters(in: .whitespaces).isEmpty)
                        if !syncStatus.isEmpty {
                            Text(syncStatus)
                                .font(.caption)
                                .foregroundColor(.gray)
                                .multilineTextAlignment(.center)
                                .frame(maxWidth: .infinity)
                        }
                        Spacer()
                    }
                    .padding()
                    .background(Color.black)
                    .navigationTitle("Canjear cupón")
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button("Cerrar") { showRedeemSheet = false }
                        }
                    }
                }
            }
        }
    }
}

struct IOSPlanCard: View {
    let title: String
    let price: String
    let isActive: Bool
    let features: [String]

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text(title).font(.headline).foregroundColor(.white)
                Spacer()
                if isActive {
                    Text("PLAN ACTUAL")
                        .font(.caption2.bold())
                        .padding(.horizontal, 8)
                        .padding(.vertical, 4)
                        .background(Color.white.opacity(0.16))
                        .foregroundColor(.white)
                        .cornerRadius(6)
                }
            }
            Text(price).font(.title3.bold()).foregroundColor(Color(white: 0.85))
            Divider().background(Color(white: 0.2))
            ForEach(features, id: \.self) { f in
                HStack(alignment: .top, spacing: 8) {
                    Image(systemName: "checkmark")
                        .font(.caption.bold())
                        .foregroundColor(.white)
                        .padding(.top, 3)
                    Text(f).font(.subheadline).foregroundColor(Color(white: 0.88))
                }
            }
        }
        .padding(16)
        .background(Color(white: isActive ? 0.11 : 0.07))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(isActive ? Color.white : Color(white: 0.2), lineWidth: isActive ? 1.5 : 1))
        .cornerRadius(16)
    }
}

struct IOSPaymentCheckoutSheet: View {
    @EnvironmentObject var api: NexusAPIClient
    @Environment(\.dismiss) var dismiss

    @State private var method = 0 // 0: Binance Pay, 1: Pago Móvil
    @State private var reference = ""
    @State private var euroRate: Double? = nil
    @State private var statusMsg = ""
    @State private var isSubmitting = false

    private var bsAmount: Double {
        let rate = euroRate ?? 0
        return rate > 0 ? (20.0 * rate) : 0
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    Picker("Método de pago", selection: $method) {
                        Text("Binance Pay").tag(0)
                        Text("Pago Móvil").tag(1)
                    }
                    .pickerStyle(.segmented)

                    if method == 0 {
                        VStack(spacing: 14) {
                            Text("Binance Pay · 20.00 USDT")
                                .font(.headline)
                                .foregroundColor(.white)

                            Image("qr_binance_pay")
                                .resizable()
                                .interpolation(.none)
                                .scaledToFit()
                                .frame(width: 190, height: 190)
                                .padding(10)
                                .background(Color.white)
                                .cornerRadius(14)

                            VStack(spacing: 10) {
                                copyRow(label: "ID de usuario", value: "1141200812")
                                copyRow(label: "Usuario", value: "Nxknxwn")
                                copyRow(label: "Monto exacto", value: "20.00 USDT")
                            }
                        }
                        .padding(16)
                        .background(Color(white: 0.09))
                        .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(white: 0.2), lineWidth: 1))
                        .cornerRadius(16)
                    } else {
                        VStack(spacing: 14) {
                            Text("Pago Móvil · Bancaribe (0114)")
                                .font(.headline)
                                .foregroundColor(.white)

                            Image("qr_bancaribe_pagomovil")
                                .resizable()
                                .interpolation(.none)
                                .scaledToFit()
                                .frame(width: 190, height: 190)
                                .padding(10)
                                .background(Color.white)
                                .cornerRadius(14)

                            VStack(spacing: 10) {
                                copyRow(label: "Banco", value: "Bancaribe (0114)")
                                copyRow(label: "Teléfono", value: "04147905984")
                                copyRow(label: "Cédula", value: "32349107")
                                if bsAmount > 0 {
                                    copyRow(label: "Monto exacto (20 € BCV)", value: String(format: "%.2f Bs", bsAmount))
                                } else {
                                    Text("Calculando tasa Euro BCV en vivo...")
                                        .font(.caption)
                                        .foregroundColor(.gray)
                                }
                            }
                        }
                        .padding(16)
                        .background(Color(white: 0.09))
                        .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(white: 0.2), lineWidth: 1))
                        .cornerRadius(16)
                    }

                    TextField(method == 0 ? "Order ID / Referencia de Binance" : "Número de referencia de Pago Móvil", text: $reference)
                        .padding(12)
                        .background(Color(white: 0.14))
                        .cornerRadius(12)
                        .foregroundColor(.white)

                    if !statusMsg.isEmpty {
                        Text(statusMsg).font(.caption).foregroundColor(.white)
                    }

                    Button(action: submitPayment) {
                        Text(isSubmitting ? "Verificando pago..." : "Verificar y activar suscripción")
                            .font(.headline)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 14)
                            .background(reference.isEmpty ? Color(white: 0.25) : Color.white)
                            .foregroundColor(reference.isEmpty ? .gray : .black)
                            .cornerRadius(12)
                    }
                    .disabled(isSubmitting || reference.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
                .padding()
            }
            .background(Color.black)
            .navigationTitle("Suscripción Profesional")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cerrar") { dismiss() }
                }
            }
            .task {
                euroRate = await api.fetchEuroRate()
            }
        }
    }

    private func copyRow(label: String, value: String) -> some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(label).font(.caption).foregroundColor(.gray)
                Text(value).font(.subheadline.bold()).foregroundColor(.white)
            }
            Spacer()
            Button("Copiar") {
                UIPasteboard.general.string = value
                NexusHaptics.light()
                statusMsg = "Copiado: \(value)"
            }
            .font(.caption.bold())
            .padding(.horizontal, 10)
            .padding(.vertical, 6)
            .background(Color.white)
            .foregroundColor(.black)
            .cornerRadius(8)
        }
    }

    private func submitPayment() {
        if method == 1 && bsAmount <= 0 {
            statusMsg = "Obteniendo tasa Euro BCV en vivo... intenta de nuevo en unos segundos."
            Task { euroRate = await api.fetchEuroRate() }
            return
        }
        isSubmitting = true
        let payMethod = method == 0 ? "BINANCE_PAY" : "PAGOMOVIL_MANUAL"
        let amount = method == 0 ? 20.0 : bsAmount
        let currency = method == 0 ? "USDT" : "VES"
        Task {
            let res = await api.reportManualPayment(method: payMethod, reference: reference, amount: amount, currency: currency)
            await MainActor.run {
                statusMsg = res.1
                isSubmitting = false
                if api.isPremium { dismiss() }
            }
        }
    }
}

struct NexusProWorkspaceView: View {
    @EnvironmentObject var api: NexusAPIClient

    @State private var phqScores: [Int] = Array(repeating: 0, count: 9)
    @State private var gadScores: [Int] = Array(repeating: 0, count: 7)
    @State private var activeScale = 0 // 0: PHQ-9, 1: GAD-7
    @State private var soapBrief = ""
    @State private var soapResult = ""
    @State private var isGeneratingSoap = false
    @State private var timerMinutes = 50
    @State private var timerSecondsRemaining = 50 * 60
    @State private var timerRunning = false
    @State private var timerTask: Task<Void, Never>? = nil

    private let phqItems = [
        "1. Poco interés o placer en hacer cosas",
        "2. Sentirse decaído/a, deprimido/a o sin esperanza",
        "3. Dificultad para conciliar o mantener el sueño",
        "4. Sentirse cansado/a o con poca energía",
        "5. Falta de apetito o comer en exceso",
        "6. Sentirse mal consigo mismo/a",
        "7. Dificultad para concentrarse",
        "8. Lentitud o inquietud motora observable",
        "9. Pensamientos de autolesión o muerte (alerta clínica)"
    ]

    private let gadItems = [
        "1. Sentirse nervioso/a, ansioso/a o con los nervios de punta",
        "2. No poder dejar de preocuparse",
        "3. Preocuparse demasiado por diferentes cosas",
        "4. Dificultad para relajarse",
        "5. Inquietud que dificulta quedarse quieto/a",
        "6. Irritabilidad o molestia fácil",
        "7. Miedo como si algo terrible pudiera pasar"
    ]

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 18) {
                    // Acceso directo a Directorio de Pacientes y las 7 Escalas Oficiales
                    VStack(spacing: 10) {
                        NavigationLink(destination: NexusPatientsView()) {
                            HStack {
                                Image(systemName: "folder.badge.person.crop").foregroundColor(.white)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Directorio de Pacientes y PDF").font(.subheadline.bold()).foregroundColor(.white)
                                    Text("Historias clínicas, citas, evolución longitudinal e informes PDF firmados").font(.caption).foregroundColor(.gray)
                                }
                                Spacer()
                                Image(systemName: "chevron.right").foregroundColor(.gray)
                            }
                            .padding(14)
                            .background(Color(white: 0.1))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.white, lineWidth: 1))
                            .cornerRadius(14)
                        }

                        NavigationLink(destination: NexusScalesView()) {
                            HStack {
                                Image(systemName: "checklist").foregroundColor(.white)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("7 Escalas Psicométricas Oficiales").font(.subheadline.bold()).foregroundColor(.white)
                                    Text("PHQ-9 · GAD-7 · C-SSRS · PCL-5 · ISI · AUDIT · ASRS-v1.1").font(.caption).foregroundColor(.gray)
                                }
                                Spacer()
                                Image(systemName: "chevron.right").foregroundColor(.gray)
                            }
                            .padding(14)
                            .background(Color(white: 0.1))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(white: 0.25), lineWidth: 1))
                            .cornerRadius(14)
                        }

                        NavigationLink(destination: InformedConsentPDFView()) {
                            HStack {
                                Image(systemName: "signature").foregroundColor(.white)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Consentimiento Informado en PDF").font(.subheadline.bold()).foregroundColor(.white)
                                    Text("Documento ético listo para firmar o enviar por WhatsApp").font(.caption).foregroundColor(.gray)
                                }
                                Spacer()
                                Image(systemName: "chevron.right").foregroundColor(.gray)
                            }
                            .padding(14)
                            .background(Color(white: 0.08))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(white: 0.2), lineWidth: 1))
                            .cornerRadius(14)
                        }

                        NavigationLink(destination: TherapeuticHomeworkView()) {
                            HStack {
                                Image(systemName: "paperplane").foregroundColor(.white)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Tareas Terapéuticas entre Sesiones").font(.subheadline.bold()).foregroundColor(.white)
                                    Text("Plantillas ABC, activación conductual, sueño y exposición").font(.caption).foregroundColor(.gray)
                                }
                                Spacer()
                                Image(systemName: "chevron.right").foregroundColor(.gray)
                            }
                            .padding(14)
                            .background(Color(white: 0.08))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(white: 0.2), lineWidth: 1))
                            .cornerRadius(14)
                        }

                        NavigationLink(destination: CrisisProtocolView()) {
                            HStack {
                                Image(systemName: "exclamationmark.shield").foregroundColor(.white)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Protocolo Rápido de Crisis").font(.subheadline.bold()).foregroundColor(.white)
                                    Text("Checklist clínico de 5 pasos ante riesgo agudo").font(.caption).foregroundColor(.gray)
                                }
                                Spacer()
                                Image(systemName: "chevron.right").foregroundColor(.gray)
                            }
                            .padding(14)
                            .background(Color(white: 0.08))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(white: 0.2), lineWidth: 1))
                            .cornerRadius(14)
                        }
                    }

                    // Suite Clínica Completa (Módulos DSM-5-TR / CIE-11)
                    VStack(alignment: .leading, spacing: 10) {
                        Text("SUITE CLÍNICA COMPLETA (DSM-5-TR / CIE-11)")
                            .font(.caption.bold())
                            .tracking(1)
                            .foregroundColor(.gray)

                        let proModules: [(String, String, String)] = [
                            ("SAFETY", "Plan de Seguridad (Stanley-Brown)", "shield.lefthalf.filled"),
                            ("EEM", "Examen del Estado Mental (EEM)", "brain.head.profile"),
                            ("BAREMOS", "Calculadora Psicométrica y Baremos", "function"),
                            ("DSM", "Verificador DSM-5-TR / CIE-11", "book.closed"),
                            ("GLOSARIO", "Glosario de Semiología Clínica", "text.book.closed"),
                            ("PLANIFICADOR", "Planificador Terapéutico", "calendar.badge.checkmark"),
                            ("DISTORSIONES", "Detector de Distorsiones Cognitivas", "waveform.path.ecg"),
                            ("MANIOBRAS", "Maniobras ante Resistencia", "bubble.left.and.exclamationmark.bubble.right"),
                            ("CASOS", "Simulador de Casos Clínicos", "person.text.rectangle"),
                            ("FLASHCARDS", "Flashcards de Diagnóstico Diferencial", "rectangle.on.rectangle.angled")
                        ]

                        ForEach(proModules, id: \.0) { mod in
                            NavigationLink(destination: NexusProExtraModulesView(moduleId: mod.0)) {
                                HStack(spacing: 12) {
                                    Image(systemName: mod.2).foregroundColor(.white).frame(width: 22)
                                    Text(mod.1).font(.subheadline).foregroundColor(.white)
                                    Spacer()
                                    Image(systemName: "chevron.right").font(.caption).foregroundColor(.gray)
                                }
                                .padding(.horizontal, 14)
                                .padding(.vertical, 12)
                                .background(Color(white: 0.08))
                                .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(white: 0.18), lineWidth: 1))
                                .cornerRadius(12)
                            }
                        }
                    }

                    // Temporizador de Sesión
                    VStack(spacing: 12) {
                        HStack {
                            Text("Temporizador de Sesión")
                                .font(.headline)
                                .foregroundColor(.white)
                                .lineLimit(1)
                                .minimumScaleFactor(0.85)
                            Spacer()
                            Picker("", selection: $timerMinutes) {
                                Text("45m").tag(45)
                                Text("50m").tag(50)
                                Text("60m").tag(60)
                            }
                            .pickerStyle(.segmented)
                            .frame(width: 150)
                            .onChange(of: timerMinutes) { newVal in
                                if !timerRunning { timerSecondsRemaining = newVal * 60 }
                            }
                        }
                        Text(String(format: "%02d:%02d", timerSecondsRemaining / 60, timerSecondsRemaining % 60))
                            .font(.system(size: 38, weight: .bold, design: .monospaced))
                            .foregroundColor(.white)
                        Button(action: toggleSessionTimer) {
                            Text(timerRunning ? "Pausar sesión" : "Iniciar sesión")
                                .font(.subheadline.bold())
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 11)
                                .background(timerRunning ? Color(white: 0.2) : Color.white)
                                .foregroundColor(timerRunning ? .white : .black)
                                .cornerRadius(12)
                        }
                    }
                    .padding(16)
                    .background(Color(white: 0.08))
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(white: 0.18), lineWidth: 1))
                    .cornerRadius(16)

                    // Escalas Psicométricas Oficiales (PHQ-9 / GAD-7)
                    VStack(alignment: .leading, spacing: 12) {
                        HStack {
                            Text("Escalas DSM-5-TR / CIE-11")
                                .font(.headline)
                                .foregroundColor(.white)
                                .lineLimit(1)
                                .minimumScaleFactor(0.85)
                            Spacer()
                            Picker("", selection: $activeScale) {
                                Text("PHQ-9").tag(0)
                                Text("GAD-7").tag(1)
                            }
                            .pickerStyle(.segmented)
                            .frame(width: 150)
                        }

                        let items = activeScale == 0 ? phqItems : gadItems
                        ForEach(0..<items.count, id: \.self) { idx in
                            VStack(alignment: .leading, spacing: 6) {
                                Text(items[idx]).font(.caption).foregroundColor(.white)
                                Picker("", selection: activeScale == 0 ? $phqScores[idx] : $gadScores[idx]) {
                                    Text("0").tag(0)
                                    Text("1").tag(1)
                                    Text("2").tag(2)
                                    Text("3").tag(3)
                                }
                                .pickerStyle(.segmented)
                            }
                        }

                        let total = activeScale == 0 ? phqScores.reduce(0, +) : gadScores.reduce(0, +)
                        let severity: String = {
                            if activeScale == 0 {
                                switch total {
                                case 0...4: return "Mínima (0–4)"
                                case 5...9: return "Leve (5–9)"
                                case 10...14: return "Moderada (10–14)"
                                case 15...19: return "Moderadamente grave (15–19)"
                                default: return "Grave (20–27)"
                                }
                            } else {
                                switch total {
                                case 0...4: return "Mínima (0–4)"
                                case 5...9: return "Leve (5–9)"
                                case 10...14: return "Moderada (10–14)"
                                default: return "Grave (15–21)"
                                }
                            }
                        }()

                        VStack(alignment: .leading, spacing: 4) {
                            Text("Puntaje total: \(total) · Severidad: \(severity)")
                                .font(.subheadline.bold())
                                .foregroundColor(.white)
                            if activeScale == 0 && phqScores[8] > 0 {
                                Text("Alerta ética: Reactivo 9 positivo. Evaluar riesgo inmediato y activar Plan de Seguridad (Stanley-Brown).")
                                    .font(.caption.bold())
                                    .foregroundColor(.red)
                            }
                            Text("Interpretación sujeta a criterio clínico profesional. No sustituye entrevista diagnóstica.")
                                .font(.caption2)
                                .foregroundColor(.gray)
                        }
                        .padding(12)
                        .background(Color(white: 0.13))
                        .cornerRadius(10)
                    }
                    .padding(16)
                    .background(Color(white: 0.08))
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(white: 0.18), lineWidth: 1))
                    .cornerRadius(16)

                    // Generador SOAP con IA
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Redactor de Nota SOAP (IA)").font(.headline).foregroundColor(.white)
                        TextField("Resumen breve de la sesión...", text: $soapBrief, axis: .vertical)
                            .lineLimit(3...6)
                            .padding(12)
                            .background(Color(white: 0.13))
                            .cornerRadius(10)
                            .foregroundColor(.white)
                        Button(action: generateSoap) {
                            Text(isGeneratingSoap ? "Redactando nota SOAP..." : "Generar borrador SOAP ético")
                                .font(.subheadline.bold())
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                                .background(soapBrief.isEmpty ? Color(white: 0.2) : Color.white)
                                .foregroundColor(soapBrief.isEmpty ? .gray : .black)
                                .cornerRadius(12)
                        }
                        .disabled(isGeneratingSoap || soapBrief.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)

                        if !soapResult.isEmpty {
                            Text(soapResult)
                                .font(.caption)
                                .foregroundColor(Color(white: 0.9))
                                .padding(12)
                                .background(Color(white: 0.12))
                                .cornerRadius(10)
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
            .navigationTitle(tr(api.appLanguage, "Suite Profesional", "Professional Suite", "Profi-Suite", "Suite Pro", "Suite Profissional", "Suite Professionale"))
            .onDisappear { timerTask?.cancel() }
        }
    }

    private func toggleSessionTimer() {
        if timerRunning {
            timerTask?.cancel()
            timerRunning = false
            return
        }
        timerRunning = true
        timerTask = Task {
            while !Task.isCancelled && timerSecondsRemaining > 0 {
                try? await Task.sleep(nanoseconds: 1_000_000_000)
                await MainActor.run {
                    if timerSecondsRemaining > 0 { timerSecondsRemaining -= 1 }
                }
            }
            await MainActor.run { timerRunning = false }
        }
    }

    private func generateSoap() {
        isGeneratingSoap = true
        let prompt = "Redacta una nota clínica SOAP profesional y ética (S, O, A, P con terminología DSM-5-TR / CIE-11) a partir de este resumen: \(soapBrief)"
        Task {
            let reply = await api.sendChatMessage(prompt, isProfessional: true)
            await MainActor.run {
                soapResult = reply
                isGeneratingSoap = false
            }
        }
    }
}
