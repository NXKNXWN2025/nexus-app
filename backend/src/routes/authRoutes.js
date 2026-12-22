'use strict';

const express = require('express');
const crypto = require('crypto');
const { PrismaClient } = require('@prisma/client');

const prisma = new PrismaClient();
const router = express.Router();

const TOKEN_SECRET = process.env.JWT_SECRET || process.env.ADMIN_API_KEY || 'nexus_default_session_secret';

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

router.post('/register', async (req, res) => {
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

router.post('/login', async (req, res) => {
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

router.post('/reset-password', async (req, res) => {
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

module.exports = router;
