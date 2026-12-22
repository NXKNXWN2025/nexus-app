'use strict';

const axios = require('axios');
const env = require('../config/env');

const WINDOW_MS = 24 * 60 * 60 * 1000; // 24 horas
const usageStore = new Map(); // userId -> { count: number, windowStart: number }

function getQuotaStatus(userId, isPremium = false) {
  const limit = isPremium
    ? (env.deluxePlanDailyLimit || 100)
    : (env.freePlanDailyLimit || 30);
  const storeKey = `${userId}:${isPremium ? 'deluxe' : 'free'}`;

  const now = Date.now();
  let entry = usageStore.get(storeKey);
  if (!entry || now - entry.windowStart >= WINDOW_MS) {
    entry = { count: 0, windowStart: now };
    usageStore.set(storeKey, entry);
  }

  const remaining = Math.max(0, limit - entry.count);
  return {
    allowed: entry.count < limit,
    isPremium: Boolean(isPremium),
    used: entry.count,
    limit,
    remaining,
    resetAt: new Date(entry.windowStart + WINDOW_MS).toISOString(),
  };
}

function consumeQuota(userId, isPremium = false) {
  const status = getQuotaStatus(userId, isPremium);
  if (!status.allowed) return status;

  const storeKey = `${userId}:${isPremium ? 'deluxe' : 'free'}`;
  const entry = usageStore.get(storeKey);
  entry.count += 1;
  const remaining = Math.max(0, status.limit - entry.count);
  return {
    allowed: true,
    isPremium: Boolean(isPremium),
    used: entry.count,
    limit: status.limit,
    remaining,
    resetAt: new Date(entry.windowStart + WINDOW_MS).toISOString(),
  };
}

function resetQuotaStore() {
  usageStore.clear();
}

/**
 * Llama a la API gratuita de Google Gemini (gemini-2.5-flash por defecto)
 * con soporte multimodal nativo: texto, imágenes, PDFs y audio directo sin transcripción.
 */
async function generateMultimodalReply({
  systemPrompt = '',
  messages = [],
  attachment = null,
  apiKeyOverride = null,
}) {
  const apiKey = (apiKeyOverride || env.geminiApiKey || '').trim();
  if (!apiKey) {
    const err = new Error('GEMINI_API_KEY no configurada en el servidor.');
    err.statusCode = 503;
    err.code = 'AI_NOT_CONFIGURED';
    throw err;
  }

  const contents = [];
  const list = Array.isArray(messages) ? messages : [];

  list.forEach((msg, index) => {
    const role = msg.role === 'assistant' || msg.role === 'model' ? 'model' : 'user';
    const parts = [];
    if (msg.content && String(msg.content).trim().length > 0) {
      parts.push({ text: String(msg.content) });
    }
    const isLast = index === list.length - 1;
    if (isLast && role === 'user' && attachment && attachment.data && attachment.mimeType) {
      parts.push({
        inlineData: {
          mimeType: String(attachment.mimeType),
          data: String(attachment.data),
        },
      });
    }
    if (parts.length > 0) {
      contents.push({ role, parts });
    }
  });

  if (contents.length === 0) {
    const err = new Error('Debe enviar al menos un mensaje o archivo.');
    err.statusCode = 400;
    err.code = 'EMPTY_MESSAGES';
    throw err;
  }

  const baseGenerationConfig = {
    temperature: 0.7,
    maxOutputTokens: 2048,
  };

  const candidateModels = [...new Set([env.geminiModel || 'gemini-3-flash-preview', 'gemini-3-flash-preview', 'gemini-3.1-flash-lite-preview', 'gemini-flash-latest'])];
  let lastError = null;

  for (const model of candidateModels) {
    try {
      const payload = {
        contents,
        generationConfig: model.startsWith('gemini-3')
          ? { ...baseGenerationConfig, thinkingConfig: { thinkingLevel: 'minimal' } }
          : baseGenerationConfig,
      };
      if (systemPrompt && String(systemPrompt).trim().length > 0) {
        payload.systemInstruction = {
          parts: [{ text: String(systemPrompt) }],
        };
      }
      const url = `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`;
      const response = await axios.post(url, payload, {
        headers: {
          'Content-Type': 'application/json',
          'x-goog-api-key': apiKey,
        },
        timeout: 45000,
      });

      const parts = response.data?.candidates?.[0]?.content?.parts || [];
      const replyText = parts
        .map((p) => (typeof p.text === 'string' ? p.text : ''))
        .join('')
        .trim();

      if (replyText) {
        return { reply: replyText, model };
      }
      lastError = new Error(`Respuesta vacía del modelo ${model}`);
    } catch (err) {
      lastError = err;
      const status = err.response?.status;
      // Si es error de cuota o clave inválida de Gemini, no reintentar otros modelos
      if (status === 401 || status === 403 || status === 429) {
        break;
      }
    }
  }

  const outErr = new Error(
    lastError?.response?.data?.error?.message ||
      lastError?.message ||
      'Error al comunicarse con Gemini API.'
  );
  outErr.statusCode = lastError?.response?.status || 502;
  outErr.code = 'AI_UPSTREAM_ERROR';
  throw outErr;
}

