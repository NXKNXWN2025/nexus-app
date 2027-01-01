'use strict';

const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('nexusDesktop', {
  minimize: () => ipcRenderer.invoke('window:minimize'),
  maximize: () => ipcRenderer.invoke('window:maximize'),
  close: () => ipcRenderer.invoke('window:close'),
  openExternal: (url) => ipcRenderer.invoke('window:openExternal', url),
  getVersion: () => ipcRenderer.invoke('app:getVersion'),
  loadSystemContacts: () => ipcRenderer.invoke('contacts:loadSystem'),
  exportPdf: (html, defaultFileName) => ipcRenderer.invoke('pdf:export', { html, defaultFileName }),
  platform: process.platform,
});
