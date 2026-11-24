"""L'œil de la bretteuse : le pack le dessine du même rouge que sa tunique ; il passe en bleu nuit (24/11, sa demande).

    python -I tools/rpg/oeil_bretteuse.py

L'œil est, dans chaque image, le plus haut des pixels rouges isolés (aucun voisin rouge) qui touchent la peau ;
ceux de [EXTRA] sont donnés à la main (la bretteuse qui tombe : son œil ne touche pas la peau). convertir_pack.py s'en
sert pour les images du pack (sword_idle, sword_run, sword_act) ; lancé seul, ce script corrige directement les
fichiers déjà écrits : ces trois-là dans aventure_heros_et_monstres.txt et sword_hurt, dessinée à la main, dans heroine.txt.
"""
import colorsys
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "pixel"))
import pxpack  # noqa: E402

NIGHT = (0x1f, 0x2a, 0x5c, 255)
# (animation, image) -> pixels de l'œil, quand la règle ne le trouve pas.
EXTRA = {("sword_hurt", 1): [(11, 12)]}
ANIMS = {"aventure_heros_et_monstres": ["sword_idle", "sword_run", "sword_act"], "heroine": ["sword_hurt"]}


def red(p):
    if p[3] < 128:
        return False
    h, s, v = colorsys.rgb_to_hsv(p[0] / 255, p[1] / 255, p[2] / 255)
    return (h * 360 >= 320 or h * 360 <= 10) and s > .5 and v > .4


def skin(p):
    if p[3] < 128:
        return False
    h, s, v = colorsys.rgb_to_hsv(p[0] / 255, p[1] / 255, p[2] / 255)
    return 15 <= h * 360 <= 40 and v > .6


def fix(frames, name=""):
    """Rend le nombre d'yeux repeints ; les images sont modifiées sur place."""
    done = 0
    for k, f in enumerate(frames):
        w, h = f.size
        px = f.load()
        eyes = []
        for y in range(h):
            for x in range(w):
                if not red(px[x, y]):
                    continue
                near = [px[a, b] for a, b in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)) if 0 <= a < w and 0 <= b < h]
                if not any(red(q) for q in near) and any(skin(q) for q in near):
                    eyes.append((x, y))
        eyes = EXTRA.get((name, k)) or eyes[:1]
        for p in eyes:
            px[p] = NIGHT
        done += len(eyes)
    return done


def main():
    for file, names in ANIMS.items():
        path = os.path.join(pxpack.LIBRARY, "personnages", file + ".txt")
        text = open(path, encoding="utf-8").read()
        for name in names:
            start = text.index("@%s " % name)
            head = text[start:text.index("\n", start)].split()
            count, h = int(head[1]), int(head[3])
            end = start
            for _ in range(2 + count * h):
                end = text.index("\n", end) + 1
            (_, frames), = pxpack.parse(text[start:end])
            n = fix(frames, name)
            body = pxpack.encode(name, frames, int(head[4]), int(head[5]), (int(head[6]), int(head[7])))
            body = " ".join(head) + "\n" + body.split("\n", 1)[1]
            text = text[:start] + body + text[end:]
            print(name, n, "yeux")
        with open(path, "w", encoding="utf-8", newline="\n") as out:
            out.write(text)


if __name__ == "__main__":
    main()
