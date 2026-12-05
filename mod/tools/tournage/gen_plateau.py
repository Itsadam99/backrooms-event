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

# ---------------------------------------------------------------- les objets du décor en 3D (tools/deco/gen_deco.py)
with open(os.path.join(HERE, '..', 'deco', 'deco.json'), encoding='utf-8') as f:
    DECO = json.load(f)
props = []


def yaw_to(x, z, tx, tz):
    """Le lacet (Minecraft) pour regarder de (x, z) vers (tx, tz)."""
    return round(-math.degrees(math.atan2(tx - x, tz - z)), 1)


def prop(model, x, y, z, yaw=180, solid=True, bright=False):
    """Pose un modèle 3D (affiché par le jeu des joueurs) et remplit sa place de barrières invisibles."""
    d = DECO[model]
    th = math.radians(180 - yaw)  # même rotation que le jeu : l'avant du modèle (-z) part vers le lacet voulu
    c, sn = math.cos(th), math.sin(th)
    pts = [(mx * c + mz * sn, -mx * sn + mz * c) for mx in d['x'] for mz in d['z']]
    xs, zs = [x + a for a, _ in pts], [z + b for _, b in pts]
    radius = max(max(abs(a), abs(b)) for a, b in pts) + 0.5
    props.append({'model': model, 'pos': [x, y, z], 'yaw': yaw, 'scale': d['scale'], 'bright': bright,
                  'radius': round(radius, 2), 'height': round(d['h'] + 0.2, 2)})
    if solid:
        box(math.floor(min(xs) + .2), math.floor(y), math.floor(min(zs) + .2),
            math.floor(max(xs) - .2), math.floor(y + d['h'] - .1), math.floor(max(zs) - .2), 'minecraft:barrier')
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
BUILDINGS = [(-72, -40, -46, 6), (44, -58, 78, -14), (-30, -62, 10, -48), (-28, 30, -8, 41), (8, 30, 19, 41)]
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

# ================================================================ les conteneurs (modèles 3D)
prop('conteneur_40_rouge', 0.05, 0, -7, 180)            # le conteneur du plan : le singe est dessus (hauteur 2,6)
prop('conteneur_40_bleu', -11.5, 0, -13, 180)
prop('conteneur_40_vert', -11.0, 2.6, -13, 180)
prop('conteneur_40_blanc', 14.5, 0, -14, 180)
prop('conteneur_20_jaune', 13.0, 2.6, -14, 180)
prop('conteneur_40_orange', 17.0, 0, -19, 0)
prop('conteneur_40_gris', -20.0, 0, -18.5, 180)
prop('conteneur_20_bordeaux', -22.0, 2.6, -18.5, 180)
prop('conteneur_20_bleu', -23.8, 0, -8, 90)
prop('conteneur_20_vert', 23.5, 0, -6.5, -90)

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

# Le nom du plateau : une enseigne éclairée au-dessus de la porte roulante (modèle 3D, posé plus bas avec le décor).

# ================================================================ les projecteurs du tournage
for (lx, lz) in ((-9, 0), (9, -1), (-10, -5)):  # projecteurs à lentille, braqués sur le conteneur
    ly = yaw_to(lx, lz, 0, -6.5)
    prop('projecteur', lx, 0, lz, ly)
    prop('projecteur_lentille', lx, 0, lz, ly, solid=False, bright=True)
prop('mat', -15, 0, -3, 180)                               # le ballon éclairant, en haut de son mât
prop('ballon_eclairage', -15, 7.75, -3, 180, solid=False, bright=True)
prop('drapeau_noir', -7.0, 0, -3.0, yaw_to(-7.0, -3.0, 0, -4))
prop('reflecteur', 7.8, 0, -4.2, yaw_to(7.8, -4.2, 1, -3))
prop('enseigne_plateau', 0, 8.6, -20.75, 0, solid=False, bright=True)
for p in [(-6, 2, -2), (6, 2, -2), (0, 4, -4), (0, 2, 3), (0, 2, 8), (0, 2, 16), (-10, 2, 12), (10, 2, 12), (-1, 5, -7), (4, 2, 6),
          (6, 2, 10), (-12, 2, 11), (20, 2, 16), (-20, 2, 18), (0, 2, 21), (-20, 2, -10), (20, 2, -8)]:
    put(p[0], p[1], p[2], LIGHT)

