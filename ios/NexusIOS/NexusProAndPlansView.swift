import SwiftUI
import UIKit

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
    @State private var generatedReceipts: [String: URL] = [:]
    @State private var generatingReceiptId: String? = nil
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
                                Text(tr(api.appLanguage, "Plan Profesional activo", "Professional Plan Active", "Professioneller Tarif aktiv", "Forfait Professionnel actif", "Plano Profissional ativo", "Piano Professionale attivo")).font(.subheadline.bold()).foregroundColor(.white)
                                Text("\(max(1, api.remainingDays)) \(tr(api.appLanguage, "días restantes · 100 consultas / 24 h", "days remaining · 100 queries / 24 h", "Tage verbleibend · 100 Anfragen / 24 h", "jours restants · 100 requêtes / 24 h", "dias restantes · 100 consultas / 24 h", "giorni rimanenti · 100 richieste / 24 h"))")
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
                        price: tr(api.appLanguage, "$15 / mes · $170 / año", "$15 / mo · $170 / yr", "15 $ / Monat · 170 $ / Jahr", "15 $ / mois · 170 $ / an", "$15 / mês · $170 / ano", "15 $ / mese · 170 $ / anno"),
                        isActive: api.isPremium,
                        features: [
                            tr(api.appLanguage, "Todo el Espacio Profesional (17 módulos: DSM-5-TR / CIE-11, Consentimiento Informado PDF, Tareas Terapéuticas y Protocolo de Crisis)", "Full Professional Space (17 modules: DSM-5-TR / ICD-11, Informed Consent PDF, Therapeutic Homework & Crisis Protocol)", "Voller professioneller Bereich (17 Module: DSM-5-TR / ICD-11, Einwilligungs-PDF, Therapieaufgaben & Krisenprotokoll)", "Tout l'Espace Professionnel (17 modules : DSM-5-TR / CIM-11, Consentement PDF, Tâches thérapeutiques et Protocole de crise)", "Todo o Espaço Profissional (17 módulos: DSM-5-TR / CID-11, Consentimento PDF, Tarefas Terapêuticas e Protocolo de Crise)", "Tutto lo Spazio Professionale (17 moduli: DSM-5-TR / ICD-11, Consenso PDF, Compiti Terapeutici e Protocollo di Crisi)"),
                            tr(api.appLanguage, "100 consultas cada 24 horas en el chat multimodal y hasta 100 archivos adjuntos al mes (fotos, PDF y audio)", "100 queries every 24 hours in multimodal chat & up to 100 attachments/month (photos, PDF & audio)", "100 Anfragen alle 24 Stunden & bis zu 100 Anhänge/Monat (Fotos, PDF & Audio)", "100 requêtes toutes les 24 heures et jusqu'à 100 pièces jointes/mois (photos, PDF et audio)", "100 consultas a cada 24 horas e até 100 anexos/mês (fotos, PDF e áudio)", "100 richieste ogni 24 ore e fino a 100 allegati/mese (foto, PDF e audio)"),
                            tr(api.appLanguage, "7 escalas psicométricas oficiales (PHQ-9, GAD-7, C-SSRS, PCL-5, ISI, AUDIT, ASRS)", "7 official psychometric scales (PHQ-9, GAD-7, C-SSRS, PCL-5, ISI, AUDIT, ASRS)", "7 offizielle psychometrische Skalen (PHQ-9, GAD-7, C-SSRS, PCL-5, ISI, AUDIT, ASRS)", "7 échelles psychométriques officielles (PHQ-9, GAD-7, C-SSRS, PCL-5, ISI, AUDIT, ASRS)", "7 escalas psicométricas oficiais (PHQ-9, GAD-7, C-SSRS, PCL-5, ISI, AUDIT, ASRS)", "7 scale psicometriche ufficiali (PHQ-9, GAD-7, C-SSRS, PCL-5, ISI, AUDIT, ASRS)"),
                            tr(api.appLanguage, "Expedientes de pacientes, gráfico longitudinal con alerta de recaída, red familiar y asistencia/honorarios", "Patient records, longitudinal chart with relapse alert, family network & attendance/fees tracker", "Patientenakten, Verlaufsdiagramm mit Rückfallwarnung, Familiennetzwerk & Anwesenheit/Honorare", "Dossiers patients, suivi longitudinal, réseau familial, présences et honoraires", "Prontuários, gráfico longitudinal, rede familiar, presença e honorários", "Cartelle pazienti, grafico longitudinale, rete familiare, presenze e onorari"),
                            tr(api.appLanguage, "Notas SOAP, síntesis clínica ética y hasta 30 informes PDF firmados al mes", "SOAP notes, ethical clinical synthesis & up to 30 signed PDF reports/month", "SOAP-Notizen, ethische klinische Synthese & bis zu 30 signierte PDF-Berichte/Monat", "Notes SOAP, synthèse clinique éthique et jusqu'à 30 rapports PDF signés/mois", "Notas SOAP, síntese clínica ética e até 30 relatórios PDF assinados/mês", "Note SOAP, sintesi clinica etica e fino a 30 report PDF firmati/mese")
                        ]
                    )

                    if !api.isPremium {
                        Button(action: { showPaymentSheet = true }) {
                            Text(tr(api.appLanguage, "Activar Plan Profesional ($15 / mes · $170 / año)", "Activate Professional Plan ($15 / mo · $170 / yr)"))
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
                                    let normStatus = (item.status ?? "").uppercased()
                                    if normStatus == "APPROVED" || normStatus == "SUCCESS" {
                                        if let pdfURL = generatedReceipts[item.id] {
                                            ShareLink(item: pdfURL) {
                                                Label(
                                                    tr(api.appLanguage, "Compartir recibo PDF", "Share PDF receipt", "PDF-Beleg teilen", "Partager reçu PDF", "Compartilhar recibo PDF", "Condividi ricevuta PDF"),
                                                    systemImage: "square.and.arrow.up"
                                                )
                                                .font(.caption2.bold())
                                                .padding(.horizontal, 10)
                                                .padding(.vertical, 5)
                                                .background(Color.white)
                                                .foregroundColor(.black)
                                                .cornerRadius(6)
                                            }
                                            .padding(.top, 4)
                                        } else {
                                            Button(action: {
                                                guard generatingReceiptId == nil else { return }
                                                generatingReceiptId = item.id
                                                let emailCopy = api.currentUserEmail
                                                Task.detached(priority: .userInitiated) {
                                                    let url = generateNexusPaymentReceiptPDF(item: item, userEmail: emailCopy)
                                                    await MainActor.run {
                                                        if let u = url { generatedReceipts[item.id] = u }
                                                        generatingReceiptId = nil
                                                    }
                                                }
                                            }) {
                                                Label(
                                                    generatingReceiptId == item.id
                                                        ? tr(api.appLanguage, "Generando...", "Generating...", "Erstelle...", "Génération...", "Gerando...", "Creazione...")
                                                        : tr(api.appLanguage, "Generar recibo PDF", "Generate PDF receipt", "PDF-Beleg erstellen", "Générer reçu PDF", "Gerar recibo PDF", "Genera ricevuta PDF"),
                                                    systemImage: "doc.richtext"
                                                )
                                                .font(.caption2.bold())
                                                .padding(.horizontal, 10)
                                                .padding(.vertical, 5)
                                                .background(Color(white: 0.2))
                                                .foregroundColor(.white)
                                                .cornerRadius(6)
                                            }
                                            .buttonStyle(.plain)
                                            .padding(.top, 4)
                                        }
                                    }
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
                        Text(tr(api.appLanguage, "Introduce tu cupón promocional para activar el Plan Profesional.", "Enter your promo code to activate the Professional Plan.", "Gib deinen Promo-Code ein, um den Profi-Tarif zu aktivieren.", "Entrez votre code promo pour activer le Forfait Professionnel.", "Digite seu cupom promocional para ativar o Plano Profissional.", "Inserisci il codice promo per attivare il Piano Professionale."))
                            .font(.subheadline)
                            .foregroundColor(.gray)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        TextField(tr(api.appLanguage, "Código (ej. nexus2727)", "Code (e.g. nexus2727)", "Code (z.B. nexus2727)", "Code (ex. nexus2727)", "Código (ex. nexus2727)", "Codice (es. nexus2727)"), text: $promoInput)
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
                            Text(isRedeeming ? tr(api.appLanguage, "Verificando cupón...", "Checking code...", "Code wird geprüft...", "Vérification...", "Verificando cupom...", "Verifica codice...") : tr(api.appLanguage, "Canjear cupón", "Redeem code", "Code einlösen", "Utiliser le code", "Resgatar cupom", "Riscatta codice"))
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
                    .navigationTitle(tr(api.appLanguage, "Canjear cupón", "Redeem code", "Code einlösen", "Utiliser le code", "Resgatar cupom", "Riscatta codice"))
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button(tr(api.appLanguage, "Cerrar", "Close", "Schließen", "Fermer", "Fechar", "Chiudi")) { showRedeemSheet = false }
                        }
                    }
                }
            }
        }
    }
}

