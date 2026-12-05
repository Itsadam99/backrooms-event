"""Les modèles 3D du décor du plateau (conteneurs, voitures, camion, fauteuils, projecteurs, caméra...).

    python gen_deco.py

Chaque modèle est un assemblage de pavés au format des modèles Minecraft, avec une texture peinte face par face
(tôle ondulée, carrosserie, vitres, phares, toile...). Le jeu les affiche à la taille voulue (« scale » dans
plateau.json) : un conteneur de 12 m est un modèle de 3 blocs affiché 4 fois plus grand. R = pixels par unité de
modèle, choisi pour garder à peu près 16 pixels par bloc une fois agrandi.

Repère : le modèle est centré en x = 8, z = 8, posé en y = 0. L'avant regarde le nord (-z) : dans le jeu, un lacet
de 180 garde cette orientation (comme une entité qui regarde le nord).
Sortie : models/deco/<nom>.json et textures/block/deco/<nom>.png dans les ressources du mod, et deco.json (la liste,
avec l'échelle conseillée et la taille au sol en blocs, lue par gen_plateau.py).
"""
import json
import math
import os
import random

from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'takuma-backrooms')
FONT = os.path.join(A, 'font', 'poppins_semibold.ttf')

FACES = ('north', 'south', 'east', 'west', 'up', 'down')
PAD = 3  # marge recopiée autour de chaque face dans la texture


def mul(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3])


def font(px):
    return ImageFont.truetype(FONT, max(6, int(px)))


class Layer:
    """Dessine sur un calque transparent, puis le fond sur l'image (au lieu de remplacer ses pixels)."""

    def __init__(self, im):
        self.im = im
        self.layer = Image.new('RGBA', im.size, (0, 0, 0, 0))

    def __enter__(self):
        return ImageDraw.Draw(self.layer)

    def __exit__(self, *a):
        self.im.alpha_composite(self.layer)


class Box:
    """Un pavé : coins (unités de modèle), couleur, décors par face (fonctions qui peignent l'image), rotation."""

    def __init__(self, frm, to, color, decal=None, skip=(), rot=None, grain=6, edge=1.0, glow=False):
        self.frm, self.to, self.color = frm, to, color
        self.decal, self.skip, self.rot, self.grain, self.edge = decal or {}, set(skip), rot, grain, edge


def face_size(b, f):
    (x0, y0, z0), (x1, y1, z1) = b.frm, b.to
    dx, dy, dz = x1 - x0, y1 - y0, z1 - z0
    return {'north': (dx, dy), 'south': (dx, dy), 'east': (dz, dy), 'west': (dz, dy), 'up': (dx, dz), 'down': (dx, dz)}[f]


def paint(b, f, R, rng):
    uw, uh = face_size(b, f)
    w, h = max(1, round(uw * R)), max(1, round(uh * R))
    im = Image.new('RGBA', (w, h))
    px = im.load()
    for y in range(h):
        g = 1.03 - .08 * (y / max(1, h - 1)) if f not in ('up', 'down') else 1.0
        for x in range(w):
            k = g * (1 + rng.uniform(-b.grain, b.grain) / 100)
            if b.edge and min(w, h) > 3:
                if x == 0 or y == 0:
                    k *= 1 + .12 * b.edge
                elif x == w - 1 or y == h - 1:
                    k *= 1 - .18 * b.edge
            px[x, y] = mul(b.color, k) + (255,)
    if f in b.decal:
        b.decal[f](im)
    if '*' in b.decal and f not in b.decal:
        b.decal['*'](im)
    return im


def build(name, boxes, R):
    rng = random.Random(name)
    faces = []
    for bi, b in enumerate(boxes):
        for f in FACES:
            if f not in b.skip:
                faces.append((bi, f, paint(b, f, R, rng)))
    S = 64
    while True:  # rangement sur étagères, 1 px de marge recopiée autour de chaque face
        x = y = shelf = 0
        place, ok = {}, True
        for bi, f, im in sorted(faces, key=lambda t: -t[2].height):
            w, h = im.width + 2 * PAD, im.height + 2 * PAD
            if x + w > S:
                x, y, shelf = 0, y + shelf, 0
            if y + h > S:
                ok = False
                break
            place[(bi, f)] = (x + PAD, y + PAD)
            x += w
            shelf = max(shelf, h)
        if ok:
            break
        S *= 2
    atlas = Image.new('RGBA', (S, S))
    for bi, f, im in faces:
        px, py = place[(bi, f)]
        atlas.paste(im.resize((im.width + 2 * PAD, im.height + 2 * PAD), Image.NEAREST), (px - PAD, py - PAD))
        atlas.paste(im, (px, py))
    tex = 'takuma-backrooms:block/deco/' + name
    elements = []
    for bi, b in enumerate(boxes):
        el = {'from': [round(v, 4) for v in b.frm], 'to': [round(v, 4) for v in b.to], 'faces': {}}
        if b.rot:
            el['rotation'] = b.rot
        for f in FACES:
            if f in b.skip:
                continue
            im = next(i for (j, g, i) in faces if j == bi and g == f)
            px, py = place[(bi, f)]
            u = 16 / S
            el['faces'][f] = {'uv': [round(px * u, 4), round(py * u, 4), round((px + im.width) * u, 4), round((py + im.height) * u, 4)], 'texture': '#t'}
        elements.append(el)
    for el in elements:  # le format accepte -16..32 : on vérifie
        for v in el['from'] + el['to']:
            assert -16 <= v <= 32, (name, el['from'], el['to'])
    return {'textures': {'t': tex, 'particle': tex}, 'elements': elements}, atlas


