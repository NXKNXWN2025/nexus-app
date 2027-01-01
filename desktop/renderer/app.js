'use strict';

const API_BASE = 'https://nexus-backend-b0vm.onrender.com';
const PORTAL_URL = 'https://nxknxwn2025.github.io/nexus-app/';
const APP_VERSION = '2.1.0';

const state = {
  token: localStorage.getItem('nexus_token') || '',
  email: localStorage.getItem('nexus_email') || '',
  assistantName: localStorage.getItem('nexus_assistant_name') || 'NEXUS',
  userName: localStorage.getItem('nexus_user_name') || '',
  voiceName: localStorage.getItem('nexus_voice') || 'Aoede',
  language: localStorage.getItem('nexus_lang') || 'es',
  socraticMirror: false,
  sessions: JSON.parse(localStorage.getItem('nexus_sessions') || '[]'),
  activeSessionId: null,
  attachments: [],
  isGenerating: false,
  abortController: null,
  currentAudio: null,
  speakingMsgId: null,
  liveOpen: false,
  liveMuted: false,
  liveEnergy: 0.15,
  liveAnimId: null,
  liveRecognition: null,
  liveAudioCtx: null,
  liveMicStream: null,
  activeLabTool: null,
  panicTimer: null,
};

const $ = (id) => document.getElementById(id);

function persistState() {
  localStorage.setItem('nexus_sessions', JSON.stringify(state.sessions.slice(0, 60)));
  localStorage.setItem('nexus_assistant_name', state.assistantName);
  localStorage.setItem('nexus_user_name', state.userName);
  localStorage.setItem('nexus_voice', state.voiceName);
  localStorage.setItem('nexus_lang', state.language);
  if (state.token) localStorage.setItem('nexus_token', state.token);
  else localStorage.removeItem('nexus_token');
  if (state.email) localStorage.setItem('nexus_email', state.email);
  else localStorage.removeItem('nexus_email');
}

function authHeaders() {
  const h = { 'Content-Type': 'application/json' };
  if (state.token) h['Authorization'] = `Bearer ${state.token}`;
  return h;
}

