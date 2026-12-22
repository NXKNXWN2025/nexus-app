'use strict';

const express = require('express');
const path = require('path');
const paymentRoutes = require('./routes/paymentRoutes');
const adminRoutes = require('./routes/adminRoutes');
const aiRoutes = require('./routes/aiRoutes');
const backupRoutes = require('./routes/backupRoutes');
const authRoutes = require('./routes/authRoutes');
const { defaultLimiter } = require('./middleware/rateLimit');
const { notFoundHandler, errorHandler } = require('./middleware/errorHandler');
const env = require('./config/env');

function createApp() {
  const app = express();

  app.disable('x-powered-by');
  app.use(defaultLimiter);
  app.use(express.static(path.join(__dirname, '../public')));

  app.post(
    '/api/payments/binance/webhook',
    express.raw({ type: 'application/json', limit: '1mb' }),
    ...paymentRoutes.binanceWebhookHandler
  );

  app.use(express.json({ limit: '45mb' }));

  app.use('/api/payments', paymentRoutes);
  app.use('/api/admin', adminRoutes);
  app.use('/api/ai', aiRoutes);
  app.use('/api/backup', backupRoutes);
  app.use('/api/auth', authRoutes);

  app.get('/download/app-debug.apk', (req, res) => {
    const apkPath = path.join(__dirname, '../../app/build/outputs/apk/debug/app-debug.apk');
    res.download(apkPath, 'app-debug.apk', (err) => {
      if (err) {
        res.status(404).send('APK no compilado.');
      }
    });
  });

  app.get('/health', (req, res) => {
    res.status(200).json({
      status: 'OK',
      message: 'Nexus Payment Gateway online',
      env: env.nodeEnv,
    });
  });

  app.use(notFoundHandler);
  app.use(errorHandler);

  return app;
}

module.exports = { createApp };
