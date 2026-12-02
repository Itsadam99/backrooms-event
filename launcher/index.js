const { app, BrowserWindow, ipcMain, session, shell, safeStorage } = require('electron');
const { AccountService } = require('./account-service');
const { autoUpdater } = require('electron-updater');
const { Auth } = require('msmc');
const { Client } = require('minecraft-launcher-core');
const path = require('path');
const fs = require('fs');
const crypto = require('crypto');
const os = require('os');
const { DownloaderHelper } = require('node-downloader-helper');
const extract = require('extract-zip');
const { exec } = require('child_process');
const { createBackroomsProfile } = require('./backrooms-profile');

// --- CONFIGURATION DES CHEMINS ---
const takumaDir = path.join(app.getPath('userData'), '.takuma');
const runtimeDir = path.join(takumaDir, 'runtime');
const settingsPath = path.join(takumaDir, 'settings.json'); 
const lockPath = path.join(takumaDir, 'game_running.lock');
const startupFramePath = path.join(takumaDir, 'startup-frame.png');
const startupStatusPath = path.join(takumaDir, 'startup-status.txt');

let mainWindow;
let settingsWindow;
let startupWindow;
let startupStatusTimer;
let startupAttempt = 0;
let startupAnimationActive = false;
let lastStartupFrameWrite = 0;
let launchingGame = false;
let ownedGameId = null;
let quittingLauncher = false;
// The native HTML texture currently triggers an NVIDIA OpenGL access violation
// during the handoff to Minecraft on this machine. Keep the game playable.
const htmlStartupEnabled = false;
let startupStage = { phase: 'files', title: 'Préparation du lancement', detail: 'Vérification des fichiers nécessaires au jeu…', percent: null };
let minecraftToken = null;
let updaterEventsBound = false;
// Une version plus récente du launcher est en cours de téléchargement ou prête : on ne lance pas le jeu
// avec l'ancienne, le bouton Jouer devient « Mettre à jour » (même version pour tout le monde).
let majLauncherEnCours = false;
let majLauncherPrete = false;

if (!fs.existsSync(takumaDir)) fs.mkdirSync(takumaDir, { recursive: true });
const accounts = new AccountService({
    directory: takumaDir, safeStorage, Auth,
    getCurrentId: () => minecraftToken?.profile?.id?.replaceAll('-', '').toLowerCase() || null,
    getGameId: () => ownedGameId
});

function notifyLauncher(channel, ...args) {
    if (mainWindow && !mainWindow.isDestroyed()) mainWindow.webContents.send(channel, ...args);
}

// Profil de l'event Backrooms (Fabric 1.21.1), dans son propre dossier de jeu.
const backrooms = createBackroomsProfile({
    userData: app.getPath('userData'),
    appDir: __dirname,
    resourcesPath: process.resourcesPath,
    isPackaged: app.isPackaged,
    status: message => notifyLauncher('game-status', message),
    startup: (...args) => updateStartup(...args)
});
const PROFILES = new Set(['uhc', 'backrooms']);
const profileOf = value => (PROFILES.has(value) ? value : 'uhc');

// --- GESTION DES PARAMÈTRES ---
const maxRam = Math.max(2, Math.floor(os.totalmem() / (1024 ** 3)));
const defaultSettings = { ram: Math.min(4, maxRam), fullscreen: false, width: 1280, height: 720 };

function validateSettings(settings) {
    if (!settings || typeof settings !== 'object' || Array.isArray(settings)) {
        throw new Error('Les réglages transmis sont invalides.');
    }
    const limits = { ram: [2, maxRam], width: [640, 7680], height: [360, 4320] };
    const labels = { ram: 'La mémoire', width: 'La largeur', height: 'La hauteur' };
    for (const [key, [min, max]] of Object.entries(limits)) {
        if (!Number.isInteger(settings[key]) || settings[key] < min || settings[key] > max) {
            throw new Error(`${labels[key]} doit être un nombre entier entre ${min} et ${max}.`);
        }
    }
    if (typeof settings.fullscreen !== 'boolean') {
        throw new Error('Le réglage plein écran doit être activé ou désactivé.');
    }
    return { ram: settings.ram, fullscreen: settings.fullscreen, width: settings.width, height: settings.height };
}

// Jusqu'à la 1.0.27, la case « Plein écran » n'avait aucun effet : beaucoup l'ont cochée sans le savoir.
// Maintenant qu'elle marche, on la décoche une fois pour tous, pour que personne ne se retrouve en F11.
const repereModeFenetre = path.join(takumaDir, '.plein-ecran-remis-a-zero');
function remettreModeFenetre() {
    if (fs.existsSync(repereModeFenetre)) return;
    try {
        if (fs.existsSync(settingsPath)) {
            const saved = JSON.parse(fs.readFileSync(settingsPath, 'utf8'));
            if (saved && saved.fullscreen === true) {
                saved.fullscreen = false;
                fs.writeFileSync(settingsPath, JSON.stringify(saved, null, 2), 'utf8');
            }
        }
        fs.writeFileSync(repereModeFenetre, '1', 'utf8');
    } catch (error) {
        console.error('Impossible de remettre le jeu en fenêtre :', error.message);
    }
}
remettreModeFenetre();

function getSettings() {
    if (fs.existsSync(settingsPath)) {
        try {
            const saved = JSON.parse(fs.readFileSync(settingsPath, 'utf8'));
            return validateSettings({ ...defaultSettings, ...saved });
        } catch (e) { return { ...defaultSettings }; }
    }
    return { ...defaultSettings };
}

function saveSettings(settings) {
    const validated = validateSettings(settings);
    const temporaryPath = `${settingsPath}.${crypto.randomUUID()}.tmp`;
    try {
        fs.writeFileSync(temporaryPath, JSON.stringify(validated, null, 2), { encoding: 'utf8', flag: 'wx' });
        fs.renameSync(temporaryPath, settingsPath);
        return validated;
    } catch (error) {
        console.error('Impossible de sauvegarder les réglages :', error);
        throw new Error('Impossible d’enregistrer les réglages. Réessayez.');
    } finally {
        try {
            if (fs.existsSync(temporaryPath)) fs.unlinkSync(temporaryPath);
        } catch (error) {
            console.error('Impossible de nettoyer le fichier temporaire des réglages :', error);
        }
    }
}

