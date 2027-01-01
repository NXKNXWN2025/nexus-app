'use strict';

const { PrismaClient } = require('@prisma/client');
const prisma = new PrismaClient();

const RETENTION_DAYS = 180; // 6 meses
const RETENTION_MS = RETENTION_DAYS * 24 * 60 * 60 * 1000;

let lastPurgeAt = 0;

async function purgeExpiredIfDue() {
  const now = Date.now();
  // Ejecutar limpieza como máximo cada 6 horas
  if (now - lastPurgeAt < 6 * 60 * 60 * 1000) return;
  lastPurgeAt = now;
  try {
    await prisma.chatLog.deleteMany({
      where: { expires_at: { lt: new Date(now) } },
    });
  } catch (err) {
    console.warn('[ChatHistory] purgeExpired skipped:', err.message);
  }
}

async function recordTurn({ userId, userMessage, assistantReply, attachment = null }) {
  const cleanUser = String(userId || '').trim();
  if (!cleanUser) return;

  const now = Date.now();
  const expiresAt = new Date(now + RETENTION_MS);
  const rows = [];

  if (userMessage && String(userMessage).trim().length > 0) {
    rows.push({
      user_id: cleanUser,
      role: 'user',
      content: String(userMessage).slice(0, 12000),
      attachment_mime: attachment?.mimeType ? String(attachment.mimeType).slice(0, 120) : null,
      attachment_name: attachment?.name ? String(attachment.name).slice(0, 200) : null,
      expires_at: expiresAt,
    });
  }

  if (assistantReply && String(assistantReply).trim().length > 0) {
    rows.push({
      user_id: cleanUser,
      role: 'assistant',
      content: String(assistantReply).slice(0, 16000),
      attachment_mime: null,
      attachment_name: null,
      expires_at: expiresAt,
    });
  }

  if (rows.length === 0) return;

  try {
    await prisma.chatLog.createMany({ data: rows });
    purgeExpiredIfDue().catch(() => {});
  } catch (err) {
    console.warn('[ChatHistory] recordTurn skipped:', err.message);
  }
}

async function listUsersWithHistory() {
  await purgeExpiredIfDue();
  const grouped = await prisma.chatLog.groupBy({
    by: ['user_id'],
    where: { expires_at: { gte: new Date() } },
    _count: { id: true },
    _max: { created_at: true },
    orderBy: { _max: { created_at: 'desc' } },
  });

  return grouped.map((g) => ({
    userId: g.user_id,
    messageCount: g._count.id,
    lastMessageAt: g._max.created_at,
  }));
}

async function getUserHistory(userId) {
  const cleanUser = String(userId || '').trim();
  if (!cleanUser) return [];
  await purgeExpiredIfDue();
  return prisma.chatLog.findMany({
    where: {
      user_id: cleanUser,
      expires_at: { gte: new Date() },
    },
    orderBy: { created_at: 'asc' },
    select: {
      id: true,
      role: true,
      content: true,
      attachment_mime: true,
      attachment_name: true,
      created_at: true,
      expires_at: true,
    },
  });
}

async function getRecentMemorySummary(userId, maxTurns = 10) {
  const cleanUser = String(userId || '').trim();
  if (!cleanUser) return '';
  try {
    const rows = await prisma.chatLog.findMany({
      where: {
        user_id: cleanUser,
        expires_at: { gte: new Date() },
      },
      orderBy: { created_at: 'desc' },
      take: Math.max(2, Math.min(20, maxTurns * 2)),
      select: {
        role: true,
        content: true,
        attachment_name: true,
      },
    });
    if (!Array.isArray(rows) || rows.length === 0) return '';
    const ordered = [...rows].reverse();
    const lines = [];
    let totalLen = 0;
    for (const r of ordered) {
      const label = r.role === 'assistant' ? 'IA' : 'Usuario';
      const topic = r.attachment_name ? ` [${r.attachment_name}]` : '';
      const snippet = String(r.content || '').replace(/\s+/g, ' ').trim().slice(0, 220);
      if (!snippet) continue;
      const line = `- ${label}${topic}: ${snippet}`;
      if (totalLen + line.length > 1500) break;
      lines.push(line);
      totalLen += line.length + 1;
    }
    return lines.join('\n');
  } catch (_) {
    return '';
  }
}

module.exports = {
  RETENTION_DAYS,
  recordTurn,
  listUsersWithHistory,
  getUserHistory,
  getRecentMemorySummary,
  purgeExpiredIfDue,
};
