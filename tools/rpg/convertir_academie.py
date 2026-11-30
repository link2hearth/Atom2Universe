"""Convertit les planches « Game Academie » (zombies, mechas, torche, bougie, feu de camp, maisons) en dessins texte
pour l'Aventure.

    python -I tools/rpg/convertir_academie.py "<dossier game academie>" "<dossier basic asset pack>" ["<dossier Assets du pack Legacy>"]

Écrit app/src/main/assets/pixel/personnages/academie.txt, au même format que personnages/aventure_heros_et_monstres.txt (voir games/pixel/PxPack.kt).
Les planches sont des grilles d'images de même taille, sans cadre : la taille d'une case se trouve toute seule (la
plus fine grille dont aucun trait de coupe ne traverse un dessin), les cases vides de la fin sont jetées. Les dessins,
trop grands pour la bande de 76 lignes, sont réduits à une hauteur voulue (la même pour toutes les images d'un dessin).
Le sens (qui regarde où) et les couleurs se règlent dans RpgArt.kt, comme pour le pack Legacy Collection.
"""
import os
import sys
import numpy as np
from scipy import ndimage
from PIL import Image, ImageDraw, ImageEnhance, ImageFilter

ACAD = sys.argv[1]
BASIC = sys.argv[2]
LEGACY = sys.argv[3] if len(sys.argv) > 3 else None
sys.argv = [sys.argv[0], ACAD]  # convertir_pack lit argv[1] au chargement ; il n'en fait rien ici
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from convertir_pack import encode, strip, OUT
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "pixel"))
import pxpack  # noqa: E402  # noqa: E402

# Combien de fois plus fins que la bande sont les zombies (voir fine).
FINE = 2

# nom, fichier dans le dossier Academie, hauteur voulue du personnage au repos (en lignes de la bande),
# et (colonnes, lignes) quand la grille ne se devine pas (un dessin qui touche le bord de sa case)
# Les zombies ne sont plus ici : toutes leurs animations sont faites par convertir_zombies.py (personnages/zombies.txt).
# Les trois mechas (serpent, glace, magma) ne sont plus écrits : rien ne les montrait (retirés le 30/11/2026).
FOES = []
# Décors animés : une case de 64 réduite de moitié. Le feu n'est plus montré, mais convertir_feux.py y prend ses bûches.
PROPS = [
    ("prop_fire", "torch candle camp fire/camp fire.png", 26),
]
# La bougie, dans cinq cires (rouge d'origine, bleue, verte, violette, crème) : seule la cire change, pas la flamme.


def occupied(alpha):
    """Colonnes et lignes où quelque chose est dessiné."""
    return alpha.any(axis=0), alpha.any(axis=1)


def best_cells(alpha, size, axis_occ):
    """Le plus grand nombre de cases (donc la plus petite case) dont aucune coupe ne traverse un dessin."""
    for n in range(24, 0, -1):
        if size % n:
            continue
        cell = size // n
        if all(not axis_occ[k * cell] and not axis_occ[k * cell - 1] for k in range(1, n)):
            return n
    return 1


def cells_of(path, grid=None):
    """Les images d'une planche en grille, dans l'ordre de lecture, sans les cases vides de la fin."""
    im = Image.open(path).convert("RGBA")
    alpha = np.array(im)[:, :, 3] > 40
    cols, rows = occupied(alpha)
    nx, ny = grid or (best_cells(alpha, im.width, cols), best_cells(alpha, im.height, rows))
    cw, ch = im.width // nx, im.height // ny
    out = [im.crop((x * cw, y * ch, (x + 1) * cw, (y + 1) * ch)) for y in range(ny) for x in range(nx)]
    while out and out[-1].getbbox() is None:
        out.pop()
    return out, (cw, ch)


def shrink(frames, target):
    """Réduit toutes les images dans la même proportion, pour que la première ait la hauteur voulue."""
    first = frames[0].getbbox()
    k = target / (first[3] - first[1])
    if k >= 1:
        return frames
    # Les marges du dessin ne comptent pas : on rogne d'abord, sur la boîte commune de toutes les images.
    return [sharp(f, k) for f in frames]


