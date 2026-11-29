"""Les éléments du pack craftpix « nature » (convertir_craftpix.py) dans les décors de l'Aventure, par thème et par plan.
Appelé par convertir_gandalf_decors.py sur chaque décor, avant space_out.

Les plans d'un décor, du plus loin au plus près :
- `ciel` : une bande de nuages du pack qui dérive lentement, juste après la première bande (le ciel) ; quatre variantes
  de tuile tirées au hasard et retournées en miroir, pour que le ciel ne se répète pas ;
- `eclairs` : de loin en loin, un éclair qui frappe derrière les montagnes (décors d'orage et des enfers) ;
- `loin` : de petits éléments sur la couche fine, entre les bandes du fond (plan à DEEP_SPEED) ; aucun décor ne s'en
  sert : la bande de devant cache leur pied et leur cime semble flotter (essayé sur les dunes et l'hiver) ;
- `lointain` : la couche fine au plan des éléments lointains (FAR_SPEED de l'outil) : arbres, rochers, cristaux ;
- `proche` : à la taille du jeu, au pas du chemin (buissons, souches, petits rochers) ;
- `chemin` : comme `proche` (posés au chemin, à son pas), mais sur la couche fine : un grand dessin tel quel, deux fois
  plus fin, pas deux fois trop gros. Les pierres écrites au `lointain` y passent d'elles-mêmes (ON_PATH) ;
- `devant` : au bas de l'image, devant le chemin, à moitié sous le bord (un seul à la fois) ;
- `rare` : comme `chemin` (couche fine, au pas du chemin), mais sur un plan à part, un seul à la fois, tiré au sort
  parmi `blanks` passages vides : on ne les voit que de loin en loin (les grands dessins qu'on ne veut pas voir en boucle).
`keep` : combien de groupes du premier plan à la fois, au plus (2 sinon : NEAR de l'outil) ; 1 les espace d'une largeur
de bande.
Chaque groupe s'écrit « nom nom … » (noms de la bibliothèque sans `cp_`) : posés de gauche à droite, chacun mordant un peu
sur le précédent (un buisson au pied d'un arbre). Suffixes : `@or`, `@rouge`, `@roux` = feuillage d'automne ; `@roche` =
reteint aux gris chauds, ocres et blancs sable des Montagnes grises (RAMPS).
Le jeu retourne chaque groupe en miroir au hasard (RpgBackdrop) : rien à prévoir ici.
"""
import colorsys
import zlib
import os
import random
import sys

from PIL import Image, ImageOps

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import convertir_craftpix as CP  # noqa: E402

DEEP_SPEED = .2
# Les lumières des cristaux (décors à `glow`) : id(image) -> (x, y, portée, couleur) ; lu par convertir_gandalf_decors.
GLOWS = {}
CRYSTAL_LIGHT = {"bleu": 0x6EE6FF, "violet": 0xB48CFF, "vert": 0xA6FF7A, "citron": 0xE6FF8C, "rose": 0xFF8CD2}
FRONT_KEEP = 1
# Les pierres posées au sol (cristaux, rochers, ardoises, stalagmites, glace) : écrites au `lointain`, elles passent au
# `chemin` (_on_path). Les canyons et les rochers du désert, presque aussi hauts que la bande, restent au loin : ce sont
# des reliefs du paysage.
ON_PATH = {"crystal", "rock", "slate", "stalagmite", "snowrock", "ice", "cave"}
X0 = 20000  # les groupes du pack sont posés loin de ceux des planches : ils ne s'y collent jamais
STEP = 600

