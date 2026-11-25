"""Les dessins propres au Flipper qui ne sont pas encore dans la bibliothèque : la pieuvre géante, boss des Abysses
(« 102 Giant Squid Boss », Giga pixel pack de MutterPixel, usage libre dans un jeu, revente interdite).

    python -I tools/pixel/convertir_flipper.py "<Giga pixel pack>"

Écrit personnages/flipper_boss.txt (format de games/pixel/PxPack.kt) :
    fl_squid_idle, fl_squid_attack, fl_squid_death   17 images chacune, réduites de moitié (128 -> 64) : le boss du
                                                     flipper fait une cinquantaine de pixels de large.
"""
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import pxpack  # noqa: E402

SQUID = "102 Giant Squid Boss"


def strip(path, count):
    im = Image.open(path).convert("RGBA")
    w = im.width // count
    out = []
    for k in range(count):
        f = im.crop((k * w, 0, k * w + w, im.height)).reduce(2)
        # La réduction moyenne les bords : un pixel à demi transparent devient plein ou vide.
        f.putdata([(p[0], p[1], p[2], 255) if p[3] >= 110 else (0, 0, 0, 0) for p in f.getdata()])
        out.append(f)
    return out


def main(root):
    parts = []
    for anim in ("idle", "attack", "death"):
        frames = strip(os.path.join(root, SQUID, "spr_Giant_Squid_%s_strip17.png" % anim), 17)
        w, h = frames[0].size
        parts.append(pxpack.encode("fl_squid_" + anim, frames, w // 2, h - 1, limit=pxpack.MAX_COLORS))
    kb = pxpack.write("personnages/flipper_boss", [
        "Le boss des Abysses du Flipper : la pieuvre géante du pack « 102 Giant Squid Boss » (MutterPixel),",
        "réduite de moitié. Refait par tools/pixel/convertir_flipper.py.",
    ], parts)
    print("personnages/flipper_boss.txt", kb, "Ko")


if __name__ == "__main__":
    main(sys.argv[1])
