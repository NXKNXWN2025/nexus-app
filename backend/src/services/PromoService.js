'use strict';

const { PrismaClient } = require('@prisma/client');
const env = require('../config/env');

const prisma = new PrismaClient();
const redeemedKeys = new Set(); // Protección rápida ante doble toque concurrente

/** Catálogo de códigos promo — configurable vía env */
const PROMO_CATALOG = {
  nexus2042: {
    durationDays: 3,
    type: 'promo',
    message: '¡Código activo! Tienes acceso premium total por 3 días, con un límite especial de 100 consultas de chat diarias.',
    enabled: env.promoNexus2042Enabled,
  },
  nexus2727: {
    durationDays: 7,
    type: 'promo',
    message: '¡Cupón activado! Tienes 7 días de prueba gratis en el Plan Profesional (Espacio Profesional completo y 100 consultas/24 h).',
    enabled: true,
  },
};

class PromoService {
  normalizeCode(code) {
    return String(code || '').trim().toLowerCase();
  }

  normalizeUserId(userId) {
    return String(userId || '').trim().toLowerCase();
  }

  normalizeDeviceKey(deviceId) {
    const clean = String(deviceId || '').trim().toLowerCase();
    if (!clean || clean.length < 4) return null;
    return clean.startsWith('device:') ? clean : `device:${clean}`;
  }

  resetMemoryGuard() {
    redeemedKeys.clear();
  }

  getPromoConfig(code) {
    return PROMO_CATALOG[this.normalizeCode(code)] || null;
  }

  async redeem(userId, code, options = {}) {
    const normalized = this.normalizeCode(code);
    const config = this.getPromoConfig(normalized);

    if (!config) {
      return { ok: false, code: 'INVALID', message: 'Código inválido o no reconocido.' };
    }

    if (!config.enabled) {
      return { ok: false, code: 'DISABLED', message: 'Este código promocional no está activo.' };
    }

    const rawUserId = String(userId || '').trim();
    const normalizedUserId = this.normalizeUserId(rawUserId);
    const deviceKey = this.normalizeDeviceKey(options.deviceId);
    const candidateKeys = Array.from(
      new Set([normalizedUserId, rawUserId, deviceKey].filter(Boolean))
    );

    if (candidateKeys.some((k) => redeemedKeys.has(`${k}:${normalized}`))) {
      return {
        ok: false,
        code: 'ALREADY_USED',
        message: 'Ya has utilizado este código promocional anteriormente.',
      };
    }

    const existing = await prisma.promoRedemption.findFirst({
      where: {
        code: normalized,
        user_id: { in: candidateKeys },
      },
    });

    if (existing) {
      candidateKeys.forEach((k) => redeemedKeys.add(`${k}:${normalized}`));
      return {
        ok: false,
        code: 'ALREADY_USED',
        message: 'Ya has utilizado este código promocional anteriormente.',
      };
    }

    try {
      await prisma.promoRedemption.create({
        data: {
          user_id: normalizedUserId,
          code: normalized,
          duration_days: config.durationDays,
          promo_type: config.type,
        },
      });
    } catch (err) {
      if (err && err.code === 'P2002') {
        redeemedKeys.add(`${normalizedUserId}:${normalized}`);
        return {
          ok: false,
          code: 'ALREADY_USED',
          message: 'Ya has utilizado este código promocional anteriormente.',
        };
      }
      throw err;
    }

    if (deviceKey && deviceKey !== normalizedUserId) {
      try {
        await prisma.promoRedemption.create({
          data: {
            user_id: deviceKey,
            code: normalized,
            duration_days: config.durationDays,
            promo_type: config.type,
          },
        });
      } catch (err) {
        if (!err || err.code !== 'P2002') {
          console.warn('[PromoService] device key insert warning:', err.message);
        }
      }
    }

    candidateKeys.forEach((k) => redeemedKeys.add(`${k}:${normalized}`));

    // Sincronizar también la suscripción en Neon para que funcione en todos los dispositivos
    const expiresAt = new Date(Date.now() + config.durationDays * 24 * 60 * 60 * 1000);
    await prisma.userSubscription.upsert({
      where: { user_id: normalizedUserId },
      update: { plan: 'DELUXE', is_active: true, expires_at: expiresAt },
      create: { user_id: normalizedUserId, plan: 'DELUXE', is_active: true, expires_at: expiresAt },
    }).catch(() => {});

    return {
      ok: true,
      code: 'REDEEMED',
      durationDays: config.durationDays,
      isPromo: config.type === 'promo',
      message: config.message,
    };
  }
}

module.exports = new PromoService();
