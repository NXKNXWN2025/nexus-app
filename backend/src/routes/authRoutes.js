'use strict';

const express = require('express');
const crypto = require('crypto');
const axios = require('axios');
const { PrismaClient } = require('@prisma/client');
const { strictLimiter } = require('../middleware/rateLimit');

const prisma = new PrismaClient();
const router = express.Router();

const TOKEN_SECRET =
  process.env.JWT_SECRET ||
  process.env.NEXUS_ADMIN_API_KEY ||
  process.env.ADMIN_API_KEY ||
  'nexus_default_session_secret';
const OTP_TTL_MS = 10 * 60 * 1000;
const OTP_MAX_ATTEMPTS = 5;
const emailOtpStore = new Map(); // email -> { code, expiresAt, verified, attempts }
const verifiedEmails = new Set();

function resetEmailOtpStore() {
  emailOtpStore.clear();
  verifiedEmails.clear();
}

function generateSixDigitOtp() {
  return String(crypto.randomInt(100000, 1000000));
}

function hashPassword(password) {
  const salt = crypto.randomBytes(16).toString('hex');
  const derived = crypto.scryptSync(password, salt, 64).toString('hex');
  return `${salt}:${derived}`;
}

function verifyPassword(password, storedHash) {
  const parts = String(storedHash || '').split(':');
  if (parts.length !== 2) return false;
  const [salt, keyHex] = parts;
  const derived = crypto.scryptSync(password, salt, 64);
  const storedBuf = Buffer.from(keyHex, 'hex');
  if (derived.length !== storedBuf.length) return false;
  return crypto.timingSafeEqual(derived, storedBuf);
}

function signToken(payload) {
  const data = Buffer.from(JSON.stringify({ ...payload, iat: Date.now() })).toString('base64url');
  const sig = crypto.createHmac('sha256', TOKEN_SECRET).update(data).digest('base64url');
  return `${data}.${sig}`;
}

function verifyToken(token) {
  if (!token || !token.includes('.')) return null;
  const [data, sig] = token.split('.');
  const expected = crypto.createHmac('sha256', TOKEN_SECRET).update(data).digest('base64url');
  if (sig.length !== expected.length) return null;
  if (!crypto.timingSafeEqual(Buffer.from(sig), Buffer.from(expected))) return null;
  try {
    return JSON.parse(Buffer.from(data, 'base64url').toString('utf8'));
  } catch {
    return null;
  }
}

async function getSubscriptionSummary(userId) {
  try {
    const sub = await prisma.userSubscription.findUnique({ where: { user_id: userId } });
    const now = Date.now();
    const isActive = Boolean(sub && sub.is_active && (!sub.expires_at || new Date(sub.expires_at).getTime() > now));
    const remainingDays =
      isActive && sub?.expires_at
        ? Math.max(1, Math.ceil((new Date(sub.expires_at).getTime() - now) / (24 * 60 * 60 * 1000)))
        : isActive
          ? 30
          : 0;
    return {
      isPremium: isActive,
      plan: isActive ? sub.plan || 'DELUXE' : 'FREE',
      expiresAt: sub?.expires_at || null,
      remainingDays,
    };
  } catch {
    return { isPremium: false, plan: 'FREE', expiresAt: null, remainingDays: 0 };
  }
}

router.post('/register', strictLimiter, async (req, res) => {
  try {
    const email = String(req.body?.email || '').trim().toLowerCase();
    const password = String(req.body?.password || '');
    const name = String(req.body?.name || '').trim();
    const role = req.body?.role === 'professional' ? 'professional' : 'personal';

    if (!email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      return res.status(400).json({ success: false, error: 'Correo electrónico inválido' });
    }
    if (password.length < 6) {
      return res.status(400).json({ success: false, error: 'La contraseña debe tener al menos 6 caracteres' });
    }
    if (name.length < 2) {
      return res.status(400).json({ success: false, error: 'Ingresa tu nombre (mínimo 2 caracteres)' });
    }

    const existing = await prisma.user.findUnique({ where: { email } });
    if (existing) {
      return res.status(409).json({ success: false, error: 'Ya existe una cuenta registrada con este correo' });
    }

    const user = await prisma.user.create({
      data: {
        email,
        password_hash: hashPassword(password),
        name,
        role,
      },
    });

    const token = signToken({ sub: user.id, email: user.email });
    const subscription = await getSubscriptionSummary(user.email);

    return res.status(201).json({
      success: true,
      token,
      user: { id: user.id, email: user.email, name: user.name, role: user.role },
      subscription,
    });
  } catch (err) {
    console.error('[Auth] register error:', err);
    return res.status(500).json({ success: false, error: 'Error al crear la cuenta' });
  }
});

