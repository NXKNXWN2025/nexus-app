'use strict';

const API_BASE = 'https://nexus-backend-b0vm.onrender.com';
const PORTAL_URL = 'https://nxknxwn2025.github.io/nexus-app/';
const APP_VERSION = '2.1.0';

function getDeviceId() {
  let id = localStorage.getItem('nexus_device_id');
  if (!id) {
    id = 'win_' + Math.random().toString(36).slice(2) + Date.now().toString(36);
    localStorage.setItem('nexus_device_id', id);
  }
  return id;
}

const state = {
  token: localStorage.getItem('nexus_token') || '',
  email: localStorage.getItem('nexus_email') || '',
  isPremium: localStorage.getItem('nexus_is_premium') === 'true',
  assistantName: localStorage.getItem('nexus_assistant_name') || 'NEXUS',
  userName: localStorage.getItem('nexus_user_name') || '',
  voiceName: localStorage.getItem('nexus_voice') || 'Aoede',
  language: localStorage.getItem('nexus_lang') || 'es',
  reasoningMode: 'auto',
  socraticMirror: false,
  sessions: JSON.parse(localStorage.getItem('nexus_sessions') || '[]'),
  journal: JSON.parse(localStorage.getItem('nexus_journal') || '[]'),
  habits: JSON.parse(localStorage.getItem('nexus_habits') || '[{"name":"Dormir 7–8 horas","done":false},{"name":"Hidratación y pausa activa","done":false},{"name":"Medicación / rutina diaria","done":false},{"name":"5 min de respiración consciente","done":false}]'),
  contacts: JSON.parse(localStorage.getItem('nexus_contacts') || '[]'),
  crisisContacts: JSON.parse(localStorage.getItem('nexus_crisis_contacts') || '[]'),
  importedAgenda: JSON.parse(localStorage.getItem('nexus_imported_agenda') || '[]'),
  capsules: JSON.parse(localStorage.getItem('nexus_capsules') || '[]'),
  patients: JSON.parse(localStorage.getItem('nexus_patients') || '[]'),
  memories: JSON.parse(localStorage.getItem('nexus_memories') || '[]'),
  activeFolder: 'all',
  autoLockMinutes: Number(localStorage.getItem('nexus_auto_lock_min') || '0'),
  discreetMode: localStorage.getItem('nexus_discreet_mode') === 'true',
  selectedMood: 3,
  activeSessionId: null,
  attachments: [],
  isGenerating: false,
  streamStopFlag: false,
  abortController: null,
  currentAudio: null,
  speakingMsgId: null,
  quotaUsed: 0,
  quotaLimit: 30,
  liveOpen: false,
  liveMuted: false,
  liveMediation: false,
  liveSpeaker: 'Auto',
  liveEnergy: 0.15,
  liveAnimId: null,
  liveRecognition: null,
  liveAudioCtx: null,
  liveMicStream: null,
  liveCamStream: null,
  activeAiTool: null,
  authMode: 'login',
  panicTimer: null,
  scaleAnswers: {},
};

const $ = (id) => document.getElementById(id);

function persistState() {
  localStorage.setItem('nexus_sessions', JSON.stringify(state.sessions.slice(0, 60)));
  localStorage.setItem('nexus_journal', JSON.stringify(state.journal.slice(0, 90)));
  localStorage.setItem('nexus_habits', JSON.stringify(state.habits));
  localStorage.setItem('nexus_contacts', JSON.stringify(state.contacts));
  localStorage.setItem('nexus_crisis_contacts', JSON.stringify(state.crisisContacts));
  localStorage.setItem('nexus_imported_agenda', JSON.stringify(state.importedAgenda.slice(0, 300)));
  localStorage.setItem('nexus_capsules', JSON.stringify(state.capsules));
  localStorage.setItem('nexus_patients', JSON.stringify(state.patients));
  localStorage.setItem('nexus_memories', JSON.stringify(state.memories.slice(0, 60)));
  localStorage.setItem('nexus_auto_lock_min', String(state.autoLockMinutes || 0));
  localStorage.setItem('nexus_discreet_mode', state.discreetMode ? 'true' : 'false');
  localStorage.setItem('nexus_assistant_name', state.assistantName);
  localStorage.setItem('nexus_user_name', state.userName);
  localStorage.setItem('nexus_voice', state.voiceName);
  localStorage.setItem('nexus_lang', state.language);
  localStorage.setItem('nexus_is_premium', state.isPremium ? 'true' : 'false');
  if (state.token) localStorage.setItem('nexus_token', state.token);
  else localStorage.removeItem('nexus_token');
  if (state.email) localStorage.setItem('nexus_email', state.email);
  else localStorage.removeItem('nexus_email');
  scheduleAutoCloudSync();
}

let autoCloudSyncTimer = null;
function scheduleAutoCloudSync() {
  if (!state.email) return;
  clearTimeout(autoCloudSyncTimer);
  autoCloudSyncTimer = setTimeout(async () => {
    try {
      const bundle = {
        sessions: state.sessions.slice(0, 40),
        journal: state.journal.slice(0, 60),
        habits: state.habits,
        contacts: state.contacts,
        patients: state.patients,
        memories: state.memories.slice(0, 60),
        updatedAt: Date.now(),
      };
      const payload = btoa(unescape(encodeURIComponent(JSON.stringify(bundle))));
      await fetch(`${API_BASE}/api/backup/${encodeURIComponent(state.email)}`, {
        method: 'PUT',
        headers: authHeaders(),
        body: JSON.stringify({ encryptedBlob: payload, iv: 'desktop_autosync_v1', version: APP_VERSION }),
      });
    } catch {}
  }, 4500);
}

async function autoCloudRestoreIfSignedIn() {
  if (!state.email) return;
  try {
    const res = await fetch(`${API_BASE}/api/backup/${encodeURIComponent(state.email)}`, { headers: authHeaders() });
    if (!res.ok) return;
    const data = await res.json();
    if (!data.encryptedBlob) return;
    const parsed = JSON.parse(decodeURIComponent(escape(atob(data.encryptedBlob))));
    if (Array.isArray(parsed.sessions) && state.sessions.length === 0) state.sessions = parsed.sessions;
    if (Array.isArray(parsed.journal) && state.journal.length === 0) state.journal = parsed.journal;
    if (Array.isArray(parsed.memories) && state.memories.length === 0) state.memories = parsed.memories;
    if (Array.isArray(parsed.contacts) && state.contacts.length === 0) state.contacts = parsed.contacts;
    if (Array.isArray(parsed.patients) && state.patients.length === 0) state.patients = parsed.patients;
    if (state.sessions.length > 0 && !state.activeSessionId) state.activeSessionId = state.sessions[0].id;
    renderChatList();
    renderMessages();
    renderWellness();
    renderPatients();
    renderMemories();
  } catch {}
}

function authHeaders() {
  const h = { 'Content-Type': 'application/json' };
  if (state.token) h['Authorization'] = `Bearer ${state.token}`;
  return h;
}

function userIdKey() {
  return (state.email || getDeviceId()).trim().toLowerCase();
}

