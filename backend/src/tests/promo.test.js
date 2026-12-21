'use strict';

process.env.NEXUS_CLIENT_API_KEY = 'test-client-key';

const request = require('supertest');
const { createApp } = require('../app');
const promoService = require('../services/PromoService');

jest.mock('../services/PromoService', () => ({
  redeem: jest.fn(),
}));

const app = createApp();
const CLIENT_KEY = 'test-client-key';

describe('POST /api/payments/promo/redeem', () => {
  beforeEach(() => jest.clearAllMocks());

  it('returns 200 and promo details on successful redeem', async () => {
    promoService.redeem.mockResolvedValue({
      ok: true,
      code: 'REDEEMED',
      durationDays: 3,
      isPromo: true,
      message: '¡Código activo!',
    });

    const response = await request(app)
      .post('/api/payments/promo/redeem')
      .set('X-API-Key', CLIENT_KEY)
      .send({ user_id: 'user-abc', code: 'nexus2042' })
      .expect(200);

    expect(response.body.success).toBe(true);
    expect(response.body.durationDays).toBe(3);
    expect(response.body.isPromo).toBe(true);
    expect(promoService.redeem).toHaveBeenCalledWith('user-abc', 'nexus2042');
  });

  it('returns 409 when code already used', async () => {
    promoService.redeem.mockResolvedValue({
      ok: false,
      code: 'ALREADY_USED',
      message: 'Ya has utilizado este código promocional anteriormente.',
    });

    const response = await request(app)
      .post('/api/payments/promo/redeem')
      .set('X-API-Key', CLIENT_KEY)
      .send({ user_id: 'user-abc', code: 'nexus2042' })
      .expect(409);

    expect(response.body.success).toBe(false);
    expect(response.body.code).toBe('ALREADY_USED');
  });

  it('returns 400 for invalid code', async () => {
    promoService.redeem.mockResolvedValue({
      ok: false,
      code: 'INVALID',
      message: 'Código inválido o no reconocido.',
    });

    const response = await request(app)
      .post('/api/payments/promo/redeem')
      .set('X-API-Key', CLIENT_KEY)
      .send({ user_id: 'user-abc', code: 'fake-code' })
      .expect(400);

    expect(response.body.success).toBe(false);
  });
});

describe('PromoService unit', () => {
  const realPromoService = jest.requireActual('../services/PromoService');

  it('normalizes codes case-insensitively', () => {
    expect(realPromoService.normalizeCode('NEXUS2042')).toBe('nexus2042');
  });

  it('recognizes nexus2042 in catalog', () => {
    const config = realPromoService.getPromoConfig('nexus2042');
    expect(config).not.toBeNull();
    expect(config.durationDays).toBe(3);
    expect(config.type).toBe('promo');
  });
});
