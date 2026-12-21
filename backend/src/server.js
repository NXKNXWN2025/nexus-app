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
});

module.exports = app;
