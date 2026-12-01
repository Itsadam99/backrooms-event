const { execSync } = require('child_process');
const path = require('path');
const fs = require('fs');

const rootPkg = require('./package.json');
const version = rootPkg.version;

// Sync la version et le nom du .exe dans le package.json de l'installeur
const installerPkgPath = path.join(__dirname, 'installer', 'package.json');
const installerPkg = JSON.parse(fs.readFileSync(installerPkgPath, 'utf8'));

installerPkg.version = version;
installerPkg.build.extraResources[0].from = `../dist/Takuma Launcher Setup ${version}.exe`;

fs.writeFileSync(installerPkgPath, JSON.stringify(installerPkg, null, 2) + '\n');

const installerLockPath = path.join(__dirname, 'installer', 'package-lock.json');
const installerLock = JSON.parse(fs.readFileSync(installerLockPath, 'utf8'));
installerLock.version = version;
installerLock.packages[''].version = version;
fs.writeFileSync(installerLockPath, JSON.stringify(installerLock, null, 2) + '\n');

// Met aussi à jour la version affichée dans setup.html
const setupHtmlPath = path.join(__dirname, 'installer', 'setup.html');
let setupHtml = fs.readFileSync(setupHtmlPath, 'utf8');
setupHtml = setupHtml.replace(/VERSION [0-9A-Za-z.\-]+/, `VERSION ${version}`); // toute la version, suffixe compris
fs.writeFileSync(setupHtmlPath, setupHtml);

console.log(`\n📦 Build de l'installeur HTML (v${version})...`);

execSync('npx electron-builder --win', {
    cwd: path.join(__dirname, 'installer'),
    stdio: 'inherit'
});

console.log(`\n✅ Terminé ! Fichiers prêts :`);
console.log(`   → dist/Takuma Launcher Setup ${version}.exe  (mise à jour auto des anciens)`);
console.log(`   → installer/dist/Takuma Launcher Setup ${version}.exe   (installeur HTML pour les nouveaux)`);
