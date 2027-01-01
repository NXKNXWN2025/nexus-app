'use strict';

const { PrismaClient } = require('@prisma/client');
const env = require('../config/env');
const supabaseService = require('./SupabaseService');
const emailNotificationService = require('./EmailNotificationService');

const prisma = new PrismaClient();

class PaymentService {
  mapPaymentStatus(status) {
    if (status === 'SUCCESS') return 'APPROVED';
    if (status === 'FAILED') return 'REJECTED';
    return 'PENDING';
  }

  formatPayment(payment) {
    return {
      id: payment.id,
      user_id: payment.user_id,
      amount: payment.amount,
      currency: payment.currency,
      method: payment.payment_method,
      status: this.mapPaymentStatus(payment.status),
      createdAt: payment.created_at,
      reference: payment.reference_id,
    };
  }

  /**
   * Aprueba un pago de forma atómica e idempotente.
   * Solo activa premium si el pago pasó de PENDING a SUCCESS.
   */
  async approvePayment(paymentId, { referenceId = null } = {}) {
    const data = { status: 'SUCCESS' };
    if (referenceId) data.reference_id = referenceId;

    const updated = await prisma.payment.updateMany({
      where: { id: paymentId, status: 'PENDING' },
      data,
    });

    if (updated.count === 0) {
      const existing = await prisma.payment.findUnique({ where: { id: paymentId } });
      if (!existing) {
        return { ok: false, code: 'NOT_FOUND', message: 'Pago no encontrado' };
      }
      if (existing.status === 'SUCCESS') {
        return { ok: true, code: 'ALREADY_APPROVED', payment: existing, premiumActivated: false };
      }
      return { ok: false, code: 'NOT_PENDING', message: `Pago ya procesado (${existing.status})` };
    }

    const payment = await prisma.payment.findUnique({ where: { id: paymentId } });
    let premiumActivated = false;

    if (payment?.user_id) {
      const normalizedUserId = String(payment.user_id).trim().toLowerCase();
      // Activa Plan Profesional acumulando días si el usuario ya tiene suscripción vigente
      try {
        const durationDays = env.premiumDurationDays || 30;
        const existingSub = await prisma.userSubscription.findUnique({
          where: { user_id: normalizedUserId },
        });
        const nowMs = Date.now();
        const existingExpMs = existingSub?.expires_at ? new Date(existingSub.expires_at).getTime() : 0;
        const baseMs = existingSub?.is_active && existingExpMs > nowMs ? existingExpMs : nowMs;
        const expiresAt = new Date(baseMs + durationDays * 24 * 60 * 60 * 1000);
        await prisma.userSubscription.upsert({
          where: { user_id: normalizedUserId },
          create: {
            user_id: normalizedUserId,
            plan: 'DELUXE',
            is_active: true,
            expires_at: expiresAt,
          },
          update: {
            plan: 'DELUXE',
            is_active: true,
            expires_at: expiresAt,
          },
        });
        premiumActivated = true;
      } catch (e) {
        console.error('[PaymentService] Error activando UserSubscription en DB:', e.message);
      }

      // Sincronización opcional con Supabase si está configurado
      if (env.supabaseUrl && env.supabaseServiceKey) {
        try {
          await supabaseService.activatePremiumUser(normalizedUserId);
        } catch (_) {}
      }

      // Notificación por correo (dueño + cliente si usa correo) sin bloquear la aprobación
      emailNotificationService.notifyPaymentApproved(payment).catch(() => {});
    }

    return { ok: true, code: 'APPROVED', payment, premiumActivated };
  }

  async rejectPayment(paymentId) {
    const updated = await prisma.payment.updateMany({
      where: { id: paymentId, status: 'PENDING' },
      data: { status: 'FAILED' },
    });

    if (updated.count === 0) {
      const existing = await prisma.payment.findUnique({ where: { id: paymentId } });
      if (!existing) {
        return { ok: false, code: 'NOT_FOUND', message: 'Pago no encontrado' };
      }
      return { ok: false, code: 'NOT_PENDING', message: `Pago ya procesado (${existing.status})` };
    }

    const payment = await prisma.payment.findUnique({ where: { id: paymentId } });
    return { ok: true, code: 'REJECTED', payment };
  }

  async getPendingPayments() {
    const payments = await prisma.payment.findMany({
      where: { status: 'PENDING' },
      orderBy: { created_at: 'desc' },
    });
    return payments.map((p) => this.formatPayment(p));
  }

  async getPaymentHistory(userId) {
    const raw = String(userId || '').trim();
    const norm = raw.toLowerCase();
    const candidates = Array.from(new Set([norm, raw].filter(Boolean)));
    const payments = await prisma.payment.findMany({
      where: { user_id: { in: candidates } },
      orderBy: { created_at: 'desc' },
      take: 50,
    });
    return payments.map((p) => this.formatPayment(p));
  }

  getPremiumDurationDays() {
    return env.premiumDurationDays;
  }
}

module.exports = new PaymentService();
