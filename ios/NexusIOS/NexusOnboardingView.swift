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
                        Text(tr(api.appLanguage, "PREGUNTA 1 DE 2", "QUESTION 1 OF 2", "FRAGE 1 VON 2", "QUESTION 1 SUR 2", "PERGUNTA 1 DE 2", "DOMANDA 1 DI 2"))
                            .font(.caption2.bold())
                            .tracking(1.5)
                            .foregroundColor(.gray)
                            .padding(.top, 16)
                        Text(tr(api.appLanguage, "¿Qué buscas principalmente en Nexus?", "What are you mainly looking for in Nexus?", "Was suchst du hauptsächlich in Nexus?", "Que recherchez-vous principalement dans Nexus ?", "O que você busca principalmente no Nexus?", "Cosa cerchi principalmente in Nexus?"))
                            .font(.title2.bold())
                            .foregroundColor(.white)

                        goalCard(
                            id: "emotional",
                            icon: "wind",
                            title: tr(api.appLanguage, "Bienestar emocional y manejo del estrés", "Emotional wellness & stress relief", "Emotionales Wohlbefinden & Stressabbau", "Bien-être émotionnel et gestion du stress", "Bem-estar emocional e gestão do estresse", "Benessere emotivo e gestione dello stress"),
                            desc: tr(api.appLanguage, "Calma diaria, acompañamiento empático y apoyo en momentos difíciles.", "Daily calm, empathetic guidance, and support in tough moments.", "Tägliche Ruhe, einfühlsame Begleitung und Hilfe in schweren Momenten.", "Calme quotidien, écoute bienveillante et soutien.", "Calma diária, apoio empático e suporte em momentos difíceis.", "Calma quotidiana, supporto empatico nei momenti difficili.")
                        )
                        goalCard(
                            id: "habits",
                            icon: "person",
                            title: tr(api.appLanguage, "Claridad mental y seguimiento personal", "Mental clarity & personal tracking", "Mentale Klarheit & persönlicher Verlauf", "Clarté mentale et suivi personnel", "Clareza mental e acompanhamento pessoal", "Chiarezza mentale e monitoraggio personale"),
                            desc: tr(api.appLanguage, "Ordenar pensamientos, llevar un diario emocional y ver tu progreso.", "Organize thoughts, keep an emotional journal, and track your progress.", "Gedanken ordnen, Tagebuch führen und Fortschritte sehen.", "Clarifier vos idées, tenir un journal et suivre vos progrès.", "Organizar pensamentos, manter um diário e ver seu progresso.", "Riordinare i pensieri, tenere un diario e seguire i progressi.")
                        )
                        goalCard(
                            id: "clinical",
                            icon: "cross.case",
                            title: tr(api.appLanguage, "Práctica clínica profesional en psicología", "Professional clinical psychology practice", "Professionelle klinische Psychologie", "Pratique clinique professionnelle en psychologie", "Prática clínica profissional em psicologia", "Pratica clinica professionale in psicologia"),
                            desc: tr(api.appLanguage, "DSM-5-TR / CIE-11, escalas psicométricas, notas SOAP y expedientes.", "DSM-5-TR / ICD-11, psychometric scales, SOAP notes, and records.", "DSM-5-TR / ICD-11, psychometrische Skalen, SOAP-Notizen & Akten.", "DSM-5-TR / CIM-11, échelles, notes SOAP et dossiers.", "DSM-5-TR / CID-11, escalas, notas SOAP e prontuários.", "DSM-5-TR / ICD-11, scale, note SOAP e cartelle.")
                        )
                        goalCard(
                            id: "student",
                            icon: "graduationcap",
                            title: tr(api.appLanguage, "Estudios o formación en salud mental", "Mental health studies or training", "Studium oder Ausbildung in Psychologie", "Études ou formation en santé mentale", "Estudos ou formação em saúde mental", "Studi o formazione in salute mentale"),
                            desc: tr(api.appLanguage, "Criterios diagnósticos, escalas y práctica clínica estructurada.", "Diagnostic criteria, scales, and structured clinical practice.", "Diagnosekriterien, Skalen und strukturierte Praxis.", "Critères diagnostiques, échelles et pratique structurée.", "Critérios diagnósticos, escalas e prática estruturada.", "Criteri diagnostici, scale e pratica strutturata.")
                        )

                    case 2:
                        Text(tr(api.appLanguage, "PREGUNTA 2 DE 2", "QUESTION 2 OF 2", "FRAGE 2 VON 2", "QUESTION 2 SUR 2", "PERGUNTA 2 DE 2", "DOMANDA 2 DI 2"))
                            .font(.caption2.bold())
                            .tracking(1.5)
                            .foregroundColor(.gray)
                            .padding(.top, 16)
                        Text(tr(api.appLanguage, "¿Qué herramientas te interesan más?", "Which tools interest you most?", "Welche Werkzeuge interessieren dich am meisten?", "Quels outils vous intéressent le plus ?", "Quais ferramentas mais interessam você?", "Quali strumenti ti interessano di più?"))
                            .font(.title2.bold())
                            .foregroundColor(.white)
                        Text(tr(api.appLanguage, "Puedes elegir varias opciones.", "You can select multiple options.", "Du kannst mehrere Optionen wählen.", "Vous pouvez choisir plusieurs options.", "Você pode escolher várias opções.", "Puoi scegliere più opzioni."))
                            .font(.caption)
                            .foregroundColor(.gray)

                        interestRow(id: "chat", label: tr(api.appLanguage, "Chat empático y apoyo diario", "Empathetic chat & daily support", "Einfühlsamer Chat & tägliche Hilfe", "Chat empathique et soutien quotidien", "Chat empático e apoio diário", "Chat empatica e supporto quotidiano"))
                        interestRow(id: "breathing", label: tr(api.appLanguage, "Respiración guiada y anclaje 5-4-3-2-1", "Guided breathing & 5-4-3-2-1 grounding", "Geführte Atmung & 5-4-3-2-1 Erdung", "Respiration guidée et ancrage 5-4-3-2-1", "Respiração guiada e ancoragem 5-4-3-2-1", "Respirazione guidata e grounding 5-4-3-2-1"))
                        interestRow(id: "journal", label: tr(api.appLanguage, "Diario emocional y red de apoyo cercana", "Emotional journal & support network", "Emotionstagebuch & Unterstützungsnetz", "Journal émotionnel et réseau de soutien", "Diário emocional e rede de apoio", "Diario emotivo e rete di supporto"))
                        interestRow(id: "scales", label: tr(api.appLanguage, "Escalas psicométricas oficiales (PHQ-9, GAD-7...)", "Official psychometric scales (PHQ-9, GAD-7...)", "Offizielle psychometrische Skalen (PHQ-9, GAD-7...)", "Échelles psychométriques officielles (PHQ-9, GAD-7...)", "Escalas psicométricas oficiais (PHQ-9, GAD-7...)", "Scale psicometriche ufficiali (PHQ-9, GAD-7...)"))
                        interestRow(id: "soap", label: tr(api.appLanguage, "Notas SOAP, expedientes e informes clínicos", "SOAP notes, patient records & clinical reports", "SOAP-Notizen, Patientenakten & Berichte", "Notes SOAP, dossiers et rapports cliniques", "Notas SOAP, prontuários e relatórios clínicos", "Note SOAP, cartelle e referti clinici"))
                        interestRow(id: "dsm", label: tr(api.appLanguage, "Criterios DSM-5-TR / CIE-11", "DSM-5-TR / ICD-11 criteria", "DSM-5-TR / ICD-11 Kriterien", "Critères DSM-5-TR / CIM-11", "Critérios DSM-5-TR / CID-11", "Criteri DSM-5-TR / ICD-11"))

                    default:
                        let hi = nameInput.trimmingCharacters(in: .whitespaces).isEmpty ? "" : ", \(nameInput.trimmingCharacters(in: .whitespaces))"
                        Text(tr(api.appLanguage, "TU RECOMENDACIÓN", "YOUR RECOMMENDATION", "DEINE EMPFEHLUNG", "VOTRE RECOMMANDATION", "SUA RECOMENDAÇÃO", "IL TUO CONSIGLIO"))
                            .font(.caption2.bold())
                            .tracking(1.5)
                            .foregroundColor(.gray)
                            .padding(.top, 24)
                        Text(
                            isProRecommended
                                ? tr(api.appLanguage, "Espacio Profesional es ideal para ti\(hi)", "Professional Workspace is ideal for you\(hi)", "Der Profibereich passt ideal zu dir\(hi)", "L'espace Professionnel est idéal pour vous\(hi)", "O Espaço Profissional é ideal para você\(hi)", "Lo Spazio Professionale è ideale per te\(hi)")
                                : tr(api.appLanguage, "Espacio Personal es ideal para ti\(hi)", "Personal Workspace is ideal for you\(hi)", "Der persönliche Bereich passt ideal zu dir\(hi)", "L'espace Personnel est idéal pour vous\(hi)", "O Espaço Pessoal é ideal para você\(hi)", "Lo Spazio Personale è ideale per te\(hi)")
                        )
                            .font(.title2.bold())
                            .foregroundColor(.white)

                        VStack(alignment: .leading, spacing: 10) {
                            Text(
                                isProRecommended
                                    ? tr(api.appLanguage, "Sugerencia: Plan Profesional ($20 / mes)", "Suggestion: Professional Plan ($20 / mo)", "Empfehlung: Profitarif ($20 / Monat)", "Suggestion : Forfait Professionnel (20 $ / mois)", "Sugestão: Plano Profissional ($20 / mês)", "Suggerimento: Piano Professionale ($20 / mese)")
                                    : tr(api.appLanguage, "Sugerencia: Plan Gratuito · Personal ($0)", "Suggestion: Free Plan · Personal ($0)", "Empfehlung: Kostenloser Tarif · Persönlich ($0)", "Suggestion : Forfait Gratuit · Personnel (0 $)", "Sugestão: Plano Gratuito · Pessoal ($0)", "Suggerimento: Piano Gratuito · Personale ($0)")
                            )
                                .font(.headline)
                                .foregroundColor(.white)
                            Text(
                                isProRecommended
                                    ? tr(api.appLanguage, "Según tus respuestas, te beneficiarás de la suite DSM-5-TR / CIE-11, escalas psicométricas, notas SOAP, 100 consultas diarias y hasta 30 informes al mes. También puedes empezar gratis en Espacio Personal.", "Based on your answers, you'll benefit from the DSM-5-TR / ICD-11 suite, psychometric scales, SOAP notes, 100 daily queries, and up to 30 reports/month. You can also start free in Personal Workspace.", "Basierend auf deinen Antworten profitierst du von DSM-5-TR / ICD-11, Skalen, SOAP-Notizen, 100 täglichen Anfragen & 30 Berichten/Monat.", "Selon vos réponses, profitez de la suite DSM-5-TR / CIM-11, des échelles, des notes SOAP et de 100 requêtes/jour.", "Com base nas suas respostas, você terá DSM-5-TR / CID-11, escalas, notas SOAP e 100 consultas diárias.", "In base alle tue risposte, potrai usare DSM-5-TR / ICD-11, scale, note SOAP e 100 richieste al giorno.")
                                    : tr(api.appLanguage, "Según tus respuestas, el Espacio Personal gratuito tiene todo lo que necesitas hoy: chat empático (30 mensajes/24 h), respiración guiada, anclaje 5-4-3-2-1, diario emocional y red de apoyo.", "Based on your answers, the free Personal Workspace has everything you need today: empathetic chat (30 messages/24h), guided breathing, 5-4-3-2-1 grounding, emotional journal, and support network.", "Basierend auf deinen Antworten bietet der kostenlose Bereich alles Nötige: Chat (30 Nachrichten/24h), Atmung, Erdung, Tagebuch & Kontakte.", "L'espace Personnel gratuit couvre vos besoins : chat (30 messages/24h), respiration, ancrage, journal et réseau de soutien.", "O Espaço Pessoal gratuito tem tudo o que você precisa: chat (30 msgs/24h), respiração, diário e rede de apoio.", "Lo Spazio Personale gratuito offre tutto ciò che ti serve: chat (30 messaggi/24h), respirazione, diario e contatti.")
                            )
                                .font(.subheadline)
                                .foregroundColor(Color(white: 0.78))
                        }
                        .padding(16)
                        .background(Color(white: 0.09))
                        .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color.white, lineWidth: 1))
                        .cornerRadius(16)

                        Text(tr(api.appLanguage, "Nexus es una herramienta de apoyo orientativo y documentación clínica; no sustituye diagnóstico médico ni atención de emergencia.", "Nexus is a supportive guidance and clinical documentation tool; it does not replace medical diagnosis or emergency care.", "Nexus ist ein Werkzeug zur Unterstützung und Dokumentation; es ersetzt keine ärztliche Diagnose.", "Nexus est un outil de soutien et de documentation clinique ; il ne remplace pas un diagnostic médical.", "Nexus é uma ferramenta de apoio e documentação clínica; não substitui diagnóstico médico.", "Nexus è uno strumento di supporto e documentazione; non sostituisce la diagnosi medica."))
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
                        Text(tr(api.appLanguage, "Ver Plan Profesional", "View Professional Plan", "Profitarif ansehen", "Voir le Forfait Professionnel", "Ver Plano Profissional", "Vedi Piano Professionale"))
                            .font(.headline)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 14)
                            .background(Color.white)
                            .foregroundColor(.black)
                            .cornerRadius(12)
                    }
                    Button(action: { finish(openPlans: false) }) {
                        Text(tr(api.appLanguage, "Empezar gratis en Espacio Personal", "Start free in Personal Workspace", "Kostenlos im persönlichen Bereich starten", "Commencer gratuitement", "Começar grátis no Espaço Pessoal", "Inizia gratis nello Spazio Personale"))
                            .font(.subheadline)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 12)
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(white: 0.25), lineWidth: 1))
                            .foregroundColor(.white)
                    }
                } else {
                    HStack(spacing: 10) {
                        if step > 0 {
                            Button(tr(api.appLanguage, "Atrás", "Back", "Zurück", "Retour", "Voltar", "Indietro")) { step -= 1 }
                                .padding(.horizontal, 18)
                                .padding(.vertical, 14)
                                .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(white: 0.25), lineWidth: 1))
                                .foregroundColor(.white)
                        }
                        Button(action: {
                            if step < 3 { step += 1 } else { finish(openPlans: false) }
                        }) {
                            Text(
                                step < 3
                                    ? tr(api.appLanguage, "Continuar", "Continue", "Weiter", "Continuer", "Continuar", "Continua")
                                    : tr(api.appLanguage, "Comenzar en Espacio Personal", "Start in Personal Workspace", "Im persönlichen Bereich starten", "Commencer", "Começar no Espaço Pessoal", "Inizia nello Spazio Personale")
                            )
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
