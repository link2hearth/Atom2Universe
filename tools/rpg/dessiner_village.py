"""Dessine le village de la Prairie de l'Aventure : trois maisons vues de côté, dessinées ici pixel par pixel
(aucun pack n'en a), et le village lointain tiré du décor « Gothic-Horror » du pack Legacy Collection (CC0), repeint
en bleu de brume.

    python -I tools/rpg/dessiner_village.py "<dossier Assets du pack Legacy>" ["<image de contrôle.png>"]

Écrit app/src/main/assets/pixel/decors/village.txt (format : voir games/pixel/PxPack.kt). Les maisons : une chaumière à
colombages, une maison à étage au toit de tuiles, une cabane de planches au toit d'ardoise. Chacune est peinte avec la
lumière en haut à gauche : matières en plusieurs tons (chaume en mèches, tuiles en rangs, pierres jointoyées, crépi
moucheté), ombre du toit sur le mur, côté droit plus sombre, contour foncé.
"""
import os
import sys
import numpy as np
from PIL import Image, ImageDraw

LEGACY = sys.argv[1]
CHECK = sys.argv[2] if len(sys.argv) > 2 else None
sys.argv = [sys.argv[0], LEGACY]
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from convertir_pack import encode, OUT  # noqa: E402

# Les matières, du ton le plus sombre au plus clair.
THATCH = [(104, 72, 44), (150, 108, 58), (190, 146, 76), (222, 184, 104), (242, 214, 140)]
TILE = [(104, 40, 44), (146, 56, 50), (184, 78, 58), (214, 108, 76), (236, 146, 104)]
SLATE = [(44, 52, 78), (62, 76, 108), (86, 104, 140), (116, 138, 172), (156, 178, 204)]
PLASTER = [(150, 132, 112), (186, 168, 140), (216, 200, 168), (236, 224, 194), (250, 242, 220)]
WHITE = [(128, 138, 152), (166, 176, 186), (200, 208, 212), (226, 232, 232), (246, 248, 244)]
WOOD = [(60, 38, 30), (88, 56, 38), (118, 78, 48), (150, 104, 62), (182, 134, 84)]
PLANK = [(72, 48, 36), (104, 70, 46), (136, 94, 58), (166, 120, 74), (194, 150, 98)]
STONE = [(70, 72, 84), (100, 104, 114), (134, 138, 144), (168, 172, 172), (200, 204, 198)]
GLASS = [(38, 50, 78), (58, 80, 116), (92, 126, 164), (150, 190, 220), (214, 236, 246)]
GREEN = [(30, 70, 50), (46, 100, 62), (70, 134, 76), (110, 170, 92), (160, 204, 120)]
RED = [(110, 30, 40), (156, 44, 50), (198, 64, 60), (228, 104, 84), (246, 160, 130)]


def rnd(x, y, n, salt=0):
    """Un nombre de 0 à n-1 qui ne dépend que de la case : la même maison à chaque lancement."""
    v = (x * 73856093) ^ (y * 19349663) ^ (salt * 83492791)
    v = (v ^ (v >> 13)) * 1274126177
    return ((v ^ (v >> 16)) & 0x7FFFFFFF) % n


