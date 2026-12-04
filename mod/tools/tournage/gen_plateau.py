"""Le plateau de tournage (nouveau lobby) et la cinématique d'intro, décrits une seule fois.

Écrit src/main/resources/assets/takuma-backrooms/tournage/plateau.json, lu par :
- le serveur, qui construit le décor dans le monde « plateau » ;
- le jeu des joueurs, qui place les figurants et joue la cinématique ;
- tools/tournage/animatique.html, l'aperçu dans le navigateur.

Écrit aussi les skins des figurants (textures/entity/figurant/*.png).

Repères : x vers l'est, z vers le sud, y = 0 au niveau du sol (le décor est posé à l'origine du monde plateau).
Lacet (yaw) comme Minecraft : 0 = regarde le sud, 90 = l'ouest, 180 = le nord, -90 = l'est.
Hommage libre au tout début des found footage Backrooms : un tournage amateur au crépuscule, un acteur en
costume de singe sur un conteneur, le clap, le réalisateur qui demande un plan plus large, et le caméraman
qui recule... jusqu'à passer à travers le sol. Décor, personnages et répliques sont les nôtres.
"""
import json
import os
import random

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'takuma-backrooms')

boxes = []    # [x0, y0, z0, x1, y1, z1, bloc]
signs = []    # panneaux avec texte


def box(x0, y0, z0, x1, y1, z1, block):
    boxes.append([min(x0, x1), min(y0, y1), min(z0, z1), max(x0, x1), max(y0, y1), max(z0, z1), block])


def put(x, y, z, block):
    box(x, y, z, x, y, z, block)


# ---------------------------------------------------------------- le sol (le monde est plat, en béton gris)
rng = random.Random(12)
for _ in range(40):  # plaques de bitume plus sombres
    x, z = rng.randint(-26, 22), rng.randint(-20, 22)
    box(x, -1, z, x + rng.randint(1, 4), -1, z + rng.randint(1, 3), 'minecraft:black_concrete')
for x in range(-20, 21, 5):  # places de parking derrière la caméra
    box(x, -1, 15, x, -1, 22, 'minecraft:white_concrete')
for p in [(0, 6), (-1, 6), (1, 6), (0, 5), (0, 7)]:  # la marque de la caméra au sol
    put(p[0], 0, p[1], 'minecraft:yellow_carpet')

# ---------------------------------------------------------------- les conteneurs
def container(x0, y0, z0, x1, z1, base, rib, face_z=None):
    box(x0, y0, z0, x1, y0 + 2, z1, base)
    for x in range(x0, x1 + 1, 2):  # nervures de la tôle, sur les deux longs côtés
        box(x, y0, z0, x, y0 + 2, z0, rib)
        box(x, y0, z1, x, y0 + 2, z1, rib)
    box(x1, y0, z0, x1, y0 + 2, z1, rib)  # portes au bout


container(-6, 0, -8, 5, -6, 'minecraft:red_terracotta', 'minecraft:brown_terracotta')   # le conteneur du plan
for z in (-8, -6):
    box(6, 0, z, 6, 2, z, 'minecraft:iron_bars')  # barres de fermeture
container(-17, 0, -14, -6, -12, 'minecraft:blue_terracotta', 'minecraft:cyan_terracotta')
container(-17, 3, -14, -6, -12, 'minecraft:green_terracotta', 'minecraft:lime_terracotta')
container(9, 0, -15, 20, -13, 'minecraft:white_terracotta', 'minecraft:light_gray_terracotta')

# ---------------------------------------------------------------- l'entrepôt au fond
box(-30, 0, -40, 30, 13, -22, 'minecraft:light_gray_concrete')
for x in range(-30, 31, 3):
    box(x, 0, -22, x, 12, -22, 'minecraft:gray_concrete')
box(-30, 13, -40, 30, 13, -22, 'minecraft:gray_concrete')
box(-4, 0, -22, 4, 7, -22, 'minecraft:polished_andesite')          # porte roulante
for y in (1, 3, 5, 7):
    box(-4, y, -22, 4, y, -22, 'minecraft:andesite')