# Le pack en entier, plan par plan, décor par décor. far_feet : la ligne du lointain quand elle n'est pas au chemin
# (l'eau des thermes). fade : (couleur, part) la brume qui recouvre le lointain. dim : l'assombrissement du lointain.
PLANS = {
    "prairie_ete": dict(
        ciel="blanc",
        lointain=["tree_3 bush10_2", "birch_2", "tree_5 bush7_2", "birch_6 rock_2", "tree_4", "bush1_1 bush10_1"],
        proche=["bush10_4", "bush7_4 rock_5", "birch_12", "bush1_4", "birch_10 bush1_4"],
        devant=["bush1_4", "bush10_4", "rock_5"]),
    "jour": dict(
        lointain=["tree_2", "birch_4 bush9_2", "tree_6 bush1_2", "bush7_1 bush7_3"],
        proche=["bush9_4", "bush7_4", "tree_9", "birch_11"],
        devant=["bush9_4", "bush7_4"]),
    "fete": dict(
        ciel="blanc",
        lointain=["tree_3", "birch_5 bush1_2", "tree_7 bush10_2", "bush7_1"],
        proche=["bush10_4", "bush1_4 bush7_4"]),
    "prairie_b": dict(
        ciel="blanc",
        lointain=["tree_3@or", "birch_3@roux bush2_2", "tree_5@rouge", "fir_3 bush4_2", "tree_6@or bush2_1", "tree_2@roux"],
        proche=["bush2_4", "bush4_4 rock_5", "tree_8", "bush2_3"],
        devant=["bush2_4", "bush4_4"]),
    "ferme": dict(
        ciel="blanc",
        lointain=["tree_4", "birch_2 bush10_2", "tree_2 bush1_2", "rock_1 bush1_3", "birch_8"],
        proche=["bush10_4", "rock_4", "birch_9", "birch_7", "bush10_3"],
        devant=["bush3_4"]),
    "thermes": dict(
        ciel="blanc", far_feet=48,
        lointain=["birch_1", "birch_3 bush5_2", "bush7_2 rock_3", "birch_5 bush5_3", "bush5_1"]),
    # Les pics, cristaux, l'arbre et le buisson morts de la cour des succubes (les n° 12, 13, 14, 22, 23, 24, 26, 27 de
    # sa planche), reteints à la roche du fond, au premier plan juste derrière les héros (29/11/2026, sa demande) ; les
    # trois grands sur la couche fine. Sa remarque ensuite : « tu en mets trop, je veux pas voir les gros en boucle,
    # plus espacé, plus les petits et rarement les gros » : les petits un à la fois, les grands rares.
    "montagnes_grises": dict(
        keep=1, blanks=8,
        rare=["stalagmite_2@roche", "crystal_noir_3@roche", "bush4_2@roche"],
        proche=["stalagmite_4@roche", "crystal_noir_4@roche", "bush4_4@roche", "crystal_noir_5@roche stalagmite_5@roche"]),
    "hiver": dict(
        ciel="gris",
        lointain=["snowfir_4 snowfir_5", "bare_8 snowrock_2", "snowfir_1", "ice_1", "bare_9", "snowfir_3", "bare_10",
                  "snowfir_6 snowrock_3", "ice_3", "snowfir_11"],
        proche=["snowfir_7 snowfir_9", "snowrock_4", "ice_4 snowrock_5", "bare_6", "bare_3", "snowfir_12"],
        devant=["snowrock_5", "ice_5", "bare_1"]),
    "noel": dict(
        lointain=["snowfir_2", "bare_7 snowrock_1", "snowfir_5", "ice_2", "snowfir_10"],
        proche=["snowfir_8", "bare_2", "bare_4", "snowrock_4", "bare_5"],
        devant=["snowrock_5", "bare_1"]),
    "cour_succubes": dict(
        ciel="noir", eclairs=[1, 3],
        lointain=["stalagmite_1", "crystal_noir_1", "crystal_rose_1 bush4_2", "stalagmite_2 crystal_noir_3"],
        proche=["stalagmite_4", "crystal_noir_4", "bush4_4"],
        devant=["crystal_noir_5", "stalagmite_5"]),
    "foret_sombre": dict(
        fade=.45,
        lointain=["fir_2", "fir_4 bush8_2", "tree_2", "crystal_bleu_1 slate_3", "fir_1", "tree_1", "bush8_1"],
        proche=["bush8_4", "crystal_bleu_4", "fir_9", "slate_4", "bush8_3"],
        devant=["bush8_4", "crystal_bleu_5"]),
    "foret_brume": dict(
        fade=.4,
        lointain=["fir_3", "birch_1", "fir_2 bush5_2", "birch_3", "rock_1 bush3_2", "fir_8", "bush3_1"],
        proche=["bush3_4", "bush5_4", "fir_7", "rock_4", "fir_11", "bush3_3"],
        devant=["bush3_4"]),
    "sous_bois": dict(
        dim=.55,
        lointain=["tree_4@rouge", "jungle_6", "birch_4@rouge bush2_2", "jungle_7", "fir_4", "tree_5@roux"],
        proche=["bush2_4", "bush4_4", "jungle_9", "jungle_13", "fir_10"],
        devant=["bush2_4", "bush4_4"]),
    # La forêt mystérieuse des critters (23/11) : cristaux bleus et violets qui luisent, sapins et arbres de la jungle
    # dans la brume bleue, buissons sombres.
    "foret_critters": dict(
        fade=.35, glow=True,
        lointain=["jungle_6", "crystal_violet_1 slate_3", "fir_2 bush8_2", "crystal_bleu_1", "jungle_7 bush3_2",
                  "fir_4", "crystal_violet_2 bush8_1", "jungle_5", "crystal_bleu_2 crystal_bleu_3"],
        proche=["bush8_4", "crystal_bleu_4", "jungle_9", "crystal_violet_4 bush3_4", "jungle_12", "bush8_3", "crystal_violet_5"],
        devant=["bush8_4", "crystal_bleu_5", "bush3_4"]),
    "foret_hantee": dict(
        ciel="noir", eclairs=[2, 5], fade=.3,
        lointain=["jungle_5", "jungle_6 bush4_2", "jungle_7", "slate_2 bush8_2", "crystal_vert_1", "crystal_vert_2 bush4_1"],
        proche=["jungle_9", "jungle_11", "jungle_12", "jungle_14", "bush4_4", "crystal_vert_4"],
        devant=["bush8_4", "crystal_vert_5"]),
    "fonds_marins": dict(
        fade=.3,
        lointain=["crystal_bleu_1 slate_3", "crystal_violet_1", "crystal_citron_1", "cave_2 crystal_vert_3", "bush6_1",
                  "slate_1", "crystal_citron_2 bush6_2", "crystal_bleu_2 crystal_bleu_3", "crystal_citron_3 crystal_violet_3"],
        proche=["crystal_bleu_4", "crystal_citron_4", "crystal_violet_4", "bush6_4", "slate_5", "cave_4"],
        devant=["crystal_citron_5", "bush6_4", "crystal_bleu_5"]),
    "ville_brume": dict(
        ciel="gris", fade=.35,
        lointain=["tree_2", "tree_5 bush1_2", "tree_3", "bush1_1"]),
    "dunes": dict(
        ciel="blanc",
        lointain=["canyon_1", "desert_1", "jungle_3", "canyon_2 desert_2", "jungle_2", "jungle_10", "canyon_3 desert_3",
                  "jungle_8"],
        proche=["desert_4", "canyon_4", "desert_5 bush4_4", "canyon_5"],
        devant=["desert_5", "desert_4"]),
    "campement": dict(
        ciel="blanc",
        lointain=["canyon_2", "jungle_3", "desert_1 bush4_2", "canyon_1", "crystal_orange_2"],
        proche=["desert_3", "canyon_4", "bush4_4"],
        devant=["desert_5"]),
    "col_rocheux": dict(
        lointain=["canyon_1 canyon_3", "cave_1", "canyon_2", "rock_2", "desert_2", "cave_3"],
        proche=["canyon_4", "cave_4", "canyon_5 desert_4", "rock_4"],
        devant=["canyon_5", "cave_5"]),
    "epaves": dict(
        ciel="gris", eclairs=[4],
        lointain=["slate_1", "cave_2", "slate_2"],
        proche=["slate_4", "cave_5"]),
    "camp_militaire": dict(
        ciel="blanc",
        lointain=["fir_3", "fir_1 fir_5", "tree_4", "cave_2 bush1_2", "fir_8"],
        proche=["fir_9", "fir_11", "fir_6", "rock_4", "bush3_4", "tree_10"],
        devant=["bush3_4"]),
    "montagne_couchant": dict(
        lointain=["fir_4", "fir_2 slate_3", "cave_1", "fir_3"],
        proche=["fir_7", "slate_4", "cave_4", "tree_11"],
        devant=["bush3_4"]),
    "montagnes_violettes": dict(
        lointain=["fir_2", "crystal_violet_2", "fir_4 bush9_2", "slate_2", "crystal_rose_2", "bush9_1"],
        proche=["bush9_4", "crystal_violet_4", "crystal_rose_4", "slate_5", "fir_6", "bush9_3"],
        devant=["bush9_4"]),
    "chaudron": dict(
        ciel="noir", eclairs=[3],
        lointain=["stalagmite_1", "crystal_orange_1", "stalagmite_2 crystal_orange_3", "cave_2", "bush4_1", "stalagmite_1 bush4_3"],
        proche=["stalagmite_3", "crystal_orange_4", "stalagmite_4", "bush4_4"],
        devant=["crystal_orange_5", "stalagmite_5"]),
    "trone_lilith": dict(
        ciel="noir", eclairs=[1, 4],
        lointain=["crystal_violet_1", "crystal_noir_2", "stalagmite_2 crystal_rose_3", "crystal_rose_1"],
        proche=["crystal_violet_4", "crystal_noir_4", "crystal_rose_4", "stalagmite_4"],
        devant=["crystal_violet_5", "crystal_rose_5"]),
    "plage": dict(
        lointain=["jungle_1", "jungle_4 bush6_3", "jungle_3 bush6_2", "bush3_1", "desert_2"],
        proche=["bush6_4", "bush3_4", "desert_4", "jungle_12"],
        devant=["desert_5"]),
}

