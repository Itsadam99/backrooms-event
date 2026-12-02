// Construit Guide-Takuma-Backrooms.html (fichier unique) à partir de dist/.
// Usage : node takuma-arena/tools/build-standalone.mjs
import {readFileSync, writeFileSync} from 'node:fs';
import {dirname, join} from 'node:path';
import {fileURLToPath} from 'node:url';
const dist = join(dirname(fileURLToPath(import.meta.url)), '..', 'dist');
const out = join(dist, '..', '..', 'Guide-Takuma-Backrooms.html');
const read = f => readFileSync(join(dist, f), 'utf8');
const mime = {jpg:'image/jpeg', svg:'image/svg+xml', png:'image/png', webp:'image/webp'};
const inline = text => text.replace(/(['"(])([\w-]+\.(jpg|png|webp|svg))(?=['")])/g, (m, q, f, ext) => {
  try { return q + 'data:' + mime[ext] + ';base64,' + readFileSync(join(dist, f)).toString('base64'); } catch { return m; }
});
let html = read('index.html');
html = html.replace(/(<link rel="icon" href=")([^"]+)/, (m, a, f) => a + inline('"' + f + '"').slice(1, -1));
html = html.replace(/<link rel="stylesheet" href="style.css">/, () => '<style>' + inline(read('style.css')) + '</style>');
html = html.replace(/\s*<script src="content.js" defer><\/script><script src="app.js" defer><\/script>/, '');
html = html.replace('</body>', () => '<script>' + inline(read('content.js')) + '\n' + inline(read('app.js')) + '</script></body>');
writeFileSync(out, html);
console.log('OK', out, Math.round(html.length / 1024) + ' Ko');
