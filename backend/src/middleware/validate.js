'use strict';

function isNonEmptyString(value, maxLength = 256) {
  return typeof value === 'string' && value.trim().length > 0 && value.length <= maxLength;
}

function isPositiveNumber(value) {
  const num = Number(value);
  return Number.isFinite(num) && num > 0;
}

function sanitizeUserId(userId) {
  if (!isNonEmptyString(userId, 128)) return null;
  const trimmed = userId.trim();
  if (!/^[\w\s@.\-áéíóúñÁÉÍÓÚÑ]+$/u.test(trimmed)) return null;
  return trimmed;
}

function sanitizeReference(reference) {
  if (!isNonEmptyString(reference, 64)) return null;
  const cleaned = reference.trim().replace(/\s+/g, '');
  if (!/^[A-Za-z0-9\-_]{4,64}$/.test(cleaned)) return null;
  return cleaned;
}

function validateCreateBinancePayment(body) {
  const user_id = sanitizeUserId(body.user_id);
  if (!user_id) return { ok: false, error: 'user_id inválido' };
  if (!isPositiveNumber(body.amount)) return { ok: false, error: 'amount inválido' };
  return { ok: true, data: { user_id, amount: Number(body.amount) } };
}

function validateManualPaymentReport(body) {
  const user_id = sanitizeUserId(body.user_id);
  if (!user_id) return { ok: false, error: 'user_id inválido' };
  if (!isPositiveNumber(body.amount)) return { ok: false, error: 'amount inválido' };

  const reference = sanitizeReference(body.reference);
  if (!reference) return { ok: false, error: 'reference inválida (4-64 caracteres alfanuméricos)' };

  const payment_method = typeof body.payment_method === 'string'
    ? body.payment_method.trim().slice(0, 32)
    : 'PAGOMOVIL_MANUAL';

  const phone = typeof body.phone === 'string' ? body.phone.trim().slice(0, 20) : '';
  const bank = typeof body.bank === 'string' ? body.bank.trim().slice(0, 64) : '';

  let receipt_img = null;
  if (body.receipt_img) {
    if (typeof body.receipt_img !== 'string' || body.receipt_img.length > 5_000_000) {
      return { ok: false, error: 'receipt_img inválido o demasiado grande' };
    }
    receipt_img = body.receipt_img;
  }

  return {
    ok: true,
    data: { user_id, amount: Number(body.amount), reference, phone, bank, payment_method, receipt_img },
  };
}

function validatePagoMovilC2P(body) {
  const user_id = sanitizeUserId(body.user_id);
  if (!user_id) return { ok: false, error: 'user_id inválido' };
  if (!isPositiveNumber(body.amount)) return { ok: false, error: 'amount inválido' };
  if (!isNonEmptyString(body.id_document, 16)) return { ok: false, error: 'id_document inválido' };
  if (!isNonEmptyString(body.phone_number, 16)) return { ok: false, error: 'phone_number inválido' };
  if (!isNonEmptyString(body.bank_code, 8)) return { ok: false, error: 'bank_code inválido' };
  if (!isNonEmptyString(body.otp, 12)) return { ok: false, error: 'otp inválido' };

  return {
    ok: true,
    data: {
      user_id,
      amount: Number(body.amount),
      id_document: body.id_document.trim(),
      phone_number: body.phone_number.trim(),
      bank_code: body.bank_code.trim(),
      otp: body.otp.trim(),
    },
  };
}

function validatePromoRedeem(body) {
  const user_id = sanitizeUserId(body.user_id);
  if (!user_id) return { ok: false, error: 'user_id inválido' };
  if (!isNonEmptyString(body.code, 64)) return { ok: false, error: 'code inválido' };
  const data = { user_id, code: body.code.trim() };
  if (isNonEmptyString(body.device_id, 128)) {
    const cleanDevice = body.device_id.trim().toLowerCase().replace(/[^a-z0-9\-_:.]/g, '');
    if (cleanDevice.length >= 4) {
      data.device_id = cleanDevice;
    }
  }
  return { ok: true, data };
}

function validationMiddleware(validator) {
  return (req, res, next) => {
    const result = validator(req.body);
    if (!result.ok) {
      return res.status(400).json({ success: false, error: result.error });
    }
    req.validated = result.data;
    next();
  };
}

module.exports = {
  validationMiddleware,
  validateCreateBinancePayment,
  validateManualPaymentReport,
  validatePagoMovilC2P,
  validatePromoRedeem,
  sanitizeUserId,
  sanitizeReference,
};
