"""Les vaisseaux du pack « Pixel Spaceships for SHMUP » (dylestorm, livingtheindie.com ; pack payé, modifiable) pour
Space Fight, découpés en zones de couleur comme les personnages de l'Aventure.

    python -I tools/spacefight/convertir_shmup.py <dossier du pack> <dossier des planches> [--zones] [--ecrire]

Chaque vaisseau garde ses vraies couleurs. À côté, une carte de zones dit quel pixel est quoi :
    a  la coque, à la couleur de la famille (bleu, rouge, violet…) : c'est elle qu'on teint ;
    b  la verrière ;
    c  les feux et réacteurs (les oranges et jaunes communs à tout le pack) ;
    d  la structure (gris, blanc, noir) ;
    e  le liseré, une seconde couleur vive quand il y en a une (rose sur un bleu, par exemple).

Les zones se décident couleur par couleur (un vaisseau n'en a qu'une vingtaine), d'après leur teinte : voir `zone_of`.
Quand la règle se trompe, on corrige dans CORRECTIONS, sans rien redessiner :
    "blue_01": {"20c6f6": "b"}          cette couleur de ce vaisseau passe dans la zone b ;
    "red_02": {(10, 4, 14, 9): "b"}     ce rectangle (x0, y0, x1, y1, bords compris) passe dans la zone b.

Sans --ecrire, l'outil ne fait que les planches de contrôle : pour chaque vaisseau, son dessin puis des exemples de
skins (SKINS). Avec --zones, la carte des zones s'y ajoute en aplats (a rouge, b cyan, c orange, d gris, e vert) : elle
sert à vérifier le découpage, ce n'est pas une couleur du jeu. Avec --ecrire, il écrit aussi
app/src/main/assets/pixel/vaisseaux/vaisseaux.txt (dessins) et vaisseaux/vaisseaux_zones.txt (zones), au format de PxPack.kt.
"""
import colorsys
import glob
import os
import sys

from PIL import Image, ImageDraw

RACINE = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(RACINE, "app", "src", "main", "assets", "pixel")
ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ!#$%&()*+,-/:<=>?[]^_{|}"

# Les verrières du pack : toujours ces cyans, quelle que soit la famille.
VERRIERE = {"2ce8f5", "76f6ff", "41c2f6", "29aee6", "1a93b9", "156e8a", "124e89"}
# Les feux et réacteurs : ces couleurs-là, communes à toutes les familles (la coque orange a les siennes).
FEUX = {"feae34", "f77622", "fee761", "b74c06", "793810", "69310f", "be4a2f", "fd9000"}

# Corrections à la main, vaisseau par vaisseau (voir plus haut).
CORRECTIONS = {
}

ZONE_COLORS = {"a": (230, 60, 70), "b": (60, 220, 240), "c": (250, 160, 40), "d": (120, 125, 140), "e": (90, 210, 90)}


def hsv(hex6):
    r, g, b = (int(hex6[i:i + 2], 16) / 255 for i in (0, 2, 4))
    h, s, v = colorsys.rgb_to_hsv(r, g, b)
    return h * 360, s, v


def zone_of(hex6):
    """La zone d'une couleur, sans regarder où elle est : None pour une couleur vive à départager (a ou e)."""
    if hex6 in VERRIERE:
        return "b"
    h, s, v = hsv(hex6)
    if v < .2 or s < .16 or (s < .5 and 200 <= h <= 265):
        return "d"
    if hex6 in FEUX:
        return "c"
    return None


def hue_gap(a, b):
    d = abs(a - b) % 360
    return min(d, 360 - d)


def zones(name, im):
    """La carte des zones d'une image : une lettre par pixel ('.' pour le vide)."""
    px = im.load()
    w, h = im.size
    counts = {}
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            if a > 0:
                k = f"{r:02x}{g:02x}{b:02x}"
                counts[k] = counts.get(k, 0) + 1
    by_colour = {k: zone_of(k) for k in counts}
    # Les couleurs vives restantes, groupées par teinte : le groupe le plus étendu est la coque, les autres le liseré.
    vivid = sorted((k for k, z in by_colour.items() if z is None), key=lambda k: -counts[k])
    groups = []
    for k in vivid:
        hk = hsv(k)[0]
        for g in groups:
            if hue_gap(hk, g["h"]) < 32:
                g["cols"].append(k); g["n"] += counts[k]
                break
        else:
            groups.append({"h": hk, "cols": [k], "n": counts[k]})
    groups.sort(key=lambda g: -g["n"])
    for i, g in enumerate(groups):
        for k in g["cols"]:
            by_colour[k] = "a" if i == 0 else "e"
    fix = CORRECTIONS.get(name, {})
    for key, z in fix.items():
        if isinstance(key, str):
            by_colour[key] = z
    grid = [["." for _ in range(w)] for _ in range(h)]
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            if a > 0:
                grid[y][x] = by_colour[f"{r:02x}{g:02x}{b:02x}"]
    for key, z in fix.items():
        if isinstance(key, tuple):
            x0, y0, x1, y1 = key
            for y in range(y0, y1 + 1):
                for x in range(x0, x1 + 1):
                    if grid[y][x] != ".":
                        grid[y][x] = z
    return grid


