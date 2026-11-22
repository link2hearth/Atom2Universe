"""Découpe les icônes d'équipement de l'Aventure dans les planches du « basic asset pack » (Game Academie).

    python -I tools/rpg/convertir_items.py "<dossier du pack>" ["<dossier de vérification>"]

Écrit app/src/main/assets/pixel/objets/equipement.txt : tous les objets des planches d'équipement, rangés par
emplacement et par niveau (0 cuir, bois, cuivre ; 1 fer ; 2 acier, argent ; 3 chevalier ; 4 dragon). Les noms
sont item_<emplacement>_<niveau>_<k>, k = 0, 1, 2… sans trou ; k = 0 est l'icône de référence du niveau.
L'emplacement de l'amulette a deux séries : « amulet » (les pendentifs) et « book » (la planche des livres) ;
dans le jeu, une pièce sur deux de cet emplacement est un livre (RpgItem.book).
Le format est celui de games/pixel/PxPack.kt (le même que personnages/aventure_heros_et_monstres.txt, une seule image par dessin) :

    @nom 1 largeur hauteur piedX piedY largeurRepos hauteurRepos 0
    ~rrggbb rrggbb …        la palette de ce dessin, une couleur par lettre de ALPHABET
    lignes                  « hauteur » lignes ; 12a = douze pixels « a » ; le point est le vide

Les planches sont des grilles de cases de 64 pixels sur un fond gris légèrement bruité : le fond est retiré
(y compris dans les trous fermés, comme l'intérieur d'un anneau) et chaque icône est rognée sur ses pixels.
Chaque objet d'une planche a un numéro, dans l'ordre de lecture ; le rangement par niveau (NIVEAUX) se fait
avec ces numéros.

Avec un dossier de vérification, le script y écrit aussi :
    skins_<emplacement>.png  les icônes relues depuis objets/equipement.txt, agrandies 2 fois, une bande par niveau ;
                             sous chaque icône : son k, puis son numéro dans la planche ;
    inventaire_<planche>.png chaque objet de la planche encadré et numéroté (cadre de la couleur de son niveau) ;
    inventaire.txt           numéro -> rectangle de chaque objet.

Pour changer un objet de niveau : déplacer son numéro d'une liste à l'autre dans NIVEAUX, relancer.
"""
import os
import re
import sys
import unicodedata
from array import array
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.join(HERE, "..", "..")
OUT = os.path.join(REPO, "app", "src", "main", "assets", "pixel", "objets/equipement.txt")
STRINGS = os.path.join(REPO, "app", "src", "main", "res", "values-fr", "strings_rpg.xml")
ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ!#$%&()*+,-/:<=>?[]^_{|}"

CELL = 64                       # la grille des planches
FOND_MIN, FOND_MAX = 83, 102    # le gris du fond, bruit compris
FOND_ECART = 4                  # écart maximal entre rouge, vert et bleu pour compter comme gris
BRUIT = 3                       # une poche de gris qui a moins de couleurs que ça est un aplat de l'objet, pas du fond
GEANT = 80                      # plus large ou plus haut : ce n'est pas un objet (logo, bloc noir)

# Les emplacements, dans l'ordre du jeu : suffixe du nom écrit, planche (sans .png), tableau des noms français.
# Le dernier, « book », est la seconde série de l'emplacement de l'amulette.
SLOTS = [("weapon", "épée", "rpg_weapons"), ("hat", "casques", "rpg_helmets"), ("body", "armure", "rpg_armors"),
         ("boots", "bottes", "rpg_boots"), ("shield", "bouclier", "rpg_shields"), ("gloves", "gants", "rpg_gloves"),
         ("ring", "anneaux", "rpg_rings"), ("amulet", "divers", "rpg_amulets"), ("book", "livres", "rpg_books")]

# Planches dont seuls quelques objets servent : les autres numéros sont ignorés sans avertissement.
PARTIELLES = {"divers"}  # pas de planche d'amulettes : seuls les pendentifs de « divers » sont pris

# Objets écartés d'une planche d'équipement : planche -> {numéro: raison}.
ECARTES = {
    "livres": {15: "un pupitre, pas un livre"},
}