# ================================================================ la caméra B sur ses rails, le camion, les câbles
box(-5, 0, 4, -5, 0, 10, 'minecraft:rail[shape=north_south]')
box(-5, 0, 12, -5, 0, 15, 'minecraft:rail[shape=north_south]')
prop('camera_pied', -5, 0, 11, 180)                     # la caméra B, sur ses rails
prop('camion_prod', 13, 0, 5.5, 180)                      # le camion de l'équipe
prop('caisse_cam', 10.4, 0, 10.2, 75)
prop('caisse_son', 10.6, 0, 11.4, 95)
prop('caisse_cam', 10.4, 0.575, 10.2, 80, solid=False)
prop('caisse_son', 16.3, 0, 3.4, 10)
prop('plot', -2.6, 0, 23.6, 0, solid=False)
prop('plot', 2.6, 0, 23.6, 0, solid=False)
prop('plot', -3.2, 0, 9.4, 0, solid=False)
prop('groupe_electrogene', -12.6, 0, 5.4, 90)              # le groupe électrogène et ses câbles
box(-10, 0, 5, -9, 0, 5, 'minecraft:black_carpet')
box(-9, 0, 1, -9, 0, 4, 'minecraft:black_carpet')
box(-8, 0, 1, 9, 0, 1, 'minecraft:black_carpet')
box(9, 0, 1, 9, 0, 0, 'minecraft:black_carpet')

# ================================================================ le coin du réalisateur : tente et écrans
for (x, z) in ((2, 7), (9, 7), (2, 12), (9, 12)):
    box(x, 0, z, x, 2, z, 'minecraft:iron_bars')
box(2, 3, 7, 9, 3, 12, 'minecraft:white_wool')
prop('fauteuil_realisateur', 5.5, 0, 8.6, 180, solid=False)   # le réalisateur s'y assoit
prop('fauteuil_plateau', 7.6, 0, 8.6, 185)
prop('chariot_ecrans', 6.6, 0, 6.9, 180)                      # ses écrans, tournés vers lui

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
prop('caravane_loges', 20.5, 0, 13.4, 90)
prop('caravane_maquillage', 20.5, 0, 19.6, 90)
sign(18, 0, 16, 0, 'LOGES')
sign(18, 0, 22, 0, 'MAQUILLAGE')
prop('toilettes', 25.2, 0, 21.2, -90)
prop('toilettes', 25.2, 0, 22.7, -90)
prop('chaise_pliante', 17.5, 0, 15.6, 20)
prop('chaise_pliante', -14.2, 0, 10.4, 10)
prop('chaise_pliante', -11.2, 0, 12.6, 200)
prop('voiture_berline_rouge', -24.2, 0, 18.8, 0)
prop('voiture_citadine_bleue', -20.6, 0, 18.4, 8)
prop('voiture_break_verte', -17.0, 0, 19.2, 180)
prop('voiture_citadine_blanche', -24.0, 0, 13.6, 186)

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
for x, z in ((-34, -8), (-34, 12), (34, -8), (34, 12), (-6, 30), (6, 30)):
    box(x, 0, z, x, 5, z, 'minecraft:polished_blackstone_wall')
    put(x, 6, z, 'minecraft:sea_lantern')