class House:
    def __init__(self, w, h):
        self.w, self.h = w, h
        self.px = np.zeros((h, w, 4), np.uint8)

    def put(self, x, y, ramp, tone):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y, x] = ramp[max(0, min(len(ramp) - 1, tone))] + (255,)

    def mask(self, poly):
        m = Image.new("L", (self.w, self.h), 0)
        ImageDraw.Draw(m).polygon(poly, fill=255)
        return np.array(m) > 0

    def roof(self, poly, kind, ramp, salt=0):
        """Un pan de toit. La lumière vient du haut à gauche : le tiers gauche est plus clair, le quart droit plus sombre."""
        m = self.mask(poly)
        ys, xs = np.nonzero(m)
        x0, x1, y0, y1 = xs.min(), xs.max(), ys.min(), ys.max()
        for y, x in zip(ys, xs):
            k = (x - x0) / max(1, x1 - x0)
            tone = 2 + (1 if k < .34 else 0) - (1 if k > .76 else 0)
            r = y - y0
            if kind == "thatch":
                # Des mèches verticales de tons voisins, des liens sombres tous les cinq rangs, le bord du bas en franges.
                tone += (1 if rnd(x, 0, 4, salt) == 0 else 0) - (1 if rnd(x, 1, 6, salt) == 0 else 0)
                if r % 5 == 4 and rnd(x, y, 5, salt) > 0:
                    tone -= 1
                if r % 5 == 0 and r > 0 and rnd(x, y, 3, salt) == 0:
                    tone += 1
                if y >= y1 - 1:
                    tone -= 1
                    if y == y1 and rnd(x, 7, 3, salt) == 0:
                        continue
            else:
                # Des tuiles (ou des ardoises) en rangs décalés : le haut de chaque tuile accroche la lumière, son bas et
                # son joint sont dans l'ombre.
                row, t = r // 3, r % 3
                col = (x + (2 if row % 2 else 0)) % 4
                if t == 0:
                    tone += 1
                if t == 2 or (col == 3 and t == 1):
                    tone -= 1
                if rnd(x // 4 + row * 7, row, 6, salt) == 0:
                    tone += 1 if t == 0 else 0
                if y >= y1:
                    tone -= 1
            if r == 0:
                tone = max(tone, 3)
            self.put(x, y, ramp, tone)

    def wall(self, x0, y0, x1, y1, ramp, kind="plaster", shade_top=2, salt=0):
        """Un mur : l'ombre du toit sur ses premiers rangs, son quart droit plus sombre, une matière qui vit."""
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                k = (x - x0) / max(1, x1 - x0)
                tone = 3 - (1 if k > .72 else 0)
                if y - y0 < shade_top:
                    tone -= 2
                elif y - y0 == shade_top and x % 2 == 0:
                    tone -= 1
                if kind == "plaster":
                    n = rnd(x, y, 14, salt)
                    tone += 1 if n == 0 and k < .5 else 0
                    tone -= 1 if n == 1 else 0
                elif kind == "plank":
                    # Des planches debout : un joint sombre tous les quatre pixels, un fil clair à côté, des nœuds.
                    c = (x - x0) % 4
                    tone -= 1 if c == 3 else 0
                    tone += 1 if c == 0 and rnd(x, y // 3, 3, salt) else 0
                    tone -= 1 if rnd(x // 4, y // 5, 9, salt) == 0 and c == 1 else 0
                    tone -= 1
                elif kind == "stone":
                    row = (y - y0) // 3
                    c = (x - x0 + (3 if row % 2 else 0)) % 6
                    t = (y - y0) % 3
                    tone = 2 - (1 if k > .72 else 0)
                    if t == 2 or c == 5:
                        tone -= 1
                    elif t == 0:
                        tone += 1
                    tone += rnd(x // 6 + row, row, 3, salt) - 1 if t == 1 else 0
                self.put(x, y, ramp, tone)

    def beam(self, x0, y0, x1, y1):
        """Une poutre : un fil clair du côté de la lumière, un bord sombre de l'autre."""
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                wide = x1 - x0 >= y1 - y0
                first = (y == y0) if wide else (x == x0)
                last = (y == y1) if wide else (x == x1)
                tone = 2 + (1 if first and (x1 - x0 > 0 and y1 - y0 > 0) else 0) - (1 if last and (x1 - x0 > 0 and y1 - y0 > 0) else 0)
                if rnd(x, y, 7) == 0:
                    tone -= 1
                self.put(x, y, WOOD, tone)

    def brace(self, x0, y0, x1, y1):
        n = max(abs(x1 - x0), abs(y1 - y0))
        for i in range(n + 1):
            x = round(x0 + (x1 - x0) * i / n)
            y = round(y0 + (y1 - y0) * i / n)
            self.put(x, y, WOOD, 2)
            self.put(x + 1, y, WOOD, 1)

    def window(self, x0, y0, x1, y1, shutters=None, box=None, lit=False):
        """Une fenêtre : son cadre de bois, la vitre en dégradé avec un reflet, un croisillon, des volets, une jardinière."""
        for y in range(y0 - 1, y1 + 2):
            for x in range(x0 - 1, x1 + 2):
                edge = x in (x0 - 1, x1 + 1) or y in (y0 - 1, y1 + 1)
                if edge:
                    self.put(x, y, WOOD, 1 if (x == x1 + 1 or y == y1 + 1) else 3)
                else:
                    d = (x - x0) + (y - y0)
                    self.put(x, y, GLASS if not lit else THATCH, (1 if d > 4 else 2 if d > 1 else 3) + (1 if lit else 0))
        self.put(x0, y0, GLASS, 4)
        self.put(x0 + 1, y0 + 1, GLASS, 3)
        mx, my = (x0 + x1) // 2, (y0 + y1) // 2
        for y in range(y0, y1 + 1):
            self.put(mx, y, WOOD, 2)
        for x in range(x0, x1 + 1):
            self.put(x, my, WOOD, 2)
        if shutters:
            for side in (-1, 1):
                for y in range(y0 - 1, y1 + 2):
                    for i in (2, 3):
                        x = (x0 - i) if side < 0 else (x1 + i)
                        tone = 2 + (1 if (side < 0 and i == 3) or (side > 0 and i == 2) else 0)
                        if (y - y0) % 3 == 1:
                            tone -= 1
                        self.put(x, y, shutters, tone)
        if box:
            for x in range(x0 - 1, x1 + 2):
                self.put(x, y1 + 3, WOOD, 2 if x <= x1 else 1)
                leaf = rnd(x, y1, 3)
                self.put(x, y1 + 2, GREEN if leaf else box, 3 if leaf else 3 + rnd(x, 3, 2))
                if rnd(x, 9, 3) == 0:
                    self.put(x, y1 + 1, box, 4)

    def door(self, x0, y0, x1, y1, ramp=WOOD, arch=True):
        """Une porte de planches : son linteau, des joints, une poignée, une marche de pierre."""
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                if arch and y == y0 and x in (x0, x1):
                    continue
                edge = x in (x0, x1) or y == y0
                tone = 1 if edge else 2 + (1 if (x - x0) % 2 == 1 and x < (x0 + x1) // 2 + 1 else 0)
                if not edge and (y - y0) in (3, (y1 - y0) - 2):
                    tone -= 1
                self.put(x, y, ramp, tone - (1 if not edge and x >= x1 - 1 else 0))
        self.put(x1 - 2, (y0 + y1) // 2 + 1, THATCH, 4)
        for x in range(x0 - 1, x1 + 2):
            self.put(x, y1 + 1, STONE, 3 if x < x1 else 2)

    def chimney(self, x0, y0, x1, y1, ramp=STONE):
        self.wall(x0, y0, x1, y1, ramp, "stone", shade_top=0, salt=5)
        for x in range(x0 - 1, x1 + 2):
            self.put(x, y0, ramp, 4 if x <= x0 else 3)
            self.put(x, y0 + 1, ramp, 1)

    def outline(self):
        """Le contour : les pixels du bord de la silhouette foncés (jamais de noir), sauf en bas où la maison touche l'herbe."""
        a = self.px[:, :, 3] > 0
        p = np.pad(a, 1)
        edge = a & (~p[1:-1, :-2] | ~p[1:-1, 2:] | ~p[:-2, 1:-1])
        rgb = self.px[:, :, :3].astype(float)
        rgb[edge] *= .62
        self.px[:, :, :3] = rgb.astype(np.uint8)

    def image(self):
        self.outline()
        im = Image.fromarray(self.px, "RGBA")
        return im.crop(im.getbbox())


def cottage():
    """La chaumière : toit de chaume, colombages sur crépi, soubassement de pierre, fenêtre à volets verts et jardinière."""
    h = House(48, 40)
    h.chimney(31, 0, 35, 9)
    h.wall(5, 19, 41, 34, PLASTER, "plaster", salt=1)
    h.wall(4, 35, 42, 38, STONE, "stone", shade_top=0, salt=2)
    for x in (5, 20, 40):
        h.beam(x, 19, x + 1, 34)
    h.beam(5, 26, 20, 26)
    h.brace(34, 34, 39, 27)
    h.brace(7, 34, 7, 27)
    h.door(10, 26, 16, 34)
    h.window(26, 23, 31, 28, shutters=GREEN, box=RED)
    h.roof([(1, 20), (9, 6), (38, 6), (46, 20), (46, 21), (1, 21)], "thatch", THATCH, salt=3)
    for x in range(10, 38):
        h.put(x, 5, THATCH, 3 + (rnd(x, 1, 3) == 0))
    return h.image()


def manor():
    """La maison à étage : toit de tuiles avec une lucarne, murs blanchis, deux fenêtres, porte sur le côté."""
    h = House(44, 48)
    h.chimney(7, 0, 11, 10)
    h.wall(4, 19, 39, 43, WHITE, "plaster", salt=4)
    h.wall(3, 44, 40, 46, STONE, "stone", shade_top=0, salt=6)
    h.beam(4, 31, 39, 32)
    for x in (4, 38):
        h.beam(x, 19, x + 1, 43)
    h.window(9, 23, 14, 28, shutters=RED)
    h.window(26, 23, 31, 28, shutters=RED)
    h.window(9, 35, 14, 40, shutters=RED, box=THATCH)
    h.door(25, 34, 32, 43, PLANK)
    h.roof([(0, 20), (10, 3), (33, 3), (43, 20), (43, 21), (0, 21)], "tile", TILE, salt=7)
    # La lucarne : un petit pignon de tuiles et sa fenêtre éclairée.
    h.wall(18, 10, 25, 17, WHITE, "plaster", shade_top=1, salt=8)
    h.window(20, 12, 23, 15, lit=True)
    h.roof([(16, 11), (21, 6), (22, 6), (27, 11), (27, 12), (16, 12)], "tile", TILE, salt=9)
    return h.image()


def cabin():
    """La cabane : planches debout, toit d'ardoise, une petite fenêtre, un tas de bûches contre le mur."""
    h = House(40, 30)
    h.wall(5, 14, 31, 27, PLANK, "plank", salt=10)
    h.wall(4, 28, 32, 29, STONE, "stone", shade_top=0, salt=11)
    h.door(9, 18, 14, 27, WOOD, arch=False)
    h.window(21, 18, 25, 22)
    h.roof([(1, 15), (8, 3), (28, 3), (35, 15), (35, 16), (1, 16)], "slate", SLATE, salt=12)
    # Les bûches : des ronds clairs cernés d'écorce, empilés.
    for i, (x, y) in enumerate(((33, 27), (36, 27), (34, 24), (37, 24), (35, 21))):
        for dy in range(3):
            for dx in range(3):
                core = dx == 1 and dy == 1
                h.put(x + dx, y + dy, PLANK if core else WOOD, 4 if core else (2 if dx + dy < 2 else 1))
    return h.image()


def far_village():
    """Le village du décor gothique, réduit de moitié et repeint dans les bleus de la forêt du fond (un peu plus sombres, pour s'en détacher) : toits, clocher, quelques fenêtres claires."""
    src = Image.open(os.path.join(LEGACY, "Gothicvania", "Environments", "Gothic-Horror-Files", "PNG", "layers", "town.png")).convert("RGBA")
    src = src.crop((0, 17, 256, 132))
    tones = {(21, 54, 53): (62, 106, 164), (78, 84, 64): (80, 133, 192), (95, 105, 70): (116, 161, 198), (135, 139, 88): (150, 188, 220),
             (187, 172, 92): (236, 226, 178), (236, 205, 133): (252, 244, 206)}
    a = np.array(src)
    out = np.zeros_like(a)
    for y in range(a.shape[0]):
        for x in range(a.shape[1]):
            r, g, b, al = a[y, x]
            if al:
                out[y, x] = tones.get((r, g, b), (62, 106, 164)) + (255,)
    # Réduit de moitié sans flou : un pixel par carré de deux, en gardant une fenêtre claire quand il y en a une dedans.
    hh, ww = out.shape[0] // 2, out.shape[1] // 2
    small = np.zeros((hh, ww, 4), np.uint8)
    for y in range(hh):
        for x in range(ww):
            block = out[y * 2:y * 2 + 2, x * 2:x * 2 + 2].reshape(-1, 4)
            solid = block[block[:, 3] > 0]
            if len(solid) >= 2:
                small[y, x] = solid[np.argmax(solid[:, :3].sum(axis=1) > 600)] if (solid[:, :3].sum(axis=1) > 600).any() else solid[0]
    # Une lueur plus claire sur le bord gauche des toits : la lumière vient de là.
    al = small[:, :, 3] > 0
    p = np.pad(al, 1)
    lit = al & ~p[1:-1, :-2] & (small[:, :, 0] < 100)
    small[lit] = (96, 146, 200, 255)
    im = Image.fromarray(small, "RGBA")
    return im.crop(im.getbbox())


HEAD = "; Le village de la Prairie : trois maisons dessinées par tools/rpg/dessiner_village.py, et le village lointain tiré du\n" \
       "; pack « Legacy Collection » d'ansimuz (CC0), repeint. Format : voir games/pixel/PxPack.kt.\n\n"

if __name__ == "__main__":
    drawn = [("house_cottage", cottage()), ("house_manor", manor()), ("house_cabin", cabin()), ("w0_village", far_village())]
    parts = [encode(name, [im], im.width // 2, im.height, im.width, im.height) for name, im in drawn]
    text = HEAD + "\n".join(parts)
    with open(os.path.join(OUT, "decors/village.txt"), "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    print("decors/village.txt", [(n, im.size) for n, im in drawn])
    if CHECK:
        z = 10
        sheet = Image.new("RGBA", (sum(im.width + 6 for _, im in drawn) * z, 70 * z), (111, 182, 242, 255))
        d = ImageDraw.Draw(sheet)
        d.rectangle((0, 30 * z, sheet.width, 58 * z), fill=(96, 150, 190, 255))
        d.rectangle((0, 58 * z, sheet.width, sheet.height), fill=(140, 193, 82, 255))
        x = 3
        for _, im in drawn:
            big = im.resize((im.width * z, im.height * z), Image.NEAREST)
            sheet.alpha_composite(big, (x * z, (60 - im.height) * z))
            x += im.width + 6
        sheet.save(CHECK)
        print(CHECK)