function escapeHtml(str) {
  return String(str || '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
}

function showToast(message) {
  const stack = $('toastStack');
  if (!stack) return;
  const t = document.createElement('div');
  t.className = 'nexus-toast';
  t.textContent = message;
  stack.appendChild(t);
  setTimeout(() => { t.style.opacity = '0'; t.style.transition = 'opacity 0.25s'; setTimeout(() => t.remove(), 260); }, 2800);
}

let pendingConfirmAction = null;
function openConfirmDialog(title, body, onConfirm) {
  $('confirmTitle').textContent = title;
  $('confirmBody').textContent = body;
  pendingConfirmAction = onConfirm;
  $('confirmModal').classList.remove('hidden');
}

function renderMarkdown(md) {
  const lines = String(md || '').split('\n');
  let html = '';
  let inList = false;
  let tableRows = [];
  const fmt = (text) =>
    escapeHtml(text)
      .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
      .replace(/\*(.+?)\*/g, '<em>$1</em>')
      .replace(/`([^`]+)`/g, '<code>$1</code>');

  const flushTable = () => {
    if (tableRows.length === 0) return;
    html += '<table class="md-table">';
    tableRows.forEach((cells, idx) => {
      const tag = idx === 0 ? 'th' : 'td';
      html += `<tr>${cells.map((c) => `<${tag}>${fmt(c)}</${tag}>`).join('')}</tr>`;
    });
    html += '</table>';
    tableRows = [];
  };

  for (const raw of lines) {
    const line = raw.trim();
    if (!line) {
      if (inList) { html += '</ul>'; inList = false; }
      flushTable();
      continue;
    }
    if (line.startsWith('|') && line.endsWith('|')) {
      if (inList) { html += '</ul>'; inList = false; }
      const cells = line.slice(1, -1).split('|').map((c) => c.trim());
      if (cells.every((c) => /^:?-+:?$/.test(c))) continue;
      tableRows.push(cells);
      continue;
    }
    flushTable();
    if (line === '---' || line === '***') {
      if (inList) { html += '</ul>'; inList = false; }
      html += '<hr />';
    } else if (line.startsWith('> ')) {
      if (inList) { html += '</ul>'; inList = false; }
      html += `<blockquote>${fmt(line.slice(2))}</blockquote>`;
    } else if (line.startsWith('### ')) {
      if (inList) { html += '</ul>'; inList = false; }
      html += `<h4>${fmt(line.slice(4))}</h4>`;
    } else if (line.startsWith('## ') || line.startsWith('# ')) {
      if (inList) { html += '</ul>'; inList = false; }
      html += `<h3>${fmt(line.replace(/^#+\s*/, ''))}</h3>`;
    } else if (/^[-•*]\s+/.test(line)) {
      if (!inList) { html += '<ul>'; inList = true; }
      html += `<li>${fmt(line.replace(/^[-•*]\s+/, ''))}</li>`;
    } else {
      if (inList) { html += '</ul>'; inList = false; }
      html += `<p>${fmt(line)}</p>`;
    }
  }
  if (inList) html += '</ul>';
  flushTable();
  return html || `<p>${escapeHtml(md)}</p>`;
}

// ============================================================
// i18n APPLICATION (6 LANGUAGES)
// ============================================================
function applyLanguageUI() {
  const dict = (window.NEXUS_I18N && window.NEXUS_I18N[state.language]) || window.NEXUS_I18N.es;
  document.documentElement.lang = state.language;
  document.querySelectorAll('[data-i18n]').forEach((el) => {
    const k = el.dataset.i18n;
    if (dict[k]) el.textContent = dict[k];
  });
  $('chatSearchInput').placeholder = dict.searchChats;
  $('chatInput').placeholder = dict.inputPlaceholder;
}

// ============================================================
// SUBSCRIPTION, QUOTA & PRO GATE
// ============================================================
function updatePlanUI() {
  const isPro = state.isPremium;
  $('topPlanChip').textContent = isPro ? 'Profesional' : 'Personal';
  $('topPlanChip').classList.toggle('pro', isPro);
  $('planStatusBadge').textContent = isPro ? 'Plan Profesional activo' : 'Plan Personal activo';
  $('proLockGate').classList.toggle('hidden', isPro);
  $('proSuiteContent').classList.toggle('hidden', !isPro);
  if ($('proKpiStatus')) $('proKpiStatus').textContent = isPro ? 'Profesional' : 'Personal';
  if ($('proKpiPatients')) $('proKpiPatients').textContent = String(state.patients.length);

  const pct = Math.min(100, Math.round((state.quotaUsed / Math.max(1, state.quotaLimit)) * 100));
  $('quotaText').textContent = `${state.quotaUsed} / ${state.quotaLimit}`;
  $('quotaFill').style.width = `${pct}%`;
}

// ============================================================
// OFFICIAL CLINICAL PDF GENERATOR (NATIVE ELECTRON + BROWSER)
// ============================================================
async function exportClinicalPdf(title, rawContent, fileName = 'Nexus-Informe.pdf') {
  const nowStr = new Date().toLocaleString(state.language === 'en' ? 'en-US' : 'es-ES');
  const html = `<!DOCTYPE html><html lang="es"><head><meta charset="UTF-8"><title>${escapeHtml(title)}</title>
  <style>
    body{font-family:"Segoe UI",-apple-system,sans-serif;color:#111;background:#fff;padding:36px 42px;line-height:1.65;max-width:760px;margin:0 auto;}
    .hdr{display:flex;justify-content:space-between;align-items:center;border-bottom:2px solid #111;padding-bottom:14px;margin-bottom:24px;}
    .brand{font-size:18px;font-weight:700;letter-spacing:0.18em;}
    .meta{font-size:11.5px;color:#555;text-align:right;}
    h1{font-size:20px;margin:0 0 16px;font-weight:600;}
    .content{font-size:13.5px;white-space:pre-wrap;}
    .content p{margin:0 0 10px;}
    .content ul{padding-left:20px;margin:8px 0;}
    .ftr{margin-top:42px;padding-top:12px;border-top:1px solid #ddd;font-size:11px;color:#666;display:flex;justify-content:space-between;}
  </style></head><body>
    <div class="hdr">
      <div class="brand">Ψ NEXUS STUDIOS</div>
      <div class="meta">Documento Clínico Confidencial<br>${escapeHtml(nowStr)}</div>
    </div>
    <h1>${escapeHtml(title)}</h1>
    <div class="content">${renderMarkdown(rawContent)}</div>
    <div class="ftr"><span>Generado en Nexus Studios Desktop v${APP_VERSION}</span><span>${escapeHtml(state.userName || state.email || 'Profesional')}</span></div>
  </body></html>`;

  if (window.nexusDesktop?.exportPdf) {
    await window.nexusDesktop.exportPdf(html, fileName);
  } else {
    const w = window.open('', '_blank', 'width=840,height=920');
    if (w) {
      w.document.open();
      w.document.write(html);
      w.document.close();
      setTimeout(() => { w.focus(); w.print(); }, 250);
    }
  }
}

async function syncSubscriptionAndQuota() {
  const uid = encodeURIComponent(userIdKey());
  try {
    if (state.email) {
      const subRes = await fetch(`${API_BASE}/api/payments/subscription/${uid}`, { headers: authHeaders() });
      const sub = await subRes.json();
      if (sub && typeof sub.isPremium === 'boolean') {
        state.isPremium = sub.isPremium;
        persistState();
      }
    }
    const qRes = await fetch(`${API_BASE}/api/ai/quota/${uid}?premium=${state.isPremium ? 'true' : 'false'}`);
    const qData = await qRes.json();
    if (qData && qData.quota) {
      state.quotaUsed = qData.quota.used || 0;
      state.quotaLimit = qData.quota.limit || (state.isPremium ? 100 : 30);
    }
  } catch {}
  updatePlanUI();
}

// ============================================================
// CHAT SESSIONS + REAL-TIME CHATGPT-STYLE STREAMING
// ============================================================
function getActiveSession() {
  return state.sessions.find((s) => s.id === state.activeSessionId) || null;
}

function createNewSession(customTitle = 'Nueva conversación') {
  const session = {
    id: `chat_${Date.now()}`,
    title: customTitle,
    pinned: false,
    updatedAt: Date.now(),
    messages: [],
  };
  state.sessions.unshift(session);
  state.activeSessionId = session.id;
  persistState();
  renderChatList();
  renderMessages();
  switchView('chat');
  return session;
}

function renderChatList(filter = '') {
  const list = $('chatList');
  const q = filter.trim().toLowerCase();
  list.innerHTML = '';
  const sorted = [...state.sessions].sort((a, b) => (b.pinned ? 1 : 0) - (a.pinned ? 1 : 0) || b.updatedAt - a.updatedAt);
  const items = sorted.filter((s) => {
    const folderOk = state.activeFolder === 'all' || (s.folder || 'General') === state.activeFolder;
    const textOk = !q || s.title.toLowerCase().includes(q);
    return folderOk && textOk;
  });

  for (const s of items) {
    const div = document.createElement('div');
    div.className = `chat-item ${s.id === state.activeSessionId ? 'active' : ''}`;
    const folderTag = s.folder && s.folder !== 'General' ? `<span style="font-size:9.5px;color:var(--text-3);margin-left:5px;">· ${escapeHtml(s.folder)}</span>` : '';
    div.innerHTML = `
      <span class="chat-item-title">${s.pinned ? '· ' : ''}${escapeHtml(s.title)}${folderTag}</span>
      <div class="chat-item-actions">
        <button class="chat-mini-btn btn-folder" title="Cambiar carpeta"><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z"/></svg></button>
        <button class="chat-mini-btn btn-pin" title="Fijar"><svg width="12" height="12" viewBox="0 0 24 24" fill="${s.pinned ? 'currentColor' : 'none'}" stroke="currentColor" stroke-width="1.8"><polygon points="12 2 15 9 22 9 16.5 14 18.5 21 12 17 5.5 21 7.5 14 2 9 9 9 12 2"/></svg></button>
        <button class="chat-mini-btn btn-ren" title="Renombrar"><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M12 20h9"/><path d="M16.5 3.5a2.12 2.12 0 0 1 3 3L7 19l-4 1 1-4Z"/></svg></button>
        <button class="chat-mini-btn btn-del" title="Eliminar"><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg></button>
      </div>
    `;
    div.addEventListener('click', (e) => {
      if (e.target.closest('.chat-mini-btn')) return;
      state.activeSessionId = s.id;
      renderChatList($('chatSearchInput').value);
      renderMessages();
      switchView('chat');
    });
    div.querySelector('.btn-folder').onclick = (e) => {
      e.stopPropagation();
      const order = ['General', 'Trabajo', 'Relaciones', 'Clínica'];
      const idx = order.indexOf(s.folder || 'General');
      s.folder = order[(idx + 1) % order.length];
      persistState();
      renderChatList($('chatSearchInput').value);
      showToast(`Carpeta: ${s.folder}`);
    };
    div.querySelector('.btn-pin').onclick = (e) => {
      e.stopPropagation();
      s.pinned = !s.pinned;
      persistState();
      renderChatList($('chatSearchInput').value);
    };
    div.querySelector('.btn-ren').onclick = (e) => {
      e.stopPropagation();
      state.renamingSessionId = s.id;
      $('renameInput').value = s.title;
      $('renameModal').classList.remove('hidden');
      setTimeout(() => $('renameInput').focus(), 20);
    };
    div.querySelector('.btn-del').onclick = (e) => {
      e.stopPropagation();
      state.sessions = state.sessions.filter((x) => x.id !== s.id);
      if (state.activeSessionId === s.id) state.activeSessionId = state.sessions[0]?.id || null;
      persistState();
      renderChatList($('chatSearchInput').value);
      renderMessages();
    };
    list.appendChild(div);
  }
}

function renderMessages() {
  const session = getActiveSession();
  const container = $('messagesList');
  const empty = $('emptyState');
  container.innerHTML = '';

  if (!session || session.messages.length === 0) {
    $('viewChat')?.classList.add('is-empty');
    empty.classList.remove('hidden');
    return;
  }
  $('viewChat')?.classList.remove('is-empty');
  empty.classList.add('hidden');

  for (let i = 0; i < session.messages.length; i++) {
    const m = session.messages[i];
    if (m.role === 'user') {
      const row = document.createElement('div');
      row.className = 'msg-row-user';
      if (Array.isArray(m.images) && m.images.length > 0) {
        const imgs = document.createElement('div');
        imgs.className = 'msg-images';
        m.images.forEach((src) => {
          const im = document.createElement('img');
          im.className = 'msg-img-thumb';
          im.src = src;
          im.onclick = () => {
            $('lightboxImg').src = src;
            $('imgLightbox').classList.remove('hidden');
          };
          imgs.appendChild(im);
        });
        row.appendChild(imgs);
      }
      if (m.text) {
        const b = document.createElement('div');
        b.className = 'msg-bubble-user';
        b.textContent = m.text;
        row.appendChild(b);
      }
      container.appendChild(row);
    } else {
      const row = document.createElement('div');
      row.className = 'msg-row-ai';
      row.dataset.msgId = m.id;
      const isSpeaking = state.speakingMsgId === m.id;
      const bodyHtml = m.pending
        ? '<div class="thinking-shimmer"><span class="live-dot"></span> Pensando…</div>'
        : renderMarkdown(m.text) + (m.streaming ? '<span class="stream-cursor"></span>' : '');

      row.innerHTML = `
        <div class="msg-ai-avatar">Ψ</div>
        <div class="msg-ai-body">
          <div class="msg-ai-content">${bodyHtml}</div>
          ${m.pending || m.streaming ? '' : `
          <div class="msg-actions">
            <button class="msg-action-btn btn-copy" title="Copiar">
              <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><rect x="9" y="9" width="13" height="13" rx="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>
            </button>
            <button class="msg-action-btn btn-speak ${isSpeaking ? 'active' : ''}" title="${isSpeaking ? 'Detener audio' : 'Leer en voz alta'}">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><polygon points="11 5 6 9 2 9 2 15 6 15 11 19 11 5"/><path d="M15.54 8.46a5 5 0 0 1 0 7.07"/><path d="M19.07 4.93a10 10 0 0 1 0 14.14"/></svg>
            </button>
            <button class="msg-action-btn btn-regen" title="Regenerar">
              <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>
            </button>
          </div>`}
        </div>
      `;

      if (!m.pending && !m.streaming) {
        const btnCopy = row.querySelector('.btn-copy');
        btnCopy.onclick = async () => {
          await navigator.clipboard.writeText(m.text);
          btnCopy.innerHTML = '✓';
          setTimeout(() => renderMessages(), 1200);
        };
        row.querySelector('.btn-speak').onclick = () => playStudioVoice(m.text, m.id);
        row.querySelector('.btn-regen').onclick = () => regenerateAt(i);
      }
      container.appendChild(row);
    }
  }
  const scroller = $('messagesContainer');
  scroller.scrollTop = scroller.scrollHeight;
}

// Smooth ChatGPT-style real-time character/chunk streaming with natural cadence
async function streamTextIntoMessage(aiMsg, fullText) {
  aiMsg.pending = false;
  aiMsg.streaming = true;
  aiMsg.text = '';
  renderMessages();

  const text = String(fullText || '');
  let pos = 0;
  const scroller = $('messagesContainer');

  return new Promise((resolve) => {
    function step() {
      if (state.streamStopFlag || pos >= text.length) {
        aiMsg.streaming = false;
        renderMessages();
        resolve();
        return;
      }
      // Natural ChatGPT streaming speed: 3-6 chars per tick, gentle pause on punctuation
      const stepSize = text.length > 1400 ? 7 : text.length > 600 ? 5 : 3;
      const nextChunk = text.slice(pos, pos + stepSize);
      aiMsg.text += nextChunk;
      pos += nextChunk.length;

      const row = document.querySelector(`.msg-row-ai[data-msg-id="${aiMsg.id}"] .msg-ai-content`);
      if (row) {
        row.innerHTML = renderMarkdown(aiMsg.text) + '<span class="stream-cursor"></span>';
      }
      scroller.scrollTop = scroller.scrollHeight;

      const lastChar = nextChunk[nextChunk.length - 1] || '';
      const delay = lastChar === '\n' ? 55 : /[.!?]/.test(lastChar) ? 42 : 20;
      setTimeout(step, delay);
    }
    step();
  });
}

function checkCrisisRisk(text) {
  const riskRe = /(suicid|quitarme la vida|no quiero vivir|matarme|autolesi|cortarme|morirme)/i;
  if (riskRe.test(String(text || ''))) {
    $('crisisBanner').classList.remove('hidden');
  }
}

async function sendChatMessage(overridePrompt = null) {
  const input = $('chatInput');
  const promptText = (overridePrompt !== null ? overridePrompt : input.value).trim();
  if ((!promptText && state.attachments.length === 0) || state.isGenerating) return;

  checkCrisisRisk(promptText);
  if (!getActiveSession()) createNewSession();
  const session = getActiveSession();
  if (session.messages.length === 0) {
    session.title = (promptText || state.attachments[0]?.name || 'Conversación').slice(0, 42);
  }

  const sentAttachments = [...state.attachments];
  const imgPreviews = sentAttachments.filter((a) => a.dataUrl && a.mimeType.startsWith('image/')).map((a) => a.dataUrl);

  const userMsg = { id: `u_${Date.now()}`, role: 'user', text: promptText, images: imgPreviews };
  const aiMsg = { id: `a_${Date.now() + 1}`, role: 'assistant', text: '', pending: true, streaming: false };
  session.messages.push(userMsg, aiMsg);
  session.updatedAt = Date.now();

  if (overridePrompt === null) {
    input.value = '';
    autoResizeInput();
  }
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
  const aiMsg = { id: `a_${Date.now()}`, role: 'assistant', text: '', pending: true, streaming: false };
  session.messages.push(aiMsg);
  renderMessages();
  await executeAiCompletion(session, aiMsg, []);
}

async function executeAiCompletion(session, aiMsg, attachments) {
  state.isGenerating = true;
  state.streamStopFlag = false;
  state.abortController = new AbortController();
  updateComposerButtons();

  const history = session.messages
    .filter((m) => !m.pending)
    .slice(-16)
    .map((m) => ({ role: m.role === 'user' ? 'user' : 'assistant', content: m.text || '[Adjunto]' }));

  const relGraph = state.contacts.map((c) => `${c.name} (${c.rel})`).join(', ');
  const sysPrompt = `Eres ${state.assistantName || 'NEXUS'}, asistente clínico y de acompañamiento emocional de Nexus Studios.${state.userName ? ` El usuario se llama ${state.userName}.` : ''} Responde con calidez, claridad y rigor basado en evidencia en idioma ${state.language || 'es'}.`;

  const memSummary = state.memories.length > 0
    ? `\n\n[MEMORIA GUARDADA DEL USUARIO]\n${state.memories.slice(0, 12).map((m) => `- ${m.text}`).join('\n')}`
    : '';
  const reqPayload = {
    userId: userIdKey(),
    isPremium: state.isPremium,
    systemPrompt: sysPrompt + memSummary,
    messages: history,
    language: state.language || 'es',
    reasoningMode: state.reasoningMode || 'auto',
    socraticMirror: state.socraticMirror,
    relationshipGraph: relGraph,
    clientContext: buildClientContext(),
    attachments: attachments.map((a) => ({ name: a.name, mimeType: a.mimeType, data: a.base64 })),
  };

  try {
    // 1. Real SSE Streaming from /api/ai/stream (<1s to first token, true ChatGPT feel)
    const res = await fetch(`${API_BASE}/api/ai/stream`, {
      method: 'POST',
      headers: authHeaders(),
      body: JSON.stringify(reqPayload),
      signal: state.abortController.signal,
    });

    if (!res.ok) {
      const errData = await res.json().catch(() => ({}));
      throw new Error(errData.error || errData.message || `HTTP ${res.status}`);
    }

    if (res.body && typeof res.body.getReader === 'function') {
      aiMsg.pending = false;
      aiMsg.streaming = true;
      aiMsg.text = '';
      renderMessages();

      const reader = res.body.getReader();
      const decoder = new TextDecoder('utf-8');
      let sseBuf = '';
      const scroller = $('messagesContainer');

      while (!state.streamStopFlag) {
        const { value, done } = await reader.read();
        if (done) break;
        sseBuf += decoder.decode(value, { stream: true });
        const lines = sseBuf.split('\n');
        sseBuf = lines.pop() || '';
        for (const raw of lines) {
          const line = raw.trim();
          if (!line.startsWith('data:')) continue;
          const jsonStr = line.slice(5).trim();
          if (!jsonStr || jsonStr === '[DONE]') continue;
          try {
            const parsed = JSON.parse(jsonStr);
            if (parsed.text) {
              aiMsg.text += parsed.text;
              const row = document.querySelector(`.msg-row-ai[data-msg-id="${aiMsg.id}"] .msg-ai-content`);
              if (row) row.innerHTML = renderMarkdown(aiMsg.text) + '<span class="stream-cursor"></span>';
              scroller.scrollTop = scroller.scrollHeight;
            }
          } catch {}
        }
      }
      aiMsg.streaming = false;
      if (!aiMsg.text.trim()) throw new Error('EMPTY_STREAM');
      state.quotaUsed = Math.min(state.quotaLimit, state.quotaUsed + 1);
      updatePlanUI();
    } else {
      throw new Error('NO_STREAM_BODY');
    }
  } catch (err) {
    if (err.name === 'AbortError') {
      aiMsg.pending = false;
      aiMsg.streaming = false;
      aiMsg.text = aiMsg.text || 'Generación detenida.';
    } else if (err.message === 'EMPTY_STREAM' || err.message === 'NO_STREAM_BODY') {
      // Seamless fallback to /api/ai/chat with smooth progressive reveal
      try {
        const fbRes = await fetch(`${API_BASE}/api/ai/chat`, {
          method: 'POST', headers: authHeaders(), body: JSON.stringify(reqPayload), signal: state.abortController.signal,
        });
        const fbData = await fbRes.json();
        if (!fbRes.ok) throw new Error(fbData.error || 'Error de conexión');
        await streamTextIntoMessage(aiMsg, fbData.reply || 'No pude generar una respuesta.');
      } catch (fbErr) {
        aiMsg.pending = false; aiMsg.streaming = false;
        aiMsg.text = fbErr.message || 'No se pudo conectar con el servidor de Nexus Studios.';
      }
    } else {
      aiMsg.pending = false;
      aiMsg.streaming = false;
      aiMsg.text = err.message && !err.message.includes('Failed to fetch')
        ? err.message
        : 'No se pudo conectar con el servidor de Nexus Studios. Verifica tu conexión a internet e intenta de nuevo.';
    }
  } finally {
    state.isGenerating = false;
    state.abortController = null;
    persistState();
    updateComposerButtons();
    renderMessages();
  }
}

let ttsPlaybackToken = 0;

function stopAudioPlayback() {
  ttsPlaybackToken += 1;
  if (state.currentAudio) {
    state.currentAudio.pause();
    state.currentAudio = null;
  }
  state.speakingMsgId = null;
  renderMessages();
}

function cleanTextForSpeech(raw) {
  return String(raw || '')
    .replace(/```[\s\S]*?```/g, ' ')
    .replace(/[#*_`>|]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, 2200);
}

function splitIntoSpeechChunks(cleanText) {
  const sentences = cleanText.match(/[^.!?]+[.!?]*\s*/g) || [cleanText];
  const chunks = [];
  let cur = '';
  for (const s of sentences) {
    const limit = chunks.length === 0 ? 170 : 420;
    if ((cur + s).length > limit && cur.trim()) {
      chunks.push(cur.trim());
      cur = s;
    } else {
      cur += s;
    }
  }
  if (cur.trim()) chunks.push(cur.trim());
  return chunks;
}

async function fetchTtsAudioDataUrl(chunkText) {
  const res = await fetch(`${API_BASE}/api/ai/tts`, {
    method: 'POST',
    headers: authHeaders(),
    body: JSON.stringify({
      text: chunkText,
      voiceName: state.voiceName || 'Aoede',
      language: state.language || 'es',
    }),
  });
  const data = await res.json();
  if (!res.ok || !data.audioBase64) throw new Error(data.error || data.message || 'Audio no disponible');
  return `data:${data.mimeType || 'audio/wav'};base64,${data.audioBase64}`;
}

async function playStudioVoice(text, msgId = null) {
  if (msgId && state.speakingMsgId === msgId) {
    stopAudioPlayback();
    return;
  }
  stopAudioPlayback();
  const myToken = ttsPlaybackToken;
  state.speakingMsgId = msgId;
  if (msgId) renderMessages();

  try {
    const cleanSpeech = cleanTextForSpeech(text);
    if (!cleanSpeech) throw new Error('Sin texto para leer');
    const chunks = splitIntoSpeechChunks(cleanSpeech);

    // Pre-fetch chunk 0 immediately, then pipeline chunk i+1 while chunk i plays
    let nextPromise = fetchTtsAudioDataUrl(chunks[0]);

    for (let i = 0; i < chunks.length; i++) {
      if (myToken !== ttsPlaybackToken) return;
      const audioSrc = await nextPromise;
      if (myToken !== ttsPlaybackToken) return;

      // Start fetching next chunk in background while this one plays
      nextPromise = i + 1 < chunks.length ? fetchTtsAudioDataUrl(chunks[i + 1]) : null;

      await new Promise((resolve) => {
        const audio = new Audio(audioSrc);
        state.currentAudio = audio;
        let outPulse = null;

        if (state.liveOpen) {
          $('liveStatusText').textContent = 'Hablando';
          let t = 0;
          outPulse = setInterval(() => {
            if (!state.currentAudio || state.currentAudio.paused) return;
            t += 0.32;
            state.liveEnergy = 0.42 + Math.abs(Math.sin(t * 1.7) * Math.cos(t * 0.9)) * 0.55;
          }, 45);
        }

        const finish = () => {
          if (outPulse) clearInterval(outPulse);
          resolve();
        };
        audio.onended = finish;
        audio.onerror = finish;
        audio.play().catch(finish);
      });
    }

    if (myToken === ttsPlaybackToken) {
      state.currentAudio = null;
      state.speakingMsgId = null;
      if (state.liveOpen) {
        $('liveStatusText').textContent = 'Escuchando';
        state.liveEnergy = 0.16;
      }
      renderMessages();
    }
  } catch (err) {
    if (myToken === ttsPlaybackToken) {
      state.speakingMsgId = null;
      showToast(err.message || 'No se pudo reproducir el audio');
      renderMessages();
    }
  }
}

function updateComposerButtons() {
  const hasContent = $('chatInput').value.trim().length > 0 || state.attachments.length > 0;
  $('btnStopGen').classList.toggle('hidden', !state.isGenerating);
  $('btnSend').classList.toggle('hidden', state.isGenerating || !hasContent);
  $('btnOpenLive').classList.toggle('hidden', state.isGenerating || hasContent);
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
    updateComposerButtons();
    return;
  }
  strip.classList.remove('hidden');
  state.attachments.forEach((a, idx) => {
    const chip = document.createElement('div');
    chip.className = 'att-chip';
    chip.innerHTML = `${a.mimeType.startsWith('image/') ? `<img src="${a.dataUrl}" />` : ''}<span>${escapeHtml(a.name)}</span><button>×</button>`;
    chip.querySelector('button').onclick = () => {
      state.attachments.splice(idx, 1);
      renderAttachments();
    };
    strip.appendChild(chip);
  });
  updateComposerButtons();
}

function switchView(viewName) {
  document.querySelectorAll('.nav-tab').forEach((t) => t.classList.toggle('active', t.dataset.view === viewName));
  $('viewChat').classList.toggle('active', viewName === 'chat');
  $('viewWellness').classList.toggle('active', viewName === 'wellness');
  $('viewPro').classList.toggle('active', viewName === 'pro');
  $('viewPlans').classList.toggle('active', viewName === 'plans');
  $('viewSettings').classList.toggle('active', viewName === 'settings');
  if (viewName === 'plans') loadPaymentHistory();
}

// ============================================================
// WELLNESS: JOURNAL, 7-DAY CHART, HABITS, CONTACTS, CAPSULES, CRISIS
// ============================================================
function parseContactsFile(rawText) {
  const results = [];
  if (/BEGIN:VCARD/i.test(rawText)) {
    const cards = rawText.split(/BEGIN:VCARD/i).slice(1);
    for (const card of cards) {
      const fn = (card.match(/FN[^:]*:([^\r\n]+)/i)?.[1] || '').trim();
      const tel = (card.match(/TEL[^:]*:([^\r\n]+)/i)?.[1] || '').trim();
      if (fn && tel) results.push({ name: fn, phone: tel, role: 'Agenda' });
    }
  } else {
    const lines = rawText.split(/\r?\n/).filter(Boolean);
    for (let i = 0; i < lines.length; i++) {
      const cols = lines[i].split(',').map((s) => s.replace(/^"|"$/g, '').trim());
      if (i === 0 && /name|nombre/i.test(cols[0])) continue;
      const name = cols[0] || '';
      const phone = cols.find((c) => /\+?\d[\d\s\-()]{6,}/.test(c)) || '';
      if (name && phone) results.push({ name, phone, role: 'Agenda' });
    }
  }
  return results;
}

function renderAgendaPicker(filter = '') {
  const list = $('agendaPickerList');
  if (!list) return;
  const q = filter.trim().toLowerCase();
  list.innerHTML = '';

  const items = state.importedAgenda.filter((c) => !q || c.name.toLowerCase().includes(q) || c.phone.includes(q));
  if (items.length === 0) {
    list.innerHTML = '<div style="padding:28px 16px;text-align:center;color:var(--text-3);font-size:12.5px;line-height:1.55;">Pulsa <strong>Contactos PC</strong> o <strong>Sincronizar agenda (.vcf / .csv)</strong> para cargar tus contactos de WhatsApp, iPhone o Google y seleccionarlos en 1 clic.</div>';
    return;
  }

  items.slice(0, 80).forEach((c) => {
    const initials = String(c.name || '?').split(/\s+/).map((w) => w[0] || '').join('').slice(0, 2).toUpperCase();
    const btn = document.createElement('button');
    btn.className = 'picker-row';
    btn.innerHTML = `
      <span style="display:flex;align-items:center;gap:10px;min-width:0;">
        <span class="contact-avatar-circle">${escapeHtml(initials)}</span>
        <span style="min-width:0;">
          <strong style="color:var(--text);font-weight:500;display:block;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${escapeHtml(c.name)}</strong>
          <span style="font-size:11.5px;color:var(--text-3);">${escapeHtml(c.phone)}</span>
        </span>
      </span>
      <span class="timeline-score">Seleccionar</span>
    `;
    btn.onclick = () => {
      if (!state.crisisContacts.some((x) => x.phone === c.phone && x.name === c.name)) {
        state.crisisContacts.unshift({ name: c.name, phone: c.phone, role: c.source || 'Contacto de confianza' });
        persistState();
        renderWellness();
        showToast(`${c.name} añadido automáticamente`);
        $('contactPickerModal')?.classList.add('hidden');
      } else {
        showToast(`${c.name} ya está en tu red`);
      }
    };
    list.appendChild(btn);
  });
}

function renderWellness() {
  // Journal history (clean hairline timeline)
  const jBox = $('journalHistory');
  jBox.innerHTML = '';
  state.journal.slice(0, 4).forEach((entry) => {
    const row = document.createElement('div');
    row.className = 'timeline-row';
    row.innerHTML = `<span style="color:var(--text-2);overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${escapeHtml(entry.note || 'Registro emocional')}</span><span style="display:flex;align-items:center;gap:8px;flex-shrink:0;"><span style="color:var(--text-3);font-size:11px;">${entry.date}</span><span class="timeline-score">${entry.mood}/5</span></span>`;
    jBox.appendChild(row);
  });

  // 7-day chart & streak
  $('streakCount').textContent = String(Math.min(state.journal.length, 30));
  const chart = $('weeklyChart');
  chart.innerHTML = '';
  const days = ['L', 'M', 'X', 'J', 'V', 'S', 'D'];
  for (let i = 0; i < 7; i++) {
    const entry = state.journal[6 - i];
    const h = entry ? Math.round((entry.mood / 5) * 66) : 6;
    const col = document.createElement('div');
    col.className = 'chart-col';
    col.innerHTML = `<div class="chart-bar" style="height:${h}px;opacity:${entry ? 0.92 : 0.18};"></div><span class="chart-lbl">${days[i]}</span>`;
    chart.appendChild(col);
  }

  // Clean interactive monochrome habit checklist
  const hBox = $('habitsList');
  hBox.innerHTML = '';
  state.habits.forEach((hb, idx) => {
    const row = document.createElement('div');
    row.className = `habit-check-row ${hb.done ? 'done' : ''}`;
    row.innerHTML = `<span class="habit-box">${hb.done ? '<svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>' : ''}</span><span>${escapeHtml(hb.name)}</span>`;
    row.onclick = () => {
      state.habits[idx].done = !state.habits[idx].done;
      persistState();
      renderWellness();
    };
    hBox.appendChild(row);
  });

  // Contacts (clinical relational list)
  const cBox = $('contactsList');
  cBox.innerHTML = '';
  state.contacts.forEach((c, idx) => {
    const row = document.createElement('div');
    row.className = 'timeline-row';
    row.innerHTML = `
      <div style="min-width:0;">
        <div style="color:var(--text);font-weight:500;">${escapeHtml(c.name)} <span style="color:var(--text-3);font-weight:400;">· ${escapeHtml(c.rel)}</span></div>
        ${c.note ? `<div style="font-size:11.5px;color:var(--text-3);overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${escapeHtml(c.note)}</div>` : ''}
      </div>
      <span style="display:flex;gap:6px;align-items:center;flex-shrink:0;">
        <button class="btn-outline-sm btn-chat-c" style="padding:3px 9px;font-size:11.5px;">Estudiar</button>
        <button class="chat-mini-btn btn-del-c" title="Eliminar"><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg></button>
      </span>
    `;
    row.querySelector('.btn-chat-c').onclick = () => {
      createNewSession(`Estudio: ${c.name}`);
      sendChatMessage(`Analiza clínicamente la dinámica relacional con ${c.name} (patrón: ${c.rel}).${c.note ? ` Observación: ${c.note}.` : ''} Incluye hipótesis sistémicas, límites y estrategias prácticas.`);
    };
    row.querySelector('.btn-del-c').onclick = () => {
      state.contacts.splice(idx, 1);
      persistState();
      renderWellness();
    };
    cBox.appendChild(row);
  });

  // Apple Notes style list
  const capBox = $('capsulesList');
  capBox.innerHTML = '';
  if (state.capsules.length === 0) {
    capBox.innerHTML = '<div style="padding:20px 12px;text-align:center;color:var(--text-3);font-size:12.5px;">Sin apuntes guardados.<br>Escribe a la derecha y pulsa Guardar.</div>';
  }
  state.capsules.forEach((cap, idx) => {
    const unlocked = !cap.days || Date.now() >= cap.unlockAt;
    const btn = document.createElement('button');
    btn.className = `apple-note-row ${state.selectedCapsuleIdx === idx ? 'active' : ''}`;
    btn.innerHTML = `
      <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;width:100%;">
        <span class="apple-note-row-title">${escapeHtml(cap.title || 'Sin título')}</span>
        <span style="font-size:10.5px;color:var(--text-3);flex-shrink:0;">${cap.days ? `${cap.days}d` : 'Nota'}</span>
      </div>
      <div class="apple-note-row-meta">${unlocked ? escapeHtml(cap.text.slice(0, 48)) : `Revisión: ${new Date(cap.unlockAt).toLocaleDateString()}`}</div>
    `;
    btn.onclick = () => {
      state.selectedCapsuleIdx = idx;
      if ($('capsuleTitle')) $('capsuleTitle').value = cap.title || '';
      if ($('capsuleText')) $('capsuleText').value = cap.text || '';
      if ($('capsuleDays')) $('capsuleDays').value = String(cap.days || 0);
      renderWellness();
    };
    capBox.appendChild(btn);
  });

  renderAgendaPicker($('agendaSearchInput')?.value || '');

  // KPI overview numbers
  const doneHabits = state.habits.filter((h) => h.done).length;
  const recentMoods = state.journal.slice(0, 7).map((j) => Number(j.mood || 0)).filter(Boolean);
  const avgMood = recentMoods.length ? (recentMoods.reduce((a, b) => a + b, 0) / recentMoods.length).toFixed(1) : '—';
  if ($('kpiStreak')) $('kpiStreak').textContent = `${Math.min(state.journal.length, 30)} días`;
  if ($('kpiAvgMood')) $('kpiAvgMood').textContent = avgMood === '—' ? '—' : `${avgMood} / 5`;
  if ($('kpiHabits')) $('kpiHabits').textContent = `${doneHabits} / ${state.habits.length}`;
  if ($('kpiContacts')) $('kpiContacts').textContent = String(state.contacts.length);

  // Interactive SVG Relationship Graph (wide Apple canvas 680x210)
  const svg = $('relGraphSvg');
  if (svg) {
    const cx = 340, cy = 105, rx = 185, ry = 68;
    let markup = '';
    const nodes = state.contacts.slice(0, 8);
    nodes.forEach((c, idx) => {
      const ang = (idx / Math.max(1, nodes.length)) * Math.PI * 2 - Math.PI / 2;
      const nx = Math.round(cx + Math.cos(ang) * rx);
      const ny = Math.round(cy + Math.sin(ang) * ry);
      const dashed = c.rel === 'Tenso' || c.rel === 'Evitativo' ? 'stroke-dasharray="4 4"' : '';
      markup += `<line x1="${cx}" y1="${cy}" x2="${nx}" y2="${ny}" stroke="rgba(255,255,255,0.2)" stroke-width="1.2" ${dashed}/>`;
      markup += `<rect x="${nx - 46}" y="${ny - 15}" width="92" height="30" rx="15" fill="#18181b" stroke="rgba(255,255,255,0.28)" stroke-width="1"/>`;
      markup += `<text x="${nx}" y="${ny + 4}" text-anchor="middle" fill="#f4f4f5" font-size="11" font-family="Inter,sans-serif">${escapeHtml(c.name.slice(0, 11))}</text>`;
    });
    markup += `<circle cx="${cx}" cy="${cy}" r="22" fill="#ffffff"/>`;
    markup += `<text x="${cx}" y="${cy + 4}" text-anchor="middle" fill="#09090b" font-size="11" font-weight="600" font-family="Inter,sans-serif">TÚ</text>`;
    if (nodes.length === 0) {
      markup += `<text x="${cx}" y="182" text-anchor="middle" fill="#71717a" font-size="12" font-family="Inter,sans-serif">Pulsa "+ Nuevo vínculo" para construir tu mapa relacional</text>`;
    }
    svg.innerHTML = markup;
  }

  // Trusted Crisis Support Contacts (user-added)
  const crBox = $('crisisContactsList');
  if (crBox) {
    crBox.innerHTML = '';
    if (state.crisisContacts.length === 0) {
      crBox.innerHTML = '<p style="color:var(--text-3);font-size:12.5px;padding-top:10px;">Aún no has agregado contactos de confianza. Añade al menos una persona cercana.</p>';
    }
    state.crisisContacts.forEach((c, idx) => {
      const cleanDigits = String(c.phone || '').replace(/[^\d]/g, '');
      const waUrl = cleanDigits ? `https://wa.me/${cleanDigits}?text=${encodeURIComponent('Hola, necesito hablar un momento. ¿Tienes unos minutos?')}` : '';
      const row = document.createElement('div');
      row.className = 'timeline-row';
      row.innerHTML = `
        <div style="min-width:0;">
          <div style="color:var(--text);font-weight:500;">${escapeHtml(c.name)} <span style="color:var(--text-3);font-weight:400;">· ${escapeHtml(c.role || 'Apoyo')}</span></div>
          <div style="font-size:11.5px;color:var(--text-3);">${escapeHtml(c.phone || 'Sin teléfono')}</div>
        </div>
        <div style="display:flex;gap:6px;align-items:center;flex-shrink:0;">
          ${waUrl ? `<button class="btn-solid-sm btn-wa-c" style="padding:4px 10px;font-size:11.5px;">WhatsApp</button>` : ''}
          <button class="chat-mini-btn btn-del-cc" title="Eliminar"><svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg></button>
        </div>
      `;
      const waBtn = row.querySelector('.btn-wa-c');
      if (waBtn) {
        waBtn.onclick = () => {
          if (window.nexusDesktop?.openExternal) window.nexusDesktop.openExternal(waUrl);
          else window.open(waUrl, '_blank');
        };
      }
      row.querySelector('.btn-del-cc').onclick = () => {
        state.crisisContacts.splice(idx, 1);
        persistState();
        renderWellness();
      };
      crBox.appendChild(row);
    });
  }
}

// ============================================================
// PROFESSIONAL: SPLIT-PANE 7 SCALES + PATIENTS TABLE + SOAP STUDIO
// ============================================================
let activeScaleId = 'PHQ-9';
let soapCount = Number(localStorage.getItem('nexus_soap_count') || '0');

function initScales() {
  if ($('proKpiSoap')) $('proKpiSoap').textContent = String(soapCount);
  if (window.NEXUS_SCALES?.length) renderActiveScale(window.NEXUS_SCALES[0].id);
}

function renderScaleNav() {
  const nav = $('scaleListNav');
  if (!nav) return;
  nav.innerHTML = '';
  (window.NEXUS_SCALES || []).forEach((sc) => {
    const ans = state.scaleAnswers[sc.id] || [];
    const score = ans.reduce((a, b) => a + b, 0);
    const parts = sc.name.split('·');
    const btn = document.createElement('button');
    btn.className = `scale-nav-item ${sc.id === activeScaleId ? 'active' : ''}`;
    btn.innerHTML = `
      <div>
        <div class="scale-nav-code">${escapeHtml(parts[0].trim())}</div>
        <div class="scale-nav-sub">${escapeHtml((parts[1] || '').trim())}</div>
      </div>
      <span class="scale-nav-badge">${score}</span>
    `;
    btn.onclick = () => renderActiveScale(sc.id);
    nav.appendChild(btn);
  });
}

function renderActiveScale(scaleId) {
  const scale = (window.NEXUS_SCALES || []).find((s) => s.id === scaleId);
  if (!scale) return;
  activeScaleId = scale.id;
  $('scaleTitle').textContent = scale.name;
  const box = $('scaleQuestionsBox');
  box.innerHTML = '';
  if (!state.scaleAnswers[scale.id]) state.scaleAnswers[scale.id] = new Array(scale.questions.length).fill(0);

  const maxScore = scale.questions.length * scale.maxPerItem;
  const total = state.scaleAnswers[scale.id].reduce((a, b) => a + b, 0);
  $('scaleScoreVal').textContent = String(total);
  if ($('scaleMaxVal')) $('scaleMaxVal').textContent = String(maxScore);
  $('scaleInterpretVal').textContent = scale.interpret(total);
  if ($('scaleSeverityFill')) $('scaleSeverityFill').style.width = `${Math.min(100, Math.round((total / Math.max(1, maxScore)) * 100))}%`;

  renderScaleNav();

  scale.questions.forEach((q, qi) => {
    const div = document.createElement('div');
    div.className = 'scale-q';
    div.innerHTML = `<div style="font-size:13.2px;color:rgba(255,255,255,0.92);">${qi + 1}. ${escapeHtml(q)}</div><div class="scale-opts"></div>`;
    const opts = div.querySelector('.scale-opts');
    scale.options.forEach((optLabel, val) => {
      const b = document.createElement('button');
      b.className = `scale-opt ${state.scaleAnswers[scale.id][qi] === val ? 'active' : ''}`;
      b.textContent = optLabel;
      b.onclick = () => {
        state.scaleAnswers[scale.id][qi] = val;
        renderActiveScale(scale.id);
      };
      opts.appendChild(b);
    });
    box.appendChild(div);
  });
}

function renderPatients() {
  const box = $('patientsList');
  if (!box) return;
  if ($('proKpiPatients')) $('proKpiPatients').textContent = String(state.patients.length);
  const targetSel = $('scalePatientTarget');
  if (targetSel) {
    targetSel.innerHTML = '<option value="">Asociar a expediente…</option>';
    state.patients.forEach((p, idx) => {
      const o = document.createElement('option');
      o.value = String(idx);
      o.textContent = p.name;
      targetSel.appendChild(o);
    });
  }
  box.innerHTML = '';
  if (state.patients.length === 0) {
    box.innerHTML = '<tr><td colspan="5" style="text-align:center;color:var(--text-3);padding:24px;">Sin expedientes registrados todavía.</td></tr>';
    return;
  }
  state.patients.forEach((p, idx) => {
    const tr = document.createElement('tr');
    tr.innerHTML = `
      <td><strong>${escapeHtml(p.name)}</strong></td>
      <td>${escapeHtml(p.motif)}</td>
      <td>${escapeHtml(p.fee)}</td>
      <td>${p.date}</td>
      <td style="text-align:right;white-space:nowrap;">
        <button class="btn-outline-sm btn-evo-case" style="padding:4px 9px;font-size:11.5px;margin-right:4px;">Evolución</button>
        <button class="btn-outline-sm btn-open-case" style="padding:4px 9px;font-size:11.5px;margin-right:4px;">Chat</button>
        <button class="chat-mini-btn btn-del-pat" title="Eliminar">✕</button>
      </td>
    `;
    tr.querySelector('.btn-evo-case').onclick = () => showPatientEvolution(idx);
    tr.querySelector('.btn-open-case').onclick = () => {
      createNewSession(`Caso: ${p.name}`);
      sendChatMessage(`Ayúdame con la formulación clínica (5Ps) y plan de intervención para el expediente ${p.name}. Motivo de consulta: ${p.motif}.`);
    };
    tr.querySelector('.btn-del-pat').onclick = () => {
      state.patients.splice(idx, 1);
      persistState();
      renderPatients();
    };
    box.appendChild(tr);
  });
}

function showPatientEvolution(patIdx) {
  const p = state.patients[patIdx];
  if (!p) return;
  const card = $('patientEvolutionCard');
  card.classList.remove('hidden');
  $('evoPatientTitle').textContent = `Evolución de ${p.name} · ${p.motif}`;
  const logs = Array.isArray(p.scales) ? p.scales : [];
  const svg = $('evoChartSvg');
  const rows = $('evoHistoryRows');
  rows.innerHTML = '';

  const alertBadge = $('evoAlertBadge');
  alertBadge.classList.add('hidden');
  if (logs.length >= 2 && logs[logs.length - 1].score - logs[logs.length - 2].score >= 3) {
    alertBadge.classList.remove('hidden');
  }

  if (logs.length === 0) {
    svg.innerHTML = '<text x="300" y="78" text-anchor="middle" fill="#71717a" font-size="12" font-family="Inter,sans-serif">Guarda puntuaciones desde Psicometría (7 Escalas) para graficar la curva longitudinal</text>';
    return;
  }

  const maxV = Math.max(10, ...logs.map((l) => l.max || 27));
  const pts = logs.map((l, i) => {
    const x = logs.length === 1 ? 300 : 40 + (i / (logs.length - 1)) * 520;
    const y = 128 - (l.score / maxV) * 98;
    return { x: Math.round(x), y: Math.round(y), ...l };
  });
  let markup = '<line x1="30" y1="128" x2="570" y2="128" stroke="rgba(255,255,255,0.12)" stroke-width="1"/>';
  if (pts.length > 1) {
    markup += `<polyline fill="none" stroke="#ffffff" stroke-width="2" points="${pts.map((pt) => `${pt.x},${pt.y}`).join(' ')}"/>`;
  }
  pts.forEach((pt) => {
    markup += `<circle cx="${pt.x}" cy="${pt.y}" r="4.5" fill="#ffffff"/>`;
    markup += `<text x="${pt.x}" y="${pt.y - 10}" text-anchor="middle" fill="#ffffff" font-size="10.5" font-family="Inter,sans-serif">${escapeHtml(pt.scaleId)}:${pt.score}</text>`;
  });
  svg.innerHTML = markup;

  logs.slice().reverse().forEach((l) => {
    const r = document.createElement('div');
    r.className = 'list-row';
    r.innerHTML = `<span><strong>${escapeHtml(l.scaleId)}</strong> · ${l.score} pts (${escapeHtml(l.label)})</span><span style="color:var(--text-3);font-size:11px;">${l.date}</span>`;
    rows.appendChild(r);
  });
}

// ============================================================
// PERSONAL AI TOOLS
// ============================================================
const AI_TOOLS = {
  whatsapp: { title: 'Análisis de Conversaciones', desc: 'Pega un fragmento de chat para detectar estilo de apego, carga emocional y 3 respuestas asertivas.', endpoint: '/api/ai/analyze-chat' },
  roleplay: { title: 'Roleplay Terapéutico', desc: 'Describe la conversación difícil y escribe tu mensaje para recibir feedback táctico.', endpoint: '/api/ai/roleplay-feedback' },
  cbt: { title: 'Entrenamiento Cognitivo TCC (4 Pasos)', desc: 'Escribe el pensamiento automático que te preocupa para reestructurarlo paso a paso.', endpoint: '/api/ai/chat' },
  semantic: { title: 'Búsqueda Semántica Longitudinal', desc: 'Escribe una pregunta sobre tus patrones (ej. "¿Cuándo me siento más ansioso?") para cruzar tu historial.', endpoint: '/api/ai/semantic-search' },
  prep: { title: 'Preparar Conversación Difícil (Tarjeta de Bolsillo)', desc: 'Describe con quién vas a hablar y el tema delicado; Nexus te entrega 3 frases claras, tus límites y qué evitar decir.', endpoint: '/api/ai/chat' },
};

// ============================================================
// PAYMENTS & PROMO COUPONS
// ============================================================
async function loadPaymentHistory() {
  const box = $('paymentHistoryList');
  if (!state.email) {
    box.textContent = 'Inicia sesión para consultar tu historial.';
    return;
  }
  try {
    const res = await fetch(`${API_BASE}/api/payments/history/${encodeURIComponent(state.email)}`, { headers: authHeaders() });
    const data = await res.json();
    const list = data.history || data.payments || [];
    if (!list.length) {
      box.textContent = 'Aún no hay pagos registrados.';
      return;
    }
    box.innerHTML = '';
    list.slice(0, 8).forEach((p) => {
      const row = document.createElement('div');
      row.className = 'list-row';
      row.innerHTML = `<span><strong>${escapeHtml(p.paymentMethod || p.method || 'Pago')}</strong> · ${p.amount || ''} ${p.currency || ''}</span><span>${escapeHtml(p.status || 'PENDING')}</span>`;
      box.appendChild(row);
    });
  } catch {
    box.textContent = 'No se pudo cargar el historial.';
  }
}

// ============================================================
// LIVE VOICE + VOLUMETRIC SILK RIBBON WAVES (GEMINI LIVE GRADE)
// ============================================================
function startSilkWaveAnimation() {
  const canvas = $('silkWaveCanvas');
  const ctx = canvas.getContext('2d');
  const particles = Array.from({ length: 48 }, () => ({
    x: Math.random(),
    y: 0.2 + Math.random() * 0.72,
    r: 0.6 + Math.random() * 1.6,
    vy: 0.0005 + Math.random() * 0.0014,
    vx: (Math.random() - 0.5) * 0.0003,
    a: 0.14 + Math.random() * 0.42,
  }));
  let phase = 0;
  let smoothEnergy = 0.18;

  function drawRibbon(w, h, midY, amp, freq, speed, thickness, fillAlpha, strokeAlpha) {
    const ptsTop = [];
    const ptsBot = [];
    for (let x = 0; x <= w; x += 6) {
      const nx = x / w;
      const env = Math.pow(Math.sin(nx * Math.PI), 0.75);
      const yCenter =
        midY +
        Math.sin(nx * Math.PI * 2 * freq + phase * speed) * amp * env +
        Math.cos(nx * Math.PI * 3.2 - phase * speed * 0.65) * (amp * 0.34) * env;
      const spread = thickness * (0.45 + 0.55 * Math.abs(Math.sin(nx * Math.PI * 2.4 + phase * 0.5))) * env;
      ptsTop.push([x, yCenter - spread]);
      ptsBot.push([x, yCenter + spread]);
    }

    // Translucent volumetric silk fill
    ctx.beginPath();
    ptsTop.forEach(([x, y], i) => (i === 0 ? ctx.moveTo(x, y) : ctx.lineTo(x, y)));
    for (let i = ptsBot.length - 1; i >= 0; i--) ctx.lineTo(ptsBot[i][0], ptsBot[i][1]);
    ctx.closePath();

    const grad = ctx.createLinearGradient(0, midY - amp - thickness, 0, midY + amp + thickness);
    grad.addColorStop(0, `rgba(255,255,255,${fillAlpha * 1.3})`);
    grad.addColorStop(0.5, `rgba(255,255,255,${fillAlpha * 0.55})`);
    grad.addColorStop(1, `rgba(255,255,255,${fillAlpha * 0.12})`);
    ctx.fillStyle = grad;
    ctx.fill();

    // Glowing silk crest edge
    ctx.save();
    ctx.beginPath();
    ptsTop.forEach(([x, y], i) => (i === 0 ? ctx.moveTo(x, y) : ctx.lineTo(x, y)));
    ctx.strokeStyle = `rgba(255,255,255,${strokeAlpha})`;
    ctx.lineWidth = 1.8;
    ctx.shadowBlur = 16;
    ctx.shadowColor = `rgba(255,255,255,${strokeAlpha * 0.85})`;
    ctx.stroke();
    ctx.restore();
  }

  function draw() {
    if (!state.liveOpen) return;
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    const w = canvas.clientWidth || window.innerWidth;
    const h = canvas.clientHeight || 400;
    if (canvas.width !== w * dpr || canvas.height !== h * dpr) {
      canvas.width = w * dpr;
      canvas.height = h * dpr;
    }
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    ctx.clearRect(0, 0, w, h);

    const idleBreath = 0.16 + Math.sin(phase * 0.7) * 0.04;
    const targetE = Math.max(idleBreath, state.liveEnergy);
    smoothEnergy += (targetE - smoothEnergy) * 0.12;
    phase += 0.022 + smoothEnergy * 0.045;

    const midY = h * 0.56;
    const ampBase = 24 + smoothEnergy * 78;

    // Atmospheric upward mist glow
    const mist = ctx.createRadialGradient(w * 0.5, midY + 12, 18, w * 0.5, midY, w * 0.52);
    mist.addColorStop(0, `rgba(255,255,255,${0.14 + smoothEnergy * 0.14})`);
    mist.addColorStop(0.55, `rgba(255,255,255,${0.04 + smoothEnergy * 0.04})`);
    mist.addColorStop(1, 'rgba(255,255,255,0)');
    ctx.fillStyle = mist;
    ctx.fillRect(0, 0, w, h);

    // Floating light dust particles
    for (const p of particles) {
      p.y -= p.vy * (1 + smoothEnergy * 2.2);
      p.x += p.vx;
      if (p.y < 0.06) { p.y = 0.82; p.x = Math.random(); }
      ctx.beginPath();
      ctx.fillStyle = `rgba(255,255,255,${p.a * (0.65 + smoothEnergy * 0.5)})`;
      ctx.arc(p.x * w, p.y * h, p.r, 0, Math.PI * 2);
      ctx.fill();
    }

    // Layered luminous silk ribbons (additive blend)
    ctx.save();
    ctx.globalCompositeOperation = 'lighter';
    drawRibbon(w, h, midY, ampBase * 1.0, 1.45, 1.0, 26 + smoothEnergy * 20, 0.2, 0.92);
    drawRibbon(w, h, midY + 4, ampBase * 0.84, 1.95, -0.82, 22 + smoothEnergy * 16, 0.14, 0.62);
    drawRibbon(w, h, midY - 6, ampBase * 0.65, 1.15, 0.64, 18 + smoothEnergy * 14, 0.1, 0.38);
    ctx.restore();

    state.liveAnimId = requestAnimationFrame(draw);
  }
  state.liveAnimId = requestAnimationFrame(draw);
}

let liveProcessor = null;
let livePcmChunks = [];
let liveSampleRate = 16000;
let liveIsSendingAudio = false;
let liveVoiceDetected = false;
let liveSilenceStart = 0;
let liveHistory = [];
let selectedMicDeviceId = '';

function encodePcmToWavBase64(chunks, inputSampleRate) {
  let totalLen = 0;
  for (const c of chunks) totalLen += c.length;
  if (totalLen === 0) return '';

  // Downsample to 16kHz mono PCM16 for fast upload & crystal-clear Gemini speech recognition
  const targetRate = 16000;
  const ratio = inputSampleRate / targetRate;
  const outLen = Math.max(1, Math.floor(totalLen / ratio));
  const merged = new Float32Array(totalLen);
  let offset = 0;
  for (const c of chunks) { merged.set(c, offset); offset += c.length; }

  const buf = new ArrayBuffer(44 + outLen * 2);
  const view = new DataView(buf);
  const writeStr = (off, str) => { for (let i = 0; i < str.length; i++) view.setUint8(off + i, str.charCodeAt(i)); };
  writeStr(0, 'RIFF');
  view.setUint32(4, 36 + outLen * 2, true);
  writeStr(8, 'WAVE');
  writeStr(12, 'fmt ');
  view.setUint32(16, 16, true);
  view.setUint16(20, 1, true);
  view.setUint16(22, 1, true);
  view.setUint32(24, targetRate, true);
  view.setUint32(28, targetRate * 2, true);
  view.setUint16(32, 2, true);
  view.setUint16(34, 16, true);
  writeStr(36, 'data');
  view.setUint32(40, outLen * 2, true);

  let pos = 44;
  for (let i = 0; i < outLen; i++) {
    const s = Math.max(-1, Math.min(1, merged[Math.floor(i * ratio)] || 0));
    view.setInt16(pos, s < 0 ? s * 0x8000 : s * 0x7fff, true);
    pos += 2;
  }

  const bytes = new Uint8Array(buf);
  let bin = '';
  for (let i = 0; i < bytes.length; i += 8192) {
    bin += String.fromCharCode(...bytes.subarray(i, i + 8192));
  }
  return btoa(bin);
}

async function flushLiveVoiceTurn(force = false) {
  if (!state.liveOpen || liveIsSendingAudio) return;
  if (!force && !liveVoiceDetected) return;
  const captured = livePcmChunks;
  livePcmChunks = [];
  liveVoiceDetected = false;
  liveSilenceStart = 0;

  let totalSamples = 0;
  for (const c of captured) totalSamples += c.length;
  // Require at least ~0.25s of audio
  if (totalSamples < liveSampleRate * 0.25) return;

  liveIsSendingAudio = true;
  $('liveStatusText').textContent = 'Pensando…';
  state.liveEnergy = 0.28;

  try {
    const wavBase64 = encodePcmToWavBase64(captured, liveSampleRate);
    const medPrefix = state.liveMediation ? `[MODO MEDIACIÓN 2 VOCES · Hablante: ${state.liveSpeaker}] ` : '';
    const turnMessages = [
      ...liveHistory.slice(-10),
      { role: 'user', content: `${medPrefix}Escucha el audio adjunto y responde de forma directa, natural y empática a lo que dijo la persona.` },
    ];
    const res = await fetch(`${API_BASE}/api/ai/chat`, {
      method: 'POST',
      headers: authHeaders(),
      body: JSON.stringify({
        userId: userIdKey(),
        isPremium: state.isPremium,
        systemPrompt: `Eres ${state.assistantName || 'Nexus'}, asistente de voz en tiempo real.${state.userName ? ` Hablas con ${state.userName}.` : ''} NUNCA menciones nombres internos del sistema como "NEXUS CLINICAL CORE" ni tecnicismos robóticos. Escucha el audio real, valida brevemente la emoción y responde en 1 a 3 frases humanas, cálidas y directas.`,
        messages: turnMessages,
        attachments: [{ name: 'live_voice.wav', mimeType: 'audio/wav', data: wavBase64 }],
        clientContext: buildClientContext(),
        language: state.language || 'es',
      }),
    });
    const data = await res.json();
    const reply = data.reply || 'Te escucho con atención, cuéntame un poco más.';
    liveHistory.push({ role: 'user', content: '[Audio del usuario]' }, { role: 'assistant', content: reply });
    const activeSess = getActiveSession();
    if (activeSess) {
      activeSess.messages.push({ id: `m_${Date.now()}_u`, role: 'user', text: '[Nota de voz en vivo]' });
      activeSess.messages.push({ id: `m_${Date.now()}_a`, role: 'assistant', text: reply });
      activeSess.updatedAt = Date.now();
      persistState();
      renderMessages();
    }
    $('liveTranscriptPreview').textContent = reply;
    await playStudioVoice(reply, null);
  } catch (err) {
    $('liveStatusText').textContent = 'Escuchando';
    showToast('Error al procesar la voz; intenta hablar de nuevo');
  } finally {
    liveIsSendingAudio = false;
    livePcmChunks = [];
    liveVoiceDetected = false;
    liveSilenceStart = 0;
  }
}

async function populateMicDevices() {
  const sel = $('liveMicSelect');
  if (!sel || !navigator.mediaDevices?.enumerateDevices) return;
  try {
    const devs = await navigator.mediaDevices.enumerateDevices();
    const mics = devs.filter((d) => d.kind === 'audioinput');
    sel.innerHTML = '';
    mics.forEach((m, idx) => {
      const opt = document.createElement('option');
      opt.value = m.deviceId;
      opt.textContent = m.label || `Micrófono ${idx + 1}`;
      if (m.deviceId === selectedMicDeviceId) opt.selected = true;
      sel.appendChild(opt);
    });
  } catch {}
}

async function startLiveMicStream(deviceId = '') {
  if (liveProcessor) { try { liveProcessor.disconnect(); } catch {} liveProcessor = null; }
  if (state.liveMicStream) { state.liveMicStream.getTracks().forEach((t) => t.stop()); state.liveMicStream = null; }
  if (state.liveAudioCtx) { try { await state.liveAudioCtx.close(); } catch {} state.liveAudioCtx = null; }

  let stream = null;
  const attempts = deviceId
    ? [{ audio: { deviceId: { exact: deviceId } } }, { audio: true }]
    : [{ audio: true }, { audio: { echoCancellation: false, noiseSuppression: false, autoGainControl: false } }];

  let lastErr = null;
  for (const constraints of attempts) {
    try {
      stream = await navigator.mediaDevices.getUserMedia(constraints);
      if (stream) break;
    } catch (e) {
      lastErr = e;
    }
  }
  if (!stream) throw lastErr || new Error('NotFoundError');

  state.liveMicStream = stream;
  $('liveMicMeterWrap')?.classList.remove('hidden');
  await populateMicDevices();

  $('liveTranscriptPreview').textContent = '';

  const ctx = new AudioContext();
  await ctx.resume().catch(() => {});
  state.liveAudioCtx = ctx;
  liveSampleRate = ctx.sampleRate || 48000;

  const src = ctx.createMediaStreamSource(stream);
  const proc = ctx.createScriptProcessor(4096, 1, 1);
  liveProcessor = proc;

  proc.onaudioprocess = (ev) => {
    if (!state.liveOpen || state.liveMuted || state.currentAudio || liveIsSendingAudio) return;
    const input = ev.inputBuffer.getChannelData(0);
    let sumSq = 0;
    for (let i = 0; i < input.length; i++) sumSq += input[i] * input[i];
    const rms = Math.sqrt(sumSq / input.length);

    state.liveEnergy = Math.max(0.12, Math.min(1, rms * 10));
    if ($('liveMicMeterFill')) {
      $('liveMicMeterFill').style.width = `${Math.min(100, Math.max(4, Math.round(rms * 420)))}%`;
    }

    // Ultra-sensitive threshold for Windows laptop mics (0.006 RMS)
    if (rms > 0.006) {
      liveVoiceDetected = true;
      liveSilenceStart = 0;
      $('liveStatusText').textContent = 'Te escucho…';
      livePcmChunks.push(new Float32Array(input));
      // Keep max ~15 seconds per turn
      if (livePcmChunks.length > Math.ceil((liveSampleRate * 15) / 4096)) {
        flushLiveVoiceTurn(true);
      }
    } else if (liveVoiceDetected) {
      livePcmChunks.push(new Float32Array(input));
      if (!liveSilenceStart) liveSilenceStart = Date.now();
      if (Date.now() - liveSilenceStart > 1150) {
        flushLiveVoiceTurn(false);
      }
    }
  };

  const silentOut = ctx.createGain();
  silentOut.gain.value = 0;
  src.connect(proc);
  proc.connect(silentOut);
  silentOut.connect(ctx.destination);
}

async function openLiveVoice() {
  state.liveOpen = true;
  state.liveMuted = false;
  liveIsSendingAudio = false;
  livePcmChunks = [];
  liveVoiceDetected = false;
  liveSilenceStart = 0;
  // Continuidad real: carga los últimos 8 turnos del chat de texto activo para retomar donde quedaron
  const activeSess = getActiveSession();
  liveHistory = activeSess
    ? activeSess.messages.slice(-8).map((m) => ({ role: m.role === 'user' ? 'user' : 'assistant', content: String(m.text || '').slice(0, 600) }))
    : [];
  $('liveOverlay').classList.remove('hidden');
  $('liveAssistantLabel').textContent = state.assistantName.toUpperCase();
  $('liveVoiceQuick').value = state.voiceName;
  $('liveStatusText').textContent = 'Escuchando';
  startSilkWaveAnimation();

  try {
    await startLiveMicStream(selectedMicDeviceId);
  } catch {
    $('liveMicMeterWrap')?.classList.add('hidden');
    $('liveTextFallback').classList.remove('hidden');
    $('liveStatusText').textContent = 'Listo para conversar';
    $('liveTranscriptPreview').textContent = '';
  }
}

async function handleLiveTurn(userSpeech) {
  $('liveStatusText').textContent = 'Pensando…';
  state.liveEnergy = 0.28;
  const medPrefix = state.liveMediation ? `[MODO MEDIACIÓN 2 VOCES · Hablante: ${state.liveSpeaker}] ` : '';
  try {
    const res = await fetch(`${API_BASE}/api/ai/chat`, {
      method: 'POST',
      headers: authHeaders(),
      body: JSON.stringify({
        userId: userIdKey(),
        isPremium: state.isPremium,
        systemPrompt: `Eres ${state.assistantName || 'NEXUS'}, asistente de voz en tiempo real de Nexus Studios. Responde en 1 a 3 frases cálidas y naturales.`,
        messages: [{ role: 'user', content: medPrefix + userSpeech }],
        clientContext: buildClientContext(),
        language: state.language || 'es',
      }),
    });
    const data = await res.json();
    const reply = data.reply || 'Te escucho con atención.';
    $('liveTranscriptPreview').textContent = reply;
    await playStudioVoice(reply, null);
  } catch {
    $('liveStatusText').textContent = 'Escuchando';
  }
}

function closeLiveVoice() {
  state.liveOpen = false;
  $('liveOverlay').classList.add('hidden');
  if (liveProcessor) { try { liveProcessor.disconnect(); } catch {} liveProcessor = null; }
  livePcmChunks = [];
  if (state.liveAnimId) cancelAnimationFrame(state.liveAnimId);
  if (state.liveRecognition) { try { state.liveRecognition.stop(); } catch {} state.liveRecognition = null; }
  if (state.liveMicStream) { state.liveMicStream.getTracks().forEach((t) => t.stop()); state.liveMicStream = null; }
  if (state.liveCamStream) { state.liveCamStream.getTracks().forEach((t) => t.stop()); state.liveCamStream = null; $('liveCamPreview').classList.add('hidden'); }
  if (state.liveAudioCtx) { state.liveAudioCtx.close().catch(() => {}); state.liveAudioCtx = null; }
  stopAudioPlayback();
}

// ============================================================
// PANIC MODAL
// ============================================================
function openPanicModal() {
  $('panicModal').classList.remove('hidden');
  const circle = $('panicCircle');
  const phaseEl = $('panicPhaseText');
  const steps = [
    { label: 'Inhala despacio…', scale: 1.38, ms: 4000 },
    { label: 'Sostén con calma…', scale: 1.38, ms: 2000 },
    { label: 'Exhala suavemente…', scale: 0.88, ms: 6000 },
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

// ============================================================
// ACCOUNT UI & BOOTSTRAP
// ============================================================
function updateAccountUI() {
  if (state.email) {
    $('userNameLabel').textContent = state.userName || state.email.split('@')[0];
    $('userSubLabel').textContent = state.email;
    $('btnAuthLogout').classList.remove('hidden');
    $('btnRequestOtp').classList.remove('hidden');
  } else {
    $('userNameLabel').textContent = state.userName || 'Modo Invitado';
    $('userSubLabel').textContent = 'Conectar cuenta Nexus';
    $('btnAuthLogout').classList.add('hidden');
    $('btnRequestOtp').classList.add('hidden');
  }
  $('headerAssistantName').textContent = (state.assistantName || 'NEXUS').toUpperCase();
  $('settingAssistantName').value = state.assistantName;
  $('settingUserName').value = state.userName;
  $('settingVoice').value = state.voiceName;
  $('settingLang').value = state.language;
  applyLanguageUI();
  updatePlanUI();
}

function bindEvents() {
  $('btnMin').onclick = () => window.nexusDesktop?.minimize();
  $('btnMax').onclick = () => window.nexusDesktop?.maximize();
  $('btnClose').onclick = () => window.nexusDesktop?.close();
  $('btnToggleSidebar').onclick = () => $('sidebar').classList.toggle('collapsed');
  $('btnNewChat').onclick = () => createNewSession();
  $('btnHeaderNewChat').onclick = () => createNewSession();

  // Keyboard shortcuts (Ctrl+N, Ctrl+K, Ctrl+Space, Ctrl+Shift+H, Ctrl+Shift+F, Esc)
  window.addEventListener('keydown', (e) => {
    if ((e.ctrlKey || e.metaKey) && e.code === 'Space') {
      e.preventDefault();
      openCommandPalette();
    } else if ((e.ctrlKey || e.metaKey) && e.shiftKey && e.key.toLowerCase() === 'h') {
      e.preventDefault();
      $('privacyCurtain').classList.toggle('hidden');
    } else if ((e.ctrlKey || e.metaKey) && e.shiftKey && e.key.toLowerCase() === 'f') {
      e.preventDefault();
      document.body.classList.toggle('zen-mode');
      $('btnZenToggle')?.classList.toggle('active', document.body.classList.contains('zen-mode'));
    } else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'n') {
      e.preventDefault();
      createNewSession();
    } else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
      e.preventDefault();
      $('chatSearchInput').focus();
    } else if (e.key === 'Escape') {
      if (state.liveOpen) closeLiveVoice();
      $('authModal').classList.add('hidden');
      $('panicModal').classList.add('hidden');
      $('imgLightbox').classList.add('hidden');
      $('cmdModal').classList.add('hidden');
      $('renameModal').classList.add('hidden');
      $('confirmModal').classList.add('hidden');
      $('checkoutModal')?.classList.add('hidden');
    }
  });

  // Focused Checkout Modal triggers
  const openCheckoutTab = (tabName) => {
    $('checkoutModal')?.classList.remove('hidden');
    const targetBtn = document.querySelector(`#paySegTabs [data-paytab="${tabName}"]`);
    if (targetBtn) targetBtn.click();
  };
  if ($('btnOpenCheckoutModal')) $('btnOpenCheckoutModal').onclick = () => openCheckoutTab('binance');
  if ($('btnOpenCouponModal')) $('btnOpenCouponModal').onclick = () => openCheckoutTab('coupon');
  if ($('btnCloseCheckout')) $('btnCloseCheckout').onclick = () => $('checkoutModal').classList.add('hidden');
  if ($('checkoutModal')) $('checkoutModal').onclick = (e) => { if (e.target === $('checkoutModal')) $('checkoutModal').classList.add('hidden'); };

  // Zen Mode + Clinical Canvas Panel + Mode Pills + Custom Modals + Welcome Splash
  if ($('btnZenToggle')) {
    $('btnZenToggle').onclick = () => {
      document.body.classList.toggle('zen-mode');
      $('btnZenToggle').classList.toggle('active', document.body.classList.contains('zen-mode'));
    };
  }
  if ($('btnCanvasToggle')) {
    $('btnCanvasToggle').onclick = () => {
      const open = $('chatCanvasPanel').classList.toggle('hidden');
      $('btnCanvasToggle').classList.toggle('active', !open);
    };
  }
  if ($('btnCloseCanvas')) {
    $('btnCloseCanvas').onclick = () => {
      $('chatCanvasPanel').classList.add('hidden');
      $('btnCanvasToggle')?.classList.remove('active');
    };
  }
  if ($('canvasNotesArea')) {
    $('canvasNotesArea').value = localStorage.getItem('nexus_canvas_notes') || '';
    $('canvasNotesArea').oninput = (e) => localStorage.setItem('nexus_canvas_notes', e.target.value);
  }
  if ($('btnCanvasCopy')) {
    $('btnCanvasCopy').onclick = async () => {
      await navigator.clipboard.writeText($('canvasNotesArea').value || '');
      showToast('Notas del Canvas copiadas');
    };
  }
  if ($('btnCanvasPdf')) {
    $('btnCanvasPdf').onclick = () => exportClinicalPdf('Notas del Caso — Canvas Clínico', $('canvasNotesArea').value || 'Sin notas.', 'Nexus-Canvas-Notas.pdf');
  }
  if ($('btnCanvasSendToChat')) {
    $('btnCanvasSendToChat').onclick = () => {
      const txt = ($('canvasNotesArea').value || '').trim();
      if (!txt) { showToast('Escribe notas en el Canvas primero'); return; }
      sendChatMessage(`Analiza y estructura clínicamente estas notas del caso:\n\n${txt}`);
    };
  }

  document.querySelectorAll('#chatModePills .mode-pill').forEach((p) => {
    p.onclick = () => {
      document.querySelectorAll('#chatModePills .mode-pill').forEach((x) => x.classList.remove('active'));
      p.classList.add('active');
      const m = p.dataset.mode;
      state.reasoningMode = m === 'deep' ? 'deep' : 'auto';
      state.socraticMirror = m === 'socratic';
      showToast(`Modo activo: ${p.textContent}`);
    };
  });

  // Rename & Confirm Modals
  const closeRename = () => $('renameModal').classList.add('hidden');
  if ($('btnCloseRename')) $('btnCloseRename').onclick = closeRename;
  if ($('btnCancelRename')) $('btnCancelRename').onclick = closeRename;
  if ($('btnConfirmRename')) {
    $('btnConfirmRename').onclick = () => {
      const val = $('renameInput').value.trim();
      const s = state.sessions.find((x) => x.id === state.renamingSessionId);
      if (s && val) {
        s.title = val.slice(0, 50);
        persistState();
        renderChatList($('chatSearchInput').value);
        showToast('Conversación renombrada');
      }
      closeRename();
    };
  }
  const closeConfirm = () => { $('confirmModal').classList.add('hidden'); pendingConfirmAction = null; };
  if ($('btnCloseConfirm')) $('btnCloseConfirm').onclick = closeConfirm;
  if ($('btnCancelConfirm')) $('btnCancelConfirm').onclick = closeConfirm;
  if ($('btnOkConfirm')) $('btnOkConfirm').onclick = () => { const fn = pendingConfirmAction; closeConfirm(); if (fn) fn(); };

  // First-launch Welcome Splash
  if (!localStorage.getItem('nexus_welcomed') && !state.email) {
    $('welcomeOverlay')?.classList.remove('hidden');
  }
  if ($('btnWelcomeGuest')) {
    $('btnWelcomeGuest').onclick = () => {
      localStorage.setItem('nexus_welcomed', '1');
      $('welcomeOverlay').classList.add('hidden');
    };
  }
  if ($('btnWelcomeAuth')) {
    $('btnWelcomeAuth').onclick = () => {
      localStorage.setItem('nexus_welcomed', '1');
      $('welcomeOverlay').classList.add('hidden');
      $('authModal').classList.remove('hidden');
    };
  }

  // Privacy Curtain + Command Palette controls (keyboard shortcuts Ctrl+Space & Ctrl+Shift+H)
  if ($('btnUnlockPrivacy')) $('btnUnlockPrivacy').onclick = () => $('privacyCurtain').classList.add('hidden');
  if ($('cmdModal')) $('cmdModal').onclick = (e) => { if (e.target === $('cmdModal')) $('cmdModal').classList.add('hidden'); };

  function buildCommands() {
    const cmds = [
      { title: 'Nueva conversación', tag: 'Ctrl+N', run: () => createNewSession() },
      { title: 'Iniciar Voz en Tiempo Real', tag: 'Live', run: () => openLiveVoice() },
      { title: 'Abrir Protocolo de Calma 4-2-6', tag: 'Bienestar', run: () => openPanicModal() },
      { title: 'Ir a Espacio Profesional', tag: 'Vista', run: () => switchView('pro') },
      { title: 'Ir a Planes y Pagos (QR Binance / Pago Móvil)', tag: 'Planes', run: () => switchView('plans') },
      { title: 'Ir a Ajustes', tag: 'Sistema', run: () => switchView('settings') },
      { title: 'Activar Pantalla Discreta (Privacidad)', tag: 'Ctrl+Shift+H', run: () => $('privacyCurtain').classList.remove('hidden') },
    ];
    (window.NEXUS_SCALES || []).forEach((sc) => {
      cmds.push({
        title: `Escala ${sc.name}`,
        tag: 'Psicometría',
        run: () => {
          switchView('pro');
          document.querySelector('#proTabs [data-sub="p-scales"]')?.click();
          renderActiveScale(sc.id);
        },
      });
    });
    state.patients.forEach((p, idx) => {
      cmds.push({
        title: `Expediente: ${p.name} (${p.motif})`,
        tag: 'Paciente',
        run: () => {
          switchView('pro');
          document.querySelector('#proTabs [data-sub="p-patients"]')?.click();
          showPatientEvolution(idx);
        },
      });
    });
    return cmds;
  }

  function openCommandPalette() {
    $('cmdModal').classList.remove('hidden');
    $('cmdInput').value = '';
    renderCommandList('');
    setTimeout(() => $('cmdInput').focus(), 20);
  }

  function renderCommandList(filter) {
    const q = filter.trim().toLowerCase();
    const list = $('cmdList');
    list.innerHTML = '';
    const matches = buildCommands().filter((c) => !q || c.title.toLowerCase().includes(q) || c.tag.toLowerCase().includes(q));
    matches.slice(0, 14).forEach((c, idx) => {
      const b = document.createElement('button');
      b.className = `cmd-item ${idx === 0 ? 'active' : ''}`;
      b.innerHTML = `<span>${escapeHtml(c.title)}</span><span class="cmd-tag">${escapeHtml(c.tag)}</span>`;
      b.onclick = () => { $('cmdModal').classList.add('hidden'); c.run(); };
      list.appendChild(b);
    });
  }

  if ($('cmdInput')) {
    $('cmdInput').oninput = (e) => renderCommandList(e.target.value);
    $('cmdInput').onkeydown = (e) => {
      if (e.key === 'Enter') {
        const first = $('cmdList').querySelector('.cmd-item');
        if (first) first.click();
      }
    };
  }

  // Save scale score into patient longitudinal history
  if ($('btnSaveScaleToPatient')) {
    $('btnSaveScaleToPatient').onclick = () => {
      const idx = $('scalePatientTarget').value;
      if (idx === '') { showToast('Selecciona primero un expediente'); return; }
      const p = state.patients[Number(idx)];
      const sc = (window.NEXUS_SCALES || []).find((s) => s.id === activeScaleId);
      if (!p || !sc) return;
      const score = (state.scaleAnswers[sc.id] || []).reduce((a, b) => a + b, 0);
      if (!Array.isArray(p.scales)) p.scales = [];
      p.scales.push({ scaleId: sc.id, score, max: sc.questions.length * sc.maxPerItem, label: sc.interpret(score), date: new Date().toLocaleDateString() });
      persistState();
      showToast(`${sc.id} guardado en ${p.name}`);
    };
  }

  // Offline / Online Banner
  const updateOfflineUI = () => $('offlineBanner')?.classList.toggle('hidden', navigator.onLine);
  window.addEventListener('online', () => { updateOfflineUI(); syncSubscriptionAndQuota(); });
  window.addEventListener('offline', updateOfflineUI);
  if ($('btnRetryConnection')) $('btnRetryConnection').onclick = () => { updateOfflineUI(); syncSubscriptionAndQuota(); };
  updateOfflineUI();

  // Live Ambient Consultation Dictation -> SOAP (MediaRecorder works 100% inside .exe)
  let soapRecorder = null;
  let soapStream = null;
  let soapChunks = [];
  if ($('btnDictateSoap')) {
    $('btnDictateSoap').onclick = async () => {
      if (soapRecorder && soapRecorder.state === 'recording') {
        soapRecorder.stop();
        return;
      }
      try {
        soapStream = await navigator.mediaDevices.getUserMedia({ audio: true });
        soapChunks = [];
        const mime = MediaRecorder.isTypeSupported('audio/webm;codecs=opus') ? 'audio/webm;codecs=opus' : 'audio/webm';
        soapRecorder = new MediaRecorder(soapStream, { mimeType: mime });
        soapRecorder.ondataavailable = (ev) => { if (ev.data && ev.data.size > 0) soapChunks.push(ev.data); };
        soapRecorder.onstop = async () => {
          $('soapRecStatus').classList.add('hidden');
          $('btnDictateSoap').textContent = 'Transcribiendo…';
          if (soapStream) { soapStream.getTracks().forEach((t) => t.stop()); soapStream = null; }
          try {
            const blob = new Blob(soapChunks, { type: mime });
            const base64 = await blobToBase64(blob);
            const res = await fetch(`${API_BASE}/api/ai/chat`, {
              method: 'POST', headers: authHeaders(),
              body: JSON.stringify({
                userId: userIdKey(), isPremium: state.isPremium,
                systemPrompt: 'Transcribe literalmente y de forma clínica limpia el siguiente audio de consulta psicológica. Devuelve solo la transcripción.',
                messages: [{ role: 'user', content: 'Transcribe este audio de consulta.' }],
                attachments: [{ name: 'consulta.webm', mimeType: mime.split(';')[0] || 'audio/webm', data: base64 }],
                language: state.language || 'es',
              }),
            });
            const data = await res.json();
            if (data.reply) $('soapTranscript').value = ($('soapTranscript').value ? $('soapTranscript').value + '\n' : '') + data.reply;
          } catch {}
          $('btnDictateSoap').textContent = 'Dictar consulta en vivo';
          soapRecorder = null;
        };
        soapRecorder.start(250);
        $('soapRecStatus').classList.remove('hidden');
        $('btnDictateSoap').textContent = 'Detener y transcribir';
      } catch {
        alert('No se pudo acceder al micrófono del equipo.');
      }
    };
  }

  // Official Clean PDF Exports
  if ($('btnPrintHw')) $('btnPrintHw').onclick = () => exportClinicalPdf('Tarea Terapéutica', $('hwPreviewText').value, 'Nexus-Tarea-Terapeutica.pdf');
  if ($('btnPrintConsent')) $('btnPrintConsent').onclick = () => exportClinicalPdf('Consentimiento Informado', $('consentText').value, 'Nexus-Consentimiento.pdf');
  if ($('btnPrintStanley')) $('btnPrintStanley').onclick = () => exportClinicalPdf('Plan de Seguridad Stanley-Brown', $('stanleyText').value, 'Nexus-Plan-Seguridad.pdf');
  $('btnPrintSoap').onclick = () => exportClinicalPdf('Nota Clínica SOAP', $('soapOutput').innerText || $('soapTranscript').value, 'Nexus-Nota-SOAP.pdf');
  $('btnExportProPdf').onclick = () => exportClinicalPdf('Informe Clínico Nexus', $('soapOutput').innerText || $('hwPreviewText')?.value || 'Resumen clínico', 'Nexus-Informe-Clinico.pdf');
  $('btnPrintTool').onclick = () => exportClinicalPdf($('aiToolTitle').textContent || 'Análisis Nexus', $('aiToolOutput').innerText || '', 'Nexus-Analisis.pdf');

  // Therapeutic Homework PDF Templates
  const HW_TEMPLATES = {
    cbt: `NEXUS STUDIOS — TAREA TERAPÉUTICA: REGISTRO DE PENSAMIENTOS (TCC)\n\nPaciente: ________________________   Fecha: ______________\n\n1. Situación detonante (¿qué ocurrió?):\n\n2. Emoción y nivel de intensidad (0–10):\n\n3. Pensamiento automático principal:\n\n4. Evidencia a favor vs. evidencia en contra:\n\n5. Pensamiento alternativo más equilibrado:\n\n6. Emoción después del ejercicio (0–10):`,
    sleep: `NEXUS STUDIOS — GUÍA PRÁCTICA: HIGIENE DEL SUEÑO\n\n1. Mantén una hora fija para despertar todos los días (incluso fines de semana).\n2. Desconecta pantallas 45 minutos antes de dormir.\n3. Evita cafeína después de las 14:00 h.\n4. Si tras 20 min no concilias el sueño, levántate y realiza una actividad tranquila con luz tenue.\n5. Practica 4 ciclos de respiración 4-2-6 antes de acostarte.`,
    dearman: `NEXUS STUDIOS — LÍMITES ASERTIVOS (DEAR MAN · DBT)\n\nD (Describir): Describe los hechos sin juzgar.\nE (Expresar): Comunica cómo te sientes usando "yo siento…".\nA (Asertividad): Pide con claridad lo que necesitas o di "no" directamente.\nR (Reforzar): Explica el beneficio positivo para ambos.\nM (Mantener el foco): No te desvíes ante discusiones secundarias.\nA (Aparentar seguridad): Tono calmado y postura firme.\nN (Negociar): Ofrece una alternativa viable si corresponde.`,
    activation: `NEXUS STUDIOS — PLAN SEMANAL DE ACTIVACIÓN CONDUCTUAL\n\nPaciente: ________________________\n\n• Actividad de dominio (logro pequeño diario): ______________________\n• Actividad de placer o conexión social: _________________________\n• Pausa física / caminata (15 min): _______________________________\n• Registro breve de energía antes (0–10) y después (0–10):`,
  };
  if ($('hwTemplateSelect') && $('hwPreviewText')) {
    $('hwPreviewText').value = HW_TEMPLATES.cbt;
    $('hwTemplateSelect').onchange = (e) => { $('hwPreviewText').value = HW_TEMPLATES[e.target.value] || ''; };
  }

  // Main nav tabs + settings icon in footer
  document.querySelectorAll('.nav-tab, .nav-tab-settings').forEach((btn) => {
    btn.onclick = () => switchView(btn.dataset.view);
  });

  // Sub-tabs (Wellness & Pro)
  ['wellnessTabs', 'proTabs'].forEach((groupId) => {
    const group = $(groupId);
    if (!group) return;
    group.querySelectorAll('.sub-tab').forEach((btn) => {
      btn.onclick = () => {
        group.querySelectorAll('.sub-tab').forEach((b) => b.classList.remove('active'));
        btn.classList.add('active');
        const parent = group.parentElement;
        parent.querySelectorAll('.sub-panel').forEach((p) => p.classList.add('hidden'));
        $(btn.dataset.sub)?.classList.remove('hidden');
      };
    });
  });

  // Crisis banner actions
  $('btnOpenCrisisLines').onclick = () => {
    switchView('wellness');
    document.querySelector('#wellnessTabs [data-sub="w-crisis"]').click();
  };
  $('btnDismissCrisis').onclick = () => $('crisisBanner').classList.add('hidden');

  // Chat controls
  $('chatSearchInput').oninput = (e) => renderChatList(e.target.value);
  document.querySelectorAll('.quick-chip').forEach((chip) => {
    chip.onclick = () => sendChatMessage(chip.dataset.prompt);
  });
  $('chatInput').oninput = autoResizeInput;
  $('chatInput').onkeydown = (e) => {
    if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); sendChatMessage(); }
  };
  $('btnSend').onclick = () => sendChatMessage();
  $('btnStopGen').onclick = () => {
    state.streamStopFlag = true;
    state.abortController?.abort();
  };

  // Attachments (up to 15 with image thumbnails)
  $('btnAttach').onclick = () => $('fileInput').click();
  $('fileInput').onchange = (e) => {
    const files = Array.from(e.target.files || []).slice(0, 15 - state.attachments.length);
    for (const f of files) {
      const reader = new FileReader();
      reader.onload = () => {
        const dataUrl = String(reader.result || '');
        state.attachments.push({ name: f.name, mimeType: f.type || 'application/octet-stream', base64: dataUrl.split(',')[1] || '', dataUrl });
        renderAttachments();
      };
      reader.readAsDataURL(f);
    }
    e.target.value = '';
  };

  $('imgLightbox').onclick = () => $('imgLightbox').classList.add('hidden');

  // Wellness events
  $('btnPanicQuick').onclick = openPanicModal;
  $('btnClosePanic').onclick = () => { $('panicModal').classList.add('hidden'); clearTimeout(state.panicTimer); };

  document.querySelectorAll('.mood-btn').forEach((b) => {
    b.onclick = () => {
      document.querySelectorAll('.mood-btn').forEach((x) => x.classList.remove('active'));
      b.classList.add('active');
      state.selectedMood = Number(b.dataset.mood);
    };
  });
  $('btnSaveJournal').onclick = () => {
    state.journal.unshift({ mood: state.selectedMood, note: $('journalNote').value.trim(), date: new Date().toLocaleDateString() });
    $('journalNote').value = '';
    persistState();
    renderWellness();
  };
  // Apple Segmented Switcher (Apuntes clínicos | Mapa de vínculos)
  document.querySelectorAll('#appleNetworkSeg .apple-seg-btn').forEach((btn) => {
    btn.onclick = () => {
      document.querySelectorAll('#appleNetworkSeg .apple-seg-btn').forEach((b) => b.classList.remove('active'));
      btn.classList.add('active');
      const v = btn.dataset.netview;
      $('netView-notes')?.classList.toggle('hidden', v !== 'notes');
      $('netView-links')?.classList.toggle('hidden', v !== 'links');
    };
  });
  if ($('btnNewAppleNote')) {
    $('btnNewAppleNote').onclick = () => {
      state.selectedCapsuleIdx = null;
      if ($('capsuleTitle')) $('capsuleTitle').value = '';
      if ($('capsuleText')) $('capsuleText').value = '';
      if ($('capsuleDays')) $('capsuleDays').value = '0';
      renderWellness();
      $('capsuleTitle')?.focus();
    };
  }
  if ($('btnToggleAddLink')) {
    $('btnToggleAddLink').onclick = () => $('addLinkDrawer')?.classList.toggle('hidden');
  }

  $('btnAddContact').onclick = () => {
    const name = $('contactNameInput').value.trim();
    if (!name) return;
    const note = $('contactNoteInput')?.value.trim() || '';
    state.contacts.push({ name, rel: $('contactRelSelect').value, note });
    $('contactNameInput').value = '';
    if ($('contactNoteInput')) $('contactNoteInput').value = '';
    persistState();
    renderWellness();
    showToast('Vínculo registrado');
  };

  if ($('btnExportLinksPdf')) {
    $('btnExportLinksPdf').onclick = () => {
      const md = state.contacts.map((c) => `- **${c.name}** (${c.rel})${c.note ? `: ${c.note}` : ''}`).join('\n') || 'Sin vínculos registrados.';
      exportClinicalPdf('Estudio de Vínculos y Dinámica Relacional', md, 'Nexus-Estudio-Vinculos.pdf');
    };
  }
  if ($('btnExportNotesPdf')) {
    $('btnExportNotesPdf').onclick = () => {
      const md = state.capsules.map((c) => `### ${c.title || 'Apunte clínico'}\n${c.text}`).join('\n\n') || 'Sin apuntes guardados.';
      exportClinicalPdf('Apuntes Clínicos y Seguimiento', md, 'Nexus-Apuntes-Clinicos.pdf');
    };
  }
  if ($('btnStudyCapsuleAi')) {
    $('btnStudyCapsuleAi').onclick = () => {
      const title = $('capsuleTitle')?.value.trim() || 'Apunte clínico';
      const text = $('capsuleText').value.trim();
      if (!text) { showToast('Escribe un apunte primero'); return; }
      createNewSession(`Estudio: ${title.slice(0, 32)}`);
      sendChatMessage(`Analiza clínicamente este apunte de estudio (${title}):\n\n${text}`);
    };
  }

  // Apple Contact Picker Modal + Auto-Sync Windows Contacts / .vcf / .csv
  const loadSystemContactsAuto = async (silent = false) => {
    if (window.nexusDesktop?.loadSystemContacts) {
      try {
        const sys = await window.nexusDesktop.loadSystemContacts();
        if (Array.isArray(sys) && sys.length > 0) {
          const merged = [...sys, ...state.importedAgenda];
          const seen = new Set();
          state.importedAgenda = merged.filter((c) => {
            const k = `${c.name}|${c.phone}`;
            if (seen.has(k)) return false;
            seen.add(k);
            return true;
          });
          persistState();
          renderAgendaPicker($('agendaSearchInput')?.value || '');
          if (!silent) showToast(`${sys.length} contactos detectados en tu PC`);
          return;
        }
      } catch {}
    }
    if (!silent) showToast('Usa "Sincronizar agenda (.vcf / .csv)" para cargar tus contactos');
  };

  if ($('btnOpenContactPicker')) {
    $('btnOpenContactPicker').onclick = async () => {
      $('contactPickerModal')?.classList.remove('hidden');
      await loadSystemContactsAuto(true);
      renderAgendaPicker('');
      setTimeout(() => $('agendaSearchInput')?.focus(), 20);
    };
  }
  if ($('btnCloseContactPicker')) $('btnCloseContactPicker').onclick = () => $('contactPickerModal')?.classList.add('hidden');
  if ($('contactPickerModal')) $('contactPickerModal').onclick = (e) => { if (e.target === $('contactPickerModal')) $('contactPickerModal').classList.add('hidden'); };
  if ($('btnSyncWinContacts')) $('btnSyncWinContacts').onclick = () => loadSystemContactsAuto(false);

  if ($('btnImportAgenda')) {
    $('btnImportAgenda').onclick = async () => {
      if ('contacts' in navigator && navigator.contacts && typeof navigator.contacts.select === 'function') {
        try {
          const picked = await navigator.contacts.select(['name', 'tel'], { multiple: true });
          picked.forEach((p) => {
            const name = Array.isArray(p.name) ? p.name[0] : p.name;
            const phone = Array.isArray(p.tel) ? p.tel[0] : p.tel;
            if (name && phone) state.crisisContacts.unshift({ name, phone, role: 'Contacto de confianza' });
          });
          persistState(); renderWellness();
          $('contactPickerModal')?.classList.add('hidden');
          showToast('Contactos añadidos automáticamente');
          return;
        } catch {}
      }
      $('contactsFileInput')?.click();
    };
  }
  if ($('contactsFileInput')) {
    $('contactsFileInput').onchange = (e) => {
      const file = e.target.files?.[0];
      if (!file) return;
      const reader = new FileReader();
      reader.onload = () => {
        const parsed = parseContactsFile(String(reader.result || ''));
        if (parsed.length === 0) {
          showToast('No se encontraron contactos con teléfono en el archivo');
          return;
        }
        state.importedAgenda = parsed;
        persistState();
        renderAgendaPicker('');
        showToast(`${parsed.length} contactos listos para seleccionar`);
      };
      reader.readAsText(file);
      e.target.value = '';
    };
  }
  if ($('agendaSearchInput')) $('agendaSearchInput').oninput = (e) => renderAgendaPicker(e.target.value);
  $('btnSaveCapsule').onclick = () => {
    const text = $('capsuleText').value.trim();
    if (!text) { showToast('Escribe contenido en el apunte'); return; }
    const title = $('capsuleTitle')?.value.trim() || 'Apunte clínico';
    const days = Number($('capsuleDays').value || 0);
    state.capsules.unshift({ title, text, days, unlockAt: days ? Date.now() + days * 86400000 : Date.now() });
    if ($('capsuleTitle')) $('capsuleTitle').value = '';
    $('capsuleText').value = '';
    persistState();
    renderWellness();
    showToast('Apunte clínico guardado');
  };

  // Personal AI tools (Split-Pane Studio)
  state.activeAiTool = 'whatsapp';
  document.querySelectorAll('.open-ai-tool').forEach((btn) => {
    btn.onclick = () => {
      const cfg = AI_TOOLS[btn.dataset.tool];
      if (!cfg) return;
      document.querySelectorAll('.open-ai-tool').forEach((b) => b.classList.remove('active'));
      btn.classList.add('active');
      state.activeAiTool = btn.dataset.tool;
      $('aiToolTitle').textContent = cfg.title;
      $('aiToolDesc').textContent = cfg.desc;
      $('aiToolInput').value = '';
      $('aiToolOutput').classList.add('hidden');
    };
  });
  $('btnRunAiTool').onclick = async () => {
    const cfg = AI_TOOLS[state.activeAiTool];
    const text = $('aiToolInput').value.trim();
    if (!cfg || !text) return;
    const out = $('aiToolOutput');
    out.classList.remove('hidden');
    out.innerHTML = '<div class="typing-dots"><span></span><span></span><span></span></div>';
    try {
      const body = state.activeAiTool === 'cbt'
        ? { userId: userIdKey(), isPremium: state.isPremium, messages: [{ role: 'user', content: `Realiza una reestructuración cognitiva TCC en 4 pasos para este pensamiento: "${text}".` }], language: state.language }
        : { transcript: text, scenario: text, userReply: text, query: text, history: state.sessions.slice(0, 6).map((s) => s.title).join(', '), language: state.language };
      const res = await fetch(`${API_BASE}${cfg.endpoint}`, { method: 'POST', headers: authHeaders(), body: JSON.stringify(body) });
      const data = await res.json();
      out.innerHTML = renderMarkdown(data.analysis || data.feedback || data.reply || data.summary || data.answer || JSON.stringify(data));
    } catch {
      out.innerHTML = '<p>Error de conexión con el servidor.</p>';
    }
  };

  // Pro view
  $('btnGoToPlansFromPro').onclick = () => switchView('plans');
  if ($('btnCopySoap')) {
    $('btnCopySoap').onclick = async () => {
      await navigator.clipboard.writeText($('soapOutput').innerText || '');
      $('btnCopySoap').textContent = 'Copiado ✓';
      setTimeout(() => { $('btnCopySoap').textContent = 'Copiar'; }, 1300);
    };
  }
  document.querySelectorAll('.soap-tpl').forEach((chip) => {
    chip.onclick = () => { $('soapTranscript').value = chip.dataset.tpl; };
  });
  if ($('btnResetScale')) {
    $('btnResetScale').onclick = () => {
      delete state.scaleAnswers[activeScaleId];
      renderActiveScale(activeScaleId);
    };
  }
  if ($('btnInterpretScaleAi')) {
    $('btnInterpretScaleAi').onclick = () => {
      const sc = (window.NEXUS_SCALES || []).find((s) => s.id === activeScaleId);
      const score = (state.scaleAnswers[activeScaleId] || []).reduce((a, b) => a + b, 0);
      if (!sc) return;
      createNewSession(`Interpretación ${sc.id}`);
      sendChatMessage(`Interpreta clínicamente una puntuación de ${score} en la escala ${sc.name} (${sc.interpret(score)}). Incluye consideraciones diferenciales DSM-5-TR / CIE-11 y próximos pasos terapéuticos.`);
    };
  }
  $('btnGenerateSoap').onclick = async () => {
    if (!state.isPremium) {
      $('soapOutput').innerHTML = '<p>Activa el <strong>Plan Profesional ($20 / mes)</strong> en la pestaña Planes para generar notas SOAP automáticas.</p>';
      return;
    }
    const text = $('soapTranscript').value.trim();
    if (!text) return;
    const out = $('soapOutput');
    out.innerHTML = '<div class="typing-dots"><span></span><span></span><span></span></div>';
    try {
      const res = await fetch(`${API_BASE}/api/ai/ambient-consultation`, {
        method: 'POST',
        headers: authHeaders(),
        body: JSON.stringify({ transcript: text, language: state.language }),
      });
      const data = await res.json();
      out.innerHTML = renderMarkdown(data.note || data.soap || data.summary || data.reply || JSON.stringify(data));
      soapCount += 1;
      localStorage.setItem('nexus_soap_count', String(soapCount));
      if ($('proKpiSoap')) $('proKpiSoap').textContent = String(soapCount);
    } catch {
      out.innerHTML = '<p>No se pudo generar la nota SOAP.</p>';
    }
  };
  $('btnAddPatient').onclick = () => {
    const name = $('patName').value.trim();
    if (!name) return;
    state.patients.unshift({ name, motif: $('patMotif').value.trim() || 'Seguimiento', fee: $('patFee').value.trim() || '—', date: new Date().toLocaleDateString() });
    $('patName').value = ''; $('patMotif').value = ''; $('patFee').value = '';
    persistState();
    renderPatients();
  };

  // Plans & Payments (Binance Pay QR + Pago Móvil Bancaribe QR + BCV Euro Live Rate)
  let liveBcvBs = 0;
  fetch('https://ve.dolarapi.com/v1/euros/oficial')
    .then((r) => r.json())
    .then((d) => {
      const rate = Number(d?.promedio || d?.venta || d?.valor || 0);
      if (rate > 0) {
        liveBcvBs = +(20 * rate).toFixed(2);
        if ($('bcvBsAmount')) $('bcvBsAmount').textContent = `${liveBcvBs.toFixed(2)} Bs`;
        if ($('btnCopyBs')) $('btnCopyBs').dataset.copy = liveBcvBs.toFixed(2);
      } else if ($('bcvBsAmount')) {
        $('bcvBsAmount').textContent = 'Equivalente a 20 € BCV';
      }
    })
    .catch(() => {
      if ($('bcvBsAmount')) $('bcvBsAmount').textContent = 'Equivalente a 20 € BCV';
    });

  document.querySelectorAll('.pay-seg-btn').forEach((btn) => {
    btn.onclick = () => {
      document.querySelectorAll('.pay-seg-btn').forEach((b) => b.classList.remove('active'));
      btn.classList.add('active');
      document.querySelectorAll('.pay-panel').forEach((p) => p.classList.add('hidden'));
      $(`payPanel-${btn.dataset.paytab}`)?.classList.remove('hidden');
    };
  });

  document.querySelectorAll('.copy-val-btn').forEach((btn) => {
    btn.onclick = async () => {
      const val = btn.dataset.copy;
      if (!val) return;
      try {
        await navigator.clipboard.writeText(val);
        const prev = btn.textContent;
        btn.textContent = 'Copiado ✓';
        setTimeout(() => { btn.textContent = prev; }, 1300);
      } catch {}
    };
  });

  let payPollTimer = null;
  async function submitOfficialPayment(method, amount, reference, phone, bank) {
    const msg = $('payMsg');
    if (!state.email) { msg.textContent = 'Inicia sesión primero (abajo a la izquierda) para asociar el pago a tu cuenta.'; return; }
    if (!reference || reference.trim().length < 4) { msg.textContent = 'Ingresa un número de referencia u Order ID válido (mínimo 4 caracteres).'; return; }
    msg.textContent = 'Verificando pago con Nexus Studios…';
    try {
      const res = await fetch(`${API_BASE}/api/payments/manual/report`, {
        method: 'POST',
        headers: authHeaders(),
        body: JSON.stringify({ user_id: state.email, payment_method: method, amount, reference: reference.trim(), phone: phone || '04147905984', bank }),
      });
      const data = await res.json();
      if (!res.ok) {
        msg.textContent = data.error || data.message || `Error HTTP ${res.status}`;
        return;
      }
      msg.textContent = data.message || 'Pago recibido. Verificando aprobación automática…';
      if (data.premiumActivated || data.autoApproved) {
        state.isPremium = true;
        persistState();
        updatePlanUI();
        showToast('¡Plan Profesional activado!');
        $('checkoutModal')?.classList.add('hidden');
      } else {
        // Auto-poll subscription status every 6s for 2 minutes (matching iOS & Android)
        clearInterval(payPollTimer);
        let tries = 0;
        payPollTimer = setInterval(async () => {
          tries += 1;
          await syncSubscriptionAndQuota();
          if (state.isPremium || tries >= 20) {
            clearInterval(payPollTimer);
            if (state.isPremium) {
              showToast('¡Pago confirmado! Plan Profesional activado');
              $('checkoutModal')?.classList.add('hidden');
            }
          }
        }, 6000);
      }
      loadPaymentHistory();
    } catch {
      msg.textContent = 'Error de conexión al verificar el pago.';
    }
  }

  $('btnSubmitBinance').onclick = () =>
    submitOfficialPayment('BINANCE_PAY', 20.0, $('binanceRef').value.trim(), '0000000000', 'Binance Pay');

  $('btnSubmitPm').onclick = () =>
    submitOfficialPayment('PAGOMOVIL_MANUAL', liveBcvBs || 1200, $('pmRef').value.trim(), $('pmPhone').value.trim() || '04147905984', 'Bancaribe (0114)');

  $('btnRedeemPromo').onclick = async () => {
    const msg = $('promoMsg');
    const code = $('promoCodeInput').value.trim();
    if (!code) return;
    msg.textContent = 'Verificando cupón…';
    try {
      const res = await fetch(`${API_BASE}/api/payments/promo/redeem`, {
        method: 'POST',
        headers: authHeaders(),
        body: JSON.stringify({ user_id: userIdKey(), code, device_id: getDeviceId() }),
      });
      const data = await res.json();
      if (res.ok && (data.success || data.premiumActivated)) {
        state.isPremium = true;
        persistState();
        updatePlanUI();
        msg.textContent = '¡Cupón aplicado! Plan Profesional activado.';
      } else {
        msg.textContent = data.error || data.message || 'Cupón inválido o ya utilizado.';
      }
    } catch {
      msg.textContent = 'Error al validar el cupón.';
    }
  };
  $('btnRefreshPayments').onclick = () => { syncSubscriptionAndQuota(); loadPaymentHistory(); };

  // Live Voice controls
  $('btnOpenLive').onclick = openLiveVoice;
  $('btnCloseLive').onclick = closeLiveVoice;
  $('btnLiveModeToggle').onclick = () => $('liveTextFallback').classList.toggle('hidden');
  $('btnLivePause').onclick = () => { stopAudioPlayback(); $('liveStatusText').textContent = 'Escuchando'; state.liveEnergy = 0.14; };
  if ($('liveMicSelect')) {
    $('liveMicSelect').onchange = async (e) => {
      selectedMicDeviceId = e.target.value;
      if (state.liveOpen) {
        try { await startLiveMicStream(selectedMicDeviceId); showToast('Micrófono cambiado'); } catch {}
      }
    };
  }
  $('btnLiveMic').onclick = () => {
    if (livePcmChunks.length > 0 && !liveIsSendingAudio) {
      flushLiveVoiceTurn(true);
      return;
    }
    state.liveMuted = !state.liveMuted;
    $('btnLiveMic').classList.toggle('active', !state.liveMuted);
    $('liveStatusText').textContent = state.liveMuted ? 'Micrófono silenciado' : 'Escuchando';
  };
  if ($('btnLiveCam')) {
    $('btnLiveCam').onclick = async () => {
      if (state.liveCamStream) {
        state.liveCamStream.getTracks().forEach((t) => t.stop());
        state.liveCamStream = null;
        $('liveCamPreview').classList.add('hidden');
        $('btnLiveCam').classList.remove('active');
        return;
      }
      try {
        const s = await navigator.mediaDevices.getUserMedia({ video: true });
        state.liveCamStream = s;
        $('liveCamPreview').srcObject = s;
        $('liveCamPreview').classList.remove('hidden');
        $('btnLiveCam').classList.add('active');
      } catch {}
    };
  }
  $('liveVoiceQuick').onchange = (e) => { state.voiceName = e.target.value; persistState(); updateAccountUI(); };
  $('btnLiveManualSend').onclick = () => {
    const val = $('liveManualInput').value.trim();
    if (!val) return;
    $('liveManualInput').value = '';
    handleLiveTurn(val);
  };
  $('liveManualInput').onkeydown = (e) => { if (e.key === 'Enter') $('btnLiveManualSend').click(); };

  // Instant Auto-Save in Settings (no manual Save button needed)
  let saveToastTimer = null;
  const autoSaveSettings = () => {
    state.assistantName = $('settingAssistantName').value.trim() || 'NEXUS';
    state.userName = $('settingUserName').value.trim();
    state.voiceName = $('settingVoice').value;
    state.language = $('settingLang').value;
    persistState();
    updateAccountUI();
    $('settingsSavedMsg')?.classList.remove('hidden');
    clearTimeout(saveToastTimer);
    saveToastTimer = setTimeout(() => $('settingsSavedMsg')?.classList.add('hidden'), 1400);
  };
  document.querySelectorAll('.auto-save-setting').forEach((el) => {
    el.addEventListener('change', autoSaveSettings);
    if (el.tagName === 'INPUT') el.addEventListener('input', autoSaveSettings);
  });
  $('btnOpenPortal').onclick = () => {
    if (window.nexusDesktop?.openExternal) window.nexusDesktop.openExternal(PORTAL_URL);
    else window.open(PORTAL_URL, '_blank');
  };
  $('btnCloudBackup').onclick = async () => {
    if (!state.email) { $('backupStatusMsg').textContent = 'Inicia sesión para subir respaldo.'; return; }
    $('backupStatusMsg').textContent = 'Subiendo respaldo…';
    try {
      const payload = btoa(unescape(encodeURIComponent(JSON.stringify({ sessions: state.sessions, journal: state.journal, habits: state.habits, contacts: state.contacts, patients: state.patients }))));
      const res = await fetch(`${API_BASE}/api/backup/${encodeURIComponent(state.email)}`, {
        method: 'PUT', headers: authHeaders(), body: JSON.stringify({ encryptedBlob: payload, iv: 'desktop_v1', version: APP_VERSION }),
      });
      $('backupStatusMsg').textContent = res.ok ? 'Respaldo guardado ✓' : 'No se pudo subir.';
    } catch { $('backupStatusMsg').textContent = 'Error de conexión.'; }
  };
  $('btnCloudRestore').onclick = async () => {
    if (!state.email) { $('backupStatusMsg').textContent = 'Inicia sesión para restaurar.'; return; }
    $('backupStatusMsg').textContent = 'Restaurando…';
    try {
      const res = await fetch(`${API_BASE}/api/backup/${encodeURIComponent(state.email)}`, { headers: authHeaders() });
      const data = await res.json();
      if (data.encryptedBlob) {
        const parsed = JSON.parse(decodeURIComponent(escape(atob(data.encryptedBlob))));
        if (parsed.sessions) state.sessions = parsed.sessions;
        if (parsed.journal) state.journal = parsed.journal;
        if (parsed.contacts) state.contacts = parsed.contacts;
        if (parsed.patients) state.patients = parsed.patients;
        persistState(); renderChatList(); renderMessages(); renderWellness(); renderPatients();
        $('backupStatusMsg').textContent = 'Respaldo restaurado ✓';
      } else {
        $('backupStatusMsg').textContent = 'Sin respaldo previo.';
      }
    } catch { $('backupStatusMsg').textContent = 'No se pudo restaurar.'; }
  };
  $('btnDeleteAccount').onclick = () => {
    if (!state.token) { showToast('Inicia sesión primero'); return; }
    openConfirmDialog(
      'Eliminar cuenta definitivamente',
      'Esta acción eliminará tu cuenta de Nexus Studios de forma permanente y no se puede deshacer.',
      async () => {
        try {
          const res = await fetch(`${API_BASE}/api/auth/account`, { method: 'DELETE', headers: authHeaders() });
          if (res.ok) { state.token = ''; state.email = ''; state.isPremium = false; persistState(); updateAccountUI(); showToast('Cuenta eliminada'); }
        } catch { showToast('No se pudo eliminar la cuenta'); }
      }
    );
  };

  // Auth Modal (Google OAuth + Login + Register + OTP)
  $('btnOpenAuth').onclick = () => $('authModal').classList.remove('hidden');
  $('btnCloseAuth').onclick = () => $('authModal').classList.add('hidden');
  if ($('btnGoogleAuth')) {
    $('btnGoogleAuth').onclick = () => {
      $('authError').classList.add('hidden');
      $('authOk').classList.add('hidden');
      const w = 480, h = 640;
      const left = Math.max(0, Math.round((window.screen.width - w) / 2));
      const top = Math.max(0, Math.round((window.screen.height - h) / 2));
      window.open(
        `${API_BASE}/api/auth/google/start?platform=desktop`,
        'nexus_google_oauth',
        `width=${w},height=${h},left=${left},top=${top},menubar=no,toolbar=no,status=no`
      );
    };
  }
  window.addEventListener('message', async (ev) => {
    if (!ev.data || ev.data.type !== 'nexus_google_auth') return;
    const p = ev.data.payload || {};
    if (p.token && p.user?.email) {
      state.token = p.token;
      state.email = p.user.email;
      state.userName = p.user.name || p.user.email.split('@')[0];
      state.isPremium = Boolean(p.subscription?.isPremium);
      persistState();
      updateAccountUI();
      await syncSubscriptionAndQuota();
      $('authModal').classList.add('hidden');
      showToast(`Bienvenido, ${state.userName}`);
    }
  });
  $('authTabLogin').onclick = () => {
    state.authMode = 'login';
    $('authTabLogin').classList.add('active'); $('authTabRegister').classList.remove('active');
    $('authName').classList.add('hidden'); $('btnAuthSubmit').textContent = 'Iniciar sesión';
  };
  $('authTabRegister').onclick = () => {
    state.authMode = 'register';
    $('authTabRegister').classList.add('active'); $('authTabLogin').classList.remove('active');
    $('authName').classList.remove('hidden'); $('btnAuthSubmit').textContent = 'Crear cuenta';
  };
  $('btnAuthLogout').onclick = () => {
    state.token = ''; state.email = ''; state.isPremium = false;
    persistState(); updateAccountUI(); $('authModal').classList.add('hidden');
  };
  $('btnAuthSubmit').onclick = async () => {
    const email = $('authEmail').value.trim(), password = $('authPassword').value, name = $('authName').value.trim();
    $('authError').classList.add('hidden'); $('authOk').classList.add('hidden');
    if (!email || !password) return;
    try {
      const endpoint = state.authMode === 'register' ? '/api/auth/register' : '/api/auth/login';
      const res = await fetch(`${API_BASE}${endpoint}`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email, password, name: name || email.split('@')[0] }),
      });
      const data = await res.json();
      if (!res.ok || !data.token) throw new Error(data.error || data.message || 'No se pudo autenticar');
      state.token = data.token;
      state.email = email;
      if (data.user?.name || name) state.userName = data.user?.name || name;
      persistState();
      updateAccountUI();
      await syncSubscriptionAndQuota();
      $('authModal').classList.add('hidden');
    } catch (err) {
      $('authError').textContent = err.message;
      $('authError').classList.remove('hidden');
    }
  };
  $('btnRequestOtp').onclick = async () => {
    if (!state.email) return;
    try {
      await fetch(`${API_BASE}/api/auth/verify-email/request`, { method: 'POST', headers: authHeaders(), body: JSON.stringify({ email: state.email }) });
      $('otpBox').classList.remove('hidden');
      $('authOk').textContent = 'Código enviado a tu correo.'; $('authOk').classList.remove('hidden');
    } catch {}
  };
  $('btnConfirmOtp').onclick = async () => {
    try {
      const res = await fetch(`${API_BASE}/api/auth/verify-email/confirm`, {
        method: 'POST', headers: authHeaders(), body: JSON.stringify({ email: state.email, code: $('authOtpCode').value.trim() }),
      });
      const data = await res.json();
      $('authOk').textContent = res.ok ? 'Correo verificado ✓' : (data.error || 'Código incorrecto');
      $('authOk').classList.remove('hidden');
    } catch {}
  };
}

