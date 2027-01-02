'use strict';

const express = require('express');
const aiProxyService = require('../services/aiProxyService');
const proPowerEngine = require('../services/proPowerEngine');
const liveTrainingEngine = require('../services/nexusLiveTrainingEngine');
const chatHistoryService = require('../services/ChatHistoryService');
const env = require('../config/env');

const router = express.Router();

/**
 * GET /api/ai/quota/:userId
 * Devuelve el estado actual de la cuota del Plan Gratuito (30 mensajes / 24h)
 * y si el servidor tiene configurado Gemini API.
 */
router.get('/quota/:userId', (req, res) => {
  const userId = String(req.params.userId || '').trim();
  if (!userId) {
    return res.status(400).json({ error: 'userId requerido' });
  }
  const isPremium = req.query.premium === 'true';
  const quota = aiProxyService.getQuotaStatus(userId, isPremium);
  return res.status(200).json({
    configured: Boolean(
      (env.geminiApiKey || '').trim() ||
      (process.env.OPENAI_API_KEY || env.openAiApiKey || '').trim() ||
      (process.env.OPENROUTER_API_KEY || env.openRouterApiKey || '').trim() ||
      (process.env.GROQ_API_KEY || env.groqApiKey || '').trim()
    ),
    model: env.geminiModel || 'gemini-3-flash-preview',
    quota,
  });
});

/**
 * POST /api/ai/chat
 * Proxy multimodal hacia Gemini 2.5 Flash (tier gratuito) con control de cuota
 * del Plan Gratuito (30 mensajes cada 24 horas por usuario).
 */
router.post('/chat', async (req, res, next) => {
  try {
    const {
      userId,
      isPremium = false,
      systemPrompt = '',
      messages = [],
      attachment = null,
      attachments = [],
      reasoningMode = 'auto',
      isProfessional = false,
      socraticMirror = false,
      relationshipGraph = '',
      language = 'es',
      clientContext = null,
    } = req.body || {};

    const mergedClientContext = {
      ...(clientContext && typeof clientContext === 'object' ? clientContext : {}),
      ...(req.headers['cf-ipcountry'] && !(clientContext && clientContext.country)
        ? { country: String(req.headers['cf-ipcountry']) }
        : {}),
    };

    const cleanUserId = String(userId || 'anonymous').trim();
    const quotaBefore = aiProxyService.getQuotaStatus(cleanUserId, Boolean(isPremium));

    if (!quotaBefore.allowed) {
      const planLabel = quotaBefore.isPremium ? 'Plan Profesional' : 'Plan Gratuito';
      return res.status(429).json({
        code: quotaBefore.isPremium ? 'DELUXE_PLAN_QUOTA_EXCEEDED' : 'FREE_PLAN_QUOTA_EXCEEDED',
        error: `Has alcanzado el límite de ${quotaBefore.limit} consultas del ${planLabel} cada 24 horas.`,
        quota: quotaBefore,
      });
    }

    const result = await aiProxyService.generateMultimodalReply({
      systemPrompt,
      messages,
      attachment,
      attachments,
      reasoningMode,
      isProfessional: Boolean(isProfessional),
      socraticMirror: Boolean(socraticMirror),
      relationshipGraph,
      language,
      clientContext: mergedClientContext,
    });

    const quotaAfter = aiProxyService.consumeQuota(cleanUserId, Boolean(isPremium));

    // Guardar historial en la nube (retención automática de 6 meses / 180 días)
    const lastUserMsg = Array.isArray(messages)
      ? [...messages].reverse().find((m) => m && m.role === 'user')?.content || ''
      : '';
    chatHistoryService
      .recordTurn({
        userId: cleanUserId,
        userMessage: lastUserMsg,
        assistantReply: result.reply,
        attachment,
      })
      .catch(() => {});

    return res.status(200).json({
      reply: result.reply,
      model: result.model,
      reasoningMode: result.reasoningMode || 'fast',
      quota: quotaAfter,
    });
  } catch (err) {
    if (err.statusCode) {
      return res.status(err.statusCode).json({
        code: err.code || 'AI_ERROR',
        error: err.message,
      });
    }
    return next(err);
  }
});

/**
 * POST /api/ai/stream
 * Streaming SSE palabra por palabra en tiempo real (estilo ChatGPT).
 */
