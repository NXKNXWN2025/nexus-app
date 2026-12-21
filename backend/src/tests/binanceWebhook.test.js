const request = require('supertest');
const express = require('express');
const paymentController = require('../controllers/PaymentController');
const binanceService = require('../services/BinanceService');
const paymentService = require('../services/PaymentService');

jest.mock('../services/BinanceService');
jest.mock('../services/PaymentService', () => ({
  approvePayment: jest.fn(),
  getPaymentHistory: jest.fn(),
}));

const app = express();
app.post(
  '/api/payments/binance/webhook',
  express.raw({ type: 'application/json' }),
  paymentController.binanceWebhook
);

describe('POST /api/payments/binance/webhook', () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  it('returns 403 if signature is invalid', async () => {
    binanceService.verifyWebhookSignature.mockReturnValue(false);

    const payload = {
      bizType: 'PAY',
      bizStatus: 'PAY_SUCCESS',
      data: JSON.stringify({ merchantTradeNo: 'test-id', transactionId: 'tx-1' }),
    };

    const response = await request(app)
      .post('/api/payments/binance/webhook')
      .set('Content-Type', 'application/json')
      .send(JSON.stringify(payload))
      .set('binancepay-signature', 'invalid');

    expect(response.status).toBe(403);
    expect(paymentService.approvePayment).not.toHaveBeenCalled();
  });

  it('approves payment when signature is valid and status is PAY_SUCCESS', async () => {
    binanceService.verifyWebhookSignature.mockReturnValue(true);
    paymentService.approvePayment.mockResolvedValue({
      ok: true,
      code: 'APPROVED',
      premiumActivated: true,
    });

    const payload = {
      bizType: 'PAY',
      bizStatus: 'PAY_SUCCESS',
      data: JSON.stringify({ merchantTradeNo: 'pay-123', transactionId: 'tx-456' }),
    };

    const response = await request(app)
      .post('/api/payments/binance/webhook')
      .set('Content-Type', 'application/json')
      .send(JSON.stringify(payload))
      .set('binancepay-signature', 'valid-sig');

    expect(response.status).toBe(200);
    expect(paymentService.approvePayment).toHaveBeenCalledWith('pay-123', {
      referenceId: 'tx-456',
    });
  });

  it('does not approve when bizStatus is not PAY_SUCCESS', async () => {
    binanceService.verifyWebhookSignature.mockReturnValue(true);

    const payload = {
      bizType: 'PAY',
      bizStatus: 'PAY_CLOSED',
      data: JSON.stringify({ merchantTradeNo: 'pay-123', transactionId: 'tx-456' }),
    };

    const response = await request(app)
      .post('/api/payments/binance/webhook')
      .set('Content-Type', 'application/json')
      .send(JSON.stringify(payload));

    expect(response.status).toBe(200);
    expect(paymentService.approvePayment).not.toHaveBeenCalled();
  });
});