// Real-time user timezone & approximate location (city/country) for live AI context
let cachedUserGeo = (() => {
  try { return JSON.parse(sessionStorage.getItem('nexus_geo_ctx') || 'null'); } catch { return null; }
})();

async function detectUserLocation() {
  if (cachedUserGeo && cachedUserGeo.country) return;
  try {
    const ctrl = new AbortController();
    const timer = setTimeout(() => ctrl.abort(), 4500);
    const res = await fetch('https://get.geojs.io/v1/ip/geo.json', { signal: ctrl.signal });
    clearTimeout(timer);
    if (!res.ok) return;
    const g = await res.json();
    cachedUserGeo = {
      city: g.city || '',
      region: g.region || '',
      country: g.country || '',
      countryCode: g.country_code || '',
      timezone: g.timezone || '',
    };
    sessionStorage.setItem('nexus_geo_ctx', JSON.stringify(cachedUserGeo));
  } catch {}
}

function buildClientContext() {
  const tz = Intl.DateTimeFormat().resolvedOptions().timeZone || cachedUserGeo?.timezone || 'UTC';
  const locale = navigator.language || state.language || 'es';
  const now = new Date();
  let localDate = '';
  let localTime = '';
  try {
    localDate = new Intl.DateTimeFormat(locale, {
      weekday: 'long', year: 'numeric', month: 'long', day: 'numeric', timeZone: tz,
    }).format(now);
    localTime = new Intl.DateTimeFormat(locale, {
      hour: '2-digit', minute: '2-digit', hour12: true, timeZone: tz,
    }).format(now);
  } catch {
    localDate = now.toISOString().slice(0, 10);
    localTime = now.toTimeString().slice(0, 5);
  }
  return {
    isoNow: now.toISOString(),
    localDate,
    localTime,
    timezone: tz,
    locale,
    city: cachedUserGeo?.city || '',
    region: cachedUserGeo?.region || '',
    country: cachedUserGeo?.country || '',
  };
}

