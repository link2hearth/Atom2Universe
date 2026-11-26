"""Les vaisseaux voxel (MagicaVoxel, .vox) de la collection « Voxel » de Space Fight, dessinés en pixels.

    python -I tools/spacefight/convertir_voxels.py <dossier des .vox> [--planche <image.png>] [--ecrire]

Chaque vaisseau est vu de dessus, un peu penché vers nous (TANGAGE), sous ROULIS angles de roulis : du virage à droite
le plus fort au virage à gauche le plus fort, à plat au milieu. Une lumière fixe à l'écran éclaire les faces ; un contour
sombre d'un pixel cerne le tout, comme les autres dessins du jeu.

Le cockpit (POINT, ou le centre du vaisseau) tombe exactement au milieu de chaque image : le jeu pose ce milieu sur
le point de touche, et le vaisseau pivote autour de lui.

À côté des dessins, une carte de zones (même format que vaisseaux_zones.txt) :
    1  la coque : le groupe de couleurs qui couvre le plus de surface, teint par la livrée ;
    3  les feux : les couleurs vives et claires (réacteurs, hublots), jamais teintes ;
    4  la structure et le contour ;
    5  le liseré : un second groupe de couleur franche, s'il y en a un ;
    6  un réacteur : le jeu y accroche une flamme (un pixel du bas du dessin, sous chaque groupe de feux arrière).

Sans --ecrire, l'outil ne fait que la planche de contrôle (les roulis de chaque vaisseau, le point de touche en rouge,
les flammes en jaune). Avec --ecrire, il écrit app/src/main/assets/pixel/vaisseaux/voxels.txt et voxels_zones.txt.
"""
import colorsys
import math
import os
import struct
import sys

from PIL import Image

RACINE = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(RACINE, "app", "src", "main", "assets", "pixel", "vaisseaux")
ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ!#$%&()*+,-/:<=>?[]^_{|}"

# L'ordre du hangar, du moins cher au plus cher, et le nom de chaque dessin dans le jeu.
VAISSEAUX = [
    ("MicroRecon", "vox_microrecon"), ("InterstellarRunner", "vox_runner"), ("Transtellar", "vox_transtellar"),
    ("GalactixRacer", "vox_racer"), ("CamoStellarJet", "vox_camo"), ("InfraredFurtive", "vox_furtive"),
    ("StarMarineTrooper", "vox_trooper"), ("UltravioletIntruder", "vox_intruder"), ("MeteorSlicer", "vox_slicer"),
    ("Warship", "vox_warship"), ("DualStriker", "vox_striker"), ("RedFighter", "vox_redfighter"),
]

TAILLE = 46          # la plus grande dimension vue de dessus, en pixels (les coques du pack font 42 × 47)
TANGAGE = 30         # degrés : on voit un peu l'arrière du vaisseau
ROULIS = 7           # images de roulis, impair : la troisième est à plat
ROULIS_MAX = 35      # degrés au plus fort du virage
CONTOUR = (18, 20, 34)

# Par vaisseau : roulis plus doux (une lame haute qui montrerait tout son flanc), couleurs repeintes (pas de rouge
# qu'on prendrait pour le point de touche), point de touche placé à la main (en cubes du modèle retourné, nez vers +y).
ROULIS_DOUX = {"MeteorSlicer": 12}
REPEINTS = {
    "MeteorSlicer": {"450000": "1d3b24", "5d0a0a": "2b5233", "ff3200": "4fd05a", "ff0000": "2fa846"},
}
POINT = {}


def lire_vox(path):
    d = open(path, "rb").read()
    assert d[:4] == b"VOX ", path
    size = vox = pal = None

    def chunks(start, end):
        j = start
        while j < end:
            cid = d[j:j + 4]
            n, m = struct.unpack("<ii", d[j + 4:j + 12])
            yield cid, j + 12, n, m
            j += 12 + n + m

    for cid, p, n, m in chunks(8, len(d)):
        if cid != b"MAIN":
            continue
        for c2, p2, n2, _ in chunks(p + n, p + n + m):
            if c2 == b"SIZE" and size is None:
                size = struct.unpack("<3i", d[p2:p2 + 12])
            elif c2 == b"XYZI" and vox is None:
                k = struct.unpack("<i", d[p2:p2 + 4])[0]
                vox = [tuple(d[p2 + 4 + 4 * q:p2 + 8 + 4 * q]) for q in range(k)]
            elif c2 == b"RGBA":
                pal = ["%02x%02x%02x" % tuple(d[p2 + 4 * q:p2 + 4 * q + 3]) for q in range(256)]
    return size, vox, pal


def hsv(hex6):
    r, g, b = (int(hex6[i:i + 2], 16) / 255 for i in (0, 2, 4))
    h, s, v = colorsys.rgb_to_hsv(r, g, b)
    return h * 360, s, v


