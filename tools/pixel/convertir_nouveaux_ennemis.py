"""Les nouveaux ennemis de l'Aventure, d'après son tri du 27/11/2026 (`aventure_tri_personnages\\choix_personnages.json`) :
le squelette du pack « Skeleton enemy » (ennemi, déjà dans `personnages/squelette.txt`), les cinq Elementals (boss) et le
roi liche en quatre couleurs (boss). Style « Nouveaux dessins » : lus par RpgArt comme ceux de convertir_mattz.py.

    python -I tools/pixel/convertir_nouveaux_ennemis.py "<dossier des zips décompressés>"

Le dossier contient les zips décompressés, chacun dans son dossier : Elementals_fire_knight_FREE_v1.1,
Elementals_ground_monk_FREE_v1.3.1, Elementals_metal_bladekeeper_FREE_v1.1, Elementals_water_priestess_FREE_v1.1,
elementals_wind_hashashin_FREE_v1.1 (Downloads\\Pixels) et lich (AW_Lich_King_v1.0.zip, Downloads).

Écrit `assets/pixel/personnages/nouveaux_ennemis.txt` (`ge_nx_<clé>_<idle|walk|attack|attack2|hurt|death>`) et
`RpgNewFoeTables.kt` (l'image où porte chaque coup, ceux qui ont « touché »).
"""
import glob
import os
import re
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, HERE)
import pxpack  # noqa: E402

FILE = "personnages/nouveaux_ennemis"
TABLES = os.path.join(REPO, "app/src/main/java/com/Atom2Universe/app/crypto/rpg/ui/RpgNewFoeTables.kt")
PAD = 12
ORDER = ["idle", "walk", "attack", "attack2", "hurt", "death"]

# Les Elementals : un dossier par animation (« 01_idle », « idle »…), une image par fichier ; ils regardent à droite.
# Leurs coups emportent leurs effets (flammes, lames, eau, vent) : c'est le dessin du pack.
ELEMENTALS = {
    "fire": "Elementals_fire_knight_FREE_v1.1",
    "monk": "Elementals_ground_monk_FREE_v1.3.1",
    "metal": "Elementals_metal_bladekeeper_FREE_v1.1",
    "water": "Elementals_water_priestess_FREE_v1.1",
    "wind": "elementals_wind_hashashin_FREE_v1.1",
}
EL_ANIMS = dict(idle=["idle"], walk=["run", "walk"], attack=["1_atk"], attack2=["sp_atk"], hurt=["take_hit"], death=["death"])
# Le roi liche : quatre couleurs (âme, sang, braise, givre), un dossier d'images par animation ; il regarde à droite.
LICH = {"lich_soul": "Soul", "lich_blood": "Blood", "lich_ember": "Ember", "lich_frost": "Frost"}
LICH_ANIMS = dict(idle="Idle", walk="Float", attack="StaffSweep", attack2="Cast", hurt="Hurt", death="Death")
# L'image où porte le coup, d'après le guide du pack : le bâton frappe à la 6e image, l'éclair part à la 7e.
LICH_HITS = (5, 6)


def nat(s):
    return [int(t) if t.isdigit() else t for t in re.split(r"(\d+)", s)]


def frames_in(folder):
    files = sorted(glob.glob(os.path.join(folder, "*.png")), key=lambda p: nat(os.path.basename(p)))
    return [Image.open(f).convert("RGBA") for f in files]


def anim_dirs(root):
    """Les dossiers d'animation d'un pack Elementals : ceux qui contiennent des PNG, par nom sans numéro devant."""
    out = {}
    for d in glob.glob(os.path.join(root, "**"), recursive=True):
        if os.path.isdir(d) and glob.glob(os.path.join(d, "*.png")):
            name = re.sub(r"^\d\d_", "", os.path.basename(d).lower())
            out.setdefault(name, d)
    return out


def solid(img):
    return img.getchannel("A").point(lambda a: 255 if a > 8 else 0).getbbox()


def box_of(frames):
    b = None
    for f in frames:
        s = solid(f)
        if s:
            b = s if b is None else (min(b[0], s[0]), min(b[1], s[1]), max(b[2], s[2]), max(b[3], s[3]))
    return b


