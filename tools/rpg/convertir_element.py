"""Découpe les icônes des six éléments de l'Aventure dans la planche « divers » du « basic asset pack » (Game Academie).

    python -I tools/rpg/convertir_element.py "<dossier du pack>" [planche.png]

Écrit app/src/main/assets/pixel/objets/elements.txt, au format de games/pixel/PxPack.kt (celui de objets/equipement.txt) :

- elem_1 … elem_6 : un œuf par élément, dans l'ordre de RpgElement (feu, plante, eau, foudre, ombre, terre), en
  taille réelle : ce sont les dessins de l'artiste, rien n'est redessiné ni repeint.

Avec un second argument, le script écrit aussi une planche de contrôle (les six œufs agrandis trois fois).
"""
import os
import sys
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from convertir_items import fond, objets, decoupe, encode, planche, CELL  # noqa: E402

OUT = os.path.join(HERE, "..", "..", "app", "src", "main", "assets", "pixel", "objets/elements.txt")

# Les six œufs de la planche « divers » (colonne, rangée de sa grille de 64 pixels), dans l'ordre des éléments du jeu :
# l'œuf de flammes, l'œuf de lianes, l'œuf de cristal bleu, l'œuf d'écailles dorées, l'œuf de nuit étoilée, l'œuf de pierre.
OEUFS = [(0, 8), (2, 8), (1, 8), (1, 9), (2, 10), (2, 9)]


def main():
    root = sys.argv[1]
    sheet = sys.argv[2] if len(sys.argv) > 2 else None
    im = planche(root, "divers")
    mask = fond(im)
    rects, owner = objets(im, mask)
    eggs = []
    for col, row in OEUFS:
        found = None
        for k, (x, y, w, h) in enumerate(rects):
            if (x + w // 2) // CELL == col and (y + h // 2) // CELL == row:
                found = decoupe(im, owner, k + 1, (x, y, w, h))
        if found is None:
            raise SystemExit("pas d'œuf en (%d, %d)" % (col, row))
        eggs.append(found)
    text = ["; Les icônes des éléments de l'Aventure : écrit par tools/rpg/convertir_element.py, ne pas retoucher à la main.\n"]
    for i, egg in enumerate(eggs):
        text.append(encode("elem_%d" % (i + 1), [egg], egg.width // 2, egg.height, egg.width, egg.height))
        print("elem_%d : %d x %d" % (i + 1, egg.width, egg.height))
    with open(OUT, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(text))
    if sheet:
        W = max(s.width for s in eggs) * 3 + 16
        board = Image.new("RGBA", (W * len(eggs), max(s.height for s in eggs) * 3 + 8), (52, 58, 70, 255))
        for i, s in enumerate(eggs):
            big = s.resize((s.width * 3, s.height * 3), Image.NEAREST)
            board.paste(big, (i * W + 8, 4), big)
        board.save(sheet)


if __name__ == "__main__":
    main()
