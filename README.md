# NEXUS — Nexus Studios

Plataforma multiplataforma de **acompañamiento emocional, terapia sistémica por voz y suite clínica psicológica** (**Windows**, **Android** e **iOS**), diseñada con una interfaz minimalista monocromática de alto contraste en negro y blanco.

- **Portal Oficial Web:** [nxknxwn2025.github.io/nexus-app](https://nxknxwn2025.github.io/nexus-app/)
- **Windows Desktop:** `Nexus-Studios-2.1.0.exe` (Aplicación de escritorio nativa para Windows 10/11)
- **Android ID:** `com.nexus.studios` (Kotlin · Jetpack Compose · Material 3)
- **iOS Bundle ID:** `com.nexus.studios.ios` (Swift · SwiftUI nativo)
- **Backend:** Node.js · Express · Prisma ORM · PostgreSQL serverless (Neon)
- **Idiomas soportados (6):** Español, English, Deutsch, Français, Português e Italiano

---

## Descargas Oficiales (v2.1.0)

| Plataforma | Archivo | Requisitos | Enlace directo |
| :--- | :--- | :--- | :--- |
| **Windows (Escritorio)** | `Nexus-Studios-2.1.0.exe` | Windows 10 / 11 (64-bit) | [Descargar EXE](https://github.com/NXKNXWN2025/nexus-app/releases/download/v2.1.0/Nexus-Studios-2.1.0.exe) |
| **Android** | `nexus.2.1.0.apk` | Android 8.0+ (ARM64 / ARMv7, firma permanente) | [Descargar APK](https://github.com/NXKNXWN2025/nexus-app/releases/download/v2.1.0/nexus.2.1.0.apk) |
| **Apple / iOS** | `Nexus-iOS.ipa` | iOS 16.0+ (iPhone) | [Descargar IPA](https://github.com/NXKNXWN2025/nexus-app/releases/download/v2.1.0/Nexus-iOS.ipa) |

Portal oficial de descargas: **[https://nxknxwn2025.github.io/nexus-app/](https://nxknxwn2025.github.io/nexus-app/)** · Ver lanzamiento completo: **[Releases `v2.1.0`](https://github.com/NXKNXWN2025/nexus-app/releases/tag/v2.1.0)**

---

## Novedades principales (v2.1.0)

### 1. Motor de Inteligencia Psicológica Clínica
- **Formulación Clínica Integrativa (5Ps + A-B-C):** integra automáticamente en chat y voz en vivo criterios de **TCC (Beck/Ellis)**, **ACT (Hexaflex)**, **DBT (TIPP, análisis en cadena, DEAR MAN)**, **Terapia de Esquemas (Young)**, **Teoría del Apego**, **EFT**, **Terapia Sistémica**, **Teoría Polivagal** y semiología **DSM-5-TR / CIE-11**.
- **Modo Espejo Socrático:** activable en 1 toque para cruzar tu historial y señalar con calidez contradicciones, ciclos repetitivos y puntos ciegos.
- **Razonamiento profundo automático:** activa `thinkingLevel: medium` (hasta `3584` tokens) para consultas clínicas, diagnósticos diferenciales, apego, trauma, gaslighting, roleplay o genograma.
- **Respaldo multi-proveedor:** Gemini principal con failover automático a **OpenAI** (`OPENAI_API_KEY`), **OpenRouter** y **Groq**.

### 2. Interfaz Editorial del Chat + Lectura por Voz Neuronal Real (`/api/ai/tts`)
- **Diseño editorial monocromático:** cabecera minimalista (`[=]` · `Ψ NEXUS / Asistente Clínico` · nuevo chat), render nativo de **negritas, encabezados y viñetas** en iOS y Android, y barra inferior flotante con nuestro botón circular blanco de ondas (`|ı|ı|`).
- **3 iconos funcionales bajo cada respuesta de la IA:**
  - **Copiar** con confirmación háptica y visual (`✓`).
  - **Escuchar (`POST /api/ai/tts`):** reproduce la respuesta con la **voz neuronal natural de la IA** (Gemini TTS + respaldo OpenAI TTS, sin TTS robótico del sistema).
  - **Regenerar:** re-genera cualquier respuesta del historial.
- **Botón de detener generación** cancelable en tiempo real tanto en iOS como en Android.

### 3. Voz en Vivo con Ondas de Seda Dinámicas, Mapa Emocional Vocal y Mediación a 2 Voces
- **Interfaz Live rediseñada:** ondas de seda luminosas de borde a borde a 60–120 fps con micro-partículas ascendentes, mini barras de audio (`|ı|`) junto al estado (`Escuchando` / `Hablando` / `Pensando...`) y dock flotante oscuro con 4 botones modernos (**Cámara**, **Pausa/Interrumpir**, **Micrófono** y **Finalizar** blanco sólido).
- **8 voces neuronales de estudio** (`Aoede`, `Kore`, `Leda`, `Zephyr`, `Puck`, `Fenrir`, `Orus`, `Charon`) intercambiables en vivo sin cerrar la sesión.
- **Mapa Emocional Vocal en tiempo real:** analiza prosodia, energía y ritmo (`Tono sereno`, `Ritmo acelerado`, `Tono tenso`, `Voz pausada`) en iOS y Android.
- **Mediación y Debate a 2 Voces:** calibración vocal en 2 segundos, selector `Auto · Tú · <Persona>`, termómetro de tensión con **pausa guiada de calma (30s)**, **Mediar ahora** y **Plan del caso** con expediente por persona.

### 4. Laboratorio Psicológico Avanzado (iOS y Android)
- **Protocolo de Pánico / Tierra 1-Toque:** pantalla negra inmersiva con ondas de seda sincronizadas a respiración fisiológica (`4-2-6`), anclaje **5-4-3-2-1** y guía por **voz neuronal real**.
- **Análisis de Chats / Capturas de WhatsApp (`POST /api/ai/analyze-chat`):** sube hasta 10 capturas o pega texto para detectar estilo de apego, señales de gaslighting/manipulación, carga emocional y **3 respuestas asertivas listas para copiar**.
- **Roleplay Terapéutico (`POST /api/ai/roleplay-feedback`):** ensaya conversaciones difíciles con la IA interpretando a la otra persona y recibe **feedback táctico línea por línea**.
- **Genograma y Mapa de Vínculos Interactivo:** grafo visual táctil (`TÚ` + vínculos sano/tenso/distante/dependiente) sincronizado automáticamente con la IA.
- **Entrenamiento Cognitivo Activo (4 Pasos):** reestructuración guiada con medición de alivio emocional (`0–10` antes y después).
- **Búsqueda Semántica Longitudinal (`POST /api/ai/semantic-search`):** cruza todos tus chats y diario emocional para detectar fechas, patrones y evolución.
- **Cápsulas del Futuro (`7 / 30 / 90 días` · `POST /api/ai/capsule-reflection`):** cartas selladas con análisis de evolución IA al desbloquearse.
- **Escucha Ambiental de Consulta Presencial → Historia Clínica + SOAP + DSM-5-TR/CIE-11 + PDF nativo** (`POST /api/ai/ambient-consultation`, Modo Profesional).

### 5. Chat Multimodal y Productividad
- **Hasta 15 archivos adjuntos por mensaje** (imágenes, fotos de cámara, PDFs, documentos y notas de voz).
- **Presentación moderna de fotografías** sin marcos blancos, con visor a pantalla completa en negro puro.
- **Búsqueda global** en todos los hilos y mensajes.
- **Estado sin conexión en tiempo real** con banner y botón de **Reintentar** en 1 toque.
- **Historial persistente** con fijado de conversaciones, renombrado y exportación/respaldo.

### 6. Espacio Personal y Bienestar
- **Respiración guiada**, **anclaje 5-4-3-2-1** y **ordenar un pensamiento** conectados al chat.
- **Terapia interpersonal con contactos cercanos:** abre un chat dedicado para trabajar pendientes o vínculos con una persona específica.
- **Hábitos diarios, sueño y medicación** integrados en el resumen semanal y contexto de acompañamiento.
- **Integración nativa de salud:** **Apple HealthKit** (iOS) y **Google Health Connect** (Android).
- **Banner automático de apoyo en crisis** en 6 idiomas con líneas de ayuda para **13 países** y acceso en 1 toque a llamada o mensaje a un contacto de confianza.
- **Panel de progreso semanal** unificado en iOS y Android (racha de check-ins, gráfica de 7 días y hábitos).

### 7. Espacio Profesional y Estudiantes (DSM-5-TR / CIE-11)
- **Suite clínica modular** con **notas SOAP**, verificador DSM-5-TR / CIE-11, Examen del Estado Mental, calculadora psicométrica (percentiles, T y Z), plan de seguridad Stanley-Brown, planificador terapéutico, detector de distorsiones cognitivas, glosario de semiología, maniobras ante resistencia, simulador de casos y flashcards de diagnóstico diferencial.
- **7 escalas psicométricas oficiales:** `PHQ-9`, `GAD-7`, `C-SSRS`, `PCL-5`, `ISI`, `AUDIT` y `ASRS`.
- **Expedientes y gestión de consulta:** evolución longitudinal, red familiar, control de asistencia/honorarios y **generación de informes y consentimientos en PDF** firmados.

### 8. Seguridad, Pagos y Distribución Continua
- **Cifrado y privacidad:** SQLCipher (AES-256) y `EncryptedSharedPreferences` en Android; Keychain + `LocalAuthentication` (**Face ID / Huella / PIN**) en iOS; **sincronización en la nube cifrada extremo a extremo (AES-256-GCM)**.
- **Gestión de cuenta:** verificación por correo OTP (con bloqueo tras 5 intentos fallidos) y **eliminación definitiva de cuenta** respetando el registro antifraude de cupones.
- **Cupones promocionales de uso único:** validación server-side por cuenta normalizada e identificador de hardware (`Keychain` / `ANDROID_ID`) con protección contra condiciones de carrera (`P2002`).
- **Pagos endurecidos (Binance Pay y Pago Móvil):** validación de monto mínimo en servidor, rechazo de referencias duplicadas (`HTTP 409`), acumulación de días al renovar, auto-sondeo en vivo, **comprobantes PDF monocromáticos bajo demanda** y notificaciones por correo automatizadas.
- **Telemetría de fallos sin PII:** reporte sanitizado de errores críticos (`POST /api/telemetry/crash`).
- **Actualización obligatoria y en sitio:** puerta de versión (`GET /api/app/version`) con firma permanente de Android (`nexus-release.jks`) para instalar nuevas versiones encima de la anterior sin perder datos.

---

## Arquitectura del repositorio

```text
nexus/
├── app/                         # App Android nativa (Kotlin, Jetpack Compose, Room/SQLCipher)
│   ├── src/main/java/com/example/
│   │   ├── ai/                  # LiveAudioEngine, GeminiLiveClient, ChatViewModel, NexusAiRepository
│   │   ├── billing/             # Suscripción, cupones y pagos
│   │   ├── clinical/            # Hábitos, Health Connect, crisis, memoria clínica, suite DSM-5-TR
│   │   ├── ui/                  # Pantallas Compose monocromáticas e i18n (6 idiomas)
│   │   └── util/                # CloudSync AES-256-GCM, CrashReporter, PDF receipts, notificaciones
│   └── src/test/                # Pruebas unitarias JUnit
├── ios/NexusIOS/                # App iOS nativa (SwiftUI, AVFoundation, Accelerate/vDSP, Metal)
│   ├── NexusLiveVoiceManager.swift  # Audio live bidireccional, FFT, calibración vocal y mediación 2 voces
│   ├── NexusAPIClient.swift         # Cliente REST y live-token
│   ├── NexusProAndPlansView.swift   # Planes, pagos con auto-polling y recibos PDF lazy
│   ├── NexusWellnessView.swift      # Hábitos, HealthKit, progreso semanal y crisis
│   └── ContentView.swift            # Chat multimodal, búsqueda global y navegación
├── backend/                     # API Node.js + Express + Prisma (Neon PostgreSQL)
│   ├── src/routes/              # aiRoutes, paymentRoutes, authRoutes, backupRoutes, telemetryRoutes
│   ├── src/services/            # aiProxyService, PromoService, EmailNotificationService, ChatHistoryService
│   └── src/tests/               # Suite Jest (8 suites)
├── docs/                        # Sitio web y páginas legales (GitHub Pages)
└── .github/workflows/           # CI/CD: release_apk, build-ios-ipa, deploy-pages, keep-alive-render
```

---

## Variables de entorno del backend

Configura estas variables en tu entorno de servidor (nunca subas valores reales al repositorio):

| Variable | Propósito |
| :--- | :--- |
| `DATABASE_URL` | Cadena de conexión PostgreSQL (Neon) |
| `GEMINI_API_KEY` | Clave para chat multimodal y tokens efímeros de voz en vivo |
| `OPENAI_API_KEY` / `OPENAI_MODEL` | Respaldo oficial de IA (clave secreta `sk-...`) |
| `OPENROUTER_API_KEY` / `GROQ_API_KEY` | Proveedores de respaldo opcionales |
| `NEXUS_ADMIN_API_KEY` | Token administrativo para endpoints protegidos |
| `BINANCE_PLAN_AMOUNT_USDT` / `MIN_PAGOMOVIL_BS_AMOUNT` | Montos mínimos validados en servidor |
| `RESEND_API_KEY` / `SMTP_USER` / `SMTP_PASSWORD` | Envío de OTP y comprobantes/alertas de pago |
| `IMAP_USER` / `IMAP_PASSWORD` | Verificación automática de pagos por correo |
| `APP_MIN_VERSION_CODE` / `APP_LATEST_VERSION` | Control de puerta de actualización obligatoria |

---

## Desarrollo y pruebas locales

### Backend (Jest)
```bash
npm --prefix backend test
```

### Android (Kotlin + JUnit)
```bash
gradle compileDebugKotlin testDebugUnitTest --offline --no-daemon --console=plain
```

### Distribución y páginas web
- **GitHub Releases:** compilación firmada de APK e IPA mediante `.github/workflows/release_apk.yml` y `.github/workflows/build-ios-ipa.yml`.
- **Sitio informativo y legal:** `docs/index.html`, `docs/privacy.html` y `docs/terms.html` desplegados automáticamente con GitHub Pages.
- **Keep-Alive:** ping programado al backend cada 14 minutos (`.github/workflows/keep-alive-render.yml`).

---

## Privacidad y aviso ético

- Los diarios personales, notas clínicas, expedientes y recuerdos se almacenan protegidos en el dispositivo y pueden sincronizarse con cifrado **AES-256-GCM**.
- **Aviso importante:** Nexus es una herramienta de acompañamiento emocional, mediación orientativa y apoyo documental para profesionales y estudiantes de psicología. **No sustituye** la evaluación clínica presencial, el diagnóstico médico, la psicoterapia formal ni los servicios de emergencia.

© **Nexus Studios**
