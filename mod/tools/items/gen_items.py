# Objets de l'event en vrais volumes : chaque objet est un assemblage de pavés (format des modèles Minecraft),
# avec une texture peinte face par face à 4 pixels par unité : base, dégradé de lumière, grain, arêtes
# éclairées / ombrées, et des détails dessinés (objectif, écrans, grilles, étiquettes, coutures).
# Sortie : models/item/<nom>.json + textures/item/<nom>.png dans les ressources du mod, et un paquet
# d'aperçu (aperçu.js) pour la page items.html.
import base64, io, json, math, os, random, sys
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
A = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'takuma-backrooms')
PREVIEW = sys.argv[1] if len(sys.argv) > 1 else None
R = 4                      # pixels par unité de modèle
FONT = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'takuma-backrooms', 'font', 'poppins_semibold.ttf')

MAT = {   # couleur, grain, force des arêtes, opacité
    'black': ((30, 30, 33), 5, 1.0, 255), 'dark': ((54, 55, 60), 5, 1.0, 255), 'grey': ((104, 106, 112), 5, 1.0, 255),
    'rubber': ((24, 24, 24), 9, .6, 255), 'metal': ((176, 178, 184), 6, 1.3, 255), 'brass': ((200, 152, 62), 8, 1.3, 255),
    'yellow': ((228, 178, 34), 6, 1.0, 255), 'leather': ((104, 66, 40), 12, .9, 255), 'leather2': ((84, 52, 32), 12, .9, 255),
    'paper': ((236, 226, 200), 6, .5, 255), 'red': ((182, 38, 34), 6, 1.0, 255), 'glass': ((190, 220, 232), 2, .8, 90),
    'milk': ((238, 234, 222), 3, .4, 255), 'blue': ((44, 92, 176), 6, 1.0, 255), 'navy': ((38, 44, 62), 5, 1.0, 255),
    'white': ((228, 228, 224), 4, .6, 255), 'tint': ((222, 222, 222), 7, 1.1, 255), 'cream': ((214, 206, 184), 5, .7, 255),
}


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c)


def font(px, bold=True):
    return ImageFont.truetype(FONT, px)



# ---------------------------------------------------------------- police pixel 3x5 (écrans LCD, étiquettes)
GLYPHS = dict(zip("ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789:.'-/ ", (
    "010101111101101 110101110101110 011100100100011 110101101101110 111100110100111 111100110100100 011100101101011 "
    "101101111101101 111010010010111 001001001101010 101101110101101 100100100100111 101111111101101 110101101101101 "
    "010101101101010 110101110100100 010101101110011 110101110101101 011100010001110 111010010010010 101101101101111 "
    "101101101101010 101101111111101 101101010101101 101101010010010 111001010100111 111101101101111 010110010010111 "
    "110001010100111 110001010001110 101101111001001 111100110001110 011100111101111 111001010010010 111101111101111 "
    "111101111001110 000010000010000 000000000000010 010010000000000 000000111000000 001001010100100 000000000000000").split()))
ACCENTS = str.maketrans('ÉÈÊÀÂÔÛÙÇéèêàâôûùç', 'EEEAAOUUCEEEAAOUUC')


def ptext_w(text, sc):
    return max(0, len(text) * 4 * sc - sc)


def ptext(im, x, y, text, col, sc=1):
    px = im.load()
    for i, ch in enumerate(text.upper().translate(ACCENTS)):
        g = GLYPHS.get(ch, GLYPHS[' '])
        for r in range(5):
            for c in range(3):
                if g[r * 3 + c] == '1':
                    for dy in range(sc):
                        for dx in range(sc):
                            X, Y = int(x + (i * 4 + c) * sc + dx), int(y + r * sc + dy)
                            if 0 <= X < im.width and 0 <= Y < im.height:
                                px[X, Y] = col + (255,)


def pfit(lines, w, h, maxsc=3):
    """Plus grande échelle entière qui fait tenir les lignes dans w x h."""
    for sc in range(maxsc, 0, -1):
        if max(ptext_w(l, sc) for l in lines) <= w and len(lines) * 6 * sc - sc <= h:
            return sc
    return 1

