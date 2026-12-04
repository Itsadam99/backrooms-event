"""Le plateau de tournage (nouveau lobby) et la cinématique d'intro, décrits une seule fois.

Écrit src/main/resources/assets/takuma-backrooms/tournage/plateau.json, lu par :
- le serveur, qui construit le décor dans le monde « plateau » ;
- le jeu des joueurs, qui place les figurants et joue la cinématique ;
- tools/tournage/animatique.html, l'aperçu dans le navigateur.

Écrit aussi les skins des figurants (textures/entity/figurant/*.png). Les durées des voix viennent de voix.json
(écrit par gen_voix.py) : chaque sous-titre dure le temps de sa réplique.

Repères : x vers l'est, z vers le sud, y = 0 au niveau du sol (le décor est posé à l'origine du monde plateau).
Lacet (yaw) comme Minecraft : 0 = regarde le sud, 90 = l'ouest, 180 = le nord, -90 = l'est.
Hommage libre au tout début des found footage Backrooms : un tournage amateur au crépuscule, un acteur en
costume de singe sur un conteneur, le clap, le réalisateur qui demande un plan plus large, et le caméraman
qui recule... jusqu'à passer à travers le sol, puis à travers les étages des Backrooms. Décor, personnages et
répliques sont les nôtres.
"""
import json
import math
import os
import random

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'takuma-backrooms')

boxes = []    # [x0, y0, z0, x1, y1, z1, bloc], posés dans l'ordre (un pavé peut en recouvrir un autre)
signs = []    # panneaux avec texte


def box(x0, y0, z0, x1, y1, z1, block):
    boxes.append([min(x0, x1), min(y0, y1), min(z0, z1), max(x0, x1), max(y0, y1), max(z0, z1), block])


def put(x, y, z, block):
    box(x, y, z, x, y, z, block)


def sign(x, y, z, rot, *lines):
    signs.append({'pos': [x, y, z], 'rot': rot, 'lines': list(lines)})


LIGHT = 'minecraft:light[level=15]'
rng = random.Random(12)

# ================================================================ le terrain
# Autour : de l'herbe à perte de vue (le monde plat est en herbe ; ce pavé recouvre les vieux mondes en béton).
GROUND_R = 176
box(-GROUND_R, -1, -GROUND_R, GROUND_R, -1, GROUND_R, 'minecraft:grass_block')

# Le parking du tournage, en bitume usé.
box(-27, -1, -21, 27, -1, 25, 'minecraft:gray_concrete')
for _ in range(70):
    x, z = rng.randint(-26, 24), rng.randint(-20, 23)
    box(x, -1, z, x + rng.randint(0, 4), -1, z + rng.randint(0, 3), rng.choice(['minecraft:black_concrete', 'minecraft:gray_concrete_powder', 'minecraft:black_concrete']))
for _ in range(25):  # taches d'huile, gravillons
    put(rng.randint(-26, 26), -1, rng.randint(-20, 24), rng.choice(['minecraft:black_concrete', 'minecraft:gravel', 'minecraft:coarse_dirt']))
for p in [(0, 6), (-1, 6), (1, 6), (0, 5), (0, 7)]:  # la marque de la caméra au sol
    put(p[0], 0, p[1], 'minecraft:yellow_carpet')
for x in (-26, -21, -16):  # places de parking, à l'ouest
    box(x, -1, 14, x, -1, 23, 'minecraft:white_concrete')

# La route qui part du portail vers le sud.
box(-3, -1, 26, 3, -1, GROUND_R, 'minecraft:gray_concrete')
box(-3, -1, 26, -3, -1, GROUND_R, 'minecraft:light_gray_concrete')
box(3, -1, 26, 3, -1, GROUND_R, 'minecraft:light_gray_concrete')
for z in range(28, GROUND_R, 6):
    box(0, -1, z, 0, -1, z + 2, 'minecraft:white_concrete')
for _ in range(30):  # bas-côtés en terre
    x = rng.choice([-5, -4, 4, 5]) + rng.randint(-1, 1)
    z = rng.randint(27, 120)
    box(x, -1, z, x, -1, z + rng.randint(1, 4), rng.choice(['minecraft:coarse_dirt', 'minecraft:dirt_path', 'minecraft:gravel']))


def outside(x, z, margin=2):
    """Hors du parking, de la route, de l'entrepôt et des bâtiments du fond."""
    if -27 - margin <= x <= 27 + margin and -42 - margin <= z <= 25 + margin:
        return False
    if -6 <= x <= 6 and z > 20:
        return False
    for (x0, z0, x1, z1) in BUILDINGS:
        if x0 - margin <= x <= x1 + margin and z0 - margin <= z <= z1 + margin:
            return False
    return True


# ================================================================ les bâtiments du fond (silhouettes au crépuscule)
BUILDINGS = [(-72, -40, -46, 6), (44, -58, 78, -14), (-30, -62, 10, -48)]
box(-72, 0, -40, -46, 9, 6, 'minecraft:light_gray_concrete')
box(-72, 10, -40, -46, 10, 6, 'minecraft:gray_concrete')
for z in range(-38, 6, 4):
    box(-46, 3, z, -46, 4, z + 1, rng.choice(['minecraft:black_stained_glass', 'minecraft:black_stained_glass', 'minecraft:yellow_stained_glass']))