// Init
if (state.sessions.length > 0) state.activeSessionId = state.sessions[0].id;
bindEvents();
initScales();
renderWellness();
renderPatients();
updateAccountUI();
renderChatList();
renderMessages();
syncSubscriptionAndQuota();
detectUserLocation();
initFlagshipFeatures();

// ============================================================
// FLAGSHIP SUITE: FOLDERS, MEMORY MANAGER, CHAT PDF, WEEKLY REPORT,
// AUDIO DIARY, GUIDED SESSIONS, AUTO-UPDATE, AUTO-LOCK & DISCREET
// ============================================================
function renderMemories() {
  const box = $('memoryList');
  if (!box) return;
  box.innerHTML = '';
  if (state.memories.length === 0) {
    box.innerHTML = '<div style="font-size:12px;color:var(--text-3);padding:6px 0;">Aún no hay recuerdos guardados. Añade datos importantes para que Nexus siempre los tenga presentes.</div>';
    return;
  }
  state.memories.forEach((m, idx) => {
    const row = document.createElement('div');
    row.className = 'timeline-row';
    row.innerHTML = `<span style="font-size:12.5px;color:var(--text-2);">${escapeHtml(m.text)}</span><button class="chat-mini-btn" title="Borrar">✕</button>`;
    row.querySelector('button').onclick = () => {
      state.memories.splice(idx, 1);
      persistState();
      renderMemories();
    };
    box.appendChild(row);
  });
}

