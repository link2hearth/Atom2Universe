"""Les décors à débloquer de l'Aventure (« skins » de zone) : chaque décor a son fichier de dessins
(`assets/pixel/decors/skins/<clé>.txt`, lu seulement quand la bande le montre), et sa description pour le jeu
(`RpgSkinTables.kt` côté écran, `RpgSkins.kt` côté moteur), tous deux écrits par cet outil.

    python -I tools/pixel/convertir_gandalf_decors.py

Un décor se décrit de l'arrière vers l'avant, en pixels du jeu (bande de 76 de haut, pieds des figurants à 62) :
- `bg` : une bande qui se répète en largeur ; `put` : un dessin (une image ou une animation) posé tous les `period`
  pixels, aux abscisses `xs` (milieu du dessin) ; `ground` : le chemin, une tuile du pack qui se répète sous les pieds.
- Leur finesse (`grain`, RpgArt.Prop.grain) : un pixel du dessin = 1/grain pixel du jeu. Les dessins ne sont jamais
  agrandis ni réduits (sa règle du 25/11/2026) : leur taille vient de la finesse. `fine=True` sans `grain` : celle que
  porte l'image (`im.info["grain"]`, voir decors_fonds.giga), sinon 2. Seule exception : une source plus fine que
  l'écran de la tablette (plus de MAX_GRAIN pixels du dessin par pixel du jeu) y est ramenée (decors_fonds.fit).
Le jeu dessine tout dans l'ordre où le décor le décrit, chacun sur la couche de sa finesse (RpgDeck). Les dessins
viennent des packs GandalfHardcore et Legacy Collection ; le cabaret est dessiné ici, à la main.
Le caveau du mimic s'écrit ici aussi (`VAULT`), mais ne se gagne pas : il n'est pas dans la liste des décors.
L'antre (la boutique des coffres) y prend son dragon endormi (`LAIR`).

Les huit premiers décors sont décrits ici à la main. Les suivants sont les bandes qu'il a validées sur les planches de
choix (`decors_choix/outils`, scenes.py, scenes_v2.py et scenes_v3.py, hors dépôt) : `from_sheet` les rejoue sans
notre équipe ni l'ennemi ; voir SHEET_SKINS. Les bureaux et le studio photo (scenes_v3.py) viennent du pack « Modern
Platformer » ; ses objets passent aussi dans la plage et le cabaret (`modern`).
Pour tous, `space_out` range les éléments par groupes (une table et ses tabourets, une rangée de figurants), en deux
plans (le premier, au pas du chemin ; le lointain, plus lent). C'est le jeu qui fait passer les groupes, tirés au sort au
fil du défilement (RpgBackdrop), jamais plus de NEAR (FAR) à la fois sur la bande : ajouter ou retirer un élément ne
demande rien d'autre.
"""
import math
import os
import random
import sys
import warnings

from PIL import Image, ImageDraw

warnings.filterwarnings("ignore", category=DeprecationWarning)
HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, HERE)
import pxpack  # noqa: E402
import convertir_gandalf_ennemis as ge  # noqa: E402
import convertir_craftpix  # noqa: E402
import decors_craftpix as DC  # noqa: E402
import decors_fonds as DF  # noqa: E402

GH = r"C:\Users\link2\Downloads\Pixels\GandalfHardcore"
LEG = r"C:\Users\link2\Downloads\Pixels\basic asset pack\Legacy Collection\Legacy Collection\Assets"
BAND = 76
FEET = 62  # les pieds des figurants : deux pixels derrière ceux des combattants
BAND_W = 438  # la largeur de la bande sur la tablette (celle des planches)
EXTRA = 24  # lignes gardées au-dessus du haut de la bande (une bande plus haute, sur téléphone)
VAULT = "caveau"  # le caveau du mimic : composé sur VAULT_W pixels, que le jeu cale sur le bord droit de la bande
VAULT_W = 438
LAIR = "antre"  # le dragon endormi de l'antre, où s'ouvrent les coffres
# Le mur de pierre du caveau : une image du propriétaire (pixels de 8, motif de 64 pixels qui se répète), assombrie
# vers le noir violacé du caveau de l'antre (RpgVault).
STONE = r"C:\Users\link2\AndroidStudioProjects\Documents NON commit du projet\Atom2Universe\idle_rpg\decors_choix\murs\mur_pierre.png"
STONE_TINT = (.36, .32, .42)
UI = os.path.join(REPO, "app", "src", "main", "java", "com", "Atom2Universe", "app", "crypto", "rpg", "ui")
ENGINE = os.path.join(REPO, "app", "src", "main", "java", "com", "Atom2Universe", "app", "crypto", "rpg", "engine")


def gimg(rel):
    return Image.open(os.path.join(GH, rel)).convert("RGBA")


def limg(rel):
    return Image.open(os.path.join(LEG, rel)).convert("RGBA")


def trim(im):
    b = im.getbbox()
    return im.crop(b) if b else im


def shade(im, k):
    """Un figurant un cran plus sombre : il recule derrière le combat."""
    px = im.load()
    out = im.copy()
    po = out.load()
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = px[x, y]
            if a:
                po[x, y] = (int(r * k), int(g * k), int(b * k), a)
    return out


