"""Les skins des figurants du plateau (64x64, format joueur, bras larges), dessinés pixel par pixel.

    python gen_skins.py

Écrit src/main/resources/assets/takuma-backrooms/textures/entity/figurant/<nom>.png. Chaque personnage a un vrai
visage (sourcils, deux yeux, nez, bouche), des ombres sur les vêtements, et utilise le calque extérieur pour ce qui
dépasse : bonnet, casque, casquette, chapeau, veste ouverte, manteau, fourrure du costume de singe.
L'aperçu en 3D est dans skins.html.
"""
import os
import random

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'takuma-backrooms', 'textures', 'entity', 'figurant')

# Coin haut-gauche de chaque face, pour chaque partie (calque de base, puis calque extérieur).
U = {
    'head': {'top': (8, 0), 'bottom': (16, 0), 'right': (0, 8), 'front': (8, 8), 'left': (16, 8), 'back': (24, 8)},
    'hat': {'top': (40, 0), 'bottom': (48, 0), 'right': (32, 8), 'front': (40, 8), 'left': (48, 8), 'back': (56, 8)},
    'body': {'top': (20, 16), 'bottom': (28, 16), 'right': (16, 20), 'front': (20, 20), 'left': (28, 20), 'back': (32, 20)},
    'jacket': {'top': (20, 32), 'bottom': (28, 32), 'right': (16, 36), 'front': (20, 36), 'left': (28, 36), 'back': (32, 36)},
    'rarm': {'top': (44, 16), 'bottom': (48, 16), 'right': (40, 20), 'front': (44, 20), 'left': (48, 20), 'back': (52, 20)},
    'rsleeve': {'top': (44, 32), 'bottom': (48, 32), 'right': (40, 36), 'front': (44, 36), 'left': (48, 36), 'back': (52, 36)},
    'larm': {'top': (36, 48), 'bottom': (40, 48), 'right': (32, 52), 'front': (36, 52), 'left': (40, 52), 'back': (44, 52)},
    'lsleeve': {'top': (52, 48), 'bottom': (56, 48), 'right': (48, 52), 'front': (52, 52), 'left': (56, 52), 'back': (60, 52)},
    'rleg': {'top': (4, 16), 'bottom': (8, 16), 'right': (0, 20), 'front': (4, 20), 'left': (8, 20), 'back': (12, 20)},
    'rpants': {'top': (4, 32), 'bottom': (8, 32), 'right': (0, 36), 'front': (4, 36), 'left': (8, 36), 'back': (12, 36)},
    'lleg': {'top': (20, 48), 'bottom': (24, 48), 'right': (16, 52), 'front': (20, 52), 'left': (24, 52), 'back': (28, 52)},
    'lpants': {'top': (4, 48), 'bottom': (8, 48), 'right': (0, 52), 'front': (4, 52), 'left': (8, 52), 'back': (12, 52)},
}
SIZE = {'head': (8, 8, 8), 'hat': (8, 8, 8), 'body': (8, 12, 4), 'jacket': (8, 12, 4), 'rarm': (4, 12, 4), 'rsleeve': (4, 12, 4),
        'larm': (4, 12, 4), 'lsleeve': (4, 12, 4), 'rleg': (4, 12, 4), 'rpants': (4, 12, 4), 'lleg': (4, 12, 4), 'lpants': (4, 12, 4)}
SIDES = ('front', 'right', 'left', 'back')


def dim(part, face):
    w, h, d = SIZE[part]
    return {'front': (w, h), 'back': (w, h), 'right': (d, h), 'left': (d, h), 'top': (w, d), 'bottom': (w, d)}[face]


def mul(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3])


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


