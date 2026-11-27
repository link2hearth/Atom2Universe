"""Les portails des étages bonus de l'Aventure (lot 2 des découvertes, 27/11/2026), du pack « Fantasy Portal Gates »
(giga pack 083, MutterPixel Studio) : le sombre pour le cimetière, celui de la nature pour la forêt des critters, celui de
feu pour le camp de la horde. Sept images de 64 x 64 chacun, recadrées sur ce qui est dessiné.

    python -I tools/pixel/convertir_portails.py "<dossier du pack 083>"

Écrit `assets/pixel/objets/portails.txt` (`portal_<yard|woods|camp>`), lu par RpgArt avec les planches de [NEW_PACKS].
"""
import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import pxpack  # noqa: E402

FILE = "objets/portails"
SIZE = 64
PORTALS = {"yard": "spr_dark_portal_strip7.png", "woods": "spr_Nature_portal_strip7.png", "camp": "spr_fire_portal_strip7.png"}


def export(folder):
    parts = []
    for key, name in PORTALS.items():
        strip = Image.open(os.path.join(folder, name)).convert("RGBA")
        frames = [strip.crop((i * SIZE, 0, (i + 1) * SIZE, SIZE)) for i in range(strip.width // SIZE)]
        box = None
        for f in frames:
            b = f.getchannel("A").point(lambda a: 255 if a > 8 else 0).getbbox()
            if b:
                box = b if box is None else (min(box[0], b[0]), min(box[1], b[1]), max(box[2], b[2]), max(box[3], b[3]))
        frames = [f.crop(box) for f in frames]
        w, h = box[2] - box[0], box[3] - box[1]
        parts.append(pxpack.encode("portal_" + key, frames, w // 2, h, limit=pxpack.MAX_COLORS))
        print("%-5s %d images, %d x %d" % (key, len(frames), w, h))
    kb = pxpack.write(FILE, ["Les portails des étages bonus de l'Aventure (pack Fantasy Portal Gates, MutterPixel Studio).",
                             "Fait par tools/pixel/convertir_portails.py : ne pas modifier à la main.",
                             "portal_<yard|woods|camp> : cimetière, forêt des critters, camp de la horde."], parts)
    print("%s.txt : %d Ko" % (FILE, kb))


if __name__ == "__main__":
    export(sys.argv[1])
