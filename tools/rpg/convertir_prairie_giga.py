"""La ruine du fond et les montgolfières de la Prairie de l'Aventure, tirées du « Ultimate RPG Pixel Art Mega Bundle »
(MutterPixel) : pack 026 « Colossal Ruined Towers » (Ruined_Stone_Towers.png, deux tours) et pack 047 « Cozy Hot Air
Balloons » (sept montgolfières animées).

    python -I tools/rpg/convertir_prairie_giga.py "<dossier Giga pixel pack>"

Écrit app/src/main/assets/pixel/decors/prairie_giga.txt (format : voir games/pixel/PxPack.kt). Les dessins restent
intacts : ni réduits, ni agrandis, ni repeints, toutes leurs couleurs gardées. Leur taille à l'écran vient de la finesse
de la couche où le jeu les pose ([RpgArt.Prop.grain]) :
- `w0_ruin_a`, `w0_ruin_b` : les deux tours, chacune recadrée sur elle-même.
- `w0_balloon_1` à `w0_balloon_7` : les cases de chaque bande, toutes recadrées sur la même boîte (le panier garde sa
  hauteur d'une image à l'autre). Dans le pack, la montgolfière décolle puis monte ; ici elle ne garde que le début de
  sa montée jusqu'à son point haut, qu'elle tient un moment, puis le retour : toutes au même rythme.
"""
import glob
import os
import re
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "pixel"))
import pxpack  # noqa: E402

GIGA = sys.argv[1]
OUT = os.path.join(HERE, "..", "..", "app", "src", "main", "assets", "pixel")
# Les montgolfières : leur point haut est cherché dans les RISE premières images (au-delà, elles partent trop haut) ;
# toutes font un tour de CYCLE images.
RISE = 14
CYCLE = 26


def ruins():
    src = Image.open(os.path.join(GIGA, "026 Colossal Ruined Towers", "Ruined_Stone_Towers.png")).convert("RGBA")
    half = src.width // 2
    out = []
    for i in range(2):
        tower = src.crop((i * half, 0, (i + 1) * half, src.height))
        out.append(tower.crop(tower.getbbox()))
    return out


def balloon(path):
    """La montée jusqu'à son point le plus haut (chaque bande l'atteint à une autre image), puis le retour ; le point haut
    est tenu le temps qu'il faut pour que toutes aient le même tour de CYCLE images, sans hoquet."""
    strip = Image.open(path).convert("RGBA")
    n = int(re.search(r"_strip(\d+)", path).group(1))
    fw = strip.width // n
    cells = [strip.crop((i * fw, 0, (i + 1) * fw, strip.height)) for i in range(n)]
    feet = [c.getbbox()[3] for c in cells[:RISE]]
    peak = feet.index(min(feet))
    up = cells[:peak + 1]
    boxes = [f.getbbox() for f in up]
    box = (min(b[0] for b in boxes), min(b[1] for b in boxes), max(b[2] for b in boxes), max(b[3] for b in boxes))
    up = [f.crop(box) for f in up]
    loop = up + up[-2:0:-1]
    hold = CYCLE - len(loop)
    assert hold >= 0
    return up + [up[-1]] * hold + up[-2:0:-1]


if __name__ == "__main__":
    a, b = ruins()
    drawn = [("w0_ruin_a", [a]), ("w0_ruin_b", [b])]
    paths = sorted(glob.glob(os.path.join(GIGA, "047 Cozy Hot Air Balloons", "spr_airballoon_*_strip*.png")))
    drawn += [("w0_balloon_%d" % (i + 1), balloon(p)) for i, p in enumerate(paths)]
    parts = [pxpack.encode(name, frames, frames[0].width // 2, frames[0].height, limit=pxpack.MAX_COLORS) for name, frames in drawn]
    pxpack.write("decors/prairie_giga", ["La ruine du fond et les montgolfières de la Prairie : packs 026 et 047 du Giga pixel pack",
                                         "(MutterPixel), intacts, écrits par tools/rpg/convertir_prairie_giga.py."], parts)
    print([(n, fr[0].size, len(fr)) for n, fr in drawn])
