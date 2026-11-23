"""Le pack gratuit de craftpix.net « nature » (arbres, buissons, rochers, cristaux, nuages, éclairs), importé en entier
dans la bibliothèque pixel : `assets/pixel/decors/craftpix_nature.txt`, un dessin par image, pieds au milieu en bas.

    python -I tools/pixel/convertir_craftpix.py

Chaque famille est dessinée par l'auteur en plusieurs tailles (1 = la plus grande) : de quoi peupler les plans du
décor, du plus proche au plus lointain. Les décors de l'Aventure (convertir_gandalf_decors.py) prennent leurs images
ici par `img(nom)`, sous les mêmes noms que la bibliothèque.

Noms : cp_birch_N (bouleaux et saules), cp_fir_N (sapins), cp_jungle_N (arbres tropicaux, troncs nus moussus),
cp_tree_N (feuillus), cp_snowfir_N (conifères enneigés), cp_bare_N (arbres nus sous la neige), cp_bushK_N (dix
buissons), cp_cloud_<blanc|gris|noir>_K_N (huit formes de nuages), cp_lightning_N (éclairs), cp_canyon_N, cp_cave_N,
cp_desert_N, cp_ice_N, cp_rock_N (rochers moussus), cp_slate_N (ardoise sombre), cp_snowrock_N, cp_stalagmite_N,
cp_crystal_<couleur>_N.
"""
import os
import re
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import pxpack  # noqa: E402

SRC = r"C:\Users\link2\Downloads\Pixels\craftpix free\PNG"
OUT = "decors/craftpix_nature"

# (motif du chemin dans le pack, nom dans la bibliothèque) : le premier qui colle.
RULES = [
    (r"^birch_(\d+)$", "cp_birch_{0}"),
    (r"^fir_tree_(\d+)$", "cp_fir_{0}"),
    (r"^jungle_tree_(\d+)$", "cp_jungle_{0}"),
    (r"^middle_lane_tree(\d+)$", "cp_tree_{0}"),
    (r"^winter_conifer_tree_(\d+)$", "cp_snowfir_{0}"),
    (r"^winter_tree_(\d+)$", "cp_bare_{0}"),
    (r"^Bushes\d+/Bush(\d+)_(\d+)$", "cp_bush{0}_{1}"),
    (r"^Clouds_white/Shape\d+/clouds?_shape(\d+)_(\d+)$", "cp_cloud_blanc_{0}_{1}"),
    (r"^Clouds_gray/Shape\d+/clouds?_shape(\d+)_(\d+)$", "cp_cloud_gris_{0}_{1}"),
    (r"^Clouds_black/Shape\d+/clouds?_shape(\d+)_(\d+)$", "cp_cloud_noir_{0}_{1}"),
    (r"^Lightning/lightning(\d+)$", "cp_lightning_{0}"),
    (r"^canyon_rocks/canyon_rock(\d+)$", "cp_canyon_{0}"),
    (r"^cave_rocks/cave_rock(\d+)$", "cp_cave_{0}"),
    (r"^desert_rocks/desert_rock(\d+)$", "cp_desert_{0}"),
    (r"^ice_rock/ice_rock(\d+)$", "cp_ice_{0}"),
    (r"^middle_lane_rocks1/middle_lane_rock1_(\d+)$", "cp_rock_{0}"),
    (r"^middle_lane_rocks2/middle_lane_rock2_(\d+)$", "cp_slate_{0}"),
    (r"^snowy_rocks1/snowy_rock(\d+)$", "cp_snowrock_{0}"),
    (r"^stalagmites/stalagmite(\d+)$", "cp_stalagmite_{0}"),
    (r"^crystals_red-pink/crystal_red-pink(\d+)$", "cp_crystal_rose_{0}"),
    (r"^crystals_white-gold/crystal_white-gold(\d+)$", "cp_crystal_or_{0}"),
    (r"^crystals_(black|blue|green|lime|orange|violet)/crystal_\w+?(\d+)$", "cp_crystal_{0}_{1}"),
]
COLORS = {"black": "noir", "blue": "bleu", "green": "vert", "lime": "citron", "orange": "orange", "violet": "violet"}

_index = None


def index():
    """{nom de la bibliothèque : chemin de l'image du pack}, dans l'ordre des familles."""
    global _index
    if _index is None:
        found = {}
        for d, _, files in os.walk(SRC):
            for f in files:
                if not f.endswith(".png"):
                    continue
                rel = os.path.relpath(os.path.join(d, f), SRC).replace("\\", "/")[:-4]
                for pat, fmt in RULES:
                    m = re.match(pat, rel)
                    if m:
                        g = [COLORS.get(x, x) for x in m.groups()]
                        found[fmt.format(*g)] = os.path.join(d, f)
                        break
                else:
                    raise SystemExit("image du pack sans nom : " + rel)
        _index = dict(sorted(found.items(), key=lambda kv: pxpack.nat(kv[0])))
    return _index


def img(name):
    """L'image `name` du pack, opaque ou vide (les rares pixels à demi transparents tranchés, comme dans le jeu)."""
    im = Image.open(index()[name]).convert("RGBA")
    px = im.load()
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = px[x, y]
            px[x, y] = (r, g, b, 255) if a >= 128 else (0, 0, 0, 0)
    return im


def export():
    parts = []
    for name in index():
        im = img(name)
        parts.append(pxpack.encode(name, [im], im.width // 2, im.height))
    kb = pxpack.write(OUT, ["Pack gratuit « nature » de craftpix.net (licence : https://craftpix.net/file-licenses/),",
                            "importé en entier par tools/pixel/convertir_craftpix.py : arbres, buissons, rochers, cristaux,",
                            "nuages, éclairs. Les décors de l'Aventure en prennent leurs éléments."], parts)
    print("%s : %d dessins, %d Ko" % (OUT, len(parts), kb))


if __name__ == "__main__":
    export()