# ================================================================ les petits magasins, de l'autre côté de la route
box(-28, -1, 29, -8, -1, 31, 'minecraft:light_gray_concrete')   # le trottoir
box(8, -1, 29, 19, -1, 31, 'minecraft:light_gray_concrete')
prop('magasin_laverie', -23.0, 0, 35.5, 180)
prop('magasin_tabac', -13.5, 0, 35.5, 180)
prop('magasin_videoclub', 13.5, 0, 35.5, 180)
for x in (-23, -13, 13):
    put(x, 2, 30, LIGHT)
    put(x + 3, 2, 30, LIGHT)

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
# Après « Coupez », les répliques s'enchaînent selon leur durée réelle : les repères suivent.
COUPEZ = 10.4
ENORME = COUPEZ + 1.1                                     # l'assistant, par-dessus la fin de « Coupez »
PEUR = COUPEZ + VOIX['coupez'] + 0.15                     # l'acteur, encore par terre
GENIAL = PEUR + VOIX['peur'] + 0.2
RECULE = GENIAL + VOIX['genial'] + 0.25
ENCORE = RECULE + VOIX['recule'] + 0.5
ATTENDS = ENCORE + VOIX['encore'] + 0.2
ANCHORS = [(0.0, 0.0), (2.0, 4.4), (8.0, COUPEZ), (9.6, GENIAL), (11.2, RECULE), (13.2, ENCORE), (14.25, ATTENDS), (15.0, ATTENDS + 0.75)]


def T(t):
    for (a0, b0), (a1, b1) in zip(ANCHORS, ANCHORS[1:]):
        if t <= a1:
            return round(b0 + (t - a0) * (b1 - b0) / (a1 - a0), 3)
    a1, b1 = ANCHORS[-1]
    return round(b1 + t - a1, 3)


def K(t, pos, yaw, pitch, roll, fov, lin=False):
    k = {'t': round(t, 3), 'pos': [round(v, 3) for v in pos], 'yaw': round(yaw, 2), 'pitch': round(pitch, 2), 'roll': round(roll, 2), 'fov': round(fov, 1)}
    if lin:
        k['lin'] = True
    return k


# ================================================================ les figurants
# Poses : stand, walk, crouch, sit, sit_monitor, sit_ground, arms_up, chest_beat, jump, recoil, clap_ready, clap,
# talk, wave, push, point, reach, boom, cross_arms, drink, carry, hands_hips, laugh, thumbs, write.
# « look » : ce que le figurant regarde (cam = la caméra, l'id d'un autre figurant, ou [x, y, z]).
def track(*keys):
    out = []
    for k in keys:
        t, pos, yaw, pose = k[:4]
        key = {'t': T(t), 'pos': pos, 'yaw': yaw, 'pose': pose}
        if len(k) > 4 and k[4] is not None:
            key['look'] = k[4]
        out.append(key)
    return out


def loop(*keys):
    """Boucle de vie au lobby (temps en secondes, la dernière clé ferme la boucle)."""
    out = []
    for k in keys:
        t, pos, yaw, pose = k[:4]
        key = {'t': t, 'pos': pos, 'yaw': yaw, 'pose': pose}
        if len(k) > 4 and k[4] is not None:
            key['look'] = k[4]
        out.append(key)
    return out


WALK = 1.25  # vitesse de marche au lobby, blocs par seconde


def life(start, *steps):
    """Boucle de vie au lobby, sans glissade : on ne bouge qu'en marchant, à vitesse normale, face à sa route.
    Étapes : ('stay', secondes, pose, regard, lacet) ou ('go', [x, y, z], regard). La boucle revient à son départ."""
    t, pos, out = 0.0, list(start), []
    for st in steps:
        if st[0] == 'stay':
            _, dur, pose, look, yaw = st
            k = {'t': round(t, 2), 'pos': pos, 'yaw': yaw, 'pose': pose}
            t += dur
        else:
            _, dest, look = st
            k = {'t': round(t, 2), 'pos': pos, 'yaw': yaw_to(pos[0], pos[2], dest[0], dest[2]), 'pose': 'walk'}
            t += max(0.6, math.hypot(dest[0] - pos[0], dest[2] - pos[2]) / WALK)
            pos = list(dest)
        if look is not None:
            k['look'] = look
        out.append(k)
    assert math.dist(pos, start) < 1e-6, 'la boucle doit revenir à son départ'
    out.append(dict(out[0], t=round(t, 2)))
    return {'loop': out, 'period': round(t, 2)}


