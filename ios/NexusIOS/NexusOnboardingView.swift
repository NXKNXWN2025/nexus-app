import SwiftUI

struct NexusOnboardingView: View {
    @EnvironmentObject var api: NexusAPIClient
    var onComplete: (Bool) -> Void

    @State private var step = 0
    @State private var nameInput = ""
    @State private var selectedGoal = "emotional" // emotional, habits, clinical, student
    @State private var selectedInterests: Set<String> = []

    private var isProRecommended: Bool {
        selectedGoal == "clinical" ||
        selectedGoal == "student" ||
        selectedInterests.contains("scales") ||
        selectedInterests.contains("soap") ||
        selectedInterests.contains("dsm")
    }

    var body: some View {
        VStack(spacing: 0) {
            // Progreso 4 pasos
            HStack(spacing: 8) {
                ForEach(0..<4, id: \.self) { idx in
                    Capsule()
                        .fill(idx <= step ? Color.white : Color(white: 0.2))
                        .frame(height: 3)
                }
            }
            .padding(.horizontal, 24)
            .padding(.top, 18)

            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    switch step {
                    case 0:
                        Text("NEXUS")
                            .font(.caption.bold())
                            .tracking(3)
                            .foregroundColor(.gray)
                            .padding(.top, 36)
                        Text(tr(api.appLanguage, "Personalicemos tu experiencia", "Let's personalize your experience"))
                            .font(.title.bold())
                            .foregroundColor(.white)
                        Text(tr(api.appLanguage, "Responde 2 preguntas breves para recomendarte el espacio y las herramientas más útiles para ti.", "Answer 2 quick questions so we can recommend the best workspace and tools for you."))
                            .font(.subheadline)
                            .foregroundColor(.gray)

                        TextField(tr(api.appLanguage, "¿Cómo prefieres que te llamemos? (opcional)", "What should we call you? (optional)"), text: $nameInput)
                            .padding(14)
                            .background(Color(white: 0.12))
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(white: 0.22), lineWidth: 1))
                            .cornerRadius(12)
                            .foregroundColor(.white)
                            .padding(.top, 12)

                    case 1:
                        Text("PREGUNTA 1 DE 2")
                            .font(.caption2.bold())
                            .tracking(1.5)
                            .foregroundColor(.gray)
                            .padding(.top, 16)
                        Text(tr(api.appLanguage, "¿Qué buscas principalmente en Nexus?", "What are you mainly looking for in Nexus?"))
                            .font(.title2.bold())
                            .foregroundColor(.white)

                        goalCard(id: "emotional", icon: "wind", title: "Bienestar emocional y manejo del estrés", desc: "Calma diaria, acompañamiento empático y apoyo en momentos difíciles.")
                        goalCard(id: "habits", icon: "person", title: "Claridad mental y seguimiento personal", desc: "Ordenar pensamientos, llevar un diario emocional y ver tu progreso.")
                        goalCard(id: "clinical", icon: "cross.case", title: "Práctica clínica profesional en psicología", desc: "DSM-5-TR / CIE-11, escalas psicométricas, notas SOAP y expedientes.")
                        goalCard(id: "student", icon: "graduationcap", title: "Estudios o formación en salud mental", desc: "Criterios diagnósticos, escalas y práctica clínica estructurada.")

                    case 2:
                        Text("PREGUNTA 2 DE 2")
                            .font(.caption2.bold())
                            .tracking(1.5)
                            .foregroundColor(.gray)
                            .padding(.top, 16)
                        Text(tr(api.appLanguage, "¿Qué herramientas te interesan más?", "Which tools interest you most?"))
                            .font(.title2.bold())
                            .foregroundColor(.white)
                        Text("Puedes elegir varias opciones.")
                            .font(.caption)
                            .foregroundColor(.gray)

                        interestRow(id: "chat", label: "Chat empático y apoyo diario")
                        interestRow(id: "breathing", label: "Respiración guiada y anclaje 5-4-3-2-1")
                        interestRow(id: "journal", label: "Diario emocional y red de apoyo cercana")
                        interestRow(id: "scales", label: "Escalas psicométricas oficiales (PHQ-9, GAD-7...)")
                        interestRow(id: "soap", label: "Notas SOAP, expedientes e informes clínicos")
                        interestRow(id: "dsm", label: "Criterios DSM-5-TR / CIE-11")

                    default:
                        let hi = nameInput.trimmingCharacters(in: .whitespaces).isEmpty ? "" : ", \(nameInput.trimmingCharacters(in: .whitespaces))"
                        Text("TU RECOMENDACIÓN")
                            .font(.caption2.bold())
                            .tracking(1.5)
                            .foregroundColor(.gray)
                            .padding(.top, 24)
                        Text(isProRecommended ? "Espacio Profesional es ideal para ti\(hi)" : "Espacio Personal es ideal para ti\(hi)")
                            .font(.title2.bold())
                            .foregroundColor(.white)

                        VStack(alignment: .leading, spacing: 10) {
                            Text(isProRecommended ? "Sugerencia: Plan Nexus Deluxe ($20 / mes)" : "Sugerencia: Plan Gratuito · Personal ($0)")
                                .font(.headline)
                                .foregroundColor(.white)
                            Text(isProRecommended
                                 ? "Según tus respuestas, te beneficiarás de la suite DSM-5-TR / CIE-11, escalas psicométricas, notas SOAP con IA, 100 consultas diarias y hasta 30 informes al mes. También puedes empezar gratis en Espacio Personal."
                                 : "Según tus respuestas, el Espacio Personal gratuito tiene todo lo que necesitas hoy: chat empático (30 mensajes/24 h), respiración guiada, anclaje 5-4-3-2-1, diario emocional y red de apoyo.")
                                .font(.subheadline)
                                .foregroundColor(Color(white: 0.78))
                        }
                        .padding(16)
                        .background(Color(white: 0.09))
                        .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color.white, lineWidth: 1))
                        .cornerRadius(16)

                        Text("Nexus es una herramienta de apoyo orientativo y documentación clínica; no sustituye diagnóstico médico ni atención de emergencia.")
                            .font(.caption2)
                            .foregroundColor(.gray)
                    }
                }
                .padding(24)
            }

            // Botones inferiores
            VStack(spacing: 10) {
                if step == 3 && isProRecommended {
                    Button(action: { finish(openPlans: true) }) {
                        Text("Ver Plan Nexus Deluxe")
                            .font(.headline)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 14)
                            .background(Color.white)
                            .foregroundColor(.black)
                            .cornerRadius(12)
                    }
                    Button(action: { finish(openPlans: false) }) {
                        Text("Empezar gratis en Espacio Personal")
                            .font(.subheadline)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 12)
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(white: 0.25), lineWidth: 1))
                            .foregroundColor(.white)
                    }
                } else {
                    HStack(spacing: 10) {
                        if step > 0 {
                            Button("Atrás") { step -= 1 }
                                .padding(.horizontal, 18)
                                .padding(.vertical, 14)
                                .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(white: 0.25), lineWidth: 1))
                                .foregroundColor(.white)
                        }
                        Button(action: {
                            if step < 3 { step += 1 } else { finish(openPlans: false) }
                        }) {
                            Text(step < 3 ? "Continuar" : "Comenzar en Espacio Personal")
                                .font(.headline)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 14)
                                .background(Color.white)
                                .foregroundColor(.black)
                                .cornerRadius(12)
                        }
                    }
                }
            }
            .padding(24)
        }
        .background(Color.black.ignoresSafeArea())
    }

    private func goalCard(id: String, icon: String, title: String, desc: String) -> some View {
        let active = selectedGoal == id
        return Button(action: { selectedGoal = id }) {
            HStack(alignment: .top, spacing: 12) {
                Image(systemName: icon).foregroundColor(.white).font(.title3)
                VStack(alignment: .leading, spacing: 3) {
                    Text(title).font(.subheadline.bold()).foregroundColor(.white).multilineTextAlignment(.leading)
                    Text(desc).font(.caption).foregroundColor(.gray).multilineTextAlignment(.leading)
                }
                Spacer()
            }
            .padding(14)
            .background(Color(white: active ? 0.14 : 0.08))
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(active ? Color.white : Color(white: 0.2), lineWidth: active ? 1.5 : 1))
            .cornerRadius(14)
        }
    }

    private func interestRow(id: String, label: String) -> some View {
        let checked = selectedInterests.contains(id)
        return Button(action: {
            if checked { selectedInterests.remove(id) } else { selectedInterests.insert(id) }
        }) {
            HStack(spacing: 12) {
                Image(systemName: checked ? "checkmark.circle.fill" : "circle")
                    .foregroundColor(checked ? .white : .gray)
                Text(label).font(.subheadline).foregroundColor(checked ? .white : .gray)
                Spacer()
            }
            .padding(14)
            .background(Color(white: checked ? 0.14 : 0.08))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(checked ? Color.white : Color(white: 0.2), lineWidth: checked ? 1.5 : 1))
            .cornerRadius(12)
        }
    }

    private func finish(openPlans: Bool) {
        let cleanName = nameInput.trimmingCharacters(in: .whitespacesAndNewlines)
        if !cleanName.isEmpty {
            api.currentUserName = cleanName
        }
        UserDefaults.standard.set(true, forKey: "nexus_onboarding_done")
        onComplete(openPlans)
    }
}