# Pour chaque emplacement, cinq listes de numéros d'objets (voir inventaire_<planche>.png) : niveau 0 (cuir,
# bois, cuivre), 1 (fer), 2 (acier, argent), 3 (chevalier : acier poli, or, blasons), 4 (dragon : rouge,
# écailles, griffes, flammes, tout ce qui est spectaculaire). Le premier numéro d'une liste est l'icône de
# référence du niveau (k = 0) ; les suivants donnent k = 1, 2…
NIVEAUX = {
    "weapon": [
        [114, 12, 14, 17, 25, 28, 31, 41, 46, 51, 67, 70, 76, 79, 89, 92, 95, 106, 109, 115, 119, 125],
        [53, 2, 8, 20, 21, 24, 33, 34, 45, 48, 50, 59, 63, 65, 72, 75, 77, 78, 84, 87, 93, 94, 100, 108, 110,
         113, 121, 123],
        [57, 1, 4, 6, 10, 32, 35, 38, 39, 44, 54, 56, 61, 62, 68, 69, 80, 81, 86, 90, 97, 102, 105, 120, 126,
         127, 128],
        [49, 7, 13, 15, 18, 22, 23, 26, 36, 60, 64, 66, 71, 74, 88, 91, 96, 99, 104, 107, 116, 117, 118, 122],
        [29, 3, 5, 9, 11, 16, 19, 27, 30, 37, 40, 42, 43, 47, 52, 55, 58, 73, 82, 83, 85, 98, 101, 103, 111,
         112, 124],
    ],
    "hat": [
        [79, 13, 16, 17, 18, 20, 36, 38, 46, 67, 71, 76, 80, 93, 95],
        [68, 15, 22, 23, 24, 30, 43, 48, 50, 54, 56, 57, 59, 61, 63, 72, 75, 78, 84, 87],
        [33, 1, 8, 9, 11, 12, 14, 34, 35, 39, 41, 49, 52, 53, 60, 62, 66, 70, 82, 91, 92],
        [45, 3, 6, 10, 27, 40, 42, 44, 47, 51, 55, 58, 73, 74, 81, 83, 85, 86, 88, 89, 94],
        [77, 2, 4, 5, 7, 19, 21, 25, 26, 28, 29, 31, 32, 37, 64, 65, 69, 90, 96],
    ],
    "body": [
        [117, 23, 48, 54, 58, 65, 66, 67, 72, 78, 79, 83, 92, 93, 96, 99, 100, 102, 107, 110, 112, 114, 116,
         120, 121, 126, 134, 137, 140, 141, 143],
        [123, 2, 4, 7, 13, 14, 16, 20, 28, 38, 39, 43, 55, 60, 68, 71, 80, 81, 89, 94, 98, 104, 106, 108, 109,
         124, 132, 135, 136, 144],
        [97, 11, 21, 33, 35, 45, 49, 52, 53, 56, 57, 59, 62, 69, 75, 76, 84, 86, 90, 91, 105, 111, 113, 125, 131],
        [95, 9, 10, 12, 22, 36, 47, 50, 51, 61, 64, 70, 74, 77, 82, 85, 87, 101, 103, 115, 118, 119, 122, 127,
         130, 133, 138, 142],
        [129, 1, 3, 5, 6, 8, 15, 17, 18, 19, 24, 25, 26, 27, 29, 30, 31, 32, 34, 37, 40, 41, 42, 44, 46, 63, 73,
         88, 128, 139],
    ],
    "boots": [
        [73, 6, 7, 10, 11, 13, 17, 19, 26, 30, 33, 36, 41, 43, 46, 48, 50, 51, 67, 74, 76, 79, 89, 91, 100, 105,
         111],
        [5, 20, 23, 29, 31, 35, 45, 56, 59, 61, 66, 71, 72, 77, 80, 83, 85, 87, 88, 92, 95, 98, 103],
        [49, 8, 9, 15, 34, 37, 38, 53, 55, 58, 64, 70, 78, 82, 86, 96, 97, 106, 110],
        [65, 3, 12, 18, 22, 24, 27, 32, 44, 47, 52, 54, 57, 60, 62, 75, 81, 84, 90, 99, 101, 108],
        [93, 1, 2, 4, 14, 16, 21, 25, 28, 39, 40, 42, 63, 68, 69, 94, 102, 104, 107, 109, 112],
    ],
    "shield": [
        [105, 9, 13, 25, 31, 33, 47, 58, 60, 61, 64, 67, 71, 74, 84, 87, 89, 90, 91, 94, 101, 108, 122, 126, 127],
        [65, 1, 4, 12, 14, 17, 19, 20, 22, 28, 32, 49, 66, 72, 73, 75, 88, 96, 97, 100, 112, 113, 114, 124, 125],
        [79, 2, 6, 7, 10, 15, 23, 24, 35, 38, 39, 42, 51, 54, 55, 59, 62, 78, 83, 95, 99, 102, 110, 116, 119],
        [37, 3, 5, 8, 11, 16, 18, 21, 26, 30, 41, 46, 50, 52, 53, 56, 57, 63, 70, 77, 93, 98, 103, 104, 109,
         115, 117],
        [29, 27, 34, 36, 40, 43, 44, 45, 48, 68, 69, 76, 80, 81, 82, 85, 86, 92, 106, 107, 111, 118, 120, 121,
         123, 128],
    ],
    "gloves": [
        [57, 14, 17, 23, 35, 53, 58, 59, 60, 62, 68, 77, 84, 89, 94, 97, 101, 104, 105, 107, 109, 112, 113, 114,
         115, 119, 120, 122, 123, 127, 129, 132, 134, 138, 144],
        [70, 3, 7, 11, 28, 41, 45, 51, 54, 55, 65, 66, 78, 80, 83, 85, 90, 93, 98, 102, 106, 116, 121, 124, 126,
         135, 136, 139, 140, 142, 143],
        [100, 2, 6, 10, 12, 13, 20, 21, 26, 27, 50, 56, 61, 69, 72, 75, 86, 91, 99, 111, 117, 118, 125, 128, 130],
        [95, 16, 19, 33, 38, 43, 64, 67, 71, 79, 81, 82, 88, 92, 96, 103, 108, 110, 131, 133, 137, 141],
        [5, 1, 4, 8, 9, 15, 18, 22, 24, 25, 29, 30, 31, 32, 34, 36, 37, 39, 40, 42, 44, 46, 47, 48, 49, 52, 63,
         73, 74, 76, 87],
    ],
    "ring": [
        [100, 7, 8, 12, 24, 28, 41, 46, 47, 48, 50, 55, 61, 68, 69, 71, 84, 85, 99, 108, 114, 115, 122, 126,
         130, 138, 142, 143],
        [39, 6, 9, 11, 17, 19, 21, 22, 31, 34, 35, 49, 51, 52, 54, 59, 65, 79, 83, 87, 88, 89, 90, 93, 103, 118,
         125, 133, 140, 144],
        [96, 5, 15, 30, 33, 36, 42, 43, 58, 64, 70, 72, 81, 94, 95, 98, 102, 106, 110, 112, 113, 116, 117, 120,
         121, 123, 131, 136, 137],
        [134, 1, 2, 3, 4, 10, 13, 14, 16, 18, 20, 23, 29, 37, 44, 45, 57, 60, 82, 97, 101, 105, 109, 124, 127,
         129, 139, 141],
        [119, 25, 26, 27, 32, 38, 40, 53, 56, 62, 63, 66, 67, 73, 74, 75, 76, 77, 78, 80, 86, 91, 92, 104, 107,
         111, 128, 132, 135],
    ],
    "amulet": [
        [113, 70],
        [53, 12],
        [173, 94],
        [73, 102, 4],
        [30, 19],
    ],
    # Les livres : 0 vieux grimoires (cuir, plantes, pages nues), 1 grimoires ferrés (fer, chaînes, poisons),
    # 2 livres des astres (bleu, lune, glace, magie), 3 bréviaires (or, blanc, ailes), 4 grimoires du dragon
    # (rouge, lave, yeux, cornes).
    "book": [
        [69, 2, 4, 7, 28, 29, 32, 42, 56, 59, 62, 67, 84, 89],
        [25, 5, 6, 14, 17, 18, 19, 20, 21, 24, 30, 31, 41, 44, 50, 52, 65, 73, 79, 81, 86, 88, 92, 95, 96],
        [54, 8, 13, 27, 43, 53, 58, 60, 63, 68, 70, 72, 77, 80, 83, 93, 94],
        [26, 1, 3, 37, 38, 39, 40, 66, 78, 82, 91],
        [64, 9, 10, 11, 12, 16, 22, 23, 33, 34, 35, 36, 45, 46, 47, 48, 49, 51, 55, 57, 61, 71, 74, 75, 76, 85,
         87, 90],
    ],
}