# Les nuages : (forme, taille) du pack, du plus grand au plus petit ; les traînées (2, 6, 7, 8) font le ciel haut, les
# moutons (3, 4, 5) le ciel bas. Les volutes (forme 1) restent dans la bibliothèque : dans le ciel, on dirait de la fumée.
STREAKS = [(2, 3), (2, 4), (2, 5), (6, 3), (6, 4), (6, 5), (7, 3), (7, 4), (8, 3), (8, 4), (8, 5)]
PUFFS = [(3, 3), (3, 4), (3, 5), (4, 3), (4, 4), (4, 5), (5, 3), (5, 4), (5, 5), (2, 2), (8, 2), (6, 2), (7, 2)]
CLOUD_W = 640  # largeur d'une tuile de nuages, en pixels fins (320 pixels de la bande)
CLOUD_H = 128  # pixels fins : du haut de la bande d'un téléphone (EXTRA au-dessus) à 40 pixels de la bande
CLOUD_EDGE = 6


# ---- retouches ------------------------------------------------------------------------------------------------------
def _hsv_map(im, fn):
    out = im.copy()
    px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = px[x, y]
            if not a:
                continue
            h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            h, s, v = fn(h, s, v)
            rr, gg, bb = colorsys.hsv_to_rgb(h % 1, max(0, min(1, s)), max(0, min(1, v)))
            px[x, y] = (int(rr * 255), int(gg * 255), int(bb * 255), a)
    return out


