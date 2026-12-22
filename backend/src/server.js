'use strict';

require('dotenv').config();

const { createApp } = require('./app');
const emailParser = require('./services/EmailParserService');
const binancePersonal = require('./services/BinancePersonalService');
const env = require('./config/env');

const app = createApp();

if (env.imapUser && env.imapPassword) {
  emailParser.startListening();
} else {
  console.warn('[EmailParser] IMAP no configurado — automatización de correo inactiva.');
}

binancePersonal.startPolling();

app.listen(env.port, () => {
  console.log(`🚀 Nexus Payment Gateway en puerto ${env.port} (${env.nodeEnv})`);

  // Monitor interno keep-alive cada 10 min para evitar suspensión por inactividad en Render
  const publicUrl = (process.env.RENDER_EXTERNAL_URL || 'https://nexus-backend-b0vm.onrender.com').replace(/\/$/, '');
  if (env.nodeEnv === 'production' || process.env.RENDER_EXTERNAL_URL) {
    const https = require('https');
    setInterval(() => {
      try {
        https
          .get(`${publicUrl}/health`, (res) => {
            res.resume();
          })
          .on('error', () => {});
      } catch (_) {}
    }, 10 * 60 * 1000).unref();
  }
});

module.exports = app;