class Skin:
    def __init__(self, name):
        self.name = name
        self.im = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
        self.px = self.im.load()
        self.rng = random.Random(name)

    def set(self, part, face, x, y, c, a=255):
        ox, oy = U[part][face]
        w, h = dim(part, face)
        if 0 <= x < w and 0 <= y < h:
            self.px[ox + x, oy + y] = tuple(c[:3]) + (a,)

    def get(self, part, face, x, y):
        ox, oy = U[part][face]
        return self.px[ox + x, oy + y]

    def fill(self, part, color, faces=SIDES + ('top', 'bottom'), rows=None, noise=6, shade=True, alpha=255):
        """Couleur de base avec grain et ombre : plus sombre vers le bas et sur le dos."""
        for f in faces:
            w, h = dim(part, f)
            for y in range(h):
                if rows and f in SIDES and not rows[0] <= y < rows[1]:
                    continue
                for x in range(w):
                    k = 1.0 + self.rng.uniform(-noise, noise) / 100
                    if shade and f in SIDES:
                        k *= 1.04 - 0.12 * (y / max(1, h - 1))
                        if f == 'back':
                            k *= 0.9
                        if f in ('right', 'left'):
                            k *= 0.95
                    if f == 'bottom':
                        k *= 0.75
                    self.set(part, f, x, y, mul(color, k), alpha)

    def clear(self, part, faces=SIDES + ('top', 'bottom')):
        for f in faces:
            w, h = dim(part, f)
            for y in range(h):
                for x in range(w):
                    self.set(part, f, x, y, (0, 0, 0), 0)

    def row(self, part, face, y, pixels):
        """Une ligne de pixels : None = on garde."""
        for x, c in enumerate(pixels):
            if c is not None:
                self.set(part, face, x, y, c)

    def save(self):
        os.makedirs(OUT, exist_ok=True)
        self.im.save(os.path.join(OUT, self.name + '.png'))


# ---------------------------------------------------------------- le visage et la tête
def head(s, skin, hair, eyes=(70, 48, 30), brows=None, beard=None, style='short', lips=None, glasses=None):
    """Un visage lisible à 8x8 : sourcils, deux yeux écartés (blanc + iris), nez, bouche, oreilles, cheveux."""
    brows = brows or mul(hair, 0.8)
    lips = lips or mul(skin, 0.68)
    s.fill('head', skin, noise=3)
    dark, light = mul(skin, 0.86), mul(skin, 1.06)
    W = (236, 236, 232)
    F = 'front'
    # cheveux : dessus, arrière, côtés ; la frange suit la coiffure
    s.fill('head', hair, faces=('top',), noise=8)
    for f in ('back',):
        for y in range(8 if style != 'bald' else 3):
            for x in range(8):
                s.set('head', f, x, y, mul(hair, 1.0 - 0.04 * y + s.rng.uniform(-0.06, 0.06)))
        if style == 'short':
            s.row('head', f, 7, [mul(skin, 0.85)] * 8)
    for f in ('right', 'left'):
        for y in range(8):
            for x in range(8):
                # sur la face droite, x = 7 touche le visage ; sur la face gauche, c'est x = 0
                back = (x <= 3) if f == 'right' else (x >= 4)
                if y < 2 or (back and y < (6 if style != 'long' else 8)) or (style == 'long' and y < 7 and (x <= 5 if f == 'right' else x >= 2)):
                    s.set('head', f, x, y, mul(hair, 1.0 + s.rng.uniform(-0.07, 0.05)))
        ex = 3 if f == 'right' else 4  # l'oreille
        s.set('head', f, ex, 4, dark)
        s.set('head', f, ex, 5, mul(skin, 0.9))
    fringe = {'short': [hair] * 8, 'long': [hair] * 8, 'bald': [None] * 8, 'bun': [hair] * 8,
              'messy': [hair, hair, mul(hair, 1.1), hair, hair, mul(hair, 1.1), hair, hair]}[style]
    s.row('head', F, 0, [mul(c, 1.0 + s.rng.uniform(-.05, .05)) if c else None for c in fringe])
    if style == 'messy':
        s.row('head', F, 1, [hair, None, hair, None, None, hair, None, hair])
    elif style == 'long':
        s.row('head', F, 1, [hair, mul(hair, .9), None, None, None, None, mul(hair, .9), hair])
        for y in range(2, 8):
            s.set('head', F, 0, y, mul(hair, .95))
            s.set('head', F, 7, y, mul(hair, .95))
    elif style != 'bald':
        s.row('head', F, 1, [hair, mul(hair, .9), None, None, None, None, mul(hair, .9), hair])
    # front, ombre sous la frange
    s.row('head', F, 2, [None, light, light, light, light, light, light, None])
    s.row('head', F, 3, [None, brows, brows, None, None, brows, brows, None])
    s.row('head', F, 4, [None, W, eyes, None, None, eyes, W, None])
    s.row('head', F, 5, [None, mul(skin, .95), None, dark, dark, None, mul(skin, .95), None])
    s.row('head', F, 6, [None, None, mul(skin, .9), lips, lips, mul(skin, .9), None, None])
    s.row('head', F, 7, [mul(skin, .9), None, None, None, None, None, None, mul(skin, .9)])
    if beard:
        s.row('head', F, 5, [mul(beard, 1.05), None, None, None, None, None, None, mul(beard, 1.05)])
        s.row('head', F, 6, [beard, beard, None, mul(beard, .7), mul(beard, .7), None, beard, beard])
        s.row('head', F, 7, [mul(beard, .9)] * 8)
        for f in ('right', 'left'):
            for y in (5, 6, 7):
                for x in range(4):
                    s.set('head', f, 7 - x if f == 'right' else x, y, mul(beard, 1.0 - 0.05 * x))
        s.fill('head', mul(beard, .85), faces=('bottom',), noise=6)
    if glasses:
        s.row('head', F, 4, [glasses, None, None, glasses, glasses, None, None, glasses])
        s.row('head', F, 3, [None, glasses, glasses, None, None, glasses, glasses, None])


