// Profil « Backrooms » : Minecraft 1.20.1 avec Fabric, dans un dossier de jeu séparé du profil UHC.
// Rien ici ne touche à .takuma (profil UHC, chargeur Takuma, comptes et réglages).
const path = require('path');
const fs = require('fs');
const crypto = require('crypto');
const extract = require('extract-zip');
const { DownloaderHelper } = require('node-downloader-helper');

const MC_VERSION = '1.20.1';
// Le pack de l'event (mods + configs). Tant que rien n'est déposé ici, le launcher utilise
// le pack local ressource/backrooms-pack.zip s'il existe (tests), sinon il prévient le joueur.
const PACK_BASE = 'http://pack.takumauhc.fr/backrooms/';
const PACK_ZIP = 'backrooms-pack.zip';
const READY = /Sound engine started|Created: \d+x\d+x\d+ minecraft:textures\/atlas/;

function sha1File(file) {
    return crypto.createHash('sha1').update(fs.readFileSync(file)).digest('hex');
}

function listFiles(dir, rel = '') {
    const out = [];
    for (const entry of fs.readdirSync(path.join(dir, rel), { withFileTypes: true })) {
        const p = rel ? `${rel}/${entry.name}` : entry.name;
        if (entry.isDirectory()) out.push(...listFiles(dir, p));
        else out.push(p);
    }
    return out;
}

