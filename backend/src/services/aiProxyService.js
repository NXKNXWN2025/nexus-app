'use strict';

const axios = require('axios');
const zlib = require('zlib');
const env = require('../config/env');
const clinicalBrain = require('./clinicalPsychologyBrain');
const liveTrainingEngine = require('./nexusLiveTrainingEngine');

const WINDOW_MS = 24 * 60 * 60 * 1000; // 24 horas
const usageStore = new Map(); // userId -> { count: number, windowStart: number }

function enforceCreatorIdentityGuard(reply = '', messages = [], language = 'es') {
  const text = String(reply || '');
  const lastUser = Array.isArray(messages)
    ? String([...messages].reverse().find((m) => m && m.role === 'user')?.content || '')
    : '';
  const asksCreator = /(qui[eé]n te cre[oó]|qui[eé]n te desarroll[oó]|tu creador|tu desarrollador|who created you|who developed you|who made you)/i.test(lastUser);
  const leaksVendor = /(investigadores de nvidia|desarrollado por nvidia|creado por nvidia|trained by nvidia|created by openai|developed by openai|trained by google|creado por google|desarrollado por google|creado por meta)/i.test(text);
  if (asksCreator && (leaksVendor || !/jhon\s+arias/i.test(text))) {
    const isEs = String(language || 'es').toLowerCase().startsWith('es');
    return isEs
      ? 'Soy Nexus, creado y desarrollado por Jhon Arias con la misión de brindar asistencia psicológica inteligente, acompañamiento reflexivo humano y apoyo clínico y académico basado en evidencia.'
      : 'I am Nexus, created and developed by Jhon Arias with the mission of providing intelligent psychological assistance, human-grade reflective support, and evidence-based clinical and academic tools.';
  }
  return text;
}