# ---- découpes ---------------------------------------------------------------------------------------------------------
def boxes(img, gap=1, minarea=30):
    """Les objets d'une planche de tuiles : taches opaques reliées, voisines fusionnées, dans l'ordre de lecture."""
    a = img.getchannel("A")
    W, H = img.size
    px = a.load()
    seen = bytearray(W * H)
    out = []
    for y in range(H):
        for x in range(W):
            if px[x, y] < 16 or seen[y * W + x]:
                continue
            st = [(x, y)]
            seen[y * W + x] = 1
            x0 = x1 = x
            y0 = y1 = y
            n = 0
            while st:
                cx, cy = st.pop()
                n += 1
                x0, x1, y0, y1 = min(x0, cx), max(x1, cx), min(y0, cy), max(y1, cy)
                for dx in (-1, 0, 1):
                    for dy in (-1, 0, 1):
                        nx, ny = cx + dx, cy + dy
                        if 0 <= nx < W and 0 <= ny < H and not seen[ny * W + nx] and px[nx, ny] >= 16:
                            seen[ny * W + nx] = 1
                            st.append((nx, ny))
            out.append([x0, y0, x1 + 1, y1 + 1, n])
    changed = True
    while changed:
        changed = False
        res = []
        for b in out:
            for r in res:
                if b[0] <= r[2] + gap and r[0] <= b[2] + gap and b[1] <= r[3] + gap and r[1] <= b[3] + gap:
                    r[0], r[1], r[2], r[3], r[4] = min(r[0], b[0]), min(r[1], b[1]), max(r[2], b[2]), max(r[3], b[3]), r[4] + b[4]
                    changed = True
                    break
            else:
                res.append(b)
        out = res
    out = [tuple(b[:4]) for b in out if b[4] >= minarea]
    out.sort(key=lambda b: (b[1] // 16, b[0]))
    return out


_cut = {}
DECOR = "GandalfHardcore FREE Platformer Assets/Decor.png"


def piece(rel, i):
    """Le i-ème objet d'une planche de tuiles (les numéros des contacts de la planche de choix)."""
    im = gimg(rel)
    if rel not in _cut:
        _cut[rel] = boxes(im)
    return im.crop(_cut[rel][i])


def fig(rel, cw, ch, row=0, start=0, count=None, chunk=None, rows=1, half=False):
    """Un figurant : une rangée de sa planche (une seule personne : `chunk` = son groupe de 5 images quand la rangée en
    porte deux, comme les filles en maillot), ou plusieurs rangées bout à bout (`rows`, le Diable). Images recadrées
    sur leur boîte commune, pieds en bas. `half` : les feux, qui mettent deux images l'une sur l'autre dans une case."""
    # Les rangées vides ne comptent pas (certaines planches ont une marge en haut) : comme sur les planches de choix.
    grid = [r for r in ge.grid(gimg(rel), cw, ch) if any(c is not None for c in r)]
    fs = [c for r in grid[row:row + rows] for c in r if c is not None]
    if chunk is not None:
        fs = fs[chunk * 5:(chunk + 1) * 5]
    fs = fs[start:start + count] if count else fs[start:]
    if half:
        fs = [f.crop((0, 0, f.width, f.height // 2)) for f in fs]
    box = ge.box_of(fs)
    return [f.crop(box) for f in fs]


MF = "GandalfHardcore Pixel Art Medieval Fantasy Assets/"
FP = "GandalfHardcore FREE Platformer Assets/"
VH = "GandalfHardcore Pixel Art Village Houses tiles/"
DS = "GandalfHardcore Desert Asset Pack 32x32/"
HL = "GandalfHardcore Hell Asset Pack 32x32/"
CP = "GandalfHardcore characters pack/"
CP2 = "GandalfHardcore characters pack 2/"
MN = "GandalfHardcore Modern NPCs/"
FURN = MF + "House Furniture Tiles 32x32.png"


def furn(box):
    return trim(gimg(FURN).crop(box))


# Le pack « Modern Platformer » : ses objets se touchent sur la planche, chacun a sa boîte (même table que moderne.py
# des planches de choix, qui s'en sert pour les bureaux et le studio).
MPA = "GandalfHardcore Modern Platformer Assets/"
MODERN = {"umbrella": ("Furniture.png", (12, 132, 79, 192)), "deckchair": ("Furniture.png", (200, 34, 251, 64)),
          "towels": ("Small Decorations 16x16.png", (32, 2, 47, 16)), "bag_purple": ("Small Decorations 16x16.png", (65, 5, 79, 16)),
          "palm": ("Plants.png", (0, 0, 32, 64)), "pink": ("Plants.png", (71, 41, 90, 64))}


def modern(name):
    sheet, box = MODERN[name]
    return trim(gimg(MPA + sheet).crop(box))


def animal(r):
    """Les petites bêtes : 0 grenouille, 2 pigeon (3 en vol), 4 oiseau bleu (5 en vol), 6 crabe, 10 poussin,
    11 et 13 papillons, 12 abeille, 15 libellule."""
    return fig(CP + "GandalfHardcore Small Creatures.png", 16, 16, r)


# Celles qui volent : vitesse (pixels de la bande par seconde, chacune ± 25 %), de combien elles montent et descendent,
# images par seconde. Un papillon flâne et vole en zigzag, une abeille butine, une libellule file, un oiseau passe.
FLYERS = {11: (7, 6, 6), 13: (7, 6, 6), 12: (10, 4, 12), 15: (16, 5, 12), 3: (24, 3, 7), 5: (30, 3, 9)}


def flyer(s, r, xs, feet, period=1100):
    v, bob, fps = FLYERS[r]
    s.put(animal(r), xs, feet, period=period, fps=fps, fly=v, bob=bob)


GRASS = (FP + "Floor Tiles1.png", (32, 0, 64, 16))
SNOW = (FP + "Floor Tiles1.png", (32, 384, 64, 400))
SAND = (DS + "GandalfHardcore Desert Tiles 32x32.png", (32, 0, 64, 16))
HELL_DARK = (HL + "GandalfHardcore Hell Tiles 32x32 dark.png", (32, 0, 64, 16))
CASTLE = (MF + "Castle Tiles.png", (32, 0, 64, 16))
FOREST_GROUND = (MF + "Dark Forest Tiles.png", (32, 0, 64, 16))


# ---- le cabaret, dessiné à la main ---------------------------------------------------------------------------------------
WOOD = [(196, 140, 84), (164, 108, 62), (126, 80, 46), (92, 56, 34), (62, 36, 24), (40, 24, 18)]
VELVET = [(150, 34, 48), (118, 24, 38), (90, 16, 30), (64, 10, 22)]
BRASS = [(236, 198, 98), (196, 150, 64), (140, 100, 40)]
WALL = [(64, 34, 46), (56, 29, 40), (48, 24, 34)]
GLASS = [(70, 120, 60), (120, 70, 40), (150, 110, 40), (60, 70, 120), (110, 40, 60), (80, 100, 90)]


def blank(w, h):
    return Image.new("RGBA", (w, h), (0, 0, 0, 0))


def wall(w=64, h=62):
    """Le mur : papier peint rayé prune à petits motifs, cimaise, lambris à panneaux (22 pixels)."""
    im = blank(w, h)
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, w, h), fill=WALL[1])
    top = h - 25
    for x in range(0, w, 8):
        d.line((x + 2, 0, x + 2, top - 1), fill=WALL[0])
        d.line((x + 5, 0, x + 5, top - 1), fill=WALL[2])
        for y in range(4, top - 1, 8):
            d.point((x + 6, y), fill=WALL[0])
            d.point((x + 6, y + 1), fill=(76, 42, 56))
    d.rectangle((0, top, w, top + 1), fill=WOOD[2])
    d.line((0, top, w, top), fill=WOOD[1])
    d.line((0, top + 2, w, top + 2), fill=WOOD[5])
    d.rectangle((0, top + 3, w, h), fill=WOOD[4])
    for x in range(0, w, 16):
        d.rectangle((x + 2, top + 6, x + 13, h - 3), fill=WOOD[3])
        d.line((x + 2, top + 6, x + 13, top + 6), fill=WOOD[2])
        d.line((x + 2, top + 6, x + 2, h - 3), fill=WOOD[2])
        d.line((x + 13, top + 7, x + 13, h - 3), fill=WOOD[5])
        d.line((x + 3, h - 3, x + 13, h - 3), fill=WOOD[5])
    return im


def backdrop(w, h):
    """Le rideau de fond de scène : plis de velours, frange dorée."""
    im = blank(w, h)
    d = ImageDraw.Draw(im)
    for x in range(w):
        k = x % 8
        c = VELVET[1] if k in (0, 1) else VELVET[2] if k in (2, 3, 7) else VELVET[3] if k in (4, 5) else VELVET[0]
        d.line((x, 0, x, h), fill=c)
    d.rectangle((0, 0, w, 2), fill=BRASS[2])
    for x in range(0, w, 3):
        d.point((x, 3), fill=BRASS[1])
    return im


def stage(w, h=11):
    """L'estrade : plancher clair, liseré doré, face en planches."""
    im = blank(w, h)
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, w, 2), fill=WOOD[1])
    d.line((0, 0, w, 0), fill=WOOD[0])
    for x in range(5, w, 13):
        d.point((x, 1), fill=WOOD[2])
    d.line((0, 3, w, 3), fill=BRASS[1])
    d.line((0, 4, w, 4), fill=BRASS[2])
    d.rectangle((0, 5, w, h - 1), fill=WOOD[3])
    for x in range(0, w, 9):
        d.line((x, 5, x, h - 2), fill=WOOD[4])
        d.line((x + 1, 5, x + 1, h - 2), fill=WOOD[2])
    d.line((0, h - 1, w, h - 1), fill=WOOD[5])
    return im


def bottle(d, x, y, glass, label=None):
    dark = tuple(max(0, c - 40) for c in glass)
    d.rectangle((x + 1, y, x + 1, y + 2), fill=dark)
    d.rectangle((x, y + 3, x + 2, y + 8), fill=glass)
    d.line((x + 2, y + 3, x + 2, y + 8), fill=dark)
    d.point((x, y + 4), fill=(230, 240, 220))
    if label:
        d.line((x, y + 6, x + 2, y + 6), fill=label)


def shelf(w):
    """L'étagère à bouteilles derrière le comptoir, deux planches."""
    im = blank(w, 26)
    d = ImageDraw.Draw(im)
    for row, y in enumerate((0, 13)):
        for i, x in enumerate(range(2, w - 4, 5)):
            bottle(d, x, y + 1, GLASS[(i * 3 + row * 2) % len(GLASS)], (226, 214, 180) if (i + row) % 3 == 0 else None)
        d.rectangle((0, y + 10, w, y + 11), fill=WOOD[2])
        d.line((0, y + 10, w, y + 10), fill=WOOD[1])
        d.line((0, y + 12, w, y + 12), fill=WOOD[5])
    return im


def counter(w, h=20):
    """Le comptoir : plateau verni, façade à panneaux, barre de pied en laiton, chopes et verres posés dessus."""
    im = blank(w, h + 5)
    d = ImageDraw.Draw(im)
    o = 5
    d.rectangle((0, o, w - 1, o + 2), fill=WOOD[1])
    d.line((0, o, w - 1, o), fill=WOOD[0])
    d.line((0, o + 3, w - 1, o + 3), fill=WOOD[5])
    d.rectangle((1, o + 4, w - 2, o + h - 1), fill=WOOD[3])
    for x in range(3, w - 10, 14):
        d.rectangle((x, o + 6, x + 10, o + h - 6), fill=WOOD[4])
        d.line((x, o + 6, x + 10, o + 6), fill=WOOD[5])
        d.line((x, o + 6, x, o + h - 6), fill=WOOD[5])
        d.line((x + 1, o + h - 6, x + 10, o + h - 6), fill=WOOD[2])
        d.line((x + 10, o + 7, x + 10, o + h - 6), fill=WOOD[2])
    d.line((0, o + h - 3, w - 1, o + h - 3), fill=BRASS[1])
    d.line((0, o + h - 2, w - 1, o + h - 2), fill=BRASS[2])
    for x in range(4, w, 18):
        d.point((x, o + h - 4), fill=BRASS[0])
    for x, kind in ((8, 0), (w // 2 - 6, 1), (w // 2 + 4, 0), (w - 14, 1)):
        if kind == 0:
            d.rectangle((x, 0, x + 3, 4), fill=(226, 170, 60))
            d.line((x, 0, x + 3, 0), fill=(250, 246, 230))
            d.line((x + 4, 1, x + 4, 3), fill=WOOD[2])
        else:
            d.rectangle((x, 0, x + 2, 1), fill=(170, 40, 60))
            d.point((x + 1, 2), fill=(200, 210, 220))
            d.point((x + 1, 3), fill=(200, 210, 220))
            d.line((x, 4, x + 2, 4), fill=(200, 210, 220))
    return im


def floor():
    """Le plancher, une tuile de 32 × 16."""
    im = blank(32, 16)
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, 32, 16), fill=WOOD[3])
    d.line((0, 0, 32, 0), fill=WOOD[1])
    d.line((0, 1, 32, 1), fill=WOOD[2])
    for y in (5, 10, 15):
        d.line((0, y, 32, y), fill=WOOD[4])
    for x, y in ((7, 2), (23, 6), (13, 11)):
        d.line((x, y, x, y + 3), fill=WOOD[5])
    return im


def curtain(side):
    x0 = 352 + side * 37
    return furn((x0, 0, x0 + 30, 63))


# ---- description d'un décor ----------------------------------------------------------------------------------------------
def grain_of(im, fine, grain=None):
    """La finesse d'un dessin : [grain] s'il est donné ; sinon, pour un dessin fin, celle qu'il porte (decors_fonds.giga
    la note dans im.info) ou 2 ; sinon 1 (la finesse de la bande)."""
    if grain:
        return int(grain)
    if not fine:
        return 1
    return int(im.info.get("grain", 2))


class Skin:
    def __init__(self, key, home, weather=None):
        self.key, self.home, self.weather = key, home, weather
        self.items = []  # ("layer", ...) ou ("prop", ...), de l'arrière vers l'avant
        self.sky = None
        self.planes = []  # voir space_out
        self.craftpix = False  # il a des éléments du pack craftpix (decors_craftpix)
        self.rich = False  # ses couches gardent toute la gamme de leurs couleurs (voir rich_palette)
        # Un train qui passe (RpgArt.Train) : dict(loco, lead, cars : les images de chaque élément posé, min, max, pace,
        # pause) ; la locomotive porte le train dans la table, les autres éléments n'ont pas de place à eux.
        self.train = None
        self.glows = {}  # id(première image d'un élément) -> (x, y, portée, couleur) : sa lumière dans le noir
        # Des plans aux groupes composés à la main (decors_fonds.GROVES) : [(vitesse, au plus à l'écran, [(largeur,
        # [(item, écart)])])], leurs éléments posés avec kind="set" ; space_out les ajoute à planes.
        self.sets = []

    def bg(self, im, src_row, band_y, fine=True, speed=.1, drift=0.0, grain=None, **opts):
        """La ligne src_row de l'image tombe en band_y ; l'image se répète en largeur. Sa finesse : voir grain_of."""
        # opts : `variants` (liste d'images : les courantes, puis les rares), `rest` (combien de courantes).
        self.items.append(("layer", im, src_row, band_y, grain_of(im, fine, grain), speed, drift, opts))

    def put(self, frames, xs, feet=FEET, fine=False, speed=1.0, period=900, fps=8.0, dim=1.0, fly=0, bob=0, grain=None, kind=None):
        """`fly` > 0 : une bête qui traverse la bande (voir flyer) ; `feet` est alors la hauteur moyenne de son vol.
        [kind] : son plan imposé (voir space_out ; None : d'après sa taille)."""
        if isinstance(frames, Image.Image):
            frames = [frames]
        k = grain_of(frames[0], fine, grain)
        if dim != 1.0:
            frames = [shade(f, dim) for f in frames]
        assert not (fly and (k != 1 or period < 438 + 2 * frames[0].width)), "une bête qui vole reste sur la bande et sort de l'écran avant de revenir"
        self.items.append(("prop", frames, list(xs), feet, k, speed, period, fps, fly, bob, kind))

    def ground(self, t):
        rel, box = t
        im = gimg(rel).crop(box) if isinstance(rel, str) else rel
        self.bg(im, 0, FEET - 1, fine=False, speed=1.0)


def stone_wall(rows):
    """Le mur de pierre, `rows` lignes de haut, assombri par STONE_TINT, pour une couche de finesse DF.MAX_GRAIN : le
    motif (une texture de 512 pixels, plus fine que l'écran : la seule réduction permise) y fait 32 pixels du jeu."""
    im = Image.open(STONE).convert("RGB")
    side = 32 * DF.MAX_GRAIN
    tile = im.crop((0, 0, 512, 512)).resize((side, side), Image.BOX)
    r, g, b = STONE_TINT
    tile = Image.merge("RGB", [ch.point(lambda v, k=k: int(v * k)) for ch, k in zip(tile.split(), (r, g, b))]).convert("RGBA")
    out = Image.new("RGBA", (side, rows))
    for y in range(0, rows, side):
        out.paste(tile, (0, y))
    return out


def castle(s, season="Normal BG", top=46):
    d = FP + "GandalfHardcore Background layers/%s/" % season
    c = {"Normal BG": "Background Castle .png", "Autumn BG": "Background Castle Autumn.png", "Winter BG": "Background Castle  Winter.png"}[season]
    for n, sp in (("GandalfHardcore Background layers_layer 5.png", .02), (c, .03), ("GandalfHardcore Background layers_layer 4.png", .06),
                  ("GandalfHardcore Background layers_layer 3.png", .1), ("GandalfHardcore Background layers_layer 2.png", .14),
                  ("GandalfHardcore Background layers_layer 1.png", .2)):
        s.bg(gimg(d + n), top, 0, speed=sp)


HELLDK = [HL + "GandalfHardcore Hell background dark/" + n for n in ("Background layer.png", "back layer.png", "middle layer.png", "front layer.png")]


# ---- le soleil à travers les arbres (sous-bois d'automne) : variantes du fond, dessinées ici -----------------------------
# Le fond « back » de la forêt parallaxe v2 (Legacy) a son soleil au milieu : répété, la bande montrait trois soleils.
# Des arbres en ombre chinoise, presque noirs, devant ou à la place du soleil ; le jeu tire une variante par tuile et ne
# montre un soleil que de loin en loin (RpgArt.Layer.rest).
SIL = (33, 25, 31)  # les silhouettes, presque noires
HAZE = (157, 102, 74)
GLOW = [(201, 120, 62), (234, 141, 57), (251, 160, 47), (251, 182, 49), (254, 237, 96)]  # du plus sombre au plus vif
EDGE = 8  # colonnes laissées telles quelles de chaque côté : les tuiles se raccordent toujours
TREE_FOOT = 128  # où les troncs entrent dans le sol


def _dot(px, w, x, y, r, rng=None, ragged=0.0):
    """Un disque de silhouette ; ragged : part des pixels du bord laissés vides (feuillage)."""
    for yy in range(int(y - r), int(y + r) + 1):
        for xx in range(int(x - r), int(x + r) + 1):
            d = (xx - x) ** 2 + (yy - y) ** 2
            if d > r * r or xx < EDGE or xx >= w - EDGE or yy < 0 or yy >= TREE_FOOT + 4:
                continue
            if ragged and d > (r - 1.5) ** 2 and ((xx * 5 + yy * 3) % 3 == 0 or (rng and rng.random() < ragged)):
                continue
            px[xx, yy] = SIL + (255,)


def _line(px, w, x0, y0, x1, y1, t0, t1):
    n = int(max(abs(x1 - x0), abs(y1 - y0))) + 1
    for i in range(n + 1):
        f = i / max(1, n)
        _dot(px, w, x0 + (x1 - x0) * f, y0 + (y1 - y0) * f, (t0 + (t1 - t0) * f) / 2)


def _tree(px, w, x, top, rng, wide=6.0, lean=0.0, branches=5, leaves=True):
    """Un arbre en ombre chinoise : tronc qui s'affine, branches qui montent, grappes de feuilles au bout."""
    prev = None
    for y in range(TREE_FOOT + 2, top - 1, -2):
        t = (TREE_FOOT - y) / max(1, TREE_FOOT - top)
        cx = x + lean * (TREE_FOOT - y) + math.sin(y * .07 + x) * 1.2
        if prev:
            _line(px, w, prev[0], prev[1], cx, y, prev[2], wide * (1 - .55 * t))
        prev = (cx, y, wide * (1 - .55 * t))
    # Le pied s'élargit un peu dans le sol.
    _dot(px, w, x + 2, TREE_FOOT + 1, wide * .9)
    _dot(px, w, x - 2, TREE_FOOT + 2, wide * .8)

    def branch(x0, y0, ang, length, thick, depth):
        x1, y1 = x0 + math.cos(ang) * length, y0 - math.sin(ang) * length
        _line(px, w, x0, y0, x1, y1, thick, max(1.0, thick * .55))
        if depth:
            for s in (-1, 1):
                if rng.random() < .85:
                    branch(x1, y1, ang + s * rng.uniform(.25, .6), length * rng.uniform(.5, .75), max(1.0, thick * .6), depth - 1)
        elif leaves:
            for _ in range(rng.randint(2, 4)):
                _dot(px, w, x1 + rng.uniform(-5, 5), y1 + rng.uniform(-4, 3), rng.uniform(3, 6.5), rng, .35)

    for k in range(branches):
        f = (k + .5) / branches
        y0 = top + 8 + f * (TREE_FOOT - top) * .55 + rng.uniform(-4, 4)
        side = 1 if k % 2 else -1
        ang = math.pi / 2 + side * rng.uniform(.45, 1.05)
        cx = x + lean * (TREE_FOOT - y0)
        branch(cx, y0, ang, rng.uniform(14, 30) * (1.1 - f * .4), wide * .45, 2 if f < .6 else 1)


def _no_sun(im):
    """Le soleil et son rai éteints : il ne reste que la brume du sous-bois."""
    v = im.copy()
    px = v.load()
    for y in range(v.height):
        for x in range(v.width):
            c = px[x, y][:3]
            if c in GLOW:
                px[x, y] = HAZE + (255,)
    return v


def sun_variants(im):
    """(courantes, rares) : deux fonds sans soleil, avec leurs arbres en ombre chinoise ; trois fonds avec le soleil,
    vu à travers des arbres différents (et l'original). Le jeu ne montre un soleil que de loin en loin."""
    w = im.width
    plain = []
    for seed, trees in ((11, ((120, 4, 6.5, .03, 5), (205, 20, 5.0, -.04, 4))),
                        (23, ((96, 10, 5.5, -.02, 4), (168, 0, 7.0, .02, 6)))):
        v = _no_sun(im)
        rng = random.Random(seed)
        for x, top, wide, lean, br in trees:
            _tree(v.load(), w, x, top, rng, wide, lean, br)
        plain.append(v)
    rare = []
    for seed, trees in ((31, ((146, -6, 7.0, .02, 6),)),
                        (47, ((128, 2, 6.0, -.03, 5), (186, -4, 6.5, .03, 6)))):
        v = im.copy()
        rng = random.Random(seed)
        for x, top, wide, lean, br in trees:
            _tree(v.load(), w, x, top, rng, wide, lean, br)
        rare.append(v)
    return plain, rare + [im]



# ---- les bandes des planches de choix ------------------------------------------------------------------------------------
SHEETS = r"C:\Users\link2\AndroidStudioProjects\Documents NON commit du projet\Atom2Universe\idle_rpg\decors_choix\outils"
# Les couches qui ont des variantes dessinées ici : (décor, rang de la couche dans sa planche) -> fonction.
LAYER_VARIANTS = {("sous_bois", 0): "sun_variants"}
# Les bandes des planches laissées de côté (décor, rang de la bande dans la planche) : la rangée de pousses et de blé de
# la prairie d'automne, posée au loin à la taille du premier plan (26/11, « trop grand, perturbant »).
DROP_LAYERS = {("prairie_b", 6)}
# Les figurants debout plus haut que ça (mais au sol) y descendent : le trottoir de la ville commence à 61.
FLOOR_AT = {"ville_moderne": 62}
# (clé, fonction de la planche, monde thème, météo, nom anglais, nom français), dans l'ordre des noms (rpg_skins)
SHEET_SKINS = [
    ("prairie_b", "prairie_b", 0, None, "Autumn meadow", "Prairie d\\'automne"),
    ("ferme", "ferme", 0, None, "Farm", "Ferme"),
    ("foret_sombre", "foret_a", 1, None, "Dark forest", "Forêt sombre"),
    ("foret_brume", "foret_b", 1, None, "Misty forest", "Forêt de brume"),
    ("sous_bois", "foret_c", 1, None, "Autumn woods", "Sous-bois d\\'automne"),
    ("vieux_chateau", "crypte_a", 2, None, "Old castle hall", "Salle du vieux château"),
    ("chateau_gothique", "crypte_b", 2, None, "Gothic castle", "Château gothique"),
    ("foret_hantee", "crypte_c", 2, "MIST", "Haunted forest", "Forêt hantée"),
    ("fonds_marins", "fonds_marins", 2, None, "Seabed", "Fonds marins"),
    ("ville_brume", "urbain", 2, None, "Misty city", "Ville dans la brume"),
    ("ville_moderne", "ville", 2, None, "Modern city", "Ville moderne"),
    ("dunes", "desert_a", 3, None, "Dunes", "Dunes"),
    ("campement", "desert_b", 3, None, "Dusk camp", "Campement au crépuscule"),
    ("col_rocheux", "col_rocheux", 3, None, "Rocky pass", "Col rocheux"),
    ("epaves", "port", 3, None, "Ship graveyard", "Cimetière des bateaux"),
    ("camp_militaire", "fort_b", 4, None, "War camp", "Camp militaire"),
    ("montagne_couchant", "fort_c", 4, None, "Sunset mountain", "Montagne au couchant"),
    ("montagnes_violettes", "crepuscule_b", 4, None, "Violet mountains", "Montagnes violettes"),
    ("noel", "noel", 4, "SNOW", "Christmas", "Noël"),
    ("chaudron", "enfers_a", 5, "EMBERS", "Devil\\'s cauldron", "Chaudron du Diable"),
    ("trone_lilith", "enfers_b", 5, "EMBERS", "Lilith\\'s throne", "Trône de Lilith"),
    ("ville_neon", "synthwave", 5, None, "Neon city", "Ville néon"),
    # Le pack « Modern Platformer » (23/11) : scenes_v3.py.
    ("bureaux", "bureaux", 1, None, "Offices", "Bureaux"),
    ("studio", "studio", 5, None, "Photo studio", "Studio photo"),
]


class _Rec:
    """Tient la place de la bande des planches (kit.Band) : note ce qu'on y pose, sans rien dessiner."""

    def __init__(self, title, note="", sky=(0, 0, 0)):
        self.title, self.sky, self.items = title, sky, []

    def fill(self, color):
        self.sky = color

    def gradient(self, *a, **k):
        raise NotImplementedError("dégradé de planche : à décrire à la main")

    def glow(self, *a, **k):
        pass  # les lueurs des planches (lustres) ne passent pas : le jeu n'a pas de demi-transparence

    def layer(self, im, src_row, band_y, fine=False, dx=0, tint=None):
        self.items.append(("layer", im, src_row, band_y, fine, dx, tint))

    def put(self, frames, x, feet=64, fine=False, fps=8, tint=None, center=True):
        self.items.append(("put", frames, x, feet, fine, fps, tint, center))

    def path(self, top_color, body, edge=None, y=64, tile=None):
        assert tile is not None, "chemin de planche sans tuile"
        self.items.append(("path", tile, y))


class _Skip(list):
    """L'ennemi des planches : on ne le pose pas."""


class _Beast(list):
    """Une petite bête du n° 84, avec sa rangée (pour savoir si elle vole)."""
    row = -1


_sheets = None


def sheet_modules():
    """Les fonctions des planches (scenes_v3, scenes_v2, puis scenes), sans équipe ni ennemi, les bêtes reconnaissables."""
    global _sheets
    if _sheets is None:
        sys.path.insert(0, SHEETS)
        import kit
        import scenes as S
        import scenes_v2 as V
        import scenes_v3 as V3
        for m in (kit, S, V, V3):
            m.Band = _Rec
            m.team = lambda *a, **k: None
            m.foe = lambda *a, **k: _Skip()

        def beast(r):
            b = _Beast(kit.who(84, r))
            b.row = r
            return b
        V.animal = beast
        _sheets = (S, V, V3)
    return _sheets


def _roll(im, dx):
    dx %= im.width
    if not dx:
        return im
    out = Image.new("RGBA", im.size)
    out.paste(im.crop((dx, 0, im.width, im.height)), (0, 0))
    out.paste(im.crop((0, 0, dx, im.height)), (im.width - dx, 0))
    return out


def from_sheet(key, name, home, weather=None):
    """Le décor `key` d'après la bande `name` des planches validées. Le fond et le lointain passent sur la couche fine
    (finesse 2) ; tout ce qui est fin se dessine avant le reste, comme dans le jeu de la planche validée (une bande « de
    la taille du jeu » posée sous un élément fin reste avec le fond, à sa finesse, sans agrandissement). Les éléments
    gardent leur place de la planche : space_out les écarte. Dans les items, it[4] devient la finesse."""
    S, V, V3 = sheet_modules()
    rec = getattr(V3, name, None) or getattr(V, name, None) or getattr(S, name)
    rec = rec()
    items = [it for it in rec.items if not (it[0] == "put" and isinstance(it[1], _Skip))]
    last_fine = max((i for i, it in enumerate(items) if it[0] != "path" and it[4]), default=-1)
    fine_items, native_items = [], []
    nlayer = 0
    for i, it in enumerate(items):
        if it[0] == "layer":
            _, im, src_row, band_y, fine, dx, tint = it
            if (key, nlayer) in DROP_LAYERS:
                nlayer += 1
                continue
            k = 2 if fine else 1
            im = tint(im) if tint else im
            im = _roll(im, dx * k)
            opts = {}
            make = LAYER_VARIANTS.get((key, nlayer))
            if make:
                plain, rare = globals()[make](im)
                opts = {"variants": plain + rare, "rest": len(plain)}
            nlayer += 1
            (fine_items if fine or i < last_fine else native_items).append(("layer", im, src_row, band_y, k, opts))
        elif it[0] == "path":
            native_items.append(("layer", it[1], 0, it[2], 1, {}))
        else:
            _, frames, x, feet, fine, fps, tint, center = it
            row = frames.row if isinstance(frames, _Beast) else -1
            frames = [frames] if isinstance(frames, Image.Image) else list(frames)
            # Des images de tailles différentes (les feux, recadrés un à un) : sur une même toile, pieds au milieu en bas.
            fw, fh = max(f.width for f in frames), max(f.height for f in frames)
            if any(f.size != (fw, fh) for f in frames):
                pads = []
                for f in frames:
                    c = Image.new("RGBA", (fw, fh))
                    c.paste(f, ((fw - f.width) // 2, fh - f.height))
                    pads.append(c)
                frames = pads
            if tint:
                frames = [tint(f) for f in frames]
            k = 2 if fine else 1
            w = frames[0].width / k
            cx = x if center else x + w / 2
            if key in FLOOR_AT and 56 <= feet < FLOOR_AT[key]:
                feet = FLOOR_AT[key]
            (fine_items if fine else native_items).append(("put", frames, cx, feet, k, fps, row))
    period = BAND_W * 2  # provisoire : space_out fixe la période de chacun
    s = Skin(key, home, weather)
    s.sky = None if tuple(rec.sky) == (0, 0, 0) else tuple(rec.sky)[:3]
    native = {id(it) for it in native_items}
    backs = [id(it) for it in fine_items + native_items if it[0] == "layer" and not (it[3] >= FEET - 2 and id(it) in native)]
    for it in fine_items + native_items:
        if it[0] == "layer":
            _, im, src_row, band_y, k = it[:5]
            opts = it[5] if len(it) > 5 else {}
            if id(it) in backs:
                n = backs.index(id(it))
                speed = .02 + .2 * n / max(1, len(backs) - 1) if len(backs) > 1 else .05
            else:
                speed = 1.0  # le chemin, l'eau au bord : au pas des combattants
            s.bg(im, src_row, band_y, speed=speed, grain=k, **opts)
        else:
            _, frames, x, feet, k, fps, row = it
            if row in FLYERS:
                v, bob, f = FLYERS[row]
                s.put(frames, [x], feet, period=max(1100, period), fps=f, fly=v, bob=bob)
            else:
                speed = (.25 if feet < 50 else .35) if k > 1 else 1.0
                s.put(frames, [x], feet, speed=speed, period=period, fps=fps, grain=k)
    return s


# ---- la forêt mystérieuse des critters ---------------------------------------------------------------------------------
CRITTERS = "foret_critters"  # l'étage bonus des critters (il ne se gagne pas : pas dans la liste des décors)
PFV1 = "TinyRPG/Environments/parallax_forest_pack web/v1/layers/parallax-forest-"
# La « forêt parallaxe v1 » (Legacy), ambre au départ, repeinte de nuit : chaque couleur du calque devient une autre.
WOODS_COLORS = {
    "back-trees": {(176, 112, 48): (22, 30, 62), (201, 129, 57): (34, 50, 86)},
    "lights": {(255, 246, 200): (156, 240, 222), (255, 237, 159): (92, 186, 196)},
    "middle-trees": {(68, 48, 37): (14, 24, 42)},
    "front-trees": {(40, 40, 48): (7, 10, 20), (115, 80, 52): (38, 74, 78), (84, 67, 53): (26, 50, 60), (103, 91, 75): (54, 96, 98)},
}
# Les lumières des éléments : (x, y, portée en pixels de la bande, couleur), x et y en pixels du dessin.
GLOW_CYAN, GLOW_VIOLET, GLOW_LIME, GLOW_ROSE = 0x6EE6FF, 0xB48CFF, 0xA6FF7A, 0xFF8CD2
CRYSTAL_GLOW = {"bleu": GLOW_CYAN, "violet": GLOW_VIOLET, "vert": GLOW_LIME, "citron": GLOW_LIME, "rose": GLOW_ROSE}
# Les champignons qui luisent : (chapeau du plus clair au plus sombre, tache), une couleur par touffe.
SHROOM_TONES = [((176, 255, 246), (96, 214, 226), (40, 140, 170), (18, 74, 110)),
                 ((246, 196, 255), (196, 132, 246), (124, 72, 196), (66, 36, 118)),
                 ((228, 255, 168), (160, 226, 96), (84, 160, 70), (40, 92, 52))]
SHROOM_GLOW = [GLOW_CYAN, GLOW_VIOLET, GLOW_LIME]


def woods_layer(n):
    im = limg(PFV1 + n + ".png")
    table = WOODS_COLORS[n]
    px = im.load()
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = px[x, y]
            if a:
                px[x, y] = table.get((r, g, b), (r, g, b)) + (255,)
    return im


def shrooms(tone, layout):
    """Une touffe de champignons qui luisent, dessinée ici : [layout] = [(x du pied, hauteur du pied, rayon du chapeau)].
    Pied crème ombré, chapeau en dôme du clair au sombre, quelques taches claires ; pieds sur la dernière ligne."""
    cap, spot = tone, (255, 255, 255)
    w = max(x + r + 1 for x, h, r in layout) + 1
    hh = max(h + r + 1 for x, h, r in layout) + 1
    im = Image.new("RGBA", (w, hh))
    px = im.load()
    for x, h, r in sorted(layout, key=lambda t: -t[1]):
        for y in range(hh - h, hh):  # le pied
            px[x, y] = (226, 228, 206, 255)
            if x + 1 < w:
                px[x + 1, y] = (168, 176, 162, 255)
        top = hh - h - r
        for dy in range(r + 1):  # le chapeau : un demi-disque aplati
            half = int(((r + .5) ** 2 - (r - dy) ** 2) ** .5 * 1.25)
            y = top + dy
            for dx in range(-half, half + 2):
                xx = x + dx
                if 0 <= xx < w and 0 <= y < hh:
                    k = 0 if dy < r * .35 else 1 if dy < r * .7 else 2
                    if dx > half * .5:
                        k += 1
                    px[xx, y] = cap[min(k, 3)] + (255,)
        if r >= 3:  # les taches
            for sx, sy in ((-1, 1), (2, 2), (-3, 2)):
                xx, yy = x + sx, top + sy
                if 0 <= xx < w and 0 <= yy < hh and px[xx, yy][3]:
                    px[xx, yy] = spot + (255,)
    return im


def critter_woods():
    """La forêt mystérieuse de l'étage des critters, de nuit : les quatre plans de la forêt parallaxe v1 repeints
    (la brume bleue du fond, les rayons de lune, les troncs, les silhouettes devant), la statue de pierre et la fée au
    loin, des champignons qui luisent au bord du chemin ; les cristaux, arbres et buissons du pack craftpix (PLANS de
    decors_craftpix). Lucioles et brume : la météo FIREFLIES du jeu ; les cristaux et les champignons éclairent."""
    s = Skin(CRITTERS, -1, weather="FIREFLIES")
    s.sky = (14, 20, 46)
    for n, speed in (("back-trees", .02), ("lights", .05), ("middle-trees", .1), ("front-trees", .18)):
        im = woods_layer(n)
        s.bg(im, im.height - 3, 63, fine=True, speed=speed)
    s.put(shade(trim(gimg(MF + "Rock Statue.png")), .55), [260], 62, fine=True, speed=.35, period=1600)
    fairy = [shade(f, .85) for f in fig(CP + "Fairy.png", 64, 64, 0)]
    s.put(fairy, [900], 42, fine=True, speed=.35, period=1600, fps=7)
    layouts = [[(3, 5, 3), (8, 8, 4), (13, 4, 2)], [(3, 7, 4), (9, 4, 2)], [(2, 4, 2), (6, 9, 5), (12, 6, 3), (16, 3, 2)]]
    for k, (lay, x) in enumerate(zip(layouts, (120, 520, 820))):
        im = shrooms(SHROOM_TONES[k % 3], lay)
        s.put(im, [x], FEET + 1, period=1300)
        s.glows[id(im)] = (im.width // 2, im.height // 2, 26, SHROOM_GLOW[k % 3])
    s.ground(FOREST_GROUND)
    return s


# ---- les plans : les groupes que le jeu fait passer, tirés au sort --------------------------------------------------------
NEAR = 2  # groupes du premier plan (au pas du chemin) visibles à la fois, au plus
FAR = 2  # groupes du lointain (couche fine, plus lents) visibles à la fois, au plus
BLANK_W = 160  # la largeur d'un passage vide d'un plan `rare` (decors_craftpix), en pixels de la bande
FAR_SPEED = .35
TOUCH = 6  # deux éléments plus proches que ça (de bord à bord) font un seul groupe
WIDEST = 200  # un groupe ne s'étend pas au-delà (une planche serrée ne fait pas un seul bloc)


def _groups(insts):
    """Les instances (item, x, largeur, fin) en groupes : celles qui se touchent, sans dépasser WIDEST."""
    out = []
    for it in sorted(insts, key=lambda i: i[1] - i[2] / 2):
        left, right = it[1] - it[2] / 2, it[1] + it[2] / 2
        g = out[-1] if out else None
        if g and left - g["right"] <= TOUCH and max(right, g["right"]) - g["left"] <= WIDEST:
            g["members"].append(it)
            g["right"] = max(g["right"], right)
        else:
            out.append({"left": left, "right": right, "members": [it]})
    return out


def space_out(s):
    """Range les éléments du décor `s` (sauf les bêtes qui volent, libres) en groupes, par plans : un groupe où
    quelqu'un est à la taille du jeu va au premier plan (au pas du chemin), un groupe tout en couche fine au lointain.
    Les éléments du pack craftpix disent leur plan (decors_craftpix) : `deep` le loin, entre les bandes du fond ;
    `front` le tout premier plan, devant le chemin ; `free` aucun (un éclair : il garde sa place, de loin en loin).
    s.planes = [(vitesse, au plus à l'écran, [(largeur, [(item, écart depuis le bord gauche du groupe)])])] ; les
    éléments rangés n'ont plus de place à eux (xs vide) : c'est le jeu qui les pose."""
    insts = []
    for i, it in enumerate(s.items):
        if it[0] != "prop" or it[8] or it[10] in ("free", "set", "train"):
            continue
        _, frames, xs, feet, k, speed, period, fps, fly, bob, kind = it
        w = frames[0].width / k
        # Le plan de chaque élément, d'après le sien (craftpix) ou sa vitesse : jamais celui d'un voisin. Un arbre du
        # lointain qui touche un buisson du chemin ne fait pas groupe avec lui (il défilerait au pas du chemin).
        plane = kind or ("near" if speed >= 1 else "far")
        for x in xs:
            insts.append((i, x, w, k, plane))
    s.planes = []
    near = getattr(s, "near_keep", None) or NEAR
    for name, speed, keep in (("near", 1.0, near), ("far", FAR_SPEED, FAR), ("deep", DC.DEEP_SPEED, FAR), ("front", 1.0, DC.FRONT_KEEP),
                              ("rare", 1.0, 1)):
        groups = _groups([m for m in insts if m[4] == name])
        if groups:
            plane = [(int(g["right"] - g["left"] + .999), [(m[0], int(round(m[1] - m[2] / 2 - g["left"]))) for m in g["members"]])
                     for g in groups]
            # Les grands rares (decors_craftpix, `rare`) : tirés au sort parmi des passages vides, un à la fois.
            if name == "rare":
                plane += [(BLANK_W, [])] * getattr(s, "rare_blanks", 0)
            s.planes.append((speed, keep, plane))
    ranged = {m[0] for m in insts}
    for speed, keep, groups in s.sets:
        at = lambda it: next(i for i, x in enumerate(s.items) if x is it)  # noqa: E731
        s.planes.append((speed, keep, [(w, [(at(it), dx) for it, dx in members]) for w, members in groups]))
    s.items = [it[:2] + ([],) + it[3:] if it[0] == "prop" and i in ranged else it for i, it in enumerate(s.items)]


def skins():
    out = []

    # Prairie d'été : le château du pack au loin, une ferme, des arbres ; le barde, des bêtes.
    s = Skin("prairie_ete", 0)
    castle(s)
    s.put(gimg(VH + "House2.png"), [140], 62, fine=True, speed=.35, period=1500)
    s.put(trim(gimg(FP + "Tree1.png")), [620], 61, fine=True, speed=.35, period=1500)
    s.put(trim(gimg(FP + "Birch2.png")), [930], 61, fine=True, speed=.35, period=1500)
    s.put(trim(gimg(FP + "Tree2.png")), [1250], 61, fine=True, speed=.35, period=1500)
    s.put(fig("GandalfHardcore Farm Animals/Brown Cow sheet.png", 112, 80, 0), [330], 61, fine=True, speed=.35, period=1500)
    s.put(fig("GandalfHardcore Farm Animals/Black Chicken sheet.png", 32, 32, 0, 0, 8), [380, 392], 61, fine=True, speed=.35, period=1500)
    s.put(piece(DECOR, 82), [520], speed=1, period=1100)
    s.put(fig(CP2 + "Bard.png", 64, 32, 0), [980], dim=.92, period=1600, fps=6)
    s.put(animal(4), [200], period=700)
    s.ground(GRASS)
    s.put(animal(0), [800], 64, period=1300)
    flyer(s, 11, [450], 42)
    flyer(s, 13, [80], 34)
    flyer(s, 12, [760], 52)
    flyer(s, 5, [300], 16, period=1500)
    out.append(s)

    # Jour pastel (« Plateforme de jour », Legacy) : ciel turquoise, gros nuages roses, ligne d'arbres.
    s = Skin("jour", 0)
    P = "Gothicvania/Environments/Day-Platformer/PNG/"
    sky = limg(P + "sky.png")
    s.sky = sky.getpixel((0, 0))[:3]
    s.bg(sky, 0, 0, speed=0)
    s.bg(limg(P + "clouds.png"), 142, 46, speed=.03, drift=1.0)
    s.bg(limg(P + "trees.png"), 0, 36, speed=.12)
    s.put(trim(gimg(FP + "Tree3.png")), [200], 62, fine=True, speed=.35, period=1200)
    s.put(piece(DECOR, 82), [600], 62, fine=True, speed=.35, period=1200)
    s.put(piece(DECOR, 81), [950], 62, fine=True, speed=.35, period=1200)
    s.put(fig(CP + "GandalfHardcore characters sheet 4.png", 64, 64, 10, 0, 5), [300], dim=.93, period=1500, fps=6)
    s.put(fig(CP + "GandalfHardcore characters sheet 5.png", 64, 64, 9, 0, 5), [1100], dim=.93, period=1500, fps=6)
    s.put(animal(4), [700], period=900)
    s.ground(GRASS)
    flyer(s, 13, [420], 38)
    flyer(s, 11, [950], 30)
    flyer(s, 3, [200], 14, period=1500)
    out.append(s)

    # Fête du village : maisons et étals du pack, musiciens et danseurs, chacun seul sur son dessin.
    s = Skin("fete", 0)
    castle(s)
    for x, n in ((100, "House2.png"), (420, "market stall2.png"), (700, "House3.png"), (1050, "House.png"), (1320, "market stall1.png")):
        s.put(gimg(VH + n), [x], 64, fine=True, speed=.35, period=1500)
    T = CP + "GandalfHardcore tavern NPCs.png"
    M = CP2 + "Musicians.png"
    for x, f in ((150, fig(T, 64, 64, 3)), (380, fig(M, 64, 64, 0)), (412, fig(M, 64, 64, 2)), (700, fig(T, 64, 64, 0)),
                 (732, fig(T, 64, 64, 1)), (1000, fig(CP + "Town crier.png", 64, 64, 0, 0, 6)), (1200, fig(CP + "Medieval servant.png", 64, 64, 0)),
                 (1420, fig(T, 64, 64, 2))):
        s.put(f, [x], dim=.93, period=1600, fps=7)
    s.put(animal(10), [560], 63, period=1100)
    s.ground(GRASS)
    flyer(s, 3, [300], 15, period=1400)
    flyer(s, 11, [850], 36)
    out.append(s)

    # Cabaret : la salle dessinée à la main, les meubles du pack ; danseuses sur scène, filles au comptoir.
    s = Skin("cabaret", 0)
    s.sky = WALL[1]
    s.bg(wall(64, 62), 62, 62, fine=False, speed=1)
    R = 900
    s.put(backdrop(112, 52), [56], 50, period=R)
    s.put(stage(116, 11), [56], 62, period=R)
    s.put(curtain(0), [10], 50, period=R)
    s.put(curtain(1), [103], 50, period=R)
    s.put(modern("palm"), [138], period=R)
    s.put(fig(MN + "Altered Versions/Pole Dancer altered sheet.png", 80, 64, 0), [40], 50, period=R, fps=8)
    s.put(fig(MN + "Dancers.png", 64, 64, 0), [80], 50, period=R, fps=8)
    s.put(furn((292, 30, 346, 56)), [250, 650], 22, period=R)
    s.put(furn((142, 394, 179, 416)), [262, 700], period=R)
    s.put(furn((326, 10, 344, 30)), [264, 702], 50, period=R)
    s.put(furn((199, 400, 216, 416)), [244, 682, 720], period=R)
    s.put(fig(CP + "Drunk Lady.png", 64, 64, 0), [236], dim=.92, period=R, fps=6)
    s.put(shelf(92), [392], 34, period=R)
    s.put(counter(92, 20), [392], period=R)
    s.put(fig(MN + "Altered Versions/Secretary altered sheet.png", 64, 64, 0), [372], dim=.92, period=R, fps=6)
    s.put(fig(MN + "Altered Versions/Latina Nurse altered sheet.png", 64, 64, 0), [415], dim=.92, period=R, fps=6)
    s.put(furn((199, 400, 216, 416)), [356, 392, 428], period=R)
    s.put(modern("pink"), [541], period=R)
    s.put(furn((195, 96, 253, 128)), [580], period=R)
    s.put(fig(MN + "Cheeky on floor sheet.png", 64, 32, 0), [575], 59, dim=.92, period=R, fps=6)
    s.put(fig(MN + "Altered Versions/Pole Dancers altered sheet.png", 80, 64, 0), [800], period=R, fps=8, dim=.92)
    s.ground((floor(), None))
    out.append(s)

    # Plage : ciel et mer d'« Ocean View » (Legacy), palmiers du pack ; filles en maillot, une seule personne à la fois.
    s = Skin("plage", 3)
    O = "Warped/Environments/Ocean View Files/Layers/Day/"
    s.bg(limg(O + "Back.png"), 128, 56, speed=.03)
    s.bg(limg(O + "Clouds.png"), 128, 56, speed=.05, drift=1.0)
    palm = trim(gimg(DS + "Large Palm Tree.png"))
    s.put(palm, [120, 700], 62, fine=True, speed=.35, period=1000)
    s.put(palm.transpose(Image.FLIP_LEFT_RIGHT), [395], 62, fine=True, speed=.35, period=1000)
    B1 = CP2 + "GandalfHardcore characters pack 2 bikini girls.png"
    B2 = CP + "GandalfHardcore characters pack bikini girls.png"
    # Du pack « Modern Platformer » : parasols, transat, serviettes, sac de plage, posés avant les filles (elles devant).
    umbrella = modern("umbrella")
    s.put(umbrella, [282], period=1500)
    s.put(umbrella.transpose(Image.FLIP_LEFT_RIGHT), [1226], period=1500)
    s.put(modern("deckchair"), [608], period=1500)
    s.put(modern("towels"), [872], period=1500)
    s.put(modern("bag_purple"), [1056], period=1500)
    for x, f in ((60, fig(B1, 64, 64, 0, chunk=0)), (260, fig(B2, 64, 64, 0, chunk=1)), (420, fig(B1, 64, 64, 1, chunk=0)),
                 (640, fig(B2, 64, 64, 2, chunk=1)), (820, fig(MN + "Summer Lady sheet.png", 64, 64, 0, 0, 5)),
                 (1000, fig(MN + "Beach Lady sheet.png", 64, 64, 0)), (1032, fig(MN + "Beach Lady sheet.png", 64, 64, 1)),
                 (1250, fig(B1, 64, 64, 4, chunk=0))):
        s.put(f, [x], dim=.93, period=1500, fps=6)
    s.put(fig(B2, 64, 64, 0, chunk=0), [900], 64, period=1500, fps=6)
    s.ground(SAND)
    s.put(animal(6), [500], 64, period=1100)
    flyer(s, 3, [400], 14, period=1300)
    out.append(s)

    # Bain chaud en plein air : la forêt du pack, l'eau animée à la taille des baigneuses, le bord en pierre devant.
    s = Skin("thermes", 1)
    castle(s)
    s.put(trim(gimg(MF + "Bamboos.png")), [30, 520], 50, fine=True, speed=.35, period=900)
    s.put(trim(gimg(MF + "Sakura Tree.png")), [300], 48, fine=True, speed=.35, period=900)
    BM = CP + "Bathmaids bare.png"
    BC = CP + "Bathing characters.png"
    for x, f in ((60, fig(BM, 64, 64, 0)), (95, fig(BC, 64, 64, 0)), (330, fig(BM, 64, 64, 3)), (365, fig(BC, 64, 64, 1)), (600, fig(BM, 64, 64, 2))):
        s.put(f, [x], 66, period=900, fps=6)
    s.bg(gimg(FP + "Animated Sprites/GandalfHardcore Water Tiles sheet.png").crop((0, 0, 32, 32)), 0, 42, fine=False, speed=1)
    s.put(piece(DECOR, 63), [200], 47, period=900)
    s.put(piece(DECOR, 64), [720], 47, period=900)
    s.ground(CASTLE)
    s.put(fig(CP2 + "Bathtime/Bathtime.png", 128, 64, 0), [480], dim=.95, period=900, fps=6)
    s.put(fig(CP2 + "Bathtime/Bathtime Knight.png", 64, 64, 0), [820], dim=.95, period=900, fps=6)
    s.put(animal(0), [150], 64, period=900)
    flyer(s, 15, [400], 36)
    flyer(s, 13, [800], 28)
    out.append(s)

    # Forteresse en hiver : le château du pack sous la neige, rochers et buissons enneigés, sapin, bonshommes de neige.
    s = Skin("hiver", 4, weather="SNOW")
    castle(s, "Winter BG")
    s.put(piece(DECOR, 74), [100], 62, fine=True, speed=.35, period=1000)
    s.put(trim(gimg(FP + "Christmas tree.png")), [300], 62, fine=True, speed=.35, period=1000)
    s.put(piece(DECOR, 87), [420], 62, fine=True, speed=.35, period=1000)
    s.put(fig(CP + "Snowman Couple.png", 64, 64, 0, 0, 6), [650], 62, fine=True, speed=.35, period=1000)
    s.put(fig(CP + "Crusader.png", 64, 64, 0), [850], dim=.88, period=1300, fps=6)
    s.ground(SNOW)
    out.append(s)

    # Cour des succubes : les enfers sombres ; la géante et la Mère ailée au loin, la cour à la taille du jeu.
    s = Skin("cour_succubes", 5, weather="EMBERS")
    for n, sp in zip(HELLDK, (.02, .05, .1, .16)):
        s.bg(gimg(n), 140, 0, speed=sp)
    s.put(fig(HL + "GandalfHardcore The Damned Enemies and NPCs/Female Hell Giant.png", 112, 128, 0), [300], 62, fine=True, speed=.2, period=1400, fps=6, dim=.65)
    s.put(fig("GandalfHardcore Bonus Succubus Mother/GandalfHardcore Succubus Mother.png", 144, 64, 0, rows=10), [800], 28, fine=True, speed=.25, period=1400, fps=6, dim=.75)
    PR = "GandalfHardcore Bonus Succubus Pair/GandalfHardcore Bonus Succubus pair.png"
    s.put(fig("GandalfHardcore Bonus Succubus Lilith/GandalfHardcore Lilith Bonus.png", 64, 80, 0), [80], 78, period=1400, fps=6)
    for x, f in ((300, fig(PR, 64, 64, 0)), (520, fig("GandalfHardcore Bonus Succubus Lilim/GandalfHardcore Bonus Succubus Lilim.png", 64, 64, 0)),
                 (700, fig("GandalfHardcore Bonus Succubus Mother/GandalfHardcore Succubus Mother bare no wings.png", 64, 64, 0)),
                 (900, fig("GandalfHardcore Bonus Succubus Eisheth/GandalfHardcore Eisheth Bonus.png", 64, 64, 2)), (1250, fig(PR, 64, 64, 2))):
        s.put(f, [x], dim=.92, period=1400, fps=6)
    s.put(fig("GandalfHardcore Bonus Succubus Morgana/GandalfHardcore Morgana.png", 96, 80, 0), [1100], 60, dim=.92, period=1400, fps=6)
    s.ground(HELL_DARK)
    out.append(s)

    # Les bandes validées sur les planches de choix.
    for key, name, home, weather, _en, _fr in SHEET_SKINS:
        out.append(from_sheet(key, name, home, weather))
    # La forêt des critters : elle ne se gagne pas, mais passe par le pack craftpix et les plans comme les autres.
    out.append(critter_woods())
    # Le camp de la horde : l'étage bonus des gobelins, squelettes et bêtes de guerre (il ne se gagne pas non plus).
    # Les décors faits de fonds peints et du giga pack : toute la gamme de leurs couleurs (rich_palette).
    rich = [DF.horde_camp(sys.modules[__name__])]
    # La série des fonds en parallaxe de Downloads\background.
    rich += DF.serie(sys.modules[__name__])
    rich += DF.scenes(sys.modules[__name__])
    for r in rich:
        r.rich = True
    out += rich
    # Le pack craftpix « nature » : arbres, buissons, rochers, cristaux, nuages et éclairs, par thème et par plan.
    for s in out:
        used = DC.enrich(s, sys.modules[__name__])
        s.craftpix = bool(used)
        CRAFTPIX_USED.update(used)
        space_out(s)

    # Le caveau du mimic : un mur de pierre sombre, les montagnes d'or de la salle au trésor (Legacy), des coffres du
    # pack (le mimic se cache parmi eux). Le jeu ne le fait pas défiler et le cale sur le bord droit de la bande.
    s = Skin(VAULT, -1)
    T = "Gothicvania/Environments/treasure-hoard-platform/PNG/"
    R = 2000
    s.bg(stone_wall(DF.MAX_GRAIN * (BAND + EXTRA)), DF.MAX_GRAIN * EXTRA, 0, speed=1, grain=DF.MAX_GRAIN)
    s.bg(limg(T + "back-gold.png"), 60, 60, speed=1)
    s.bg(limg(T + "gold.png"), 62, 64, speed=1)
    C = "GandalfHardcore Chests/chest sheet %d.png"
    s.put(fig(C % 10, 32, 32, 0)[0], [26], period=R)
    s.put(fig(C % 5, 32, 32, 0)[0], [128], period=R)
    s.ground((limg(T + "ground.png"), None))
    CRAFTPIX_USED.update(DC.vault(s, sys.modules[__name__], R))  # l'or et ses cristaux, entre les coffres
    s.craftpix = True
    out.append(s)
    return out


CRAFTPIX_USED = set()  # les noms du pack craftpix posés dans un décor (le reste est signalé à l'écriture)
GLOW_ROWS = []  # les lumières des éléments, écrites dans RpgSkinTables.GLOWS


# ---- écriture ---------------------------------------------------------------------------------------------------------
def header_base(text, base):
    first, rest = text.split("\n", 1)
    parts = first.split(" ")
    parts[-1] = str(base)
    return " ".join(parts) + "\n" + rest


def rich_palette(parts):
    """Les images [parts] ramenées ensemble aux couleurs que permet le format (pxpack.ALPHABET) par coupe médiane :
    la palette couvre toute la gamme. Par défaut, pxpack garde les couleurs les plus fréquentes : sur une couche
    pleine de bâtiments, les néons, rares, tombaient sur le gris voisin (sa remarque du 23/11 sur la ville cyber)."""
    count = set()
    for f in parts:
        count.update(p[:3] for n, p in f.getcolors(f.width * f.height) if p[3] >= 128)
    if len(count) <= pxpack.MAX_COLORS:
        return parts
    W, H = max(f.width for f in parts), sum(f.height for f in parts)
    sheet = Image.new("RGB", (W, H), next(iter(count)))
    y = 0
    for f in parts:
        rgb = Image.new("RGB", f.size, next(iter(count)))
        rgb.paste(f.convert("RGB"), (0, 0), f.getchannel("A").point(lambda v: 255 if v >= 128 else 0))
        sheet.paste(rgb, (0, y))
        y += f.height
    q = sheet.quantize(pxpack.MAX_COLORS - 1, method=Image.Quantize.MEDIANCUT, kmeans=2, dither=Image.Dither.NONE).convert("RGB")
    out, y = [], 0
    for f in parts:
        c = q.crop((0, y, f.width, y + f.height)).convert("RGBA")
        c.putalpha(f.getchannel("A").point(lambda v: 255 if v >= 128 else 0))
        out.append(c)
        y += f.height
    return out


def layer_drawing(name, im, src_row, band_y, k, variants=None, rich=False):
    """Ne garde que les lignes que la bande peut montrer (plus EXTRA au-dessus), [k] : sa finesse ; rend (texte, couleur
    du ciel). [variants] : toutes les images de la couche (une image par variante), recadrées de même ; [rich] : voir
    rich_palette. Toutes leurs couleurs sont gardées (jusqu'à pxpack.MAX_COLORS)."""
    r0 = max(0, src_row - k * (band_y + EXTRA))
    r1 = min(im.height, src_row + k * (BAND - band_y))
    parts = [v.crop((0, r0, v.width, r1)) for v in (variants or [im])]
    if rich:
        parts = rich_palette(parts)
    part = parts[0]
    y_top = k * band_y - (src_row - r0)
    base = k * BAND - y_top - part.height
    sky = part.getpixel((0, 0))
    return header_base(pxpack.encode(name, parts, 0, 0, limit=pxpack.MAX_COLORS), base), sky


# Les forêts dont les troncs et les feuillages touchent le haut de leur pack (160 lignes, la finesse 2 : 80 lignes, la
# bande en montre jusqu'à 100) : leur première ligne est prolongée jusqu'au haut de la bande, les troncs y montent
# droit (sa remarque du 04/12 : une bande de ciel uni au-dessus des arbres).
REACH_TOP = {"sous_bois", CRITTERS}


def reach_top(s):
    """Les couches de [s] rallongées vers le haut, de leur première ligne répétée, jusqu'au haut de la plus haute bande."""
    for j, it in enumerate(s.items):
        if it[0] != "layer":
            continue
        _, im, src_row, band_y, k = it[:5]
        add = int(math.ceil(k * (band_y + EXTRA) - src_row))
        # Seulement les couches qui montent déjà au-dessus du haut de la bande de la tablette (pas le sol).
        if add <= 0 or band_y - src_row / k > 0:
            continue

        def up(v):
            out = Image.new("RGBA", (v.width, v.height + add))
            out.paste(v.crop((0, 0, v.width, 1)).resize((v.width, add), Image.NEAREST), (0, 0))
            out.paste(v, (0, add))
            out.info.update(v.info)
            return out
        opts = dict(it[7]) if len(it) > 7 and it[7] else {}
        if opts.get("variants"):
            opts["variants"] = [up(v) for v in opts["variants"]]
        s.items[j] = ("layer", up(im), src_row + add, band_y, k) + tuple(it[5:7]) + (opts,) + tuple(it[8:])


def top_sky(s):
    """La couleur du ciel uni au-dessus des couches, si la plus haute s'arrête sous le haut de la bande : celle qui domine
    leur ligne du haut, là où le ciel uni les prolonge (sa remarque du 04/12 : un ciel d'une autre couleur que le haut du
    dessin y faisait une bande). None : les couches couvrent toute la bande."""
    layers = [it for it in s.items if it[0] == "layer"]
    if not layers:
        return None
    tops = [it[3] - it[2] / it[4] for it in layers]
    top = min(tops)
    if top <= -EXTRA:
        return None
    base = tuple(s.sky) if s.sky else layers[0][1].convert("RGB").getpixel((0, 0))
    width = max(it[1].width for it in layers)
    row = Image.new("RGBA", (width, 1), base[:3] + (255,))
    for it, t in zip(layers, tops):
        if t - top > .01:
            continue
        line = it[1].convert("RGBA").crop((0, 0, it[1].width, 1))
        tiled = Image.new("RGBA", (width, 1))
        for x in range(0, width, line.width):
            tiled.paste(line, (x, 0))
        row.alpha_composite(tiled)
    counts = row.convert("RGB").getcolors(width)
    return max(counts)[1]


def kt_float(v):
    return ("%gf" % v).replace("e", "E")


def export():
    all_skins = skins()
    won = [s for s in all_skins if s.home >= 0]
    looks = []
    for s in all_skins:
        if s.key in REACH_TOP:
            reach_top(s)
        s.sky = top_sky(s) or s.sky
        parts, layers, props = [], [], []
        n = 0
        rank = {}  # item -> rang dans les éléments du décor
        for i, it in enumerate(s.items):
            if it[0] == "prop":
                rank[i] = len(rank)
        nl = 0
        for it in s.items:
            name = "sk_%s_%d" % (s.key, n)
            n += 1
            if it[0] == "layer":
                _, im, src_row, band_y, k, speed, drift = it[:7]
                opts = it[7] if len(it) > 7 else {}
                text, sky = layer_drawing(name, im, src_row, band_y, k, opts.get("variants"), s.rich)
                if s.sky is None and sky[3] > 0:
                    s.sky = sky[:3]
                parts.append(text)
                extra = ", rest = %d" % opts["rest"] if opts.get("rest") else ""
                layers.append('RpgArt.Layer("%s", %s, %s, %d%s)' % (name, kt_float(speed), kt_float(drift), k, extra))
                nl += 1
            else:
                _, frames, xs, feet, k, speed, period, fps, fly, bob = it[:10]
                w = frames[0].width
                wb = -(-w // k)
                parts.append(pxpack.encode(name, frames, w // 2, frames[0].height, limit=pxpack.MAX_COLORS))
                g = s.glows.get(id(frames[0])) or DC.GLOWS.get(id(frames[0]))
                if g:
                    GLOW_ROWS.append('"%s" to RpgArt.Companion.Glow(%d, %d, %d, 0x%06X)' % ((name,) + tuple(g)))
                # Le jeu le pose en ((at - défilement) mod période) - marge : `at` compte la marge, pour qu'il tombe à
                # sa place (sinon chaque élément glisse de sa largeur et la composition se défait).
                margin = wb + 2
                at = ", ".join(str(int(x - wb / 2) + margin) for x in xs)
                flight = ", fly = %s, bob = %s" % (kt_float(fly), kt_float(bob)) if fly else ""
                if s.train and frames is s.train["loco"]:
                    def ranks(images):
                        return ", ".join(str(next(rank[i] for i, x in enumerate(s.items) if x[0] == "prop" and x[1] is f))
                                         for f in images)
                    t = s.train
                    flight += ", train = RpgArt.Train(intArrayOf(%s), intArrayOf(%s), %d, %d, %s, %s)" % (
                        ranks(t["lead"]), ranks(t["cars"]), t["min"], t["max"], kt_float(t["pace"]), kt_float(t["pause"]))
                props.append('RpgArt.Prop(arrayOf("%s"), %d, intArrayOf(%s), %s, %d, %d, fps = %s, lift = %d, grain = %d%s)' % (
                    name, period, at, kt_float(speed), len(layers), margin, kt_float(fps if len(frames) > 1 else 0.0), BAND - feet,
                    k, flight))
        packs = "packs GandalfHardcore, Legacy Collection et craftpix « nature »" if s.craftpix else "pack GandalfHardcore et Legacy Collection"
        kb = pxpack.write("decors/skins/" + s.key, ["Décor « %s » de l'Aventure (%s)," % (s.key, packs),
                                                   "écrit par tools/pixel/convertir_gandalf_decors.py."], parts)
        print("%-16s %4d Ko  %d couches, %d éléments" % (s.key, kb, len(layers), len(props)))
        sky = "0xFF%02X%02X%02X.toInt()" % tuple(s.sky or (0, 0, 0))
        weather = {None: "RpgArt.NONE", "SNOW": "RpgArt.SNOW", "EMBERS": "RpgArt.EMBERS", "MIST": "RpgArt.MIST",
                   "FIREFLIES": "RpgArt.FIREFLIES"}[s.weather]
        # Une fonction par décor : tous dans une seule, la JVM refuserait une méthode aussi longue.
        fn = s.key.split("_")[0] + "".join(p.capitalize() for p in s.key.split("_")[1:])
        planes = ",\n            ".join(
            "RpgArt.Plane(%s, %d, arrayOf(\n                %s))" % (kt_float(speed), keep, ",\n                ".join(
                "RpgArt.Group(%d, intArrayOf(%s), intArrayOf(%s))" % (w, ", ".join(str(rank[i]) for i, _ in members),
                                                                       ", ".join(str(dx) for _, dx in members))
                for w, members in groups))
            for speed, keep, groups in s.planes)
        looks.append((s.key, fn, '    private fun %s() = RpgArt.WorldLook(\n        arrayOf(%s),\n        arrayOf(\n            %s),\n'
                      '        weather = %s, skin = "%s", sky = %s,\n        planes = arrayOf(%s))\n' % (
                          fn, ",\n            ".join(layers), ",\n            ".join(props), weather, s.key, sky,
                          ("\n            " + planes) if planes else "")))
    kt = ("package com.Atom2Universe.app.crypto.rpg.ui\n\n"
          "// Écrit par tools/pixel/convertir_gandalf_decors.py : ne pas retoucher à la main.\n\n"
          "/** Les décors à débloquer : couches et éléments de chacun, dans l'ordre où ils se dessinent (voir RpgArt.WorldLook). */\n"
          "internal object RpgSkinTables {\n"
          "    fun look(key: String): RpgArt.WorldLook? = when (key) {\n"
          + "".join('        "%s" -> %s()\n' % (key, fn) for key, fn, _ in looks)
          + "        else -> null\n    }\n\n"
          + "    /** Les lumières des éléments que l'outil sait faire luire (cristaux, champignons) : x, y du dessin, portée, couleur. */\n"
          + "    val GLOWS: Map<String, RpgArt.Companion.Glow> = mapOf(\n        " + ",\n        ".join(GLOW_ROWS) + ")\n\n"
          + "\n".join(body for _, _, body in looks) + "}\n")
    with open(os.path.join(UI, "RpgSkinTables.kt"), "w", encoding="utf-8", newline="\n") as f:
        f.write(kt)
    eng = ("package com.Atom2Universe.app.crypto.rpg.engine\n\n"
           "// Écrit par tools/pixel/convertir_gandalf_decors.py : ne pas retoucher à la main.\n\n"
           "/** Les décors à débloquer : leur clé (celle de la sauvegarde) et le monde dont ils sont le thème. */\n"
           "object RpgSkins {\n"
           "    /**\n"
           "     * Les décors de base des cinq autres mondes (Forêt, Grotte, Désert, Glace, Volcan), à la fin de [KEYS] (déclarés avant elle) : ils se\n"
           "     * gagnent aussi dans les boules, mais n'ont pas de fichier, leur dessin est celui du monde (RpgArt.WORLDS).\n"
           "     */\n"
           "    val WORLD_KEYS = arrayOf(\"monde_foret\", \"monde_grotte\", \"monde_desert\", \"monde_glace\", \"monde_volcan\")\n\n"
           "    /** Le monde dont [key] est le décor de base (1 à 5), ou -1 pour un décor à fichier. */\n"
           "    fun worldOf(key: String): Int = WORLD_KEYS.indexOf(key).let { if (it < 0) -1 else it + 1 }\n\n"
           "    val KEYS = arrayOf(" + ", ".join('"%s"' % s.key for s in won) + ", *WORLD_KEYS)\n"
           "    val HOME = intArrayOf(" + ", ".join(str(s.home) for s in won) + ", 1, 2, 3, 4, 5)\n\n"
           "    /** Le caveau du mimic (il ne se gagne pas) : composé sur [VAULT_W] pixels, calé sur le bord droit de la bande. */\n"
           "    const val VAULT = \"%s\"\n"
           "    const val VAULT_W = %d\n\n"
           "    /** L'antre, où s'ouvrent les coffres : son fichier ne porte que le dragon endormi (`<LAIR>_dragon`). */\n"
           "    const val LAIR = \"%s\"\n\n"
           "    /** La forêt mystérieuse de l'étage des critters (elle ne se gagne pas). */\n"
           "    const val CRITTERS = \"%s\"\n\n"
           "    /** Le camp de guerre de l'étage de la horde (il ne se gagne pas). */\n"
           "    const val HORDE = \"%s\"\n}\n" % (VAULT, VAULT_W, LAIR, CRITTERS, DF.HORDE))
    with open(os.path.join(ENGINE, "RpgSkins.kt"), "w", encoding="utf-8", newline="\n") as f:
        f.write(eng)
    # L'antre : le dragon endormi sur son or, la tête tournée vers le coffre (le jeu le pose sur sa couche fine).
    dragon = fig(CP2 + "Sleeping Dragon.png", 208, 128, 1, rows=4)
    # Son décor (ses demandes du 23/11), du giga pack : un vitrail d'église (056) au mur, en grand (le jeu le pose à la
    # finesse de la scène), et un sac fermé (164) au sol (sur la couche fine) ; plus de tas d'or. Dessins intacts.
    extra = [(LAIR + "_window", "056 Cozy Medieval Church Interior/spr_church_window.png", False),
             (LAIR + "_sack", "164 Treasure & Storage Pack/spr_sack_closed.png", False)]
    props = []
    for name, rel, strip in extra:
        ims = DF.giga(rel, strip=strip)
        props.append(pxpack.encode(name, ims, ims[0].width // 2, ims[0].height, limit=pxpack.MAX_COLORS))
    kb = pxpack.write("decors/skins/" + LAIR, ["Le dragon endormi de l'antre (pack GandalfHardcore, characters pack 2), son vitrail,",
                                              "son or et ses crânes (giga pack MutterPixel), écrit par tools/pixel/convertir_gandalf_decors.py."],
                      [pxpack.encode(LAIR + "_dragon", dragon, dragon[0].width // 2, dragon[0].height)] + props)
    print("%-16s %4d Ko  le dragon (%d images)" % (LAIR, kb, len(dragon)))


if __name__ == "__main__":
    export()