/**
 * Streaming SSE en tiempo real desde Gemini (streamGenerateContent?alt=sse).
 * Invoca onChunk(text) a medida que llegan los tokens.
 */
async function streamMultimodalReply({
  systemPrompt = '',
  messages = [],
  attachment = null,
  apiKeyOverride = null,
  onChunk,
}) {
  const apiKey = (apiKeyOverride || env.geminiApiKey || '').trim();
  if (!apiKey) {
    const err = new Error('GEMINI_API_KEY no configurada en el servidor.');
    err.statusCode = 503;
    err.code = 'AI_NOT_CONFIGURED';
    throw err;
  }

  const contents = [];
  const list = Array.isArray(messages) ? messages : [];
  list.forEach((msg, index) => {
    const role = msg.role === 'assistant' || msg.role === 'model' ? 'model' : 'user';
    const parts = [];
    if (msg.content && String(msg.content).trim().length > 0) {
      parts.push({ text: String(msg.content) });
    }
    const isLast = index === list.length - 1;
    if (isLast && role === 'user' && attachment && attachment.data && attachment.mimeType) {
      parts.push({
        inlineData: {
          mimeType: String(attachment.mimeType),
          data: String(attachment.data),
        },
      });
    }
    if (parts.length > 0) contents.push({ role, parts });
  });

  if (contents.length === 0) {
    const err = new Error('Debe enviar al menos un mensaje o archivo.');
    err.statusCode = 400;
    err.code = 'EMPTY_MESSAGES';
    throw err;
  }

  const baseGenerationConfig = { temperature: 0.7, maxOutputTokens: 2048 };

  const candidateModels = [...new Set([env.geminiModel || 'gemini-3-flash-preview', 'gemini-3-flash-preview', 'gemini-3.1-flash-lite-preview'])];
  let lastError = null;

  for (const model of candidateModels) {
    try {
      const payload = {
        contents,
        generationConfig: model.startsWith('gemini-3')
          ? { ...baseGenerationConfig, thinkingConfig: { thinkingLevel: 'minimal' } }
          : baseGenerationConfig,
      };
      if (systemPrompt && String(systemPrompt).trim().length > 0) {
        payload.systemInstruction = { parts: [{ text: String(systemPrompt) }] };
      }
      const url = `https://generativelanguage.googleapis.com/v1beta/models/${model}:streamGenerateContent?alt=sse`;
      const response = await axios.post(url, payload, {
        headers: {
          'Content-Type': 'application/json',
          'x-goog-api-key': apiKey,
        },
        responseType: 'stream',
        timeout: 45000,
      });

      let fullText = '';
      let buffer = '';

      await new Promise((resolve, reject) => {
        response.data.on('data', (chunk) => {
          buffer += chunk.toString('utf8');
          const lines = buffer.split('\n');
          buffer = lines.pop() || '';
          for (const rawLine of lines) {
            const line = rawLine.trim();
            if (!line.startsWith('data:')) continue;
            const jsonStr = line.slice(5).trim();
            if (!jsonStr || jsonStr === '[DONE]') continue;
            try {
              const parsed = JSON.parse(jsonStr);
              const parts = parsed?.candidates?.[0]?.content?.parts || [];
              for (const p of parts) {
                if (typeof p.text === 'string' && p.text.length > 0) {
                  fullText += p.text;
                  if (typeof onChunk === 'function') onChunk(p.text);
                }
              }
            } catch (_) {}
          }
        });
        response.data.on('end', resolve);
        response.data.on('error', reject);
      });

      if (fullText.trim().length > 0) {
        return { reply: fullText, model };
      }
      lastError = new Error(`Stream vacío de ${model}`);
    } catch (err) {
      lastError = err;
      const status = err.response?.status;
      if (status === 401 || status === 403 || status === 429) break;
    }
  }

  const outErr = new Error(lastError?.message || 'Error en streaming con Gemini API.');
  outErr.statusCode = lastError?.response?.status || 502;
  outErr.code = 'AI_UPSTREAM_ERROR';
  throw outErr;
}

module.exports = {
  getQuotaStatus,
  consumeQuota,
  resetQuotaStore,
  generateMultimodalReply,
  streamMultimodalReply,
};