MONITORS = [6.6, 1.0, 6.9]
SET = [0.0, 1.4, -5.0]
TOP = 2.6  # le dessus du conteneur du plan
figurants = [
    {'id': 'assistant', 'skin': 'assistant', 'item': 'takuma-backrooms:clap',
     'idle': {'pos': [2.0, 0, 2.5], 'yaw': 30, 'pose': 'stand'},
     **life([2.0, 0, 2.5], ('stay', 6, 'stand', 'realisateur', 30), ('stay', 1.5, 'clap_ready', 'realisateur', 30),
              ('go', [3.6, 0, 4.4], None), ('stay', 7, 'cross_arms', 'realisateur', 40), ('stay', 3, 'stand', SET, 160),
              ('go', [2.0, 0, 2.5], None)),
     'track': track(
         (0.0, [0.6, 0, 2.6], 0, 'clap_ready', 'cam'),
         (2.2, [0.6, 0, 2.6], 0, 'clap', 'cam'),
         (2.4, [0.6, 0, 2.6], 90, 'walk', None),
         (4.4, [-3.4, 0, 2.0], 120, 'stand', 'acteur'),
         (6.3, [-3.4, 0, 2.0], 150, 'stand', 'singe'),
         (7.7, [-3.4, 0, 2.0], 150, 'recoil', 'singe'),
         (8.3, [-3.4, 0, 2.0], 150, 'laugh', 'acteur'),
         (10.2, [-3.4, 0, 2.0], 120, 'cross_arms', 'realisateur'),
     )},
    {'id': 'perchiste', 'skin': 'perchiste', 'item': 'takuma-backrooms:perche',
     'idle': {'pos': [-4.0, 0, -1.0], 'yaw': 200, 'pose': 'boom'},
     **life([-4.0, 0, -1.0], ('stay', 9, 'boom', SET, 200), ('stay', 9, 'boom', [0, 1.6, -3], 170)),
     'track': track(
         (0.0, [-4.0, 0, -1.2], 160, 'boom', 'acteur'),
         (7.7, [-4.0, 0, -1.2], 160, 'boom', 'singe'),
         (8.4, [-4.0, 0, -1.2], 170, 'boom', 'acteur'),
     )},
    {'id': 'acteur', 'skin': 'acteur', 'item': None,
     'idle': {'pos': [3.5, 0, -3.5], 'yaw': 0, 'pose': 'stand'},
     **life([3.2, 0, -3.4], ('stay', 5, 'stand', None, 20), ('stay', 6, 'talk', 'singe', 20), ('stay', 5, 'hands_hips', None, 20),
              ('stay', 4, 'stand', SET, 300)),
     'track': track(
         (0.0, [4.2, 0, -3.6], 90, 'stand', 'singe'),
         (3.8, [4.2, 0, -3.6], 90, 'walk', None),
         (6.0, [0.6, 0, -3.6], 120, 'stand', 'singe'),
         (6.3, [0.5, 0, -3.5], 170, 'recoil', 'singe'),
         (7.1, [0.4, 0, -3.0], 175, 'recoil', 'singe'),
         (7.65, [0.3, 0, -2.4], 175, 'sit_ground', 'singe'),
         (8.0, [0.3, 0, -1.9], 175, 'sit_ground', 'singe'),
         (8.4, [0.3, 0, -1.9], 175, 'laugh_ground', 'singe'),
         (9.7, [0.3, 0, -1.9], 175, 'sit_ground', 'singe'),
         (10.0, [0.3, 0, -2.0], 170, 'stand', 'singe'),
         (10.6, [0.3, 0, -2.0], 200, 'laugh', 'maquilleuse'),
         (12.0, [0.3, 0, -2.0], 200, 'stand', 'maquilleuse'),
     )},
    {'id': 'singe', 'skin': 'singe', 'item': None,
     'idle': {'pos': [-1.5, TOP, -7], 'yaw': 0, 'pose': 'crouch'},
     **life([-1.5, TOP, -7], ('stay', 8, 'crouch', None, 0), ('stay', 1, 'stand', None, 20), ('stay', 1.5, 'chest_beat', None, 20),
              ('stay', 7.5, 'crouch', None, 0)),
     'track': track(
         (0.0, [-0.5, TOP, -7.0], 10, 'crouch', None),
         (5.9, [-0.5, TOP, -7.0], 5, 'crouch', 'acteur'),
         (6.2, [-0.4, TOP, -6.8], 0, 'arms_up', 'acteur'),
         (6.6, [-0.4, TOP, -6.7], 0, 'chest_beat', 'cam'),
         (7.2, [-0.3, TOP, -6.6], 0, 'jump', 'acteur'),
         (7.4, [-0.1, TOP + 0.5, -5.8], 0, 'jump', 'acteur'),
         (7.65, [0.2, 0, -4.6], 0, 'crouch', 'acteur'),
         (7.8, [0.2, 0, -4.5], 0, 'arms_up', 'acteur'),
         (8.3, [0.2, 0, -4.5], 350, 'laugh', 'acteur'),
         (8.9, [0.2, 0, -4.5], 0, 'walk', 'acteur'),
         (9.5, [0.25, 0, -3.0], 0, 'reach', 'acteur'),
         (10.4, [0.4, 0, -3.1], 340, 'thumbs', 'cam'),
         (11.6, [0.4, 0, -3.1], 20, 'stand', 'acteur'),
     )},
    {'id': 'realisateur', 'skin': 'realisateur', 'item': None,
     'idle': {'pos': [5.5, 0, 8.6], 'yaw': 180, 'pose': 'sit_monitor', 'look': MONITORS},
     **life([5.5, 0, 8.6], ('stay', 12, 'sit_monitor', MONITORS, 180), ('stay', 4, 'sit', SET, 180), ('stay', 5, 'talk', 'assistant', 180),
              ('stay', 5, 'sit_monitor', MONITORS, 180)),
     'track': track(
         (0.0, [5.5, 0, 8.6], 180, 'sit_monitor', MONITORS),
         (0.2, [5.5, 0, 8.6], 180, 'sit', SET),
         (7.7, [5.5, 0, 8.6], 180, 'recoil', 'singe'),
         (8.0, [5.5, 0, 8.6], 180, 'talk', SET),
         (8.6, [5.5, 0, 8.6], 150, 'walk', 'acteur'),
         (10.6, [2.0, 0, 3.4], 35, 'talk', 'cam'),
         (11.2, [2.0, 0, 3.4], 30, 'push', 'cam'),
         (12.2, [2.0, 0, 3.4], 30, 'wave', 'cam'),
         (13.7, [2.0, 0, 3.4], 30, 'wave', 'cam'),
         (14.0, [1.7, 0, 4.4], 15, 'reach', 'cam'),
     )},
    {'id': 'machiniste', 'skin': 'machiniste', 'item': None,
     'idle': {'pos': [-10.0, 0, 8.0], 'yaw': 60, 'pose': 'drink'},
     **life([-10.0, 0, 8.0], ('stay', 8, 'drink', None, 60), ('go', [-12.5, 0, 9.6], None), ('stay', 5, 'stand', [-12.5, 1, 11], 180),
              ('go', [-10.0, 0, 8.0], None), ('go', [-7.2, 0, 9.0], None), ('stay', 6, 'drink', 'realisateur', 120), ('go', [-10.0, 0, 8.0], None)),
     'track': track(
         (0.0, [-15.0, 0, -9.6], 270, 'carry', None),
         (0.5, [-15.0, 0, -9.6], 270, 'carry', None),
         (4.5, [-7.2, 0, -9.8], 270, 'carry', None),
         (4.9, [-7.2, 0, -9.8], 220, 'stand', 'singe'),
         (7.7, [-7.2, 0, -9.8], 220, 'recoil', 'singe'),
         (8.3, [-7.2, 0, -9.8], 220, 'laugh', 'acteur'),
         (9.6, [-7.2, 0, -9.8], 220, 'hands_hips', 'acteur'),
     )},
    {'id': 'maquilleuse', 'skin': 'maquilleuse', 'item': None,
     'idle': {'pos': [17.4, 0, 16.4], 'yaw': 200, 'pose': 'stand'},
     **life([17.4, 0, 16.4], ('stay', 6, 'stand', None, 200), ('stay', 5, 'cross_arms', None, 200), ('go', [14.0, 0, 16.4], None),
              ('go', [9.0, 0, 13.5], None), ('stay', 6, 'talk', 'realisateur', 140), ('go', [14.0, 0, 16.4], None), ('go', [17.4, 0, 16.4], None)),
     'track': track(
         (0.0, [-2.4, 0, 4.0], 160, 'stand', SET),
         (8.8, [-2.4, 0, 4.0], 170, 'walk', 'acteur'),
         (10.6, [-0.6, 0, -1.4], 170, 'write', 'acteur'),
         (12.6, [-0.6, 0, -1.4], 170, 'write', 'acteur'),
     )},
]