box(44, 0, -58, 78, 13, -14, 'minecraft:white_concrete')
box(44, 4, -58, 78, 4, -14, 'minecraft:light_blue_concrete')
box(44, 14, -58, 78, 14, -14, 'minecraft:light_gray_concrete')
box(-30, 0, -62, 10, 7, -48, 'minecraft:stone_bricks')
box(-30, 8, -62, 10, 8, -48, 'minecraft:smooth_stone_slab[type=bottom]')

# Château d'eau derrière l'entrepôt : sa silhouette dépasse du toit dans le plan.
WT = (22, -54)
for dx, dz in ((-2, -2), (2, -2), (-2, 2), (2, 2)):
    box(WT[0] + dx, 0, WT[1] + dz, WT[0] + dx, 20, WT[1] + dz, 'minecraft:iron_bars')
box(WT[0] - 2, 10, WT[1] - 2, WT[0] + 2, 10, WT[1] + 2, 'minecraft:iron_trapdoor[half=top]')
box(WT[0] - 3, 21, WT[1] - 2, WT[0] + 3, 26, WT[1] + 2, 'minecraft:light_gray_concrete')
box(WT[0] - 2, 21, WT[1] - 3, WT[0] + 2, 26, WT[1] + 3, 'minecraft:light_gray_concrete')
box(WT[0] - 3, 23, WT[1] - 2, WT[0] + 3, 23, WT[1] + 2, 'minecraft:gray_concrete')
box(WT[0] - 2, 23, WT[1] - 3, WT[0] + 2, 23, WT[1] + 3, 'minecraft:gray_concrete')
box(WT[0] - 2, 27, WT[1] - 2, WT[0] + 2, 27, WT[1] + 2, 'minecraft:smooth_stone_slab[type=bottom]')
put(WT[0], 28, WT[1], 'minecraft:lightning_rod')
put(WT[0], 29, WT[1], 'minecraft:red_concrete')  # le feu rouge pour les avions

# Poteaux électriques le long de la route.
for z in range(34, GROUND_R - 10, 22):
    for x in (-7, 7):
        box(x, 0, z, x, 7, z, 'minecraft:stripped_spruce_log')
        box(x - 1, 7, z, x + 1, 7, z, 'minecraft:spruce_fence')
        put(x, 8, z, 'minecraft:spruce_fence')


# ================================================================ la campagne : arbres, herbes, fleurs
def tree(x, z, kind):
    log = 'minecraft:%s_log' % kind
    leaves = 'minecraft:%s_leaves[persistent=true]' % kind
    h = rng.randint(4, 6)
    box(x - 2, h - 2, z - 2, x + 2, h - 1, z + 2, leaves)
    for dx, dz in ((-2, -2), (2, -2), (-2, 2), (2, 2)):
        if rng.random() < 0.7:
            put(x + dx, h - 1, z + dz, 'minecraft:air')
    box(x - 1, h, z - 1, x + 1, h, z + 1, leaves)
    for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1), (0, 0)):
        put(x + dx, h + 1, z + dz, leaves)
    box(x, 0, z, x, h - 1, z, log)


placed = []
while len(placed) < 70:
    a, r = rng.uniform(0, 2 * math.pi), rng.uniform(36, 120)
    x, z = int(r * math.cos(a)), int(r * math.sin(a))
    if not outside(x, z, 4) or any(abs(x - px) < 6 and abs(z - pz) < 6 for px, pz in placed):
        continue
    placed.append((x, z))
    tree(x, z, 'birch' if rng.random() < 0.35 else 'oak')
n = 0
while n < 500:
    x, z = rng.randint(-100, 100), rng.randint(-100, 100)
    if not outside(x, z) or (x, z) in placed:
        continue
    n += 1
    r = rng.random()
    if r < 0.72:
        put(x, 0, z, 'minecraft:grass')
    elif r < 0.84:
        put(x, 0, z, 'minecraft:tall_grass[half=lower]')
        put(x, 1, z, 'minecraft:tall_grass[half=upper]')
    else:
        put(x, 0, z, rng.choice(['minecraft:dandelion', 'minecraft:poppy', 'minecraft:oxeye_daisy', 'minecraft:cornflower']))

# ================================================================ les conteneurs
def container(x0, y0, z0, x1, z1, base, rib):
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
container(10, 3, -15, 21, -13, 'minecraft:light_blue_terracotta', 'minecraft:cyan_terracotta')
container(12, 0, -20, 23, -18, 'minecraft:orange_terracotta', 'minecraft:brown_terracotta')
container(-26, 0, -19, -15, -17, 'minecraft:gray_terracotta', 'minecraft:black_terracotta')
container(-25, 3, -19, -14, -17, 'minecraft:yellow_terracotta', 'minecraft:orange_terracotta')
container(-26, 0, -9, -21, -7, 'minecraft:purple_terracotta', 'minecraft:magenta_terracotta')

# ================================================================ l'entrepôt au fond : « PLATEAU 4 »
box(-30, 0, -40, 30, 13, -22, 'minecraft:light_gray_concrete')
box(-30, 0, -22, 30, 1, -22, 'minecraft:gray_concrete')                     # soubassement
box(-30, 13, -40, 30, 13, -22, 'minecraft:gray_concrete')                    # toit
box(-30, 14, -22, 30, 14, -22, 'minecraft:smooth_stone_slab[type=bottom]')  # acrotère
box(-30, 14, -40, -30, 14, -22, 'minecraft:smooth_stone_slab[type=bottom]')
box(30, 14, -40, 30, 14, -22, 'minecraft:smooth_stone_slab[type=bottom]')
for x in (-30, -20, 20, 30):  # piliers et descentes de gouttière, de part et d'autre du nom peint
    box(x, 0, -21, x, 13, -21, 'minecraft:gray_concrete')
    box(x + (1 if x > 0 else -1), 0, -21, x + (1 if x > 0 else -1), 12, -21, 'minecraft:chain[axis=y]')