COULEURS = [(196, 140, 84), (120, 130, 150), (220, 228, 240), (255, 214, 64), (255, 84, 64)]  # un cadre par niveau


# ---------------------------------------------------------------------------------------------------------
# Lecture des planches.

def nfc(s):
    return unicodedata.normalize("NFC", s)


def planche(root, name):
    """Ouvre une planche par son nom sans extension (l'accent de « épée » peut être écrit de deux façons)."""
    for f in os.listdir(root):
        if nfc(os.path.splitext(f)[0]).lower() == nfc(name).lower() and f.lower().endswith(".png"):
            return Image.open(os.path.join(root, f)).convert("RGBA")
    raise FileNotFoundError(name)


def planches(root):
    return sorted(nfc(os.path.splitext(f)[0]) for f in os.listdir(root) if f.lower().endswith(".png"))


def composantes(mask, w, h, diag):
    """Les groupes de pixels voisins de mask (voisins en diagonale compris si diag) : listes d'indices."""
    seen = bytearray(w * h)
    out = []
    start = mask.find(1)
    while start >= 0:
        if not seen[start]:
            seen[start] = 1
            stack = [start]
            comp = []
            while stack:
                p = stack.pop()
                comp.append(p)
                x = p % w
                near = []
                if x > 0:
                    near.append(p - 1)
                if x < w - 1:
                    near.append(p + 1)
                if p >= w:
                    near.append(p - w)
                if p < w * (h - 1):
                    near.append(p + w)
                if diag:
                    if x > 0 and p >= w:
                        near.append(p - w - 1)
                    if x < w - 1 and p >= w:
                        near.append(p - w + 1)
                    if x > 0 and p < w * (h - 1):
                        near.append(p + w - 1)
                    if x < w - 1 and p < w * (h - 1):
                        near.append(p + w + 1)
                for q in near:
                    if mask[q] and not seen[q]:
                        seen[q] = 1
                        stack.append(q)
            out.append(comp)
        start = mask.find(1, start + 1)
    return out