function initFlagshipFeatures() {
  renderMemories();

  // 1. Folder / Project Pills
  document.querySelectorAll('#chatFolderPills .mode-pill').forEach((btn) => {
    btn.onclick = () => {
      document.querySelectorAll('#chatFolderPills .mode-pill').forEach((b) => b.classList.remove('active'));
      btn.classList.add('active');
      state.activeFolder = btn.dataset.folder || 'all';
      renderChatList($('chatSearchInput').value);
    };
  });

  // 2. Visible Memory Manager
  if ($('btnAddMemory')) {
    $('btnAddMemory').onclick = () => {
      const val = ($('newMemoryInput')?.value || '').trim();
      if (!val) return;
      state.memories.unshift({ text: val.slice(0, 260), createdAt: Date.now() });
      $('newMemoryInput').value = '';
      persistState();
      renderMemories();
      showToast('Recuerdo guardado en Nexus');
    };
  }

  // 3. Export Current Chat to Clean PDF
  if ($('btnExportChatPdf')) {
    $('btnExportChatPdf').onclick = () => {
      const s = getActiveSession();
      if (!s || s.messages.length === 0) { showToast('Abre una conversación con mensajes para exportar'); return; }
      const body = s.messages.map((m) => `### ${m.role === 'user' ? (state.userName || 'Usuario') : (state.assistantName || 'Nexus')}\n${m.text}`).join('\n\n');
      exportClinicalPdf(s.title || 'Conversación Nexus', body, 'Nexus-Conversacion.pdf');
    };
  }

  // 4. Weekly Smart Report PDF
  if ($('btnWeeklyReportPdf')) {
    $('btnWeeklyReportPdf').onclick = async () => {
      const recent = state.journal.slice(0, 7);
      const doneHabits = state.habits.filter((h) => h.done).map((h) => h.name).join(', ') || 'Ninguno hoy';
      const summaryInput = recent.length > 0
        ? recent.map((j) => `- ${j.date}: ánimo ${j.mood}/5 · ${j.note || 'Sin nota'}`).join('\n')
        : 'Sin registros diarios esta semana.';
      showToast('Generando Resumen Semanal…');
      try {
        const res = await fetch(`${API_BASE}/api/ai/chat`, {
          method: 'POST',
          headers: authHeaders(),
          body: JSON.stringify({
            userId: userIdKey(),
            isPremium: state.isPremium,
            language: state.language || 'es',
            clientContext: buildClientContext(),
            systemPrompt: 'Eres Nexus Studios. Redacta un Resumen Semanal de Bienestar claro y estructurado (Tendencia emocional, Factores positivos, Factores de estrés y 3 objetivos concretos para la próxima semana).',
            messages: [{ role: 'user', content: `Registros últimos 7 días:\n${summaryInput}\nHábitos completados: ${doneHabits}` }],
          }),
        });
        const data = await res.json();
        await exportClinicalPdf('Resumen Semanal de Bienestar', data.reply || summaryInput, 'Nexus-Resumen-Semanal.pdf');
      } catch {
        await exportClinicalPdf('Resumen Semanal de Bienestar', summaryInput, 'Nexus-Resumen-Semanal.pdf');
      }
    };
  }

  // 5. Audio Diary (1-Tap Voice Journal)
  let journalRec = null;
  let journalStream = null;
  let journalChunks = [];
  if ($('btnVoiceJournal')) {
    $('btnVoiceJournal').onclick = async () => {
      if (journalRec && journalRec.state === 'recording') {
        journalRec.stop();
        return;
      }
      try {
        journalStream = await navigator.mediaDevices.getUserMedia({ audio: true });
        journalChunks = [];
        const mime = MediaRecorder.isTypeSupported('audio/webm;codecs=opus') ? 'audio/webm;codecs=opus' : 'audio/webm';
        journalRec = new MediaRecorder(journalStream, { mimeType: mime });
        journalRec.ondataavailable = (ev) => { if (ev.data?.size > 0) journalChunks.push(ev.data); };
        journalRec.onstop = async () => {
          $('btnVoiceJournal').textContent = 'Procesando…';
          if (journalStream) { journalStream.getTracks().forEach((t) => t.stop()); journalStream = null; }
          try {
            const b64 = await blobToBase64(new Blob(journalChunks, { type: mime }));
            const res = await fetch(`${API_BASE}/api/ai/chat`, {
              method: 'POST',
              headers: authHeaders(),
              body: JSON.stringify({
                userId: userIdKey(),
                isPremium: state.isPremium,
                language: state.language || 'es',
                systemPrompt: 'Transcribe este diario hablado breve y devuelve SOLO una línea en formato: MOOD(1-5)|Resumen breve de cómo se siente la persona.',
                messages: [{ role: 'user', content: 'Analiza este diario de voz.' }],
                attachments: [{ name: 'diario.webm', mimeType: mime.split(';')[0] || 'audio/webm', data: b64 }],
              }),
            });
            const data = await res.json();
            const raw = String(data.reply || '').trim();
            const mMatch = raw.match(/^([1-5])\|(.+)$/);
            const mood = mMatch ? Number(mMatch[1]) : state.selectedMood;
            const note = mMatch ? mMatch[2].trim() : raw;
            if (note) {
              state.journal.unshift({ mood, note, date: new Date().toLocaleDateString() });
              persistState();
              renderWellness();
              showToast(`Diario guardado (Ánimo ${mood}/5)`);
            }
          } catch { showToast('No se pudo transcribir el audio'); }
          $('btnVoiceJournal').textContent = 'Diario por voz';
          journalRec = null;
        };
        journalRec.start(250);
        $('btnVoiceJournal').textContent = 'Detener y guardar';
        showToast('Habla ahora… pulsa de nuevo para guardar');
      } catch { showToast('Permite el micrófono para usar el Diario por voz'); }
    };
  }

  // 6. Guided Audio Sessions Library
  const GUIDED_SCRIPTS = {
    sleep: 'Ponte cómodo y cierra los ojos suavemente. Inhala profundo por la nariz durante cuatro segundos, sostén dos, y exhala despacio en seis. Suelta la tensión de tu frente, tu mandíbula y tus hombros. Cada respiración te lleva hacia un descanso tranquilo y reparador.',
    calm: 'Estás a salvo en este momento. Lleva tu atención a tu respiración: inhala en cuatro, sostén dos, exhala lento en seis. Observa cinco cosas que puedes ver, cuatro que puedes tocar y tres sonidos suaves a tu alrededor. Tu cuerpo sabe volver a la calma.',
    focus: 'Haz una pausa breve y despeja tu mente. Inhala profundo y al exhalar suelta las pendientes que no dependen de esta hora. Elige una sola tarea prioritaria y dedica los próximos veinte minutos con claridad y serenidad.',
    grief: 'Permítete sentir exactamente lo que está presente hoy, sin prisa y sin exigencia. Respira despacio. Acompañar una pérdida o un momento difícil toma tiempo, y está bien ir paso a paso, con compasión hacia ti mismo.',
  };
  document.querySelectorAll('.guided-session-btn').forEach((btn) => {
    btn.onclick = () => {
      const script = GUIDED_SCRIPTS[btn.dataset.session];
      if (!script) return;
      $('btnStopGuidedAudio')?.classList.remove('hidden');
      playStudioVoice(script, null).finally(() => $('btnStopGuidedAudio')?.classList.add('hidden'));
    };
  });
  if ($('btnStopGuidedAudio')) {
    $('btnStopGuidedAudio').onclick = () => {
      stopAudioPlayback();
      $('btnStopGuidedAudio').classList.add('hidden');
    };
  }

  // 7. Auto-Lock Inactivity & Discreet Window Mode
  if ($('settingAutoLock')) {
    $('settingAutoLock').value = String(state.autoLockMinutes || 0);
    $('settingAutoLock').onchange = (e) => {
      state.autoLockMinutes = Number(e.target.value) || 0;
      persistState();
      resetInactivityLockTimer();
    };
  }
  if ($('settingDiscreet')) {
    $('settingDiscreet').checked = Boolean(state.discreetMode);
    if (state.discreetMode) {
      document.title = 'Notas';
      window.nexusDesktop?.setDiscreetMode?.(true);
    }
    $('settingDiscreet').onchange = (e) => {
      state.discreetMode = Boolean(e.target.checked);
      document.title = state.discreetMode ? 'Notas' : 'NEXUS — Asistente Clínico';
      window.nexusDesktop?.setDiscreetMode?.(state.discreetMode);
      persistState();
    };
  }
  let lockTimer = null;
  function resetInactivityLockTimer() {
    clearTimeout(lockTimer);
    if (state.autoLockMinutes > 0) {
      lockTimer = setTimeout(() => {
        $('privacyCurtain')?.classList.remove('hidden');
      }, state.autoLockMinutes * 60 * 1000);
    }
  }
  ['mousemove', 'keydown', 'click'].forEach((ev) => window.addEventListener(ev, resetInactivityLockTimer, { passive: true }));
  resetInactivityLockTimer();

  // 8. System Tray Quick Actions from Electron main process
  if (window.nexusDesktop?.onAction) {
    window.nexusDesktop.onAction((action) => {
      if (action === 'new-chat') createNewSession();
      if (action === 'toggle-privacy') $('privacyCurtain')?.classList.toggle('hidden');
    });
  }

  // 9. Silent Auto-Update Check against /api/app/version
  fetch(`${API_BASE}/api/app/version`)
    .then((r) => r.json())
    .then((v) => {
      const latest = v?.latestVersion || v?.version;
      if (latest && latest !== APP_VERSION && $('updateBanner')) {
        $('updateBannerText').textContent = `Nueva versión Nexus v${latest} disponible.`;
        $('updateBanner').classList.remove('hidden');
        if ($('btnDownloadUpdate')) {
          $('btnDownloadUpdate').onclick = () => {
            const url = v.downloadUrl || PORTAL_URL;
            if (window.nexusDesktop?.openExternal) window.nexusDesktop.openExternal(url);
            else window.open(url, '_blank');
          };
        }
        if ($('btnDismissUpdate')) $('btnDismissUpdate').onclick = () => $('updateBanner').classList.add('hidden');
      }
    })
    .catch(() => {});

  // 10. Auto Cloud Sync on Startup
  autoCloudRestoreIfSignedIn();

  // 11. Recordatorios inteligentes cada 4 horas (08:00–22:00), Foto de Perfil y Sonidos Apple
  initDesktopAvatarAndSounds();
  initSmart4HourReminders();
}