function escapeHtml(str) {
  return String(str || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;');
}

function renderMarkdown(md) {
  const lines = String(md || '').split('\n');
  let html = '';
  let inList = false;

  const formatInline = (text) =>
    escapeHtml(text)
      .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
      .replace(/\*(.+?)\*/g, '<em>$1</em>')
      .replace(/`([^`]+)`/g, '<code>$1</code>');

  for (const raw of lines) {
    const line = raw.trim();
    if (!line) {
      if (inList) { html += '</ul>'; inList = false; }
      continue;
    }
    if (line.startsWith('### ')) {
      if (inList) { html += '</ul>'; inList = false; }
      html += `<h4>${formatInline(line.slice(4))}</h4>`;
    } else if (line.startsWith('## ') || line.startsWith('# ')) {
      if (inList) { html += '</ul>'; inList = false; }
      html += `<h3>${formatInline(line.replace(/^#+\s*/, ''))}</h3>`;
    } else if (/^[-•*]\s+/.test(line)) {
      if (!inList) { html += '<ul>'; inList = true; }
      html += `<li>${formatInline(line.replace(/^[-•*]\s+/, ''))}</li>`;
    } else {
      if (inList) { html += '</ul>'; inList = false; }
      html += `<p>${formatInline(line)}</p>`;
    }
  }
  if (inList) html += '</ul>';
  return html || `<p>${escapeHtml(md)}</p>`;
}

function getActiveSession() {
  return state.sessions.find((s) => s.id === state.activeSessionId) || null;
}

function createNewSession() {
  const session = {
    id: `chat_${Date.now()}`,
    title: 'Nueva conversación',
    updatedAt: Date.now(),
    messages: [],
  };
  state.sessions.unshift(session);
  state.activeSessionId = session.id;
  persistState();
  renderChatList();
  renderMessages();
  switchView('chat');
}

function renderChatList(filter = '') {
  const list = $('chatList');
  const q = filter.trim().toLowerCase();
  list.innerHTML = '';
  const items = state.sessions.filter((s) => !q || s.title.toLowerCase().includes(q));
  for (const s of items) {
    const div = document.createElement('div');
    div.className = `chat-item ${s.id === state.activeSessionId ? 'active' : ''}`;
    div.innerHTML = `
      <span class="chat-item-title">${escapeHtml(s.title)}</span>
      <button class="chat-item-del" title="Eliminar">✕</button>
    `;
    div.addEventListener('click', (e) => {
      if (e.target.classList.contains('chat-item-del')) return;
      state.activeSessionId = s.id;
      renderChatList($('chatSearchInput').value);
      renderMessages();
      switchView('chat');
    });
    div.querySelector('.chat-item-del').addEventListener('click', (e) => {
      e.stopPropagation();
      state.sessions = state.sessions.filter((x) => x.id !== s.id);
      if (state.activeSessionId === s.id) {
        state.activeSessionId = state.sessions[0]?.id || null;
      }
      persistState();
      renderChatList($('chatSearchInput').value);
      renderMessages();
    });
    list.appendChild(div);
  }
}

function renderMessages() {
  const session = getActiveSession();
  const container = $('messagesList');
  const empty = $('emptyState');
  container.innerHTML = '';

  if (!session || session.messages.length === 0) {
    empty.classList.remove('hidden');
    return;
  }
  empty.classList.add('hidden');

  for (let i = 0; i < session.messages.length; i++) {
    const m = session.messages[i];
    if (m.role === 'user') {
      const row = document.createElement('div');
      row.className = 'msg-row-user';
      row.innerHTML = `<div class="msg-bubble-user">${escapeHtml(m.text)}</div>`;
      container.appendChild(row);
    } else {
      const row = document.createElement('div');
      row.className = 'msg-row-ai';
      const isSpeaking = state.speakingMsgId === m.id;
      row.innerHTML = `
        <div class="msg-ai-avatar">Ψ</div>
        <div class="msg-ai-body">
          <div class="msg-ai-content">${m.pending ? '<div class="typing-dots"><span></span><span></span><span></span></div>' : renderMarkdown(m.text)}</div>
          ${m.pending ? '' : `
          <div class="msg-actions">
            <button class="msg-action-btn btn-copy" title="Copiar">
              <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><rect x="9" y="9" width="13" height="13" rx="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>
            </button>
            <button class="msg-action-btn btn-speak ${isSpeaking ? 'active' : ''}" title="${isSpeaking ? 'Detener audio' : 'Escuchar con voz neuronal'}">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><polygon points="11 5 6 9 2 9 2 15 6 15 11 19 11 5"/><path d="M15.54 8.46a5 5 0 0 1 0 7.07"/><path d="M19.07 4.93a10 10 0 0 1 0 14.14"/></svg>
            </button>
            <button class="msg-action-btn btn-regen" title="Regenerar respuesta">
              <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>
            </button>
          </div>`}
        </div>
      `;

      if (!m.pending) {
        const btnCopy = row.querySelector('.btn-copy');
        btnCopy.addEventListener('click', async () => {
          await navigator.clipboard.writeText(m.text);
          btnCopy.innerHTML = '✓';
          setTimeout(() => {
            btnCopy.innerHTML = '<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><rect x="9" y="9" width="13" height="13" rx="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>';
          }, 1400);
        });

        row.querySelector('.btn-speak').addEventListener('click', () => playNeuralTts(m.text, m.id));
        row.querySelector('.btn-regen').addEventListener('click', () => regenerateAt(i));
      }
      container.appendChild(row);
    }
  }
  const scroller = $('messagesContainer');
  scroller.scrollTop = scroller.scrollHeight;
}

function stopAudioPlayback() {
  if (state.currentAudio) {
    state.currentAudio.pause();
    state.currentAudio = null;
  }
  state.speakingMsgId = null;
  renderMessages();
}

async function playNeuralTts(text, msgId = null) {
  if (msgId && state.speakingMsgId === msgId) {
    stopAudioPlayback();
    return;
  }
  stopAudioPlayback();
  state.speakingMsgId = msgId;
  if (msgId) renderMessages();

  try {
    const res = await fetch(`${API_BASE}/api/ai/tts`, {
      method: 'POST',
      headers: authHeaders(),
      body: JSON.stringify({
        text: String(text || '').slice(0, 2200),
        voiceName: state.voiceName || 'Aoede',
        language: state.language || 'es',
      }),
    });
    const data = await res.json();
    if (!res.ok || !data.audioBase64) throw new Error(data.message || 'TTS unavailable');

    const mime = data.mimeType || 'audio/wav';
    const audio = new Audio(`data:${mime};base64,${data.audioBase64}`);
    state.currentAudio = audio;
    audio.onended = () => {
      state.currentAudio = null;
      state.speakingMsgId = null;
      if (state.liveOpen) {
        $('liveStatusText').textContent = 'Escuchando';
        state.liveEnergy = 0.16;
      }
      renderMessages();
    };
    audio.onerror = () => {
      state.currentAudio = null;
      state.speakingMsgId = null;
      renderMessages();
    };
    if (state.liveOpen) {
      $('liveStatusText').textContent = 'Hablando';
      state.liveEnergy = 0.65;
    }
    await audio.play();
  } catch (err) {
    state.speakingMsgId = null;
    renderMessages();
    console.warn('[TTS]', err.message);
  }
}

async function sendChatMessage(overridePrompt = null) {
  const input = $('chatInput');
  const promptText = (overridePrompt !== null ? overridePrompt : input.value).trim();
  if (!promptText || state.isGenerating) return;

  if (!getActiveSession()) createNewSession();
  const session = getActiveSession();

  if (session.messages.length === 0) {
    session.title = promptText.slice(0, 42);
  }

  const userMsg = { id: `u_${Date.now()}`, role: 'user', text: promptText };
  const aiMsg = { id: `a_${Date.now() + 1}`, role: 'assistant', text: '', pending: true };
  session.messages.push(userMsg, aiMsg);
  session.updatedAt = Date.now();

  if (overridePrompt === null) {
    input.value = '';
    autoResizeInput();
  }

  const sentAttachments = [...state.attachments];
  state.attachments = [];
  renderAttachments();
  persistState();
  renderChatList($('chatSearchInput').value);
  renderMessages();

  await executeAiCompletion(session, aiMsg, sentAttachments);
}

async function regenerateAt(aiIndex) {
  const session = getActiveSession();
  if (!session || state.isGenerating) return;
  session.messages = session.messages.slice(0, aiIndex);
  const aiMsg = { id: `a_${Date.now()}`, role: 'assistant', text: '', pending: true };
  session.messages.push(aiMsg);
  renderMessages();
  await executeAiCompletion(session, aiMsg, []);
}

async function executeAiCompletion(session, aiMsg, attachments) {
  state.isGenerating = true;
  state.abortController = new AbortController();
  updateComposerButtons();

  try {
    const history = session.messages
      .filter((m) => !m.pending)
      .slice(-16)
      .map((m) => ({
        role: m.role === 'user' ? 'user' : 'assistant',
        content: m.text,
      }));

    const sysPrompt = `Eres ${state.assistantName || 'NEXUS'}, asistente clínico y de acompañamiento emocional de Nexus Studios.${state.userName ? ` El usuario se llama ${state.userName}.` : ''} Responde con calidez, claridad y rigor basado en evidencia en idioma ${state.language || 'es'}.`;

    const payload = {
      userId: state.email || 'desktop_guest',
      isPremium: false,
      systemPrompt: sysPrompt,
      messages: history,
      language: state.language || 'es',
      socraticMirror: state.socraticMirror,
      attachments: attachments.map((a) => ({ name: a.name, mimeType: a.mimeType, base64: a.base64 })),
    };

    const res = await fetch(`${API_BASE}/api/ai/chat`, {
      method: 'POST',
      headers: authHeaders(),
      body: JSON.stringify(payload),
      signal: state.abortController.signal,
    });
    const data = await res.json();
    if (!res.ok) {
      throw new Error(data.error || data.message || `HTTP ${res.status}`);
    }
    const reply =
      data.reply ||
      data.text ||
      data?.candidates?.[0]?.content?.parts?.[0]?.text ||
      data.message ||
      'No pude generar una respuesta en este momento.';

    aiMsg.text = reply;
    aiMsg.pending = false;
  } catch (err) {
    if (err.name === 'AbortError') {
      aiMsg.text = aiMsg.text || 'Generación detenida.';
    } else {
      aiMsg.text = err.message && !err.message.includes('Failed to fetch')
        ? err.message
        : 'No se pudo conectar con el servidor de Nexus Studios. Verifica tu conexión a internet e intenta de nuevo.';
    }
    aiMsg.pending = false;
  } finally {
    state.isGenerating = false;
    state.abortController = null;
    persistState();
    updateComposerButtons();
    renderMessages();
  }
}

function updateComposerButtons() {
  const hasText = $('chatInput').value.trim().length > 0;
  $('btnStopGen').classList.toggle('hidden', !state.isGenerating);
  $('btnSend').classList.toggle('hidden', state.isGenerating || !hasText);
  $('btnOpenLive').classList.toggle('hidden', state.isGenerating || hasText);
}

function autoResizeInput() {
  const el = $('chatInput');
  el.style.height = 'auto';
  el.style.height = `${Math.min(el.scrollHeight, 160)}px`;
  updateComposerButtons();
}

function renderAttachments() {
  const strip = $('attachmentsStrip');
  strip.innerHTML = '';
  if (state.attachments.length === 0) {
    strip.classList.add('hidden');
    return;
  }
  strip.classList.remove('hidden');
  state.attachments.forEach((a, idx) => {
    const chip = document.createElement('div');
    chip.className = 'att-chip';
    chip.innerHTML = `<span>${escapeHtml(a.name)}</span><button>×</button>`;
    chip.querySelector('button').addEventListener('click', () => {
      state.attachments.splice(idx, 1);
      renderAttachments();
    });
    strip.appendChild(chip);
  });
}

function switchView(viewName) {
  document.querySelectorAll('.nav-tab').forEach((t) => t.classList.toggle('active', t.dataset.view === viewName));
  $('viewChat').classList.toggle('active', viewName === 'chat');
  $('viewLab').classList.toggle('active', viewName === 'lab');
  $('viewSettings').classList.toggle('active', viewName === 'settings');
}

// ============================================================
// SILK WAVE CANVAS VISUALIZER (60fps High-Contrast Monochrome)
// ============================================================
function startSilkWaveAnimation() {
  const canvas = $('silkWaveCanvas');
  const ctx = canvas.getContext('2d');
  const particles = Array.from({ length: 28 }, () => ({
    x: Math.random(),
    y: 0.35 + Math.random() * 0.55,
    r: 0.7 + Math.random() * 1.4,
    vy: 0.0006 + Math.random() * 0.0014,
    a: 0.12 + Math.random() * 0.35,
  }));

  let phase = 0;
  function draw() {
    if (!state.liveOpen) return;
    const dpr = window.devicePixelRatio || 1;
    const w = canvas.clientWidth;
    const h = canvas.clientHeight;
    if (canvas.width !== w * dpr || canvas.height !== h * dpr) {
      canvas.width = w * dpr;
      canvas.height = h * dpr;
    }
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    ctx.clearRect(0, 0, w, h);

    phase += 0.025 + state.liveEnergy * 0.04;
    const midY = h * 0.62;
    const ampBase = 18 + state.liveEnergy * 58;

    // Soft ambient radial glow
    const glow = ctx.createRadialGradient(w * 0.5, midY, 10, w * 0.5, midY, w * 0.45);
    glow.addColorStop(0, `rgba(255,255,255,${0.12 + state.liveEnergy * 0.12})`);
    glow.addColorStop(1, 'rgba(255,255,255,0)');
    ctx.fillStyle = glow;
    ctx.fillRect(0, 0, w, h);

    // Floating monochrome dust particles
    for (const p of particles) {
      p.y -= p.vy * (1 + state.liveEnergy * 2);
      if (p.y < 0.05) { p.y = 0.85; p.x = Math.random(); }
      ctx.beginPath();
      ctx.fillStyle = `rgba(255,255,255,${p.a})`;
      ctx.arc(p.x * w, p.y * h, p.r, 0, Math.PI * 2);
      ctx.fill();
    }

    // 5 silk wave ribbons
    const layers = [
      { freq: 1.6, speed: 1.0, amp: 1.0, alpha: 0.9, width: 2.2 },
      { freq: 2.1, speed: -0.78, amp: 0.82, alpha: 0.55, width: 1.6 },
      { freq: 1.25, speed: 0.62, amp: 0.66, alpha: 0.35, width: 1.4 },
      { freq: 2.7, speed: -1.12, amp: 0.48, alpha: 0.22, width: 1.1 },
      { freq: 0.95, speed: 0.45, amp: 0.92, alpha: 0.16, width: 1.0 },
    ];

    for (const layer of layers) {
      ctx.beginPath();
      for (let x = 0; x <= w; x += 4) {
        const nx = x / w;
        const env = Math.sin(nx * Math.PI);
        const y =
          midY +
          Math.sin(nx * Math.PI * 2 * layer.freq + phase * layer.speed) *
            ampBase *
            layer.amp *
            env +
          Math.cos(nx * Math.PI * 3.4 - phase * 0.6) * (ampBase * 0.22) * env;
        if (x === 0) ctx.moveTo(x, y);
        else ctx.lineTo(x, y);
      }
      ctx.strokeStyle = `rgba(255,255,255,${layer.alpha})`;
      ctx.lineWidth = layer.width;
      ctx.stroke();
    }

    state.liveAnimId = requestAnimationFrame(draw);
  }
  state.liveAnimId = requestAnimationFrame(draw);
}

async function openLiveVoice() {
  state.liveOpen = true;
  state.liveMuted = false;
  $('liveOverlay').classList.remove('hidden');
  $('liveAssistantLabel').textContent = state.assistantName.toUpperCase();
  $('liveVoiceQuick').value = state.voiceName;
  $('liveStatusText').textContent = 'Escuchando';
  $('liveTranscriptPreview').textContent = '';
  startSilkWaveAnimation();

  try {
    const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
    state.liveMicStream = stream;
    const ctx = new AudioContext();
    state.liveAudioCtx = ctx;
    const src = ctx.createMediaStreamSource(stream);
    const analyser = ctx.createAnalyser();
    analyser.fftSize = 256;
    src.connect(analyser);
    const data = new Uint8Array(analyser.frequencyBinCount);
    const poll = () => {
      if (!state.liveOpen) return;
      if (!state.liveMuted && !state.currentAudio) {
        analyser.getByteFrequencyData(data);
        let sum = 0;
        for (let i = 0; i < data.length; i++) sum += data[i];
        const avg = sum / data.length / 255;
        state.liveEnergy = Math.max(0.12, Math.min(1, avg * 2.6));
      }
      requestAnimationFrame(poll);
    };
    requestAnimationFrame(poll);
  } catch {
    $('liveTextFallback').classList.remove('hidden');
  }

  const SpeechRec = window.SpeechRecognition || window.webkitSpeechRecognition;
  if (SpeechRec) {
    const rec = new SpeechRec();
    rec.lang = state.language === 'en' ? 'en-US' : 'es-ES';
    rec.continuous = true;
    rec.interimResults = true;
    rec.onresult = async (ev) => {
      if (state.liveMuted) return;
      const res = ev.results[ev.results.length - 1];
      const text = res[0].transcript.trim();
      $('liveTranscriptPreview').textContent = text;
      if (res.isFinal && text.length > 1) {
        await handleLiveTurn(text);
      }
    };
    rec.onerror = () => {};
    rec.onend = () => {
      if (state.liveOpen && !state.liveMuted) {
        try { rec.start(); } catch {}
      }
    };
    state.liveRecognition = rec;
    try { rec.start(); } catch {}
  } else {
    $('liveTextFallback').classList.remove('hidden');
  }
}

async function handleLiveTurn(userSpeech) {
  $('liveStatusText').textContent = 'Pensando...';
  state.liveEnergy = 0.28;
  try {
    const res = await fetch(`${API_BASE}/api/ai/chat`, {
      method: 'POST',
      headers: authHeaders(),
      body: JSON.stringify({
        userId: state.email || 'desktop_guest',
        systemPrompt: `Eres ${state.assistantName || 'NEXUS'}, asistente de voz en tiempo real de Nexus Studios.${state.userName ? ` El usuario se llama ${state.userName}.` : ''} Responde de forma cálida, natural y breve en 1 a 3 frases.`,
        messages: [{ role: 'user', content: userSpeech }],
        language: state.language || 'es',
      }),
    });
    const data = await res.json();
    const reply = data.reply || data.text || data?.candidates?.[0]?.content?.parts?.[0]?.text || 'Te escucho con atención.';
    $('liveTranscriptPreview').textContent = reply;
    await playNeuralTts(reply, null);
  } catch {
    $('liveStatusText').textContent = 'Escuchando';
  }
}

function closeLiveVoice() {
  state.liveOpen = false;
  $('liveOverlay').classList.add('hidden');
  if (state.liveAnimId) cancelAnimationFrame(state.liveAnimId);
  if (state.liveRecognition) {
    try { state.liveRecognition.stop(); } catch {}
    state.liveRecognition = null;
  }
  if (state.liveMicStream) {
    state.liveMicStream.getTracks().forEach((t) => t.stop());
    state.liveMicStream = null;
  }
  if (state.liveAudioCtx) {
    state.liveAudioCtx.close().catch(() => {});
    state.liveAudioCtx = null;
  }
  stopAudioPlayback();
}

// ============================================================
// CLINICAL LAB TOOLS
// ============================================================
const LAB_CONFIG = {
  whatsapp: {
    title: 'Análisis de Conversaciones',
    desc: 'Pega un fragmento de chat o diálogo para detectar estilo de apego, dinámicas emocionales y 3 respuestas asertivas.',
    endpoint: '/api/ai/analyze-chat',
    field: 'transcript',
  },
  roleplay: {
    title: 'Roleplay Terapéutico',
    desc: 'Describe la conversación difícil que deseas ensayar y escribe tu mensaje inicial para recibir feedback clínico.',
    endpoint: '/api/ai/roleplay-feedback',
    field: 'scenario',
  },
  soap: {
    title: 'Consulta → Nota Clínica SOAP',
    desc: 'Pega la transcripción o apuntes de la sesión para estructurar una nota SOAP con hipótesis DSM-5-TR / CIE-11.',
    endpoint: '/api/ai/ambient-consultation',
    field: 'transcript',
  },
};

function openPanicModal() {
  $('panicModal').classList.remove('hidden');
  const circle = $('panicCircle');
  const phaseEl = $('panicPhaseText');
  const steps = [
    { label: 'Inhala despacio...', scale: 1.38, ms: 4000 },
    { label: 'Sostén con calma...', scale: 1.38, ms: 2000 },
    { label: 'Exhala suavemente...', scale: 0.88, ms: 6000 },
  ];
  let idx = 0;
  function tick() {
    if ($('panicModal').classList.contains('hidden')) return;
    const s = steps[idx % steps.length];
    phaseEl.textContent = s.label;
    circle.style.transform = `scale(${s.scale})`;
    idx++;
    state.panicTimer = setTimeout(tick, s.ms);
  }
  tick();
}

function closePanicModal() {
  $('panicModal').classList.add('hidden');
  if (state.panicTimer) clearTimeout(state.panicTimer);
}

// ============================================================
// AUTH & VERSION CHECK
// ============================================================
function updateAccountUI() {
  if (state.email) {
    $('userNameLabel').textContent = state.userName || state.email.split('@')[0];
    $('userSubLabel').textContent = state.email;
    $('btnAuthLogout').classList.remove('hidden');
  } else {
    $('userNameLabel').textContent = state.userName || 'Modo Invitado';
    $('userSubLabel').textContent = 'Conectar cuenta Nexus';
    $('btnAuthLogout').classList.add('hidden');
  }
  $('headerAssistantName').textContent = (state.assistantName || 'NEXUS').toUpperCase();
  $('settingAssistantName').value = state.assistantName;
  $('settingUserName').value = state.userName;
  $('settingVoice').value = state.voiceName;
  $('settingLang').value = state.language;
}

async function checkRemoteVersion() {
  try {
    const res = await fetch(`${API_BASE}/api/app/version`);
    const data = await res.json();
    if (data.latestVersion && data.latestVersion !== APP_VERSION) {
      $('updateBannerText').textContent = `Nexus Studios v${data.latestVersion} está disponible.`;
      $('updateBanner').classList.remove('hidden');
      $('btnDownloadUpdate').onclick = () => {
        window.nexusDesktop?.openExternal(data.windowsUrl || PORTAL_URL);
      };
    }
  } catch {}
}

// ============================================================
// BOOTSTRAP EVENTS
// ============================================================
function bindEvents() {
  $('btnMin').onclick = () => window.nexusDesktop?.minimize();
  $('btnMax').onclick = () => window.nexusDesktop?.maximize();
  $('btnClose').onclick = () => window.nexusDesktop?.close();

  $('btnToggleSidebar').onclick = () => $('sidebar').classList.toggle('collapsed');
  $('btnNewChat').onclick = createNewSession;
  $('btnHeaderNewChat').onclick = createNewSession;

  document.querySelectorAll('.nav-tab').forEach((btn) => {
    btn.addEventListener('click', () => switchView(btn.dataset.view));
  });

  $('chatSearchInput').addEventListener('input', (e) => renderChatList(e.target.value));

  $('btnSocraticToggle').addEventListener('click', () => {
    state.socraticMirror = !state.socraticMirror;
    $('btnSocraticToggle').classList.toggle('active', state.socraticMirror);
  });

  document.querySelectorAll('.quick-chip').forEach((chip) => {
    chip.addEventListener('click', () => sendChatMessage(chip.dataset.prompt));
  });

  $('chatInput').addEventListener('input', autoResizeInput);
  $('chatInput').addEventListener('keydown', (e) => {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      sendChatMessage();
    }
  });

  $('btnSend').onclick = () => sendChatMessage();
  $('btnStopGen').onclick = () => state.abortController?.abort();

  $('btnAttach').onclick = () => $('fileInput').click();
  $('fileInput').addEventListener('change', (e) => {
    const files = Array.from(e.target.files || []).slice(0, 15 - state.attachments.length);
    for (const f of files) {
      const reader = new FileReader();
      reader.onload = () => {
        const b64 = String(reader.result || '').split(',')[1] || '';
        state.attachments.push({ name: f.name, mimeType: f.type || 'application/octet-stream', base64: b64 });
        renderAttachments();
      };
      reader.readAsDataURL(f);
    }
    e.target.value = '';
  });

  // Live Voice controls
  $('btnOpenLive').onclick = openLiveVoice;
  $('btnCloseLive').onclick = closeLiveVoice;
  $('btnLiveModeToggle').onclick = () => $('liveTextFallback').classList.toggle('hidden');
  $('btnLivePause').onclick = () => {
    stopAudioPlayback();
    $('liveStatusText').textContent = 'Escuchando';
    state.liveEnergy = 0.14;
  };
  $('btnLiveMic').onclick = () => {
    state.liveMuted = !state.liveMuted;
    $('btnLiveMic').classList.toggle('active', !state.liveMuted);
    $('liveStatusText').textContent = state.liveMuted ? 'Micrófono silenciado' : 'Escuchando';
  };
  $('liveVoiceQuick').onchange = (e) => {
    state.voiceName = e.target.value;
    persistState();
    updateAccountUI();
  };
  $('btnLiveManualSend').onclick = () => {
    const val = $('liveManualInput').value.trim();
    if (!val) return;
    $('liveManualInput').value = '';
    handleLiveTurn(val);
  };
  $('liveManualInput').addEventListener('keydown', (e) => {
    if (e.key === 'Enter') $('btnLiveManualSend').click();
  });

  // Clinical Lab
  document.querySelectorAll('.lab-card').forEach((card) => {
    card.addEventListener('click', () => {
      const tool = card.dataset.tool;
      if (tool === 'panic') {
        openPanicModal();
        return;
      }
      const cfg = LAB_CONFIG[tool];
      if (!cfg) return;
      state.activeLabTool = tool;
      $('labWorkspaceTitle').textContent = cfg.title;
      $('labWorkspaceDesc').textContent = cfg.desc;
      $('labInput').value = '';
      $('labOutput').classList.add('hidden');
      $('labWorkspace').classList.remove('hidden');
    });
  });

  $('btnCloseLabTool').onclick = () => $('labWorkspace').classList.add('hidden');
  $('btnClosePanic').onclick = closePanicModal;

  $('btnRunLabTool').onclick = async () => {
    const cfg = LAB_CONFIG[state.activeLabTool];
    const text = $('labInput').value.trim();
    if (!cfg || !text) return;
    const out = $('labOutput');
    out.classList.remove('hidden');
    out.innerHTML = '<div class="typing-dots"><span></span><span></span><span></span></div>';
    try {
      const res = await fetch(`${API_BASE}${cfg.endpoint}`, {
        method: 'POST',
        headers: authHeaders(),
        body: JSON.stringify({
          [cfg.field]: text,
          transcript: text,
          scenario: text,
          userReply: text,
          language: state.language,
        }),
      });
      const data = await res.json();
      const resultText = data.analysis || data.feedback || data.note || data.reply || data.summary || JSON.stringify(data, null, 2);
      out.innerHTML = renderMarkdown(resultText);
    } catch {
      out.innerHTML = '<p>No se pudo completar el análisis. Verifica tu conexión.</p>';
    }
  };

  // Settings
  $('btnSaveSettings').onclick = () => {
    state.assistantName = $('settingAssistantName').value.trim() || 'NEXUS';
    state.userName = $('settingUserName').value.trim();
    state.voiceName = $('settingVoice').value;
    state.language = $('settingLang').value;
    persistState();
    updateAccountUI();
    $('settingsSavedMsg').classList.remove('hidden');
    setTimeout(() => $('settingsSavedMsg').classList.add('hidden'), 1800);
  };
  $('btnOpenPortal').onclick = () => window.nexusDesktop?.openExternal(PORTAL_URL);

  // Auth Modal
  $('btnOpenAuth').onclick = () => $('authModal').classList.remove('hidden');
  $('btnCloseAuth').onclick = () => $('authModal').classList.add('hidden');
  $('btnAuthLogout').onclick = () => {
    state.token = '';
    state.email = '';
    persistState();
    updateAccountUI();
    $('authModal').classList.add('hidden');
  };
  $('btnAuthLogin').onclick = async () => {
    const email = $('authEmail').value.trim();
    const password = $('authPassword').value;
    $('authError').classList.add('hidden');
    if (!email || !password) return;
    try {
      const res = await fetch(`${API_BASE}/api/auth/login`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email, password }),
      });
      const data = await res.json();
      if (!res.ok || !data.token) throw new Error(data.message || 'Credenciales inválidas');
      state.token = data.token;
      state.email = email;
      if (data.user?.name) state.userName = data.user.name;
      persistState();
      updateAccountUI();
      $('authModal').classList.add('hidden');
    } catch (err) {
      $('authError').textContent = err.message;
      $('authError').classList.remove('hidden');
    }
  };
}

// Init
if (state.sessions.length > 0) {
  state.activeSessionId = state.sessions[0].id;
}
bindEvents();
updateAccountUI();
renderChatList();
renderMessages();
checkRemoteVersion();
