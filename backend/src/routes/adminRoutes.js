'use strict';

const express = require('express');
const adminController = require('../controllers/AdminController');
const { requireAdminAuth } = require('../middleware/auth');
const { strictLimiter } = require('../middleware/rateLimit');

const router = express.Router();

router.use(requireAdminAuth);

router.get('/health', adminController.health);
router.get('/payments/pending', adminController.listPending);
router.get('/payments/:id', adminController.getPayment);
router.post('/payments/:id/approve', strictLimiter, adminController.approve);
router.post('/payments/:id/reject', strictLimiter, adminController.reject);
router.get('/conversations', adminController.listConversations);
router.get('/conversations/:userId', adminController.getConversationHistory);
router.get('/conversations/:userId/export', adminController.exportConversationHistory);

module.exports = router;
