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
});
