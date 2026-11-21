"""Convertit les planches « Game Academie » (zombies, mechas, torche, bougie, feu de camp, maisons) en dessins texte
pour l'Aventure.

    python -I tools/rpg/convertir_academie.py "<dossier game academie>" "<dossier basic asset pack>" ["<dossier Assets du pack Legacy>"]

Écrit app/src/main/assets/rpg/pack_academie.txt, au même format que pack_sprites.txt (voir games/pixel/PxPack.kt).
Les planches sont des grilles d'images de même taille, sans cadre : la taille d'une case se trouve toute seule (la
plus fine grille dont aucun trait de coupe ne traverse un dessin), les cases vides de la fin sont jetées. Les dessins,
trop grands pour la bande de 76 lignes, sont réduits à une hauteur voulue (la même pour toutes les images d'un dessin).
Le sens (qui regarde où) et les couleurs se règlent dans RpgArt.kt, comme pour le pack Legacy Collection.
"""
import os
import sys
import numpy as np
from scipy import ndimage
from PIL import Image, ImageFilter

ACAD = sys.argv[1]
BASIC = sys.argv[2]
LEGACY = sys.argv[3] if len(sys.argv) > 3 else None
sys.argv = [sys.argv[0], ACAD]  # convertir_pack lit argv[1] au chargement ; il n'en fait rien ici
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from convertir_pack import encode, recolor, OUT  # noqa: E402

# nom, fichier dans le dossier Academie, hauteur voulue du personnage au repos (en lignes de la bande),
# et (colonnes, lignes) quand la grille ne se devine pas (un dessin qui touche le bord de sa case)
FOES = [
    ("z_grey", "zombie classique gris/Zombie Walk (1).png", 44),
    ("z_mushroom", "mushroom zombie/mushroom zombie walk.png", 46),
    ("z_spider", "spider zombie/Spider zombie Walk.png", 34),
    ("z_purple", "purple zombie/zombie walk (2).png", 46),
    ("z_hooded", "hooded scythe zombie/zombie walk (3).png", 46),
    ("z_mouse", "zombie mouse/zombie mouse walk.png", 18),
    ("z_dog", "zombie dog/Zombie dog walk.png", 30),
    ("z_twohead", "2 head zombie/2 head zombie walk.png", 52),
    ("z_big", "big zombie (brute sombre)/Big Zombie walk.png", 60),
    ("z_fat", "fat green zombie/zombie walk.png", 62),
    ("z_belly", "Pixel Art 2D big belly zombie 128x128/big belly zombie Walk.png", 56),
    ("z_warrior", "Zombie Warrior/Zombie Warrior Walk Animation.png", 44),
    ("z_redhair", "red hair zombie/red hair zombie cast.png", 46),
    ("z_hammer", "Zombie hammer boss/Zombie hammer boss_walk.png", 66),
    ("mech_poison", "snake boss/Snake boss walk.png", 50),
    ("mech_ice", "ice mech/the ice mech walk.png", 50, (3, 3)),
    ("mech_magma", "magma boss/magma boss walk.png", 50, (3, 3)),
]
# Décors animés : une case de 64 réduite de moitié.
PROPS = [
    ("prop_fire", "torch candle camp fire/camp fire.png", 26),
]
# La bougie, dans cinq cires (rouge d'origine, bleue, verte, violette, crème) : seule la cire change, pas la flamme.
CANDLES = [("red", None), ("blue", (.6, 1, 1)), ("green", (.36, 1, .95)), ("violet", (.78, 1, 1)), ("cream", (.12, .3, 1.5))]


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


FIXES = {"z_redhair": whiten_ribbons}


def sprite(name, path, target, grid=None, frames=None):
    if frames is None:
        frames, cell = cells_of(path, grid)
        print("   %s : cases %dx%d, %d images" % (name, cell[0], cell[1], len(frames)))
        if name in FIXES:
            frames = FIXES[name](frames)
    frames = quantize(shrink(frames, target))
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


def candles():
    frames, _ = cells_of(os.path.join(ACAD, "torch candle camp fire/Candle.png"))
    out = []
    for tint, how in CANDLES:
        fr = frames
        if how:
            hue, sat, val = how
            fr = [recolor(f, lambda h, s, v: (hue, s * sat, min(1, v * val)) if s > .35 and (h < .06 or h > .9) else (h, s, v)) for f in frames]
        out.append(sprite("prop_candle_" + tint, None, 30, frames=fr))
    return out


def legacy_props():
    """Du pack Legacy Collection (Day-Platformer) : le pin, deux buissons, une touffe, un bout de barrière."""
    if not LEGACY:
        return []
    ts = Image.open(os.path.join(LEGACY, "Gothicvania/Environments/Day-Platformer/PNG/tileset.png")).convert("RGBA")
    out = []
    for name, box, target in (("prop_pine", (115, 28, 172, 130), 62), ("prop_bush", (206, 30, 242, 50), 0), ("prop_bushflower", (254, 30, 290, 50), 0),
                              ("prop_tuft", (300, 34, 322, 50), 0), ("prop_fence", (334, 30, 354, 50), 0)):
        im = ts.crop(box)
        im = im.crop(im.getbbox())
        out.append((name, im, target or im.height))
    return out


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
    parts += candles()
    for name, im, target in houses() + legacy_props():
        parts.append(solid(name, im, target))
    text = HEAD + "\n".join(parts)
    with open(os.path.join(OUT, "pack_academie.txt"), "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    print("pack_academie.txt", len(parts), "dessins,", len(text) // 1024, "Ko")