ipcMain.on('window-minimize', () => { if (mainWindow) mainWindow.minimize(); });
ipcMain.on('window-close', () => { if (mainWindow) mainWindow.close(); });
ipcMain.on('window-toggle-maximize', () => {
    if (!mainWindow || mainWindow.isDestroyed()) return;
    if (mainWindow.isMaximized()) mainWindow.unmaximize();
    else mainWindow.maximize();
});

function writeStartupFrame(image, force = false) {
    if (image.isEmpty() || (!force && !startupAnimationActive)) return;
    const now = Date.now();
    if (!force && now - lastStartupFrameWrite < 180) return;
    lastStartupFrameWrite = now;
    const temporary = startupFramePath + '.tmp';
    try {
        fs.writeFileSync(temporary, image.toPNG());
        fs.renameSync(temporary, startupFramePath);
    } catch (error) {
        console.warn('Image HTML momentanément indisponible :', error.message);
    }
}

async function startStartupRenderer() {
    if (startupWindow && !startupWindow.isDestroyed()) return;
    try { fs.unlinkSync(startupStatusPath); } catch (error) { if (error.code !== 'ENOENT') throw error; }
    startupWindow = new BrowserWindow({
        width: 1024, height: 576, show: false, frame: false,
        backgroundColor: '#170d17',
        webPreferences: {
            preload: path.join(__dirname, 'ui', 'startup-preload.js'),
            nodeIntegration: false, contextIsolation: true, sandbox: false,
            offscreen: true
        }
    });
    startupWindow.webContents.setFrameRate(5);
    startupWindow.webContents.on('paint', (_event, _dirtyRect, image) => writeStartupFrame(image));
    startupWindow.webContents.setWindowOpenHandler(() => ({ action: 'deny' }));
    startupWindow.webContents.on('will-navigate', event => event.preventDefault());
    startupWindow.webContents.on('did-finish-load', () => {
        if (startupWindow && !startupWindow.isDestroyed()) startupWindow.webContents.send('startup-stage', startupStage);
    });
    startupWindow.on('closed', () => { startupWindow = null; });
    await startupWindow.loadFile(path.join(__dirname, 'ui', 'startup.html'));
    await new Promise(resolve => setTimeout(resolve, 150));
    writeStartupFrame(await startupWindow.webContents.capturePage(), true);
    startupWindow.webContents.stopPainting();
    startupStatusTimer = setInterval(() => {
        if (startupStage.phase !== 'minecraft') return;
        let lines;
        try { lines = fs.readFileSync(startupStatusPath, 'utf8').split(/\r?\n/); } catch { return; }
        const value = lines[2]?.trim();
        const percent = value && /^\d{1,3}$/.test(value) ? Math.min(100, Number(value)) : null;
        const title = lines[0]?.trim() || 'Chargement de Takuma';
        const detail = lines[1]?.trim() || 'Préparation du jeu…';
        if (title !== startupStage.title || detail !== startupStage.detail || percent !== startupStage.percent) {
            updateStartup('minecraft', title, detail, percent);
        }
    }, 250);
}

function startStartupAnimation() {
    if (!startupWindow || startupWindow.isDestroyed()) return;
    startupAnimationActive = true;
    startupWindow.webContents.startPainting();
}

function updateStartup(phase, title, detail, percent = null) {
    startupStage = { phase, title, detail, percent };
    if (startupWindow && !startupWindow.isDestroyed() && !startupWindow.webContents.isDestroyed()) {
        startupWindow.webContents.send('startup-stage', startupStage);
    }
}

function closeStartupWindow() {
    if (startupStatusTimer) clearInterval(startupStatusTimer);
    startupStatusTimer = null;
    startupAnimationActive = false;
    if (startupWindow && !startupWindow.isDestroyed()) startupWindow.close();
}

ipcMain.handle('get-launcher-info', () => ({
    version: app.getVersion(),
    minecraftVersion: '1.21.1',
    clientVersion: '21.1.228.1',
    maxRam,
    gameDirectory: takumaDir,
    backroomsDirectory: backrooms.dir
}));

ipcMain.handle('open-game-folder', async (_event, profile) => {
    try {
        const error = await shell.openPath(profileOf(profile) === 'backrooms' ? backrooms.dir : takumaDir);
        if (error) throw new Error(error);
        return true;
    } catch (error) {
        console.error('Impossible d’ouvrir le dossier du jeu :', error);
        throw new Error('Impossible d’ouvrir le dossier du jeu. Réessayez.');
    }
});

// Public community configuration. Never accept an arbitrary URL from the renderer.
ipcMain.handle('open-community', async () => {
    let invite;
    try {
        invite = JSON.parse(fs.readFileSync(path.join(__dirname, 'launcher-services.json'), 'utf8')).discordInviteUrl;
    } catch (error) {
        console.error('La configuration de la communauté est indisponible.');
        return { opened: false };
    }
    if (typeof invite !== 'string' || !invite.trim()) return { opened: false };
    let url;
    try { url = new URL(invite); } catch { return { opened: false }; }
    const allowedPath = url.hostname === 'discord.gg'
        ? /^\/[A-Za-z0-9-]+\/?$/.test(url.pathname)
        : ['discord.com', 'www.discord.com'].includes(url.hostname) && /^\/invite\/[A-Za-z0-9-]+\/?$/.test(url.pathname);
    if (url.protocol !== 'https:' || url.username || url.password || url.port || !allowedPath) return { opened: false };
    try {
        await shell.openExternal(url.href);
        return { opened: true };
    } catch (error) {
        throw new Error('Impossible d’ouvrir Discord. Réessayez.');
    }
});

