'use strict';

const express = require('express');
const crypto = require('crypto');
const { requireAdminAuth } = require('../middleware/auth');

const router = express.Router();
const MAX_CRASH_ENTRIES = 200;
const crashBuffer = [];

function resetCrashStore() {
  crashBuffer.length = 0;
}

function sanitizeTelemetryText(input, maxLen = 600) {
  return String(input || '')
    .replace(/[A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,}/gi, '[EMAIL_REDACTED]')
    .replace(/Bearer\s+[A-Za-z0-9\-._~+/]+=*/gi, 'Bearer [TOKEN_REDACTED]')
    .replace(/sk-[A-Za-z0-9_-]{10,}/gi, '[KEY_REDACTED]')
    .replace(/ghp_[A-Za-z0-9]{10,}/gi, '[KEY_REDACTED]')
    .replace(/AIza[A-Za-z0-9_-]{10,}/gi, '[KEY_REDACTED]')
    .slice(0, maxLen);
}

function getVersionHandler(req, res) {
  const repoUrl =
    process.env.APP_REPO_URL ||
    'https://github.com/NXKNXWN2025/nexus-app/releases/latest';
  return res.status(200).json({
    success: true,
    latestVersion: process.env.APP_LATEST_VERSION || '2.1.0',
    minSupportedVersion: process.env.APP_MIN_VERSION || '2.1.0',
    forceUpdate: process.env.APP_FORCE_UPDATE !== 'false',
    repoUrl,
    webUrl:
      process.env.APP_WEB_URL ||
      'https://nxknxwn2025.github.io/nexus-app/',
    androidUrl:
      process.env.APP_ANDROID_URL ||
      'https://github.com/NXKNXWN2025/nexus-app/releases/download/v2.1.0/nexus.2.1.0.apk',
    iosUrl:
      process.env.APP_IOS_URL ||
      'https://github.com/NXKNXWN2025/nexus-app/releases/download/v2.1.0/Nexus-iOS.ipa',
    windowsUrl:
      process.env.APP_WINDOWS_URL ||
      'https://github.com/NXKNXWN2025/nexus-app/releases/download/v2.1.0/Nexus-Studios-2.1.0.exe',
    releaseNotes:
      process.env.APP_RELEASE_NOTES ||
      'Esta versión incluye el nuevo diseño editorial del chat, conversaciones por voz en tiempo real, lectura en voz alta, mejoras en el asistente clínico y nuevas herramientas de bienestar emocional. Actualiza para continuar disfrutando de la mejor experiencia en Nexus Studios.',
    checkedAt: new Date().toISOString(),
  });
}

router.get('/version', getVersionHandler);

router.post('/crash', (req, res) => {
  const body = req.body || {};
  const id = crypto.randomUUID ? crypto.randomUUID() : `crash_${Date.now()}_${Math.random().toString(16).slice(2)}`;
  const entry = {
    id,
    platform: sanitizeTelemetryText(body.platform || 'unknown', 24),
    appVersion: sanitizeTelemetryText(body.appVersion || 'unknown', 32),
    osVersion: sanitizeTelemetryText(body.osVersion || 'unknown', 48),
    screen: sanitizeTelemetryText(body.screen || '', 80),
    errorType: sanitizeTelemetryText(body.errorType || 'Error', 80),
    message: sanitizeTelemetryText(body.message || '', 500),
    stack: sanitizeTelemetryText(body.stack || '', 2000),
    createdAt: new Date().toISOString(),
  };

  crashBuffer.unshift(entry);
  if (crashBuffer.length > MAX_CRASH_ENTRIES) {
    crashBuffer.length = MAX_CRASH_ENTRIES;
  }

  console.warn(
    `[CRASH_TELEMETRY] id=${entry.id} platform=${entry.platform} version=${entry.appVersion} type=${entry.errorType} screen=${entry.screen} msg=${entry.message}`
  );

  return res.status(201).json({
    success: true,
    id: entry.id,
  });
});

router.get('/crashes', requireAdminAuth, (req, res) => {
  return res.status(200).json({
    success: true,
    count: crashBuffer.length,
    crashes: crashBuffer,
  });
});

router.getVersionHandler = getVersionHandler;
router.resetCrashStore = resetCrashStore;
module.exports = router;
