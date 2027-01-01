'use strict';

process.env.NEXUS_CLIENT_API_KEY = 'test-client-key';
process.env.NEXUS_ADMIN_API_KEY = 'test-admin-key';

const request = require('supertest');
const { createApp } = require('../app');
const authRoutes = require('../routes/authRoutes');
const telemetryRoutes = require('../routes/telemetryRoutes');
const notificationRoutes = require('../routes/notificationRoutes');
const aiProxyService = require('../services/aiProxyService');

const ADMIN_KEY = 'test-admin-key';

describe('Platform features (version, telemetry, notifications, account, live vision)', () => {
  let app;

  beforeEach(() => {
    authRoutes.resetEmailOtpStore();
    telemetryRoutes.resetCrashStore();
    notificationRoutes.resetNotificationStores();
    app = createApp();
  });

  test('GET /api/app/version returns version metadata with forceUpdate and repoUrl', async () => {
    const res = await request(app).get('/api/app/version').expect(200);
    expect(res.body.success).toBe(true);
    expect(typeof res.body.latestVersion).toBe('string');
    expect(typeof res.body.androidUrl).toBe('string');
    expect(typeof res.body.iosUrl).toBe('string');
    expect(res.body.forceUpdate).toBe(true);
    expect(res.body.repoUrl).toContain('github.com');
  });

  test('PromoService normalizes user IDs and device keys for strict single-use', () => {
    const promoService = require('../services/PromoService');
    expect(promoService.normalizeUserId('  User@Test.COM  ')).toBe('user@test.com');
    expect(promoService.normalizeDeviceKey('ABC-123')).toBe('device:abc-123');
    expect(promoService.normalizeDeviceKey('device:XYZ-9')).toBe('device:xyz-9');
    expect(promoService.normalizeDeviceKey('')).toBeNull();
  });

  test('POST /api/telemetry/crash redacts PII/tokens and GET requires admin key', async () => {
    const postRes = await request(app)
      .post('/api/telemetry/crash')
      .send({
        platform: 'ios',
        appVersion: '1.0.1',
        osVersion: 'iOS 18',
        screen: 'LiveVoice',
        errorType: 'NSException',
        message: 'Crash for user alice@example.com with Bearer secret_token_12345',
        stack: 'at frame1 sk-proj1234567890abcdef',
      })
      .expect(201);

    expect(postRes.body.success).toBe(true);
    expect(postRes.body.id).toBeTruthy();

    await request(app).get('/api/telemetry/crashes').expect(401);

    const listRes = await request(app)
      .get('/api/telemetry/crashes')
      .set('X-API-Key', ADMIN_KEY)
      .expect(200);

    expect(listRes.body.count).toBe(1);
    const saved = listRes.body.crashes[0];
    expect(saved.message).not.toContain('alice@example.com');
    expect(saved.message).toContain('[EMAIL_REDACTED]');
    expect(saved.message).not.toContain('secret_token_12345');
    expect(saved.stack).not.toContain('sk-proj1234567890abcdef');
  });

  test('POST /api/notifications/device-token validates and registers; GET returns list', async () => {
    await request(app)
      .post('/api/notifications/device-token')
      .send({ userId: '', token: '' })
      .expect(400);

    const regRes = await request(app)
      .post('/api/notifications/device-token')
      .send({ userId: 'u-1', platform: 'android', token: 'fcm-token-abc' })
      .expect(200);
    expect(regRes.body.registered).toBe(true);

    const pollRes = await request(app).get('/api/notifications/u-1').expect(200);
    expect(pollRes.body.success).toBe(true);
    expect(Array.isArray(pollRes.body.notifications)).toBe(true);
  });

  test('Email OTP verification flow works end-to-end', async () => {
    const reqRes = await request(app)
      .post('/api/auth/verify-email/request')
      .send({ email: 'testuser@example.com' })
      .expect(200);

    expect(reqRes.body.success).toBe(true);
    const code = reqRes.body.verificationCodeHint;
    expect(code).toMatch(/^\d{6}$/);

    await request(app)
      .post('/api/auth/verify-email/confirm')
      .send({ email: 'testuser@example.com', code: '000000' })
      .expect(400);

    const okRes = await request(app)
      .post('/api/auth/verify-email/confirm')
      .send({ email: 'testuser@example.com', code })
      .expect(200);

    expect(okRes.body.emailVerified).toBe(true);
  });

  test('DELETE /api/auth/account rejects unauthenticated requests and succeeds with valid Bearer token', async () => {
    await request(app).delete('/api/auth/account').expect(401);

    const token = authRoutes.signToken({ sub: 'temp-user-id', email: 'delete@example.com' });
    const delRes = await request(app)
      .delete('/api/auth/account')
      .set('Authorization', `Bearer ${token}`)
      .expect(200);

    expect(delRes.body.success).toBe(true);
    expect(delRes.body.deleted).toBe(true);
  });

  test('buildLiveSystemPrompt includes optional emotional & gesture camera guidance', () => {
    const offPrompt = aiProxyService.buildLiveSystemPrompt({
      assistantName: 'Luna',
      language: 'es',
      visionEnabled: false,
    });
    expect(offPrompt).toContain('Luna');
    expect(offPrompt).toContain('Observación Emocional y de Gestos');
    expect(offPrompt).toContain('cámara opcional');

    const onPrompt = aiProxyService.buildLiveSystemPrompt({
      assistantName: 'Luna',
      language: 'es',
      visionEnabled: true,
    });
    expect(onPrompt).toContain('ACTIVA ahora');
    expect(onPrompt).toContain('expresiones faciales');
  });

  test('Security headers are present on /health', async () => {
    const res = await request(app).get('/health').expect(200);
    expect(res.headers['x-content-type-options']).toBe('nosniff');
    expect(res.headers['x-frame-options']).toBe('DENY');
    expect(res.headers['strict-transport-security']).toContain('max-age=31536000');
  });

  test('PUT /api/backup/:userId rejects payloads larger than 5 MB with 413', async () => {
    const huge = 'a'.repeat(5 * 1024 * 1024 + 10);
    await request(app)
      .put('/api/backup/oversized-user')
      .send({ payload: huge })
      .expect(413);
  });

  test('OTP verification invalidates code after 5 failed attempts', async () => {
    const reqRes = await request(app)
      .post('/api/auth/verify-email/request')
      .send({ email: 'bruteforce@example.com' })
      .expect(200);
    const validCode = reqRes.body.verificationCodeHint;
    const wrongCode = validCode === '000000' ? '111111' : '000000';

    for (let i = 0; i < 4; i++) {
      await request(app)
        .post('/api/auth/verify-email/confirm')
        .send({ email: 'bruteforce@example.com', code: wrongCode })
        .expect(400);
    }

    await request(app)
      .post('/api/auth/verify-email/confirm')
      .send({ email: 'bruteforce@example.com', code: wrongCode })
      .expect(429);

    await request(app)
      .post('/api/auth/verify-email/confirm')
      .send({ email: 'bruteforce@example.com', code: validCode })
      .expect(404);
  });

  test('POST /api/payments/manual/report rejects underpaid Binance and Pago Móvil amounts with 400', async () => {
    await request(app)
      .post('/api/payments/manual/report')
      .send({
        user_id: 'buyer@example.com',
        amount: 0.01,
        reference: 'BIN123456',
        payment_method: 'BINANCE_PAY',
      })
      .expect(400);

    await request(app)
      .post('/api/payments/manual/report')
      .send({
        user_id: 'buyer@example.com',
        amount: 5,
        reference: '74393870',
        payment_method: 'PAGOMOVIL_MANUAL',
      })
      .expect(400);
  });

  test('EmailNotificationService handles unconfigured state safely without throwing', async () => {
    const emailNotify = require('../services/EmailNotificationService');
    const prevKey = process.env.RESEND_API_KEY;
    delete process.env.RESEND_API_KEY;
    const res = await emailNotify.sendEmail({
      to: 'test@example.com',
      subject: 'Prueba',
      text: 'Hola',
    });
    expect(res.ok).toBe(false);
    if (prevKey) process.env.RESEND_API_KEY = prevKey;
  });
});
