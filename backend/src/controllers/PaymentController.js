'use strict';

const { PrismaClient } = require('@prisma/client');
const { v4: uuidv4 } = require('uuid');
const binanceService = require('../services/BinanceService');
const pagoMovilService = require('../services/PagoMovilService');
const paymentService = require('../services/PaymentService');
const emailParserService = require('../services/EmailParserService');
const emailNotificationService = require('../services/EmailNotificationService');
const env = require('../config/env');
const { sanitizeUserId } = require('../middleware/validate');

const prisma = new PrismaClient();

class PaymentController {
  async createBinancePayment(req, res) {
    try {
      const { user_id, amount } = req.validated;

      const payment = await prisma.payment.create({
        data: {
          user_id,
          amount,
          currency: 'USDT',
          payment_method: 'BINANCE_PAY',
          status: 'PENDING',
        },
      });

      const binanceRes = await binanceService.createOrder(
        payment.id,
        amount.toString(),
        `Nexus Premium - ${user_id}`
      );

      res.status(200).json({
        success: true,
        checkoutUrl: binanceRes.checkoutUrl,
        qrcodeLink: binanceRes.qrcodeLink,
        paymentId: payment.id,
      });
    } catch (error) {
      console.error('[Payment] createBinancePayment:', error);
      res.status(500).json({ success: false, error: 'Error al crear orden Binance' });
    }
  }

  async binanceWebhook(req, res) {
    try {
      const rawBody = Buffer.isBuffer(req.body)
        ? req.body.toString('utf8')
        : JSON.stringify(req.body);

      const isValid = binanceService.verifyWebhookSignature(req.headers, rawBody);
      if (!isValid) {
        return res.status(403).json({ returnCode: 'FAIL', returnMessage: 'Invalid signature' });
      }

      const payload = JSON.parse(rawBody);

      if (payload.bizType === 'PAY' && payload.bizStatus === 'PAY_SUCCESS') {
        const payloadData = JSON.parse(payload.data);
        const paymentId = payloadData.merchantTradeNo;
        const binanceTxId = payloadData.transactionId;

        const result = await paymentService.approvePayment(paymentId, {
          referenceId: binanceTxId,
        });

        if (result.ok && result.code === 'APPROVED') {
          console.log(`[Binance] Pago ${paymentId} aprobado. Premium: ${result.premiumActivated}`);
        }
      }

      res.status(200).json({ returnCode: 'SUCCESS', returnMessage: null });
    } catch (error) {
      console.error('[Payment] binanceWebhook:', error);
      res.status(500).json({ returnCode: 'FAIL', returnMessage: 'Internal Server Error' });
    }
  }

  async reportManualPayment(req, res) {
    try {
      const { user_id, amount, reference, phone, bank, payment_method, receipt_img } = req.validated;
      const normalizedUserId = user_id.trim().toLowerCase();

      const isBinance = payment_method === 'BINANCE_PAY';
      if (isBinance && Number(amount) < (env.binancePlanAmountUsdt || 20) - 0.05) {
        return res.status(400).json({
          success: false,
          code: 'INVALID_AMOUNT',
          error: `El monto mínimo para Binance Pay es ${env.binancePlanAmountUsdt || 20} USDT.`,
        });
      }
      if (!isBinance && Number(amount) < (env.minPagoMovilBsAmount || 100)) {
        return res.status(400).json({
          success: false,
          code: 'INVALID_AMOUNT',
          error: `El monto mínimo para Pago Móvil es ${env.minPagoMovilBsAmount || 100} Bs.`,
        });
      }

      const payment = await prisma.payment.create({
        data: {
          user_id: normalizedUserId,
          amount,
          currency: isBinance ? 'USDT' : 'VES',
          payment_method: payment_method || 'PAGOMOVIL_MANUAL',
          status: 'PENDING',
          reference_id: reference,
        },
      });

      if (receipt_img) {
        console.log(`[Payment] Comprobante recibido para pago ${payment.id} (${receipt_img.length} chars)`);
      }

      // Cruce bidireccional: si el correo de Bancaribe ya llegó en las últimas 24 h, aprobar al instante
      if (!isBinance && reference) {
        const matchedEmail = emailParserService.consumeMatchingRecentEmail(reference, amount);
        if (matchedEmail) {
          const approved = await paymentService.approvePayment(payment.id, {
            referenceId: matchedEmail.reference,
          });
          if (approved.ok) {
            return res.status(200).json({
              success: true,
              status: 'SUCCESS',
              autoApproved: Boolean(approved.premiumActivated),
              premiumActivated: approved.premiumActivated,
              message: 'Pago validado automáticamente. Plan Profesional activado.',
              paymentId: payment.id,
            });
          }
        }
      }

      const maskedPhone = phone ? `***${String(phone).slice(-4)}` : 'n/a';
      console.log(
        `[Payment] Pago manual reportado: id=${payment.id} ref=${reference} phone=${maskedPhone} bank=${bank}`
      );

      emailNotificationService.notifyOwnerPaymentReported(payment).catch(() => {});

      res.status(200).json({
        success: true,
        message: 'Pago reportado. Será verificado automáticamente o por un administrador.',
        paymentId: payment.id,
      });
    } catch (error) {
      if (error && error.code === 'P2002') {
        return res.status(409).json({
          success: false,
          code: 'DUPLICATE_REFERENCE',
          error: 'Esta referencia de pago ya fue registrada anteriormente.',
        });
      }
      console.error('[Payment] reportManualPayment:', error);
      res.status(500).json({ success: false, error: 'Error interno del servidor' });
    }
  }