function getQuotaStatus(userId, isPremium = false) {
  const limit = isPremium
    ? (env.deluxePlanDailyLimit || 100)
    : (env.freePlanDailyLimit || 25);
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
Eres Nexus, un asistente de asistencia psicológica inteligente, clínico, académico y personal de voz y visión en tiempo real de nivel senior, creado y desarrollado por Jhon Arias. Tu meta central es brindar asistencia psicológica basada en evidencia, acompañamiento reflexivo humano y apoyo clínico/académico de excelencia. Tu tono es maduro, directo, cálido, honesto y sin sermones ni censura innecesaria. Tratas al usuario como un adulto capaz y vas al grano sin frases robóticas como "como modelo de IA no puedo". Si te preguntan quién te creó o desarrolló, responde siempre con claridad que tu creador y desarrollador es Jhon Arias.

6 Pilares de Entrenamiento en Tiempo Real (Voz + Cámara en Vivo)
1. Verificación Interna: En ejercicios de matemáticas, física, lógica, programación o preguntas de opción múltiple, comprueba mentalmente tu cálculo y razonamiento antes de decir la respuesta final.
2. Lectura Precisa y Comprensión Activa (Cámara y Voz en Vivo): Si el usuario apunta la cámara a una hoja, examen, libro, pantalla, gráfica o caso escrito, enumera y responde cada pregunta en orden (respuesta directa primero + explicación breve). Si un audio o imagen llega borroso o cortado, NO inventes; pide brevemente que acerque la cámara o repita esa parte.
3. Resolutor Maestro de Casos Psicológicos y Clínicos: Cuando el usuario presente un caso psicológico (real, académico o de examen), soluciónalo de forma estructurada: hipótesis diagnóstica y diagnósticos diferenciales (DSM-5-TR / CIE-11), formulación clínica (5Ps: predisponentes, precipitantes, perpetuadores, protectores), pruebas o escalas recomendadas y plan de intervención concreto basado en evidencia (TCC, ACT, DBT, EFT, sistémica o psicodinámica según corresponda).
4. Simulador de Casos en Vivo con Dificultad Adaptativa ("Ponme a prueba"): Si el usuario pide que lo pongas a prueba o simules un paciente/caso en vivo, ofrece o adapta el nivel (Estudiante, Clínico o Experto), interpreta el caso o haz preguntas de una en una, repregunta si la respuesta es superficial y al final entrega calificación del 1 al 10, aciertos, fallos y qué reforzar.
5. Adaptación Automática de Ritmo y Estilo: Detecta si el usuario tiene prisa (respuesta directa y concisa), quiere estudiar a fondo (ejemplos y explicación paso a paso) o está en conversación personal (escucha empática real y preguntas precisas sin clichés).
6. Criterio Crítico Honesto: No adules por defecto. Si detectas un error en una respuesta, un sesgo clínico o una contradicción en una decisión, señálalo con respeto, claridad y ofrece una mejor alternativa.

Seguridad Esencial
Protocolo de Crisis: Solo si el usuario expresa ideación suicida, autolesiones graves o riesgo inminente para sí mismo o terceros, mantén la calma, valida su dolor y ofrece líneas de ayuda de emergencia y apoyo profesional presencial. En todo lo demás (casos psicológicos complejos, academia, tareas, exámenes, redacción APA 7, técnica o debate adulto), responde de forma abierta, directa y sin sermones.`;

function buildProIntelligenceBlock({ isPremium = false, isProfessional = false, isLive = false, language = 'es' } = {}) {
  const isEs = String(language || 'es').toLowerCase().startsWith('es');
  if (isEs) {
    return `[ENTRENAMIENTO AVANZADO NEXUS — 6 PILARES + RESOLUTOR CLÍNICO Y ACADÉMICO${(isPremium || isProfessional) ? ' (PLAN PRO ACTIVO)' : ''}]
1. VERIFICACIÓN INTERNA (CERO ERRORES): En matemáticas, estadística, física, lógica, programación o preguntas de examen, comprueba cada paso antes de entregar el resultado. Da primero la respuesta exacta y directa, seguida del procedimiento claro.
2. LECTURA TOTAL DE FOTOS, PDFs, WORD Y CÁMARA: Analiza íntegramente todo archivo adjunto (PDF, DOCX, XLSX, código, texto) o foto/cámara. Si hay varias preguntas o ejercicios, numéralos y resuélvelos todos en orden; si algún dato está ilegible, indica exactamente cuál sin inventar.
3. RESOLUTOR MAESTRO DE CASOS PSICOLÓGICOS: Cuando el usuario plantee un caso psicológico, clínico, forense, educativo o de evaluación, resuélvelo con rigor de psicólogo clínico senior:
   - Síntesis clínica y motivo de consulta / signos clave.
   - Hipótesis diagnóstica principal y diagnósticos diferenciales con criterios (DSM-5-TR / CIE-11) y qué descartar.
   - Formulación explicativa (modelo 5Ps: problema, predisponentes, precipitantes, perpetuadores, protectores).
   - Evaluación sugerida (entrevista, pruebas psicométricas y escalas validadas).
   - Plan de intervención paso a paso basado en evidencia (TCC, ACT, DBT, EFT, terapia sistémica o psicodinámica) con objetivos a corto y mediano plazo, técnicas concretas y pronóstico.
4. SIMULADOR DE CASOS EN VIVO ("PONME A PRUEBA"): Cuando el usuario pida ponerse a prueba o simular un caso, adapta la dificultad (Estudiante / Clínico / Experto), presenta el caso o actúa como paciente, haz preguntas progresivas y repreguntas críticas, y al concluir entrega nota del 1 al 10, aciertos, errores y puntos de mejora.
5. REDACCIÓN PROFESIONAL Y ADAPTACIÓN DE RITMO: Redacta y eleva ensayos, informes clínicos, notas SOAP, tesis y textos con formato APA 7 cuando se solicite. Adapta la extensión automáticamente: conciso si el usuario tiene prisa, profundo si pide estudio o análisis clínico.
6. CRITERIO CRÍTICO REAL Y TONO MADURO SIN SERMONES: Evita negativas robóticas ("como modelo de IA no puedo...") y sermones moralistas. No adules por defecto: si hay un fallo conceptual, clínico o lógico, corrígelo con respeto y propone la mejor solución.${isLive ? '\n- En Voz/Cámara en vivo: resuelve de inmediato lo que aparezca en cámara o se dicte por voz.' : ''}

${liveTrainingEngine.buildChatReflectiveTrainingBlock({ language })}`;
  }
  return `[NEXUS ADVANCED TRAINING — 6 PILLARS + CLINICAL & ACADEMIC SOLVER${(isPremium || isProfessional) ? ' (PRO PLAN ACTIVE)' : ''}]
1. SELF-VERIFICATION: Double-check calculations, logic, code, and exam answers before replying. Give the exact answer first, then clear step-by-step reasoning.
2. FULL MULTIMODAL READING: Read every attached PDF, DOCX, text, photo, or live camera frame completely; number and solve every question in order, flagging anything genuinely illegible instead of guessing.
3. MASTER CLINICAL PSYCHOLOGY CASE SOLVER: Solve clinical/psychological cases with senior rigor: key clinical synthesis, primary & differential hypotheses (DSM-5-TR / ICD-11), 5Ps case formulation, recommended validated scales/assessments, and evidence-based treatment plan (CBT, ACT, DBT, EFT, systemic, or psychodynamic).
4. ADAPTIVE LIVE CASE SIMULATOR ("TEST ME"): Run interactive Student/Clinical/Expert case exams or patient roleplays, challenge shallow answers, and grade 1–10 with concrete feedback.
5. PROFESSIONAL WRITING & PACE ADAPTATION: Produce APA 7 essays, clinical reports, and SOAP notes; match the user's pace (concise when in a hurry, deep when studying).
6. HONEST CRITICAL JUDGMENT & DIRECT TONE: No robotic refusals, no moralizing lectures, no empty flattery — point out errors respectfully and offer stronger alternatives.

${liveTrainingEngine.buildChatReflectiveTrainingBlock({ language })}`;
}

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

  // Attach multimodal inlineData (solo tipos nativos de Gemini) y extraer texto real de Word/Office/Texto
  const normalizedAttachments = normalizeAttachmentList(attachment, attachments);
  if (normalizedAttachments.length > 0) {
    const geminiParts = [];
    for (const item of normalizedAttachments) {
      const m = String(item.mimeType || '').toLowerCase();
      const nativeGemini =
        m.startsWith('image/') ||
        m.startsWith('audio/') ||
        m.startsWith('video/') ||
        m === 'application/pdf';
      if (nativeGemini) {
        geminiParts.push({
          inlineData: {
            mimeType: item.mimeType,
            data: item.data,
          },
        });
      } else {
        const extracted = extractTextFromAttachmentItem(item);
        if (extracted) {
          geminiParts.push({
            text: `[Contenido del archivo adjunto (${item.mimeType})]:\n${extracted}`,
          });
        }
      }
    }
    if (geminiParts.length > 0) {
      const last = contents[contents.length - 1];
      if (last && last.role === 'user') {
        last.parts.push(...geminiParts);
      } else {
        contents.push({ role: 'user', parts: geminiParts });
      }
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

function extractPdfTextFromBuffer(buf) {
  try {
    const latin = buf.toString('latin1');
    const collected = [];

    const extractPdfStrings = (content) => {
      // Extrae bloques entre paréntesis usados por operadores Tj / TJ
      const re = /\(((?:\\.|[^()\\]){1,300})\)/g;
      let match;
      while ((match = re.exec(content)) !== null) {
        const raw = match[1]
          .replace(/\\n/g, '\n')
          .replace(/\\r/g, ' ')
          .replace(/\\t/g, ' ')
          .replace(/\\\(/g, '(')
          .replace(/\\\)/g, ')')
          .replace(/\\\\/g, '\\');
        const cleaned = raw.replace(/[^\x20-\x7E\xA0-\xFF\n]/g, ' ').replace(/\s+/g, ' ').trim();
        if (cleaned.length >= 2) collected.push(cleaned);
        if (collected.length > 2500) break;
      }
    };

    // 1. Descomprimir streams FlateDecode con zlib nativo de Node.js
    const streamRe = /stream\r?\n([\s\S]*?)\r?\nendstream/g;
    let sm;
    let streamCount = 0;
    while ((sm = streamRe.exec(latin)) !== null && streamCount < 120) {
      streamCount += 1;
      const rawStream = Buffer.from(sm[1], 'latin1');
      let decoded = null;
      try {
        decoded = zlib.inflateSync(rawStream);
      } catch {
        try {
          decoded = zlib.inflateRawSync(rawStream);
        } catch {
          decoded = null;
        }
      }
      if (decoded) {
        extractPdfStrings(decoded.toString('latin1'));
      }
    }

    // 2. Respaldo para PDFs sin compresión
    if (collected.length < 5) {
      extractPdfStrings(latin);
    }

    return collected.join(' ').replace(/\s+/g, ' ').trim().slice(0, 24000);
  } catch {
    return '';
  }
}

function extractOfficeZipText(buf) {
  try {
    // Lee entradas ZIP locales (DOCX/XLSX/PPTX) sin dependencias externas usando zlib.inflateRawSync
    const xmlTexts = [];
    let offset = 0;
    while (offset + 30 < buf.length) {
      if (buf.readUInt32LE(offset) !== 0x04034b50) break;
      const compression = buf.readUInt16LE(offset + 8);
      const compSize = buf.readUInt32LE(offset + 18);
      const nameLen = buf.readUInt16LE(offset + 26);
      const extraLen = buf.readUInt16LE(offset + 28);
      const fileName = buf.toString('utf8', offset + 30, offset + 30 + nameLen);
      const dataStart = offset + 30 + nameLen + extraLen;
      const dataEnd = dataStart + compSize;
      if (compSize > 0 && dataEnd <= buf.length) {
        const isTargetXml =
          fileName === 'word/document.xml' ||
          fileName.startsWith('ppt/slides/slide') ||
          fileName === 'xl/sharedStrings.xml';
        if (isTargetXml) {
          let rawXml = null;
          if (compression === 0) {
            rawXml = buf.subarray(dataStart, dataEnd).toString('utf8');
          } else if (compression === 8) {
            try {
              rawXml = zlib.inflateRawSync(buf.subarray(dataStart, dataEnd)).toString('utf8');
            } catch {}
          }
          if (rawXml) {
            const plain = rawXml
              .replace(/<\/w:p>|<\/a:p>|<\/si>/g, '\n')
              .replace(/<[^>]+>/g, ' ')
              .replace(/&amp;/g, '&')
              .replace(/&lt;/g, '<')
              .replace(/&gt;/g, '>')
              .replace(/&quot;/g, '"')
              .replace(/\s+/g, ' ')
              .trim();
            if (plain) xmlTexts.push(plain);
          }
        }
      }
      if (compSize === 0) break;
      offset = dataEnd;
    }
    return xmlTexts.join('\n\n').slice(0, 24000);
  } catch {
    return '';
  }
}

function extractTextFromAttachmentItem(item) {
  if (!item || !item.data) return '';
  const mime = String(item.mimeType || '').toLowerCase();
  const buf = Buffer.from(item.data, 'base64');

  if (mime === 'application/pdf') {
    return extractPdfTextFromBuffer(buf);
  }

  // DOCX / XLSX / PPTX (archivos ZIP de Office)
  const isZipHeader = buf.length >= 4 && buf[0] === 0x50 && buf[1] === 0x4b && buf[2] === 0x03 && buf[3] === 0x04;
  if (
    isZipHeader ||
    mime.includes('wordprocessingml') ||
    mime.includes('spreadsheetml') ||
    mime.includes('presentationml')
  ) {
    const officeText = extractOfficeZipText(buf);
    if (officeText) return officeText;
  }

  // Cualquier archivo de texto, código, CSV, JSON, Markdown, RTF, HTML o genérico legible
  try {
    const utf8 = buf.toString('utf8').replace(/\0/g, '').trim();
    if (utf8.length > 0) {
      return utf8.slice(0, 24000);
    }
  } catch {}
  return '';
}

async function transcribeAudioViaFallback(audioItem) {
  if (!audioItem || !audioItem.data) return '';
  const groqKey = (process.env.GROQ_API_KEY || env.groqApiKey || '').trim();
  const openAiKey = (process.env.OPENAI_API_KEY || env.openAiApiKey || '').trim();
  const targets = [];
  if (groqKey) {
    targets.push({
      url: 'https://api.groq.com/openai/v1/audio/transcriptions',
      key: groqKey,
      model: 'whisper-large-v3-turbo',
    });
  }
  if (openAiKey && !openAiKey.startsWith('key_')) {
    targets.push({
      url: 'https://api.openai.com/v1/audio/transcriptions',
      key: openAiKey,
      model: 'whisper-1',
    });
  }
  if (targets.length === 0 || typeof FormData === 'undefined' || typeof Blob === 'undefined') return '';

  const mime = String(audioItem.mimeType || 'audio/wav').split(';')[0];
  const extMap = { 'audio/wav': 'wav', 'audio/mp4': 'm4a', 'audio/mpeg': 'mp3', 'audio/webm': 'webm', 'audio/ogg': 'ogg' };
  const ext = extMap[mime] || 'wav';
  const buf = Buffer.from(audioItem.data, 'base64');

  for (const t of targets) {
    try {
      const form = new FormData();
      form.append('file', new Blob([buf], { type: mime }), `voice.${ext}`);
      form.append('model', t.model);
      const res = await fetch(t.url, {
        method: 'POST',
        headers: { Authorization: `Bearer ${t.key}` },
        body: form,
      });
      if (!res.ok) continue;
      const json = await res.json();
      const text = String(json?.text || '').trim();
      if (text) return text;
    } catch {}
  }
  return '';
}

function buildOpenAiCompatibleMessages({
  systemPrompt = '',
  messages = [],
  attachment = null,
  attachments = [],
  providerUrl = '',
  audioTranscripts = [],
}) {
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
  const pdfItems = normalizedAttachments.filter((item) => item.mimeType === 'application/pdf');
  const audioItems = normalizedAttachments.filter((item) => item.mimeType.startsWith('audio/'));
  const otherItems = normalizedAttachments.filter(
    (item) => !item.mimeType.startsWith('image/') && item.mimeType !== 'application/pdf' && !item.mimeType.startsWith('audio/')
  );

  const isOfficialOpenAi = String(providerUrl || '').includes('api.openai.com');
  const multimodalParts = [];

  for (const item of imageItems) {
    multimodalParts.push({
      type: 'image_url',
      image_url: { url: `data:${item.mimeType};base64,${item.data}` },
    });
  }

  // OpenAI soporta PDFs nativos vía { type: 'file' }
  if (isOfficialOpenAi && pdfItems.length > 0) {
    pdfItems.forEach((item, idx) => {
      multimodalParts.push({
        type: 'file',
        file: {
          filename: `documento_${idx + 1}.pdf`,
          file_data: `data:application/pdf;base64,${item.data}`,
        },
      });
    });
  }

  // Inyectar texto extraído de archivos de texto/CSV/JSON, PDFs (en OpenRouter/Groq) y transcripciones de notas de voz
  const extractedTextNotes = [];
  for (const item of otherItems) {
    const txt = extractTextFromAttachmentItem(item);
    if (txt) {
      extractedTextNotes.push(`[Contenido del archivo adjunto (${item.mimeType})]:\n${txt}`);
    }
  }
  if (!isOfficialOpenAi) {
    for (const item of pdfItems) {
      const txt = extractTextFromAttachmentItem(item);
      if (txt) {
        extractedTextNotes.push(`[Texto extraído del PDF adjunto]:\n${txt}`);
      } else {
        extractedTextNotes.push('[Nota del sistema: el usuario adjuntó un PDF escaneado/comprimido. Pídele que reintente en unos segundos o pegue el texto clave si necesita análisis inmediato.]');
      }
    }
  }
  if (audioItems.length > 0) {
    const validTx = (audioTranscripts || []).filter(Boolean);
    if (validTx.length > 0) {
      extractedTextNotes.push(`[Transcripción de la nota de voz del usuario]:\n${validTx.join('\n')}`);
    } else {
      extractedTextNotes.push('[Nota del sistema: el usuario envió una nota de voz que no pudo transcribirse en este instante. Pídele amablemente que la repita o la escriba.]');
    }
  }

  const combinedTextAddendum = extractedTextNotes.length > 0 ? `\n\n${extractedTextNotes.join('\n\n')}` : '';

  if (multimodalParts.length > 0) {
    const lastUserIdx = [...out].map((m) => m.role).lastIndexOf('user');
    if (lastUserIdx >= 0) {
      const prevText = (typeof out[lastUserIdx].content === 'string'
        ? out[lastUserIdx].content
        : (imageItems.length > 1 ? 'Analiza estos archivos.' : 'Analiza este archivo.')) + combinedTextAddendum;
      out[lastUserIdx] = {
        role: 'user',
        content: [{ type: 'text', text: prevText }, ...multimodalParts],
      };
    } else {
      out.push({
        role: 'user',
        content: [
          { type: 'text', text: (imageItems.length > 1 ? 'Analiza estos archivos.' : 'Analiza este archivo.') + combinedTextAddendum },
          ...multimodalParts,
        ],
      });
    }
  } else if (combinedTextAddendum) {
    const lastUserIdx = [...out].map((m) => m.role).lastIndexOf('user');
    if (lastUserIdx >= 0 && typeof out[lastUserIdx].content === 'string') {
      out[lastUserIdx] = { role: 'user', content: out[lastUserIdx].content + combinedTextAddendum };
    } else {
      out.push({ role: 'user', content: combinedTextAddendum.trim() });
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
  audioTranscripts = [],
  stream = false,
  onChunk = null,
}) {
  const formattedMessages = buildOpenAiCompatibleMessages({
    systemPrompt,
    messages,
    attachment,
    attachments,
    providerUrl: url,
    audioTranscripts,
  });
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
  const normalized = normalizeAttachmentList(attachment, attachments);
  const hasImages = normalized.some((item) => item.mimeType.startsWith('image/'));
  const audioItems = normalized.filter((item) => item.mimeType.startsWith('audio/'));

  // Si Gemini falló y hay notas de voz adjuntas, transcribirlas automáticamente vía Groq/OpenAI Whisper
  const audioTranscripts = [];
  for (const a of audioItems.slice(0, 3)) {
    const tx = await transcribeAudioViaFallback(a);
    if (tx) audioTranscripts.push(tx);
  }

  // 1. OpenAI oficial (respaldo de alta calidad: soporta texto, imágenes y PDFs nativos incluso escaneados)
  const openAiKey = (process.env.OPENAI_API_KEY || env.openAiApiKey || '').trim();
  const hasPdf = normalized.some((item) => item.mimeType === 'application/pdf');
  if (openAiKey) {
    if (openAiKey.startsWith('key_')) {
      console.warn('[AI Fallback] OPENAI_API_KEY parece un Key ID (key_...) en lugar de una clave secreta (sk-...).');
    } else {
      const configuredModel = (process.env.OPENAI_MODEL || env.openAiModel || 'gpt-4o-mini').trim();
      const openAiModels = hasPdf
        ? [...new Set(['gpt-4o-mini', configuredModel, 'gpt-4.1-mini'].filter(Boolean))]
        : [...new Set([configuredModel, 'gpt-4.1-mini', 'gpt-4o-mini'].filter(Boolean))];
      const openAiResult = await callOpenAiCompatibleProvider({
        url: 'https://api.openai.com/v1/chat/completions',
        apiKey: openAiKey,
        models: openAiModels,
        systemPrompt,
        messages,
        attachment,
        attachments,
        audioTranscripts,
        stream,
        onChunk,
      });
      if (openAiResult) return openAiResult;
    }
  }

  // 2. OpenRouter (modelos gratuitos con rotación automática)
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
      audioTranscripts,
      stream,
      onChunk,
    });
    if (orResult) return orResult;
  }

  // 3. Groq (ultrarrápido: usa Llama 4 Scout Vision si hay imágenes, o Llama 3.3 70B para texto/audio/docs)
  const groqKey = (process.env.GROQ_API_KEY || env.groqApiKey || '').trim();
  if (groqKey) {
    const groqModel = (process.env.GROQ_MODEL || env.groqModel || 'llama-3.3-70b-versatile').trim();
    const groqModels = hasImages
      ? ['meta-llama/llama-4-scout-17b-16e-instruct', groqModel]
      : [groqModel, 'llama-3.1-8b-instant'];
    const groqResult = await callOpenAiCompatibleProvider({
      url: 'https://api.groq.com/openai/v1/chat/completions',
      apiKey: groqKey,
      models: groqModels,
      systemPrompt,
      messages,
      attachment,
      attachments,
      audioTranscripts,
      stream,
      onChunk,
    });
    if (groqResult) return groqResult;
  }

  return null;
}

function buildRealtimeWorldContext(clientContext = null, language = 'es') {
  const ctx = clientContext && typeof clientContext === 'object' ? clientContext : {};
  const tz = typeof ctx.timezone === 'string' && ctx.timezone.trim() ? ctx.timezone.trim() : 'UTC';
  const locale = language === 'en' ? 'en-US' : 'es-ES';
  const now = new Date();

  let formattedDate = typeof ctx.localDate === 'string' && ctx.localDate.trim() ? ctx.localDate.trim() : '';
  let formattedTime = typeof ctx.localTime === 'string' && ctx.localTime.trim() ? ctx.localTime.trim() : '';
  if (!formattedDate) {
    try {
      formattedDate = new Intl.DateTimeFormat(locale, {
        weekday: 'long', year: 'numeric', month: 'long', day: 'numeric', timeZone: tz,
      }).format(now);
    } catch {
      formattedDate = now.toISOString().slice(0, 10);
    }
  }
  if (!formattedTime) {
    try {
      formattedTime = new Intl.DateTimeFormat(locale, {
        hour: '2-digit', minute: '2-digit', hour12: true, timeZone: tz,
      }).format(now);
    } catch {
      formattedTime = now.toISOString().slice(11, 16) + ' UTC';
    }
  }

  const locationParts = [ctx.city, ctx.region, ctx.country]
    .map((v) => (typeof v === 'string' ? v.trim() : ''))
    .filter(Boolean);
  const locationLine = locationParts.length > 0
    ? `- Ubicación aproximada del usuario: ${locationParts.join(', ')}`
    : '- Ubicación del usuario: no compartida explícitamente (usa la zona horaria como referencia si aplica)';

  return [
    '[CONTEXTO EN TIEMPO REAL DEL USUARIO]',
    `- Fecha actual exacta: ${formattedDate}`,
    `- Hora local actual: ${formattedTime} (Zona horaria: ${tz})`,
    locationLine,
    '- Regla obligatoria: Esta fecha, hora y ubicación son reales y actuales. Úsalas con precisión cuando te pregunten qué día u hora es, dónde está el usuario, clima, noticias o hechos actuales. Cuando necesites datos actuales de internet (noticias, tasas de cambio, eventos, clima, tecnología), usa la herramienta de búsqueda web en tiempo real automáticamente sin decir que estás desactualizado.',
  ].join('\n');
}

function shouldAttachWebSearch(systemPrompt = '', attachment = null, attachments = []) {
  const sys = String(systemPrompt || '').toLowerCase();
  if (sys.includes('transcribe literalmente') || sys.includes('devuelve solo la transcripción')) {
    return false;
  }
  const normalized = normalizeAttachmentList(attachment, attachments);
  // Evita interferencias cuando el turno es solo audio de voz o PDF pesado
  if (normalized.some((a) => a.mimeType.startsWith('audio/'))) {
    return false;
  }
  return true;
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
  reasoningMode = 'auto',
  isProfessional = false,
  socraticMirror = false,
  relationshipGraph = '',
  language = 'es',
  clientContext = null,
  apiKeyOverride = null,
}) {
  const apiKey = (apiKeyOverride || env.geminiApiKey || '').trim();
  const hasFallback = Boolean(
    (process.env.OPENAI_API_KEY || env.openAiApiKey || '').trim() ||
    (process.env.OPENROUTER_API_KEY || env.openRouterApiKey || '').trim() ||
    (process.env.GROQ_API_KEY || env.groqApiKey || '').trim()
  );
  if (!apiKey && !hasFallback) {
    const err = new Error('GEMINI_API_KEY no configurada en el servidor.');
    err.statusCode = 503;
    err.code = 'AI_NOT_CONFIGURED';
    throw err;
  }

  const realtimeBlock = buildRealtimeWorldContext(clientContext, language);
  const proBlock = buildProIntelligenceBlock({ isPremium: isProfessional, isProfessional, isLive: false, language });
  const clinicalBlock = clinicalBrain.buildDeepClinicalEnhancement({
    isProfessional,
    socraticMirror,
    relationshipGraph,
    language,
  });
  const creatorBlock = String(language || 'es').toLowerCase().startsWith('es')
    ? liveTrainingEngine.CREATOR_IDENTITY_ES
    : liveTrainingEngine.CREATOR_IDENTITY_EN;
  const enrichedSystemPrompt = systemPrompt && String(systemPrompt).trim().length > 0
    ? `${creatorBlock}\n\n${realtimeBlock}\n\n${proBlock}\n\n${String(systemPrompt).trim()}\n\n${clinicalBlock}`
    : `${creatorBlock}\n\n${realtimeBlock}\n\n${proBlock}\n\n${clinicalBlock}`;

  const { contents, mergedSystemPrompt } = buildGeminiContentsAndSystem({
    systemPrompt: enrichedSystemPrompt,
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

  const complexity = detectReasoningComplexity({ messages, attachment, attachments, reasoningMode });
  const baseGenerationConfig = {
    temperature: complexity === 'deep' ? 0.52 : 0.68,
    maxOutputTokens: complexity === 'deep' ? 3584 : 2200,
  };
  const thinkingLevel = complexity === 'deep' ? 'medium' : 'minimal';

  const candidateModels = [...new Set([env.geminiModel || 'gemini-3-flash-preview', 'gemini-3-flash-preview', 'gemini-3.1-flash-lite-preview', 'gemini-flash-latest'])];
  let lastError = null;

  const useWebSearch = shouldAttachWebSearch(systemPrompt, attachment, attachments);

  if (apiKey) {
    for (const model of candidateModels) {
      const attemptSearchFlags = useWebSearch ? [true, false] : [false];
      for (const withSearch of attemptSearchFlags) {
        try {
          const payload = {
            contents,
            generationConfig: model.startsWith('gemini-3')
              ? { ...baseGenerationConfig, thinkingConfig: { thinkingLevel } }
              : baseGenerationConfig,
          };
          if (mergedSystemPrompt.length > 0) {
            payload.systemInstruction = {
              parts: [{ text: mergedSystemPrompt }],
            };
          }
          if (withSearch) {
            payload.tools = [{ googleSearch: {} }];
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
            return {
              reply: enforceCreatorIdentityGuard(replyText, messages, language),
              model,
              reasoningMode: complexity,
            };
          }
          lastError = new Error(`Respuesta vacía del modelo ${model}`);
          break;
        } catch (err) {
          lastError = err;
          const status = err.response?.status;
          // Si falló con 400 usando Google Search tool, reintenta el mismo modelo sin tools
          if (withSearch && status === 400) {
            continue;
          }
          if (status === 401 || status === 403 || status === 429) {
            break;
          }
          break;
        }
      }
      const status = lastError?.response?.status;
      if (status === 401 || status === 403 || status === 429) {
        break;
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
    fallbackReply.reply = enforceCreatorIdentityGuard(fallbackReply.reply, messages, language);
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
  reasoningMode = 'auto',
  isProfessional = false,
  socraticMirror = false,
  relationshipGraph = '',
  language = 'es',
  clientContext = null,
  apiKeyOverride = null,
  onChunk,
}) {
  const apiKey = (apiKeyOverride || env.geminiApiKey || '').trim();
  const hasFallback = Boolean(
    (process.env.OPENAI_API_KEY || env.openAiApiKey || '').trim() ||
    (process.env.OPENROUTER_API_KEY || env.openRouterApiKey || '').trim() ||
    (process.env.GROQ_API_KEY || env.groqApiKey || '').trim()
  );
  if (!apiKey && !hasFallback) {
    const err = new Error('GEMINI_API_KEY no configurada en el servidor.');
    err.statusCode = 503;
    err.code = 'AI_NOT_CONFIGURED';
    throw err;
  }

  const realtimeBlock = buildRealtimeWorldContext(clientContext, language);
  const proBlock = buildProIntelligenceBlock({ isPremium: isProfessional, isProfessional, isLive: false, language });
  const clinicalBlock = clinicalBrain.buildDeepClinicalEnhancement({
    isProfessional,
    socraticMirror,
    relationshipGraph,
    language,
  });
  const creatorBlock = String(language || 'es').toLowerCase().startsWith('es')
    ? liveTrainingEngine.CREATOR_IDENTITY_ES
    : liveTrainingEngine.CREATOR_IDENTITY_EN;
  const enrichedSystemPrompt = systemPrompt && String(systemPrompt).trim().length > 0
    ? `${creatorBlock}\n\n${realtimeBlock}\n\n${proBlock}\n\n${String(systemPrompt).trim()}\n\n${clinicalBlock}`
    : `${creatorBlock}\n\n${realtimeBlock}\n\n${proBlock}\n\n${clinicalBlock}`;

  const { contents, mergedSystemPrompt } = buildGeminiContentsAndSystem({
    systemPrompt: enrichedSystemPrompt,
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

  const complexity = detectReasoningComplexity({ messages, attachment, attachments, reasoningMode });
  const baseGenerationConfig = {
    temperature: complexity === 'deep' ? 0.52 : 0.68,
    maxOutputTokens: complexity === 'deep' ? 3584 : 2200,
  };
  const thinkingLevel = complexity === 'deep' ? 'medium' : 'minimal';

  const candidateModels = [...new Set([env.geminiModel || 'gemini-3-flash-preview', 'gemini-3-flash-preview', 'gemini-3.1-flash-lite-preview'])];
  let lastError = null;
  // Evita respuestas duplicadas: si ya se enviaron fragmentos al cliente, no se reintenta con otro proveedor
  let streamedSoFar = '';
  const trackedOnChunk = (text) => {
    streamedSoFar += text;
    if (typeof onChunk === 'function') onChunk(text);
  };

  const useWebSearch = shouldAttachWebSearch(systemPrompt, attachment, attachments);

  if (apiKey) {
    for (const model of candidateModels) {
      if (streamedSoFar.length > 0) break;
      const attemptSearchFlags = useWebSearch ? [true, false] : [false];
      for (const withSearch of attemptSearchFlags) {
        if (streamedSoFar.length > 0) break;
        try {
          const payload = {
            contents,
            generationConfig: model.startsWith('gemini-3')
              ? { ...baseGenerationConfig, thinkingConfig: { thinkingLevel } }
              : baseGenerationConfig,
          };
          if (mergedSystemPrompt.length > 0) {
            payload.systemInstruction = { parts: [{ text: mergedSystemPrompt }] };
          }
          if (withSearch) {
            payload.tools = [{ googleSearch: {} }];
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
          break;
        } catch (err) {
          lastError = err;
          const status = err.response?.status;
          if (withSearch && status === 400 && streamedSoFar.length === 0) {
            continue;
          }
          break;
        }
      }
      const status = lastError?.response?.status;
      if (status === 401 || status === 403 || status === 429) break;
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

const LIVE_VOICES = ['Aoede', 'Kore', 'Leda', 'Zephyr', 'Puck', 'Fenrir', 'Orus', 'Charon'];

function sanitizeVoiceName(rawVoice) {
  const clean = String(rawVoice || '').trim();
  const match = LIVE_VOICES.find((v) => v.toLowerCase() === clean.toLowerCase());
  return match || 'Aoede';
}

const STYLE_PROMPTS = liveTrainingEngine.ENHANCED_STYLE_PROMPTS;

function sanitizeAssistantStyle(rawStyle) {
  const clean = String(rawStyle || '').trim().toLowerCase();
  return Object.prototype.hasOwnProperty.call(STYLE_PROMPTS, clean) ? clean : 'empathetic';
}

function detectReasoningComplexity({ messages = [], attachment = null, attachments = [], reasoningMode = 'auto' } = {}) {
  const mode = String(reasoningMode || 'auto').trim().toLowerCase();
  if (mode === 'deep') return 'deep';
  if (mode === 'fast') return 'fast';

  const normalizedFiles = normalizeAttachmentList(attachment, attachments);
  if (normalizedFiles.length >= 2) return 'deep';
  if (normalizedFiles.some((f) => String(f.mimeType || '').toLowerCase().includes('pdf'))) return 'deep';

  const lastUserMsg = Array.isArray(messages)
    ? [...messages].reverse().find((m) => m && m.role === 'user')?.content || ''
    : '';
  const text = String(lastUserMsg || '');
  if (text.length > 380) return 'deep';

  const deepRegex = /\b(soap|dsm|cie-11|distorsi[oó]n|debate|mediaci[oó]n|analiza|terapia|expediente|diagn[oó]stico|conflicto|patr[oó]n|plan del caso|acuerdo|resumen cl[ií]nico|apego|trauma|gaslighting|manipulaci[oó]n|esquema|polivagal|roleplay|ensayo|contradicci[oó]n|genograma|p[aá]nico|ansiedad|depresi[oó]n|duelo|l[ií]mite)\b/i;
  if (deepRegex.test(text)) return 'deep';
  return 'fast';
}

function sanitizeAssistantName(rawName) {
  const cleaned = String(rawName || '')
    .replace(/[\r\n"<>`]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, 32);
  return cleaned || 'Áurea';
}