for x in range(-26, 27, 6):
    if abs(x) > 6:
        box(x, 9, -22, x + 2, 10, -22, 'minecraft:black_stained_glass')
for x in (-12, 12):
    put(x, 8, -21, 'minecraft:ochre_froglight')
    put(x, 7, -20, 'minecraft:light[level=15]')

# ---------------------------------------------------------------- les projecteurs du tournage
def film_light(x, z, head):
    box(x, 0, z, x, 3, z, 'minecraft:lightning_rod')
    put(x, 4, z, head)
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        put(x + dx, 0, z + dz, 'minecraft:iron_trapdoor[half=bottom]')


film_light(-9, 0, 'minecraft:ochre_froglight')
film_light(9, -1, 'minecraft:ochre_froglight')
film_light(-10, -5, 'minecraft:pearlescent_froglight')
for p in [(-6, 2, -2), (6, 2, -2), (0, 4, -4), (0, 2, 3), (0, 2, 8), (0, 2, 16), (-10, 2, 12), (10, 2, 12), (-1, 5, -7), (4, 2, 6)]:
    put(p[0], p[1], p[2], 'minecraft:light[level=15]')

# ---------------------------------------------------------------- le van, le groupe électrogène, les câbles
box(11, 0, 2, 15, 2, 9, 'minecraft:white_concrete')
box(11, 1, 2, 15, 1, 9, 'minecraft:red_concrete')
box(12, 1, 2, 14, 2, 2, 'minecraft:black_stained_glass')
for x in (11, 15):
    box(x, 2, 3, x, 2, 4, 'minecraft:black_stained_glass')
    for z in (3, 8):
        put(x, 0, z, 'minecraft:coal_block')
box(-12, 0, 5, -11, 0, 6, 'minecraft:iron_block')
put(-12, 1, 5, 'minecraft:hopper')
box(-10, 0, 5, -9, 0, 5, 'minecraft:black_carpet')
box(-9, 0, 1, -9, 0, 4, 'minecraft:black_carpet')
box(-8, 0, 1, 9, 0, 1, 'minecraft:black_carpet')
box(9, 0, 1, 9, 0, 0, 'minecraft:black_carpet')

# ---------------------------------------------------------------- le coin du réalisateur, la table du catering
put(5, 0, 8, 'minecraft:spruce_stairs[facing=south]')
put(6, 0, 7, 'minecraft:spruce_slab[type=top]')
put(6, 1, 7, 'minecraft:flower_pot')
box(-13, 0, 11, -11, 0, 11, 'minecraft:oak_slab[type=top]')
put(-12, 1, 11, 'minecraft:cake')
put(-13, 1, 11, 'minecraft:flower_pot')
put(-11, 1, 11, 'minecraft:flower_pot')

# ---------------------------------------------------------------- l'attente des joueurs : bancs et panneau
for x in range(-9, 10, 3):
    box(x, 0, 20, x + 1, 0, 20, 'minecraft:spruce_stairs[facing=south]')
signs.append({'pos': [0, 0, 11], 'rot': 8, 'lines': ['SILENCE', 'ON TOURNE', '', 'Restez derrière']})

# ---------------------------------------------------------------- le grillage autour du parking
for x in range(-27, 28):
    box(x, 0, 25, x, 2, 25, 'minecraft:iron_bars')
for z in range(-21, 26):
    box(-27, 0, z, -27, 2, z, 'minecraft:iron_bars')
    box(27, 0, z, 27, 2, z, 'minecraft:iron_bars')
WALL = {'from': [-27, 3, -21], 'to': [27, 26, 25]}  # barrières invisibles au-dessus du grillage (posées par le jeu)

# ---------------------------------------------------------------- lampadaires dehors
for x, z in ((-34, -8), (-34, 12), (34, -8), (34, 12), (-14, 32), (14, 32)):
    box(x, 0, z, x, 5, z, 'minecraft:polished_blackstone_wall')
    put(x, 6, z, 'minecraft:sea_lantern')