function createBackroomsProfile({ userData, appDir, resourcesPath, isPackaged, status, startup }) {
    const dir = path.join(userData, '.takuma-backrooms');
    const manifestPath = path.join(dir, 'backrooms-pack.json');
    const versionPath = path.join(dir, 'backrooms_version.txt');
    const bundledPack = isPackaged ? path.join(resourcesPath, PACK_ZIP) : path.join(appDir, 'ressource', PACK_ZIP);
    fs.mkdirSync(dir, { recursive: true });

    async function getJson(url, timeout = 10000) {
        const response = await fetch(url, { signal: AbortSignal.timeout(timeout) });
        if (!response.ok) throw new Error(`${url} : ${response.status}`);
        return response.json();
    }

    /** Installe le profil Fabric 1.20.1 (dernier chargeur stable) et renvoie son identifiant. */
    async function installFabric() {
        status('Préparation de Fabric…');
        startup('files', 'Préparation des Backrooms', 'Installation de Fabric pour Minecraft 1.20.1…');
        const markerPath = path.join(dir, 'fabric_version.txt');
        let current = null;
        try { current = fs.readFileSync(markerPath, 'utf8').trim(); } catch { current = null; }
        const has = id => id && fs.existsSync(path.join(dir, 'versions', id, `${id}.json`));
        try {
            const loaders = await getJson(`https://meta.fabricmc.net/v2/versions/loader/${MC_VERSION}`);
            const loader = (loaders.find(l => l.loader && l.loader.stable) || loaders[0]).loader.version;
            const id = `fabric-loader-${loader}-${MC_VERSION}`;
            if (!has(id)) {
                const profile = await getJson(`https://meta.fabricmc.net/v2/versions/loader/${MC_VERSION}/${loader}/profile/json`, 15000);
                const target = path.join(dir, 'versions', id, `${id}.json`);
                fs.mkdirSync(path.dirname(target), { recursive: true });
                fs.writeFileSync(target, JSON.stringify(profile, null, 2), 'utf8');
            }
            fs.writeFileSync(markerPath, id, 'utf8');
            return id;
        } catch (error) {
            if (has(current)) return current; // hors ligne : on garde la dernière version installée
            throw new Error('Impossible de préparer Fabric. Vérifie ta connexion et réessaie.');
        }
    }

    function hasMods() {
        try { return fs.readdirSync(path.join(dir, 'mods')).some(name => name.endsWith('.jar')); } catch { return false; }
    }

    // Pose le pack extrait sans toucher à ce que le joueur a ajouté lui-même.
    function placePack(extracted) {
        let previous = {};
        try { previous = JSON.parse(fs.readFileSync(manifestPath, 'utf8')); } catch { previous = {}; }
        const files = listFiles(extracted);
        const inPack = new Set(files);
        for (const p of Object.keys(previous)) {
            if (p.startsWith('mods/') && !inPack.has(p)) fs.rmSync(path.join(dir, p), { force: true });
        }
        const manifest = {};
        for (const p of files) {
            const source = path.join(extracted, p);
            const target = path.join(dir, p);
            const isConfig = p.startsWith('config/');
            const hash = sha1File(source);
            // Une config déjà modifiée par le joueur reste la sienne.
            if (isConfig && fs.existsSync(target) && previous[p] && sha1File(target) !== previous[p]) { manifest[p] = previous[p]; continue; }
            fs.mkdirSync(path.dirname(target), { recursive: true });
            fs.rmSync(target, { force: true });
            fs.copyFileSync(source, target);
            manifest[p] = hash;
        }
        fs.writeFileSync(manifestPath, JSON.stringify(manifest), 'utf8');
    }

    async function download(url, fileName) {
        const dl = new DownloaderHelper(url, dir, { fileName, override: true });
        await new Promise((resolve, reject) => {
            dl.on('end', resolve);
            dl.on('error', reject);
            dl.on('progress', stats => {
                const progress = Math.floor(stats.progress);
                status(`Téléchargement: ${progress}%`);
                startup('files', 'Téléchargement du pack Backrooms', 'Récupération des mods de l’event…', progress);
            });
            dl.start().catch(reject);
        });
        return path.join(dir, fileName);
    }

    /** Met en place les mods de l'event : pack du serveur, sinon pack local, sinon ce qui est déjà installé. */
    async function installPack() {
        status('Vérification du pack…');
        let local = '';
        try { local = fs.readFileSync(versionPath, 'utf8').trim(); } catch { local = ''; }
        let remote = null;
        try {
            const response = await fetch(PACK_BASE + 'version.txt', { signal: AbortSignal.timeout(8000) });
            if (response.ok) remote = (await response.text()).trim() || null;
        } catch { remote = null; }

        let zip = null, version = null, temporary = false;
        if (remote) {
            if (remote !== local || !hasMods()) { zip = await download(PACK_BASE + 'gamefiles.zip', 'backrooms-gamefiles.zip'); version = remote; temporary = true; }
        } else if (fs.existsSync(bundledPack)) {
            const v = 'local-' + sha1File(bundledPack).slice(0, 12);
            if (v !== local || !hasMods()) { zip = bundledPack; version = v; }
        }
        if (!zip) {
            if (hasMods()) return;
            throw new Error('Le pack Backrooms n’est pas encore disponible. Il ouvrira avec l’event.');
        }
        status('Extraction...');
        startup('files', 'Installation du pack Backrooms', 'Mise en place des mods de l’event…');
        const extracted = path.join(dir, '.pack-extrait');
        try {
            fs.rmSync(extracted, { recursive: true, force: true });
            await extract(zip, { dir: extracted });
            placePack(extracted);
            fs.writeFileSync(versionPath, version, 'utf8');
        } finally {
            fs.rmSync(extracted, { recursive: true, force: true });
            if (temporary) fs.rmSync(zip, { force: true });
        }
    }

    /** Le profil est prêt : Fabric installé et mods posés. Renvoie les options de minecraft-launcher-core. */
    async function prepare({ authorization, javaPath, settings, sharedAssets }) {
        const versionId = await installFabric();
        await installPack();
        applyFullscreen(settings.fullscreen);
        ensureVeilPack();
        return {
            authorization,
            root: dir,
            version: { number: MC_VERSION, type: 'release', custom: versionId },
            memory: { max: `${settings.ram}G`, min: '2G' },
            window: { width: settings.width, height: settings.height, fullscreen: settings.fullscreen },
            javaPath,
            // Les ressources du jeu (sons, textures vanilla) sont partagées avec le profil UHC.
            overrides: { assetRoot: sharedAssets },
            customArgs: ['-Dfabric.log.disableAnsi=true']
        };
    }

    // Le mod Backrooms a besoin du pack « veil:deferred » dès le premier chargement, sinon ses shaders
    // échouent (Veil ne l'active lui-même qu'après un premier démarrage).
    function ensureVeilPack() {
        const optionsPath = path.join(dir, 'options.txt');
        try {
            const lines = fs.existsSync(optionsPath) ? fs.readFileSync(optionsPath, 'utf8').split(/\r?\n/) : [];
            const i = lines.findIndex(l => l.startsWith('resourcePacks:'));
            if (i >= 0 && lines[i].includes('"veil:deferred"')) return;
            let packs = ['vanilla', 'fabric'];
            if (i >= 0) { try { packs = JSON.parse(lines[i].slice('resourcePacks:'.length)); } catch { /* valeur illisible : on repart des packs de base */ } }
            if (!packs.includes('veil:deferred')) packs.push('veil:deferred');
            const line = 'resourcePacks:' + JSON.stringify(packs);
            if (i >= 0) lines[i] = line; else lines.unshift(line);
            fs.writeFileSync(optionsPath, lines.filter((l, n) => l !== '' || n < lines.length - 1).join('\n') + '\n', 'utf8');
        } catch (error) {
            console.error('Impossible d’activer le pack Veil (Backrooms) :', error.message);
        }
    }

    function applyFullscreen(fullscreen) {
        const optionsPath = path.join(dir, 'options.txt');
        const line = `fullscreen:${fullscreen ? 'true' : 'false'}`;
        try {
            if (!fs.existsSync(optionsPath)) { fs.writeFileSync(optionsPath, line + '\n', 'utf8'); return; }
            const lines = fs.readFileSync(optionsPath, 'utf8').split(/\r?\n/);
            const i = lines.findIndex(l => l.startsWith('fullscreen:'));
            if (i >= 0) lines[i] = line; else lines.splice(lines.length - (lines[lines.length - 1] === '' ? 1 : 0), 0, line);
            fs.writeFileSync(optionsPath, lines.join('\n'), 'utf8');
        } catch (error) {
            console.error('Impossible d’appliquer le plein écran (Backrooms) :', error.message);
        }
    }

    return { dir, prepare, installFabric, installPack, isReady: text => READY.test(text) };
}

module.exports = { createBackroomsProfile, MC_VERSION };