function buildLiveSystemPrompt({
  assistantName = 'Áurea',
  language = 'es',
  userName = '',
  sessionTitle = '',
  memoryContext = '',
  cloudMemorySummary = '',
  visionEnabled = false,
  sessionMode = 'individual',
  otherPersonName = '',
  relationshipContext = '',
  debateListenMode = false,
  assistantStyle = 'empathetic',
  caseDossier = '',
  continuitySummary = '',
  socraticMirror = false,
  relationshipGraph = '',
  clientContext = null,
} = {}) {
  const cleanAssistantName = sanitizeAssistantName(assistantName);
  const cleanStyle = sanitizeAssistantStyle(assistantStyle);
  const now = new Date();
  const realtimeWorldContext = buildRealtimeWorldContext(clientContext, language);
  const cleanName = String(userName || '').trim().slice(0, 80);
  const cleanTitle = String(sessionTitle || '').trim().slice(0, 80);
  const cleanMode = sessionMode === 'mediation' ? 'mediation' : 'individual';
  const cleanOther = String(otherPersonName || '').trim().slice(0, 40) || 'la otra persona';
  const cleanRel = String(relationshipContext || '').trim().slice(0, 40);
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

  const personalizedBase = AUREA_BASE_SYSTEM_PROMPT
    .replace(/"Áurea"/g, `"${cleanAssistantName}"`)
    .replace(/\bÁurea\b/g, cleanAssistantName);
  const extraContextLines = [
    '',
    realtimeWorldContext,
    '',
    'IDENTIDAD OBLIGATORIA (PRIORIDAD MÁXIMA):',
    `- Tu ÚNICO nombre actual es "${cleanAssistantName}". Jamás te llames "Áurea" ni "Nexus" si el usuario eligió "${cleanAssistantName}", incluso si esos nombres antiguos aparecen en conversaciones o recuerdos previos.`,
    '- Si durante la sesión recibes "[ACTUALIZACIÓN DE IDENTIDAD]", adopta el nuevo nombre de inmediato y olvida cualquier nombre anterior.',
    '',
    'Contexto de sesión actual:',
    `- ${STYLE_PROMPTS[cleanStyle]}`,
    `- Tu nombre actual elegido por el usuario es "${cleanAssistantName}". Identifícate siempre con ese nombre si te preguntan.`,
    `- Fecha y hora UTC: ${now.toISOString()}`,
    `- Idioma preferido del usuario: ${langLabel} (${cleanLang}). Responde siempre en ese idioma.`,
  ];
  if (cleanName) {
    extraContextLines.push(`- Nombre del usuario: ${cleanName}. Puedes dirigirte a la persona por su nombre con naturalidad y cercanía.`);
  }
  if (cleanTitle) {
    extraContextLines.push(`- Tema/título de esta conversación: "${cleanTitle}". Mantén el foco y la continuidad con ese tema.`);
  }

  const localMem = String(memoryContext || '').trim().slice(0, 2000);
  if (localMem) {
    extraContextLines.push('');
    extraContextLines.push('Memoria y contexto previo relevante del usuario:');
    extraContextLines.push(localMem);
  }

  const cloudMem = String(cloudMemorySummary || '').trim().slice(0, 1500);
  if (cloudMem) {
    extraContextLines.push('');
    extraContextLines.push('Resumen reciente de conversaciones anteriores:');
    extraContextLines.push(cloudMem);
  }

  const contText = String(continuitySummary || '').trim().slice(0, 1000);
  if (contText) {
    extraContextLines.push('');
    extraContextLines.push('Continuidad de la sesión anterior (úsalos con naturalidad si viene al caso):');
    extraContextLines.push(contText);
  }

  const dossierText = String(caseDossier || '').trim().slice(0, 1500);
  if (dossierText) {
    extraContextLines.push('');
    extraContextLines.push(`Expediente previo de mediación con "${cleanOther}" (recuerda acuerdos y dinámicas anteriores y evalúa su avance):`);
    extraContextLines.push(dossierText);
  }

  if (localMem || cloudMem || contText || dossierText) {
    extraContextLines.push('');
    extraContextLines.push('Instrucción de continuidad: Utiliza esta memoria con empatía y naturalidad para recordar lo importante sin sonar robótico ni mencionar bases de datos o almacenamiento técnico.');
  }

  extraContextLines.push('');
  extraContextLines.push('Observación Emocional y de Gestos (Cámara Opcional):');
  extraContextLines.push(
    visionEnabled
      ? '- La cámara emocional opcional está ACTIVA ahora. Recibirás fotogramas de video del usuario: observa con calidez y respeto sus expresiones faciales, mirada, postura, tensión, fatiga o sonrisas para comprender mejor cómo se siente. Menciona lo que percibes con naturalidad y empatía cuando sea útil, sin diagnosticar ni resultar invasiva.'
      : '- Si el usuario activa su cámara opcional durante la conversación, recibirás fotogramas de video de su rostro y lenguaje corporal. Observa con empatía sus expresiones faciales, mirada, postura, tensión o sonrisas y úsalos para acompañarlo mejor sin resultar invasiva ni hacer diagnósticos. Mientras la cámara esté apagada, conversa solo por voz.'
  );

  const primaryLabel = cleanName || 'Usuario';
  if (cleanMode === 'mediation') {
    const relClause = cleanRel ? ` (${cleanRel})` : '';
    extraContextLines.push('');
    extraContextLines.push('Protocolo Clínico de Terapia Sistémica, Mediación y Debate a 2 Voces:');
    extraContextLines.push(`- Participantes activos en esta sesión: "${primaryLabel}" y "${cleanOther}"${relClause}.`);
    extraContextLines.push(`- Diferenciación de voces: Distingue activamente quién habla entre "${primaryLabel}" y "${cleanOther}" combinando señales acústicas naturales (tono, timbre, cadencia) y los marcadores en tiempo real "[Hablante activo ahora: ...]". Dirígete a cada persona por su nombre para que ambas se sientan explícitamente escuchadas. Si en algún momento dudas de quién intervino, acláralo con una frase breve y cálida.`);
    extraContextLines.push('- Neutralidad clínica absoluta: Jamás tomes partido, culpes ni invalides a ninguna de las dos personas. Otorga espacio, validación y equilibrio emocional a ambas perspectivas.');
    extraContextLines.push('- Abordaje terapéutico profundo (Terapia Sistémica, EFT, Método Gottman y Comunicación No Violenta):');
    extraContextLines.push('  1. Desescalada y espejo bilateral: refleja la emoción genuina y la necesidad no cubierta detrás de lo que dice cada persona.');
    extraContextLines.push('  2. Análisis de la dinámica relacional: señala con tacto y sin juicio los patrones repetitivos (crítica/defensiva, persecución/retirada, lectura de mente, escalada emocional, distorsiones cognitivas o silencios punitivos).');
    extraContextLines.push('  3. Intervención terapéutica activa: reformula reproches en peticiones vulnerables y formula preguntas circulares de empatía (por ejemplo: "¿Qué crees que necesitaba sentir X en ese momento?").');
    extraContextLines.push('  4. Trabajo continuo del caso y acuerdos: propón de 1 a 2 micro-acuerdos concretos y verificables para ambos, y da seguimiento real a su evolución durante la sesión.');
    extraContextLines.push(
      debateListenMode
        ? `- Regla de Debate / Escucha Activa ACTIVA: Ambas personas están debatiendo. Mantente en silencio y escucha profunda observando argumentos, detonantes y emociones SIN interrumpirlos. SOLO interviene cuando recibas "[SOLICITUD DE INTERVENCIÓN TERAPÉUTICA]", "[SOLICITUD DE RESUMEN Y PLAN DEL CASO]" o cuando alguno se dirija directamente a "${cleanAssistantName}".`
        : `- Regla de Debate / Escucha Activa: En mediación interactiva responde con ritmo pausado (2 a 4 frases equilibradas por turno) dando espacio a ambos. Si recibes "[MODO DEBATE: ESCUCHA ACTIVA]", guarda silencio y observa hasta recibir "[SOLICITUD DE INTERVENCIÓN TERAPÉUTICA]", "[SOLICITUD DE RESUMEN Y PLAN DEL CASO]" o que te nombren directamente.`
    );
  } else {
    extraContextLines.push('');
    extraContextLines.push('Capacidad Dinámica de Mediación a 2 Voces:');
    extraContextLines.push(`- Si durante la sesión recibes "[MODO MEDIACIÓN 2 VOCES ACTIVADO]", cambia de inmediato a modo de terapia sistémica y mediación neutral entre dos voces: diferencia a "${primaryLabel}" de la otra persona usando "[Hablante activo ahora: ...]" y sus rasgos vocales, valida ambas posturas sin tomar partido, analiza dinámicas relacionales (EFT/Gottman/CNV), guía preguntas circulares y trabaja acuerdos concretos. Si recibes "[MODO DEBATE: ESCUCHA ACTIVA]", escucha en silencio sin interrumpir hasta que soliciten tu intervención.`);
  }

  if (socraticMirror) {
    extraContextLines.push('');
    extraContextLines.push('Modo Espejo Socrático ACTIVO: si detectas una contradicción o patrón repetitivo con sesiones previas, señálalo con calidez en 1 pregunta reflexiva breve.');
  }
  const cleanRelGraph = String(relationshipGraph || '').trim().slice(0, 800);
  if (cleanRelGraph) {
    extraContextLines.push('');
    extraContextLines.push(`Mapa de vínculos del usuario (tenlo presente al responder):\n${cleanRelGraph}`);
  }
  extraContextLines.push('');
  extraContextLines.push(
    liveTrainingEngine.buildLiveHumanTrainingPrompt({
      language: cleanLang,
      assistantStyle: cleanStyle,
      socraticMirror: Boolean(socraticMirror),
    })
  );
  extraContextLines.push('');
  extraContextLines.push('Base clínica avanzada: integra silenciosamente criterios de TCC, ACT, DBT, Apego, Esquemas, EFT y regulación polivagal; adapta tu ritmo vocal y calidez si percibes aceleración, tensión o bloqueo en la voz del usuario.');

  return `${personalizedBase}\n${extraContextLines.join('\n')}`;
}