AUTUMN = {"or": (.095, 1.35, 1.12, .15), "roux": (.055, 1.35, 1.08, .15), "rouge": (.01, 1.25, 1.0, .12)}


def autumn(im, kind):
    """Le feuillage vert (et bleu-vert) passe aux couleurs de l'automne ; le tronc, les ombres brunes restent."""
    hue, ks, kv, spread = AUTUMN[kind]

    def fn(h, s, v):
        if .14 < h < .55 and s > .18:
            # L'écart de teinte de chaque vert est gardé (en plus petit) : la lumière et l'ombre du feuillage restent.
            return hue + (h - .3) * spread, min(1, s * ks + .1), v * kv
        return h, s, v
    return _hsv_map(im, fn)


def fade(im, color, k):
    """La brume : chaque pixel tire vers [color] de la part [k]."""
    out = im.copy()
    px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = px[x, y]
            if a:
                px[x, y] = (int(r + (color[0] - r) * k), int(g + (color[1] - g) * k), int(b + (color[2] - b) * k), a)
    return out


# Les rampes de couleurs (de l'ombre au plus clair) d'un reteint entier : chaque couleur du dessin prend la couleur de
# son rang de clarté. `roche` : les montagnes du fond des Montagnes grises, avec un contour sombre (29/11/2026, sa
# demande : les pics, cristaux et buisson de la cour des succubes « reteintés blanc gris ocre, comme le fond »).
RAMPS = {
    "roche": [(52, 46, 46), (90, 83, 82), (119, 112, 111), (146, 138, 131), (187, 176, 155), (224, 206, 177), (240, 228, 206)],
}


