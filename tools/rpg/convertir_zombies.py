"""Convertit toutes les planches des zombies « Game Academie » en dessins texte pour l'Aventure.

    python -I tools/rpg/convertir_zombies.py "<dossier game academie>" ["<dossier où poser les planches de contrôle>"]

Écrit app/src/main/assets/pixel/personnages/zombies.txt (format : games/pixel/PxPack.kt). Chaque zombie y a toutes ses
animations : `z_<nom>_idle`, `_walk`, `_attack`, `_death`… (voir ZOMBIES). Pour un même zombie, toutes partagent
la même réduction, la même palette, le même point des pieds et la même taille au repos : le jeu passe de l'une à
l'autre sans que le personnage saute ni change de couleur.

Les planches d'un même zombie n'ont pas toutes des cases de la même taille : elles sont recalées sur la planche
de marche d'après leur première image, où il se tient debout (même boîte que le repos).
Ce que le pack ne donne pas est fabriqué ici : la marche et le repos de la rousse, sa mort et celle du chef.
Les rôles (qui regarde où, quelle animation pour quoi, l'image où le coup porte) se règlent dans RpgArt.kt.
"""
import math
import os
import sys
import numpy as np
from PIL import Image, ImageEnhance, ImageFilter

ACAD = sys.argv[1]
SHOW = sys.argv[2] if len(sys.argv) > 2 else None
sys.argv = [sys.argv[0], ACAD, ""]  # convertir_academie et convertir_pack lisent argv au chargement
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from convertir_academie import average, cells_of, palette_of, snap, whiten_ribbons  # noqa: E402
from convertir_pack import encode, OUT  # noqa: E402

# Marge ajoutée autour de la case de référence : les autres planches y sont recalées sans rien perdre.
PAD = 128
# Couleurs : celles du corps (tirées de la marche, comme avant) et celles des effets (flammes, sorts, explosion).
BODY, EXTRA = 24, 12