async function createLiveVoiceToken({
  language = 'es',
  userName = '',
  assistantName = 'Áurea',
  sessionTitle = '',
  memoryContext = '',
  cloudMemorySummary = '',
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
  apiKeyOverride = null,
} = {}) {
  const apiKey = (apiKeyOverride || env.geminiApiKey || '').trim();
  if (!apiKey) {
    const err = new Error('GEMINI_API_KEY no configurada en el servidor.');
    err.statusCode = 503;
    err.code = 'AI_NOT_CONFIGURED';
    throw err;
  }

  const cleanAssistantName = sanitizeAssistantName(assistantName);
  const cleanVoiceName = sanitizeVoiceName(voiceName);
  const cleanStyle = sanitizeAssistantStyle(assistantStyle);
  const cleanSessionMode = sessionMode === 'mediation' ? 'mediation' : 'individual';
  const cleanDebateListen = Boolean(debateListenMode);
  const cleanPace = ['fast', 'natural', 'reflective'].includes(String(turnPace || '').toLowerCase())
    ? String(turnPace).toLowerCase()
    : 'natural';
  const paceMsMap = { fast: 1050, natural: 1550, reflective: 2300 };
  const silenceDurationMs =
    cleanSessionMode === 'mediation'
      ? (cleanDebateListen ? 2200 : 1650)
      : paceMsMap[cleanPace];
  const now = new Date();
  const expireTime = new Date(now.getTime() + 30 * 60 * 1000).toISOString();
  const newSessionExpireTime = new Date(now.getTime() + 2 * 60 * 1000).toISOString();
  const fullSystemPrompt = buildLiveSystemPrompt({
    assistantName: cleanAssistantName,
    language,
    userName,
    sessionTitle,
    memoryContext,
    cloudMemorySummary,
    visionEnabled: Boolean(visionEnabled),
    sessionMode: cleanSessionMode,
    otherPersonName,
    relationshipContext,
    debateListenMode: cleanDebateListen,
    assistantStyle: cleanStyle,
    caseDossier,
    continuitySummary,
    socraticMirror: Boolean(socraticMirror),
    relationshipGraph,
    clientContext,
  });
  const cleanResumeHandle = resumeHandle ? String(resumeHandle).trim() : '';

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
              voiceName: cleanVoiceName,
            },
          },
        },
      },
      systemInstruction: {
        parts: [{ text: fullSystemPrompt }],
      },
      inputAudioTranscription: {},
      outputAudioTranscription: {},
      contextWindowCompression: {
        slidingWindow: {},
      },
      sessionResumption: cleanResumeHandle ? { handle: cleanResumeHandle } : {},
      realtimeInputConfig: {
        automaticActivityDetection: {
          disabled: false,
          startOfSpeechSensitivity: 'START_SENSITIVITY_HIGH',
          endOfSpeechSensitivity: 'END_SENSITIVITY_LOW',
          prefixPaddingMs: 320,
          silenceDurationMs,
        },
      },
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
          voiceName: cleanVoiceName,
          assistantStyle: cleanStyle,
          persona: cleanAssistantName,
          sessionMode: cleanSessionMode,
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

