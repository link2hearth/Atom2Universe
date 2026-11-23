"""Les autres apparences du magicien de l'Aventure (style « Nouveaux dessins »), choisies à la taverne.

- Les sept autres robes du magicien du pack GandalfHardcore (bleue, brune, verte, violette, rouge, blanche, jaune) :
  mêmes images et même cadre que le magicien noir de `convertir_gandalf_compagnons.py`, qui reste le premier.
- Les quatre cultistes du giga pack (pack 007 « Animated Cult NPCs », MutterPixel Studio) : repos, marche, sort.

Écrit `assets/pixel/personnages/magiciens.txt` : `gc_wizard<couleur>_<idle|run|act>` et `gc_cult<n>_<idle|run|act>`,
tournés vers la droite (comme dans les deux packs).

    python -I tools/pixel/convertir_magiciens.py
"""
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import pxpack  # noqa: E402
from convertir_gandalf_compagnons import PACK, box_of, flat, frames  # noqa: E402

WIZARD = os.path.join(PACK, "GandalfHardcore Wizard")
# Dans l'ordre de la taverne, après le magicien noir (gc_wizard).
COLORS = ["blue", "brown", "green", "purple", "red", "white", "yellow"]
CULT = os.path.join(r"C:\Users\link2\AndroidStudioProjects\Documents NON commit du projet\Giga pixel pack",
                    "007 Animated Cult NPCs - 64x64 Pixel Art Pack")
# Animation du jeu → bande du pack (9 images de 64 x 64).
CULT_ANIMS = dict(idle="idle", run="walk", act="attack")


def strip(path):
    sheet = Image.open(path).convert("RGBA")
    n = sheet.width // 64
    return [sheet.crop((i * 64, 0, (i + 1) * 64, 64)) for i in range(n)]


def encode_group(drawn, first):
    """Comme convertir_gandalf_compagnons.main : un cadre et des pieds communs à tout le groupe."""
    box = box_of([f for anims in drawn.values() for fs in anims.values() for f in fs])
    rest = box_of(drawn[first]["idle"][:1])
    feet = box_of(drawn[first]["idle"])[3]
    ax, ay = (rest[0] + rest[2]) // 2 - box[0], feet - box[1]
    parts = []
    for k, anims in drawn.items():
        for a, fs in anims.items():
            head, body = pxpack.encode("gc_%s_%s" % (k, a), [f.crop(box) for f in fs], ax, ay).split("\n", 1)
            fields = head.split()
            fields[6], fields[7] = str(rest[2] - rest[0]), str(feet - rest[1])
            parts.append(" ".join(fields) + "\n" + body)
    print("%-8s cadre %dx%d, repos %dx%d" % (first, box[2] - box[0], box[3] - box[1], rest[2] - rest[0], feet - rest[1]))
    return parts


def main():
    # Le noir d'abord, pour retrouver exactement le cadre du magicien déjà dans le jeu ; il n'est pas réécrit.
    cells = dict(idle=flat(0, 4, 6), run=flat(5, 10, 6), act=flat(25, 36, 6))
    wiz = {"wizard": {a: frames(os.path.join(WIZARD, "Black Wizard sheet.png"), 64, c, False) for a, c in cells.items()}}
    for col in COLORS:
        wiz["wizard" + col] = {a: frames(os.path.join(WIZARD, col.capitalize() + " Wizard sheet.png"), 64, c, False)
                               for a, c in cells.items()}
    parts = [p for p in encode_group(wiz, "wizard") if not p.startswith("@gc_wizard_")]
    for n in range(1, 5):
        cult = {"cult%d" % n: {a: strip(os.path.join(CULT, "Cult_member_%d_%s_strip9.png" % (n, f)))
                               for a, f in CULT_ANIMS.items()}}
        parts += encode_group(cult, "cult%d" % n)
    kb = pxpack.write("personnages/magiciens",
                      ["Les autres apparences du magicien de l'Aventure, choisies à la taverne.",
                       "Fait par tools/pixel/convertir_magiciens.py : ne pas modifier à la main.",
                       "gc_wizard<couleur>_<idle|run|act> : ses robes du pack GandalfHardcore (le noir est gc_wizard,",
                       "dans gandalf_compagnons) ; gc_cult<1..4>_<idle|run|act> : les cultistes de MutterPixel Studio."], parts)
    print("magiciens.txt : %d Ko, %d dessins" % (kb, len(parts)))


if __name__ == "__main__":
    main()