# ---------------------------------------------------------------- détails dessinés sur une face (image RGBA)
def lens(im):
    d = ImageDraw.Draw(im)
    w, h = im.size
    cx, cy, r = w / 2, h / 2, min(w, h) / 2 - 1
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(20, 20, 22, 255))
    d.ellipse([cx - r * .82, cy - r * .82, cx + r * .82, cy + r * .82], fill=(120, 122, 128, 255))
    d.ellipse([cx - r * .72, cy - r * .72, cx + r * .72, cy + r * .72], fill=(10, 10, 14, 255))
    for k in range(int(r * .62), 0, -1):          # verre : dégradé violet-bleu
        t = k / (r * .62)
        col = (int(40 + 60 * (1 - t)), int(30 + 40 * (1 - t)), int(90 + 90 * (1 - t)), 255)
        d.ellipse([cx - k, cy - k, cx + k, cy + k], fill=col)
    d.ellipse([cx - r * .45, cy - r * .5, cx - r * .15, cy - r * .2], fill=(220, 230, 255, 200))


def screen(im, lines, bg=(40, 70, 150), fg=(230, 236, 255), border=(14, 14, 16), dot=None, pad=2, size=None):
    d = ImageDraw.Draw(im)
    w, h = im.size
    d.rectangle([0, 0, w - 1, h - 1], fill=border + (255,))
    d.rectangle([pad, pad, w - 1 - pad, h - 1 - pad], fill=bg + (255,))
    for y in range(pad, h - pad, 2):                      # lignes de l'écran
        d.line([pad, y, w - 1 - pad, y], fill=shade(bg, .9) + (255,))
    lines2 = [l[1:] if dot and l.startswith('●') else l for l in lines]
    if not lines:
        return
    sc = pfit([('  ' + l) if dot and o.startswith('●') else l for l, o in zip(lines2, lines)], w - 2 * pad - 2, h - 2 * pad - 2)
    total = len(lines) * 6 * sc - sc
    y = (h - total) // 2
    for ln, orig in zip(lines2, lines):
        x = pad + 2
        if dot and orig.startswith('●'):
            d.ellipse([x, y, x + 3 * sc, y + 4 * sc], fill=dot + (255,))
            x += 5 * sc
        ptext(im, x, y, ln, fg, sc)
        y += 6 * sc


def grille(im, step=3, r=0.9, col=(10, 10, 10)):
    d = ImageDraw.Draw(im)
    w, h = im.size
    for y in range(3, h - 2, step):
        for x in range(3, w - 2, step):
            d.ellipse([x - r, y - r, x + r, y + r], fill=col + (255,))


def label(im, lines, bg=(236, 228, 204), fg=(40, 34, 26), box=None, size=None, hand=False):
    d = ImageDraw.Draw(im)
    w, h = im.size
    x0, y0, x1, y1 = box or (1, 1, w - 2, h - 2)
    d.rectangle([x0, y0, x1, y1], fill=bg + (255,))
    d.line([x0, y1, x1, y1], fill=shade(bg, .8) + (255,))
    sc = pfit(lines, x1 - x0 - 2, y1 - y0 - 2)
    total = len(lines) * 6 * sc - sc
    y = y0 + (y1 - y0 + 1 - total) // 2
    for ln in lines:
        ptext(im, (x0 + x1 + 1) / 2 - ptext_w(ln, sc) / 2, y, ln, fg, sc)
        y += 6 * sc


def stitches(im, col=(150, 150, 150), inset=2):
    d = ImageDraw.Draw(im)
    w, h = im.size
    for x in range(inset, w - inset, 3):
        d.point((x, inset), fill=col + (255,))
        d.point((x, h - 1 - inset), fill=col + (255,))


def page_lines(im, vertical=False):
    d = ImageDraw.Draw(im)
    w, h = im.size
    for i in range(0, h if not vertical else w, 2):
        c = (200, 190, 166, 255) if i % 4 == 0 else (226, 216, 190, 255)
        if vertical:
            d.line([i, 0, i, h], fill=c)
        else:
            d.line([0, i, w, i], fill=c)


def circle(im, cx, cy, r, fill, ring=None):
    d = ImageDraw.Draw(im)
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=fill + (255,), outline=(ring + (255,)) if ring else None)


def keypad(im):
    d = ImageDraw.Draw(im)
    w, h = im.size
    kw, kh = (w - 6) / 3, (h - 4) / 4
    for r in range(4):
        for c in range(3):
            x, y = 3 + c * kw, 2 + r * kh
            d.rounded_rectangle([x + .5, y + .5, x + kw - 1.5, y + kh - 1.5], radius=1.2, fill=(150, 156, 168, 255))
            d.line([x + kw / 2 - 1, y + kh / 2, x + kw / 2 + 1, y + kh / 2], fill=(50, 52, 60, 255))


# ---------------------------------------------------------------- pavés
class Box:
    def __init__(self, frm, to, mat, decal=None, skip=(), tint=False, rot=None):
        self.frm, self.to, self.mat, self.decal, self.skip, self.tint, self.rot = frm, to, mat, decal or {}, set(skip), tint, rot