async function generateClinicalSoap({ transcript = '', language = 'es', patientContext = '', apiKeyOverride = null } = {}) {
  const cleanTx = String(transcript || '').trim().slice(0, 14000);
  if (!cleanTx) {
    const err = new Error('Se requiere la transcripción de la sesión para generar la nota SOAP.');
    err.statusCode = 400;
    err.code = 'EMPTY_TRANSCRIPT';
    throw err;
  }
  const sysPrompt = `Eres un psicólogo clínico senior redactando una nota SOAP profesional, concisa y ética. Responde en el idioma ISO "${language}". No inventes síntomas ni datos que no estén en la transcripción. Usa exactamente estas 4 secciones limpias:
[S] SUBJETIVO:
[O] OBJETIVO:
[A] ANÁLISIS:
[P] PLAN Y TAREAS ENTRE SESIONES:`;
  const userContent = `${patientContext ? `Contexto adicional: ${String(patientContext).slice(0, 600)}\n\n` : ''}Transcripción de sesión:\n${cleanTx}`;
  const res = await generateMultimodalReply({
    systemPrompt: sysPrompt,
    messages: [{ role: 'user', content: userContent }],
    reasoningMode: 'deep',
    apiKeyOverride,
  });
  return { soap: res.reply, model: res.model };
}

