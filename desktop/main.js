'use strict';

const { app, BrowserWindow, ipcMain, shell, session, dialog, Tray, Menu, globalShortcut, nativeImage } = require('electron');
const fs = require('fs');
const path = require('path');

let mainWindow = null;
let appTray = null;
let isQuitting = false;
let discreetMode = false;

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1280,
    height: 820,
    minWidth: 960,
    minHeight: 640,
    backgroundColor: '#000000',
    frame: false,
    titleBarStyle: 'hidden',
    icon: path.join(__dirname, 'assets', 'icon.ico'),
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: false,
    },
  });

  // Allow microphone & camera permissions cleanly for Live Voice & Emotion Vision
  session.defaultSession.setPermissionCheckHandler((_webContents, permission) => {
    const allowed = ['media', 'microphone', 'audioCapture', 'camera', 'clipboard-read', 'clipboard-sanitized-write'];
    return allowed.includes(permission);
  });
  session.defaultSession.setPermissionRequestHandler((_webContents, permission, callback) => {
    const allowed = ['media', 'microphone', 'audioCapture', 'camera', 'clipboard-read', 'clipboard-sanitized-write'];
    callback(allowed.includes(permission));
  });

  mainWindow.loadFile(path.join(__dirname, 'renderer', 'index.html'));

  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    if (url.includes('/api/auth/google') || url.includes('accounts.google.com')) {
      return {
        action: 'allow',
        overrideBrowserWindowOptions: {
          width: 480,
          height: 640,
          autoHideMenuBar: true,
          backgroundColor: '#000000',
          webPreferences: { nodeIntegration: false, contextIsolation: true },
        },
      };
    }
    if (url.startsWith('https://') || url.startsWith('http://')) {
      shell.openExternal(url);
    }
    return { action: 'deny' };
  });

  mainWindow.on('close', (e) => {
    if (!isQuitting && appTray) {
      e.preventDefault();
      mainWindow.hide();
    }
  });

  mainWindow.on('closed', () => {
    mainWindow = null;
  });
}

function toggleMainWindowFocus() {
  if (!mainWindow) {
    createWindow();
    return;
  }
  if (mainWindow.isVisible() && mainWindow.isFocused()) {
    mainWindow.hide();
  } else {
    if (mainWindow.isMinimized()) mainWindow.restore();
    mainWindow.show();
    mainWindow.focus();
  }
}

function setupTrayAndShortcuts() {
  try {
    const iconPath = path.join(__dirname, 'assets', 'icon.png');
    const trayIcon = nativeImage.createFromPath(iconPath).resize({ width: 16, height: 16 });
    appTray = new Tray(trayIcon);
    appTray.setToolTip('Nexus Studios (Alt+Space)');
    const ctxMenu = Menu.buildFromTemplate([
      { label: 'Abrir Nexus (Alt+Space)', click: () => toggleMainWindowFocus() },
      { label: 'Nuevo chat', click: () => { if (mainWindow) { mainWindow.show(); mainWindow.focus(); mainWindow.webContents.send('nexus:action', 'new-chat'); } } },
      { label: 'Modo discreto (Ctrl+Shift+H)', click: () => { if (mainWindow) { mainWindow.show(); mainWindow.webContents.send('nexus:action', 'toggle-privacy'); } } },
      { type: 'separator' },
      { label: 'Salir de Nexus', click: () => { isQuitting = true; app.quit(); } },
    ]);
    appTray.setContextMenu(ctxMenu);
    appTray.on('click', () => toggleMainWindowFocus());
  } catch {}

  try {
    globalShortcut.register('Alt+Space', () => toggleMainWindowFocus());
  } catch {}
}

ipcMain.handle('window:minimize', () => {
  if (mainWindow) mainWindow.minimize();
});

ipcMain.handle('window:maximize', () => {
  if (!mainWindow) return false;
  if (mainWindow.isMaximized()) {
    mainWindow.unmaximize();
    return false;
  }
  mainWindow.maximize();
  return true;
});