# ---------------------------------------------------------------- les figurants
# Poses : stand, walk, crouch, sit, arms_up, recoil, clap_ready, clap, talk, wave, reach, boom.
figurants = [
    {'id': 'assistant', 'skin': 'assistant', 'item': 'takuma-backrooms:clap',
     'idle': {'pos': [2.0, 0, 2.5], 'yaw': 30, 'pose': 'stand'},
     'track': [
         {'t': 0.0, 'pos': [0.6, 0, 2.6], 'yaw': 0, 'pose': 'clap_ready'},
         {'t': 2.2, 'pos': [0.6, 0, 2.6], 'yaw': 0, 'pose': 'clap'},
         {'t': 2.5, 'pos': [0.6, 0, 2.6], 'yaw': 90, 'pose': 'walk'},
         {'t': 3.8, 'pos': [-6.0, 0, 1.8], 'yaw': 90, 'pose': 'stand'},
     ]},
    {'id': 'perchiste', 'skin': 'perchiste', 'item': 'takuma-backrooms:perche',
     'idle': {'pos': [-4.0, 0, -1.0], 'yaw': 160, 'pose': 'stand'},
     'track': [{'t': 0.0, 'pos': [-4.0, 0, -1.2], 'yaw': 160, 'pose': 'boom'}]},
    {'id': 'acteur', 'skin': 'acteur', 'item': None,
     'idle': {'pos': [3.5, 0, -3.5], 'yaw': 0, 'pose': 'stand'},
     'track': [
         {'t': 0.0, 'pos': [4.2, 0, -3.6], 'yaw': 90, 'pose': 'stand'},
         {'t': 3.8, 'pos': [4.2, 0, -3.6], 'yaw': 90, 'pose': 'walk'},
         {'t': 6.3, 'pos': [0.4, 0, -3.6], 'yaw': 130, 'pose': 'stand'},
         {'t': 6.5, 'pos': [0.4, 0, -3.6], 'yaw': 175, 'pose': 'recoil'},
         {'t': 7.1, 'pos': [0.3, 0, -2.5], 'yaw': 175, 'pose': 'recoil'},
         {'t': 8.4, 'pos': [0.3, 0, -2.5], 'yaw': 20, 'pose': 'stand'},
     ]},
    {'id': 'singe', 'skin': 'singe', 'item': None,
     'idle': {'pos': [-1.5, 3, -7], 'yaw': 0, 'pose': 'crouch'},
     'track': [
         {'t': 0.0, 'pos': [-0.6, 3, -7.2], 'yaw': 10, 'pose': 'crouch'},
         {'t': 6.2, 'pos': [-0.4, 3, -6.6], 'yaw': 0, 'pose': 'arms_up'},
         {'t': 8.4, 'pos': [-0.4, 3, -6.6], 'yaw': 20, 'pose': 'stand'},
     ]},
    {'id': 'realisateur', 'skin': 'realisateur', 'item': None,
     'idle': {'pos': [5.5, 0, 8.5], 'yaw': 180, 'pose': 'sit'},
     'track': [
         {'t': 0.0, 'pos': [5.5, 0, 8.5], 'yaw': 180, 'pose': 'sit'},
         {'t': 8.0, 'pos': [5.5, 0, 8.5], 'yaw': 180, 'pose': 'talk'},
         {'t': 8.6, 'pos': [5.4, 0, 7.8], 'yaw': 140, 'pose': 'walk'},
         {'t': 10.6, 'pos': [2.0, 0, 3.4], 'yaw': 35, 'pose': 'talk'},
         {'t': 12.2, 'pos': [2.0, 0, 3.4], 'yaw': 30, 'pose': 'wave'},
         {'t': 14.2, 'pos': [1.7, 0, 4.4], 'yaw': 15, 'pose': 'reach'},
     ]},
]