router.post('/login', strictLimiter, async (req, res) => {
  try {
    const email = String(req.body?.email || '').trim().toLowerCase();
    const password = String(req.body?.password || '');

    if (!email || !password) {
      return res.status(400).json({ success: false, error: 'Ingresa tu correo y contraseña' });
    }

    const user = await prisma.user.findUnique({ where: { email } });
    if (!user || !verifyPassword(password, user.password_hash)) {
      return res.status(401).json({ success: false, error: 'Correo o contraseña incorrectos' });
    }

    const token = signToken({ sub: user.id, email: user.email });
    const subscription = await getSubscriptionSummary(user.email);

    return res.status(200).json({
      success: true,
      token,
      user: { id: user.id, email: user.email, name: user.name, role: user.role },
      subscription,
    });
  } catch (err) {
    console.error('[Auth] login error:', err);
    return res.status(500).json({ success: false, error: 'Error al iniciar sesión' });
  }
});

router.post('/reset-password', strictLimiter, async (req, res) => {
  try {
    const email = String(req.body?.email || '').trim().toLowerCase();
    const newPassword = String(req.body?.newPassword || '');

    if (!email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      return res.status(400).json({ success: false, error: 'Correo electrónico inválido' });
    }
    if (newPassword.length < 6) {
      return res.status(400).json({ success: false, error: 'La nueva contraseña debe tener al menos 6 caracteres' });
    }

    const user = await prisma.user.findUnique({ where: { email } });
    if (!user) {
      return res.status(404).json({ success: false, error: 'No existe una cuenta registrada con ese correo' });
    }

    const updated = await prisma.user.update({
      where: { email },
      data: { password_hash: hashPassword(newPassword) },
    });

    const token = signToken({ sub: updated.id, email: updated.email });
    const subscription = await getSubscriptionSummary(updated.email);

    return res.status(200).json({
      success: true,
      message: 'Contraseña actualizada correctamente',
      token,
      user: { id: updated.id, email: updated.email, name: updated.name, role: updated.role },
      subscription,
    });
  } catch (err) {
    console.error('[Auth] reset-password error:', err);
    return res.status(500).json({ success: false, error: 'Error al actualizar la contraseña' });
  }
});

router.get('/me', async (req, res) => {
  try {
    const authHeader = String(req.headers.authorization || '');
    const token = authHeader.startsWith('Bearer ') ? authHeader.slice(7).trim() : '';
    const decoded = verifyToken(token);
    if (!decoded?.sub) {
      return res.status(401).json({ success: false, error: 'Sesión no válida o expirada' });
    }

    const user = await prisma.user.findUnique({ where: { id: decoded.sub } });
    if (!user) {
      return res.status(404).json({ success: false, error: 'Usuario no encontrado' });
    }

    const subscription = await getSubscriptionSummary(user.email);
    return res.status(200).json({
      success: true,
      user: { id: user.id, email: user.email, name: user.name, role: user.role },
      subscription,
    });
  } catch (err) {
    console.error('[Auth] me error:', err);
    return res.status(500).json({ success: false, error: 'Error al consultar sesión' });
  }
});

const emailNotificationService = require('../services/EmailNotificationService');

