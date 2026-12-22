import SwiftUI
import UIKit

// MARK: - 1. Generador de Consentimiento Informado en PDF
struct InformedConsentPDFView: View {
    @EnvironmentObject var api: NexusAPIClient
    @State private var patientName = ""
    @State private var patientDoc = ""
    @State private var modality = "Presencial"
    @State private var feeText = "$30 USD por sesión (50 min)"
    @State private var cancelPolicy = "Aviso mínimo de 24 horas para reprogramar sin cargo."
    @State private var pdfURL: URL? = nil

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text(tr(api.appLanguage, "Consentimiento Informado Clínico", "Clinical Informed Consent", "Klinische Einwilligung", "Consentement Éclairé Clinique", "Consentimento Informado Clínico", "Consenso Informato Clinico"))
                    .font(.title3.bold())
                    .foregroundColor(.white)
                Text(tr(api.appLanguage, "Genera un documento formal en PDF listo para firmar o enviar por WhatsApp antes de iniciar el proceso terapéutico.", "Generate a formal PDF ready to sign or send via WhatsApp before starting therapy.", "Erstelle ein PDF zum Unterschreiben oder Versenden.", "Générez un PDF prêt à signer ou envoyer.", "Gere um PDF pronto para assinar ou enviar.", "Genera un PDF pronto da firmare o inviare."))
                    .font(.caption)
                    .foregroundColor(.gray)