def face_size(b, f):
    (x0, y0, z0), (x1, y1, z1) = b.frm, b.to
    dx, dy, dz = x1 - x0, y1 - y0, z1 - z0
    return {'north': (dx, dy), 'south': (dx, dy), 'east': (dz, dy), 'west': (dz, dy), 'up': (dx, dz), 'down': (dx, dz)}[f]


def paint(b, f, rng):
    uw, uh = face_size(b, f)
    w, h = max(1, round(uw * R)), max(1, round(uh * R))
    col, noise, edge, alpha = MAT[b.mat]
    light = 1.0                 # Minecraft ombre déjà chaque face selon son orientation
    im = Image.new('RGBA', (w, h))
    px = im.load()
    for y in range(h):
        g = 1.04 - .1 * (y / max(1, h - 1)) if f not in ('up', 'down') else 1.0
        for x in range(w):
            n = 1 + rng.uniform(-noise, noise) / 100
            k = light * g * n
            if edge:
                if x == 0 or y == 0:
                    k *= 1 + .16 * edge
                elif x == w - 1 or y == h - 1:
                    k *= 1 - .2 * edge
            px[x, y] = shade(col, k) + (alpha,)
    if f in b.decal:
        b.decal[f](im)
    return im


def build(name, boxes, display, parent_tex=None):
    rng = random.Random(name)
    faces = []
    for bi, b in enumerate(boxes):
        for f in ('north', 'south', 'east', 'west', 'up', 'down'):
            if f in b.skip:
                continue
            faces.append((bi, f, paint(b, f, rng)))
    # rangement sur étagères (2 px de marge, bords recopiés pour éviter les fuites de couleur)
    S = 64
    while True:
        x = y = shelf = 0
        place = {}
        ok = True
        for bi, f, im in sorted(faces, key=lambda t: -t[2].height):
            w, h = im.width + 2, im.height + 2
            if x + w > S:
                x, y, shelf = 0, y + shelf, 0
            if y + h > S:
                ok = False
                break
            place[(bi, f)] = (x + 1, y + 1)
            x += w
            shelf = max(shelf, h)
        if ok:
            break
        S *= 2
    atlas = Image.new('RGBA', (S, S))
    for bi, f, im in faces:
        px, py = place[(bi, f)]
        ext = im.resize((im.width + 2, im.height + 2), Image.NEAREST)
        atlas.paste(ext, (px - 1, py - 1))
        atlas.paste(im, (px, py))
    tex = f'takuma-backrooms:item/{name}'
    elements = []
    for bi, b in enumerate(boxes):
        el = {'from': list(b.frm), 'to': list(b.to), 'faces': {}}
        if b.rot:
            el['rotation'] = b.rot
        for f in ('north', 'south', 'east', 'west', 'up', 'down'):
            if f in b.skip:
                continue
            im = next(i for (j, g, i) in faces if j == bi and g == f)
            px, py = place[(bi, f)]
            u = 16 / S
            fc = {'uv': [round(px * u, 4), round(py * u, 4), round((px + im.width) * u, 4), round((py + im.height) * u, 4)], 'texture': '#t'}
            if b.tint:
                fc['tintindex'] = 1
            el['faces'][f] = fc
        elements.append(el)
    model = {'textures': {'t': tex, 'particle': tex}, 'elements': elements, 'display': display}
    return model, atlas


def write(name, model, atlas, bundle):
    os.makedirs(os.path.join(A, 'models', 'item'), exist_ok=True)
    json.dump(model, open(os.path.join(A, 'models', 'item', name + '.json'), 'w'), indent=1)
    atlas.save(os.path.join(A, 'textures', 'item', name + '.png'))
    buf = io.BytesIO()
    atlas.save(buf, 'PNG')
    bundle[name] = {'model': model, 'png': base64.b64encode(buf.getvalue()).decode()}


def rot_xyz(r, v):
    """Rotation d'affichage de Minecraft (degrés, ordre XYZ comme JOML rotationXYZ : Z, puis Y, puis X)."""
    x, y, z = v
    for axis, deg in (('z', r[2]), ('y', r[1]), ('x', r[0])):
        a = math.radians(deg)
        c, s = math.cos(a), math.sin(a)
        if axis == 'x':
            y, z = y * c - z * s, y * s + z * c
        elif axis == 'y':
            x, z = x * c + z * s, -x * s + z * c
        else:
            x, y = x * c - y * s, x * s + y * c
    return (x, y, z)


