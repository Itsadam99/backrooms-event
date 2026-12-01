const { app, BrowserWindow, ipcMain, dialog, shell } = require('electron');
const { exec } = require('child_process');
const path = require('path');
const fs = require('fs');

let win;

function createWindow() {
    win = new BrowserWindow({
        width: 820,
        height: 520,
        frame: false,
        resizable: false,
        center: true,
        webPreferences: {
            preload: path.join(__dirname, 'preload.js'),
            contextIsolation: true,
            nodeIntegration: false
        }
    });

    win.loadFile(path.join(__dirname, 'setup.html'));
}

app.whenReady().then(createWindow);

app.on('window-all-closed', () => app.quit());

ipcMain.handle('get-default-path', () => {
    return path.join(process.env.LOCALAPPDATA || app.getPath('userData'), 'Programs', 'Takuma Launcher');
});

ipcMain.handle('get-icon-path', () => {
    const iconFile = app.isPackaged
        ? path.join(process.resourcesPath, 'icone.png')
        : path.join(__dirname, '..', 'ressource', 'icone.png');
    return `file:///${iconFile.replace(/\\/g, '/')}`;
});

ipcMain.handle('pick-folder', async () => {
    const result = await dialog.showOpenDialog(win, {
        properties: ['openDirectory'],
        defaultPath: path.join(process.env.LOCALAPPDATA || app.getPath('userData'), 'Programs', 'Takuma Launcher'),
        title: 'Choisir le dossier d\'installation'
    });
    if (!result.canceled && result.filePaths.length > 0) {
        return path.join(result.filePaths[0], 'Takuma Launcher');
    }
    return null;
});

ipcMain.handle('install', async (event, installDir) => {
    return new Promise((resolve, reject) => {
        const setupExe = app.isPackaged
            ? path.join(process.resourcesPath, 'setup.exe')
            : path.join(__dirname, '..', 'dist', `Takuma Launcher Setup ${require('../package.json').version}.exe`);

        if (!fs.existsSync(setupExe)) {
            return reject(new Error(`Fichier d'installation introuvable : ${setupExe}`));
        }

        const cmd = `"${setupExe}" /S /D=${installDir}`;

        exec(cmd, { windowsHide: true }, (err) => {
            if (err) {
                const exePath = path.join(installDir, 'Takuma Launcher.exe');
                if (fs.existsSync(exePath)) resolve(true);
                else reject(err);
            } else {
                resolve(true);
            }
        });
    });
});

ipcMain.on('launch-app', (event, installDir) => {
    const exePath = path.join(installDir, 'Takuma Launcher.exe');
    if (fs.existsSync(exePath)) {
        shell.openPath(exePath);
    }
    setTimeout(() => app.quit(), 500);
});

ipcMain.on('window-minimize', () => win && win.minimize());
ipcMain.on('window-close', () => app.quit());