def feu(hex6):
    _, s, v = hsv(hex6)
    return v >= .8 and s >= .55


class Vaisseau:
    def __init__(self, path, nom):
        (sx, sy, sz), vox, pal = lire_vox(path)
        repeint = REPEINTS.get(nom, {})
        # Retourné d'un demi-tour autour de la verticale : le nez vers +y (le haut de l'écran), sans effet miroir.
        self.grid = {}
        for x, y, z, c in vox:
            self.grid[(sx - 1 - x, sy - 1 - y, z)] = repeint.get(pal[c - 1], pal[c - 1])
        self.sx, self.sy, self.sz = sx, sy, sz
        self.scale = TAILLE / max(sx, sy)
        if nom in POINT:
            self.p = POINT[nom]
        else:
            n = len(self.grid)
            self.p = (sx / 2, sum(k[1] + .5 for k in self.grid) / n, sum(k[2] + .5 for k in self.grid) / n)
        self.max_roll = ROULIS_DOUX.get(nom, ROULIS_MAX)

    @staticmethod
    def vers_objet(v, r, p):
        """Un vecteur de l'écran (x à droite, y en haut, z vers nous) dans le repère du vaisseau."""
        x, y, z = v
        y, z = y * math.cos(p) + z * math.sin(p), -y * math.sin(p) + z * math.cos(p)
        x, z = x * math.cos(r) - z * math.sin(r), x * math.sin(r) + z * math.cos(r)
        return x, y, z

    @staticmethod
    def vers_ecran(v, r, p):
        x, y, z = v
        x, z = x * math.cos(r) + z * math.sin(r), -x * math.sin(r) + z * math.cos(r)
        y, z = y * math.cos(p) - z * math.sin(p), y * math.sin(p) + z * math.cos(p)
        return x, y, z

    def rendu(self, roll_deg, n):
        """L'image n × n, le point de touche au milieu (entre les pixels n/2 - 1 et n/2) : [[(couleur, lumière)…]]."""
        r = math.radians(roll_deg); p = math.radians(TANGAGE)
        sx, sy, sz = self.sx, self.sy, self.sz
        d = self.vers_objet((0, 0, -1), r, p)
        lumiere = (-.45, .55, .7); ln = math.sqrt(sum(a * a for a in lumiere))
        lw = self.vers_objet(tuple(a / ln for a in lumiere), r, p)
        far = max(sx, sy, sz) * 2
        out = [[None] * n for _ in range(n)]
        dx, dy, dz = d
        ddx = abs(1 / dx) if abs(dx) > 1e-9 else 1e9
        ddy = abs(1 / dy) if abs(dy) > 1e-9 else 1e9
        ddz = abs(1 / dz) if abs(dz) > 1e-9 else 1e9
        stx = 1 if dx > 0 else -1; sty = 1 if dy > 0 else -1; stz = 1 if dz > 0 else -1
        for j in range(n):
            for i in range(n):
                ux = (i + .5 - n / 2) / self.scale; uy = -(j + .5 - n / 2) / self.scale
                o = self.vers_objet((ux, uy, far), r, p)
                ox, oy, oz = o[0] + self.p[0], o[1] + self.p[1], o[2] + self.p[2]
                tmin, tmax = 0.0, 1e9
                ok = True
                for o_, d_, hi in ((ox, dx, sx), (oy, dy, sy), (oz, dz, sz)):
                    if abs(d_) < 1e-9:
                        if o_ < 0 or o_ > hi:
                            ok = False
                    else:
                        t1, t2 = (0 - o_) / d_, (hi - o_) / d_
                        tmin = max(tmin, min(t1, t2)); tmax = min(tmax, max(t1, t2))
                if not ok or tmin > tmax:
                    continue
                t = tmin + 1e-4
                x, y, z = ox + dx * t, oy + dy * t, oz + dz * t
                ix, iy, iz = int(math.floor(x)), int(math.floor(y)), int(math.floor(z))

                def suivant(pos, d_, k):
                    if abs(d_) < 1e-9:
                        return 1e9
                    return t + ((k + 1 if d_ > 0 else k) - pos) / d_

                tx, ty, tz = suivant(x, dx, ix), suivant(y, dy, iy), suivant(z, dz, iz)
                normale = (0, 0, 1)
                touche = None
                while 0 <= ix < sx and 0 <= iy < sy and 0 <= iz < sz:
                    c = self.grid.get((ix, iy, iz))
                    if c is not None:
                        touche = c
                        break
                    if tx <= ty and tx <= tz:
                        ix += stx; tx += ddx; normale = (-stx, 0, 0)
                    elif ty <= tz:
                        iy += sty; ty += ddy; normale = (0, -sty, 0)
                    else:
                        iz += stz; tz += ddz; normale = (0, 0, -stz)
                if touche is None:
                    continue
                k = sum(a * b for a, b in zip(normale, lw))
                lum = round((.55 + .6 * max(0.0, k)) * 10) / 10
                if feu(touche):
                    lum = max(lum, 1.0)
                out[j][i] = (touche, lum)
        return out