def bleed(arr):
    """Les pixels transparents prennent la couleur de leurs voisins pleins : sans cela, leur noir se mêle aux bords
    (les effets blancs, un sort, une flamme, viraient au noir en se réduisant)."""
    rgb = arr[:, :, :3].astype(np.float32)
    got = (arr[:, :, 3] > 0).astype(np.float32)
    for _ in range(4):
        num = np.stack([ndimage.uniform_filter(rgb[:, :, c] * got, 3) for c in range(3)], axis=2)
        den = ndimage.uniform_filter(got, 3)[:, :, None]
        fill = num / np.maximum(den, 1e-6)
        new = (got == 0) & (den[:, :, 0] > 0)
        rgb[new] = fill[new]
        got = np.maximum(got, new.astype(np.float32))
    return rgb


def sharp(f, k):
    """Réduit l'image de [k] sans mélanger de noir aux bords, puis renforce un peu les contours (essayé : la couleur
    dominante par empreinte, trop sombre et crénelée ; la réduction seule, trop molle)."""
    w, h = max(1, round(f.width * k)), max(1, round(f.height * k))
    a = np.array(f)
    color = Image.fromarray(np.clip(bleed(a), 0, 255).astype(np.uint8), "RGB").resize((w, h), Image.LANCZOS)
    color = color.filter(ImageFilter.UnsharpMask(radius=0.8, percent=150, threshold=0))
    alpha = f.getchannel("A").resize((w, h), Image.LANCZOS)
    out = color.convert("RGBA")
    out.putalpha(alpha)
    return out


def quantize(frames, n=40):
    """Pas plus de n couleurs pour tout le dessin : coupe médiane sur les pixels pleins, chaque pixel prend la plus proche."""
    arr = [np.array(f) for f in frames]
    solid_px = np.concatenate([a[a[:, :, 3] >= 128][:, :3] for a in arr])
    if len(np.unique(solid_px, axis=0)) <= n:
        return frames
    q = Image.fromarray(solid_px.reshape(1, -1, 3).astype(np.uint8)).quantize(colors=n, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE)
    pal = np.array(q.getpalette()[:3 * n], dtype=np.int32).reshape(-1, 3)
    out = []
    for a in arr:
        a = a.copy()
        m = a[:, :, 3] >= 128
        px = a[m][:, :3].astype(np.int32)
        d = ((px[:, None, :] - pal[None, :, :]) ** 2 * np.array([2, 4, 3])).sum(axis=2)
        a[m, :3] = pal[d.argmin(axis=1)]
        a[~m] = 0
        out.append(Image.fromarray(a.astype(np.uint8), "RGBA"))
    return out


def whiten_ribbons(frames):
    """La zombie rousse : les rubans de son sort sont bleu nuit dans la planche, et passent devant son visage ; ils
    deviennent blancs, comme le reste de l'effet."""
    out = []
    for f in frames:
        a = np.array(f)
        r, g, b = (a[:, :, c].astype(int) for c in range(3))
        dark_blue = (a[:, :, 3] > 0) & (b >= r + 35) & (b >= g + 20) & (np.maximum(np.maximum(r, g), b) < 150)
        a[dark_blue, :3] = (236, 244, 255)
        out.append(Image.fromarray(a, "RGBA"))
    return out


FIXES = {}  # whiten_ribbons sert à convertir_zombies.py


def palette_of(frames, n):
    """Les n couleurs qui résument le mieux les pixels pleins de ces images."""
    px = np.concatenate([np.array(f)[np.array(f)[:, :, 3] >= 200][:, :3] for f in frames])
    q = Image.fromarray(px.reshape(1, -1, 3)).quantize(colors=n, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE)
    return np.array(q.getpalette()[:3 * n], dtype=np.int32).reshape(-1, 3)