# nom, dossier, finesse de sa couche (pixels du dessin par pixel de la bande, 1 à 4 : la même que son `fine` dans
# RpgArt.ZOMBIES), hauteur voulue au repos en lignes de la bande (None : le dessin d'origine reste intact, sa hauteur
# vient de la finesse ; sinon il est réduit, ou un peu agrandi, pour l'atteindre), planche de référence, puis les
# planches : (animation, fichier [, (colonnes, lignes) quand la grille ne se devine pas]).
# Revu le 30/11/2026 (« refais la conversion avec plus de détails ») : intact partout où une finesse tombe à peu près
# juste ; réduits seulement la souris et la rousse (planches plus fines que la finesse 4), le gris et le guerrier
# (intacts, ils grandiraient d'un cinquième) ; la brute un peu agrandie pour rester la plus haute après le gros.
ZOMBIES = [
    ("mouse", "zombie mouse", 4, 18, "walk", [
        ("idle", "zombie mouse idle.png"), ("walk", "zombie mouse walk.png"),
        ("attack", "zombie mouse attack.png"), ("death", "zombie mouse dead.png")]),
    ("dog", "zombie dog", 3, None, "walk", [
        ("walk", "Zombie dog walk.png"), ("run", "Zombie dog run.png"), ("attack", "Zombie dog attack.png"),
        ("death", "Zombie Dog Die.png"), ("burn", "Zombie Dog burned.png")]),
    ("grey", "zombie classique gris", 2, 44, "walk", [
        ("idle", "Zombie-idle.png"), ("walk", "Zombie Walk (1).png"), ("attack", "Zombie attack (1).png"),
        ("death", "Zombie dead.png"), ("burn", "zombie burn and die (1).png")]),
    ("spider", "spider zombie", 2, None, "walk", [
        ("idle", "Spider zombie idle.png"), ("walk", "Spider zombie Walk.png"), ("attack", "Spider zombie attack.png"),
        ("burn", "Spider zombie burn and die.png", (3, 3))]),
    ("mushroom", "mushroom zombie", 2, None, "walk", [
        ("idle", "mushroom zombie idle.png"), ("walk", "mushroom zombie walk.png"),
        ("attack", "mushroom zombie spit attack.png"), ("boom", "mushroom zombie explosion attack.png", (4, 4)),
        ("burn", "mushroom zombie burn and die.png")]),
    ("purple", "purple zombie", 2, None, "walk", [
        ("idle", "Zombie Idle (1).png"), ("walk", "zombie walk (2).png"), ("attack", "attack 1.png"),
        ("burn", "burn and die (1).png")]),
    ("warrior", "Zombie Warrior", 2, 44, "walk", [
        ("idle", "Zombie Warrior Idle Animation.png"), ("walk", "Zombie Warrior Walk Animation.png"),
        ("attack", "Zombie Warrior Attack Animation.png"), ("death", "Zombie Warrior Death Animation.png")]),
    ("redhair", "red hair zombie", 4, 46, "cast", [
        ("cast", "red hair zombie cast.png"), ("attack", "red hair zombie attack.png")]),
    ("hooded", "hooded scythe zombie", 2, None, "walk", [
        ("idle", "zombie idle (2).png"), ("walk", "zombie walk (3).png"), ("attack", "zombie attack (2).png"),
        ("burn", "Zombie burn and die (2).png")]),
    ("twohead", "2 head zombie", 2, None, "walk", [
        ("idle", "2 head zombie idle 1.png"), ("idle2", "2 head zombie idle 2.png"), ("walk", "2 head zombie walk.png"),
        ("attack", "2 head zombie attack 1.png"), ("attack2", "2 head zombie punch.png"),
        ("burn", "2 head zombie burn and die.png")]),
    ("belly", "Pixel Art 2D big belly zombie 128x128", 2, None, "walk", [
        ("idle", "big belly zombie idle.png"), ("walk", "big belly zombie Walk.png"),
        ("attack", "big belly zombie attack.png"), ("death", "big belly zombie die.png"), ("burn", "Zombie burning.png"),
        ("turn", "big belly human zombie transformation.png"), ("human", "Big belly human idle.png")]),
    ("big", "big zombie (brute sombre)", 2, 60, "walk", [
        ("idle", "Big Zombie Idle.png"), ("walk", "Big Zombie walk.png"), ("attack", "zombie attack 1.png"),
        ("attack2", "Zombie attack 2.png"), ("burn", "Zombie Burn and die.png")]),
    ("fat", "fat green zombie", 2, None, "walk", [
        ("idle", "Zombie Idle.png"), ("walk", "zombie walk.png"), ("attack", "Zombie Attack.png"),
        ("burn", "burn and die.png")]),
    ("hammer", "Zombie hammer boss", 3, None, "walk", [
        ("idle", "Zombie hammer boss_idle.png"), ("walk", "Zombie hammer boss_walk.png"),
        ("attack", "Zombie hammer boss_attack.png")]),
]


def box_of(im):
    a = np.array(im)[:, :, 3] > 40
    ys, xs = np.where(a)
    return int(xs.min()), int(ys.min()), int(xs.max()) + 1, int(ys.max()) + 1


def align(sheets, ref):
    """Le décalage de chaque planche vers les coordonnées de la planche de référence. Même taille de case : aucun.
    Sinon la première image (debout) est posée sur une première image déjà calée de même taille, pieds sur pieds."""
    cell = sheets[ref][1]
    shift = {n: (0, 0) for n, (fr, c) in sheets.items() if c == cell}
    stand = [box_of(sheets[n][0][0]) for n in shift]
    todo = [n for n in sheets if n not in shift]
    while todo:
        moved = False
        for n in list(todo):
            fr, c = sheets[n]
            # Une planche de même taille de case qu'une planche déjà calée prend son décalage.
            twin = next((m for m in shift if sheets[m][1] == c and shift[m] != (0, 0)), None)
            b = box_of(fr[0])
            if twin:
                shift[n] = shift[twin]
            else:
                like = [s for s in stand if abs((s[2] - s[0]) - (b[2] - b[0])) <= 1 and abs((s[3] - s[1]) - (b[3] - b[1])) <= 1]
                if not like:
                    continue
                s = like[0]
                shift[n] = (s[0] - b[0], s[3] - b[3])
            dx, dy = shift[n]
            stand.append((b[0] + dx, b[1] + dy, b[2] + dx, b[3] + dy))
            todo.remove(n)
            moved = True
        if not moved:
            raise SystemExit("planches impossibles à recaler : %s" % todo)
    return shift