function playDesktopAppleSound(type = 'open') {
  if (localStorage.getItem('nexus_desktop_ui_sounds') === 'false') return;
  try {
    const AudioCtx = window.AudioContext || window.webkitAudioContext;
    if (!AudioCtx) return;
    const ctx = new AudioCtx();
    const presets = {
      open: [[523.25, 0, 0.28, 0.08], [659.25, 0.05, 0.30, 0.07], [1046.5, 0.10, 0.34, 0.05]],
      success: [[587.33, 0, 0.14, 0.07], [880, 0.06, 0.20, 0.07]],
      notif: [[880, 0, 0.14, 0.08], [1318.5, 0.08, 0.22, 0.06]],
    };
    const notes = presets[type] || presets.open;
    const now = ctx.currentTime;
    for (const [freq, delay, dur, gainVal] of notes) {
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = 'sine';
      osc.frequency.setValueAtTime(freq, now + delay);
      gain.gain.setValueAtTime(0.0001, now + delay);
      gain.gain.linearRampToValueAtTime(gainVal, now + delay + 0.01);
      gain.gain.exponentialRampToValueAtTime(0.0001, now + delay + dur);
      osc.connect(gain);
      gain.connect(ctx.destination);
      osc.start(now + delay);
      osc.stop(now + delay + dur + 0.02);
    }
    setTimeout(() => ctx.close().catch(() => {}), 800);
  } catch (_) {}
}

