"""Convertit les gifs du coffre-monstre (le mimic) en dessins texte pour l'Aventure.

    python -I tools/rpg/convertir_mimic.py "<dossier des gifs>"

Écrit app/src/main/assets/pixel/personnages/mimic.txt, au même format que personnages/aventure_heros_et_monstres.txt (voir games/pixel/PxPack.kt).
Les gifs sont des aperçus : chaque pixel du dessin y fait 16 × 16, sur un fond uni, avec un titre en haut, un sol
en bas et des coins de cadre. On revient à la vraie taille (140 × 120), on ne garde que ce qui est au-dessus du sol,
puis on retire le fond et les couleurs du titre, du sol et des coins : le coffre n'utilise aucune des quatre.
Toutes les animations partagent la même toile : le point des pieds est celui du coffre au repos (mimic_idle).
Le coffre regarde vers la gauche ; le sens se règle dans RpgArt.kt, comme pour les autres packs.
"""
import os
import sys
from PIL import Image

SRC = sys.argv[1]
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from convertir_pack import encode, OUT  # noqa: E402

SCALE = 16
FLOOR = 100  # première ligne du sol, à la vraie taille
BACK, TITLE, GROUND, CORNER = (32, 32, 30), (193, 124, 57), (115, 45, 45), (77, 37, 37)

# nom du dessin, fichier
ANIMS = [
    ("mimic_idle", "idle.gif"), ("mimic_walk", "walk.gif"), ("mimic_jump", "jump.gif"),
    ("mimic_bite", "attack bite.gif"), ("mimic_tongue", "attack tongue.gif"), ("mimic_hit", "hit.gif"),
    ("mimic_death", "death.gif"), ("mimic_reveal", "reveal.gif"), ("mimic_hide", "hide.gif"),
]


def frames_of(name):
    gif = Image.open(os.path.join(SRC, name))
    out = []
    for k in range(gif.n_frames):
        gif.seek(k)
        big = gif.convert("RGBA")
        small = big.resize((big.width // SCALE, big.height // SCALE), Image.NEAREST).crop((0, 0, big.width // SCALE, FLOOR))
        px = small.load()
        for y in range(small.height):
            for x in range(small.width):
                if px[x, y][:3] in (BACK, TITLE, GROUND, CORNER):
                    px[x, y] = (0, 0, 0, 0)
        out.append(small)
    return out


def box_of(frames):
    bb = [f.getbbox() for f in frames if f.getbbox()]
    return min(b[0] for b in bb), min(b[1] for b in bb), max(b[2] for b in bb), max(b[3] for b in bb)


if __name__ == "__main__":
    parts = []
    rest = None
    for name, file in ANIMS:
        frames = frames_of(file)
        box = box_of(frames)
        if rest is None:
            rest = frames[0].getbbox()
        ax, ay = (rest[0] + rest[2]) // 2 - box[0], rest[3] - box[1]
        parts.append(encode(name, [f.crop(box) for f in frames], ax, ay, rest[2] - rest[0], rest[3] - rest[1]))
        print("  %s : %d images de %d x %d" % (name, len(frames), box[2] - box[0], box[3] - box[1]))
    # Le coffre fermé, immobile : la première image du réveil.
    closed = frames_of("reveal.gif")[0]
    box = closed.getbbox()
    parts.append(encode("mimic_closed", [closed.crop(box)], (box[0] + box[2]) // 2 - box[0], box[3] - box[1], box[2] - box[0], box[3] - box[1]))
    text = "; Le coffre-monstre (mimic), converti par tools/rpg/convertir_mimic.py.\n" \
           "; Format : voir games/pixel/PxPack.kt. Ne pas retoucher à la main ce qui se refait par le script.\n\n" + "\n".join(parts)
    with open(os.path.join(OUT, "personnages/mimic.txt"), "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    print("personnages/mimic.txt", len(parts), "dessins,", len(text) // 1024, "Ko")
