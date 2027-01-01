'use strict';

const promoService = require('../services/PromoService');

class PromoController {
  async redeem(req, res) {
    try {
      const { user_id, code, device_id } = req.validated;
      const result = device_id
        ? await promoService.redeem(user_id, code, { deviceId: device_id })
        : await promoService.redeem(user_id, code);

      if (!result.ok) {
        const status = result.code === 'ALREADY_USED' ? 409 : 400;
        return res.status(status).json({
          success: false,
          error: result.message,
          code: result.code,
        });
      }

      res.status(200).json({
        success: true,
        durationDays: result.durationDays,
        isPromo: result.isPromo,
        message: result.message,
      });
    } catch (error) {
      console.error('[Promo] redeem:', error);
      res.status(500).json({ success: false, error: 'Error al canjear código' });
    }
  }
}

module.exports = new PromoController();