function createWindow() {
    mainWindow = new BrowserWindow({
        width: 1280, height: 800, minWidth: 1000, minHeight: 640,
        resizable: true, autoHideMenuBar: true,
        frame: false, title: 'Takuma Launcher',
        webPreferences: { nodeIntegration: true, contextIsolation: false }
    });
    mainWindow.loadFile('index.html');
    mainWindow.on('close', event => {
        if (launchingGame && !quittingLauncher) { event.preventDefault(); mainWindow.hide(); }
    });
    mainWindow.on('maximize', () => mainWindow.webContents.send('window-maximized', true));
    mainWindow.on('unmaximize', () => mainWindow.webContents.send('window-maximized', false));

    mainWindow.webContents.on('did-finish-load', () => {
        mainWindow.webContents.send('window-maximized', mainWindow.isMaximized());
        if (minecraftToken) notifyLauncher('login-success', minecraftToken.mclc().name);
        else if (!launchingGame) checkAutoLogin();
        
        // Lance la vérification des mises à jour du launcher au démarrage
        checkLauncherUpdates();

        checkGameRunning((isRunning) => {
            if (isRunning) {
                mainWindow.webContents.send('game-status', 'JEU LANCÉ');
                const pollInterval = setInterval(() => {
                    checkGameRunning((stillRunning) => {
                        if (!stillRunning) {
                            clearInterval(pollInterval);
                            if (mainWindow) mainWindow.webContents.send('game-closed');
                        }
                    });
                }, 5000);
            }
        });
    });
}

if (app.requestSingleInstanceLock()) {
    app.on('second-instance', () => {
        if (!mainWindow || mainWindow.isDestroyed()) return;
        if (mainWindow.isMinimized()) mainWindow.restore();
        mainWindow.show();
        mainWindow.focus();
    });
    app.whenReady().then(async () => {
        try { await accounts.start(); }
        catch (_) { console.error('[Takuma] Le service local des comptes est indisponible.'); }
        createWindow();
    });
} else {
    app.quit();
}
app.on('window-all-closed', () => { if (process.platform !== 'darwin') app.quit(); });
app.on('before-quit', () => { quittingLauncher = true; accounts.close().catch(() => {}); });

// --- SYSTEME D'AUTO-UPDATE DU LAUNCHER ---
function sendLauncherUpdate(state, message, extra = {}) {
    if (mainWindow && !mainWindow.isDestroyed() && !mainWindow.webContents.isDestroyed()) {
        mainWindow.webContents.send('launcher-update-status', { state, message, ...extra });
    }
}

function reportLauncherUpdateError(error) {
    console.error('❌ Erreur auto-updater :', error);
    sendLauncherUpdate('error', 'La mise à jour du launcher n’a pas pu aboutir. Vous pouvez continuer à jouer.');
}

function checkLauncherUpdates() {
    autoUpdater.logger = console;
    if (!updaterEventsBound) {
        updaterEventsBound = true;
        autoUpdater.on('checking-for-update', () => {
            console.log('🔍 Vérification des mises à jour du launcher...');
            sendLauncherUpdate('checking', 'Vérification des mises à jour du launcher…');
        });

        autoUpdater.on('update-available', () => {
            majLauncherEnCours = true;
            console.log('✨ Nouvelle version du launcher détectée !');
            sendLauncherUpdate('available', 'Une mise à jour du launcher est disponible.');
        });

        autoUpdater.on('update-not-available', () => {
            console.log('✅ Launcher à jour.');
            sendLauncherUpdate('current', 'Le launcher est à jour.');
        });

        autoUpdater.on('error', reportLauncherUpdateError);

        autoUpdater.on('download-progress', (progressObj) => {
            const progress = Number.isFinite(progressObj.percent)
                ? Math.max(0, Math.min(100, Math.floor(progressObj.percent))) : 0;
            sendLauncherUpdate('downloading', `Téléchargement du launcher : ${progress} %`, { progress });
        });

        autoUpdater.on('update-downloaded', () => {
            // Le bouton Jouer devient « Mettre à jour » : le joueur installe quand il clique.
            console.log('🎁 MAJ Launcher téléchargée, en attente du clic sur « Mettre à jour ».');
            majLauncherPrete = true;
            sendLauncherUpdate('ready', 'Une nouvelle version du launcher est prête.');
        });
    }

    // Déclenche la vérification
    try {
        Promise.resolve(autoUpdater.checkForUpdatesAndNotify()).catch(reportLauncherUpdateError);
    } catch (error) {
        reportLauncherUpdateError(error);
    }
}

// --- VÉRIFICATION DU JEU EN ARRIÈRE-PLAN ---
function checkGameRunning(callback) {
    if (!fs.existsSync(lockPath)) return callback(false);
    
    if (process.platform === 'win32') {
        exec('wmic process where name="javaw.exe" get commandline', (err, stdout) => {
            if (err || !stdout) {
                if (fs.existsSync(lockPath)) fs.unlinkSync(lockPath);
                return callback(false);
            }
            const isRunning = stdout.toLowerCase().includes('neoforge');
            if (!isRunning && fs.existsSync(lockPath)) fs.unlinkSync(lockPath);
            callback(isRunning);
        });
    } else {
        callback(true);
    }
}

// --- SYSTÈME DE RECONNEXION ---
async function checkAutoLogin() {
    try {
        notifyLauncher('auto-login-start');
        const authenticated = await accounts.autoLogin();
        if (!authenticated) { notifyLauncher('login-error'); return; }
        minecraftToken = authenticated;
        notifyLauncher('login-success', minecraftToken.mclc().name);
    } catch (_) {
        console.error('[Takuma] Reconnexion Microsoft impossible. Les comptes enregistrés sont conservés.');
        notifyLauncher('login-error');
    }
}

// --- IPC : CONNEXION ---
ipcMain.on('start-login', async (event) => {
    if (launchingGame) return;
    try {
        minecraftToken = await accounts.authenticate({ interactive: true, activate: true });
        event.sender.send('login-success', minecraftToken.mclc().name);
    } catch (error) { 
        console.error('[Takuma] Connexion Microsoft annulée ou impossible.');
        event.sender.send('login-error'); 
    }
});

