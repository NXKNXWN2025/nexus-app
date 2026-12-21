'use strict';

const crypto = require('crypto');
const env = require('../config/env');

function constantTimeEqual(a, b) {
  if (typeof a !== 'string' || typeof b !== 'string') return false;
  const bufA = Buffer.from(a);
  const bufB = Buffer.from(b);
  if (bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

function extractApiKey(req) {
  return req.headers['x-api-key'] || req.headers['x-nexus-api-key'] || '';
}

function requireClientAuth(req, res, next) {
  if (!env.clientApiKey) {
    return res.status(503).json({
      success: false,
      error: 'Servidor sin NEXUS_CLIENT_API_KEY configurada',
    });
  }

  const provided = extractApiKey(req);
  if (!provided || !constantTimeEqual(provided, env.clientApiKey)) {
    return res.status(401).json({ success: false, error: 'No autorizado' });
  }

  next();
}

function requireAdminAuth(req, res, next) {
  if (!env.adminApiKey) {
    return res.status(503).json({
      success: false,
      error: 'Servidor sin NEXUS_ADMIN_API_KEY configurada',
    });
  }

  const provided = extractApiKey(req);
  if (!provided || !constantTimeEqual(provided, env.adminApiKey)) {
    return res.status(401).json({ success: false, error: 'Acceso de administrador denegado' });
  }

  next();
}

module.exports = {
  requireClientAuth,
  requireAdminAuth,
  constantTimeEqual,
};