# ---------------------------------------------------------------- la caméra (vue du caméraman)
# t (s), position de l'oeil, lacet, tangage (positif = vers le bas), roulis, champ de vision.
camera = [
    {'t': 0.0, 'pos': [0.25, 1.55, 6.3], 'yaw': 180, 'pitch': 2, 'roll': 0, 'fov': 62},
    {'t': 2.0, 'pos': [0.0, 1.6, 6.0], 'yaw': 179, 'pitch': 3, 'roll': 0.5, 'fov': 60},
    {'t': 3.6, 'pos': [0.05, 1.6, 5.8], 'yaw': 178, 'pitch': -2, 'roll': 0, 'fov': 54},
    {'t': 6.1, 'pos': [0.0, 1.62, 5.5], 'yaw': 178, 'pitch': -4, 'roll': -0.5, 'fov': 48},
    {'t': 6.8, 'pos': [0.05, 1.6, 5.6], 'yaw': 179, 'pitch': -7, 'roll': 1.5, 'fov': 44},
    {'t': 8.2, 'pos': [0.1, 1.58, 5.7], 'yaw': 177, 'pitch': -3, 'roll': 1, 'fov': 52},
    {'t': 10.2, 'pos': [0.0, 1.6, 5.8], 'yaw': 162, 'pitch': 3, 'roll': 0, 'fov': 62},
    {'t': 12.0, 'pos': [0.0, 1.6, 6.0], 'yaw': 168, 'pitch': 2, 'roll': 0, 'fov': 64},
    {'t': 12.8, 'pos': [0.0, 1.54, 6.9], 'yaw': 172, 'pitch': 1, 'roll': -1.5, 'fov': 66},
    {'t': 13.8, 'pos': [0.05, 1.5, 7.8], 'yaw': 176, 'pitch': 0, 'roll': 1.5, 'fov': 68},
    {'t': 14.2, 'pos': [0.05, 1.0, 7.9], 'yaw': 178, 'pitch': -14, 'roll': 6, 'fov': 70},
    {'t': 14.7, 'pos': [0.05, -0.4, 8.0], 'yaw': 180, 'pitch': -48, 'roll': 16, 'fov': 82},
    {'t': 15.0, 'pos': [0.05, -1.4, 8.0], 'yaw': 180, 'pitch': -60, 'roll': 22, 'fov': 90},
]

subtitles = [
    {'t': 1.0, 'end': 2.3, 'who': 'Assistant', 'text': 'Séquence quatre, prise deux.'},
    {'t': 3.3, 'end': 4.6, 'who': 'Réalisateur', 'text': 'Et... action !'},
    {'t': 8.0, 'end': 9.2, 'who': 'Réalisateur', 'text': 'Coupez ! Coupez !'},
    {'t': 9.6, 'end': 11.0, 'who': 'Réalisateur', 'text': "C'était génial, franchement."},
    {'t': 11.2, 'end': 13.0, 'who': 'Réalisateur', 'text': 'Recule un peu, je veux tout le conteneur dans le cadre.'},
    {'t': 13.2, 'end': 14.1, 'who': 'Réalisateur', 'text': 'Encore... encore un peu...'},
    {'t': 14.25, 'end': 14.8, 'who': 'Réalisateur', 'text': 'Attends !'},
]

sounds = [
    {'t': 0.0, 'id': 'minecraft:ui.button.click', 'vol': 0.6, 'pitch': 0.5},
    {'t': 2.2, 'id': 'minecraft:block.wooden_trapdoor.close', 'vol': 1.0, 'pitch': 1.6},
    {'t': 6.3, 'id': 'minecraft:entity.ravager.roar', 'vol': 0.7, 'pitch': 1.4},
    {'t': 6.5, 'id': 'minecraft:entity.player.hurt', 'vol': 0.5, 'pitch': 1.3},
    {'t': 8.0, 'id': 'minecraft:block.wooden_trapdoor.close', 'vol': 0.7, 'pitch': 1.7},
    {'t': 14.15, 'id': 'spb-revamped:glitch', 'vol': 1.0, 'pitch': 1.0},
    {'t': 14.4, 'id': 'spb-revamped:falling', 'vol': 1.0, 'pitch': 1.0},
]

