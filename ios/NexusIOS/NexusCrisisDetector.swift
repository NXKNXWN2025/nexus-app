import Foundation
import SwiftUI
import UIKit

/// Línea oficial de ayuda emocional/crisis por país.
struct CrisisHotlineInfo: Identifiable, Equatable {
    let id: String
    let countryName: String
    let number: String
    let label: String
}

/// Detector multilingüe local de señales de crisis aguda y catálogo de líneas de emergencia.
enum NexusCrisisDetector {
    static let hotlines: [CrisisHotlineInfo] = [
        CrisisHotlineInfo(id: "VE", countryName: "Venezuela", number: "02124163116", label: "Línea Psicológica (0212-416-3116)"),
        CrisisHotlineInfo(id: "CO", countryName: "Colombia", number: "106", label: "Línea 106 · Salud Mental"),
        CrisisHotlineInfo(id: "MX", countryName: "México", number: "8009112000", label: "Línea de la Vida (800-911-2000)"),
        CrisisHotlineInfo(id: "ES", countryName: "España", number: "024", label: "Línea 024 · Atención Suicida"),
        CrisisHotlineInfo(id: "US", countryName: "Estados Unidos", number: "988", label: "988 Suicide & Crisis Lifeline"),
        CrisisHotlineInfo(id: "AR", countryName: "Argentina", number: "135", label: "Línea 135 (CABA/GBA) / 0800-345-1435"),
        CrisisHotlineInfo(id: "CL", countryName: "Chile", number: "*4141", label: "Línea *4141 · Prevención del Suicidio"),
        CrisisHotlineInfo(id: "PE", countryName: "Perú", number: "113", label: "Línea 113 opción 5 · Salud Mental"),
        CrisisHotlineInfo(id: "BR", countryName: "Brasil", number: "188", label: "CVV · Ligue 188"),
        CrisisHotlineInfo(id: "DE", countryName: "Deutschland", number: "08001110111", label: "TelefonSeelsorge (0800-111-0-111)"),
        CrisisHotlineInfo(id: "FR", countryName: "France", number: "3114", label: "Numéro national 3114"),
        CrisisHotlineInfo(id: "IT", countryName: "Italia", number: "0223272327", label: "Telefono Amico (02-2327-2327)"),
        CrisisHotlineInfo(id: "INTL", countryName: "Internacional", number: "911", label: "Emergencias locales (112 / 911)")
    ]

    static func defaultRegionId() -> String {
        let code: String
        if #available(iOS 16.0, *) {
            code = (Locale.current.region?.identifier ?? "INTL").uppercased()
        } else {
            code = (Locale.current.regionCode ?? "INTL").uppercased()
        }
        return hotlines.contains(where: { $0.id == code }) ? code : "INTL"
    }

    static func hotline(for regionId: String) -> CrisisHotlineInfo {
        hotlines.first(where: { $0.id == regionId }) ?? hotlines.last!
    }

    private static let patterns: [String] = [
        // ES
        "suicid", "matarme", "quitarme la vida", "no quiero vivir", "me quiero morir",
        "quiero morir", "autolesion", "cortarme", "hacerme dano", "sin ganas de vivir",
        "acabar con todo", "terminar con mi vida", "no vale la pena vivir",
        // EN
        "kill myself", "end my life", "want to die", "wanna die", "self harm", "self-harm",
        "hurt myself", "no reason to live", "better off dead", "cut myself",
        // DE
        "selbstmord", "suizid", "mich umbringen", "will nicht mehr leben", "selbstverletz",
        // FR
        "me suicider", "mettre fin a mes jours", "je veux mourir", "plus envie de vivre",
        // PT
        "me matar", "tirar minha vida", "nao quero mais viver", "quero morrer", "automutila",
        // IT
        "togliermi la vita", "voglio morire", "non voglio piu vivere", "autolesionism"
    ]

    static func containsCrisisSignal(_ text: String) -> Bool {
        let normalized = text
            .folding(options: [.diacriticInsensitive, .caseInsensitive], locale: Locale(identifier: "en_US_POSIX"))
            .trimmingCharacters(in: .whitespacesAndNewlines)
        guard normalized.count >= 6 else { return false }
        return patterns.contains(where: { normalized.contains($0) })
    }

    static func firstTrustedContact() -> (name: String, phone: String)? {
        guard let data = UserDefaults.standard.data(forKey: "nexus_support_contacts"),
              let list = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]] else {
            return nil
        }
        for item in list {
            let phone = ((item["phone"] as? String) ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
            if !phone.isEmpty {
                let name = ((item["name"] as? String) ?? "Contacto cercano").trimmingCharacters(in: .whitespacesAndNewlines)
                return (name.isEmpty ? "Contacto cercano" : name, phone)
            }
        }
        return nil
    }
}