struct IOSPlanCard: View {
    @EnvironmentObject var api: NexusAPIClient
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
                    Text(tr(api.appLanguage, "PLAN ACTUAL", "CURRENT PLAN", "AKTUELLER TARIF", "FORFAIT ACTUEL", "PLANO ATUAL", "PIANO ATTUALE"))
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
    @State private var isPollingApproval = false
    @State private var pollingTask: Task<Void, Never>? = nil

    private var bsAmount: Double {
        let rate = euroRate ?? 0
        return rate > 0 ? (20.0 * rate) : 0
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    Picker(tr(api.appLanguage, "Método de pago", "Payment method", "Zahlungsmethode", "Moyen de paiement", "Método de pagamento", "Metodo di pagamento"), selection: $method) {
                        Text("Binance Pay").tag(0)
                        Text(tr(api.appLanguage, "Pago Móvil", "Pago Móvil", "Pago Móvil", "Pago Móvil", "Pago Móvil", "Pago Móvil")).tag(1)
                    }
                    .pickerStyle(.segmented)

                    if method == 0 {
                        VStack(spacing: 14) {
                            Text("Binance Pay · 15.00 USDT / mes · 170.00 USDT / año")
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
                                copyRow(label: tr(api.appLanguage, "ID de usuario", "User ID", "Benutzer-ID", "ID utilisateur", "ID do usuário", "ID utente"), value: "1141200812")
                                copyRow(label: tr(api.appLanguage, "Usuario", "Username", "Benutzername", "Utilisateur", "Usuário", "Utente"), value: "Nxknxwn")
                                copyRow(label: tr(api.appLanguage, "Monto exacto", "Exact amount", "Exakter Betrag", "Montant exact", "Valor exato", "Importo esatto"), value: "15.00 USDT (170.00 anual)")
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
                                copyRow(label: tr(api.appLanguage, "Banco", "Bank", "Bank", "Banque", "Banco", "Banca"), value: "Bancaribe (0114)")
                                copyRow(label: tr(api.appLanguage, "Teléfono", "Phone", "Telefon", "Téléphone", "Telefone", "Telefono"), value: "04147905984")
                                copyRow(label: tr(api.appLanguage, "Cédula", "ID Number", "Ausweisnummer", "Pièce d'identité", "Documento", "Documento"), value: "32349107")
                                if bsAmount > 0 {
                                    copyRow(label: tr(api.appLanguage, "Monto exacto (20 € BCV)", "Exact amount (20 € BCV)", "Betrag (20 € BCV)", "Montant exact (20 € BCV)", "Valor exato (20 € BCV)", "Importo esatto (20 € BCV)"), value: String(format: "%.2f Bs", bsAmount))
                                } else {
                                    Text(tr(api.appLanguage, "Calculando tasa Euro BCV en vivo...", "Calculating live Euro BCV rate...", "Live-EUR-BCV-Kurs wird geladen...", "Calcul du taux Euro BCV...", "Calculando taxa Euro BCV...", "Calcolo tasso Euro BCV..."))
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

                    TextField(method == 0 ? tr(api.appLanguage, "Order ID / Referencia de Binance", "Binance Order ID / Reference", "Binance Bestell-ID / Referenz", "ID de commande Binance / Réf.", "Order ID / Referência Binance", "Order ID / Riferimento Binance") : tr(api.appLanguage, "Número de referencia de Pago Móvil", "Pago Móvil reference number", "Pago Móvil Referenznummer", "Numéro de référence Pago Móvil", "Número de referência Pago Móvil", "Numero riferimento Pago Móvil"), text: $reference)
                        .padding(12)
                        .background(Color(white: 0.14))
                        .cornerRadius(12)
                        .foregroundColor(.white)

                    if !statusMsg.isEmpty {
                        Text(statusMsg).font(.caption).foregroundColor(.white)
                    }

                    Button(action: submitPayment) {
                        Text(isSubmitting ? tr(api.appLanguage, "Verificando pago...", "Verifying payment...", "Zahlung wird geprüft...", "Vérification...", "Verificando pagamento...", "Verifica pagamento...") : tr(api.appLanguage, "Verificar y activar suscripción", "Verify & activate subscription", "Prüfen & Abo aktivieren", "Vérifier et activer", "Verificar e ativar", "Verifica e attiva"))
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
            .navigationTitle(tr(api.appLanguage, "Suscripción Profesional", "Professional Subscription", "Profi-Abo", "Abonnement Pro", "Assinatura Profissional", "Abbonamento Pro"))
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(tr(api.appLanguage, "Cerrar", "Close", "Schließen", "Fermer", "Fechar", "Chiudi")) { dismiss() }
                }
            }
            .task {
                euroRate = await api.fetchEuroRate()
            }
            .onDisappear {
                pollingTask?.cancel()
                pollingTask = nil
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
            Button(tr(api.appLanguage, "Copiar", "Copy", "Kopieren", "Copier", "Copiar", "Copia")) {
                UIPasteboard.general.string = value
                NexusHaptics.light()
                statusMsg = "\(tr(api.appLanguage, "Copiado", "Copied", "Kopiert", "Copié", "Copiado", "Copiato")): \(value)"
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
                if api.isPremium {
                    dismiss()
                } else if res.0 {
                    startAutoApprovalPolling()
                }
            }
        }
    }

    private func startAutoApprovalPolling() {
        pollingTask?.cancel()
        isPollingApproval = true
        pollingTask = Task {
            for attempt in 1...12 {
                if Task.isCancelled { break }
                try? await Task.sleep(nanoseconds: 10_000_000_000)
                if Task.isCancelled { break }
                await MainActor.run {
                    statusMsg = "Verificando confirmación automática (\(attempt)/12)..."
                }
                let (ok, _) = await api.syncSubscription()
                if ok && api.isPremium {
                    await MainActor.run {
                        isPollingApproval = false
                        statusMsg = "¡Pago confirmado! Plan Profesional activado."
                        NexusHaptics.success()
                        dismiss()
                    }
                    return
                }
            }
            await MainActor.run {
                isPollingApproval = false
            }
        }
    }
}

private func generateNexusPaymentReceiptPDF(item: PaymentHistoryItem, userEmail: String) -> URL? {
    let ref = (item.reference_id ?? item.id).filter { $0.isLetter || $0.isNumber || $0 == "-" || $0 == "_" }
    let fileURL = FileManager.default.temporaryDirectory.appendingPathComponent("recibo_nexus_\(ref.isEmpty ? "pago" : ref).pdf")
    let pageRect = CGRect(x: 0, y: 0, width: 595, height: 842)
    let renderer = UIGraphicsPDFRenderer(bounds: pageRect)
    do {
        try renderer.writePDF(to: fileURL) { ctx in
            ctx.beginPage()
            let titleAttrs: [NSAttributedString.Key: Any] = [
                .font: UIFont.systemFont(ofSize: 22, weight: .bold),
                .foregroundColor: UIColor.black
            ]
            let subAttrs: [NSAttributedString.Key: Any] = [
                .font: UIFont.systemFont(ofSize: 12, weight: .medium),
                .foregroundColor: UIColor.darkGray
            ]
            let bodyAttrs: [NSAttributedString.Key: Any] = [
                .font: UIFont.systemFont(ofSize: 13, weight: .regular),
                .foregroundColor: UIColor.black
            ]
            let labelAttrs: [NSAttributedString.Key: Any] = [
                .font: UIFont.systemFont(ofSize: 11, weight: .bold),
                .foregroundColor: UIColor.gray
            ]

            "NEXUS STUDIOS".draw(at: CGPoint(x: 48, y: 52), withAttributes: titleAttrs)
            "Recibo Oficial de Pago · Plan Profesional".draw(at: CGPoint(x: 48, y: 82), withAttributes: subAttrs)

            let cg = ctx.cgContext
            cg.setStrokeColor(UIColor.black.cgColor)
            cg.setLineWidth(1.5)
            cg.move(to: CGPoint(x: 48, y: 112))
            cg.addLine(to: CGPoint(x: 547, y: 112))
            cg.strokePath()

            let rows: [(String, String)] = [
                ("ESTADO", "APROBADO"),
                ("REFERENCIA", item.reference_id ?? item.id),
                ("MÉTODO DE PAGO", item.payment_method ?? "N/D"),
                ("MONTO", "\(item.amount ?? "0") \(item.currency ?? "")"),
                ("CLIENTE", userEmail.isEmpty ? "Usuario Nexus" : userEmail),
                ("FECHA DE EMISIÓN", ISO8601DateFormatter().string(from: Date()))
            ]
            var y: CGFloat = 148
            for (k, v) in rows {
                k.draw(at: CGPoint(x: 48, y: y), withAttributes: labelAttrs)
                v.draw(at: CGPoint(x: 220, y: y - 2), withAttributes: bodyAttrs)
                y += 34
            }

            cg.setStrokeColor(UIColor.lightGray.cgColor)
            cg.setLineWidth(0.75)
            cg.move(to: CGPoint(x: 48, y: y + 18))
            cg.addLine(to: CGPoint(x: 547, y: y + 18))
            cg.strokePath()

            "Documento digital generado por Nexus Studios · com.nexus.studios".draw(
                at: CGPoint(x: 48, y: y + 34),
                withAttributes: subAttrs
            )
        }
        return fileURL
    } catch {
        return nil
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
                    // Suite Pro Power ($20/mes: Deep Research, NotebookLM, Office .docx/.pptx/.xlsx, Audio Estudio, Estadística)
                    VStack(spacing: 10) {
                        NavigationLink(destination: NexusDeepResearchView()) {
                            HStack {
                                Image(systemName: "globe.americas.fill").foregroundColor(.white)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Deep Research · Fuentes Reales").font(.subheadline.bold()).foregroundColor(.white)
                                    Text("Investigación profunda con evidencia actual y citas APA 7").font(.caption).foregroundColor(.gray)
                                }
                                Spacer()
                                Image(systemName: "chevron.right").foregroundColor(.gray)
                            }
                            .padding(14).background(Color(white: 0.12))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.white.opacity(0.5), lineWidth: 1))
                            .cornerRadius(14)
                        }

                        NavigationLink(destination: NexusNotebookProjectView()) {
                            HStack {
                                Image(systemName: "books.vertical.fill").foregroundColor(.white)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Proyectos Multi-Documento").font(.subheadline.bold()).foregroundColor(.white)
                                    Text("Cruza varios documentos y apuntes juntos (estilo NotebookLM)").font(.caption).foregroundColor(.gray)
                                }
                                Spacer()
                                Image(systemName: "chevron.right").foregroundColor(.gray)
                            }
                            .padding(14).background(Color(white: 0.10))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(white: 0.25), lineWidth: 1))
                            .cornerRadius(14)
                        }

                        NavigationLink(destination: NexusOfficeGeneratorView()) {
                            HStack {
                                Image(systemName: "doc.zipper").foregroundColor(.white)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Generador Word, Slides y Excel").font(.subheadline.bold()).foregroundColor(.white)
                                    Text("Crea archivos .docx, .pptx y .xlsx reales listos para entregar").font(.caption).foregroundColor(.gray)
                                }
                                Spacer()
                                Image(systemName: "chevron.right").foregroundColor(.gray)
                            }
                            .padding(14).background(Color(white: 0.10))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(white: 0.25), lineWidth: 1))
                            .cornerRadius(14)
                        }

                        NavigationLink(destination: NexusStudyAudioView()) {
                            HStack {
                                Image(systemName: "headphones").foregroundColor(.white)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Apuntes → Audio de Estudio").font(.subheadline.bold()).foregroundColor(.white)
                                    Text("Sintetiza un podcast de estudio narrado y descargable (.wav)").font(.caption).foregroundColor(.gray)
                                }
                                Spacer()
                                Image(systemName: "chevron.right").foregroundColor(.gray)
                            }
                            .padding(14).background(Color(white: 0.10))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(white: 0.25), lineWidth: 1))
                            .cornerRadius(14)
                        }

                        NavigationLink(destination: NexusStatsAnalyzerView()) {
                            HStack {
                                Image(systemName: "chart.bar.xaxis").foregroundColor(.white)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Analizador Estadístico Real (CSV)").font(.subheadline.bold()).foregroundColor(.white)
                                    Text("Calcula M, DE, Mediana, Pearson r y resultados APA 7").font(.caption).foregroundColor(.gray)
                                }
                                Spacer()
                                Image(systemName: "chevron.right").foregroundColor(.gray)
                            }
                            .padding(14).background(Color(white: 0.10))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(white: 0.25), lineWidth: 1))
                            .cornerRadius(14)
                        }
                    }

                    // Suite Flagship Profesional (Pro #1, #2, #3, #5)
                    VStack(spacing: 10) {
                        NavigationLink(destination: NexusLiveConsultaSoapView()) {
                            HStack {
                                Image(systemName: "mic.badge.plus").foregroundColor(.white)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Consulta en Vivo → SOAP + 5Ps").font(.subheadline.bold()).foregroundColor(.white)
                                    Text("Transcripción automática al hablar + nota clínica y plan PDF").font(.caption).foregroundColor(.gray)
                                }
                                Spacer()
                                Image(systemName: "chevron.right").foregroundColor(.gray)
                            }
                            .padding(14)
                            .background(Color(white: 0.11))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.white.opacity(0.45), lineWidth: 1))
                            .cornerRadius(14)
                        }

                        NavigationLink(destination: NexusUnifiedPatientCaseView()) {
                            HStack {
                                Image(systemName: "folder.fill").foregroundColor(.white)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Expedientes Unificados de Casos").font(.subheadline.bold()).foregroundColor(.white)
                                    Text("SOAP, escalas y evolución por paciente + Informe Completo PDF").font(.caption).foregroundColor(.gray)
                                }
                                Spacer()
                                Image(systemName: "chevron.right").foregroundColor(.gray)
                            }
                            .padding(14)
                            .background(Color(white: 0.10))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(white: 0.25), lineWidth: 1))
                            .cornerRadius(14)
                        }

                        NavigationLink(destination: NexusCaseExamBankView()) {
                            HStack {
                                Image(systemName: "checkmark.seal.fill").foregroundColor(.white)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Banco de Casos «Ponme a prueba»").font(.subheadline.bold()).foregroundColor(.white)
                                    Text("Niveles Estudiante/Clínico/Experto, rúbrica 1–10 e historial").font(.caption).foregroundColor(.gray)
                                }
                                Spacer()
                                Image(systemName: "chevron.right").foregroundColor(.gray)
                            }
                            .padding(14)
                            .background(Color(white: 0.10))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(white: 0.25), lineWidth: 1))
                            .cornerRadius(14)
                        }

                        NavigationLink(destination: NexusPatientSheetsGeneratorView()) {
                            HStack {
                                Image(systemName: "doc.text.fill").foregroundColor(.white)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Consentimiento y Hojas de Tareas").font(.subheadline.bold()).foregroundColor(.white)
                                    Text("5 plantillas clínicas listas para PDF o enviar por WhatsApp").font(.caption).foregroundColor(.gray)
                                }
                                Spacer()
                                Image(systemName: "chevron.right").foregroundColor(.gray)
                            }
                            .padding(14)
                            .background(Color(white: 0.10))
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(white: 0.25), lineWidth: 1))
                            .cornerRadius(14)
                        }

                        NavigationLink(destination: NexusPatientsView()) {
                            HStack {
                                Image(systemName: "folder.badge.person.crop").foregroundColor(.white)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(tr(api.appLanguage, "Directorio de Pacientes y PDF", "Patient Directory & PDF", "Patientenverzeichnis & PDF", "Dossiers patients & PDF", "Diretório de Pacientes e PDF", "Elenco Pazienti e PDF")).font(.subheadline.bold()).foregroundColor(.white)
                                    Text(tr(api.appLanguage, "Historias clínicas, citas, evolución longitudinal e informes PDF firmados", "Clinical records, appointments, longitudinal evolution & signed PDFs", "Klinische Akten, Termine, Verlauf & signierte PDFs", "Dossiers cliniques, rendez-vous, suivi & PDF signés", "Prontuários, consultas, evolução & PDFs assinados", "Cartelle cliniche, appuntamenti, evoluzione & PDF firmati")).font(.caption).foregroundColor(.gray)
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
                                    Text(tr(api.appLanguage, "7 Escalas Psicométricas Oficiales", "7 Official Psychometric Scales", "7 offizielle psychometrische Skalen", "7 échelles psychométriques officielles", "7 Escalas Psicométricas Oficiais", "7 Scale Psicometriche Ufficiali")).font(.subheadline.bold()).foregroundColor(.white)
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
                                    Text(tr(api.appLanguage, "Consentimiento Informado en PDF", "Informed Consent PDF", "Einwilligungserklärung (PDF)", "Consentement éclairé PDF", "Consentimento Informado em PDF", "Consenso Informato PDF")).font(.subheadline.bold()).foregroundColor(.white)
                                    Text(tr(api.appLanguage, "Documento ético listo para firmar o enviar por WhatsApp", "Ethical document ready to sign or share", "Ethisches Dokument bereit zum Unterzeichnen oder Teilen", "Document éthique prêt à signer ou partager", "Documento ético pronto para assinar ou compartilhar", "Documento etico pronto per firmare o condividere")).font(.caption).foregroundColor(.gray)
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
                                    Text(tr(api.appLanguage, "Tareas Terapéuticas entre Sesiones", "Between-Session Homework", "Therapieaufgaben zwischen Sitzungen", "Tâches thérapeutiques", "Tarefas Terapêuticas entre Sessões", "Compiti Terapeutici")).font(.subheadline.bold()).foregroundColor(.white)
                                    Text(tr(api.appLanguage, "Plantillas ABC, activación conductual, sueño y exposición", "ABC, behavioral activation, sleep & exposure templates", "ABC-, Verhaltens-, Schlaf- & Expositionsvorlagen", "Modèles ABC, activation, sommeil et exposition", "Modelos ABC, ativação, sono e exposição", "Modelli ABC, attivazione, sonno ed esposizione")).font(.caption).foregroundColor(.gray)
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
                                    Text(tr(api.appLanguage, "Protocolo Rápido de Crisis", "Rapid Crisis Protocol", "Schnelles Krisenprotokoll", "Protocole de crise rapide", "Protocolo Rápido de Crise", "Protocollo Rapido di Crisi")).font(.subheadline.bold()).foregroundColor(.white)
                                    Text(tr(api.appLanguage, "Checklist clínico de 5 pasos ante riesgo agudo", "5-step clinical checklist for acute risk", "5-Schritte-Checkliste bei akutem Risiko", "Liste clinique en 5 étapes pour risque aigu", "Checklist clínico de 5 passos para risco agudo", "Checklist clinica in 5 passi per rischio acuto")).font(.caption).foregroundColor(.gray)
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
                        Text(tr(api.appLanguage, "SUITE CLÍNICA COMPLETA (DSM-5-TR / CIE-11)", "FULL CLINICAL SUITE (DSM-5-TR / ICD-11)", "VOLLSTÄNDIGE KLINISCHE SUITE (DSM-5-TR / ICD-11)", "SUITE CLINIQUE COMPLÈTE (DSM-5-TR / CIM-11)", "SUÍTE CLÍNICA COMPLETA (DSM-5-TR / CID-11)", "SUITE CLINICA COMPLETA (DSM-5-TR / ICD-11)"))
                            .font(.caption.bold())
                            .tracking(1)
                            .foregroundColor(.gray)

                        let proModules: [(String, String, String)] = [
                            ("SAFETY", tr(api.appLanguage, "Plan de Seguridad (Stanley-Brown)", "Safety Plan (Stanley-Brown)", "Sicherheitsplan (Stanley-Brown)", "Plan de sécurité (Stanley-Brown)", "Plano de Segurança (Stanley-Brown)", "Piano di Sicurezza (Stanley-Brown)"), "shield.lefthalf.filled"),
                            ("EEM", tr(api.appLanguage, "Examen del Estado Mental (EEM)", "Mental Status Exam (MSE)", "Psychischer Befund (EEM)", "Examen de l'état mental (EEM)", "Exame do Estado Mental (EEM)", "Esame dello Stato Mentale (EEM)"), "brain.head.profile"),
                            ("BAREMOS", tr(api.appLanguage, "Calculadora Psicométrica y Baremos", "Psychometric & Norms Calculator", "Psychometrik- & Normrechner", "Calculatrice psychométrique", "Calculadora Psicométrica e Normas", "Calcolatrice Psicometrica"), "function"),
                            ("DSM", tr(api.appLanguage, "Verificador DSM-5-TR / CIE-11", "DSM-5-TR / ICD-11 Checker", "DSM-5-TR / ICD-11 Prüfer", "Vérificateur DSM-5-TR / CIM-11", "Verificador DSM-5-TR / CID-11", "Verificatore DSM-5-TR / ICD-11"), "book.closed"),
                            ("GLOSARIO", tr(api.appLanguage, "Glosario de Semiología Clínica", "Clinical Semiology Glossary", "Glossar der klinischen Semiologie", "Glossaire de sémiologie clinique", "Glossário de Semiologia Clínica", "Glossario di Semiologia Clinica"), "text.book.closed"),
                            ("PLANIFICADOR", tr(api.appLanguage, "Planificador Terapéutico", "Treatment Planner", "Therapieplaner", "Planificateur thérapeutique", "Planejador Terapêutico", "Pianificatore Terapeutico"), "calendar.badge.checkmark"),
                            ("DISTORSIONES", tr(api.appLanguage, "Detector de Distorsiones Cognitivas", "Cognitive Distortion Detector", "Detektor kognitiver Verzerrungen", "Détecteur de distorsions cognitives", "Detector de Distorções Cognitivas", "Rilevatore Distorsioni Cognitive"), "waveform.path.ecg"),
                            ("MANIOBRAS", tr(api.appLanguage, "Maniobras ante Resistencia", "Resistance Maneuvers", "Strategien bei Widerstand", "Manœuvres face à la résistance", "Manobras diante de Resistência", "Manovre di fronte alla Resistenza"), "bubble.left.and.exclamationmark.bubble.right"),
                            ("CASOS", tr(api.appLanguage, "Simulador de Casos Clínicos", "Clinical Case Simulator", "Klinischer Fallsimulator", "Simulateur de cas cliniques", "Simulador de Casos Clínicos", "Simulatore di Casi Clinici"), "person.text.rectangle"),
                            ("FLASHCARDS", tr(api.appLanguage, "Flashcards de Diagnóstico Diferencial", "Differential Diagnosis Flashcards", "Lernkarten Differenzialdiagnose", "Flashcards diagnostic différentiel", "Flashcards Diagnóstico Diferencial", "Flashcard Diagnosi Differenziale"), "rectangle.on.rectangle.angled")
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
                            Text(tr(api.appLanguage, "Temporizador de Sesión", "Session Timer", "Sitzungs-Timer", "Minuteur de séance", "Temporizador de Sessão", "Timer di Sessione"))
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
                            Text(timerRunning ? tr(api.appLanguage, "Pausar sesión", "Pause session", "Sitzung pausieren", "Mettre en pause", "Pausar sessão", "Metti in pausa") : tr(api.appLanguage, "Iniciar sesión", "Start session", "Sitzung starten", "Démarrer la séance", "Iniciar sessão", "Avvia sessione"))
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
                            Text(tr(api.appLanguage, "Escalas DSM-5-TR / CIE-11", "DSM-5-TR / ICD-11 Scales", "DSM-5-TR / ICD-11 Skalen", "Échelles DSM-5-TR / CIM-11", "Escalas DSM-5-TR / CID-11", "Scale DSM-5-TR / ICD-11"))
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
                            Text("\(tr(api.appLanguage, "Puntaje total", "Total score", "Gesamtpunktzahl", "Score total", "Pontuação total", "Punteggio totale")): \(total) · \(tr(api.appLanguage, "Severidad", "Severity", "Schweregrad", "Sévérité", "Gravidade", "Gravità")): \(severity)")
                                .font(.subheadline.bold())
                                .foregroundColor(.white)
                            if activeScale == 0 && phqScores[8] > 0 {
                                Text(tr(api.appLanguage, "Alerta ética: Reactivo 9 positivo. Evaluar riesgo inmediato y activar Plan de Seguridad (Stanley-Brown).", "Ethical alert: Item 9 positive. Assess immediate risk and activate Safety Plan (Stanley-Brown).", "Ethischer Hinweis: Item 9 positiv. Sofortiges Risiko prüfen und Sicherheitsplan aktivieren.", "Alerte éthique : item 9 positif. Évaluer le risque immédiat et activer le Plan de sécurité.", "Alerta ético: item 9 positivo. Avaliar risco imediato e ativar Plano de Segurança.", "Allerta etica: item 9 positivo. Valutare il rischio immediato e attivare il Piano di sicurezza."))
                                    .font(.caption.bold())
                                    .foregroundColor(.red)
                            }
                            Text(tr(api.appLanguage, "Interpretación sujeta a criterio clínico profesional. No sustituye entrevista diagnóstica.", "Interpretation subject to professional clinical judgment. Does not replace diagnostic interview.", "Interpretation unterliegt klinischer Beurteilung. Ersetzt kein diagnostisches Interview.", "Interprétation soumise au jugement clinique. Ne remplace pas l'entretien diagnostique.", "Interpretação sujeita a critério clínico profissional. Não substitui entrevista diagnóstica.", "Interpretazione soggetta a giudizio clinico. Non sostituisce il colloquio diagnostico."))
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
                        Text(tr(api.appLanguage, "Redactor de Nota SOAP (IA)", "SOAP Note Writer (AI)", "SOAP-Notiz-Assistent (KI)", "Rédacteur de note SOAP (IA)", "Redator de Nota SOAP (IA)", "Redattore Note SOAP (IA)")).font(.headline).foregroundColor(.white)
                        TextField(tr(api.appLanguage, "Resumen breve de la sesión...", "Brief session summary...", "Kurze Sitzungszusammenfassung...", "Bref résumé de la séance...", "Resumo breve da sessão...", "Breve riepilogo della sessione..."), text: $soapBrief, axis: .vertical)
                            .lineLimit(3...6)
                            .padding(12)
                            .background(Color(white: 0.13))
                            .cornerRadius(10)
                            .foregroundColor(.white)
                        Button(action: generateSoap) {
                            Text(isGeneratingSoap ? tr(api.appLanguage, "Redactando nota SOAP...", "Drafting SOAP note...", "SOAP-Notiz wird erstellt...", "Rédaction...", "Redigindo nota SOAP...", "Redazione nota SOAP...") : tr(api.appLanguage, "Generar borrador SOAP ético", "Generate ethical SOAP draft", "Ethischen SOAP-Entwurf erstellen", "Générer un brouillon SOAP éthique", "Gerar rascunho SOAP ético", "Genera bozza SOAP etica"))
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