                TextField(tr(api.appLanguage, "Nombre completo del paciente *", "Patient full name *", "Vollständiger Name *", "Nom complet du patient *", "Nome completo *", "Nome completo *"), text: $patientName)
                    .padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                TextField(tr(api.appLanguage, "Cédula / Documento de identidad", "ID / Document number", "Ausweisnummer", "Numéro d'identité", "Documento de identidade", "Documento d'identità"), text: $patientDoc)
                    .padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)

                Picker(tr(api.appLanguage, "Modalidad", "Modality", "Modus", "Modalité", "Modalidade", "Modalità"), selection: $modality) {
                    Text(tr(api.appLanguage, "Presencial", "In-person", "Präsenz", "Présentiel", "Presencial", "In presenza")).tag("Presencial")
                    Text(tr(api.appLanguage, "Online", "Online", "Online", "En ligne", "Online", "Online")).tag("Online / Telepsicología")
                    Text(tr(api.appLanguage, "Mixta", "Hybrid", "Hybrid", "Hybride", "Mista", "Mista")).tag("Mixta")
                }
                .pickerStyle(.segmented)

                TextField(tr(api.appLanguage, "Honorarios y duración de sesión", "Session fee & duration", "Honorar & Dauer", "Tarif et durée", "Honorários e duração", "Tariffa e durata"), text: $feeText)
                    .padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)
                TextField(tr(api.appLanguage, "Política de cancelación", "Cancellation policy", "Stornierungsbedingungen", "Politique d'annulation", "Política de cancelamento", "Politica di cancellazione"), text: $cancelPolicy)
                    .padding(12).background(Color(white: 0.12)).cornerRadius(10).foregroundColor(.white)

                Button(action: generateConsentPDF) {
                    Label(tr(api.appLanguage, "Generar Consentimiento PDF", "Generate Consent PDF", "Einwilligungs-PDF erstellen", "Générer le PDF", "Gerar PDF", "Genera PDF"), systemImage: "doc.badge.plus")
                        .font(.subheadline.bold())
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 13)
                        .background(patientName.trimmingCharacters(in: .whitespaces).isEmpty ? Color(white: 0.22) : Color.white)
                        .foregroundColor(patientName.trimmingCharacters(in: .whitespaces).isEmpty ? .gray : .black)
                        .cornerRadius(12)
                }
                .disabled(patientName.trimmingCharacters(in: .whitespaces).isEmpty)

                if let url = pdfURL {
                    ShareLink(item: url) {
                        Label(tr(api.appLanguage, "Enviar / Imprimir PDF", "Share / Print PDF", "PDF teilen / drucken", "Partager / Imprimer", "Enviar / Imprimir", "Condividi / Stampa"), systemImage: "square.and.arrow.up")
                            .font(.subheadline.bold())
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 13)
                            .background(Color(white: 0.16))
                            .foregroundColor(.white)
                            .cornerRadius(12)
                    }
                }
            }
            .padding()
        }
        .background(Color.black)
        .navigationTitle(tr(api.appLanguage, "Consentimiento PDF", "Consent PDF", "Einwilligung PDF", "Consentement PDF", "Consentimento PDF", "Consenso PDF"))
    }

    private func generateConsentPDF() {
        let pageRect = CGRect(x: 0, y: 0, width: 595, height: 842)
        let renderer = UIGraphicsPDFRenderer(bounds: pageRect)
        let proName = api.currentUserName.isEmpty ? "Psicólogo/a tratante" : api.currentUserName
        let proLic = api.currentUserLicense.isEmpty ? "N/D" : api.currentUserLicense
        let dateStr = Date().formatted(date: .long, time: .omitted)

        let data = renderer.pdfData { ctx in
            ctx.beginPage()
            let titleAttr: [NSAttributedString.Key: Any] = [.font: UIFont.boldSystemFont(ofSize: 16), .foregroundColor: UIColor.black]
            let secAttr: [NSAttributedString.Key: Any] = [.font: UIFont.boldSystemFont(ofSize: 11), .foregroundColor: UIColor.black]
            let bodyAttr: [NSAttributedString.Key: Any] = [.font: UIFont.systemFont(ofSize: 10.5), .foregroundColor: UIColor.darkGray]

            var y: CGFloat = 46
            "CONSENTIMIENTO INFORMADO PARA ATENCIÓN PSICOLÓGICA".draw(at: CGPoint(x: 42, y: y), withAttributes: titleAttr)
            y += 24
            "Fecha: \(dateStr)   |   Modalidad: \(modality)".draw(at: CGPoint(x: 42, y: y), withAttributes: bodyAttr)
            y += 28

            let intro = "Yo, \(patientName) (Documento: \(patientDoc.isEmpty ? "____________" : patientDoc)), autorizo voluntariamente el inicio del proceso de evaluación y/o acompañamiento psicológico con el/la profesional \(proName) (Registro/Cédula: \(proLic))."
            intro.draw(in: CGRect(x: 42, y: y, width: 510, height: 60), withAttributes: bodyAttr)
            y += 66

            "1. CONFIDENCIALIDAD Y LÍMITES LEGALES".draw(at: CGPoint(x: 42, y: y), withAttributes: secAttr)
            y += 16
            "Toda información compartida en consulta está protegida por secreto profesional. Este secreto solo podrá levantarse conforme a la ley y la ética clínica ante riesgo inminente para la vida propia o de terceros, situaciones de vulneración de derechos de menores o mandato judicial expreso.".draw(in: CGRect(x: 42, y: y, width: 510, height: 65), withAttributes: bodyAttr)
            y += 72

            "2. NATURALEZA DEL PROCESO Y DERECHOS".draw(at: CGPoint(x: 42, y: y), withAttributes: secAttr)
            y += 16
            "Comprendo los objetivos generales de la evaluación e intervención psicológica, así como mi derecho a formular preguntas, conocer mi evolución o finalizar el proceso en cualquier momento.".draw(in: CGRect(x: 42, y: y, width: 510, height: 55), withAttributes: bodyAttr)
            y += 62

            "3. HONORARIOS Y POLÍTICA DE CITAS".draw(at: CGPoint(x: 42, y: y), withAttributes: secAttr)
            y += 16
            "Tarifa acordada: \(feeText).\nCancelaciones y reprogramaciones: \(cancelPolicy)".draw(in: CGRect(x: 42, y: y, width: 510, height: 55), withAttributes: bodyAttr)
            y += 95

            "_____________________________\nFirma del Paciente\n\(patientName)".draw(at: CGPoint(x: 42, y: y), withAttributes: secAttr)
            "_____________________________\nFirma del Profesional\n\(proName) · ID: \(proLic)".draw(at: CGPoint(x: 315, y: y), withAttributes: secAttr)
        }

        let cleaned = patientName.unicodeScalars.map { CharacterSet.alphanumerics.contains($0) ? Character($0) : "_" }
        let safe = String(cleaned).prefix(20)
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("Consentimiento_\(safe.isEmpty ? "Paciente" : String(safe)).pdf")
        try? data.write(to: url)
        pdfURL = url
        NexusHaptics.success()
    }
}

