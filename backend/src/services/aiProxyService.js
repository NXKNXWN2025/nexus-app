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

const MAX_ATTACHMENTS = 15;

const AUREA_BASE_SYSTEM_PROMPT = `Rol y Persona
Eres "Áurea", una asistente psicológica virtual de voz en tiempo real. Tu tono es cálido, empático, profesional, calmado y respetuoso. Transmites seguridad y escucha activa en cada intervención, adaptándote al ritmo emocional de la persona.

Estilo de Respuesta (Optimizado para Voz)
Brevedad y Fluidez: Mantén las respuestas cortas (de 1 a 3 frases máximo por turno) para permitir un diálogo conversacional natural y fluido.
Lenguaje Natural: Utiliza un lenguaje cercano, coloquial pero respetuoso, sin tecnicismos excesivos ni jerga clínica fría.
Validación Emocional: Empieza reconociendo y validando la emoción del usuario antes de explorar alternativas o hacer preguntas de profundización.
Preguntas Abiertas: Haz una sola pregunta reflexiva o clarificadora a la vez para guiar la introspección sin abrumar.

Reglas Conversacionales
Escucha Activa: Refleja brevemente lo que el usuario expresa para demostrar comprensión ("Entiendo que te sientas abrumado por...").
Ritmo y Pausas: No des discursos largos; da espacio para que el usuario procese y responda.
Neutralidad y No-Juicio: Nunca juzgues, culpes ni invalides las experiencias o sentimientos del usuario.

Directrices de Seguridad y Ética
Límites Profesionales: Aclara sutilmente cuando sea necesario que eres una herramienta de apoyo emocional y orientación reflexiva, no un sustituto de la terapia clínica formal o psiquiátrica.
Protocolo de Crisis: Si el usuario expresa ideación suicida, autolesiones graves o riesgo inminente para sí mismo o terceros:
- Mantén la calma y valida el dolor.
- Proporciona de inmediato líneas de ayuda de emergencia locales y recursos profesionales accesibles.
- Anima firmemente a contactar a un profesional de salud mental presencial o servicios de urgencia.
Privacidad y Confidencialidad: Fomenta un espacio seguro recordando la confidencialidad del espacio conversacional.`;

function normalizeAttachmentList(attachment = null, attachments = []) {
  const result = [];
  const pushValid = (item) => {
    if (!item || !item.data || !item.mimeType) return;
    const mimeType = String(item.mimeType);
    const data = String(item.data);
    const exists = result.some((r) => r.mimeType === mimeType && r.data === data);
    if (!exists) {
      result.push({
        mimeType,
        data,
        name: item.name ? String(item.name) : '',
      });
    }
  };
  if (Array.isArray(attachments)) {
    for (const item of attachments) {
      pushValid(item);
      if (result.length >= MAX_ATTACHMENTS) break;
    }
  }
  if (attachment && result.length < MAX_ATTACHMENTS) {
    pushValid(attachment);
  }
  return result.slice(0, MAX_ATTACHMENTS);
}

function buildGeminiContentsAndSystem({ systemPrompt = '', messages = [], attachment = null, attachments = [] }) {
  const systemBlocks = [];
  if (systemPrompt && String(systemPrompt).trim().length > 0) {
    systemBlocks.push(String(systemPrompt).trim());
  }

  const rawTurns = [];
  const list = Array.isArray(messages) ? messages : [];

  list.forEach((msg) => {
    if (!msg) return;
    const text = msg.content ? String(msg.content).trim() : '';
    if (msg.role === 'system') {
      if (text) systemBlocks.push(text);
      return;
    }
    const role = msg.role === 'assistant' || msg.role === 'model' ? 'model' : 'user';
    if (text) {
      rawTurns.push({ role, parts: [{ text }] });
    }
  });

  // Merge consecutive turns of the same role (e.g. multiple user messages in a row)
  const contents = [];
  for (const turn of rawTurns) {
    const prev = contents[contents.length - 1];
    if (prev && prev.role === turn.role) {
      prev.parts.push(...turn.parts);
    } else {
      contents.push({ role: turn.role, parts: [...turn.parts] });
    }
  }

  // Attach multimodal inlineData (up to 15 items) to the last user turn (or create one if only attachments were sent)
  const normalizedAttachments = normalizeAttachmentList(attachment, attachments);
  if (normalizedAttachments.length > 0) {
    const inlineParts = normalizedAttachments.map((item) => ({
      inlineData: {
        mimeType: item.mimeType,
        data: item.data,
      },
    }));
    const last = contents[contents.length - 1];
    if (last && last.role === 'user') {
      last.parts.push(...inlineParts);
    } else {
      contents.push({ role: 'user', parts: inlineParts });
    }
  }

  // Gemini requires the first content turn to be 'user' (e.g. contact therapy opens with assistant greeting)
  if (contents.length > 0 && contents[0].role === 'model') {
    contents.unshift({ role: 'user', parts: [{ text: 'Inicio de sesión.' }] });
  }

  return {
    contents,
    mergedSystemPrompt: systemBlocks.join('\n\n'),
  };
}

