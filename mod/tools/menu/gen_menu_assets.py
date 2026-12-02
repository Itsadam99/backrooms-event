# Ressources du nouveau menu (direction validée) : logo + halo, vignettage, grain doux, lignes de balayage,
# ombre portée en 9 tranches, lueur des néons, icônes des modules, vidéo du Level 0.
import json, math, os, shutil, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT, SCRATCH = sys.argv[1], sys.argv[2]
A = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'takuma-backrooms')
G = os.path.join(A, 'textures', 'gui')
rng = np.random.default_rng(7)


def save(img, *p, blur=True, clamp=True):
    f = os.path.join(G, *p)
    os.makedirs(os.path.dirname(f), exist_ok=True)
    img.save(f, optimize=True)
    if blur or clamp:
        json.dump({'texture': {'blur': blur, 'clamp': clamp}}, open(f + '.mcmeta', 'w'))


# ---------------------------------------------------------------- logo (blanc) et halo flou
wm = Image.open(os.path.join(SCRATCH, 'proto', 'a', 'boot_wordmark2.png')).convert('RGBA')
save(wm, 'wordmark.png')
pad = 48
a = Image.new('L', (wm.width + 2 * pad, wm.height + 2 * pad), 0)
a.paste(wm.getchannel('A'), (pad, pad))
a = a.filter(ImageFilter.GaussianBlur(14))
arr = np.asarray(a).astype(np.float32)
arr = np.clip(arr / max(arr.max(), 1) * 255 * 0.95, 0, 255).astype(np.uint8)
glow = Image.merge('RGBA', (Image.new('L', a.size, 255),) * 3 + (Image.fromarray(arr),))
save(glow, 'wordmark_glow.png')
print('logo', wm.size, 'halo', glow.size, 'marge', pad)

# ---------------------------------------------------------------- vignettage
N = 256
ys, xs = np.mgrid[0:N, 0:N].astype(np.float32)
u, v = (xs + .5) / N * 2 - 1, ((ys + .5) / N - .45) * 2
r = np.sqrt(u * u + v * v)
t = np.clip((r - .45) / (1.15 - .45), 0, 1)
alpha = .55 * t * t * (3 - 2 * t)
vig = np.zeros((N, N, 4), np.uint8)
vig[..., 0], vig[..., 1], vig[..., 2] = 10, 8, 3
vig[..., 3] = (alpha * 255).astype(np.uint8)
save(Image.fromarray(vig, 'RGBA'), 'vignette.png')

# ---------------------------------------------------------------- lueur des néons (démarrage)
r2 = np.sqrt(((xs + .5) / N * 2 - 1) ** 2 + ((ys + .5) / N * 2 - 1) ** 2)
ga = np.clip(1 - r2, 0, 1) ** 1.6
gl = np.zeros((N, N, 4), np.uint8)
gl[..., 0], gl[..., 1], gl[..., 2] = 255, 250, 225
gl[..., 3] = (ga * 255).astype(np.uint8)
save(Image.fromarray(gl, 'RGBA'), 'glow.png')

# ---------------------------------------------------------------- grain doux (multiplication x2 autour de 0,5)
g = np.clip(rng.normal(128, 11, (256, 256)), 96, 160).astype(np.uint8)
save(Image.merge('RGBA', (Image.fromarray(g),) * 3 + (Image.new('L', (256, 256), 255),)), 'grain_soft.png', blur=False, clamp=False)

# ---------------------------------------------------------------- lignes de balayage (une ligne sombre tous les 3 pixels)
sl = np.zeros((3, 2, 4), np.uint8)
sl[0, :, 3] = 20
save(Image.fromarray(sl, 'RGBA'), 'scanlines.png', blur=False, clamp=False)

# ---------------------------------------------------------------- ombre portée, 9 tranches (marges de 32 px)
S = 96
sh = Image.new('L', (S, S), 0)
ImageDraw.Draw(sh).rounded_rectangle([30, 30, S - 31, S - 31], radius=6, fill=255)
sh = sh.filter(ImageFilter.GaussianBlur(8))
sarr = np.asarray(sh).astype(np.float32)
sarr = (sarr / sarr.max() * 255).astype(np.uint8)
save(Image.merge('RGBA', (Image.new('L', (S, S), 0),) * 3 + (Image.fromarray(sarr),)), 'shadow.png')

# ---------------------------------------------------------------- icônes des modules (96 px, traits lissés)
IS, SS = 96, 4


def icon(name, fn):
    big = Image.new('L', (IS * SS, IS * SS), 0)
    d = ImageDraw.Draw(big)
    fn(d, IS * SS / 24)
    small = big.resize((IS, IS), Image.LANCZOS)
    im = Image.new('RGBA', (IS, IS), (255, 255, 255, 0))
    im.putalpha(small)
    save(im, 'icons', name + '.png')


