'use strict';

const { PrismaClient } = require('@prisma/client');
const paymentService = require('../services/PaymentService');

const prisma = new PrismaClient();

class AdminController {
  async health(req, res) {
    res.status(200).json({ success: true, role: 'admin' });
  }

  async listPending(req, res) {
    try {
      const pending = await paymentService.getPendingPayments();
      res.status(200).json({ success: true, payments: pending });
    } catch (error) {
      console.error('[Admin] listPending:', error);
      res.status(500).json({ success: false, error: 'Error al listar pagos pendientes' });
    }
  }

  async approve(req, res) {
    try {
      const { id } = req.params;
      const result = await paymentService.approvePayment(id);

      if (!result.ok) {
        const status = result.code === 'NOT_FOUND' ? 404 : 409;
        return res.status(status).json({ success: false, error: result.message, code: result.code });
      }

      res.status(200).json({
        success: true,
        code: result.code,
        premiumActivated: result.premiumActivated,
        payment: paymentService.formatPayment(result.payment),
      });
    } catch (error) {
      console.error('[Admin] approve:', error);
      res.status(500).json({ success: false, error: 'Error al aprobar pago' });
    }
  }

  async reject(req, res) {
    try {
      const { id } = req.params;
      const result = await paymentService.rejectPayment(id);

      if (!result.ok) {
        const status = result.code === 'NOT_FOUND' ? 404 : 409;
        return res.status(status).json({ success: false, error: result.message, code: result.code });
      }

      res.status(200).json({
        success: true,
        code: result.code,
        payment: paymentService.formatPayment(result.payment),
      });
    } catch (error) {
      console.error('[Admin] reject:', error);
      res.status(500).json({ success: false, error: 'Error al rechazar pago' });
    }
  }

  async getPayment(req, res) {
    try {
      const payment = await prisma.payment.findUnique({ where: { id: req.params.id } });
      if (!payment) {
        return res.status(404).json({ success: false, error: 'Pago no encontrado' });
      }
      res.status(200).json({ success: true, payment: paymentService.formatPayment(payment) });
    } catch (error) {
      console.error('[Admin] getPayment:', error);
      res.status(500).json({ success: false, error: 'Error al obtener pago' });
    }
  }
}

module.exports = new AdminController();