# Dans la main (troisième personne), repère de Minecraft au poing : x vers l'extérieur, y vers l'avant, z vers le haut.
# Le centre de la main est à (0, -2, 2) depuis le poing : on y amène le point de prise de l'objet, un peu en avant.
HAND = (0, 1.2, 0.6)


def grip(tp, ts, point, target=HAND):
    """Translation (pixels) qui pose le point de prise `point` du modèle dans la main."""
    v = rot_xyz(tp, tuple(ts * (c - 8) for c in point))
    return tuple(round(t - w, 3) for t, w in zip(target, v))


def disp(gui=(25, -30, 0), gs=.9, fp=(0, -12, 0), ft=(-2.5, 3.5, -0.5), fs=0.78, tp=(90, 135, 0), tt=None, ts=.5, gscale=.45, hold=(8, 4, 8)):
    if tt is None:
        tt = grip(tp, ts, hold)
    # La main gauche reprend les réglages de la droite : Minecraft les retourne lui-même.
    return {
        'gui': {'rotation': list(gui), 'translation': [0, 0, 0], 'scale': [gs] * 3},
        'firstperson_righthand': {'rotation': list(fp), 'translation': list(ft), 'scale': [fs] * 3},
        'firstperson_lefthand': {'rotation': list(fp), 'translation': list(ft), 'scale': [fs] * 3},
        'thirdperson_righthand': {'rotation': list(tp), 'translation': list(tt), 'scale': [ts] * 3},
        'thirdperson_lefthand': {'rotation': list(tp), 'translation': list(tt), 'scale': [ts] * 3},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [gscale] * 3},
        'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [.8] * 3},
        'head': {'rotation': [0, 180, 0], 'translation': [0, 13, 7], 'scale': [1, 1, 1]},
    }


# ---------------------------------------------------------------- les objets
ITEMS = {}

ITEMS['camescope'] = ([
    Box((5, 3, 3), (11, 10, 13), 'dark', {
        'south': lambda im: (circle(im, im.width * .72, im.height * .62, 3.2, (190, 30, 28), (60, 10, 10)),
                             label(im, ['REC'], bg=(54, 55, 60), fg=(200, 200, 205), box=(3, im.height - 9, 16, im.height - 3), size=5)),
        'east': lambda im: (label(im, ['TAKUMA'], bg=(54, 55, 60), fg=(225, 225, 230), box=(4, 4, im.width - 5, 10), size=6),
                            label(im, ['VHS-C  HQ'], bg=(54, 55, 60), fg=(150, 150, 160), box=(4, 12, im.width - 5, 17), size=4)),
        'up': lambda im: ImageDraw.Draw(im).rectangle([3, 6, im.width - 4, im.height - 8], outline=(30, 30, 33, 255)),
    }),
    Box((5.5, 3.3, 13), (10.5, 8, 14.6), 'black', {'south': lambda im: label(im, ['7.2V'], bg=(30, 30, 33), fg=(120, 120, 128), size=5)}),
    Box((5.2, 9.2, 10.5), (7.6, 11.6, 15.6), 'black', {'south': lambda im: circle(im, im.width / 2, im.height / 2, im.width / 2 - 1.5, (20, 30, 50), (70, 70, 76))}),
    Box((6, 4.5, .5), (10, 8.5, 3), 'black', skip=('north',)),
    Box((5.5, 4, 0), (10.5, 9, .5), 'rubber', {'north': lens}),
    Box((7, 10, 4.5), (9, 11.4, 5.5), 'rubber'),
    Box((7, 10, 10.5), (9, 11.4, 11.5), 'rubber'),
    Box((7, 11.4, 4), (9, 12.6, 12), 'rubber', {'up': lambda im: [ImageDraw.Draw(im).line([1, y, im.width - 2, y], fill=(10, 10, 10, 255)) for y in range(2, im.height - 1, 3)]}),
    Box((0.4, 4.6, 9), (4.8, 8.8, 9.6), 'grey', {'south': lambda im: screen(im, ['●REC'], dot=(230, 40, 40))}),
    Box((4.8, 5.2, 9), (5, 8.2, 9.6), 'black'),
    Box((11, 4, 4.5), (11.6, 9.2, 11.5), 'rubber', {'east': stitches}),
    Box((6, 9.6, 2.6), (6.7, 10.2, 3.3), 'red'),
], disp(gui=(20, -30, 0), gs=.95, fp=(0, -8, 0), ft=(-2.5, 3.5, -0.5), fs=0.78, tp=(90, 0, 0), hold=(11.3, 6.5, 8.5)))