def ln(d, u, pts, w=2.1):
    d.line([(x * u, y * u) for x, y in pts], fill=255, width=int(w * u), joint='curve')
    for x, y in (pts[0], pts[-1]):
        r = w * u / 2
        d.ellipse([x * u - r, y * u - r, x * u + r, y * u + r], fill=255)


def arc(d, u, cx, cy, r, a0, a1, w=2.1, n=48):
    pts = [(cx + r * math.cos(math.radians(a0 + (a1 - a0) * k / n)), cy + r * math.sin(math.radians(a0 + (a1 - a0) * k / n))) for k in range(n + 1)]
    ln(d, u, pts, w)


def ic_fps(d, u):
    arc(d, u, 12, 14, 8.5, 160, 380)
    ln(d, u, [(12, 14), (16.5, 8.5)], 2.3)
    d.ellipse([(12 - 2) * u, (14 - 2) * u, (12 + 2) * u, (14 + 2) * u], fill=255)


def ic_ping(d, u):
    for k, h in enumerate((5, 9, 13, 17)):
        x = 4.5 + k * 5
        d.rounded_rectangle([x * u, (20 - h) * u, (x + 3) * u, 20 * u], radius=int(.9 * u), fill=255)


def ic_armor(d, u):
    pts = [(12, 3), (19.5, 6), (19, 13), (12, 21), (5, 13), (4.5, 6), (12, 3)]
    d.line([(x * u, y * u) for x, y in pts], fill=255, width=int(2.1 * u), joint='curve')


def ic_potion(d, u):
    ln(d, u, [(9.5, 3.5), (14.5, 3.5)])
    ln(d, u, [(10.5, 4), (10.5, 9)])
    ln(d, u, [(13.5, 4), (13.5, 9)])
    arc(d, u, 12, 14.8, 6.3, -62, 242)
    d.chord([(12 - 5.2) * u, (14.8 - 5.2) * u, (12 + 5.2) * u, (14.8 + 5.2) * u], 10, 170, fill=255)


def ic_stack(d, u):
    top = [(12, 3.5), (19.5, 7.5), (12, 11.5), (4.5, 7.5), (12, 3.5)]
    d.line([(x * u, y * u) for x, y in top], fill=255, width=int(2.1 * u), joint='curve')
    ln(d, u, [(4.5, 7.5), (4.5, 16.5), (12, 20.5), (19.5, 16.5), (19.5, 7.5)])
    ln(d, u, [(12, 11.5), (12, 20.5)])


def ic_compass(d, u):
    arc(d, u, 12, 12, 9, 0, 360)
    d.polygon([(12 * u, 5.5 * u), (14.2 * u, 12 * u), (12 * u, 18.5 * u), (9.8 * u, 12 * u)], fill=255)


def ic_zoom(d, u):
    arc(d, u, 10.5, 10.5, 6.5, 0, 360)
    ln(d, u, [(15.3, 15.3), (20, 20)], 2.6)


for n, f in (('fps', ic_fps), ('ping', ic_ping), ('armor', ic_armor), ('potion', ic_potion), ('stack', ic_stack),
             ('compass', ic_compass), ('zoom', ic_zoom)):
    icon(n, f)

# ---------------------------------------------------------------- vidéo : hors de textures/ (lue par le lecteur maison)
vdir = os.path.join(A, 'video', 'menu')
if os.path.isdir(vdir):
    shutil.rmtree(vdir)
os.makedirs(vdir)
src = os.path.join(SCRATCH, 'render_out')
frames = sorted(f for f in os.listdir(src) if f.startswith('v') and f.endswith('.jpg'))
for f in frames:
    shutil.copy(os.path.join(src, f), os.path.join(vdir, f))
print('vidéo', len(frames), 'images', sum(os.path.getsize(os.path.join(vdir, f)) for f in frames) // 1024, 'Ko')

# ---------------------------------------------------------------- ménage : l'ancienne direction
old = [os.path.join(G, 'video'), os.path.join(G, 'flashlight.png'), os.path.join(G, 'flashlight.png.mcmeta'),
       os.path.join(G, 'flashlight_glow.png'), os.path.join(G, 'flashlight_glow.png.mcmeta'), os.path.join(G, 'boot_wordmark.png'),
       os.path.join(G, 'grain.png'), os.path.join(G, 'fond.png'), os.path.join(G, 'fond.png.mcmeta'),
       os.path.join(G, 'lockup.png'), os.path.join(G, 'lockup.png.mcmeta'),
       os.path.join(A, 'font', 'carre.json'), os.path.join(A, 'textures', 'font', 'carre.png')]
for p in old:
    if os.path.isdir(p):
        shutil.rmtree(p)
    elif os.path.exists(p):
        os.remove(p)
print('ménage fait')