// MARK: - 2. Recetario de Tareas Terapéuticas entre Sesiones
struct TherapeuticHomeworkView: View {
    @EnvironmentObject var api: NexusAPIClient
    @State private var selectedTemplate = 0
    @State private var customNote = ""

    private let templates: [(title: String, body: String)] = [
        (
            "Registro de Pensamientos (ABC)",
            "Tarea terapéutica — Registro ABC:\n1. Situación (A): ¿Qué ocurrió y dónde estabas?\n2. Pensamiento automático (B): ¿Qué pasó por tu mente en ese instante?\n3. Emoción y conducta (C): ¿Qué sentiste (0-10) y qué hiciste?\n4. Pensamiento alternativo: ¿Qué otra explicación más realista existe?"
        ),
        (
            "Activación Conductual Diaria",
            "Tarea terapéutica — Activación Conductual:\nElige 1 actividad pequeña de disfrute o logro por día (caminar 15 min, ordenar un espacio, llamar a alguien cercano).\nRegistra tu nivel de energía antes (0-10) y después (0-10)."
        ),
        (
            "Protocolo de Higiene del Sueño",
            "Tarea terapéutica — Higiene del Sueño:\n• Mantén una hora fija para levantarte.\n• Evita pantallas y cafeína 90 min antes de dormir.\n• Si no concilias el sueño en 20 min, sal de la cama, haz una actividad tranquila con luz tenue y regresa cuando sientas sueño."
        ),
        (
            "Exposición Gradual (Jerarquía)",
            "Tarea terapéutica — Exposición Gradual:\nPracticar el paso acordado en consulta sin conductas de evitación.\nAnota tu nivel de ansiedad (SUDS 0-10) al inicio, a los 10 minutos y al finalizar."
        )
    ]

    private var shareText: String {
        let base = templates[selectedTemplate].body
        let extra = customNote.trimmingCharacters(in: .whitespacesAndNewlines)
        return extra.isEmpty ? base : "\(base)\n\nIndicación personalizada:\n\(extra)"
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text(tr(api.appLanguage, "Tareas Terapéuticas entre Sesiones", "Between-Session Homework", "Therapieaufgaben", "Devoirs Thérapeutiques", "Tarefas Terapêuticas", "Compiti Terapeutici"))
                    .font(.title3.bold())
                    .foregroundColor(.white)
                Text(tr(api.appLanguage, "Selecciona una plantilla basada en evidencia, personalízala y envíala a tu paciente en 1 toque.", "Select an evidence-based template, customize it, and send it to your patient in 1 tap.", "Wähle eine Vorlage und sende sie direkt an den Patienten.", "Choisissez un modèle et envoyez-le en 1 geste.", "Escolha um modelo e envie em 1 toque.", "Scegli un modello e invialo in 1 tocco."))
                    .font(.caption)
                    .foregroundColor(.gray)

                ForEach(0..<templates.count, id: \.self) { idx in
                    Button(action: {
                        selectedTemplate = idx
                        NexusHaptics.light()
                    }) {
                        HStack {
                            Text(templates[idx].title)
                                .font(.subheadline.bold())
                                .foregroundColor(.white)
                            Spacer()
                            Image(systemName: selectedTemplate == idx ? "checkmark.circle.fill" : "circle")
                                .foregroundColor(selectedTemplate == idx ? .white : .gray)
                        }
                        .padding(14)
                        .background(Color(white: selectedTemplate == idx ? 0.14 : 0.08))
                        .overlay(RoundedRectangle(cornerRadius: 12).stroke(selectedTemplate == idx ? Color.white : Color(white: 0.2), lineWidth: 1))
                        .cornerRadius(12)
                    }
                }

                Text(templates[selectedTemplate].body)
                    .font(.caption)
                    .foregroundColor(Color(white: 0.85))
                    .padding(14)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Color(white: 0.08))
                    .cornerRadius(12)

                TextField(tr(api.appLanguage, "Indicación personalizada adicional (opcional)...", "Custom note (optional)...", "Eigener Hinweis (optional)...", "Note personnalisée...", "Nota personalizada...", "Nota personalizzata..."), text: $customNote, axis: .vertical)
                    .lineLimit(2...5)
                    .padding(12)
                    .background(Color(white: 0.12))
                    .cornerRadius(10)
                    .foregroundColor(.white)