def teinte(hex6, lum):
    r, g, b = (int(hex6[i:i + 2], 16) for i in (0, 2, 4))
    return "%02x%02x%02x" % (min(255, int(r * lum)), min(255, int(g * lum)), min(255, int(b * lum)))


def zones_couleurs(images):
    """La zone de chaque couleur du modèle, d'après la surface qu'elle couvre (sur toutes les images de roulis)."""
    aire = {}
    for img in images:
        for row in img:
            for cell in row:
                if cell:
                    aire[cell[0]] = aire.get(cell[0], 0) + 1
    zone = {}
    groupes = []
    for c in sorted(aire, key=lambda c: -aire[c]):
        if feu(c):
            zone[c] = 3
            continue
        h, s, v = hsv(c)
        for g in groupes:
            gh, gs, gv = g["hsv"]
            gris = s < .2 and gs < .2
            if (gris and abs(v - gv) < .18) or (not gris and s >= .2 and gs >= .2 and min(abs(h - gh), 360 - abs(h - gh)) < 30):
                g["cols"].append(c); g["n"] += aire[c]
                break
        else:
            groupes.append({"hsv": (h, s, v), "cols": [c], "n": aire[c]})
    groupes.sort(key=lambda g: -g["n"])
    total = sum(aire.values())
    liseré = None
    for g in groupes[1:]:
        if g["hsv"][1] >= .3 and g["n"] >= total * .03 and \
                (groupes[0]["hsv"][1] < .2 or min(abs(g["hsv"][0] - groupes[0]["hsv"][0]), 360 - abs(g["hsv"][0] - groupes[0]["hsv"][0])) >= 30):
            liseré = g
            break
    for g in groupes:
        for c in g["cols"]:
            zone[c] = 1 if g is groupes[0] else 5 if g is liseré else 4
    return zone


def reacteurs(v):
    """Les groupes de feux à l'arrière du vaisseau : un point (x, y, z) au bout de chacun, quatre au plus."""
    ys = [k[1] for k in v.grid]
    y0, y1 = min(ys), max(ys)
    xs = [k[0] for k in v.grid]
    mx, lx = (min(xs) + max(xs) + 1) / 2, max(xs) + 1 - min(xs)
    # Les feux du bout des ailes ne sont pas des réacteurs : seulement ceux des 70 % du milieu.
    arriere = [k for k, c in v.grid.items() if feu(c) and k[1] <= y0 + .35 * (y1 - y0) and abs(k[0] + .5 - mx) <= .35 * lx]
    if not arriere:
        return []
    arriere.sort()
    groupes = [[arriere[0]]]
    for k in arriere[1:]:
        if k[0] - groupes[-1][-1][0] > 2:
            groupes.append([k])
        else:
            groupes[-1].append(k)
    groupes.sort(key=lambda g: -len(g))
    groupes = groupes[:4]
    return [(sum(k[0] + .5 for k in g) / len(g), min(k[1] for k in g), sum(k[2] + .5 for k in g) / len(g)) for g in groupes]


