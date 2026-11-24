"""Convertit le « Pet Dogs Pack » (CC0) en dessins texte pour l'Aventure : les races du chien.

    python -I tools/rpg/convertir_chiens.py "<dossier Pet Dogs Pack>"

Écrit app/src/main/assets/pixel/personnages/chiens.txt, au même format que les autres planches (voir games/pixel/PxPack.kt).
Chaque race garde son repos (idle, 10 images) et sa marche (walk, 8 images), en cases de 100 × 100, tournées vers
la droite comme les autres familiers. Les deux animations d'une race sont rognées sur la même boîte et partagent le
même point des pieds : le chien ne saute pas quand il s'arrête. Les couleurs ne changent pas ici : les robes se
repeignent dans RpgArt (DOG_BREEDS).
"""
import os
import sys
from PIL import Image

SRC = sys.argv[1]
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from convertir_pack import encode, OUT  # noqa: E402

CELL = 100
# Le nom dans le jeu -> le dossier du pack. L'ordre est celui de RpgArt.DOG_BREEDS (après le chien d'origine).
BREEDS = [("golden", "Dog-1-Golden-Retriever"), ("akita", "Dog-2-Akita"), ("dane", "Dog-3-Great-Dane"),
          ("schnauzer", "Dog-4-Schnauzer"), ("bernard", "Dog-5-Saint-Bernard"), ("husky", "Dog-6-Siberian-Husky")]


def frames(folder, act):
    name = [f for f in os.listdir(folder) if f.lower().endswith("-" + act + ".png")]
    assert len(name) == 1, (folder, act, name)
    sheet = Image.open(os.path.join(folder, name[0])).convert("RGBA")
    out = [sheet.crop((c * CELL, 0, c * CELL + CELL, CELL)) for c in range(sheet.width // CELL)]
    return [f for f in out if f.getbbox() is not None]


def main():
    parts = []
    for key, folder in BREEDS:
        path = os.path.join(SRC, folder)
        anims = {act: frames(path, act) for act in ("idle", "walk")}
        bb = [f.getbbox() for fs in anims.values() for f in fs]
        box = (min(b[0] for b in bb), min(b[1] for b in bb), max(b[2] for b in bb), max(b[3] for b in bb))
        rest = anims["idle"][0].getbbox()
        foot_x = (rest[0] + rest[2]) // 2 - box[0]
        foot_y = rest[3] - box[1]
        for act, fs in anims.items():
            parts.append(encode("dg_%s_%s" % (key, act), [f.crop(box) for f in fs], foot_x, foot_y,
                                rest[2] - rest[0], rest[3] - rest[1]))
    text = "; Les races du chien de l'Aventure (Pet Dogs Pack, CC0), converties par tools/rpg/convertir_chiens.py.\n" \
           "; Format : voir games/pixel/PxPack.kt. Ne pas retoucher à la main ce qui se refait par le script.\n\n" + "\n".join(parts)
    with open(os.path.join(OUT, "personnages/chiens.txt"), "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    print("personnages/chiens.txt", len(parts), "dessins,", len(text) // 1024, "Ko")


if __name__ == "__main__":
    main()