box(-5, 0, -22, 5, 8, -22, 'minecraft:gray_concrete')                       # cadre de la porte roulante
box(-4, 0, -22, 4, 7, -22, 'minecraft:polished_andesite')
for y in (1, 3, 5, 7):
    box(-4, y, -22, 4, y, -22, 'minecraft:andesite')
for x in range(-26, 27, 6):  # fenêtres : la plupart éteintes, certaines allumées
    if abs(x) <= 6:
        continue
    lit = rng.random() < 0.4
    box(x, 4, -22, x + 2, 5, -22, 'minecraft:yellow_stained_glass' if lit else 'minecraft:black_stained_glass')
    if lit:
        box(x, 4, -23, x + 2, 5, -23, 'minecraft:ochre_froglight')
# Le quai de chargement à droite.
box(14, 0, -21, 26, 0, -19, 'minecraft:smooth_stone')
box(16, 1, -22, 23, 6, -22, 'minecraft:polished_andesite')
for y in (2, 4, 6):
    box(16, y, -22, 23, y, -22, 'minecraft:andesite')
for x in (15, 24):
    box(x, 1, -21, x, 2, -21, 'minecraft:black_concrete')
put(-12, 0, -22, 'minecraft:iron_door[half=lower,facing=south,hinge=left]')  # porte de service et son auvent
put(-12, 1, -22, 'minecraft:iron_door[half=upper,facing=south,hinge=left]')
box(-13, 3, -21, -11, 3, -21, 'minecraft:smooth_stone_slab[type=top]')
for x in (-12, 12):  # projecteurs de façade
    put(x, 8, -21, 'minecraft:ochre_froglight')
    put(x, 7, -20, LIGHT)
# Sur le toit : climatisations, antenne.
for (x, z) in ((-20, -30), (-8, -34), (18, -28)):
    box(x, 14, z, x + 2, 15, z + 1, 'minecraft:light_gray_concrete')
    put(x + 1, 16, z, 'minecraft:iron_trapdoor[half=bottom]')
box(8, 14, -30, 8, 19, -30, 'minecraft:iron_bars')
put(8, 20, -30, 'minecraft:lightning_rod')

# Le nom du plateau, peint en grandes lettres sur la façade.
FONT = {
    'P': ['###', '#.#', '###', '#..', '#..'], 'L': ['#..', '#..', '#..', '#..', '###'],
    'A': ['###', '#.#', '###', '#.#', '#.#'], 'T': ['###', '.#.', '.#.', '.#.', '.#.'],
    'E': ['###', '#..', '##.', '#..', '###'], 'U': ['#.#', '#.#', '#.#', '#.#', '###'],
    '4': ['#.#', '#.#', '###', '..#', '..#'], ' ': ['..', '..', '..', '..', '..'],
}


def paint(text, cx, top, z, block):
    width = sum(len(FONT[c][0]) + 1 for c in text) - 1
    x = cx - width // 2
    for c in text:
        rows = FONT[c]
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch == '#':
                    put(x + i, top - j, z, block)
        x += len(rows[0]) + 1


paint('PLATEAU 4', 0, 12, -22, 'minecraft:black_concrete')

# ================================================================ les projecteurs du tournage
def film_light(x, z, head, back_dz=1):
    box(x, 0, z, x, 3, z, 'minecraft:iron_bars')        # pied chromé
    put(x, 4, z, head)                                  # la lampe, tournée vers la scène
    put(x, 4, z + back_dz, 'minecraft:black_concrete')  # le boîtier, côté caméra
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        put(x + dx, 0, z + dz, 'minecraft:iron_trapdoor[half=bottom]')


film_light(-9, 0, 'minecraft:ochre_froglight')
film_light(9, -1, 'minecraft:ochre_froglight')
film_light(-10, -5, 'minecraft:pearlescent_froglight')
# Ballon éclairant au-dessus du plateau, à gauche.
box(-15, 0, -3, -15, 8, -3, 'minecraft:iron_bars')
box(-16, 9, -4, -14, 10, -2, 'minecraft:pearlescent_froglight')
# Drapeau noir et réflecteur blanc autour de l'action.
box(-5, 0, -2, -5, 0, -2, 'minecraft:iron_bars')
box(-5, 1, -2, -5, 2, -2, 'minecraft:black_wool')
box(7, 0, -3, 7, 0, -3, 'minecraft:iron_bars')
box(7, 1, -3, 7, 2, -4, 'minecraft:white_concrete')
for p in [(-6, 2, -2), (6, 2, -2), (0, 4, -4), (0, 2, 3), (0, 2, 8), (0, 2, 16), (-10, 2, 12), (10, 2, 12), (-1, 5, -7), (4, 2, 6),
          (6, 2, 10), (-12, 2, 11), (20, 2, 16), (-20, 2, 18), (0, 2, 21), (-20, 2, -10), (20, 2, -8)]:
    put(p[0], p[1], p[2], LIGHT)