# Effets de l'image : déchirure VHS, neige, noir.
effects = [
    {'t': 0.0, 'end': 0.6, 'fx': 'black'},
    {'t': 14.15, 'end': 14.9, 'fx': 'tear'},
    {'t': 14.6, 'end': 15.4, 'fx': 'snow'},
    {'t': 15.0, 'end': 99, 'fx': 'black'},
]

# L'arrivée au Level 0, relative à l'endroit où le joueur a été posé (y = 0 aux pieds).
landing = {
    'start': 16.5,
    'camera': [
        {'t': 0.0, 'pos': [0, 6.5, 0], 'yaw': 0, 'pitch': 88, 'roll': 10, 'fov': 95},
        {'t': 0.55, 'pos': [0, 0.3, 0], 'yaw': 0, 'pitch': 80, 'roll': 30, 'fov': 90},
        {'t': 0.75, 'pos': [0, 0.25, 0], 'yaw': 0, 'pitch': -70, 'roll': 80, 'fov': 70},
        {'t': 2.6, 'pos': [0, 0.3, 0], 'yaw': 8, 'pitch': -78, 'roll': 84, 'fov': 68},
        {'t': 3.6, 'pos': [0, 0.9, 0], 'yaw': 4, 'pitch': -20, 'roll': 20, 'fov': 70},
        {'t': 4.6, 'pos': [0, 1.62, 0], 'yaw': 0, 'pitch': 0, 'roll': 0, 'fov': 70},
    ],
    'sounds': [
        {'t': 0.5, 'id': 'minecraft:entity.player.big_fall', 'vol': 1.0, 'pitch': 0.7},
        {'t': 0.55, 'id': 'minecraft:entity.player.hurt', 'vol': 0.6, 'pitch': 0.8},
    ],
    'effects': [
        {'t': 0.0, 'end': 0.15, 'fx': 'black'},
        {'t': 0.5, 'end': 0.9, 'fx': 'flash'},
        {'t': 0.55, 'end': 3.4, 'fx': 'blur'},
    ],
    'length': 4.8,
}

data = {
    'version': 1,
    'origin': [0, 64, 0],
    'spawn': {'pos': [0.5, 0, 16.5], 'yaw': 180},
    'wall': WALL,
    'boxes': boxes,
    'signs': signs,
    'figurants': figurants,
    'camera': camera,
    'subtitles': subtitles,
    'sounds': sounds,
    'effects': effects,
    'teleport_at': 15.2,
    'landing': landing,
    'stamp': 'DÉC. 12 1996',
}

# ---------------------------------------------------------------- les skins (64x64, format joueur)
PARTS = {  # coin haut-gauche de chaque face, (largeur, hauteur) des faces avant
    'head': {'front': (8, 8), 'right': (0, 8), 'left': (16, 8), 'back': (24, 8), 'top': (8, 0), 'bottom': (16, 0), 'w': 8, 'h': 8, 'd': 8},
    'hat': {'front': (40, 8), 'right': (32, 8), 'left': (48, 8), 'back': (56, 8), 'top': (40, 0), 'bottom': (48, 0), 'w': 8, 'h': 8, 'd': 8},
    'body': {'front': (20, 20), 'right': (16, 20), 'left': (28, 20), 'back': (32, 20), 'top': (20, 16), 'bottom': (28, 16), 'w': 8, 'h': 12, 'd': 4},
    'rarm': {'front': (44, 20), 'right': (40, 20), 'left': (48, 20), 'back': (52, 20), 'top': (44, 16), 'bottom': (48, 16), 'w': 4, 'h': 12, 'd': 4},
    'larm': {'front': (36, 52), 'right': (32, 52), 'left': (40, 52), 'back': (44, 52), 'top': (36, 48), 'bottom': (40, 48), 'w': 4, 'h': 12, 'd': 4},
    'rleg': {'front': (4, 20), 'right': (0, 20), 'left': (8, 20), 'back': (12, 20), 'top': (4, 16), 'bottom': (8, 16), 'w': 4, 'h': 12, 'd': 4},
    'lleg': {'front': (20, 52), 'right': (16, 52), 'left': (24, 52), 'back': (28, 52), 'top': (20, 48), 'bottom': (24, 48), 'w': 4, 'h': 12, 'd': 4},
}


