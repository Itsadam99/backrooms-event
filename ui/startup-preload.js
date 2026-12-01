const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('takumaStartup', Object.freeze({
  onStage(callback) {
    if (typeof callback !== 'function') return;
    ipcRenderer.on('startup-stage', (_event, stage) => callback(stage));
  }
}));