def ramp(im, colors):
    """[im] reteint par la rampe [colors] : ses couleurs rangées de la plus sombre à la plus claire, chacune prend la
    couleur de la rampe à son rang (le dessin garde ses contrastes, en aplats)."""
    out = im.copy()
    px = out.load()
    lum = lambda p: .299 * p[0] + .587 * p[1] + .114 * p[2]  # noqa: E731
    levels = sorted({round(lum(px[x, y])) for y in range(out.height) for x in range(out.width) if px[x, y][3]})
    rank = {v: i for i, v in enumerate(levels)}
    top = max(1, len(levels) - 1)
    for y in range(out.height):
        for x in range(out.width):
            p = px[x, y]
            if p[3]:
                c = colors[round(rank[round(lum(p))] / top * (len(colors) - 1))]
                px[x, y] = c + (p[3],)
    return out


def item(word):
    name, _, mod = word.partition("@")
    im = CP.img("cp_" + name)
    if mod in RAMPS:
        return ramp(im, RAMPS[mod])
    return autumn(im, mod) if mod else im


# Les arbres couchés : un seul de leurs bouts touche le bas de l'image (le feuillage, une pointe de branche), l'autre
# (les racines) reste en l'air et l'arbre semblait flotter (23/11, « un couché qui flotte, tronc blanc »).
FALLEN = {"birch_8", "fir_8", "tree_1", "jungle_10", "snowfir_10", "bare_10"}


def sink(word, im):
    """De combien de pixels de l'image enfoncer un arbre couché pour que ses deux bouts touchent le sol : le plus bas
    de son tiers gauche et celui de son tiers droit. Ce qui passe sous le sol se cache derrière le chemin."""
    if word.partition("@")[0] not in FALLEN:
        return 0
    px = im.load()
    low = [max((y for y in range(im.height) if px[x, y][3]), default=-1) for x in range(im.width)]
    k = max(1, int(im.width * .35))
    return im.height - 1 - min(max(low[:k]), max(low[-k:]))


