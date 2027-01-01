'use strict';
const { contextBridge, ipcRenderer } = require('electron');
contextBridge.exposeInMainWorld('MediaMISDesktop', Object.freeze({
  incomingCall: (payload) => ipcRenderer.send('mediamis:incoming-call', {
    id: String(payload?.id || ''),
    name: String(payload?.name || 'Входящий звонок').slice(0, 100)
  })
}));