ITEMS['talkie'] = ([
    Box((6, 1, 7), (10.4, 11, 10), 'black'),
    Box((5.6, 1.4, 7.2), (6, 10.6, 9.8), 'yellow'),
    Box((10.4, 1.4, 7.2), (10.8, 10.6, 9.8), 'yellow'),
    Box((6.6, 7.2, 9.95), (9.8, 10.2, 10.1), 'black', {'south': lambda im: screen(im, ['CH3'], bg=(130, 160, 90), fg=(30, 40, 20), border=(20, 20, 20), size=5)}),
    Box((6.6, 1.8, 9.95), (9.8, 6.6, 10.1), 'black', {'south': grille}),
    Box((7, 11, 8), (8.4, 12.4, 9.4), 'rubber'),
    Box((7.35, 12.4, 8.35), (8.05, 16, 9.05), 'rubber'),
    Box((8.9, 11, 8.1), (9.9, 12.2, 9.1), 'metal'),
    Box((10.8, 5.4, 8), (11.2, 8.6, 9), 'grey'),
    Box((7, 4, 6.3), (9.4, 10, 7), 'dark'),
], disp(gui=(15, -30, 0), gs=1.0, fp=(0, -10, 0), ft=(-2.5, 3.5, -0.5), fs=0.85, tp=(90, 135, 0), hold=(8.2, 4, 8.5)))

ITEMS['journal'] = ([
    Box((4, 1, 6.8), (12, 15, 7.3), 'leather'),
    Box((4, 1, 9.2), (12, 15, 9.7), 'leather', {'south': lambda im: (label(im, ['PLANS'], bg=(104, 66, 40), fg=(220, 190, 120), box=(5, 6, im.width - 6, 14), size=7),
                                                                         ImageDraw.Draw(im).rectangle([7, 20, im.width - 8, 40], fill=(238, 228, 190, 255)),
                                                                         ImageDraw.Draw(im).line([9, 36, 13, 26, 17, 30, 22, 23], fill=(180, 40, 40, 255)),
                                                                         ImageDraw.Draw(im).rectangle([9, 22, 12, 25], outline=(60, 60, 90, 255)))}),
    Box((3.6, 1, 6.8), (4, 15, 9.7), 'leather2'),
    Box((4, 1.3, 7.3), (11.7, 14.7, 9.2), 'paper', {'east': lambda im: page_lines(im, vertical=True), 'up': page_lines, 'down': page_lines}, skip=('north', 'south', 'west')),
    Box((10.3, .9, 6.7), (10.8, 15.1, 9.8), 'rubber'),
    Box((6, 0, 8), (6.6, 1.3, 8.3), 'red'),
], disp(gui=(15, -30, 0), gs=.95, fp=(0, -15, 0), ft=(-2.5, 3.5, -0.5), fs=0.78, tp=(90, 90, 0), hold=(6, 5, 8.2)))

ITEMS['trousse'] = ([
    Box((5, 1, 7.5), (11, 13, 10), 'yellow'),
    Box((5.6, 1.6, 10), (10.4, 12.4, 10.2), 'black', {'south': lambda im: (
        ImageDraw.Draw(im).rectangle([3, 3, im.width - 4, 15], fill=(140, 166, 120, 255), outline=(20, 20, 20, 255)),
        ptext(im, 4, 6, '230V', (20, 30, 16), 1),
        circle(im, im.width / 2, 27, 7, (60, 62, 68), (150, 150, 156)),
        ImageDraw.Draw(im).line([im.width / 2, 27, im.width / 2 + 5, 22], fill=(230, 230, 230, 255), width=2),
        circle(im, 6, im.height - 6, 2.2, (200, 40, 36)), circle(im, im.width - 7, im.height - 6, 2.2, (25, 25, 25), (90, 90, 90)))}),
    Box((11, 1, 8.5), (11.6, 7, 9.1), 'red'),
    Box((11.1, 7, 8.6), (11.5, 10, 9), 'metal'),
    Box((4.4, 1, 8.5), (5, 7, 9.1), 'black'),
    Box((4.5, 7, 8.6), (4.9, 10, 9), 'metal'),
], disp(gui=(15, -30, 0), gs=1.0, fp=(0, -10, 0), ft=(-2.5, 3.5, -0.5), fs=0.83, tp=(90, 135, 0), hold=(8, 4, 8.7)))