// --- IPC : PARAMÈTRES ET DÉCONNEXION ---
ipcMain.on('open-settings', () => {
    if (settingsWindow) { settingsWindow.focus(); return; }
    settingsWindow = new BrowserWindow({
        width: 400, 
        height: 520, 
        resizable: false, 
        autoHideMenuBar: true,
        frame: false, 
        parent: mainWindow, 
        modal: true, 
        webPreferences: { nodeIntegration: true, contextIsolation: false }
    });
    settingsWindow.loadFile('settings.html');
    settingsWindow.on('closed', () => settingsWindow = null);
});

ipcMain.handle('get-settings', () => getSettings());
ipcMain.handle('save-settings', (event, settings) => saveSettings(settings));
ipcMain.on('save-settings', (event, settings) => {
    try {
        const saved = saveSettings(settings);
        event.sender.send('settings-saved', saved);
    } catch (error) {
        event.sender.send('settings-error', error.message);
    }
});

ipcMain.on('logout', async () => {
    if (launchingGame || accounts.busy) return;
    try { accounts.vault.forget(minecraftToken?.profile?.id?.replaceAll('-', '').toLowerCase()); }
    catch (_) { console.error('[Takuma] Impossible de supprimer la session enregistrée.'); return; }
    minecraftToken = null;
    await session.defaultSession.clearStorageData();
    if (mainWindow) mainWindow.webContents.send('force-logout');
    if (settingsWindow) settingsWindow.close();
});

// --- INSTALLATION ET MISE À JOUR DU PACK (Minecraft) ---
// Une mise à jour du pack ne remplace que ce que le pack a posé : les mods et les réglages ajoutés par le
// joueur restent. pack_fichiers.json garde la liste des fichiers du pack (et l'empreinte de ses configs) ;
// une config que le joueur a modifiée n'est pas écrasée, un mod retiré du pack est retiré du dossier.
const manifestePath = path.join(takumaDir, 'pack_fichiers.json');

// Les mods des packs 2.5 à 2.9, d'avant le manifeste : retirés à la première mise à jour s'ils ne sont
// plus dans le pack (deux versions d'un même mod empêchent le jeu de démarrer).
const ANCIENS_MODS_DU_PACK = [
    'BadOptimizations-2.4.1-1.21.1.jar', 'BetterAnimationsCollection-v21.1.1-1.21.1-NeoForge.jar',
    'GoldenAgeCombat-v21.1.3-1.21.1-NeoForge.jar', 'ImmediatelyFast-NeoForge-1.6.10+1.21.1.jar',
    'PuzzlesLib-v21.1.39-1.21.1-NeoForge.jar', 'SwordBlockingMechanics-v21.1.1-1.21.1-NeoForge.jar',
    'alltheleaks-1.1.8+1.21.1-neoforge.jar', 'c2me-neoforge-mc1.21.1-0.3.0+alpha.0.91.jar',
    'entityculling-neoforge-1.10.2-mc1.21.1.jar', 'epic-fight-21.17.3.1-mc1.21.1-neoforge.jar',
    'ferritecore-7.0.3-neoforge.jar', 'iris-neoforge-1.8.12+mc1.21.1.jar',
    'jjkuhcmod-1.6.1.jar', 'krypton_fnp-neoforge-1.21.1-0.2.28.1-1.21.1.jar', 'ldlib2-neoforge-1.21.1-2.2.39-all.jar',
    'lithium-neoforge-0.15.3+mc1.21.1.jar', 'modernfix-neoforge-5.27.7+mc1.21.1.jar',
    'neo_language_reload-1.0.0.jar', 'nocrawling-1.21.1-b2-neoforge.jar', 'photon-neoforge-1.21.1-2.2.6.a-all.jar',
    'player-animation-lib-forge-2.0.4+1.21.1.jar', 'reeses-sodium-options-neoforge-1.8.3+mc1.21.4.jar',
    'ressources-1.0-SNAPSHOT.jar', 'smoothboot-1.0.jar', 'sodium-neoforge-0.6.13+mc1.21.1.jar',
    'sodiumoptionsapi-neoforge-1.0.10-1.21.1.jar'
];

// Déjà dans le JAR du chargeur Takuma : jamais posés dans mods, même si le pack les contient encore.
const INTEGRES_AU_CHARGEUR = new Set([
    'mods/takumaclient-1.0-SNAPSHOT.jar',
    'mods/mcef-neoforge-2.1.6-1.21.1.jar',
    'mods/geckolib-neoforge-1.21.1-4.8.4.jar'
]);

function empreinte(fichier) {
    return crypto.createHash('sha1').update(fs.readFileSync(fichier)).digest('hex');
}

// Tous les fichiers sous dossier, en chemins relatifs « a/b/c ».
function listerFichiers(dossier, relatif = '') {
    const liste = [];
    for (const entree of fs.readdirSync(path.join(dossier, relatif), { withFileTypes: true })) {
        const chemin = relatif ? `${relatif}/${entree.name}` : entree.name;
        if (entree.isDirectory()) liste.push(...listerFichiers(dossier, chemin));
        else liste.push(chemin);
    }
    return liste;
}

// Pose le pack extrait (dossier temporaire) dans .takuma, sans toucher à ce que le joueur a ajouté.
function poserPack(extrait) {
    let ancien = null;
    try { ancien = JSON.parse(fs.readFileSync(manifestePath, 'utf8')); } catch (e) { ancien = null; }
    const fichiers = listerFichiers(extrait).filter((p) => !INTEGRES_AU_CHARGEUR.has(p));
    const dansPack = new Set(fichiers);

    // Les mods de l'ancien pack qui ne sont plus dans celui-ci.
    const anciensMods = ancien
        ? Object.keys(ancien).filter((p) => p.startsWith('mods/'))
        : ANCIENS_MODS_DU_PACK.map((nom) => `mods/${nom}`);
    for (const p of anciensMods) {
        const cible = path.join(takumaDir, p);
        if (!dansPack.has(p) && fs.existsSync(cible)) fs.rmSync(cible, { force: true });
    }

    const manifeste = {};
    for (const p of fichiers) {
        const source = path.join(extrait, p);
        const cible = path.join(takumaDir, p);
        const config = p.startsWith('config/');
        const valeur = config ? empreinte(source) : 1;
        if (config && fs.existsSync(cible)) {
            // Une config modifiée par le joueur (ou d'avant le manifeste) reste la sienne.
            const locale = empreinte(cible);
            const modifiee = !ancien || ancien[p] === undefined || locale !== ancien[p];
            if (modifiee && locale !== valeur) {
                manifeste[p] = ancien && ancien[p] !== undefined ? ancien[p] : valeur;
                continue;
            }
        }
        fs.mkdirSync(path.dirname(cible), { recursive: true });
        fs.rmSync(cible, { force: true });
        fs.renameSync(source, cible);
        manifeste[p] = valeur;
    }
    fs.writeFileSync(manifestePath, JSON.stringify(manifeste), 'utf8');
}

