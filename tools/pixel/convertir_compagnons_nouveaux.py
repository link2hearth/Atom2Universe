"""Les nouveaux compagnons de l'Aventure, d'après son tri du 27/11/2026 (`aventure_tri_personnages\\choix_personnages.json`,
lignes « compagnon ») : le magicien du Wizard Pack, les six chats du Pet Cats Pack (CC0), les deux chats du pack Cat, la
chauve-souris (Bat) et les trois fées (Fairy). Tous regardent à droite (la chauve-souris de face).

    python -I tools/pixel/convertir_compagnons_nouveaux.py "<dossier des zips décompressés>"

Le dossier contient chaque zip de Downloads\\Pixels décompressé dans son dossier : « Wizard Pack », « Pet Cats Pack »,
« Bat », « Cat », « Fairy ».

Écrit `assets/pixel/personnages/compagnons_nouveaux.txt` : `nw_<clé>_<idle|run|act>` (repos, marche, geste), lus par
RpgArt.palLook comme les compagnons d'avant.
"""
import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import pxpack  # noqa: E402

FILE = "personnages/compagnons_nouveaux"
PAD = 4


def strip(path, fw):
    im = Image.open(path).convert("RGBA")
    return [im.crop((i * fw, 0, (i + 1) * fw, im.height)) for i in range(im.width // fw)]


def solid(img):
    return img.getchannel("A").point(lambda a: 255 if a > 8 else 0).getbbox()


def box_of(frames):
    b = None
    for f in frames:
        s = solid(f)
        if s:
            b = s if b is None else (min(b[0], s[0]), min(b[1], s[1]), max(b[2], s[2]), max(b[3], s[3]))
    return b


def companions(zips):
    out = {}
    wp = os.path.join(zips, "Wizard Pack", "Wizard Pack")
    out["wizard"] = {"idle": strip(os.path.join(wp, "Idle.png"), 231), "run": strip(os.path.join(wp, "Run.png"), 231),
                     "act": strip(os.path.join(wp, "Attack1.png"), 231)}
    pc = os.path.join(zips, "Pet Cats Pack", "Pet Cats Pack")
    for i in range(1, 7):
        d = os.path.join(pc, "Cat-%d" % i)
        out["petcat%d" % i] = {"idle": strip(os.path.join(d, "Cat-%d-Idle.png" % i), 50),
                               "run": strip(os.path.join(d, "Cat-%d-Walk.png" % i), 50)}
    for k in (1, 2):
        fr = strip(os.path.join(zips, "Cat", "Cat", "CAT %d.png" % k), 32)
        # Assis queue battante (8), course (6), dos rond (2).
        out["cat%d" % k] = {"idle": fr[0:8], "run": fr[8:14]}
    out["bat"] = {"idle": strip(os.path.join(zips, "Bat", "Bat", "Bat.png"), 64)}
    for k in (1, 2, 3):
        out["fairy%d" % k] = {"idle": strip(os.path.join(zips, "Fairy", "Fairy", "Fairy %d.png" % k), 32)}
    return out


def export(zips):
    parts = []
    for key, anims in companions(zips).items():
        rest = box_of(anims["idle"])
        fx, fy = (rest[0] + rest[2]) // 2, rest[3]
        for a, fs in anims.items():
            fs = [f for f in fs if f.getbbox()]
            box = box_of(fs)
            box = (box[0] - PAD, box[1] - PAD, box[2] + PAD, box[3] + PAD)
            parts.append(pxpack.encode("nw_%s_%s" % (key, a), [f.crop(box) for f in fs], fx - box[0], fy - box[1],
                                       rest=(rest[2] - rest[0], rest[3] - rest[1]), limit=pxpack.MAX_COLORS))
        print("%-8s %s repos %dx%d" % (key, {a: len(f) for a, f in anims.items()}, rest[2] - rest[0], rest[3] - rest[1]), flush=True)
    kb = pxpack.write(FILE, ["Les nouveaux compagnons de l'Aventure (son tri du 27/11/2026) : magicien (Wizard Pack), chats",
                             "(Pet Cats Pack, Cat), chauve-souris (Bat), fées (Fairy).",
                             "Fait par tools/pixel/convertir_compagnons_nouveaux.py : ne pas modifier à la main.",
                             "nw_<compagnon>_<idle|run|act>, regardent à droite."], parts)
    print("%s.txt : %d Ko" % (FILE, kb))


if __name__ == "__main__":
    export(sys.argv[1])
