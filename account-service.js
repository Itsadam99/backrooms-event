'use strict';

const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const http = require('node:http');

class AccountError extends Error {
    constructor(message, status = 400) { super(message); this.status = status; }
}

function atomicJson(file, value) {
    const temporary = `${file}.${crypto.randomUUID()}.tmp`;
    try {
        fs.writeFileSync(temporary, JSON.stringify(value), { flag: 'wx', mode: 0o600 });
        fs.renameSync(temporary, file);
    } finally {
        if (fs.existsSync(temporary)) fs.unlinkSync(temporary);
    }
}

function publicProfile(minecraft) {
    const profile = minecraft.profile;
    const id = String(profile?.id || '').replaceAll('-', '').toLowerCase();
    if (minecraft.isDemo() || !/^[0-9a-f]{32}$/.test(id) || !/^[A-Za-z0-9_]{1,16}$/.test(profile?.name || '')) {
        throw new AccountError('Ce compte ne possède pas de profil Minecraft Java utilisable.');
    }
    const skin = profile.skins?.find(item => item.state === 'ACTIVE')?.url || '';
    let skinTexture = '';
    try {
        const url = new URL(skin);
        if (['http:', 'https:'].includes(url.protocol) && url.hostname === 'textures.minecraft.net'
            && !url.username && !url.password && !url.port && /^\/texture\/[0-9a-f]+$/i.test(url.pathname)) {
            url.protocol = 'https:';
            skinTexture = url.href;
        }
    } catch (_) { /* Minecraft's default skin will be used. */ }
    return { id, name: profile.name, skinTexture };
}

class AccountVault {
    constructor(directory, safeStorage) {
        this.file = path.join(directory, 'accounts-v1.json');
        this.legacyFile = path.join(directory, 'user_account.json');
        this.safeStorage = safeStorage;
    }

    read() {
        if (!fs.existsSync(this.file)) return { version: 1, activeId: null, accounts: [] };
        try {
            const data = JSON.parse(fs.readFileSync(this.file, 'utf8'));
            if (data.version !== 1 || !Array.isArray(data.accounts) || data.accounts.length > 100) throw new Error();
            return data;
        } catch (_) { throw new AccountError('La liste des comptes ne peut pas être lue.', 500); }
    }

    ensureEncryption() {
        if (!this.safeStorage.isEncryptionAvailable()
            || this.safeStorage.getSelectedStorageBackend?.() === 'basic_text') {
            throw new AccountError('Le stockage sécurisé des comptes est indisponible.', 503);
        }
    }

    save(minecraft, microsoftToken, activate = false) {
        this.ensureEncryption();
        const profile = publicProfile(minecraft);
        const data = this.read();
        const encrypted = this.safeStorage.encryptString(JSON.stringify(microsoftToken)).toString('base64');
        const entry = { ...profile, encrypted };
        const index = data.accounts.findIndex(account => account.id === profile.id);
        if (index < 0) {
            if (data.accounts.length >= 100) throw new AccountError('La liste des comptes est pleine.');
            data.accounts.push(entry);
        } else data.accounts[index] = entry;
        if (activate) data.activeId = profile.id;
        atomicJson(this.file, data);
        return profile;
    }

    token(id) {
        this.ensureEncryption();
        const entry = this.read().accounts.find(account => account.id === id);
        if (!entry) throw new AccountError('Ce compte n’est plus enregistré.', 404);
        try { return JSON.parse(this.safeStorage.decryptString(Buffer.from(entry.encrypted, 'base64'))); }
        catch (_) { throw new AccountError('Reconnectez ce compte avec « Ajouter un compte ».', 401); }
    }

    activate(id) {
        const data = this.read();
        if (id !== null && !data.accounts.some(account => account.id === id)) throw new AccountError('Compte introuvable.', 404);
        data.activeId = id;
        atomicJson(this.file, data);
    }