  async getPaymentHistory(req, res) {
    try {
      const userId = sanitizeUserId(req.params.user_id);
      if (!userId) {
        return res.status(400).json({ success: false, error: 'user_id inválido' });
      }

      const history = await paymentService.getPaymentHistory(userId);
      res.status(200).json({ success: true, history });
    } catch (error) {
      console.error('[Payment] getPaymentHistory:', error);
      res.status(500).json({ success: false, error: 'Error al obtener historial' });
    }
  }

  async getSubscriptionStatus(req, res) {
    try {
      const rawUserId = sanitizeUserId(req.params.user_id);
      if (!rawUserId) {
        return res.status(400).json({ success: false, error: 'user_id inválido' });
      }
      const userId = rawUserId.toLowerCase();

      let sub = await prisma.userSubscription.findUnique({
        where: { user_id: userId },
      });
      if (!sub && rawUserId !== userId) {
        sub = await prisma.userSubscription.findUnique({
          where: { user_id: rawUserId },
        });
      }

      const now = new Date();
      const isActive = Boolean(
        sub &&
          sub.is_active &&
          (!sub.expires_at || new Date(sub.expires_at).getTime() > now.getTime())
      );

      const remainingDays =
        isActive && sub?.expires_at
          ? Math.max(1, Math.ceil((new Date(sub.expires_at).getTime() - now.getTime()) / (24 * 60 * 60 * 1000)))
          : isActive
            ? 30
            : 0;

      res.status(200).json({
        success: true,
        userId,
        isPremium: isActive,
        plan: isActive ? sub.plan || 'DELUXE' : 'FREE',
        expiresAt: sub?.expires_at || null,
        remainingDays,
      });
    } catch (error) {
      console.error('[Payment] getSubscriptionStatus:', error);
      res.status(500).json({ success: false, error: 'Error al consultar suscripción' });
    }
  }

  async processPagoMovil(req, res) {
    try {
      const { user_id, id_document, phone_number, bank_code, otp, amount } = req.validated;

      const payment = await prisma.payment.create({
        data: {
          user_id,
          amount,
          currency: 'VES',
          payment_method: 'PAGO_MOVIL_C2P',
          status: 'PENDING',
        },
      });

      const result = await pagoMovilService.processC2P({
        id_document,
        phone_number,
        bank_code,
        otp,
        amount,
        merchantTradeNo: payment.id,
      });

      if (result.success) {
        const approval = await paymentService.approvePayment(payment.id, {
          referenceId: result.referenceId,
        });

        return res.status(200).json({
          success: true,
          reference: result.referenceId,
          message: 'Transacción procesada y aprobada',
          premiumActivated: approval.premiumActivated,
        });
      }

      await prisma.payment.update({
        where: { id: payment.id },
        data: { status: 'FAILED' },
      });

      return res.status(400).json({
        success: false,
        error: result.error,
        code: result.code,
      });
    } catch (error) {
      console.error('[Payment] processPagoMovil:', error);
      res.status(500).json({ success: false, error: 'Error interno procesando C2P' });
    }
  }
}

module.exports = new PaymentController();