async function checkAndInstallPack() {
    const librariesDir = path.join(takumaDir, 'libraries');
    const versionId = 'neoforge-21.1.228';
    const jsonPath = path.join(takumaDir, 'versions', versionId, `${versionId}.json`);
    const zipPath = path.join(takumaDir, 'gamefiles.zip');
    
    const localVersionPath = path.join(takumaDir, 'local_version.txt');

    let localVersion = "";
    if (fs.existsSync(localVersionPath)) {
        localVersion = fs.readFileSync(localVersionPath, 'utf8').trim();
    }

    let remoteVersion = localVersion || "1.0";
    try {
        mainWindow.webContents.send('game-status', "Vérification MAJ...");
        updateStartup('files', 'Vérification des fichiers', 'Recherche des mises à jour du jeu…');
        const response = await fetch("http://pack.takumauhc.fr/launcher/version.txt", { signal: AbortSignal.timeout(8000) });
        if (response.ok) {
            remoteVersion = (await response.text()).trim(); 
        }
    } catch (e) {
        console.log("Impossible de vérifier la version, on continue hors ligne.");
    }

    if (localVersion !== remoteVersion || !fs.existsSync(librariesDir) || !fs.existsSync(jsonPath)) {
        mainWindow.webContents.send('game-status', "Téléchargement...");
        updateStartup('files', 'Téléchargement des fichiers', 'Récupération des fichiers du jeu…');
        if (fs.existsSync(zipPath)) fs.unlinkSync(zipPath);

        const url = "http://pack.takumauhc.fr/launcher/gamefiles.zip"; 
        const dl = new DownloaderHelper(url, takumaDir, { fileName: 'gamefiles.zip' });

        await new Promise((resolve, reject) => {
            dl.on('end', resolve);
            dl.on('error', reject);
            dl.on('progress', (stats) => {
                const progress = Math.floor(stats.progress);
                mainWindow.webContents.send('game-status', `Téléchargement: ${progress}%`);
                updateStartup('files', 'Téléchargement des fichiers', 'Récupération des fichiers du jeu…', progress);
            });
            dl.start().catch(reject);
        });

        mainWindow.webContents.send('game-status', "Extraction...");
        updateStartup('files', 'Extraction des fichiers', 'Mise en place du jeu sur cet ordinateur…');
        const extraitDir = path.join(takumaDir, '.pack-extrait');
        try {
            if (fs.existsSync(extraitDir)) fs.rmSync(extraitDir, { recursive: true, force: true });
            await extract(zipPath, { dir: extraitDir });
            poserPack(extraitDir);
            fs.writeFileSync(localVersionPath, remoteVersion, 'utf8');
        } finally {
            if (fs.existsSync(zipPath)) fs.unlinkSync(zipPath);
            if (fs.existsSync(extraitDir)) fs.rmSync(extraitDir, { recursive: true, force: true });
        }
    }

}

function sha256File(filePath) {
    return new Promise((resolve, reject) => {
        const hash = crypto.createHash('sha256');
        const stream = fs.createReadStream(filePath);
        stream.on('error', reject);
        stream.on('data', chunk => hash.update(chunk));
        stream.on('end', () => resolve(hash.digest('hex')));
    });
}

function isTakumaBundlePath(relativePath) {
    return typeof relativePath === 'string'
        && /^(libraries|versions)\//.test(relativePath)
        && !relativePath.includes('\\') && !relativePath.includes(':')
        && !relativePath.split('/').some(part => part === '..' || part === '.');
}

async function validateInstalledTakuma(versionId, manifestPath, verifyHashes = true) {
    try {
        const manifest = JSON.parse(fs.readFileSync(manifestPath, 'utf8'));
        if (manifest.schemaVersion !== 1 || manifest.versionId !== versionId || !Array.isArray(manifest.files)) return false;
        const requiredPaths = [
            `versions/${versionId}/${versionId}.json`,
            'libraries/fr/takuma/takuma/21.1.228.1/takuma-21.1.228.1-universal.jar',
            'libraries/net/neoforged/fancymodloader/loader/4.0.42-takuma.1/loader-4.0.42-takuma.1.jar',
            'libraries/net/neoforged/fancymodloader/earlydisplay/4.0.42-takuma.1/earlydisplay-4.0.42-takuma.1.jar'
        ];
        if (!requiredPaths.every(required => manifest.files.some(file => file.path === required))) return false;
        const seen = new Set();
        for (const file of manifest.files) {
            if (!isTakumaBundlePath(file.path) || seen.has(file.path)
                || !Number.isSafeInteger(file.size) || file.size < 0
                || !/^[a-f0-9]{64}$/.test(file.sha256)) return false;
            seen.add(file.path);
            const installedPath = path.join(takumaDir, ...file.path.split('/'));
            const stat = fs.statSync(installedPath);
            if (!stat.isFile() || stat.size !== file.size) return false;
            if (verifyHashes && await sha256File(installedPath) !== file.sha256) return false;
        }
        const profile = JSON.parse(fs.readFileSync(path.join(takumaDir, 'versions', versionId, `${versionId}.json`), 'utf8'));
        return profile.id === versionId && ['loader', 'earlydisplay'].every(artifact =>
            profile.libraries.some(library => library.name === `net.neoforged.fancymodloader:${artifact}:4.0.42-takuma.1`));
    } catch {
        return false;
    }
}