# ================================================================ la caméra B sur ses rails, le camion, les câbles
box(-5, 0, 4, -5, 0, 10, 'minecraft:rail[shape=north_south]')
box(-5, 0, 12, -5, 0, 15, 'minecraft:rail[shape=north_south]')
put(-5, 0, 11, 'minecraft:smooth_stone_slab[type=bottom]')
put(-5, 1, 11, 'minecraft:iron_bars')
put(-5, 2, 11, 'minecraft:black_concrete')
put(-5, 2, 10, 'minecraft:tinted_glass')
box(11, 0, 2, 15, 2, 9, 'minecraft:white_concrete')  # le camion de l'équipe
box(11, 1, 2, 15, 1, 9, 'minecraft:red_concrete')
box(12, 1, 2, 14, 2, 2, 'minecraft:black_stained_glass')
for x in (11, 15):
    box(x, 2, 3, x, 2, 4, 'minecraft:black_stained_glass')
    for z in (3, 8):
        put(x, 0, z, 'minecraft:coal_block')
sign(13, 0, 10, 0, 'TAKUMA', 'PRODUCTIONS', '', 'Matériel image')
for (x, y, z) in ((10, 0, 10), (10, 1, 10), (11, 0, 11), (16, 0, 3), (16, 0, 4), (16, 1, 3)):  # caisses de matériel
    put(x, y, z, 'minecraft:black_concrete')
    put(x, y + 1, z, 'minecraft:iron_trapdoor[half=bottom]') if (x, y + 1, z) not in ((10, 1, 10), (16, 1, 3)) else None
box(-12, 0, 5, -11, 0, 6, 'minecraft:iron_block')  # le groupe électrogène et ses câbles
put(-12, 1, 5, 'minecraft:hopper')
box(-10, 0, 5, -9, 0, 5, 'minecraft:black_carpet')
box(-9, 0, 1, -9, 0, 4, 'minecraft:black_carpet')
box(-8, 0, 1, 9, 0, 1, 'minecraft:black_carpet')
box(9, 0, 1, 9, 0, 0, 'minecraft:black_carpet')

# ================================================================ le coin du réalisateur : tente et écrans
for (x, z) in ((3, 7), (9, 7), (3, 12), (9, 12)):
    box(x, 0, z, x, 2, z, 'minecraft:iron_bars')
box(3, 3, 7, 9, 3, 12, 'minecraft:white_wool')
put(5, 0, 8, 'minecraft:spruce_stairs[facing=south]')  # le fauteuil du réalisateur
put(7, 0, 8, 'minecraft:spruce_stairs[facing=south]')
box(6, 0, 7, 8, 0, 7, 'minecraft:spruce_slab[type=top]')
put(6, 1, 7, 'minecraft:black_concrete')  # les écrans de contrôle
put(8, 1, 7, 'minecraft:black_concrete')
put(7, 1, 7, 'minecraft:flower_pot')

# ================================================================ la table du catering sous son auvent rayé
for (x, z) in ((-15, 9), (-10, 9), (-15, 13), (-10, 13)):
    box(x, 0, z, x, 2, z, 'minecraft:iron_bars')
for x in range(-15, -9):
    box(x, 3, 9, x, 3, 13, 'minecraft:red_wool' if x % 2 else 'minecraft:white_wool')
box(-14, 0, 11, -11, 0, 11, 'minecraft:oak_slab[type=top]')
put(-14, 1, 11, 'minecraft:cauldron')
put(-13, 1, 11, 'minecraft:cake')
put(-12, 1, 11, 'minecraft:flower_pot')
put(-11, 1, 11, 'minecraft:cake')
put(-15, 0, 12, 'minecraft:barrel[facing=up]')
put(-10, 0, 12, 'minecraft:barrel[facing=up]')

# ================================================================ les loges, les toilettes de chantier, les voitures
def trailer(x0, z0, label):
    box(x0, 1, z0, x0 + 8, 3, z0 + 2, 'minecraft:white_concrete')
    box(x0, 1, z0, x0 + 8, 1, z0 + 2, 'minecraft:light_gray_concrete')
    for x in (x0 + 2, x0 + 6):
        put(x, 0, z0, 'minecraft:black_concrete')
        put(x, 0, z0 + 2, 'minecraft:black_concrete')
    for x in (x0 + 1, x0 + 6, x0 + 7):
        put(x, 2, z0 + 2, 'minecraft:glass_pane')
        put(x, 2, z0, 'minecraft:glass_pane')
    put(x0 + 3, 1, z0 + 2, 'minecraft:spruce_door[half=lower,facing=north,hinge=left]')
    put(x0 + 3, 2, z0 + 2, 'minecraft:spruce_door[half=upper,facing=north,hinge=left]')
    put(x0 + 3, 0, z0 + 3, 'minecraft:stone_brick_stairs[facing=north]')
    box(x0 + 5, 4, z0 + 1, x0 + 6, 4, z0 + 1, 'minecraft:light_gray_concrete')
    sign(x0 + 4, 0, z0 + 3, 0, label)


trailer(16, 12, 'LOGES')
trailer(16, 18, 'MAQUILLAGE')
for z in (22, 23):
    box(25, 0, z, 25, 2, z, 'minecraft:blue_concrete')
    put(25, 3, z, 'minecraft:white_concrete')


