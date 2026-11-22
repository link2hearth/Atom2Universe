"""Convertit la planche du chat (« cat 16x16 animation », dossier Free pack) en dessins texte pour l'Aventure.

    python -I tools/rpg/convertir_chat.py "<dossier Free pack>"

Écrit app/src/main/assets/pixel/personnages/chat.txt, au même format que les autres planches (voir games/pixel/PxPack.kt).
La planche est une grille de cases de 32 × 32 : une rangée par animation (53), jusqu'à 11 images. On lit le chat gris
(« cat 1.png ») : le roux et le blanc du pack n'en diffèrent que par leurs couleurs, et toutes les robes se repeignent
dans RpgArt.CAT_COATS.

Toutes les animations gardent le même point de la case comme pieds (x = 16, y = 25) : on passe de l'une à l'autre
sans que le chat saute. Les directions sont celles où il regarde : d bas (vers nous), u haut (de dos), l gauche,
r droite, dl, dr, ur, ul. Dans la planche, les rangées « eat right d » et « paw att right d » regardent en bas à
gauche (leur première image est la pose debout de « walk left d ») : on les nomme d'après ce qu'elles montrent.
"""
import os
import sys
from PIL import Image

SRC = sys.argv[1]
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from convertir_pack import encode, OUT  # noqa: E402

CELL = 32
FOOT_X, FOOT_Y = 16, 25

# Une rangée par nom, dans l'ordre de la planche.
ROWS = [
    "cat_sit", "cat_stand", "cat_sit2", "cat_loaf",
    "cat_walk_d", "cat_walk_u", "cat_walk_r", "cat_walk_l", "cat_walk_dl", "cat_walk_dr", "cat_walk_ur", "cat_walk_ul",
    "cat_sleep1_l", "cat_sleep1_r", "cat_sleep2_l", "cat_sleep2_r", "cat_sleep3_l", "cat_sleep3_r", "cat_sleep4_l", "cat_sleep4_r",
    "cat_eat_d", "cat_eat_u", "cat_eat_l", "cat_eat_r", "cat_eat_dl", "cat_eat_dr", "cat_eat_ur", "cat_eat_ul",
    "cat_meow_sit", "cat_meow_stand", "cat_meow_sit2", "cat_meow_loaf",
    "cat_yawn_sit", "cat_yawn_stand", "cat_yawn_sit2", "cat_yawn_loaf",
    "cat_wash_sit", "cat_wash_stand", "cat_wash_loaf",
    "cat_scratch_l", "cat_scratch_r",
    "cat_hiss_l", "cat_hiss_r",
    "cat_sulk",
    "cat_paw_d", "cat_paw_u", "cat_paw_l", "cat_paw_r", "cat_paw_dl", "cat_paw_dr", "cat_paw_ur", "cat_paw_ul",
    "cat_beg",
]


def main():
    sheet = Image.open(os.path.join(SRC, "cat 1.png")).convert("RGBA")
    cols, rows = sheet.width // CELL, sheet.height // CELL
    assert rows == len(ROWS), "%d rangées dans la planche, %d noms" % (rows, len(ROWS))
    parts = []
    for r, name in enumerate(ROWS):
        frames = []
        for c in range(cols):
            cell = sheet.crop((c * CELL, r * CELL, c * CELL + CELL, r * CELL + CELL))
            if cell.getbbox() is None:
                break
            frames.append(cell)
        bb = [f.getbbox() for f in frames]
        box = (min(b[0] for b in bb), min(b[1] for b in bb), max(b[2] for b in bb), max(b[3] for b in bb))
        rest = bb[0]
        parts.append(encode(name, [f.crop(box) for f in frames], FOOT_X - box[0], FOOT_Y - box[1], rest[2] - rest[0], rest[3] - rest[1]))
    text = "; Le chat de l'Aventure (familier du troisième monde), converti par tools/rpg/convertir_chat.py.\n" \
           "; Format : voir games/pixel/PxPack.kt. Ne pas retoucher à la main ce qui se refait par le script.\n\n" + "\n".join(parts)
    with open(os.path.join(OUT, "personnages/chat.txt"), "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    print("personnages/chat.txt", len(parts), "dessins,", len(text) // 1024, "Ko")


if __name__ == "__main__":
    main()
