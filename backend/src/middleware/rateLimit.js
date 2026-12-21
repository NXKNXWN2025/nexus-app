'use strict';

function createRateLimiter({ windowMs = 60_000, max = 60, keyFn = (req) => req.ip } = {}) {
  const hits = new Map();

  setInterval(() => {
    const now = Date.now();
    for (const [key, entry] of hits.entries()) {
      if (now - entry.start > windowMs) hits.delete(key);
    }
  }, windowMs).unref();

  return function rateLimitMiddleware(req, res, next) {
    const key = keyFn(req) || 'unknown';
    const now = Date.now();
    let entry = hits.get(key);

    if (!entry || now - entry.start > windowMs) {
      entry = { start: now, count: 0 };
      hits.set(key, entry);
    }

    entry.count += 1;

    if (entry.count > max) {
      return res.status(429).json({
        success: false,
        error: 'Demasiadas solicitudes. Intenta de nuevo más tarde.',
      });
    }

    next();
  };
}

const defaultLimiter = createRateLimiter({ windowMs: 60_000, max: 120 });
const strictLimiter = createRateLimiter({ windowMs: 60_000, max: 20 });
const webhookLimiter = createRateLimiter({ windowMs: 60_000, max: 300 });

module.exports = {
  createRateLimiter,
  defaultLimiter,
  strictLimiter,
  webhookLimiter,
};