router.post('/verify-email/request', strictLimiter, async (req, res) => {
  try {
    const email = String(req.body?.email || '').trim().toLowerCase();
    if (!email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      return res.status(400).json({ success: false, error: 'Correo electrónico inválido' });
    }

    const code = generateSixDigitOtp();
    const expiresAt = Date.now() + OTP_TTL_MS;
    emailOtpStore.set(email, { code, expiresAt, verified: false, attempts: 0 });

    if (emailNotificationService.isConfigured()) {
      const mailRes = await emailNotificationService.sendOtpEmail(email, code);
      if (mailRes.ok) {
        return res.status(200).json({
          success: true,
          delivery: mailRes.delivery,
          expiresInSeconds: Math.floor(OTP_TTL_MS / 1000),
        });
      }
    }

    return res.status(200).json({
      success: true,
      delivery: 'in_app',
      verificationCodeHint: code,
      expiresInSeconds: Math.floor(OTP_TTL_MS / 1000),
    });
  } catch (err) {
    console.error('[Auth] verify-email/request error:', err);
    return res.status(500).json({ success: false, error: 'No se pudo generar el código de verificación' });
  }
});

router.post('/verify-email/confirm', strictLimiter, (req, res) => {
  const email = String(req.body?.email || '').trim().toLowerCase();
  const code = String(req.body?.code || '').trim();

  if (!email || !/^\d{6}$/.test(code)) {
    return res.status(400).json({ success: false, error: 'Correo y código de 6 dígitos son requeridos' });
  }

  const record = emailOtpStore.get(email);
  if (!record) {
    return res.status(404).json({ success: false, error: 'No hay un código pendiente para este correo' });
  }
  if (Date.now() > record.expiresAt) {
    emailOtpStore.delete(email);
    return res.status(410).json({ success: false, error: 'El código ha expirado. Solicita uno nuevo.' });
  }
  if (record.code !== code) {
    record.attempts = (record.attempts || 0) + 1;
    if (record.attempts >= OTP_MAX_ATTEMPTS) {
      emailOtpStore.delete(email);
      return res.status(429).json({
        success: false,
        error: 'Demasiados intentos fallidos. Solicita un nuevo código.',
      });
    }
    return res.status(400).json({ success: false, error: 'Código incorrecto' });
  }

  record.verified = true;
  verifiedEmails.add(email);
  emailOtpStore.delete(email);

  return res.status(200).json({
    success: true,
    emailVerified: true,
  });
});

router.delete('/account', strictLimiter, async (req, res) => {
  try {
    const authHeader = String(req.headers.authorization || '');
    const token = authHeader.startsWith('Bearer ') ? authHeader.slice(7).trim() : '';
    const decoded = token ? verifyToken(token) : null;

    let targetUserId = decoded?.sub ? String(decoded.sub).trim() : '';
    let targetEmail = decoded?.email ? String(decoded.email).trim().toLowerCase() : '';

    if (!targetUserId && !targetEmail) {
      const email = String(req.body?.email || '').trim().toLowerCase();
      const password = String(req.body?.password || '');
      if (!email || !password) {
        return res.status(401).json({
          success: false,
          error: 'Se requiere sesión válida o correo y contraseña para eliminar la cuenta.',
        });
      }
      try {
        const user = await prisma.user.findUnique({ where: { email } });
        if (!user || !verifyPassword(password, user.password_hash)) {
          return res.status(401).json({ success: false, error: 'Credenciales incorrectas' });
        }
        targetUserId = user.id;
        targetEmail = user.email;
      } catch (dbErr) {
        console.warn('[Auth] delete-account DB lookup error:', dbErr.message);
        return res.status(503).json({ success: false, error: 'Servicio de cuentas temporalmente no disponible' });
      }
    }

    const identifiers = Array.from(new Set([targetUserId, targetEmail].filter(Boolean)));
    for (const key of identifiers) {
      try { await prisma.chatLog.deleteMany({ where: { user_id: key } }); } catch {}
      try { await prisma.encryptedBackup.deleteMany({ where: { user_id: key } }); } catch {}
      try { await prisma.userSubscription.deleteMany({ where: { user_id: key } }); } catch {}
      try { await prisma.aiUsage.deleteMany({ where: { user_id: key } }); } catch {}
    }

    if (targetUserId) {
      try { await prisma.user.deleteMany({ where: { id: targetUserId } }); } catch {}
    }
    if (targetEmail) {
      try { await prisma.user.deleteMany({ where: { email: targetEmail } }); } catch {}
      emailOtpStore.delete(targetEmail);
      verifiedEmails.delete(targetEmail);
    }

    return res.status(200).json({
      success: true,
      deleted: true,
      message: 'Cuenta y datos eliminados permanentemente.',
    });
  } catch (err) {
    console.error('[Auth] delete-account error:', err);
    return res.status(500).json({ success: false, error: 'Error al eliminar la cuenta' });
  }
});