router.post('/stream', async (req, res) => {
  const {
    userId,
    isPremium = false,
    systemPrompt = '',
    messages = [],
    attachment = null,
    attachments = [],
    reasoningMode = 'auto',
    isProfessional = false,
    socraticMirror = false,
    relationshipGraph = '',
    language = 'es',
    clientContext = null,
  } = req.body || {};

  const mergedClientContext = {
    ...(clientContext && typeof clientContext === 'object' ? clientContext : {}),
    ...(req.headers['cf-ipcountry'] && !(clientContext && clientContext.country)
      ? { country: String(req.headers['cf-ipcountry']) }
      : {}),
  };

  const cleanUserId = String(userId || 'anonymous').trim();
  const quotaBefore = aiProxyService.getQuotaStatus(cleanUserId, Boolean(isPremium));

  if (!quotaBefore.allowed) {
    const planLabel = quotaBefore.isPremium ? 'Plan Profesional' : 'Plan Gratuito';
    return res.status(429).json({
      code: quotaBefore.isPremium ? 'DELUXE_PLAN_QUOTA_EXCEEDED' : 'FREE_PLAN_QUOTA_EXCEEDED',
      error: `Has alcanzado el límite de ${quotaBefore.limit} consultas del ${planLabel} cada 24 horas.`,
      quota: quotaBefore,
    });
  }

  res.setHeader('Content-Type', 'text/event-stream; charset=utf-8');
  res.setHeader('Cache-Control', 'no-cache');
  res.setHeader('Connection', 'keep-alive');
  res.flushHeaders?.();

  try {
    let streamedFullReply = '';
    await aiProxyService.streamMultimodalReply({
      systemPrompt,
      messages,
      attachment,
      attachments,
      reasoningMode,
      isProfessional: Boolean(isProfessional),
      socraticMirror: Boolean(socraticMirror),
      relationshipGraph,
      language,
      clientContext: mergedClientContext,
      onChunk: (textChunk) => {
        streamedFullReply += textChunk;
        res.write(`data: ${JSON.stringify({ text: textChunk })}\n\n`);
      },
    });

    aiProxyService.consumeQuota(cleanUserId, Boolean(isPremium));
    const lastUserMsg = Array.isArray(messages)
      ? [...messages].reverse().find((m) => m && m.role === 'user')?.content || ''
      : '';
    chatHistoryService
      .recordTurn({
        userId: cleanUserId,
        userMessage: lastUserMsg,
        assistantReply: streamedFullReply,
        attachment,
      })
      .catch(() => {});

    res.write('data: [DONE]\n\n');
    res.end();
  } catch (err) {
    res.write(`data: ${JSON.stringify({ error: err.message || 'Error en streaming' })}\n\n`);
    res.write('data: [DONE]\n\n');
    res.end();
  }
});

/**
 * POST /api/ai/live-token
 * Emite un token efímero v1beta para la sesión de voz bidireccional en tiempo real de Áurea
 * (BidiGenerateContentConstrained) sin exponer nunca la clave principal al cliente.
 */
