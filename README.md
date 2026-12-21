# NEXUS — Plataforma de Bienestar Emocional y Suite Clínica Psicológica (v3.2.0)

**Nexus** es una aplicación móvil multiplataforma (**Android** e **iOS**) diseñada con una interfaz minimalista en negro y blanco que separa claramente dos experiencias en un solo lugar:

1. **Espacio Personal (Plan Gratuito):** acompañamiento emocional diario, herramientas prácticas de calma, diario personal y red de apoyo cercana, sin tecnicismos.
2. **Espacio Profesional y Estudiantes (Plan Nexus Deluxe):** suite clínica rigurosa y ética fundamentada en el **DSM-5-TR (Texto Revisado)** y la **CIE-11**, con escalas psicométricas oficiales, expedientes de pacientes, análisis longitudinal de evolución e informes PDF con firma profesional.

---

## Descargas (v3.2.0)

- **Android (`.apk`):** disponible en la sección **Releases** (`nexus.3.2.0.apk`).
- **iPhone / iOS (`.ipa`):** disponible en la sección **Releases** (`Nexus-iOS.ipa`) y compilado automáticamente mediante Xcode en **GitHub Actions**.

---

## Qué ofrece Nexus

### Espacio Personal — Plan Gratuito (`$0 / mes`)
- **Chat multimodal con IA:** hasta **30 mensajes cada 24 horas** y hasta **30 archivos adjuntos al mes** (fotos, documentos PDF y notas de voz).
- **Bienestar práctico:**
  - **Respiración guiada** con temporizador en vivo (4-7-8, 4-4-4-4 y 5-5).
  - **Anclaje al presente (5-4-3-2-1)** interactivo para momentos de ansiedad.
  - **Ordenar un pensamiento** (reestructuración cognitiva sencilla conectada al chat).
  - **Red de apoyo cercana:** guarda tus contactos de confianza (psicólogo/a, pareja, familia, amigos) para llamar o escribir en 1 toque.
- **Progreso y Diario emocional:** registro diario de estado de ánimo, diario cronológico privado y resumen emocional semanal.
- **Seguridad nativa:** bloqueo con **Huella dactilar / PIN** en Android y **Face ID nativo** en iPhone.

### Espacio Profesional — Plan Nexus Deluxe (`$20 / mes`)
- **Cuota ampliada equilibrada:** **100 consultas cada 24 horas** en el chat multimodal, **100 archivos adjuntos / mes** y **30 informes PDF firmados / mes**.
- **Suite Clínica DSM-5-TR / CIE-11 (13 módulos):**
  - Verificador de criterios diagnósticos DSM-5-TR y CIE-11.
  - Examen del Estado Mental (EEM) estructurado.
  - Calculadora psicométrica y baremos (percentiles, puntajes T y Z).
  - Diseñador de notas **SOAP** (con autocompletado asistido por IA).
  - Planificador terapéutico, Plan de Seguridad (Stanley-Brown), Temporizador de Sesión, Detector de distorsiones cognitivas, Glosario de semiología, Maniobras ante resistencia, Simulador de casos y Flashcards de diagnóstico diferencial.
- **7 Escalas Psicométricas Oficiales con Consentimiento Informado:** PHQ-9, GAD-7, C-SSRS, PCL-5, ISI, AUDIT y ASRS.
- **Expedientes de Pacientes y Análisis de Evolución Clínica:**
  - Historias clínicas, agenda de citas con recordatorios, gráfica longitudinal de evolución, alertas clínicas automáticas, síntesis ética de evolución asistida por IA y exportación de informes PDF confidenciales con folio y firma profesional.

---

## Características Técnicas y Seguridad
- **6 idiomas en tiempo real:** Español, English, Deutsch, Français, Português e Italiano.
- **Nube 24/7 independiente:** backend seguro en Node.js + **Neon PostgreSQL** + **Gemini 3 Flash** + verificación automática de pagos (**Binance Pay** y **Pago Móvil Bancaribe** a tasa Euro BCV).
- **Privacidad y ética clínica:** los diarios, expedientes y contactos se almacenan cifrados en el dispositivo. Nexus es una herramienta de apoyo orientativo y documentación clínica; no sustituye diagnóstico médico, psicoterapia presencial ni atención de emergencias.
