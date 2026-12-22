const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('myschool', {
  minimize: () => ipcRenderer.send('window:minimize'),
  maximize: () => ipcRenderer.send('window:maximize'),
  close: () => ipcRenderer.send('window:close'),
  readStore: (name) => ipcRenderer.invoke('storage:read', name),
  writeStore: (name, data) => ipcRenderer.invoke('storage:write', name, data),
  openOAuth: (diary, mode) => ipcRenderer.invoke('auth:open-oauth', { diary, mode }),
  refreshAuth: (sessionAuth) => ipcRenderer.invoke('auth:refresh', sessionAuth),
  apiRequest: (opts) => ipcRenderer.invoke('api:request', opts),
  setProxy: (cfg) => ipcRenderer.invoke('net:set-proxy', cfg),
  notify: (title, body) => ipcRenderer.invoke('notify:show', { title, body }),
  discoverWatch: (opts) => ipcRenderer.invoke('watch:discover', opts),
  pairWatch: (opts) => ipcRenderer.invoke('watch:pair', opts),
  saveIcs: (opts) => ipcRenderer.invoke('export:save-ics', opts),
  openExternal: (url) => ipcRenderer.invoke('shell:open-external', url),
  fetchGdzPage: (relPath) => ipcRenderer.invoke('gdz:fetch-page', relPath)
});
