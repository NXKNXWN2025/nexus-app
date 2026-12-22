'use strict';

const { PrismaClient } = require('@prisma/client');
const env = require('../config/env');

const prisma = new PrismaClient();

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

  getPromoConfig(code) {
    return PROMO_CATALOG[this.normalizeCode(code)] || null;
  }

  async redeem(userId, code) {
    const normalized = this.normalizeCode(code);
    const config = this.getPromoConfig(normalized);

    if (!config) {
      return { ok: false, code: 'INVALID', message: 'Código inválido o no reconocido.' };
    }

    if (!config.enabled) {
      return { ok: false, code: 'DISABLED', message: 'Este código promocional no está activo.' };
    }

    const existing = await prisma.promoRedemption.findUnique({
      where: { user_id_code: { user_id: userId, code: normalized } },
    });

    if (existing) {
      return {
        ok: false,
        code: 'ALREADY_USED',
        message: 'Ya has utilizado este código promocional anteriormente.',
      };
    }

    await prisma.promoRedemption.create({
      data: {
        user_id: userId,
        code: normalized,
        duration_days: config.durationDays,
        promo_type: config.type,
      },
    });

    // Sincronizar también la suscripción en Neon para que funcione en todos los dispositivos
    const expiresAt = new Date(Date.now() + config.durationDays * 24 * 60 * 60 * 1000);
    await prisma.userSubscription.upsert({
      where: { user_id: userId },
      update: { plan: 'DELUXE', is_active: true, expires_at: expiresAt },
      create: { user_id: userId, plan: 'DELUXE', is_active: true, expires_at: expiresAt },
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
