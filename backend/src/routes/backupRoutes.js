'use strict';

const express = require('express');
const crypto = require('crypto');
const { strictLimiter } = require('../middleware/rateLimit');

const router = express.Router();
const MAX_BACKUP_BYTES = 5 * 1024 * 1024; // 5 MB max
const memoryBackups = new Map(); // fallback local cuando no hay PostgreSQL

let prismaClient = null;
function getPrisma() {
  if (!process.env.DATABASE_URL) return null;
  if (!prismaClient) {
    try {
      const { PrismaClient } = require('@prisma/client');
      prismaClient = new PrismaClient();
    } catch {
      return null;
    }
  }
  return prismaClient;
}

function resetBackupStore() {
  memoryBackups.clear();
}

/**
 * PUT /api/backup/:userId
 * Guarda un respaldo JSON cifrado/serializado del usuario (chats, diario, hábitos, memoria, pacientes, escalas).
 * Persiste en PostgreSQL (Prisma EncryptedBackup) y hace fallback seguro en memoria si no hay BD.
 */
router.put('/:userId', strictLimiter, async (req, res) => {
  const userId = String(req.params.userId || '').trim();
  const payload = req.body?.payload;
  if (!userId || !payload) {
    return res.status(400).json({ error: 'userId y payload son requeridos' });
  }
  const serialized = typeof payload === 'string' ? payload : JSON.stringify(payload);
  if (Buffer.byteLength(serialized, 'utf8') > MAX_BACKUP_BYTES) {
    return res.status(413).json({ error: 'El respaldo excede el límite permitido (5 MB).' });
  }
  const checksum = crypto.createHash('sha256').update(serialized).digest('hex');
  const updatedAt = new Date().toISOString();

  memoryBackups.set(userId, { payload: serialized, checksum, updatedAt });

  const prisma = getPrisma();
  if (prisma) {
    try {
      const saved = await prisma.encryptedBackup.upsert({
        where: { user_id: userId },
        create: { user_id: userId, payload: serialized, checksum },
        update: { payload: serialized, checksum },
      });
      return res.status(200).json({
        status: 'OK',
        userId,
        checksum: saved.checksum || checksum,
        updatedAt: saved.updated_at ? new Date(saved.updated_at).toISOString() : updatedAt,
        persisted: true,
      });
    } catch (err) {
      console.warn('[Backup] DB upsert failed, using memory fallback:', err.message);
    }
  }

  return res.status(200).json({
    status: 'OK',
    userId,
    checksum,
    updatedAt,
    persisted: false,
  });
});

/**
 * GET /api/backup/:userId
 * Recupera el último respaldo guardado para el usuario.
 */
router.get('/:userId', async (req, res) => {
  const userId = String(req.params.userId || '').trim();
  if (!userId) {
    return res.status(400).json({ error: 'userId requerido' });
  }

  const prisma = getPrisma();
  if (prisma) {
    try {
      const dbEntry = await prisma.encryptedBackup.findUnique({ where: { user_id: userId } });
      if (dbEntry) {
        return res.status(200).json({
          userId,
          payload: dbEntry.payload,
          checksum: dbEntry.checksum,
          updatedAt: dbEntry.updated_at ? new Date(dbEntry.updated_at).toISOString() : new Date().toISOString(),
        });
      }
    } catch (err) {
      console.warn('[Backup] DB read failed, checking memory fallback:', err.message);
    }
  }

  const entry = memoryBackups.get(userId);
  if (!entry) {
    return res.status(404).json({ error: 'No existe respaldo guardado para este usuario' });
  }
  return res.status(200).json({
    userId,
    payload: entry.payload,
    checksum: entry.checksum,
    updatedAt: entry.updatedAt,
  });
});

router.resetBackupStore = resetBackupStore;
module.exports = router;