router.post('/live-token', async (req, res, next) => {
  try {
    const {
      userId,
      isPremium = false,
      language = 'es',
      userName = '',
      assistantName = 'Áurea',
      sessionTitle = '',
      memoryContext = '',
      resumeHandle = null,
      visionEnabled = false,
      sessionMode = 'individual',
      otherPersonName = '',
      relationshipContext = '',
      debateListenMode = false,
      voiceName = 'Aoede',
      assistantStyle = 'empathetic',
      caseDossier = '',
      continuitySummary = '',
      socraticMirror = false,
      relationshipGraph = '',
      turnPace = 'natural',
      clientContext = null,
    } = req.body || {};

    const mergedClientContext = {
      ...(clientContext && typeof clientContext === 'object' ? clientContext : {}),
      ...(req.headers['cf-ipcountry'] && !(clientContext && clientContext.country)
        ? { country: String(req.headers['cf-ipcountry']) }
        : {}),
    };

    const cleanUserId = String(userId || 'anonymous').trim();
    const isResuming = Boolean(resumeHandle && String(resumeHandle).trim().length > 0);
    const quotaBefore = aiProxyService.getQuotaStatus(cleanUserId, Boolean(isPremium));

    if (!isResuming && !quotaBefore.allowed) {
      const planLabel = quotaBefore.isPremium ? 'Plan Profesional' : 'Plan Gratuito';
      return res.status(429).json({
        code: quotaBefore.isPremium ? 'DELUXE_PLAN_QUOTA_EXCEEDED' : 'FREE_PLAN_QUOTA_EXCEEDED',
        error: `Has alcanzado el límite de ${quotaBefore.limit} consultas del ${planLabel} cada 24 horas.`,
        quota: quotaBefore,
      });
    }

    const cloudMemorySummary = await chatHistoryService
      .getRecentMemorySummary(cleanUserId, 8)
      .catch(() => '');

    const sessionInfo = await aiProxyService.createLiveVoiceToken({
      language,
      userName,
      assistantName,
      sessionTitle,
      memoryContext,
      cloudMemorySummary,
      resumeHandle,
      visionEnabled: Boolean(visionEnabled),
      sessionMode,
      otherPersonName,
      relationshipContext,
      debateListenMode: Boolean(debateListenMode),
      voiceName,
      assistantStyle,
      caseDossier,
      continuitySummary,
      socraticMirror: Boolean(socraticMirror),
      relationshipGraph,
      turnPace,
      clientContext: mergedClientContext,
    });

    const quotaAfter = isResuming
      ? quotaBefore
      : aiProxyService.consumeQuota(cleanUserId, Boolean(isPremium));

    return res.status(200).json({
      ...sessionInfo,
      quota: quotaAfter,
    });
  } catch (err) {
    if (err.statusCode) {
      return res.status(err.statusCode).json({
        code: err.code || 'LIVE_TOKEN_ERROR',
        error: err.message,
      });
    }
    return next(err);
  }
});

/**
 * POST /api/ai/live-turn
 * Guarda un turno consolidado de una conversación de voz (Live) en Neon
 * para memoria continua entre dispositivos (retención de 6 meses).
 */
router.post('/live-turn', async (req, res) => {
  const {
    userId,
    sessionTitle = '',
    userMessage = '',
    assistantReply = '',
  } = req.body || {};

  const cleanUserId = String(userId || '').trim();
  const cleanTitle = String(sessionTitle || '').trim().slice(0, 120);
  if (!cleanUserId) {
    return res.status(400).json({ ok: false, error: 'userId requerido' });
  }

  try {
    await chatHistoryService.recordTurn({
      userId: cleanUserId,
      userMessage: String(userMessage || '').trim(),
      assistantReply: String(assistantReply || '').trim(),
      attachment: cleanTitle ? { mimeType: 'audio/live', name: cleanTitle } : { mimeType: 'audio/live', name: 'Sesión de voz' },
    });
  } catch (_) {
    // Nunca fallar la experiencia de voz por un error transitorio de persistencia
  }

  return res.status(200).json({ ok: true });
});

/**
 * POST /api/ai/soap
 * Genera una nota clínica SOAP real a partir de la transcripción de la sesión.
 */
router.post('/soap', async (req, res, next) => {
  try {
    const { userId, isPremium = false, transcript = '', language = 'es', patientContext = '' } = req.body || {};
    const cleanUserId = String(userId || 'anonymous').trim();
    const quotaBefore = aiProxyService.getQuotaStatus(cleanUserId, Boolean(isPremium));
    if (!quotaBefore.allowed) {
      return res.status(429).json({
        code: quotaBefore.isPremium ? 'DELUXE_PLAN_QUOTA_EXCEEDED' : 'FREE_PLAN_QUOTA_EXCEEDED',
        error: `Has alcanzado el límite de ${quotaBefore.limit} consultas cada 24 horas.`,
        quota: quotaBefore,
      });
    }
    const result = await aiProxyService.generateClinicalSoap({ transcript, language, patientContext });
    const quotaAfter = aiProxyService.consumeQuota(cleanUserId, Boolean(isPremium));
    return res.status(200).json({ ...result, quota: quotaAfter });
  } catch (err) {
    if (err.statusCode) {
      return res.status(err.statusCode).json({ code: err.code || 'SOAP_ERROR', error: err.message });
    }
    return next(err);
  }
});