# ---------------------------------------------------------------- les vêtements
def tshirt(s, color, skin, sleeves=4, collar=None, logo=None):
    s.fill('body', color)
    for a in ('rarm', 'larm'):
        s.fill(a, color, rows=(0, sleeves))
        s.fill(a, skin, rows=(sleeves, 12), noise=3)
        s.fill(a, color, faces=('top',))
        s.fill(a, mul(skin, .9), faces=('bottom',), noise=3)
        for f in SIDES:  # ourlet de la manche
            for x in range(4):
                s.set(a, f, x, sleeves - 1, mul(color, .82))
    if collar:
        s.row('body', 'front', 0, [None, None, collar, mul(collar, .8), mul(collar, .8), collar, None, None])
        s.row('body', 'front', 1, [None, None, None, mul(collar, .8), mul(collar, .8), None, None, None])
    if logo:
        for (x, y, c) in logo:
            s.set('body', 'front', x, y, c)


def hands(s, skin, rows=(9, 12)):
    for a in ('rarm', 'larm'):
        s.fill(a, skin, rows=rows, noise=3)
        s.fill(a, mul(skin, .9), faces=('bottom',), noise=3)
        for f in SIDES:  # poignet
            for x in range(4):
                s.set(a, f, x, rows[0], mul(skin, .9))


def pants(s, color, shoes, shoe_rows=2, belt=None, cuffs=None):
    for l in ('rleg', 'lleg'):
        s.fill(l, color)
        s.fill(l, shoes, rows=(12 - shoe_rows, 12), noise=4)
        s.fill(l, mul(shoes, .7), faces=('bottom',), noise=4)
        for f in SIDES:
            for x in range(4):
                s.set(l, f, x, 12 - shoe_rows, mul(shoes, 1.25))  # le dessus de la chaussure
        if cuffs:
            for f in SIDES:
                for x in range(4):
                    s.set(l, f, x, 12 - shoe_rows - 1, cuffs)
        for y in range(0, 12 - shoe_rows, 3):  # pli du genou
            s.set(l, 'front', 1, 5, mul(color, .85))
            s.set(l, 'front', 2, 6, mul(color, .85))
    if belt:
        for f in SIDES:
            w, _ = dim('body', f)
            for x in range(w):
                s.set('body', f, x, 11, belt)
        s.set('body', 'front', 3, 11, (196, 172, 90))
        s.set('body', 'front', 4, 11, (196, 172, 90))


def jacket_open(s, color, inner=None, lapel=None):
    """Veste ouverte sur le calque extérieur : pans devant, dos et manches pleins, le t-shirt se voit au milieu."""
    lapel = lapel or mul(color, .82)
    for f in ('right', 'left', 'back', 'top', 'bottom'):
        s.fill('jacket', color, faces=(f,), noise=7)
    w, h = dim('jacket', 'front')
    for y in range(h):
        for x in range(w):
            if x in (0, 1, 6, 7) or (y >= 10 and x in (2, 5)):
                s.set('jacket', 'front', x, y, mul(color, 1.0 - 0.1 * y / h + s.rng.uniform(-.05, .05)))
    for y in range(0, 5):
        s.set('jacket', 'front', 2 if y < 4 else 1, y, lapel)
        s.set('jacket', 'front', 5 if y < 4 else 6, y, lapel)
    for slv in ('rsleeve', 'lsleeve'):
        s.fill(slv, color, faces=SIDES, rows=(0, 9), noise=7)
        s.fill(slv, color, faces=('top',), noise=7)
        for f in SIDES:
            for x in range(4):
                s.set(slv, f, x, 8, mul(color, .8))


