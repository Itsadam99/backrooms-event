# Lettrage BACKROOMS dans la grammaire du logo Mojang Studios : fûts de 40, barres de 34, hauteur 150,
# « marches » entre barres et jambes, grands arrondis sur les lettres rondes.
# Les formes sont tracées nettes, puis arrondies par fermeture (congés des angles rentrants) et ouverture
# (angles saillants) avec une transformée de distance exacte. Sortie : PNG blanc sur transparent.
import sys
import numpy as np
from PIL import Image, ImageFont, ImageDraw
from scipy.ndimage import distance_transform_edt as edt
import cv2

OUT, FONT, PREVIEW, MOJ = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]
PX = float(sys.argv[5]) if len(sys.argv) > 5 else 1.0     # pixels par unité dans le PNG final
K = 6                                                      # suréchantillonnage
RC, RO = 9.0, 6.5                                          # congés rentrants, arrondis saillants (unités)
BIG = 9999

R = lambda x0, y0, x1, y1: ('r', x0, y0, x1, y1, 0, 0, 0, 0)
RR = lambda x0, y0, x1, y1, tl=0, tr=0, br=0, bl=0: ('r', x0, y0, x1, y1, tl, tr, br, bl)
E = lambda cx, cy, rx, ry: ('e', cx, cy, rx, ry)

GLYPHS = {
    'M': (172, [('+', R(0, 0, 136, 40)), ('+', R(0, 0, 40, 150)), ('+', R(68, 40, 108, 118)), ('+', R(132, 40, 172, 150))]),
    'O': (156, [('+', E(78, 75, 78, 75)), ('-', E(78, 76, 37, 36))]),
    'A': (156, [('+', RR(0, 0, 122, 150, tl=64)), ('-', RR(40, 40, BIG, BIG, tl=24)),
                ('+', R(112, 40, 156, 150)), ('+', R(60, 77, 156, 112))]),
    'N': (156, [('+', R(0, 0, 116, 40)), ('+', R(0, 0, 40, 150)), ('+', R(108, 40, 156, 150))]),
    'C': (150, [('+', RR(0, 0, 150, 150, tl=72, bl=72)), ('-', RR(40, 34, BIG, 116, tl=30, bl=30))]),
    'K': (150, [('+', R(0, 0, 40, 150)), ('+', R(40, 56, 96, 94)), ('+', R(64, 28, 104, 56)), ('+', R(100, 0, 150, 40)),
                ('+', R(64, 94, 104, 122)), ('+', R(100, 110, 150, 150))]),
    'B': (152, [('+', R(0, 0, 40, 150)), ('+', R(0, 0, 106, 34)), ('+', R(98, 34, 138, 58)), ('+', R(0, 58, 138, 92)),
                ('+', R(114, 92, 152, 116)), ('+', R(0, 116, 152, 150))]),
    'R': (152, [('+', R(0, 0, 40, 150)), ('+', R(0, 0, 106, 34)), ('+', R(98, 34, 138, 58)), ('+', R(0, 58, 138, 92)),
                ('+', R(114, 92, 152, 150))]),
    'S': (150, [('+', RR(0, 0, 150, 92, tl=58, bl=24)), ('-', RR(40, 34, BIG, 58, tl=18)),
                ('+', RR(0, 92, 150, 150, br=58)), ('-', RR(-BIG, 92, 110, 116, br=18))]),
    'G': (152, [('+', RR(0, 0, 152, 150, tl=72, bl=72)), ('-', RR(40, 40, BIG, 112, tl=30)),
                ('+', R(76, 78, 152, 112)), ('+', R(116, 78, 152, 150)), ('-', R(76, 112, 116, BIG))]),
    'J': (152, [('+', R(40, 0, 152, 40)), ('+', R(112, 0, 152, 116)), ('+', RR(0, 78, 124, 150, bl=70, br=40)),
                ('-', RR(40, -BIG, 112, 112, br=26))]),
}
GAP = 18


def shape_mask(X, Y, s):
    if s[0] == 'e':
        _, cx, cy, rx, ry = s
        return ((X - cx) / rx) ** 2 + ((Y - cy) / ry) ** 2 <= 1
    _, x0, y0, x1, y1, tl, tr, br, bl = s
    m = (X >= x0) & (X < x1) & (Y >= y0) & (Y < y1)
    for r, cx, cy, sx, sy in ((tl, x0 + tl, y0 + tl, -1, -1), (tr, x1 - tr, y0 + tr, 1, -1),
                              (br, x1 - br, y1 - br, 1, 1), (bl, x0 + bl, y1 - bl, -1, 1)):
        if r > 0:
            corner = ((X - cx) * sx > 0) & ((Y - cy) * sy > 0)
            m &= ~(corner & ((X - cx) ** 2 + (Y - cy) ** 2 > r * r))
    return m