def fabrique(path, nom):
    v = Vaisseau(path, nom)
    n = int(max(v.sx, v.sy, v.sz) * 1.5 * v.scale) // 2 * 2 + 8
    rolls = [v.max_roll * (2 * k / (ROULIS - 1) - 1) for k in range(ROULIS)]
    images = [v.rendu(a, n) for a in rolls]
    zone = zones_couleurs(images)
    # Les couleurs finales et les zones, pixel par pixel ; le contour autour.
    frames, zframes = [], []
    for img in images:
        col = [[teinte(*c) if c else None for c in row] for row in img]
        zon = [[zone[c[0]] if c else 0 for c in row] for row in img]
        for j in range(n):
            for i in range(n):
                if img[j][i] is None and any(0 <= i + a < n and 0 <= j + b < n and img[j + b][i + a] is not None
                                             for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    col[j][i] = "%02x%02x%02x" % CONTOUR; zon[j][i] = 4
        frames.append(col); zframes.append(zon)
    # Les flammes : sous chaque réacteur, le pixel le plus bas de sa colonne.
    for a, col, zon in zip(rolls, frames, zframes):
        for q in reacteurs(v):
            s = v.vers_ecran((q[0] - v.p[0], q[1] - v.p[1], q[2] - v.p[2]), math.radians(a), math.radians(TANGAGE))
            i = int(n / 2 + s[0] * v.scale)
            if 0 <= i < n:
                bas = [j for j in range(n) if col[j][i] is not None]
                if bas:
                    zon[bas[-1]][i] = 6
    # Un même cadre pour toutes les images, le point de touche au milieu.
    xs = [i for f in frames for row in f for i, c in enumerate(row) if c]
    ys = [j for f in frames for j, row in enumerate(f) if any(row)]
    hx = max(n // 2 - min(xs), max(xs) + 1 - n // 2)
    hy = max(n // 2 - min(ys), max(ys) + 1 - n // 2)
    cut = lambda f: [row[n // 2 - hx:n // 2 + hx] for row in f[n // 2 - hy:n // 2 + hy]]
    return [cut(f) for f in frames], [cut(z) for z in zframes]


def encode(nom, frames, palette=None):
    """Plusieurs images au format de PxPack (une palette pour toutes ; « ~~ » au-delà de l'alphabet)."""
    h = len(frames[0]); w = len(frames[0][0])
    if palette is None:
        palette = []
        for f in frames:
            for row in f:
                for c in row:
                    if c is not None and c not in palette:
                        palette.append(c)
    assert len(palette) <= 255, (nom, len(palette))
    paires = len(palette) > len(ALPHABET)
    L = len(ALPHABET)

    def lettre(c):
        k = palette.index(c) + 1
        return ALPHABET[(k - 1) // L] + ALPHABET[(k - 1) % L] if paires else ALPHABET[k - 1]

    lines = [f"@{nom} {len(frames)} {w} {h} {w // 2} {h // 2} {w} {h} 0", ("~~" if paires else "~") + " ".join(palette)]
    for f in frames:
        for row in f:
            out, run, prev = [], 0, "-"
            for c in row:
                if c == prev:
                    run += 1
                    continue
                if prev != "-":
                    out.append((str(run) if run > 1 else "") + ("." if prev is None else lettre(prev)))
                prev, run = c, 1
            out.append((str(run) if run > 1 else "") + ("." if prev is None else lettre(prev)))
            lines.append("".join(out))
    return lines


def planche(fait, out):
    cw = max(len(f[0][0]) for f, _ in fait.values()) + 6
    ch = max(len(f[0]) for f, _ in fait.values()) + 6
    sheet = Image.new("RGBA", (cw * ROULIS, ch * len(fait)), (14, 16, 32, 255))
    px = sheet.load()
    for r, (nom, (frames, zframes)) in enumerate(fait.items()):
        for k, (f, z) in enumerate(zip(frames, zframes)):
            h = len(f); w = len(f[0])
            ox = k * cw + (cw - w) // 2; oy = r * ch + (ch - h) // 2
            for j in range(h):
                for i in range(w):
                    if f[j][i]:
                        px[ox + i, oy + j] = tuple(int(f[j][i][q:q + 2], 16) for q in (0, 2, 4)) + (255,)
                    if z[j][i] == 6:
                        for b in range(1, 5):
                            px[ox + i, oy + j + b] = (255, 220, 60, 255)
            for a, b in ((0, 0), (-1, 0), (0, -1), (-1, -1)):
                px[ox + w // 2 + a, oy + h // 2 + b] = (255, 40, 60, 255)
    sheet.resize((sheet.width * 3, sheet.height * 3), Image.NEAREST).save(out)
    print(out)


def main():
    src = sys.argv[1]
    fait = {}
    for fichier, nom in VAISSEAUX:
        frames, zframes = fabrique(os.path.join(src, fichier + ".vox"), fichier)
        fait[nom] = (frames, zframes)
        print(nom, len(frames[0][0]), "x", len(frames[0]))
    if "--planche" in sys.argv:
        planche(fait, sys.argv[sys.argv.index("--planche") + 1])
    if "--ecrire" in sys.argv:
        head = ["; Vaisseaux voxel de la collection « Voxel » (MagicaVoxel), dessinés par tools/spacefight/convertir_voxels.py.",
                f"; {ROULIS} images par vaisseau : du virage à droite au virage à gauche, à plat au milieu.", ""]
        body, zbody = [], []
        for nom, (frames, zframes) in fait.items():
            body += encode(nom, frames) + [""]
            zbody += encode(nom + "_zones", [[[None if c == 0 else "%06x" % c for c in row] for row in z] for z in zframes],
                            ["%06x" % k for k in range(1, 7)]) + [""]
        open(os.path.join(ASSETS, "voxels.txt"), "w", encoding="utf-8", newline="\n").write("\n".join(head + body))
        open(os.path.join(ASSETS, "voxels_zones.txt"), "w", encoding="utf-8", newline="\n").write("\n".join(head + zbody))
        print("écrit :", os.path.join(ASSETS, "voxels.txt"))


if __name__ == "__main__":
    main()
