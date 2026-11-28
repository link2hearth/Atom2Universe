"""Le ciel et les arbres de la Prairie de l'Aventure, avec le pack gratuit « nature » de craftpix (28/11/2026, sa demande) :

    python -I tools/rpg/convertir_prairie_craftpix.py

Écrit app/src/main/assets/pixel/decors/prairie_craftpix.txt (format : voir games/pixel/PxPack.kt) :
- `w0_sky` : le bleu du ciel, uni ; `w0_hills` : les collines du fond (`w0_back` d'aventure_mondes) sans le ciel ni ses
  nuages peints, pour que les nuages qui dérivent passent derrière elles ;
- `w0_clouds` : quatre tuiles de nuages blancs du pack (les mêmes que celles des décors à débloquer,
  tools/pixel/decors_craftpix.clouds), sur une couche deux fois plus fine que la bande ;
- `w0_path` : l'herbe et le chemin (`w0_grass`), moins épais : les lignes PATH_CUT (de la bande) sous la pointe des
  hautes herbes enlevées, le haut redescendu d'autant (28/11/2026, sa découpe sur la planche des chemins) ;
- `w0_birch` (le bouleau 4 du pack) et `w0_fir` (le sapin 1), intacts : leur taille vient de la finesse de leur couche
  ([RpgArt.Prop.grain]).
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "pixel"))
import pxpack  # noqa: E402
import decors_craftpix as DC  # noqa: E402

from PIL import Image  # noqa: E402

BAND = 76  # la hauteur de la bande, en pixels de la bande (tools/pixel/convertir_gandalf_decors.BAND)
EXTRA = 24  # lignes gardées au-dessus de la bande (téléphone)
SKY = (88, 157, 255)
# Les nuages peints dans w0_back (au-dessus de la ligne des collines) : effacés avec le ciel.
PAINTED_CLOUDS = {(208, 226, 252), (156, 196, 255), (127, 182, 255)}
TREE_GRAIN = 3  # bouleau et sapin : un pixel de la bande pour trois des leurs
TREE_FOOT = 14  # le pied du bouleau, en pixels de la bande au-dessus du bas : dans l'herbe pleine de w0_path (à 22, il flottait)
CLOUD_GRAIN = 2
# Les lignes de la bande retirées de l'herbe du chemin : de la 53e à la 59e (sa découpe).
PATH_CUT = (53, 60)


def with_base(text, base):
    """Le texte d'un dessin, son dernier champ d'en-tête (la base : lignes entre le bas de l'écran et le bas de l'image) changé."""
    head, rest = text.split("\n", 1)
    parts = head.split()
    parts[-1] = str(base)
    return " ".join(parts) + "\n" + rest


def main():
    lib = pxpack.LIBRARY
    mondes = dict(pxpack.read(os.path.join(lib, "decors", "aventure_mondes.txt")))
    nature = dict(pxpack.read(os.path.join(lib, "decors", "craftpix_nature.txt")))
    back = mondes["w0_back"][0]
    hills = back.copy()
    px = hills.load()
    for y in range(hills.height):
        for x in range(hills.width):
            if px[x, y][:3] == SKY or px[x, y][:3] in PAINTED_CLOUDS:
                px[x, y] = (0, 0, 0, 0)
    sky = Image.new("RGBA", (32, back.height), SKY + (255,))
    clouds = DC.clouds("blanc", 2026_11_28)
    # La ligne 2 × EXTRA de la tuile tombe sur le haut de la bande (voir convertir_gandalf_decors.layer_text).
    cloud_base = CLOUD_GRAIN * BAND + 2 * EXTRA - clouds[0].height
    grass = mondes["w0_grass"][0]
    top = grass.height - BAND  # w0_grass est posée au bas de la bande (base 0)
    a, b = top + PATH_CUT[0], top + PATH_CUT[1]
    path = Image.new("RGBA", grass.size)
    path.alpha_composite(grass.crop((0, 0, grass.width, a)), (0, b - a))
    path.alpha_composite(grass.crop((0, b, grass.width, grass.height)), (0, b))
    birch = nature["cp_birch_4"][0]
    fir = nature["cp_fir_1"][0]
    parts = [
        pxpack.encode("w0_sky", [sky], 0, 0),
        pxpack.encode("w0_hills", [hills], 0, 0),
        pxpack.encode("w0_path", [path], 0, 0, limit=pxpack.MAX_COLORS),
        with_base(pxpack.encode("w0_clouds", clouds, 0, 0, limit=pxpack.MAX_COLORS), cloud_base),
        with_base(pxpack.encode("w0_birch", [birch], birch.width // 2, birch.height, limit=pxpack.MAX_COLORS), TREE_FOOT * TREE_GRAIN),
        pxpack.encode("w0_fir", [fir], fir.width // 2, fir.height, limit=pxpack.MAX_COLORS),
    ]
    kb = pxpack.write("decors/prairie_craftpix", ["Le ciel, ses nuages et les arbres de la Prairie (pack « nature » de craftpix.net,",
                                                 "licence : https://craftpix.net/file-licenses/), écrits par tools/rpg/convertir_prairie_craftpix.py."], parts)
    print("prairie_craftpix :", kb, "Ko ; nuages", clouds[0].size, "base", cloud_base, "; bouleau", birch.size, "; sapin", fir.size)


if __name__ == "__main__":
    main()