def flipped(fs):
    return [f.transpose(Image.FLIP_LEFT_RIGHT) for f in fs if f.getbbox()]


def load_elemental(root):
    dirs = anim_dirs(root)
    anims = {}
    for a, names in EL_ANIMS.items():
        d = next((dirs[n] for n in names if n in dirs), None)
        if d is None:
            raise SystemExit("%s : pas d'animation %s (trouvé : %s)" % (root, a, ", ".join(sorted(dirs))))
        anims[a] = flipped(frames_in(d))
    return anims


def load_lich(root, color):
    return {a: flipped(frames_in(os.path.join(root, color, "Frames", f))) for a, f in LICH_ANIMS.items()}


def load_skeleton():
    pack = dict(pxpack.read(os.path.join(pxpack.LIBRARY, "personnages", "squelette.txt")))
    # Il regarde à droite dans son fichier.
    return {a: flipped(pack["sq_" + a]) for a in ("idle", "walk", "attack", "hurt", "death")}


def export(zips):
    foes = {"skeleton": load_skeleton()}
    for k, d in ELEMENTALS.items():
        foes[k] = load_elemental(os.path.join(zips, d))
    for k, color in LICH.items():
        foes[k] = load_lich(os.path.join(zips, "lich", "AW_Lich_King_v1.0"), color)
    parts, hits, hits2, hurt = [], {}, {}, []
    for k, anims in foes.items():
        rest = box_of(anims["idle"])
        fx, fy = (rest[0] + rest[2]) // 2, rest[3]
        for a in ORDER:
            if a not in anims:
                continue
            fs = anims[a]
            box = box_of(fs)
            box = (box[0] - PAD, box[1] - PAD, box[2] + PAD, box[3] + PAD)
            parts.append(pxpack.encode("ge_nx_%s_%s" % (k, a), [f.crop(box) for f in fs], fx - box[0], fy - box[1],
                                       rest=(rest[2] - rest[0], rest[3] - rest[1]), limit=pxpack.MAX_COLORS))

        def reach(att):
            # Le plus en avant, après les deux premières images (l'élan : certains partent déjà penchés).
            return min(range(min(2, len(att) - 1), len(att)), key=lambda i: (solid(att[i]) or (10 ** 6, 0, 0, 0))[0])
        if k.startswith("lich"):
            hits[k], hits2[k] = LICH_HITS
        else:
            hits[k] = reach(anims["attack"])
            if "attack2" in anims:
                hits2[k] = reach(anims["attack2"])
        if "hurt" in anims:
            hurt.append(k)
        print("%-11s %s repos %dx%d, coup à l'image %d" % (k, {a: len(fs) for a, fs in anims.items()},
                                                           rest[2] - rest[0], rest[3] - rest[1], hits[k]), flush=True)
    kb = pxpack.write(FILE, ["Les nouveaux ennemis de l'Aventure (son tri du 27/11/2026) : squelette, Elementals, roi liche.",
                             "Fait par tools/pixel/convertir_nouveaux_ennemis.py : ne pas modifier à la main.",
                             "ge_nx_<ennemi>_<idle|walk|attack|attack2|hurt|death>, regardent à gauche."], parts)
    q = lambda k: '"nx_%s"' % k  # noqa: E731
    lines = ["package com.Atom2Universe.app.crypto.rpg.ui", "",
             "/** Fait par tools/pixel/convertir_nouveaux_ennemis.py : ne pas modifier à la main. */",
             "internal object RpgNewFoeTables {",
             "    /** L'image de son coup où il porte. */",
             "    val HITS = mapOf(" + ", ".join("%s to %d" % (q(k), v) for k, v in hits.items()) + ")",
             "    /** Ceux qui ont un second coup : l'image où il porte. */",
             "    val HITS2 = mapOf(" + ", ".join("%s to %d" % (q(k), v) for k, v in hits2.items()) + ")",
             "    /** Ceux qui ont une animation « touché ». */",
             "    val HURT = setOf(" + ", ".join(q(k) for k in hurt) + ")",
             "}", ""]
    with open(TABLES, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines))
    print("%s.txt : %d Ko" % (FILE, kb))


if __name__ == "__main__":
    export(sys.argv[1])