KEY_TINTED = 'tint'
ITEMS['morceau_cle_1'] = ([
    Box((4, 10.5, 7.25), (12, 12, 8.75), 'brass'), Box((4, 4, 7.25), (12, 5.5, 8.75), 'brass'),
    Box((4, 5.5, 7.25), (5.5, 10.5, 8.75), 'brass'), Box((10.5, 5.5, 7.25), (12, 10.5, 8.75), 'brass'),
    Box((6.5, 6.5, 7.6), (9.5, 9.5, 8.4), KEY_TINTED, tint=True),
], disp(gui=(0, 180, 0), gs=1.0, fp=(0, -20, 15), ft=(-2.5, 3.5, -0.5), fs=0.75, tp=(90, 90, 0), hold=(8, 4.5, 8)))
ITEMS['morceau_cle_2'] = ([
    Box((7.25, 1, 7.25), (8.75, 15, 8.75), 'brass'),
    Box((7, 3, 7), (9, 4.2, 9), KEY_TINTED, tint=True), Box((7, 11.8, 7), (9, 13, 9), KEY_TINTED, tint=True),
], disp(gui=(0, 180, 45), gs=1.0, fp=(0, -20, 15), ft=(-2.5, 3.5, -0.5), fs=0.75, tp=(90, 90, 0), hold=(8, 4, 8)))
ITEMS['morceau_cle_3'] = ([
    Box((5, 6, 7.25), (11, 10, 8.75), 'brass'),
    Box((5, 3, 7.25), (6.5, 6, 8.75), 'brass'), Box((7.5, 4, 7.25), (9, 6, 8.75), 'brass'), Box((9.8, 2.5, 7.25), (11, 6, 8.75), 'brass'),
    Box((5.5, 7, 7.6), (10.5, 9, 8.4), KEY_TINTED, tint=True),
], disp(gui=(0, 180, 0), gs=1.0, fp=(0, -20, 15), ft=(-2.5, 3.5, -0.5), fs=0.75, tp=(90, 90, 0), hold=(8, 5, 8)))
ITEMS['morceau_cle_4'] = ([
    Box((6, 4, 7), (10, 12, 9), 'brass'),
    Box((6.4, 6, 6.7), (9.6, 7, 9.3), KEY_TINTED, tint=True), Box((6.4, 9, 6.7), (9.6, 10, 9.3), KEY_TINTED, tint=True),
], disp(gui=(0, 180, 0), gs=1.0, fp=(0, -20, 15), ft=(-2.5, 3.5, -0.5), fs=0.75, tp=(90, 90, 0), hold=(8, 5, 8)))
ITEMS['morceau_cle_5'] = ([
    Box((4, 7, 7), (12, 9, 9), 'brass'), Box((7, 5, 7), (9, 11, 9), 'brass'),
    Box((7.3, 7.3, 6.7), (8.7, 8.7, 9.3), KEY_TINTED, tint=True),
], disp(gui=(0, 180, 0), gs=1.0, fp=(0, -20, 15), ft=(-2.5, 3.5, -0.5), fs=0.75, tp=(90, 90, 0), hold=(8, 7, 8)))

ITEMS['cassette'] = ([
    Box((1, 4, 7), (15, 11.5, 9), 'black', {'south': lambda im: (
        label(im, ['ARCHIVE', 'niveau 2'], bg=(236, 228, 204), fg=(40, 34, 26), box=(6, 3, im.width - 7, 13), size=5),
        circle(im, im.width * .3, im.height * .66, 5, (26, 26, 30), (80, 80, 86)), circle(im, im.width * .3, im.height * .66, 2, (230, 230, 230)),
        circle(im, im.width * .7, im.height * .66, 5, (26, 26, 30), (80, 80, 86)), circle(im, im.width * .7, im.height * .66, 2, (230, 230, 230)))}),
], disp(gui=(15, -30, 0), gs=1.0, fp=(0, -10, 0), ft=(-2.5, 3.5, -0.5), fs=0.78, tp=(90, 90, 0), hold=(8, 5, 8)))

ITEMS['fusible'] = ([
    Box((6.5, 3.5, 6.5), (9.5, 12.5, 9.5), 'glass'),
    Box((7.8, 3.5, 7.8), (8.2, 12.5, 8.2), 'metal'),
    Box((6, 1, 6), (10, 4, 10), 'brass', {'south': lambda im: label(im, ['10A'], bg=(200, 152, 62), fg=(60, 40, 10), size=6)}),
    Box((6, 12, 6), (10, 15, 10), 'brass'),
], disp(gui=(20, -30, 30), gs=1.0, fp=(0, -10, 10), ft=(-2.5, 3.5, -0.5), fs=0.75, tp=(90, 0, 0), hold=(8, 7, 8)))