def fond(im):
    """Le masque du fond : 1 pour le gris du fond et le transparent, 0 pour les objets."""
    w, h = im.size
    data = im.tobytes()
    mask = bytearray(w * h)
    for i, (r, g, b, a) in enumerate(zip(data[0::4], data[1::4], data[2::4], data[3::4])):
        if a < 128 or (min(r, g, b) >= FOND_MIN and max(r, g, b) <= FOND_MAX and max(r, g, b) - min(r, g, b) <= FOND_ECART):
            mask[i] = 1
    # Le fond est bruité (une poche de fond mêle beaucoup de gris voisins) ; un aplat gris d'un objet, lui, est
    # d'une seule couleur : une poche qui n'a pas assez de couleurs différentes reste à l'objet.
    for comp in composantes(mask, w, h, False):
        if len(comp) > 2000:
            continue  # le grand fond de la planche
        colors = set(data[4 * p:4 * p + 3] for p in comp if data[4 * p + 3] >= 128)
        if colors and len(colors) < max(BRUIT, min(len(comp), 24) // 3):
            for p in comp:
                mask[p] = 0
    # Les planches gardent quelques points noirs perdus au bord des cases : loin de tout objet, ce sont des saletés
    # (une étincelle, elle, est en couleur et reste).
    solid = bytearray(0 if m else 1 for m in mask)
    for comp in composantes(solid, w, h, True):
        if len(comp) > 3 or any(max(data[4 * p:4 * p + 3]) > 16 for p in comp):
            continue
        own = set(comp)
        alone = True
        for p in comp:
            x, y = p % w, p // w
            for qy in range(max(0, y - 2), min(h, y + 3)):
                for qx in range(max(0, x - 2), min(w, x + 3)):
                    if solid[qy * w + qx] and qy * w + qx not in own:
                        alone = False
        if alone:
            for p in comp:
                mask[p] = 1
    return mask


def objets(im, mask):
    """Les objets d'une planche, dans l'ordre de lecture : leurs rectangles (x, y, largeur, hauteur), le numéro
    étant le rang + 1, et la carte qui donne pour chaque pixel le numéro de son objet (0 : aucun)."""
    w, h = im.size
    solid = bytearray(1 if not m else 0 for m in mask)
    cells = {}
    for comp in composantes(solid, w, h, True):
        xs = [p % w for p in comp]
        ys = [p // w for p in comp]
        box = (min(xs), min(ys), max(xs) + 1, max(ys) + 1)
        if box[2] - box[0] > GEANT or box[3] - box[1] > GEANT:
            continue
        key = ((box[1] + box[3]) // 2 // CELL, (box[0] + box[2]) // 2 // CELL)
        cells.setdefault(key, []).append((box, comp))
    rects = []
    owner = array("H", bytes(2 * w * h))
    for key in sorted(cells):
        parts = cells[key]
        big = [b for b, comp in parts if len(comp) >= 8]
        if not big:
            continue  # quelques pixels perdus dans le fond
        box = [min(b[0] for b in big), min(b[1] for b in big), max(b[2] for b in big), max(b[3] for b in big)]
        core = tuple(box)
        number = len(rects) + 1
        for b, comp in parts:
            # Les miettes (étincelles) comptent si elles touchent presque l'objet.
            if len(comp) < 8 and not (b[0] >= core[0] - 3 and b[1] >= core[1] - 3 and b[2] <= core[2] + 3 and b[3] <= core[3] + 3):
                continue
            box = [min(box[0], b[0]), min(box[1], b[1]), max(box[2], b[2]), max(box[3], b[3])]
            for p in comp:
                owner[p] = number
        rects.append((box[0], box[1], box[2] - box[0], box[3] - box[1]))
    return rects, owner


def decoupe(im, owner, number, rect):
    """L'objet numéro number, sans le fond ni les pixels d'un voisin qui déborderait, rogné sur ses pixels."""
    x, y, w, h = rect
    part = im.crop((x, y, x + w, y + h))
    px = part.load()
    for j in range(h):
        for i in range(w):
            if owner[(y + j) * im.width + x + i] == number:
                px[i, j] = px[i, j][:3] + (255,)
            else:
                px[i, j] = (0, 0, 0, 0)
    return part.crop(part.getbbox())


# ---------------------------------------------------------------------------------------------------------
# Écriture et relecture du texte (reduce_colors et encode : les mêmes que dans convertir_pack.py).

def reduce_colors(frames, name):
    """Pas plus de couleurs que de lettres : les plus rares rejoignent leur voisine la plus proche."""
    count = {}
    for f in frames:
        for c, n in ((p[:3], k) for k, p in (f.getcolors(f.width * f.height) or []) if p[3] >= 128):
            count[c] = count.get(c, 0) + n
    if len(count) <= len(ALPHABET):
        return frames, list(count)
    keep = sorted(count, key=lambda c: -count[c])[:len(ALPHABET)]
    print("   %s : %d couleurs ramenées à %d" % (name, len(count), len(keep)))
    near = {c: min(keep, key=lambda q: 2 * (q[0] - c[0]) ** 2 + 4 * (q[1] - c[1]) ** 2 + 3 * (q[2] - c[2]) ** 2) for c in count}
    out = []
    for f in frames:
        f = f.copy()
        px = f.load()
        for y in range(f.height):
            for x in range(f.width):
                p = px[x, y]
                if p[3] >= 128:
                    px[x, y] = near[p[:3]] + (255,)
        out.append(f)
    return out, keep


def encode(name, frames, ax, ay, rw, rh, base=0):
    """Le texte d'un dessin : en-tête, palette, lignes."""
    frames, colors = reduce_colors(frames, name)
    letter = {c: ALPHABET[i] for i, c in enumerate(colors)}
    w, h = frames[0].size
    lines = ["@%s %d %d %d %d %d %d %d %d" % (name, len(frames), w, h, ax, ay, rw, rh, base),
             "~" + " ".join("%02x%02x%02x" % c for c in colors)]
    for f in frames:
        px = f.load()
        for y in range(h):
            row = []
            run, last = 0, None
            for x in range(w):
                p = px[x, y]
                ch = letter[p[:3]] if p[3] >= 128 else "."
                if ch == last:
                    run += 1
                else:
                    if last is not None:
                        row.append((str(run) if run > 1 else "") + last)
                    run, last = 1, ch
            row.append((str(run) if run > 1 else "") + last)
            lines.append("".join(row))
    return "\n".join(lines) + "\n"


def relire(path):
    """Relit un fichier de dessins comme le fait PxPack.kt : nom -> première image."""
    with open(path, encoding="utf-8") as f:
        lines = f.read().split("\n")
    out = {}
    for at, line in enumerate(lines):
        if not line.startswith("@"):
            continue
        head = line.split(" ")
        w, h = int(head[2]), int(head[3])
        table = {ALPHABET[k]: tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) + (255,) for k, c in enumerate(lines[at + 1][1:].split())}
        im = Image.new("RGBA", (w, h))
        px = im.load()
        for y in range(h):
            x, run = 0, 0
            for ch in lines[at + 2 + y]:
                if ch.isdigit():
                    run = run * 10 + int(ch)
                    continue
                n = run or 1
                run = 0
                if ch != ".":
                    for i in range(n):
                        px[x + i, y] = table[ch]
                x += n
        out[head[0][1:]] = im
    return out


# ---------------------------------------------------------------------------------------------------------
# Images de vérification.

def police(size):
    for name in ("segoeui.ttf", "arial.ttf", "DejaVuSans.ttf"):
        try:
            return ImageFont.truetype(name, size)
        except OSError:
            pass
    return ImageFont.load_default()


def noms_francais():
    """Les noms des modèles et des emplacements, lus dans strings_rpg.xml."""
    with open(STRINGS, encoding="utf-8") as f:
        xml = f.read()

    def table(name):
        block = re.search(r'<string-array name="%s">(.*?)</string-array>' % name, xml, re.S)
        return [t.replace("\\'", "'") for t in re.findall(r"<item>(.*?)</item>", block.group(1))] if block else []
    return {suffix: table(array) for suffix, _, array in SLOTS}, table("rpg_slots")


def planche_skins(folder, row, suffix, icons, names, slots):
    """skins_<emplacement>.png : une bande par niveau, les icônes relues depuis le texte, à l'échelle 2."""
    k, per, cw, ch, band, left = 2, 12, 136, 158, 40, 12
    levels = NIVEAUX[suffix]
    height = sum(band + ((len(numbers) + per - 1) // per) * ch for numbers in levels) + 12
    im = Image.new("RGB", (2 * left + per * cw, height), (38, 41, 52))
    d = ImageDraw.Draw(im)
    big, small = police(21), police(15)
    y0 = 6
    for level, numbers in enumerate(levels):
        model = names[suffix][level] if level < len(names[suffix]) else ""
        slot = slots[row] if row < len(slots) else suffix
        d.rectangle((left, y0 + 4, left + 8, y0 + band - 8), fill=COULEURS[level])
        d.text((left + 16, y0 + 4), "%s, niveau %d : %s  (%d dessins, item_%s_%d_0 à _%d)" % (
            slot, level, model, len(numbers), suffix, level, len(numbers) - 1), font=big, fill=(240, 220, 150))
        y0 += band
        for n, number in enumerate(numbers):
            x, y = left + (n % per) * cw, y0 + (n // per) * ch
            d.rectangle((x + 2, y, x + cw - 3, y + ch - 5), fill=(56, 60, 76))
            icon = icons.get("item_%s_%d_%d" % (suffix, level, n))
            if icon is None:
                d.text((x + 8, y + 60), "absent", font=small, fill=(255, 120, 120))
                continue
            zoom = icon.resize((icon.width * k, icon.height * k), Image.NEAREST)
            im.paste(zoom, (x + (cw - zoom.width) // 2, y + 2 + (132 - zoom.height) // 2), zoom)
            d.text((x + 8, y + 134), str(n), font=small, fill=(255, 230, 0))
            label = "n° %d" % number
            d.text((x + cw - 10 - d.textlength(label, font=small), y + 134), label, font=small, fill=(150, 156, 176))
        y0 += ((len(numbers) + per - 1) // per) * ch
    im.save(os.path.join(folder, "skins_%s.png" % suffix))


def inventaire(folder, name, im, rects, level_of):
    k = 2
    back = Image.new("RGBA", im.size, (93, 93, 93, 255))
    back.alpha_composite(im)
    view = back.convert("RGB").resize((im.width * k, im.height * k), Image.NEAREST)
    d = ImageDraw.Draw(view)
    font = police(15)
    for n, (x, y, w, h) in enumerate(rects):
        level = level_of.get(n + 1)
        color = COULEURS[level] if level is not None else (0, 255, 255)
        d.rectangle((x * k - 1, y * k - 1, (x + w) * k, (y + h) * k), outline=color, width=2 if level is not None else 1)
        text = str(n + 1)
        tx, ty = ((x + w // 2) // CELL) * CELL * k + 2, ((y + h // 2) // CELL) * CELL * k + 1
        tw = d.textlength(text, font=font)
        d.rectangle((tx - 1, ty, tx + tw + 2, ty + 17), fill=(0, 0, 0))
        d.text((tx + 1, ty - 1), text, font=font, fill=color)
    view.save(os.path.join(folder, "inventaire_%s.png" % name))


# ---------------------------------------------------------------------------------------------------------

HEAD = "; Icônes d'équipement découpées dans le « basic asset pack » (planches signées Game Academie), par\n" \
       "; tools/rpg/convertir_items.py. Noms : item_<emplacement>_<niveau>_<k>. Format : voir games/pixel/PxPack.kt.\n" \
       "; Ne pas retoucher à la main.\n\n"

if __name__ == "__main__":
    root = sys.argv[1]
    verif = sys.argv[2] if len(sys.argv) > 2 else None
    cache = {}

    def charge(name):
        name = nfc(name)
        if name not in cache:
            im = planche(root, name)
            rects, owner = objets(im, fond(im))
            cache[name] = (im, rects, owner)
        return cache[name]

    parts = []
    levels_of = {}
    for suffix, sheet, _ in SLOTS:
        im, rects, owner = charge(sheet)
        level_of = levels_of[nfc(sheet)] = {}
        for level, numbers in enumerate(NIVEAUX[suffix]):
            for k, number in enumerate(numbers):
                if number in level_of or not 1 <= number <= len(rects):
                    print("   %s : le numéro %d est en double ou n'existe pas" % (sheet, number))
                    continue
                level_of[number] = level
                icon = decoupe(im, owner, number, rects[number - 1])
                parts.append(encode("item_%s_%d_%d" % (suffix, level, k), [icon], icon.width // 2, icon.height, icon.width, icon.height))
        left = [n for n in range(1, len(rects) + 1) if n not in level_of and n not in ECARTES.get(nfc(sheet), {})]
        if left and nfc(sheet) not in PARTIELLES:
            print("   %s : objets sans niveau : %s" % (sheet, left))
        print("%-7s %-9s %s = %d dessins" % (suffix, sheet, " + ".join(str(len(n)) for n in NIVEAUX[suffix]),
                                             sum(len(n) for n in NIVEAUX[suffix])))
    text = HEAD + "\n".join(parts)
    with open(OUT, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    print("objets/equipement.txt", len(parts), "icônes,", len(text) // 1024, "Ko")

    if verif:
        os.makedirs(verif, exist_ok=True)
        icons = relire(OUT)
        names, slots = noms_francais()
        for row, (suffix, _, _) in enumerate(SLOTS):
            planche_skins(verif, row, suffix, icons, names, slots)
        listing = []
        for name in planches(root):
            im, rects, owner = charge(name)
            inventaire(verif, name, im, rects, levels_of.get(name, {}))
            sizes = sorted(max(w, h) for _, _, w, h in rects)
            listing.append("%s : %d objets, plus grand côté de %d à %d (médiane %d)" % (
                name, len(sizes), sizes[0], sizes[-1], sizes[len(sizes) // 2]))
            for n, (x, y, w, h) in enumerate(rects):
                listing.append("    %3d   %d, %d, %d, %d" % (n + 1, x, y, w, h))
        with open(os.path.join(verif, "inventaire.txt"), "w", encoding="utf-8", newline="\n") as f:
            f.write("\n".join(listing) + "\n")
        print("vérification :", verif)