/// Banner de apoyo en crisis de alto contraste (blanco y negro puro) con llamada en 1 toque.
struct NexusCrisisBannerView: View {
    @EnvironmentObject var api: NexusAPIClient
    @State private var selectedRegionId: String = NexusCrisisDetector.defaultRegionId()
    var onDismiss: () -> Void

    private var hotline: CrisisHotlineInfo {
        NexusCrisisDetector.hotline(for: selectedRegionId)
    }

    private var trustedContact: (name: String, phone: String)? {
        NexusCrisisDetector.firstTrustedContact()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .top, spacing: 10) {
                Image(systemName: "heart.text.square.fill")
                    .font(.system(size: 18, weight: .bold))
                    .foregroundColor(.black)
                VStack(alignment: .leading, spacing: 3) {
                    Text(tr(
                        api.appLanguage,
                        "No tienes que pasar por esto a solas",
                        "You don't have to go through this alone",
                        "Du musst da nicht allein durch",
                        "Vous n'avez pas à traverser cela seul",
                        "Você não precisa passar por isso sozinho",
                        "Non devi affrontarlo da solo"
                    ))
                    .font(.subheadline.bold())
                    .foregroundColor(.black)
                    Text(tr(
                        api.appLanguage,
                        "Hay ayuda humana real disponible ahora mismo.",
                        "Real human support is available right now.",
                        "Echte menschliche Hilfe ist jetzt erreichbar.",
                        "Une aide humaine réelle est disponible maintenant.",
                        "Ajuda humana real está disponível agora.",
                        "Un aiuto umano reale è disponibile ora."
                    ))
                    .font(.caption)
                    .foregroundColor(Color(white: 0.25))
                }
                Spacer()
                Button(action: onDismiss) {
                    Image(systemName: "xmark")
                        .font(.caption.bold())
                        .foregroundColor(.black)
                        .padding(6)
                        .background(Color.black.opacity(0.08))
                        .clipShape(Circle())
                }
            }

            HStack(spacing: 8) {
                Menu {
                    ForEach(NexusCrisisDetector.hotlines) { item in
                        Button(action: { selectedRegionId = item.id }) {
                            Text("\(item.countryName) · \(item.number)")
                        }
                    }
                } label: {
                    HStack(spacing: 4) {
                        Text(hotline.countryName)
                            .font(.caption.bold())
                        Image(systemName: "chevron.down")
                            .font(.system(size: 9, weight: .bold))
                    }
                    .foregroundColor(.black)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 8)
                    .background(Color.black.opacity(0.08))
                    .cornerRadius(8)
                }

                Button(action: { dialNumber(hotline.number) }) {
                    HStack(spacing: 6) {
                        Image(systemName: "phone.fill")
                            .font(.caption.bold())
                        Text(tr(api.appLanguage, "Llamar \(hotline.number)", "Call \(hotline.number)", "\(hotline.number) anrufen", "Appeler \(hotline.number)", "Ligar \(hotline.number)", "Chiama \(hotline.number)"))
                            .font(.caption.bold())
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 8)
                    .background(Color.black)
                    .foregroundColor(.white)
                    .cornerRadius(8)
                }
            }

            Text(hotline.label)
                .font(.caption2)
                .foregroundColor(Color(white: 0.3))

            if let contact = trustedContact {
                HStack(spacing: 8) {
                    Button(action: { dialNumber(contact.phone) }) {
                        Label(
                            tr(api.appLanguage, "Llamar a \(contact.name)", "Call \(contact.name)", "\(contact.name) anrufen", "Appeler \(contact.name)", "Ligar para \(contact.name)", "Chiama \(contact.name)"),
                            systemImage: "person.fill.checkmark"
                        )
                        .font(.caption2.bold())
                        .lineLimit(1)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 7)
                        .background(Color.black.opacity(0.1))
                        .foregroundColor(.black)
                        .cornerRadius(8)
                    }
                    Button(action: { openWhatsApp(contact.phone) }) {
                        Label("WhatsApp", systemImage: "message.fill")
                            .font(.caption2.bold())
                            .padding(.horizontal, 10)
                            .padding(.vertical, 7)
                            .background(Color.black.opacity(0.1))
                            .foregroundColor(.black)
                            .cornerRadius(8)
                    }
                }
            }
        }
        .padding(14)
        .background(Color.white)
        .cornerRadius(14)
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.black, lineWidth: 1.5))
        .shadow(color: .black.opacity(0.45), radius: 10, x: 0, y: 4)
    }

    private func dialNumber(_ raw: String) {
        let cleaned = raw.filter { $0.isNumber || $0 == "+" || $0 == "*" }
        if let url = URL(string: "tel://\(cleaned)") {
            UIApplication.shared.open(url)
        }
    }

    private func openWhatsApp(_ raw: String) {
        let digits = raw.filter { $0.isNumber }
        if let url = URL(string: "https://wa.me/\(digits)") {
            UIApplication.shared.open(url)
        }
    }
}