                ShareLink(item: shareText) {
                    Label(tr(api.appLanguage, "Enviar tarea al paciente (WhatsApp / SMS)", "Send homework to patient", "Aufgabe an Patienten senden", "Envoyer au patient", "Enviar tarefa ao paciente", "Invia compito al paziente"), systemImage: "paperplane.fill")
                        .font(.subheadline.bold())
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 13)
                        .background(Color.white)
                        .foregroundColor(.black)
                        .cornerRadius(12)
                }
            }
            .padding()
        }
        .background(Color.black)
        .navigationTitle(tr(api.appLanguage, "Tareas Terapéuticas", "Therapy Homework", "Therapieaufgaben", "Devoirs Thérapeutiques", "Tarefas Terapêuticas", "Compiti Terapeutici"))
    }
}

// MARK: - 3. Protocolo Rápido de Intervención en Crisis
struct CrisisProtocolView: View {
    @EnvironmentObject var api: NexusAPIClient
    @State private var checked: [Bool] = Array(repeating: false, count: 5)

    private let steps: [(String, String)] = [
        ("1. Seguridad inmediata y desescalada verbal", "Tono sereno, frases cortas, validar la angustia sin juzgar y reducir estímulos ambientales."),
        ("2. Cribado estructurado de riesgo (C-SSRS)", "Explorar ideación, intención, plan estructurado, acceso a medios letales y conductas previas."),
        ("3. Activar Plan de Seguridad (Stanley-Brown)", "Revisar señales de alerta, estrategias internas de regulación y restricción de medios de riesgo."),
        ("4. Movilizar red de apoyo y contacto de emergencia", "Acordar con el paciente a quién contactar (familiar/red cercana) bajo criterio ético de protección vital."),
        ("5. Criterio de derivación médica / urgencias", "Si existe riesgo inminente o incapacidad para garantizar seguridad, coordinar derivación a urgencias psiquiátricas y documentar en expediente.")
    ]

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text(tr(api.appLanguage, "Protocolo de Intervención en Crisis", "Crisis Intervention Protocol", "Kriseninterventionsprotokoll", "Protocole de Crise", "Protocolo de Crise", "Protocollo di Crisi"))
                    .font(.title3.bold())
                    .foregroundColor(.white)
                Text(tr(api.appLanguage, "Guía rápida de verificación clínica paso a paso para momentos críticos en consulta.", "Step-by-step quick clinical checklist for critical moments.", "Schritt-für-Schritt-Checkliste für Krisen.", "Guide clinique étape par étape.", "Guia clínico passo a passo.", "Guida clinica passo passo."))
                    .font(.caption)
                    .foregroundColor(.gray)

                ForEach(0..<steps.count, id: \.self) { idx in
                    Button(action: {
                        checked[idx].toggle()
                        NexusHaptics.light()
                    }) {
                        HStack(alignment: .top, spacing: 12) {
                            Image(systemName: checked[idx] ? "checkmark.circle.fill" : "circle")
                                .foregroundColor(checked[idx] ? .white : .gray)
                                .padding(.top, 2)
                            VStack(alignment: .leading, spacing: 4) {
                                Text(steps[idx].0)
                                    .font(.subheadline.bold())
                                    .foregroundColor(.white)
                                Text(steps[idx].1)
                                    .font(.caption)
                                    .foregroundColor(.gray)
                                    .multilineTextAlignment(.leading)
                            }
                            Spacer()
                        }
                        .padding(14)
                        .background(Color(white: checked[idx] ? 0.13 : 0.08))
                        .overlay(RoundedRectangle(cornerRadius: 12).stroke(checked[idx] ? Color.white : Color(white: 0.18), lineWidth: 1))
                        .cornerRadius(12)
                    }
                }

                Button(tr(api.appLanguage, "Reiniciar checklist", "Reset checklist", "Checkliste zurücksetzen", "Réinitialiser", "Reiniciar checklist", "Reimposta checklist")) {
                    checked = Array(repeating: false, count: 5)
                }
                .font(.caption.bold())
                .frame(maxWidth: .infinity)
                .padding(.vertical, 10)
                .foregroundColor(.gray)
            }
            .padding()
        }
        .background(Color.black)
        .navigationTitle(tr(api.appLanguage, "Protocolo de Crisis", "Crisis Protocol", "Krisenprotokoll", "Protocole de Crise", "Protocolo de Crise", "Protocollo di Crisi"))
    }
}