ITEMS['telephone'] = ([
    Box((5, 1, 7), (11, 15, 9.2), 'navy'),
    Box((5.6, 8.5, 9.2), (10.4, 13.6, 9.4), 'black', {'south': lambda im: screen(im, ['TKM', '12:00'], bg=(150, 176, 130), fg=(30, 40, 24), border=(20, 20, 20), size=5)}),
    Box((5.6, 1.6, 9.2), (10.4, 7.6, 9.4), 'navy', {'south': keypad}),
    Box((9.4, 15, 7.6), (10.4, 16, 8.6), 'black'),
], disp(gui=(15, -30, 0), gs=1.0, fp=(0, -10, 0), ft=(-2.5, 3.5, -0.5), fs=0.78, tp=(90, 135, 0), hold=(8, 4.5, 8)))

ITEMS['lait_amande'] = ([
    Box((5.8, 1.3, 5.8), (10.2, 9.5, 10.2), 'milk'),
    Box((5.5, 1, 5.5), (10.5, 11, 10.5), 'glass'),
    Box((5.45, 4, 5.45), (10.55, 8, 10.55), 'paper', {'south': lambda im: (label(im, ['EAU'], bg=(236, 226, 200), fg=(70, 50, 30), box=(1, 1, im.width - 2, 8)), ImageDraw.Draw(im).ellipse([im.width / 2 - 3, 9, im.width / 2 + 3, 14], fill=(150, 100, 60, 255))),
                                                       'north': lambda im: label(im, ['50CL'], bg=(236, 226, 200), fg=(110, 90, 60))}, skip=('up', 'down')),
    Box((6.2, 11, 6.2), (9.8, 12.5, 9.8), 'glass'),
    Box((7, 12.5, 7), (9, 13.5, 9), 'glass'),
    Box((6.8, 13.5, 6.8), (9.2, 15, 9.2), 'blue'),
], disp(gui=(15, -30, 0), gs=1.0, fp=(0, -10, 0), ft=(-2.5, 3.5, -0.5), fs=0.78, tp=(90, 135, 0), hold=(8, 5.5, 8)))

ITEMS['couteau'] = ([
    Box((7.65, 7, 4), (8.35, 10.2, 10), 'metal', {'east': lambda im: ImageDraw.Draw(im).line([0, im.height - 2, im.width, im.height - 2], fill=(236, 238, 244, 255)),
                                                  'west': lambda im: ImageDraw.Draw(im).line([0, im.height - 2, im.width, im.height - 2], fill=(236, 238, 244, 255))}),
    Box((7.7, 7.8, 2), (8.3, 10.2, 4), 'metal'),
    Box((7.75, 8.8, 0.6), (8.25, 10.2, 2), 'metal'),
    Box((7.6, 9.9, 4), (8.4, 10.3, 9.5), 'grey'),
    Box((6.9, 6.4, 10), (9.1, 10.8, 10.7), 'dark'),
    Box((7.25, 7.2, 10.7), (8.75, 9.9, 15.2), 'rubber', {'east': lambda im: [ImageDraw.Draw(im).line([x, 0, x, im.height], fill=(48, 48, 50, 255)) for x in range(2, im.width, 3)],
                                                        'west': lambda im: [ImageDraw.Draw(im).line([x, 0, x, im.height], fill=(48, 48, 50, 255)) for x in range(2, im.width, 3)]}),
    Box((7.1, 7, 15.2), (8.9, 10.1, 15.9), 'dark'),
], disp(gui=(-90, 45, 0), gs=1.0, fp=(0, -5, 0), ft=(-2.5, 3.5, -0.5), fs=0.94, tp=(110, 0, 0), ts=.75, hold=(8, 8.6, 12.8)))


ITEMS['pile'] = ([
    Box((6.8, 1.5, 6.8), (9.2, 10, 9.2), 'black', {'south': lambda im: label(im, ['1,5V'], bg=(30, 30, 33), fg=(230, 190, 70), size=5),
                                                   'north': lambda im: label(im, ['AA'], bg=(30, 30, 33), fg=(200, 200, 205), size=5)}),
    Box((6.8, 10, 6.8), (9.2, 12.5, 9.2), 'brass'),
    Box((7.5, 12.5, 7.5), (8.5, 13.2, 8.5), 'metal'),
    Box((7.2, 1, 7.2), (8.8, 1.5, 8.8), 'metal'),
], disp(gui=(20, -30, 20), gs=1.0, fp=(0, -10, 10), ft=(-2.5, 3.5, -0.5), fs=0.75, tp=(90, 0, 0), ts=.5, hold=(8, 6, 8)))


