'use strict';

process.env.NEXUS_CLIENT_API_KEY = 'test-client-key';
process.env.NEXUS_ADMIN_API_KEY = 'test-admin-key';

const request = require('supertest');
const { createApp } = require('../app');

const app = createApp();
const CLIENT_KEY = 'test-client-key';
const ADMIN_KEY = 'test-admin-key';

describe('API authentication', () => {
  it('returns 401 without X-API-Key on protected client route', async () => {
    const response = await request(app)
      .get('/api/payments/history/user123')
      .expect(401);

    expect(response.body.success).toBe(false);
  });

  it('returns 401 with wrong client key', async () => {
    const response = await request(app)
      .get('/api/payments/history/user123')
      .set('X-API-Key', 'wrong-key')
      .expect(401);

    expect(response.body.success).toBe(false);
  });

  it('returns 401 without admin key on admin route', async () => {
    const response = await request(app)
      .get('/api/admin/payments/pending')
      .expect(401);

    expect(response.body.success).toBe(false);
  });

  it('allows admin health with valid admin key', async () => {
    const response = await request(app)
      .get('/api/admin/health')
      .set('X-API-Key', ADMIN_KEY)
      .expect(200);

    expect(response.body.success).toBe(true);
    expect(response.body.role).toBe('admin');
  });

  it('rejects client key on admin route', async () => {
    const response = await request(app)
      .get('/api/admin/health')
      .set('X-API-Key', CLIENT_KEY)
      .expect(401);

    expect(response.body.success).toBe(false);
  });
});

describe('Input validation', () => {
  it('returns 400 for invalid manual payment payload', async () => {
    const response = await request(app)
      .post('/api/payments/manual/report')
      .set('X-API-Key', CLIENT_KEY)
      .send({ user_id: '', amount: -1, reference: 'abc' })
      .expect(400);

    expect(response.body.success).toBe(false);
  });

  it('returns 400 for invalid promo redeem payload', async () => {
    const response = await request(app)
      .post('/api/payments/promo/redeem')
      .set('X-API-Key', CLIENT_KEY)
      .send({ user_id: '', code: '' })
      .expect(400);

    expect(response.body.success).toBe(false);
  });
});

describe('Public routes', () => {
  it('health check does not require auth', async () => {
    const response = await request(app).get('/health').expect(200);
    expect(response.body.status).toBe('OK');
  });
});