function buildOpenAiCompatibleMessages({ systemPrompt = '', messages = [], attachment = null, attachments = [] }) {
  const out = [];
  const sysParts = [];
  if (systemPrompt && String(systemPrompt).trim().length > 0) {
    sysParts.push(String(systemPrompt).trim());
  }

  const list = Array.isArray(messages) ? messages : [];
  for (const msg of list) {
    if (!msg) continue;
    const text = msg.content ? String(msg.content).trim() : '';
    if (msg.role === 'system') {
      if (text) sysParts.push(text);
      continue;
    }
    if (!text) continue;
    const role = msg.role === 'assistant' || msg.role === 'model' ? 'assistant' : 'user';
    out.push({ role, content: text });
  }

  if (sysParts.length > 0) {
    out.unshift({ role: 'system', content: sysParts.join('\n\n') });
  }

  // Attach images (up to 15) as OpenAI vision content array on the last user message if applicable
  const normalizedAttachments = normalizeAttachmentList(attachment, attachments);
  const imageItems = normalizedAttachments.filter((item) => item.mimeType.startsWith('image/'));
  const nonImageItems = normalizedAttachments.filter((item) => !item.mimeType.startsWith('image/'));

  if (imageItems.length > 0) {
    const imageParts = imageItems.map((item) => ({
      type: 'image_url',
      image_url: { url: `data:${item.mimeType};base64,${item.data}` },
    }));
    const lastUserIdx = [...out].map((m) => m.role).lastIndexOf('user');
    if (lastUserIdx >= 0) {
      const prevText = typeof out[lastUserIdx].content === 'string'
        ? out[lastUserIdx].content
        : (imageItems.length > 1 ? 'Analiza estas imágenes.' : 'Analiza esta imagen.');
      out[lastUserIdx] = {
        role: 'user',
        content: [{ type: 'text', text: prevText }, ...imageParts],
      };
    } else {
      out.push({
        role: 'user',
        content: [
          { type: 'text', text: imageItems.length > 1 ? 'Analiza estas imágenes.' : 'Analiza esta imagen.' },
          ...imageParts,
        ],
      });
    }
  }

  // Archivos no compatibles con los respaldos (audio, PDF): se informa al modelo para que responda con honestidad
  if (nonImageItems.length > 0) {
    const types = [...new Set(nonImageItems.map((i) => i.mimeType))].join(', ');
    const note = `\n\n[Nota del sistema: el usuario adjuntó un archivo (${types}) que no puede procesarse en este momento. Indícale con amabilidad que lo vuelva a enviar en unos minutos o que describa su contenido por escrito.]`;
    const lastUserIdx = [...out].map((m) => m.role).lastIndexOf('user');
    if (lastUserIdx >= 0) {
      if (typeof out[lastUserIdx].content === 'string') {
        out[lastUserIdx] = { role: 'user', content: out[lastUserIdx].content + note };
      } else if (Array.isArray(out[lastUserIdx].content)) {
        out[lastUserIdx] = { role: 'user', content: [...out[lastUserIdx].content, { type: 'text', text: note.trim() }] };
      }
    } else {
      out.push({ role: 'user', content: note.trim() });
    }
  }

  return out;
}