# ================================================================ la caméra (vue du caméraman), sur le plateau
# t (s), position de l'oeil, lacet, tangage (positif = vers le bas), roulis, champ de vision.
camera = [K(T(t), pos, yaw, pitch, roll, fov) for (t, pos, yaw, pitch, roll, fov) in [
    (0.0, [0.25, 1.55, 6.3], 180, 2, 0, 62),
    (2.0, [0.0, 1.6, 6.0], 179, 3, 0.5, 60),
    (3.6, [0.05, 1.6, 5.8], 178, -2, 0, 54),
    (5.9, [0.0, 1.62, 5.5], 178, -5, -0.5, 48),
    (6.6, [0.0, 1.6, 5.5], 179, -9, 1.0, 40),        # zoom sec sur le singe qui se frappe la poitrine
    (7.2, [0.02, 1.6, 5.5], 179, -9, 0.5, 38),
    (7.45, [0.05, 1.58, 5.55], 179, -3, -1.0, 44),   # on suit son saut
    (7.7, [0.1, 1.55, 5.75], 177, 2, 3.0, 50),       # le caméraman sursaute
    (7.95, [0.06, 1.57, 5.7], 178, 0, -1.5, 52),
    (8.3, [0.05, 1.58, 5.7], 178, 1, 0.5, 56),
    (10.2, [0.0, 1.6, 5.8], 162, 3, 0, 62),
    (12.0, [0.0, 1.6, 6.0], 168, 2, 0, 64),
    (12.4, [0.0, 1.6, 6.05], 169, 2, 0.5, 64),       # il recule : un pas, puis un autre
    (12.6, [0.02, 1.52, 6.4], 170, 3, -1.5, 65),
    (12.8, [0.0, 1.56, 6.9], 172, 1, -1.5, 66),
    (13.3, [0.03, 1.49, 7.35], 174, 1, 1.0, 67),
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
    (COUPEZ, 'Réalisateur', 'Coupez ! Coupez, coupez !', 'coupez'),
    (ENORME, 'Assistant', 'Énorme, le saut !', 'enorme'),
    (PEUR, 'Acteur', "Il m'a vraiment fait peur, lui !", 'peur'),
    (GENIAL, 'Réalisateur', "C'était génial, franchement !", 'genial'),
    (RECULE, 'Réalisateur', 'Recule un peu, je veux tout le conteneur dans le cadre.', 'recule'),
    (ENCORE, 'Réalisateur', 'Encore... encore un peu...', 'encore'),
    (ATTENDS, 'Réalisateur', 'Hé ! Attention !', 'attends'),
]
LIGNES_CHUTE = [(T(14.1) + 0.55, 'Caméraman', 'Oh non ! Non non non !', 'chute')]   # pendant la chute
LIGNES_ARRIVEE = [(7.0, 'Caméraman', 'Allô ?', 'allo'), (8.7, 'Caméraman', "Il y a quelqu'un ?", 'quelquun')]  # au Level 0
def sous_titres(lignes, tail=0.25):
    return [{'t': round(t, 2), 'end': round(t + min(VOIX.get(v, 1.5), 2.6 if v in ('chute', 'allo', 'quelquun') else 99) + tail, 2),
             'who': who, 'text': text} for (t, who, text, v) in lignes]


subtitles = sous_titres(LIGNES + LIGNES_CHUTE)
REC_AT = 1.6

sounds = [{'t': round(t, 2), 'id': 'takuma-backrooms:tournage.' + v, 'vol': 1.0, 'pitch': 1.0} for (t, who, text, v) in LIGNES + LIGNES_CHUTE]
sounds += [
    {'t': 0.0, 'id': 'minecraft:ui.button.click', 'vol': 0.6, 'pitch': 0.5},
    {'t': T(2.2), 'id': 'minecraft:block.wooden_trapdoor.close', 'vol': 1.0, 'pitch': 1.6},   # le clap
    {'t': 0.0, 'id': 'takuma-backrooms:tournage.ambiance_soir', 'vol': 0.55, 'pitch': 1.0},
    {'t': T(6.2), 'id': 'minecraft:entity.ravager.roar', 'vol': 0.7, 'pitch': 1.4},
    {'t': T(6.6), 'id': 'minecraft:entity.ravager.ambient', 'vol': 0.5, 'pitch': 1.6},
    {'t': T(7.25), 'id': 'minecraft:entity.player.attack.sweep', 'vol': 0.5, 'pitch': 0.7},
    {'t': T(7.65), 'id': 'minecraft:entity.player.big_fall', 'vol': 0.8, 'pitch': 1.0},
    {'t': T(7.7), 'id': 'minecraft:entity.ravager.roar', 'vol': 0.8, 'pitch': 1.2},
    {'t': T(7.72), 'id': 'minecraft:entity.player.hurt', 'vol': 0.6, 'pitch': 1.2},
    {'t': T(7.8), 'id': 'minecraft:entity.player.small_fall', 'vol': 0.7, 'pitch': 0.9},
    {'t': T(8.0) + 0.3, 'id': 'minecraft:block.wooden_trapdoor.close', 'vol': 0.6, 'pitch': 1.8},
    {'t': T(8.0) + 1.0, 'id': 'takuma-backrooms:tournage.applaudissements', 'vol': 0.7, 'pitch': 1.0},
    {'t': T(12.55), 'id': 'minecraft:block.stone.step', 'vol': 0.6, 'pitch': 0.9},
    {'t': T(13.25), 'id': 'minecraft:block.stone.step', 'vol': 0.6, 'pitch': 0.85},
    {'t': T(13.75), 'id': 'minecraft:block.stone.step', 'vol': 0.6, 'pitch': 0.9},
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
        K(7.30, [0, 1.62, 0], -12, -2, 0, 70),
        K(8.20, [0, 1.62, 0], -55, -3, 0, 70),
        K(9.20, [0, 1.62, 0], 40, 1, 0, 70),
        K(10.0, [0, 1.62, 0], 0, 0, 0, 70),
    ],
    'subtitles': sous_titres(LIGNES_ARRIVEE, tail=0.1),
    'sounds': [
        {'t': 0.08, 'id': 'takuma-backrooms:tournage.traversee_sourde', 'vol': 0.9, 'pitch': 0.9},
        {'t': 0.36, 'id': 'takuma-backrooms:tournage.impact_sol', 'vol': 1.0, 'pitch': 0.9},
        {'t': 0.37, 'id': 'minecraft:entity.player.big_fall', 'vol': 0.7, 'pitch': 0.7},
        {'t': 0.40, 'id': 'takuma-backrooms:tournage.acouphene', 'vol': 0.5, 'pitch': 1.0},
        {'t': 1.60, 'id': 'spb-revamped:fluorescent_light', 'vol': 0.9, 'pitch': 1.0},
        {'t': 5.00, 'id': 'spb-revamped:carpet_walk', 'vol': 0.6, 'pitch': 0.9},
        {'t': 6.40, 'id': 'spb-revamped:carpet_walk', 'vol': 0.5, 'pitch': 1.0},
    ] + [{'t': t, 'id': 'takuma-backrooms:tournage.' + v, 'vol': 1.0, 'pitch': 1.0} for (t, who, text, v) in LIGNES_ARRIVEE],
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
    'length': 10.4,
}