async function installBundledTakuma() {
    const versionId = 'takuma-21.1.228.1';
    const bundleName = 'takuma-gamefiles-21.1.228.1.zip';
    const bundlePath = app.isPackaged
        ? path.join(process.resourcesPath, bundleName)
        : path.join(__dirname, 'ressource', bundleName);
    const manifestPath = path.join(takumaDir, 'takuma-bundle.json');
    const markerPath = path.join(takumaDir, 'takuma_loader_bundle.json');
    if (!fs.existsSync(bundlePath)) throw new Error(`Fichiers Takuma introuvables : ${bundlePath}`);
    mainWindow.webContents.send('game-status', 'Vérification du client Takuma...');
    updateStartup('files', 'Vérification de Takuma', 'Contrôle des fichiers du client…');
    const bundleSha256 = await sha256File(bundlePath);
    let installed = false;
    if (fs.existsSync(markerPath) && fs.existsSync(manifestPath)) {
        try {
            const marker = JSON.parse(fs.readFileSync(markerPath, 'utf8'));
            installed = marker.versionId === versionId && marker.bundleSha256 === bundleSha256
                && marker.manifestSha256 === await sha256File(manifestPath)
                && await validateInstalledTakuma(versionId, manifestPath, false);
        } catch {
            installed = false;
        }
    }

    if (!installed) {
        mainWindow.webContents.send('game-status', 'Installation de Takuma...');
        updateStartup('files', 'Mise à jour de Takuma', 'Installation des nouveaux fichiers du client…');
        await extract(bundlePath, {
            dir: takumaDir,
            onEntry(entry) {
                if (entry.fileName !== 'takuma-bundle.json' && !isTakumaBundlePath(entry.fileName)) {
                    throw new Error(`Fichier inattendu dans le paquet Takuma : ${entry.fileName}`);
                }
            }
        });
        if (!await validateInstalledTakuma(versionId, manifestPath)) {
            throw new Error('Le paquet Takuma est incomplet ou endommagé. Réinstallez la dernière version du launcher.');
        }
        fs.writeFileSync(markerPath, JSON.stringify({
            versionId, bundleSha256, manifestSha256: await sha256File(manifestPath)
        }), 'utf8');
    }

    const modsDir = path.join(takumaDir, 'mods');
    if (fs.existsSync(modsDir)) {
        const oldFiles = [
            'takumaclient-1.0-SNAPSHOT.jar',
            'mcef-neoforge-2.1.6-1.21.1.jar',
            'geckolib-neoforge-1.21.1-4.8.4.jar'
        ];
        for (const fileName of oldFiles) {
            const source = path.join(modsDir, fileName);
            if (!fs.existsSync(source)) continue;
            const archiveDir = path.join(takumaDir, 'legacy-mods');
            fs.mkdirSync(archiveDir, { recursive: true });
            let destination = path.join(archiveDir, fileName);
            let suffix = 1;
            while (fs.existsSync(destination)) destination = path.join(archiveDir, `${suffix++}-${fileName}`);
            fs.renameSync(source, destination);
        }
    }
}

// --- GESTION JAVA ---
async function downloadAndExtractJava() {
    return new Promise((resolve, reject) => {
        if (!fs.existsSync(runtimeDir)) fs.mkdirSync(runtimeDir, { recursive: true });
        function findJava(dir) {
            const items = fs.readdirSync(dir, { withFileTypes: true });
            for (const item of items) {
                if (item.isDirectory()) {
                    const exe = path.join(dir, item.name, 'bin', 'java.exe');
                    if (fs.existsSync(exe)) return exe;
                }
            }
            return null;
        }
        const existing = findJava(runtimeDir);
        if (existing) return resolve(existing);

        mainWindow.webContents.send('game-status', "Téléchargement Java...");
        updateStartup('java', 'Téléchargement de Java', 'Préparation du moteur nécessaire à Minecraft…');
        const javaUrl = 'https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jre/hotspot/normal/eclipse?project=jdk';
        const dl = new DownloaderHelper(javaUrl, runtimeDir, { fileName: 'java21.zip' });
        dl.on('progress', stats => updateStartup('java', 'Téléchargement de Java', 'Préparation du moteur nécessaire à Minecraft…', Math.floor(stats.progress)));
        dl.on('end', async () => {
            try {
                updateStartup('java', 'Installation de Java', 'Extraction du moteur du jeu…');
                await extract(path.join(runtimeDir, 'java21.zip'), { dir: runtimeDir });
                fs.unlinkSync(path.join(runtimeDir, 'java21.zip'));
                const java = findJava(runtimeDir);
                if (!java) throw new Error('Java 21 est introuvable après extraction.');
                resolve(java);
            } catch (error) { reject(error); }
        });
        dl.on('error', reject);
        dl.start().catch(reject);
    });
}

function nukeEarlyDisplay(versionId) {
    const p = path.join(takumaDir, 'versions', versionId, `${versionId}.json`);
    if (fs.existsSync(p)) {
        try {
            let j = JSON.parse(fs.readFileSync(p, 'utf8'));
            const initial = j.libraries.length;
            j.libraries = j.libraries.filter(l => !l.name.includes('earlydisplay'));
            if (j.libraries.length < initial) fs.writeFileSync(p, JSON.stringify(j, null, 2), 'utf8');
        } catch (e) {}
    }
}


