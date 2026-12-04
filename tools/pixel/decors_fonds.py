"""Les fonds en parallaxe de `Downloads\\Pixels\\background` (packs craftpix, « Super Mountain Dusk », « The Dawn »…) et les
objets du giga pack MutterPixel, pour les décors de l'Aventure. Appelé par convertir_gandalf_decors.py (skins).

Aucun dessin n'est agrandi ni réduit (sa règle du 25/11/2026) : chacun garde ses pixels, et sa taille à l'écran vient de
sa finesse (`im.info["grain"]` : pixels du dessin par pixel du jeu, RpgArt.Prop.grain), que le jeu range par couches.
Seule exception, acceptée par lui le 25/11 : une source plus fine que l'écran de la tablette (il faudrait plus de
MAX_GRAIN pixels du dessin par pixel du jeu) y est ramenée en douceur (`fit`).

Un fond du pack est une pile de couches de même taille (le ciel d'abord), à la finesse qui lui fait couvrir FOND_ROWS
pixels du jeu : le bas de l'image tombe au bas de la bande (le chemin en cache le pied), le ciel au-dessus prend la
couleur du haut de la première couche. Les couches du pack se raccordent en largeur : elles se répètent.
"""
import math
import os
import random
import re

from PIL import Image

BG = r"C:\Users\link2\Downloads\Pixels\background"
GIGA = r"C:\Users\link2\AndroidStudioProjects\Documents NON commit du projet\Giga pixel pack"
# La hauteur d'un fond, en pixels du jeu : la bande en montre 76 ; un peu plus passe sous le chemin.
FOND_ROWS = 88
# Le haut de la bande la plus haute (téléphone, tablette en grand), compté depuis le bas d'un fond : 76 lignes au-dessus
# du chemin et 24 de plus (EXTRA de convertir_gandalf_decors). Un fond qui s'arrête plus bas laisse un ciel uni au-dessus.
BAND_TOP = 100
# Les anciennes mesures, en lignes fines (deux par pixel du jeu) : les places des objets des scènes y sont comptées.
FOND_H = 2 * FOND_ROWS
# La finesse la plus fine que l'écran de la tablette montre encore : sa bande fait 76 pixels du jeu sur ~300 vrais.
MAX_GRAIN = 4
FIRE = 0xFFC878
# Une lumière couleur FIRE assez grande fait monter de la fumée (RpgScene.SMOKE_FIRE) : les lampes et bougies ont les leurs.
CANDLE = 0xFFDCA0
LANTERN = 0xFFF2E0


def graded(im, grain):
    """[im] marqué de sa finesse [grain] (lue par Skin.bg / Skin.put)."""
    im.info["grain"] = grain
    return im


def fit(im, factor):
    """L'exception : [im], plus fin que l'écran, réduit de [factor] en douceur, sans demi-transparence, à MAX_GRAIN."""
    im = im.resize((max(1, round(im.width * factor)), max(1, round(im.height * factor))), Image.LANCZOS)
    im.putalpha(im.getchannel("A").point(lambda v: 255 if v >= 110 else 0))
    REDUCED.append(factor)
    return graded(im, MAX_GRAIN)


# Les réductions faites (l'exception de fit), comptées pour le bilan de l'outil.
REDUCED = []


def background(im, rows=FOND_ROWS, tall=None):
    """Une couche de fond telle quelle, à la finesse qui lui fait couvrir [rows] pixels du jeu ([tall] : sa hauteur
    utile, si ce n'est toute l'image) ; plus fine que l'écran, ramenée à MAX_GRAIN (`fit`)."""
    tall = tall or im.height
    k = int(tall / rows + .5)
    if k > MAX_GRAIN:
        return fit(im, rows * MAX_GRAIN / tall)
    return graded(im, max(1, k))


def grain_for(scale):
    """La finesse qui donne au dessin intact la taille qu'avait sa réduction à [scale] sur l'ancienne couche fine (deux
    pixels par pixel du jeu) : 2 / scale, la plus fine des deux en cas d'égalité."""
    return max(1, int(2 / scale + .5))


def sized(im, scale):
    """Le dessin [im] tel quel, à la finesse de [scale] (grain_for) ; plus fin que l'écran, ramené à MAX_GRAIN. Note
    dans info["was"] combien de ses pixels valent un pixel de l'ancien dessin réduit (pour y reporter une lumière)."""
    k = grain_for(scale)
    if k > MAX_GRAIN:
        out = fit(im, scale * MAX_GRAIN / 2)
        out.info["was"] = MAX_GRAIN / 2
        return out
    out = graded(im, k)
    out.info["was"] = 1 / scale
    return out


def layer(rel):
    """Une couche du pack, telle quelle (background)."""
    return background(Image.open(os.path.join(BG, rel)).convert("RGBA"))


def fond(s, rels, speeds):
    """Pose les couches [rels] (du ciel vers l'avant) sous la bande du décor [s], à leurs vitesses."""
    for k, (rel, sp) in enumerate(zip(rels, speeds)):
        im = layer(rel)
        if k == 0 and s.sky is None:
            s.sky = im.getpixel((0, 0))[:3]
        s.bg(im, im.height, 76, fine=True, speed=sp)


def giga(rel, scale=1.0, strip=False):
    """Un objet du giga pack, recadré, tel quel ; [strip] : une bande d'images carrées (une animation) ; [scale] : la taille
    qu'il avait sur l'ancienne couche fine, devenue sa finesse (sized)."""
    im = Image.open(os.path.join(GIGA, rel)).convert("RGBA")
    if strip:
        # « _stripN » : N images côte à côte (pas toujours carrées : maïs 32 × 64, locomotive 256 × 128).
        m = re.search(r"_strip(\d+)", rel)
        n = int(m.group(1)) if m else im.width // im.height
        fw = im.width // n
        frames = [im.crop((k * fw, 0, (k + 1) * fw, im.height)) for k in range(n)]
    else:
        frames = [im]
    box = None
    for f in frames:
        b = f.getbbox()
        if b:
            box = b if box is None else (min(box[0], b[0]), min(box[1], b[1]), max(box[2], b[2]), max(box[3], b[3]))
    return [sized(f.crop(box), scale) for f in frames]


