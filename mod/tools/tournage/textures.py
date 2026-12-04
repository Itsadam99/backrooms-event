"""Sort de Minecraft et de SP-Backrooms les textures des blocs du plateau, pour l'animatique.

    python textures.py

Lit plateau.json, trouve pour chaque bloc ses textures (dessus, côté, dessous) en suivant ses modèles, et les écrit
dans tools/tournage/textures/ (hors dépôt : ce sont les fichiers de Mojang et du mod) avec index.json.
Le jar du jeu vient du cache de Loom (~/.gradle/caches/fabric-loom/1.20.1/minecraft-client.jar), celui de
SP-Backrooms de mod/libs/.
"""
import glob
import io
import json
import os
import re
import zipfile

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, 'textures')
PLATEAU = os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'takuma-backrooms', 'tournage', 'plateau.json')

GRASS, FOLIAGE, BIRCH = (0x8E, 0xB9, 0x71), (0x71, 0xA7, 0x4D), (0x80, 0xA7, 0x55)
TINT = {'grass_block_top': GRASS, 'grass_block_side_overlay': GRASS, 'grass': GRASS, 'tall_grass_top': GRASS,
        'tall_grass_bottom': GRASS, 'oak_leaves': FOLIAGE, 'birch_leaves': BIRCH}
LIGHTS = ('froglight', 'sea_lantern', 'lantern', 'fluorescent_light', 'glowstone', 'shroomlight')


def jars():
    mc = glob.glob(os.path.expanduser('~/.gradle/caches/fabric-loom/1.20.1/minecraft-client.jar'))
    spb = glob.glob(os.path.join(HERE, '..', '..', 'libs', 'spb-revamped*.jar'))
    return [zipfile.ZipFile(p) for p in mc + spb]


JARS = jars()


def read(path):
    for z in JARS:
        try:
            return z.read(path)
        except KeyError:
            continue
    return None


def split(ident, default_ns='minecraft'):
    ns, _, p = ident.partition(':')
    return (ns, p) if p else (default_ns, ns)


def parse_state(block):
    m = re.match(r'([^\[]+)(?:\[(.*)\])?', block)
    props = dict(kv.split('=') for kv in m.group(2).split(',')) if m.group(2) else {}
    return m.group(1), props


def model_for(block):
    """Le modèle du bloc dans cet état (variante correspondante, ou première pièce d'un multipart)."""
    name, props = parse_state(block)
    ns, path = split(name)
    raw = read('assets/%s/blockstates/%s.json' % (ns, path))
    if not raw:
        return None
    bs = json.loads(raw)
    if 'variants' in bs:
        best, score = None, -1
        for key, v in bs['variants'].items():
            kv = dict(p.split('=') for p in key.split(',')) if key else {}
            if any(props.get(k) not in (None, val) for k, val in kv.items()):
                continue
            s = sum(1 for k in kv if k in props)
            if s > score:
                best, score = v, s
        v = best or next(iter(bs['variants'].values()))
        return (v[0] if isinstance(v, list) else v)['model']
    part = bs['multipart'][0]['apply']
    return (part[0] if isinstance(part, list) else part)['model']


def textures_of(model):
    tex = {}
    while model:
        ns, path = split(model)
        raw = read('assets/%s/models/%s.json' % (ns, path))
        if not raw:
            break
        j = json.loads(raw)
        for k, v in j.get('textures', {}).items():
            tex.setdefault(k, v)
        model = j.get('parent')
    for _ in range(5):
        for k, v in list(tex.items()):
            if isinstance(v, str) and v.startswith('#'):
                tex[k] = tex.get(v[1:], v)
    return {k: v for k, v in tex.items() if isinstance(v, str) and not v.startswith('#')}


def pick(tex, *keys):
    for k in keys:
        if k in tex:
            return tex[k]
    return tex.get('particle')


def export(ident):
    """Écrit la texture (teinte si besoin) et renvoie son nom de fichier."""
    ns, path = split(ident)
    name = '%s_%s.png' % (ns, path.replace('/', '_'))
    dst = os.path.join(OUT, name)
    if not os.path.exists(dst):
        raw = read('assets/%s/textures/%s.png' % (ns, path))
        if not raw:
            return None
        im = Image.open(io.BytesIO(raw)).convert('RGBA')
        if im.height > im.width:  # texture animée : la première image
            im = im.crop((0, 0, im.width, im.width))
        base = path.split('/')[-1]
        if base in TINT:
            r, g, b = TINT[base]
            px = im.load()
            for y in range(im.height):
                for x in range(im.width):
                    p = px[x, y]
                    px[x, y] = (p[0] * r // 255, p[1] * g // 255, p[2] * b // 255, p[3])
        if base == 'grass_block_side':  # le liseré d'herbe du côté, teinté par-dessus
            over = read('assets/minecraft/textures/block/grass_block_side_overlay.png')
            if over:
                o = Image.open(io.BytesIO(over)).convert('RGBA')
                po = o.load()
                for y in range(o.height):
                    for x in range(o.width):
                        p = po[x, y]
                        po[x, y] = (p[0] * GRASS[0] // 255, p[1] * GRASS[1] // 255, p[2] * GRASS[2] // 255, p[3])
                im.alpha_composite(o)
        im.save(dst)
    return name


def main():
    os.makedirs(OUT, exist_ok=True)
    with open(PLATEAU, encoding='utf-8') as f:
        data = json.load(f)
    blocks = sorted({b[6] for b in data['boxes']} | {'spb-revamped:carpet_block', 'spb-revamped:ceiling_tile',
                    'spb-revamped:wall_block[bottom_wall=false]', 'spb-revamped:wall_block[bottom_wall=true]', 'spb-revamped:fluorescent_light'})
    index, missing = {}, []
    for b in blocks:
        model = model_for(b)
        tex = textures_of(model) if model else {}
        if not tex:
            missing.append(b)
            continue
        top = pick(tex, 'top', 'end', 'all', 'texture', 'wool', 'cross', 'pane', 'rail', 'bars', 'lantern', 'wall', 'flowerpot', 'front', 'side')
        side = pick(tex, 'side', 'all', 'texture', 'wool', 'cross', 'pane', 'rail', 'bars', 'lantern', 'wall', 'flowerpot', 'front', 'end')
        bottom = pick(tex, 'bottom', 'end', 'all', 'texture', 'wool', 'top', 'side')
        e = {'top': export(top) if top else None, 'side': export(side) if side else None, 'bottom': export(bottom) if bottom else None}
        name = parse_state(b)[0].split(':')[-1]
        if any(k in name for k in LIGHTS):
            e['light'] = True
        index[b] = e
    with open(os.path.join(OUT, 'index.json'), 'w', encoding='utf-8') as f:
        json.dump(index, f, indent=1)
    print(len(index), 'blocs,', len(os.listdir(OUT)) - 1, 'textures', '; sans texture :', missing)


if __name__ == '__main__':
    main()