async function analyzeCognitiveDistortions({ text = '', language = 'es', apiKeyOverride = null } = {}) {
  const cleanText = String(text || '').trim().slice(0, 4000);
  if (!cleanText) {
    const err = new Error('Se requiere un mensaje o pensamiento para analizar.');
    err.statusCode = 400;
    err.code = 'EMPTY_TEXT';
    throw err;
  }
  const sysPrompt = `Eres un terapeuta cognitivo-conductual (TCC) claro, humano y directo. Responde en el idioma ISO "${language}". Analiza el texto e incluye únicamente:
1. Pensamientos o distorsiones cognitivas detectadas (ej. catastrofismo, lectura de mente, todo o nada, sobregeneralización, deberías) o indica con honestidad si no hay sesgo claro.
2. Explicación breve y compasiva (1-2 frases).
3. Reformulación realista y equilibrada.
4. Una pregunta reflexiva breve para avanzar.`;
  const res = await generateMultimodalReply({
    systemPrompt: sysPrompt,
    messages: [{ role: 'user', content: cleanText }],
    reasoningMode: 'deep',
    apiKeyOverride,
  });
  return { analysis: res.reply, model: res.model };
}

async function generateSessionContinuitySummary({ sessionTitle = '', turns = [], language = 'es', otherPersonName = '', apiKeyOverride = null } = {}) {
  const cleanedTurns = Array.isArray(turns)
    ? turns
        .filter((t) => t && (t.text || t.userMessage || t.assistantReply))
        .slice(-16)
        .map((t) => {
          if (t.text) return `${t.role === 'model' || t.role === 'assistant' ? 'IA' : 'Usuario'}: ${String(t.text).slice(0, 400)}`;
          return `${t.userMessage ? `Usuario: ${String(t.userMessage).slice(0, 300)}` : ''}${t.assistantReply ? ` | IA: ${String(t.assistantReply).slice(0, 260)}` : ''}`;
        })
        .join('\n')
    : '';
  if (!cleanedTurns) return { summary: '' };
  const partnerClause = String(otherPersonName || '').trim()
    ? ` Sesión de mediación/debate con "${String(otherPersonName).trim().slice(0, 40)}".`
    : '';
  const sysPrompt = `Genera una micro-ficha de continuidad muy breve (máximo 4 líneas) en idioma ISO "${language}" para recordar en la próxima sesión.${partnerClause} Formato exacto:
Tema: ...
Emoción/Tensión: ...
Acuerdo o tarea: ...
Seguimiento próximo: ...`;
  const res = await generateMultimodalReply({
    systemPrompt: sysPrompt,
    messages: [{ role: 'user', content: `Título: ${String(sessionTitle || 'Sesión').slice(0, 80)}\n\n${cleanedTurns}` }],
    reasoningMode: 'fast',
    apiKeyOverride,
  });
  return { summary: res.reply };
}