# ---------------------------------------------------------------- les personnages
def realisateur():
    s = Skin('realisateur')
    skin, hair = (224, 176, 140), (84, 56, 36)
    head(s, skin, hair, eyes=(66, 96, 120), beard=(92, 62, 40), style='short')
    tshirt(s, (232, 230, 224), skin, sleeves=4, collar=(200, 196, 190))
    hands(s, skin)
    pants(s, (178, 156, 112), (236, 236, 236), shoe_rows=2, belt=(60, 40, 26))
    jacket_open(s, (66, 98, 148), lapel=(50, 76, 118))
    # la casquette rouge, à l'envers : la visière dépasse derrière
    s.fill('hat', (176, 34, 30), faces=('top',), noise=6)
    for f in SIDES:
        for x in range(8):
            for y in range(3):
                s.set('hat', f, x, y, mul((176, 34, 30), 1.0 - .08 * y))
    for x in range(2, 6):
        s.set('hat', 'back', x, 3, (140, 24, 22))
    s.set('hat', 'front', 3, 2, (120, 20, 18))  # l'ouverture réglable, devant
    s.set('hat', 'front', 4, 2, (120, 20, 18))
    s.save()


def assistant():
    s = Skin('assistant')
    skin, hair = (164, 112, 78), (34, 26, 22)
    head(s, skin, hair, eyes=(54, 36, 24), style='short')
    tshirt(s, (34, 34, 38), skin, sleeves=4, logo=[(3, 3, (210, 60, 50)), (4, 3, (210, 60, 50)), (3, 4, (230, 200, 70)), (4, 4, (230, 200, 70))])
    hands(s, skin)
    pants(s, (58, 80, 122), (46, 38, 32), shoe_rows=2, cuffs=(48, 68, 104))
    # le casque autour du cou
    for x in range(8):
        s.set('jacket', 'front', x, 0, (26, 26, 28) if x in (0, 1, 6, 7) else (0, 0, 0))
    s.set('jacket', 'front', 1, 1, (60, 60, 64))
    s.set('jacket', 'front', 6, 1, (60, 60, 64))
    for f in ('right', 'left', 'back'):
        for x in range(dim('jacket', f)[0]):
            s.set('jacket', f, x, 0, (26, 26, 28))
    # le bonnet gris, sur le calque extérieur
    for f in SIDES:
        for x in range(8):
            for y in range(3):
                s.set('hat', f, x, y, mul((118, 120, 126), 1.0 - .05 * y + s.rng.uniform(-.06, .06)))
            s.set('hat', f, x, 3, (92, 94, 100))
    s.fill('hat', (118, 120, 126), faces=('top',), noise=8)
    s.save()


def perchiste():
    s = Skin('perchiste')
    skin, hair = (236, 196, 166), (168, 84, 40)
    head(s, skin, hair, eyes=(84, 120, 70), style='messy', beard=None)
    tshirt(s, (96, 104, 62), skin, sleeves=10)
    hands(s, skin, rows=(10, 12))
    pants(s, (74, 70, 62), (52, 52, 52), shoe_rows=2)
    for l in ('rleg', 'lleg'):  # poches des cargos
        for y in (5, 6):
            s.set(l, 'right' if l == 'rleg' else 'left', 1, y, (60, 56, 50))
            s.set(l, 'right' if l == 'rleg' else 'left', 2, y, (60, 56, 50))
    # sweat : poche ventrale, capuche dans le dos
    for x in range(2, 6):
        s.set('body', 'front', x, 8, (82, 88, 52))
    s.set('body', 'front', 3, 2, (230, 230, 220))
    s.set('body', 'front', 4, 3, (230, 230, 220))
    for x in range(1, 7):
        for y in range(0, 3):
            s.set('jacket', 'back', x, y, mul((96, 104, 62), .9 - .05 * y))
    # le casque sur les oreilles : arceau et grosses coques
    for x in range(8):
        s.set('hat', 'top', x, 3, (24, 24, 26))
        s.set('hat', 'top', x, 4, (24, 24, 26))
    for f in ('right', 'left'):
        for y in range(0, 2):
            s.set('hat', f, 3, y, (24, 24, 26))
            s.set('hat', f, 4, y, (24, 24, 26))
        for y in range(2, 7):
            for x in range(2, 6):
                s.set('hat', f, x, y, (30, 30, 32) if 2 < x < 5 or 2 < y < 6 else (52, 52, 56))
    s.save()


