'use strict';

const crypto = require('crypto');
const axios = require('axios');
const { PrismaClient } = require('@prisma/client');
const env = require('../config/env');
const paymentService = require('./PaymentService');

const prisma = new PrismaClient();

/**
 * Verificador automático para cuentas de Binance Pay PERSONAL (sin Merchant).
 * Usa una API Key de Binance con permiso SOLO LECTURA ("Enable Reading")
 * contra el endpoint oficial GET /sapi/v1/pay/transactions.
 *
 * Cada 60 segundos busca pagos PENDING de tipo BINANCE_PAY en la base de datos
 * y, si encuentra el Order ID / TXID con monto >= esperado, aprueba el pago
 * y activa el Plan Deluxe automáticamente.
 */
class BinancePersonalService {
  constructor() {
    this.baseUrl = 'https://api.binance.com';
    this.timer = null;
    this.isChecking = false;
  }

  isConfigured() {
    return Boolean((env.binanceApiKey || '').trim() && (env.binanceSecretKey || '').trim());
  }

  signQuery(queryString) {
    return crypto
      .createHmac('sha256', env.binanceSecretKey)
      .update(queryString)
      .digest('hex');
  }

  async fetchRecentPayTransactions(limit = 50) {
    const timestamp = Date.now();
    const query = `limit=${limit}&timestamp=${timestamp}`;
    const signature = this.signQuery(query);
    const url = `${this.baseUrl}/sapi/v1/pay/transactions?${query}&signature=${signature}`;

    const res = await axios.get(url, {
      headers: { 'X-MBX-APIKEY': env.binanceApiKey },
      timeout: 15000,
    });
    return Array.isArray(res.data?.data) ? res.data.data : [];
  }

  async checkPendingPayments() {
    if (!this.isConfigured() || this.isChecking) return;
    this.isChecking = true;
    try {
      const pending = await prisma.payment.findMany({
        where: { status: 'PENDING', payment_method: 'BINANCE_PAY' },
        orderBy: { created_at: 'desc' },
        take: 25,
      });
      if (pending.length === 0) return;

      const txs = await this.fetchRecentPayTransactions(50);

      for (const payment of pending) {
        const ref = String(payment.reference_id || '').trim();
        if (!ref) continue;

        const match = txs.find((tx) => {
          const orderId = String(tx.orderId || '');
          const txId = String(tx.transactionId || '');
          const currency = String(tx.currency || '').toUpperCase();
          const amount = parseFloat(tx.amount || '0');
          // Solo entradas recibidas (monto positivo en USDT) >= precio real del plan
          const refMatches =
            orderId.toLowerCase() === ref.toLowerCase() ||
            txId.toLowerCase() === ref.toLowerCase() ||
            (ref.length >= 6 && (orderId.endsWith(ref) || txId.endsWith(ref)));
          const requiredUsdt = Math.max(Number(payment.amount) || 0, env.binancePlanAmountUsdt || 20) - 0.05;
          return refMatches && currency === 'USDT' && amount >= requiredUsdt;
        });

        if (match) {
          const result = await paymentService.approvePayment(payment.id, {
            referenceId: String(match.orderId || match.transactionId || ref),
          });
          if (result.ok) {
            console.log(
              `[BinancePersonal] Pago ${payment.id} validado automáticamente (ref=${ref}). Deluxe activo: ${result.premiumActivated}`
            );
          }
        }
      }
    } catch (err) {
      console.error('[BinancePersonal] Error consultando transacciones:', err.response?.data || err.message);
    } finally {
      this.isChecking = false;
    }
  }

  startPolling(intervalMs = 60_000) {
    if (!this.isConfigured()) {
      console.warn('[BinancePersonal] BINANCE_API_KEY / BINANCE_SECRET_KEY no configuradas — verificación automática inactiva.');
      return;
    }
    console.log('[BinancePersonal] Verificador automático de Binance Pay Personal activo (cada 60s).');
    this.timer = setInterval(() => this.checkPendingPayments(), intervalMs);
    this.timer.unref?.();
    this.checkPendingPayments();
  }

  stopPolling() {
    if (this.timer) {
      clearInterval(this.timer);
      this.timer = null;
    }
  }
}

module.exports = new BinancePersonalService();