def car(x0, z0, color):
    body = 'minecraft:%s_concrete' % color
    box(x0, 0, z0, x0 + 1, 0, z0 + 4, body)
    for z in (z0, z0 + 4):
        for x in (x0, x0 + 1):
            pass
    for z in (z0 + 1, z0 + 3):
        put(x0 - 0, 0, z, 'minecraft:black_concrete')
        put(x0 + 1, 0, z, 'minecraft:black_concrete')
    box(x0, 1, z0, x0 + 1, 1, z0, 'minecraft:%s_carpet' % color)
    box(x0, 1, z0 + 1, x0 + 1, 1, z0 + 3, 'minecraft:black_stained_glass')
    box(x0, 1, z0 + 4, x0 + 1, 1, z0 + 4, 'minecraft:%s_carpet' % color)


car(-25, 16, 'red')
car(-20, 15, 'blue')
car(-24, 22, 'white')

# ================================================================ l'attente des joueurs : gradins sous les guirlandes
box(-8, 0, 19, 8, 0, 19, 'minecraft:spruce_slab[type=bottom]')
box(-8, 0, 20, 8, 0, 20, 'minecraft:spruce_slab[type=top]')
box(-8, 0, 21, 8, 0, 21, 'minecraft:spruce_planks')
box(-8, 1, 21, 8, 1, 21, 'minecraft:spruce_slab[type=bottom]')
for z in (18, 23):
    for x in (-10, 10):
        box(x, 0, z, x, 4, z, 'minecraft:iron_bars')
    box(-9, 4, z, 9, 4, z, 'minecraft:chain[axis=x]')
    for x in range(-8, 9, 3):
        put(x, 3, z, 'minecraft:lantern[hanging=true]')
sign(0, 0, 11, 8, 'SILENCE', 'ON TOURNE', '', 'Restez derrière')

# ================================================================ le grillage autour du parking
for x in range(-27, 28):
    box(x, 0, 25, x, 2, 25, 'minecraft:iron_bars')
for z in range(-21, 26):
    box(-27, 0, z, -27, 2, z, 'minecraft:iron_bars')
    box(27, 0, z, 27, 2, z, 'minecraft:iron_bars')
for x in list(range(-26, -4)) + list(range(5, 27)):  # bâche verte sur le bas du grillage, au sud
    box(x, 0, 25, x, 1, 25, 'minecraft:green_stained_glass_pane')
for z in range(-12, 8):
    box(-27, 0, z, -27, 1, z, 'minecraft:green_stained_glass_pane')
for x in range(-27, 28, 6):  # poteaux
    box(x, 0, 25, x, 1, 25, 'minecraft:polished_blackstone_wall')
for z in range(-21, 26, 6):
    box(-27, 0, z, -27, 1, z, 'minecraft:polished_blackstone_wall')
    box(27, 0, z, 27, 1, z, 'minecraft:polished_blackstone_wall')
for x in (-4, 4):  # le portail
    box(x, 0, 25, x, 3, 25, 'minecraft:stone_brick_wall')
sign(0, 0, 27, 0, 'PLATEAU 4', 'Accès réservé', "à l'équipe", 'du film')
WALL = {'from': [-27, 3, -21], 'to': [27, 26, 25]}  # barrières invisibles au-dessus du grillage (posées par le jeu)

# ================================================================ lampadaires dehors
for x, z in ((-34, -8), (-34, 12), (34, -8), (34, 12), (-10, 32), (10, 32)):
    box(x, 0, z, x, 5, z, 'minecraft:polished_blackstone_wall')
    put(x, 6, z, 'minecraft:sea_lantern')

# ================================================================ la chute : des étages des Backrooms, sous le plateau
# On tombe à travers le sol, puis à travers les étages, un sol après l'autre, avant le vrai Level 0.
SHAFT = (-8, 0, 8, 16)   # x0, z0, x1, z1 : sous la marque de la caméra
LAYERS = 8
STEP = 6                 # plafond, 4 de hauteur, moquette
COLUMN = (0.0, 8.2)      # là où la caméra tombe : rien ne doit gêner autour
sx0, sz0, sx1, sz1 = SHAFT
box(sx0, -1 - STEP * LAYERS, sz0, sx1, -2, sz1, 'minecraft:air')
for k in range(LAYERS):
    top = -2 - STEP * k
    box(sx0, top, sz0, sx1, top, sz1, 'spb-revamped:ceiling_tile')
    box(sx0, top - 5, sz0, sx1, top - 5, sz1, 'spb-revamped:carpet_block')
    for y in range(top - 4, top):
        st = 'spb-revamped:wall_block[bottom_wall=%s]' % ('true' if y == top - 4 else 'false')
        box(sx0, y, sz0, sx1, y, sz0, st)
        box(sx0, y, sz1, sx1, y, sz1, st)
        box(sx0, y, sz0, sx0, y, sz1, st)
        box(sx1, y, sz0, sx1, y, sz1, st)
    r = random.Random(100 + k)
    walls = 0
    while walls < 4:  # cloisons au hasard, comme au Level 0, loin de la colonne de chute
        horiz = r.random() < 0.5
        length = r.randint(3, 6)
        x, z = r.randint(sx0 + 1, sx1 - 1), r.randint(sz0 + 1, sz1 - 1)
        cells = [(x + i, z) if horiz else (x, z + i) for i in range(length)]
        if any(not (sx0 < cx < sx1 and sz0 < cz < sz1) or (abs(cx - COLUMN[0]) <= 2.5 and abs(cz - COLUMN[1]) <= 2.5) for cx, cz in cells):
            continue
        walls += 1
        for cx, cz in cells:
            put(cx, top - 4, cz, 'spb-revamped:wall_block[bottom_wall=true]')
            box(cx, top - 3, cz, cx, top - 1, cz, 'spb-revamped:wall_block[bottom_wall=false]')
    for lx in (-6, -2, 2, 6):
        for lz in (2, 6, 10, 14):
            if r.random() < 0.15:
                continue  # un néon grillé de temps en temps
            put(lx, top, lz, 'spb-revamped:fluorescent_light')
            put(lx, top - 1, lz, LIGHT)