# ---------------------------------------------------------------- peintures
def corrugate(period, depth=.12, vertical=True):
    def f(im):
        px = im.load()
        w, h = im.size
        for y in range(h):
            for x in range(w):
                p = (x if vertical else y) % period
                k = 1 + depth if p == 0 else (1 - depth if p == period // 2 else 1)
                r, g, b, a = px[x, y]
                px[x, y] = mul((r, g, b), k) + (a,)
    return f


def rust(n=14, seed=1, col=(110, 62, 34)):
    def f(im):
        rng = random.Random(seed)
        with Layer(im) as d:
            w, h = im.size
            for _ in range(n):
                x = rng.randint(0, w - 1)
                L = rng.randint(h // 6, h // 2)
                y0 = rng.choice([0, rng.randint(0, h // 2)])
                d.line([x, y0, x, min(h - 1, y0 + L)], fill=col + (rng.randint(40, 110),), width=1)
            for y in range(h - max(2, h // 6), h):  # la saleté du bas
                d.line([0, y, w, y], fill=(60, 50, 40, 26 + 6 * (y - h + h // 6)))
    return f


def text(t, rel_x, rel_y, rel_h, col=(240, 240, 236), anchor='lm'):
    def f(im):
        with Layer(im) as d:
            w, h = im.size
            d.text((rel_x * w, rel_y * h), t, font=font(rel_h * h), fill=col + (255,), anchor=anchor)
    return f


def chain(*fs):
    def f(im):
        for g in fs:
            g(im)
    return f


def rect(x0, y0, x1, y1, col, alpha=255, outline=None):
    """Rectangle en coordonnées relatives (0..1) de la face."""
    def f(im):
        with Layer(im) as d:
            w, h = im.size
            X0, Y0 = x0 * w, y0 * h
            d.rectangle([X0, Y0, max(X0, x1 * w - 1), max(Y0, y1 * h - 1)], fill=col + (alpha,), outline=(outline + (255,)) if outline else None)
    return f


def vlines(xs, col, alpha=255, y0=0, y1=1):
    def f(im):
        with Layer(im) as d:
            w, h = im.size
            for x in xs:
                d.line([x * w, y0 * h, x * w, y1 * h - 1], fill=col + (alpha,))
    return f


def hlines(ys, col, alpha=255, x0=0, x1=1):
    def f(im):
        with Layer(im) as d:
            w, h = im.size
            for y in ys:
                d.line([x0 * w, y * h, x1 * w - 1, y * h], fill=col + (alpha,))
    return f


def glass(tint=(48, 60, 72), frame=None):
    """Vitre : sombre, un reflet en biais, un liseré."""
    def f(im):
        w, h = im.size
        base = ImageDraw.Draw(im)
        for y in range(h):
            base.line([0, y, w, y], fill=mul(tint, 1.15 - .3 * y / max(1, h)) + (255,))
        with Layer(im) as d:
            for k in (0.25, 0.55):
                x = k * w
                d.polygon([(x, 0), (x + w * .12, 0), (x - h * .5 + w * .12, h), (x - h * .5, h)], fill=(200, 215, 225, 60))
            if frame:
                d.rectangle([0, 0, w - 1, h - 1], outline=frame + (255,))
    return f


def wheel(tire=(26, 26, 28), rim=(170, 172, 178)):
    def f(im):
        d = ImageDraw.Draw(im, 'RGBA')
        w, h = im.size
        cx, cy, r = w / 2, h / 2, min(w, h) / 2
        d.rectangle([0, 0, w, h], fill=mul(tire, .8) + (255,))  # opaque : pas de trous qui scintillent au loin
        d.ellipse([cx - r, cy - r, cx + r - 1, cy + r - 1], fill=tire + (255,))
        d.ellipse([cx - r * .58, cy - r * .58, cx + r * .58 - 1, cy + r * .58 - 1], fill=rim + (255,))
        d.ellipse([cx - r * .2, cy - r * .2, cx + r * .2 - 1, cy + r * .2 - 1], fill=mul(rim, .6) + (255,))
        for k in range(5):
            a = k * 2 * math.pi / 5
            d.line([cx, cy, cx + math.cos(a) * r * .5, cy + math.sin(a) * r * .5], fill=mul(rim, .75) + (255,))
    return f


def rings(col=(255, 236, 190)):
    """La lentille d'un projecteur : anneaux de Fresnel, centre plus clair."""
    def f(im):
        with Layer(im) as d:
            w, h = im.size
            cx, cy = w / 2, h / 2
            r = min(w, h) / 2 - 1
            d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=col + (255,))
            for k in range(1, 5):
                rr = r * k / 5
                d.ellipse([cx - rr, cy - rr, cx + rr, cy + rr], outline=mul(col, .88) + (255,))
            d.ellipse([cx - r * .25, cy - r * .25, cx + r * .25, cy + r * .25], fill=(255, 252, 236, 255))
    return f


# ---------------------------------------------------------------- les conteneurs (échelle 4 : 1 unité = 25 cm)
def container(name, color, length_m, brand, code, seed):
    L = length_m * 4
    x0, x1 = 8 - L / 2, 8 + L / 2
    z0, z1 = 8 - 4.88, 8 + 4.88
    H = 10.36
    dark, steel = mul(color, .72), (150, 150, 146)
    side = chain(corrugate(4, .14), rust(int(L / 2), seed), text(brand, .06, .42, .22), text(code, .7, .12, .07, anchor='lm'),
                 text('22G1' if length_m < 8 else '45G1', .7, .2, .06))
    end_doors = chain(corrugate(4, .08, vertical=False), vlines([.5], mul(color, .5)), rust(6, seed + 1),
                      text(code, .1, .1, .07), rect(.06, .78, .44, .86, (230, 230, 226), 200))
    boxes = [
        Box((x0, .4, z0), (x1, 10.0, z1), color, {'north': side, 'south': side, 'west': chain(corrugate(4, .14), rust(6, seed + 2)),
                                                 'east': end_doors, 'up': corrugate(4, .06, vertical=True)}, grain=7),
        Box((x0, 10.0, z0 - .12), (x1, H, z0 + .5), dark), Box((x0, 10.0, z1 - .5), (x1, H, z1 + .12), dark),
        Box((x0, 0, z0 - .12), (x1, .6, z0 + .5), dark), Box((x0, 0, z1 - .5), (x1, .6, z1 + .12), dark),
    ]
    for cx in (x0, x1 - .6):  # les montants d'angle et les pièces de coin
        for cz in (z0 - .12, z1 - .48):
            boxes.append(Box((cx, 0, cz), (cx + .6, H, cz + .6), dark))
            boxes.append(Box((cx - .05, 0, cz - .05), (cx + .65, .7, cz + .65), steel))
            boxes.append(Box((cx - .05, H - .7, cz - .05), (cx + .65, H + .05, cz + .65), steel))
    for bz in (z0 + 1.6, z0 + 3.2, z1 - 3.2, z1 - 1.6):  # les barres de verrouillage des portes
        boxes.append(Box((x1, .8, bz - .14), (x1 + .28, 9.6, bz + .14), steel, edge=.6))
        boxes.append(Box((x1, 4.4, bz - .14), (x1 + .5, 4.8, bz + .9), steel, edge=.6))
    return name, boxes, 4


CONTAINER_COLORS = {'rouge': (160, 52, 38), 'bleu': (42, 74, 124), 'vert': (58, 92, 62), 'orange': (188, 94, 38),
                    'gris': (132, 136, 136), 'jaune': (196, 160, 50), 'bordeaux': (108, 40, 44), 'blanc': (204, 204, 196)}
BRANDS = {'rouge': 'TAKUMA LINES', 'bleu': 'NORDMARE', 'vert': 'EVERGROVE', 'orange': 'SOLMAR', 'gris': 'TRITON',
          'jaune': 'HANSEA', 'bordeaux': 'TAKUMA LINES', 'blanc': 'CAPLINE'}


# ---------------------------------------------------------------- les voitures (échelle 2 : 1 unité = 12,5 cm)
def car(name, color, kind, plate='1996 TK 75'):
    """Une voiture des années 90 : berline, citadine ou break. L'avant regarde le nord (-z)."""
    L = {'berline': 35.2, 'citadine': 29.6, 'break': 36.0}[kind]
    zf, zb = 8 - L / 2, 8 + L / 2
    x0, x1 = 1.2, 14.8
    dark = (34, 34, 36)
    body = color
    door_lines = vlines([.34, .62], mul(body, .62), y0=.05, y1=.95)
    handles = chain(rect(.3, .25, .34, .32, (40, 40, 42)), rect(.58, .25, .62, .32, (40, 40, 42)))
    side_trim = rect(0, .78, 1, .9, (30, 30, 32))
    wheel_zf, wheel_zb = zf + 5.6, zb - 5.6
    side = chain(door_lines, handles, side_trim)
    front = chain(rect(.05, .2, .28, .5, (245, 238, 200), outline=(120, 120, 120)), rect(.72, .2, .95, .5, (245, 238, 200), outline=(120, 120, 120)),
                  rect(.32, .25, .68, .5, (26, 26, 28)), hlines([.3, .38, .46], (60, 60, 62), x0=.33, x1=.67))
    back = chain(rect(.04, .2, .26, .55, (176, 26, 24), outline=(90, 10, 10)), rect(.74, .2, .96, .55, (176, 26, 24), outline=(90, 10, 10)),
                 rect(.36, .45, .64, .78, (236, 202, 40)), text(plate, .5, .62, .2, (20, 20, 20), 'mm'))
    boxes = [
        Box((x0, 1.6, zf + .6), (x1, 5.8, zb - .6), body, {'east': side, 'west': side, 'north': front, 'south': back}),
        Box((x0 - .2, 1.6, zf), (x1 + .2, 3.4, zf + .6), (62, 62, 64)),   # pare-chocs
        Box((x0 - .2, 1.6, zb - .6), (x1 + .2, 3.4, zb), (62, 62, 64)),
    ]
    roof_col = mul(body, 1.04)
    if kind == 'berline':
        c0, c1 = zf + 12.2, zb - 9.0
    elif kind == 'citadine':
        c0, c1 = zf + 10.2, zb - 1.2
    else:
        c0, c1 = zf + 12.2, zb - 1.2
    cab = chain(glass(frame=(150, 150, 152)), vlines([.5], body))
    boxes.append(Box((x0 + .8, 5.8, c0), (x1 - .8, 10.4, c1), roof_col, {'east': cab, 'west': cab, 'south': glass(frame=(150, 150, 152)),
                                                                          'north': glass(frame=(150, 150, 152))}))
    # pare-brise incliné devant la cabine, lunette arrière inclinée (berline)
    boxes.append(Box((x0 + .9, 5.8, c0 - 2.2), (x1 - .9, 10.2, c0 - 2.0), (52, 64, 76), {'north': glass(), 'south': glass()},
                     rot={'angle': 22.5, 'axis': 'x', 'origin': [8, 5.8, c0 - 2.0]}))
    if kind == 'berline':
        boxes.append(Box((x0 + .9, 5.8, c1 + 2.0), (x1 - .9, 10.2, c1 + 2.2), (52, 64, 76), {'north': glass(), 'south': glass()},
                         rot={'angle': -22.5, 'axis': 'x', 'origin': [8, 5.8, c1 + 2.0]}))
    for x in (x0 + .2, x1 - .9):  # rétroviseurs
        boxes.append(Box((x - .5 if x < 8 else x + .2, 7.0, c0 - .6), (x + .2 if x < 8 else x + .9, 8.0, c0 + .4), dark))
    for zc in (wheel_zf, wheel_zb):  # les roues
        for (wx0, wx1) in ((x0 - .4, x0 + 1.8), (x1 - 1.8, x1 + .4)):
            boxes.append(Box((wx0, 0, zc - 2.4), (wx1, 4.8, zc + 2.4), (28, 28, 30), {'east': wheel(), 'west': wheel()}, edge=.3))
    return name, boxes, 2


def van(name='camion_prod', color=(232, 232, 226)):
    """Le camion de l'équipe : grand fourgon blanc, « TAKUMA PRODUCTIONS » sur les flancs."""
    zf, zb = -12.0, 28.0
    x0, x1 = 0.2, 15.8
    stripe = (178, 34, 32)
    lettering = chain(rect(0, .52, 1, .6, stripe), text('TAKUMA', .3, .38, .16, (30, 30, 34), 'mm'), text('PRODUCTIONS', .3, .47, .07, (30, 30, 34), 'mm'), vlines([.3, .58], mul(color, .7), y0=.1, y1=.92),
                      rect(.31, .08, .56, .32, (52, 62, 74)))
    front_cab = chain(rect(.04, .55, .26, .72, (245, 238, 200), outline=(120, 120, 120)), rect(.74, .55, .96, .72, (245, 238, 200), outline=(120, 120, 120)),
                      rect(.3, .58, .7, .74, (30, 30, 32)), rect(.38, .82, .62, .94, (236, 236, 230)))
    back = chain(vlines([.5], mul(color, .6)), rect(.1, .1, .46, .4, (52, 62, 74)), rect(.54, .1, .9, .4, (52, 62, 74)),
                 rect(.04, .62, .14, .8, (176, 26, 24)), rect(.86, .62, .96, .8, (176, 26, 24)), rect(.38, .8, .62, .9, (236, 202, 40)))
    boxes = [
        Box((x0, 1.8, zf + 8.0), (x1, 19.2, zb - .5), color, {'east': lettering, 'west': lettering, 'south': back}, grain=3),
        Box((x0, 1.8, zf + .5), (x1, 10.0, zf + 8.0), color, {'north': front_cab}),
        Box((x0 + .3, 10.0, zf + 2.5), (x1 - .3, 16.6, zf + 8.0), color, {'north': glass(frame=(140, 140, 142)),
                                                                           'east': glass(frame=(140, 140, 142)), 'west': glass(frame=(140, 140, 142))}),
        Box((x0 + .4, 10.0, zf + 2.3), (x1 - .4, 16.2, zf + 2.5), (52, 64, 76), {'north': glass(), 'south': glass()},
            rot={'angle': 22.5, 'axis': 'x', 'origin': [8, 10.0, zf + 2.5]}),
        Box((x0 - .2, 1.8, zf), (x1 + .2, 3.8, zf + .5), (60, 60, 62)),
        Box((x0 - .2, 1.8, zb - .5), (x1 + .2, 3.8, zb), (60, 60, 62)),
        Box((x0 + .5, 19.2, zf + 10), (x1 - .5, 19.8, zb - 2), (150, 150, 148)),  # la galerie
    ]
    for zc in (zf + 5.2, zb - 6.0):
        for (wx0, wx1) in ((x0 - .4, x0 + 2.0), (x1 - 2.0, x1 + .4)):
            boxes.append(Box((wx0, 0, zc - 2.7), (wx1, 5.4, zc + 2.7), (28, 28, 30), {'east': wheel(), 'west': wheel()}, edge=.3))
    return name, boxes, 4


# ---------------------------------------------------------------- les sièges (échelle 1)
WOOD, CANVAS = (172, 130, 84), (28, 28, 30)


def director_chair(name, label):
    canvas_back = chain(text(label, .5, .52, .5 if len(label) < 9 else .36, (236, 236, 230), 'mm'))
    boxes = [
        Box((2.5, 7.2, 3.5), (13.5, 7.9, 12.5), CANVAS, grain=4),                       # l'assise en toile
        Box((2.0, 11.0, 12.6), (14.0, 15.6, 13.1), CANVAS, {'north': canvas_back, 'south': canvas_back}, grain=4),
        Box((1.5, 6.8, 3.0), (2.5, 7.6, 13.0), WOOD), Box((13.5, 6.8, 3.0), (14.5, 7.6, 13.0), WOOD),  # longerons
        Box((1.5, 10.6, 3.5), (2.5, 11.4, 13.0), WOOD), Box((13.5, 10.6, 3.5), (14.5, 11.4, 13.0), WOOD),  # accoudoirs
        Box((1.5, 7.6, 3.5), (2.5, 10.6, 4.3), WOOD), Box((13.5, 7.6, 3.5), (14.5, 10.6, 4.3), WOOD),
        Box((1.5, 7.6, 12.2), (2.5, 16.2, 13.0), WOOD), Box((13.5, 7.6, 12.2), (14.5, 16.2, 13.0), WOOD),  # montants du dos
    ]
    for x in (1.6, 13.6):  # les pieds en X
        boxes.append(Box((x, 0, 7.5), (x + .8, 9.0, 8.3), WOOD, rot={'angle': 45, 'axis': 'x', 'origin': [x + .4, 3.6, 7.9]}))
        boxes.append(Box((x, 0, 7.5), (x + .8, 9.0, 8.3), WOOD, rot={'angle': -45, 'axis': 'x', 'origin': [x + .4, 3.6, 7.9]}))
    boxes.append(Box((1.6, 0, 3.0), (14.4, .6, 3.8), WOOD))
    boxes.append(Box((1.6, 0, 12.2), (14.4, .6, 13.0), WOOD))
    return name, boxes, 4


def folding_chair(name='chaise_pliante', seat=(52, 70, 120)):
    metal = (150, 152, 156)
    boxes = [
        Box((3, 7.2, 3.5), (13, 8.0, 12.0), seat),
        Box((3.2, 10.5, 11.8), (12.8, 15.0, 12.6), seat),
        Box((3, 0, 3.5), (3.7, 8.0, 4.2), metal), Box((12.3, 0, 3.5), (13, 8.0, 4.2), metal),
        Box((3, 0, 11.8), (3.7, 15.6, 12.5), metal), Box((12.3, 0, 11.8), (13, 15.6, 12.5), metal),
        Box((3, 3.0, 4.2), (3.7, 3.6, 11.8), metal), Box((12.3, 3.0, 4.2), (13, 3.6, 11.8), metal),
    ]
    return name, boxes, 2


# ---------------------------------------------------------------- l'équipement du tournage
BLACK, ALU = (30, 30, 32), (176, 178, 182)


def film_light(name='projecteur'):
    """Projecteur de Fresnel sur pied (échelle 1,5 : 1 unité = 9,4 cm). Lentille au nord, à part (allumée)."""
    boxes = [
        Box((7.6, 2.0, 7.6), (8.4, 19.0, 8.4), ALU, edge=.6),
        Box((7.3, 2.0, 7.3), (8.7, 3.0, 8.7), BLACK),
        Box((4.4, 20.0, 5.0), (11.6, 26.0, 13.0), BLACK, {'south': chain(vlines([.2, .35, .5, .65, .8], (60, 60, 64)))}),  # la tête
        Box((3.6, 19.0, 8.6), (4.4, 23.5, 9.4), BLACK), Box((11.6, 19.0, 8.6), (12.4, 23.5, 9.4), BLACK),  # la lyre
        Box((3.6, 18.6, 8.6), (12.4, 19.4, 9.4), BLACK),
        Box((4.4, 25.8, 2.4), (11.6, 26.0, 5.0), BLACK, rot={'angle': 22.5, 'axis': 'x', 'origin': [8, 26.0, 5.0]}),  # volets
        Box((4.4, 20.0, 2.4), (11.6, 20.2, 5.0), BLACK, rot={'angle': -22.5, 'axis': 'x', 'origin': [8, 20.0, 5.0]}),
    ]
    for ang, axis in ((22.5, 'x'), (-22.5, 'x'), (22.5, 'z'), (-22.5, 'z')):  # le pied, quatre jambes écartées
        boxes.append(Box((7.55, 0, 7.55), (8.45, 9.0, 8.45), ALU, rot={'angle': ang, 'axis': axis, 'origin': [8, 9.0, 8]}, edge=.5))
    return name, boxes, 2


def film_lens(name='projecteur_lentille'):
    return name, [Box((5.0, 20.6, 4.8), (11.0, 25.4, 5.0), (255, 236, 190), {'north': rings(), 'south': rings()}, edge=0)], 4


def camera_rig(name='camera_pied'):
    """La caméra 35 mm sur son trépied : objectif au nord, magasin à pellicule sur le dessus."""
    body = (58, 60, 64)
    boxes = [
        Box((5.5, 13.0, 4.0), (10.5, 18.5, 13.0), body, {'east': rect(.2, .3, .6, .7, (80, 82, 88)), 'west': text('35', .5, .5, .3, (200, 200, 196), 'mm')}),
        Box((6.5, 14.2, 0.8), (9.5, 17.2, 4.0), BLACK),                                    # l'objectif
        Box((6.8, 14.5, 0.6), (9.2, 16.9, 0.8), (60, 80, 96), {'north': glass((40, 52, 64))}),
        Box((5.0, 12.8, -1.5), (11.0, 18.8, 0.6), BLACK, skip=('north',)),                # le pare-soleil
        Box((6.0, 18.5, 4.5), (10.0, 23.5, 8.5), body, {'east': wheel((40, 40, 44), (90, 92, 96)), 'west': wheel((40, 40, 44), (90, 92, 96))}),
        Box((6.0, 18.5, 8.6), (10.0, 23.5, 12.6), body, {'east': wheel((40, 40, 44), (90, 92, 96)), 'west': wheel((40, 40, 44), (90, 92, 96))}),
        Box((10.5, 15.5, 10.0), (12.5, 17.0, 14.5), BLACK),                                # le viseur
        Box((6.5, 11.5, 6.0), (9.5, 13.0, 11.0), BLACK),                                   # la tête du trépied
        Box((7.6, 7.0, 7.6), (8.4, 11.5, 8.4), ALU),
    ]
    for ang, axis in ((22.5, 'x'), (-22.5, 'x'), (22.5, 'z')):
        boxes.append(Box((7.5, 0, 7.5), (8.5, 9.0, 8.5), ALU, rot={'angle': ang, 'axis': axis, 'origin': [8, 9.0, 8]}, edge=.5))
    return name, boxes, 2


def monitor_cart(name='chariot_ecrans'):
    plastic = (190, 186, 176)
    def screen(im):
        d = ImageDraw.Draw(im, 'RGBA')
        w, h = im.size
        d.rectangle([0, 0, w, h], fill=(40, 40, 42, 255))
        d.rectangle([w * .1, h * .12, w * .9 - 1, h * .84], fill=(40, 70, 64, 255))
        for k, c in enumerate([(220, 220, 220), (220, 220, 40), (40, 220, 220), (40, 200, 40), (210, 40, 210), (210, 40, 40), (40, 40, 210)]):
            d.rectangle([w * (.1 + .8 * k / 7), h * .12, w * (.1 + .8 * (k + 1) / 7) - 1, h * .55], fill=c + (255,))
    boxes = [
        Box((1.5, 8.0, 4.0), (14.5, 9.0, 12.0), BLACK), Box((1.5, 2.0, 4.0), (14.5, 2.8, 12.0), BLACK),
        Box((2.5, 9.0, 5.0), (7.5, 14.0, 11.0), plastic, {'south': screen}),
        Box((8.5, 9.0, 5.0), (13.5, 14.0, 11.0), plastic, {'south': screen}),
    ]
    for x in (1.5, 13.8):
        for z in (4.0, 11.3):
            boxes.append(Box((x, 0.8, z), (x + .7, 8.0, z + .7), ALU))
            boxes.append(Box((x - .1, 0, z - .1), (x + .8, .8, z + .8), BLACK))
    return name, boxes, 2


def road_case(name='caisse_route', label='CAM A'):
    latch = chain(rect(.2, .35, .3, .55, ALU), rect(.7, .35, .8, .55, ALU), text(label, .5, .78, .2, (236, 236, 230), 'mm'))
    boxes = [Box((1.5, 0.5, 3.5), (14.5, 9.0, 12.5), BLACK, {'north': latch, 'south': latch}),
             Box((1.3, 0.3, 3.3), (14.7, 1.3, 12.7), ALU), Box((1.3, 8.4, 3.3), (14.7, 9.2, 12.7), ALU)]
    for x in (1.3, 13.9):
        for z in (3.3, 11.9):
            boxes.append(Box((x, 0.3, z), (x + .8, 9.2, z + .8), ALU))
    return name, boxes, 4


def cone(name='plot'):
    orange, white = (232, 96, 30), (236, 236, 232)
    return name, [
        Box((3.5, 0, 3.5), (12.5, 1.0, 12.5), (40, 40, 42)),
        Box((5.0, 1.0, 5.0), (11.0, 4.0, 11.0), orange),
        Box((5.6, 4.0, 5.6), (10.4, 6.0, 10.4), white),
        Box((6.2, 6.0, 6.2), (9.8, 9.0, 9.8), orange),
        Box((6.9, 9.0, 6.9), (9.1, 12.0, 9.1), orange),
    ], 2


def toilet(name='toilettes'):
    """Toilettes de chantier (échelle 1,5)."""
    blue, white = (40, 86, 160), (230, 230, 226)
    door = chain(rect(.12, .06, .88, .97, mul(blue, .9), outline=mul(blue, .6)), rect(.72, .45, .8, .55, (220, 220, 220)),
                 text('WC', .5, .2, .1, (236, 236, 230), 'mm'), rect(.62, .1, .8, .16, (200, 40, 40)))
    return name, [
        Box((2.0, 0, 2.0), (14.0, 22.0, 14.0), blue, {'north': door, 'east': vlines([.25, .5, .75], mul(blue, .8)), 'west': vlines([.25, .5, .75], mul(blue, .8))}),
        Box((1.5, 22.0, 1.5), (14.5, 24.5, 14.5), white),
        Box((3.0, 24.5, 3.0), (13.0, 25.0, 13.0), white),
        Box((1.8, 0, 1.8), (14.2, .8, 14.2), (60, 60, 64)),
    ], 2


def trailer(name, label):
    """La caravane des loges (échelle 3 : 1 unité = 19 cm), années 90 : blanche, bande brune, vitres teintées."""
    white, band = (232, 228, 218), (140, 96, 58)
    side = chain(rect(0, .55, 1, .62, band), rect(0, .64, 1, .66, mul(band, 1.2)), rect(.1, .18, .3, .42, (60, 64, 70), outline=(180, 180, 176)),
                 rect(.62, .18, .9, .42, (60, 64, 70), outline=(180, 180, 176)), rect(.38, .14, .53, .9, mul(white, .93), outline=(150, 150, 146)),
                 rect(.5, .5, .52, .56, (60, 60, 60)), text(label, .45, .07, .12, (90, 70, 50), 'mm'))
    plain = chain(rect(0, .55, 1, .62, band), rect(.15, .2, .85, .42, (60, 64, 70), outline=(180, 180, 176)))
    boxes = [
        Box((2.2, 2.6, -8.0), (13.8, 15.6, 24.0), white, {'east': side, 'west': side, 'north': plain, 'south': plain}),
        Box((2.6, 15.6, -7.0), (13.4, 16.2, 23.0), mul(white, .9)),
        Box((6.0, 16.2, 4.0), (10.0, 17.2, 10.0), (200, 200, 196)),  # la clim
        Box((7.4, 1.4, -14.0), (8.6, 2.4, -8.0), (60, 60, 64)),      # le timon
        Box((7.0, 0, -13.4), (9.0, 1.4, -12.6), (60, 60, 64)),
    ]
    for (wx0, wx1) in ((1.6, 3.2), (12.8, 14.4)):
        boxes.append(Box((wx0, 0, 5.6), (wx1, 4.0, 9.6), (28, 28, 30), {'east': wheel(), 'west': wheel()}, edge=.3))
    return name, boxes, 4


# ---------------------------------------------------------------- l'enseigne, l'éclairage, le matériel
def sign_plateau(name='enseigne_plateau'):
    """L'enseigne du plateau, fixée sur la façade (échelle 4) : panneau bleu nuit, lettres blanches, liseré."""
    navy, cream = (28, 36, 60), (240, 236, 224)
    def face(im):
        with Layer(im) as d:
            w, h = im.size
            d.rectangle([2, 2, w - 3, h - 3], outline=cream + (255,), width=2)
            d.text((w / 2, h * .46), 'PLATEAU 4', font=font(h * .48), fill=cream + (255,), anchor='mm')
            d.text((w / 2, h * .8), 'STUDIOS TAKUMA', font=font(h * .17), fill=(214, 186, 106, 255), anchor='mm')
    return name, [
        Box((-4.0, 0, 7.4), (20.0, 6.0, 8.6), navy, {'north': face}, grain=3),
        Box((-4.4, -0.4, 8.6), (20.4, 6.4, 9.0), (60, 60, 64)),       # le cadre contre le mur
        Box((0.0, 6.0, 7.8), (0.6, 7.6, 8.4), (40, 40, 44)), Box((15.4, 6.0, 7.8), (16.0, 7.6, 8.4), (40, 40, 44)),
        Box((-0.6, 7.6, 6.2), (1.2, 8.4, 8.4), (40, 40, 44)), Box((14.8, 7.6, 6.2), (16.6, 8.4, 8.4), (40, 40, 44)),  # les lampes
    ], 4


def balloon(name='ballon_eclairage'):
    """Ballon éclairant (échelle 3) : une grosse sphère douce, à poser en haut de son mât (allumé)."""
    white = (250, 248, 240)
    return name, [Box((3, 2, 3), (13, 14, 13), white, edge=0, grain=2), Box((2, 4, 4), (14, 12, 12), white, edge=0, grain=2),
                  Box((4, 4, 2), (12, 12, 14), white, edge=0, grain=2), Box((4, 0.5, 4), (12, 15.5, 12), white, edge=0, grain=2)], 2


def mast(name='mat'):
    return name, [Box((7.4, 0, 7.4), (8.6, 30, 8.6), ALU, edge=.5), Box((6.0, 0, 6.0), (10.0, 1.2, 10.0), (40, 40, 44)),
                  Box((7.0, 30, 7.0), (9.0, 31, 9.0), (40, 40, 44))], 2


def generator(name='groupe_electrogene'):
    """Groupe électrogène sur roues (échelle 1,5)."""
    body, dark = (196, 164, 40), (40, 40, 42)
    side = chain(rect(.08, .2, .55, .8, dark), hlines([.3, .4, .5, .6, .7], (70, 70, 72), x0=.1, x1=.53), rect(.65, .3, .9, .55, (220, 220, 214)),
                 text('15 kVA', .77, .42, .14, (30, 30, 30), 'mm'), text('TAKUMA', .3, .1, .12, dark, 'mm'))
    return name, [
        Box((1, 2, 3), (15, 11, 13), body, {'east': side, 'west': side, 'north': rect(.2, .2, .8, .8, dark), 'south': rect(.2, .2, .8, .8, dark)}),
        Box((1.5, 11, 6), (14.5, 12, 10), dark),
        Box((3, 0, 1.6), (6, 3, 3.4), (28, 28, 30), {'north': wheel(), 'south': wheel()}),
        Box((10, 0, 1.6), (13, 3, 3.4), (28, 28, 30), {'north': wheel(), 'south': wheel()}),
        Box((3, 0, 12.6), (6, 3, 14.4), (28, 28, 30), {'north': wheel(), 'south': wheel()}),
        Box((10, 0, 12.6), (13, 3, 14.4), (28, 28, 30), {'north': wheel(), 'south': wheel()}),
        Box((12.5, 12, 9), (13.5, 15, 10), dark),   # le pot d'échappement
    ], 2


def reflector(name='reflecteur'):
    """Réflecteur argenté sur pied (échelle 1,5), tourné vers le nord."""
    def silver(im):
        with Layer(im) as d:
            w, h = im.size
            for k in range(0, w + h, 3):
                d.line([k, 0, k - h, h], fill=(255, 255, 255, 60))
    return name, [
        Box((2, 10, 7.6), (14, 22, 8.4), (206, 210, 216), {'north': silver}, rot={'angle': 22.5, 'axis': 'x', 'origin': [8, 16, 8]}),
        Box((7.6, 0, 7.6), (8.4, 16, 8.4), ALU),
    ] + [Box((7.55, 0, 7.55), (8.45, 6.0, 8.45), ALU, rot={'angle': a, 'axis': x, 'origin': [8, 6.0, 8]}) for a, x in ((22.5, 'x'), (-22.5, 'x'), (22.5, 'z'))], 2


def flag(name='drapeau_noir'):
    """Drapeau noir sur pied (échelle 1,5)."""
    return name, [
        Box((3, 12, 7.7), (13, 24, 8.3), (20, 20, 22), grain=8),
        Box((7.6, 0, 7.6), (8.4, 24, 8.4), ALU), Box((2.5, 23.6, 7.6), (13.5, 24.4, 8.4), ALU),
    ] + [Box((7.55, 0, 7.55), (8.45, 6.0, 8.45), ALU, rot={'angle': a, 'axis': x, 'origin': [8, 6.0, 8]}) for a, x in ((22.5, 'x'), (-22.5, 'x'), (22.5, 'z'))], 2


# ---------------------------------------------------------------- les petits magasins (échelle 4 : 1 unité = 25 cm)
def shop(name, wall, sign_bg, sign_fg, label, window, awning=None):
    """Une boutique de plain-pied des années 90 : vitrine, porte vitrée, bandeau d'enseigne, store, façade au nord."""
    def facade(im):
        w, h = im.size
        with Layer(im) as d:
            d.rectangle([0, h * .7, w, h], fill=mul(wall, .8) + (255,))                       # soubassement
            d.rectangle([w * .06, h * .05, w * .94, h * .22], fill=sign_bg + (255,))          # le bandeau
            d.text((w / 2, h * .135), label, font=font(h * .13), fill=sign_fg + (255,), anchor='mm')
            d.rectangle([w * .06, h * .3, w * .62, h * .9], fill=(34, 40, 46, 255), outline=(70, 70, 74, 255), width=2)  # la vitrine
            d.rectangle([w * .7, h * .3, w * .9, h * .98], fill=(40, 48, 56, 255), outline=(70, 70, 74, 255), width=2)  # la porte
            d.rectangle([w * .86, h * .6, w * .875, h * .7], fill=(200, 200, 200, 255))
            window(d, w * .06, h * .3, w * .62, h * .9)
            d.polygon([(w * .1, h * .3), (w * .2, h * .3), (w * .12, h * .9), (w * .06, h * .9)], fill=(255, 255, 255, 30))
    side = chain(vlines([.9], mul(wall, .7)), hlines([.7], mul(wall, .85)))
    boxes = [
        Box((-8, 0, -4), (24, 17, 20), wall, {'north': facade, 'east': side, 'west': side}, grain=5),
        Box((-8.4, 17, -4.4), (24.4, 18, 20.4), mul(wall, .75)),                             # l'acrotère
        Box((14, 18, 6), (20, 21, 11), (190, 190, 186)),                                       # la clim du toit
    ]
    if awning:
        def stripes(im):
            with Layer(im) as d:
                w, h = im.size
                for x in range(0, w, 8):
                    d.rectangle([x, 0, x + 3, h], fill=awning + (255,))
        # au-dessus de la vitrine (vue de la rue, la gauche de la façade est du côté des x hauts)
        boxes.append(Box((4.0, 12.0, -7.0), (22.6, 12.4, -4.0), (236, 236, 230), {'up': stripes, 'down': stripes, 'north': stripes},
                         rot={'angle': -22.5, 'axis': 'x', 'origin': [8, 12.4, -4.0]}))
    return name, boxes, 4


def videoclub_window(d, x0, y0, x1, y1):
    cols = [(180, 40, 40), (40, 90, 170), (220, 180, 40), (40, 140, 80), (150, 60, 150)]
    w = (x1 - x0) / 6
    for k in range(5):  # affiches de films (inventés)
        d.rectangle([x0 + w * (k + .3), y0 + (y1 - y0) * .12, x0 + w * (k + 1.1), y0 + (y1 - y0) * .55], fill=cols[k] + (255,))
    for k in range(10):  # rayons de cassettes
        d.rectangle([x0 + (x1 - x0) * k / 10 + 2, y0 + (y1 - y0) * .65, x0 + (x1 - x0) * (k + 1) / 10, y0 + (y1 - y0) * .85], fill=(20 + k * 7, 20, 40, 255))
    d.text((x0 + (x1 - x0) * .5, y0 + (y1 - y0) * .6), 'NOUVEAUTÉS VHS', font=font((y1 - y0) * .09), fill=(255, 90, 160, 255), anchor='mm')


def tabac_window(d, x0, y0, x1, y1):
    for k in range(6):  # les journaux
        d.rectangle([x0 + (x1 - x0) * (k * .16 + .03), y0 + (y1 - y0) * .2, x0 + (x1 - x0) * (k * .16 + .15), y0 + (y1 - y0) * .5],
                    fill=(230, 226, 214, 255), outline=(120, 120, 120, 255))
    d.text((x0 + (x1 - x0) * .5, y0 + (y1 - y0) * .72), 'LOTO  PRESSE  CONFISERIE', font=font((y1 - y0) * .08), fill=(240, 220, 120, 255), anchor='mm')


def laverie_window(d, x0, y0, x1, y1):
    w = (x1 - x0) / 4
    for k in range(4):  # les machines à laver
        cx, cy, r = x0 + w * (k + .5), y0 + (y1 - y0) * .55, w * .3
        d.rectangle([cx - w * .42, cy - r * 1.6, cx + w * .42, cy + r * 1.6], fill=(220, 222, 224, 255))
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(90, 120, 150, 255), outline=(60, 60, 64, 255), width=2)


# ---------------------------------------------------------------- la liste
def models():
    out = []
    for i, (c, col) in enumerate(CONTAINER_COLORS.items()):
        out.append(container('conteneur_40_' + c, col, 11.7, BRANDS[c], 'TKMU %06d %d' % (419960 + i * 37, i % 10), 10 + i))
        out.append(container('conteneur_20_' + c, col, 6.06, BRANDS[c], 'TKMU %06d %d' % (219960 + i * 41, (i + 3) % 10), 40 + i))
    out += [car('voiture_berline_rouge', (150, 30, 30), 'berline', '4127 TK 75'),
            car('voiture_citadine_bleue', (44, 78, 140), 'citadine', '812 RB 92'),
            car('voiture_break_verte', (60, 92, 70), 'break', '2291 AL 93'),
            car('voiture_citadine_blanche', (220, 220, 214), 'citadine', '96 KP 94'),
            van(),
            director_chair('fauteuil_realisateur', 'RÉALISATEUR'), director_chair('fauteuil_plateau', 'PLATEAU 4'),
            folding_chair(), film_light(), film_lens(), camera_rig(), monitor_cart(), road_case('caisse_cam', 'CAM A'),
            road_case('caisse_son', 'SON'), cone(), toilet(), trailer('caravane_loges', 'LOGES'), trailer('caravane_maquillage', 'MAQUILLAGE'),
            sign_plateau(), balloon(), mast(), generator(), reflector(), flag(),
            shop('magasin_videoclub', (226, 214, 186), (30, 40, 110), (250, 214, 60), 'VIDÉO CLUB', videoclub_window, (40, 60, 150)),
            shop('magasin_tabac', (196, 120, 96), (150, 24, 24), (250, 250, 244), 'TABAC  PRESSE', tabac_window, (150, 30, 30)),
            shop('magasin_laverie', (176, 206, 196), (240, 240, 236), (30, 110, 150), 'LAVERIE', laverie_window, None)]
    return out


def footprint(boxes, scale):
    """Taille au sol en blocs (pour les barrières) : x et z min/max, hauteur, une fois agrandi, centré sur 8,8."""
    xs = [v for b in boxes for v in (b.frm[0], b.to[0])]
    ys = [v for b in boxes for v in (b.frm[1], b.to[1])]
    zs = [v for b in boxes for v in (b.frm[2], b.to[2])]
    k = scale / 16
    return {'x': [round((min(xs) - 8) * k, 3), round((max(xs) - 8) * k, 3)], 'z': [round((min(zs) - 8) * k, 3), round((max(zs) - 8) * k, 3)],
            'h': round(max(ys) * k, 3)}


SCALE = {'conteneur': 4, 'voiture': 2, 'camion': 2, 'fauteuil': 1, 'chaise': 1, 'projecteur': 1.5, 'camera': 1, 'chariot': 1,
         'caisse': 1, 'plot': 1, 'toilettes': 1.5, 'caravane': 3.6, 'enseigne': 4, 'ballon': 3, 'mat': 4, 'groupe': 1.5,
         'reflecteur': 1.5, 'drapeau': 1.5, 'magasin': 4}

if __name__ == '__main__':
    os.makedirs(os.path.join(A, 'models', 'deco'), exist_ok=True)
    os.makedirs(os.path.join(A, 'textures', 'block', 'deco'), exist_ok=True)
    manifest = {}
    for name, boxes, R in models():
        model, atlas = build(name, boxes, R)
        with open(os.path.join(A, 'models', 'deco', name + '.json'), 'w', encoding='utf-8') as f:
            json.dump(model, f, separators=(',', ':'))
        atlas.save(os.path.join(A, 'textures', 'block', 'deco', name + '.png'))
        scale = next(v for k, v in SCALE.items() if name.startswith(k))
        manifest[name] = {'scale': scale, **footprint(boxes, scale)}
        print('%-28s %4d pavés, texture %dx%d, %s' % (name, len(boxes), atlas.width, atlas.height, manifest[name]))
    with open(os.path.join(HERE, 'deco.json'), 'w', encoding='utf-8') as f:
        json.dump(manifest, f, indent=1)
