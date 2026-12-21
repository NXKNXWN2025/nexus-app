'use strict';

const express = require('express');
const paymentController = require('../controllers/PaymentController');
const promoController = require('../controllers/PromoController');
const { requireClientAuth } = require('../middleware/auth');
const { strictLimiter, webhookLimiter } = require('../middleware/rateLimit');
const {
  validationMiddleware,
  validateCreateBinancePayment,
  validateManualPaymentReport,
  validatePagoMovilC2P,
  validatePromoRedeem,
} = require('../middleware/validate');

const router = express.Router();

router.post(
  '/binance/create',
  strictLimiter,
  requireClientAuth,
  validationMiddleware(validateCreateBinancePayment),
  paymentController.createBinancePayment
);

router.post(
  '/manual/report',
  strictLimiter,
  requireClientAuth,
  validationMiddleware(validateManualPaymentReport),
  paymentController.reportManualPayment
);

router.get(
  '/history/:user_id',
  requireClientAuth,
  paymentController.getPaymentHistory
);

router.get(
  '/subscription/:user_id',
  paymentController.getSubscriptionStatus
);

router.post(
  '/promo/redeem',
  strictLimiter,
  requireClientAuth,
  validationMiddleware(validatePromoRedeem),
  promoController.redeem
);

router.post(
  '/pagomovil/c2p',
  strictLimiter,
  requireClientAuth,
  validationMiddleware(validatePagoMovilC2P),
  paymentController.processPagoMovil
);

module.exports = router;
module.exports.binanceWebhookHandler = [
  webhookLimiter,
  paymentController.binanceWebhook,
];