def snap(im, pal):
    """Chaque pixel plein prend la couleur la plus proche de la palette ; les autres deviennent vides."""
    a = np.array(im)
    m = a[:, :, 3] >= 128
    px = a[m][:, :3].astype(np.int32)
    d = ((px[:, None, :] - pal[None, :, :]) ** 2 * np.array([2, 4, 3])).sum(axis=2)
    a[m, :3] = pal[d.argmin(axis=1)]
    a[~m] = 0
    a[m, 3] = 255
    return Image.fromarray(a, "RGBA")


def average(f, k):
    """Réduit par moyenne, sans mêler le noir des pixels vides aux bords."""
    w, h = max(1, round(f.width * k)), max(1, round(f.height * k))
    color = Image.fromarray(np.clip(bleed(np.array(f)), 0, 255).astype(np.uint8), "RGB").resize((w, h), Image.BOX)
    return color, f.getchannel("A").resize((w, h), Image.BOX)


def fine(frames, target, colors=24, edge=.35):
    """Les zombies : leurs planches sont trop détaillées pour tenir dans les pixels de la bande (réduits à 44 lignes,
    ce n'est plus que de la bouillie). Ils sont donc gardés deux fois plus fins que le reste, et le jeu les dessine
    sur une couche à part, en demi-pixels (RpgScene.fine). Réduction par moyenne, un peu de contraste, peu de
    couleurs (les mêmes pour toutes les images), et le bord de la silhouette assombri pour qu'elle se détache."""
    first = frames[0].getbbox()
    k = FINE * target / (first[3] - first[1])
    pal = palette_of(frames, colors)
    out = []
    for f in frames:
        color, alpha = average(f, k)
        color = color.filter(ImageFilter.UnsharpMask(radius=1.2, percent=70, threshold=2))
        im = ImageEnhance.Contrast(color).enhance(1.12).convert("RGBA")
        im.putalpha(alpha)
        a = np.array(snap(im, pal))
        m = a[:, :, 3] > 0
        p = np.pad(m, 1)
        rim = m & ~(p[:-2, 1:-1] & p[2:, 1:-1] & p[1:-1, :-2] & p[1:-1, 2:])
        rgb = a[:, :, :3].astype(np.float32)
        rgb[rim] = rgb[rim] * (1 - edge) + np.array([18, 16, 22]) * edge
        a[:, :, :3] = rgb.astype(np.uint8)
        out.append(Image.fromarray(a, "RGBA"))
    return out


def at_night(im, tint):
    """Un élément de décor intact, assombri et bleui par la nuit."""
    a = np.array(solidify(im.crop(im.getbbox()))).astype(np.float32)
    a[:, :, :3] *= np.array(tint)
    out = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGBA")
    return out.crop(out.getbbox())


def sprite(name, path, target, grid=None, frames=None, intact=False):
    if frames is None:
        frames, cell = cells_of(path, grid)
        print("   %s : cases %dx%d, %d images" % (name, cell[0], cell[1], len(frames)))
        if name in FIXES:
            frames = FIXES[name](frames)
    if intact:
        frames = [solidify(f) for f in frames]
    else:
        frames = fine(frames, target) if name.startswith("z_") else quantize(shrink(frames, target))
    cw, ch = frames[0].size
    bb = [f.getbbox() for f in frames if f.getbbox()]
    box = (min(b[0] for b in bb), min(b[1] for b in bb), max(b[2] for b in bb), max(b[3] for b in bb))
    rest = frames[0].getbbox() or box
    crop = [f.crop(box) for f in frames]
    ax = (rest[0] + rest[2]) // 2 - box[0]
    ay = rest[3] - box[1]
    return encode(name, crop, ax, ay, rest[2] - rest[0], rest[3] - rest[1])


# ---- Les maisons du « basic asset pack » (QVg+jM.png) : trois séries de couleurs, côte à côte (violet, gris, rouge).
# Coordonnées de la série violette ; les autres sont décalées de 320 colonnes.
SERIES = (0, 320, 672)