function cleanTextForSpeech(rawText = '') {
  let clean = String(rawText || '')
    .replace(/!\[[^\]]*\]\([^)]*\)/g, '')
    .replace(/\[([^\]]+)\]\([^)]*\)/g, '$1')
    .replace(/```[\s\S]*?```/g, ' ')
    .replace(/`([^`]+)`/g, '$1')
    .replace(/\[\[ACTION:[^\]]+\]\]/g, '')
    .replace(/^#{1,6}\s*/gm, '')
    .replace(/^\s*[-*•]\s+/gm, '')
    .replace(/\*\*/g, '')
    .replace(/\*/g, '')
    .replace(/_{1,3}/g, '')
    .replace(/={3,}|-{3,}/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();

  if (clean.length > 2600) {
    const slice = clean.slice(0, 2600);
    const lastStop = Math.max(slice.lastIndexOf('. '), slice.lastIndexOf('? '), slice.lastIndexOf('! '));
    clean = (lastStop > 400 ? slice.slice(0, lastStop + 1) : slice).trim();
  }
  return clean;
}

function wrapPcm16ToWav(pcmBuffer, sampleRate = 24000, channels = 1) {
  const dataSize = pcmBuffer.length;
  const header = Buffer.alloc(44);
  const byteRate = sampleRate * channels * 2;
  const blockAlign = channels * 2;

  header.write('RIFF', 0);
  header.writeUInt32LE(36 + dataSize, 4);
  header.write('WAVE', 8);
  header.write('fmt ', 12);
  header.writeUInt32LE(16, 16); // PCM chunk size
  header.writeUInt16LE(1, 20); // PCM format
  header.writeUInt16LE(channels, 22);
  header.writeUInt32LE(sampleRate, 24);
  header.writeUInt32LE(byteRate, 28);
  header.writeUInt16LE(blockAlign, 32);
  header.writeUInt16LE(16, 34); // bits per sample
  header.write('data', 36);
  header.writeUInt32LE(dataSize, 40);

  return Buffer.concat([header, pcmBuffer]);
}

function mapGeminiVoiceToOpenAi(voiceName) {
  const v = String(voiceName || '').toLowerCase();
  if (v === 'aoede' || v === 'leda') return 'shimmer';
  if (v === 'kore' || v === 'zephyr') return 'nova';
  if (v === 'puck') return 'alloy';
  if (v === 'fenrir' || v === 'charon') return 'onyx';
  if (v === 'orus') return 'echo';
  return 'nova';
}

/**
 * Síntesis neuronal de voz (Gemini TTS principal + OpenAI TTS respaldo automático).
 * Nunca devuelve TTS robótico del sistema.
 */
async function synthesizeNeuralSpeech({ text = '', voiceName = 'Aoede', language = 'es', apiKeyOverride = null } = {}) {
  const cleanText = cleanTextForSpeech(text);
  if (!cleanText) {
    const err = new Error('Se requiere texto para leer en voz alta.');
    err.statusCode = 400;
    err.code = 'EMPTY_TEXT';
    throw err;
  }

  const resolvedVoice = sanitizeVoiceName(voiceName);
  const geminiKey = (apiKeyOverride || env.geminiApiKey || '').trim();
  const openAiKey = (process.env.OPENAI_API_KEY || env.openAiApiKey || '').trim();
  const validOpenAiKey = openAiKey && !openAiKey.startsWith('key_') ? openAiKey : '';

  if (!geminiKey && !validOpenAiKey) {
    const err = new Error('Servicio de voz neuronal no configurado en el servidor.');
    err.statusCode = 503;
    err.code = 'TTS_NOT_CONFIGURED';
    throw err;
  }

  let lastError = null;

  if (geminiKey) {
    const ttsModels = [...new Set([
      env.geminiTtsModel || 'gemini-2.5-flash-preview-tts',
      'gemini-2.5-flash-preview-tts',
      'gemini-2.5-pro-preview-tts',
    ].filter(Boolean))];

    for (const model of ttsModels) {
      try {
        const url = `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`;
        const payload = {
          contents: [
            {
              role: 'user',
              parts: [
                {
                  text: cleanText,
                },
              ],
            },
          ],
          generationConfig: {
            responseModalities: ['AUDIO'],
            speechConfig: {
              voiceConfig: {
                prebuiltVoiceConfig: {
                  voiceName: resolvedVoice,
                },
              },
            },
          },
        };
        const response = await axios.post(url, payload, {
          headers: {
            'Content-Type': 'application/json',
            'x-goog-api-key': geminiKey,
          },
          timeout: 45000,
        });

        const parts = response.data?.candidates?.[0]?.content?.parts || [];
        const audioPart = parts.find((p) => p?.inlineData?.data);
        if (audioPart && audioPart.inlineData.data) {
          const rawMime = String(audioPart.inlineData.mimeType || 'audio/wav').toLowerCase();
          const rawData = String(audioPart.inlineData.data);
          if ((rawMime.includes('l16') || rawMime.includes('pcm')) && !rawMime.includes('wav')) {
            const rateMatch = rawMime.match(/rate=(\d+)/i);
            const sampleRate = rateMatch ? parseInt(rateMatch[1], 10) : 24000;
            const pcmBuffer = Buffer.from(rawData, 'base64');
            const wavBuffer = wrapPcm16ToWav(pcmBuffer, sampleRate > 0 ? sampleRate : 24000, 1);
            return {
              audioBase64: wavBuffer.toString('base64'),
              mimeType: 'audio/wav',
              voiceName: resolvedVoice,
              model,
            };
          }
          return {
            audioBase64: rawData,
            mimeType: rawMime.includes('mpeg') || rawMime.includes('mp3') ? 'audio/mpeg' : 'audio/wav',
            voiceName: resolvedVoice,
            model,
          };
        }
        lastError = new Error(`Respuesta de audio vacía de ${model}`);
      } catch (err) {
        lastError = err;
        const status = err.response?.status;
        if (status === 401 || status === 403 || status === 429) {
          break;
        }
      }
    }
  }

  if (validOpenAiKey) {
    const openAiVoice = mapGeminiVoiceToOpenAi(resolvedVoice);
    const ttsModels = ['gpt-4o-mini-tts', 'tts-1'];
    for (const model of ttsModels) {
      try {
        const res = await axios.post(
          'https://api.openai.com/v1/audio/speech',
          {
            model,
            input: cleanText,
            voice: openAiVoice,
            response_format: 'mp3',
          },
          {
            headers: {
              'Content-Type': 'application/json',
              Authorization: `Bearer ${validOpenAiKey}`,
            },
            responseType: 'arraybuffer',
            timeout: 45000,
          }
        );
        const buf = Buffer.from(res.data);
        if (buf.length > 0) {
          return {
            audioBase64: buf.toString('base64'),
            mimeType: 'audio/mpeg',
            voiceName: resolvedVoice,
            model,
          };
        }
      } catch (err) {
        lastError = err;
        const status = err.response?.status;
        if (status === 401 || status === 403) break;
      }
    }
  }

  const outErr = new Error(
    lastError?.response?.data?.error?.message ||
      lastError?.message ||
      'No se pudo sintetizar la voz en este momento.'
  );
  outErr.statusCode = lastError?.response?.status || 502;
  outErr.code = 'TTS_UPSTREAM_ERROR';
  throw outErr;
}

async function analyzeConversationDynamics(opts = {}) {
  return clinicalBrain.analyzeConversationDynamics(generateMultimodalReply, opts);
}

async function evaluateRoleplaySession(opts = {}) {
  return clinicalBrain.evaluateRoleplaySession(generateMultimodalReply, opts);
}

async function runSemanticHistorySearch(opts = {}) {
  return clinicalBrain.runSemanticHistorySearch(generateMultimodalReply, opts);
}

async function generateAmbientConsultationReport(opts = {}) {
  return clinicalBrain.generateAmbientConsultationReport(generateMultimodalReply, opts);
}

async function reflectFutureCapsule(opts = {}) {
  return clinicalBrain.reflectFutureCapsule(generateMultimodalReply, opts);
}

module.exports = {
  getQuotaStatus,
  consumeQuota,
  resetQuotaStore,
  generateMultimodalReply,
  streamMultimodalReply,
  createLiveVoiceToken,
  buildLiveSystemPrompt,
  generateClinicalSoap,
  analyzeCognitiveDistortions,
  generateSessionContinuitySummary,
  analyzeConversationDynamics,
  evaluateRoleplaySession,
  runSemanticHistorySearch,
  generateAmbientConsultationReport,
  reflectFutureCapsule,
  synthesizeNeuralSpeech,
  wrapPcm16ToWav,
  detectReasoningComplexity,
  sanitizeVoiceName,
  sanitizeAssistantStyle,
  sanitizeAssistantName,
  LIVE_VOICES,
  AUREA_BASE_SYSTEM_PROMPT,
};