# ---- les plans ------------------------------------------------------------------------------------------------------
def _row(words, fine):
    """Les images d'un groupe, leur bord gauche (pixels de la bande), chacune mordant sur la précédente, et de combien
    (pixels de la bande) chacune s'enfonce dans le sol (voir sink)."""
    out = []
    right = 0.0
    k = 2 if fine else 1
    for wd in words.split():
        im = item(wd)
        w = im.width / k
        left = right - min(w, out[-1][2] if out else 0) * .3 if out else 0.0
        out.append((im, left, w, -(-sink(wd, im) // k)))
        right = left + w
    return out, right


def _sky_color(s):
    """La couleur de la brume : la moyenne de la bande la plus lointaine (sans ses pixels vides)."""
    im = next(it[1] for it in s.items if it[0] == "layer").convert("RGBA")
    small = im.resize((max(1, im.width // 8), max(1, im.height // 8)), Image.BOX)
    px = [p for p in small.getdata() if p[3] > 200]
    if not px:
        return s.sky or (128, 128, 128)
    return tuple(sum(p[c] for p in px) // len(px) for c in range(3))


def _layer_ranks(s):
    return [i for i, it in enumerate(s.items) if it[0] == "layer"]


def _after_fine(s):
    """Où poser un élément fin : après le dernier dessin plus fin que la bande (couche ou élément ; it[4] : sa finesse)."""
    last = -1
    for i, it in enumerate(s.items):
        if it[4] != 1:
            last = i
    return last + 1


def _before_path(s, D):
    """Où poser un élément du premier plan : juste avant le chemin (la dernière bande de la bande au pas des combattants)."""
    for i in range(len(s.items) - 1, -1, -1):
        it = s.items[i]
        if it[0] == "layer" and it[4] == 1 and it[5] >= 1 and it[3] >= D.FEET - 3:
            return i
    return len(s.items)


def _after_speed(s, speed):
    """Après la dernière bande fine plus lente que [speed] : un élément de ce plan passe devant elle, derrière les autres."""
    at = 0
    for i, it in enumerate(s.items):
        if it[0] == "layer" and it[4] != 1 and it[5] < speed:
            at = i + 1
    return at


def clouds(color, seed):
    """Quatre tuiles de nuages : chacune 2 à 4 nuages du pack, entiers dans la tuile (les tuiles se raccordent toujours)."""
    rng = random.Random(seed)
    tiles = []
    for v in range(4):
        tile = Image.new("RGBA", (CLOUD_W, CLOUD_H))
        placed = []
        for _ in range(rng.randint(2, 4)):
            for _try in range(30):
                shape, size = rng.choice(STREAKS if rng.random() < .5 else PUFFS)
                im = CP.img("cp_cloud_%s_%d_%d" % (color, shape, size))
                # Les queues de cheval (forme 7) ont leur crochet à droite et leur traîne à gauche ; la couche dérive
                # vers la gauche : retournées, le crochet va devant et la traîne suit (29/11/2026, sa remarque : « on
                # dirait qu'il recule »). Le retournement ne tire rien au sort : les tuiles restent les mêmes.
                if shape == 7:
                    im = ImageOps.mirror(im)
                if im.width > CLOUD_W - 2 * CLOUD_EDGE or im.height > CLOUD_H - 8:
                    continue
                x = rng.randint(CLOUD_EDGE, CLOUD_W - CLOUD_EDGE - im.width)
                # Dans la partie que montre la tablette (sous les EXTRA lignes du téléphone, 2 × 24 pixels fins) :
                # les traînées haut dans le ciel, les moutons un peu plus bas.
                low = 100 if (shape, size) in STREAKS else 118
                y = rng.randint(40, max(40, low - im.height))
                box = (x - 8, y - 4, x + im.width + 8, y + im.height + 4)
                if any(not (box[2] <= b[0] or b[2] <= box[0] or box[3] <= b[1] or b[3] <= box[1]) for b in placed):
                    continue
                placed.append(box)
                tile.alpha_composite(im, (x, y))
                break
        tiles.append(tile)
    return tiles


def bolt(n, before, total=20):
    """Un éclair qui frappe une fois par tour de [total] images : [before] images de ciel vide, l'éclair, encore du vide."""
    im = CP.img("cp_lightning_%d" % n)
    blank = Image.new("RGBA", im.size)
    return [im if k == before else blank for k in range(total)]


def _on_path(plan):
    """Les listes de groupes du décor, plan par plan, où les pierres du `lointain` (ON_PATH) passent au `chemin` : posées
    au niveau du chemin, elles doivent défiler à son pas (26/11). Dans un groupe mêlé (un arbre et son rocher), le rocher
    seul part ; l'arbre reste au lointain. Un lointain qui ne touche pas le chemin (`far_feet`) ne bouge pas."""
    lists = {k: list(plan.get(k, [])) for k in ("loin", "lointain", "proche", "chemin", "devant")}
    if plan.get("far_feet"):
        return lists
    far = []
    for words in lists["lointain"]:
        stones = [w for w in words.split() if w.partition("@")[0].split("_")[0] in ON_PATH]
        rest = [w for w in words.split() if w not in stones]
        if rest:
            far.append(" ".join(rest))
        if stones:
            lists["chemin"].append(" ".join(stones))
    lists["lointain"] = far
    return lists


def enrich(s, D):
    """Ajoute au décor [s] les éléments du pack prévus dans PLANS ; rend les noms utilisés."""
    plan = PLANS.get(s.key)
    if not plan:
        return set()
    used = set()
    tint = lambda im: im  # noqa: E731
    if plan.get("fade"):
        haze, k = _sky_color(s), plan["fade"]
        tint = lambda im: fade(im, haze, k)  # noqa: E731
    elif plan.get("dim"):
        tint = lambda im, k=plan["dim"]: D.shade(im, k)  # noqa: E731

    # Le ciel : juste après la première bande (le fond du ciel).
    sky_at = None
    if plan.get("ciel"):
        tiles = clouds(plan["ciel"], zlib.crc32(s.key.encode()))
        layer = ("layer", tiles[0], 2 * D.EXTRA, 0, 2, .03, 1.2, {"variants": tiles, "rest": len(tiles)})
        sky_at = _layer_ranks(s)[0] + 1
        s.items.insert(sky_at, layer)
        used |= {"cp_cloud_%s" % plan["ciel"]}
    # Les éclairs : derrière les montagnes, un à la fois, chacun à son moment.
    for k, n in enumerate(plan.get("eclairs", [])):
        frames = bolt(n, 3 + k * 9)
        at = (sky_at if sky_at is not None else _layer_ranks(s)[0]) + 1
        s.items.insert(at, ("prop", frames, [180 + k * 470], 50, 2, .03, 1100, 3.0, 0, 0, "free"))
        used.add("cp_lightning_%d" % n)

    lists = _on_path(plan)
    lists["rare"] = list(plan.get("rare", []))
    s.near_keep = plan.get("keep")
    s.rare_blanks = plan.get("blanks", 0)
    n = 0
    for kind, fine, speed in (("loin", True, DEEP_SPEED), ("lointain", True, D.FAR_SPEED), ("proche", False, 1.0),
                              ("chemin", True, 1.0), ("rare", True, 1.0), ("devant", False, 1.0)):
        for words in lists.get(kind, []):
            row, width = _row(words, fine)
            x0 = X0 + n * STEP
            n += 1
            for wd, (im, left, w, down) in zip(words.split(), row):
                far = plan.get("far_feet", D.FEET - 1)
                if kind == "loin":  # plus loin encore : plus sombre, un peu plus haut
                    frames, feet = [D.shade(tint(im), .8)], far - 3
                elif kind == "lointain":
                    frames, feet = [tint(im)], far
                elif kind in ("proche", "chemin", "rare"):
                    frames, feet = [im], D.FEET
                else:  # devant : son pied sous le bord de l'image
                    frames, feet = [im], D.BAND + min(im.height // 3, 6)
                feet += down
                kind_word = wd.partition("@")[0]
                if plan.get("glow") and kind_word.startswith("crystal_"):
                    color = CRYSTAL_LIGHT.get(kind_word.split("_")[1])
                    if color:
                        GLOWS[id(frames[0])] = (frames[0].width // 2, frames[0].height // 2, 34 if fine else 30, color)
                cx = x0 + left + w / 2
                prop = ("prop", frames, [cx], feet, 2 if fine else 1, speed, 2 * 438, 8.0, 0, 0,
                        {"loin": "deep", "lointain": "far", "proche": "near", "chemin": "near", "rare": "rare", "devant": "front"}[kind])
                if kind == "loin":
                    s.items.insert(_after_speed(s, DEEP_SPEED), prop)
                elif kind == "lointain":
                    s.items.insert(_after_fine(s), prop)
                elif kind in ("proche", "chemin", "rare"):
                    s.items.insert(_before_path(s, D), prop)
                else:
                    s.items.append(prop)
            used |= {"cp_" + wd.partition("@")[0] for wd in words.split()}
    return used


def vault(s, D, period):
    """Le caveau du mimic : l'or et ses cristaux, posés entre les coffres (il ne défile pas)."""
    used = set()
    for name, x, fine in (("crystal_or_1", 330, True), ("crystal_or_2", 236, True), ("crystal_or_3", 182, True),
                          ("crystal_or_4", 78, False), ("crystal_or_5", 160, False)):
        prop = ("prop", [item(name)], [x], D.FEET, 2 if fine else 1, 1.0, period, 0.0, 0, 0, None)
        s.items.insert(_after_fine(s) if fine else _before_path(s, D), prop)
        used.add("cp_" + name)
    return used