    forget(id) {
        const data = this.read();
        data.accounts = data.accounts.filter(account => account.id !== id);
        if (data.activeId === id) data.activeId = null;
        atomicJson(this.file, data);
        if (fs.existsSync(this.legacyFile)) fs.unlinkSync(this.legacyFile);
    }

    publicAccounts() {
        return this.read().accounts.map(({ id, name, skinTexture }) => ({ id, name, skinTexture }));
    }
}

class AccountService {
    constructor({ directory, safeStorage, Auth, getCurrentId, getGameId, authTimeouts = {} }) {
        this.vault = new AccountVault(directory, safeStorage);
        this.Auth = Auth;
        this.getCurrentId = getCurrentId;
        this.getGameId = getGameId;
        this.descriptor = path.join(directory, '.takuma-accounts-bridge.json');
        this.secret = crypto.randomBytes(32).toString('hex');
        this.busy = false;
        this.pending = null;
        // Finish before the game's 45 s refresh / 180 s interactive deadlines.
        this.authTimeouts = { refresh: 40_000, interactive: 165_000, ...authTimeouts };
        this.activeAuth = null;
    }

    async authenticate({ id, interactive = false, activate = false, legacy = false } = {}) {
        if (this.pending?.expires < Date.now()) this.pending = null;
        if (this.pending) throw new AccountError('Le changement de compte est en cours. Patientez.', 409);
        if (this.busy) throw new AccountError('Une connexion Microsoft est déjà en cours.', 409);
        this.busy = true;
        const operation = { cancelled: false };
        this.activeAuth = operation;
        let deadline;
        const timeout = new Promise((_, reject) => {
            operation.cancel = () => {
                operation.cancelled = true;
                reject(new AccountError('La connexion Microsoft a expiré. Fermez la fenêtre de connexion puis réessayez.', 504));
            };
            deadline = setTimeout(operation.cancel, interactive ? this.authTimeouts.interactive : this.authTimeouts.refresh);
        });
        const ensureActive = () => {
            if (operation.cancelled || this.activeAuth !== operation) {
                throw new AccountError('Cette connexion Microsoft a expiré. Réessayez.', 504);
            }
        };
        try {
            const authenticate = async () => {
                this.vault.ensureEncryption();
                const auth = new this.Auth('select_account');
                let saved;
                if (legacy) {
                    saved = JSON.parse(fs.readFileSync(this.vault.legacyFile, 'utf8'));
                    saved = saved.msToken || saved;
                } else if (!interactive) saved = this.vault.token(id);
                const xbox = interactive ? await auth.launch('electron') : await auth.refresh(saved);
                ensureActive();
                const minecraft = await xbox.getMinecraft();
                ensureActive();
                const profile = publicProfile(minecraft);
                if (id && profile.id !== id) throw new AccountError('Le compte retourné ne correspond pas au compte demandé.', 401);
                if (!xbox.msToken) throw new AccountError('Microsoft n’a pas fourni de session renouvelable.', 401);
                this.vault.save(minecraft, xbox.msToken, activate);
                if (legacy && fs.existsSync(this.vault.legacyFile)) fs.unlinkSync(this.vault.legacyFile);
                return minecraft;
            };
            // MSMC cannot cancel every pending OAuth request. The guards above
            // prevent late results from writing credentials or selecting accounts.
            return await Promise.race([authenticate(), timeout]);
        } catch (error) {
            if (error instanceof AccountError) throw error;
            // Authentication library errors may contain tokens or response bodies.
            throw new AccountError('Connexion Microsoft annulée ou impossible. Réessayez.', 401);
        } finally {
            clearTimeout(deadline);
            if (this.activeAuth === operation) { this.activeAuth = null; this.busy = false; }
        }
    }

    async autoLogin() {
        const active = this.vault.read().activeId;
        if (active) return this.authenticate({ id: active, activate: true });
        if (fs.existsSync(this.vault.legacyFile)) return this.authenticate({ legacy: true, activate: true });
        return null;
    }

    list() { return { accounts: this.vault.publicAccounts(), activeId: this.getCurrentId(), canSwitch: !!this.getGameId() }; }

