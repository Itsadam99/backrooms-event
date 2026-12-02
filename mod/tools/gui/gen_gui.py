"""Textures des écrans d'objets, en pixel art net (affichées pixel pour pixel dans le jeu).

- symboles.png : les 16 symboles du panneau (œil, spirale, ...), 24x24 chacun, en grille 4x4.
- telephone.png : la coque du vieux portable (150x250), écran LCD laissé vide (le texte est écrit par le jeu).

Lancement : python tools/gui/gen_gui.py  (écrit dans src/main/resources/assets/takuma-backrooms/textures/gui)
"""
import math
import os
from PIL import Image, ImageDraw

OUT = os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'main', 'resources', 'assets', 'takuma-backrooms', 'textures', 'gui')
INK = (255, 255, 255, 255)
C = 24  # taille d'une case de symbole


def crisp(im):
    """Plus de demi-teintes : un pixel est plein ou vide."""
    px = im.load()
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = px[x, y]
            px[x, y] = INK if a >= 110 else (0, 0, 0, 0)
    return im


def glyph(name):
    s = 8  # dessin en 8x, réduit ensuite : traits réguliers
    im = Image.new('RGBA', (C * s, C * s), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    w = 2 * s  # épaisseur du trait
    m = C * s / 2

    def P(x, y):
        return (x * s, y * s)

    def line(pts):
        d.line([P(*p) for p in pts], fill=INK, width=w, joint='curve')
        for p in pts:
            r = w / 2
            d.ellipse([p[0] * s - r, p[1] * s - r, p[0] * s + r, p[1] * s + r], fill=INK)

    def ring(cx, cy, r):
        d.ellipse([(cx - r) * s, (cy - r) * s, (cx + r) * s, (cy + r) * s], outline=INK, width=w)

    def dot(cx, cy, r):
        d.ellipse([(cx - r) * s, (cy - r) * s, (cx + r) * s, (cy + r) * s], fill=INK)

    if name == 'oeil':
        pts_top = [(3 + i * 0.5, 12 - 6 * math.sin(math.pi * i / 36)) for i in range(37)]
        pts_bot = [(3 + i * 0.5, 12 + 6 * math.sin(math.pi * i / 36)) for i in range(37)]
        line(pts_top); line(pts_bot); ring(12, 12, 3.2); dot(12, 12, 1.2)
    elif name == 'spirale':
        pts = []
        for i in range(160):
            t = i / 160 * 3.2 * math.pi
            r = 1 + 2.6 * t / math.pi
            pts.append((12 + r * math.cos(t), 12 + r * math.sin(t)))
        line(pts)
    elif name == 'triangle':
        line([(12, 3.5), (21, 19.5), (3, 19.5), (12, 3.5)])
    elif name == 'croix':
        line([(4.5, 4.5), (19.5, 19.5)]); line([(19.5, 4.5), (4.5, 19.5)])
    elif name == 'lune':
        d.ellipse([3 * s, 3 * s, 21 * s, 21 * s], fill=INK)
        d.ellipse([8 * s, 1.5 * s, 25 * s, 18.5 * s], fill=(0, 0, 0, 0))
    elif name == 'main':
        for x, top in ((7, 5), (10.3, 3.5), (13.6, 4), (16.8, 6)):
            line([(x, top), (x, 13)])
        line([(5, 13), (4, 10.5)])
        d.rounded_rectangle([5.5 * s, 11 * s, 18.5 * s, 20.5 * s], radius=3 * s, fill=INK)
    elif name == 'cle':
        ring(7.5, 12, 4.2); line([(11.7, 12), (21, 12)]); line([(18, 12), (18, 16)]); line([(21, 12), (21, 15)])
    elif name == 'porte':
        d.rectangle([6 * s, 3 * s, 18 * s, 21 * s], outline=INK, width=w); dot(15.2, 12.5, 1.3)
    elif name == 'fleche':
        line([(3.5, 12), (20, 12)]); line([(14, 6), (20.5, 12), (14, 18)])
    elif name == 'cercle':
        ring(12, 12, 8)
    elif name == 'etoile':
        pts = []
        for i in range(11):
            r = 9 if i % 2 == 0 else 3.8
            a = -math.pi / 2 + i * math.pi / 5
            pts.append((12 + r * math.cos(a), 12.6 + r * math.sin(a)))
        line(pts)
    elif name == 'vague':
        for yy in (8, 15):
            line([(3 + i * 0.25, yy + 2.6 * math.sin(i * 0.25 / 18 * 2 * math.pi * 1.5)) for i in range(73)])
    elif name == 'echelle':
        line([(7, 2.5), (7, 21.5)]); line([(17, 2.5), (17, 21.5)])
        for yy in (6.5, 12, 17.5):
            line([(7, yy), (17, yy)])
    elif name == 'lampe':
        ring(12, 9.5, 6); line([(9, 15.5), (9, 19)]); line([(15, 15.5), (15, 19)]); line([(9.5, 20.5), (14.5, 20.5)])
    elif name == 'sablier':
        line([(5, 3.5), (19, 3.5)]); line([(5, 20.5), (19, 20.5)])
        line([(6.5, 4), (17.5, 20)]); line([(17.5, 4), (6.5, 20)])
    elif name == 'visage':
        ring(12, 12, 8.5); dot(9, 10, 1.4); dot(15, 10, 1.4)
        line([(8, 15.5), (10, 16.8), (12, 17.2), (14, 16.8), (16, 15.5)])
    small = im.resize((C, C), Image.LANCZOS)
    return crisp(small)


NAMES = ['oeil', 'spirale', 'triangle', 'croix', 'lune', 'main', 'cle', 'porte',
         'fleche', 'cercle', 'etoile', 'vague', 'echelle', 'lampe', 'sablier', 'visage']


def symbols():
    atlas = Image.new('RGBA', (C * 4, C * 4), (0, 0, 0, 0))
    for i, n in enumerate(NAMES):
        atlas.paste(glyph(n), ((i % 4) * C, (i // 4) * C))
    atlas.save(os.path.join(OUT, 'symboles.png'))
    return atlas


# Petite police 3x5 pour les touches et la marque.
FONT = {
    '0': ['111', '101', '101', '101', '111'], '1': ['010', '110', '010', '010', '111'], '2': ['111', '001', '111', '100', '111'],
    '3': ['111', '001', '111', '001', '111'], '4': ['101', '101', '111', '001', '001'], '5': ['111', '100', '111', '001', '111'],
    '6': ['111', '100', '111', '101', '111'], '7': ['111', '001', '010', '010', '010'], '8': ['111', '101', '111', '101', '111'],
    '9': ['111', '101', '111', '001', '111'], '*': ['000', '101', '010', '101', '000'], '#': ['101', '111', '101', '111', '101'],
    'T': ['111', '010', '010', '010', '010'], 'A': ['010', '101', '111', '101', '101'], 'K': ['101', '110', '100', '110', '101'],
    'U': ['101', '101', '101', '101', '111'], 'M': ['101', '111', '111', '101', '101'],
}


def text(px, x, y, s, color):
    for ch in s:
        g = FONT[ch]
        for j, row in enumerate(g):
            for i, b in enumerate(row):
                if b == '1':
                    px[x + i, y + j] = color
        x += 4


def rrect(d, box, r, fill):
    d.rounded_rectangle(box, radius=r, fill=fill)


def phone():
    W, H = 150, 250
    im = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    body, edge, dark = (52, 54, 58, 255), (78, 81, 87, 255), (30, 31, 34, 255)
    # Antenne courte, coque, liseré clair en haut à gauche.
    rrect(d, (112, 0, 126, 22), 4, dark)
    rrect(d, (0, 8, W - 1, H - 1), 16, dark)
    rrect(d, (2, 10, W - 3, H - 3), 15, body)
    d.line([(16, 11), (W - 18, 11)], fill=edge)
    d.line([(3, 26), (3, H - 30)], fill=edge)
    # Écouteur.
    for k in range(5):
        d.line([(63 + k * 6, 18), (66 + k * 6, 18)], fill=dark, width=2)
    # Marque.
    px = im.load()
    text(px, 61, 25, 'TAKUMA', (120, 124, 130, 255))
    # Cadre de l'écran et écran (vide : le jeu y écrit).
    rrect(d, (12, 33, W - 13, 139), 6, (22, 23, 25, 255))
    d.rectangle((17, 38, W - 18, 134), fill=(163, 179, 134, 255))
    d.line([(17, 38), (W - 18, 38)], fill=(130, 145, 104, 255))
    # Touches de fonction, croix de navigation.
    rrect(d, (14, 147, 50, 158), 5, (70, 73, 79, 255))
    rrect(d, (W - 51, 147, W - 15, 158), 5, (70, 73, 79, 255))
    d.ellipse((58, 143, 92, 165), fill=(66, 69, 75, 255))
    d.ellipse((66, 148, 84, 160), fill=(84, 88, 95, 255))
    d.polygon([(75, 144), (72, 147), (78, 147)], fill=(150, 154, 160, 255))
    d.polygon([(75, 164), (72, 161), (78, 161)], fill=(150, 154, 160, 255))
    # Clavier 3x4.
    keys = '123456789*0#'
    for i, k in enumerate(keys):
        cx, cy = 27 + (i % 3) * 48, 175 + (i // 3) * 17
        rrect(d, (cx - 19, cy - 6, cx + 19, cy + 7), 6, (70, 73, 79, 255))
        d.line([(cx - 15, cy - 6), (cx + 15, cy - 6)], fill=(96, 100, 107, 255))
        text(px, cx - 1, cy - 2, k, (214, 214, 204, 255))
    # Micro.
    d.ellipse((72, 241, 78, 245), fill=dark)
    im.save(os.path.join(OUT, 'telephone.png'))
    return im


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    a = symbols()
    p = phone()
    prev = Image.new('RGBA', (520, 280), (36, 34, 30, 255))
    prev.paste(a.resize((192, 192), Image.NEAREST), (10, 10), a.resize((192, 192), Image.NEAREST))
    prev.paste(p.crop((0, 0, 150, 250)), (240, 10), p.crop((0, 0, 150, 250)))
    prev.save(os.path.join(os.path.dirname(__file__), 'preview.png'))
    print('ok', os.path.abspath(OUT))