def letter_mask(c, s):
    w, ops = GLYPHS[c]
    lp = 24
    Wp, Hp = int(round((w + 2 * lp) * s)), int(round((150 + 2 * lp) * s))
    ys, xs = np.mgrid[0:Hp, 0:Wp].astype(np.float32)
    X, Y = (xs + .5) / s - lp, (ys + .5) / s - lp
    m = np.zeros((Hp, Wp), bool)
    for op, sh in ops:
        sm = shape_mask(X, Y, sh)
        m = (m | sm) if op == '+' else (m & ~sm)
    if c != 'O':
        m = edt(edt(~m) <= RC * s) > RC * s          # congés des angles rentrants
        m = edt(~(edt(m) > RO * s)) <= RO * s        # arrondis des angles saillants
    return m, lp


def word_mask(word, pad_out):
    s = K * PX
    total = sum(GLYPHS[c][0] for c in word) + GAP * (len(word) - 1)
    Wp, Hp = int(round((total + 2 * pad_out) * s)), int(round((150 + 2 * pad_out) * s))
    Wp -= Wp % K; Hp -= Hp % K
    out = np.zeros((Hp, Wp), bool)
    x = 0.0
    for c in word:
        m, lp = letter_mask(c, s)
        ox, oy = int(round((x + pad_out - lp) * s)), int(round((pad_out - lp) * s))
        sx0, sy0 = max(0, -ox), max(0, -oy)
        dx0, dy0 = max(0, ox), max(0, oy)
        wv, hv = min(m.shape[1] - sx0, Wp - dx0), min(m.shape[0] - sy0, Hp - dy0)
        out[dy0:dy0 + hv, dx0:dx0 + wv] |= m[sy0:sy0 + hv, sx0:sx0 + wv]
        x += GLYPHS[c][0] + GAP
    a = cv2.resize(out.astype(np.float32), (Wp // K, Hp // K), interpolation=cv2.INTER_AREA)
    return Image.fromarray((a * 255).round().astype(np.uint8), 'L'), total


def tracked(text, cap_px, spacing_px, embolden_px):
    size = 8
    while True:
        f = ImageFont.truetype(FONT, size * K)
        bb = f.getbbox('H')
        if bb[3] - bb[1] >= cap_px * K:
            break
        size += 1
    top = f.getbbox('H')[1]
    widths = [f.getbbox(ch)[2] - f.getbbox(ch)[0] for ch in text]
    W = sum(widths) + spacing_px * K * (len(text) - 1) + 8 * K
    Hh = int(cap_px * K + 8 * K)
    m = Image.new('L', (int(W), Hh), 0)
    d = ImageDraw.Draw(m)
    x = 4 * K
    for ch, w in zip(text, widths):
        bb = f.getbbox(ch)
        d.text((x - bb[0], 4 * K - top), ch, fill=255, font=f)
        x += w + spacing_px * K
    arr = np.array(m) > 127
    if embolden_px > 0:
        arr = edt(~arr) <= embolden_px * K
    a = cv2.resize(arr.astype(np.float32), (m.width // K, m.height // K), interpolation=cv2.INTER_AREA)
    return Image.fromarray((a * 255).round().astype(np.uint8), 'L')


def white(m):
    return Image.merge('RGBA', (Image.new('L', m.size, 255),) * 3 + (m,))


big, total = word_mask('BACKROOMS', 0)
cap = 50 * PX
small = tracked('TAKUMA', cap, 0.62 * cap, 0.035 * cap)
pad, gap = int(10 * PX), int(36 * PX)
W = max(big.width, small.width) + 2 * pad
H = big.height + gap + small.height + 2 * pad
m = Image.new('L', (W, H), 0)
m.paste(big, ((W - big.width) // 2, pad))
m.paste(small, ((W - small.width) // 2, pad + big.height + gap - int(4 * PX)))
white(m).save(OUT)
white(big).save(OUT.replace('.png', '_word.png'))
print('wordmark', m.size, 'mot seul', big.size)

if PREVIEW != '-':
    moj = Image.open(MOJ).convert('RGBA')
    orig = Image.new('RGBA', (1024, 256), (0, 0, 0, 0))
    orig.alpha_composite(moj.crop((0, 0, 512, 256)), (0, 0))
    orig.alpha_composite(moj.crop((0, 256, 512, 512)), (512, 0))
    Pv = Image.new('RGBA', (1700, 640), (239, 50, 61, 255))
    Pv.alpha_composite(orig, (20, 10))
    sc = 1024 / W * 1.0
    wm = white(m)
    Pv.alpha_composite(wm.resize((int(W * 1.04 * 1024 / 1024 * 0.66), int(H * 1.04 * 0.66)), Image.LANCZOS), (20, 300))
    test, _ = word_mask('MOJANG', 6)
    Pv.alpha_composite(white(test).resize((int(test.width * 0.6), int(test.height * 0.6)), Image.LANCZOS), (1060, 30))
    Pv.save(PREVIEW)
    print('aperçu ok')