/**
 * POST /api/ai/analyze-thoughts
 * Identifica distorsiones cognitivas y propone una reformulación equilibrada.
 */
router.post('/analyze-thoughts', async (req, res, next) => {
  try {
    const { userId, isPremium = false, text = '', language = 'es' } = req.body || {};
    const cleanUserId = String(userId || 'anonymous').trim();
    const quotaBefore = aiProxyService.getQuotaStatus(cleanUserId, Boolean(isPremium));
    if (!quotaBefore.allowed) {
      return res.status(429).json({
        code: quotaBefore.isPremium ? 'DELUXE_PLAN_QUOTA_EXCEEDED' : 'FREE_PLAN_QUOTA_EXCEEDED',
        error: `Has alcanzado el límite de ${quotaBefore.limit} consultas cada 24 horas.`,
        quota: quotaBefore,
      });
    }
    const result = await aiProxyService.analyzeCognitiveDistortions({ text, language });
    const quotaAfter = aiProxyService.consumeQuota(cleanUserId, Boolean(isPremium));
    return res.status(200).json({ ...result, quota: quotaAfter });
  } catch (err) {
    if (err.statusCode) {
      return res.status(err.statusCode).json({ code: err.code || 'THOUGHT_ANALYSIS_ERROR', error: err.message });
    }
    return next(err);
  }
});

/**
 * POST /api/ai/session-summary
 * Extrae una micro-ficha de continuidad al cerrar una sesión de voz o mediación.
 */
router.post('/session-summary', async (req, res) => {
  try {
    const { sessionTitle = '', turns = [], language = 'es', otherPersonName = '' } = req.body || {};
    const result = await aiProxyService.generateSessionContinuitySummary({
      sessionTitle,
      turns,
      language,
      otherPersonName,
    });
    return res.status(200).json({ ok: true, summary: result.summary || '' });
  } catch (_) {
    return res.status(200).json({ ok: false, summary: '' });
  }
});

/**
 * POST /api/ai/tts
 * Sintetiza audio neuronal natural (Gemini TTS + respaldo OpenAI TTS)
 * para escuchar cualquier respuesta del chat sin descontar cuota de mensajes.
 */
router.post('/tts', async (req, res, next) => {
  try {
    const { text = '', voiceName = 'Aoede', language = 'es' } = req.body || {};
    const result = await aiProxyService.synthesizeNeuralSpeech({ text, voiceName, language });
    return res.status(200).json(result);
  } catch (err) {
    if (err.statusCode) {
      return res.status(err.statusCode).json({ code: err.code || 'TTS_ERROR', error: err.message });
    }
    return next(err);
  }
});

/**
 * POST /api/ai/analyze-chat
 * Diagnóstico de conversaciones / capturas de WhatsApp (apego, gaslighting, 3 respuestas asertivas).
 */
router.post('/analyze-chat', async (req, res, next) => {
  try {
    const { userId, isPremium = false, transcript = '', attachment = null, attachments = [], language = 'es' } = req.body || {};
    const cleanUserId = String(userId || 'anonymous').trim();
    const quotaBefore = aiProxyService.getQuotaStatus(cleanUserId, Boolean(isPremium));
    if (!quotaBefore.allowed) {
      return res.status(429).json({
        code: quotaBefore.isPremium ? 'DELUXE_PLAN_QUOTA_EXCEEDED' : 'FREE_PLAN_QUOTA_EXCEEDED',
        error: `Has alcanzado el límite de ${quotaBefore.limit} consultas cada 24 horas.`,
        quota: quotaBefore,
      });
    }
    const result = await aiProxyService.analyzeConversationDynamics({ transcript, attachment, attachments, language });
    const quotaAfter = aiProxyService.consumeQuota(cleanUserId, Boolean(isPremium));
    return res.status(200).json({ ...result, quota: quotaAfter });
  } catch (err) {
    if (err.statusCode) {
      return res.status(err.statusCode).json({ code: err.code || 'ANALYZE_CHAT_ERROR', error: err.message });
    }
    return next(err);
  }
});

/**
 * POST /api/ai/roleplay-feedback
 * Feedback táctico línea por línea tras un ensayo terapéutico de conversación difícil.
 */