// ============================================================
// GOOGLE OAUTH 2.0 (iOS ASWebAuthenticationSession, Android, Desktop)
// ============================================================
function getGoogleOAuthConfig(req) {
  const clientId = String(process.env.GOOGLE_CLIENT_ID || '').trim();
  const clientSecret = String(process.env.GOOGLE_CLIENT_SECRET || '').trim();
  const proto = req.headers['x-forwarded-proto'] || req.protocol || 'https';
  const host = req.headers['x-forwarded-host'] || req.get('host') || 'nexus-backend-b0vm.onrender.com';
  const redirectUri =
    String(process.env.GOOGLE_REDIRECT_URI || '').trim() ||
    `${proto}://${host}/api/auth/google/callback`;
  return { clientId, clientSecret, redirectUri };
}

async function upsertGoogleUserAndIssueSession({ email, name }) {
  const cleanEmail = String(email || '').trim().toLowerCase();
  const cleanName = String(name || cleanEmail.split('@')[0] || 'Usuario').trim().slice(0, 80);
  if (!cleanEmail || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(cleanEmail)) {
    const err = new Error('Correo de Google inválido');
    err.statusCode = 400;
    throw err;
  }

  let user = await prisma.user.findUnique({ where: { email: cleanEmail } });
  if (!user) {
    const randomPass = crypto.randomBytes(24).toString('hex');
    user = await prisma.user.create({
      data: {
        email: cleanEmail,
        password_hash: hashPassword(randomPass),
        name: cleanName,
        role: 'personal',
      },
    });
  } else if ((!user.name || user.name === 'Usuario') && cleanName) {
    user = await prisma.user.update({
      where: { id: user.id },
      data: { name: cleanName },
    });
  }

  verifiedEmails.add(cleanEmail);
  const token = signToken({ sub: user.id, email: user.email });
  const subscription = await getSubscriptionSummary(user.email);
  return {
    token,
    user: { id: user.id, email: user.email, name: user.name, role: user.role },
    subscription,
  };
}

router.get('/providers', (req, res) => {
  const { clientId, clientSecret } = getGoogleOAuthConfig(req);
  return res.status(200).json({
    success: true,
    googleEnabled: Boolean(clientId && clientSecret),
  });
});

router.get('/google/start', (req, res) => {
  const { clientId, clientSecret, redirectUri } = getGoogleOAuthConfig(req);
  const platform = String(req.query.platform || 'ios').toLowerCase();

  if (!clientId || !clientSecret) {
    const errMsg = encodeURIComponent('Google Sign-In aún no está activado en el servidor (falta GOOGLE_CLIENT_ID).');
    if (platform === 'ios' || platform === 'android') {
      return res.redirect(`nexusstudios://auth-callback?error=${errMsg}`);
    }
    return res.status(503).send(`<!doctype html><html><body style="background:#000;color:#fff;font-family:-apple-system,sans-serif;display:flex;align-items:center;justify-content:center;height:100vh;text-align:center;padding:24px;"><div><h2>Continuar con Google</h2><p style="opacity:.7">Configura GOOGLE_CLIENT_ID y GOOGLE_CLIENT_SECRET en Render para activar el acceso con Google.</p></div></body></html>`);
  }

  const state = signToken({ platform, nonce: crypto.randomBytes(8).toString('hex') });
  const params = new URLSearchParams({
    client_id: clientId,
    redirect_uri: redirectUri,
    response_type: 'code',
    scope: 'openid email profile',
    access_type: 'online',
    prompt: 'select_account',
    state,
  });
  return res.redirect(`https://accounts.google.com/o/oauth2/v2/auth?${params.toString()}`);
});