def piece(kit, dx, box):
    x0, y0, x1, y1 = box
    return kit.crop((x0 + dx, y0, x1 + dx, y1))


def cut(im, y0, y1):
    """Retire les lignes y0 à y1 : une bande de tuiles qui se répète, la maison devient moins haute."""
    out = Image.new("RGBA", (im.width, im.height - (y1 - y0)))
    out.alpha_composite(im.crop((0, 0, im.width, y0)), (0, 0))
    out.alpha_composite(im.crop((0, y1, im.width, im.height)), (0, y0))
    return out


def stack(parts, width):
    """Pose les morceaux les uns sous les autres, centrés."""
    h = sum(p.height for p in parts)
    out = Image.new("RGBA", (width, h))
    y = 0
    for p in parts:
        out.alpha_composite(p, ((width - p.width) // 2, y))
        y += p.height
    return out


def houses():
    kit = Image.open(os.path.join(BASIC, "QVg+jM.png")).convert("RGBA")
    out = []
    for i, dx in enumerate(SERIES):
        # Maison de face : le toit à pignon, le mur de crépi à fenêtres, le rez-de-chaussée de bois avec sa porte.
        gable = cut(piece(kit, dx, (77, 438, 243, 640)), 77, 127)
        wall = piece(kit, dx, (83, 672, 237, 744))
        door = piece(kit, dx, (137, 767, 291, 812))
        out.append(("house_a%d" % i, stack([gable, wall.crop((0, 36, 154, 72)), door], 166), 48))
    return out


def solidify(im):
    """L'image telle quelle, seule la transparence tranchée (pleine ou vide)."""
    a = np.array(im.convert("RGBA"))
    m = a[:, :, 3] >= 128
    a[m, 3] = 255
    a[~m] = 0
    return Image.fromarray(a, "RGBA")


def candles(name="prop_candle"):
    """La bougie, rouge comme dans le pack, et ses zones : ses autres couleurs sont faites par le jeu, qui ne repeint
    que la zone 1, la cire (RpgArt.wax, PxPack.zoned). La flamme et la mèche n'ont pas de zone : elles ne changent pas.
    Dessin intact (30/11/2026) : sa taille vient de la finesse où le jeu la pose (2 à la Prairie, 4 au cimetière)."""
    frames, _ = cells_of(os.path.join(ACAD, "torch candle camp fire/Candle.png"))
    text = sprite(name, None, 0, frames=frames, intact=True)
    # Le Flipper la pose sur son écran sans finesse : il garde l'ancienne bougie réduite (30 lignes), à son nom.
    small = sprite("fl_candle", None, 30, frames=frames)
    return [text, pxpack.zones(text, wax_zone), small]


def wax_zone(im, x, y):
    """1 pour la cire. La flamme est tout ce qui dépasse en haut : les lignes étroites (huit pixels au plus) avant
    la première ligne large, celle du haut de la cire."""
    for row in range(y + 1):
        if sum(1 for i in range(im.width) if im.getpixel((i, row))[3]) > 8:
            return 1
    return 0


def legacy_props():
    """Du pack Legacy Collection (Day-Platformer) : deux buissons, une touffe, un bout de barrière (le pin, que rien
    ne montrait, n'est plus écrit depuis le 30/11/2026)."""
    if not LEGACY:
        return []
    ts = Image.open(os.path.join(LEGACY, "Gothicvania/Environments/Day-Platformer/PNG/tileset.png")).convert("RGBA")
    out = []
    for name, box, target in (("prop_bush", (206, 30, 242, 50), 0), ("prop_bushflower", (254, 30, 290, 50), 0),
                              ("prop_tuft", (300, 34, 322, 50), 0), ("prop_fence", (334, 30, 354, 50), 0)):
        im = ts.crop(box)
        im = im.crop(im.getbbox())
        out.append((name, im, target or im.height))
    return out


# ---- Le cimetière de l'étage des zombies : la ville de nuit du pack Legacy, des ruines, des arbres morts, et des tombes
# dessinées ici (aucun pack n'en a).
DARK, STONE, LIGHT, MOSS, CUT = (48, 56, 70), (104, 116, 126), (160, 174, 172), (58, 96, 72), (66, 76, 90)
TOMBS = ["cross", "stele", "arch", "obelisk", "celtic", "broken", "slab", "leaning"]


def tomb(name):
    """Une forme pleine, puis la lumière à gauche et en haut, l'ombre à droite et en bas, une gravure, de la mousse au pied."""
    w, h = 20, 26
    m = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(m)
    cut = []
    if name == "cross":
        d.rectangle((8, 3, 11, 23), fill=255)
        d.rectangle((4, 8, 15, 11), fill=255)
        d.rectangle((5, 23, 14, 25), fill=255)
    elif name in ("stele", "leaning"):
        d.ellipse((4, 6, 15, 17), fill=255)
        d.rectangle((4, 12, 15, 25), fill=255)
        d.rectangle((3, 24, 16, 25), fill=255)
        cut = [(9, 11, 10, 16), (7, 13, 12, 13), (7, 19, 12, 19), (7, 21, 11, 21)]
    elif name == "arch":
        d.polygon([(4, 25), (4, 12), (9, 4), (10, 4), (15, 12), (15, 25)], fill=255)
        cut = [(8, 12, 11, 12), (7, 15, 12, 15), (7, 18, 12, 18), (8, 21, 11, 21)]
    elif name == "obelisk":
        d.polygon([(7, 22), (8, 4), (9, 1), (10, 1), (11, 4), (12, 22)], fill=255)
        d.rectangle((5, 22, 14, 23), fill=255)
        d.rectangle((4, 24, 15, 25), fill=255)
        cut = [(9, 8, 10, 8), (9, 11, 10, 11), (9, 14, 10, 14)]
    elif name == "celtic":
        d.rectangle((8, 2, 11, 23), fill=255)
        d.rectangle((3, 7, 16, 10), fill=255)
        d.ellipse((5, 4, 14, 13), outline=255, width=2)
        d.rectangle((5, 23, 14, 25), fill=255)
    elif name == "broken":
        d.polygon([(4, 25), (4, 13), (8, 15), (11, 11), (15, 16), (15, 25)], fill=255)
        d.rectangle((16, 23, 19, 25), fill=255)
        d.rectangle((0, 24, 2, 25), fill=255)
        cut = [(7, 19, 12, 19), (7, 22, 11, 22)]
    elif name == "slab":
        d.rectangle((1, 22, 18, 25), fill=255)
        d.rectangle((2, 21, 17, 21), fill=255)
        d.ellipse((6, 13, 13, 20), fill=255)
        d.rectangle((6, 17, 13, 22), fill=255)
        cut = [(9, 16, 10, 19), (8, 17, 11, 17)]
    if name == "leaning":
        m = m.rotate(-13, resample=Image.NEAREST, center=(10, 25))
        cut = []
    a = np.array(m) > 0
    p = np.pad(a, 1)
    out = np.zeros((h, w, 4), np.uint8)
    out[a] = STONE + (255,)
    out[a & (~p[1:-1, :-2] | ~p[:-2, 1:-1])] = LIGHT + (255,)
    out[a & (~p[1:-1, 2:] | ~p[2:, 1:-1])] = DARK + (255,)
    for x0, y0, x1, y1 in cut:
        out[y0:y1 + 1, x0:x1 + 1] = CUT + (255,)
    for x in range(w):
        if a[h - 1, x] and (x * 7 + len(name)) % 3:
            out[h - 1, x] = MOSS + (255,)
            if a[h - 2, x] and x % 2:
                out[h - 2, x] = MOSS + (255,)
    im = Image.fromarray(out, "RGBA")
    return im.crop(im.getbbox())


def moon():
    im = Image.new("RGBA", (19, 19))
    d = ImageDraw.Draw(im)
    d.ellipse((0, 0, 18, 18), fill=(74, 110, 108, 255))
    d.ellipse((2, 2, 16, 16), fill=(214, 226, 190, 255))
    for x, y, r in ((6, 7, 2), (11, 12, 1), (12, 6, 1)):
        d.ellipse((x - r, y - r, x + r, y + r), fill=(170, 190, 160, 255))
    return im


def graveyard():
    """Les bandes (textes) et les éléments posés (nom, image) du cimetière. Les bandes sont calées comme celles de convertir_pack."""
    if not LEGACY:
        return [], []
    env = os.path.join(LEGACY, "Gothicvania", "Environments")

    def img(*rel):
        return Image.open(os.path.join(env, *rel)).convert("RGBA")
    night = ("night-town-background-files", "layers")
    town = img(*night, "night-town-background-town.png")
    poles = img(*night, "night-town-background-far-buildings.png")
    strips = [strip("g_sky", img(*night, "night-town-background-sky.png"), 110),
              strip("g_clouds", img(*night, "night-town-background-clouds.png"), 30),
              strip("g_mountains", img(*night, "night-town-background-mountains-lights.png"), 85, 22),
              strip("g_forest", img(*night, "night-town-background-forest.png"), 5, 36)]
    tiles = img("Gothic-Horror-Files", "PNG", "layers", "tiles.png")
    arch = img("HauntedForest", "Layers", "back-tileset.png").crop((40, 16, 200, 160))
    heads = img("HauntedForest", "Layers", "Props", "pillars.png")
    haze, near = (.5, .62, .7), (.8, .86, .9)
    # Tour, crypte, arbres et têtes : intacts depuis le 30/11/2026, seulement teintés par la nuit. Le jeu les pose à
    # la finesse qui leur rend à peu près leur ancienne taille (RpgArt.GRAVEYARD : 3, têtes 2).
    props = [("g_town", town.crop(town.getbbox())), ("g_poles", poles.crop(poles.getbbox())),
             ("g_tower", at_night(tiles.crop((785, 0, 1040, 176)), haze)),
             ("g_crypt", at_night(arch, (.45, .6, .72))),
             ("g_tree1", at_night(img("HauntedForest", "Layers", "Props", "tree.png"), haze)),
             ("g_tree2", at_night(img("HauntedForest", "Layers", "Props", "tree-2.png"), (.42, .5, .6))),
             ("g_head1", at_night(heads.crop((0, 0, 34, 48)), near)), ("g_head2", at_night(heads.crop((92, 0, 128, 48)), near)),
             ("g_moon", moon())]
    props += [("g_tomb%d" % i, tomb(n)) for i, n in enumerate(TOMBS)]
    return strips, props


def solid(name, im, target):
    k = target / im.height
    im = im.resize((max(1, round(im.width * k)), target), Image.LANCZOS)
    im = quantize([im.crop(im.getbbox())])[0]
    return encode(name, [im], im.width // 2, im.height, im.width, im.height)


HEAD = "; Dessins tirés des planches « Game Academie » (zombies, mechas, torche, bougie, feu de camp, maisons), licence à confirmer,\n" \
       "; convertis par tools/rpg/convertir_academie.py. Format : voir games/pixel/PxPack.kt.\n\n"

if __name__ == "__main__":
    parts = []
    for name, rel, target, *grid in FOES + PROPS:
        parts.append(sprite(name, os.path.join(ACAD, rel), target, *grid))
    parts += candles()  # la même au cimetière, à une finesse plus fine
    # houses() n'est plus écrit : le hameau de la Prairie vient de dessiner_village.py.
    for name, im, target in legacy_props():
        parts.append(solid(name, im, target))
    strips, props = graveyard()
    parts += strips
    for name, im in props:
        parts.append(encode(name, [im], im.width // 2, im.height, im.width, im.height))
    text = HEAD + "\n".join(parts)
    with open(os.path.join(OUT, "personnages/academie.txt"), "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    print("personnages/academie.txt", len(parts), "dessins,", len(text) // 1024, "Ko")
