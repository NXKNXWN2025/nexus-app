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
    expect(sentBody.bidiGenerateContentSetup.contextWindowCompression).toEqual({ slidingWindow: {} });
    expect(sentBody.bidiGenerateContentSetup.sessionResumption).toEqual({});
    expect(sentBody.bidiGenerateContentSetup.realtimeInputConfig.automaticActivityDetection.silenceDurationMs).toBe(650);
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
    expect(sentBody.bidiGenerateContentSetup.realtimeInputConfig.automaticActivityDetection.silenceDurationMs).toBe(1150);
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
    expect(sentBody.bidiGenerateContentSetup.realtimeInputConfig.automaticActivityDetection.silenceDurationMs).toBe(1800);
    const prompt = sentBody.bidiGenerateContentSetup.systemInstruction.parts[0].text;
    expect(prompt).toContain('Regla de Debate / Escucha Activa ACTIVA');
    expect(prompt).toContain('SIN interrumpirlos');
    expect(prompt).toContain('Ana');
    expect(prompt).toContain('Luis');
  });
});