SHAFT_BOTTOM = -1 - STEP * LAYERS

# Les zones vidées avant de reconstruire (pour qu'un ancien décor ne reste pas) : le parking, au-dessus du sol.
CLEAR = [[-40, 0, -45, 40, 32, 45]]

# ================================================================ le temps de la scène
# Les répliques durent ce que durent les voix (voix.json, écrit par gen_voix.py).
with open(os.path.join(HERE, 'voix.json'), encoding='utf-8') as f:
    VOIX = json.load(f)

# La scène a d'abord été réglée sur une base courte (temps « bruts ») ; T() la cale sur les voix :
# chaque repère brut tombe au moment où commence la réplique correspondante.
ANCRES = [(0.0, 0.0), (2.0, 4.4), (8.0, 10.4), (9.6, 12.55), (11.2, 14.5), (13.2, 17.5), (14.25, 19.4), (15.0, 20.15)]


def T(t):
    for (a0, b0), (a1, b1) in zip(ANCRES, ANCRES[1:]):
        if t <= a1:
            return round(b0 + (t - a0) * (b1 - b0) / (a1 - a0), 3)
    a1, b1 = ANCRES[-1]
    return round(b1 + t - a1, 3)


def K(t, pos, yaw, pitch, roll, fov, lin=False):
    k = {'t': round(t, 3), 'pos': [round(v, 3) for v in pos], 'yaw': round(yaw, 2), 'pitch': round(pitch, 2), 'roll': round(roll, 2), 'fov': round(fov, 1)}
    if lin:
        k['lin'] = True
    return k


# ================================================================ les figurants
# Poses : stand, walk, crouch, sit, arms_up, recoil, clap_ready, clap, talk, wave, reach, boom.
def track(*keys):
    return [{'t': T(t), 'pos': pos, 'yaw': yaw, 'pose': pose} for (t, pos, yaw, pose) in keys]


figurants = [
    {'id': 'assistant', 'skin': 'assistant', 'item': 'takuma-backrooms:clap',
     'idle': {'pos': [2.0, 0, 2.5], 'yaw': 30, 'pose': 'stand'},
     'track': track(
         (0.0, [0.6, 0, 2.6], 0, 'clap_ready'),
         (2.2, [0.6, 0, 2.6], 0, 'clap'),
         (2.5, [0.6, 0, 2.6], 90, 'walk'),
         (3.8, [-6.0, 0, 1.8], 90, 'stand'),
     )},
    {'id': 'perchiste', 'skin': 'perchiste', 'item': 'takuma-backrooms:perche',
     'idle': {'pos': [-4.0, 0, -1.0], 'yaw': 160, 'pose': 'stand'},
     'track': track((0.0, [-4.0, 0, -1.2], 160, 'boom'))},
    {'id': 'acteur', 'skin': 'acteur', 'item': None,
     'idle': {'pos': [3.5, 0, -3.5], 'yaw': 0, 'pose': 'stand'},
     'track': track(
         (0.0, [4.2, 0, -3.6], 90, 'stand'),
         (3.8, [4.2, 0, -3.6], 90, 'walk'),
         (6.3, [0.4, 0, -3.6], 130, 'stand'),
         (6.5, [0.4, 0, -3.6], 175, 'recoil'),
         (7.1, [0.3, 0, -2.5], 175, 'recoil'),
         (8.4, [0.3, 0, -2.5], 20, 'stand'),
     )},
    {'id': 'singe', 'skin': 'singe', 'item': None,
     'idle': {'pos': [-1.5, 3, -7], 'yaw': 0, 'pose': 'crouch'},
     'track': track(
         (0.0, [-0.6, 3, -7.2], 10, 'crouch'),
         (6.2, [-0.4, 3, -6.6], 0, 'arms_up'),
         (8.4, [-0.4, 3, -6.6], 20, 'stand'),
     )},
    {'id': 'realisateur', 'skin': 'realisateur', 'item': None,
     'idle': {'pos': [5.5, 0, 8.5], 'yaw': 180, 'pose': 'sit'},
     'track': track(
         (0.0, [5.5, 0, 8.5], 180, 'sit'),
         (8.0, [5.5, 0, 8.5], 180, 'talk'),
         (8.6, [5.4, 0, 7.8], 140, 'walk'),
         (10.6, [2.0, 0, 3.4], 35, 'talk'),
         (12.2, [2.0, 0, 3.4], 30, 'wave'),
         (14.2, [1.7, 0, 4.4], 15, 'reach'),
     )},
]