ipcMain.handle('window:close', () => {
  if (mainWindow) {
    isQuitting = true;
    mainWindow.close();
  }
});

ipcMain.handle('window:setDiscreet', (_event, enabled) => {
  discreetMode = Boolean(enabled);
  if (mainWindow) {
    mainWindow.setTitle(discreetMode ? 'Notas' : 'Nexus Studios');
  }
  if (appTray) {
    appTray.setToolTip(discreetMode ? 'Notas' : 'Nexus Studios (Alt+Space)');
  }
  return discreetMode;
});

ipcMain.handle('window:openExternal', (_event, url) => {
  if (typeof url === 'string' && (url.startsWith('https://') || url.startsWith('http://'))) {
    shell.openExternal(url);
  }
});

ipcMain.handle('app:getVersion', () => app.getVersion());

ipcMain.handle('contacts:loadSystem', async () => {
  const results = [];
  const seen = new Set();
  const addContact = (name, phone) => {
    const n = String(name || '').trim();
    const p = String(phone || '').trim();
    if (!n || !p) return;
    const key = `${n.toLowerCase()}|${p.replace(/[^\d]/g, '')}`;
    if (seen.has(key)) return;
    seen.add(key);
    results.push({ name: n, phone: p, source: 'Windows' });
  };

  try {
    const contactsDir = path.join(app.getPath('home'), 'Contacts');
    if (fs.existsSync(contactsDir)) {
      for (const file of fs.readdirSync(contactsDir)) {
        if (!file.toLowerCase().endsWith('.contact')) continue;
        const xml = fs.readFileSync(path.join(contactsDir, file), 'utf8');
        const name = (xml.match(/<c:FormattedName>([^<]+)<\/c:FormattedName>/i)?.[1] || file.replace(/\.contact$/i, '')).trim();
        const phone = (xml.match(/<c:Number>([^<]+)<\/c:Number>/i)?.[1] || '').trim();
        addContact(name, phone);
      }
    }
  } catch {}

  try {
    const dlDir = app.getPath('downloads');
    if (fs.existsSync(dlDir)) {
      for (const file of fs.readdirSync(dlDir).slice(0, 40)) {
        if (!file.toLowerCase().endsWith('.vcf')) continue;
        const raw = fs.readFileSync(path.join(dlDir, file), 'utf8');
        for (const card of raw.split(/BEGIN:VCARD/i).slice(1)) {
          const fn = (card.match(/FN[^:]*:([^\r\n]+)/i)?.[1] || '').trim();
          const tel = (card.match(/TEL[^:]*:([^\r\n]+)/i)?.[1] || '').trim();
          addContact(fn, tel);
        }
      }
    }
  } catch {}

  return results;
});

ipcMain.handle('pdf:export', async (_event, { html, defaultFileName }) => {
  const win = new BrowserWindow({
    show: false,
    width: 820,
    height: 1100,
    webPreferences: { offscreen: true },
  });
  try {
    await win.loadURL(`data:text/html;charset=utf-8,${encodeURIComponent(html)}`);
    const pdfBuffer = await win.webContents.printToPDF({
      pageSize: 'A4',
      printBackground: true,
      margins: { top: 0.5, bottom: 0.5, left: 0.5, right: 0.5 },
    });
    const downloadsDir = app.getPath('downloads');
    const { canceled, filePath } = await dialog.showSaveDialog(mainWindow, {
      title: 'Guardar informe PDF — Nexus Studios',
      defaultPath: path.join(downloadsDir, defaultFileName || 'Nexus-Informe.pdf'),
      filters: [{ name: 'Documento PDF', extensions: ['pdf'] }],
    });
    if (canceled || !filePath) return { saved: false };
    fs.writeFileSync(filePath, pdfBuffer);
    shell.showItemInFolder(filePath);
    return { saved: true, filePath };
  } finally {
    win.destroy();
  }
});

app.whenReady().then(() => {
  createWindow();
  setupTrayAndShortcuts();
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on('will-quit', () => {
  globalShortcut.unregisterAll();
});

app.on('before-quit', () => {
  isQuitting = true;
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