function initDesktopAvatarAndSounds() {
  const AVATAR_KEY = 'nexus_desktop_profile_avatar';
  const SOUNDS_KEY = 'nexus_desktop_ui_sounds';
  const preview = $('desktopAvatarPreview');
  const input = $('desktopAvatarInput');
  const btn = $('btnUploadAvatar');
  const soundsCb = $('settingUiSounds');

  const applyAvatar = (dataUrl) => {
    if (!preview) return;
    if (dataUrl) {
      preview.src = dataUrl;
      preview.style.display = 'block';
    } else {
      preview.style.display = 'none';
    }
  };

  applyAvatar(localStorage.getItem(AVATAR_KEY) || '');

  if (btn && input) {
    btn.onclick = () => input.click();
    input.onchange = () => {
      const file = input.files?.[0];
      if (!file) return;
      const reader = new FileReader();
      reader.onload = () => {
        const res = String(reader.result || '');
        if (res.startsWith('data:image/')) {
          try {
            localStorage.setItem(AVATAR_KEY, res);
          } catch (_) {}
          applyAvatar(res);
          playDesktopAppleSound('success');
          showToast('Foto de perfil guardada');
        }
      };
      reader.readAsDataURL(file);
    };
  }

  if (soundsCb) {
    soundsCb.checked = localStorage.getItem(SOUNDS_KEY) !== 'false';
    soundsCb.onchange = () => {
      localStorage.setItem(SOUNDS_KEY, soundsCb.checked ? 'true' : 'false');
      if (soundsCb.checked) playDesktopAppleSound('success');
    };
  }

  // Intro sonora sutil al abrir la app
  setTimeout(() => playDesktopAppleSound('open'), 350);
}

