'use strict';

const express = require('express');

const router = express.Router();
const deviceTokenStore = new Map(); // userId -> { platform, token, updatedAt }

let prismaClient = null;
function getPrisma() {
  if (!process.env.DATABASE_URL) return null;
  if (!prismaClient) {
    try {
      const { PrismaClient } = require('@prisma/client');
      prismaClient = new PrismaClient();
    } catch {
      return null;
    }
  }
  return prismaClient;
}

function resetNotificationStores() {
  deviceTokenStore.clear();
}

router.post('/device-token', (req, res) => {
  const userId = String(req.body?.userId || '').trim();
  const platform = String(req.body?.platform || 'unknown').trim().toLowerCase();
  const token = String(req.body?.token || '').trim();

  if (!userId || !token) {
    return res.status(400).json({
      success: false,
      error: 'userId y token son requeridos',
    });
  }

  deviceTokenStore.set(userId, {
    platform: platform === 'ios' || platform === 'android' ? platform : 'unknown',
    token: token.slice(0, 512),
    updatedAt: new Date().toISOString(),
  });

  return res.status(200).json({
    success: true,
    registered: true,
  });
});

router.get('/:userId', async (req, res) => {
  const userId = String(req.params.userId || '').trim();
  if (!userId) {
    return res.status(400).json({ success: false, error: 'userId requerido' });
  }

  const notifications = [];
  const prisma = getPrisma();

  if (prisma) {
    const now = Date.now();
    const threeDaysMs = 3 * 24 * 60 * 60 * 1000;

    try {
      const sub = await prisma.userSubscription.findUnique({ where: { user_id: userId } });
      if (sub && sub.is_active && sub.expires_at) {
        const expMs = new Date(sub.expires_at).getTime();
        const msLeft = expMs - now;
        if (msLeft > 0 && msLeft <= threeDaysMs) {
          const daysLeft = Math.max(1, Math.ceil(msLeft / (24 * 60 * 60 * 1000)));
          notifications.push({
            id: `sub-exp-${userId}-${new Date(sub.expires_at).toISOString().slice(0, 10)}`,
            type: 'subscription_expiring',
            title: 'Tu suscripción está por vencer',
            body:
              daysLeft === 1
                ? 'Tu plan activo vence en menos de 24 horas. Renuévalo para mantener tus funciones.'
                : `Tu plan activo vence en ${daysLeft} días. Renuévalo para no perder continuidad.`,
            createdAt: new Date().toISOString(),
          });
        }
      }
    } catch {
      // Silencioso si la tabla no está disponible en entorno local
    }

    try {
      const since = new Date(now - threeDaysMs);
      const recentPayment = await prisma.payment.findFirst({
        where: {
          user_id: userId,
          status: 'SUCCESS',
          updated_at: { gte: since },
        },
        orderBy: { updated_at: 'desc' },
      });

      if (recentPayment) {
        notifications.push({
          id: `pay-ok-${recentPayment.id}`,
          type: 'payment_approved',
          title: 'Pago aprobado',
          body: `Tu pago de ${recentPayment.amount} ${recentPayment.currency} fue confirmado correctamente.`,
          createdAt: recentPayment.updated_at
            ? new Date(recentPayment.updated_at).toISOString()
            : new Date().toISOString(),
        });
      }
    } catch {
      // Silencioso si la tabla no está disponible en entorno local
    }
  }

  return res.status(200).json({
    success: true,
    notifications,
  });
});

router.resetNotificationStores = resetNotificationStores;
module.exports = router;
