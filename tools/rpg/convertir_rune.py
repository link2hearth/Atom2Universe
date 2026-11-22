"""Découpe les pierres runiques de l'Aventure dans la planche « divers » du « basic asset pack » (Game Academie).

    python -I tools/rpg/convertir_rune.py "<dossier du pack>" [planche.png]

Écrit app/src/main/assets/pixel/objets/runes.txt, au format de games/pixel/PxPack.kt (celui de objets/equipement.txt) :

- rune_0 … rune_3 : les quatre pierres, de la plus modeste (+5 niveaux) à la plus belle (+50), en taille réelle.
  Jamais réduites : sur la bande et dans la scène des coffres, elles se posent sur une couche deux fois plus fine
  (comme les zombies).

Chaque pierre prend la couleur de sa rareté sur ses runes : vert, bleu, violet, orange (les cadres des pièces Peu
communes, Rares, Épiques, Légendaires). Seules les runes changent de teinte (pixels vifs et saturés) ; la pierre
garde ses gris.

Avec un second argument, le script écrit aussi une planche de contrôle (les quatre pierres agrandies trois fois).
"""
import colorsys
import os
import sys
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from convertir_items import fond, objets, decoupe, encode, planche, CELL  # noqa: E402

OUT = os.path.join(HERE, "..", "..", "app", "src", "main", "assets", "pixel", "objets/runes.txt")

# Les quatre pierres de la planche « divers » (colonne, rangée de sa grille de 64 pixels), dans l'ordre des runes du
# jeu, et la teinte (en degrés) que prennent leurs runes ; None : la pierre garde ses couleurs (ses runes sont déjà vertes).
PIERRES = [((1, 1), None), ((12, 9), 215), ((8, 6), 285), ((5, 5), 32)]

# Un pixel est « de rune » s'il est assez saturé et assez clair, dans les teintes vertes à bleues des runes du pack.
RUNE_S, RUNE_V, RUNE_H = 0.33, 0.45, (90, 235)


def de_rune(p):
    h, s, v = colorsys.rgb_to_hsv(p[0] / 255, p[1] / 255, p[2] / 255)
    return s >= RUNE_S and v >= RUNE_V and RUNE_H[0] <= h * 360 <= RUNE_H[1]


def teinte(im, hue):
    """Les runes de la pierre passent à la teinte hue ; leur clarté et leur saturation restent."""
    if hue is None:
        return im
    out = im.copy()
    px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            p = px[x, y]
            if p[3] < 128 or not de_rune(p):
                continue
            h, s, v = colorsys.rgb_to_hsv(p[0] / 255, p[1] / 255, p[2] / 255)
            r, g, b = colorsys.hsv_to_rgb(hue / 360, min(1.0, s * 1.1), v)
            px[x, y] = (round(r * 255), round(g * 255), round(b * 255), 255)
    return out


def main():
    root = sys.argv[1]
    sheet = sys.argv[2] if len(sys.argv) > 2 else None
    im = planche(root, "divers")
    mask = fond(im)
    rects, owner = objets(im, mask)
    stones = []
    for (col, row), hue in PIERRES:
        found = None
        for k, (x, y, w, h) in enumerate(rects):
            if (x + w // 2) // CELL == col and (y + h // 2) // CELL == row:
                found = decoupe(im, owner, k + 1, (x, y, w, h))
        if found is None:
            raise SystemExit("pas de pierre en (%d, %d)" % (col, row))
        stones.append(teinte(found, hue))
    text = ["; Les pierres runiques de l'Aventure : écrit par tools/rpg/convertir_rune.py, ne pas retoucher à la main.\n"]
    for i, stone in enumerate(stones):
        text.append(encode("rune_%d" % i, [stone], stone.width // 2, stone.height, stone.width, stone.height))
        print("rune_%d : %d x %d" % (i, stone.width, stone.height))
    with open(OUT, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(text))
    if sheet:
        W = max(s.width for s in stones) * 3 + 16
        board = Image.new("RGBA", (W * len(stones), max(s.height for s in stones) * 3 + 8), (52, 58, 70, 255))
        for i, s in enumerate(stones):
            big = s.resize((s.width * 3, s.height * 3), Image.NEAREST)
            board.paste(big, (i * W + 8, 4), big)
        board.save(sheet)

if __name__ == "__main__":
    main()