def acteur():
    s = Skin('acteur')
    skin, hair = (218, 168, 128), (32, 26, 22)
    head(s, skin, hair, eyes=(60, 44, 30), style='short', lips=(160, 100, 80))
    s.row('head', 'front', 6, [None, None, (52, 40, 32), (52, 40, 32), (52, 40, 32), (52, 40, 32), None, None])  # moustache
    s.row('head', 'front', 7, [None, None, None, (166, 104, 86), (166, 104, 86), None, None, None])
    tshirt(s, (236, 232, 222), skin, sleeves=12)
    hands(s, skin, rows=(10, 12))
    s.row('body', 'front', 0, [None, None, None, (120, 30, 30), (120, 30, 30), None, None, None])  # cravate
    for y in range(1, 7):
        s.set('body', 'front', 3, y, (120, 30, 30))
        s.set('body', 'front', 4, y, (104, 24, 24))
    pants(s, (52, 50, 54), (62, 40, 26), shoe_rows=2)
    # l'imperméable : calque extérieur du corps, des manches et du haut des jambes
    coat = (196, 168, 116)
    jacket_open(s, coat, lapel=(170, 142, 96))
    for f in SIDES:
        for x in range(dim('jacket', f)[0]):
            s.set('jacket', f, x, 7, (120, 96, 62))  # la ceinture
    for slv in ('rsleeve', 'lsleeve'):
        s.fill(slv, coat, faces=SIDES, rows=(0, 10), noise=6)
    for pl in ('rpants', 'lpants'):
        s.fill(pl, coat, faces=SIDES, rows=(0, 6), noise=6)
        for f in SIDES:
            for x in range(4):
                s.set(pl, f, x, 5, mul(coat, .8))
    # le chapeau mou : bord tout autour, ruban sombre
    brim = (86, 62, 42)
    for f in SIDES:
        for x in range(8):
            for y in range(3):
                s.set('hat', f, x, y, mul(brim, 1.0 + s.rng.uniform(-.05, .05)))
            s.set('hat', f, x, 2, (34, 24, 18))
            s.set('hat', f, x, 3, mul(brim, .8))
    s.fill('hat', brim, faces=('top',), noise=6)
    s.fill('hat', mul(brim, .7), faces=('bottom',), noise=6)
    s.save()


def singe():
    s = Skin('singe')
    fur, fur2, face, leather = (42, 34, 30), (58, 48, 42), (78, 72, 70), (34, 30, 30)
    for p in ('head', 'body', 'rarm', 'larm', 'rleg', 'lleg'):
        s.fill(p, fur, noise=14)
    # le masque de gorille : front saillant, yeux enfoncés, narines, mâchoire
    F = 'front'
    M = mul(face, 1.0)
    s.row('head', F, 1, [fur, fur2, fur2, fur2, fur2, fur2, fur2, fur])
    s.row('head', F, 2, [fur, (26, 22, 20), (26, 22, 20), (26, 22, 20), (26, 22, 20), (26, 22, 20), (26, 22, 20), fur])  # l'arcade
    s.row('head', F, 3, [fur, M, (16, 12, 12), M, M, (16, 12, 12), M, fur])
    s.row('head', F, 4, [fur, M, (170, 110, 40), mul(M, .9), mul(M, .9), (170, 110, 40), M, fur])  # yeux ambrés au fond
    s.row('head', F, 5, [fur, M, M, mul(M, .8), mul(M, .8), M, M, fur])
    s.row('head', F, 6, [fur, mul(M, 1.1), (20, 16, 16), mul(M, 1.1), mul(M, 1.1), (20, 16, 16), mul(M, 1.1), fur])  # narines
    s.row('head', F, 7, [fur, mul(M, .9), (40, 20, 20), (210, 200, 180), (210, 200, 180), (40, 20, 20), mul(M, .9), fur])  # crocs
    # le torse plus clair, les mains et les pieds en cuir
    for y in range(3, 11):
        for x in range(1, 7):
            s.set('body', F, x, y, mul((88, 80, 76), 1.0 - .02 * y + s.rng.uniform(-.06, .06)))
    for a in ('rarm', 'larm'):
        s.fill(a, leather, rows=(9, 12), noise=6)
        s.fill(a, mul(leather, .8), faces=('bottom',))
    for l in ('rleg', 'lleg'):
        s.fill(l, leather, rows=(10, 12), noise=6)
        s.fill(l, mul(leather, .8), faces=('bottom',))
    # la fourrure qui dépasse : tout le calque extérieur, en touffes
    for part, base in (('hat', 'head'), ('jacket', 'body'), ('rsleeve', 'rarm'), ('lsleeve', 'larm'), ('rpants', 'rleg'), ('lpants', 'lleg')):
        for f in SIDES + ('top',):
            w, h = dim(part, f)
            for y in range(h):
                for x in range(w):
                    if part == 'hat' and f == 'front' and 1 < x < 7 and y > 1:
                        continue
                    if part == 'jacket' and f == 'front' and 0 < x < 7 and 2 < y < 11:
                        continue
                    if part in ('rsleeve', 'lsleeve') and y >= 9:
                        continue
                    if part in ('rpants', 'lpants') and y >= 10:
                        continue
                    if s.rng.random() < 0.55:
                        s.set(part, f, x, y, mul(fur2 if s.rng.random() < .5 else fur, 1.0 + s.rng.uniform(-.15, .1)))
    s.save()