function initSmart4HourReminders() {
  const SMART_4H_KEY = 'nexus_desktop_smart_4h_enabled';
  const checkbox = $('settingSmart4h');
  const testBtn = $('btnTestSmartReminder');
  const isEnabled = () => localStorage.getItem(SMART_4H_KEY) !== 'false';

  if (checkbox) {
    checkbox.checked = isEnabled();
    checkbox.addEventListener('change', () => {
      localStorage.setItem(SMART_4H_KEY, checkbox.checked ? 'true' : 'false');
      if (checkbox.checked && 'Notification' in window && Notification.permission === 'default') {
        Notification.requestPermission().catch(() => {});
      }
      showToast(checkbox.checked ? 'Recordatorios cada 4 h activados' : 'Recordatorios cada 4 h desactivados');
    });
  }

  const triggerSmartReminder = async (isTest = false) => {
    const hour = new Date().getHours();
    if (!isTest && (!isEnabled() || hour < 8 || hour >= 22)) return;
    let title = 'Nexus · Recordatorio Inteligente';
    let body = isTest
      ? 'Notificaciones cada 4 horas activas (08:00–22:00). Te avisaremos sobre sesiones pendientes, pausas psicológicas y tu diario.'
      : 'Tómate 60 segundos para revisar tus pendientes o registrar cómo está tu mente en Nexus.';

    if (!isTest) {
      try {
        const resp = await fetch(`${API_BASE}/api/ai/smart-reminder?hour=${hour}`);
        const data = await resp.json();
        if (data?.reminder?.title) title = data.reminder.title;
        if (data?.reminder?.body) body = data.reminder.body;
      } catch (_) {}
    }

    if ('Notification' in window) {
      if (Notification.permission === 'default') {
        await Notification.requestPermission().catch(() => {});
      }
      if (Notification.permission === 'granted') {
        new Notification(title, { body });
        return;
      }
    }
    showToast(`${title}: ${body}`);
  };

  if (testBtn) {
    testBtn.onclick = () => triggerSmartReminder(true);
  }

  // Cada 4 horas (14,400,000 ms)
  setInterval(() => {
    triggerSmartReminder(false);
  }, 4 * 60 * 60 * 1000);
}
