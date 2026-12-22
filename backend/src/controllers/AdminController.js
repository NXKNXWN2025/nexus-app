'use strict';

const { PrismaClient } = require('@prisma/client');
const paymentService = require('../services/PaymentService');
const chatHistoryService = require('../services/ChatHistoryService');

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

  async listConversations(req, res) {
    try {
      const users = await chatHistoryService.listUsersWithHistory();
      res.status(200).json({
        success: true,
        retentionDays: chatHistoryService.RETENTION_DAYS,
        users,
      });
    } catch (error) {
      console.error('[Admin] listConversations:', error);
      res.status(500).json({ success: false, error: 'Error al listar conversaciones' });
    }
  }

  async getConversationHistory(req, res) {
    try {
      const userId = decodeURIComponent(req.params.userId || '').trim();
      const messages = await chatHistoryService.getUserHistory(userId);
      res.status(200).json({
        success: true,
        userId,
        retentionDays: chatHistoryService.RETENTION_DAYS,
        count: messages.length,
        messages,
      });
    } catch (error) {
      console.error('[Admin] getConversationHistory:', error);
      res.status(500).json({ success: false, error: 'Error al obtener historial' });
    }
  }

  async exportConversationHistory(req, res) {
    try {
      const userId = decodeURIComponent(req.params.userId || '').trim();
      const messages = await chatHistoryService.getUserHistory(userId);
      const safeFile = userId.replace(/[^a-zA-Z0-9._-]/g, '_').slice(0, 60) || 'usuario';
      res.setHeader('Content-Type', 'application/json; charset=utf-8');
      res.setHeader('Content-Disposition', `attachment; filename="nexus-historial-${safeFile}.json"`);
      res.status(200).send(
        JSON.stringify(
          {
            exportedAt: new Date().toISOString(),
            userId,
            retentionDays: chatHistoryService.RETENTION_DAYS,
            count: messages.length,
            messages,
          },
          null,
          2
        )
      );
    } catch (error) {
      console.error('[Admin] exportConversationHistory:', error);
      res.status(500).json({ success: false, error: 'Error al exportar historial' });
    }
  }
}

module.exports = new AdminController();