class Skin:
    def __init__(self, seed):
        self.im = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
        self.px = self.im.load()
        self.rng = random.Random(seed)

    def noisy(self, c, k=10):
        d = self.rng.randint(-k, k)
        return tuple(max(0, min(255, v + d)) for v in c[:3]) + (255,)

    def face_box(self, part, face):
        p = PARTS[part]
        x, y = p[face]
        if face in ('front', 'back'):
            return x, y, p['w'], p['h']
        if face in ('right', 'left'):
            return x, y, p['d'], p['h']
        return x, y, p['w'], p['d']

    def fill(self, part, color, rows=None, faces=('front', 'right', 'left', 'back', 'top', 'bottom'), k=8):
        """Peint une partie ; rows=(début, fin) limite aux lignes de la hauteur (pour les faces de côté)."""
        for f in faces:
            x, y, w, h = self.face_box(part, f)
            for j in range(h):
                if rows and f not in ('top', 'bottom') and not (rows[0] <= j < rows[1]):
                    continue
                if rows and f in ('top', 'bottom') and ((f == 'top' and rows[0] > 0) or (f == 'bottom' and rows[1] < PARTS[part]['h'])):
                    continue
                for i in range(w):
                    self.px[x + i, y + j] = self.noisy(color, k)

    def dot(self, part, face, i, j, color):
        x, y, w, h = self.face_box(part, face)
        self.px[x + i, y + j] = color + (255,) if len(color) == 3 else color

    def save(self, name):
        out = os.path.join(RES, 'textures', 'entity', 'figurant')
        os.makedirs(out, exist_ok=True)
        self.im.save(os.path.join(out, name + '.png'))


def human(s, skin, hair, shirt, pants, shoes, eyes=(40, 30, 20)):
    s.fill('head', skin, k=5)
    s.fill('head', hair, rows=(0, 2))
    s.fill('head', hair, faces=('top',))
    for f in ('back', 'right', 'left'):
        s.fill('head', hair, rows=(0, 5), faces=(f,))
    for i in (2, 5):
        s.dot('head', 'front', i, 4, (240, 240, 240))
        s.dot('head', 'front', i + (1 if i == 2 else -1), 4, eyes)
    for i in range(3, 5):
        s.dot('head', 'front', i, 6, (150, 90, 80))
    s.fill('body', shirt)
    for a in ('rarm', 'larm'):
        s.fill(a, shirt, rows=(0, 5))
        s.fill(a, skin, rows=(5, 12), k=5)
    for l in ('rleg', 'lleg'):
        s.fill(l, pants)
        s.fill(l, shoes, rows=(10, 12))