# ================================================================ la caméra (vue du caméraman), sur le plateau
# t (s), position de l'oeil, lacet, tangage (positif = vers le bas), roulis, champ de vision.
camera = [K(T(t), pos, yaw, pitch, roll, fov) for (t, pos, yaw, pitch, roll, fov) in [
    (0.0, [0.25, 1.55, 6.3], 180, 2, 0, 62),
    (2.0, [0.0, 1.6, 6.0], 179, 3, 0.5, 60),
    (3.6, [0.05, 1.6, 5.8], 178, -2, 0, 54),
    (6.1, [0.0, 1.62, 5.5], 178, -4, -0.5, 48),
    (6.8, [0.05, 1.6, 5.6], 179, -7, 1.5, 44),
    (8.2, [0.1, 1.58, 5.7], 177, -3, 1, 52),
    (10.2, [0.0, 1.6, 5.8], 162, 3, 0, 62),
    (12.0, [0.0, 1.6, 6.0], 168, 2, 0, 64),
    (12.8, [0.0, 1.54, 6.9], 172, 1, -1.5, 66),
    (13.8, [0.05, 1.5, 7.8], 176, 0, 1.5, 68),
]]

# ================================================================ la chute
# Le talon ne trouve plus le sol : la caméra bascule en arrière, s'enfonce dans le béton et tombe à travers les
# étages des Backrooms construits sous le plateau, de plus en plus vite, en tournant. Puis la neige de la cassette :
# pendant ce temps, le serveur pose le joueur au Level 0.
F = T(14.1)
camera.append(K(F, [0.05, 1.5, 7.8], 176, 0, 1.5, 68))
camera.append(K(F + 0.22, [0.08, 1.12, 7.95], 178, -12, 7, 72))
camera.append(K(F + 0.40, [0.1, 0.35, 8.05], 179, -34, 12, 78, lin=True))
G, V0, SINK = 20.0, 4.0, F + 0.55
camera.append(K(SINK, [0.1, -0.7, 8.15], 180, -58, 18, 84, lin=True))
FALL = 1.85
crossings = []
tau, step = 0.1, 0.1
prev_y = -0.7
while tau <= FALL + 1e-6:
    y = -0.7 - V0 * tau - 0.5 * G * tau * tau
    x = 0.1 + 0.3 * math.sin(2.0 * tau)
    z = 8.15 + 0.35 * tau
    yaw = 180 + 110 * tau
    if tau < 1.0:
        pitch = -58 + 8 * math.sin(3 * tau)
    else:
        u = min(1.0, (tau - 1.0) / 0.6)
        pitch = -58 + 8 * math.sin(3.0) + (80 + 58 - 8 * math.sin(3.0)) * (u * u * (3 - 2 * u))
    roll = 18 + 22 * math.sin(2.3 * tau)
    fov = min(100, 84 + 9 * tau)
    camera.append(K(SINK + tau, [x, y, z], yaw, pitch, roll, fov, lin=True))
    for k in range(LAYERS):  # passages à travers les sols (milieu de la moquette + plafond du dessous)
        mid = -7 - STEP * k
        if prev_y > mid >= y:
            frac = (prev_y - mid) / (prev_y - y)
            crossings.append(round(SINK + tau - step + frac * step, 3))
    prev_y = y
    tau = round(tau + step, 3)
CUT = round(SINK + FALL, 3)

# ================================================================ les répliques, les sons, l'image
LIGNES = [  # (début, qui, texte, voix)
    (0.55, 'Réalisateur', 'Moteur !', 'moteur'),
    (1.5, 'Caméraman', 'Ça tourne.', 'ca_tourne'),
    (2.5, 'Assistant', 'Séquence quatre, prise deux.', 'sequence'),
    (T(3.3), 'Réalisateur', 'Et... action !', 'action'),
    (T(8.0), 'Réalisateur', 'Coupez ! Coupez !', 'coupez'),
    (T(9.6), 'Réalisateur', "C'était génial, franchement.", 'genial'),
    (T(11.2), 'Réalisateur', 'Recule un peu, je veux tout le conteneur dans le cadre.', 'recule'),
    (T(13.2), 'Réalisateur', 'Encore... encore un peu...', 'encore'),
    (T(14.25), 'Réalisateur', 'Attends !', 'attends'),
]
subtitles = [{'t': t, 'end': round(t + VOIX.get(v, 1.5) + 0.25, 2), 'who': who, 'text': text} for (t, who, text, v) in LIGNES]
REC_AT = 1.6

sounds = [{'t': t, 'id': 'takuma-backrooms:tournage.' + v, 'vol': 1.0, 'pitch': 1.0} for (t, who, text, v) in LIGNES]
sounds += [
    {'t': 0.0, 'id': 'minecraft:ui.button.click', 'vol': 0.6, 'pitch': 0.5},
    {'t': T(2.2), 'id': 'minecraft:block.wooden_trapdoor.close', 'vol': 1.0, 'pitch': 1.6},   # le clap
    {'t': T(6.3), 'id': 'minecraft:entity.ravager.roar', 'vol': 0.7, 'pitch': 1.4},
    {'t': T(6.5), 'id': 'minecraft:entity.player.hurt', 'vol': 0.5, 'pitch': 1.3},
    {'t': T(8.0) + 0.3, 'id': 'minecraft:block.wooden_trapdoor.close', 'vol': 0.6, 'pitch': 1.8},
    {'t': F, 'id': 'spb-revamped:glitch', 'vol': 1.0, 'pitch': 1.0},
    {'t': F + 0.25, 'id': 'minecraft:entity.player.big_fall', 'vol': 0.5, 'pitch': 1.4},
    {'t': F + 0.4, 'id': 'takuma-backrooms:tournage.chute_vent', 'vol': 1.0, 'pitch': 1.0},
    {'t': CUT - 0.05, 'id': 'takuma-backrooms:tournage.neige_vhs', 'vol': 0.8, 'pitch': 1.0},
]
for i, c in enumerate(crossings):
    sounds.append({'t': c, 'id': 'takuma-backrooms:tournage.traversee_sourde', 'vol': 0.75, 'pitch': round(1.0 + 0.04 * (i % 3), 2)})