# Les accessoires du tournage (tenus par les figurants du plateau).
def clap_board(im):
    d = ImageDraw.Draw(im)
    w, h = im.size
    for y in (h * .34, h * .62):
        d.line([2, y, w - 3, y], fill=(225, 225, 220, 255))
    d.line([w * .45, h * .34, w * .45, h - 3], fill=(225, 225, 220, 255))
    ptext(im, 3, 2, 'TAKUMA', (235, 235, 230), 1)
    ptext(im, 3, int(h * .38), 'SC 4', (235, 235, 230), 1)
    ptext(im, int(w * .5), int(h * .38), 'PR 2', (235, 235, 230), 1)


def clap_stripes(im):
    d = ImageDraw.Draw(im)
    w, h = im.size
    for k in range(-h, w, 8):
        d.polygon([(k, h), (k + 4, h), (k + 4 + h, 0), (k + h, 0)], fill=(235, 235, 230, 255))


ITEMS['clap'] = ([
    Box((3, 2, 7.5), (13, 10, 8.5), 'black', {'south': clap_board, 'north': clap_board}),
    Box((3, 10, 7.5), (13, 11.6, 8.5), 'black', {'south': clap_stripes, 'north': clap_stripes, 'up': clap_stripes}),
    Box((3, 11.6, 7.5), (13, 13.2, 8.5), 'black', {'south': clap_stripes, 'north': clap_stripes}, rot={'angle': -22.5, 'axis': 'z', 'origin': [3, 11.6, 8]}),
], disp(gui=(10, 180, 0), gs=1.0, fp=(0, 170, 0), ft=(-2.5, 3.5, -0.5), fs=0.8, tp=(90, 180, 0), ts=.55, hold=(8, 3, 8)))

ITEMS['perche'] = ([
    Box((7.6, 7.6, -8), (8.4, 8.4, 24), 'black'),
    Box((7.3, 7.3, 18), (8.7, 8.7, 24), 'rubber'),
    Box((6.4, 6.2, -16), (9.6, 9.8, -8), 'grey', {'north': lambda im: grille(im, step=2, r=.6, col=(70, 70, 74))}),
    Box((7.2, 8.4, -12), (8.8, 9.2, -10), 'black'),
], disp(gui=(30, 225, 0), gs=.4, fp=(0, -10, 0), ft=(-2.5, 3.5, -0.5), fs=0.6, tp=(0, 0, 0), ts=1.0, hold=(8, 8, 21)))

# le talkie : la face avant reste unie (écran et grille sont des pavés à part)

def eye(im):
    d = ImageDraw.Draw(im)
    w, h = im.size
    for k in range(7):                                   # veines
        x0, y0 = (k * 37) % w, (k * 53) % h
        d.line([x0, y0, w / 2 + (x0 - w / 2) * .35, h / 2 + (y0 - h / 2) * .35], fill=(170, 40, 40, 255))
    circle(im, w / 2, h / 2, w * .3, (110, 60, 24), (60, 30, 10))
    circle(im, w / 2, h / 2, w * .14, (8, 8, 8))
    circle(im, w / 2 - w * .1, h / 2 - h * .1, w * .05, (250, 250, 250))


ITEMS['ses_yeux'] = ([
    Box((2.5, 5, 6), (7.5, 10, 11), 'white', {'south': eye}),
    Box((8.5, 5, 6), (13.5, 10, 11), 'white', {'south': eye}),
    Box((4.6, 7, 3), (5.4, 7.8, 6), 'red'),
    Box((10.6, 7, 3), (11.4, 7.8, 6), 'red'),
], disp(gui=(15, -30, 0), gs=1.0, fp=(0, -10, 0), ft=(-2.5, 3.5, -0.5), fs=.78, tp=(90, 135, 0), hold=(8, 5.5, 8.5)))

if __name__ == '__main__':
    bundle = {}
    for name, (boxes, display) in ITEMS.items():
        model, atlas = build(name, boxes, display)
        write(name, model, atlas, bundle)
        print(name, atlas.size, len(boxes), 'pavés')
    # le morceau de clé de base garde ses formes (selon l'index) et prend la forme 1 par défaut
    base = json.load(open(os.path.join(A, 'models', 'item', 'morceau_cle.json')))
    one = bundle['morceau_cle_1']['model']
    base.update({'textures': one['textures'], 'elements': one['elements'], 'display': one['display']})
    base['textures'] = {'t': 'takuma-backrooms:item/morceau_cle_1', 'particle': 'takuma-backrooms:item/morceau_cle_1'}
    json.dump(base, open(os.path.join(A, 'models', 'item', 'morceau_cle.json'), 'w'), indent=1)
    if PREVIEW:
        open(PREVIEW, 'w', encoding='utf-8').write('window.ITEMS = ' + json.dumps(bundle) + ';')
        print('aperçu', PREVIEW)
