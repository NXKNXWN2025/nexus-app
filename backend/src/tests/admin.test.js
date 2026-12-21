'use strict';

process.env.NEXUS_ADMIN_API_KEY = 'test-admin-key';

const request = require('supertest');
const { createApp } = require('../app');
const paymentService = require('../services/PaymentService');

jest.mock('../services/PaymentService', () => ({
  getPendingPayments: jest.fn(),
  approvePayment: jest.fn(),
  rejectPayment: jest.fn(),
  formatPayment: jest.fn((p) => p),
}));

const app = createApp();
const ADMIN_KEY = 'test-admin-key';

describe('Admin payment routes', () => {
  beforeEach(() => jest.clearAllMocks());

  it('lists pending payments', async () => {
    paymentService.getPendingPayments.mockResolvedValue([
      { id: 'pay-1', user_id: 'user-1', status: 'PENDING', amount: 10 },
    ]);

    const response = await request(app)
      .get('/api/admin/payments/pending')
      .set('X-API-Key', ADMIN_KEY)
      .expect(200);

    expect(response.body.success).toBe(true);
    expect(response.body.payments).toHaveLength(1);
  });

  it('approves a payment', async () => {
    paymentService.approvePayment.mockResolvedValue({
      ok: true,
      code: 'APPROVED',
      premiumActivated: true,
      payment: { id: 'pay-1', status: 'APPROVED' },
    });

    const response = await request(app)
      .post('/api/admin/payments/pay-1/approve')
      .set('X-API-Key', ADMIN_KEY)
      .expect(200);

    expect(response.body.success).toBe(true);
    expect(response.body.premiumActivated).toBe(true);
    expect(paymentService.approvePayment).toHaveBeenCalledWith('pay-1');
  });

  it('returns 409 when payment cannot be approved', async () => {
    paymentService.approvePayment.mockResolvedValue({
      ok: false,
      code: 'NOT_PENDING',
      message: 'Pago ya procesado',
    });

    const response = await request(app)
      .post('/api/admin/payments/pay-1/approve')
      .set('X-API-Key', ADMIN_KEY)
      .expect(409);

    expect(response.body.success).toBe(false);
  });

  it('rejects a payment', async () => {
    paymentService.rejectPayment.mockResolvedValue({
      ok: true,
      code: 'REJECTED',
      payment: { id: 'pay-1', status: 'REJECTED' },
    });

    const response = await request(app)
      .post('/api/admin/payments/pay-1/reject')
      .set('X-API-Key', ADMIN_KEY)
      .expect(200);

    expect(response.body.success).toBe(true);
    expect(paymentService.rejectPayment).toHaveBeenCalledWith('pay-1');
  });
});