def skins():
    # Le réalisateur : casquette rouge à l'envers, veste en jean, t-shirt blanc.
    s = Skin('realisateur')
    human(s, (226, 178, 140), (72, 46, 30), (60, 92, 150), (176, 156, 110), (230, 230, 230))
    s.fill('body', (236, 236, 232), faces=('front',), k=4)
    for j in range(12):
        for i in (0, 1, 6, 7):
            s.dot('body', 'front', i, j, s.noisy((60, 92, 150)))
    s.fill('hat', (180, 34, 30), rows=(0, 2), faces=('front', 'right', 'left', 'back'))
    s.fill('hat', (180, 34, 30), faces=('top',))
    for i in range(2, 6):
        s.dot('hat', 'back', i, 2, (180, 34, 30))
    for i in range(1, 7):
        s.dot('head', 'front', i, 6, (110, 80, 60)) if i in (1, 6) else None
    s.save('realisateur')

    # L'assistant (le clap) : bonnet gris, casque autour du cou, t-shirt noir, jean.
    s = Skin('assistant')
    human(s, (196, 140, 100), (40, 30, 24), (34, 34, 38), (52, 70, 110), (60, 50, 40))
    s.fill('hat', (120, 120, 124), rows=(0, 3), faces=('front', 'right', 'left', 'back'))
    s.fill('hat', (120, 120, 124), faces=('top',))
    for f in ('front', 'right', 'left', 'back'):
        for i in range(8 if f in ('front', 'back') else 4):
            s.dot('body', f, i, 0, (20, 20, 22))
    s.dot('body', 'front', 1, 1, (200, 40, 40)); s.dot('body', 'front', 6, 1, (200, 40, 40))
    s.save('assistant')

    # Le perchiste : casque sur les oreilles, sweat kaki.
    s = Skin('perchiste')
    human(s, (232, 190, 160), (150, 110, 60), (96, 104, 60), (70, 66, 58), (40, 40, 40))
    for j in range(2, 6):
        s.dot('head', 'right', 1, j, (24, 24, 26)); s.dot('head', 'right', 2, j, (24, 24, 26))
        s.dot('head', 'left', 1, j, (24, 24, 26)); s.dot('head', 'left', 2, j, (24, 24, 26))
    s.fill('hat', (24, 24, 26), rows=(0, 1), faces=('right', 'left', 'top'))
    s.save('perchiste')

    # L'acteur : chapeau mou (fedora), imperméable beige.
    s = Skin('acteur')
    human(s, (220, 170, 130), (30, 24, 20), (196, 170, 120), (54, 50, 48), (40, 30, 24))
    s.fill('hat', (92, 66, 44), rows=(0, 3), faces=('front', 'right', 'left', 'back'))
    s.fill('hat', (92, 66, 44), faces=('top',))
    for f in ('front', 'right', 'left', 'back'):
        w = 8
        for i in range(w):
            s.dot('hat', f, i, 2, (40, 28, 20))
    for j in range(12):
        s.dot('body', 'front', 3, j, (150, 128, 88)); s.dot('body', 'front', 4, j, (150, 128, 88))
    for a in ('rarm', 'larm'):
        s.fill(a, (196, 170, 120), rows=(0, 10))
    s.save('acteur')

    # Le singe : costume de fourrure sombre, masque de gorille (visage gris, gros sourcils).
    s = Skin('singe')
    fur, face, dark = (36, 30, 28), (110, 104, 100), (16, 14, 14)
    for p in ('head', 'body', 'rarm', 'larm', 'rleg', 'lleg'):
        s.fill(p, fur, k=10)
    for j in range(2, 8):
        for i in range(1, 7):
            s.dot('head', 'front', i, j, s.noisy(face, 6))
    for i in range(0, 8):
        s.dot('head', 'front', i, 2, dark)
    s.dot('head', 'front', 2, 3, (230, 220, 200)); s.dot('head', 'front', 5, 3, (230, 220, 200))
    s.dot('head', 'front', 3, 5, dark); s.dot('head', 'front', 4, 5, dark)
    for i in range(2, 6):
        s.dot('head', 'front', i, 7, (60, 20, 20))
    for j in range(4, 10):
        for i in range(1, 7):
            s.dot('body', 'front', i, j, s.noisy((70, 66, 64), 6))
    for a in ('rarm', 'larm'):
        s.fill(a, face, rows=(10, 12), k=5)
    s.save('singe')


if __name__ == '__main__':
    out = os.path.join(RES, 'tournage')
    os.makedirs(out, exist_ok=True)
    with open(os.path.join(out, 'plateau.json'), 'w', encoding='utf-8') as f:
        json.dump(data, f, ensure_ascii=False, separators=(',', ':'))
    skins()
    print('plateau :', len(boxes), 'pavés,', len(figurants), 'figurants, caméra', len(camera), 'clés')