    async prepareSwitch(id) {
        const gameId = this.getGameId();
        if (!gameId) throw new AccountError('Relancez Minecraft depuis ce launcher pour changer de compte.', 409);
        if (this.pending?.expires < Date.now()) this.pending = null;
        if (this.pending) throw new AccountError('Un changement de compte est déjà en cours.', 409);
        if (id === this.getCurrentId()) return { restart: false };
        const token = await this.authenticate({ id });
        if (gameId !== this.getGameId()) throw new AccountError('Le jeu s’est fermé. Relancez-le depuis le launcher.', 409);
        const pending = { gameId, token, id, expires: Date.now() + 60_000, delivered: false };
        this.pending = pending;
        return { restart: true, pending };
    }

    onGameExit(gameId) {
        const pending = this.pending;
        this.pending = null;
        if (!pending || !pending.delivered || pending.gameId !== gameId || pending.expires < Date.now()) return null;
        this.vault.activate(pending.id);
        return pending.token;
    }

    async start() {
        if (this.server) return;
        this.server = http.createServer(async (request, response) => {
            response.setHeader('Content-Type', 'application/json; charset=utf-8');
            response.setHeader('Cache-Control', 'no-store');
            response.setHeader('X-Content-Type-Options', 'nosniff');
            const reply = (status, data) => { if (!response.destroyed) { response.writeHead(status); response.end(JSON.stringify(data)); } };
            try {
                const supplied = Buffer.from(request.headers.authorization || '');
                const expected = Buffer.from('Bearer ' + this.secret);
                if (request.socket.remoteAddress !== '127.0.0.1' || request.headers.origin
                    || supplied.length !== expected.length || !crypto.timingSafeEqual(supplied, expected)) {
                    throw new AccountError('Accès refusé.', 403);
                }
                if (request.headers['transfer-encoding'] || Number(request.headers['content-length'] || 0) !== 0) {
                    throw new AccountError('Requête invalide.');
                }
                if (request.method === 'GET' && request.url === '/accounts') reply(200, this.list());
                else if (request.method === 'POST' && request.url === '/add') {
                    await this.authenticate({ interactive: true });
                    reply(200, this.list());
                } else if (request.method === 'POST' && /^\/switch\/[0-9a-f]{32}$/.test(request.url)) {
                    const result = await this.prepareSwitch(request.url.slice('/switch/'.length));
                    if (result.pending) {
                        response.once('finish', () => { result.pending.delivered = true; });
                        response.once('close', () => { if (!result.pending.delivered && this.pending === result.pending) this.pending = null; });
                    }
                    reply(200, { restart: result.restart });
                    if (response.destroyed && result.pending && !result.pending.delivered) this.pending = null;
                } else throw new AccountError('Action inconnue.', 404);
            } catch (error) {
                reply(error instanceof AccountError ? error.status : 500,
                    { error: error instanceof AccountError ? error.message : 'Cette action n’a pas pu aboutir. Réessayez.' });
            }
        });
        this.server.headersTimeout = 10_000;
        this.server.requestTimeout = 15_000;
        this.server.maxHeadersCount = 20;
        try {
            await new Promise((resolve, reject) => {
                this.server.once('error', reject);
                this.server.listen(0, '127.0.0.1', resolve);
            });
            atomicJson(this.descriptor, { port: this.server.address().port, token: this.secret });
        } catch (error) { await this.close(); throw error; }
    }

    async close() {
        this.activeAuth?.cancel();
        this.pending = null;
        if (fs.existsSync(this.descriptor)) {
            try {
                if (JSON.parse(fs.readFileSync(this.descriptor, 'utf8')).token === this.secret) fs.unlinkSync(this.descriptor);
            } catch (_) { /* Never remove another launcher's descriptor. */ }
        }
        if (this.server) {
            const server = this.server; this.server = null;
            await new Promise(resolve => { server.close(resolve); server.closeAllConnections?.(); });
        }
    }
}

module.exports = { AccountService, AccountVault, AccountError, publicProfile };
