const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('installer', {
    getDefaultPath: () => ipcRenderer.invoke('get-default-path'),
    getIconPath:    () => ipcRenderer.invoke('get-icon-path'),
    pickFolder:     () => ipcRenderer.invoke('pick-folder'),
    install:        (dir) => ipcRenderer.invoke('install', dir),
    launchApp:      (dir) => ipcRenderer.send('launch-app', dir),
    minimize:       () => ipcRenderer.send('window-minimize'),
    close:          () => ipcRenderer.send('window-close'),
});