sounds.sort(key=lambda s: s['t'])

# Effets de l'image : déchirure VHS, neige légère, éclair blanc, noir, neige pleine (« static »).
effects = [
    {'t': 0.0, 'end': 0.6, 'fx': 'black'},
    {'t': F, 'end': F + 0.7, 'fx': 'tear'},
    {'t': F + 0.3, 'end': F + 0.6, 'fx': 'snow'},   # le béton qui avale la caméra
    {'t': CUT - 0.25, 'end': CUT, 'fx': 'snow'},     # le signal qui lâche
]
for c in crossings:
    effects.append({'t': round(c - 0.04, 3), 'end': round(c + 0.09, 3), 'fx': 'tear'})
effects.append({'t': CUT, 'end': 999, 'fx': 'static'})

# ================================================================ l'arrivée au Level 0
# Relative à l'endroit où le joueur a été posé (y = 0 aux pieds ; au Level 0, le plafond est à +4).
# La caméra crève le plafond, tombe sur la moquette, reste sonnée sur le côté, puis se relève et regarde autour.
landing = {
    'start': round(CUT + 0.9, 3),
    'camera': [
        K(0.00, [0, 6.2, 0], 0, 86, 20, 100, lin=True),
        K(0.10, [0, 4.6, 0], 6, 86, 24, 98, lin=True),
        K(0.36, [0, 0.35, 0], 14, 84, 30, 92, lin=True),
        K(0.40, [0.05, 0.22, 0.05], 25, -6, 86, 74),
        K(0.48, [0, 0.25, 0], 27, -10, 84, 72),
        K(1.60, [0, 0.24, 0], 27, -9, 84, 72),
        K(3.00, [0, 0.27, 0], 31, -6, 82, 70),
        K(4.20, [0, 0.24, 0], 29, -9, 84, 70),
        K(5.00, [0, 0.75, 0], 15, 40, 30, 70),
        K(5.90, [0, 1.3, 0], 5, 12, 6, 70),
        K(6.60, [0, 1.62, 0], 0, 0, 0, 70),
        K(7.40, [0, 1.62, 0], -50, -2, 0, 70),
        K(8.30, [0, 1.62, 0], 40, 2, 0, 70),
        K(9.00, [0, 1.62, 0], 0, 0, 0, 70),
    ],
    'sounds': [
        {'t': 0.08, 'id': 'takuma-backrooms:tournage.traversee_sourde', 'vol': 0.9, 'pitch': 0.9},
        {'t': 0.36, 'id': 'takuma-backrooms:tournage.impact_sol', 'vol': 1.0, 'pitch': 0.9},
        {'t': 0.37, 'id': 'minecraft:entity.player.big_fall', 'vol': 0.7, 'pitch': 0.7},
        {'t': 0.40, 'id': 'takuma-backrooms:tournage.acouphene', 'vol': 0.5, 'pitch': 1.0},
        {'t': 1.60, 'id': 'spb-revamped:fluorescent_light', 'vol': 0.9, 'pitch': 1.0},
        {'t': 5.00, 'id': 'spb-revamped:carpet_walk', 'vol': 0.6, 'pitch': 0.9},
        {'t': 6.40, 'id': 'spb-revamped:carpet_walk', 'vol': 0.5, 'pitch': 1.0},
    ],
    'effects': [
        {'t': 0.0, 'end': 0.06, 'fx': 'static'},
        {'t': 0.07, 'end': 0.2, 'fx': 'flash'},
        {'t': 0.36, 'end': 0.5, 'fx': 'tear'},
        {'t': 0.36, 'end': 0.7, 'fx': 'flash'},
        {'t': 0.45, 'end': 1.55, 'fx': 'black'},
        {'t': 1.55, 'end': 4.6, 'fx': 'blur'},
        {'t': 2.3, 'end': 2.42, 'fx': 'black'},
        {'t': 3.2, 'end': 3.3, 'fx': 'black'},
    ],
    'length': 9.1,
}

data = {
    'version': 2,
    'origin': [0, 64, 0],
    'spawn': {'pos': [0.5, 0, 16.5], 'yaw': 180},
    'wall': WALL,
    'clear': CLEAR,
    'boxes': boxes,
    'signs': signs,
    'figurants': figurants,
    'camera': camera,
    'subtitles': subtitles,
    'sounds': sounds,
    'effects': effects,
    'rec_at': REC_AT,
    'cut_at': CUT,
    'teleport_at': round(CUT + 0.15, 3),
    'landing': landing,
    'stamp': 'DÉC. 12 1996',
    'shaft': {'from': [sx0, SHAFT_BOTTOM, sz0], 'to': [sx1, -2, sz1], 'layers': LAYERS, 'step': STEP},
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
    vol = sum((b[3] - b[0] + 1) * (b[4] - b[1] + 1) * (b[5] - b[2] + 1) for b in boxes)
    print('plateau :', len(boxes), 'pavés (%d blocs),' % vol, len(figurants), 'figurants, caméra', len(camera), 'clés')
    print('chute à %.2f s, %d sols traversés, neige à %.2f s, arrivée à %.2f s, fin à %.2f s' % (
        F, len(crossings), CUT, landing['start'], landing['start'] + landing['length']))