def tint(im, grid, skin):
    """Un skin : chaque zone de [skin] ({"a": (teinte, saturation ×, clarté ×), …}) prend sa nouvelle teinte, en gardant
    les écarts de teinte du dessin, et sa saturation et sa clarté multipliées. Les ombres et reflets restent ceux du pack."""
    import math
    px = im.load()
    w, h = im.size
    out = im.copy(); o = out.load()
    for zone, (hue, sm, vm) in skin.items():
        cells = [(x, y) for y in range(h) for x in range(w) if grid[y][x] == zone]
        if not cells:
            continue
        hs = [colorsys.rgb_to_hsv(*(c / 255 for c in px[x, y][:3])) for x, y in cells]
        # La teinte moyenne de la zone (moyenne circulaire pondérée par la saturation).
        sx = sum(math.cos(c[0] * 2 * math.pi) * c[1] for c in hs); sy = sum(math.sin(c[0] * 2 * math.pi) * c[1] for c in hs)
        base = math.degrees(math.atan2(sy, sx)) % 360
        for (x, y), (hh, sat, val) in zip(cells, hs):
            nh = ((hh * 360 - base + hue) % 360) / 360
            rr, gg, bb = colorsys.hsv_to_rgb(nh, min(1, sat * sm), min(1, val * vm))
            o[x, y] = (int(rr * 255), int(gg * 255), int(bb * 255), px[x, y][3])
    return out


def ships(root):
    # Les vaisseaux, puis deux tirs du pack : la shuriken à quatre branches (06, les mines) et le mini-chasseur (05, les drones), en cinq couleurs chacun.
    files = sorted(glob.glob(os.path.join(root, "*.png")))
    files += sorted(glob.glob(os.path.join(root, "Projectiles", "projectile0[56]-*.png")))
    return [(os.path.basename(f)[:-4].replace("-", "_"), Image.open(f).convert("RGBA")) for f in files]


# Des exemples de skins : coque (a) et liseré (e), chacun (teinte, saturation ×, clarté ×). On peut en faire autant
# qu'on veut : toute teinte, plus ou moins vive, plus ou moins claire.
SKINS = [
    {"a": (0, 1, 1), "e": (45, 1, 1)},            # rouge, liseré or
    {"a": (45, .95, 1.1), "e": (0, 1, 1)},        # or, liseré rouge
    {"a": (125, .7, 1), "e": (50, 1, 1)},         # vert, liseré jaune
    {"a": (172, .85, 1), "e": (320, .8, 1)},      # sarcelle, liseré rose
    {"a": (212, 1, 1), "e": (30, 1, 1)},          # bleu, liseré orange
    {"a": (275, .9, 1), "e": (172, 1, 1)},        # violet, liseré sarcelle
    {"a": (320, .65, 1.05), "e": (200, 1, 1)},    # rose, liseré bleu
    {"a": (230, .3, .55), "e": (0, 1, 1)},        # noir, liseré rouge
    {"a": (215, .1, 1.2), "e": (200, 1, 1)},      # argent, liseré bleu
]


def zone_map(im, grid):
    zim = Image.new("RGBA", im.size)
    zp = zim.load()
    for y in range(im.height):
        for x in range(im.width):
            if grid[y][x] != ".":
                zp[x, y] = ZONE_COLORS[grid[y][x]] + (255,)
    return zim