def halves(frames):
    """Une planche de deux objets côte à côte : les deux, recadrés."""
    f = frames[0]
    out = []
    for x0, x1 in ((0, f.width // 2), (f.width // 2, f.width)):
        p = f.crop((x0, 0, x1, f.height))
        out.append([p.crop(p.getbbox())])
    return out


def near(s, frames, xs, period, fps=8.0, feet=62):
    """Un objet fin (à sa finesse) au premier plan, au pas du chemin."""
    s.put(frames, xs, feet, fine=True, speed=1.0, period=period, fps=fps, kind="near")


# La ligne des pieds des objets d'une rangée (SOL, en lignes fines d'une couche de FOND_H) en pixels du jeu.
def feet_of(sink=0):
    return 76 - (FOND_H - (SOL + sink)) / 2


def row_props(s, objs, speed, color=None, k=0.0, gap=6, sink=0, start=40, end=40):
    """Une rangée d'objets [objs] (images ou listes d'images animées) qui défile à [speed], chacun tel quel à sa finesse,
    côte à côte à [gap] lignes fines d'écart (comme l'ancienne couche où ils étaient incrustés), les pieds sous la ligne
    du chemin ; fondus de [k] vers [color] (plus loin, plus pâles). Ceux de même finesse sont posés ensemble : le jeu
    leur donne une seule couche."""
    x, placed = start / 2, []
    for o in objs:
        frames = o if isinstance(o, list) else [o]
        w = frames[0].width / frames[0].info.get("grain", 2)
        placed.append((frames, x + w / 2))
        x += w + gap / 2
    period = int(x + end / 2)
    put_free(s, placed, period, speed, color, k, feet_of(sink))
    return period


def put_free(s, placed, period, speed, color=None, k=0.0, feet=None):
    """Les objets [(images, milieu x en pixels du jeu)] posés à leur place tous les [period] pixels (le jeu ne les tire
    pas au sort), à [speed], fondus de [k] vers [color] ; groupés par finesse."""
    feet = feet_of() if feet is None else feet
    for frames, x in sorted(placed, key=lambda p: p[0][0].info.get("grain", 2)):
        fr = [mix(f, color, k) for f in frames] if color and k else frames
        s.put(fr, [x], feet, fine=True, speed=speed, period=period, fps=8.0 if len(fr) > 1 else 0.0, kind="free")


# ---- le camp de la horde : l'étage bonus des gobelins, squelettes et bêtes de guerre ---------------------------------
HORDE = "camp_horde"
DUSK_B = "Super Mountain Dusk Files/Assets/version B/Layers/"
G = "104 goblin_camp/"
W = "123 Medieval War Camp 1.1/"


def wide(tile, n):
    """[n] tuiles du pack bout à bout, une sur deux en miroir : une couche large où incruster des objets."""
    out = Image.new("RGBA", (tile.width * n, tile.height))
    for k in range(n):
        out.paste(tile.transpose(Image.FLIP_LEFT_RIGHT) if k % 2 else tile, (k * tile.width, 0))
    out.info = dict(tile.info)
    return out


def mix(im, color, k):
    """L'objet [im] fondu de [k] (0 à 1) vers [color] : plus loin, il prend la couleur de l'air du décor (ses pixels,
    sa taille et sa finesse ne changent pas)."""
    r, g, b, a = im.split()
    c = Image.new("RGB", im.size, color)
    out = Image.blend(Image.merge("RGB", (r, g, b)), c, k)
    out.putalpha(a)
    out.info = dict(im.info)
    return out


def ground_strip(w, h, top, color, edge):
    """Une couche vide avec, de la ligne [top] au bas, un sol uni [color] dont le haut est un liseré [edge] irrégulier."""
    im = Image.new("RGBA", (w, h))
    px = im.load()
    for x in range(w):
        bump = (x * 7 % 5 == 0) + (x * 13 % 11 == 0)
        for y in range(top - bump, h):
            px[x, y] = (edge if y <= top else color) + (255,)
    return im


def horde_camp(D):
    """Le camp de guerre de la horde, au soir, d'après « Super Mountain Dusk » (version B) : les tours de guet dans la
    forêt brumeuse (fondues dans sa brume), devant elle les sapins noirs. Au bord du chemin, au pas des combattants :
    bannières, totems, tambour, marmite et feu de camp (qui éclairent). [D] : le module convertir_gandalf_decors (Skin, sol)."""
    s = D.Skin(HORDE, -1)
    # Le ciel a son soleil : répété à chaque tuile, la bande en montrait quatre. Courante, la tuile sans soleil ; rare
    # (jamais deux à l'écran), celle du pack.
    sky = layer(DUSK_B + "sky.png")
    # Sans soleil : le bord gauche du ciel (rien que des bandes de nuages), répété en miroir sur toute la largeur.
    edge = sky.crop((0, 0, 60, sky.height))
    plain = graded(Image.new("RGBA", sky.size), sky.info["grain"])
    for k, x in enumerate(range(0, sky.width, 60)):
        plain.paste(edge.transpose(Image.FLIP_LEFT_RIGHT) if k % 2 else edge, (x, 0))
    s.sky = sky.getpixel((0, 0))[:3]
    s.bg(plain, plain.height, 76, fine=True, speed=0.0, variants=[plain, sky], rest=1)
    fond(s, [DUSK_B + n + ".png" for n in ("far-mountains", "middle-mountains")], (.02, .05))
    haze = (104, 66, 110)
    # Les tours de guet, seuls objets du giga pack gardés (sa demande du 23/11 : les tentes en perspective ne se posent pas
    # sur un sol vu de côté) : devant la forêt brumeuse, à son pas, le pied enfoncé sous la ligne du chemin, caché par lui.
    trees = wide(layer(DUSK_B + "far-trees.png"), 5)
    s.bg(trees, trees.height, 76, fine=True, speed=.09)
    tower = mix(halves(giga("026 Colossal Ruined Towers/Wooden_Watch_Towers.png", .35))[0][0], haze, .3)
    span = trees.width / trees.info["grain"]
    put_free(s, [([tower], span * .22)], int(span), .09, feet=64)
    put_free(s, [([tower.transpose(Image.FLIP_LEFT_RIGHT)], span * .77)], int(span), .09, feet=64)
    front = layer(DUSK_B + "near-trees.png")
    s.bg(front, front.height, 76, fine=True, speed=.2)
    # Au bord du chemin, au pas des combattants : les petits objets, qui ont un pied à plat (validés par lui le 23/11).
    P = 1300
    pot = giga(G + "cooking_pot_1_strip9.png", strip=True)
    near(s, giga(G + "goblin_banner_1.png"), [60], P)
    near(s, giga(G + "Totem.png"), [200], P)
    near(s, pot, [340], P, fps=9)
    s.glows[id(pot[0])] = (pot[0].width // 2, pot[0].height - 8, 30, FIRE)
    near(s, giga(G + "skull_totem.png"), [520], P)
    near(s, giga(G + "War_Drum.png"), [640], P)
    near(s, giga(G + "goblin_banner_3.png"), [760], P)
    near(s, giga(G + "wep_rack_1.png"), [1040], P)
    near(s, giga(G + "goblin_banner_2.png"), [1160], P)
    s.ground(D.GRASS)
    # Le feu de camp de base (GandalfHardcore, celui du campement au crépuscule ; celui du giga pack refusé le 23/11),
    # à la taille de la bande, après le chemin.
    S = D.sheet_modules()[0]
    import kit
    fire = S.half(kit.figure(191, 0))
    # Recadrées une à une : sur une même toile, pieds au milieu en bas (comme from_sheet).
    fw, fh = max(f.width for f in fire), max(f.height for f in fire)
    pads = []
    for f in fire:
        c = Image.new("RGBA", (fw, fh))
        c.paste(f, ((fw - f.width) // 2, fh - f.height))
        pads.append(c)
    fire = pads
    s.put(fire, [900], D.FEET, period=P, fps=8)
    s.glows[id(fire[0])] = (15, 20, 40, FIRE)
    return s


# ---- la série : un décor à débloquer par fond de Downloads\background (sa demande du 23/11/2026) --------------------
# Chaque ligne : clé, couches (chemins relatifs à BG, du ciel vers l'avant), monde (0 Prairie, 1 Forêt, 2 Grotte,
# 3 Désert, 4 Glace, 5 Enfers), sol, nom anglais, nom français. Les vitesses vont de 0 (le ciel) à .2 (la couche de devant).
def _n(folder, nums):
    return ["%s/%s.png" % (folder, k) for k in nums]


DUSK = "Super Mountain Dusk Files/Assets/"
PB = "Paralax background Pack/"
FF = "Free Pixel Art Forest/PNG/Background layers/Layer_00%s.png"
GB = "PNG/game_background_%d/layers/%s.png"
CITY = ("GandalfHardcore City Tiles/GandalfHardcore city tiles 32x32.png", (32, 0, 64, 16))
SERIE = [
    ("ville_nuit", _n("city 1", range(1, 7)), 2, "CITY", "Night city", "Ville de nuit"),
    ("ville_rose", _n("city 2", range(1, 8)), 5, "CITY", "Pink city", "Ville rose"),
    ("ville_bleue", _n("city 3", range(1, 7)), 4, "CITY", "Blue city", "Ville bleue"),
    ("ville_rouge", _n("city 4", (1, 2, 3, 4, 5, 7, 8)), 3, "CITY", "Red city", "Ville rouge"),
    ("ville_jour", _n("city 5", range(1, 7)), 0, "CITY", "City by day", "Ville de jour"),
    ("ville_violette", _n("city 6", range(1, 8)), 5, "CITY", "Violet city", "Ville violette"),
    ("ville_nuages", _n("city 7", range(1, 7)), 4, "CITY", "City in the clouds", "Ville sous les nuages"),
    ("ville_turquoise", _n("city 8", range(1, 7)), 1, "CITY", "Teal city", "Ville turquoise"),
    # Sans la couche 10 du pack (un aplat de prairie pâle, posé devant tout, qui faisait une bande claire au-dessus du
    # chemin : sa remarque du 29/11) ; les collines descendues touchent le chemin (RETOUCHES) ; ses arbres (couches 5, 6
    # et 7) passent en groupes tirés au sort (GROVES).
    ("grand_chene", _n("nature_1", (1, 2, 3, 8)), 0, "GRASS", "Great oak", "Grand chêne"),
    ("collines", _n("nature_2", range(1, 5)), 0, "GRASS", "Green hills", "Collines vertes"),
    ("pic_enneige", _n("nature_3", range(1, 5)), 4, "GRASS", "Snowy peak", "Pic enneigé"),
    ("bosquets", _n("nature_4", range(1, 5)), 1, "GRASS", "Groves", "Bosquets"),
    ("grands_nuages", _n("nature_5", range(1, 6)), 0, "GRASS", "Big clouds", "Grands nuages"),
    ("montagne_nuit", _n("nature_6", range(1, 4)), 4, "SNOW", "Mountain at night", "Montagne de nuit"),
    ("rochers_dresses", _n("nature_7", range(1, 3)), 3, "GRASS", "Standing rocks", "Rochers dressés"),
    ("falaises", _n("nature_8", (1,)), 3, "SAND", "Sea cliffs", "Falaises"),
    ("colline_fleurie", _n("PNG/summer 1", range(1, 5)), 0, "GRASS", "Flowery hill", "Colline fleurie"),
    ("prairie_ciel", _n("PNG/summer 2", range(1, 5)), 0, "GRASS", "Open sky meadow", "Prairie sous le ciel"),
    ("orage_lointain", _n("PNG/summer 3", range(1, 5)), 3, "GRASS", "Distant storm", "Orage lointain"),
    ("sapins_bleus", _n("PNG/summer 4", range(1, 4)), 1, "GRASS", "Blue firs", "Sapins bleus"),
    ("montagne_verte", _n("PNG/summer5", range(1, 5)), 0, "GRASS", "Green mountain", "Montagne verte"),
    ("allee_bouleaux", _n("PNG/summer6", range(1, 6)), 1, "GRASS", "Birch lane", "Allée de bouleaux"),
    ("plaine", _n("PNG/summer7", range(1, 5)), 0, "GRASS", "Plain", "Plaine"),
    ("cumulus", _n("PNG/summer8", range(1, 5)), 3, "GRASS", "Cumulus", "Cumulus"),
    ("lac_montagne", [GB % (1, n) for n in ("sky", "clouds_1", "clouds_2", "clouds_3", "clouds_4", "rocks_1", "rocks_2")], 4, "GRASS",
     "Mountain lake", "Lac de montagne"),
    ("dunes_roses", [GB % (2, n) for n in ("sky", "clouds_1", "clouds_2", "clouds_3", "birds", "pines", "rocks_1", "rocks_2", "rocks_3")], 3,
     "SAND", "Pink dunes", "Dunes roses"),
    ("foret_lune", [GB % (3, n) for n in ("sky", "clouds_1", "clouds_2", "rocks", "ground_1", "ground_2", "ground_3", "plant")], 1,
     "FOREST_GROUND", "Moonlit forest", "Forêt sous la lune"),
    ("cascades", [GB % (4, n) for n in ("sky", "clouds_1", "clouds_2", "rocks", "ground")], 2, "CASTLE", "Waterfalls", "Cascades"),
    ("grotte_bleue", ["all/blue_L%d.png" % k for k in range(1, 5)], 2, "CASTLE", "Blue cave", "Grotte bleue"),
    ("grotte_grise", ["all/grey_L%d.png" % k for k in range(1, 5)], 2, "CASTLE", "Grey cave", "Grotte grise"),
    ("grotte_violette", ["all/purple_L%d.png" % k for k in range(1, 5)], 2, "CASTLE", "Violet cave", "Grotte violette"),
    ("grotte_rouge", ["all/red_L%d.png" % k for k in range(1, 5)], 5, "HELL_DARK", "Red cave", "Grotte rouge"),
    ("apres_midi", [PB + "afternoon/" + n for n in ("Bckg.png", "Mountain.png", "Cloud.png")], 4, "SNOW", "Afternoon peaks", "Sommets d\'après-midi"),
    ("falaise_mer", [PB + "Cliff/" + n for n in ("Bckg.png", "Cloud.png", "Sea.png")], 3, "SAND", "Cliff by the sea",
     "Falaise sur la mer"),
    ("mont_vert", [PB + "Green mountain/" + n for n in ("Bckg.png", "Clouds#1.png", "Clouds.png", "Green_mountain.png")], 0,
     "GRASS", "Green mount", "Mont vert"),
    ("lune_rousse", [DUSK + "version A/Layers/" + n + ".png" for n in ("sky", "far-clouds", "near-clouds", "far-mountains", "mountains", "trees")],
     4, "SNOW", "Harvest moon", "Lune rousse"),
    ("canyon", [DUSK + "Version C/layers/" + n + ".png" for n in ("sky", "clouds", "far-mountains", "canyon", "front")], 3, "SAND", "Canyon",
     "Canyon"),
    ("deux_lunes", [DUSK + "Old Version/layers/parallax-mountain-" + n + ".png" for n in ("bg", "montain-far", "mountains", "trees", "foreground-trees")],
     4, "SNOW", "Twin moons", "Deux lunes"),
    ("aube_rouge", _n("The Dawn/Layers", range(1, 9)), 5, "HELL_DARK", "Red dawn", "Aube rouge"),
    ("foret_profonde", [FF % n for n in ("11_0", "10_1", "09_2", "08_3", "06_4", "05_5", "03_6", "02_7", "01_8", "00_9")], 1, "FOREST_GROUND",
     "Deep forest", "Forêt profonde"),
    ("montagnes_grises", ["background1.png", "background2.png", "background3.png"], 4, "SNOW", "Grey mountains", "Montagnes grises"),
]

# Les fonds venus après les scènes, à la fin de la liste des décors (ajoutés le 25/11 au soir : les autres gardent leur
# rang). Le pack Mattz « Fantasy Forest » : quatre couches de 320 × 320, coupées en haut et en bas (RETOUCHES) pour
# faire une bande, sinon elles se répétaient trois fois sur la largeur.
MATTZ = r"C:\Users\link2\AndroidStudioProjects\Documents NON commit du projet\Mattz art pixel art itch io achat\FULL_Fantasy Forest\Backgrounds\%s.png"
SERIE_FIN = [
    ("monts_nuages", [MATTZ % n for n in ("Sky", "Clouds", "Rock Mountains", "Grass Mountains")], 0, "GRASS",
     "Peaks in the clouds", "Monts dans les nuages"),
]


# Les retouches de certains fonds. `rows` : (haut, bas) des lignes gardées de chaque couche (le reste de l'image est un
# aplat de plateforme) ; `merge` : (i, j) les couches i à j-1 fondues en une (un arbre en morceaux) ; `spread` : {couche :
# (a, b, n)}, un élément unique entre les colonnes a et b du pack (lune, maison, pic) : la couche est rallongée de n
# paires de sa partie vide (en miroir, pour que tout se raccorde), l'élément ne revient qu'une fois sur toute la longueur ;
# `crown` : la couche (après merge) d'un arbre que le bord du haut de l'image coupe : il reçoit une cime (voir crown) ;
# `lower` : {couche : pixels du jeu}, de combien elle descend sous la bande (son pied passe sous le chemin) ;
# `skip` : les couches que le décor ne pose pas (les vitesses des autres ne changent pas) : par exemple ses nuages peints,
# quand le jeu calcule les siens (ciel vivant : RpgArt.LIVE_SKIES) ; `top` : pixels du jeu ajoutés en haut (première
# ligne répétée) ; `grain` : la finesse imposée (plus petite : le dessin intact paraît plus grand et couvre la bande).
RETOUCHES = {
    # Le grand chêne (sa remarque du 29/11 : collines trop hautes) : collines descendues ; ses arbres, voir GROVES ; ses
    # nuages (couche 1) sont calculés par le jeu (PxClouds, RpgBackdrop.between) : la couche du pack n'est pas posée.
    "grand_chene": dict(lower={2: 6}, skip=(1,)),
    "pic_enneige": dict(spread={1: (90, 540, 5)}),
    "montagne_verte": dict(spread={1: (85, 380, 3)}),
    "lune_rousse": dict(spread={0: (100, 205, 8)}),
    "deux_lunes": dict(spread={0: (110, 165, 3)}),
    # Les grottes : leurs couches ne font que 83 lignes, la bande jusqu'à 100 : le plafond uni monte jusque-là (sa remarque
    # du 03/12 : du vide entre le haut de la bande et les stalactites).
    "grotte_bleue": dict(top=17),
    "grotte_grise": dict(top=17),
    "grotte_violette": dict(top=17),
    "grotte_rouge": dict(top=17),
    # Les fonds dont le haut est dessiné (nuages, feuillages, immeubles) : à la finesse 4, 81 à 88 lignes sous une bande
    # qui va jusqu'à BAND_TOP (sa remarque du 04/12 : une bande de ciel uni au-dessus du dessin). À la finesse 3 : 108
    # lignes et plus, dessin intact, un tiers plus grand ; le haut dépasse un peu.
    "orage_lointain": dict(grain=3),
    "ville_jour": dict(grain=3),
    "collines": dict(grain=3),
    "prairie_ciel": dict(grain=3),
    "allee_bouleaux": dict(grain=3),
    "plaine": dict(grain=3),
    "rochers_dresses": dict(spread={1: (20, 275, 2)}, grain=3),
    "colline_fleurie": dict(spread={3: (205, 525, 2)}, grain=3),
    "aube_rouge": dict(spread={1: (820, 1180, 2)}, grain=3),
    "montagnes_grises": dict(rows=(0, 470)),
    # Le bas des nuages et les collines (le pied des collines passe sous le chemin) : 200 lignes, la finesse 2 (le
    # haut des nuages jusqu'à BAND_TOP : avant 176 lignes, le 04/12).
    "monts_nuages": dict(rows=(72, 272)),
}


def spread(im, a, b, n):
    """La couche [im] rallongée de [n] paires de sa partie sans l'élément des colonnes a à b (voir RETOUCHES)."""
    W, H = im.size
    right = W - b >= a
    seg = im.crop((b, 0, W, H)) if right else im.crop((0, 0, a, H))
    mir = seg.transpose(Image.FLIP_LEFT_RIGHT)
    parts = [im] + ([mir, seg] if right else [seg, mir]) * n
    out = Image.new("RGBA", (sum(q.width for q in parts), H))
    x = 0
    for q in parts:
        out.paste(q, (x, 0))
        x += q.width
    return out


def raised(im, rows):
    """La couche [im] rallongée vers le haut de [rows] pixels du jeu, de sa première ligne répétée (un plafond uni : les
    stalactites y restent accrochées, quelle que soit la hauteur de la bande, au lieu de pendre sous le ciel)."""
    add = rows * im.info["grain"]
    out = Image.new("RGBA", (im.width, im.height + add))
    out.paste(im.crop((0, 0, im.width, 1)).resize((im.width, add), Image.NEAREST), (0, 0))
    out.paste(im, (0, add))
    out.info.update(im.info)
    return out


def prepared(key, rels):
    """Les couches d'un fond de la série, retouchées (RETOUCHES), telles quelles, toutes à la même finesse (background)."""
    opt = RETOUCHES.get(key, {})
    ims = [Image.open(os.path.join(BG, r)).convert("RGBA") for r in rels]
    if "rows" in opt:
        t, b = opt["rows"]
        ims = [im.crop((0, t, im.width, min(b, im.height))) for im in ims]
    if "merge" in opt:
        i, j = opt["merge"]
        m = Image.new("RGBA", ims[i].size)
        for im in ims[i:j]:
            m.alpha_composite(im)
        ims = ims[:i] + [m] + ims[j:]
    tall = max(im.height for im in ims)
    if "crown" in opt:
        ims[opt["crown"]] = crown(ims[opt["crown"]])
    for k, (a, b, n) in opt.get("spread", {}).items():
        ims[k] = spread(ims[k], a, b, n)
    out = [graded(im, opt["grain"]) if "grain" in opt else background(im, tall=tall) for im in ims]
    if "top" in opt:
        out = [raised(im, opt["top"]) for im in out]
    for k, low in opt.get("lower", {}).items():
        out[k].info["low"] = low
    return out


def crown(im, cap=44, seed=3):
    """La cime d'un arbre que le bord du haut de l'image coupe (le grand chêne) : un dôme bosselé de [cap] lignes, fait de
    son propre feuillage (ses premières lignes, en miroir), cerné de son vert sombre. L'image grandit de [cap] lignes
    vers le haut ; le dessin du pack reste intact dessous."""
    a = im.getchannel("A")
    xs = [x for x in range(im.width) if a.getpixel((x, 0))]
    x0, x1 = min(xs), max(xs)
    cx, half = (x0 + x1) / 2, (x1 - x0) / 2 + 1
    out = Image.new("RGBA", (im.width, im.height + cap))
    out.paste(im, (0, cap))
    src = im.crop((0, 0, im.width, cap)).transpose(Image.FLIP_TOP_BOTTOM).load()
    rnd = random.Random(seed)
    blobs = []  # les bosses : des disques le long d'un demi-cercle aplati
    for i in range(9):
        ang = math.pi * (1 - i / 8)
        blobs.append((cx + math.cos(ang) * half * .78, cap - math.sin(ang) * cap * .62, rnd.uniform(.26, .34) * half))

    def inside(x, y):
        if not (0 <= x < im.width) or y < 0:
            return False
        if y >= cap:
            return True
        return ((x - cx) / half) ** 2 + ((y - cap) / (cap * .7)) ** 2 <= 1 or any(
            (x - bx) ** 2 + ((y - by) * 1.15) ** 2 <= r * r for bx, by, r in blobs)

    px = out.load()
    leaf, dark = (41, 155, 104, 255), (52, 126, 93, 255)
    for y in range(cap):
        for x in range(int(x0 - half), int(x1 + half) + 1):
            if not inside(x, y):
                continue
            c = src[int(x0 + (x - x0) % (x1 - x0 + 1)), y]
            edge = not all(inside(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, -1), (0, 1)))
            px[x, y] = dark if edge else (c if c[3] else leaf)
    return out


def _cut(im, box=None):
    """La partie [box] de la couche [im] (toute l'image sinon), recadrée sur son dessin : (image, gauche, bas) dans l'image."""
    if box:
        part = Image.new("RGBA", im.size)
        part.paste(im.crop(box), box[:2])
        im = part
    b = im.getbbox()
    return graded(im.crop(b), MAX_GRAIN), b[0], b[3]


def grand_chene_trees(D, s):
    """Les arbres du grand chêne (sa demande du 29/11) : le chêne (complété de sa cime, voir crown), le petit arbre qui
    se cachait derrière lui, deux arbres du même pack (« Grands nuages », nature_5, découpés au-dessus de leur prairie)
    et les buissons du pied du chêne, chacun à part. Le jeu tire au sort un groupe à la fois (jamais deux à l'écran) :
    un arbre seul, deux côte à côte ou l'un devant l'autre ; la composition du pack revient parfois."""
    N1, N5 = os.path.join(BG, "nature_1"), os.path.join(BG, "nature_5")
    ld = lambda d, n: Image.open(os.path.join(d, "%s.png" % n)).convert("RGBA")  # noqa: E731
    oak_im = crown(ld(N1, 7))
    cap = oak_im.height - 324
    oak, ox, ob = _cut(oak_im)
    ob -= cap
    small, sx, sb = _cut(ld(N1, 6))
    bush = ld(N1, 5)
    bush_l, blx, blb = _cut(bush, (0, 0, 267, 324))
    bush_r, brx, brb = _cut(bush, (267, 0, 576, 324))
    n5 = ld(N5, 4)
    tall, tx, tb = _cut(n5, (55, 0, 140, 273))
    slim, lx, lb = _cut(n5, (140, 0, 200, 273))
    # Le bas d'un dessin (ligne de la couche du pack) -> ses pieds sur la bande : la couche, bas au bas de la bande,
    # descendue de LOW pixels (le pied des arbres passe sous le chemin).
    LOW = 3
    speed = .14
    items = {}

    def put(name, im, bottom):
        s.put([im], [], 76 + LOW - round((324 - bottom) / MAX_GRAIN), fine=True, speed=speed, period=876, kind="set")
        items[name] = (s.items[-1], im.width / MAX_GRAIN)

    # Dans l'ordre où ils se dessinent dans un groupe : les buissons d'abord, puis les arbres de derrière.
    put("bush_l", bush_l, blb)
    put("bush_r", bush_r, brb)
    put("small", small, sb)
    put("slim", slim, lb)
    put("tall", tall, tb)
    put("oak", oak, ob)
    put("small_front", small, sb)  # le petit arbre devant le chêne

    def group(*members):
        """[(nom, x du bord gauche en pixels du pack)] -> (largeur, [(élément, écart)]) en pixels du jeu."""
        left = min(x for _, x in members)
        right = max(x + items[n][1] * MAX_GRAIN for n, x in members)
        order = sorted(members, key=lambda m: list(items).index(m[0]))
        return (int((right - left) / MAX_GRAIN + .999),
                [(items[n][0], int(round((x - left) / MAX_GRAIN))) for n, x in order])

    G = []
    G.append(group(("bush_l", blx), ("bush_r", brx), ("small", sx), ("oak", ox)))  # la composition du pack
    G.append(group(("bush_r", brx), ("oak", ox)))  # le chêne seul
    G.append(group(("bush_l", blx), ("small", sx)))  # le petit arbre seul
    G.append(group(("bush_l", 0), ("small", 0), ("oak", small.width + 40)))  # côte à côte
    G.append(group(("oak", 0), ("bush_r", oak.width - 60), ("small", oak.width + 30)))
    G.append(group(("bush_r", brx), ("oak", ox), ("small_front", ox + oak.width - small.width + 20)))  # le petit devant
    G.append(group(("tall", tx), ("slim", lx)))  # la paire de nature_5
    G.append(group(("tall", 0)))
    G.append(group(("tall", 0), ("bush_r", tall.width - 30), ("oak", tall.width + 10)))
    G.append(group(("slim", 0), ("bush_l", slim.width - 20), ("small", slim.width + 50)))
    s.sets.append((speed, 1, G))


GROVES = {"grand_chene": grand_chene_trees}


def sandy(k):
    """Un reteint de chemin (pour PATH_TINTS) : chaque couleur tire de la part [k] vers un sable ocre de même clarté."""
    def fn(c):
        v = .299 * c[0] + .587 * c[1] + .114 * c[2]
        sand = (min(255, v * 1.12), min(255, v * 1.0), min(255, v * .80))
        return tuple(int(round(c[i] + (sand[i] - c[i]) * k)) for i in range(3))
    return fn


# Le chemin recoloré pour certains fonds : même motif, chaque couleur de la tuile remplacée (ancienne -> nouvelle).
# Le grand chêne (sa demande du 29/11) : un chemin plus clair, aux verts de son herbe, la terre au brun de son tronc.
PATH_TINTS = {
    "grand_chene": {(166, 181, 83): (176, 205, 55), (118, 148, 61): (153, 196, 81), (123, 127, 59): (110, 190, 93),
                    (95, 101, 52): (82, 158, 74), (62, 66, 34): (60, 124, 66), (49, 43, 38): (90, 78, 68),
                    (34, 31, 25): (66, 57, 52)},
    # Les Montagnes grises (sa demande du 29/11) : la neige du chemin tirée, légèrement, vers le sable de leur fond.
    "montagnes_grises": sandy(.35),
}


def tinted(D, ground, table):
    """La tuile du chemin [ground] (comme D.GRASS) aux couleurs de [table] (PATH_TINTS : une table ancienne -> nouvelle,
    ou une fonction de la couleur), pour Skin.ground."""
    rel, box = ground
    im = D.gimg(rel).crop(box) if isinstance(rel, str) else rel.copy()
    px = im.load()
    for y in range(im.height):
        for x in range(im.width):
            p = px[x, y]
            if p[3] and callable(table):
                px[x, y] = table(p[:3]) + (p[3],)
            elif p[3] and p[:3] in table:
                px[x, y] = table[p[:3]] + (p[3],)
    return im, None


def serie(D, liste=None):
    """Les décors de la série [liste] (SERIE) : leurs couches telles quelles, en parallaxe ; le sol du pack."""
    grounds = {"GRASS": D.GRASS, "SNOW": D.SNOW, "SAND": D.SAND, "HELL_DARK": D.HELL_DARK, "CASTLE": D.CASTLE,
               "FOREST_GROUND": D.FOREST_GROUND, "CITY": CITY}
    out = []
    for key, rels, home, ground, _en, _fr in (SERIE if liste is None else liste):
        s = D.Skin(key, home)
        ims = prepared(key, rels)
        n = len(ims)
        s.sky = ims[0].getpixel((0, 0))[:3]
        skip = RETOUCHES.get(key, {}).get("skip", ())
        for k, im in enumerate(ims):
            if k in skip:
                continue
            if k == n - 1 and key in GROVES:
                GROVES[key](D, s)
            s.bg(im, im.height, 76 + im.info.get("low", 0), fine=True, speed=0.0 if k == 0 else .02 + .18 * (k - 1) / max(1, n - 2))
        s.ground(tinted(D, grounds[ground], PATH_TINTS[key]) if key in PATH_TINTS else grounds[ground])
        out.append(s)
    return out


# ---- les scènes composées : un fond de la série + les objets du giga pack, chacun incrusté dans UNE couche ----------
# (sa liste du 23/11/2026 : packs par thème). Chaque ligne de SCENES : clé, fonction, monde, nom anglais, nom français.
HS = "045 Cozy Halloween Street - Pixel Art Asset Pack/"
HM = "044 Cozy Halloween Market - Pixel Art Asset Pack/"
HP = "059 Cozy Pumpkins - Animated Pixel Art Pack/"
HN = "110 Haunted Manor Builder Kit/"
# La ligne de la couche (FOND_H lignes) où un objet a les pieds : bien sous le haut du chemin (ligne 146), qui cache
# le pied, les racines et l'ombre (sa remarque du 23/11 : des arbres flottaient, racines visibles).
SOL = 160


def rue_halloween(D):
    """Une rue d'Halloween sous la lune rousse : les maisons décorées (045) en fond, fondues dans le soir ; plus près, le
    manoir hanté (110, rare) entre les arbres d'Halloween et les réverbères ; au bord du chemin, citrouilles animées
    (059), bougies, tombes, lanternes et étals (044)."""
    s = D.Skin("rue_halloween", 1)
    ims = prepared("lune_rousse", [DUSK + "version A/Layers/" + n + ".png" for n in ("sky", "far-clouds", "far-mountains")])
    s.sky = ims[0].getpixel((0, 0))[:3]
    s.bg(ims[0], ims[0].height, 76, fine=True, speed=0.0)
    s.bg(ims[1], ims[1].height, 76, fine=True, speed=.01)
    s.bg(ims[2], ims[2].height, 76, fine=True, speed=.03)
    air = (92, 52, 70)
    # Les maisons : une rangée serrée, un arbre d'Halloween de temps en temps (en pixels du jeu, chacun à sa finesse).
    house = [giga(HS + "Halloween_House_%d.png" % k, .6)[0] for k in range(1, 8)]
    tree = [giga(HS + "Halloween_tree_%d.png" % k, .55)[0] for k in range(1, 5)]
    width = lambda im: im.width / im.info["grain"]  # noqa: E731
    row, x = [], 20
    for k, h in enumerate(house):
        row.append(([h], x + width(h) / 2))
        x += width(h) + 3
        if k % 2:
            t = tree[k // 2 % 4]
            row.append(([t], x + width(t) / 2 - 4))
            x += width(t) - 5
    put_free(s, row, int(x + 20), .1, air, .3)
    # Plus près : le manoir (une fois sur toute la largeur), les grands arbres et les réverbères du manoir.
    manor = giga(HN + "Haunted_Manor.png", .5)[0]
    big = [giga(HS + "Halloween_tree_%d.png" % k, .85)[0] for k in (1, 3, 2, 4)]
    lamp = giga(HN + "lamp.png", .9)[0]
    near_row = [(big[0], 60), (lamp, 170), (manor, 330), (lamp, 490), (big[1], 600), (big[2], 900), (lamp, 1040), (big[3], 1250),
                (big[1], 1500), (lamp, 1700), (big[0], 1900), (big[2], 2200), (lamp, 2380), (big[3], 2600), (big[1], 2950),
                (lamp, 3150), (big[2], 3350), (big[0], 3650)]
    put_free(s, [([im], x / 2) for im, x in near_row], 1900, .28, air, .12)
    # Au bord du chemin, au pas des combattants.
    P = 1400
    pump = [giga(HP + "Pumpkin_%d_strip8.png" % k, strip=True) for k in (1, 4, 7, 10)]
    lampe = giga(HS + "halloween_lamp.png")
    near(s, lampe, [120, 820], P)
    s.glows[id(lampe[0])] = (lampe[0].width // 2, 10, 34, LANTERN)
    for k, (p, x) in enumerate(zip(pump, (40, 330, 640, 1100))):
        near(s, p, [x], P, fps=8)
        s.glows[id(p[0])] = (p[0].width // 2, p[0].height // 2, 16, CANDLE)
    cand = giga(HS + "floor_candles.png")
    near(s, cand, [220, 1000], P)
    s.glows[id(cand[0])] = (cand[0].width // 2, 4, 20, CANDLE)
    lant = giga(HS + "Tiny_Orange_Lantern.png")
    near(s, lant, [560], P)
    s.glows[id(lant[0])] = (lant[0].width // 2, lant[0].height // 2, 22, CANDLE)
    for name, x in (("Grave_Stone_1", 270), ("Grave_Stone_3", 720), ("Tiny_Cauldron", 460), ("skull", 940),
                    ("leaf_piles", 1180)):
        near(s, giga(HS + name + ".png"), [x], P)
    for name, x in (("hay", 1240), ("pumpkin_Table_2", 1310)):
        near(s, giga(HM + name + ".png"), [x], P)
    s.ground((Image.open(os.path.join(GIGA, HS + "floors/Cobblestone_floor.png")).convert("RGBA").crop((0, 0, 32, 16)), None))
    return s


SCENES = [
    ("rue_halloween", rue_halloween, 1, "Halloween street", "Rue d\'Halloween"),
]


def scenes(D):
    import decors_scenes
    return [f(D) for _k, f, *_ in SCENES] + [f(D) for _k, f, *_ in decors_scenes.SCENES] + serie(D, SERIE_FIN)


def pieces(rel, scale=1.0, min_px=40):
    """Les objets séparés d'une planche du giga pack (« Sheet ») : ses morceaux d'un seul tenant (pixels opaques
    voisins), de gauche à droite puis de haut en bas, recadrés ; les miettes de moins de [min_px] pixels sont oubliées."""
    im = Image.open(os.path.join(GIGA, rel)).convert("RGBA")
    a = im.getchannel("A").point(lambda v: 255 if v >= 110 else 0)
    W, H = im.size
    px = a.load()
    seen = bytearray(W * H)
    boxes = []
    for y0 in range(H):
        for x0 in range(W):
            if px[x0, y0] and not seen[y0 * W + x0]:
                stack, n = [(x0, y0)], 0
                seen[y0 * W + x0] = 1
                bx = [x0, y0, x0, y0]
                while stack:
                    x, y = stack.pop()
                    n += 1
                    bx = [min(bx[0], x), min(bx[1], y), max(bx[2], x), max(bx[3], y)]
                    for dx in (-2, -1, 0, 1, 2):
                        for dy in (-2, -1, 0, 1, 2):
                            u, v = x + dx, y + dy
                            if 0 <= u < W and 0 <= v < H and px[u, v] and not seen[v * W + u]:
                                seen[v * W + u] = 1
                                stack.append((u, v))
                if n >= min_px:
                    boxes.append(bx)
    boxes.sort(key=lambda b: (b[1] // 48, b[0]))
    return [sized(im.crop((b[0], b[1], b[2] + 1, b[3] + 1)), scale) for b in boxes]


def glow(s, frames, light):
    """La lumière [light] = (x ou None, y, portée, couleur) d'un objet : x et y comptés sur son ancien dessin réduit,
    ramenés à son dessin tel quel (`was`)."""
    gx, gy, rad, col = light
    r = frames[0].info.get("was", 1.0)
    s.glows[id(frames[0])] = (frames[0].width // 2 if gx is None else round(gx * r), round(gy * r), rad, col)


def compose(D, key, home, back, rows, props, ground, air=None, period=1400, extra=None):
    """Une scène : les couches de fond [back] ([(image, vitesse)], le ciel d'abord), puis les rangées d'objets [rows]
    ([(objets, vitesse, fondu vers [air], écart en lignes fines, enfoncement)] du loin vers le près, pieds sous le
    chemin : row_props), puis au bord du chemin [props] ([(images, x, lumière ou None)], au pas des combattants) et
    le sol [ground]."""
    s = D.Skin(key, home)
    s.sky = back[0][0].getpixel((0, 0))[:3]
    for im, sp in back:
        s.bg(im, im.height, 76, fine=True, speed=sp)
    for objs, sp, k, gap, *sink in rows:
        row_props(s, objs, sp, air, k, gap, sink[0] if sink else 0)
    for frames, x, light in props:
        near(s, frames, [x], period)
        if light:
            glow(s, frames, light)
    # [extra] : ce que la scène pose encore elle-même avant le sol (le train de la gare).
    if extra:
        extra(s)
    s.ground(ground)
    return s