function hideNeoForgeEarlyWindow() {
    const script = path.join(takumaDir, '_hfw.ps1');
    const ps = `
$ErrorActionPreference = 'SilentlyContinue'
Add-Type -MemberDefinition @"
[DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr h, int n);
[DllImport("user32.dll")] public static extern IntPtr GetWindow(IntPtr h, uint c);
[DllImport("user32.dll")] public static extern IntPtr GetDesktopWindow();
[DllImport("user32.dll")] public static extern int GetWindowText(IntPtr h, System.Text.StringBuilder s, int l);
[DllImport("user32.dll")] public static extern bool IsWindowVisible(IntPtr h);
[DllImport("user32.dll")] public static extern uint GetWindowThreadProcessId(IntPtr hwnd, out uint pid);
"@ -Name 'Win32' -Namespace 'NF'
$start = Get-Date
$end = $start.AddSeconds(30)
$GW_CHILD = [uint32]5
$GW_NEXT  = [uint32]2
while ((Get-Date) -lt $end) {
    $elapsed = ((Get-Date) - $start).TotalSeconds
    $javaPids = (Get-Process javaw -EA SilentlyContinue).Id
    if ($javaPids) {
        $h = [NF.Win32]::GetWindow([NF.Win32]::GetDesktopWindow(), $GW_CHILD)
        while ($h -ne [IntPtr]::Zero) {
            if ([NF.Win32]::IsWindowVisible($h)) {
                [uint32]$wpid = 0
                [NF.Win32]::GetWindowThreadProcessId($h, [ref]$wpid) | Out-Null
                if ($javaPids -contains $wpid) {
                    $sb = New-Object System.Text.StringBuilder 512
                    [NF.Win32]::GetWindowText($h, $sb, 512) | Out-Null
                    $title = $sb.ToString()
                    if ($title -match 'NeoForge' -or ($elapsed -lt 15 -and $title.Length -eq 0)) {
                        [NF.Win32]::ShowWindow($h, 0) | Out-Null
                    }
                }
            }
            $h = [NF.Win32]::GetWindow($h, $GW_NEXT)
        }
    }
    Start-Sleep -Milliseconds 100
}
`.trim();
    fs.writeFileSync(script, ps, 'utf8');
    exec(`powershell -NonInteractive -WindowStyle Hidden -ExecutionPolicy Bypass -File "${script}"`, () => {
        try { if (fs.existsSync(script)) fs.unlinkSync(script); } catch {}
    });
}

// Le plein écran du launcher fait foi. La fenêtre du jeu est celle de l'écran de chargement de NeoForge,
// qui ignore --fullscreen : Minecraft ne regarde que la ligne « fullscreen » d'options.txt.
function appliquerPleinEcran(pleinEcran) {
    const optionsPath = path.join(takumaDir, 'options.txt');
    const ligne = `fullscreen:${pleinEcran ? 'true' : 'false'}`;
    try {
        if (!fs.existsSync(optionsPath)) { fs.writeFileSync(optionsPath, ligne + '\n', 'utf8'); return; }
        const lignes = fs.readFileSync(optionsPath, 'utf8').split(/\r?\n/);
        const i = lignes.findIndex((l) => l.startsWith('fullscreen:'));
        if (i >= 0) lignes[i] = ligne; else lignes.splice(lignes[lignes.length - 1] === '' ? lignes.length - 1 : lignes.length, 0, ligne);
        fs.writeFileSync(optionsPath, lignes.join('\n'), 'utf8');
    } catch (error) {
        console.error('Impossible d’appliquer le plein écran :', error.message);
    }
}

function getNeoForgeJvmArgs(versionId, libDir) {
    const sep = process.platform === 'win32' ? ';' : ':';
    const p = path.join(takumaDir, 'versions', versionId, `${versionId}.json`);
    if (!fs.existsSync(p)) return [];
    let j = JSON.parse(fs.readFileSync(p, 'utf8'));
    const raw = j?.arguments?.jvm;
    const resolve = (s) => s.replace(/\$\{library_directory\}/g, libDir).replace(/\$\{classpath_separator\}/g, sep).replace(/\$\{version_name\}/g, versionId);
    const res = [];
    if (raw) {
        for (const arg of raw) {
            if (typeof arg === 'string') res.push(resolve(arg));
            else if (arg?.value) {
                const vals = Array.isArray(arg.value) ? arg.value : [arg.value];
                vals.forEach(v => { if (typeof v === 'string') res.push(resolve(v)); });
            }
        }
    }
    return res;
}

// --- IPC : LANCEMENT ---
ipcMain.on('launch-game', (_event, profile) => launchGame(profileOf(profile)));

// Le bouton « Mettre à jour » : installe la nouvelle version du launcher (il redémarre tout seul)…
ipcMain.on('install-update', () => {
    if (!majLauncherPrete || launchingGame) return;
    sendLauncherUpdate('installing', 'Installation de la mise à jour et redémarrage…');
    autoUpdater.quitAndInstall(true, true);
});

/** Le pack du serveur (mods, nouveau mode…) est-il plus récent que celui installé ? */
async function packEnRetard() {
    let locale = '';
    try { locale = fs.readFileSync(path.join(takumaDir, 'local_version.txt'), 'utf8').trim(); } catch { locale = ''; }
    try {
        const reponse = await fetch('http://pack.takumauhc.fr/launcher/version.txt', { signal: AbortSignal.timeout(8000) });
        if (!reponse.ok) return false;
        return (await reponse.text()).trim() !== locale;
    } catch {
        return false;
    }
}

ipcMain.handle('check-updates', async () => ({
    launcher: majLauncherPrete ? 'ready' : majLauncherEnCours ? 'downloading' : null,
    pack: await packEnRetard()
}));