router.get('/google/callback', async (req, res) => {
  const statePayload = verifyToken(String(req.query.state || '')) || {};
  const platform = statePayload.platform || 'ios';
  const sendError = (msg) => {
    const encoded = encodeURIComponent(msg);
    if (platform === 'ios' || platform === 'android') {
      return res.redirect(`nexusstudios://auth-callback?error=${encoded}`);
    }
    return res.status(400).send(`<!doctype html><html><body style="background:#000;color:#fff;font-family:-apple-system,sans-serif;padding:32px;text-align:center;"><h3>Error con Google</h3><p>${msg}</p></body></html>`);
  };

  try {
    if (req.query.error) {
      return sendError('Inicio de sesión con Google cancelado.');
    }
    const code = String(req.query.code || '').trim();
    if (!code) return sendError('Código de autorización faltante.');

    const { clientId, clientSecret, redirectUri } = getGoogleOAuthConfig(req);
    if (!clientId || !clientSecret) return sendError('Google OAuth no configurado en el servidor.');

    const tokenResp = await axios.post(
      'https://oauth2.googleapis.com/token',
      new URLSearchParams({
        code,
        client_id: clientId,
        client_secret: clientSecret,
        redirect_uri: redirectUri,
        grant_type: 'authorization_code',
      }).toString(),
      { headers: { 'Content-Type': 'application/x-www-form-urlencoded' }, timeout: 15000 }
    );

    const accessToken = tokenResp.data?.access_token;
    if (!accessToken) return sendError('No se obtuvo token de acceso de Google.');

    const profileResp = await axios.get('https://www.googleapis.com/oauth2/v3/userinfo', {
      headers: { Authorization: `Bearer ${accessToken}` },
      timeout: 15000,
    });
    const email = profileResp.data?.email;
    const name = profileResp.data?.name || profileResp.data?.given_name || '';
    if (!email) return sendError('Google no compartió tu correo electrónico.');

    const session = await upsertGoogleUserAndIssueSession({ email, name });

    if (platform === 'ios' || platform === 'android') {
      const cbParams = new URLSearchParams({
        token: session.token,
        email: session.user.email,
        name: session.user.name,
        isPremium: session.subscription.isPremium ? '1' : '0',
        remainingDays: String(session.subscription.remainingDays || 0),
      });
      return res.redirect(`nexusstudios://auth-callback?${cbParams.toString()}`);
    }

    const safeJson = JSON.stringify({ success: true, ...session }).replace(/</g, '\\u003c');
    return res.status(200).send(`<!doctype html><html><body style="background:#000;color:#fff;font-family:-apple-system,sans-serif;display:flex;align-items:center;justify-content:center;height:100vh;text-align:center;"><div><h2>Cuenta conectada ✓</h2><p style="opacity:.7">Ya puedes volver a Nexus Studios.</p></div><script>try{if(window.opener){window.opener.postMessage({type:'nexus_google_auth',payload:${safeJson}},'*');window.close();}}catch(e){}</script></body></html>`);
  } catch (err) {
    console.error('[Auth] Google callback error:', err.message);
    return sendError('No se pudo completar el acceso con Google.');
  }
});

router.post('/google', strictLimiter, async (req, res) => {
  try {
    const idToken = String(req.body?.idToken || '').trim();
    if (!idToken) {
      return res.status(400).json({ success: false, error: 'idToken de Google requerido' });
    }
    const verifyResp = await axios.get(
      `https://oauth2.googleapis.com/tokeninfo?id_token=${encodeURIComponent(idToken)}`,
      { timeout: 12000 }
    );
    const info = verifyResp.data || {};
    const expectedAud = String(process.env.GOOGLE_CLIENT_ID || '').trim();
    if (expectedAud && info.aud !== expectedAud) {
      return res.status(401).json({ success: false, error: 'Token de Google no corresponde a esta aplicación' });
    }
    const session = await upsertGoogleUserAndIssueSession({
      email: info.email,
      name: info.name || info.given_name || '',
    });
    return res.status(200).json({ success: true, ...session });
  } catch (err) {
    console.error('[Auth] POST /google error:', err.message);
    return res.status(err.statusCode || 401).json({
      success: false,
      error: err.message || 'No se pudo verificar la cuenta de Google',
    });
  }
});

router.resetEmailOtpStore = resetEmailOtpStore;
router.signToken = signToken;
router.verifyToken = verifyToken;
module.exports = router;