router.post('/roleplay-feedback', async (req, res, next) => {
  try {
    const { userId, isPremium = false, partnerName = '', relation = 'Pareja', scenario = '', turns = [], language = 'es' } = req.body || {};
    const cleanUserId = String(userId || 'anonymous').trim();
    const quotaBefore = aiProxyService.getQuotaStatus(cleanUserId, Boolean(isPremium));
    if (!quotaBefore.allowed) {
      return res.status(429).json({
        code: quotaBefore.isPremium ? 'DELUXE_PLAN_QUOTA_EXCEEDED' : 'FREE_PLAN_QUOTA_EXCEEDED',
        error: `Has alcanzado el límite de ${quotaBefore.limit} consultas cada 24 horas.`,
        quota: quotaBefore,
      });
    }
    const result = await aiProxyService.evaluateRoleplaySession({ partnerName, relation, scenario, turns, language });
    const quotaAfter = aiProxyService.consumeQuota(cleanUserId, Boolean(isPremium));
    return res.status(200).json({ ...result, quota: quotaAfter });
  } catch (err) {
    if (err.statusCode) {
      return res.status(err.statusCode).json({ code: err.code || 'ROLEPLAY_FEEDBACK_ERROR', error: err.message });
    }
    return next(err);
  }
});

/**
 * POST /api/ai/semantic-search
 * Búsqueda semántica longitudinal sobre chats, diario y sesiones del usuario.
 */
router.post('/semantic-search', async (req, res, next) => {
  try {
    const { userId, isPremium = false, query = '', historyDigest = '', language = 'es' } = req.body || {};
    const cleanUserId = String(userId || 'anonymous').trim();
    const quotaBefore = aiProxyService.getQuotaStatus(cleanUserId, Boolean(isPremium));
    if (!quotaBefore.allowed) {
      return res.status(429).json({
        code: quotaBefore.isPremium ? 'DELUXE_PLAN_QUOTA_EXCEEDED' : 'FREE_PLAN_QUOTA_EXCEEDED',
        error: `Has alcanzado el límite de ${quotaBefore.limit} consultas cada 24 horas.`,
        quota: quotaBefore,
      });
    }
    const result = await aiProxyService.runSemanticHistorySearch({ query, historyDigest, language });
    const quotaAfter = aiProxyService.consumeQuota(cleanUserId, Boolean(isPremium));
    return res.status(200).json({ ...result, quota: quotaAfter });
  } catch (err) {
    if (err.statusCode) {
      return res.status(err.statusCode).json({ code: err.code || 'SEMANTIC_SEARCH_ERROR', error: err.message });
    }
    return next(err);
  }
});

/**
 * POST /api/ai/ambient-consultation
 * Genera historia clínica completa + SOAP + DSM-5-TR/CIE-11 desde consulta presencial.
 */
router.post('/ambient-consultation', async (req, res, next) => {
  try {
    const { userId, isPremium = false, transcript = '', patientName = 'Paciente', language = 'es' } = req.body || {};
    const cleanUserId = String(userId || 'anonymous').trim();
    const quotaBefore = aiProxyService.getQuotaStatus(cleanUserId, Boolean(isPremium));
    if (!quotaBefore.allowed) {
      return res.status(429).json({
        code: quotaBefore.isPremium ? 'DELUXE_PLAN_QUOTA_EXCEEDED' : 'FREE_PLAN_QUOTA_EXCEEDED',
        error: `Has alcanzado el límite de ${quotaBefore.limit} consultas cada 24 horas.`,
        quota: quotaBefore,
      });
    }
    const result = await aiProxyService.generateAmbientConsultationReport({ transcript, patientName, language });
    const quotaAfter = aiProxyService.consumeQuota(cleanUserId, Boolean(isPremium));
    return res.status(200).json({ ...result, quota: quotaAfter });
  } catch (err) {
    if (err.statusCode) {
      return res.status(err.statusCode).json({ code: err.code || 'AMBIENT_CONSULTATION_ERROR', error: err.message });
    }
    return next(err);
  }
});

/**
 * POST /api/ai/capsule-reflection
 * Contrasta una Cápsula del Futuro con el contexto actual del usuario.
 */