// … ou télécharge le nouveau pack sans lancer le jeu.
ipcMain.on('update-pack', async () => {
    if (launchingGame) return;
    launchingGame = true;
    try {
        await checkAndInstallPack();
        await installBundledTakuma();
        notifyLauncher('pack-updated');
    } catch (error) {
        console.error('❌ Mise à jour du jeu impossible :', error.message);
        notifyLauncher('pack-update-error', error.message || 'La mise à jour n’a pas pu aboutir.');
    } finally {
        launchingGame = false;
    }
});
async function launchGame(profile = 'uhc') {
    if (!minecraftToken || launchingGame || accounts.busy || majLauncherEnCours) return;
    launchingGame = true;
    const attempt = ++startupAttempt;
    const isBackrooms = profile === 'backrooms';
    updateStartup('files', 'Préparation du lancement', 'Vérification des fichiers nécessaires au jeu…');
    try {
        if (!isBackrooms) {
            await checkAndInstallPack();
            await installBundledTakuma();
        }
        updateStartup('java', 'Préparation de Java', 'Recherche du moteur du jeu sur cet ordinateur…');
        const javaPath = await downloadAndExtractJava();
        if (htmlStartupEnabled && !isBackrooms) await startStartupRenderer();

        const userSettings = getSettings();
        let opts;
        if (isBackrooms) {
            opts = await backrooms.prepare({
                authorization: minecraftToken.mclc(),
                javaPath,
                settings: userSettings,
                sharedAssets: path.join(takumaDir, 'assets')
            });
            notifyLauncher('game-status', "Lancement du jeu...");
            updateStartup('minecraft', 'Démarrage des Backrooms', 'Minecraft charge Fabric et les mods de l’event…');
        } else {
            notifyLauncher('game-status', "Lancement du jeu...");
            updateStartup('minecraft', 'Démarrage de Minecraft', 'Takuma charge ses modules et prépare le menu…');

            const versionId = 'takuma-21.1.228.1';
            const libDir = path.join(takumaDir, 'libraries');
            const neoForgeArgs = getNeoForgeJvmArgs(versionId, libDir);
            const extraOpens = ['--add-opens=java.base/java.lang=ALL-UNNAMED', '--add-opens=java.base/java.lang.reflect=ALL-UNNAMED', '--add-opens=java.base/java.lang.invoke=ALL-UNNAMED', '--add-opens=java.base/java.util=ALL-UNNAMED', '--add-opens=java.base/java.util.jar=ALL-UNNAMED', '--add-opens=java.base/java.io=ALL-UNNAMED', '--add-opens=java.base/java.net=ALL-UNNAMED', '--add-opens=java.base/java.nio=ALL-UNNAMED', '--add-exports=java.base/sun.security.util=ALL-UNNAMED'];
            const takumaProps = ['-Djna.boot.library.path=.', '-DmergeModules=jna-5.14.0.jar,jna-platform-5.14.0.jar',
                ...(htmlStartupEnabled ? ['-Dtakuma.htmlStartupScreen=true', `-Dtakuma.htmlStartupFrame=${startupFramePath}`,
                    `-Dtakuma.htmlStartupStatus=${startupStatusPath}`] : []), `-Djdk.net.unixdomain.tmpdir=${takumaDir}`];

            appliquerPleinEcran(userSettings.fullscreen);

            opts = {
                authorization: minecraftToken.mclc(),
                root: takumaDir,
                version: { number: '1.21.1', type: 'release', custom: versionId },
                memory: { max: `${userSettings.ram}G`, min: '2G' },
                window: { width: userSettings.width, height: userSettings.height, fullscreen: userSettings.fullscreen },
                javaPath,
                customArgs: [...takumaProps, ...neoForgeArgs, ...extraOpens],
                // L'écran de chargement s'ouvre agrandi quand le jeu passera en plein écran.
                customLaunchArgs: userSettings.fullscreen ? ['--earlywindow.maximized'] : [],
            };
        }
        const launcher = new Client();

        launcher.on('debug', (e) => {
            if (String(e).startsWith('[MCLC]: Launching with arguments ')) {
                console.log('[MC] Arguments de lancement préparés.');
            } else {
                console.log('[MC]', e);
            }
        });
        if (htmlStartupEnabled) launcher.on('arguments', () => startStartupAnimation());
        launcher.on('progress', progress => {
            if (progress.type === 'assets' && progress.total && progress.task % 250 === 0 && mainWindow && !mainWindow.isDestroyed()) {
                mainWindow.webContents.send('game-status', `Vérification des ressources : ${Math.floor(progress.task * 100 / progress.total)}%`);
            }
        });

        let ready = false;
        let readinessBuffer = '';
        launcher.once('data', () => {
            fs.writeFileSync(lockPath, 'running');
        });
        launcher.on('data', (e) => {
            const output = String(e);
            process.stdout.write(output);
            if (ready) return;
            readinessBuffer = (readinessBuffer + output).slice(-4096);
            if (isBackrooms ? backrooms.isReady(readinessBuffer) : readinessBuffer.includes('[Takuma] CLIENT_READY')) {
                ready = true;
                updateStartup('ready', 'Prêt à jouer', isBackrooms ? 'Tu es dedans. Reste avec ton escouade.' :'Le menu Takuma est chargé. Bon jeu !', 100);
                if (mainWindow && !mainWindow.isDestroyed()) mainWindow.webContents.send('game-status', 'Jeu lancé');
                setTimeout(() => { if (attempt === startupAttempt) closeStartupWindow(); }, 650);
            }
        });

        launcher.on('close', () => {
            if (fs.existsSync(lockPath)) fs.unlinkSync(lockPath);
            if (attempt === startupAttempt) {
                const closingGameId = ownedGameId;
                ownedGameId = null;
                launchingGame = false;
                closeStartupWindow();
                notifyLauncher('game-closed');
                let nextAccount = null;
                try { nextAccount = accounts.onGameExit(closingGameId); }
                catch (_) { console.error('[Takuma] Impossible d’activer le compte demandé.'); }
                if (nextAccount && !quittingLauncher) {
                    minecraftToken = nextAccount;
                    notifyLauncher('login-success', minecraftToken.mclc().name);
                    launchGame(profile);
                } else if (mainWindow && !mainWindow.isDestroyed()) mainWindow.show();
            }
        });

        const gameProcess = await launcher.launch(opts);
        if (!gameProcess) throw new Error('Minecraft n’a pas pu démarrer. Consulte le journal du launcher.');
        if (attempt === startupAttempt && launchingGame && gameProcess.exitCode === null) {
            ownedGameId = `${attempt}:${gameProcess.pid}`;
        }

    } catch (error) { 
        console.error('❌ Erreur :', error.message);
        updateStartup('error', 'Le lancement a échoué', error.message || 'Une erreur est survenue. Réessaie depuis le launcher.');
        if (mainWindow && !mainWindow.isDestroyed()) mainWindow.webContents.send('game-status', "ERREUR LANCEMENT");
        setTimeout(() => {
            if (attempt !== startupAttempt) return;
            launchingGame = false;
            ownedGameId = null;
            closeStartupWindow();
            if (mainWindow && !mainWindow.isDestroyed()) mainWindow.webContents.send('game-closed');
        }, 3000);
    }
}
