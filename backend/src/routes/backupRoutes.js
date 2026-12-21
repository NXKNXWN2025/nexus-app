'use strict';

const express = require('express');
const crypto = require('crypto');

const router = express.Router();
const memoryBackups = new Map(); // fallback local cuando no hay PostgreSQL

function resetBackupStore() {
  memoryBackups.clear();
}

/**
 * PUT /api/backup/:userId
 * Guarda un respaldo JSON cifrado/serializado del usuario (chats, diario, pacientes, escalas).
 */
router.put('/:userId', (req, res) => {
  const userId = String(req.params.userId || '').trim();
  const payload = req.body?.payload;
  if (!userId || !payload) {
    return res.status(400).json({ error: 'userId y payload son requeridos' });
  }
  const serialized = typeof payload === 'string' ? payload : JSON.stringify(payload);
  const checksum = crypto.createHash('sha256').update(serialized).digest('hex');
  const updatedAt = new Date().toISOString();

  memoryBackups.set(userId, { payload: serialized, checksum, updatedAt });
  return res.status(200).json({
    status: 'OK',
    userId,
    checksum,
    updatedAt,
  });
});

/**
 * GET /api/backup/:userId
 * Recupera el último respaldo guardado para el usuario.
 */
router.get('/:userId', (req, res) => {
  const userId = String(req.params.userId || '').trim();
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
