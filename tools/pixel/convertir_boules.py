"""La boule à paysage de l'Aventure : une boule à neige animée du giga pack (« 158 Snow Globes »), qui se secoue
dans l'antre pour gagner un décor.

    python -I tools/pixel/convertir_boules.py "<Giga pixel pack>"

Écrit objets/boules.txt (format de games/pixel/PxPack.kt) :
    globe    la boule au chalet, ses 16 images (la neige qui tombe), à sa vraie taille (64 pixels, la planche du pack
             est dessinée quatre fois plus grand), ancrée au milieu de son socle.

Dans le jeu, elle se pose sur la couche deux fois plus fine (comme les pierres runiques).
"""
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import pxpack  # noqa: E402

PACK = "158 Snow Globes - 10 Animated Pixel Art Snow Globes"
# La boule retenue (le chalet sous la neige), ses images et la taille réelle d'un pixel dans la planche.
GLOBE = "Snow_Globe_3_strip16.png"
FRAMES = 16
CELL = 256
SCALE = 4


def main():
    sheet = Image.open(os.path.join(sys.argv[1], PACK, GLOBE)).convert("RGBA")
    frames = [sheet.crop((k * CELL, 0, (k + 1) * CELL, CELL)).resize((CELL // SCALE, CELL // SCALE), Image.NEAREST)
              for k in range(FRAMES)]
    # Toutes les images dans la même boîte : celle qui les contient toutes.
    box = None
    for f in frames:
        b = f.getbbox()
        box = b if box is None else (min(box[0], b[0]), min(box[1], b[1]), max(box[2], b[2]), max(box[3], b[3]))
    frames = [f.crop(box) for f in frames]
    w, h = frames[0].size
    text = pxpack.encode("globe", frames, w // 2, h - 1, limit=pxpack.MAX_COLORS)
    kb = pxpack.write("objets/boules", ["La boule à paysage de l'Aventure (giga pack, « 158 Snow Globes ») :",
                                        "écrit par tools/pixel/convertir_boules.py, ne pas retoucher à la main."], [text])
    print("globe", w, "x", h, len(frames), "images,", kb, "Ko")


if __name__ == "__main__":
    main()
