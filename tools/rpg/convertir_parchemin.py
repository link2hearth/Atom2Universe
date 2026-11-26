"""Découpe le parchemin de l'Aventure dans la planche « parchemins » du « basic asset pack » (Game Academie).

    python -I tools/rpg/convertir_parchemin.py "<dossier du pack>" [planche.png]

Écrit app/src/main/assets/pixel/objets/parchemin.txt, au format de games/pixel/PxPack.kt (celui de objets/runes.txt) :

- scroll_star : le parchemin étoilé (le n° 96 de inventaire_parchemins.png), qui monte le tirage d'un affixe dans
  sa fourchette. En taille réelle, jamais réduit : sur la bande, il se pose sur la couche fine, comme les runes.

Avec un second argument, le script écrit aussi une planche de contrôle (le parchemin agrandi trois fois).
"""
import os
import sys
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from convertir_items import fond, objets, decoupe, encode, planche  # noqa: E402

OUT = os.path.join(HERE, "..", "..", "app", "src", "main", "assets", "pixel", "objets", "parchemin.txt")

# Le numéro du parchemin dans la planche (ordre de lecture, celui de inventaire_parchemins.png).
NUMERO = 96


def main():
    root = sys.argv[1]
    sheet = sys.argv[2] if len(sys.argv) > 2 else None
    im = planche(root, "parchemins")
    rects, owner = objets(im, fond(im))
    scroll = decoupe(im, owner, NUMERO, rects[NUMERO - 1])
    print("scroll_star : %d x %d (rectangle %s)" % (scroll.width, scroll.height, rects[NUMERO - 1]))
    text = ["; Le parchemin de l'Aventure : écrit par tools/rpg/convertir_parchemin.py, ne pas retoucher à la main.\n",
            encode("scroll_star", [scroll], scroll.width // 2, scroll.height, scroll.width, scroll.height)]
    with open(OUT, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(text))
    if sheet:
        big = scroll.resize((scroll.width * 3, scroll.height * 3), Image.NEAREST)
        board = Image.new("RGBA", (big.width + 16, big.height + 8), (52, 58, 70, 255))
        board.paste(big, (8, 4), big)
        board.save(sheet)


if __name__ == "__main__":
    main()