data = {
    'version': 2,
    'origin': [0, 64, 0],
    'spawn': {'pos': [0.5, 0, 16.5], 'yaw': 180},
    'wall': WALL,
    'clear': CLEAR,
    'props': props,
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


# ================================================================ vérification : personne ne marche dans un bloc
SOFT = ('air', 'light', 'carpet', 'rail', 'grass', 'tall_grass', 'dandelion', 'poppy', 'oxeye_daisy', 'cornflower', 'lantern', 'chain')


def collisions():
    solid = set()
    for x0, y0, z0, x1, y1, z1, b in boxes:
        name = b.split(':')[-1].split('[')[0]
        if y1 < 0 or y0 > 1 or any(name == s or name.endswith('_' + s) for s in SOFT):
            continue
        if (x1 - x0 + 1) * (z1 - z0 + 1) > 4000:
            continue  # le sol
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                solid.add((x, z))
    problems = []
    for f in figurants:
        for kind, keys in (('cinématique', f['track']), ('lobby', f.get('loop', []))):
            if not keys:
                continue
            t, end = keys[0]['t'], keys[-1]['t']
            while t <= end:
                a = max((k for k in keys if k['t'] <= t), key=lambda k: k['t'])
                b = min((k for k in keys if k['t'] > t), key=lambda k: k['t'], default=a)
                u = 0 if b is a else (t - a['t']) / (b['t'] - a['t'])
                x, y, z = (a['pos'][i] + (b['pos'][i] - a['pos'][i]) * u for i in range(3))
                if y < 0.5:
                    for cx, cz in {(math.floor(x + dx), math.floor(z + dz)) for dx in (-.28, .28) for dz in (-.28, .28)}:
                        if (cx, cz) in solid:
                            problems.append('%s (%s) à %.1f s en %.1f, %.1f : bloc %d, %d' % (f['id'], kind, t, x, z, cx, cz))
                            break
                t += 0.1
    return problems


if __name__ == '__main__':
    bad = collisions()
    for m in bad[:40]:
        print('COLLISION', m)
    out = os.path.join(RES, 'tournage')
    os.makedirs(out, exist_ok=True)
    with open(os.path.join(out, 'plateau.json'), 'w', encoding='utf-8') as f:
        json.dump(data, f, ensure_ascii=False, separators=(',', ':'))
    import gen_skins
    for make in gen_skins.ALL.values():
        make()
    vol = sum((b[3] - b[0] + 1) * (b[4] - b[1] + 1) * (b[5] - b[2] + 1) for b in boxes)
    print('plateau :', len(boxes), 'pavés (%d blocs),' % vol, len(figurants), 'figurants, caméra', len(camera), 'clés')
    print('chute à %.2f s, %d sols traversés, neige à %.2f s, arrivée à %.2f s, fin à %.2f s' % (
        F, len(crossings), CUT, landing['start'], landing['start'] + landing['length']))
