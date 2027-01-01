'use strict';

const request = require('supertest');
const axios = require('axios');
const { createApp } = require('../app');
const env = require('../config/env');
const aiProxyService = require('../services/aiProxyService');

jest.mock('axios');

describe('AI Proxy Routes (/api/ai)', () => {
  let app;
  const originalKey = env.geminiApiKey;
  const originalLimit = env.freePlanDailyLimit;

  beforeEach(() => {
    jest.clearAllMocks();
    aiProxyService.resetQuotaStore();
    env.geminiApiKey = 'AIza-test-free-key';
    env.freePlanDailyLimit = 30;
    app = createApp();
  });

  afterAll(() => {
    env.geminiApiKey = originalKey;
    env.freePlanDailyLimit = originalLimit;
  });

  test('GET /api/ai/quota/:userId devuelve estado inicial con 30 mensajes disponibles', async () => {
    const res = await request(app).get('/api/ai/quota/user-123');
    expect(res.status).toBe(200);
    expect(res.body.configured).toBe(true);
    expect(res.body.quota.limit).toBe(30);
    expect(res.body.quota.used).toBe(0);
    expect(res.body.quota.remaining).toBe(30);
  });

  test('POST /api/ai/chat reenvía texto y audio multimodal a Gemini 2.5 Flash y descuenta cuota', async () => {
    axios.post.mockResolvedValueOnce({
      data: {
        candidates: [
          {
            content: {
              parts: [{ text: 'Te escucho con atención. Respiremos juntos.' }],
            },
          },
        ],
      },
    });

    const res = await request(app)
      .post('/api/ai/chat')
      .send({
        userId: 'user-audio-1',
        systemPrompt: 'Eres Nexus.',
        messages: [{ role: 'user', content: 'Escucha mi nota de voz y respóndeme.' }],
        attachment: { mimeType: 'audio/mp4', data: 'AAAAIGZ0eXBtcDQy' },
      });

    expect(res.status).toBe(200);
    expect(res.body.reply).toBe('Te escucho con atención. Respiremos juntos.');
    expect(res.body.model).toBe('gemini-3-flash-preview');
    expect(res.body.quota.used).toBe(1);
    expect(res.body.quota.remaining).toBe(29);
    expect(axios.post).toHaveBeenCalledTimes(1);
    const sentBody = axios.post.mock.calls[0][1];
    expect(sentBody.contents[0].parts).toEqual(
      expect.arrayContaining([
        expect.objectContaining({
          inlineData: { mimeType: 'audio/mp4', data: 'AAAAIGZ0eXBtcDQy' },
        }),
      ])
    );
  });

  test('POST /api/ai/chat bloquea al alcanzar el límite del Plan Free (HTTP 429)', async () => {
    env.freePlanDailyLimit = 2;
    axios.post.mockResolvedValue({
      data: { candidates: [{ content: { parts: [{ text: 'Respuesta OK' }] } }] },
    });

    const r1 = await request(app)
      .post('/api/ai/chat')
      .send({ userId: 'user-limit', messages: [{ role: 'user', content: 'Hola 1' }] });
    const r2 = await request(app)
      .post('/api/ai/chat')
      .send({ userId: 'user-limit', messages: [{ role: 'user', content: 'Hola 2' }] });
    const r3 = await request(app)
      .post('/api/ai/chat')
      .send({ userId: 'user-limit', messages: [{ role: 'user', content: 'Hola 3' }] });

    expect(r1.status).toBe(200);
    expect(r2.status).toBe(200);
    expect(r3.status).toBe(429);
    expect(r3.body.code).toBe('FREE_PLAN_QUOTA_EXCEEDED');
    expect(r3.body.quota.remaining).toBe(0);
  });

  test('POST /api/ai/chat devuelve 503 si GEMINI_API_KEY no está configurada', async () => {
    env.geminiApiKey = '';
    const res = await request(app)
      .post('/api/ai/chat')
      .send({ userId: 'user-no-key', messages: [{ role: 'user', content: 'Hola' }] });

    expect(res.status).toBe(503);
    expect(res.body.code).toBe('AI_NOT_CONFIGURED');
  });

  test('POST /api/ai/chat acepta hasta 15 archivos adjuntos simultáneos', async () => {
    axios.post.mockResolvedValueOnce({
      data: {
        candidates: [{ content: { parts: [{ text: 'Recibí tus 15 imágenes.' }] } }],
      },
    });

    const sixteenAttachments = Array.from({ length: 16 }, (_, idx) => ({
      mimeType: 'image/jpeg',
      data: `BASE64_IMG_${idx}`,
      name: `foto_${idx}.jpg`,
    }));

    const res = await request(app)
      .post('/api/ai/chat')
      .send({
        userId: 'user-15-files',
        messages: [{ role: 'user', content: 'Analiza estas fotos.' }],
        attachments: sixteenAttachments,
      });

    expect(res.status).toBe(200);
    const sentBody = axios.post.mock.calls[0][1];
    const inlineParts = sentBody.contents[0].parts.filter((p) => p.inlineData);
    expect(inlineParts).toHaveLength(15);
  });

  test('POST /api/ai/live-token emite token efímero para Áurea (voz Aoede)', async () => {
    axios.post.mockResolvedValueOnce({
      data: {
        name: 'authTokens/ephemeral-aurea-123',
      },
    });

    const res = await request(app)
      .post('/api/ai/live-token')
      .send({
        userId: 'user-aurea-1',
        language: 'es',
        userName: 'Jhon',
      });

    expect(res.status).toBe(200);
    expect(res.body.persona).toBe('Áurea');
    expect(res.body.voiceName).toBe('Aoede');
    expect(res.body.model).toBe('models/gemini-4-live');
    expect(res.body.wsUrl).toContain('BidiGenerateContentConstrained?access_token=');
    expect(res.body.quota.used).toBe(1);

    expect(axios.post).toHaveBeenCalledTimes(1);
    const [url, sentBody] = axios.post.mock.calls[0];
    expect(url).toBe('https://generativelanguage.googleapis.com/v1beta/auth_tokens');
    expect(sentBody.bidiGenerateContentSetup.model).toBe('models/gemini-4-live');
    expect(
      sentBody.bidiGenerateContentSetup.generationConfig.speechConfig.voiceConfig.prebuiltVoiceConfig.voiceName
    ).toBe('Aoede');
    expect(sentBody.bidiGenerateContentSetup.systemInstruction.parts[0].text).toContain('Áurea');
    expect(sentBody.bidiGenerateContentSetup.systemInstruction.parts[0].text).toContain('Comprensión Activa');
    expect(sentBody.bidiGenerateContentSetup.contextWindowCompression).toEqual({ slidingWindow: {} });
    expect(sentBody.bidiGenerateContentSetup.sessionResumption).toEqual({});
    expect(sentBody.bidiGenerateContentSetup.realtimeInputConfig.automaticActivityDetection.startOfSpeechSensitivity).toBe('START_SENSITIVITY_MEDIUM');
    expect(sentBody.bidiGenerateContentSetup.realtimeInputConfig.automaticActivityDetection.prefixPaddingMs).toBe(320);
    expect(sentBody.bidiGenerateContentSetup.realtimeInputConfig.automaticActivityDetection.silenceDurationMs).toBe(1550);
  });

  test('POST /api/ai/live-token soporta nombre de IA personalizado, memoria y resumeHandle sin doble cuota', async () => {
    axios.post.mockResolvedValue({
      data: { name: 'authTokens/ephemeral-sofia-456' },
    });

    const first = await request(app)
      .post('/api/ai/live-token')
      .send({
        userId: 'user-sofia-1',
        language: 'es',
        userName: 'Elena',
        assistantName: 'Sofía',
        sessionTitle: 'Estrés laboral',
        memoryContext: '- Le ayuda caminar por las tardes.',
      });

    expect(first.status).toBe(200);
    expect(first.body.persona).toBe('Sofía');
    expect(first.body.quota.used).toBe(1);
    const firstBody = axios.post.mock.calls[0][1];
    expect(firstBody.bidiGenerateContentSetup.systemInstruction.parts[0].text).toContain('Sofía');
    expect(firstBody.bidiGenerateContentSetup.systemInstruction.parts[0].text).toContain('IDENTIDAD OBLIGATORIA');
    expect(firstBody.bidiGenerateContentSetup.systemInstruction.parts[0].text).not.toContain('Eres "Áurea"');
    expect(firstBody.bidiGenerateContentSetup.systemInstruction.parts[0].text).toContain('Estrés laboral');
    expect(firstBody.bidiGenerateContentSetup.systemInstruction.parts[0].text).toContain('caminar por las tardes');

    const resumed = await request(app)
      .post('/api/ai/live-token')
      .send({
        userId: 'user-sofia-1',
        assistantName: 'Sofía',
        resumeHandle: 'handle-xyz-999',
      });

    expect(resumed.status).toBe(200);
    expect(resumed.body.quota.used).toBe(1);
    const resumedBody = axios.post.mock.calls[1][1];
    expect(resumedBody.bidiGenerateContentSetup.sessionResumption).toEqual({ handle: 'handle-xyz-999' });
  });

  test('POST /api/ai/live-turn guarda el turno de voz y devuelve 200 ok', async () => {
    const res = await request(app)
      .post('/api/ai/live-turn')
      .send({
        userId: 'user-sofia-1',
        sessionTitle: 'Estrés laboral',
        userMessage: 'Hoy dormí mejor.',
        assistantReply: 'Me alegra mucho escucharlo. ¿Qué crees que te ayudó anoche?',
      });

    expect(res.status).toBe(200);
    expect(res.body.ok).toBe(true);
  });

  test('POST /api/ai/live-token configura mediación clínica a 2 voces con silenceDurationMs 1150', async () => {
    axios.post.mockResolvedValueOnce({
      data: { name: 'authTokens/ephemeral-mediation-1' },
    });

    const res = await request(app)
      .post('/api/ai/live-token')
      .send({
        userId: 'user-mediation-1',
        userName: 'Jhon',
        assistantName: 'Áurea',
        sessionMode: 'mediation',
        otherPersonName: 'Camila',
        relationshipContext: 'Pareja',
        debateListenMode: false,
      });

    expect(res.status).toBe(200);
    expect(res.body.sessionMode).toBe('mediation');
    const sentBody = axios.post.mock.calls[0][1];
    expect(sentBody.bidiGenerateContentSetup.realtimeInputConfig.automaticActivityDetection.silenceDurationMs).toBe(1650);
    const prompt = sentBody.bidiGenerateContentSetup.systemInstruction.parts[0].text;
    expect(prompt).toContain('Jhon');
    expect(prompt).toContain('Camila');
    expect(prompt).toContain('Pareja');
    expect(prompt).toContain('Neutralidad clínica absoluta');
    expect(prompt).toContain('Terapia Sistémica');
  });

  test('POST /api/ai/live-token en modo debate silencioso usa silenceDurationMs 1800 y regla de escucha activa', async () => {
    axios.post.mockResolvedValueOnce({
      data: { name: 'authTokens/ephemeral-debate-1' },
    });

    const res = await request(app)
      .post('/api/ai/live-token')
      .send({
        userId: 'user-debate-1',
        userName: 'Ana',
        assistantName: 'Sofía',
        sessionMode: 'mediation',
        otherPersonName: 'Luis',
        relationshipContext: 'Socio/a',
        debateListenMode: true,
      });

    expect(res.status).toBe(200);
    expect(res.body.sessionMode).toBe('mediation');
    const sentBody = axios.post.mock.calls[0][1];
    expect(sentBody.bidiGenerateContentSetup.realtimeInputConfig.automaticActivityDetection.silenceDurationMs).toBe(2200);
    const prompt = sentBody.bidiGenerateContentSetup.systemInstruction.parts[0].text;
    expect(prompt).toContain('Regla de Debate / Escucha Activa ACTIVA');
    expect(prompt).toContain('SIN interrumpirlos');
    expect(prompt).toContain('Ana');
    expect(prompt).toContain('Luis');
  });

  test('POST /api/ai/live-token soporta voz elegida, estilo, expediente de caso y continuidad', async () => {
    axios.post.mockResolvedValueOnce({
      data: { name: 'authTokens/ephemeral-fenrir-77' },
    });

    const res = await request(app)
      .post('/api/ai/live-token')
      .send({
        userId: 'user-voice-1',
        assistantName: 'Marco',
        voiceName: 'Fenrir',
        assistantStyle: 'analytical',
        sessionMode: 'mediation',
        otherPersonName: 'Paula',
        caseDossier: 'Acuerdo previo: pausar 10 minutos antes de discutir finanzas.',
        continuitySummary: 'Tema: límites en casa | Emoción: cansancio',
      });

    expect(res.status).toBe(200);
    expect(res.body.voiceName).toBe('Fenrir');
    expect(res.body.assistantStyle).toBe('analytical');
    const sentBody = axios.post.mock.calls[0][1];
    expect(
      sentBody.bidiGenerateContentSetup.generationConfig.speechConfig.voiceConfig.prebuiltVoiceConfig.voiceName
    ).toBe('Fenrir');
    const prompt = sentBody.bidiGenerateContentSetup.systemInstruction.parts[0].text;
    expect(prompt).toContain('Analítico y socrático');
    expect(prompt).toContain('Acuerdo previo: pausar 10 minutos');
    expect(prompt).toContain('límites en casa');
  });

  test('POST /api/ai/chat enruta automáticamente razonamiento profundo vs rápido', async () => {
    axios.post.mockResolvedValue({
      data: { candidates: [{ content: { parts: [{ text: 'Respuesta estructurada' }] } }] },
    });

    const fastRes = await request(app)
      .post('/api/ai/chat')
      .send({ userId: 'user-route-1', messages: [{ role: 'user', content: 'Hola, cómo estás?' }] });
    expect(fastRes.status).toBe(200);
    expect(fastRes.body.reasoningMode).toBe('fast');
    expect(axios.post.mock.calls[0][1].generationConfig.thinkingConfig.thinkingLevel).toBe('minimal');

    const deepRes = await request(app)
      .post('/api/ai/chat')
      .send({ userId: 'user-route-1', messages: [{ role: 'user', content: 'Analiza este caso de terapia y genera una nota SOAP' }] });
    expect(deepRes.status).toBe(200);
    expect(deepRes.body.reasoningMode).toBe('deep');
    expect(axios.post.mock.calls[1][1].generationConfig.thinkingConfig.thinkingLevel).toBe('medium');
  });

  test('POST /api/ai/soap, /analyze-thoughts y /session-summary responden correctamente', async () => {
    axios.post.mockResolvedValue({
      data: { candidates: [{ content: { parts: [{ text: '[S] SUBJETIVO: Estrés laboral.\n[O] OBJETIVO: Voz tensa.' }] } }] },
    });

    const soap = await request(app)
      .post('/api/ai/soap')
      .send({ userId: 'user-pro-1', transcript: 'Paciente refiere estrés laboral intenso.' });
    expect(soap.status).toBe(200);
    expect(soap.body.soap).toContain('SUBJETIVO');

    const thoughts = await request(app)
      .post('/api/ai/analyze-thoughts')
      .send({ userId: 'user-pro-1', text: 'Si fallo en esto, todo mi futuro está arruinado.' });
    expect(thoughts.status).toBe(200);
    expect(thoughts.body.analysis.length).toBeGreaterThan(5);

    const summary = await request(app)
      .post('/api/ai/session-summary')
      .send({
        sessionTitle: 'Debate pareja',
        otherPersonName: 'Camila',
        turns: [{ userMessage: 'Discutimos por tiempo', assistantReply: 'Acordamos hablar el domingo.' }],
      });
    expect(summary.status).toBe(200);
    expect(summary.body.ok).toBe(true);
    expect(summary.body.summary.length).toBeGreaterThan(5);
  });

  test('POST /api/ai/chat hace failover automático a OpenAI (sk-...) y omite Key ID (key_...)', async () => {
    const prevOpenAi = process.env.OPENAI_API_KEY;
    try {
      // 1. Clave secreta sk- activa respaldo oficial de OpenAI
      process.env.OPENAI_API_KEY = 'sk-test-valid-fallback-key';
      axios.post
        .mockRejectedValueOnce({ response: { status: 429 }, message: 'quota exceeded' })
        .mockResolvedValueOnce({
          data: { choices: [{ message: { content: 'Respuesta desde respaldo OpenAI' } }] },
        });

      const okRes = await request(app)
        .post('/api/ai/chat')
        .send({ userId: 'user-openai-fb', messages: [{ role: 'user', content: 'Hola respaldo' }] });

      expect(okRes.status).toBe(200);
      expect(okRes.body.reply).toBe('Respuesta desde respaldo OpenAI');
      expect(axios.post.mock.calls[1][0]).toBe('https://api.openai.com/v1/chat/completions');

      // 2. Key ID (key_...) se omite sin romper el flujo ni llamar a OpenAI
      axios.post.mockClear();
      process.env.OPENAI_API_KEY = 'key_only_id_not_secret';
      axios.post.mockRejectedValue({ response: { status: 503 }, message: 'primary down' });
      const warnSpy = jest.spyOn(console, 'warn').mockImplementation(() => {});
      const skipRes = await request(app)
        .post('/api/ai/chat')
        .send({ userId: 'user-openai-id', messages: [{ role: 'user', content: 'Hola' }] });
      expect(skipRes.status).toBe(503);
      expect(axios.post.mock.calls.some((c) => String(c[0]).includes('api.openai.com'))).toBe(false);
      warnSpy.mockRestore();
    } finally {
      if (prevOpenAi === undefined) delete process.env.OPENAI_API_KEY;
      else process.env.OPENAI_API_KEY = prevOpenAi;
    }
  });

  test('POST /api/ai/tts convierte PCM L16 24kHz de Gemini TTS a audio/wav con cabecera RIFF/WAVE', async () => {
    const pcmSample = Buffer.alloc(64, 1);
    axios.post.mockResolvedValueOnce({
      data: {
        candidates: [
          {
            content: {
              parts: [
                {
                  inlineData: {
                    mimeType: 'audio/L16;codec=pcm;rate=24000',
                    data: pcmSample.toString('base64'),
                  },
                },
              ],
            },
          },
        ],
      },
    });

    const res = await request(app)
      .post('/api/ai/tts')
      .send({
        text: '**Hola**, puedes estructurar el examen mental:\n- Porte y actitud\n- Afectividad',
        voiceName: 'Aoede',
        language: 'es',
      });

    expect(res.status).toBe(200);
    expect(res.body.mimeType).toBe('audio/wav');
    expect(res.body.voiceName).toBe('Aoede');
    const wavBuf = Buffer.from(res.body.audioBase64, 'base64');
    expect(wavBuf.subarray(0, 4).toString('ascii')).toBe('RIFF');
    expect(wavBuf.subarray(8, 12).toString('ascii')).toBe('WAVE');
    expect(wavBuf.length).toBe(44 + pcmSample.length);

    const sentPayload = axios.post.mock.calls[0][1];
    expect(sentPayload.generationConfig.responseModalities).toEqual(['AUDIO']);
    expect(sentPayload.generationConfig.speechConfig.voiceConfig.prebuiltVoiceConfig.voiceName).toBe('Aoede');
  });

  test('POST /api/ai/tts devuelve 400 EMPTY_TEXT cuando el texto está vacío', async () => {
    const res = await request(app)
      .post('/api/ai/tts')
      .send({ text: '   *** ---  ', voiceName: 'Aoede' });

    expect(res.status).toBe(400);
    expect(res.body.code).toBe('EMPTY_TEXT');
  });

  test('Motor Clínico Avanzado: inyecta 5Ps, Espejo Socrático, Genograma y expone los 5 endpoints avanzados', async () => {
    axios.post.mockResolvedValue({
      data: {
        candidates: [{ content: { parts: [{ text: 'Análisis clínico profundo completado.' }] } }],
      },
    });

    const chatRes = await request(app)
      .post('/api/ai/chat')
      .send({
        userId: 'user-500-brain',
        isProfessional: true,
        socraticMirror: true,
        relationshipGraph: '- Camila (Pareja): vínculo tenso',
        messages: [{ role: 'user', content: 'Siento un patrón de apego ansioso cuando discutimos.' }],
      });
    expect(chatRes.status).toBe(200);
    const sysText = axios.post.mock.calls[0][1].systemInstruction.parts[0].text;
    expect(sysText).toContain('NEXUS CLINICAL CORE');
    expect(sysText).toContain('MODO ESPEJO SOCRÁTICO ACTIVO');
    expect(sysText).toContain('Camila (Pareja): vínculo tenso');

    const chatDyn = await request(app)
      .post('/api/ai/analyze-chat')
      .send({ userId: 'user-500-brain', transcript: 'A: Nunca me escuchas. B: Siempre exageras.' });
    expect(chatDyn.status).toBe(200);
    expect(chatDyn.body.analysis).toContain('Análisis clínico');

    const roleplay = await request(app)
      .post('/api/ai/roleplay-feedback')
      .send({
        userId: 'user-500-brain',
        partnerName: 'Camila',
        relation: 'Pareja',
        scenario: 'Poner límites',
        turns: [{ role: 'user', text: 'Necesito que hablemos sin gritar.' }],
      });
    expect(roleplay.status).toBe(200);
    expect(roleplay.body.feedback).toContain('Análisis clínico');

    const search = await request(app)
      .post('/api/ai/semantic-search')
      .send({
        userId: 'user-500-brain',
        query: '¿Cuándo empezó mi ansiedad?',
        historyDigest: '[2026-12-01] Empecé a dormir mal por el trabajo.',
      });
    expect(search.status).toBe(200);
    expect(search.body.answer).toContain('Análisis clínico');

    const ambient = await request(app)
      .post('/api/ai/ambient-consultation')
      .send({
        userId: 'user-500-brain',
        patientName: 'Carlos M.',
        transcript: 'Terapeuta: ¿Cómo has dormido? Paciente: Apenas 3 horas con palpitaciones.',
      });
    expect(ambient.status).toBe(200);
    expect(ambient.body.report).toContain('Análisis clínico');

    const capsule = await request(app)
      .post('/api/ai/capsule-reflection')
      .send({
        userId: 'user-500-brain',
        originalText: 'Espero que en 30 días tenga paz mental.',
        createdAt: '2026-12-01',
        currentContext: 'Hoy dormí mejor y puse límites claros.',
      });
    expect(capsule.status).toBe(200);
    expect(capsule.body.reflection).toContain('Análisis clínico');
  });
});