def planche(items, out, scale, with_zones=False):
    pad = 8
    cells = []
    for name, im in items:
        im = im.crop(im.getbbox())
        grid = zones(name, im)
        imgs = [im] + ([zone_map(im, grid)] if with_zones else []) + [tint(im, grid, k) for k in SKINS]
        cells.append((name, imgs))
    cw = max(sum(i.width for i in imgs) * scale + pad * (len(imgs) + 1) for _, imgs in cells)
    ch = max(max(i.height for i in imgs) * scale for _, imgs in cells) + 26
    cols = max(1, 2600 // cw)
    sheet = Image.new("RGBA", (cols * cw, ((len(cells) + cols - 1) // cols) * ch), (22, 22, 34, 255))
    d = ImageDraw.Draw(sheet)
    for k, (name, imgs) in enumerate(cells):
        x = (k % cols) * cw + pad; y = (k // cols) * ch
        d.text((x, y + 4), name, fill=(235, 235, 235, 255))
        for im in imgs:
            big = im.resize((im.width * scale, im.height * scale), Image.NEAREST)
            sheet.alpha_composite(big, (x, y + 20 + (ch - 22 - big.height) // 2))
            x += big.width + pad
    sheet.save(out)
    print(f"{out} : {len(cells)} vaisseaux")


def encode(name, im, grid=None, anchor=None):
    """Un dessin au format de PxPack : en-tête, palette, lignes compressées. [anchor] : le point qui se pose sur
    la position de l'appareil (le centre par défaut ; le pivot pour une tourelle)."""
    w, h = im.size
    px = im.load()
    if grid is None:
        cols = []
        for y in range(h):
            for x in range(w):
                r, g, b, a = px[x, y]
                if a > 0 and f"{r:02x}{g:02x}{b:02x}" not in cols:
                    cols.append(f"{r:02x}{g:02x}{b:02x}")
        key = {c: ALPHABET[i] for i, c in enumerate(cols)}
        cell = lambda x, y: key[f"{px[x, y][0]:02x}{px[x, y][1]:02x}{px[x, y][2]:02x}"] if px[x, y][3] > 0 else "."
        palette = cols
    else:
        palette = [f"{i + 1:06x}" for i in range(5)]
        cell = lambda x, y: grid[y][x]
    ax, ay = anchor or (w // 2, h // 2)
    lines = [f"@{name} 1 {w} {h} {ax} {ay} {w} {h} 0", "~" + " ".join(palette)]
    for y in range(h):
        row, run, prev = [], 0, None
        for x in range(w):
            c = cell(x, y)
            if c == prev:
                run += 1
            else:
                if prev is not None:
                    row.append((str(run) if run > 1 else "") + prev)
                prev, run = c, 1
        row.append((str(run) if run > 1 else "") + prev)
        lines.append("".join(row))
    return lines


def pivot(im):
    """Le pivot d'une tourelle : le milieu de sa moitié arrière, à l'opposé du bout du canon."""
    px = im.load()
    pts = [(x, y) for y in range(im.height) for x in range(im.width) if px[x, y][3] > 0]
    cx = sum(p[0] for p in pts) / len(pts); cy = sum(p[1] for p in pts) / len(pts)
    tip = max(pts, key=lambda p: (p[0] - cx) ** 2 + (p[1] - cy) ** 2)
    dx, dy = tip[0] - cx, tip[1] - cy
    n = (dx * dx + dy * dy) ** .5
    t = sorted((p[0] - cx) * dx / n + (p[1] - cy) * dy / n for p in pts)
    cut = t[len(t) // 2]
    back = [p for p in pts if (p[0] - cx) * dx / n + (p[1] - cy) * dy / n < cut]
    return round(sum(p[0] for p in back) / len(back)), round(sum(p[1] for p in back) / len(back))


def main():
    root, out = sys.argv[1], sys.argv[2]
    os.makedirs(out, exist_ok=True)
    items = ships(root)
    small = [(n, im) for n, im in items if im.size == (48, 48) and not n.startswith("tank")]
    other = [(n, im) for n, im in items if (n, im) not in small]
    z = "--zones" in sys.argv
    planche(small, os.path.join(out, "zones_petits.png" if z else "skins_petits.png"), 2, z)
    planche(other, os.path.join(out, "zones_grands.png" if z else "skins_grands.png"), 2, z)
    if "--ecrire" in sys.argv:
        head = ["; Vaisseaux du pack « Pixel Spaceships for SHMUP » de dylestorm (livingtheindie.com), convertis par tools/spacefight/convertir_shmup.py.", ""]
        body, zbody = [], []
        for name, im in items:
            im = im.crop(im.getbbox())
            anchor = pivot(im) if name.startswith("tankcannon") else None
            body += encode(name, im, anchor=anchor) + [""]
            zbody += encode(name + "_zones", im, zones(name, im), anchor) + [""]
        open(os.path.join(ASSETS, "vaisseaux/vaisseaux.txt"), "w", encoding="utf-8", newline="\n").write("\n".join(head + body))
        zhead = ["; Zones des vaisseaux : a coque, b verrière, c feux, d structure, e liseré.",
                 "; Fabriqué par tools/spacefight/convertir_shmup.py. Ne pas retoucher à la main : corriger CORRECTIONS et relancer.", ""]
        open(os.path.join(ASSETS, "vaisseaux/vaisseaux_zones.txt"), "w", encoding="utf-8", newline="\n").write("\n".join(zhead + zbody))
        print("vaisseaux/vaisseaux.txt et vaisseaux/vaisseaux_zones.txt écrits")


if __name__ == "__main__":
    main()