router.post('/capsule-reflection', async (req, res, next) => {
  try {
    const { userId, isPremium = false, originalText = '', createdAt = '', currentContext = '', language = 'es' } = req.body || {};
    const cleanUserId = String(userId || 'anonymous').trim();
    const quotaBefore = aiProxyService.getQuotaStatus(cleanUserId, Boolean(isPremium));
    if (!quotaBefore.allowed) {
      return res.status(429).json({
        code: quotaBefore.isPremium ? 'DELUXE_PLAN_QUOTA_EXCEEDED' : 'FREE_PLAN_QUOTA_EXCEEDED',
        error: `Has alcanzado el límite de ${quotaBefore.limit} consultas cada 24 horas.`,
        quota: quotaBefore,
      });
    }
    const result = await aiProxyService.reflectFutureCapsule({ originalText, createdAt, currentContext, language });
    const quotaAfter = aiProxyService.consumeQuota(cleanUserId, Boolean(isPremium));
    return res.status(200).json({ ...result, quota: quotaAfter });
  } catch (err) {
    if (err.statusCode) {
      return res.status(err.statusCode).json({ code: err.code || 'CAPSULE_REFLECTION_ERROR', error: err.message });
    }
    return next(err);
  }
});

// ─── PRO POWER SUITE ($20/mo Flagship Endpoints) ─────────────────────────────

router.post('/deep-research', async (req, res, next) => {
  try {
    const { topic = '', depth = 'deep', language = 'es', clientContext = null } = req.body || {};
    const result = await proPowerEngine.runDeepResearch({ topic, depth, language, clientContext });
    return res.status(200).json({ success: true, ...result });
  } catch (err) {
    if (err.statusCode) return res.status(err.statusCode).json({ success: false, error: err.message });
    return next(err);
  }
});

router.post('/project-chat', async (req, res, next) => {
  try {
    const { projectTitle = 'Proyecto', documents = [], question = '', history = [], language = 'es' } = req.body || {};
    const result = await proPowerEngine.runProjectDocumentsChat({ projectTitle, documents, question, history, language });
    return res.status(200).json({ success: true, ...result });
  } catch (err) {
    if (err.statusCode) return res.status(err.statusCode).json({ success: false, error: err.message });
    return next(err);
  }
});

router.post('/generate-office', async (req, res, next) => {
  try {
    const { format = 'docx', title = 'Documento Nexus', instructions = '', language = 'es' } = req.body || {};
    const result = await proPowerEngine.generateOfficeDocument({ format, title, instructions, language });
    return res.status(200).json({ success: true, ...result });
  } catch (err) {
    if (err.statusCode) return res.status(err.statusCode).json({ success: false, error: err.message });
    return next(err);
  }
});

router.post('/study-audio', async (req, res, next) => {
  try {
    const { title = 'Resumen de estudio', sourceText = '', attachment = null, voice = 'Aoede', language = 'es' } = req.body || {};
    const result = await proPowerEngine.generateStudyAudio({ title, sourceText, attachment, voice, language });
    return res.status(200).json({ success: true, ...result });
  } catch (err) {
    if (err.statusCode) return res.status(err.statusCode).json({ success: false, error: err.message });
    return next(err);
  }
});

router.post('/analyze-data', async (req, res, next) => {
  try {
    const { csvText = '', contextNote = '', language = 'es' } = req.body || {};
    const result = await proPowerEngine.analyzeStatisticalData({ csvText, contextNote, language });
    return res.status(200).json({ success: true, ...result });
  } catch (err) {
    if (err.statusCode) return res.status(err.statusCode).json({ success: false, error: err.message });
    return next(err);
  }
});

router.get('/smart-reminder', (req, res) => {
  const hour = Number.isFinite(Number(req.query.hour)) ? Number(req.query.hour) : new Date().getHours();
  const pendingSessions = Math.max(0, parseInt(String(req.query.pendingSessions || '0'), 10) || 0);
  const pendingCapsules = Math.max(0, parseInt(String(req.query.pendingCapsules || '0'), 10) || 0);
  const language = String(req.query.language || 'es');
  const reminder = liveTrainingEngine.getSmartReminder({ hour, pendingSessions, pendingCapsules, language });
  return res.status(200).json({
    success: true,
    intervalHours: 4,
    creator: 'Jhon Arias',
    reminder,
  });
});

module.exports = router;