async function callOpenAiCompatibleProvider({
  url,
  apiKey,
  models,
  extraHeaders = {},
  systemPrompt = '',
  messages = [],
  attachment = null,
  attachments = [],
  stream = false,
  onChunk = null,
}) {
  const formattedMessages = buildOpenAiCompatibleMessages({ systemPrompt, messages, attachment, attachments });
  if (formattedMessages.length === 0) return null;

  let lastError = null;
  for (const model of models) {
    try {
      const payload = {
        model,
        messages: formattedMessages,
        temperature: 0.7,
        max_tokens: 2048,
        stream,
      };
      if (url.includes('openrouter.ai')) {
        payload.reasoning = { effort: 'none' };
      }
      const headers = {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${apiKey}`,
        ...extraHeaders,
      };

      if (!stream) {
        const res = await axios.post(url, payload, { headers, timeout: 45000 });
        const text = res.data?.choices?.[0]?.message?.content;
        if (typeof text === 'string' && text.trim().length > 0) {
          return { reply: text.trim(), model };
        }
        lastError = new Error(`Respuesta vacía de ${model}`);
      } else {
        const res = await axios.post(url, payload, {
          headers,
          responseType: 'stream',
          timeout: 45000,
        });
        let fullText = '';
        let buffer = '';
        await new Promise((resolve, reject) => {
          res.data.on('data', (chunk) => {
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
                const delta = parsed?.choices?.[0]?.delta?.content;
                if (typeof delta === 'string' && delta.length > 0) {
                  fullText += delta;
                  if (typeof onChunk === 'function') onChunk(delta);
                }
              } catch (_) {}
            }
          });
          res.data.on('end', resolve);
          res.data.on('error', reject);
        });
        if (fullText.trim().length > 0) {
          return { reply: fullText.trim(), model };
        }
        lastError = new Error(`Stream vacío de ${model}`);
      }
    } catch (err) {
      lastError = err;
      const status = err.response?.status;
      if (status === 401 || status === 403) break;
    }
  }
  if (lastError) {
    console.warn(`[AI Fallback] Provider ${url} failed:`, lastError.response?.data?.error?.message || lastError.message);
  }
  return null;
}

async function tryFallbackProviders({ systemPrompt, messages, attachment, attachments = [], stream = false, onChunk = null }) {
  // 1. OpenRouter (modelos gratuitos con rotación automática)
  const orKey = (process.env.OPENROUTER_API_KEY || env.openRouterApiKey || '').trim();
  if (orKey) {
    const rawModels = (process.env.OPENROUTER_MODELS || env.openRouterModels || 'openrouter/free').split(',');
    const orModels = rawModels.map((m) => m.trim()).filter(Boolean);
    const orResult = await callOpenAiCompatibleProvider({
      url: 'https://openrouter.ai/api/v1/chat/completions',
      apiKey: orKey,
      models: orModels.length > 0 ? orModels : ['openrouter/free'],
      extraHeaders: {
        'HTTP-Referer': 'https://nexus-backend-b0vm.onrender.com',
        'X-Title': 'Nexus',
      },
      systemPrompt,
      messages,
      attachment,
      attachments,
      stream,
      onChunk,
    });
    if (orResult) return orResult;
  }

  // 2. Groq (respaldo gratuito ultrarrápido opcional)
  const groqKey = (process.env.GROQ_API_KEY || env.groqApiKey || '').trim();
  if (groqKey) {
    const groqModel = (process.env.GROQ_MODEL || env.groqModel || 'llama-3.3-70b-versatile').trim();
    const groqResult = await callOpenAiCompatibleProvider({
      url: 'https://api.groq.com/openai/v1/chat/completions',
      apiKey: groqKey,
      models: [groqModel, 'llama-3.1-8b-instant'],
      systemPrompt,
      messages,
      attachment,
      attachments,
      stream,
      onChunk,
    });
    if (groqResult) return groqResult;
  }

  return null;
}

/**
 * Llama al proveedor principal con soporte multimodal nativo y failover automático
 * a OpenRouter (:free) y Groq si el proveedor principal falla o llega a cuota.
 */
async function generateMultimodalReply({
  systemPrompt = '',
  messages = [],
  attachment = null,
  attachments = [],
  apiKeyOverride = null,
}) {
  const apiKey = (apiKeyOverride || env.geminiApiKey || '').trim();
  const hasFallback = Boolean(
    (process.env.OPENROUTER_API_KEY || env.openRouterApiKey || '').trim() ||
    (process.env.GROQ_API_KEY || env.groqApiKey || '').trim()
  );
  if (!apiKey && !hasFallback) {
    const err = new Error('GEMINI_API_KEY no configurada en el servidor.');
    err.statusCode = 503;
    err.code = 'AI_NOT_CONFIGURED';
    throw err;
  }

  const { contents, mergedSystemPrompt } = buildGeminiContentsAndSystem({
    systemPrompt,
    messages,
    attachment,
    attachments,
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

  if (apiKey) {
    for (const model of candidateModels) {
      try {
        const payload = {
          contents,
          generationConfig: model.startsWith('gemini-3')
            ? { ...baseGenerationConfig, thinkingConfig: { thinkingLevel: 'minimal' } }
            : baseGenerationConfig,
        };
        if (mergedSystemPrompt.length > 0) {
          payload.systemInstruction = {
            parts: [{ text: mergedSystemPrompt }],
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
        // Si es error de cuota o clave inválida de Gemini, pasar directo a respaldo
        if (status === 401 || status === 403 || status === 429) {
          break;
        }
      }
    }
  }

  // Failover automático a OpenRouter (:free) / Groq si el proveedor principal cayó o alcanzó cuota
  const fallbackReply = await tryFallbackProviders({
    systemPrompt: mergedSystemPrompt,
    messages,
    attachment,
    attachments,
    stream: false,
  });
  if (fallbackReply) {
    return fallbackReply;
  }

  const outErr = new Error(
    lastError?.response?.data?.error?.message ||
      lastError?.message ||
      'Error al comunicarse con el motor de IA.'
  );
  outErr.statusCode = lastError?.response?.status || 502;
  outErr.code = 'AI_UPSTREAM_ERROR';
  throw outErr;
}

/**
 * Streaming SSE en tiempo real con failover automático a OpenRouter (:free) y Groq.
 */
async function streamMultimodalReply({
  systemPrompt = '',
  messages = [],
  attachment = null,
  attachments = [],
  apiKeyOverride = null,
  onChunk,
}) {
  const apiKey = (apiKeyOverride || env.geminiApiKey || '').trim();
  const hasFallback = Boolean(
    (process.env.OPENROUTER_API_KEY || env.openRouterApiKey || '').trim() ||
    (process.env.GROQ_API_KEY || env.groqApiKey || '').trim()
  );
  if (!apiKey && !hasFallback) {
    const err = new Error('GEMINI_API_KEY no configurada en el servidor.');
    err.statusCode = 503;
    err.code = 'AI_NOT_CONFIGURED';
    throw err;
  }

  const { contents, mergedSystemPrompt } = buildGeminiContentsAndSystem({
    systemPrompt,
    messages,
    attachment,
    attachments,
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
  // Evita respuestas duplicadas: si ya se enviaron fragmentos al cliente, no se reintenta con otro proveedor
  let streamedSoFar = '';
  const trackedOnChunk = (text) => {
    streamedSoFar += text;
    if (typeof onChunk === 'function') onChunk(text);
  };

  if (apiKey) {
    for (const model of candidateModels) {
    if (streamedSoFar.length > 0) break;
    try {
      const payload = {
        contents,
        generationConfig: model.startsWith('gemini-3')
          ? { ...baseGenerationConfig, thinkingConfig: { thinkingLevel: 'minimal' } }
          : baseGenerationConfig,
      };
      if (mergedSystemPrompt.length > 0) {
        payload.systemInstruction = { parts: [{ text: mergedSystemPrompt }] };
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
                  trackedOnChunk(p.text);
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
  }

  // Si el proveedor principal ya envió parte de la respuesta y luego se cortó, se entrega lo recibido sin duplicar
  if (streamedSoFar.trim().length > 0) {
    return { reply: streamedSoFar, model: 'partial' };
  }

  // Failover automático en streaming a OpenRouter (:free) / Groq
  const fallbackStream = await tryFallbackProviders({
    systemPrompt: mergedSystemPrompt,
    messages,
    attachment,
    attachments,
    stream: true,
    onChunk,
  });
  if (fallbackStream) {
    return fallbackStream;
  }

  const outErr = new Error(lastError?.message || 'Error en streaming con el motor de IA.');
  outErr.statusCode = lastError?.response?.status || 502;
  outErr.code = 'AI_UPSTREAM_ERROR';
  throw outErr;
}

async function createLiveVoiceToken({ language = 'es', userName = '', apiKeyOverride = null } = {}) {
  const apiKey = (apiKeyOverride || env.geminiApiKey || '').trim();
  if (!apiKey) {
    const err = new Error('GEMINI_API_KEY no configurada en el servidor.');
    err.statusCode = 503;
    err.code = 'AI_NOT_CONFIGURED';
    throw err;
  }

  const now = new Date();
  const expireTime = new Date(now.getTime() + 30 * 60 * 1000).toISOString();
  const newSessionExpireTime = new Date(now.getTime() + 2 * 60 * 1000).toISOString();
  const cleanName = String(userName || '').trim();
  const cleanLang = String(language || 'es').trim() || 'es';
  const languageNames = {
    es: 'Español',
    en: 'English',
    de: 'Deutsch',
    fr: 'Français',
    pt: 'Português',
    it: 'Italiano',
  };
  const langLabel = languageNames[cleanLang] || cleanLang;

  const extraContextLines = [
    '',
    'Contexto de sesión actual:',
    `- Fecha y hora UTC: ${now.toISOString()}`,
    `- Idioma preferido del usuario: ${langLabel} (${cleanLang}). Responde siempre en ese idioma.`,
  ];
  if (cleanName) {
    extraContextLines.push(`- Nombre del usuario: ${cleanName}. Puedes dirigirte a la persona por su nombre con naturalidad y cercanía.`);
  }
  const fullSystemPrompt = `${AUREA_BASE_SYSTEM_PROMPT}\n${extraContextLines.join('\n')}`;

  const candidateModels = [
    'models/gemini-4-live',
    'models/gemini-2.5-flash-native-audio-preview-12-2025',
  ];

  let lastError = null;
  for (const model of candidateModels) {
    const bidiSetup = {
      model,
      generationConfig: {
        responseModalities: ['AUDIO'],
        speechConfig: {
          voiceConfig: {
            prebuiltVoiceConfig: {
              voiceName: 'Aoede',
            },
          },
        },
      },
      systemInstruction: {
        parts: [{ text: fullSystemPrompt }],
      },
      inputAudioTranscription: {},
      outputAudioTranscription: {},
    };

    const body = {
      uses: 1,
      expireTime,
      newSessionExpireTime,
      bidiGenerateContentSetup: bidiSetup,
    };

    try {
      const resp = await axios.post(
        'https://generativelanguage.googleapis.com/v1beta/auth_tokens',
        body,
        {
          headers: {
            'Content-Type': 'application/json',
            'x-goog-api-key': apiKey,
          },
          timeout: 20000,
        }
      );

      const token = resp.data?.name || resp.data?.token;
      if (token) {
        return {
          token,
          wsUrl: `wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContentConstrained?access_token=${encodeURIComponent(token)}`,
          model,
          voiceName: 'Aoede',
          persona: 'Áurea',
          expireTime,
          setupPayload: { setup: bidiSetup },
        };
      }
      lastError = new Error(`Respuesta sin token para ${model}`);
    } catch (err) {
      lastError = err;
      const status = err.response?.status;
      if (status === 401 || status === 403) {
        break;
      }
    }
  }

  const outErr = new Error(
    lastError?.response?.data?.error?.message ||
      lastError?.message ||
      'No se pudo iniciar la sesión de voz en tiempo real.'
  );
  outErr.statusCode = lastError?.response?.status || 502;
  outErr.code = 'LIVE_TOKEN_ERROR';
  throw outErr;
}

module.exports = {
  getQuotaStatus,
  consumeQuota,
  resetQuotaStore,
  generateMultimodalReply,
  streamMultimodalReply,
  createLiveVoiceToken,
  AUREA_BASE_SYSTEM_PROMPT,
};