def maquilleuse():
    s = Skin('maquilleuse')
    skin, hair = (240, 204, 176), (24, 20, 20)
    head(s, skin, hair, eyes=(60, 40, 30), style='long', lips=(190, 70, 80))
    tshirt(s, (40, 40, 44), skin, sleeves=12)
    hands(s, skin, rows=(10, 12))
    pants(s, (30, 30, 34), (20, 20, 22), shoe_rows=1)
    jacket_open(s, (170, 40, 52), lapel=(140, 30, 40))  # le gilet rouge
    for slv in ('rsleeve', 'lsleeve'):
        s.fill(slv, (170, 40, 52), faces=SIDES, rows=(0, 10), noise=6)
    for x in range(2, 6):  # le chignon
        s.set('hat', 'top', x, 5, (30, 26, 26))
        s.set('hat', 'top', x, 6, (30, 26, 26))
        s.set('hat', 'back', x, 0, (34, 28, 28))
        s.set('hat', 'back', x, 1, (30, 26, 26))
    s.save()


def machiniste():
    s = Skin('machiniste')
    skin, hair = (206, 150, 112), (60, 44, 32)
    head(s, skin, hair, eyes=(60, 44, 30), style='short', beard=(70, 52, 38))
    tshirt(s, (128, 130, 134), skin, sleeves=4, logo=[(2, 2, (40, 40, 44)), (3, 2, (40, 40, 44)), (2, 3, (40, 40, 44))])
    for a in ('rarm', 'larm'):  # les gants de travail
        s.fill(a, (176, 140, 80), rows=(9, 12), noise=8)
        s.fill(a, (150, 118, 66), faces=('bottom',))
    pants(s, (60, 82, 116), (92, 66, 38), shoe_rows=3, belt=(40, 32, 26))
    for f in ('right', 'left'):  # la ceinture à outils
        for y in (10, 11):
            for x in range(4):
                s.set('body', f, x, y, (96, 70, 40))
    s.set('body', 'front', 1, 10, (96, 70, 40))
    s.set('body', 'front', 6, 10, (96, 70, 40))
    # la casquette noire, visière devant
    cap = (36, 36, 40)
    for f in SIDES:
        for x in range(8):
            for y in range(2):
                s.set('hat', f, x, y, mul(cap, 1.0 + s.rng.uniform(-.06, .06)))
    for x in range(8):
        s.set('hat', 'front', x, 2, mul(cap, .8))
    s.fill('hat', cap, faces=('top',), noise=6)
    s.save()


ALL = {'realisateur': realisateur, 'assistant': assistant, 'perchiste': perchiste, 'acteur': acteur, 'singe': singe,
       'maquilleuse': maquilleuse, 'machiniste': machiniste}

if __name__ == '__main__':
    for n, f in ALL.items():
        f()
    print('skins :', ', '.join(ALL))
