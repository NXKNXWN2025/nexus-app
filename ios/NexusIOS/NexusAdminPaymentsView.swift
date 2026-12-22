import SwiftUI

struct AdminPendingPayment: Identifiable, Codable {
    let id: String
    let user_id: String?
    let amount: String?
    let currency: String?
    let payment_method: String?
    let reference_id: String?
    let status: String?

    enum CodingKeys: String, CodingKey {
        case id, user_id, amount, currency, payment_method, method, reference_id, reference, status
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = (try? c.decode(String.self, forKey: .id)) ?? UUID().uuidString
        user_id = try? c.decode(String.self, forKey: .user_id)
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
        reference_id = (try? c.decode(String.self, forKey: .reference_id)) ?? (try? c.decode(String.self, forKey: .reference))
        status = try? c.decode(String.self, forKey: .status)
    }

    func encode(to encoder: Encoder) throws {
        var c = encoder.container(keyedBy: CodingKeys.self)
        try c.encode(id, forKey: .id)
        try c.encodeIfPresent(user_id, forKey: .user_id)
        try c.encodeIfPresent(amount, forKey: .amount)
        try c.encodeIfPresent(currency, forKey: .currency)
        try c.encodeIfPresent(payment_method, forKey: .payment_method)
        try c.encodeIfPresent(reference_id, forKey: .reference_id)
        try c.encodeIfPresent(status, forKey: .status)
    }
}

struct AdminPendingResponse: Codable {
    let success: Bool?
    let payments: [AdminPendingPayment]?
    let error: String?
}

struct NexusAdminPaymentsView: View {
    @EnvironmentObject var api: NexusAPIClient
    @Environment(\.dismiss) var dismiss
    let adminKey: String

    @State private var payments: [AdminPendingPayment] = []
    @State private var isLoading = true
    @State private var statusMsg = ""

    var body: some View {
        NavigationStack {
            VStack {
                if isLoading {
                    ProgressView(tr(api.appLanguage, "Cargando pagos pendientes...", "Loading pending payments...", "Offene Zahlungen laden...", "Chargement...", "Carregando pagamentos...", "Caricamento..."))
                        .tint(.white).padding(.top, 60)
                } else if payments.isEmpty {
                    VStack(spacing: 10) {
                        Image(systemName: "checkmark.circle").font(.largeTitle).foregroundColor(.gray)
                        Text(tr(api.appLanguage, "No hay pagos pendientes", "No pending payments", "Keine offenen Zahlungen", "Aucun paiement en attente", "Sem pagamentos pendentes", "Nessun pagamento in sospeso")).font(.headline).foregroundColor(.white)
                        Text(tr(api.appLanguage, "Todos los pagos de Pago Móvil y Binance Pay han sido procesados.", "All Pago Móvil and Binance Pay payments have been processed.", "Alle Zahlungen wurden verarbeitet.", "Tous les paiements ont été traités.", "Todos os pagamentos foram processados.", "Tutti i pagamenti sono stati elaborati.")).font(.caption).foregroundColor(.gray)
                    }
                    .padding(.top, 60)
                } else {
                    List(payments) { p in
                        VStack(alignment: .leading, spacing: 8) {
                            HStack {
                                Text(p.payment_method ?? tr(api.appLanguage, "PAGO", "PAYMENT", "ZAHLUNG", "PAIEMENT", "PAGAMENTO", "PAGAMENTO")).font(.caption.bold()).foregroundColor(.white)
                                Spacer()
                                Text("\(p.amount ?? "0") \(p.currency ?? "")").font(.subheadline.bold()).foregroundColor(.white)
                            }
                            Text("\(tr(api.appLanguage, "Usuario", "User", "Nutzer", "Utilisateur", "Usuário", "Utente")): \(p.user_id ?? "-")").font(.caption).foregroundColor(.gray)
                            Text("\(tr(api.appLanguage, "Referencia", "Reference", "Referenz", "Référence", "Referência", "Riferimento")): \(p.reference_id ?? "-")").font(.caption).foregroundColor(.gray)

                            HStack(spacing: 10) {
                                Button(tr(api.appLanguage, "Aprobar", "Approve", "Genehmigen", "Approuver", "Aprovar", "Approva")) { actionPayment(id: p.id, approve: true) }
                                    .font(.caption.bold())
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 8)
                                    .background(Color.white)
                                    .foregroundColor(.black)
                                    .cornerRadius(8)

                                Button(tr(api.appLanguage, "Rechazar", "Reject", "Ablehnen", "Refuser", "Rejeitar", "Rifiuta")) { actionPayment(id: p.id, approve: false) }
                                    .font(.caption.bold())
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 8)
                                    .background(Color(white: 0.18))
                                    .foregroundColor(.white)
                                    .cornerRadius(8)
                            }
                        }
                        .padding(.vertical, 6)
                        .listRowBackground(Color(white: 0.08))
                    }
                    .scrollContentBackground(.hidden)
                }

                if !statusMsg.isEmpty {
                    Text(statusMsg).font(.caption).foregroundColor(.gray).padding(.bottom, 8)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(Color.black)
            .navigationTitle(tr(api.appLanguage, "Panel Admin", "Admin Panel", "Admin-Bereich", "Panneau Admin", "Painel Admin", "Pannello Admin"))
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button(tr(api.appLanguage, "Cerrar", "Close", "Schließen", "Fermer", "Fechar", "Chiudi")) { dismiss() } }
                ToolbarItem(placement: .topBarTrailing) { Button(tr(api.appLanguage, "Actualizar", "Refresh", "Aktualisieren", "Actualiser", "Atualizar", "Aggiorna")) { loadPending() } }
            }
            .onAppear(perform: loadPending)
        }
    }

    private func loadPending() {
        isLoading = true
        Task {
            guard let url = URL(string: api.backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/admin/payments/pending") else { return }
            var req = URLRequest(url: url)
            req.setValue(adminKey, forHTTPHeaderField: "x-api-key")
            do {
                let (data, _) = try await URLSession.shared.data(for: req)
                let decoded = try JSONDecoder().decode(AdminPendingResponse.self, from: data)
                await MainActor.run {
                    payments = decoded.payments ?? []
                    if decoded.success != true { statusMsg = decoded.error ?? "Clave de administrador inválida" }
                    isLoading = false
                }
            } catch {
                await MainActor.run {
                    statusMsg = "Error conectando con el servidor."
                    isLoading = false
                }
            }
        }
    }

    private func actionPayment(id: String, approve: Bool) {
        Task {
            let suffix = approve ? "approve" : "reject"
            guard let url = URL(string: api.backendURL.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + "/api/admin/payments/\(id)/\(suffix)") else { return }
            var req = URLRequest(url: url)
            req.httpMethod = "POST"
            req.setValue(adminKey, forHTTPHeaderField: "x-api-key")
            req.setValue("application/json", forHTTPHeaderField: "Content-Type")
            _ = try? await URLSession.shared.data(for: req)
            await MainActor.run {
                statusMsg = approve ? "Pago aprobado y Plan Profesional activado." : "Pago rechazado."
                loadPending()
            }
        }
    }
}