def canvas(frame, cell, shift):
    out = Image.new("RGBA", (cell[0] + 2 * PAD, cell[1] + 2 * PAD))
    out.alpha_composite(frame, (PAD + shift[0], PAD + shift[1]))
    return out


# ---- Ce que le pack ne donne pas.

def split_legs(m, hip, bot):
    """La colonne qui sépare les deux jambes : la moins remplie du milieu, dans le bas des jambes."""
    rows = m[hip + (bot - hip) * 2 // 5:bot]
    cols = np.where(m[hip:bot].any(axis=0))[0]
    x0, x1 = cols.min(), cols.max() + 1
    lo, hi = x0 + (x1 - x0) * 3 // 10, x0 + (x1 - x0) * 7 // 10
    fill = rows[:, lo:hi].sum(axis=0)
    best = np.where(fill == fill.min())[0]
    return lo + int(best[len(best) // 2])


def shamble(frame, n=8, swing=20, lift=14, hip_at=.5):
    """Une marche tirée d'une image debout : chaque jambe pend de la hanche, avance levée et recule posée ; le buste
    suit, un peu plus bas quand les jambes sont écartées. Raide : c'est une morte-vivante."""
    a = np.array(frame)
    m = a[:, :, 3] > 40
    x0, top, x1, bot = box_of(frame)
    hip = top + int((bot - top) * hip_at)
    cut = split_legs(m, hip, bot)
    span = bot - hip
    out = []
    for i in range(n):
        ph = 2 * math.pi * i / n
        img = np.zeros_like(a)
        legs = []
        for side, lo, hi in ((0, 0, cut), (1, cut, a.shape[1])):
            p = ph + side * math.pi
            legs.append((math.sin(p) * swing, max(0.0, math.cos(p)) * lift, lo, hi))
        # La jambe qui recule passe derrière l'autre.
        for s, up, lo, hi in sorted(legs, key=lambda t: t[0]):
            for y in range(hip, bot):
                src = hip + (y - hip) * span / (span - up)
                if src >= bot:
                    continue
                row = a[int(src), lo:hi]
                dx = int(round(s * (y - hip) / span))
                xs = np.arange(lo, hi) + dx
                ok = (row[:, 3] > 40) & (xs >= 0) & (xs < a.shape[1])
                img[y, xs[ok]] = row[ok]
        dip = int(round(2 * abs(math.sin(ph))))
        body = a[:hip]
        keep = body[:, :, 3] > 40
        img[dip:hip + dip][keep] = body[keep]
        out.append(Image.fromarray(img, "RGBA"))
    return out


def crumble(frame, n=12, block=4, seed=5):
    """Une mort sans planche : le corps noircit, puis tombe en cendres du haut vers le bas, une braise sur le front."""
    a = np.array(frame).astype(np.float32)
    m = a[:, :, 3] > 40
    x0, top, x1, bot = box_of(frame)
    h, w = m.shape
    rng = np.random.default_rng(seed)
    cells = rng.random((h // block + 1, w // block + 1))
    noise = np.kron(cells, np.ones((block, block)))[:h, :w]
    order = (np.arange(h)[:, None] - top) / (bot - top) * .8 + noise * .35
    ash, ember, glow, dust = np.array([50, 44, 52]), np.array([255, 150, 50]), np.array([255, 232, 150]), (128, 120, 126, 255)
    falls = [(int(by), int(bx)) for by, bx in zip(*np.where(cells < .09))
             if by * block < h and bx * block < w and m[by * block, bx * block]]
    out = [frame]
    for i in range(1, n):
        p = (i - 2) / (n - 3) * 1.25
        img = a.copy()
        dark = min(1.0, i / 3) * .78
        img[:, :, :3] = img[:, :, :3] * (1 - dark) + ash * dark
        if i >= 2:
            img[m & (order >= p) & (order < p + .08), :3] = ember
            img[m & (order >= p) & (order < p + .03), :3] = glow
            img[order < p, 3] = 0
            for by, bx in falls:
                y, x = by * block, bx * block
                age = (p - order[y, x]) / (1.25 / (n - 3))
                if 0 < age <= 4:
                    yy = int(y + block * 1.5 * age * age)
                    if yy + block <= bot:
                        img[yy:yy + block, x:x + block] = dust
        out.append(Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), "RGBA"))
    return out


def made(name, sheets):
    """Les animations fabriquées de ce zombie, dans les coordonnées de sa planche de référence."""
    if name == "redhair":
        stand = sheets["attack"][0]
        # Les trois premières images de son coup la montrent debout, qui respire : c'est son repos, en aller-retour.
        return {"idle": [stand[0], stand[1], stand[2], stand[1]], "walk": shamble(stand[0]), "death": crumble(stand[0], block=6)}
    if name == "hammer":
        return {"death": crumble(sheets["idle"][0][0], n=14, block=3)}
    return {}


# ---- Réduction : la même pour toutes les images d'un zombie.

def palette(ref, others):
    """Les couleurs du corps, tirées de la planche de référence, puis celles qu'elles rendent mal ailleurs (flammes, sorts)."""
    base = palette_of(ref, BODY)
    px = np.concatenate([np.array(f)[np.array(f)[:, :, 3] >= 200][:, :3] for f in others] or [np.zeros((0, 3), np.uint8)])
    if len(px) > 300000:
        px = px[:: len(px) // 300000 + 1]
    if not len(px):
        return base
    d = ((px[:, None, :].astype(np.int32) - base[None, :, :]) ** 2 * np.array([2, 4, 3])).sum(axis=2).min(axis=1)
    far = px[d > 1500]
    if len(far) < 40:
        return base
    q = Image.fromarray(far.reshape(1, -1, 3)).quantize(colors=EXTRA, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE)
    return np.concatenate([base, np.array(q.getpalette()[:3 * EXTRA], dtype=np.int32).reshape(-1, 3)])


def reduce(frame, k, pal, edge=.35):
    """Comme convertir_academie.fine : moyenne, un peu de contraste, la palette, le bord de la silhouette assombri."""
    color, alpha = average(frame, k)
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
    return Image.fromarray(a, "RGBA")


def intact(frame):
    """L'image d'origine, pixel pour pixel : seule la transparence est tranchée (pleine ou vide)."""
    a = np.array(frame)
    m = a[:, :, 3] >= 128
    a[m, 3] = 255
    a[~m] = 0
    return Image.fromarray(a, "RGBA")


def zombie(name, folder, grain, target, ref, files):
    sheets = {}
    for anim, f, *grid in files:
        fr, cell = cells_of(os.path.join(ACAD, folder, f), *grid)
        if anim == "cast":
            fr = whiten_ribbons(fr)
        sheets[anim] = (fr, cell)
    shift = align(sheets, ref)
    cell = sheets[ref][1]
    full = {n: [canvas(f, cell, shift[n]) for f in fr] for n, (fr, c) in sheets.items()}
    # Les animations fabriquées partent d'images déjà recalées.
    for n, fr in made(name, {k: (v, cell) for k, v in full.items()}).items():
        full[n] = fr
    first = box_of(sheets[ref][0][0])
    if target is None:
        small = {n: [intact(f) for f in fr] for n, fr in full.items()}
        k = 1.0
    else:
        k = grain * target / (first[3] - first[1])
        pal = palette(sheets[ref][0], [f for n, fr in full.items() if n != ref for f in fr])
        small = {n: [reduce(f, k, pal) for f in fr] for n, fr in full.items()}
    print("   finesse %d, échelle %.2f, %d lignes à l'écran" % (grain, k, round((first[3] - first[1]) * k / grain)))
    # Au repos : la première image du repos (la référence pour qui n'en a pas).
    rest = small["idle" if "idle" in small else ref][0].getbbox()
    parts, shown = [], {}
    for n in sorted(small, key=lambda s: ORDER.index(s)):
        fr = small[n]
        bb = [f.getbbox() for f in fr if f.getbbox()]
        box = (min(b[0] for b in bb), min(b[1] for b in bb), max(b[2] for b in bb), max(b[3] for b in bb))
        crop = [f.crop(box) for f in fr]
        ax, ay = (rest[0] + rest[2]) // 2 - box[0], rest[3] - box[1]
        parts.append(encode("z_%s_%s" % (name, n), crop, ax, ay, rest[2] - rest[0], rest[3] - rest[1]))
        # Jusqu'où va chaque image du côté où il regarde (à droite dans les planches) : pour choisir l'image du coup.
        reach = [(f.getbbox()[2] - (rest[0] + rest[2]) // 2) if f.getbbox() else 0 for f in fr]
        print("   z_%s_%-8s %2d images %3dx%-3d décalage %-10s portée %s" % (name, n, len(fr), crop[0].width, crop[0].height, shift.get(n, "fabriquée"), reach))
        shown[n] = (crop, ax, ay)
    if SHOW:
        sheet_of(name, shown, rest[3] - rest[1])
    return parts


ORDER = ["idle", "idle2", "walk", "run", "attack", "attack2", "cast", "boom", "death", "burn", "turn", "human"]


def sheet_of(name, shown, rest_h, zoom=3):
    """Planche de contrôle : une ligne par animation, les images retournées (le zombie regarde à gauche, comme en jeu),
    toutes posées sur la même ligne de sol."""
    rows = []
    for n in ORDER:
        if n not in shown:
            continue
        crop, ax, ay = shown[n]
        w, h = crop[0].size
        up = max(ay, rest_h) + 4
        row = Image.new("RGBA", (len(crop) * (w + 3) + 3, up + (h - ay) + 4), (58, 74, 66, 255))
        for i, f in enumerate(crop):
            row.alpha_composite(f.transpose(Image.FLIP_LEFT_RIGHT), (3 + i * (w + 3), up - ay))
        rows.append((n, row))
    W = max(r.width for _, r in rows)
    out = Image.new("RGBA", (W, sum(r.height + 2 for _, r in rows)), (30, 36, 34, 255))
    y = 0
    for n, r in rows:
        out.paste(r, (0, y))
        y += r.height + 2
    out = out.resize((out.width * zoom, out.height * zoom), Image.NEAREST)
    out.save(os.path.join(SHOW, "z_%s.png" % name))


HEAD = "; Tous les dessins des zombies de l'étage des zombies, tirés des planches « Game Academie » et convertis par\n" \
       "; tools/rpg/convertir_zombies.py. Format : voir games/pixel/PxPack.kt.\n\n"

if __name__ == "__main__":
    only = os.environ.get("ZOMBIE")
    parts = []
    for name, folder, grain, target, ref, files in ZOMBIES:
        if only and name not in only.split(","):
            continue
        print(name)
        parts += zombie(name, folder, grain, target, ref, files)
    text = HEAD + "\n".join(parts)
    if only:
        print("essai (%s) : rien n'est écrit, %d Ko" % (only, len(text) // 1024))
    else:
        with open(os.path.join(OUT, "personnages/zombies.txt"), "w", encoding="utf-8", newline="\n") as f:
            f.write(text)
        print("personnages/zombies.txt", len(parts), "dessins,", len(text) // 1024, "Ko")
